import test from 'node:test';
import assert from 'node:assert/strict';
import {httpRpc,serviceEndpoint,resetEndpoint} from '../web/cloud-service.mjs';

const URL1='https://script.google.com/macros/s/AKfyTEST_1/exec';
const json=(body,status=200)=>({ok:status<300,status,json:async()=>body});

test('posts login to the signed endpoint and unwraps the envelope',async()=>{
  resetEndpoint();
  const calls=[];
  const fetcher=async(url,init)=>{calls.push([url,init]);if(url.endsWith('android-service-config.json'))return json({serviceUrl:URL1});return json({ok:true,result:{token:'t'}});};
  const result=await httpRpc('login',{username:'a',password:'b'},{fetcher,endpoint:o=>serviceEndpoint({...o,base:'https://x.github.io/so-xe-to-chuc/app/'})});
  assert.deepEqual(result,{token:'t'});
  assert.equal(calls[0][0],'https://x.github.io/so-xe-to-chuc/android-service-config.json');
  assert.equal(calls[1][0],URL1);
  assert.deepEqual(JSON.parse(calls[1][1].body),{method:'login',request:{username:'a',password:'b'}});
  assert.equal(calls[1][1].credentials,'omit');
});

test('server errors and network failures surface as errors',async()=>{
  const endpoint=async()=>URL1;
  await assert.rejects(httpRpc('api',{},{endpoint,fetcher:async()=>json({ok:false,error:'Sai mật khẩu.'})}),/Sai mật khẩu/);
  await assert.rejects(httpRpc('api',{},{endpoint,fetcher:async()=>{throw new TypeError('x');}}),/failed to fetch/i);
  await assert.rejects(httpRpc('api',{},{endpoint,fetcher:async()=>json({},502)}),/HTTP 502/);
});

test('bootstrap and unknown methods are refused outside Apps Script',async()=>{
  const endpoint=async()=>URL1,fetcher=async()=>assert.fail('no request expected');
  await assert.rejects(httpRpc('bootstrap',{},{endpoint,fetcher}),/Apps Script của Admin/);
  await assert.rejects(httpRpc('evil',{},{endpoint,fetcher}),/RPC không hợp lệ/);
});

test('falls back to cloud-config and rejects non-Apps-Script URLs',async()=>{
  resetEndpoint();
  globalThis.SO_XE_CLOUD_URL=URL1;
  const bad=async()=>json({serviceUrl:'https://evil.example/exec'});
  assert.equal(await serviceEndpoint({fetcher:bad,base:'https://x.github.io/a/app/'}),URL1);
  resetEndpoint();
  globalThis.SO_XE_CLOUD_URL='https://evil.example/exec';
  await assert.rejects(serviceEndpoint({fetcher:bad,base:'https://x.github.io/a/app/'}),/Chưa cấu hình/);
  delete globalThis.SO_XE_CLOUD_URL;resetEndpoint();
});
