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

function addBubble(text, who = "ai") {
  const item = document.createElement("div");
  item.className = "msg " + who;
  item.textContent = text;
  messages.append(item);
  messages.scrollTop = messages.scrollHeight;
  return item;
}

form.addEventListener("submit", async (event) => {
  event.preventDefault();
  const text = input.value.trim();
  if (!text) return;

  input.value = "";
  addBubble(text, "user");

  if (/(بکش|نقاشی|عکس بساز|تصویر بساز)/.test(text)) {
    document.querySelector('[data-tab="draw"]').click();
    document.getElementById("drawInput").value = text;
    if (typeof window.draw === "function") window.draw(text);
    return;
  }

  const output = addBubble("PixAI داره فکر می‌کنه و اگر لازم باشه وب رو می‌گرده…");
  let receivedText = false;

  try {
    await client.call("chat", [text], {
      stream: {
        onChunk: (chunk) => {
        if (!receivedText) {
          output.textContent = "";
          receivedText = true;
        }
        const value = typeof chunk === "string"
          ? chunk
          : (chunk && typeof chunk.content === "string" ? chunk.content : String(chunk ?? ""));
        output.textContent += value;
        messages.scrollTop = messages.scrollHeight;
      },
        onDone: () => {
          if (!receivedText) output.textContent = "پاسخی دریافت نشد.";
        },
        onError: (error) => {
          output.textContent = "ارتباط با PixAI با خطا روبه‌رو شد: " + String(error);
        }
      }
    });
  } catch (error) {
    output.textContent = "ارتباط با PixAI برقرار نشد. تنظیمات Worker را بررسی کن: " + (error?.message || String(error));
  }
});