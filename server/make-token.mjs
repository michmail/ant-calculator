// Выдать токен вручную (для проверки): TOKEN_SECRET=... node make-token.mjs F 30   → пробный на 30 дней (план F), P — платный.
import { createHmac } from "node:crypto";

const plan = (process.argv[2] || "F").toUpperCase();
const days = Number(process.argv[3] || 30);
const secret = process.env.TOKEN_SECRET;
if (!secret || !/^[FP]$/.test(plan) || !(days > 0)) {
  console.error("Использование: TOKEN_SECRET=секрет node make-token.mjs <F|P> <дней>");
  process.exit(1);
}
const exp = Math.floor(Date.now() / 1000) + Math.round(days * 86400);
const head = `ANT1.${plan}.${exp}`;
console.log(`${head}.${createHmac("sha256", secret).update(head).digest("hex")}`);
