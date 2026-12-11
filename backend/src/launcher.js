import fs from 'node:fs';
import path from 'node:path';
import crypto from 'node:crypto';
import { store } from './store.js';
import { verifyPassword } from './crypto.js';
const sessions = new Map(), grants = new Map(), attempts = new Map();
const day = 86400000;
function reply(res, status, data) { res.writeHead(status, {'Content-Type':'application/json; charset=utf-8','Cache-Control':'no-store'}); res.end(JSON.stringify(data)); }
function fail(status, message) { throw Object.assign(new Error(message), {status}); }
function account(req) {
 const token = (req.headers.authorization || '').replace(/^Bearer /, '');
 const s = sessions.get(token);
 if (!s || s.expires < Date.now()) fail(401, 'Войди в аккаунт снова');
 const u = store.users()[s.login];
 if (!u || u.banned || u.hash !== s.passwordHash || u.launcherHwid !== s.hwid) fail(403, 'Доступ запрещён');
 return {u, token};
}
function privileged(u) { return ['admin','developer','dev'].includes(u.role); }
function profile(u) { return {name:u.login, role:u.role || 'user', plan:privileged(u)?'dev':u.betaUntil>Date.now()?'beta':'free', subscriptionUntil:new Date(Math.max(u.betaUntil || 0, privileged(u)?Date.now()+day:0)).toISOString()}; }
function buildFor(u, branch) {
 if (!['stable','beta'].includes(branch)) fail(404, 'Ветка недоступна');
 if (branch === 'beta' && !privileged(u) && !(u.betaUntil > Date.now())) fail(403, 'Нужен бета-доступ');
 const file = path.join(store.dataDir, 'mods', branch === 'stable'?'hope-free.jar':'hope-beta.jar');
 if (!fs.existsSync(file)) fail(404, 'Сборка ещё не опубликована на сайте');
 const stat = fs.statSync(file);
 const sha256 = crypto.createHash('sha256').update(fs.readFileSync(file)).digest('hex');
 return {file, metadata:{branch, version:'1.21.11',size:stat.size,sha256,created_at:stat.mtime.toISOString()}};
}
export async function launcherApi(req,res,body) {
 const url = new URL(req.url,'http://localhost'), route = url.pathname;
 if (!(route.startsWith('/api/launcher/') || ['/api/auth/me','/api/auth/logout','/api/settings','/api/visit','/api/cosmetics/my','/cosmetics/manifest.json'].includes(route))) return false;
 try {
 if (route === '/api/launcher/login' && req.method === 'POST') {
  const ip=req.socket.remoteAddress+'|'+(req.headers['x-forwarded-for']||'');
  const hits=(attempts.get(ip)||[]).filter(t=>t>Date.now()-300000);
  if(hits.length>=8) fail(429,'Слишком много попыток входа');
  hits.push(Date.now()); attempts.set(ip,hits);
  if(typeof body.name!=='string'||typeof body.password!=='string'||!/^\w{3,16}$/.test(body.name)||typeof body.hwid!=='string'||!/^[a-f0-9]{64}$/i.test(body.hwid)) fail(400,'Укажи логин, пароль и HWID');
  const key=body.name.toLowerCase(), u=store.users()[key];
  if(!u || !verifyPassword(body.password,u.salt,u.hash)) fail(401,'Неверный логин или пароль');
  if(u.banned) fail(403,'Аккаунт заблокирован');
  if(u.launcherHwid && u.launcherHwid!==body.hwid) fail(403,'Аккаунт привязан к другому компьютеру');
  u.launcherHwid=body.hwid; store.save();
  const token=crypto.randomBytes(32).toString('hex');
  for(const [k,s] of sessions) if(s.expires<Date.now()) sessions.delete(k);
  sessions.set(token,{login:key,hwid:body.hwid,passwordHash:u.hash,expires:Date.now()+7*day});
  reply(res,200,{token,user:profile(u)});
 } else if(route==='/api/settings') reply(res,200,{clientVersion:'1.21.11',name:'Hope'});
 else if(route==='/api/visit') reply(res,200,{total:Object.keys(store.users()).length});
 else if(route==='/cosmetics/manifest.json') reply(res,200,[]);
 else if(route==='/api/auth/me') reply(res,200,{user:profile(account(req).u)});
 else if(route==='/api/auth/logout') { sessions.delete(account(req).token); reply(res,200,{ok:true}); }
 else if(route==='/api/cosmetics/my') {account(req); reply(res,200,{owned:[],equipped:[]});}
 else if(route==='/api/launcher/builds') {const {u}=account(req); reply(res,200,{build:buildFor(u,url.searchParams.get('branch')||'stable').metadata});}
 else if(route==='/api/launcher/token' && req.method==='POST') {
  const {u,token:session}=account(req), branch=body.branch||'stable', b=buildFor(u,branch);
  for(const [k,g] of grants) if(g.expires<Date.now()) grants.delete(k);
  const token=crypto.randomBytes(32).toString('hex'); grants.set(token,{session,branch,sha256:b.metadata.sha256,expires:Date.now()+120000});
  u.launcherKeys ||= {};
  let clientKey=u.launcherKeys[branch];
  let license=clientKey && store.keys()[clientKey];
  if(!license || license.revokedAt) {
    clientKey='CLIENT-'+crypto.randomBytes(24).toString('hex');
    license={days:1,src:'launcher',redeemedBy:u.login,createdAt:Date.now()};
    u.launcherKeys[branch]=clientKey;store.keys()[clientKey]=license;
  }
  license.activatedAt ||= Date.now();
  license.expiresAt=branch==='beta' && !privileged(u)?Math.min(u.betaUntil,Date.now()+day):Date.now()+day;
  store.save();
  reply(res,200,{token,build:b.metadata,clientKey});
 } else if(route.startsWith('/api/launcher/download/') && req.method==='GET') {
  const {u,token:session}=account(req), token=route.split('/').pop(), g=grants.get(token);
  if(!g||g.session!==session||g.expires<Date.now()) fail(403,'Ссылка истекла');
  const b=buildFor(u,g.branch); if(b.metadata.sha256!==g.sha256) fail(409,'Сборка обновилась, повтори загрузку');
  grants.delete(token); res.writeHead(200,{'Content-Type':'application/octet-stream','Content-Length':b.metadata.size,'Cache-Control':'no-store'}); fs.createReadStream(b.file).pipe(res);
 } else fail(404,'Не найдено');
 }catch(e){reply(res,e.status||500,{error:e.status?e.message:'Ошибка сервера'});}
 return true;
}
