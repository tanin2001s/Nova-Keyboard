const MODEL_CHAT = "@cf/zai-org/glm-4.7-flash";
const MODEL_TRANSLATE = "@cf/meta/m2m100-1.2b";
const CLIENT_KEY = "nova-personal-client-2026-12-v1";
const hits = new Map();

function json(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "cache-control": "no-store",
      "access-control-allow-origin": "*",
      "x-content-type-options": "nosniff"
    }
  });
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: {
        "access-control-allow-origin": "*",
        "access-control-allow-methods": "POST, OPTIONS",
        "access-control-allow-headers": "content-type, x-nova-client",
        "access-control-max-age": "86400"
      }});
    }
    if (url.pathname !== "/api" || request.method !== "POST") return json({ success: false, error: "Not found" }, 404);
    if (request.headers.get("x-nova-client") !== CLIENT_KEY) return json({ success: false, error: "Unauthorized client" }, 401);

    const ip = request.headers.get("cf-connecting-ip") || "unknown";
    const now = Date.now();
    const prior = hits.get(ip) || { start: now, count: 0 };
    if (now - prior.start > 60000) { prior.start = now; prior.count = 0; }
    prior.count++;
    hits.set(ip, prior);
    if (prior.count > 20) return json({ success: false, error: "Rate limit reached. Please wait a minute." }, 429);

    let body;
    try { body = await request.json(); } catch { return json({ success: false, error: "Invalid JSON" }, 400); }
    const action = String(body.action || "");
    const text = String(body.text || "").trim();
    if (!["grammar", "ask", "translate"].includes(action)) return json({ success: false, error: "Unknown action" }, 400);
    if (!text || text.length > 3000) return json({ success: false, error: "Text must contain 1–3000 characters" }, 400);

    try {
      let result = "";
      if (action === "translate") {
        const target = body.targetLanguage === "bn" ? "bn" : "en";
        const source = target === "bn" ? "en" : "bn";
        const out = await env.AI.run(MODEL_TRANSLATE, { text, source_lang: source, target_lang: target });
        result = out.translated_text || out.translation || out.response || "";
      } else {
        const system = action === "grammar"
          ? "You are Nova Keyboard's grammar editor. Correct grammar, spelling, punctuation and natural phrasing while preserving meaning and language. Return ONLY the corrected text. Do not explain, quote, or add labels."
          : "You are Nova AI, a concise helpful assistant built into a mobile keyboard. Answer in the same language as the user unless asked otherwise. Keep answers clear and mobile-friendly.";
        const prompt = action === "grammar" ? text : String(body.question || text).slice(0, 1500);
        const out = await env.AI.run(MODEL_CHAT, {
          messages: [{ role: "system", content: system }, { role: "user", content: prompt }],
          max_tokens: 700,
          temperature: action === "grammar" ? 0.15 : 0.45,
          chat_template_kwargs: { enable_thinking: false }
        });
        result = out.response || out.output_text || out.result ||
          out.choices?.[0]?.message?.content || "";
      }
      result = String(result).trim();
      if (!result) throw new Error("The AI model returned an empty result");
      return json({ success: true, result });
    } catch (error) {
      return json({ success: false, error: "AI request failed: " + String(error?.message || error).slice(0, 240) }, 502);
    }
  }
};