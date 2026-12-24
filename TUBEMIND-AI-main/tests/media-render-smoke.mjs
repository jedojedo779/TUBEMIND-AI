import { chromium } from "playwright";
import { writeFileSync } from "node:fs";
import { spawnSync } from "node:child_process";

const base = process.env.TUBEMIND_APP_URL;
const password = process.env.TUBEMIND_OWNER_PASSWORD;
const jobId = "7b4f2a9d1c6e4a8b9f3d5c7a1e2b6d80";
if (!base || !password) throw new Error("Missing browser test configuration.");

const browser = await chromium.launch({ headless: true, args: ["--no-sandbox", "--disable-dev-shm-usage"] });
const context = await browser.newContext();
const page = await context.newPage();
const pageErrors = [];
const httpErrors = [];
const authTrace = [];
page.on("pageerror", error => pageErrors.push(error.stack || error.message));
page.on("request", request => { if (request.url().includes("/api/auth/session")) { const h=request.headers(); authTrace.push("request cookie=" + Boolean(h.cookie) + " cookieLength=" + (h.cookie?.length || 0)); } });
page.on("response", response => { if (response.url().includes("/api/auth/session")) authTrace.push("response status=" + response.status()); });
page.on("response", response => { if (response.status() >= 400) httpErrors.push(response.status() + " " + response.url()); });
page.on("requestfailed", request => httpErrors.push("FAILED " + request.url() + " " + request.failure()?.errorText));
page.on("console", message => { if (message.type() === "error") pageErrors.push(message.text()); });

