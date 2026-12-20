// a one-block step as a client sees it (aiStep: move 1/lerpSteps of what is left; a packet resets lerpSteps to 3), then eased
for(const ui of[1,3]){let y=0,py=0,steps=0;const ys=[0];
 for(let k=1;k<=16;k++){if((k-1)%ui===0&&k<=1+ui*8){steps=3} if(steps>0){y+=(1-y)/steps;steps--} ys.push(y)}
 console.log('update every',ui,'tick(s): height after each tick',ys.slice(1,9).map(v=>v.toFixed(2)).join(' '));
 for(const w of[8,10,14]){let v=0,s=0,lag=0,top=0,done=0;const dt=1/120;for(let i=0;i<120*1.2;i++){const t=i*dt*20,k=Math.min(Math.floor(t),15);const Y=ys[k]+(ys[k+1]-ys[k])*(t-k);v+=(w*w*(Y-s)-2*w*v)*dt;s+=v*dt;lag=Math.max(lag,Y-s);top=Math.max(top,v);if(s<0.95)done=i*dt}
  console.log('  ease',w,'largest lag behind the hitbox',lag.toFixed(2),'blocks; top speed',top.toFixed(1),'b/s (raw',(Math.max(...ys.slice(1).map((a,i)=>a-ys[i]))*20).toFixed(1)+'); 95% up after',done.toFixed(2),'s')}}
