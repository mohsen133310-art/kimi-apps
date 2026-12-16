# PixAI Pix-1

این پوشه نسخه اولیه رابط PixAI را در کنار پروژه Kimi Apps نگه می‌دارد.

## فایل‌ها
- `index.html`: رابط فارسی چت و ابزار نقاشی دوبعدی ترکیبی (Canvas).
- `worker.js`: API چت برای Cloudflare Workers و Workers AI.

## نکته درباره مدل
رابط و Worker آماده اتصال هستند، اما مدل اختصاصی Pix-1 هنوز آموزش داده نشده است. Worker به binding با نام `AI` نیاز دارد. شناسه پیش‌فرض فعلی `@cf/qwen/qwen2.5-coder-32b-instruct` فقط یک مدل میزبانی‌شده Qwen2.5-Coder است، نه Qwen2.5-7B-Instruct و نه مدل fine-tune شده Pix-1. برای مدل پایه دیگر می‌توان مقدار متغیر `MODEL_ID` را در تنظیمات Worker تغییر داد. آموزش LoRA و اتصال آداپتر Pix-1 مرحله جداگانه بعدی است.

## اتصال
در Cloudflare یک Worker ایجاد کن، کد `worker.js` را در آن قرار بده و binding مربوط به Workers AI را با نام `AI` اضافه کن. سپس مسیر `/api/chat` را به همان Worker وصل کن یا فایل‌های استاتیک را با Worker Static Assets از همان Worker سرو کن. اگر رابط روی دامنه دیگری میزبانی شود، آدرس API در `index.html` باید به آدرس Worker تغییر کند و CORS محدود به دامنه رابط شود.
