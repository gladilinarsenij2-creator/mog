package dev.mog.client.core;
final class Sprites {
 static final Object[] tex=new Object[14];
 static boolean failed;
 static int next;
 static void warm(Gx g){if(next<tex.length)load(g,next++);}
 static boolean load(Gx g,int style){
  if(tex[style]!=null)return true;
  if(failed)return false;
  try(var stream=Sprites.class.getResourceAsStream("/hitfx/"+style+".png")){
   tex[style]=g.texPng("hit_fx_"+style,stream.readAllBytes());
   return true;
  }catch(Exception e){failed=true;e.printStackTrace();return false;}
 }
 static boolean draw(Gx g,int style,double x,double y,double size,int color){
  if(size<.35||color>>>24==0)return true;
  if(!load(g,style))return false;
  int n=style>=6&&style<=9?256:128;
  g.texBlit(tex[style],(float)(x-size/2),(float)(y-size/2),n,n,(float)(n/size),color);
  return true;
 }
 static void action(Gx g,String label,int x,int y,int c){
  if(!label.equals("›")||!draw(g,3,x+3,y+4,9,c))g.text(label.equals("›")?">":label,x,y,c);
 }
}
