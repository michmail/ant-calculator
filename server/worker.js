// ИИ-прокси для Ant Legion Helper (Cloudflare Workers).
// Что делает: проверяет токен пользователя, берёт кадр экрана, спрашивает модель и возвращает чтение экрана или действия.
// Чего НЕ делает: не сохраняет кадры и ответы, не пишет их в логи. Ключ модели (AI_KEY) и секрет токенов (TOKEN_SECRET) лежат
// только в секретах Cloudflare, в приложении их нет.

const TASKS = ["tetra", "calc", "trap", "flower", "sort", "adv", "hex", "amber", "legacy"];
const VERSION = "v5.5";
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
Игрок нажимает сам: действия — это подсказки на экране. Типы: tap (x,y), swipe (x,y,x2,y2,ms), back. Не больше 6 действий, в порядке выполнения. В note — коротко, что нажать (до 40 символов); в message — до 100 символов, зачем.`,
  flower: `${COMMON}
Задача: «Цветочная доска» — расставить цветы на доске для лучших комбинаций. Верни действия:
{"kind":"actions","message":"что и почему","actions":[{"type":"tap","x":0.5,"y":0.5,"note":"..."}]}
Игрок нажимает сам: действия — это подсказки на экране. Типы: tap (x,y), swipe (x,y,x2,y2,ms), back. Не больше 6 действий, в порядке выполнения. В note — коротко, что нажать (до 40 символов); в message — до 100 символов, зачем.`,
  sort: `${COMMON}
Задача: игра «Сортировка колб» (Water Sort) — несколько колб с цветными слоями. Верни:
{"kind":"reading","flasks":[{"x":0.2,"y":0.4,"c":"abca"}, ...],"cap":4}
По одному объекту на каждую колбу слева направо и сверху вниз. x,y — центр колбы (доли кадра). c — цвета слоёв СНИЗУ ВВЕРХ буквами: a красный, b оранжевый, c жёлтый, d салатовый, e зелёный, f бирюзовый, g голубой, h синий, i фиолетовый, j розовый, k коричневый, l серый, m белый, n чёрный; закрытая клетка (вопросительный знак) — "?". Пустая колба — "". cap — сколько клеток помещается в колбе. Одинаковые по виду оттенки обозначай одной буквой.`,
  adv: `${COMMON}
Задача: экран боя в «Приключениях» — строй врагов 3×3 (босс в центре). Верни:
{"kind":"reading","enemies":["fighter","shooter","scout","fighter","fighter","shooter","scout","","fighter"],"boss":true}
enemies — ровно 9 слов по строкам слева направо и сверху вниз: fighter (боец), shooter (стрелок), scout (разведчик) или "" если клетка пуста. boss — есть ли босс в центре.`,
  hex: `${COMMON}
Задача: игра «Уничтожение блоков» — поле из шестиугольников (радиус 3, 37 клеток) и три группы плиток внизу. Верни:
{"kind":"reading","rows":[[{"x":0.4,"y":0.2,"t":"o","s":"ab"}, ...], ...7 рядов...],"tray":[{"x":0.2,"y":0.85,"g":"abc"},{"x":0.5,"y":0.85,"g":"d"},{"x":0.8,"y":0.85,"g":"ee"}]}
rows — РОВНО 7 рядов поля сверху вниз; в рядах слева направо ровно 4, 5, 6, 7, 6, 5, 4 клеток. Для каждой клетки: x,y — центр (доли кадра), t — "o" открыта, "h" скрыта туманом (знак вопроса), "l" закрыта замком; s — стопка плиток СНИЗУ ВВЕРХ буквами цветов: a красный, b синий, c зелёный, d жёлтый, e фиолетовый, f оранжевый ("" если пусто). tray — три группы плиток внизу слева направо; g — плитки группы снизу вверх теми же буквами ("" если группа уже использована), x,y — центр группы.`,
  amber: `${COMMON}
Задача: экран получения наследий из янтаря. Верни: {"kind":"reading","type":1,"progress":40}
type — какой янтарь выбран или открыт: 0 обычный, 1 редкий, 2 эпический. progress — заполнение полосы прогресса мифического в процентах (0–100); если полосы не видно — 0.`,
  legacy: `${COMMON}
