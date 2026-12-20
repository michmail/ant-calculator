// Проверка ИИ-сервиса до развёртывания: понимает ли модель картинки, сколько это длится и стоит.
// Ключ берётся из переменной окружения и никуда не отправляется, кроме адреса сервиса.
//
//   Список моделей:   AI_BASE_URL=https://api.proxyapi.ru/v1 AI_KEY=ваш_ключ node test-provider.mjs --models flash
//   Проверка картинки: AI_BASE_URL=... AI_KEY=... AI_MODEL=google/ИМЯ node test-provider.mjs скриншот.jpg
//
// Windows (PowerShell):  $env:AI_BASE_URL="https://api.proxyapi.ru/v1"; $env:AI_KEY="ваш_ключ"; $env:AI_MODEL="google/ИМЯ"; node test-provider.mjs скриншот.jpg
import { readFileSync } from "node:fs";

const base = String(process.env.AI_BASE_URL || "").replace(/\/$/, "");
const key = process.env.AI_KEY || "";
if (!base || !key) { console.log("Задайте AI_BASE_URL и AI_KEY (см. комментарий в начале файла)."); process.exit(1); }

if (process.argv[2] === "--models") {
  const mask = (process.argv[3] || "").toLowerCase();
  const r = await fetch(`${base}/models`, { headers: { authorization: `Bearer ${key}` } });
  if (!r.ok) { console.log("Ошибка", r.status, (await r.text()).slice(0, 300)); process.exit(1); }
  const j = await r.json();
  const ids = (j.data || j.models || []).map((m) => m.id || m.name).filter((x) => x && x.toLowerCase().includes(mask)).sort();
  console.log(ids.join("\n") || "ничего не найдено");
  process.exit(0);
}

const file = process.argv[2];
const model = process.env.AI_MODEL || "";
if (!file || !model) { console.log("Нужны файл картинки и AI_MODEL."); process.exit(1); }
const buf = readFileSync(file);
const mime = /\.png$/i.test(file) ? "image/png" : "image/jpeg";
const t0 = Date.now();
const r = await fetch(`${base}/chat/completions`, {
  method: "POST",
  headers: { "content-type": "application/json", authorization: `Bearer ${key}` },
  body: JSON.stringify({
    model, temperature: 0, max_tokens: 600,
    messages: [{ role: "user", content: [
      { type: "text", text: "Это скриншот мобильной игры. Опиши по-русски: что за экран, есть ли игровое поле, сколько на нём клеток по горизонтали и вертикали, какие фигуры или кнопки видны внизу. Затем верни JSON {\"cols\":число,\"rows\":число}." },
      { type: "image_url", image_url: { url: `data:${mime};base64,${buf.toString("base64")}` } },
    ] }],
  }),
});
const sec = ((Date.now() - t0) / 1000).toFixed(1);
const text = await r.text();
if (!r.ok) { console.log("Ошибка", r.status, text.slice(0, 500)); process.exit(1); }
const j = JSON.parse(text);
console.log(`Время ответа: ${sec} с`);
console.log("Токены:", JSON.stringify(j.usage || {}));
console.log("Ответ модели:\n" + (j.choices?.[0]?.message?.content ?? text.slice(0, 500)));
