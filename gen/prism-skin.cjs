// Карта UV для профиля «Призма», без внешних изображений. Node.js 22+.
const zlib=require('node:zlib'),fs=require('node:fs'),path=require('node:path');
const palette={
 s:'f0b194',t:'d28672',u:'ffcfac',w:'f2f4ff',h:'c6c6e8',j:'a5a1cb',k:'746f9e',
 d:'2e2b4d',n:'1f2039',b:'151627',g:'3e4160',G:'555c80',p:'7d60e7',v:'ac90ff',
 l:'e3d8ff',m:'6450aa',i:'413575',a:'8dfbe4',c:'3ecac5',C:'299898',x:'101124'
};
const rows=Buffer.alloc(64*257);
function pixel(x,y,z){if(z==='.')return;
 if(!palette[z]||x<0||x>=64||y<0||y>=64)throw Error([x,y,z]);
 Buffer.from(palette[z]+'ff','hex').copy(rows,257*y+4*x+1);
}
function rect(x,y,w,h,z){for(let i=0;i<w;i++)for(let j=0;j<h;j++)pixel(x+i,y+j,z)}
function grid(x,y,...r){r.forEach((v,j)=>[...v].forEach((z,i)=>pixel(x+i,y+j,z)))}
// Волосы и лицо. Левое ухо с бирюзовой подвеской.
rect(0,0,32,16,'h');
grid(8,8,'hwwwjhhh','wwwhhhjh','hhkjhjjh','jsststsh','twbssbws','swcsscwu','tssuuust','ttsssstt');
for(let x of [0,16,24])grid(x,8,'hwhhwwhh','whhwhhhw','hhwhjhhw','jhwwwhhh','khhwhjhj','nkjjhjhk','ddnkkknd','bndndnbd');
rect(32,0,32,2,'j');rect(32,2,32,2,'b');rect(32,4,32,1,'g');
grid(40,8,'whhwhwwh','hwhwhhww','wh.hh.hh','h..h..h.','........','........','........','........');
for(let x of [32,48])grid(x,8,'hhnnghhh','jhnnghhj','hnggGdhh','bgpppvdb','ngvllpdn','ngpapmdb','.nmgmd..','..nn....');
grid(56,8,'jhhwhhhw','hhwwhwhh','whhhwhjh','hjj.hj.h','........','........','........','........');
// Куртка, световые вставки и эмблема.
rect(16,16,24,16,'n');rect(16,16,24,4,'i');
grid(20,20,'pmmmmppp','mpiwvpmd','ndmmmpgn','ngvdmgdn','ndgmmvgn','dgnmmngd','dgnmmngd','dgnggngd','ggnbbngg','dggbbggd','bdbggbdb','nndddndn');
rect(16,32,24,4,'m');
grid(20,36,'vpllllpv','pmvppvmp','niimppid','.c....a.','.c..w.w.','.a..www.','.w..w.w.','........','..g..g..','.b....b.','iiiiiiii','pmppppmp');
grid(32,36,'vppppppv','pmmiimmp','mpmppmpp','.imppmi.','...ii...','..l..l..','..v..v..','.avvvv..','.v..v...','.p..p...','iiiiiiii','mppmmppm');
for(const [x,y,a,b] of [[40,16,40,32],[32,48,48,48]]){
 rect(x,y,16,16,'g');rect(x,y+8,16,8,'n');rect(x,y+11,16,1,'p');rect(x,y+14,16,2,'b');
 rect(a+4,b,8,4,'i');rect(a,b+4,16,1,'p');rect(a,b+5,16,1,'m');
 rect(a,b+9,16,1,'d');rect(a,b+12,16,2,'i');rect(a,b+13,16,1,'p');
 rect(a,b+14,16,1,'d');rect(a,b+15,16,1,'b');
 grid(x+4,y+6,'dgGg','nngg','dggn','gdnd','nnnd','pppm','ndgn','bnnd','bbxx','xxbb');
 grid(a+4,b+4,'llvv','vpmp','mpid','ii..','..n.','...d','.b..','..gn','pmap','vvav','gndb','bbnn');
 grid(a,b+6,'.lv.','.va.','.c..','....','..nd','.gg.');
}
for(const [x,y,a,b] of [[0,16,0,32],[16,48,0,48]]){
 rect(x,y,16,16,'b');rect(x,y+6,16,2,'n');rect(x,y+14,16,2,'d');
 grid(x+4,y+4,'nnbn','ndnb','gnnb','nnbn','nnbg','ddng','nnnd','ngnb','nnbd','ggng','vvpm','bxxb');
 rect(a,b+12,16,1,'d');rect(a,b+14,16,1,'m');rect(a,b+15,16,1,'n');
 grid(a+4,b+11,'.g..','mvpp','hggh','lpvp','ddnd');
}
const u=n=>{let b=Buffer.alloc(4);b.writeUInt32BE(n);return b};
const chunk=(name,data)=>{const arr=Buffer.concat([Buffer.from(name),data]);return Buffer.concat([u(data.length),arr,u(zlib.crc32(arr))])};
const bytes=Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),chunk('IHDR',Buffer.concat([u(64),u(64),Buffer.from([8,6,0,0,0])])),chunk('IDAT',zlib.deflateSync(rows)),chunk('IEND',Buffer.alloc(0))]);
fs.writeFileSync(path.join(__dirname,'../launcher/src/ui/hit-prism.png'),bytes);
