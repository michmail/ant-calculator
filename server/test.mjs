import worker, { checkToken } from "./worker.js";
import { createHmac } from "node:crypto";

let ok = 0, bad = 0;
const check = (c, w) => (c ? ok++ : (bad++, console.log("FAIL:", w)));

const SECRET = "test-secret";
const now = Math.floor(Date.now() / 1000);
const mk = (plan, exp, secret = SECRET) => {
  const h = `ANT1.${plan}.${exp}`;
  return `${h}.${createHmac("sha256", secret).update(h).digest("hex")}`;
};
const kvStore = new Map();
const KV = { get: async (k) => kvStore.get(k) ?? null, put: async (k, v) => void kvStore.set(k, v) };
const env = { TOKEN_SECRET: SECRET, AI_KEY: "k", AI_BASE_URL: "https://p.test/v1", AI_MODEL: "m", KV, FREE_STEPS: "3" };

let providerCalls = 0, lastProviderBody = null, providerAnswer;
globalThis.fetch = async (url, init) => {
  providerCalls++;
  lastProviderBody = JSON.parse(init.body);
  return new Response(JSON.stringify({ choices: [{ message: { content: providerAnswer } }] }), { status: 200 });
};

const img = "A".repeat(400);
const req = (token, body, device = "dev1", method = "POST") =>
  new Request("https://w.test/", { method, headers: { authorization: `Bearer ${token}`, "x-device": device, "content-type": "application/json" }, body: method === "POST" ? JSON.stringify(body) : undefined });
const good = { v: 1, task: "tetra", goal: "auto", step: 1, recent: ["a"], image: img };

// токены
check((await checkToken(mk("P", now + 100), SECRET, now)).ok, "valid token");
check(!(await checkToken(mk("P", now - 5), SECRET, now)).ok, "expired");
check(!(await checkToken(mk("P", now + 100, "other"), SECRET, now)).ok, "wrong secret");
check(!(await checkToken("garbage", SECRET, now)).ok, "garbage");

// без токена и с плохим
check((await worker.fetch(req("", good), env)).status === 401, "no token 401");
check((await worker.fetch(req(mk("P", now - 5), good), env)).status === 401, "expired 401");
check((await worker.fetch(req("x", good, "d", "GET"), env)).status === 404, "GET 404");

// успешный запрос
providerAnswer = 'Вот ответ: {"kind":"reading","board":"' + "0".repeat(81) + '"}';
const P = mk("P", now + 3600);
let r = await worker.fetch(req(P, good), env);
check(r.status === 200 && (await r.json()).kind === "reading", "tetra ok");
check(lastProviderBody.messages[1].content[1].image_url.url.startsWith("data:image/jpeg;base64,"), "image passed");
check(lastProviderBody.messages[0].content.includes("Тетрамино"), "tetra prompt");

// цель для калькулятора попадает в запрос
providerAnswer = '{"kind":"actions","actions":[]}';
await worker.fetch(req(P, { ...good, task: "calc", goal: "power" }), env);
check(lastProviderBody.messages[0].content.includes("мощь"), "goal in prompt");

// плохие тела
check((await worker.fetch(req(P, { ...good, task: "hack" }), env)).status === 400, "bad task 400");
check((await worker.fetch(req(P, { ...good, image: "x" }), env)).status === 400, "bad image 400");

// привязка к устройству
check((await worker.fetch(req(P, good, "other-device"), env)).status === 403, "device binding 403");

// мусор от модели
providerAnswer = "извините, не могу";
r = await worker.fetch(req(P, good), env);
check(r.status === 502, "model garbage → 502");

// бесплатный лимит
providerAnswer = '{"kind":"wait"}';
const F = mk("F", now + 3600);
let last;
for (let i = 0; i < 4; i++) last = await worker.fetch(req(F, good), env);
check(last.status === 429, "free limit 429");

// без KV: работает без привязки и лимита
const env2 = { ...env, KV: undefined };
check((await worker.fetch(req(F, good, "anything"), env2)).status === 200, "no KV ok");

// кадры не сохраняются: KV содержит только служебные ключи
check([...kvStore.keys()].every((k) => k.startsWith("dev:") || k.startsWith("use:")), "nothing stored but counters");

// режим проверки без токена
const envOpen = { ...env, REQUIRE_TOKEN: "0", KV: undefined };
providerAnswer = '{"kind":"wait"}';
check((await worker.fetch(req("", good), envOpen)).status === 200, "open mode works without token");
check((await worker.fetch(req("", good), { ...env, REQUIRE_TOKEN: "1" })).status === 401, "REQUIRE_TOKEN=1 needs token");

console.log(`worker test ok=${ok} bad=${bad}`);
process.exit(bad ? 1 : 0);
