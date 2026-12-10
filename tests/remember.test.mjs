import test from 'node:test';
import assert from 'node:assert/strict';
import {RememberedLogin} from '../web/remember.mjs';

const memory=()=>{const m=new Map();return {getItem:k=>m.has(k)?m.get(k):null,setItem:(k,v)=>m.set(k,String(v)),removeItem:k=>m.delete(k)};};

test('remembers username and a session for at most 7.5 hours, never the plain password',async()=>{
  let now=1_000_000;const storage=memory();
  const r=new RememberedLogin({storage,idb:null,subtle:null,now:()=>now});
  await r.save('laixe','mat-khau-bi-mat','token-1');
  assert.equal(r.username(),'laixe');assert.equal(r.session(),'token-1');
  assert.ok(!storage.getItem('soxe.remember.v1').includes('mat-khau-bi-mat'));
  now+=7*60*60*1000;assert.equal(r.session(),'token-1');
  now+=31*60*1000;assert.equal(r.session(),'');
  r.saveSession('token-2');assert.equal(r.session(),'token-2');
  r.dropSession();assert.equal(r.session(),'');assert.equal(r.username(),'laixe');
  await r.forget();assert.equal(r.enabled(),false);assert.equal(r.username(),'');
});

test('corrupt storage is treated as nothing saved',()=>{
  const storage=memory();storage.setItem('soxe.remember.v1','{not json');
  const r=new RememberedLogin({storage,idb:null,subtle:null});
  assert.equal(r.enabled(),false);assert.equal(r.session(),'');
});
