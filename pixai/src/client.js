import { AgentClient } from "agents/client";

const messages = document.getElementById("messages");
const form = document.getElementById("chatForm");
const input = document.getElementById("chatInput");

// Each browser profile gets its own Agent instance so personal memories
// never land in one shared conversation used by every visitor.
const DEVICE_KEY = "pixai-device-id-v1";
function getDeviceId() {
  let id = localStorage.getItem(DEVICE_KEY);
  if (!id) {
    id = typeof crypto !== "undefined" && crypto.randomUUID
      ? crypto.randomUUID()
      : "device-" + Date.now().toString(36) + "-" + Math.random().toString(36).slice(2);
    localStorage.setItem(DEVICE_KEY, id);
  }
  return id;
}

const client = new AgentClient({
  agent: "PixAgent",
  name: getDeviceId(),
  host: window.location.host,
  onError: (error) => console.error("PixAI agent connection:", error)
});

const canvas = document.getElementById("canvas");
const drawStatus = document.getElementById("drawStatus");
let currentScene = null;

function renderScene(scene) {
  if (!scene || !Array.isArray(scene.shapes)) throw new Error("نقشهٔ نقاشی قابل نمایش نیست.");
  currentScene = scene;
  const ctx = canvas.getContext("2d");
  const sx = canvas.width / 1000;
  const sy = canvas.height / 570;
  ctx.clearRect(0, 0, canvas.width, canvas.height);
  ctx.fillStyle = /^#[0-9a-fA-F]{6}$/.test(scene.background || "") ? scene.background : "#ffffff";
  ctx.fillRect(0, 0, canvas.width, canvas.height);
  for (const shape of scene.shapes.slice(0, 45)) {
    if (!shape || typeof shape !== "object") continue;
    ctx.lineWidth = Math.max(1, Math.min(24, Number(shape.strokeWidth) || 5)) * sx;
    ctx.lineCap = "round";
    ctx.lineJoin = "round";
    if (shape.type === "line") {
      ctx.beginPath();
      ctx.moveTo(shape.x1 * sx, shape.y1 * sy);
      ctx.lineTo(shape.x2 * sx, shape.y2 * sy);
      ctx.strokeStyle = shape.color;
      ctx.stroke();
    } else if (shape.type === "rect") {
      ctx.beginPath();
      ctx.rect(shape.x * sx, shape.y * sy, shape.w * sx, shape.h * sy);
      ctx.fillStyle = shape.fill;
      ctx.fill();
      ctx.strokeStyle = shape.stroke;
      ctx.stroke();
    } else if (shape.type === "ellipse") {
      ctx.beginPath();
      ctx.ellipse(shape.cx * sx, shape.cy * sy, Math.max(1, shape.rx) * sx, Math.max(1, shape.ry) * sy, 0, 0, Math.PI * 2);
      ctx.fillStyle = shape.fill;
      ctx.fill();
      ctx.strokeStyle = shape.stroke;
      ctx.stroke();
    } else if (shape.type === "polygon" && Array.isArray(shape.points) && shape.points.length >= 3) {
      ctx.beginPath();
      shape.points.forEach(([x, y], index) => index ? ctx.lineTo(x * sx, y * sy) : ctx.moveTo(x * sx, y * sy));
      ctx.closePath();
      ctx.fillStyle = shape.fill;
      ctx.fill();
      ctx.strokeStyle = shape.stroke;
      ctx.stroke();
    }
  }
}


window.editDrawing = async (prompt) => {
  const text = String(prompt || "").trim();
  if (!text) return;
  if (!currentScene) {
    drawStatus.textContent = "اول یک نقاشی بساز؛ بعد می‌تونی بگی چه چیزی حذف یا تغییر کنه.";
    return;
  }
  drawStatus.textContent = "PixAI داره نقاشی فعلی رو ویرایش می‌کنه…";
  const drawButton = document.getElementById("drawBtn");
  drawButton.disabled = true;
  try {
    const result = await client.call("editDrawing", [text, currentScene]);
    const scene = result?.shapes ? result : (result?.result?.shapes ? result.result : result?.data?.shapes ? result.data : null);
    if (!scene) throw new Error("پاسخ ویرایش از مدل دریافت نشد.");
    renderScene(scene);
    drawStatus.textContent = "ویرایش انجام شد! می‌تونی تغییر بعدی رو هم بگی.";
  } catch (error) {
    drawStatus.textContent = "ویرایش ناموفق بود: " + (error?.message || String(error));
  } finally {
    drawButton.disabled = false;
  }
};

