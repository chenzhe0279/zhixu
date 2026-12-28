// Original vector illustrations. Regenerate the local art collection with node artwork.mjs.
import { readFileSync, writeFileSync } from 'node:fs'

const out=(name,s)=>writeFileSync(new URL('./public/covers/'+name+'.svg',import.meta.url),s)
const campus=readFileSync(new URL('./public/campus.svg',import.meta.url),'utf8').split('fill="none">')[1]
out('campus','<svg xmlns="http://www.w3.org/2000/svg" viewBox="247 -54 596 290" fill="none"><defs><linearGradient id="sky" x2="0" y2="1"><stop stop-color="#89c2fa"/><stop offset="1" stop-color="#f3fbff"/></linearGradient></defs><path fill="url(#sky)" d="M0-54h860v290H0z"/><use href="#cloud" transform="translate(403 28) scale(.5)" opacity=".64"/><use href="#cloud" transform="translate(671 6) scale(.56)" opacity=".72"/>'+campus)

let seed=510013
const random=()=>((seed=seed*16807%2147483647)/2147483647)
const repeat=(n,fn)=>Array.from({length:n},(_,i)=>fn(i)).join('')
const r=(n)=>Math.round(n)
const path=(color,d,opacity=1)=>'<path d="'+d+'" fill="'+color+'" opacity="'+opacity+'"/>'
const defs='<defs><g id="fir"><path d="M0 0l-2-22-14 3 5-8-11 1 12-15-7 1 10-13-7 1 8-15-5 2 8-16-4 2 7-25 7 24-4-2 8 19-5-2 10 15-8-2 10 15-7-2 12 13-9 1 4 5-16-3v22z"/></g><g id="bird"><path d="M0 0q8-3 14 4 4-9 14-10-10 4-14 14Q9 2 0 0Z"/></g></defs>'
function sky(a,b,c){
  return '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 960 460">'+defs+
    '<linearGradient id="s" x2="0" y2="1"><stop stop-color="'+a+'"/><stop offset=".52" stop-color="'+b+'"/><stop offset="1" stop-color="'+c+'"/></linearGradient><path d="M0 0h960v460H0z" fill="url(#s)"/>'
}
const finish='</svg>'
const circle=(x,y,r,fill,o=1)=>'<circle cx="'+x+'" cy="'+y+'" r="'+r+'" fill="'+fill+'" opacity="'+o+'"/>'
const sun=(x,y,size,c)=>circle(x,y,size*1.46,c,.1)+circle(x,y,size*1.2,c,.18)+circle(x,y,size,c)
const birds=(x,y,c)=>'<g fill="'+c+'">'+[[x,y,1],[x-39,y+16,.65],[x+46,y-23,.72],[x+62,y+4,.48]].map(([u,v,k])=>'<use href="#bird" transform="translate('+u+' '+v+') scale('+k+')"/>').join('')+'</g>'
const clouds=(c,n)=>repeat(n,()=>'<ellipse cx="'+r(random()*980)+'" cy="'+r(random()*154+50)+'" rx="'+r(random()*82+15)+'" ry="'+r(random()*3+1)+'" fill="'+c+'" opacity=".42"/>')
const pine=(x,y,h,c)=>'<use href="#fir" transform="translate('+r(x)+' '+r(y)+') scale('+(h/100).toFixed(2)+')" fill="'+c+'"/>'
function hill(c,points,trees=0,variation=5){
  const coords=[],forest=[]
  for(let idx=1;idx<points.length;idx++){
    let [a,y]=points[idx-1], [b,z]=points[idx]
    for(let i=a;i<b;i+=9){
      const v=r(y+(z-y)*((i-a)/(b-a))+(random()-.5)*variation)
      coords.push(i+' '+v)
      if(trees)forest.push(pine(i,v+6,9+trees*(.3+random()),c))
    }
  }
  return path(c,'M'+coords.join('L')+'V500H-20Z')+forest.join('')
}
function glints(x,y,count,c){
  return repeat(count,i=>{
    const p=random(),rx=r(x+(random()-.5)*(65+p*185))
    return path(c,'M'+rx+' '+r(y+p*106)+'h'+r(7+random()*51)+'l-8 2h-28Z',.62)
  })
}
function house(x,y,scale=1){
  return '<g transform="translate('+x+' '+y+') scale('+scale+')">'+
   '<path d="M-46 4v-55l45-34 39 40V5" fill="#f4be78"/><path d="M38 4v-50h66V4" fill="#944735"/>'+
   '<path fill="#773e37" d="M78-81h11v35H78z"/><path fill="#452f34" d="M-60-42l55-49h76l44 49H34L-6-79l-43 37z"/><path fill="#cc5e36" d="M-6-89h76l41 43H36z"/>'+
   '<path fill="#623a31" d="M-22 0v-35h25V0M-14-48v-13H1v13M11-15v-17h14v17M52-15v-18h15v18M78-15v-18h15v18"/>'+
   '<path fill="#ffda7a" d="M-18-18v-13h17v13M-11-51v-8h9v8M14-18v-11h8v11M55-18v-12h9v12M81-18v-12h9v12"/>'+
   '<path d="M83-90c-23-8 8-24-26-33s-15-27-27-31" stroke="#fff9d9" opacity=".6" stroke-width="5" fill="none" stroke-linecap="round"/></g>'
}
function valley(night){
  const p=night?['#142951','#6984c7','#f7bb94','#56548a','#464476','#243e66','#1c3252','#12283c','#101c34']:
    ['#f5ac7f','#ffdeac','#ffefc8','#d7977d','#aa7975','#6f696e','#385f62','#205354','#103b40']
  return sky(...p)+(night?repeat(108,()=>circle(r(random()*960),r(random()*173),random()>.9?1.7:.82,'#fff8e1',.82)):'')+
    sun(night?600:328,141,54,night?'#fffae5':'#fff6cc')+
    clouds(night?'#edb4b6':'#ffeece',night?5:17)+
    hill(p[3],[[-10,187],[130,113],[177,153],[215,138],[300,207],[401,150],[452,172],[542,115],[631,203],[756,118],[807,157],[973,72]],0,7)+
    hill(p[4],[[-10,142],[122,201],[197,182],[299,228],[378,204],[433,224],[580,157],[668,196],[729,161],[972,246]],0,7)+
    hill(p[5],[[-12,197],[64,178],[187,221],[310,253],[461,219],[520,246],[720,199],[977,104]],0,5)+
    hill(p[6],[[-20,190],[169,244],[242,254],[346,280],[437,258],[590,243],[682,220],[830,250],[977,211]],15)+
    '<linearGradient id="lake" x2="0" y2="1"><stop stop-color="'+(night?'#98a3d6':'#ffd296')+'"/><stop offset="1" stop-color="'+(night?'#273965':'#659899')+'"/></linearGradient>'+
    path('url(#lake)','M0 273H960V460H0Z')+glints(night?600:314,274,29,night?'#f1e9ff':'#fff2bb')+
    birds(482,91,night?'#253054':'#754b40')+
    hill(p[7],[[-12,191],[45,238],[157,287],[253,312],[310,351], [984,670]],31)+
    hill(p[7],[[200,500],[426,337],[585,312],[736,297],[841,286],[986,202]],14)+
    pine(756,300,137,p[7])+pine(800,310,189,p[7])+pine(570,323,88,p[7])+house(652,309,.83)+
    hill(p[8],[[224,502],[428,423],[542,399],[657,352],[795,306],[979,250]],24)+
    hill(p[8],[[-12,288],[81,355],[234,417],[352,448],[479,495]],22)+
    [[0,380,213],[60,382,141],[99,405,179],[168,438,118],[238,467,84],[696,428,115],[797,396,186],[848,408,268],[935,372,301],[885,394,196]].map(a=>pine(...a,p[8])).join('')+finish
}
out('ridge',valley(false))
out('night',valley(true))
const light='<g transform="translate(704 286)"><path fill="#fff6df" d="M-37 0h74L21-142h-42Z"/><path d="M0-142h21L37 0H0Z" fill="#bed8da"/><path d="M-30-122h61v8h-61zM-31-60h62l4 29h-70Z" fill="#e26d4e"/><path d="M-8 0v-23H8V0M-4-84v-11h8v11M-31-138v-9h62v9M-20-147v-32h40v32M-28-178l28-19 28 19Z" fill="#204866"/><path d="M-14-151v-21h11v21M3-151v-21h11v21" fill="#ffe697"/></g>'
out('coast',sky('#6caedb','#ccebe8','#f9e6c4')+sun(311,157,67,'#fff4cd')+clouds('#fff7e3',18)+birds(415,99,'#385477')+
 hill('#86bcc7',[[-12,188],[87,218],[136,205],[250,247],[503,293],[846,240],[976,188]])+
 path('#34859d','M0 250h960v210H0Z')+glints(310,250,42,'#fff4bf')+
 repeat(19,i=>path('#c2ece4','M'+r(random()*944)+' '+r(279+random()*170)+'h'+r(25+random()*110)+'l-22 3h-21Z',.53))+
 light+path('#284b5b','M302 460 421 381 554 364 593 292 695 265 839 280 979 209V460Z')+
 path('#6c9c70','M412 382 546 355 576 289 648 268 786 261 972 194V267L782 295 641 289 599 301 557 366Z')+
 path('#184150','M522 460 723 345 808 351 953 271H970V460Z')+
 '<path fill="#fff6d9" d="M210 328h26v-61ZM240 328h35l-35-45Z"/><path d="M202 331h78l-12 9h-55Z" fill="#ad4234"/>'+finish)
