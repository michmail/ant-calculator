// ИИ-прокси для Ant Legion Helper (Cloudflare Workers).
// Что делает: проверяет токен пользователя, берёт кадр экрана, спрашивает модель и возвращает чтение экрана или действия.
// Чего НЕ делает: не сохраняет кадры и ответы, не пишет их в логи. Ключ модели (AI_KEY) и секрет токенов (TOKEN_SECRET) лежат
// только в секретах Cloudflare, в приложении их нет.

const TASKS = ["tetra", "calc", "trap", "flower"];
const MAX_BODY = 1_500_000;
const FREE_STEPS_DEFAULT = 40;

const enc = new TextEncoder();

async function hmacHex(secret, msg) {
  const key = await crypto.subtle.importKey("raw", enc.encode(secret), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
  const sig = new Uint8Array(await crypto.subtle.sign("HMAC", key, enc.encode(msg)));
  return Array.from(sig, (b) => b.toString(16).padStart(2, "0")).join("");
}

function same(a, b) {
  if (a.length !== b.length) return false;
  let r = 0;
  for (let i = 0; i < a.length; i++) r |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return r === 0;
}

// Токен: ANT1.<план F|P>.<срок, unix-секунды>.<подпись>
export async function checkToken(token, secret, nowSec) {
  const p = String(token || "").split(".");
  if (p.length !== 4 || p[0] !== "ANT1" || !/^[FP]$/.test(p[1]) || !/^\d{9,12}$/.test(p[2])) return { ok: false, why: "bad" };
  const good = await hmacHex(secret, `${p[0]}.${p[1]}.${p[2]}`);
  if (!same(good, p[3])) return { ok: false, why: "bad" };
  const exp = Number(p[2]);
  if (exp < nowSec) return { ok: false, why: "expired" };
  return { ok: true, plan: p[1], exp, id: p[3].slice(0, 24) };
}

const COMMON = `Ты читаешь скриншот мобильной игры и отвечаешь ТОЛЬКО одним JSON-объектом без пояснений и без markdown.
Все координаты — доли от размеров кадра от 0 до 1 (x вправо, y вниз). Если игры нужного вида на экране нет, верни {"kind":"need_user","message":"что нужно открыть"}.
Если на экране загрузка или анимация, верни {"kind":"wait","message":"ждём"}. Если задача уже выполнена, верни {"kind":"done","message":"..."}.`;

const PROMPTS = {
  tetra: `${COMMON}
Задача: игра «Тетрамино» — поле 9×9 клеток и три фигуры внизу. Верни:
{"kind":"reading","board":"81 символ по строкам сверху вниз, 1 — клетка занята, 0 — пуста","pieces":[ФИГУРА1,ФИГУРА2,ФИГУРА3],"boardRect":[x,y,ширина,высота],"slots":[[cx,cy],[cx,cy],[cx,cy]]}
ФИГУРА — массив строк из символов # (клетка) и . (пусто), например ["##","#."], либо null, если слот пуст.
boardRect — прямоугольник именно игрового поля 9×9. slots — центры трёх фигур на экране в том же порядке, что и pieces.`,
  trap: `${COMMON}
Задача: игра «Муравьи в ловушке» — поле 5×5 клеток. Верни:
{"kind":"reading","mode":"avoid или create","opened":"25 символов по строкам сверху вниз, 1 — клетка уже открыта, 0 — нет","scheme":номер схемы 1–8 в режиме create или 0,"boardRect":[x,y,ширина,высота]}`,
  calc: `${COMMON}
Задача: калькулятор прокачки войск. Цель пользователя: {GOAL}. Сравни доступные варианты на экране, выбери лучший под цель и верни действия:
{"kind":"actions","message":"что и почему","actions":[{"type":"tap","x":0.5,"y":0.5,"note":"..."}]}
Типы действий: tap (x,y), swipe (x,y,x2,y2,ms), wait (ms), back. Не больше 8 действий за раз; после них будет новый кадр.`,
  flower: `${COMMON}
Задача: «Цветочная доска» — расставить цветы на доске для лучших комбинаций. Верни действия:
{"kind":"actions","message":"что и почему","actions":[{"type":"tap","x":0.5,"y":0.5,"note":"..."}]}
Типы действий: tap (x,y), swipe (x,y,x2,y2,ms), wait (ms), back. Не больше 8 действий за раз; после них будет новый кадр.`,
};

function jsonResp(obj, status = 200) {
  return new Response(JSON.stringify(obj), { status, headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" } });
}

function extractJson(text) {
  const a = text.indexOf("{"), b = text.lastIndexOf("}");
  if (a < 0 || b <= a) throw new Error("no json");
  return JSON.parse(text.slice(a, b + 1));
}

async function askModel(env, task, body) {
  const goal = body.goal === "power" ? "мощь" : body.goal === "strength" ? "сила" : "сам выбери, что выгоднее: мощь или сила";
  const system = PROMPTS[task].replace("{GOAL}", goal);
  const hint = Array.isArray(body.recent) && body.recent.length ? `Недавние шаги: ${body.recent.slice(-6).join(" | ").slice(0, 600)}` : "Это первый шаг.";
  const ctl = new AbortController();
  const timer = setTimeout(() => ctl.abort(), 40000);
  try {
    const r = await fetch(`${String(env.AI_BASE_URL).replace(/\/$/, "")}/chat/completions`, {
      method: "POST",
      headers: { "content-type": "application/json", authorization: `Bearer ${env.AI_KEY}` },
      signal: ctl.signal,
      body: JSON.stringify({
        model: env.AI_MODEL,
        temperature: 0,
        max_tokens: 800,
        messages: [
          { role: "system", content: system },
          { role: "user", content: [{ type: "text", text: hint }, { type: "image_url", image_url: { url: `data:image/jpeg;base64,${body.image}` } }] },
        ],
      }),
    });
    if (!r.ok) throw new Error(`provider ${r.status}`);
    const data = await r.json();
    const text = data?.choices?.[0]?.message?.content;
    if (typeof text !== "string") throw new Error("empty");
    return extractJson(text);
  } finally {
    clearTimeout(timer);
  }
}

export default {
  async fetch(req, env) {
    if (req.method !== "POST") return jsonResp({ kind: "error", message: "not found" }, 404);
    const nowSec = Math.floor(Date.now() / 1000);

    const auth = req.headers.get("authorization") || "";
    // REQUIRE_TOKEN = "0" — режим проверки: токен не нужен (включать только на время тестов, иначе чужие потратят ваш ИИ)
    const open = String(env.REQUIRE_TOKEN) === "0";
    const t = open ? { ok: true, plan: "P", exp: nowSec + 3600, id: "open" } : await checkToken(auth.replace(/^Bearer\s+/i, ""), env.TOKEN_SECRET, nowSec);
    if (!t.ok) return jsonResp({ kind: "error", message: t.why === "expired" ? "подписка истекла" : "токен не принят" }, 401);

    const device = (req.headers.get("x-device") || "").slice(0, 64);
    if (env.KV && !open) {
      // токен привязывается к первому устройству, которое его использовало
      const k = `dev:${t.id}`;
      const bound = await env.KV.get(k);
      if (!bound) await env.KV.put(k, device, { expirationTtl: Math.max(60, t.exp - nowSec + 86400) });
      else if (bound !== device) return jsonResp({ kind: "error", message: "токен уже привязан к другому устройству" }, 403);
      if (t.plan === "F") {
        const day = Math.floor(nowSec / 86400), uk = `use:${t.id}:${day}`;
        const used = Number(await env.KV.get(uk)) || 0;
        if (used >= Number(env.FREE_STEPS || FREE_STEPS_DEFAULT)) return jsonResp({ kind: "error", message: "бесплатный лимит на сегодня исчерпан" }, 429);
        await env.KV.put(uk, String(used + 1), { expirationTtl: 172800 });
      }
    }

    if (Number(req.headers.get("content-length") || 0) > MAX_BODY) return jsonResp({ kind: "error", message: "кадр слишком большой" }, 413);
    let body;
    try {
      body = await req.json();
    } catch {
      return jsonResp({ kind: "error", message: "плохой запрос" }, 400);
    }
    if (!body || !TASKS.includes(body.task) || typeof body.image !== "string" || body.image.length < 100 || body.image.length > MAX_BODY) {
      return jsonResp({ kind: "error", message: "плохой запрос" }, 400);
    }

    try {
      const out = await askModel(env, body.task, body);
      if (!out || typeof out !== "object" || typeof out.kind !== "string") throw new Error("shape");
      return jsonResp(out);
    } catch {
      return jsonResp({ kind: "error", message: "ИИ сейчас не отвечает, попробуйте ещё раз" }, 502);
    }
  },
};
