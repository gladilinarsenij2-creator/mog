package dev.mog.client.core;
import java.util.*;

public final class Labels {
 static final int[] BG={0xb27ee9,0x469fc6,0xeef4ff,0xd94760,0x269c7a,0xffcb62};
 static final int[][] PAIRS={{0xc692ff,0x74edff},{0xff6399,0xffcc88},{0x42ffcf,0x64abff},{0xfffaff,0xb3cdff},{0xff3762,0xff9aab},{0x8dbaff,0xf2fcff}};
 static Object focus;
 static long seen;
 static void register(){
  var m=Modules.get("target_plate");
  m.s("dist").max=m.s("dist").num=20;
  m.add(Setting.bool("perspective","Уменьшать вдали",true))
   .add(Setting.num("far","Размер вдали (%)",42,30,90,2))
   .add(Setting.bool("rank","Ранг сервера",true))
   .add(Setting.mode("ink","Текст",0,"Авто","Белый","Графит","Лимон"));
  Modules.ALL.add(new Module("hit_packs","Ресурс-паки",Module.Cat.VISUALS,false,"Загрузка с Modrinth при выборе. Набор хранится в профиле.")
   .add(Setting.mode("preset","Набор",0,"Свои","Faithful 32x","Better Leaves","Default Dark Mode","Faithful + листья","Все три")));
  Modules.ALL.add(new Module("hit_burst","Всплеск PvP",Module.Cat.VISUALS,true,"Анимация в точке атаки. Настройки сохраняются в профиле.")
   .add(Setting.mode("shape","Эффект",0,"Звёзды","Гроза","Орбита","Кометы","Иней"))
   .add(Setting.mode("tint","Палитра",0,"Сирень и лёд","Сакура","Лагуна","Лунный свет","Рубин","Полярная ночь"))
   .add(Setting.mode("quality","Нагрузка",0,"Авто","Экономия","Максимум"))
   .add(Setting.num("amount","Частицы",14,4,32,1))
   .add(Setting.num("range","Радиус",1,.4,2,.1))
   .add(Setting.num("life","Время (мс)",620,200,1400,20))
   .add(Setting.bool("glow","Свечение",true))
   .add(Setting.bool("ring","Волна",true)));
 }
 public static float sample(float s){return s>=2 && s<3 ? 3f:s;}
 static boolean aimed(Object o){
  if(Mc.lookedAt()!=null)return Mc.lookedAt()==o;
  var p=Mc.entityPos(o);var eye=Mc.eye();var d=Mc.look();
  double w=Mc.entityWidth(o)/2,lo=0,hi=20;
  for(int i=0;i<3;i++){
   double a=p[i]-eye[i]-(i==1?0:w),b=a+(i==1?Mc.entityHeight(o):2*w);
   if(Math.abs(d[i])<1e-7){if(a>0||b<0)return false;continue;}
   lo=Math.max(lo,Math.min(a/d[i],b/d[i]));
   hi=Math.min(hi,Math.max(a/d[i],b/d[i]));
   if(lo>hi)return false;
  }
  return true;
 }
 public static boolean hide(Object o,boolean vanilla){
  if(!Modules.on("target_plate")||Mc.isMe(o)||!Mc.isPlayer(o)||!Mc.inGame())return false;
  var m=Modules.get("target_plate");
  if(!vanilla||Mc.distTo(o)>Math.min(20,m.s("dist").num)||!GameApi.visible(o)){
   if(focus==o)focus=null;
   return true;
  }
  long now=System.nanoTime();
  if(aimed(o)&&Mc.canSee(o)&&(focus==null||focus==o||!aimed(focus)||Mc.distTo(o)<Mc.distTo(focus))){
   focus=o;seen=now;return true;
  }
  return focus==o&&now-seen<30000000L+m.s("hold").num*1e9&&Mc.canSee(o);
 }
 public static void draw(Gx g){
  var m=Modules.get("target_plate");
  Object mob=Mc.lookedAt();
  if(mob!=null&&!Mc.isPlayer(mob)&&m.s("mobs").bool){focus=mob;seen=System.nanoTime();}
  Object o=focus;
  if(o==null)return;
  if(!Mc.isPlayer(o)&&!m.s("mobs").bool||!Mc.alive(o)||Mc.distTo(o)>Math.min(20,m.s("dist").num)||System.nanoTime()-seen>30000000L+m.s("hold").num*1e9||!GameApi.visible(o)||!Mc.canSee(o)){
   focus=null;return;
  }
  var p=Mc.lerpPos(o);var q=Mc.project(p[0],p[1]+Mc.entityHeight(o)+.26,p[2]);
  if(q==null)return;
  int cx=(int)Math.round(q[0]),cy=(int)Math.round(q[1]);
  int prev=RoundRect.radius;
  double[] eye=Mc.eye();
  double dist=Math.sqrt(Math.pow(p[0]-eye[0],2)+Math.pow(p[1]+Mc.entityHeight(o)*.85-eye[1],2)+Math.pow(p[2]-eye[2],2));
  double t=Math.clamp((dist-3)/17,0,1);
  double factor=m.s("perspective").bool?1-(1-m.s("far").num*.01)*t*(2-t):1;
  float scale=(float)(m.s("size").num*1.14*factor);
  g.push(1/HudLayout.K);
  cy=Math.max(cy,(int)Math.ceil(25*scale));
  g.pushAt(cx,cy,scale);
  try{
   String name=m.s("nick").bool?Streamer.filter(Mc.entityName(o)):"";
   String tag=m.s("rank").bool?cachedRank(o):"";
   String hp=m.s("hp").bool?""+Math.round(Mc.entityHp(o)):"";
   int ping=m.s("ping").bool&&Mc.isPlayer(o)?Mc.ping(o):-1;
   Object item=m.s("item").bool?Mc.entityHand(o):null;
   boolean held=item!=null&&!Mc.empty(item);
   int badge=tag.isEmpty()?0:g.widthB(tag)+10;
   int w=34+(held?19:0)+(badge==0?0:badge+6)+(name.isEmpty()?0:g.widthB(name)+6)+(hp.isEmpty()?0:13+g.widthB(hp)+6)+(ping<0?0:16+g.widthB(""+ping));
   int x=cx-w/2,y=cy-23,idx=m.s("border").mode;
   int bg=((int)Math.round(m.s("alpha").num*2.55)<<24)|BG[idx];
   int fg=switch(m.s("ink").mode){case 2->0xff1a1930;case 3->0xfffff590;case 1->-1;default->idx==2||idx==5?0xff201c32:-1;};
   RoundRect.radius=6;
   g.round(x-1,y,w+2,24,0x4209101e);g.round(x-1,y-1,w+2,24,0x60ffffff);g.round(x,y,w,22,bg);
   RoundRect.radius=3;
   g.round(x+2,y+2,18,18,0x8c121321);
   if(Mc.isPlayer(o))g.face(o,x+3,y+3,16);else g.textB("M",x+7,y+7,-1);
   x+=23;g.round(x,y+8,6,6,0xffff3257);x+=9;
   if(held){g.item(item,x,y+3);x+=19;}
   if(badge>0){g.round(x,y+4,badge,14,0xdfffffff);g.round(x+1,y+5,badge-2,12,0xff777286);g.textB(tag,x+5,y+7,-1);x+=badge+6;}
   if(!name.isEmpty()){g.textB(name,x,y+7,fg);x+=g.widthB(name)+6;}
   if(!hp.isEmpty()){if(!Sprites.draw(g,4,x+4.5,y+11,12,fg))TargetCard.heart(g,x,y+7,fg);g.textB(hp,x+12,y+7,fg);x+=19+g.widthB(hp);}
   if(ping>=0){for(int i=0;i<4;i++)g.fill(x+3*i,y+13-i*2,x+3*i+2,y+16,fg);g.textB(""+ping,x+14,y+7,fg);}
  }finally{RoundRect.radius=prev;g.pop();g.pop();}
 }
 static Object ranked;
 static long rankAt;
 static String lastRank;
 static String cachedRank(Object o){
  long now=System.nanoTime();
  if(o!=ranked||now-rankAt>350000000L){lastRank=GameApi.rank(o);ranked=o;rankAt=now;}
  return lastRank;
 }
 record Hit(double x,double y,double z,long start,int seed,Object target){}
 static final Deque<Hit> hits=new ArrayDeque<>();
 public static void burst(Object target){
  if(!Modules.on("hit_burst")||target==null||!Mc.inGame())return;
  var p=Mc.entityPos(target);long now=System.nanoTime();
  if(hits.size()>=4)hits.removeFirst();
  hits.addLast(new Hit(p[0],p[1]+Mc.entityHeight(target)*.62,p[2],now,(int)now,target));
 }
 static int tint(int rgb,double alpha){return (int)(Math.clamp(alpha,0,1)*255)<<24|rgb;}
 static void effects(Gx g){
  if(!Modules.on("hit_burst")){if(!hits.isEmpty())hits.clear();return;}
  Sprites.warm(g);
  if(hits.isEmpty())return;
  var m=Modules.get("hit_burst");long now=System.nanoTime();
  double life=m.s("life").num*1e6;
  while(!hits.isEmpty()&&now-hits.peekFirst().start>=life)hits.removeFirst();
  if(hits.isEmpty())return;
  int quality=m.s("quality").mode,mode=m.s("shape").mode;
  int fps=GameApi.fps();
  boolean low=quality==1||quality==0&&fps>0&&fps<55;
  boolean glow=m.s("glow").bool,ring=m.s("ring").bool;
  int[] pair=PAIRS[m.s("tint").mode];
  int budget=low?14:quality==2?72:36;
  int count=Math.min(hits.size(),low?1:quality==2?4:2);
  int n=Math.min((int)m.s("amount").num,budget/count);
  double radius=m.s("range").num;
  g.push(1/HudLayout.K);
  try{
   var iter=hits.descendingIterator();
   for(int index=0;index<count&&iter.hasNext();index++){
    Hit h=iter.next();
    if(index>0&&mode==3)break;
    if(!Mc.canSee(h.target))continue;
    double t=Math.clamp((now-h.start)/life,0,1);
    double[] p=mode==3?Mc.lerpPos(h.target):null;
    var q=p==null?Mc.project(h.x,h.y,h.z):Mc.project(p[0],p[1]+Mc.entityHeight(h.target)*.58,p[2]);
    if(q==null)continue;
    double r=Math.clamp(210/(1+Mc.distTo(h.target)),14,85)*radius;
    double x=q[0],y=q[1],fade=(1-t*t)*(index==0?1:.48),spread=1-Math.pow(1-t,3);
    if(index==0&&ring&&t<.68){
     Sprites.draw(g,mode==2?5:2,x,y,2.2*r*spread,tint(pair[0],.52*(1-t/.68)));
    }
    if(mode==1&&t<.55){
     int sprite=6+((h.seed+(int)(t*8))&3);
     Sprites.draw(g,sprite,x,y-1.6*r,3.2*r,tint(pair[0],fade*(1-t/.55)));
     if(glow)Sprites.draw(g,0,x,y,2*r,tint(pair[1],.6*(1-t/.55)));
    }
    if(mode==3){
     int arms=Math.min(4,Math.max(2,n/5)),steps=Math.max(2,n/arms);
     double phase=now*1e-9*5.4%(2*Math.PI);
     for(int arm=0;arm<arms;arm++){
      for(int k=steps-1;k>=0;k--){
       double f=1.-(double)k/steps,a=phase+arm*Math.PI*2/arms-(1-f)*1.12;
       double u=x+r*Math.cos(a)*.89,v=y+r*Math.sin(a)*.84;
       double size=r*(.19+.45*f);
       int color=pair[arm%2];
       if(glow&&!low)Sprites.draw(g,0,u,v,size*1.7,tint(color,fade*f*.55));
       Sprites.draw(g,13,u,v,size,tint(color,fade*(.2+.8*f)));
       if(k==0)Sprites.draw(g,1,u,v,size*.7,tint(0xffffff,fade));
      }
     }
     continue;
    }
    for(int i=0;i<n;i++){
     double a=i*2*Math.PI/n+(h.seed&31)+t*(mode==2?4:.3);
     double rad=r*spread*(.7+.55*((i*17)%11)/10.);
     double u=x+Math.cos(a)*rad,v=y+Math.sin(a)*rad*(mode==2?.44:1)+r*(mode==2?-t:.65*t*t-.45*t);
     int color=pair[i%2];
     double s=1+fade*(2+i%4);
     if(glow&&(!low||i%2==0))Sprites.draw(g,0,u,v,6*s,tint(color,fade*.7));
     int style=mode==4?Math.abs(Math.sin(a))<.38?12:Math.sin(2*a)>0?10:11:1;
     Sprites.draw(g,style,u,v,(mode==4?5:2.7)*s,tint(color,fade));
     if(!low)Sprites.draw(g,style,u,v,(mode==4?3:1.55)*s,tint(0xffffff,fade));
    }
   }
  }finally{g.pop();}
 }
}

