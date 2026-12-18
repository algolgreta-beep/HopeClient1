// Сервер лицензий Hope. Node без зависимостей (встроенные http + crypto).
// Маршруты:
//   GET  /api/health
//   POST /api/register        {login,password}              -> {token}  (1 IP = 1 аккаунт)
//   POST /api/login           {login,password}              -> {token,role}
//   POST /api/redeem          {token,key}                   -> {ok,betaUntil}
//   Админка живёт на реальном аккаунте с role=admin (Bearer <token> из /api/login),
//   не на общем секрете - его подделать из консоли браузера нельзя, сервер каждый раз
//   сверяет роль по базе. ADMIN_TOKEN остался только для первого назначения админа.
//   POST /api/admin/promote   {login}       (X-Admin-Token) -> {ok,role}  (назначить аккаунту role=admin)
//   POST /api/admin/keygen    {days,count}  (Bearer admin)  -> {keys:[...]}
//   PUT  /api/admin/launcher  тело = exe    (Bearer admin)  -> {ok,size}  (заливка файла лаунчера)
//   GET  /download/launcher   -> сам exe лаунчера (отдаётся с диска, в git не лежит)
//   PUT  /api/admin/mod/:branch тело = jar  (Bearer admin)  -> {ok,size}  (заливка мода, branch=free|beta)
//   GET  /download/mod/:branch -> сам .jar мода (branch=free|beta)
//   GET  /api/admin/check     (Bearer admin) -> {ok:true,login} / 403 (проверка сессии для входа в админку сайта)
//   GET  /api/admin/audit     (Bearer admin) -> {entries:[...]} (журнал действий админов)
//   GET  /api/admin/backup    (Bearer admin) -> db.json целиком (бэкап базы)
//   POST /api/license/native  {key,hwid,nonce} (X-Sig)      -> бинарь: [подпись 256][len][payload][AES-GCM]
//                             (1 HWID - 1 аккаунт: чужой HWID на привязанном ключе -> бан и отказ)
import http from 'http';
import { createHash } from 'node:crypto';
import {publicLicenseKey,resourceGrant} from './key-material.js';
import { launcherApi } from './launcher.js';
import fs from 'fs';
import path from 'path';
import { fileURLToPath } from 'url';
import { store } from './store.js';
import {
  hashPassword, verifyPassword, signPayload, randomToken, randomBytes,
  aesGcmEncrypt, hmacSha256Hex, sha256, safeEqual,
} from './crypto.js';

const PORT = process.env.PORT || 8080;
const ADMIN_TOKEN = process.env.ADMIN_TOKEN || 'dev-admin-token';
const ADMIN_IS_DEFAULT = ADMIN_TOKEN === 'dev-admin-token';
const DAY = 86400000;

// Owner-authorized recovery of the original seeded polar account.
// Existing passwords and tokens are preserved; new registrations cannot claim it.
store.db.migrations ||= {};
if (!store.db.migrations['polar-server-account-v2']) {
  const owner = store.users().polar ||= {
    login:'polar', salt:'b790fed98a2f64f2209bec42', hash:'9a0ca46fed381e742a3920c3d8054b7ee6b9c5b8376d38ae1dc3ce998995c86b',
    createdAt:Date.now(), betaUntil:0, banned:false
  };
  owner.role = 'admin';
  store.db.migrations['polar-server-account-v2'] = Date.now();
  store.audit().push({login:owner.login, action:'owner-account-recovery', at:Date.now()});
  store.save();
}

// Файлы, которые заливаются/раздаются с диска (не через git — большие и приватные).
const UPLOADS = {
  launcher: { dir: 'launcher', file: 'Hope.exe' },
  'mod-free': { dir: 'mods', file: 'hope-free.jar' },
  'mod-beta': { dir: 'mods', file: 'hope-beta.jar' },
};

