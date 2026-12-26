export const moonshineWorkerScript = String.raw`"use strict";
const MODEL_MODULE = "https://cdn.jsdelivr.net/npm/@huggingface/transformers@3.8.1";
const MODEL_ID = "onnx-community/moonshine-tiny-ONNX";
let transcriber = null;
let loading = null;
let busy = false;
function send(type, extra = {}) { self.postMessage({ type, ...extra }); }
async function loadModel() {
  if (transcriber) return transcriber;
  if (loading) return loading;
  loading = (async () => {
    let stage = "تحميل مكتبة Transformers.js";
    try {
      send("progress", { status: "تحميل مكتبة التعرف Moonshine…" });
      const tr = await import(MODEL_MODULE);
      stage = "إعداد ONNX داخل عامل مستقل";
      const wasm = tr.env?.backends?.onnx?.wasm;
      if (!wasm) throw new Error("إعداد ONNX WASM غير متاح في هذا الإصدار.");
      wasm.numThreads = 1;
      wasm.proxy = false;
      stage = "تحميل نموذج Moonshine Tiny";
      send("progress", { status: "تحميل نموذج Moonshine Tiny (نسخة q8) من Hugging Face…" });
      transcriber = await tr.pipeline("automatic-speech-recognition", MODEL_ID, {
        dtype: "q8",
        progress_callback: (p) => {
          if (p && p.status) send("progress", {
            status: String(p.status) + (Number.isFinite(p.progress) ? " — " + Math.round(p.progress) + "%" : "")
          });
        }
      });
      send("model-ready", { model: MODEL_ID });
      return transcriber;
    } catch (error) {
      loading = null;
      throw new Error("فشل عند مرحلة " + stage + ": " + (error?.message || String(error)));
    }
  })();
  return loading;
}
self.onmessage = async (event) => {
  const m = event.data || {};
  if (m.type === "load") {
    try { await loadModel(); }
    catch (error) { send("fatal", { message: error?.message || String(error) }); }
    return;
  }
  if (m.type !== "transcribe") return;
  if (busy) { send("result", { id: m.id, error: "محرك Moonshine مشغول بمقطع آخر." }); return; }
  busy = true;
  let stage = "التحقق من عينات الصوت";
  try {
    const pipe = await loadModel();
    const samples = new Float32Array(m.audio);
    if (!samples.length) throw new Error("مقطع الصوت فارغ.");
    stage = "تحليل الكلام باستخدام Moonshine";
    send("inference-start", { id: m.id, samples: samples.length });
    const output = await pipe(samples);
    stage = "استخراج النص";
    const text = String(output?.text || "").trim();
    send("result", { id: m.id, text });
  } catch (error) {
    send("result", { id: m.id, error: "فشل عند مرحلة " + stage + ": " + (error?.message || String(error)) });
  } finally {
    busy = false;
  }
};
`;

export const sherpaWorkerScript = String.raw`"use strict";
const BASE = new URL("sherpa-assets/", self.location.href).href;
let recognizer = null;
var Module = {
  locateFile: (path) => BASE + path,
  setStatus: (status) => self.postMessage({ type: "progress", status: String(status || "") }),
  print: (message) => self.postMessage({ type: "log", message: String(message) }),
  printErr: (message) => self.postMessage({ type: "log", message: String(message) })
};
self.Module = Module;
Module.onRuntimeInitialized = () => {
  let stage = "فحص واجهة Sherpa";
  try {
    self.postMessage({ type: "progress", status: "تهيئة WASM (عزل المتصفح: " + String(self.crossOriginIsolated) + ")" });
    if (typeof OfflineRecognizer !== "function") {
      throw new Error("Sherpa WASM API لم يحمّل OfflineRecognizer.");
    }
    stage = "إنشاء نموذج التعرف";
    recognizer = new OfflineRecognizer({
      featConfig: { sampleRate: 16000, featureDim: 80 },
      modelConfig: {
        transducer: {
          encoder: "encoder.onnx",
          decoder: "decoder.onnx",
          joiner: "joiner.onnx"
        },
        modelType: "transducer",
        tokens: "tokens.txt",
        numThreads: 1,
        provider: "cpu",
        debug: 0
      },
      decodingMethod: "greedy_search",
      maxActivePaths: 4
    }, Module);
    self.postMessage({ type: "progress", status: "اكتمل إنشاء نموذج التعرف" });
    self.postMessage({ type: "ready" });
  } catch (error) {
    self.postMessage({ type: "fatal", message: "فشل عند مرحلة: " + stage + " — " + (error && error.message || String(error)) + (error && error.stack ? "\\n" + error.stack : "") });
  }
};
Module.onAbort = (error) => self.postMessage({ type: "fatal", message: "WASM abort: " + String(error) });
try {
  importScripts(BASE + "sherpa-onnx-asr.js", BASE + "sherpa-onnx-wasm-main-asr-small.js");
} catch (error) {
  self.postMessage({ type: "fatal", message: "تعذر تحميل ملفات sherpa-onnx: " + (error && error.message || String(error)) });
}
self.onmessage = (event) => {
  const message = event.data || {};
  if (message.type !== "transcribe") return;
  let stream = null;
  let stage = "التحقق من جاهزية النموذج";
  try {
    if (!recognizer) throw new Error("محرك sherpa-onnx لم يكتمل تجهيزه.");
    const samples = new Float32Array(message.audio);
    if (!samples.length) throw new Error("مقطع الصوت فارغ.");
    stage = "إنشاء مسار الصوت";
    stream = recognizer.createStream();
    stage = "تمرير عينات الصوت";
    stream.acceptWaveform(16000, samples);
    if (typeof stream.inputFinished === "function") {
      stage = "إنهاء إدخال الصوت";
      stream.inputFinished();
    }
    stage = "فك الكلام باستخدام النموذج";
    recognizer.decode(stream);
    stage = "استخراج النص";
    const result = recognizer.getResult(stream) || {};
    const text = String(result.text || "").trim();
    self.postMessage({ type: "result", id: message.id, text, tokens: result.tokens || [], timestamps: result.timestamps || [] });
  } catch (error) {
    self.postMessage({ type: "result", id: message.id, error: "فشل عند مرحلة: " + stage + " — " + (error && error.message || String(error)) + (error && error.stack ? "\\n" + error.stack : "") });
  } finally {
    if (stream) try { stream.free(); } catch (_) {}
  }
};
`;

