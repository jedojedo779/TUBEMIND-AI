import test from "node:test";
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";

const root = new URL("../", import.meta.url);
const index = await readFile(new URL("cloud/neon-function/index.mjs", root), "utf8");
const service = await readFile(new URL("cloud/neon-function/video-studio.js", root), "utf8");
const page = await readFile(new URL("video-studio/index.html", root), "utf8");

test("Neon function wires authenticated video studio routes", () => {
  assert.match(index, /createVideoStudioService/);
  assert.match(index, /path==="\\/video-studio"/);
  assert.match(index, /studioUploadContent/);
  assert.match(index, /videoStudio\\.poll\\(item\\.id\\)/);
  assert.match(index, /\["POST","PUT"\]/);
});

test("video-to-video provider and actual output resolutions are configured", () => {
  assert.match(service, /kling\\/v4\\/video-to-video\\/edit/);
  assert.match(service, /resolution:q\\.quality===\"4k\"\\?\\"4k\\":\\"1080p\\"/);
  assert.match(service, /keep_audio:true/);
  assert.match(service, /output\\.mp4/);
});

test("provider constraints and explicit cost confirmation are enforced", () => {
  assert.match(service, /duration<3\\|\\|duration>30\\.05/);
  assert.match(service, /width<700\\|\\|height<700/);
  assert.match(service, /300\\*1024\\*1024/);
  assert.match(service, /0\\.141/);
  assert.match(service, /0\\.329/);
  assert.match(service, /Number\\(accepted\\)-q\\.total/);
});

test("subtitle modes, timestamped transcription, and selected-language translation exist", () => {
  for (const mode of ["both", "original", "translated", "off"]) assert.ok(service.includes('"'+mode+'"'));
  assert.match(service, /fal-ai\\/wizper/);
  assert.match(service, /timestamp/);
  assert.match(service, /subtitle_translator/);
  assert.match(service, /target_language/);
});

test("studio interface exposes upload, styles, resolution, language and hide controls", () => {
  for (const label of ["Anime", "3D Animation", "Cartoon", "Cinematic", "Realistic", "4K Native"]) assert.ok(page.includes(label));
  assert.match(page, /showSubs/);
  assert.match(page, /tubemindVideoStudioJob/);
  assert.match(page, /targetLang/);
  assert.match(page, /تنزيل الترجمة VTT/);
  assert.doesNotMatch(page, /FAL_KEY|CLOUDFLARE_API_TOKEN/);
});