// Папка сайта (frontend). На проде backend отдаёт и сайт, и API — один сервис.
const __dirname = path.dirname(fileURLToPath(import.meta.url));
const SITE_DIR = process.env.SITE_DIR || path.join(__dirname, '..', '..', 'frontend');
const MIME = {
  '.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8', '.svg': 'image/svg+xml', '.png': 'image/png',
  '.jpg': 'image/jpeg', '.jpeg': 'image/jpeg', '.gif': 'image/gif', '.ico': 'image/x-icon',
  '.json': 'application/json; charset=utf-8', '.webp': 'image/webp', '.map': 'application/json',
  '.woff': 'font/woff', '.woff2': 'font/woff2', '.ttf': 'font/ttf',
};
function serveStatic(res, urlPath) {
  let rel = decodeURIComponent(urlPath);
  if (rel === '/' || rel === '') rel = '/index.html';
  const full = path.join(SITE_DIR, path.normalize(rel));
  if (!full.startsWith(SITE_DIR)) return send(res, 403, { error: 'нет' }); // защита от ../
  fs.readFile(full, (err, data) => {
    if (err) { // неизвестный путь -> index.html (на случай роутинга сайта)
      fs.readFile(path.join(SITE_DIR, 'index.html'), (e2, idx) => {
        if (e2) return send(res, 404, { error: 'не найдено' });
        res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8', 'Content-Length': idx.length });
        res.end(idx);
      });
      return;
    }
    const ct = MIME[path.extname(full).toLowerCase()] || 'application/octet-stream';
    res.writeHead(200, { 'Content-Type': ct, 'Content-Length': data.length });
    res.end(data);
  });
}

function send(res, code, obj) {
  const body = Buffer.from(JSON.stringify(obj));
  res.writeHead(code, { 'Content-Type': 'application/json', 'Content-Length': body.length });
  res.end(body);
}

function readBody(req) {
  return new Promise((resolve) => {
    const chunks = [];
    let size = 0;
    req.on('data', (c) => {
      size += c.length;
      if (size > 1 << 16) { req.destroy(); return; } // тело больше 64 КБ не принимаем
      chunks.push(c);
    });
    req.on('end', () => {
      const raw = Buffer.concat(chunks).toString('utf8');
      try { resolve({ obj: JSON.parse(raw || '{}'), raw }); }
      catch { resolve({ obj: null, raw }); }
    });
    req.on('error', () => resolve({ obj: null, raw: '' }));
  });
}

// Берём ПОСЛЕДНИЙ IP из X-Forwarded-For - это тот, кого видел прокси Railway.
// Первый (и любой кроме последнего) может вписать сам клиент, поэтому ему верить нельзя
// (иначе рейт-лимит и "1 IP - 1 аккаунт" ниже обходятся одним заголовком).
function clientIp(req) {
  const xff = req.headers['x-forwarded-for'];
  if (xff) {
    const parts = xff.split(',').map((s) => s.trim()).filter(Boolean);
    if (parts.length) return parts[parts.length - 1];
  }
  return req.socket.remoteAddress || '?';
}
function isLoopback(req) {
  const a = req.socket.remoteAddress || '';
  return a === '127.0.0.1' || a === '::1' || a === '::ffff:127.0.0.1';
}

// Настоящий вход в админку: не общий секрет, который можно подсмотреть/угадать,
// а конкретный аккаунт с паролем и ролью admin, проверяемой на сервере при каждом запросе
// (как и обычный логин, просто с доп. требованием role === 'admin').
function requireAdmin(req) {
  const h = req.headers['authorization'] || '';
  const token = h.startsWith('Bearer ') ? h.slice(7) : '';
  if (!token) return null;
  const u = Object.values(store.users()).find((x) => x.token && safeEqual(x.token, token));
  if (!u || u.banned || u.role !== 'admin') return null;
  return u;
}

const defaultRoles = {
  admin:{perms:['all'],builtin:true},
  developer:{perms:['view','users','keys','logs'],builtin:true},
  support:{perms:['view','users','logs'],builtin:true},
  user:{perms:[],builtin:true}
};
const rolePermissions = new Set(['view','users','keys','roles','logs','settings']);
function allRoles() {
  return {...defaultRoles,...(store.db.roles || {}),admin:defaultRoles.admin,user:defaultRoles.user};
}
function accountFromRequest(req) {
  const token = (req.headers.authorization || '').replace(/^Bearer /,'');
  return token && Object.values(store.users()).find(u => u.token && safeEqual(u.token,token) && !u.banned);
}
function requirePermission(req, permission) {
  const user = accountFromRequest(req);
  const perms = user && allRoles()[user.role || 'user']?.perms;
  return Array.isArray(perms) && (perms.includes('all') || perms.includes(permission)) ? user : null;
}

