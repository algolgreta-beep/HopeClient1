import { initScene } from "./scene.js";

/* ===================== настройки ===================== */
const CONFIG = {
  name: "Hope",
  telegram: "https://t.me/berberbaraha",
  tgHandle: "@berberbaraha",
  download: "/download/launcher", // лаунчер, отдаётся самим бекендом с этого домена
  version: "1.21.4",
  versionNext: "1.21.11", // показываем как "скоро", лаунчер пока ставит version выше
  beta: { rub: 400, uah: 200, days: 90 },
  // адвент-календарь: окон в декабре, шанс промокода, скидки, шанс ключа на 4 ч (иначе 1 ч)
  advent: { days: 31, promoChance: 0.45, promoPcts: [10, 10, 15, 15, 20, 25], longKeyChance: 0.35, promoDays: 7 },
  // База API сервера лицензий (server/). Нужна, чтобы сайт видел баны за дамп
  // памяти/взлом защиты, которые ставит сервер. Пусто = проверка отключена.
  api: "",
  // Ники (в нижнем регистре), которым при регистрации сразу даётся роль admin.
  // Всем остальным админка НЕ выдаётся - роль повышает уже существующий админ.
  // Впиши сюда свой ник, чтобы получить доступ к панели на свежем сайте.
  admins: ["polar"],
};

/* ===================== роли и права =====================
   Право = что можно делать в админке. Роль = набор прав.
   admin = все права. hasPerm проверяет право у роли пользователя. */
const PERMS = {
  view: "Просмотр панели",
  users: "Управление пользователями",
  keys: "Ключи беты",
  roles: "Роли и права",
  logs: "Логи и аудит",
  settings: "Настройки сайта",
};
const DEFAULT_ROLES = {
  admin: { perms: ["all"], builtin: true },
  developer: { perms: ["view", "users", "keys", "logs"], builtin: true },
  support: { perms: ["view", "users", "logs"], builtin: true },
  user: { perms: [], builtin: true },
};
let serverRoles = structuredClone(DEFAULT_ROLES);
async function adminRequest(url, body) {
  const response = await fetch((CONFIG.api || '') + url, {
    method:body ? 'POST' : 'GET', cache:'no-store',
    headers:{Authorization:'Bearer ' + adminBearer(), ...(body ? {'Content-Type':'application/json'} : {})},
    ...(body ? {body:JSON.stringify(body)} : {})
  });
  const data = await response.json();
  if (!response.ok) throw new Error(data.error || 'Ошибка сервера');
  return data;
}
const roleStore = {
  all() { return structuredClone(serverRoles); },
  async save(roles) {
    const data = await adminRequest('/api/admin/roles', {roles});
    serverRoles = data.roles;
  },
  async refresh() {
    const data = await adminRequest('/api/roles');
    serverRoles = data.roles;
  },
};
function rolePerms(roleName) {
  const r = roleStore.all()[roleName];
  return r ? r.perms : [];
}
function hasPerm(u, perm) {
  if (!u) return false;
  const p = rolePerms(u.role);
  return p.includes("all") || p.includes(perm);
}

/* ===================== префиксы ===================== */
const PREFIXES = {
  admin: { label: "Admin", color: "#f87171" },
  dev: { label: "Dev", color: "#fb923c" },
  moder: { label: "Moder", color: "#60a5fa" },
  helper: { label: "Helper", color: "#34d399" },
  media: { label: "Media", color: "#f472b6" },
  beta: { label: "Beta", color: "#e4e4e7" },
  tester: { label: "Tester", color: "#a78bfa" },
  friend: { label: "Friend", color: "#facc15" },
  vip: { label: "VIP", color: "#fde68a" },
};
function badge(u, small) {
  const p = PREFIXES[u?.prefix];
  if (!p) return "";
  return `<span class="pfx${small ? " sm" : ""}" style="--c:${p.color}">${p.label}</span>`;
}

const app = document.getElementById("app");
const nav = document.getElementById("nav");
let scene = null;
let serverUsers = null;

/* ===================== иконки ===================== */
const I = {
  arrow: `<svg viewBox="0 0 16 16" fill="none"><path d="M3 8h10m-4-4 4 4-4 4" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"/></svg>`,
  down: `<svg viewBox="0 0 16 16" fill="none"><path d="M8 2v9m-4-4 4 4 4-4M3 14h10" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"/></svg>`,
  tg: `<svg viewBox="0 0 24 24" fill="currentColor"><path d="M21.9 4.6 18.7 19.7c-.2 1-.9 1.3-1.7.8l-4.8-3.5-2.3 2.2c-.3.3-.5.5-1 .5l.3-4.9 8.9-8c.4-.3-.1-.5-.6-.2L6.4 13.5 1.7 12c-1-.3-1-1 .2-1.5L20.6 3.3c.9-.3 1.6.2 1.3 1.3Z"/></svg>`,
  check: `<svg viewBox="0 0 18 18" fill="none"><path d="m4 9.5 3.2 3L14 5.5" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"/></svg>`,
  minus: `<svg viewBox="0 0 18 18" fill="none"><path d="M5 9h8" stroke="currentColor" stroke-width="1.7" stroke-linecap="round"/></svg>`,
  zap: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"><path d="M13 2 4 14h7l-1 8 9-12h-7l1-8Z"/></svg>`,
  eye: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6"><path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12Z"/><circle cx="12" cy="12" r="3"/></svg>`,
  layers: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"><path d="m12 3 9 5-9 5-9-5 9-5Z"/><path d="m3 13 9 5 9-5"/></svg>`,
  shield: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"><path d="M12 3 4 6v6c0 4.5 3.4 8 8 9 4.6-1 8-4.5 8-9V6l-8-3Z"/><path d="m9 12 2 2 4-4"/></svg>`,
  cpu: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6"><rect x="6" y="6" width="12" height="12" rx="2"/><path d="M9 2v4m6-4v4M9 18v4m6-4v4M2 9h4m-4 6h4m12-6h4m-4 6h4"/></svg>`,
  key: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"><circle cx="8" cy="15" r="4"/><path d="m11 12 9-9m-3 3 3 3m-6 0 2 2"/></svg>`,
  home: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"><path d="M4 10 12 4l8 6v9a1 1 0 0 1-1 1h-5v-6h-4v6H5a1 1 0 0 1-1-1v-9Z"/></svg>`,
  star: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"><path d="m12 3 2.7 5.6 6.1.9-4.4 4.3 1 6.1L12 17l-5.4 2.9 1-6.1-4.4-4.3 6.1-.9L12 3Z"/></svg>`,
  lock: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6"><rect x="5" y="11" width="14" height="10" rx="2"/><path d="M8 11V8a4 4 0 0 1 8 0v3"/></svg>`,
  box: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"><path d="m12 3 8 4.5v9L12 21l-8-4.5v-9L12 3Z"/><path d="m4 7.5 8 4.5 8-4.5M12 12v9"/></svg>`,
  out: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"><path d="M15 4h3a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-3M10 16l4-4-4-4M14 12H4"/></svg>`,
  copy: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6"><rect x="8" y="8" width="12" height="12" rx="2"/><path d="M16 8V6a2 2 0 0 0-2-2H6a2 2 0 0 0-2 2v8a2 2 0 0 0 2 2h2"/></svg>`,
};

