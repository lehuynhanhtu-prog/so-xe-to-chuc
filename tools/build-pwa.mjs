// Builds the standalone web app (iPhone "Add to Home Screen") into docs/app/.
// No bundler: the page loads the same ES modules as the Apps Script UI, straight from GitHub Pages.
import {readFile,writeFile,mkdir,copyFile,readdir,rm} from 'node:fs/promises';

const out='docs/app';
await rm(out,{recursive:true,force:true});
await mkdir(out+'/icons',{recursive:true});

let html=await readFile('web/cloud.html','utf8');
const module=html.match(/<script type="module">([\s\S]*?)<\/script>/);
if(!module)throw new Error('Missing cloud UI module');
const imports=[...module[1].matchAll(/from '\.\/([a-z0-9-]+\.mjs)'/g)].map(m=>m[1]);

// Copy every module the UI imports, plus their own relative imports.
const queue=[...new Set(imports)],copied=new Set();
while(queue.length){
  const file=queue.shift();
  if(copied.has(file))continue;
  copied.add(file);
  const source=await readFile('web/'+file,'utf8');
  for(const m of source.matchAll(/from '\.\/([a-z0-9-]+\.mjs)'/g))queue.push(m[1]);
  await writeFile(out+'/'+file,source);
}
await copyFile('web/jszip.min.js',out+'/jszip.min.js');
await copyFile('web/jszip-LICENSE.markdown',out+'/jszip-LICENSE.markdown');
for(const icon of await readdir('docs/icons'))await copyFile('docs/icons/'+icon,out+'/icons/'+icon);

const head=[
  '<meta name="apple-mobile-web-app-status-bar-style" content="default">',
  '<meta name="mobile-web-app-capable" content="yes">',
  '<link rel="apple-touch-icon" sizes="180x180" href="icons/icon-192.png">',
  '<script src="../cloud-config.js"></script>'
].join('\n');
html=html.replace('<link rel="apple-touch-icon" href="icons/icon-192.png">',head);
if(!html.includes('../cloud-config.js'))throw new Error('Could not inject PWA head tags');
html=html.replace(/<title>[^<]*<\/title>/,'<title>Sổ Xe Tổ Chức</title>');
await writeFile(out+'/index.html',html);

await writeFile(out+'/manifest.webmanifest',JSON.stringify({
  id:'./',
  name:'Sổ Xe Tổ Chức',
  short_name:'Sổ Xe',
  description:'Ghi chi phí, phân công và bàn giao xe cho cơ quan.',
  lang:'vi',
  start_url:'./',
  scope:'./',
  display:'standalone',
  background_color:'#f4f7fb',
  theme_color:'#176a65',
  icons:[
    {src:'icons/icon-192.png',sizes:'192x192',type:'image/png',purpose:'any'},
    {src:'icons/icon-512.png',sizes:'512x512',type:'image/png',purpose:'any'}
  ]
},null,2)+'\n');
console.log('Standalone web app built in '+out+' ('+copied.size+' modules).');