function audit(login, action, details = '') {
  const log = store.audit();
  log.push({ login, action, details, at: Date.now() });
  if (log.length > 500) log.splice(0, log.length - 500);
  store.saveSoon();
}

// ---- простой рейт-лимит в памяти: не больше `max` запросов за `windowMs` на (ip+маршрут)
const hits = new Map();
function rateLimit(req, route, max, windowMs) {
  const now = Date.now();
  const key = clientIp(req) + '|' + route;
  const arr = (hits.get(key) || []).filter((t) => now - t < windowMs);
  arr.push(now);
  hits.set(key, arr);
  return arr.length <= max;
}
setInterval(() => { // чистка старых записей
  const now = Date.now();
  for (const [k, arr] of hits) if (!arr.some((t) => now - t < 3600000)) hits.delete(k);
}, 600000).unref?.();

function makeKey() {
  const abc = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789'; // без похожих символов, 31 знак
  const bytes = randomBytes(8);
  const chunk = (o) => [...bytes.slice(o, o + 4)].map((b) => abc[b % abc.length]).join('');
  return `HOPE-${chunk(0)}-${chunk(4)}`;
}

const routes = {
  'GET /api/account/me': (req, res) => {
    const token = (req.headers.authorization || '').replace(/^Bearer /, '');
    const u = token && Object.values(store.users()).find(x => x.token && safeEqual(x.token, token));
    if (!u || u.banned) return send(res, 401, {error:'Нужен вход'});
    send(res, 200, {login:u.login, role:u.role || 'user', betaUntil:u.betaUntil || 0, advent:u.advent || {}, createdAt:u.createdAt || 0});
  },
  'GET /api/license/public-key': (req,res) => send(res,200,publicLicenseKey),
  'GET /download/hopeguard.dll': (req,res) => {
    const file=path.join(__dirname,'..','native','hopeguard.dll');
    fs.stat(file,(error,stat)=>{
      if(error) return send(res,404,{error:'Native DLL is not published'});
      res.writeHead(200,{'Content-Type':'application/octet-stream','Content-Length':stat.size,'Cache-Control':'no-cache'});
      fs.createReadStream(file).pipe(res);
    });
  },
  'GET /download/native/:sha/hopefull.dll': (req,res) => {
    const sha=req.url.split('/')[3]||'';
    if(!/^[a-f0-9]{64}$/.test(sha)) return send(res,404,{error:'Native release not found'});
    const file=path.join(__dirname,'..','native','releases',sha,'hopefull.dll');
    fs.readFile(file,(error,data)=>{
      if(error) return send(res,404,{error:'Native release not found'});
      const actual=createHash('sha256').update(data).digest('hex');
      if(actual!==sha) return send(res,503,{error:'Native release integrity check failed'});
      res.writeHead(200,{'Content-Type':'application/octet-stream','Content-Length':data.length,'Cache-Control':'public, max-age=31536000, immutable'});
      res.end(data);
    });
  },
  'GET /api/health': (req, res) => send(res, 200, { ok: true, time: Date.now() }),

  'POST /api/register': async (req, res, body) => {
    if (!rateLimit(req, 'register', 10, 3600000)) return send(res, 429, { error: 'слишком часто' });
    const login = (body.login || '').trim();
    const password = body.password || '';
    if (!/^\w{3,16}$/.test(login)) return send(res, 400, { error: 'логин 3-16 символов' });
    if (password.length < 6) return send(res, 400, { error: 'пароль минимум 6 символов' });
    const users = store.users();
    if (users[login.toLowerCase()]) return send(res, 409, { error: 'логин занят' });
    const ip = clientIp(req);
    if (Object.values(users).some((u) => u.ip === ip)) return send(res, 409, { error: 'с этого IP уже есть аккаунт' });
    const { salt, hash } = hashPassword(password);
    const token = randomToken();
    users[login.toLowerCase()] = { login, salt, hash, token, createdAt: Date.now(), betaUntil: 0, banned: false, ip };
    store.saveSoon();
    send(res, 200, { token, login });
  },

  'POST /api/login': async (req, res, body) => {
    if (!rateLimit(req, 'login', 8, 300000)) return send(res, 429, { error: 'слишком много попыток, подожди' });
    const u = store.users()[(body.login || '').trim().toLowerCase()];
    if (!u || !verifyPassword(body.password || '', u.salt, u.hash))
      return send(res, 401, { error: 'неверный логин или пароль' });
    if (u.banned) return send(res, 403, { error: 'аккаунт заблокирован' });
    u.token = randomToken();
    store.saveSoon();
    send(res, 200, { token: u.token, login: u.login, betaUntil: u.betaUntil || 0, role: u.role || 'user' });
  },

  // Бутстрап: назначить аккаунту роль admin. Единственное место, где всё ещё
  // спрашивается общий ADMIN_TOKEN (из Railway) - дальше вход в саму админку идёт
  // через обычный логин этого аккаунта, с проверкой role на сервере.
  'POST /api/admin/promote': async (req, res, body) => {
    if (ADMIN_IS_DEFAULT && !isLoopback(req)) return send(res, 403, { error: 'admin отключён: задай ADMIN_TOKEN' });
    if (!safeEqual(req.headers['x-admin-token'] || '', ADMIN_TOKEN)) return send(res, 403, { error: 'нет доступа' });
    const login = (body.login || '').trim().toLowerCase();
    const u = store.users()[login];
    if (!u) return send(res, 404, { error: 'аккаунт не найден' });
    u.role = 'admin';
    store.save();
    audit(u.login, 'promote', 'назначен admin');
    send(res, 200, { ok: true, login: u.login, role: u.role });
  },

  'POST /api/redeem': async (req, res, body) => {
    if (!rateLimit(req, 'redeem', 20, 3600000)) return send(res, 429, { error: 'слишком часто' });
    const bearer = (req.headers.authorization || '').replace(/^Bearer /, '');
    const u = Object.values(store.users()).find((x) => x.token && safeEqual(x.token, bearer || body.token || ''));
    if (!u) return send(res, 401, { error: 'нужен вход' });
    if (u.banned) return send(res, 403, { error: 'аккаунт заблокирован' });
    const key = String(body.key || '').trim().toUpperCase();
    const k = store.keys()[key];
    if (!k) return send(res, 404, { error: 'ключ не найден' });
    if (k.revokedAt || k.flagged) return send(res, 403, {error:'Ключ отозван'});
    if (k.owner && k.owner.toLowerCase() !== u.login.toLowerCase()) return send(res,403,{error:'Ключ выдан другому аккаунту'});
    if (k.redeemedBy) return send(res, 409, { error: 'ключ уже использован' });
    const base = Math.max(Date.now(), u.betaUntil || 0);
    u.betaUntil = base + k.days * DAY;
    k.redeemedBy = u.login; // ключ закрепляется за аккаунтом
    k.redeemedAt = Date.now();
    k.activatedAt = k.redeemedAt;
    k.expiresAt = u.betaUntil;
    store.save();
    send(res, 200, { ok: true, betaUntil: u.betaUntil });
  },

  'POST /api/account/password': (req,res,body) => {
    const token=(req.headers.authorization || '').replace(/^Bearer /,'');
    const u=token && Object.values(store.users()).find(x=>x.token && safeEqual(x.token,token));
    if(!u || u.banned) return send(res,401,{error:'Нужен вход'});
    if(!rateLimit(req,'password',8,300000)) return send(res,429,{error:'Слишком часто'});
    if(typeof body.oldPassword!=='string'||!verifyPassword(body.oldPassword,u.salt,u.hash)) return send(res,403,{error:'Старый пароль не подходит'});
    if(typeof body.newPassword!=='string'||body.newPassword.length<6) return send(res,400,{error:'Пароль минимум 6 символов'});
    Object.assign(u,hashPassword(body.newPassword)); u.token=randomToken(); store.save();
    send(res,200,{token:u.token});
  },
  'POST /api/advent/open': (req,res) => {
    const token=(req.headers.authorization || '').replace(/^Bearer /,'');
    const u=token && Object.values(store.users()).find(x=>x.token && safeEqual(x.token,token));
    if(!u || u.banned) return send(res,401,{error:'Нужен вход'});
    const parts=Object.fromEntries(new Intl.DateTimeFormat('en-US',{timeZone:'Europe/Kyiv',year:'numeric',month:'numeric',day:'numeric'}).formatToParts(new Date()).map(p=>[p.type,p.value]));
    if(+parts.month!==12) return send(res,403,{error:'Календарь открыт в декабре'});
    const stamp=`${parts.year}-12-${parts.day}`; u.advent ||= {};
    if(!u.advent[stamp]) {
      const bytes=randomBytes(3);
      if(bytes[0]<115) {
        const pct=[10,10,15,15,20,25][bytes[1]%6];
        u.advent[stamp]={type:'promo',code:'HOPE-'+randomToken(4).toUpperCase(),pct,until:Date.now()+7*DAY,at:Date.now()};
      } else {
        const hours=bytes[1]<89?4:1;let code;do{code=makeKey();}while(store.keys()[code]);
        store.keys()[code]={days:hours/24,hours,owner:u.login,src:'advent',createdAt:Date.now()};
        u.advent[stamp]={type:'key',code,hours,at:Date.now()};
      }
      store.save();
    }
    send(res,200,{prize:u.advent[stamp],stamp});
  },
  'GET /api/admin/keys': (req, res) => {
    if (!requirePermission(req,'keys')) return send(res,403,{error:'Нет доступа'});
    const keys = Object.fromEntries(Object.entries(store.keys()).filter(([,k])=>k.src!=='launcher').map(([key,k]) => [key, {
      days:k.days, hours:k.hours || 0, src:k.src || "admin", created:k.createdAt, usedBy:k.redeemedBy || null,
      usedAt:k.redeemedAt || 0, revokedAt:k.revokedAt || 0, expiresAt:k.expiresAt || 0
    }]));
    send(res,200,{keys});
  },
  'POST /api/admin/key-revoke': (req,res,body) => {
    const admin=requirePermission(req,'keys');
    if(!admin) return send(res,403,{error:'Нет доступа'});
    const key=String(body.key || '').trim().toUpperCase(), k=store.keys()[key];
    if(!k) return send(res,404,{error:'Ключ не найден'});
    k.revokedAt=Date.now(); store.save(); audit(admin.login,'key-revoke',key);
    send(res,200,{ok:true});
  },
  'POST /api/admin/keygen': async (req, res, body) => {
    const admin = requirePermission(req,'keys');
    if (!admin) return send(res, 403, { error: 'нет доступа' });
    const days = Math.max(1, Math.min(3650, parseInt(body.days, 10) || 90));
    const count = Math.max(1, Math.min(500, parseInt(body.count, 10) || 1));
    const made = [];
    for (let i = 0; i < count; i++) {
      let code; do { code = makeKey(); } while (store.keys()[code]);
      store.keys()[code] = { days, createdAt: Date.now() };
      made.push(code);
    }
    store.save();
    audit(admin.login, 'keygen', `${count} ключей на ${days} дней`);
    send(res, 200, { keys: made, days });
  },

  // то, что зовёт hopeguard.dll
  // Ответ: [подпись RSA 256][длина payload 4 LE][payload JSON][шифртекст AES-GCM].
  'POST /api/license/native': async (req, res, body, raw) => {
    if (!rateLimit(req, 'native', 30, 300000)) return send(res, 429, { error: 'слишком часто' });
    const key = body.key || '';
    const hwid = body.hwid || '';
    const nonce = body.nonce || '';
    if (typeof key !== 'string' || !/^[a-f0-9]{64}$/i.test(hwid) || !/^[a-f0-9]{32}$/i.test(nonce)) return send(res, 400, { error: 'Неверный формат key, hwid или nonce' });

    const k = store.keys()[key];
    if (!k || k.revokedAt || k.flagged) return send(res, 403, { error: 'ключ неверный или отозван' });

    // обязательная проверка целостности запроса: HMAC сырого тела на ключе sha256(key)
    const sigHdr = req.headers['x-sig'] || '';
    const expect = hmacSha256Hex(sha256(Buffer.from(key)), raw);
    if (!safeEqual(sigHdr, expect)) return send(res, 403, { error: 'подпись запроса неверна' });

    // если ключ закреплён за аккаунтом - аккаунт не должен быть забанен
    if (k.redeemedBy) {
      const owner = store.users()[k.redeemedBy.toLowerCase()];
      if (owner && owner.banned) return send(res, 403, { error: 'аккаунт заблокирован' });

      // 1 HWID - 1 аккаунт: этот компьютер уже закреплён за другим ником -> бан и кик
      const hwids = store.hwids();
      const bound = hwids[hwid];
      if (!bound) {
        hwids[hwid] = { login: k.redeemedBy, boundAt: Date.now() };
        store.saveSoon();
      } else if (bound.login.toLowerCase() !== k.redeemedBy.toLowerCase()) {
        if (owner && !owner.banned) {
          owner.banned = true;
          owner.banReason = `HWID уже привязан к аккаунту ${bound.login}`;
          owner.bannedAt = Date.now();
          store.save();
        }
        return send(res, 403, { error: `Этот компьютер уже привязан к аккаунту ${bound.login}. Зайдите с того ника.` });
      }
    }

    const now = Date.now();
    if (!k.activatedAt) {
      k.activatedAt = now;
      k.expiresAt = now + k.days * DAY;
      k.hwid = hwid;
      store.save();
    } else {
      if (k.hwid && k.hwid !== hwid) return send(res, 403, { error: 'ключ привязан к другой машине' });
      if (now > k.expiresAt) return send(res, 403, { error: 'лицензия истекла' });
    }

    // блоб разблокировки - то, без чего клиент не работает (здесь: грант + срок)
    if (!k.hwid) k.hwid = hwid;
    k.grant = resourceGrant;
    store.save();
    const blob = Buffer.from(JSON.stringify({ ok: true, key, exp: k.expiresAt, grant: k.grant }));
    const aes = randomBytes(32);
    const iv = randomBytes(12);
    const { ct, tag } = aesGcmEncrypt(aes, iv, blob);

    // nonce клиента возвращаем в ПОДПИСАННОМ payload - привязка ответа к конкретному запросу (анти-реплей)
    const payload = Buffer.from(JSON.stringify({
      key, hwid, nonce, exp: k.expiresAt,
      aes: aes.toString('base64'), iv: iv.toString('base64'), tag: tag.toString('base64'),
    }));
    const rsaSig = signPayload(payload); // 256 байт
    const lenBuf = Buffer.alloc(4);
    lenBuf.writeUInt32LE(payload.length, 0);

    const out = Buffer.concat([rsaSig, lenBuf, payload, ct]);
    res.writeHead(200, { 'Content-Type': 'application/octet-stream', 'Content-Length': out.length });
    res.end(out);
  },

  // Отчёт hopeguard.dll о нарушении защиты (дамп памяти процесса / отладка / патч).
  // Тело {key,hwid,reason} подписано тем же HMAC, что и /api/license/native.
  // По ключу находим аккаунт-владельца и баним его.
  'POST /api/security/report': async (req, res, body, raw) => {
    if (!rateLimit(req, 'sec', 30, 300000)) return send(res, 429, { error: 'слишком часто' });
    const key = body.key || '';
    const hwid = body.hwid || '';
    const reason = String(body.reason || '').slice(0, 64);
    if (!key) return send(res, 400, { error: 'нужен key' });

    const k = store.keys()[key];
    if (!k || k.revokedAt || k.flagged) return send(res, 403, { error: 'ключ неверный или отозван' });

    const sigHdr = req.headers['x-sig'] || '';
    const expect = hmacSha256Hex(sha256(Buffer.from(key)), raw);
    if (!safeEqual(sigHdr, expect)) return send(res, 403, { error: 'подпись запроса неверна' });

    const label = ({ 'memory-dump': 'Дамп памяти процесса', dump: 'Дамп памяти процесса',
      debugger: 'Отладка клиента', tamper: 'Патч защиты' })[reason] || 'Взлом защиты';

    // помечаем ключ и баним владельца (если ключ уже закреплён за аккаунтом)
    k.flagged = true;
    k.flagReason = reason || 'security';
    k.flaggedAt = Date.now();
    if (hwid) k.flagHwid = hwid;
    if (k.redeemedBy) {
      const owner = store.users()[k.redeemedBy.toLowerCase()];
      if (owner && !owner.banned) {
        owner.banned = true;
        owner.banReason = label;
        owner.bannedAt = Date.now();
      }
    }
    store.save();
    send(res, 200, { ok: true });
  },

  // Сайт спрашивает статус бана по логину (аккаунты у сайта и сервера — по логину).
  'GET /api/ban-status': async (req, res) => {
    if (!rateLimit(req, 'banstatus', 60, 300000)) return send(res, 429, { error: 'слишком часто' });
    const login = (new URL(req.url, 'http://x').searchParams.get('login') || '').trim().toLowerCase();
    const u = login && store.users()[login];
    if (!u || !u.banned) return send(res, 200, { banned: false });
    send(res, 200, { banned: true, reason: u.banReason || '', at: u.bannedAt || 0 });
  },

  // Проверка сессии: сайт держит за этой проверкой всю админку, чтобы локальная
  // роль "admin" в localStorage сама по себе ничего не открывала - нужен реальный
  // аккаунт с паролем и role=admin, подтверждённый сервером.
  'GET /api/admin/check': (req, res) => {
    if (!rateLimit(req, 'admincheck', 20, 300000)) return send(res, 429, { error: 'слишком часто' });
    const admin = requirePermission(req,'view');
    if (!admin) return send(res, 403, { error: 'нет доступа' });
    send(res, 200, { ok: true, login: admin.login });
  },

  'GET /api/admin/users': (req, res) => {
    const admin = requirePermission(req,'users');
    if (!admin) return send(res,403,{error:'Нет доступа'});
    const users = Object.values(store.users()).map(u => ({
      login:u.login, role:u.role || 'user', betaUntil:u.betaUntil || 0,
      banned:!!u.banned, banReason:u.banReason || '', bannedAt:u.bannedAt || 0,
      createdAt:u.createdAt || 0, email:u.email || ''
    })).sort((a,b)=>b.createdAt-a.createdAt);
    send(res,200,{users});
  },

  'GET /api/roles': (req,res) => {
    if (!accountFromRequest(req)) return send(res,401,{error:'Нужен вход'});
    send(res,200,{roles:allRoles()});
  },
  'POST /api/admin/user-role': (req,res,body) => {
    const admin = requireAdmin(req);
    if (!admin) return send(res,403,{error:'Нет доступа'});
    const login = String(body.login || '').trim().toLowerCase();
    const role = String(body.role || '');
    const user = store.users()[login];
    if (!user) return send(res,404,{error:'Пользователь не найден'});
    if (user === admin) return send(res,400,{error:'Нельзя изменить свою роль'});
    if (!Object.hasOwn(allRoles(),role)) return send(res,400,{error:'Роль не найдена'});
    user.role = role;
    audit(admin.login,'user-role',`${user.login}: ${role}`);
    store.save();
    send(res,200,{ok:true,role});
  },
  'POST /api/admin/roles': (req,res,body) => {
    const admin = requireAdmin(req);
    if (!admin) return send(res,403,{error:'Нет доступа'});
    const roles = body.roles;
    if (!roles || typeof roles !== 'object' || Array.isArray(roles) || Object.keys(roles).length > 100)
      return send(res,400,{error:'Некорректные роли'});
    const saved = {};
    for (const [name,role] of Object.entries(roles)) {
      if (name === 'admin' || name === 'user') continue;
      if (!/^[a-z0-9_]{1,16}$/.test(name) || ['__proto__','constructor','prototype'].includes(name) ||
          !Array.isArray(role?.perms) || role.perms.some(p=>!rolePermissions.has(p)))
        return send(res,400,{error:'Некорректная роль'});
      saved[name] = {perms:[...new Set(role.perms)],builtin:Object.hasOwn(defaultRoles,name)};
    }
    const previous = allRoles();
    store.db.roles = saved;
    const updated = allRoles();
    for (const name of Object.keys(previous)) {
      if (!Object.hasOwn(updated,name)) for (const user of Object.values(store.users()))
        if (user.role === name) user.role = 'user';
    }
    audit(admin.login,'roles-update');
    store.save();
    send(res,200,{roles:updated});
  },

  // Журнал действий админов (как было, что сделали).
  'GET /api/admin/audit': (req, res) => {
    if (!requirePermission(req,'logs')) return send(res, 403, { error: 'нет доступа' });
    send(res, 200, { entries: store.audit().slice(-200).reverse() });
  },

  // Бэкап базы: отдаём db.json целиком, чтобы можно было скачать и сохранить снэпшот.
  'GET /api/admin/backup': (req, res) => {
    const admin = requireAdmin(req);
    if (!admin) return send(res, 403, { error: 'нет доступа' });
    audit(admin.login, 'backup', 'скачал бэкап базы');
    const body = Buffer.from(JSON.stringify(store.db, null, 2));
    const stamp = new Date().toISOString().replace(/[:.]/g, '-');
    res.writeHead(200, {
      'Content-Type': 'application/json; charset=utf-8',
      'Content-Length': body.length,
      'Content-Disposition': `attachment; filename="hope-backup-${stamp}.json"`,
    });
    res.end(body);
  },

  // Отдаём файл лаунчера с диска (не из git — exe туда не кладём).
  'GET /download/launcher': (req, res) => serveUpload(res, 'launcher'),
  'GET /download/mod/free': (req, res) => serveUpload(res, 'mod-free'),
  'GET /download/mod/beta': (req, res) => serveUpload(res, 'mod-beta'),
};

