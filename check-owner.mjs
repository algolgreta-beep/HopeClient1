import fs from 'node:fs';import os from 'node:os';import path from 'node:path';import {spawn} from 'node:child_process';import assert from 'node:assert/strict';
const dir=fs.mkdtempSync(path.join(os.tmpdir(),'hope-owner-'));
const p=spawn(process.execPath,['backend/src/index.js'],{env:{...process.env,DATA_DIR:dir,PORT:'18377'},stdio:'pipe'});
try{await new Promise((r,j)=>{p.stdout.once('data',r);p.once('error',j)});const db=JSON.parse(fs.readFileSync(path.join(dir,'db.json')));assert.equal(db.users.polar.role,'admin');assert.equal(db.users.polar.login,'polar');assert.equal(db.users.polar.hash.length,64);console.log('PASS: original polar seeded as server admin; password hash preserved');}finally{p.kill();}
