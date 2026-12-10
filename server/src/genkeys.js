// Генерация пары RSA для лицензий.
// Приватный ключ сохраняется в data/private.pem (и печатается base64 для env RSA_PRIVATE_KEY).
// Публичный модуль (256 байт) печатается как C-массив — его надо вставить в native/src/guard.cpp.
import crypto from 'crypto';
import fs from 'fs';
import path from 'path';

const DATA_DIR = process.env.DATA_DIR || path.join(process.cwd(), 'data');
fs.mkdirSync(DATA_DIR, { recursive: true });

const { publicKey, privateKey } = crypto.generateKeyPairSync('rsa', {
  modulusLength: 2048,
  publicExponent: 65537,
});

const privPem = privateKey.export({ type: 'pkcs8', format: 'pem' });
const privFile = path.join(DATA_DIR, 'private.pem');
fs.writeFileSync(privFile, privPem);

const jwk = publicKey.export({ format: 'jwk' });
const modulus = Buffer.from(jwk.n, 'base64url'); // 256 байт

let c = 'const uint8_t RSA_MODULUS[256] = {\n    ';
for (let i = 0; i < modulus.length; i++) {
  c += '0x' + modulus[i].toString(16).padStart(2, '0') + ',';
  if (i % 12 === 11) c += '\n    ';
  else c += ' ';
}
c = c.replace(/,\s*$/, '') + '\n};';

console.log('Приватный ключ сохранён:', privFile);
console.log('\n--- для native/src/guard.cpp (заменить RSA_MODULUS) ---\n');
console.log(c);
console.log('\n--- для Railway env RSA_PRIVATE_KEY (base64) ---\n');
console.log(Buffer.from(privPem).toString('base64'));