window.draw = async (prompt, knownIntent = null) => {
  const text = String(prompt || "").trim();
  if (!text) return;
  let intent = knownIntent;
  if (!intent) {
    try {
      const classification = await client.call("classifyDrawingIntent", [text, Boolean(currentScene)]);
      intent = classification?.intent || classification?.result?.intent || classification?.data?.intent || "create";
    } catch { intent = currentScene ? "edit" : "create"; }
  }
  if (intent === "edit" && currentScene) return window.editDrawing(text);
  drawStatus.textContent = "PixAI داره طرح رو با هوش مصنوعی طراحی می‌کنه…";
  const drawButton = document.getElementById("drawBtn");
  drawButton.disabled = true;
  try {
    const result = await client.call("draw", [text]);
    const scene = result?.shapes ? result : (result?.result?.shapes ? result.result : result?.data?.shapes ? result.data : null);
    if (!scene) throw new Error("پاسخ نقاشی از مدل دریافت نشد.");
    renderScene(scene);
    drawStatus.textContent = "نقاشی اختصاصی آماده شد! می‌تونی PNG ذخیره کنی یا توضیح تازه‌ای بدی.";
  } catch (error) {
    drawStatus.textContent = "ساخت نقاشی ناموفق بود: " + (error?.message || String(error));
  } finally {
    drawButton.disabled = false;
  }
};

function addBubble(text, who = "ai") {
  const item = document.createElement("div");
  item.className = "msg " + who;
  item.textContent = text;
  messages.append(item);
  messages.scrollTop = messages.scrollHeight;
  return item;
}

