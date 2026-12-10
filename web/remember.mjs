// "Ghi nhớ đăng nhập trên máy này" cho bản Web/iPhone/Windows.
// - Tên đăng nhập và phiên đăng nhập (8 giờ) lưu trong localStorage.
// - Mật khẩu được mã hóa AES-GCM bằng một khóa sinh ra trên chính thiết bị, lưu trong IndexedDB
//   ở dạng KHÔNG xuất ra được (non-extractable): chép dữ liệu sang máy khác cũng không giải mã được.
// - "Đăng xuất" xóa toàn bộ; "Thoát" chỉ đóng màn hình, lần mở sau vào thẳng.
const STORE_KEY='soxe.remember.v1',DB_NAME='soxe-remember',DB_STORE='keys',KEY_ID='device-key';
const SESSION_MAX_MS=7.5*60*60*1000; // máy chủ cấp phiên 8 giờ; chừa 30 phút an toàn
const enc=new TextEncoder(),dec=new TextDecoder();
const b64=bytes=>btoa(String.fromCharCode(...new Uint8Array(bytes)));
const unb64=text=>Uint8Array.from(atob(text),c=>c.charCodeAt(0));

function openDb(idb=globalThis.indexedDB){
  return new Promise((resolve,reject)=>{
    if(!idb)return reject(new Error('Thiết bị không hỗ trợ lưu khóa.'));
    const request=idb.open(DB_NAME,1);
    request.onupgradeneeded=()=>request.result.createObjectStore(DB_STORE);
    request.onsuccess=()=>resolve(request.result);request.onerror=()=>reject(request.error);
  });
}
function tx(db,mode,work){
  return new Promise((resolve,reject)=>{const t=db.transaction(DB_STORE,mode),store=t.objectStore(DB_STORE),request=work(store);t.oncomplete=()=>resolve(request?.result);t.onerror=()=>reject(t.error);t.onabort=()=>reject(t.error);});
}

export class RememberedLogin{
  constructor({storage=globalThis.localStorage,idb=globalThis.indexedDB,subtle=globalThis.crypto?.subtle,now=()=>Date.now()}={}){
    this.storage=storage;this.idb=idb;this.subtle=subtle;this.now=now;
  }
  read(){try{return JSON.parse(this.storage?.getItem(STORE_KEY)||'null')||null;}catch{return null;}}
  write(value){try{this.storage?.setItem(STORE_KEY,JSON.stringify(value));}catch{}}
  enabled(){return !!this.read()?.username;}
  username(){return this.read()?.username||'';}
  /** Phiên còn hạn (chưa quá 7,5 giờ). */
  session(){const r=this.read();return r?.token&&this.now()-(r.tokenAt||0)<SESSION_MAX_MS?r.token:'';}
  saveSession(token){const r=this.read();if(!r||!token)return;if(r.token!==token){r.token=token;r.tokenAt=this.now();this.write(r);}}
  dropSession(){const r=this.read();if(!r)return;delete r.token;delete r.tokenAt;this.write(r);}
  async key(){
    const db=await openDb(this.idb);
    try{
      let key=await tx(db,'readonly',s=>s.get(KEY_ID));
      if(!key){key=await this.subtle.generateKey({name:'AES-GCM',length:256},false,['encrypt','decrypt']);await tx(db,'readwrite',s=>s.put(key,KEY_ID));}
      return key;
    }finally{db.close();}
  }
  async save(username,password,token){
    const entry={username,savedAt:this.now()};
    if(token){entry.token=token;entry.tokenAt=this.now();}
    try{
      if(password&&this.subtle){const iv=globalThis.crypto.getRandomValues(new Uint8Array(12));const data=await this.subtle.encrypt({name:'AES-GCM',iv},await this.key(),enc.encode(password));entry.secret={iv:b64(iv),data:b64(data)};}
    }catch{/* Không lưu được mật khẩu: vẫn nhớ tên đăng nhập và phiên. */}
    this.write(entry);
  }
  async updatePassword(password){const r=this.read();if(!r)return;await this.save(r.username,password,r.token);const n=this.read();if(r.tokenAt&&n.token)n.tokenAt=r.tokenAt;this.write(n);}
  async password(){
    const secret=this.read()?.secret;if(!secret||!this.subtle)return '';
    try{return dec.decode(await this.subtle.decrypt({name:'AES-GCM',iv:unb64(secret.iv)},await this.key(),unb64(secret.data)));}catch{return '';}
  }
  async forget(){
    try{this.storage?.removeItem(STORE_KEY);}catch{}
    try{const db=await openDb(this.idb);try{await tx(db,'readwrite',s=>s.delete(KEY_ID));}finally{db.close();}}catch{}
  }
}
