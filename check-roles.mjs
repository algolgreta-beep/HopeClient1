import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import {spawn} from 'node:child_process';
import {hashPassword} from './backend/src/crypto.js';

const dir = fs.mkdtempSync(path.join(os.tmpdir(),'hope-roles-'));
const password = hashPassword('test-password');
fs.writeFileSync(path.join(dir,'db.json'), JSON.stringify({users:{
  polar:{login:'polar',...password}, buyer:{login:'buyer',...password}
},keys:{},licenses:{},hwids:{},audit:[]}));
const port = 19000 + Math.floor(Math.random()*10000);
let server;
async function start() {
  server = spawn(process.execPath,['backend/src/index.js'],{env:{...process.env,DATA_DIR:dir,PORT:String(port)},stdio:'pipe'});
  await new Promise((resolve,reject)=>{server.stdout.once('data',resolve);server.once('error',reject);server.once('exit',code=>reject(new Error('Server exited '+code)));});
}
async function stop() { if(server && server.exitCode === null) await new Promise(resolve=>{server.once('exit',resolve);server.kill();}); }
async function call(route,token,body) {
  const r=await fetch(`http://127.0.0.1:${port}${route}`,{method:body?'POST':'GET',headers:{'Content-Type':'application/json',Authorization:'Bearer '+(token||'')},body:body?JSON.stringify(body):undefined});
  return {status:r.status,data:await r.json()};
}
try {
  await start();
  const admin=(await call('/api/login',null,{login:'polar',password:'test-password'})).data.token;
  const user=(await call('/api/login',null,{login:'buyer',password:'test-password'})).data.token;
  assert.equal((await call('/api/admin/user-role',user,{login:'buyer',role:'admin'})).status,403);
  assert.equal((await call('/api/admin/user-role',admin,{login:'buyer',role:'admin'})).status,200);
  assert.equal((await call('/api/account/me',user)).data.role,'admin');
  assert.equal((await call('/api/admin/roles',admin,{roles:{tester:{perms:['view','logs']}}})).status,200);
  assert.equal((await call('/api/admin/user-role',admin,{login:'buyer',role:'tester'})).status,200);
  await stop();
  await start();
  assert.equal((await call('/api/account/me',user)).data.role,'tester');
  assert.deepEqual((await call('/api/roles',user)).data.roles.tester.perms,['view','logs']);
  console.log('Role assignment and persistence passed');
} finally { await stop(); fs.rmSync(dir,{recursive:true,force:true}); }