Задача: экран со списком наследий игрока. Верни: {"kind":"reading","names":["Название 1","Название 2"]}
names — названия всех наследий, которые игрок уже ПОЛУЧИЛ и которые видны на экране (как написано в игре, по-русски). Не выдумывай названия, которых не видно.`,
};

let ORIGIN = "*";
const CORS = () => ({
  "access-control-allow-origin": ORIGIN,
  "access-control-allow-headers": "content-type, authorization, x-device",
  "access-control-allow-methods": "POST, OPTIONS",
  "access-control-max-age": "86400",
});

function jsonResp(obj, status = 200) {
  return new Response(JSON.stringify(obj), { status, headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store", ...CORS() } });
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
    if (!r.ok) throw new Error(`provider ${r.status}: ${(await r.text().catch(() => "")).slice(0, 300)}`);
    const data = await r.json();
    const text = data?.choices?.[0]?.message?.content;
    if (typeof text !== "string") throw new Error("empty");
    return extractJson(text);
  } finally {
    clearTimeout(timer);
  }
}

// Страница проверки (только в режиме без токена): открыть адрес сервера в браузере, выбрать скриншот, нажать кнопку.
const TEST_PAGE = `<!doctype html><html lang="ru"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Проверка ИИ ${VERSION}</title><style>
body{font-family:system-ui,sans-serif;background:#1c130c;color:#f3e6cf;margin:0;padding:16px;max-width:640px}
h1{font-size:20px}select,button,input{font-size:16px;margin:6px 0;padding:10px;width:100%;box-sizing:border-box;border-radius:8px;border:1px solid #6b4a25;background:#2c1f14;color:#f3e6cf}
button{background:#f39a1a;color:#201004;font-weight:700;border:0}pre{white-space:pre-wrap;word-break:break-word;background:#2c1f14;padding:10px;border-radius:8px;font-size:13px}
.s{font-size:13px;opacity:.8}</style></head><body>
<h1>Проверка ИИ ${VERSION}</h1>
<div class="s">Страница работает только пока в настройках сервера REQUIRE_TOKEN = 0. Ключ ИИ здесь не вводится.</div>
<select id="t"><option value="tetra">Тетрамино</option><option value="trap">Муравьи в ловушке</option><option value="calc">Калькулятор войск</option><option value="flower">Цветочная доска</option></select>
<input id="f" type="file" accept="image/*">
<button id="go">Отправить скриншот</button>
<button id="ml" style="background:#4a3220;color:#f3e6cf">Показать модели Gemini Flash (подсказка по имени)</button>
<pre id="o">Выберите скриншот игры и нажмите «Отправить».</pre>
<script>
const o=document.getElementById("o");
function shrink(file,max){return new Promise((ok,no)=>{const i=new Image();i.onload=()=>{const k=Math.min(1,max/Math.max(i.width,i.height));const c=document.createElement("canvas");c.width=Math.round(i.width*k);c.height=Math.round(i.height*k);c.getContext("2d").drawImage(i,0,0,c.width,c.height);ok(c.toDataURL("image/jpeg",0.72).split(",")[1]);};i.onerror=()=>no(new Error("не удалось открыть картинку"));i.src=URL.createObjectURL(file);});}
document.getElementById("go").onclick=async()=>{
  const f=document.getElementById("f").files[0];if(!f){o.textContent="Сначала выберите скриншот.";return;}
  o.textContent="Отправляю…";const t0=Date.now();
  try{const img=await shrink(f,1024);
    const r=await fetch(location.pathname,{method:"POST",headers:{"content-type":"application/json","x-device":"test-page"},body:JSON.stringify({v:1,task:document.getElementById("t").value,goal:"auto",step:1,recent:[],image:img})});
    const j=await r.json();o.textContent="Время: "+((Date.now()-t0)/1000).toFixed(1)+" с, размер кадра: "+Math.round(img.length/1024)+" КБ\\nHTTP "+r.status+"\\n\\n"+JSON.stringify(j,null,2);
  }catch(e){o.textContent="Ошибка: "+e.message;}
};
document.getElementById("ml").onclick=async()=>{
  o.textContent="Запрашиваю список…";
  try{const r=await fetch("models?q=flash");o.textContent=await r.text();}catch(e){o.textContent="Ошибка: "+e.message;}
};
</script></body></html>`;

// Единый счётчик уникальных установок. Идентификатор устройства хешируется и не хранится открытым.
const TEST_DEADLINE = Date.parse("2026-12-28T10:00:00Z"); // 13:00 Москва (UTC+3)

export class VisitorCounter {
  constructor(state) { this.state = state; }
  async fetch(req) {
    const url = new URL(req.url);
    if (url.pathname === "/visit" && req.method === "POST") {
      let body;
      try { body = await req.json(); } catch { return jsonResp({ error: "bad request" }, 400); }
      const raw = String(body.id || "").slice(0, 256);
      if (!raw) return jsonResp({ error: "missing id" }, 400);
      const digest = new Uint8Array(await crypto.subtle.digest("SHA-256", enc.encode(raw)));
      const key = "device:" + Array.from(digest, b => b.toString(16).padStart(2, "0")).join("");
      const count = await this.state.storage.transaction(async tx => {
        const exists = await tx.get(key);
        let total = Number(await tx.get("total") || 0);
        if (!exists) { await tx.put(key, true); total += 1; await tx.put("total", total); }
        return total;
      });
      return jsonResp({ count });
    }
    if (url.pathname === "/stats" && req.method === "GET") {
      return jsonResp({ count: Number(await this.state.storage.get("total") || 0) });
    }
    return jsonResp({ error: "not found" }, 404);
  }
}

export default {
  async fetch(req, env) {
    // ALLOW_ORIGIN — адрес вашего сайта (например https://example.ru); по умолчанию любой (для проверки)
    ORIGIN = String(env.ALLOW_ORIGIN || "*");
    if (req.method === "GET" && new URL(req.url).pathname.endsWith("/status")) {
      return jsonResp({ locked: Date.now() >= TEST_DEADLINE, deadline: "2026-12-28T13:00:00+03:00" });
    }
    const routePath = new URL(req.url).pathname.replace(/\\/+$/, "");
    if ((routePath.endsWith("/visit") && req.method === "POST") || (routePath.endsWith("/stats") && req.method === "GET")) {
      if (!env.VISITORS) return jsonResp({ error: "analytics is not configured" }, 503);
      const id = env.VISITORS.idFromName("ant-calculator-global");
      return env.VISITORS.get(id).fetch(new Request("https://counter" + routePath, req));
    }
    if (req.method === "OPTIONS") return new Response(null, { status: 204, headers: CORS() });
    const open = String(env.REQUIRE_TOKEN) === "0";
    // Режим проверки (без токена): страница проверки и список моделей поставщика
    if (req.method === "GET" && open) {
      const u = new URL(req.url);
      if (u.pathname.endsWith("/models")) {
        try {
          const r = await fetch(`${String(env.AI_BASE_URL).replace(/\/$/, "")}/models`, { headers: { authorization: `Bearer ${env.AI_KEY}` } });
          if (!r.ok) return new Response(`Ошибка поставщика: HTTP ${r.status}\n${(await r.text()).slice(0, 300)}`, { status: 502, headers: { "content-type": "text/plain; charset=utf-8" } });
          const j = await r.json();
          const q = (u.searchParams.get("q") || "").toLowerCase();
          const ids = (j.data || j.models || []).map((m) => m.id || m.name).filter((x) => x && x.toLowerCase().includes(q)).sort();
          return new Response(ids.join("\n") || "ничего не найдено", { headers: { "content-type": "text/plain; charset=utf-8" } });
        } catch (e) {
          return new Response("Ошибка: " + String(e.message || e).slice(0, 200), { status: 502, headers: { "content-type": "text/plain; charset=utf-8" } });
        }
      }
      return new Response(TEST_PAGE, { headers: { "content-type": "text/html; charset=utf-8", "cache-control": "no-store" } });
    }
    if (req.method === "GET") {
      const key = env.AI_KEY ? "задан" : "НЕ задан";
      return new Response(`ant-ai ${VERSION}: сервер работает.\nРежим проверки выключен: REQUIRE_TOKEN = «${env.REQUIRE_TOKEN === undefined ? "не задана" : String(env.REQUIRE_TOKEN)}», а должно быть 0.\nКлюч ИИ: ${key}. Модель: ${env.AI_MODEL || "не задана"}.`, { headers: { "content-type": "text/plain; charset=utf-8", "cache-control": "no-store" } });
    }
    if (req.method !== "POST") return jsonResp({ kind: "error", message: "not found" }, 404);
    const nowSec = Math.floor(Date.now() / 1000);

    const auth = req.headers.get("authorization") || "";
    // REQUIRE_TOKEN = "0" — режим проверки: токен не нужен (включать только на время тестов, иначе чужие потратят ваш ИИ)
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
    } catch (e) {
      return jsonResp({ kind: "error", message: "ИИ сейчас не отвечает, попробуйте ещё раз", ...(open ? { detail: String(e && e.message || e).slice(0, 400) } : {}) }, 502);
    }
  },
};