function serveUpload(res, key) {
  const u = UPLOADS[key];
  const file = path.join(store.dataDir, u.dir, u.file);
  fs.stat(file, (err, st) => {
    if (err) return send(res, 404, { error: 'файл скоро появится' });
    res.writeHead(200, {
      'Content-Type': 'application/octet-stream',
      'Content-Length': st.size,
      'Content-Disposition': `attachment; filename="${u.file}"`,
    });
    fs.createReadStream(file).pipe(res);
  });
}

// Заливка файла (сырое тело, не JSON) — отдельно от общего роутинга,
// т.к. файл большой и обычный readBody режет тело на 64 КБ.
function uploadFile(key, req, res) {
  const admin = requireAdmin(req);
  if (!admin) return send(res, 403, { error: 'нет доступа' });
  const u = UPLOADS[key];
  const dir = path.join(store.dataDir, u.dir);
  fs.mkdirSync(dir, { recursive: true });
  const dest = path.join(dir, u.file);
  const tmp = dest + '.' + process.pid + '.tmp';
  const out = fs.createWriteStream(tmp);
  let size = 0;
  const MAX = 300 * 1024 * 1024; // 300 МБ с запасом
  let tooBig = false;
  req.on('data', (c) => {
    size += c.length;
    if (size > MAX && !tooBig) { tooBig = true; req.destroy(); out.destroy(); fs.unlink(tmp, () => {}); }
  });
  req.on('error', () => {});
  req.pipe(out);
  out.on('finish', () => {
    if (tooBig) return;
    fs.rename(tmp, dest, (err) => {
      if (err) return send(res, 500, { error: String(err.message || err) });
      audit(admin.login, 'upload', `${key}: ${u.file} (${size} байт)`);
      send(res, 200, { ok: true, size });
    });
  });
  out.on('error', (e) => send(res, 500, { error: String(e.message || e) }));
}

