import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import {store} from './store.js';
import {loadPrivateKey} from './crypto.js';
const privateFile=path.join(store.dataDir,'private.pem');
if(!process.env.RSA_PRIVATE_KEY && !fs.existsSync(privateFile)) {
 const {privateKey}=crypto.generateKeyPairSync('rsa',{modulusLength:2048,publicExponent:65537});
 fs.writeFileSync(privateFile,privateKey.export({type:'pkcs8',format:'pem'}),{flag:'wx',mode:0o600});
}
const signingKey=loadPrivateKey();
if(!signingKey) throw new Error('Signing key is unavailable');
const publicKey=crypto.createPublicKey(signingKey);
export const publicLicenseKey=publicKey.export({format:'jwk'});
const contentFile=path.join(store.dataDir,'content.key');
if(!fs.existsSync(contentFile)) fs.writeFileSync(contentFile,crypto.randomBytes(32),{flag:'wx',mode:0o600});
const content=fs.readFileSync(contentFile);
if(content.length!==32) throw new Error('Invalid content key file');
export const resourceGrant=content.toString('hex');
