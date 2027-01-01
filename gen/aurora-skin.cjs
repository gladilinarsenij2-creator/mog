// Карта UV для оригинального зимнего костюма Hit. Node + pngjs.
const fs=require('node:fs'),path=require('node:path');
const {PNG}=require('pngjs'),png=new PNG({width:64,height:64});png.data.fill(0);
const colors={p:'684bd0',P:'8463fb',l:'a895fa',d:'302b5c',n:'23233d',b:'181927',s:'f5bb93',u:'ce835e',t:'9b5250',h:'302335',H:'493044',a:'593e50',c:'42ecf7',e:'4083ad',g:'ffc669',G:'b97d40',W:'f6f7ff',w:'c7d8f6',m:'96abdc',r:'c5474c',R:'f0795a',x:'151621',k:'464a6d'};
function pixel(x,y,c){if(!colors[c])return;const idx=4*(y*64+x),a=Buffer.from(colors[c]+'ff','hex');a.copy(png.data,idx);}
function rect(x,y,w,h,c){for(let i=0;i<w;i++)for(let j=0;j<h;j++)pixel(x+i,y+j,c)}
function grid(x,y,rows){rows.forEach((r,b)=>[...r].forEach((c,a)=>pixel(x+a,y+b,c)))}
rect(0,0,32,16,'h');
grid(8,8,['HHHHHHHh','aHHaaHHh','HHssHssH','hssssssh','sWbssbWs','uWess eWu'.replace(' ',''),'ussssssu','uussuss u'.replace(' ','')]);
rect(32,0,32,8,'P');rect(32,8,32,2,'p');
for(let i=0;i<32;i++)pixel(i+32,8,i%2?'P':'l');
rect(32,10,8,6,'d');rect(48,10,16,6,'d');
grid(40,8,['PlPlPlPl','pppplppp','wwWWWWww','wHH..H.w','H......H','........','m......m','wWWwwWWw']);
for(const x of [32,48])grid(x,10,['mwwwwwwm','mpdpdppm','lppdddpm','lpppppdm','wpdpppdm','wmmwwwww']);
rect(56,10,8,6,'p');rect(56,10,8,1,'w');
rect(16,16,24,16,'d');rect(20,16,16,4,'w');
grid(20,20,['wwmmmwww','PPPppppP','ppppppdp','pdPggPdp','dPpgdpPd','dPpbppPd','pPpbdpPp','pkpbppkp','dkdbddkd','nnnggnnn','dddbpddd','mmwmmwww']);
grid(20,36,['wwwwwwww','RRRrrRrr','rrrrttrr','...rtr..','...tRr..','...rrr..','....tRr.','.d..rrr.','..g.....','........','........','mwwwwmww']);
grid(32,36,['wwwwwwww','rrrrrrrr','..p..p..','..l..l..','..l..l..','..llll..','..l..l..','..l..l..','..p..p..','........','........','wwwwwwww']);
for(const [x,y,a,b] of [[40,16,40,32],[32,48,48,48]]){
 rect(x,y,16,16,'p');rect(x,y+4,16,2,'l');rect(x,y+9,16,1,'d');rect(x,y+13,16,3,'b');
 rect(a+4,b,8,4,'w');rect(a,b+4,16,1,'W');rect(a,b+5,16,1,'w');rect(a,b+6,16,1,'m');
 rect(a,b+12,16,1,'d');rect(a,b+13,16,1,'g');
 grid(x+4,y+7,['PppP','Ppdp','pdpp','PppP','pPpp']);grid(x+4,y+14,['kknd','nnnb']);
}
for(const [x,y,a,b] of [[0,16,0,32],[16,48,0,48]]){
 rect(x,y,16,16,'n');rect(x,y+8,16,1,'k');rect(x,y+12,16,4,'b');
 rect(a,b+11,16,1,'d');rect(a,b+12,16,1,'m');rect(a,b+15,16,1,'d');
 grid(x+4,y+4,['kkkn','kndn','nndn','knnn','ddkd','nnkn','nnnk','kkkk','mmww','ggbb','kknn','bbbx']);
}
fs.writeFileSync(path.join(__dirname,'../launcher/src/ui/hit-winter.png'),PNG.sync.write(png));
