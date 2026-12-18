package studio.pawpal.offline;
import android.view.*;
import android.graphics.*;
import android.os.SystemClock;
import static java.lang.Math.*;

final class Parlor extends View {
    final Stage[] actors=new Stage[2];
    final Guest[] pets;
    final Bitmap room;
    final Paint pen=new Paint(3);
    long born=SystemClock.uptimeMillis(),last=born,exit;
    float closeness;
    int distance;
    Parlor(Visit v,Guest a,Guest b){
        super(v);pets=new Guest[]{a,b};room=Art.read(v,"sun.png",1);
        for(int i=0;i<2;i++){
            Guest g=pets[i];
            actors[i]=Stage.visitor(v,v.book,g.id,g.image,g.eyes);
            actors[i].play(new int[]{Motion.HELLO,Motion.SHY,Motion.SLEEP,Motion.CHAT}[g.mood]);
        }
        setContentDescription("双宠客厅，轻触招手");
    }
    void move(int level){
        distance=level;
        for(int i=0;i<2;i++){
            int mood=pets[i].mood;
            actors[i].play(level==2?(mood==2?Motion.PAT:Motion.CUDDLE):
                level==1?(mood==0?Motion.PLAY:Motion.SHY):Motion.CHAT);
        }
    }
    void goodbye(){
        exit=SystemClock.uptimeMillis();
        for(Stage s:actors)s.play(Motion.HELLO);
    }
    protected void onDraw(Canvas c){
        long now=SystemClock.uptimeMillis();
        closeness+=(distance*.5f-closeness)*(1-exp(-min(80,now-last)/260.));
        last=now;
        drawPair(c,getWidth(),getHeight(),false);
        if(isShown())postInvalidateOnAnimation();
    }
    void drawPair(Canvas c,float w,float h,boolean photo){
        Art.scene(c,room,w,h,0);
        long now=SystemClock.uptimeMillis();
        float clock=photo?1:(now-born)/1000f;
        float side=min(w*.524f,h*.72f),near=photo?.78f:closeness;
        float walk=photo?0:abs(near-distance*.5f);
        for(int i=0;i<2;i++){
            int sign=i==0?1:-1;
            float x=w*.5f-sign*w*(.261f-.11f*near);
            if(i==1&&!photo){
                x+=w*.53f*(1-Motion.ease(0,1.15f,clock));
                if(exit!=0)x+=w*.6f*Motion.ease(.45f,1.55f,(now-exit)/1000f);
            }
            float y=h*.89f;
            Art.shadow(c,x,y,side*.45f);
            c.save();
            c.translate(x-side/2,y-.95f*side-side*.053f*walk*abs((float)sin(clock*13)));
            actors[i].visitorPose(c,side,clock,sign*near,photo);
            c.restore();
        }
        pen.setColor(0xdffffaf4);
        c.drawRoundRect(w*.13f,h*.055f,w*.87f,h*.19f,h*.07f,h*.07f,pen);
        String title=shortName(pets[0].name)+"   ×   "+shortName(pets[1].name);
        pen.setColor(0xff634537);pen.setTextAlign(Paint.Align.CENTER);
        pen.setTextSize(h*.068f);pen.setFakeBoldText(true);
        if(pen.measureText(title)>w*.68f)pen.setTextSize(pen.getTextSize()*w*.68f/pen.measureText(title));
        c.drawText(title,w/2,h*.122f-(pen.ascent()+pen.descent())/2,pen);
    }
    static String shortName(String name){return name.codePointCount(0,name.length())>6?name.substring(0,name.offsetByCodePoints(0,6))+"…":name;}
    Bitmap picture(){
        Bitmap b=Bitmap.createBitmap(1200,960,Bitmap.Config.ARGB_8888);
        drawPair(new Canvas(b),1200,960,true);
        return b;
    }
}
