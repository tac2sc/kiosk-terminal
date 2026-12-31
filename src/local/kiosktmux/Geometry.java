package local.kiosktmux;
final class Geometry {
 final float sx,sy,x,y;
 Geometry(float sx,float sy,float x,float y){this.sx=sx;this.sy=sy;this.x=x;this.y=y;}
 static Geometry calculate(float w,float h,float cw,float ch,String mode,float panX,float panY,float vertical,float horizontal,float font,String align){
 float maxX=w/cw,maxY=h/ch,z=Math.min(maxX,maxY)*0.999f;
 boolean zoom="zoom".equals(mode);
 float sx=z*horizontal/100*font/100,sy=z*font/100;
 if(zoom){sx*=1.6f;sy*=1.6f;}
 else {sx=Math.min(sx,maxX*0.999f);sy=Math.min(vertical==0?maxY*0.999f:sy*vertical/100,maxY*0.999f);}
 float dx=w-cw*sx,dy=h-ch*sy;
 return new Geometry(sx,sy,dx>=0?dx/2:dx*clamp(panX),dy>=0?("top".equals(align)?0:"bottom".equals(align)?dy:dy/2):dy*clamp(panY));
 }
 static float clamp(float x){return Math.max(0,Math.min(1,x));}
}
