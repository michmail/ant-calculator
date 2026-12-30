ИИ-сервер для Ant Legion Helper (Cloudflare Workers, бесплатно)

ЧТО НУЖНО
  1. Аккаунт Cloudflare (бесплатный) и Node.js на компьютере.
  2. Сервис с ИИ, у которого есть OpenAI-совместимый адрес (…/v1/chat/completions) и модель, понимающая картинки.
     Адрес и модель впишите в wrangler.toml (AI_BASE_URL, AI_MODEL).

ЗАПУСК (в папке server)
  npm i -g wrangler
  wrangler login
  wrangler secret put AI_KEY          (вставьте ключ ИИ-сервиса — он хранится только в Cloudflare)
  wrangler secret put TOKEN_SECRET    (придумайте длинный случайный секрет для подписи токенов)
  wrangler deploy
  Появится адрес вида https://ant-ai.ИМЯ.workers.dev — впишите его в app/src/main/java/ru/antlegion/helper/ui/Config.java
  (AI_SERVER_URL) и пересоберите приложение.

ПРИВЯЗКА К УСТРОЙСТВУ И ЛИМИТ БЕСПЛАТНОГО ПЛАНА (по желанию)
  wrangler kv namespace create KV
  Вставьте выданный id в wrangler.toml (блок kv_namespaces) и снова wrangler deploy.

ТОКЕН ДЛЯ ПРОВЕРКИ
  TOKEN_SECRET=ваш_секрет node make-token.mjs F 30     (F — бесплатный: 40 шагов в сутки; P — платный; 30 — дней)
  Токен вставляется в приложении: «Автопилот ИИ» → «Доступ к ИИ» → «Вставить токен из буфера».
  После оплаты подписки токены будет выдавать сайт тем же способом (подпись и формат те же).

БЕЗОПАСНОСТЬ
  Кадры и ответы сервер не сохраняет и не пишет в журнал. Ключ ИИ и секрет токенов — только в секретах Cloudflare.
  Не присылайте мне ключи и секреты в чат и не кладите их в архивы.

ПРОВЕРКА САМОГО СЕРВЕРА: node test.mjs
