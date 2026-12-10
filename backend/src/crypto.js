// Крипта сервера лицензий: пароли (PBKDF2) и подпись лицензии (RSA-2048).
// Приватный ключ живёт только здесь. Публичный зашит в hopeguard.dll и проверяет подпись.
import crypto from 'crypto';
import fs from 'fs';
import path from 'path';

// ---- пароли
export function hashPassword(password, salt = crypto.randomBytes(16).toString('hex')) {
  const hash = crypto.pbkdf2Sync(password, salt, 120000, 32, 'sha256').toString('hex');
  return { salt, hash };
}
export function verifyPassword(password, salt, hash) {
  const h = crypto.pbkdf2Sync(password, salt, 120000, 32, 'sha256').toString('hex');
  return crypto.timingSafeEqual(Buffer.from(h), Buffer.from(hash));
}

// ---- приватный ключ RSA: из env RSA_PRIVATE_KEY (base64 PEM) или data/private.pem
let privateKey = null;
export function loadPrivateKey() {
  if (privateKey) return privateKey;
  let pem = null;
  if (process.env.RSA_PRIVATE_KEY) {
    pem = Buffer.from(process.env.RSA_PRIVATE_KEY, 'base64').toString('utf8');
  } else {
    const file = path.join(process.env.DATA_DIR || path.join(process.cwd(), 'data'), 'private.pem');
    if (fs.existsSync(file)) pem = fs.readFileSync(file, 'utf8');
  }
  if (!pem) return null;
  privateKey = crypto.createPrivateKey(pem);
  return privateKey;
}

// Подпись payload приватным ключом (PKCS#1 v1.5, SHA-256) — ровно то, что проверяет DLL.
export function signPayload(payloadBuffer) {
  const key = loadPrivateKey();
  if (!key) throw new Error('нет приватного ключа (запусти npm run keys или задай RSA_PRIVATE_KEY)');
  return crypto.sign('sha256', payloadBuffer, key); // 256 байт для RSA-2048
}

export function randomToken(bytes = 24) {
  return crypto.randomBytes(bytes).toString('hex');
}

export function randomBytes(n) {
  return crypto.randomBytes(n);
}

// AES-256-GCM шифрование блоба. Возвращает шифртекст и 16-байтный тег аутентификации.
export function aesGcmEncrypt(key, iv, plaintext) {
  const cipher = crypto.createCipheriv('aes-256-gcm', key, iv);
  const ct = Buffer.concat([cipher.update(plaintext), cipher.final()]);
  const tag = cipher.getAuthTag();
  return { ct, tag };
}

// HMAC-SHA256 — для проверки целостности запроса от DLL (заголовок X-Sig).
export function hmacSha256Hex(key, message) {
  return crypto.createHmac('sha256', key).update(message).digest('hex');
}

export function sha256(buf) {
  return crypto.createHash('sha256').update(buf).digest();
}

// Сравнение строк за постоянное время (против тайминг-атак на токены/подписи).
export function safeEqual(a, b) {
  const ba = Buffer.from(String(a));
  const bb = Buffer.from(String(b));
  if (ba.length !== bb.length) return false;
  return crypto.timingSafeEqual(ba, bb);
}