out('forest',sky('#7abcac','#f1efb9','#749e8e')+sun(474,172,69,'#fff7cb')+
 hill('#9dbca2',[[-10,167],[231,186],[328,169],[512,245],[715,129],[975,211]],46)+
 hill('#73a28b',[[-10,194],[124,202],[345,289],[461,277],[679,217],[982,199]],65)+
 hill('#367d6e',[[-14,272],[157,263],[311,306],[451,345],[571,319],[742,275],[980,218]],54)+
 path('#7aab79','M0 296Q472 406 960 287V460H0Z')+
 path('#ecd792','M540 330C769 361 285 382 619 460H402C224 375 727 362 540 330')+
 repeat(42,i=>{const left=i<21,x=left?random()*362:684+random()*300;return pine(x,355+random()*132,80+random()*253,'#215b52')})+
 [[39,461,435],[120,476,285],[260,480,253],[727,482,249],[872,484,437],[973,462,456]].map(a=>pine(...a,'#133d40')).join('')+birds(360,101,'#3c7062')+finish)
out('city',sky('#aca0d0','#fec49d','#ffebbb')+sun(608,135,67,'#fff2c0')+clouds('#fff2de',13)+
 repeat(3,j=>'<g fill="'+['#a1829b','#715d87','#403c67'][j]+'">'+repeat(23,i=>{
   const x=i*44-r(random()*27),y=r(136+random()*110+j*57),w=r(45+random()*42)
   return '<path d="M'+x+' '+y+'h'+w+'V460H'+x+'Z"/>'+repeat(5,k=>repeat(3,l=>random()>.41?'<path fill="#ffcd8d" d="M'+(x+8+l*10)+' '+(y+k*15+12)+'h5v8h-5Z"/>':''))
 })+'</g>')+
 '<path d="M0 391h960v69H0Z" fill="#343459"/>'+glints(608,385,22,'#edb595')+
 '<path fill="#453d67" d="M287 330l23-216h-9l26-25 4-67 4 67 26 25h-9l21 216Z"/><path fill="#ffdfac" d="M308 121h47v7h-47ZM303 154h55v10h-55Z"/>'+birds(446,85,'#604969')+finish)
