import crypto from 'node:crypto';import fs from 'node:fs';import os from 'node:os';import path from 'node:path';import {spawn} from 'node:child_process';import assert from 'node:assert/strict';import {hashPassword} from './backend/src/crypto.js';
const dir=fs.mkdtempSync(path.join(os.tmpdir(),'hope-keys-'));const pass=hashPassword('test-password');
fs.writeFileSync(path.join(dir,'db.json'),JSON.stringify({users:{polar:{login:'polar',...pass},buyer:{login:'buyer',...pass}},keys:{},licenses:{},hwids:{},audit:[]}));
const rsa=crypto.generateKeyPairSync('rsa',{modulusLength:2048});const pem=rsa.privateKey.export({type:'pkcs8',format:'pem'});
let p;
async function start(){p=spawn(process.execPath,['backend/src/index.js'],{env:{...process.env,DATA_DIR:dir,PORT:'18378',RSA_PRIVATE_KEY:Buffer.from(pem).toString('base64')},stdio:'pipe'});await new Promise((r,j)=>{p.stdout.once('data',r);p.once('error',j)});}
async function call(route,token,body){const r=await fetch('http://localhost:18378'+route,{method:body?'POST':'GET',headers:{'Content-Type':'application/json',Authorization:'Bearer '+(token||'')},body:body?JSON.stringify(body):undefined});return {status:r.status,data:await r.json()};}
try{await start();const a=(await call('/api/login','',{login:'polar',password:'test-password'})).data.token;const u=(await call('/api/login','',{login:'buyer',password:'test-password'})).data.token;
assert.equal((await call('/api/admin/keygen',u,{days:30,count:1})).status,403);
const made=await call('/api/admin/keygen',a,{days:30,count:2});assert.equal(made.status,200);const [key,revoked]=made.data.keys;
assert.equal(Object.keys((await call('/api/admin/keys',a)).data.keys).length,2);
const redeemed=await call('/api/redeem',u,{key});assert.equal(redeemed.status,200);assert.ok(redeemed.data.betaUntil>Date.now()+29*86400000);
async function native(){
 const body=JSON.stringify({key,hwid:'a'.repeat(64),nonce:'b'.repeat(32)});
 const sig=crypto.createHmac('sha256',crypto.createHash('sha256').update(key).digest()).update(body).digest('hex');
 const response=await fetch('http://localhost:18378/api/license/native',{method:'POST',headers:{'Content-Type':'application/json','X-Sig':sig},body});assert.equal(response.status,200);
 const bytes=Buffer.from(await response.arrayBuffer()),length=bytes.readUInt32LE(256),payload=bytes.subarray(260,260+length);
 assert.ok(crypto.verify('sha256',payload,rsa.publicKey,bytes.subarray(0,256)));
 const info=JSON.parse(payload);assert.equal(info.hwid,'a'.repeat(64));assert.equal(info.nonce,'b'.repeat(32));
 const dec=crypto.createDecipheriv('aes-256-gcm',Buffer.from(info.aes,'base64'),Buffer.from(info.iv,'base64'));dec.setAuthTag(Buffer.from(info.tag,'base64'));
 return JSON.parse(Buffer.concat([dec.update(bytes.subarray(260+length)),dec.final()]));
}
const license1=await native(),license2=await native();assert.equal(license1.grant,license2.grant);assert.equal(license1.exp,redeemed.data.betaUntil);
assert.equal((await call('/api/redeem',u,{key})).status,409);
assert.equal((await call('/api/admin/key-revoke',a,{key:revoked})).status,200);assert.equal((await call('/api/redeem',u,{key:revoked})).status,403);
const prize=await call('/api/advent/open',u,{});const again=await call('/api/advent/open',u,{});assert.deepEqual(prize.data,again.data);
const changed=await call('/api/account/password',u,{oldPassword:'test-password',newPassword:'new-password'});assert.equal(changed.status,200);assert.equal((await call('/api/account/me',u)).status,401);
assert.equal((await call('/api/login','',{login:'buyer',password:'new-password'})).status,200);
p.kill();await new Promise(r=>p.once('exit',r));await start();const db=JSON.parse(fs.readFileSync(path.join(dir,'db.json')));assert.equal(db.keys[key].redeemedBy,'buyer');assert.ok(db.keys[revoked].revokedAt);assert.equal(db.users.polar.role,'admin');
console.log('PASS: authorization, key generation/list, redemption/expiry, repeat denial, revocation, daily reward, RSA/AES license signature + stable grant, password rotation, persistence across restart');
}finally{p?.kill();}
