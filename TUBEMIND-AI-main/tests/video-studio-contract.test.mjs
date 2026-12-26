import test from "node:test";
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { Script } from "node:vm";

const root = new URL("../", import.meta.url);
const index = await readFile(new URL("cloud/neon-function/index.mjs", root), "utf8");
const freeModule = await readFile(new URL("cloud/neon-function/free-video-studio.js", root), "utf8");
const freeEntry = await readFile(new URL("cloud/neon-function/free-video-studio-entry.mjs", root), "utf8");
const standalone = await readFile(new URL("../../video-studio/index.html", import.meta.url), "utf8");

test("primary routes serve the local free studio", () => {
  assert.ok(index.includes('path==="/video-studio"'));
  assert.ok(index.includes('path==="/"'));
  assert.ok(index.includes('path==="/legacy"'));
  assert.ok(index.includes("./free-video-studio.js"));
  assert.ok(index.includes("Hosted video processing is disabled in the free edition"));
  assert.ok(!index.includes("createVideoStudioService"));
});

test("free studio performs video effects and export in the browser", () => {
  for (const token of ["Anime", "3D", "Cartoon", "سينمائي", "واقعي", "MediaRecorder", "captureStream", "video/webm"]) {
    assert.ok(freeModule.includes(token), "missing free studio feature: " + token);
    assert.ok(standalone.includes(token), "missing standalone feature: " + token);
  }
  assert.ok(freeModule.includes("لا يتم رفع الفيديو إلى أي خادم"));
  assert.ok(freeModule.includes("ليست إعادة توليد للفيديو بالذكاء الاصطناعي"));
});

test("subtitle import, modes, and caption rendering are available locally", () => {
  for (const token of [".srt", ".vtt", "originalSubs", "translatedSubs", "subtitleMode", "showSubs", "WEBVTT", "activeLines"]) {
    assert.ok(freeModule.includes(token), "missing subtitle feature: " + token);
  }
});

test("the free studio has no paid provider or cloud storage dependency", () => {
  assert.ok(index.includes("Paid fal.ai processing is disabled in the free edition"));
  assert.ok(!freeModule.includes("FAL_KEY"));
  assert.ok(!freeModule.includes("CLOUDFLARE_API_TOKEN"));
  assert.ok(!freeModule.includes("AWS_ACCESS_KEY_ID"));
  assert.ok(!freeModule.includes("Neon Object Storage"));
  assert.ok(!index.includes("videoStudio.poll(item.id)"));
});

test("the UI clearly discloses output and quality limitations", () => {
  for (const token of ["WebM", "4K", "إنشاء الترجمة تلقائيًا", "لا يضيف تفاصيل حقيقية"]) {
    assert.ok(freeModule.includes(token));
  }
});

test("automatic local speech recognition and translation are wired into the studio", () => {
  for (const token of ["automatic-speech-recognition", "Xenova/whisper-tiny", "dtype:device===\"webgpu\"?\"fp16\":\"q8\"", "Xenova/nllb-200-distilled-600M", 'dtype:"q8"', "autoTranslateBtn", "speechLang", "autoTargetLang", "translated=generated"]) {
    assert.ok(freeModule.includes(token), "missing automatic translation feature: " + token);
  }
});

test("embedded browser JavaScript parses successfully", () => {
  const start = freeModule.indexOf("<script>") + "<script>".length;
  const end = freeModule.indexOf("</script>", start);
  assert.ok(start >= "<script>".length && end > start, "browser script block exists");
  assert.doesNotThrow(() => new Script(freeModule.slice(start, end)));
});

test("stale Transformers.js browser cache is cleared once before Whisper initialization", () => {
  assert.ok(freeModule.includes("tubemind-whisper-cache-reset-v1"));
  assert.ok(freeModule.includes('name==="transformers-cache"||name.startsWith("transformers-cache-")'));
  assert.ok(freeModule.includes("window.caches.delete(name)"));
  assert.ok(freeModule.includes("إصلاح ذاكرة Whisper القديمة قبل تشغيل المحرك"));
});

test("Whisper WASM stays isolated and never falls back to blocking the main thread", () => {
  assert.ok(freeModule.includes("تشغيل Whisper داخل Worker منفصل؛ لن يتم تشغيل WASM على الصفحة الرئيسية"));
  assert.ok(freeModule.includes("proxyWorker=true (isolated)"));
  assert.ok(!freeModule.includes("wasm.proxy=false"));
  assert.ok(freeModule.includes("تعذر تهيئة Whisper داخل Worker دون تجميد الصفحة"));
});

test("sherpa-onnx WASM is the primary English ASR with Whisper retained as fallback", () => {
  for (const token of [
    "sherpa-assets/",
    "modelType: \"transducer\"",
    "OfflineRecognizer",
    "sherpa-onnx-wasm-main-asr-small.js",
    "transcribeWithSherpa",
    "detectSpeechSegments",
    "timedSherpaChunks",
    "stopSherpaWorker",
    "locateFile: (path) => BASE + path",
    'new URL("sherpa-assets/", self.location.href)',
    "Whisper الاحتياطي",
    "loadSpeechModel()"
  ]) {
    assert.ok(freeModule.includes(token), "missing sherpa ASR integration: " + token);
  }
  assert.ok(freeModule.includes("export const sherpaWorkerScript = String.raw"));
  assert.ok(freeEntry.includes("wundr-ai/zipformer-small-librispeech-en-wasm"));
  assert.ok(freeEntry.includes("/sherpa-assets/"));
  assert.ok(freeEntry.includes('"Cross-Origin-Opener-Policy":"same-origin"'));
  assert.ok(freeEntry.includes('"Cross-Origin-Embedder-Policy":"require-corp"'));
  assert.ok(freeModule.includes('provider: "cpu"'));
  assert.ok(freeModule.includes("new Worker(workerUrl,{name:"));
  assert.ok(freeModule.includes('new URL("sherpa-worker.js?build=38-coop-coep",location.href)'));
  assert.ok(freeModule.includes("Sherpa WASM API لم يحمّل OfflineRecognizer."));
  assert.ok(freeModule.includes("activating Whisper fallback"));
  assert.ok(freeModule.includes("جارٍ التحويل تلقائيًا إلى Whisper كحل احتياطي"));
  assert.ok(freeModule.includes("tr=await loadSpeechModel()"));
});