try {
  const health = await fetch(base + "/healthz");
  const healthBody = await health.text();
  if (!health.ok) throw new Error("Function healthz HTTP " + health.status + ": " + healthBody);
  const rootResponse = await page.goto(base, { waitUntil: "domcontentloaded", timeout: 60000 });
  if (!rootResponse || !rootResponse.ok()) throw new Error("Dashboard root HTTP " + rootResponse?.status() + ": " + (await page.locator("body").textContent()));
  const inlineScript = await page.locator("script").first().textContent();
  writeFileSync("/tmp/tubemind-dashboard-inline.js", inlineScript || "");
  const syntax = spawnSync(process.execPath, ["--check", "/tmp/tubemind-dashboard-inline.js"], { encoding: "utf8" });
  if (syntax.status !== 0) throw new Error("Dashboard inline JavaScript syntax error:\\n" + syntax.stderr);
  await page.locator("#password").fill(password);
  const loginReady = await page.evaluate(() => typeof window.login);
  if (loginReady !== "function") throw new Error("Inline dashboard script did not initialize login(): " + pageErrors.join("\\n"));
  await page.evaluate(async () => await window.login());
  await page.waitForTimeout(1500);
  const appVisible = await page.locator("#app").evaluate(el => !el.classList.contains("hidden"));
  if (!appVisible) throw new Error("Owner login did not open dashboard: " + (await page.locator("#loginMsg").textContent()) + "\\nBrowser errors: " + pageErrors.join("\\n") + "\\nHTTP errors: " + httpErrors.join("\\n"));

  const plan = await page.evaluate(async id => {
    const r = await fetch("/api/jobs/" + id + "/media/plan", { credentials: "same-origin" });
    return { status: r.status, body: await r.text() };
  }, jobId);
  if (plan.status !== 200) throw new Error("Media plan API failed: HTTP " + plan.status + " " + plan.body);

  const stateBeforeRender = await page.evaluate(async id => (await (await fetch("/api/jobs/" + id, { credentials: "same-origin" })).json()), jobId);
  const mediaStatus = stateBeforeRender.media?.project?.status;
  if (mediaStatus === "prepared" || mediaStatus === "failed") {
    await page.evaluate(id => {
      if (typeof window.startClientMediaRender !== "function") throw new Error("Browser media renderer function is unavailable.");
      window.__tubemindRenderTask = window.startClientMediaRender(id, false);
    }, jobId);
  } else if (!["rendering", "completed"].includes(mediaStatus)) {
    throw new Error("Media project is not ready for rendering: " + mediaStatus);
  }

  const renderDeadline = Date.now() + 20 * 60 * 1000;
  const statusSamples = [];
  let latestMediaStatus = "unknown";
  while (Date.now() < renderDeadline) {
    const snapshot = await page.evaluate(async id => {
      const r = await fetch("/api/jobs/" + id, { credentials: "same-origin", cache: "no-store" });
      if (!r.ok) return { httpStatus: r.status, status: "http_error" };
      const j = await r.json();
      return { httpStatus: r.status, status: j.media?.project?.status || "missing", error: j.media?.project?.error?.message || null };
    }, jobId);
    latestMediaStatus = snapshot.status;
    const renderer = await page.evaluate(id => ({
      active: Boolean(window.__tubemindRendering?.has(id)),
      error: window.__tubemindRenderError || null
    }), jobId);
    statusSamples.push({ ...snapshot, ...renderer, at: new Date().toISOString() });
    if (statusSamples.length > 30) statusSamples.shift();
    if ((latestMediaStatus === "completed" || latestMediaStatus === "failed") && !renderer.active) break;
    await new Promise(resolve => setTimeout(resolve, 3000));
  }
  if (latestMediaStatus !== "completed" && latestMediaStatus !== "failed") {
    throw new Error("Browser media render did not reach a terminal state. Last status=" + latestMediaStatus +
      "\\nStatus samples: " + JSON.stringify(statusSamples) +
      "\\nRenderer error: " + await page.evaluate(() => window.__tubemindRenderError || null) +
      "\\nHTTP errors: " + httpErrors.join("\\n"));
  }

  const jobResponse = await page.evaluate(async id => { const r = await fetch("/api/jobs/" + id, { credentials: "same-origin", cache: "no-store" }); return { status: r.status, body: await r.text() }; }, jobId);
  if (jobResponse.status !== 200) throw new Error("Final job API failed: HTTP " + jobResponse.status + " " + jobResponse.body + "\\nHTTP errors: " + httpErrors.join("\\n") + "\\nAuth trace: " + authTrace.join(" | ") + "\\nStatus samples: " + JSON.stringify(await page.evaluate(() => window.__tubemindMediaStatusSamples || [])));
  const job = JSON.parse(jobResponse.body);
  if (job.media?.project?.status !== "completed") {
    throw new Error("Browser media render failed: status=" + job.media?.project?.status + " error=" + JSON.stringify(job.media?.project?.error || {}) + "\nStatus samples: " + JSON.stringify(await page.evaluate(() => window.__tubemindMediaStatusSamples || [])) + "\nRenderer error: " + await page.evaluate(() => window.__tubemindRenderError || null) + "\nRenderer active: " + await page.evaluate(id => Boolean(window.__tubemindRendering?.has(id)), jobId) + "\nBrowser errors: " + pageErrors.join("\n") + "\nHTTP errors: " + httpErrors.join("\n") + "\nAuth trace: " + authTrace.join(" | "));
  }
  for (const kind of ["episode", "short"]) {
    const file = job.media.files.find(x => x.kind === kind);
    if (!file) throw new Error("Missing stored " + kind + " MP4 record.");
    const response = await context.request.get(base + "/api/jobs/" + jobId + "/media/" + kind);
    if (!response.ok()) throw new Error(kind + " MP4 download failed: HTTP " + response.status() + " " + (await response.text()));
    const bytes = Buffer.from(await response.body());
    if (bytes.length < 10000 || bytes.toString("ascii", 4, 8) !== "ftyp") throw new Error(kind + " output is not a valid MP4 container.");
    process.stdout.write(kind + " MP4 verified: " + bytes.length + " bytes\n");
  }
  const audioResponse = await context.request.get(base + "/api/jobs/" + jobId + "/media/audio");
  if (!audioResponse.ok()) throw new Error("Narration WAV download failed: HTTP " + audioResponse.status() + " " + (await audioResponse.text()));
  const audio = Buffer.from(await audioResponse.body());
  if (audio.toString("ascii", 0, 4) !== "RIFF" || audio.toString("ascii", 8, 12) !== "WAVE") throw new Error("Narration output is not a valid WAV file.");
  process.stdout.write("Piper narration WAV verified: " + audio.length + " bytes\n");
  process.stdout.write("TUBEMIND browser media render smoke test passed.\n");
} finally {
  await browser.close();
}
