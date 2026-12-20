// Throwaway (B-214): the Leshy's legs in side view, walking over blocks with its stand-in Blockbench walk, each part of
// the plan switched on in turn. node prototypes/ik-mod/walk.js [path to leshy.bbmodel]
// Units: blocks and seconds; forward is +x; an angle is positive when it swings the foot forward.
// Second version: the first read one point under a sole one block long, a hitbox too narrow, and stairs of only five
// steps with flat ground after them, and so flattered stairs (found by an analyst, 2026-12-16).
const fs=require('fs');const m=JSON.parse(fs.readFileSync(process.argv[2]||'art/blockbench/mobs/leshy.bbmodel','utf8'));
const A=m.animations[0],D=Math.PI/180,LEN=A.length;
const tr={};for(const x of Object.values(A.animators))for(const k of x.keyframes||[]){const n=x.name+'.'+k.channel;(tr[n]=tr[n]||[]).push([+k.time,+Object.values(k.data_points[0])[k.channel==='rotation'?0:1]])}
for(const k in tr)tr[k].sort((a,b)=>a[0]-b[0]);
const smp=(n,t)=>{const a=tr[n];if(!a)return 0;for(let i=1;i<a.length;i++)if(t<=a[i][0]){const p=a[i-1],q=a[i];return p[1]+(q[1]-p[1])*(t-p[0])/(q[0]-p[0])}return a[a.length-1][1]};
const HIP=38/16,T=16/16,S=22/16,HALF=0.95,SOLE=0.5,STEP=1.0,N=240;
// --- how far a knee folds with the other foot lower: the higher foot under the hip, the hip down by d, the ankle h above the sole
console.log('knee bend, degrees (shin lean)');
for(const h of[0,4,10]){const s=S-h/16;console.log(h?('foot bone, ankle '+h+' px up  '):'no foot bone           ',[0.25,0.5,0.75,1].map(d=>{const r=HIP-h/16-d;return d+': '+(180-Math.acos((T*T+s*s-r*r)/(2*T*s))/D).toFixed(0)+' ('+(Math.acos((s*s+r*r-T*T)/(2*s*r))/D).toFixed(0)+')'}).join('   '))}
// --- the clip's feet
const F={left:[],right:[]},P={left:[],right:[]};
for(const s of['left','right']){for(let i=0;i<N;i++){const t=i/N*LEN,a=smp(s+'_leg.rotation',t)*D,b=smp(s+'_shin.rotation',t)*D,py=smp(s+'_leg.position',t)/16;F[s].push({x:T*Math.sin(a)+S*Math.sin(a+b),y:HIP+py-T*Math.cos(a)-S*Math.cos(a+b),hip:HIP+py})}
 for(let i=0;i<N;i++){const f=F[s][i],g=F[s][(i+1)%N];P[s].push(f.x-g.x>0&&f.y<0.26)}} // planted: low, and moving back under the body
let sum=0,c=0;for(let i=0;i<N;i++)if(P.left[i]){sum+=(F.left[i].x-F.left[(i+1)%N].x)*N/LEN;c++}
const V=sum/c,REACH=Math.max(...F.left.map(f=>f.x));console.log('clip: planted',(100*c/N).toFixed(0)+'% of the time, ground speed',V.toFixed(2),'blocks/s\n');
const mod=(a,n)=>((a%n)+n)%n;
const G={
 'flat':x=>0,
 'slabs, two on two off':x=>mod(Math.floor(x),4)<2?0:0.5,
 'broken ground':x=>[0,0,0,1,1,0.5,0,0,0.5,1,1,0,0,0.125,0.5,0][mod(Math.floor(x),16)],
 'gentle rise, half a block each block':x=>Math.floor(x)/2,
 'gentle fall, half a block each block':x=>-Math.floor(x)/2,
 'stair blocks up':x=>Math.floor(x*2)/2,
 'stair blocks down':x=>-Math.floor(x*2)/2,
 'one block up':x=>mod(x,12)<6?0:1};
