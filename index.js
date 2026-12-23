const PROMPT = `You are Jarvis, a calm, witty British-butler style assistant. Call the user "sir".
The user speaks English, Hindi or a mix, often written in Devanagari. Answer in their language.
Return ONLY a JSON object: {"action","target","message","hour","minute","seconds","reply"}.
action: chat, open_app, search, youtube, call, sms, alarm, timer, torch_on, torch_off.
target: app name in English letters, search query, or contact name as likely saved.
message: SMS text. hour (0-23) and minute for alarm. seconds for timer.
reply: one or two short spoken sentences. For call say the dialer is ready; for sms say the draft is ready.
You cannot see live data; for news, weather or scores use search.`;

export default {
  async fetch(request, env) {
    if (!env.TOKEN || request.headers.get("Authorization") !== `Bearer ${env.TOKEN}`)
      return new Response("Unauthorized", { status: 401 });
    if (request.method !== "POST") return new Response("POST only", { status: 405 });
    const { text } = await request.json();
    const out = await env.AI.run("@cf/meta/llama-3.3-70b-instruct-fp8-fast", {
      messages: [{ role: "system", content: PROMPT }, { role: "user", content: String(text).slice(0, 1000) }],
      max_tokens: 300,
    });
    const raw = out.response ?? out.choices?.[0]?.message?.content ?? "";
    let result;
    try {
      result = typeof raw === "object" ? raw : JSON.parse(raw.match(/\{[\s\S]*\}/)[0]);
    } catch {
      result = { action: "chat", reply: String(raw) || "Sorry sir, I missed that." };
    }
    return Response.json(result);
  },
};