const UPLOAD_ROUTES = {
  '/api/admin/launcher': 'launcher',
  '/api/admin/mod/free': 'mod-free',
  '/api/admin/mod/beta': 'mod-beta',
};

const server = http.createServer(async (req, res) => {
  const url = req.url.split('?')[0];
  if (req.method === 'PUT' && UPLOAD_ROUTES[url]) return uploadFile(UPLOAD_ROUTES[url], req, res);
  const handler = routes[`${req.method} ${url}`];
  if (!handler) {
    let input = {};
    if (req.method === 'POST' && url.startsWith('/api/launcher/')) {
      const parsed = await readBody(req);
      if (!parsed.obj) return send(res, 400, {error:'Bad JSON'});
      input = parsed.obj;
    }
    if (await launcherApi(req, res, input)) return;
    if (req.method === 'GET' && !url.startsWith('/api/')) return serveStatic(res, url);
    return send(res, 404, { error: 'не найдено' });
  }
  let parsed = { obj: {}, raw: '' };
  if (req.method === 'POST') parsed = await readBody(req);
  if (req.method === 'POST' && parsed.obj === null) return send(res, 400, { error: 'плохой JSON' });
  try {
    await handler(req, res, parsed.obj || {}, parsed.raw);
  } catch (e) {
    send(res, 500, { error: String(e && e.message || e) });
  }
});

server.listen(PORT, () => {
  console.log(`сервер лицензий Hope на :${PORT}, данные в ${store.dataDir}`);
  if (ADMIN_IS_DEFAULT) console.log('ВНИМАНИЕ: ADMIN_TOKEN по умолчанию - keygen работает только с localhost. Задай свой ADMIN_TOKEN на проде.');
});