const esc = (s) => String(s ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
const fmtDate = (t) => new Date(t).toLocaleDateString("ru-RU", { day: "numeric", month: "long", year: "numeric" });
const fmtTime = (t) => new Date(t).toLocaleString("ru-RU", { day: "numeric", month: "short", hour: "2-digit", minute: "2-digit" });

/* ===================== аккаунты =====================
   Сервера нет: аккаунты хранятся в этом браузере (localStorage).
   Пароль не хранится - только соль и PBKDF2-хеш (120k итераций). Это UI-слой;
   реальная авторизация, баны и ключи - на сервере (server/), сюда подключается через API. */
const auth = {
  users() { try { return JSON.parse(localStorage.getItem("hope.users")) || {}; } catch { return {}; } },
  save(users) { localStorage.setItem("hope.users", JSON.stringify(users)); },
  current() {
    if (!localStorage.getItem("hope.accountBearer")) return null;
    const nick = localStorage.getItem("hope.session");
    return nick ? this.users()[nick.toLowerCase()] || null : null;
  },
  update(fn) {
    const users = this.users();
    const u = this.current();
    if (!u) return;
    fn(users[u.nick.toLowerCase()]);
    this.save(users);
  },
  async hash(password, salt) {
    const enc = new TextEncoder();
    const key = await crypto.subtle.importKey("raw", enc.encode(password), "PBKDF2", false, ["deriveBits"]);
    const bits = await crypto.subtle.deriveBits({ name: "PBKDF2", salt: enc.encode(salt), iterations: 120000, hash: "SHA-256" }, key, 256);
    return [...new Uint8Array(bits)].map((b) => b.toString(16).padStart(2, "0")).join("");
  },
  salt() { return [...crypto.getRandomValues(new Uint8Array(12))].map((b) => b.toString(16).padStart(2, "0")).join(""); },
  async serverLogin(nick, password, register = false, email = '') {
    let r = await fetch((CONFIG.api || '') + (register ? '/api/register' : '/api/login'), {
      method: 'POST', headers: {'Content-Type':'application/json'}, body: JSON.stringify({login:nick,password})
    });
    let data = await r.json();
    // An old browser-only account can become a server account after its owner
    // supplies the original password. Never overwrite an existing server login.
    if (!register && r.status === 401) {
      const legacy = this.users()[nick.toLowerCase()];
      if (legacy?.salt && legacy?.hash && await this.hash(password, legacy.salt) === legacy.hash) {
        r = await fetch((CONFIG.api || '') + '/api/register', {
          method:'POST', headers:{'Content-Type':'application/json'}, body:JSON.stringify({login:nick,password})
        });
        data = await r.json();
        if (r.status === 409) throw new Error('Этот логин уже есть на сервере. Нужен его серверный пароль; старые данные браузера сохранены.');
      }
    }
    if (!r.ok) throw new Error(data.error || 'Не удалось войти');
    const users = this.users(), id = data.login.toLowerCase();
    users[id] = {...(users[id] || {}), nick:data.login, email, role:data.role || 'user',
      betaUntil:data.betaUntil || 0, banned:false, created:users[id]?.created || Date.now(),
      log:users[id]?.log || [], uid:users[id]?.uid || nextUid(users)};
    this.save(users);
    localStorage.setItem('hope.accountBearer', data.token);
    localStorage.setItem('hope.session', data.login);
    await refreshServerAdminData();
  },
  async register(nick, email, password) { await this.serverLogin(nick,password,true,email); },
  async login(nick, password) { await this.serverLogin(nick,password); },
  async changePassword(oldPass,newPass) {
    const r=await fetch((CONFIG.api || '')+'/api/account/password',{method:'POST',headers:{'Content-Type':'application/json',Authorization:'Bearer '+adminBearer()},body:JSON.stringify({oldPassword:oldPass,newPassword:newPass})});
    const data=await r.json();if(!r.ok)throw new Error(data.error || 'Не удалось сменить пароль');
    localStorage.setItem('hope.accountBearer',data.token);
  },
  logout() { localStorage.removeItem("hope.session"); localStorage.removeItem("hope.accountBearer"); localStorage.removeItem("hope.adminBearer"); },
  isAdmin() { return hasPerm(this.current(), "view"); },
  edit(nick, fn) {
    const users = this.users();
    const u = users[nick.toLowerCase()];
    if (!u) return;
    fn(u, users);
    this.save(users);
  },
};

/* ===================== UID и готовый админ =====================
   UID - порядковый номер аккаунта (1, 2, 3...). Первым всегда идёт polar.
   Аккаунт polar создаётся сразу с ролью admin. В коде лежат только соль и
   PBKDF2-хеш пароля, сам пароль сюда не пишется. */
const SEED_ADMIN = {
  nick: "polar",
  salt: "b790fed98a2f64f2209bec42",
  hash: "9a0ca46fed381e742a3920c3d8054b7ee6b9c5b8376d38ae1dc3ce998995c86b",
};
function nextUid(users) {
  return Math.max(0, ...Object.values(users).map((u) => u.uid || 0)) + 1;
}
(function seedAccounts() {
  const users = auth.users();
  const id = SEED_ADMIN.nick;
  if (!users[id]) {
    users[id] = {
      nick: SEED_ADMIN.nick, email: "", salt: SEED_ADMIN.salt, hash: SEED_ADMIN.hash,
      role: "admin", prefix: "admin", banned: false,
      created: Date.now(), betaUntil: 0, hwid: null, avatarSeed: 0.5,
      log: [{ t: Date.now(), text: "Аккаунт создан" }],
    };
  }
  users[id].role = "admin";
  // UID: polar получает 1, остальные - по дате регистрации
  const taken = new Set(Object.values(users).map((u) => u.uid).filter(Boolean));
  if (!users[id].uid && !taken.has(1)) { users[id].uid = 1; taken.add(1); }
  let seq = Math.max(0, ...taken);
  Object.values(users).sort((a, b) => a.created - b.created).forEach((u) => { if (!u.uid) u.uid = ++seq; });
  auth.save(users);
})();

/* бан: { reason, until (0 = навсегда), by, at } */
function banInfo(u) {
  if (!u) return null;
  if (u.ban && (u.ban.until === 0 || u.ban.until > Date.now())) return u.ban;
  if (u.banned && !u.ban) return { reason: "", until: 0 };
  return null;
}
function banText(b) {
  const term = b.until === 0 ? "навсегда" : `до ${fmtTime(b.until)}`;
  return `Аккаунт заблокирован ${term}${b.reason ? ` - ${b.reason}` : ""}`;
}
// Сервер (server/) ставит бан за дамп памяти процесса / взлом защиты. Подтягиваем его
// по логину и записываем в локальный аккаунт, чтобы banInfo его увидел. Best-effort:
// если API не настроен (CONFIG.api пуст) или недоступен - вход работает как раньше.
async function syncServerBan(nick) {
  if (!CONFIG.api || !nick) return null;
  try {
    const ctrl = new AbortController();
    const t = setTimeout(() => ctrl.abort(), 2500);
    const r = await fetch(`${CONFIG.api}/api/ban-status?login=${encodeURIComponent(nick)}`, { signal: ctrl.signal });
    clearTimeout(t);
    if (!r.ok) return null;
    const d = await r.json();
    if (!d || !d.banned) return null;
    const ban = { reason: d.reason || "Взлом защиты", until: 0, by: "Защита", at: d.at || Date.now() };
    auth.edit(nick, (u) => { u.ban = ban; });
    return ban;
  } catch { return null; }
}

const BAN_REASONS = ["Перепродажа ключа", "Обман при оплате", "Мультиаккаунт", "Оскорбления", "Спам"];
const BAN_TERMS = [["1", "1 день"], ["3", "3 дня"], ["7", "7 дней"], ["30", "30 дней"], ["0", "Навсегда"]];

/* ключи беты: генерирует админ, активирует игрок */
// "90 дн." или "4 ч"
function keyLabel(k) { return k.hours ? `${k.hours} ч` : `${k.days} дн.`; }

const keys = {
  cache: {},
  async request(route, body) {
    const r=await fetch((CONFIG.api || '')+route, {method:body?'POST':'GET',
      headers:{'Content-Type':'application/json',Authorization:'Bearer '+adminBearer()},
      body:body?JSON.stringify(body):undefined, cache:'no-store'});
    const data=await r.json(); if(!r.ok) throw new Error(data.error || 'Ошибка сервера'); return data;
  },
  async refresh() {this.cache=(await this.request('/api/admin/keys')).keys;},
  async generate(days,count) {const r=await this.request('/api/admin/keygen',{days,count});await this.refresh();return r.keys;},
  async activate(key) {const r=await this.request('/api/redeem',{key});auth.update(u=>{u.betaUntil=r.betaUntil;});return 'доступ обновлён';},
  async revoke(key) {await this.request('/api/admin/key-revoke',{key});await this.refresh();},
  all() { return this.cache; },
  async redeem(key) { return this.activate(key); },

};

/* ===================== адвент-календарь =====================
   В декабре каждый день открывается одно окно. Внутри либо промокод на скидку
   для покупки беты, либо личный ключ на бету на 1 или 4 часа. Приз у каждого
   свой: код генерируется при открытии и привязан к нику. */
const promos = {
  all() { try { return JSON.parse(localStorage.getItem("hope.promos")) || {}; } catch { return {}; } },
  save(p) { localStorage.setItem("hope.promos", JSON.stringify(p)); },
  make(pct, owner) {
    const all = this.all();
    const abc = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    let code;
    do {
      const r = crypto.getRandomValues(new Uint8Array(6));
      code = "PROMO-" + [...r].map((b) => abc[b % abc.length]).join("");
    } while (all[code]);
    all[code] = { pct, owner, created: Date.now(), until: Date.now() + CONFIG.advent.promoDays * 864e5, usedBy: null };
    this.save(all);
    return code;
  },
  remove(code) { const all = this.all(); delete all[code]; this.save(all); },
};

function rand01() { return crypto.getRandomValues(new Uint32Array(1))[0] / 2 ** 32; }

// где мы в календаре: день декабря или null, если сейчас не декабрь
function adventToday() {
  const now = new Date();
  if (now.getMonth() !== 11) return { year: now.getFullYear(), day: null, before: now.getMonth() < 11 };
  return { year: now.getFullYear(), day: Math.min(now.getDate(), CONFIG.advent.days), before: false };
}
const adventKey = (year, day) => `${year}-12-${String(day).padStart(2, "0")}`;

async function openAdventDay() {
  const t = adventToday();
  if (!t.day) throw new Error("Календарь открыт только в декабре");
  const me = auth.current();
  const k = adventKey(t.year, t.day);
  if (me.advent?.[k]) return me.advent[k];
  const result = await keys.request('/api/advent/open',{});
  const prize = result.prize;
  auth.edit(me.nick, (u) => {
    u.advent = u.advent || {};
    u.advent[k] = { ...prize, at: Date.now() };
    u.log.unshift({ t: Date.now(), text: `Календарь, окно ${t.day}: ${prize.type === "promo" ? `скидка ${prize.pct}%` : `ключ на ${prize.hours} ч`}` });
  });
  return prize;
}

const prizeShort = (p) => p.type === "promo" ? `−${p.pct}%` : `${p.hours} ч`;

function adventCalendar(u) {
  const t = adventToday();
  const year = t.year;
  const days = CONFIG.advent.days;
  const opened = u.advent || {};
  const openedCount = Object.keys(opened).filter((k) => k.startsWith(`${year}-12-`)).length;
  const offset = (new Date(year, 11, 1).getDay() + 6) % 7; // понедельник = 0
  const cells = [];
  for (let i = 0; i < offset; i++) cells.push(`<span class="adv-cell blank" aria-hidden="true"></span>`);
  for (let d = 1; d <= days; d++) {
    const p = opened[adventKey(year, d)];
    if (p) {
      cells.push(`<button type="button" class="adv-cell opened ${p.type}" data-prize="${adventKey(year, d)}" aria-label="Окно ${d}: ${p.type === "promo" ? `скидка ${p.pct}%` : `ключ на ${p.hours} ч`}">
        <span class="adv-num">${d}</span><span class="adv-prize">${p.type === "promo" ? "%" : I.key}<b>${prizeShort(p)}</b></span></button>`);
    } else if (t.day === d) {
      cells.push(`<button type="button" class="adv-cell today" id="adv-open" aria-label="Открыть окно ${d}">
        <span class="adv-num">${d}</span><span class="adv-cta">Открыть</span></button>`);
    } else if (t.day && d < t.day) {
      cells.push(`<span class="adv-cell missed" title="Окно пропущено"><span class="adv-num">${d}</span></span>`);
    } else {
      cells.push(`<span class="adv-cell locked" title="Откроется ${d} декабря"><span class="adv-num">${d}</span>${I.lock}</span>`);
    }
  }
  const sub = t.day
    ? (opened[adventKey(year, t.day)] ? "Сегодняшнее окно уже открыто. Следующее завтра." : "Сегодняшнее окно ждёт. Внутри скидка на бету или ключ на час-четыре.")
    : (t.before ? "Окна начнут открываться 1 декабря." : "Календарь закончился. Увидимся в следующем декабре.");
  return `
    <article class="glass adv g-wide">
      <div class="adv-head">
        <div>
          <h3 class="adv-title">Адвент-календарь</h3>
          <p class="g-note">${sub}</p>
        </div>
        <span class="meta-chip">Открыто ${openedCount} из ${days}</span>
      </div>
      <div class="adv-week" aria-hidden="true">${["Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс"].map((w) => `<span>${w}</span>`).join("")}</div>
      <div class="adv-grid">${cells.join("")}</div>
    </article>`;
}

function prizeDialog(prize, fresh) {
  const dlg = document.createElement("dialog");
  dlg.className = "modal prize";
  const isPromo = prize.type === "promo";
  const keyUsed = !isPromo && keys.all()[prize.code]?.usedBy;
  dlg.innerHTML = `
    <div class="modal-body">
      <p class="prize-eyebrow">${fresh ? "Тебе выпало" : "Твой приз"}</p>
      <div class="prize-val">${isPromo ? `−${prize.pct}%` : `${prize.hours} ч`}</div>
      <p class="prize-what">${isPromo
        ? `Скидка на бету. Назови код в Telegram при оплате, действует до ${fmtDate(prize.until)}.`
        : `Бета на ${prize.hours === 1 ? "один час" : "четыре часа"}. Ключ личный, активировать можешь только ты.`}</p>
      <div class="prize-code">
        <code>${prize.code}</code>
        <button type="button" class="chip-btn" data-copy="${prize.code}">${I.copy} Копировать</button>
      </div>
      <div class="modal-actions">
        <button type="button" class="btn btn-ghost btn-small" data-close>Закрыть</button>
        ${isPromo
          ? `<a class="btn btn-light btn-small" href="${CONFIG.telegram}" target="_blank" rel="noopener">${I.tg} Купить со скидкой</a>`
          : keyUsed ? `<span class="rc-lock">${I.check} Уже активирован</span>`
                    : `<button type="button" class="btn btn-light btn-small" data-activate>${I.zap} Активировать</button>`}
      </div>
    </div>`;
  document.body.append(dlg);
  dlg.querySelector("[data-close]").addEventListener("click", () => dlg.close());
  dlg.querySelector("[data-copy]").addEventListener("click", (e) => {
    navigator.clipboard?.writeText(prize.code).then(() => toast("Скопировано"), () => toast(prize.code));
  });
  dlg.querySelector("[data-activate]")?.addEventListener("click", async () => {
    try { const label = await keys.redeem(prize.code); toast(`Готово! +${label} беты`); dlg.close(); }
    catch (ex) { toast(ex.message); }
  });
  dlg.addEventListener("click", (e) => { if (e.target === dlg) dlg.close(); });
  dlg.addEventListener("close", () => { dlg.remove(); render(); });
  dlg.showModal();
}

/* ===================== главная ===================== */
function home() {
  return `
  <div class="page">
    <section class="hero">
      <div class="wrap hero-grid">
        <div>
          <h1>
            <span class="line"><span>Hope</span></span>
          </h1>
        </div>
        <div class="hero-side">
          <p class="lead fade-up d1">Бесплатный клиент для Minecraft. Делаем его сами.</p>
          <div class="hero-actions fade-up d2">
            <a class="btn btn-light" href="${CONFIG.download}" data-download>Скачать ${I.down}</a>
            <a class="btn btn-ghost" href="#/register">Создать аккаунт ${I.arrow}</a>
          </div>
        </div>
      </div>
      <span class="scroll-hint" aria-hidden="true"></span>
    </section>

    <section class="story">
      <div class="wrap story-one">
        <div>
          <p class="story-text reveal">Нормальные клиенты стоят денег каждый месяц, и половина функций в них сломана. <span class="dim">Нам это надоело, сделали свой.</span></p>
          <p class="story-text reveal" style="--i:1"><span class="dim">Платная у нас только бета. Покупают её те, кто хочет новое раньше и поддержать проект.</span></p>
          <div class="sign reveal" style="--i:2"><img src="assets/logo.svg" alt="" width="28" height="28"><div><b>Команда ${CONFIG.name}</b><span>пишем в Telegram ${CONFIG.tgHandle}</span></div></div>
        </div>
      </div>
    </section>

    <section style="padding-top:40px">
      <div class="wrap">
        <div class="section-head">
          <h2 class="reveal">Что есть</h2>
        </div>
        <div class="features">
          <article class="feature reveal">
            <div class="feature-icon">${I.zap}</div>
            <div><h3>Производительность</h3><p>FPS почти не проседает, даже если включить всё.</p></div>
          </article>
          <article class="feature reveal" style="--i:1">
            <div class="feature-icon">${I.layers}</div>
            <div><h3>Меню</h3><p>Поиск по функциям и понятные настройки.</p></div>
          </article>
          <article class="feature reveal" style="--i:2">
            <div class="feature-icon">${I.eye}</div>
            <div><h3>Визуалы</h3><p>ESP, таргет-худ, трейлы.</p></div>
          </article>
          <article class="feature reveal" style="--i:3">
            <div class="feature-icon">${I.cpu}</div>
            <div><h3>Конфиги</h3><p>Сохраняй настройки и переключай их в один клик.</p></div>
          </article>
          <article class="feature reveal" style="--i:4">
            <span class="tag">Бета</span>
            <div class="feature-icon">${I.shield}</div>
            <div><h3>Бета</h3><p>Новые функции попадают в бету до релиза.</p></div>
          </article>
          <article class="feature reveal" style="--i:5">
            <div class="feature-icon">${I.tg}</div>
            <div><h3>Поддержка</h3><p>Пишешь в Telegram, отвечаем сами.</p></div>
          </article>
        </div>
      </div>
    </section>

    <section class="cta">
      <div class="wrap">
        <h2 class="reveal">Качай и пробуй</h2>
        <div class="hero-actions reveal" style="--i:1">
          <a class="btn btn-light" href="${CONFIG.download}" data-download>Скачать ${I.down}</a>
          <a class="btn btn-ghost" href="${CONFIG.telegram}" target="_blank" rel="noopener">${I.tg} Написать нам</a>
        </div>
      </div>
    </section>
  </div>`;
}

/* ===================== тарифы ===================== */
function pricing() {
  const b = CONFIG.beta;
  return `
  <div class="page page-top">
    <section style="padding-top:0">
      <div class="wrap">
        <div class="section-head center">
          <h2 class="reveal">Тарифы</h2>
          <p class="lead reveal" style="--i:1">Основная версия бесплатная. В бете новые функции появляются раньше.</p>
        </div>
        <div class="plans">
          <article class="plan reveal">
            <div class="plan-name">Free</div>
            <div class="price"><b>0 ₽</b><span>навсегда</span></div>
            <p class="price-alt">Без подписки и без карты</p>
            <ul>
              <li>${I.check}Все основные модули</li>
              <li>${I.check}Конфиги и меню</li>
              <li>${I.check}Обычные обновления</li>
              <li class="off">${I.minus}Бета-функции</li>
              <li class="off">${I.minus}Ответ в первую очередь</li>
            </ul>
            <a class="btn btn-ghost" href="${CONFIG.download}" data-download>Скачать ${I.down}</a>
          </article>
          <article class="plan hot reveal" style="--i:1">
            <div class="plan-name">Beta <span class="badge">${b.days} дней</span></div>
            <div class="price"><b>${b.rub} ₽</b><span>/ ${b.days} дней</span></div>
            <p class="price-alt">или ${b.uah} грн · примерно ${Math.round(b.rub / 3)} ₽ в месяц</p>
            <ul>
              <li>${I.check}Всё, что есть в Free</li>
              <li>${I.check}Новые функции до релиза</li>
              <li>${I.check}Голос в том, что делаем дальше</li>
              <li>${I.check}Отвечаем в первую очередь</li>
              <li>${I.check}Роль тестера в сообществе</li>
            </ul>
            <a class="btn btn-light" href="${CONFIG.telegram}" target="_blank" rel="noopener">${I.tg} Купить в Telegram</a>
          </article>
        </div>
        <div class="howto reveal">
          <h3>Как купить</h3>
          <ol>
            <li>Напиши в Telegram <a href="${CONFIG.telegram}" target="_blank" rel="noopener">${CONFIG.tgHandle}</a>, что хочешь бету.</li>
            <li>Оплати ${b.rub} ₽ или ${b.uah} грн удобным способом.</li>
            <li>Получи ключ и активируй его в <a href="#/cabinet">кабинете</a>.</li>
          </ol>
        </div>
      </div>
    </section>
  </div>`;
}

/* ===================== FAQ ===================== */
const FAQ = [
  ["Он правда бесплатный?", "Да. Основная версия бесплатная, без пробного периода. Платная только бета, в ней новые функции выходят раньше."],
  ["Как купить бету?", `Напиши в Telegram ${CONFIG.tgHandle}. ${CONFIG.beta.rub} ₽ или ${CONFIG.beta.uah} грн за ${CONFIG.beta.days} дней. После оплаты пришлём ключ, его надо ввести в кабинете.`],
  ["Зачем нужен аккаунт?", "Чтобы привязать бету к тебе и видеть, сколько дней осталось. Для бесплатной версии аккаунт не обязателен."],
  ["Как установить?", "Скачиваешь лаунчер, запускаешь - он сам ставит Minecraft, Fabric и клиент. Ничего руками кидать не надо."],
  ["Что будет, когда бета закончится?", "Вернёшься на бесплатную версию, настройки останутся. Продлить можно когда угодно."],
  ["Меня забанят?", "На многих серверах любые модификации запрещены. Перед игрой почитай правила сервера."],
  ["Что-то не работает", `Пиши в Telegram ${CONFIG.tgHandle} и приложи скриншот. Отвечает человек, обычно быстро.`],
];

function faq() {
  return `
  <div class="page page-top">
    <section style="padding-top:0">
      <div class="wrap">
        <div class="section-head center">
          <h2 class="reveal">FAQ</h2>
        </div>
        <div class="faq">
          ${FAQ.map(([q, a], i) => `
          <details class="reveal" style="--i:${i}">
            <summary>${q}<i aria-hidden="true"></i></summary>
            <div class="answer"><p>${a}</p></div>
          </details>`).join("")}
        </div>
        <p class="plan-note reveal">Не нашёл ответ? <a href="${CONFIG.telegram}" target="_blank" rel="noopener">Спроси нас в Telegram</a></p>
      </div>
    </section>
  </div>`;
}

/* ===================== вход / регистрация ===================== */
function authPage(mode) {
  const reg = mode === "register";
  return `
  <div class="page page-top">
    <section style="padding-top:0">
      <div class="wrap auth">
        <div class="auth-card reveal">
          <div class="auth-tabs" role="tablist">
            <a href="#/login" role="tab" aria-selected="${!reg}" class="${reg ? "" : "on"}">Вход</a>
            <a href="#/register" role="tab" aria-selected="${reg}" class="${reg ? "on" : ""}">Регистрация</a>
            <span class="auth-pill" style="transform:translateX(${reg ? "100%" : "0"})"></span>
          </div>
          <h2>${reg ? "Добро пожаловать" : "С возвращением"}</h2>
          <p class="lead" style="margin-top:8px">${reg ? "Аккаунт нужен, чтобы привязать бету и видеть свою подписку." : "Войди, чтобы открыть кабинет."}</p>
          <form id="auth-form" data-mode="${mode}" novalidate>
            <label class="lbl">Логин
              <input class="field" name="nick" autocomplete="username" maxlength="16" spellcheck="false" required>
            </label>
            ${reg ? `<label class="lbl">Почта <span class="opt">необязательно</span>
              <input class="field" name="email" type="email" autocomplete="email" spellcheck="false">
            </label>` : ""}
            <label class="lbl">Пароль
              <span class="pw"><input class="field" name="password" type="password" autocomplete="${reg ? "new-password" : "current-password"}" required>
              <button type="button" class="pw-toggle" aria-label="Показать пароль">${I.eye}</button></span>
            </label>
            ${reg ? `<div class="meter" aria-hidden="true"><i></i><i></i><i></i><i></i></div>
            <label class="lbl">Повтори пароль
              <input class="field" name="password2" type="password" autocomplete="new-password" required>
            </label>` : ""}
            <p class="form-error" role="alert"></p>
            <button class="btn btn-light" type="submit">${reg ? "Создать аккаунт" : "Войти"} ${I.arrow}</button>
          </form>
          <p class="hint">${reg ? "Уже есть аккаунт? <a href=\"#/login\">Войти</a>" : "Нет аккаунта? <a href=\"#/register\">Зарегистрируйся</a> - это минута."}</p>
        </div>
      </div>
    </section>
  </div>`;
}

/* ===================== кабинет ===================== */
const TABS = [
  ["overview", "Обзор"],
  ["sub", "Подписка"],
  ["downloads", "Загрузки"],
  ["security", "Аккаунт"],
];

let cabTabPrev = null;
function cabinet(tab = "overview") {
  const u = auth.current();
  if (!u) { location.hash = "#/login"; return ""; }
  const beta = u.betaUntil > Date.now();
  const daysLeft = beta ? Math.ceil((u.betaUntil - Date.now()) / 864e5) : 0;
  const progress = beta ? Math.min(1, daysLeft / CONFIG.beta.days) : 0;
  // меньше суток (ключ из календаря на 1-4 ч) - показываем часы
  const msLeft = beta ? u.betaUntil - Date.now() : 0;
  const short = beta && msLeft < 864e5;
  const leftNum = short ? Math.ceil(msLeft / 36e5) : daysLeft;
  const leftUnit = short ? "ч" : "дн.";
  const tabIdx = Math.max(0, TABS.findIndex(([id]) => id === tab));
  const from = cabTabPrev ?? tabIdx;
  cabTabPrev = tabIdx;

  // скрытое значение: размыто, пока не нажмёшь
  const spoiler = (val, label, mono) => val
    ? `<button type="button" class="spoiler${mono ? " mono" : ""}" data-spoiler aria-pressed="false" title="Нажми, чтобы показать"><span aria-label="${label}">${esc(val)}</span></button>`
    : `<span class="dim">нет</span>`;

  const subCard = `
    <article class="glass g-card">
      <div class="g-top">
        <span class="g-label">Подписка</span>
        <span class="state ${beta ? "on" : ""}"><i></i>${beta ? "Активна" : "Free"}</span>
      </div>
      <div class="g-big">${beta ? `${leftNum}<small>${leftUnit}</small>` : "Free"}</div>
      <p class="g-note">${beta ? `Бета до ${short ? fmtTime(u.betaUntil) : fmtDate(u.betaUntil)}` : "Бесплатная версия, без срока"}</p>
      ${beta ? `<div class="bar thin"><i style="--p:${progress}"></i></div>` : ""}
      <div class="g-actions">
        ${beta ? `<a class="btn btn-ghost btn-small" href="${CONFIG.telegram}" target="_blank" rel="noopener">${I.tg} Продлить</a>`
               : `<a class="btn btn-light btn-small" href="#/cabinet/sub">${I.key} Активировать бету</a>`}
      </div>
    </article>`;

  const dlRow = (name, sub, ok, href) => `
    <div class="g-row">
      <span class="g-ico">${I.box}</span>
      <div class="g-row-main"><b>${name}</b><small>${sub}</small></div>
      ${ok ? `<a class="btn btn-ghost btn-small" href="${href}">${I.down} Скачать</a>`
           : `<span class="rc-lock">${I.lock} нужна бета</span>`}
    </div>`;

  const dlCard = (title) => `
    <article class="glass g-card">
      <div class="g-top"><span class="g-label">${title}</span><span class="g-hint">${CONFIG.version} <em class="dim">· ${CONFIG.versionNext} скоро</em></span></div>
      <div class="g-rows">
        ${dlRow(`${CONFIG.name} Free`, "Файл мода (.jar)", true, "/download/mod/free")}
        ${dlRow(`${CONFIG.name} Beta`, beta ? "Файл мода (.jar)" : "Для подписчиков", beta, "/download/mod/beta")}
      </div>
    </article>`;

  const logCard = `
    <article class="glass g-card g-wide">
      <div class="g-top"><span class="g-label">Активность</span></div>
      <div class="g-log">${u.log.slice(0, 6).map((l) => `<div><i></i><span>${esc(l.text)}</span><time>${fmtTime(l.t)}</time></div>`).join("")}</div>
    </article>`;

  const myPromos = Object.entries(promos.all())
    .filter(([, p]) => p.owner?.toLowerCase() === u.nick.toLowerCase() && p.until > Date.now() && !p.usedBy);
  const promoCard = `
    <article class="glass g-card g-wide">
      <div class="g-top"><span class="g-label">Мои промокоды</span><span class="g-hint">из адвент-календаря</span></div>
      ${myPromos.length ? `<div class="g-rows">${myPromos.map(([code, p]) => `
        <div class="g-row">
          <span class="g-ico promo-ico">%</span>
          <div class="g-row-main"><b>−${p.pct}% на бету</b><small>до ${fmtDate(p.until)}</small></div>
          <button type="button" class="uid-chip" data-copy="${code}">${code} ${I.copy}</button>
        </div>`).join("")}</div>`
      : `<p class="g-note" style="margin:0">Пока пусто. Промокоды выпадают в <a href="#/cabinet">адвент-календаре</a>, одно окно в день.</p>`}
    </article>`;

  const panels = {
    overview: `<div class="g-grid">${adventCalendar(u)}${subCard}${dlCard("Загрузки")}${logCard}</div>`,
    sub: `
      <div class="g-grid">
        ${subCard}
        <article class="glass g-card">
          <div class="g-top"><span class="g-label">Ключ активации</span></div>
          <form id="redeem" class="inline-form" novalidate>
            <input class="field mono" name="key" placeholder="HOPE-XXXX-XXXX" spellcheck="false" autocomplete="off" maxlength="14" aria-label="Ключ">
            <button class="btn btn-light btn-small" type="submit">Активировать</button>
          </form>
          <p class="note">Ключ приходит в Telegram после оплаты. Промокод из календаря назови при оплате. Бета стоит ${CONFIG.beta.rub} ₽ или ${CONFIG.beta.uah} грн за ${CONFIG.beta.days} дней, дни суммируются. <a href="${CONFIG.telegram}" target="_blank" rel="noopener">${CONFIG.tgHandle}</a></p>
        </article>
        ${promoCard}
      </div>`,
    downloads: `
      <div class="g-grid">
        ${dlCard("Сборки")}
        <article class="glass g-card">
          <div class="g-top"><span class="g-label">Лаунчер</span></div>
          <p class="g-note" style="margin-top:0">Один файл. Сам ставит Minecraft, Fabric и клиент, сам обновляет версии.</p>
          <ol class="g-steps">
            <li><b>1</b>Скачай и запусти</li>
            <li><b>2</b>Войди в аккаунт</li>
            <li><b>3</b>Жми «Играть»</li>
          </ol>
        </article>
      </div>`,
    security: `
      <div class="g-grid">
        <article class="glass g-card">
          <div class="g-top"><span class="g-label">Данные</span></div>
          <div class="g-kv">
            <div><span>UID</span><button type="button" class="uid-chip" data-copy="${u.uid}" title="Скопировать">${u.uid} ${I.copy}</button></div>
            <div><span>Ник</span><b>${esc(u.nick)}</b></div>
            <div><span>Префикс</span>${badge(u, true) || `<span class="dim">нет</span>`}</div>
            <div><span>Почта</span>${spoiler(u.email, "почта")}</div>
            <div><span>Регистрация</span>${fmtDate(u.created)}</div>
            <div><span>Привязка к ПК</span><span class="g-hwid">${spoiler(u.hwid, "HWID", true)}${u.hwid ? `<button class="link-btn" id="hwid-reset">сбросить</button>` : ""}</span></div>
          </div>
        </article>
        <article class="glass g-card">
          <div class="g-top"><span class="g-label">Пароль</span></div>
          <form id="pass-form" class="stack" novalidate>
            <input class="field" name="old" type="password" placeholder="Текущий" autocomplete="current-password" aria-label="Текущий пароль">
            <input class="field" name="new1" type="password" placeholder="Новый" autocomplete="new-password" aria-label="Новый пароль">
            <input class="field" name="new2" type="password" placeholder="Ещё раз" autocomplete="new-password" aria-label="Новый пароль ещё раз">
            <p class="form-error" role="alert"></p>
            <button class="btn btn-light btn-small" type="submit" style="justify-self:start">Сменить пароль</button>
          </form>
        </article>
      </div>`,
  };

  return `
  <div class="page page-top">
    <section style="padding-top:0">
      <div class="wrap cab3">
        <header class="glass cab3-hero reveal">
          <div class="cab3-ava">${esc(u.nick[0].toUpperCase())}</div>
          <div class="cab3-id">
            <div class="cab3-nick">${esc(u.nick)} ${badge(u, true)}</div>
            <div class="cab3-meta">
              <button type="button" class="uid-chip" data-copy="${u.uid}" title="Скопировать UID">UID ${u.uid} ${I.copy}</button>
              <span class="meta-chip">${beta ? "Beta" : "Free"}</span>
              <span class="meta-chip">с ${fmtDate(u.created)}</span>
            </div>
          </div>
          <div class="cab-head-actions">
            <a class="btn btn-ghost btn-small" href="#/admin" data-admin-entry>${I.shield} Админка</a>
            <button class="btn btn-ghost btn-small" id="logout">${I.out} Выйти</button>
          </div>
        </header>
        <nav class="glass cab3-tabs reveal" aria-label="Кабинет" style="--n:${TABS.length};--i:${from}" data-to="${tabIdx}">
          <span class="cab3-pill" aria-hidden="true"></span>
          ${TABS.map(([id, label]) => `<a href="#/cabinet/${id}" class="${id === tab ? "on" : ""}" ${id === tab ? 'aria-current="page"' : ""}>${label}</a>`).join("")}
        </nav>
        <div class="cab-main cab3-body">${panels[tab] || panels.overview}</div>
      </div>
    </section>
  </div>`;
}

/* ===================== админ-панель ===================== */
const ADMIN_SECTIONS = [
  ["overview", "Обзор", "star", "view"],
  ["users", "Пользователи", "box", "users"],
  ["roles", "Роли", "shield", "roles"],
  ["keys", "Ключи", "key", "keys"],
  ["logs", "Логи", "layers", "logs"],
  ["launcher", "Лаунчер", "down", "settings"],
  ["settings", "Настройки", "cpu", "settings"],
];
const adminState = { q: "", filter: "all", section: "overview", newRole: { name: "", perms: [] } };

function roleOpts(sel) {
  return Object.keys(roleStore.all())
    .map((r) => `<option value="${r}" ${sel === r ? "selected" : ""}>${r}</option>`).join("");
}
function prefixOpts(sel) {
  return `<option value="">без префикса</option>` +
    Object.entries(PREFIXES).map(([id, p]) => `<option value="${id}" ${sel === id ? "selected" : ""}>${p.label}</option>`).join("");
}

function secOverview() {
  const users = Object.values(auth.users());
  const allKeys = Object.values(keys.all());
  const now = Date.now();
  const betaCount = users.filter((u) => u.betaUntil > now).length;
  const freeKeys = allKeys.filter((k) => !k.usedBy && !k.revokedAt).length;
  const banned = users.filter((u) => banInfo(u)).length;
  const admins = users.filter((u) => hasPerm(u, "view")).length;
  const feed = users.flatMap((u) => (u.log || []).map((l) => ({ ...l, nick: u.nick })))
    .sort((a, b) => b.t - a.t).slice(0, 8);
  const card = (label, val, i) => `<div class="adm2-kpi reveal" style="--i:${i}"><span>${label}</span><b>${val}</b></div>`;
  return `
    <div class="adm2-kpis">
      ${card("Аккаунтов", users.length, 0)}
      ${card("С бетой", betaCount, 1)}
      ${card("Свободных ключей", freeKeys, 2)}
      ${card("Забанено", banned, 3)}
      ${card("Админов", admins, 4)}
      ${card("Всего ключей", allKeys.length, 5)}
    </div>
    <div class="adm2-card reveal">
      <h4 class="sec-t">Последняя активность</h4>
      <div class="log">${feed.map((l) => `<div><span><b>${esc(l.nick)}</b> · ${esc(l.text)}</span><time>${fmtTime(l.t)}</time></div>`).join("") || `<p class="muted-p">Пока пусто</p>`}</div>
    </div>`;
}

function secUsers() {
  const me = auth.current();
  const users = (serverUsers || Object.values(auth.users())).map((u) => ({
    ...u, nick:u.nick || u.login, created:u.created || u.createdAt || 0,
    ban:u.ban || (u.banned ? {reason:u.banReason,until:0} : null),
    uid:u.uid || "—"
  })).sort((a, b) => b.created - a.created);
  const now = Date.now();
  const q = (adminState.q || "").toLowerCase();
  const flt = adminState.filter || "all";
  const betaCount = users.filter((u) => u.betaUntil > now).length;
  const bannedCount = users.filter((u) => banInfo(u)).length;
  const shown = users.filter((u) => (!q || u.nick.toLowerCase().includes(q) || (u.email || "").toLowerCase().includes(q) || String(u.uid) === q.replace(/^#|^uid\s*/, ""))
    && (flt === "all" || (flt === "beta" && u.betaUntil > now) || (flt === "banned" && banInfo(u)) || (flt === "admins" && hasPerm(u, "view"))));
  return `
    <div class="adm2-card reveal">
      <div class="adm-head">
        <h4 class="sec-t" style="margin:0">Пользователи <em class="dim">${users.length}</em></h4>
        <input class="field adm-search" id="adm-search" placeholder="Ник, почта или UID" value="${esc(adminState.q || "")}" spellcheck="false">
      </div>
      <div class="adm-filters">
        ${[["all", "Все", users.length], ["beta", "С бетой", betaCount], ["banned", "Забаненные", bannedCount], ["admins", "С доступом", users.filter((u) => hasPerm(u, "view")).length]]
          .map(([id, l, n]) => `<button class="chip-btn ${flt === id ? "on" : ""}" data-filter="${id}">${l} <em>${n}</em></button>`).join("")}
      </div>
      <div class="adm-table" role="table">
        <div class="adm-tr adm-th" role="row"><span>Ник</span><span>Роль</span><span>Префикс</span><span>Бета</span><span>Действия</span></div>
        ${shown.map((u) => {
          const beta = u.betaUntil > now;
          const days = beta ? Math.ceil((u.betaUntil - now) / 864e5) : 0;
          const self = u.nick === me.nick;
          return `
          <div class="adm-tr ${banInfo(u) ? "banned" : ""}" role="row" data-nick="${esc(u.nick)}">
            <span class="adm-user"><i class="mini-ava">${esc(u.nick[0].toUpperCase())}</i><span><b>${esc(u.nick)}</b> ${badge(u, true)}<small>UID ${u.uid} · ${u.email ? `<button type="button" class="spoiler sm" data-spoiler aria-pressed="false" title="Нажми, чтобы показать"><span>${esc(u.email)}</span></button>` : "без почты"} · ${fmtDate(u.created)}</small>${banInfo(u) ? `<small class="ban-line">${I.lock} ${banInfo(u).until === 0 ? "навсегда" : "до " + fmtTime(banInfo(u).until)}${banInfo(u).reason ? " · " + esc(banInfo(u).reason) : ""}${banInfo(u).by ? " · " + esc(banInfo(u).by) : ""}</small>` : ""}</span></span>
            <span><select class="field adm-select" data-act="role" ${self || me?.role !== 'admin' ? "disabled" : ""}>${roleOpts(u.role)}</select></span>
            <span><select class="field adm-select" data-act="prefix">${prefixOpts(u.prefix)}</select></span>
            <span class="adm-beta">${beta ? (u.betaUntil - now < 864e5 ? `<b>${Math.ceil((u.betaUntil - now) / 36e5)}</b> ч` : `<b>${days}</b> дн.`) : `<em>нет</em>`}</span>
            <span class="adm-actions">
              <button class="chip-btn" data-act="beta" data-days="30">+30</button>
              <button class="chip-btn" data-act="beta" data-days="90">+90</button>
              ${beta ? `<button class="chip-btn" data-act="unbeta">Снять</button>` : ""}
              ${self ? "" : banInfo(u) ? `<button class="chip-btn" data-act="unban">Разбанить</button>` : `<button class="chip-btn warn" data-act="ban">Бан</button>`}
              ${self ? "" : `<button class="chip-btn danger" data-act="delete">Удалить</button>`}
            </span>
          </div>`;
        }).join("") || `<p class="muted-p" style="padding:18px 0">Никого не нашли</p>`}
      </div>
    </div>`;
}

function secRoles() {
  const roles = roleStore.all();
  const users = Object.values(auth.users());
  const permChips = (name, active) => Object.entries(PERMS).map(([p, label]) => {
    const on = active.includes("all") || active.includes(p);
    return `<button type="button" class="chip-btn ${on ? "on" : ""}" data-roleperm="${p}" data-role="${esc(name)}" ${name === "admin" ? "disabled" : ""} title="${label}">${p}</button>`;
  }).join("");
  return `
    <div class="adm2-roles">
      ${Object.entries(roles).map(([name, r]) => `
        <div class="adm2-card reveal" data-rolecard="${esc(name)}">
          <div class="adm-head" style="margin-bottom:12px">
            <b class="mono" style="font-size:16px">${esc(name)}</b>
            ${r.builtin ? `<span class="dim" style="font-size:12px">встроенная</span>` : `<button class="chip-btn danger" data-delrole="${esc(name)}">Удалить</button>`}
          </div>
          <div class="adm-filters">${permChips(name, r.perms)}</div>
          <p class="dim" style="font-size:12px;margin-top:12px">${users.filter((u) => u.role === name).length} чел. · ${r.perms.includes("all") ? "все права" : (r.perms.length ? r.perms.join(", ") : "без прав")}</p>
        </div>`).join("")}
      <div class="adm2-card reveal adm2-newrole">
        <h4 class="sec-t" style="margin-top:0">Новая роль</h4>
        <input class="field" id="role-name" placeholder="название роли" maxlength="16" spellcheck="false" value="${esc(adminState.newRole.name)}">
        <div class="adm-filters" style="margin:12px 0">
          ${Object.entries(PERMS).map(([p, label]) => `<button type="button" class="chip-btn ${adminState.newRole.perms.includes(p) ? "on" : ""}" data-newperm="${p}" title="${label}">${p}</button>`).join("")}
        </div>
        <button class="btn btn-light btn-small" id="role-create">Создать роль</button>
      </div>
    </div>`;
}

function secKeys() {
  const allKeys = Object.entries(keys.all()).sort((a, b) => b[1].created - a[1].created);
  const allPromos = Object.entries(promos.all()).sort((a, b) => b[1].created - a[1].created);
  return `
    <div class="adm2-card reveal">
      <div class="adm-head">
        <h4 class="sec-t" style="margin:0">Ключи беты</h4>
        <form id="keygen" class="adm-gen" novalidate>
          <select class="field adm-select" name="days"><option value="30">30 дней</option><option value="90" selected>90 дней</option><option value="180">180 дней</option><option value="365">365 дней</option></select>
          <input class="field adm-num" name="count" type="number" min="1" max="50" value="1" aria-label="Сколько ключей">
          <button class="btn btn-light btn-small" type="submit">${I.key} Создать</button>
        </form>
      </div>
      <div class="keys">
        ${allKeys.map(([k, v]) => `
          <div class="key-row ${v.usedBy ? "used" : ""}">
            <code>${k}</code>
            <span>${keyLabel(v)}${v.src === "advent" ? " · календарь" : ""}</span>
            <span class="key-st">${v.revokedAt ? "отозван" : v.usedBy ? `у ${esc(v.usedBy)} · ${fmtTime(v.usedAt)}` : "свободен"}</span>
            <span class="adm-actions">
              ${v.usedBy ? "" : `<button class="chip-btn" data-copy="${k}">${I.copy} Копировать</button>`}
              <button class="chip-btn danger" data-delkey="${k}">Отозвать</button>
            </span>
          </div>`).join("") || `<p class="muted-p" style="padding:8px 0 0">Ключей пока нет</p>`}
      </div>
    </div>
    <div class="adm2-card reveal">
      <h4 class="sec-t" style="margin-top:0">Промокоды из календаря <em class="dim">${allPromos.length}</em></h4>
      <div class="keys">
        ${allPromos.map(([c, p]) => `
          <div class="key-row ${p.until < Date.now() ? "used" : ""}">
            <code>${c}</code>
            <span>−${p.pct}%</span>
            <span class="key-st">${esc(p.owner)} · ${p.until < Date.now() ? "истёк" : "до " + fmtDate(p.until)}</span>
            <span class="adm-actions">
              <button class="chip-btn" data-copy="${c}">${I.copy} Копировать</button>
              <button class="chip-btn danger" data-delpromo="${c}">Удалить</button>
            </span>
          </div>`).join("") || `<p class="muted-p" style="padding:8px 0 0">Пока никто не выбил промокод</p>`}
      </div>
    </div>`;
}

function secLogs() {
  const feed = Object.values(auth.users())
    .flatMap((u) => (u.log || []).map((l) => ({ ...l, nick: u.nick })))
    .sort((a, b) => b.t - a.t).slice(0, 80);
  return `
    <div class="adm2-card reveal">
      <h4 class="sec-t" style="margin-top:0">Журнал событий</h4>
      <div class="log">${feed.map((l) => `<div><span><b>${esc(l.nick)}</b> · ${esc(l.text)}</span><time>${fmtTime(l.t)}</time></div>`).join("") || `<p class="muted-p">Событий пока нет</p>`}</div>
    </div>`;
}

const UPLOAD_SLOTS = [
  { id: "launcher", title: "Лаунчер", hint: "Файл, который отдаётся по кнопке «Скачать» на сайте (/download/launcher).", accept: ".exe" },
  { id: "mod-free", title: "Мод Free", hint: "Файл для кнопки «Скачать» у Hope Free в кабинете (/download/mod/free).", accept: ".jar" },
  { id: "mod-beta", title: "Мод Beta", hint: "Файл для кнопки «Скачать» у Hope Beta в кабинете (/download/mod/beta).", accept: ".jar" },
];

function secLauncher() {
  return UPLOAD_SLOTS.map((s) => `
    <form class="adm2-card reveal adm2-settings" id="upload-${s.id}" data-endpoint="/api/admin/${s.id === "launcher" ? "launcher" : "mod/" + s.id.slice(4)}" novalidate>
      <h4 class="sec-t" style="margin-top:0">${s.title}</h4>
      <p class="dim" style="font-size:13px;margin:0 0 14px">${s.hint} Заливается прямо на сервер, в код не попадает.</p>
      <label class="lbl">Файл<input class="field" name="file" type="file" accept="${s.accept}"></label>
      <p class="form-error" role="alert"></p>
      <p class="dim upload-progress" style="font-size:13px;min-height:18px"></p>
      <button class="btn btn-light btn-small" type="submit" style="justify-self:start">Залить на сервер</button>
    </form>`).join("");
}

function secSettings() {
  const b = CONFIG.beta;
  return `
    <form class="adm2-card reveal adm2-settings" id="settings-form" novalidate>
      <h4 class="sec-t" style="margin-top:0">Бета</h4>
      <div class="adm2-grid">
        <label class="lbl">Цена, ₽<input class="field" name="rub" type="number" min="0" value="${b.rub}"></label>
        <label class="lbl">Цена, грн<input class="field" name="uah" type="number" min="0" value="${b.uah}"></label>
        <label class="lbl">Дней<input class="field" name="days" type="number" min="1" value="${b.days}"></label>
      </div>
      <h4 class="sec-t">Контакты и ссылки</h4>
      <label class="lbl">Telegram<input class="field" name="telegram" value="${esc(CONFIG.telegram)}" spellcheck="false"></label>
      <label class="lbl">Хэндл Telegram<input class="field" name="tgHandle" value="${esc(CONFIG.tgHandle)}" spellcheck="false"></label>
      <label class="lbl">Ссылка на скачивание<input class="field" name="download" value="${esc(CONFIG.download)}" spellcheck="false"></label>
      <h4 class="sec-t">Админы</h4>
      <label class="lbl">Ники через запятую (получают роль admin при регистрации)
        <input class="field" name="admins" value="${esc(CONFIG.admins.join(", "))}" spellcheck="false">
      </label>
      <p class="form-error" role="alert"></p>
      <button class="btn btn-light btn-small" type="submit" style="justify-self:start">Сохранить</button>
    </form>
    <div class="adm2-card reveal">
      <h4 class="sec-t" style="margin-top:0">Резервная копия базы</h4>
      <p class="dim" style="font-size:13px;margin:0 0 14px">Скачивает текущую базу (аккаунты, ключи, бета) с сервера одним файлом - пригодится перед любыми рискованными изменениями.</p>
      <p class="form-error" id="backup-error" role="alert"></p>
      <button class="btn btn-ghost btn-small" id="backup-btn" type="button" style="justify-self:start">${I.down} Скачать бэкап</button>
    </div>`;
}

// Admin actions use the same server session as the regular account.
function adminBearer() { return localStorage.getItem('hope.accountBearer') || ''; }

function adminPage(section = "overview") {
  const me = auth.current();
  const allowed = ADMIN_SECTIONS.filter(([, , , perm]) => hasPerm(me, perm));
  if (!allowed.length) { location.hash = "#/cabinet"; return ""; }
  let active = allowed.find(([id]) => id === section) ? section : allowed[0][0];
  adminState.section = active;
  const renderers = { overview: secOverview, users: secUsers, roles: secRoles, keys: secKeys, logs: secLogs, launcher: secLauncher, settings: secSettings };
  return `
  <div class="page page-top">
    <section style="padding-top:0">
      <div class="wrap">
        <div class="cab-head reveal">
          <div class="avatar sm admin-ava">${I.shield}</div>
          <div><p class="hello">Панель управления</p><h2>Админка</h2></div>
          <div class="cab-head-actions"><a class="btn btn-ghost btn-small" href="#/cabinet">${I.home} В кабинет</a></div>
        </div>
        <div class="adm2">
          <nav class="adm2-side reveal" aria-label="Разделы">
            ${allowed.map(([id, label, icon]) => `<a href="#/admin/${id}" class="${id === active ? "on" : ""}">${I[icon]}<span>${label}</span></a>`).join("")}
          </nav>
          <div class="adm2-main">${renderers[active]()}</div>
        </div>
      </div>
    </section>
  </div>`;
}

function banDialog(nick) {
  const dlg = document.createElement("dialog");
  dlg.className = "modal";
  dlg.innerHTML = `
    <form method="dialog" class="modal-body" novalidate>
      <h3>Бан ${esc(nick)}</h3>
      <p class="note" style="margin-top:6px">Игрок не сможет войти, пока бан не закончится. Причину он увидит при входе.</p>
      <label class="lbl">Причина
        <input class="field" name="reason" maxlength="80" placeholder="Например: перепродажа ключа" autocomplete="off">
      </label>
      <div class="adm-actions">${BAN_REASONS.map((r) => `<button type="button" class="chip-btn" data-reason="${esc(r)}">${esc(r)}</button>`).join("")}</div>
      <div class="lbl">Срок
        <div class="seg">${BAN_TERMS.map(([v, l], i) => `<label><input type="radio" name="term" value="${v}" ${i === 2 ? "checked" : ""}><span>${l}</span></label>`).join("")}</div>
      </div>
      <label class="check"><input type="checkbox" name="unbeta"> Снять бету</label>
      <div class="modal-actions">
        <button class="btn btn-ghost btn-small" value="cancel">Отмена</button>
        <button class="btn btn-small btn-danger" value="ok">Забанить</button>
      </div>
    </form>`;
  document.body.append(dlg);
  const form = dlg.querySelector("form");
  dlg.querySelectorAll("[data-reason]").forEach((b) => b.addEventListener("click", () => { form.reason.value = b.dataset.reason; }));
  dlg.addEventListener("close", () => {
    if (dlg.returnValue === "ok") {
      const days = +form.term.value;
      const me = auth.current().nick;
      auth.edit(nick, (u) => {
        u.ban = { reason: form.reason.value.trim(), until: days ? Date.now() + days * 864e5 : 0, by: me, at: Date.now() };
        u.banned = false;
        if (form.unbeta.checked) { u.betaUntil = 0; if (u.prefix === "beta") u.prefix = ""; }
        u.log.unshift({ t: Date.now(), text: `Бан ${days ? "на " + days + " дн." : "навсегда"}${u.ban.reason ? ": " + u.ban.reason : ""}` });
      });
      toast(`${nick} забанен ${days ? "на " + days + " дн." : "навсегда"}`);
      render();
    }
    dlg.remove();
  });
  dlg.showModal();
  form.reason.focus();
}

/* ===================== роутер ===================== */
function resolve() {
  const path = location.hash.replace(/^#/, "") || "/";
  if (path.startsWith("/cabinet")) {
    if (!auth.current()) return { view: () => authPage("login"), key: "/cabinet", title: "вход" };
    const tab = path.split("/")[2] || "overview";
    return { view: () => cabinet(tab), key: "/cabinet", title: "кабинет" };
  }
  if (path === "/admin" || path.startsWith("/admin/")) {
    const u = auth.current();
    if (!u || !hasPerm(u, "view")) { location.hash = u ? "#/cabinet" : "#/login"; return null; }
    const sec = path.split("/")[2] || "overview";
    return { view: () => (adminBearer() ? adminPage(sec) : authPage("login")), key: "/admin", title: "админка" };
  }
  if (path === "/login" || path === "/register") {
    if (auth.current()) { location.hash = "#/cabinet"; return null; }
    return { view: () => authPage(path.slice(1)), key: "/cabinet", title: path === "/login" ? "вход" : "регистрация" };
  }
  const map = { "/": [home, "бесплатный клиент"], "/pricing": [pricing, "тарифы"], "/faq": [faq, "FAQ"] };
  const [view, title] = map[path] || map["/"];
  return { view, key: map[path] ? path : "/", title, hero: view === home };
}

let lastKey = "";
function migrate() {
  const users = auth.users();
  const list = Object.values(users);
  if (!list.length) return;
  let changed = false;
  for (const u of list) {
    if (!u.role) { u.role = "user"; changed = true; }
    if (u.prefix === undefined) { u.prefix = ""; changed = true; }
  }
  // админку получают только ники из CONFIG.admins, а не первый зарегавшийся
  const adminNicks = CONFIG.admins.map((n) => n.toLowerCase());
  for (const u of list) {
    if (adminNicks.includes(u.nick.toLowerCase()) && u.role !== "admin") {
      u.role = "admin";
      if (!u.prefix) u.prefix = "admin";
      changed = true;
    }
  }
  if (changed) auth.save(users);
}
// применяем сохранённые настройки сайта (раздел «Настройки» в админке)
function loadConfig() {
  try {
    const saved = JSON.parse(localStorage.getItem("hope.config"));
    if (saved && typeof saved === "object") Object.assign(CONFIG, saved);
  } catch {}
}
loadConfig();
migrate();

// Фоновая сверка серверного бана текущего аккаунта (дамп памяти/взлом защиты):
// если сервер забанил - выкидываем из сессии сразу, не дожидаясь перелогина.
(async () => {
  const cur = auth.current();
  if (!cur) return;
  const ban = await syncServerBan(cur.nick);
  if (ban) { auth.logout(); toast(banText(ban)); location.hash = "#/"; render(); }
})();

function render() {
  const myBan = banInfo(auth.current());
  if (myBan) { auth.logout(); toast(banText(myBan)); }
  const r = resolve();
  if (!r) return;
  app.innerHTML = r.view();
  const sameSection = lastKey === location.hash.split("/").slice(0, 2).join("/") && (r.key === "/cabinet" || r.key === "/admin");
  if (!sameSection) {
    app.firstElementChild?.classList.add("page-enter");
    scrollTo({ top: 0, behavior: "instant" });
  } else {
    app.querySelectorAll(".reveal").forEach((el) => el.classList.add("in"));
    app.querySelector(".cab-main")?.classList.add("tab-enter");
  }
  lastKey = location.hash.split("/").slice(0, 2).join("/");
  document.querySelectorAll(".nav-links a").forEach((a) => a.classList.toggle("active", a.getAttribute("href") === "#" + r.key));
  updateNavUser();
  nav.classList.remove("open");
  document.getElementById("burger").setAttribute("aria-expanded", "false");
  scene?.setMode(r.hero ? "hero" : "page");
  if (!sameSection) scene?.pulse();
  document.title = `${CONFIG.name} - ${r.title}`;
  enhance();
}

function updateNavUser() {
  const u = auth.current();
  const cta = document.querySelector(".nav-cta");
  const cab = document.querySelector('.nav-links a[href="#/cabinet"]');
  if (cab) cab.textContent = u ? "Кабинет" : "Войти";
  if (cta) {
    cta.innerHTML = u ? `<span class="nav-ava">${esc(u.nick[0].toUpperCase())}</span>${esc(u.nick)}${badge(u, true)}` : "Регистрация";
    cta.setAttribute("href", u ? "#/cabinet" : "#/register");
  }
}

/* ===================== поведение ===================== */
const io = new IntersectionObserver((entries) => {
  for (const e of entries) {
    if (!e.isIntersecting) continue;
    e.target.classList.add("in");
    io.unobserve(e.target);
  }
}, { threshold: 0.15, rootMargin: "0px 0px -40px 0px" });

function shake(el) { el.classList.remove("shake"); void el.offsetWidth; el.classList.add("shake"); }

function strength(p) {
  let s = 0;
  if (p.length >= 6) s++;
  if (p.length >= 10) s++;
  if (/[A-ZА-Я]/.test(p) && /[a-zа-я]/.test(p)) s++;
  if (/\d/.test(p) && /[^\w]/.test(p)) s++;
  return s;
}

function enhance() {
  app.querySelector('[data-admin-entry]')?.addEventListener('click', async (event) => {
    event.preventDefault();
    try {
      const response = await fetch((CONFIG.api || '') + '/api/admin/check', {
        headers:{Authorization:'Bearer ' + adminBearer()}, cache:'no-store'
      });
      const result = await response.json();
      if (!response.ok) {
        toast(response.status === 403
          ? 'Сервер не подтвердил права Admin у текущего аккаунта. Выйди и войди снова.'
          : result.error || 'Не удалось проверить доступ к админке');
        return;
      }
      auth.update(u => {u.role = 'admin';});
      await keys.refresh();
      location.hash = '#/admin';
    } catch { toast('Не удалось соединиться с сервером'); }
  });

  app.querySelectorAll(".reveal:not(.in)").forEach((el) => io.observe(el));

  app.querySelectorAll(".feature").forEach((card) => {
    card.addEventListener("pointermove", (e) => {
      const r = card.getBoundingClientRect();
      card.style.setProperty("--mx", `${e.clientX - r.left}px`);
      card.style.setProperty("--my", `${e.clientY - r.top}px`);
    });
  });

  // превью худа: наклон за мышкой и живые цифры
  const stage = document.getElementById("hud-stage");
  if (stage) {
    const world = stage.querySelector(".hud-world");
    stage.addEventListener("pointermove", (e) => {
      const r = stage.getBoundingClientRect();
      const x = (e.clientX - r.left) / r.width - 0.5, y = (e.clientY - r.top) / r.height - 0.5;
      world.style.transform = `rotateY(${x * 14}deg) rotateX(${-y * 10}deg)`;
      stage.style.setProperty("--gx", `${(x + 0.5) * 100}%`);
      stage.style.setProperty("--gy", `${(y + 0.5) * 100}%`);
    });
    stage.addEventListener("pointerleave", () => { world.style.transform = ""; });
    clearInterval(window.__hudLive);
    window.__hudLive = setInterval(() => {
      if (!document.body.contains(stage)) return clearInterval(window.__hudLive);
      const fps = stage.querySelector('[data-live="fps"]'), ping = stage.querySelector('[data-live="ping"]');
      fps.textContent = 158 + Math.round(Math.random() * 14);
      ping.textContent = 16 + Math.round(Math.random() * 5);
      const hp = 6 + Math.random() * 14;
      stage.querySelector('[data-live="hp"]').textContent = hp.toFixed(1) + " hp";
      stage.querySelector('[data-live="bar"]').style.transform = `scaleX(${hp / 20})`;
    }, 1400);
  }

  // магнитные кнопки
  if (matchMedia("(hover: hover)").matches) {
    app.querySelectorAll(".btn").forEach((b) => {
      b.addEventListener("pointermove", (e) => {
        const r = b.getBoundingClientRect();
        b.style.translate = `${(e.clientX - r.left - r.width / 2) * 0.18}px ${(e.clientY - r.top - r.height / 2) * 0.28}px`;
      });
      b.addEventListener("pointerleave", () => { b.style.translate = ""; });
    });
  }

  // FAQ: плавное раскрытие
  app.querySelectorAll(".faq details").forEach((d) => {
    const summary = d.querySelector("summary");
    const body = d.querySelector(".answer");
    summary.addEventListener("click", (e) => {
      e.preventDefault();
      body.getAnimations().forEach((a) => a.cancel());
      const opening = !d.open;
      if (opening) d.open = true;
      const h = body.scrollHeight;
      const anim = body.animate(
        opening ? [{ height: "0px", opacity: 0 }, { height: h + "px", opacity: 1 }] : [{ height: h + "px", opacity: 1 }, { height: "0px", opacity: 0 }],
        { duration: opening ? 380 : 260, easing: "cubic-bezier(0.22, 1, 0.36, 1)" }
      );
      anim.onfinish = () => { if (!opening) d.open = false; };
    });
  });

  // вход / регистрация
  const form = document.getElementById("auth-form");
  if (form) {
    const err = form.querySelector(".form-error");
    const reg = form.dataset.mode === "register";
    form.querySelector(".pw-toggle")?.addEventListener("click", (e) => {
      const input = form.password;
      input.type = input.type === "password" ? "text" : "password";
      e.currentTarget.classList.toggle("on", input.type === "text");
    });
    const meter = form.querySelector(".meter");
    form.password.addEventListener("input", () => {
      if (!meter) return;
      const s = strength(form.password.value);
      meter.dataset.s = form.password.value ? s : "";
    });
    form.addEventListener("submit", async (e) => {
      e.preventDefault();
      const nick = form.nick.value.trim();
      const pass = form.password.value;
      const fail = (msg, field) => { err.textContent = msg; shake(form); field?.focus(); };
      if (!/^\w{3,16}$/.test(nick)) return fail("Логин от 3 до 16 символов: латиница, цифры и _", form.nick);
      if (reg) {
        const email = form.email.value.trim();
        if (email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) return fail("Похоже, в почте опечатка", form.email);
        if (pass.length < 6) return fail("Пароль - минимум 6 символов", form.password);
        if (pass !== form.password2.value) return fail("Пароли не совпадают", form.password2);
      } else if (!pass) return fail("Введи пароль", form.password);
      const btn = form.querySelector("button[type=submit]");
      btn.disabled = true;
      btn.classList.add("loading");
      try {
        if (reg) await auth.register(nick, form.email.value.trim(), pass);
        else await auth.login(nick, pass);
        await new Promise((r) => setTimeout(r, 450));
        toast(reg ? `Аккаунт создан. Привет, ${nick}!` : `С возвращением, ${auth.current().nick}!`);
        location.hash = "#/cabinet";
      } catch (ex) {
        btn.disabled = false;
        btn.classList.remove("loading");
        fail(ex.message);
      }
    });
  }

  // админка
  const search = document.getElementById("adm-search");
  if (search) {
    search.addEventListener("input", () => {
      adminState.q = search.value;
      const pos = search.selectionStart;
      render();
      const again = document.getElementById("adm-search");
      again.focus();
      again.setSelectionRange(pos, pos);
    });
    app.querySelectorAll("[data-filter]").forEach((b) => b.addEventListener("click", () => { adminState.filter = b.dataset.filter; render(); }));
    app.querySelectorAll(".adm-tr[data-nick]").forEach((row) => {
      const nick = row.dataset.nick;
      row.querySelector('[data-act="prefix"]').addEventListener("change", (e) => {
        auth.edit(nick, (u) => { u.prefix = e.target.value; });
        toast(e.target.value ? `${nick}: префикс ${PREFIXES[e.target.value].label}` : `${nick}: префикс снят`);
        render();
      });
      row.querySelector('[data-act="role"]')?.addEventListener("change", async (e) => {
        const r = e.target.value;
        e.target.disabled = true;
        try {
          await adminRequest('/api/admin/user-role', {login:nick, role:r});
          const user = serverUsers?.find(u => u.login === nick);
          if (user) user.role = r;
          toast(`${nick}: роль ${r} сохранена`);
        } catch (error) { toast(error.message); }
        render();
      });
      row.querySelectorAll("button[data-act]").forEach((b) => b.addEventListener("click", () => {
        const act = b.dataset.act;
        if (act === "ban") return banDialog(nick);
        if (act === "delete" && !confirm(`Удалить аккаунт ${nick}? Это нельзя отменить.`)) return;
        auth.edit(nick, (u, users) => {
          if (act === "beta") {
            const d = +b.dataset.days;
            u.betaUntil = Math.max(Date.now(), u.betaUntil || 0) + d * 864e5;
            if (!u.prefix) u.prefix = "beta";
            u.log.unshift({ t: Date.now(), text: `Админ выдал бету на ${d} дн.` });
            toast(`${nick}: +${d} дней беты`);
          } else if (act === "unbeta") {
            u.betaUntil = 0;
            if (u.prefix === "beta") u.prefix = "";
            toast(`${nick}: бета снята`);
          } else if (act === "unban") {
            u.ban = null;
            u.banned = false;
            u.log.unshift({ t: Date.now(), text: "Бан снят" });
            toast(`${nick} разбанен`);
          } else if (act === "delete") {
            delete users[nick.toLowerCase()];
            toast(`${nick} удалён`);
          }
        });
        render();
      }));
    });
  }

  // роли: переключение прав, удаление, создание
  app.querySelectorAll("[data-roleperm]").forEach((b) => b.addEventListener("click", async () => {
    const role = b.dataset.role, perm = b.dataset.roleperm;
    if (role === "admin") return;
    const roles = roleStore.all();
    const r = roles[role];
    if (!r) return;
    const on = r.perms.includes(perm);
    r.perms = on ? r.perms.filter((x) => x !== perm) : [...r.perms.filter((x) => x !== "all"), perm];
    try { await roleStore.save(roles); } catch (error) { toast(error.message); return; }
    render();
  }));
  app.querySelectorAll("[data-delrole]").forEach((b) => b.addEventListener("click", async () => {
    const role = b.dataset.delrole;
    const roles = roleStore.all();
    if (!roles[role] || roles[role].builtin) return;
    if (!confirm(`Удалить роль ${role}? Её пользователи станут user.`)) return;
    delete roles[role];
    try { await roleStore.save(roles); } catch (error) { toast(error.message); return; }
    const users = auth.users();
    for (const id in users) if (users[id].role === role) users[id].role = "user";
    auth.save(users);
    toast(`Роль ${role} удалена`);
    render();
  }));
  app.querySelectorAll("[data-newperm]").forEach((b) => b.addEventListener("click", () => {
    const p = b.dataset.newperm;
    const set = adminState.newRole.perms;
    adminState.newRole.perms = set.includes(p) ? set.filter((x) => x !== p) : [...set, p];
    render();
  }));
  const roleName = document.getElementById("role-name");
  roleName?.addEventListener("input", () => { adminState.newRole.name = roleName.value; });
  document.getElementById("role-create")?.addEventListener("click", async () => {
    const name = (adminState.newRole.name || "").trim().toLowerCase().replace(/[^a-z0-9_]/g, "");
    if (!name) return toast("Впиши название роли");
    const roles = roleStore.all();
    if (roles[name]) return toast("Такая роль уже есть");
    roles[name] = { perms: [...adminState.newRole.perms] };
    try { await roleStore.save(roles); } catch (error) { toast(error.message); return; }
    adminState.newRole = { name: "", perms: [] };
    toast(`Роль ${name} создана`);
    render();
  });

  // настройки сайта
  const settingsForm = document.getElementById("settings-form");
  settingsForm?.addEventListener("submit", (e) => {
    e.preventDefault();
    const f = settingsForm;
    const cfg = {
      beta: { rub: +f.rub.value || 0, uah: +f.uah.value || 0, days: Math.max(1, +f.days.value || 1) },
      telegram: f.telegram.value.trim(),
      tgHandle: f.tgHandle.value.trim(),
      download: f.download.value.trim() || "#",
      admins: f.admins.value.split(",").map((s) => s.trim()).filter(Boolean),
    };
    Object.assign(CONFIG, cfg);
    localStorage.setItem("hope.config", JSON.stringify(cfg));
    toast("Настройки сохранены");
    render();
  });

  UPLOAD_SLOTS.forEach((s) => {
    const f = document.getElementById(`upload-${s.id}`);
    f?.addEventListener("submit", (e) => {
      e.preventDefault();
      const errEl = f.querySelector(".form-error");
      const progEl = f.querySelector(".upload-progress");
      const file = f.file.files[0];
      errEl.textContent = "";
      if (!file) { errEl.textContent = "Выбери файл"; return; }
      const xhr = new XMLHttpRequest();
      xhr.open("PUT", (CONFIG.api || "") + f.dataset.endpoint);
      xhr.setRequestHeader("Authorization", "Bearer " + adminBearer());
      xhr.upload.onprogress = (ev) => {
        if (ev.lengthComputable) progEl.textContent = `Заливаю: ${Math.round((ev.loaded / ev.total) * 100)}%`;
      };
      xhr.onload = () => {
        progEl.textContent = "";
        if (xhr.status === 200) { toast(`${s.title}: залито на сервер`); f.file.value = ""; return; }
        if (xhr.status === 403) { localStorage.removeItem("hope.accountBearer"); render(); return; }
        try { errEl.textContent = JSON.parse(xhr.responseText).error || `Ошибка ${xhr.status}`; }
        catch { errEl.textContent = `Ошибка ${xhr.status}`; }
      };
      xhr.onerror = () => { progEl.textContent = ""; errEl.textContent = "Не получилось соединиться с сервером"; };
      progEl.textContent = "Заливаю: 0%";
      xhr.send(file);
    });
  });

  document.getElementById("backup-btn")?.addEventListener("click", async () => {
    const errEl = document.getElementById("backup-error");
    errEl.textContent = "";
    try {
      const r = await fetch((CONFIG.api || "") + "/api/admin/backup", { headers: { Authorization: "Bearer " + adminBearer() } });
      if (r.status === 403) { localStorage.removeItem("hope.accountBearer"); render(); return; }
      if (!r.ok) {
        let msg = `Ошибка ${r.status}`;
        try { msg = (await r.json()).error || msg; } catch {}
        errEl.textContent = msg;
        return;
      }
      const blob = await r.blob();
      const stamp = new Date().toISOString().replace(/[:.]/g, "-");
      const a = document.createElement("a");
      a.href = URL.createObjectURL(blob);
      a.download = `hope-backup-${stamp}.json`;
      a.click();
      URL.revokeObjectURL(a.href);
      toast("Бэкап скачан");
    } catch {
      errEl.textContent = "Не получилось соединиться с сервером";
    }
  });

  const keygen = document.getElementById("keygen");
  keygen?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const count = Math.max(1, Math.min(50, +keygen.count.value || 1));
    let made;
    try { made = await keys.generate(+keygen.days.value, count); } catch (error) {toast(error.message); return;}
    navigator.clipboard?.writeText(made.join("\n")).catch(() => {});
    toast(count === 1 ? `Ключ ${made[0]} создан и скопирован` : `Создано ${count} ключей, скопированы`);
    render();
  });
  app.querySelectorAll("[data-copy]").forEach((b) => b.addEventListener("click", () => {
    navigator.clipboard?.writeText(b.dataset.copy).then(() => toast("Скопировано"), () => toast(b.dataset.copy));
  }));
  app.querySelectorAll("[data-delkey]").forEach((b) => b.addEventListener("click", async () => {
    try { await keys.revoke(b.dataset.delkey); } catch (error) {toast(error.message);return;}
    toast("Ключ отозван");
    render();
  }));

  document.getElementById("logout")?.addEventListener("click", () => {
    auth.logout();
    toast("Ты вышел. Заходи ещё!");
    location.hash = "#/";
  });

  const redeem = document.getElementById("redeem");
  if (redeem) {
    redeem.key.addEventListener("input", () => {
      const raw = redeem.key.value.toUpperCase().replace(/[^A-Z0-9]/g, "").slice(0, 12);
      redeem.key.value = raw.match(/.{1,4}/g)?.join("-") || "";
    });
    redeem.addEventListener("submit", async (e) => {
      e.preventDefault();
      try {
        const days = await keys.activate(redeem.key.value.trim());
        toast(`Готово! +${days} беты`);
        render();
      } catch (ex) { shake(redeem); toast(ex.message); }
    });
  }

  const passForm = document.getElementById("pass-form");
  passForm?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const err = passForm.querySelector(".form-error");
    const { old, new1, new2 } = passForm;
    if (new1.value.length < 6) { err.textContent = "Новый пароль - минимум 6 символов"; return shake(passForm); }
    if (new1.value !== new2.value) { err.textContent = "Пароли не совпадают"; return shake(passForm); }
    try {
      await auth.changePassword(old.value, new1.value);
      passForm.reset();
      err.textContent = "";
      toast("Пароль обновлён");
    } catch (ex) { err.textContent = ex.message; shake(passForm); }
  });

  // адвент-календарь: открыть сегодняшнее окно / посмотреть прошлый приз
  const advBtn = document.getElementById("adv-open");
  advBtn?.addEventListener("click", async () => {
    if (advBtn.classList.contains("opening")) return;
    let prize;
    try { prize = await openAdventDay(); } catch (ex) { toast(ex.message); return; }
    advBtn.classList.add("opening");
    const calm = matchMedia("(prefers-reduced-motion: reduce)").matches;
    setTimeout(() => prizeDialog(prize, true), calm ? 0 : 480);
  });
  app.querySelectorAll("[data-prize]").forEach((b) => b.addEventListener("click", () => {
    const p = auth.current()?.advent?.[b.dataset.prize];
    if (p) prizeDialog(p, false);
  }));
  app.querySelectorAll("[data-delpromo]").forEach((b) => b.addEventListener("click", () => {
    promos.remove(b.dataset.delpromo);
    toast("Промокод удалён");
    render();
  }));

  // скрытые значения (почта, HWID): клик показывает / прячет
  app.querySelectorAll("[data-spoiler]").forEach((b) => b.addEventListener("click", (e) => {
    e.stopPropagation();
    const open = b.classList.toggle("open");
    b.setAttribute("aria-pressed", String(open));
  }));
  // плашка вкладок кабинета доезжает от прошлой вкладки до новой
  const tabs = app.querySelector(".cab3-tabs");
  if (tabs) requestAnimationFrame(() => requestAnimationFrame(() => tabs.style.setProperty("--i", tabs.dataset.to)));

  document.getElementById("hwid-reset")?.addEventListener("click", () => {
    auth.update((u) => { u.hwid = null; u.log.unshift({ t: Date.now(), text: "Сброшена привязка к ПК" }); });
    toast("Привязка сброшена");
    render();
  });

  app.querySelectorAll("[data-download]").forEach((a) => {
    if (CONFIG.download !== "#") return;
    a.addEventListener("click", (e) => { e.preventDefault(); toast("Ссылка на скачивание скоро появится"); });
  });
}

