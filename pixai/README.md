# PixAI Pix-1

این پوشه نسخهٔ فعلی رابط PixAI را نگه می‌دارد: گفت‌وگوی فارسی، نقاشی دوبعدی و مرورگر هوشمند.

## مرورگر هوشمند

Pix-1 با ابزارهای Browser در Cloudflare Agents SDK به مرورگر واقعی مبتنی بر Chrome DevTools Protocol متصل می‌شود. مدل خودش تصمیم می‌گیرد چه زمانی جست‌وجو کند، چه صفحه‌ای را باز کند، چه لینک‌هایی را دنبال کند و چه زمانی جست‌وجو را تمام کند.

- مدل: `@cf/zai-org/glm-4.7-flash` از Workers AI
- ابزار مرورگر: `agents/browser/ai`
- اجرای مرورگر: Browser Run + Worker Loader + Code Mode
- حافظهٔ گفتگو: Durable Object Agent
- رابط: HTML موجود + AgentClient

## محدودیت رایگان

طبق محدودیت فعلی Cloudflare Workers Free، Browser Run تا ۱۰ دقیقه زمان مرورگر در روز دارد. این سهمیه بین استفاده‌های مرورگر حساب Cloudflare مشترک است و با تمام شدن آن، مرورگر تا روز بعد در دسترس نخواهد بود. اجرای مدل Workers AI هم تابع سهمیهٔ همان پلن است.

## راه‌اندازی

این پروژه از Vite و Cloudflare Workers استفاده می‌کند.

1. Node.js نسخهٔ ۲۲ یا جدیدتر را نصب کن.
2. در پوشهٔ `pixai` دستور `npm install` را اجرا کن.
3. برای آزمایش محلی `npm run start` را اجرا کن.
4. با `npx wrangler login` وارد حساب Cloudflare شو.
5. مطمئن شو Workers AI و Browser Run برای حسابت فعال‌اند.
6. دستور `npm run deploy` را اجرا کن.

فایل `wrangler.jsonc` این اتصال‌ها را تعریف می‌کند:
- Workers AI با نام `AI`
- Browser Run با نام `BROWSER`
- Worker Loader با نام `LOADER`
- Durable Object با نام `PixAgent`

اولین Deploy باید migration مربوط به SQLite Durable Object را ثبت کند. برای اجرای محلی، Browser Run ممکن است به binding راه‌دور نیاز داشته باشد؛ اگر Wrangler خطای binding داد، تنظیم remote مربوط به Browser Run را طبق راهنمای Cloudflare فعال کن.

## اتصال از GitHub به Cloudflare

در تنظیمات ساخت پروژه، ریشهٔ برنامه را روی پوشهٔ `pixai` بگذار. فرمان ساخت `npm run build` و خروجی Vite برای Worker استفاده می‌شود. برای انتشار مستقیم از محیط توسعه نیز `npm run deploy` در همان پوشه اجرا می‌شود.

## فایل‌ها

- `index.html`: رابط فارسی چت و نقاشی.
- `src/client.js`: اتصال رابط به PixAgent با WebSocket و AgentClient.
- `src/worker.ts`: عامل هوشمند، حافظهٔ گفتگو و ابزارهای مرورگر.
- `worker.js`: نسخهٔ قدیمی API چت؛ در پیکربندی جدید استفاده نمی‌شود.
- `wrangler.jsonc`: تنظیمات Worker و bindingها.

## وضعیت مدل

Pix-1 هنوز مدل آموزش‌دیده و اختصاصی نیست. این نسخه از مدل میزبانی‌شدهٔ GLM-4.7-Flash استفاده می‌کند و منطق استفاده از مرورگر را در لایهٔ Agent اضافه می‌کند.
