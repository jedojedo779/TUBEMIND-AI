import test from "node:test";
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";

const root = new URL("../", import.meta.url);
const index = await readFile(new URL("cloud/neon-function/index.mjs", root), "utf8");
const service = await readFile(new URL("cloud/neon-function/video-studio.js", root), "utf8");
const page = await readFile(new URL("../../video-studio/index.html", import.meta.url), "utf8");

test("Neon function wires authenticated video studio routes", () => {
  assert.ok(index.includes("createVideoStudioService"));
  assert.ok(index.includes('path==="/video-studio"'));
  assert.ok(index.includes("studioUploadContent"));
  assert.ok(index.includes("studioMedia"));
  assert.ok(index.includes('path==="/legacy"'));
  assert.ok(index.includes("videoStudio.poll(item.id)"));
  assert.ok(index.includes('["POST","PUT"]'));
});

test("video-to-video provider and output resolutions are configured", () => {
  assert.ok(service.includes("kling/v4/video-to-video/edit"));
  assert.ok(service.includes('resolution:q.quality==="4k"?"4k":"1080p"'));
  assert.ok(service.includes("keep_audio:true"));
  assert.ok(service.includes("status=\'submitting\'"));
  assert.ok(service.includes("output.mp4"));
});

test("provider constraints and explicit cost confirmation are enforced", () => {
  assert.ok(service.includes("duration<3||duration>30.05"));
  assert.ok(service.includes("width<700||height<700"));
  assert.ok(service.includes("300*1024*1024"));
  assert.ok(service.includes("0.141"));
  assert.ok(service.includes("0.329"));
  assert.ok(service.includes("Number(accepted)-q.total"));
});

test("subtitle modes, timestamped transcription, and selected-language translation exist", () => {
  for (const mode of ["both", "original", "translated", "off"]) assert.ok(service.includes('"'+mode+'"'));
  assert.ok(service.includes("fal-ai/wizper"));
  assert.ok(service.includes("timestamp"));
  assert.ok(service.includes("subtitle_translator"));
  assert.ok(service.includes("target_language"));
});

test("studio interface exposes upload, styles, resolution, language and hide controls", () => {
  for (const label of ["Anime", "3D Animation", "Cartoon", "Cinematic", "Realistic", "4K Native"]) assert.ok(page.includes(label));
  assert.ok(page.includes("showSubs"));
  assert.ok(page.includes("tubemindVideoStudioJob"));
  assert.ok(page.includes("targetLang"));
  assert.ok(page.includes("تنزيل الترجمة VTT"));
  assert.ok(!page.includes("FAL_KEY"));
  assert.ok(!page.includes("CLOUDFLARE_API_TOKEN"));
});
