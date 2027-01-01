import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;
import static java.lang.Math.*;
class MakeMasks {
 static double clamp(double x){return min(1,max(0,x));}
 static double bolt(double x,double y,int id){
  double t=(y+1)*6;
  int i=(int)t;
  double dx=x-((1-t+i)*node(i,id)+(t-i)*node(i+1,id));
  double core=exp(-dx*dx*8800);
  return clamp((core+.57*exp(-dx*dx*600)+.22*exp(-dx*dx*70))*min(1,t*.7));
 }
 static double node(int i,int id){return (i==12?0:.19*sin(i*7.9+id*13.4)+.09*cos(i*3.4+id));}
 public static void main(String[] args)throws Exception{
  var dest=Path.of(args[0]);Files.createDirectories(dest);
  for(int s=0;s<22;s++){
   int n=s>=6&&s<=9?256:128;
   var img=new BufferedImage(n,n,BufferedImage.TYPE_INT_ARGB);
   for(int i=0;i<n;i++)for(int j=0;j<n;j++){
    double u=(i+.5)*2/n-1,v=(j+.5)*2/n-1,d=hypot(u,v);
    double a=switch(s){
     case 0->exp(-5*d*d)*.8;
     case 1->(1-pow(abs(u),.6)-pow(abs(v),.6))*15;
     case 2->1.45-48*abs(d-.9);
     case 3->(.14-abs(u+.56*abs(v)-.18))*30*clamp((.75-abs(v))*20);
     case 4->(.73-hypot(u,v+.32*sqrt(abs(u))-.17))*24;
     case 5->1.35-42*abs(hypot(u,2.7*v)-.9);
     case 6,7,8,9->bolt(u,v,s);
     case 10->exp(-120*pow(u-v,2)-3*d*d);
     case 11->exp(-120*pow(u+v,2)-3*d*d);
     case 12->exp(-220*v*v-3*d*d);
     case 14,15,16,17->{
      double x=s==14?u:s==15?-u:s==16?v:-v;
      double y=abs(s<=15?v:u);
      yield (.16-abs(x+.91*y-.36))*32*clamp((.78-y)*32);
     }
     case 18->clamp((.14-min(abs(u),abs(v)))*25)*clamp((.82-max(abs(u),abs(v)))*24);
     case 19->exp(-22000*pow(hypot(u,v*4)-.88,2))+.32*exp(-750*pow(hypot(u,v*4)-.88,2));
     case 20->clamp((.93-d)*30)*(.05+.3*d*d+.68*pow(d,18))+.6*exp(-80*pow(d-.9,2));
     case 21->exp(-1400*pow(hypot(u,v*3)-.83,2))+.4*exp(-120*pow(hypot(u,v*3)-.83,2));
     default->exp(-10*d*d)*.78+clamp((.32-d)*14);
    };
    img.setRGB(i,j,((int)(255*clamp(a))<<24)|0xffffff);
   }
   ImageIO.write(img,"png",dest.resolve(s+".png").toFile());
  }
 }
}
