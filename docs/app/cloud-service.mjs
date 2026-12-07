// RPC to the single-owner Apps Script service.
// Inside Apps Script (HtmlService) it uses google.script.run; as a standalone web app
// (GitHub Pages, iPhone "Add to Home Screen") it posts JSON to the deployment's /exec URL,
// the same HTTPS API the Android app uses.
const SERVICE_URL=/^https:\/\/script\.google\.com\/macros\/s\/[A-Za-z0-9_-]+\/exec$/;
let endpointPromise=null;
export function resetEndpoint(){endpointPromise=null;}
export function serviceEndpoint({fetcher=globalThis.fetch,base=globalThis.location?.href}={}){
  if(!endpointPromise)endpointPromise=(async()=>{
    // The signed Android config is updated automatically when the Google owner changes.
    try{
      const response=await fetcher(new URL('../android-service-config.json',base).href,{cache:'no-store'});
      if(response.ok){const config=await response.json();if(SERVICE_URL.test(config?.serviceUrl||''))return config.serviceUrl;}
    }catch{}
    const fallback=globalThis.SO_XE_CLOUD_URL||'';
    if(SERVICE_URL.test(fallback))return fallback;
    throw new Error('Chưa cấu hình địa chỉ máy chủ. Vui lòng báo Admin của đơn vị.');
  })().catch(error=>{endpointPromise=null;throw error;});
  return endpointPromise;
}
export async function httpRpc(method,request={},{fetcher=globalThis.fetch,endpoint=serviceEndpoint}={}){
  if(method==='bootstrap')throw new Error('Khởi tạo tổ chức lần đầu chỉ làm được trên trang Apps Script của Admin.');
  if(!['health','login','api'].includes(method))throw new Error('RPC không hợp lệ.');
  const url=await endpoint({fetcher});
  let response;
  try{
    response=await fetcher(url,{method:'POST',headers:{'Content-Type':'text/plain;charset=utf-8'},body:JSON.stringify(method==='health'?{method}:{method,request}),credentials:'omit',redirect:'follow'});
  }catch{throw new Error('Network: failed to fetch');}
  if(!response.ok)throw new Error('HTTP '+response.status);
  let envelope;
  try{envelope=await response.json();}catch{throw new Error('Apps Script trả về dữ liệu không hợp lệ.');}
  if(!envelope?.ok)throw new Error(envelope?.error||'Dịch vụ không xử lý được yêu cầu.');
  return envelope.result;
}
export function rpc(method,request={}){
  if(!globalThis.google?.script?.run)return httpRpc(method,request);
  return new Promise((resolve,reject)=>{
    const call=google.script.run.withSuccessHandler(resolve).withFailureHandler(error=>reject(new Error(error?.message||'Không kết nối được dịch vụ.')));
    if(method==='health')call.sxHealth();
    else if(method==='login')call.sxLogin(request);
    else if(method==='bootstrap')call.sxBootstrap(request);
    else if(method==='api')call.sxApi(request);
    else reject(new Error('RPC không hợp lệ.'));
  });
}
export class CloudService{
  constructor(){this.token='';this.account=null;this.tail=Promise.resolve();}
  accept(r){if(r.token)this.token=r.token;if(r.data)this.account=r.data.me;return r;}
  async login(username,password){return this.accept(await rpc('login',{username,password}));}
  api(action,args={}){const work=()=>rpc('api',{token:this.token,action,args}).then(r=>this.accept(r));const pending=this.tail.then(work,work);this.tail=pending.catch(()=>{});return pending;}
  logout(){const token=this.token;this.token='';this.account=null;return rpc('api',{token,action:'logout'});}
}