document.getElementById("newChat")?.addEventListener("click", async () => {
  const button = document.getElementById("newChat"); button.disabled = true;
  try { await client.call("resetConversation", []);
    messages.replaceChildren(); addBubble("گفتگوی تازه شروع شد. چطور می‌تونم کمکت کنم؟");
  } catch (error) { addBubble("شروع گفتگوی تازه ناموفق بود: " + (error?.message || String(error))); }
  finally { button.disabled = false; }
});
const imageInput = document.getElementById("imageInput");
const imagePreview = document.getElementById("imagePreview");
const imagePreviewImg = document.getElementById("imagePreviewImg");
let selectedImage = null;
let imageGenerationMode = false;
const thinkingSelect = document.getElementById("thinkingMode");
const thinkingSettings = document.getElementById("thinkingModeSettings");
const savedThinkingMode = localStorage.getItem("pixai-thinking-mode") || "balanced";
if (thinkingSelect) {
  thinkingSelect.value = savedThinkingMode;
  thinkingSelect.addEventListener("change", () => { localStorage.setItem("pixai-thinking-mode", thinkingSelect.value); if (thinkingSettings) thinkingSettings.value = thinkingSelect.value; });
}
if (thinkingSettings) {
  thinkingSettings.value = savedThinkingMode;
  thinkingSettings.addEventListener("change", () => { localStorage.setItem("pixai-thinking-mode", thinkingSettings.value); if (thinkingSelect) thinkingSelect.value = thinkingSettings.value; });
}
document.getElementById("clearMemory")?.addEventListener("click", async () => {
  const output = addBubble("در حال پاک‌کردن یادداشت‌های حافظه…");
  try {
    await client.call("chat", ["حافظه را پاک کن", thinkingSelect?.value || "balanced"], { stream: { onChunk: chunk => { output.textContent = typeof chunk === "string" ? chunk : String(chunk?.content ?? chunk ?? ""); } } });
    if (!output.textContent.trim()) output.textContent = "درخواست پاک‌کردن حافظه ارسال شد.";
  } catch (error) { output.textContent = "پاک‌کردن حافظه ناموفق بود: " + (error?.message || String(error)); }
});
document.getElementById("attachImage")?.addEventListener("click", () => imageInput?.click());
document.getElementById("makeImage")?.addEventListener("click", () => {
  imageGenerationMode = true;
  input.placeholder = "توضیح بده چه تصویری بسازم…";
  input.focus();
  addBubble("حالت ساخت تصویر فعال شد. توضیحت را بنویس و ارسال کن.");
});
imageInput?.addEventListener("change", () => {
  const file = imageInput.files?.[0];
  if (!file) return;
  if (!["image/png", "image/jpeg", "image/webp"].includes(file.type)) { addBubble("فقط PNG، JPG و WEBP پشتیبانی می‌شوند."); imageInput.value = ""; return; }
  if (file.size > 3.5 * 1024 * 1024) { addBubble("حجم عکس باید کمتر از ۳.۵ مگابایت باشد."); imageInput.value = ""; return; }
  selectedImage = file;
  imagePreviewImg.src = URL.createObjectURL(file);
  imagePreview.hidden = false;
});
document.getElementById("removeImage")?.addEventListener("click", () => {
  selectedImage = null; imageInput.value = ""; imagePreviewImg.removeAttribute("src"); imagePreview.hidden = true;
});
function addGeneratedImage(base64) {
  const item = document.createElement("div"); item.className = "msg ai image-result";
  const img = document.createElement("img"); img.alt = "تصویر ساخته‌شده توسط PixAI"; img.src = "data:image/jpeg;base64," + base64;
  const link = document.createElement("a"); link.textContent = "ذخیرهٔ تصویر"; link.href = img.src; link.download = "pixai-image.jpg";
  item.append(img, link); messages.append(item); messages.scrollTop = messages.scrollHeight;
}
form.addEventListener("submit", async (event) => {
  event.preventDefault();
  const text = input.value.trim();
  const file = selectedImage;
  if (!text && !file) return;
  input.value = "";
  if (file) {
    addBubble((text || "این عکس را بررسی کن.") + " 📷", "user");
    const output = addBubble("PixAI داره عکس رو بررسی می‌کنه…");
    const reader = new FileReader();
    reader.onload = async () => {
      try {
        const result = await client.call("analyzeImage", [String(reader.result), text || "این عکس را توصیف کن و به نکات مهمش اشاره کن."]);
        output.textContent = result?.answer || result?.result?.answer || result?.data?.answer || "مدل بینایی پاسخی برنگرداند.";
      } catch (error) { output.textContent = "بررسی عکس ناموفق بود: " + (error?.message || String(error)); }
      messages.scrollTop = messages.scrollHeight;
    };
    reader.onerror = () => { output.textContent = "خواندن فایل عکس ناموفق بود."; };
    reader.readAsDataURL(file);
    selectedImage = null; imageInput.value = ""; imagePreview.hidden = true; imagePreviewImg.removeAttribute("src");
    return;
  }
  if (imageGenerationMode) {
    imageGenerationMode = false; input.placeholder = "پیامت رو برای PixAI بنویس…";
    addBubble("برای من تصویر بساز: " + text, "user");
    const output = addBubble("PixAI داره تصویر رو می‌سازه…");
    try {
      const result = await client.call("generateImage", [text]);
      const image = result?.image || result?.result?.image || result?.data?.image;
      if (!image) throw new Error("تصویری از مدل دریافت نشد.");
      output.remove(); addGeneratedImage(image);
    } catch (error) { output.textContent = "ساخت تصویر ناموفق بود: " + (error?.message || String(error)); }
    return;
  }
  addBubble(text, "user");
  let drawingIntent = "chat";
  try {
    const classification = await client.call("classifyDrawingIntent", [text, Boolean(currentScene)]);
    drawingIntent = classification?.intent || classification?.result?.intent || classification?.data?.intent || "chat";
  } catch { drawingIntent = "chat"; }
  if (drawingIntent === "edit" || drawingIntent === "create") {
    document.querySelector('[data-tab="draw"]').click();
    document.getElementById("drawInput").value = text;
    if (typeof window.draw === "function") window.draw(text, drawingIntent);
    return;
  }
  const output = addBubble("PixAI داره فکر می‌کنه و اگر لازم باشه وب رو می‌گرده…");
  let receivedText = false;
  const mode = thinkingSelect?.value || "balanced";
  try {
    await client.call("chat", [text, mode], {
      stream: {
        onChunk: (chunk) => {
          if (!receivedText) { output.textContent = ""; receivedText = true; }
          const value = typeof chunk === "string" ? chunk : (chunk && typeof chunk.content === "string" ? chunk.content : String(chunk ?? ""));
          output.textContent += value; messages.scrollTop = messages.scrollHeight;
        },
        onDone: () => { if (!receivedText) output.textContent = "پاسخی دریافت نشد."; },
        onError: (error) => { output.textContent = "ارتباط با PixAI با خطا روبه‌رو شد: " + String(error); }
      }
    });
  } catch (error) { output.textContent = "ارتباط با PixAI برقرار نشد: " + (error?.message || String(error)); }
});
