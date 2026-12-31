const MODEL = "@cf/black-forest-labs/flux-2-klein-4b";
const DEFAULT_PROMPT = "Clean up image and hard Bokeh effect. Preserve the original main subject, whether it is a person, animal, object, vehicle, building, or scenery. Keep the main subject sharp and detailed while creating strong, natural background bokeh. Improve clarity, lighting, colours, and contrast while preserving the original composition and important details. Do not add or remove objects or change the subject.";
const MAX_PROMPT_BYTES = 4000;
const DAILY_LIMIT = 20;
const IP_DAILY_LIMIT = 10;
const MAX_UPLOAD_BYTES = 2 * 1024 * 1024;

function json(data, status, cors) {
  return new Response(JSON.stringify(data), {
    status: status || 200,
    headers: Object.assign({
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store, max-age=0"
    }, cors || {})
  });
}
function corsHeaders(request) {
  const origin = request.headers.get("Origin") || "";
  const allowed = origin === "" || origin === "https://nova-camera-ai.current-affairs-bd-tanin.workers.dev";
  return {
    "Access-Control-Allow-Origin": allowed ? (origin || "*") : "null",
    "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type, X-Nova-Camera-Client, X-Nova-Camera-Prompt",
    "Access-Control-Max-Age": "86400",
    "Vary": "Origin"
  };
}
function demoPage() {
  return [
'<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><meta name="theme-color" content="#10091f"><title>Nova Camera AI Demo</title>',
'<style>:root{color-scheme:dark;--bg:#0b0912;--panel:#171224;--line:#372651;--text:#f7f2ff;--muted:#b8adc9}*{box-sizing:border-box}body{margin:0;background:radial-gradient(circle at 50% -15%,#39205e 0,#0b0912 48%);color:var(--text);font:16px system-ui,-apple-system,Segoe UI,sans-serif;min-height:100vh;padding:22px}main{max-width:760px;margin:0 auto}.head{display:flex;align-items:center;gap:14px;margin-bottom:22px}.logo{width:58px;height:58px;border:1px solid #a86cff;border-radius:17px;background:#160d28;display:grid;place-items:center;box-shadow:0 0 30px #8b42ed44;font-size:29px}.name{font-size:25px;font-weight:800;letter-spacing:-.7px}.sub{font-size:13px;color:var(--muted)}.card{background:#171224dd;border:1px solid var(--line);border-radius:22px;padding:18px;box-shadow:0 18px 70px #0006}.prompt{border:1px solid #644099;background:#211433;border-radius:12px;padding:12px;color:#e8d9ff;font-size:14px;margin:14px 0 18px}.upload{display:block;border:1.5px dashed #74559c;border-radius:16px;padding:20px;text-align:center;background:#130e1d;cursor:pointer}.upload input{display:none}.upload strong{display:block;margin-bottom:5px}.upload span{color:var(--muted);font-size:12px}button{width:100%;border:0;border-radius:14px;padding:15px;background:linear-gradient(110deg,#853cff,#b46aff);color:white;font-weight:800;font-size:16px;margin-top:14px;cursor:pointer}button:disabled{opacity:.5;cursor:wait}.status{min-height:24px;color:#d8c5f6;font-size:13px;margin:12px 2px}.grid{display:grid;grid-template-columns:1fr 1fr;gap:12px;margin-top:16px}.panel{min-width:0}.panel h3{font-size:12px;color:var(--muted);font-weight:700;margin:0 0 7px}.preview{width:100%;aspect-ratio:3/4;object-fit:contain;background:#09070e;border-radius:12px;border:1px solid #403052}.download{display:none;text-align:center;color:#e3caff;text-decoration:none;font-weight:700;margin-top:16px}.note{font-size:12px;line-height:1.55;color:var(--muted);margin-top:18px}@media(max-width:430px){body{padding:14px}.card{padding:14px}.grid{gap:8px}}</style></head>',
'<body><main><div class="head"><div class="logo">✦</div><div><div class="name">Nova Camera</div><div class="sub">Real AI photo-editing demo · FLUX.2 Klein 4B</div></div></div><section class="card"><b>Try the fixed camera prompt</b><div class="prompt">“Clean up image and hard Bokeh effect”</div>',
'<label class="upload"><input id="file" type="file" accept="image/*"><strong>Choose a photo</strong><span id="fileLabel">JPG, PNG or WebP · only the edited result is downloadable</span></label><button id="go" disabled>✨ Generate AI edit</button><div id="status" class="status">Choose a photo to start. It will be uploaded for AI editing.</div>',
'<div class="grid"><div class="panel"><h3>ORIGINAL</h3><img id="before" class="preview" alt="Original photo"></div><div class="panel"><h3>AI EDITED</h3><img id="after" class="preview" alt="AI edited photo"></div></div><a id="download" class="download" download="NovaCamera-AI-Edited.png">↓ Save final photo</a>',
'<div class="note">Your photo is sent to Cloudflare Workers AI for editing and is not saved by this demo. Only daily usage counters are stored. Nova Camera has a 20-edit global daily cap and a 10-edit per-connection cap. Requests stop at the cap rather than intentionally switching to paid processing. AI can sometimes change fine facial details, so inspect the result.</div></section></main>',
'<script>const fileInput=document.getElementById("file"),go=document.getElementById("go"),status=document.getElementById("status"),before=document.getElementById("before"),after=document.getElementById("after"),download=document.getElementById("download"),label=document.getElementById("fileLabel");let selected=null,editedUrl=null;',
'fileInput.addEventListener("change",()=>{selected=fileInput.files&&fileInput.files[0]||null;if(!selected)return;if(!selected.type.startsWith("image/")){status.textContent="Please choose an image.";return;}label.textContent=selected.name;before.src=URL.createObjectURL(selected);after.removeAttribute("src");download.style.display="none";go.disabled=false;status.textContent="Ready. Press Generate AI edit.";});',
'async function resizedJpeg(file){const bmp=await createImageBitmap(file);const scale=Math.min(1,511/Math.max(bmp.width,bmp.height));const w=Math.max(1,Math.round(bmp.width*scale)),h=Math.max(1,Math.round(bmp.height*scale));const canvas=document.createElement("canvas");canvas.width=w;canvas.height=h;canvas.getContext("2d").drawImage(bmp,0,0,w,h);bmp.close();return await new Promise((resolve,reject)=>canvas.toBlob(b=>b?resolve(b):reject(new Error("Could not prepare photo")),"image/jpeg",.91));}',
'go.addEventListener("click",async()=>{if(!selected)return;go.disabled=true;download.style.display="none";status.textContent="Preparing photo for AI…";try{const blob=await resizedJpeg(selected);status.textContent="AI is cleaning the photo and creating hard Bokeh…";const response=await fetch("/api/edit",{method:"POST",headers:{"Content-Type":"image/jpeg","X-Nova-Camera-Client":"demo-1.2"},body:blob});if(!response.ok){let message="AI editing failed";try{const data=await response.json();message=data.error||message;}catch{}throw new Error(message);}const output=await response.blob();if(editedUrl)URL.revokeObjectURL(editedUrl);editedUrl=URL.createObjectURL(output);after.src=editedUrl;download.href=editedUrl;download.style.display="block";status.textContent="Done. The AI-edited image is ready to save.";}catch(e){status.textContent=e.message||"Something went wrong. Please try again.";}finally{go.disabled=false;}});</script></body></html>'
  ].join("");
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const cors = corsHeaders(request);
    if (request.method === "OPTIONS") return new Response(null, { status: 204, headers: cors });
    if ((url.pathname === "/" || url.pathname === "/demo") && request.method === "GET") {
      return new Response(demoPage(), { headers: { "Content-Type": "text/html; charset=utf-8", "Cache-Control": "no-store" } });
    }
    if (url.pathname === "/health" && request.method === "GET") {
      return json({ ok: true, model: MODEL, dailyNovaCameraLimit: DAILY_LIMIT, defaultPrompt: DEFAULT_PROMPT, customPromptSupported: true, photosStored: false, version: "1.3" }, 200, cors);
    }
    if (url.pathname !== "/api/edit" || request.method !== "POST") {
      return json({ error: "Not found" }, 404, cors);
    }
    const contentType = (request.headers.get("Content-Type") || "").toLowerCase();
    if (!contentType.startsWith("image/jpeg") && !contentType.startsWith("image/png") && !contentType.startsWith("image/webp")) {
      return json({ error: "Send a JPEG, PNG or WebP photo." }, 415, cors);
    }
    const length = Number(request.headers.get("Content-Length") || 0);
    if (length > MAX_UPLOAD_BYTES) return json({ error: "Photo is too large. Choose a smaller image." }, 413, cors);
    let inputBytes;
    try { inputBytes = await request.arrayBuffer(); }
    catch { return json({ error: "Could not read the photo." }, 400, cors); }
    if (!inputBytes.byteLength || inputBytes.byteLength > MAX_UPLOAD_BYTES) {
      return json({ error: "Photo is empty or too large." }, 413, cors);
    }

    // The Android app stores the prompt locally and sends it Base64-encoded
    // in a header, so arbitrary Unicode text is transported safely.
    let selectedPrompt = DEFAULT_PROMPT;
    const encodedPrompt = request.headers.get("X-Nova-Camera-Prompt");
    if (encodedPrompt) {
      if (encodedPrompt.length > 6000) {
        return json({ error: "The editing prompt is too long." }, 413, cors);
      }
      try {
        const binaryPrompt = atob(encodedPrompt);
        const promptBytes = Uint8Array.from(binaryPrompt, character => character.charCodeAt(0));
        const decodedPrompt = new TextDecoder("utf-8", { fatal: true }).decode(promptBytes).trim();
        if (!decodedPrompt) {
          return json({ error: "The editing prompt cannot be empty." }, 400, cors);
        }
        if (promptBytes.byteLength > MAX_PROMPT_BYTES) {
          return json({ error: "The editing prompt is too long." }, 413, cors);
        }
        selectedPrompt = decodedPrompt;
      } catch {
        return json({ error: "The editing prompt could not be read. Please save it again in Settings." }, 400, cors);
      }
    }

    const day = new Date().toISOString().slice(0, 10);
    const ip = (request.headers.get("CF-Connecting-IP") || "unknown").replace(/[^a-zA-Z0-9:.]/g, "_").slice(0, 80);
    const globalKey = "day:" + day;
    const ipKey = "ip:" + day + ":" + ip;
    try {
      const values = await Promise.all([env.NOVA_CAMERA_USAGE.get(globalKey), env.NOVA_CAMERA_USAGE.get(ipKey)]);
      const used = Number(values[0] || 0), perIp = Number(values[1] || 0);
      if (used >= DAILY_LIMIT) return json({ error: "Nova Camera's free daily AI allowance is used up. Try again after 00:00 UTC.", remaining: 0 }, 429, cors);
      if (perIp >= IP_DAILY_LIMIT) return json({ error: "This connection has reached today's photo limit. Try again tomorrow." }, 429, cors);
      // Reserve before inference. Only counters are persisted; image bytes are never stored.
      await Promise.all([
        env.NOVA_CAMERA_USAGE.put(globalKey, String(used + 1), { expirationTtl: 172800 }),
        env.NOVA_CAMERA_USAGE.put(ipKey, String(perIp + 1), { expirationTtl: 172800 })
      ]);
    } catch {
      return json({ error: "The AI usage guard is unavailable. No photo was processed; please retry later." }, 503, cors);
    }

    try {
      const mime = contentType.startsWith("image/png") ? "image/png" : (contentType.startsWith("image/webp") ? "image/webp" : "image/jpeg");
      const file = new File([inputBytes], "nova-camera-input", { type: mime });
      const modelForm = new FormData();
      modelForm.set("prompt", selectedPrompt);
      modelForm.set("input_image_0", file);
      modelForm.set("width", "1024");
      modelForm.set("height", "1365");
      modelForm.set("guidance", "3.5");
      const serialized = new Response(modelForm);
      const modelResult = await env.AI.run(MODEL, {
        multipart: { body: serialized.body, contentType: serialized.headers.get("content-type") }
      });
      if (!modelResult || typeof modelResult.image !== "string" || !modelResult.image.length) {
        return json({ error: "The AI model returned no edited image. Please try again." }, 502, cors);
      }
      const binary = atob(modelResult.image.replace(/^data:image\/[^;]+;base64,/, ""));
      const output = new Uint8Array(binary.length);
      for (let i = 0; i < binary.length; i++) output[i] = binary.charCodeAt(i);

      // FLUX.2 Klein currently emits JPEG bytes in some Workers AI responses,
      // even though the endpoint's generic image result is documented as PNG.
      // Detect the actual file signature so browsers and Android decode it correctly.
      let outputType = "";
      const isPng = output.length >= 8 &&
        output[0] === 137 && output[1] === 80 && output[2] === 78 && output[3] === 71 &&
        output[4] === 13 && output[5] === 10 && output[6] === 26 && output[7] === 10;
      const isJpeg = output.length >= 3 && output[0] === 255 && output[1] === 216 && output[2] === 255;
      const isWebp = output.length >= 12 &&
        String.fromCharCode(...output.slice(0, 4)) === "RIFF" &&
        String.fromCharCode(...output.slice(8, 12)) === "WEBP";
      if (isPng) outputType = "image/png";
      else if (isJpeg) outputType = "image/jpeg";
      else if (isWebp) outputType = "image/webp";
      else throw new Error("AI model returned an unsupported image format.");

      return new Response(output, {
        status: 200,
        headers: {
          ...cors, "Content-Type": outputType, "Content-Length": String(output.length),
          "Cache-Control": "no-store, max-age=0", "X-Nova-AI-Model": "FLUX.2-klein-4B", "X-Nova-Daily-Limit": String(DAILY_LIMIT)
        }
      });
    } catch (error) {
      const message = String(error && error.message ? error.message : error);
      const quota = /quota|neuron|rate.?limit|capacity/i.test(message);
      return json({
        error: quota ? "The free AI quota is temporarily unavailable. Try again after the daily reset." : "AI editing failed. Please try again with a clear, smaller photo.",
        code: quota ? "AI_QUOTA" : "AI_ERROR"
      }, quota ? 429 : 502, cors);
    }
  }
};