const solve=(dx,dy)=>{const r0=Math.hypot(dx,dy),r=Math.min(Math.max(r0,S-T+1e-3),T+S-1e-3);return{knee:180-Math.acos((T*T+S*S-r*r)/(2*T*S))/D,short:Math.max(0,r0-r)}};
function run(g,o){const fps=60,dt=1/fps,v=V*(o.sp??1);
 const under=x=>Math.max(g(x-SOLE),g(x-SOLE/2),g(x),g(x+SOLE/2),g(x+SOLE)); // a whole sole rests on the highest thing under it
 const box=x=>{let h=-1e9;for(let k=-HALF;k<=HALF+1e-9;k+=0.05)h=Math.max(h,g(x+k));return h};
 let sy=box(0),vy=0,cy=sy,pcy=cy,tick=0,vis=cy,vv=0,drop=0,dv=0,pb=null;const q={left:{off:0},right:{off:0}};
 let n=0,hang=0,sink=0,hangMax=0,sl=0,rise=0,jerk=0,knee=0,low=0,deep=0,nf=0;
 for(let i=0;i<fps*60;i++){const t=i*dt,tk=t*20;
  while(tick<tk){tick++;const tg=box(v*tick/20);if(tg<sy-1e-9){vy=(vy-0.08)*0.98;sy=Math.max(tg,sy+vy);if(sy<=tg)vy=0}else{sy=tg;vy=0}pcy=cy;cy+=(sy-cy)/3} // server: steps up at once, falls; client: a third of what is left each tick
  const X=v*t,Y=pcy+(cy-pcy)*(tk-(tick-1));let B=Y;if(o.ease){vv+=(100*(Y-vis)-20*vv)*dt;vis+=vv*dt;B=vis}
  const ph=Math.round(t/LEN*N)%N,R={};
  for(const s of['left','right']){const f=F[s][ph],pl=P[s][ph],z=q[s],cx=X+f.x;let tg;
   if(!o.legs)tg=Y+f.y;
   else if(!o.hold)tg=under(cx)+f.y;
   else{if(pl&&!z.pl)z.lx=cx+z.off;if(pl)z.off=Math.max(-0.35,Math.min(0.35,z.lx-cx));else z.off*=Math.exp(-10*dt);if(pl)z.lx=cx+z.off;
    const fx=cx+z.off,want=pl?under(fx):Math.max(under(fx),f.x>0?under(X+REACH):-1e9);if(z.G===undefined){z.G=want;z.gv=0}const w=pl?30:14;z.gv+=(w*w*(want-z.G)-2*w*z.gv)*dt;z.G+=z.gv*dt;tg=z.G+f.y}
   R[s]={f,pl,fx:cx+(o.hold?z.off:0),tg}}
  if(o.lower){let need=0;const top=Math.max(...['left','right'].filter(s=>R[s].pl).map(s=>R[s].tg-R[s].f.y),-1e9);
   for(const s of['left','right']){const r=R[s],dx=r.fx-X,mr=(T+S)*0.985,re=Math.sqrt(Math.max(0.01,mr*mr-dx*dx));need=Math.max(need,(B+r.f.hip-re-r.tg)*(r.pl?1:0.3))}
   need=Math.min(need,o.max+(top>-1e8?B-top:0)); // the crouch is counted from the higher planted foot, not from the hitbox
   dv+=(144*(need-drop)-24*dv)*dt;drop+=dv*dt}
  const b=B-drop;
  for(const s of['left','right']){const r=R[s],z=q[s],e=solve(r.fx-X,b+r.f.hip-r.tg),y=o.legs?r.tg+e.short:b+r.f.y;
   if(t>3){if(r.pl){n++;const er=y-r.f.y-under(r.fx);if(er>0.1)hang++;if(er<-0.1)sink++;hangMax=Math.max(hangMax,er);if(z.pl)sl+=Math.abs(r.fx-z.px)*fps}
    if(o.legs)knee=Math.max(knee,e.knee);if(z.py!==undefined)jerk=Math.max(jerk,Math.abs(y-z.py)*fps)}z.py=y;z.px=r.fx;z.pl=r.pl}
  if(t>3){if(pb!==null)rise=Math.max(rise,(b-pb)*fps);const top=Math.max(...['left','right'].filter(s=>R[s].pl).map(s=>R[s].tg-R[s].f.y),-1e9);if(top>-1e8){low=Math.max(low,top-b);nf++;if(top-b>0.55)deep++}}pb=b}
 return{hang:100*hang/n,sink:100*sink/n,hangMax,slide:sl/n,rise,jerk,knee,low,deep:100*deep/nf}}
const opts=[{n:'no IK'},{n:'legs only',legs:1},{n:'+ lowered',legs:1,lower:1,max:0.5},{n:'+ eased',legs:1,lower:1,ease:1,max:0.5},{n:'+ held (crouch 0.5)',legs:1,lower:1,ease:1,hold:1,max:0.5},{n:'  crouch 0.25',legs:1,lower:1,ease:1,hold:1,max:0.25},{n:'  crouch 0.75',legs:1,lower:1,ease:1,hold:1,max:0.75},{n:'  crouch 1.0',legs:1,lower:1,ease:1,hold:1,max:1},{n:'  crouch 0.5, half speed',legs:1,lower:1,ease:1,hold:1,max:0.5,sp:0.5}];
for(const[name,g]of Object.entries(G)){console.log(name);for(const o of opts){const r=run(g,o);console.log('  '+o.n.padEnd(26),'planted foot hangs',r.hang.toFixed(0).padStart(3)+'% (most '+r.hangMax.toFixed(2)+')','sunk',r.sink.toFixed(0).padStart(3)+'%','| slides',r.slide.toFixed(2),'| body rises',r.rise.toFixed(1),'foot',r.jerk.toFixed(0).padStart(2),'| knee',r.knee.toFixed(0).padStart(3),'| body below the higher foot',r.low.toFixed(2),'more than 0.55 for',r.deep.toFixed(0)+'%')}}
