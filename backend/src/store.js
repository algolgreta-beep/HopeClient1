// Простое JSON-хранилище с атомарной записью. Для небольшой базы ключей/аккаунтов
// этого хватает; на Railway файл кладётся на volume (DATA_DIR), чтобы переживал рестарты.
import fs from 'fs';
import path from 'path';

const DATA_DIR = process.env.DATA_DIR || process.env.RAILWAY_VOLUME_MOUNT_PATH || path.join(process.cwd(), 'data');
const FILE = path.join(DATA_DIR, 'db.json');

fs.mkdirSync(DATA_DIR, { recursive: true });

const empty = { users: {}, keys: {}, licenses: {}, hwids: {}, audit: [] };
let db = load();

function load() {
  try {
    return { ...empty, ...JSON.parse(fs.readFileSync(FILE, 'utf8')) };
  } catch (error) {
    if (error.code !== 'ENOENT') throw error;
    return structuredClone(empty);
  }
}

let saveTimer = null;
function save() {
  // атомарно: пишем во временный файл и переименовываем
  const tmp = FILE + '.' + process.pid + '.tmp';
  fs.writeFileSync(tmp, JSON.stringify(db, null, 2));
  fs.renameSync(tmp, FILE);
}
function saveSoon() {
  if (saveTimer) return;
  saveTimer = setTimeout(() => { saveTimer = null; save(); }, 200);
}

export const store = {
  get db() { return db; },
  users: () => db.users,
  keys: () => db.keys,
  licenses: () => db.licenses,
  hwids: () => db.hwids,
  audit: () => db.audit,
  save,
  saveSoon,
  dataDir: DATA_DIR,
};