export const videoStudioPage = String.raw`<!doctype html>
<html lang="ar" dir="rtl">
<head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>TUBEMIND AI — Free Video Studio</title>
<style>
:root{color-scheme:dark;--bg:#090d16;--panel:#121b2b;--line:#293951;--text:#f3f6ff;--muted:#9baac0;--accent:#8b7cff;--cyan:#52d6d0}
*{box-sizing:border-box}body{margin:0;background:radial-gradient(ellipse at 80% -15%,#28305a 0,transparent 42%),var(--bg);color:var(--text);font:15px/1.65 system-ui,Segoe UI,Tahoma,sans-serif}
header{display:flex;align-items:center;justify-content:space-between;padding:17px 5vw;border-bottom:1px solid var(--line);background:#0b1220cc;position:sticky;top:0;z-index:2;backdrop-filter:blur(14px)}
.brand{display:flex;gap:12px;align-items:center}.logo{width:42px;height:42px;border-radius:13px;background:linear-gradient(135deg,var(--accent),var(--cyan));display:grid;place-items:center;font-weight:900;color:#09111d;font-size:20px}
h1{font-size:18px;margin:0}.tag,.muted,small{font-size:12px;color:var(--muted)}main{max-width:1180px;margin:28px auto;padding:0 18px}.intro{margin-bottom:20px}.intro h2{font-size:clamp(25px,4vw,36px);line-height:1.2;margin:0 0 8px}.intro p{color:var(--muted);margin:0}
.layout{display:grid;grid-template-columns:minmax(0,1.1fr) minmax(310px,.9fr);gap:16px}.panel{background:linear-gradient(160deg,#172338,#101827);border:1px solid var(--line);border-radius:17px;padding:19px;margin-bottom:15px}.panel h3{font-size:17px;margin:0 0 13px}
.upload{display:block;border:1px dashed #61749a;border-radius:13px;padding:23px;text-align:center;background:#101a2a;cursor:pointer}.upload strong{display:block}input[type=file]{display:none}
input[type=text],select,textarea{width:100%;background:#0c1422;color:var(--text);border:1px solid var(--line);border-radius:9px;padding:10px;font:inherit}.field{margin:12px 0}label{display:block;color:#c4cde0;font-size:13px;margin-bottom:6px}.fields{display:grid;grid-template-columns:1fr 1fr;gap:10px}
.chips{display:flex;gap:7px;flex-wrap:wrap}.chip{background:#0c1422;border:1px solid var(--line);border-radius:9px;padding:8px 11px;cursor:pointer;color:#d8e0ef;font:inherit}.chip.active{border-color:var(--accent);background:#282348;color:white}
.preview{margin-top:12px;background:#05070c;border-radius:12px;overflow:hidden;min-height:180px;max-height:70vh;display:grid;place-items:center;position:relative;padding:8px}.preview canvas{display:block;width:auto;height:auto;max-width:100%;max-height:68vh;object-fit:contain}.preview video{display:none}.empty{color:var(--muted);padding:20px;text-align:center}
.row{display:flex;justify-content:space-between;gap:10px;align-items:center}.divider{height:1px;background:var(--line);margin:17px 0}.notice{border:1px solid #735e35;background:#292313;color:#f3d99b;border-radius:10px;padding:11px;margin-top:12px;font-size:12px}
.info{border:1px solid #315d64;background:#10282b;color:#b9eeee;border-radius:10px;padding:11px;margin-top:12px;font-size:12px}
.primary{width:100%;border:0;border-radius:11px;padding:12px;background:linear-gradient(100deg,var(--accent),#5c9bff);color:white;font:inherit;font-weight:800;cursor:pointer;margin-top:12px}.primary:disabled{opacity:.5;cursor:not-allowed}
.secondary{background:#293951;border:0;color:white;border-radius:8px;padding:9px 11px;cursor:pointer;font:inherit}.status{background:#0c1422;border:1px solid var(--line);padding:10px;border-radius:9px;margin-top:10px;white-space:pre-wrap}.hidden{display:none!important}.subtools{display:flex;gap:8px;flex-wrap:wrap;margin-top:10px}
@media(max-width:850px){.layout{grid-template-columns:1fr}}@media(max-width:520px){.fields{grid-template-columns:1fr}header{padding:14px}.panel{padding:14px}}
</style></head>
<body>
<header><div class="brand"><div class="logo">T</div><div><h1>TUBEMIND AI</h1><div class="tag">FREE LOCAL VIDEO STUDIO</div></div></div><div class="muted" id="connection">معالجة محلية داخل المتصفح</div></header>
<main><section class="intro"><h2>استوديو الفيديو المجاني</h2><p>أضف لمسات بصرية لفيديوك، حمّل الترجمة، وصدّر النتيجة مباشرة من جهازك.</p></section>
<div class="layout">
<section class="panel"><h3>١. الفيديو الأصلي</h3>
<div class="upload" id="videoDropZone"><strong>＋ اختر فيديو من جهازك</strong><small>MP4 / MOV / WebM وأي صيغة فيديو يدعمها المتصفح — لا يتم رفع الفيديو إلى أي خادم، والمعالجة محلية</small><div style="margin-top:12px"><button type="button" class="secondary" id="chooseVideoBtn">استعراض ملفات الجهاز</button></div><small id="filePickHint" aria-live="polite">اضغط الزر لاختيار ملف، أو اسحب الفيديو وأفلته هنا</small></div>
<input id="videoFile" type="file" accept="video/*,.mp4,.mov,.webm,.m4v,.mkv" style="position:absolute;width:1px;height:1px;opacity:0;pointer-events:none">
<div class="preview"><div class="empty" id="empty">ستظهر معاينة الفيديو هنا</div><video id="sourceVideo" playsinline crossorigin="anonymous"></video><canvas id="previewCanvas"></canvas></div>
<div class="row" style="margin-top:10px"><button class="secondary" id="playBtn" disabled>تشغيل / إيقاف</button><span class="muted" id="videoMeta">لم يتم اختيار فيديو</span></div>
<div class="divider"></div><h3>٢. اختر التأثير</h3>
<div class="chips" id="styles">
<button class="chip active" data-style="anime">Anime</button><button class="chip" data-style="3d">3D</button><button class="chip" data-style="cartoon">Cartoon</button><button class="chip" data-style="cinematic">سينمائي</button><button class="chip" data-style="realistic">واقعي محسّن</button><button class="chip" data-style="original">بدون تأثير</button></div>
<div class="fields"><div class="field"><label for="resolution">دقة التصدير</label><select id="resolution"><option value="source">الأبعاد الأصلية كما هي</option><option value="1080">1080p (1920 على الضلع الأطول)</option><option value="2160">4K (3840 على الضلع الأطول)</option></select></div><div class="field"><label for="strength">قوة التأثير</label><select id="strength"><option value="soft">خفيف</option><option value="medium" selected>متوسط</option><option value="strong">قوي</option></select></div></div>
<div class="field"><label for="extra">ملاحظات إضافية (للتنظيم فقط)</label><input id="extra" type="text" placeholder="مثال: ألوان دافئة وتباين أعلى"></div>
<div class="notice">التأثيرات هنا فلاتر بصرية محلية وليست إعادة توليد للفيديو بالذكاء الاصطناعي. خيار 4K يرفع دقة الإخراج وقد لا يضيف تفاصيل حقيقية.</div>
</section>
<section class="panel"><h3>٣. الترجمة على الفيديو</h3>
<div class="field"><label for="originalSubs">ملف الترجمة الأصلية (SRT أو VTT)</label><label class="upload" for="originalSubs">＋ تحميل ملف الترجمة الأصلية</label><input id="originalSubs" type="file" accept=".srt,.vtt,text/vtt"></div>
<div class="field"><label for="translatedSubs">ملف الترجمة المترجمة (SRT أو VTT)</label><label class="upload" for="translatedSubs">＋ تحميل ملف الترجمة المترجمة</label><input id="translatedSubs" type="file" accept=".srt,.vtt,text/vtt"></div>
<div class="fields"><div class="field"><label for="subtitleMode">عرض الترجمة</label><select id="subtitleMode"><option value="both">الأصلية + المترجمة</option><option value="original">الأصلية فقط</option><option value="translated">المترجمة فقط</option><option value="off">بدون ترجمة</option></select></div><div class="field"><label for="subtitleSize">حجم الخط</label><select id="subtitleSize"><option value="18">صغير</option><option value="24" selected>متوسط</option><option value="32">كبير</option></select></div></div>
<div class="fields"><div class="field"><label for="subtitleColor">لون الترجمة</label><select id="subtitleColor"><option value="#ffffff">أبيض</option><option value="#ffe66d">أصفر</option><option value="#8deaff">سماوي</option></select></div><div class="field"><label for="subtitleLang">لغة الملف المترجم</label><select id="subtitleLang"><option value="ar">العربية</option><option value="en">الإنجليزية</option><option value="fr">الفرنسية</option><option value="es">الإسبانية</option><option value="de">الألمانية</option><option value="tr">التركية</option><option value="ja">اليابانية</option><option value="other">لغة أخرى</option></select></div></div>
<div class="subtools"><button class="secondary" id="toggleSubs">إخفاء / إظهار الترجمة</button><button class="secondary" id="clearSubs">مسح ملفات الترجمة</button></div>
<div class="divider"></div><h3>الترجمة التلقائية بالذكاء الاصطناعي المحلي</h3>
<div class="fields"><div class="field"><label for="speechLang">لغة الكلام في الفيديو</label><select id="speechLang"><option value="auto">اكتشاف تلقائي (الإنجليزية أولًا)</option><option value="arb_Arab">العربية</option><option value="eng_Latn" selected>الإنجليزية</option><option value="fra_Latn">الفرنسية</option><option value="spa_Latn">الإسبانية</option><option value="deu_Latn">الألمانية</option><option value="tur_Latn">التركية</option><option value="jpn_Jpan">اليابانية</option></select></div><div class="field"><label for="autoTargetLang">ترجمة الكلام إلى</label><select id="autoTargetLang"><option value="arb_Arab">العربية</option><option value="eng_Latn">الإنجليزية</option><option value="fra_Latn">الفرنسية</option><option value="spa_Latn">الإسبانية</option><option value="deu_Latn">الألمانية</option><option value="tur_Latn">التركية</option><option value="jpn_Jpan">اليابانية</option></select></div></div>
<button class="primary" id="autoTranslateBtn" disabled>إنشاء الترجمة تلقائيًا</button>
<div class="status" id="autoStatus" role="status" aria-live="polite">اختر فيديو، ثم اضغط على زر إنشاء الترجمة التلقائية. ستظهر خطوات التنفيذ هنا.</div>
<div class="field"><label>النص الذي تم التعرف عليه من صوت الفيديو</label><textarea id="recognizedText" rows="3" readonly placeholder="سيظهر هنا الكلام الذي يسمعه النموذج من الفيديو."></textarea></div>
<div class="field"><label>الترجمة الناتجة</label><textarea id="generatedText" rows="3" readonly placeholder="ستظهر هنا الترجمة قبل عرضها على الفيديو."></textarea></div>
<div class="info">يعالج المتصفح الصوت محليًا بعد تنزيل النماذج المجانية لأول مرة. يستخدم Moonshine Tiny للتعرف على الكلام الإنجليزي داخل عامل مستقل، ويستخدم Whisper متعدد اللغات للغات الأخرى. لا يتم رفع ملف الفيديو إلى خادم.</div>
<div class="divider"></div><h3>٤. تصدير الفيديو</h3>
<div class="row"><span class="muted">صيغة التصدير</span><b id="exportFormat">MP4 إن كان مدعومًا، وإلا WebM</b></div><div class="row"><span class="muted">الصوت الأصلي</span><b>يُحافظ عليه عند دعم المتصفح</b></div>
<button class="primary" id="exportBtn" disabled>تصدير الفيديو على جهازي</button><div class="status" id="status">اختر فيديو للبدء. لا تحتاج إلى حساب أو مفاتيح API أو بطاقة بنكية.</div>
<div id="result" class="hidden"><h3>الفيديو الناتج</h3><video id="outputVideo" controls playsinline style="width:100%;border-radius:12px"></video><div class="subtools"><a id="downloadLink" class="secondary" download="tubemind-video.mp4" style="text-decoration:none">تنزيل الفيديو</a></div></div>
</section></div></main>
<script>
(()=> {
const $=id=>document.getElementById(id),video=$("sourceVideo"),canvas=$("previewCanvas"),ctx=canvas.getContext("2d"),preview=$("previewCanvas").getContext("2d");
let file=null,style="anime",original=[],translated=[],showSubs=true,raf=0,recording=false,outputUrl="";
const styles={
 anime:{filter:"saturate(1.55) contrast(1.18) brightness(1.04)",pixel:.78},
 "3d":{filter:"saturate(1.28) contrast(1.12) brightness(1.03)",pixel:1},
 cartoon:{filter:"saturate(1.85) contrast(1.42)",pixel:.58},
 cinematic:{filter:"saturate(.82) contrast(1.28) brightness(.96)",pixel:1},
 realistic:{filter:"saturate(1.08) contrast(1.08) brightness(1.02)",pixel:1},
 original:{filter:"none",pixel:1}
};
function parseSubs(text){
 const clean=text.replace(/^\uFEFF/,"").replace(/\r/g,"").replace(/^WEBVTT[^\n]*\n/,"");
 return clean.split(/\n\s*\n/).map(block=>{const lines=block.trim().split("\n"),ti=lines.findIndex(x=>x.includes("-->"));if(ti<0)return null;const m=lines[ti].match(/(\d{1,2}:)?(\d{2}):(\d{2})[,.](\d{3})\s*-->\s*(\d{1,2}:)?(\d{2}):(\d{2})[,.](\d{3})/);if(!m)return null;const sec=(h,min,ss,ms)=>(Number(h||0)*3600+Number(min)*60+Number(ss)+Number(ms)/1000);return{start:sec(m[1]?.slice(0,-1),m[2],m[3],m[4]),end:sec(m[5]?.slice(0,-1),m[6],m[7],m[8]),text:lines.slice(ti+1).join(" ").replace(/<[^>]*>/g,"").trim()};}).filter(x=>x&&x.text&&x.end>x.start);
}
async function readSub(fileInput,target){const f=fileInput.files?.[0];if(!f){if(target==="original")original=[];else translated=[];return;}const parsed=parseSubs(await f.text());if(target==="original")original=parsed;else translated=parsed;$("status").textContent="تم تحميل "+parsed.length+" مقطع ترجمة.";}
function effectFilter(){
 const presets={anime:[1.55,1.18,1.04],"3d":[1.28,1.12,1.03],cartoon:[1.85,1.42,1],cinematic:[.82,1.28,.96],realistic:[1.08,1.08,1.02],original:[1,1,1]};
 const base=presets[style]||presets.original,k={soft:.55,medium:1,strong:1.4}[$("strength").value]||1;
 return "saturate("+Math.max(.1,1+(base[0]-1)*k)+") contrast("+Math.max(.1,1+(base[1]-1)*k)+") brightness("+Math.max(.1,1+(base[2]-1)*k)+")";
}
function activeLines(){
 const t=video.currentTime||0,mode=$("subtitleMode").value,items=[];
 if(showSubs&&["both","original"].includes(mode))items.push(...original.filter(x=>t>=x.start&&t<=x.end).map(x=>x.text));
 if(showSubs&&["both","translated"].includes(mode))items.push(...translated.filter(x=>t>=x.start&&t<=x.end).map(x=>x.text));
 return items.slice(0,2);
}
function draw(target,withEffects=true){
 if(!video.videoWidth||!video.videoHeight)return;
 const w=target.canvas.width,h=target.canvas.height,eff=styles[style]||styles.original;
 const strength={soft:.65,medium:1,strong:1.4}[$("strength").value]||1;
 const scale=Math.min(w/video.videoWidth,h/video.videoHeight),dw=video.videoWidth*scale,dh=video.videoHeight*scale,dx=(w-dw)/2,dy=(h-dh)/2;
 target.save();target.clearRect(0,0,w,h);
 const isStylized=withEffects&&["anime","cartoon","3d"].includes(style);
 if(isStylized){
  const factor=(style==="anime"?.52:style==="cartoon"?.38:.72)*(strength>1?.9:strength<.8?1.12:1);
  const sw=Math.max(2,Math.round(dw*factor)),sh=Math.max(2,Math.round(dh*factor));
  const tmp=document.createElement("canvas");tmp.width=sw;tmp.height=sh;
  const tc=tmp.getContext("2d",{willReadFrequently:true});
  tc.filter=style==="3d"?"saturate(1.22) contrast(1.16)":"saturate(1.2) contrast(1.08)";
  tc.drawImage(video,0,0,sw,sh);
  if(style!=="3d"){
   const frame=tc.getImageData(0,0,sw,sh),p=frame.data;
   const levels=style==="anime"?Math.max(3,Math.round(7-strength*2)):Math.max(4,Math.round(8-strength*2)),step=255/(levels-1);
   const lum=new Float32Array(sw*sh);
   for(let i=0,j=0;i<p.length;i+=4,j++){
    const r=p[i],g=p[i+1],b=p[i+2];lum[j]=.2126*r+.7152*g+.0722*b;
    const boost=style==="anime"?1.05:1;
    p[i]=Math.min(255,Math.round(Math.min(255,r*boost)/step)*step);
    p[i+1]=Math.min(255,Math.round(Math.min(255,g*boost)/step)*step);
    p[i+2]=Math.min(255,Math.round(Math.min(255,b*boost)/step)*step);
   }
   const edgeLimit=(style==="anime"?24:30)*(0.7+strength*.3);
   for(let y=1;y<sh-1;y++)for(let x=1;x<sw-1;x++){
    const j=y*sw+x,edge=Math.abs(lum[j-1]-lum[j+1])+Math.abs(lum[j-sw]-lum[j+sw]);
    if(edge>edgeLimit){const k=j*4;p[k]*=.22;p[k+1]*=.22;p[k+2]*=.24;}
   }
   tc.putImageData(frame,0,0);
  }else{
   tc.globalAlpha=.2;tc.globalCompositeOperation="screen";
   const glow=tc.createLinearGradient(0,0,sw,sh);glow.addColorStop(0,"rgba(255,255,255,.32)");glow.addColorStop(.5,"rgba(80,130,255,.05)");glow.addColorStop(1,"rgba(0,0,0,.24)");
   tc.fillStyle=glow;tc.fillRect(0,0,sw,sh);tc.globalAlpha=1;tc.globalCompositeOperation="source-over";
  }
  target.imageSmoothingEnabled=false;target.drawImage(tmp,dx,dy,dw,dh);target.imageSmoothingEnabled=true;
 }else{
  const filter=withEffects?effectFilter():"none";target.filter=filter;
  target.drawImage(video,dx,dy,dw,dh);target.filter="none";
  if(withEffects&&style==="3d"){
   const shade=target.createLinearGradient(dx,dy,dx+dw,dy+dh);shade.addColorStop(0,"rgba(255,255,255,.13)");shade.addColorStop(.48,"rgba(30,70,130,.02)");shade.addColorStop(1,"rgba(0,0,0,.16)");
   target.fillStyle=shade;target.fillRect(dx,dy,dw,dh);
  }
 }
 const lines=activeLines();if(lines.length){const size=Number($("subtitleSize").value),color=$("subtitleColor").value;target.font="700 "+size+"px system-ui, sans-serif";target.textAlign="center";target.textBaseline="bottom";const gap=size*.45;let y=h-Math.max(24,h*.055);for(let i=lines.length-1;i>=0;i--){const txt=lines[i],max=w*.88;let out=txt;while(target.measureText(out).width>max&&out.length>4)out=out.slice(0,-2)+"…";const tw=target.measureText(out).width+28,th=size*1.55,x=(w-tw)/2;target.fillStyle="rgba(0,0,0,.72)";target.fillRect(x,y-th+5,tw,th);target.fillStyle=color;target.shadowColor="#000";target.shadowBlur=2;target.fillText(out,w/2,y-4);target.shadowBlur=0;y-=th+gap;}}
 target.restore();
}
function dimensions(){
 const srcW=video.videoWidth,srcH=video.videoHeight,choice=$("resolution").value;
 if(choice==="source")return{w:srcW,h:srcH};
 const longSide=choice==="1080"?1920:3840,scale=longSide/Math.max(srcW,srcH);
 return{w:Math.max(2,Math.round(srcW*scale)),h:Math.max(2,Math.round(srcH*scale))};
}
function loop(){if(video.readyState>=2){draw(ctx,true);}raf=requestAnimationFrame(loop);}
function update(){if(!file)return;draw(ctx,true);}
$("styles").addEventListener("click",e=>{const b=e.target.closest("[data-style]");if(!b)return;style=b.dataset.style;document.querySelectorAll("#styles .chip").forEach(x=>x.classList.toggle("active",x===b));update();});
function acceptVideo(selected){
 if(!selected)return;
 if(!selected.type.startsWith("video/")&&!/\\.(mp4|mov|webm|m4v|mkv|avi)$/i.test(selected.name||"")){
  previewStatus("الملف المحدد لا يبدو ملف فيديو. اختر ملف فيديو بصيغة مدعومة.");return;
 }
 file=selected;
 if(outputUrl){URL.revokeObjectURL(outputUrl);outputUrl="";}
 const localUrl=URL.createObjectURL(selected);
 video.pause();video.removeAttribute("src");video.load();video.src=localUrl;video.load();
 $("empty").classList.add("hidden");
 $("videoMeta").textContent="جارٍ تحميل الفيديو…";
 $("filePickHint").textContent="تم اختيار: "+selected.name;
 previewStatus("تم اختيار الفيديو من جهازك. جارٍ تجهيز المعاينة محليًا…");
 $("playBtn").disabled=false;
}
$("chooseVideoBtn").addEventListener("click",()=>{$("videoFile").click();});
$("videoDropZone").addEventListener("click",e=>{if(e.target.closest("button"))return;$("videoFile").click();});
$("videoFile").addEventListener("change",()=>{const selected=$("videoFile").files?.[0];acceptVideo(selected);});
["dragenter","dragover"].forEach(type=>$("videoDropZone").addEventListener(type,e=>{e.preventDefault();e.stopPropagation();$("videoDropZone").style.borderColor="var(--accent)";}));
["dragleave","drop"].forEach(type=>$("videoDropZone").addEventListener(type,e=>{e.preventDefault();e.stopPropagation();$("videoDropZone").style.borderColor="";}));
$("videoDropZone").addEventListener("drop",e=>{const selected=e.dataTransfer?.files?.[0];acceptVideo(selected);});
function previewStatus(message){$("status").textContent=message;const inline=$("autoStatus");if(inline)inline.textContent=message;}
function mediaError(){const e=video.error;const details=e?("رمز الخطأ "+e.code+(e.message?" — "+e.message:"")):"تعذر فك ترميز الفيديو";previewStatus("تعذر تشغيل الفيديو داخل المتصفح: "+details+". جرّب حفظه بصيغة MP4 بترميز H.264 ثم أعد اختياره.");}
video.addEventListener("loadedmetadata",()=>{const w=video.videoWidth,h=video.videoHeight;canvas.width=w;canvas.height=h;document.querySelector(".preview").style.aspectRatio=w+"/"+h;$("videoMeta").textContent=w+"×"+h+" • "+(w>h?"أفقي":h>w?"رأسي":"مربع")+" • "+Math.round(video.duration)+" ثانية";$("playBtn").disabled=false;$("exportBtn").disabled=false;$("autoTranslateBtn").disabled=false;$("empty").classList.add("hidden");cancelAnimationFrame(raf);loop();previewStatus("تمت قراءة بيانات الفيديو. جارٍ تجهيز المعاينة…");});
video.addEventListener("loadeddata",()=>{try{draw(ctx,true);previewStatus("الفيديو جاهز للمعاينة.");}catch(e){mediaError();}});
video.addEventListener("canplay",()=>{try{draw(ctx,true);}catch(e){mediaError();}});
video.addEventListener("playing",()=>previewStatus("الفيديو يعمل — المعاينة مباشرة على جهازك."));
video.addEventListener("waiting",()=>previewStatus("المتصفح يجهّز إطارات الفيديو…"));
video.addEventListener("error",mediaError);
$("playBtn").onclick=async()=>{if(video.paused){try{await video.play();}catch(e){previewStatus("المتصفح رفض تشغيل الفيديو: "+(e?.message||"خطأ غير معروف")+". قد يكون ترميز الملف غير مدعوم.");}}else video.pause();};
["resolution","strength","subtitleMode","subtitleSize","subtitleColor"].forEach(id=>$(id).addEventListener("change",update));
$("originalSubs").addEventListener("change",()=>readSub($("originalSubs"),"original").then(update));
$("translatedSubs").addEventListener("change",()=>readSub($("translatedSubs"),"translated").then(update));
$("toggleSubs").onclick=()=>{showSubs=!showSubs;$("toggleSubs").textContent=showSubs?"إخفاء الترجمة":"إظهار الترجمة";update();};
$("clearSubs").onclick=()=>{original=[];translated=[];$("originalSubs").value="";$("translatedSubs").value="";update();};
function getExportMime(){
 if(typeof MediaRecorder==="undefined")return null;
 const candidates=[
  {mime:"video/mp4;codecs=avc1.42E01E,mp4a.40.2",ext:"mp4",label:"MP4"},
  {mime:"video/mp4;codecs=avc1.640028,mp4a.40.2",ext:"mp4",label:"MP4"},
  {mime:"video/mp4",ext:"mp4",label:"MP4"},
  {mime:"video/webm;codecs=vp9,opus",ext:"webm",label:"WebM"},
  {mime:"video/webm;codecs=vp8,opus",ext:"webm",label:"WebM"},
  {mime:"video/webm",ext:"webm",label:"WebM"}
 ];
 return candidates.find(x=>MediaRecorder.isTypeSupported(x.mime))||null;
}
function refreshExportFormat(){
 const format=getExportMime();
 const el=$("exportFormat");
 if(el)el.textContent=format?(format.ext==="mp4"?"MP4 (الأولوية) — مدعوم":"WebM — MP4 غير مدعوم في هذا المتصفح"):"لا يوجد ترميز فيديو مدعوم";
}
refreshExportFormat();
$("exportBtn").onclick=async()=>{
 if(!file||recording)return;const d=dimensions();if(d.w<2||d.h<2)return;
 const format=getExportMime();
 if(!format){$("status").textContent="هذا المتصفح لا يوفر ترميز MP4 أو WebM عبر MediaRecorder. جرّب Edge أو Chrome محدثًا.";return;}
 const out=document.createElement("canvas");out.width=d.w;out.height=d.h;const octx=out.getContext("2d");
 const stream=out.captureStream(30),media=video.captureStream?video.captureStream():null;
 if(media){for(const track of media.getAudioTracks())stream.addTrack(track);}
 const chunks=[];let recorder;try{recorder=new MediaRecorder(stream,{mimeType:format.mime,videoBitsPerSecond:d.w>=3840?18000000:d.w>=1920?9000000:4500000});}catch(e){stream.getTracks().forEach(t=>t.stop());$("status").textContent="تعذر بدء تصدير "+format.label+": "+e.message;return;}
 recording=true;$("exportBtn").disabled=true;$("status").textContent="جارٍ تصدير الفيديو بصيغة "+format.label+" محليًا… اترك الصفحة مفتوحة حتى ينتهي.";
 let drawId=0;const render=()=>{if(video.readyState>=2)draw(octx,true);if(recording)drawId=requestAnimationFrame(render);};
 recorder.ondataavailable=e=>{if(e.data.size)chunks.push(e.data);};
 recorder.onerror=e=>{cancelAnimationFrame(drawId);recording=false;stream.getTracks().forEach(t=>t.stop());$("status").textContent="حدث خطأ أثناء تصدير الفيديو."; $("exportBtn").disabled=false;};
 recorder.onstop=()=>{
  cancelAnimationFrame(drawId);recording=false;stream.getTracks().forEach(t=>t.stop());
  if(outputUrl)URL.revokeObjectURL(outputUrl);
  const actualMime=recorder.mimeType||format.mime;
  const isMp4=actualMime.toLowerCase().startsWith("video/mp4");
  const ext=isMp4?"mp4":"webm",label=isMp4?"MP4":"WebM";
  const blob=new Blob(chunks,{type:actualMime});outputUrl=URL.createObjectURL(blob);
  $("outputVideo").src=outputUrl;$("downloadLink").href=outputUrl;
  $("downloadLink").download="tubemind-video."+ext;
  $("downloadLink").textContent="تنزيل "+label;
  $("result").classList.remove("hidden");
  $("status").textContent="اكتمل التصدير بصيغة "+label+". حجم الملف: "+(blob.size/1024/1024).toFixed(1)+" MB";
  $("exportBtn").disabled=false;
 };
 try{
  video.pause();video.currentTime=0;await new Promise(resolve=>{if(video.readyState>=2)resolve();else video.addEventListener("seeked",resolve,{once:true});});
  await video.play();render();recorder.start(1000);
  video.onended=()=>{if(recorder.state!=="inactive")recorder.stop();video.onended=null;};
 }catch(e){
  recording=false;$("exportBtn").disabled=false;stream.getTracks().forEach(t=>t.stop());
  if(recorder.state!=="inactive")try{recorder.stop();}catch(_){}
  $("status").textContent="تعذر تشغيل الفيديو للتصدير: "+e.message;
 }
};

let autoBusy=false,asrPipeline=null,asrBackend="none",translationPipeline=null,translationModelKind="nllb";
const MODEL_MODULE="https://cdn.jsdelivr.net/npm/@huggingface/transformers@3.8.1";
async function yieldToUI(){await new Promise(resolve=>requestAnimationFrame(()=>setTimeout(resolve,0)));}
async function makeAsrPipeline(tr,device){
 const engine=device==="webgpu"?"WebGPU":"WASM/CPU";
 previewStatus("تحميل Whisper على "+engine+"…");await yieldToUI();
 const createPipeline=tr.pipeline("automatic-speech-recognition","Xenova/whisper-tiny",{
  device,
  // Quantized weights reduce browser memory use and speed up WASM initialization.
  // WebGPU uses fp16; the CPU/WASM path uses q8.
  dtype:device==="webgpu"?"fp16":"q8",
  progress_callback:p=>{
   if(p.status&&p.status!=="done")previewStatus("تحميل Whisper ("+device+"): "+p.status+(Number.isFinite(p.progress)?" — "+Math.round(p.progress)+"%":""));
   if(p.status==="done")previewStatus("اكتمل تنزيل ملفات Whisper. جارٍ تهيئة محرك "+engine+"…");
  }
 });
 let watchdog;
 try{
  return await Promise.race([createPipeline,new Promise((_,reject)=>{watchdog=setTimeout(()=>reject(new Error("انتهت مهلة تهيئة "+engine+" بعد 120 ثانية. لم يبدأ Whisper. تحقق من تحميل ملفات ONNX/WASM أو جرّب متصفح Chrome/Edge محدثًا.")),120000);})]);
 }finally{clearTimeout(watchdog);}
}
async function loadTransformersModule(){
 if(!window.__tubemindTransformers)window.__tubemindTransformers=import(MODEL_MODULE);
 const tr=await window.__tubemindTransformers;
 // Transformers.js can remain stuck while creating an ONNX session when its
 // Cache Storage contains stale/corrupt model files. Clear that cache once for
 // this app version before the first ASR initialization, then let it repopulate.
 try{
  const marker="tubemind-whisper-cache-reset-v1";
  if(!localStorage.getItem(marker)){
   previewStatus("إصلاح ذاكرة Whisper القديمة قبل تشغيل المحرك…");await yieldToUI();
   if(window.caches){
    const names=await window.caches.keys();
    const stale=names.filter(name=>name==="transformers-cache"||name.startsWith("transformers-cache-"));
    await Promise.all(stale.map(name=>window.caches.delete(name)));
   }
   localStorage.setItem(marker,"1");
   previewStatus("تم تنظيف ذاكرة النموذج القديمة. جارٍ تجهيز Whisper من جديد…");await yieldToUI();
  }
 }catch(cacheError){
  console.warn("Could not reset Transformers.js browser cache; continuing with normal initialization",cacheError);
 }
 return tr;
}
async function loadSpeechModel(){
 previewStatus("المرحلة 1/5: تجهيز مكتبة الذكاء الاصطناعي…");await yieldToUI();
 const tr=await loadTransformersModule();
 if(!asrPipeline){
  let webgpuError=null;
  if(navigator.gpu){
   try{asrPipeline=await makeAsrPipeline(tr,"webgpu");asrBackend="webgpu";}
   catch(e){webgpuError=e;console.warn("WebGPU Whisper unavailable; falling back to WASM",e);asrPipeline=null;}
  }
  if(!asrPipeline){
   const wasm=tr.env?.backends?.onnx?.wasm;
   if(!wasm)throw new Error("إصدار مكتبة Transformers لا يتيح إعداد محرك WASM المطلوب.");
   // Use the ONNX Runtime version bundled with Transformers.js v3.
   // Keep the UI responsive by running ONNX work in its proxy Web Worker.
   // Do not override wasmPaths: the library selects matching CDN assets itself.
   wasm.numThreads=1;
   wasm.proxy=true;
   if("initTimeout" in wasm)wasm.initTimeout=90000;
   previewStatus("تهيئة محرك WASM/CPU داخل عامل منفصل لحماية الصفحة من التجمّد…");await yieldToUI();
   try{
    // Keep ONNX in its proxy Worker. Falling back to direct WASM can block
    // the browser's main thread and prevent the watchdog/UI from reporting errors.
    previewStatus("تشغيل Whisper داخل Worker منفصل؛ لن يتم تشغيل WASM على الصفحة الرئيسية…");await yieldToUI();
    try{
     asrPipeline=await makeAsrPipeline(tr,"wasm");asrBackend="wasm-worker";
    }catch(workerError){
     asrPipeline=null;
     const details=[
      "proxyWorker=true (isolated)",
      "threads="+String(wasm.numThreads),
      "crossOriginIsolated="+String(window.crossOriginIsolated),
      "hardwareConcurrency="+String(navigator.hardwareConcurrency||"unknown")
     ].join(", ");
     throw new Error("تعذر تهيئة Whisper داخل Worker دون تجميد الصفحة: "+(workerError?.message||String(workerError))+" | تشخيص: "+details+(webgpuError?" | سبب تعذر WebGPU: "+(webgpuError.message||webgpuError):""));
    }
   }catch(e){
    if(e?.message?.includes("فشل تشغيل Whisper في المسارين"))throw e;
    const details=[
     "proxyWorker="+String(wasm.proxy),
     "threads="+String(wasm.numThreads),
     "crossOriginIsolated="+String(window.crossOriginIsolated),
     "hardwareConcurrency="+String(navigator.hardwareConcurrency||"unknown")
    ].join(", ");
    throw new Error("تعذر تهيئة Whisper على WASM/CPU: "+(e?.message||String(e))+" | تشخيص: "+details+(webgpuError?" | سبب تعذر WebGPU: "+(webgpuError.message||webgpuError):""));
   }
  }
 }
 if(typeof asrPipeline!=="function")throw new Error("اكتملت محاولة تحميل الملفات لكن Transformers.js لم يُرجع محرك Whisper صالحًا.");
 previewStatus("تم تجهيز Whisper باستخدام "+asrBackend+" (أوزان "+(asrBackend==="webgpu"?"FP16":"INT8/Q8")+"). جارٍ بدء تحليل الصوت…");await yieldToUI();
 return tr;
}
async function transcribeWithFallback(tr,audio,options){
 if(!asrPipeline)throw new Error("محرك التعرف على الكلام غير جاهز.");
 try{return await asrPipeline(audio,options);}
 catch(firstError){
  if(asrBackend!=="webgpu")throw firstError;
  console.warn("WebGPU inference failed; retrying with WASM",firstError);
  previewStatus("تعثر تحليل الصوت على WebGPU؛ إعادة تشغيل Whisper باستخدام WASM/CPU…");await yieldToUI();
  asrPipeline=null;asrBackend="none";
  asrPipeline=await makeAsrPipeline(tr,"wasm");asrBackend="wasm";
  return await asrPipeline(audio,options);
 }
}
async function loadTranslationModel(tr,sourceCode,targetCode){
  if(translationPipeline)return;
  // English-to-Arabic uses a dedicated Marian checkpoint rather than the
  // very large multilingual NLLB model.
  const isEnglishArabic=sourceCode==="eng_Latn"&&targetCode==="arb_Arab";
  const isArabicEnglish=sourceCode==="arb_Arab"&&targetCode==="eng_Latn";
  const modelId=isEnglishArabic?"Xenova/opus-mt-en-ar":isArabicEnglish?"OptimaMT/ar-en":"Xenova/nllb-200-distilled-600M";
  translationModelKind=isEnglishArabic?"opus-en-ar":isArabicEnglish?"opus-ar-en-fast":"nllb";
  // Run translation ONNX sessions in the runtime proxy worker. Moonshine runs in
  // its own worker, so this page-level setting avoids blocking the UI while
  // Marian weights are turned into an executable session.
  const translationWasm=tr.env?.backends?.onnx?.wasm;
  if(!translationWasm)throw new Error("بيئة ONNX/WASM غير متاحة لتشغيل نموذج الترجمة.");
  translationWasm.numThreads=1;
  translationWasm.proxy=true;
  const modelLabel=isEnglishArabic?"EN→AR":isArabicEnglish?"AR→EN":"متعدد اللغات";
  previewStatus("الكلام جاهز. جارٍ تحميل نموذج الترجمة ("+modelLabel+") داخل Worker منفصل…");await yieldToUI();
  let watchdog;
  try{
    const pipelineOptions={dtype:"q8"};
    if(isArabicEnglish)pipelineOptions.session_options={extra:{session:{disable_quant_qdq:"1"}}};
    const create=tr.pipeline("translation",modelId,{
      ...pipelineOptions,
      progress_callback:p=>{
        if(!p||!p.status)return;
        const file=p.file||p.name||"";
        const detail=Number.isFinite(p.progress)?" — "+Math.round(p.progress)+"%":"";
        previewStatus("تحميل نموذج الترجمة ("+modelLabel+"): "+p.status+detail+(file?" • "+String(file).split("/").pop():""));
      }
    });
    translationPipeline=await Promise.race([create,new Promise((_,reject)=>{watchdog=setTimeout(()=>reject(new Error("توقف تحميل نموذج الترجمة دون اكتمال خلال 180 ثانية.")),180000);})]);
  }catch(error){
    translationPipeline=null;
    throw new Error("تعذر تجهيز نموذج الترجمة "+modelId+": "+(error?.message||String(error)));
  }finally{clearTimeout(watchdog);}
  if(typeof translationPipeline!=="function")throw new Error("تم تنزيل ملفات الترجمة لكن لم يتم إنشاء محرك ترجمة صالح.");
  previewStatus("اكتمل تحميل نموذج الترجمة. جارٍ ترجمة المقاطع…");await yieldToUI();
}
async function extractMono16k(){
 previewStatus("جارٍ استخراج الصوت باستخدام قارئ المتصفح الأصلي…");
 const AudioCtx=window.AudioContext||window.webkitAudioContext;
 if(AudioCtx){
  let audioEl=null,ctx=null,source=null,processor=null,gain=null,url=null,timer=null;
  try{
   ctx=new AudioCtx();audioEl=new Audio();audioEl.preload="auto";
   url=URL.createObjectURL(file);audioEl.src=url;
   source=ctx.createMediaElementSource(audioEl);
   processor=ctx.createScriptProcessor(4096,2,1);
   gain=ctx.createGain();gain.gain.value=0;
   const blocks=[];let total=0;
   processor.onaudioprocess=e=>{
    const input=e.inputBuffer,n=input.length,channels=input.numberOfChannels;
    const block=new Float32Array(n),left=input.getChannelData(0),right=channels>1?input.getChannelData(1):left;
    for(let i=0;i<n;i++)block[i]=(left[i]+right[i])*0.5;
    blocks.push(block);total+=n;
   };
   source.connect(processor);processor.connect(gain);gain.connect(ctx.destination);
   const ended=new Promise((resolve,reject)=>{
    audioEl.onended=resolve;
    audioEl.onerror=()=>reject(new Error("المتصفح لم يستطع فك ترميز مسار الصوت."));
    timer=setTimeout(()=>reject(new Error("انتهت مهلة قراءة الصوت من المتصفح.")),Math.max(60000,(Number(audioEl.duration)||60)*3000));
   });
   const playPromise=audioEl.play();await ctx.resume();await playPromise;
   previewStatus("المتصفح يفك صوت الفيديو مباشرة…");await ended;
   if(timer)clearTimeout(timer);
   if(!total)throw new Error("المتصفح لم يُرجع أي عينات صوتية.");
   const raw=new Float32Array(total);let offset=0;
   for(const block of blocks){raw.set(block,offset);offset+=block.length;}
   const outLength=Math.floor(raw.length*16000/ctx.sampleRate),output=new Float32Array(outLength);
   for(let i=0;i<outLength;i++){
    const pos=i*ctx.sampleRate/16000,left=Math.floor(pos),frac=pos-left;
    const a=raw[Math.min(left,raw.length-1)]||0,b=raw[Math.min(left+1,raw.length-1)]||0;
    output[i]=a+(b-a)*frac;
   }
   let peak=0;for(let i=0;i<output.length;i++)peak=Math.max(peak,Math.abs(output[i]));
   if(!peak)throw new Error("تم فك الفيديو لكن الصوت المستخرج صامت.");
   previewStatus("تم استخراج الصوت بنجاح من خلال قارئ المتصفح الأصلي.");return output;
  }catch(nativeError){console.warn("Native audio extraction failed; trying Mediabunny fallback:",nativeError);previewStatus("تعذر المسار الأول لاستخراج الصوت؛ جارٍ استخدام قارئ احتياطي…");}
  finally{
   if(timer)clearTimeout(timer);
   try{if(processor)processor.disconnect();if(source)source.disconnect();if(gain)gain.disconnect();}catch(e){}
   if(audioEl){audioEl.pause();audioEl.removeAttribute("src");audioEl.load();}
   if(url)URL.revokeObjectURL(url);
   if(ctx&&ctx.state!=="closed")try{await ctx.close();}catch(e){}
  }
 }
 previewStatus("جارٍ تحميل قارئ ملفات الفيديو الاحتياطي…");
 if(!window.__tubemindMediaReader)window.__tubemindMediaReader=import("https://cdn.jsdelivr.net/npm/mediabunny@1.66.8/+esm");
 const media=await window.__tubemindMediaReader;
 const {Input,ALL_FORMATS,BlobSource,AudioBufferSink}=media;
 if(!Input||!ALL_FORMATS||!BlobSource||!AudioBufferSink)throw new Error("تعذر تحميل مكتبة قراءة الصوت الاحتياطية.");
 const input=new Input({formats:ALL_FORMATS,source:new BlobSource(file)});
 try{
  previewStatus("جارٍ فحص مسارات الصوت داخل الملف…");
  const tracks=await input.getAudioTracks();
  if(!tracks.length)throw new Error("لم يتم العثور على مسار صوت داخل الفيديو.");
  let audioTrack=tracks[0];
  for(const track of tracks)if(await track.canDecode()){audioTrack=track;break;}
  if(!(await audioTrack.canDecode()))throw new Error("ترميز الصوت غير مدعوم في القارئ الاحتياطي.");
  const first=await audioTrack.getFirstTimestamp(),duration=await audioTrack.computeDuration();
  const origin=Math.min(0,Number.isFinite(first)?first:0),end=Number.isFinite(duration)?duration:video.duration;
  const output=new Float32Array(Math.ceil((end-origin)*16000)),sink=new AudioBufferSink(audioTrack);
  let buffers=0;
  for await(const item of sink.buffers()){
   const buffer=item.buffer;if(!buffer||!buffer.length)continue;
   const channels=Array.from({length:buffer.numberOfChannels},(_,i)=>buffer.getChannelData(i));
   const start=Math.max(0,Math.floor((item.timestamp-origin)*16000));
   const count=Math.min(Math.ceil(buffer.duration*16000),output.length-start);
   for(let j=0;j<count;j++){
    const pos=j*buffer.sampleRate/16000,left=Math.floor(pos),frac=pos-left;let mixed=0;
    for(const data of channels){const a=data[Math.min(left,data.length-1)]||0,b=data[Math.min(left+1,data.length-1)]||0;mixed+=(a+(b-a)*frac)/channels.length;}
    output[start+j]=mixed;
   }
   buffers++;
  }
  let peak=0;for(let i=0;i<output.length;i++)peak=Math.max(peak,Math.abs(output[i]));
  if(!buffers||!peak)throw new Error("مسار الصوت فارغ أو صامت بعد الاستخراج.");
  return output;
 }finally{input.dispose();}
}
function nllbLang(code){return code;}
function detectSpeechLanguage(text,choice){
 if(choice&&choice!=="auto")return choice;
 const t=String(text||"").toLowerCase();
 if(/[\u0600-\u06ff]/.test(t))return "arb_Arab";
 if(/[\u3040-\u30ff\u4e00-\u9fff]/.test(t))return "jpn_Jpan";
 if(/[ğüşöçıİ]/i.test(t))return "tur_Latn";
 if(/[äöüß]/i.test(t))return "deu_Latn";
 if(/[¿¡ñáíóú]/i.test(t)||/\b(el|ella|los|las|que|pero|gracias|hola|está|tiene)\b/.test(t))return "spa_Latn";
 if(/[àâçéèêëîïôûùüÿœ]/i.test(t)||/\b(le|la|les|des|une|est|avec|bonjour|merci|vous|nous)\b/.test(t))return "fra_Latn";
 return "eng_Latn";
}
let moonshineWorker=null,moonshineReadyPromise=null,moonshineRequestId=0;
const moonshinePending=new Map();
function stopMoonshineWorker(reason){
 if(moonshineWorker){try{moonshineWorker.terminate();}catch(e){}moonshineWorker=null;}
 moonshineReadyPromise=null;
 for(const [id,p] of moonshinePending){clearTimeout(p.timer);p.reject(new Error(reason||"تم إيقاف محرك Moonshine."));}
 moonshinePending.clear();
}
function loadMoonshineRecognizer(){
 if(moonshineReadyPromise)return moonshineReadyPromise;
 moonshineReadyPromise=new Promise((resolve,reject)=>{
  const workerUrl=new URL("moonshine-worker.js?build=1",location.href);
  try{moonshineWorker=new Worker(workerUrl,{name:"tubemind-moonshine-asr",type:"module"});}
  catch(e){moonshineReadyPromise=null;reject(new Error("المتصفح منع تشغيل عامل Moonshine: "+(e?.message||String(e))));return;}
  let settled=false;
  const timer=setTimeout(()=>{
   if(!settled){settled=true;stopMoonshineWorker("انتهت مهلة تحميل Moonshine.");reject(new Error("انتهت مهلة تحميل نموذج Moonshine بعد 240 ثانية."));}
  },240000);
  moonshineWorker.onmessage=e=>{
   const m=e.data||{};
   if(m.type==="progress"){previewStatus("Moonshine: "+m.status);return;}
   if(m.type==="inference-start"){previewStatus("Moonshine: بدأ تحليل الصوت فعليًا…");return;}
   if(m.type==="fatal"){
    if(!settled){settled=true;clearTimeout(timer);stopMoonshineWorker(m.message);reject(new Error(m.message));}
    return;
   }
   if(m.type==="model-ready"){
    if(!settled){settled=true;clearTimeout(timer);resolve(moonshineWorker);}
    return;
   }
   if(m.type==="result"){
    const p=moonshinePending.get(m.id);if(!p)return;
    clearTimeout(p.timer);moonshinePending.delete(m.id);
    if(m.error)p.reject(new Error(m.error));else p.resolve(String(m.text||""));
   }
  };
  moonshineWorker.onerror=e=>{
   const reason=e.message||"فشل تحميل moonshine-worker.js أو مكتبة النموذج.";
   if(!settled){settled=true;clearTimeout(timer);stopMoonshineWorker(reason);reject(new Error(reason));}
  };
  moonshineWorker.postMessage({type:"load"});
 });
 return moonshineReadyPromise;
}
async function transcribeMoonshineSegment(samples){
 await loadMoonshineRecognizer();
 const id=++moonshineRequestId;
 const audio=samples instanceof Float32Array?samples:Float32Array.from(samples);
 return await new Promise((resolve,reject)=>{
  const timer=setTimeout(()=>{moonshinePending.delete(id);reject(new Error("انتهت مهلة تحليل مقطع الصوت بواسطة Moonshine."));},120000);
  moonshinePending.set(id,{resolve,reject,timer});
  moonshineWorker.postMessage({type:"transcribe",id,audio:audio.buffer},[audio.buffer]);
 });
}
function detectSpeechSegments(samples,sampleRate=16000){
 const frame=320,frameSeconds=frame/sampleRate,frames=Math.ceil(samples.length/frame);
 let peak=0;for(let i=0;i<samples.length;i++)peak=Math.max(peak,Math.abs(samples[i]));
 const threshold=Math.max(0.006,peak*0.035),active=[];
 for(let f=0;f<frames;f++){
  const a=f*frame,b=Math.min(samples.length,a+frame);let sum=0;
  for(let i=a;i<b;i++)sum+=samples[i]*samples[i];
  active.push(Math.sqrt(sum/Math.max(1,b-a))>threshold);
 }
 const raw=[];let start=-1,lastActive=-1;
 for(let i=0;i<active.length;i++){
  if(active[i]){if(start<0)start=Math.max(0,i-Math.round(.18/frameSeconds));lastActive=i;}
  else if(start>=0&&i-lastActive>=Math.round(.38/frameSeconds)){
   const end=Math.min(frames,lastActive+Math.round(.2/frameSeconds)+1);
   raw.push({start:Math.floor(start*frame/sampleRate*sampleRate),end:Math.min(samples.length,end*frame)});
   start=-1;lastActive=-1;
  }
 }
 if(start>=0)raw.push({start:Math.floor(start*frame),end:samples.length});
 const merged=[];
 for(const seg of raw){
  const prev=merged[merged.length-1];
  if(prev&&seg.start-prev.end<Math.round(.28*sampleRate))prev.end=seg.end;
  else merged.push({...seg});
 }
 const bounded=[];
 for(const seg of merged){
  let a=seg.start,b=seg.end;
  while(b-a>sampleRate*9){bounded.push({start:a,end:a+sampleRate*9});a+=sampleRate*9;}
  if(b-a>sampleRate*.45)bounded.push({start:a,end:b});
 }
 if(!bounded.length){
  for(let a=0;a<samples.length;a+=sampleRate*8)bounded.push({start:a,end:Math.min(samples.length,a+sampleRate*8)});
 }
 return bounded;
}
function timedSherpaChunks(text,start,end){
 const clean=String(text||"").replace(/\s+/g," ").trim();if(!clean)return[];
 const words=clean.split(" ");const groups=[];
 let current=[];
 for(const word of words){current.push(word);if(current.length>=8||/[.!?]$/.test(word)){groups.push(current.join(" "));current=[];}}
 if(current.length)groups.push(current.join(" "));
 const weights=groups.map(x=>Math.max(1,x.split(/\s+/).length)),total=weights.reduce((a,b)=>a+b,0);
 let cursor=start;
 return groups.map((value,i)=>{const a=cursor,b=i===groups.length-1?end:cursor+(end-start)*weights[i]/total;cursor=b;return{text:value,start:a,end:Math.max(a+.25,b)};});
}
async function transcribeWithMoonshine(audio,seconds){
 const segments=detectSpeechSegments(audio),chunks=[],texts=[];
 previewStatus("Moonshine: تشغيل محرك التعرف الإنجليزي داخل عامل مستقل…");await yieldToUI();
 await loadMoonshineRecognizer();
 for(let i=0;i<segments.length;i++){
  const seg=segments[i],a=seg.start/16000,b=Math.min(seconds,seg.end/16000);
  previewStatus("Moonshine: تحليل المقطع "+(i+1)+" من "+segments.length+" ("+a.toFixed(1)+"–"+b.toFixed(1)+" ثانية)…");await yieldToUI();
  const text=await transcribeMoonshineSegment(audio.slice(seg.start,seg.end));
  if(text){texts.push(text);chunks.push(...timedSherpaChunks(text,a,b));}
  $("recognizedText").value=texts.join(" ");
  await yieldToUI();
 }
 const recognized=texts.join(" ").trim();
 if(!recognized||!chunks.length)throw new Error("محرك Moonshine لم يتعرف على كلام واضح من الصوت.");
 return{recognized,chunks};
}
async function runAutomaticSubtitles(){
 if(!file||autoBusy)return;
 autoBusy=true;const btn=$("autoTranslateBtn");btn.disabled=true;
 $("recognizedText").value="";$("generatedText").value="";translated=[];
 try{
  previewStatus("المرحلة 1/5: استخراج الصوت من الفيديو…");await yieldToUI();
  const audio=await extractMono16k(),seconds=audio.length/16000;
  if(!(audio instanceof Float32Array)||audio.length<16000)throw new Error("استخراج الصوت أعاد بيانات غير صالحة أو أقل من ثانية.");
  let peak=0,sum=0,mean=0;
  for(let i=0;i<audio.length;i++)mean+=audio[i];mean/=audio.length;
  for(let i=0;i<audio.length;i++){const v=audio[i]-mean;peak=Math.max(peak,Math.abs(v));sum+=v*v;}
  const rms=Math.sqrt(sum/audio.length);
  previewStatus("تم استخراج "+audio.length.toLocaleString()+" عينة ("+seconds.toFixed(1)+" ثانية). فحص الصوت: RMS "+rms.toFixed(5)+"، قمة "+peak.toFixed(5)+".");await yieldToUI();
  if(!Number.isFinite(peak)||peak<0.00001||rms<0.000001)throw new Error("الصوت المستخرج شبه صامت. RMS="+rms.toFixed(7)+" / Peak="+peak.toFixed(7));
  const asrInput=peak<0.35?Float32Array.from(audio,x=>Math.max(-1,Math.min(1,(x-mean)*Math.min(12,0.85/Math.max(peak,0.00001))))):Float32Array.from(audio,x=>Math.max(-1,Math.min(1,x-mean)));
  const sourceChoice=$("speechLang").value,targetCode=$("autoTargetLang").value;
  let tr=null,recognized="",chunks=[],sourceCode=sourceChoice;
  const useMoonshine=sourceChoice==="auto"||sourceChoice==="eng_Latn";
  if(useMoonshine){
   try{
    const moonshine=await transcribeWithMoonshine(asrInput,seconds);
    const detected=detectSpeechLanguage(moonshine.recognized,"auto");
    if(sourceChoice==="auto"&&detected!=="eng_Latn")throw new Error("النص الناتج لا يبدو إنجليزيًا؛ سيتم استخدام Whisper متعدد اللغات.");
    recognized=moonshine.recognized;chunks=moonshine.chunks;sourceCode="eng_Latn";
    previewStatus("نجح Moonshine في التعرف على "+recognized.length+" حرفًا. جارٍ تجهيز الترجمة…");await yieldToUI();
   }catch(moonshineError){
    console.error("Moonshine ASR failed",moonshineError);
    stopMoonshineWorker("تم إيقاف Moonshine بعد فشل التعرف.");
    throw new Error("تعذر التعرف على الكلام باستخدام Moonshine: "+(moonshineError?.message||String(moonshineError))+" — لم يتم الرجوع تلقائيًا إلى Whisper حتى لا نكرر التعليق السابق.");
   }
  }else{
   previewStatus("اللغة المختارة ليست الإنجليزية؛ جارٍ استخدام Whisper متعدد اللغات…");await yieldToUI();
   tr=await loadSpeechModel();
  }
  if(!recognized){
   if(!tr)tr=await loadTransformersModule();
   const whisperLanguages={eng_Latn:"english",arb_Arab:"arabic",fra_Latn:"french",spa_Latn:"spanish",deu_Latn:"german",tur_Latn:"turkish",jpn_Jpan:"japanese"};
   const whisperLanguage=whisperLanguages[sourceChoice];
   const asrOptions={chunk_length_s:30,stride_length_s:5,return_timestamps:true,task:"transcribe"};
   if(whisperLanguage)asrOptions.language=whisperLanguage;
   const segmentSamples=20*16000,totalSegments=Math.ceil(asrInput.length/segmentSamples),allChunks=[],allTexts=[];
   previewStatus("Whisper الاحتياطي: تحليل الصوت على "+totalSegments+" مقاطع…");await yieldToUI();
   for(let n=0;n<totalSegments;n++){
    const offset=n*20,segment=asrInput.slice(n*segmentSamples,Math.min((n+1)*segmentSamples,asrInput.length));
    previewStatus("Whisper الاحتياطي: تحليل المقطع "+(n+1)+" من "+totalSegments+"…");await yieldToUI();
    let result=await transcribeWithFallback(tr,segment,asrOptions);
    let partText=String(result?.text||"").trim(),partChunks=Array.isArray(result?.chunks)?result.chunks:[];
    if(!partText)partText=partChunks.map(c=>String(c?.text||"").trim()).filter(Boolean).join(" ").trim();
    if(!partText){result=await transcribeWithFallback(tr,segment,{...asrOptions,chunk_length_s:20,stride_length_s:3});partText=String(result?.text||"").trim();partChunks=Array.isArray(result?.chunks)?result.chunks:[];if(!partText)partText=partChunks.map(c=>String(c?.text||"").trim()).filter(Boolean).join(" ").trim();}
    if(partText)allTexts.push(partText);
    for(const c of partChunks){const t=Array.isArray(c.timestamp)?c.timestamp:null;const a=t&&Number.isFinite(Number(t[0]))?Number(t[0]):NaN;const b=t&&Number.isFinite(Number(t[1]))?Number(t[1]):NaN;allChunks.push({text:String(c.text||"").trim(),start:Number.isFinite(a)&&a>=0?offset+a:NaN,end:Number.isFinite(b)&&b>a?offset+b:NaN});}
    if(partText){$("recognizedText").value=allTexts.join(" ");previewStatus("Whisper: تم التعرف على كلام من "+(n+1)+" / "+totalSegments+" مقاطع…");}
    await yieldToUI();
   }
   recognized=allTexts.join(" ").trim();
   if(!recognized)throw new Error("لم يتعرف أي محرك على كلام واضح. راجع مستوى الصوت واللغة المختارة.");
   chunks=allChunks.filter(c=>c.text);
   if(!chunks.length)chunks=[{text:recognized,start:0,end:seconds}];
   const valid=chunks.filter(c=>Number.isFinite(c.start)&&Number.isFinite(c.end)&&c.end>c.start);
   if(valid.length!==chunks.length){const count=chunks.length;chunks=chunks.map((c,i)=>({...c,start:Number.isFinite(c.start)?c.start:seconds*i/count,end:Number.isFinite(c.end)&&c.end>c.start?c.end:seconds*(i+1)/count}));}
   sourceCode=sourceChoice==="auto"?detectSpeechLanguage(recognized,"auto"):sourceChoice;
  }
  $("recognizedText").value=recognized;
  previewStatus("اكتمل التعرف على الكلام. جارٍ تجهيز نموذج الترجمة…");await yieldToUI();
  if(!tr)tr=await loadTransformersModule();
  if(sourceCode!==targetCode)await loadTranslationModel(tr,sourceCode,targetCode);
  const generated=[];
  for(let i=0;i<chunks.length;i++){
   const c=chunks[i],start=Math.max(0,Math.min(seconds,Number(c.start)||0));
   const end=Math.max(start+.15,Math.min(seconds,Number(c.end)||seconds));
   const sourceText=String(c.text||"").trim();if(!sourceText)continue;
   let translatedText=sourceText;
   if(sourceCode!==targetCode){
    const result=translationModelKind==="opus-en-ar"||translationModelKind==="opus-ar-en-fast"?await translationPipeline(sourceText):await translationPipeline(sourceText,{src_lang:sourceCode,tgt_lang:targetCode});
    translatedText=String(result?.[0]?.translation_text||"").trim();
    if(!translatedText)throw new Error("نموذج الترجمة لم يُرجع نصًا للمقطع "+(i+1)+". النص الأصلي محفوظ في المربع الأول.");
   }
   generated.push({start,end,text:translatedText});
   $("generatedText").value=generated.map(x=>x.text).join("\n");
   previewStatus("ترجمة المقطع "+(i+1)+" من "+chunks.length+"…");await yieldToUI();
  }
  if(!generated.length)throw new Error("تم التعرف على الكلام لكن لم يتم إنشاء مقاطع ترجمة قابلة للعرض.");
  translated=generated;$("subtitleMode").value="translated";
  $("subtitleLang").value=targetCode==="arb_Arab"?"ar":targetCode==="eng_Latn"?"en":targetCode==="fra_Latn"?"fr":targetCode==="spa_Latn"?"es":targetCode==="deu_Latn"?"de":targetCode==="tur_Latn"?"tr":targetCode==="jpn_Jpan"?"ja":"other";
  showSubs=true;update();
  previewStatus("نجحت الترجمة فعليًا: "+generated.length+" مقطع. النص محفوظ في المربعين والترجمة مفعّلة على الفيديو.");
 }catch(e){
  console.error("TUBEMIND subtitle pipeline failed",e);
  previewStatus("لم تكتمل الترجمة: "+(e?.message||String(e)));
 }finally{autoBusy=false;btn.disabled=!file;}
}
$("autoTranslateBtn").addEventListener("click",runAutomaticSubtitles);

window.addEventListener("beforeunload",()=>{cancelAnimationFrame(raf);if(outputUrl)URL.revokeObjectURL(outputUrl);});
})();
</script></body></html>`;