let toastEl, toastTimer;
function toast(text) {
  if (!toastEl) { toastEl = document.createElement("div"); toastEl.className = "toast"; toastEl.setAttribute("role", "status"); document.body.append(toastEl); }
  toastEl.textContent = text;
  toastEl.classList.add("show");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => toastEl.classList.remove("show"), 2800);
}

document.getElementById("burger").addEventListener("click", () => {
  const open = nav.classList.toggle("open");
  document.getElementById("burger").setAttribute("aria-expanded", String(open));
});
addEventListener("scroll", () => scene?.setScroll(scrollY), { passive: true });

// мягкое свечение за курсором
const glow = document.createElement("div");
glow.className = "cursor-glow";
document.body.append(glow);
let gx = innerWidth / 2, gy = innerHeight / 2, tx = gx, ty = gy;
addEventListener("pointermove", (e) => { tx = e.clientX; ty = e.clientY; glow.classList.add("on"); }, { passive: true });
document.addEventListener("pointerleave", () => glow.classList.remove("on"));
(function follow() {
  gx += (tx - gx) * 0.12; gy += (ty - gy) * 0.12;
  glow.style.transform = `translate(${gx - 300}px, ${gy - 300}px)`;
  requestAnimationFrame(follow);
})();
addEventListener("hashchange", render);

try { scene = initScene(document.getElementById("scene")); } catch (e) { console.warn("3D отключено:", e); }
async function restoreAccount() {
  const token = localStorage.getItem('hope.accountBearer') || sessionStorage.getItem('hope.accountBearer');
  if (token) localStorage.setItem('hope.accountBearer', token);
  if (token) {
    try {
      const response = await fetch((CONFIG.api || '') + '/api/account/me', {headers:{Authorization:'Bearer ' + token}, cache:'no-store'});
      if (response.ok) {
        const profile = await response.json();
        auth.update(u => {u.role = profile.role; u.betaUntil = profile.betaUntil; u.advent = profile.advent || {}; if(profile.createdAt)u.created=profile.createdAt;});
        await refreshServerAdminData();
      } else if (response.status === 401) auth.logout();
    } catch {}
  }
  if (auth.current()?.role === 'admin') {try {await keys.refresh();}catch {}}
  render();
}
async function refreshServerAdminData() {
  serverUsers = null;
  try {
    await roleStore.refresh();
    if (hasPerm(auth.current(), 'users')) {
      const data = await adminRequest('/api/admin/users');
      serverUsers = data.users || [];
    }
  } catch (error) { console.warn('Не удалось загрузить данные админки', error); }
}
restoreAccount();
