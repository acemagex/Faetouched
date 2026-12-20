// which GeckoLib creature models in the pack have a two-part leg, and an empty top bone
const {execFileSync}=require('child_process');const path=require('path');
const ids=['endermanoverhaul','creeperoverhaul','crittersandcompanions','mowziesmobs','biomeswevegone','yungscavebiomes'];
for(const id of ids){let out;try{out=execFileSync('node',['tools/jar.js','list',id,'geo/.*[.]geo[.]json'],{encoding:'utf8',maxBuffer:1e8})}catch(e){console.log(id,'ERR',String(e.message).slice(0,200));continue}
 const files=out.split(/\r?\n/).map(l=>(l.match(/assets\S+\.geo\.json/)||[])[0]).filter(Boolean).filter(f=>/entit|mob|geo\/[^/]+$/i.test(f)&&!/block|item|armor/i.test(f));
 let two=[],n=0;for(const f of files){let j;try{j=JSON.parse(execFileSync('node',['tools/jar.js','read',id,f],{encoding:'utf8',maxBuffer:1e8}).replace(/^[^{]*/,''))}catch(e){console.log('  bad',f);continue}
  n++;const bs=(j['minecraft:geometry']||[])[0].bones||[];const legs=bs.filter(b=>/leg|thigh/i.test(b.name)&&bs.some(c=>c.parent===b.name&&(c.cubes||[]).length));const roots=bs.filter(b=>!b.parent);
  if(legs.length>=2)two.push(path.basename(f,'.geo.json')+'('+legs.length+(roots.length===1&&!(roots[0].cubes||[]).length?', empty top':', top not empty')+')')}
 console.log(id,'models',n,'| two-part legs:',two.join(', ')||'none')}
