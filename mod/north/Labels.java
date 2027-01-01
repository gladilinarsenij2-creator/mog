package dev.mog.client.core;
import java.util.*;

public final class Labels {
 static final int[] BG={0xb27ee9,0x469fc6,0xeef4ff,0xd94760,0x269c7a,0xffcb62};
 static final int[][] PAIRS={{0xc692ff,0x74edff},{0xff6399,0xffcc88},{0x42ffcf,0x64abff},{0xfffaff,0xb3cdff},{0xff3762,0xff9aab},{0x8dbaff,0xf2fcff}};
 static void register(){
  Modules.ALL.add(new Module("hit_packs","Ресурс-паки",Module.Cat.VISUALS,false,"Загрузка с Modrinth при выборе. Набор хранится в профиле.")
   .add(Setting.mode("preset","Набор",0,"Свои","Faithful 32x","Better Leaves","Default Dark Mode","Faithful + листья","Все три")));
  Modules.ALL.add(new Module("hit_burst","Всплеск PvP",Module.Cat.VISUALS,true,"Анимация в точке атаки. Настройки сохраняются в профиле.")
   .add(Setting.mode("shape","Эффект",0,"Звёзды","Гроза","Орбита","Кометы","Иней","Шевроны","Розовая дуга","Кресты","Сфера","Сиреневая дуга","Curtain","Белый пояс","Бенгальские искры","Разлом","Разряд","Жидкий лёд","Дымка"))
   .add(Setting.mode("displayTargets","Цели",2,"Players","Mobs","All"))
   .add(Setting.mode("tint","Палитра",0,"Сирень и лёд","Сакура","Лагуна","Лунный свет","Рубин","Полярная ночь"))
   .add(Setting.mode("quality","Нагрузка",0,"Авто","Экономия","Максимум"))
   .add(Setting.num("amount","Частицы",14,4,32,1))
   .add(Setting.num("range","Радиус",1,.4,2,.1))
   .add(Setting.num("life","Время (мс)",620,200,1400,20))
   .add(Setting.bool("glow","Свечение",true))
   .add(Setting.bool("ring","Волна",true)));
 }
 public static float sample(float s){return s>=2 && s<3 ? 3f:s;}
 // ABI для штатной отрисовки подписей в Aura.
 public static boolean hide(Object entity,boolean vanilla){return vanilla;}
 public static void draw(Gx g){}
 record Hit(double x,double y,double z,long start,int seed,Object target){}
 static final Deque<Hit> hits=new ArrayDeque<>();
 public static void burst(Object target){
  Expedition.attack(target);
  if(!Modules.on("hit_burst")||target==null||!Mc.inGame()||!GameApi.visible(target)||!Mc.canSee(target))return;
  int group=Modules.get("hit_burst").s("displayTargets").mode;
  if(group!=2 && Mc.isPlayer(target)!=(group==0))return;
  var p=Mc.entityPos(target);long now=System.nanoTime();
  if(hits.size()>=4)hits.removeFirst();
  hits.addLast(new Hit(p[0],p[1]+Mc.entityHeight(target)*.62,p[2],now,(int)now,target));
 }
 static int tint(int rgb,double alpha){return (int)(Math.clamp(alpha,0,1)*255)<<24|rgb;}
 private static void marker(Gx g,int mode,double x,double y,double r,double t,double fade,int n,boolean low,boolean glow){
  if(mode==5){
   double gap=r*(.66+.34*(1-t)*(1-t));
   for(int i=0;i<4;i++){
    double offset=(i%2==0?-1:1)*gap;
    Sprites.draw(g,14+i,x+(i<2?offset:0),y+(i>=2?offset:0),r*.65,tint(0xff8823,fade));
   }
  }else if(mode==7){
   if(glow)Sprites.draw(g,0,x,y,r*2,tint(0xffffff,Math.max(0,1-6*t)));
   for(int i=0;i<n;i++){
    double a=i*2.4,d=r*(.28+.72*(1-(1-t)*(1-t)))*(.55+(i%4)*.15);
    Sprites.draw(g,18,x+d*Math.cos(a),y+d*Math.sin(a)+r*t*t*.34,4+6*fade,tint(i%4==0?0xffffff:0x62fcff,fade));
   }
  }else if(mode==8){
   Sprites.draw(g,20,x,y+r*.85,r*(.8+t),tint(0xa8faff,fade*.85));
  }else if(mode==10){
   int steps=low?36:90;
   for(int i=0;i<steps;i++){
    double a=i*2*Math.PI/steps;
    double u=x+r*.9*Math.cos(a),v=y+r*(1.65*Math.sin(a)+.26*Math.cos(3*a+t*6));
    int color=Plates.mix(0xff65c8,0xffeb7a,.5+.5*Math.cos(a+t*3));
    if(glow)Sprites.draw(g,0,u,v,r*.55,tint(color,fade*.65));
    Sprites.draw(g,13,u,v,r*(low?.44:.24),tint(color,fade));
   }
  }else{
   int c=mode==6?0xff95cf:mode==9?0xc591ff:0xf8fbff;
   double cy=y+r*.24*Math.sin(6.28*t);
   if(glow&&mode==11)Sprites.draw(g,0,x,cy,2*r,tint(c,fade*.78));
   Sprites.draw(g,mode==11?21:19,x,cy,2.15*r,tint(c,fade));
  }
 }
 static void effects(Gx g){
  SwordFrames.draw(g);
  Loadout.hud(g);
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
  int[] pair=SwordFrames.particles!=null?SwordFrames.particles:PAIRS[m.s("tint").mode];
  int budget=low?14:quality==2?72:36;
  int count=Math.min(hits.size(),low?1:quality==2?4:2);
  int n=Math.min((int)m.s("amount").num,budget/count);
  double radius=m.s("range").num;
  g.push(1/HudLayout.K);
  try{
   var iter=hits.descendingIterator();
   for(int index=0;index<count&&iter.hasNext();index++){
    Hit h=iter.next();
    if(index>0&&(mode==3||mode>=5))break;
    if(!GameApi.visible(h.target)||!Mc.canSee(h.target))continue;
    double t=Math.clamp((now-h.start)/life,0,1);
    var q=Mc.project(h.x,h.y,h.z);
    if(q==null)continue;
    double[] eye=Mc.eye();
    double dx=h.x-eye[0],dy=h.y-eye[1],dz=h.z-eye[2];
    double r=Math.clamp(210/(1+Math.sqrt(dx*dx+dy*dy+dz*dz)),14,85)*radius;
    double x=q[0],y=q[1],fade=(1-t*t)*(index==0?1:.48),spread=1-Math.pow(1-t,3);
    if(mode>=12){NorthFX.mark(g,mode,x,y,r,t,fade,n,low,glow,h.seed);continue;}
    if(mode>=5){
     marker(g,mode,x,y,r,t,fade,n,low,glow);
     continue;
    }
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
