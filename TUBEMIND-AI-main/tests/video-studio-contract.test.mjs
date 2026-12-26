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

test("video export prefers real MP4 when natively supported and falls back to WebM", () => {
  for (const token of [
    'video/mp4;codecs=avc1.42E01E,mp4a.40.2',
    'video/mp4;codecs=avc1.640028,mp4a.40.2',
    'video/webm;codecs=vp9,opus',
    'function getExportMime()',
    'function refreshExportFormat()',
    'const isMp4=actualMime.toLowerCase().startsWith("video/mp4")',
    'tubemind-video."+ext',
    'MP4 (الأولوية)',
    'WebM — MP4 غير مدعوم في هذا المتصفح'
  ]) {
    assert.ok(freeModule.includes(token), "missing MP4/WebM export behavior: " + token);
    assert.ok(standalone.includes(token), "missing standalone MP4/WebM export behavior: " + token);
  }
  assert.ok(freeModule.includes('id="exportFormat"'));
  assert.ok(standalone.includes('id="exportFormat"'));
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
  for (const token of ["automatic-speech-recognition", "Xenova/whisper-tiny", "dtype:device===\"webgpu\"?\"fp16\":\"q8\"", "Xenova/nllb-200-distilled-600M", "Xenova/opus-mt-en-ar", 'dtype:"q8"', "translationModelKind=isEnglishArabic?\"opus-en-ar\":isArabicEnglish?\"opus-ar-en-fast\":\"nllb\"", "autoTranslateBtn", "speechLang", "autoTargetLang", "translated=generated"]) {
    assert.ok(freeModule.includes(token), "missing automatic translation feature: " + token);
  }
});

test("Arabic-to-English uses a dedicated optimized OPUS model instead of multilingual NLLB", () => {
  assert.ok(freeModule.includes('sourceCode==="arb_Arab"&&targetCode==="eng_Latn"'));
  assert.ok(freeModule.includes('"OptimaMT/ar-en"'));
  assert.ok(freeModule.includes('disable_quant_qdq:"1"'));
  assert.ok(freeModule.includes('translationModelKind==="opus-ar-en-fast"'));
  assert.ok(freeModule.includes('translationModelKind==="opus-en-ar"||translationModelKind==="opus-ar-en-fast"?await translationPipeline(sourceText):'));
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

test("Moonshine Tiny runs English ASR in a dedicated worker with explicit ready and result messages", () => {
  for (const token of [
    "onnx-community/moonshine-tiny-ONNX",
    "automatic-speech-recognition",
    "wasm.proxy = false",
    'send("model-ready"',
    'send("inference-start"',
    'send("result"',
    "await pipe(samples)",
    "transcribeWithMoonshine",
    "detectSpeechSegments",
    "timedSherpaChunks",
    'new URL("moonshine-worker.js?build=1",location.href)',
    'type:"module"',
    "Moonshine: بدأ تحليل الصوت فعليًا"
  ]) {
    assert.ok(freeModule.includes(token), "missing Moonshine ASR integration: " + token);
  }
  assert.ok(freeEntry.includes("moonshineWorkerScript"));
  assert.ok(freeEntry.includes("/moonshine-worker.js"));
  assert.ok(freeModule.includes("Whisper متعدد اللغات"));
  assert.ok(freeModule.includes("تعذر التعرف على الكلام باستخدام Moonshine"));
});
