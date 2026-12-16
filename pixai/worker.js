export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const cors = { "Access-Control-Allow-Origin": "*", "Access-Control-Allow-Methods": "POST, OPTIONS", "Access-Control-Allow-Headers": "Content-Type" };
    if (request.method === "OPTIONS") return new Response(null, { headers: cors });
    if (url.pathname !== "/api/chat") return new Response("PixAI Pix-1 Worker is running.", { headers: { "content-type": "text/plain; charset=utf-8" } });
    if (request.method !== "POST") return Response.json({ error: "Method not allowed" }, { status: 405, headers: cors });
    if (!env.AI) return Response.json({ error: "Workers AI binding «AI» هنوز به این Worker متصل نشده است." }, { status: 503, headers: cors });
    const model = env.MODEL_ID || "@cf/qwen/qwen2.5-coder-32b-instruct";
    try {
      const body = await request.json();
      const message = String(body.message || "").trim();
      if (!message) return Response.json({ error: "پیام خالی است." }, { status: 400, headers: cors });
      if (message.length > 4000) return Response.json({ error: "پیام خیلی طولانی است." }, { status: 413, headers: cors });
      const result = await env.AI.run(model, {
        messages: [
          { role: "system", content: "تو PixAI، یک دستیار فارسی‌زبان دوستانه و دقیق هستی. پاسخ‌ها را روشن، کوتاه و مفید بده. نام نسخه تو Pix-1 است. ادعا نکن که مدل اختصاصی آموزش‌دیده است مگر اینکه آداپتر آموزش‌دیده واقعاً متصل شده باشد." },
          { role: "user", content: message }
        ],
        max_tokens: 700,
        temperature: 0.65
      });
      return Response.json({ reply: result.response || result.result?.response || "پاسخی دریافت نشد.", model }, { headers: cors });
    } catch (error) {
      return Response.json({ error: "خطا در اجرای مدل: " + (error?.message || "unknown error") }, { status: 502, headers: cors });
    }
  }
};