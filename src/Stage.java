package studio.pawpal.offline;
import android.content.*;
import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import java.util.*;
import static java.lang.Math.*;
import static studio.pawpal.offline.Motion.*;

final class Stage extends View {
    static final float[] BITES={.84f,1.52f,2.25f};
    final Book b;
    final Paint paint=new Paint(3);
    final PorterDuffXfermode add=new PorterDuffXfermode(PorterDuff.Mode.ADD);
    final Bitmap room;
    final Bitmap[] frames=new Bitmap[5], objects=new Bitmap[4];
    final boolean floating,preview,builtin;
    final PetRig rig;
    final String calibration;
    final float[] pose=new float[COUNT],from=new float[COUNT],still=new float[COUNT];
    final Path heart=Mark.parse("heart");
    final RectF bounds=new RectF();
    final long epoch=SystemClock.uptimeMillis();
    boolean silent,dragging;
    long start=epoch,last=epoch;
    int motion=-1,style,accessory;
    float offset,up,downX,downY,baseOffset,baseUp,targetX,targetY,vx,vy;
    float stroke=.7f,blendTime;
    Runnable pat,walk;
    Stage(Context ctx,Book b,boolean floating,List<Bitmap> temp){
        this(ctx,b,floating,temp,temp==null?b.prefs.getString(b.id+"eyes",""):"");
    }
    Stage(Context ctx,Book b,boolean floating,List<Bitmap> temp,String eyes){
        this(ctx,b,floating,temp,eyes,b.id,temp!=null);
    }
    static Stage preview(Context ctx,Book b,String id){
        return new Stage(ctx,b,false,null,b.prefs.getString(id+"eyes",""),id,true);
    }
    static Stage visitor(Context ctx,Book b,String id,Bitmap image,String eyes){
        Stage s=new Stage(ctx,b,true,image==null?null:Collections.singletonList(image),eyes,id,true);
        s.accessory=0;
        return s;
    }
    private Stage(Context ctx,Book b,boolean floating,List<Bitmap> temp,String eyes,String id,boolean preview){
        super(ctx);this.b=b;this.floating=floating;this.preview=preview;
        Kitten kitten=temp==null?Kitten.find(id):null;
        builtin=temp==null&&(id.equals(Book.SAMPLE)||kitten!=null);
        room=floating?null:Art.read(ctx,"sun.png",1);
        style=temp==null?b.prefs.getInt(id+"room",0):0;
        accessory=temp==null?b.prefs.getInt(id+"dress",0):0;
        int n=temp!=null?temp.size():b.prefs.getInt(id+"count",0);
        for(int i=0;i<5;i++){
            if(builtin)frames[i]=Art.face(ctx,b,id,i,floating?2:1);
            else{
                int slot=i==3&&n>1?1:i==2&&n>2?2:0;
                frames[i]=temp!=null?temp.get(slot):Art.face(ctx,b,id,slot,floating?2:1);
            }
        }
        if(!floating)for(int i=0;i<4;i++)objects[i]=Art.piece(ctx,false,i);
        calibration=eyes;
        rig=new PetRig(frames[0],frames[1],frames[4],builtin,eyes,kitten);
        if(!preview&&b.flag("rest")){motion=SLEEP;start-=1800;}
        sample(pose,motion,(epoch-start)*.001f,0,stroke);
        setContentDescription("宠物，轻触摸头，拖动换位置，长按散步");
    }
    void play(int act){
        long now=SystemClock.uptimeMillis();
        if(act==motion&&act==SLEEP)return;
        System.arraycopy(pose,0,from,0,COUNT);
        if(from[ROLL]>180)from[ROLL]-=360;
        blendTime=motion==SLEEP&&act!=WAKE?.62f:motion<0?.09f:.22f;
        start=now;motion=act;invalidate();
    }
    void evaluate(long now){
        float t=(now-start)*.001f,clock=(now-epoch)*.001f;
        if(t>=duration(motion))motion=-1;
        sample(pose,motion,t,clock,stroke);
        if(t<blendTime){
            float u=ease(0,blendTime,t);
            for(int i=0;i<COUNT;i++)pose[i]=from[i]+(pose[i]-from[i])*u;
        }
        if(silent)sample(pose,SLEEP,2,0,0);
    }
    private void track(float dt){
        // Analytic critically damped spring. No FPS-dependent increments or
        // jumps when a finger reverses direction during a drag.
        float k=dragging?34:21,attenuation=(float)exp(-k*dt);
        float dx=offset-targetX,dy=up-targetY;
        float ax=vx+k*dx,ay=vy+k*dy;
        offset=targetX+(dx+ax*dt)*attenuation;up=targetY+(dy+ay*dt)*attenuation;
        vx=(vx-k*ax*dt)*attenuation;vy=(vy-k*ay*dt)*attenuation;
    }
    protected void onDraw(Canvas c){
        int w=getWidth(),h=getHeight();
        if(w<1||h<1)return;
        long now=SystemClock.uptimeMillis();
        track(min(.08f,(now-last)*.001f));last=now;
        evaluate(now);
        float t=(now-start)*.001f,clock=(now-epoch)*.001f;
        render(c,w,h,pose,clock,t,offset,up);
        if(isShown()&&getWindowVisibility()==VISIBLE&&!silent){
            boolean active=dragging||abs(vx)+abs(vy)>1||(motion>=0&&(motion!=SLEEP||t<1.6f))||t<blendTime;
            if(active&&!floating)postInvalidateOnAnimation();
            else postInvalidateDelayed(floating?(active?26:95):motion==SLEEP?48:16);
        }
    }
    // Capture the precise pose that was on screen, including interrupted transitions.
    void freeze(){System.arraycopy(pose,0,still,0,COUNT);}
    void drawStill(Canvas c,float w,float h,float clock,float elapsed,boolean memory){
        if(memory)sample(still,-1,0,0,0);
        render(c,w,h,still,clock,elapsed,0,0);
    }
    void drawClip(Canvas c,float w,float h,float t){
        // All sections join at the same relaxed stance, with one breathing clock.
        int act=t<1.85f?HELLO:t<4.47f?PLAY:SLEEP;
        float local=act==HELLO?t*duration(HELLO)/1.85f:act==PLAY?(t-1.85f)*duration(PLAY)/2.62f:t-4.47f;
        sample(pose,act,local,t,.7f);
        render(c,w,h,pose,t,local,0,0);
    }
    void duelPose(Canvas c,float size,float clock,int kind,float force,float impact,int school){
        sample(pose,-1,0,clock,0);
        pose[LOOK]=-.8f;
        pose[TILT]=-4;
        pose[LEAN]=-2;
        if(kind==0){
            pose[WAVE]=force;
            pose[SWING]=-force;
            pose[REACH]=force;
            pose[LEAN]-=force*(school==0?10:6);
            pose[TILT]-=4*force;
            pose[RIGHT]=force*.7f;
        }else if(kind==1){
            pose[DIP]=.075f*force;pose[TILT]+=6*force;
            pose[LEAN]+=force*(school==1?8:4);
        }else if(kind==2){
            pose[LEAN]+=force*12;pose[TILT]+=force*15;pose[TAIL]=force*18;
        }else if(kind==3){
            pose[LIDS]=force;pose[NOD]=force*.05f;
        }
        pose[LEAN]+=impact*8;pose[LIDS]=max(impact,pose[LIDS]);
        render(c,size,size,pose,clock,0,0,0);
    }
    void visitorPose(Canvas c,float side,float clock,float toward,boolean photo){
        float elapsed=(SystemClock.uptimeMillis()-start)*.001f;
        if(photo)sample(pose,PAT,.85f,1,0);
        else evaluate(SystemClock.uptimeMillis());
        pose[Motion.X]=0;
        float sniff=photo?0:Math.max(0,Math.abs(toward)*2-1)*(.5f+.5f*s(clock*2.8f));
        pose[TILT]+=toward*(4+sniff*2);
        pose[LEAN]+=toward*(2+sniff*2.5f);
        pose[LOOK]+=toward*.65f;
        pose[NOD]+=sniff*.015f;
        render(c,side,side,pose,clock,elapsed,0,0);
    }
    private void render(Canvas c,float w,float h,float[] p,float clock,float t,float dx,float dy){
        float night=p[NIGHT],curl=p[CURL];
        if(!floating){
            Art.scene(c,room,w,h,style);
            if(style!=2&&night>0)Art.dusk(c,w,h,night);
        }
        float size=floating?min(w,h)*.88f:preview?min(w*.68f,h*.78f):min(w*.73f,h*.55f);
        float foot=(floating?h*.95f:preview?h*.89f:h*.856f)+dy;
        float origin=w*.5f+dx;
        float x=origin+size*p[Motion.X],y=foot-size*p[LIFT];
        x=max(size*.445f,min(w-size*.445f,x));
        float body=size*(1-.13f*p[TWIST]);
        float shift=p[TWIST]*body*.10f;
        if(!floating)Art.shadow(c,x,foot-size*.022f,size*(.51f-.95f*p[LIFT]-.06f*p[TWIST]));
        bounds.set(x-size*.48f,y-size,x+size*.48f,y);
        boolean nap=builtin||frames[2]!=frames[0];
        float swap=nap?curl:0;
        if(!builtin&&frames[3]!=frames[0])swap=max(swap,p[WALK]);
        // Blend the two complete silhouettes on one transparent layer so that
        // the window behind them cannot shine through the middle of the coat.
        boolean mixing=swap>0&&swap<1;
        int isolation=mixing?c.saveLayer(0,0,w,h,null):0;
        if(swap<1){
            int save=c.save();
            // A short overlap is only needed when entering a separate photographed pose.
            if(swap>0)c.saveLayerAlpha(0,0,w,h,round(255*(1-swap)),Canvas.ALL_SAVE_FLAG);
            c.translate(x,y-.50f*body+shift);
            c.rotate(p[ROLL]);
            c.scale(body/1000f,body/1000f);c.translate(-500,-500);
            rig.draw(c,p,curl<.55f?accessory:0);
            c.restoreToCount(save);
        }
        if(swap>0){
            paint.setAlpha(round(255*swap));
            if(mixing)paint.setXfermode(add);
            if(curl>0){
                // Gentle rib movement with the contact edge fixed to the rug.
                float scale=1+.005f*p[BREATH];
                Art.fit(c,frames[2],x,foot,size*scale,size*.86f*scale,paint);
            }else{
                float step=p[STRIDE];
                c.save();c.rotate(step*1.9f,x,foot);
                Art.fit(c,frames[3],x,foot-abs(step)*body*.018f,size,size,paint);
                c.restore();
            }
            paint.setAlpha(255);paint.setXfermode(null);
            if(mixing)c.restoreToCount(isolation);
        }
        if(curl>0&&!silent){
            for(int i=0;i<3;i++){
                float a=(clock*.4f+i/3f)%1;
                Art.label(c,"z",x+body*(.21f+.16f*a+.02f*s(a*TAU)),y-body*(.62f+.35f*a),
                    body*(.064f+.064f*a),(round(255*curl*s(a*3.14159f))<<24)|0xf8f6ff,true);
            }
        }
        if(p[LOVE]>0){
            for(int i=0;i<5;i++){
                float a=(clock*.64f+i*.2f)%1;
                c.save();c.translate(x+(i%2==1?-1:1)*body*(.31f+.12f*a+.031f*s(a*6+i)),y-body*(.37f+.62f*a));
                float r=body/278*(1-a*.36f);c.scale(r,r);c.translate(-12,-12);
                paint.setColor(i%3==0?0xffff9986:0xfffe5267);paint.setAlpha(round(238*p[LOVE]*s(a*3.14159f)));
                c.drawPath(heart,paint);c.restore();
            }
            paint.setAlpha(255);
        }
        if(floating)return;
        if(p[FOOD]>0){
            float a=p[FOOD],bowl=body*(.49f-.055f*(1-a));
            float bx=x-body*.02f,by=foot+body*(.065f+.14f*(1-a));
            Art.shadow(c,bx,by-.06f*body,body*.24f*a);
            paint.setAlpha(round(a*255));Art.fit(c,objects[0],bx,by,bowl,bowl,paint);paint.setAlpha(255);
            for(int i=0;i<3;i++){
                float bite=clamp((t-BITES[i])/.28f);
                if(bite<=0||bite>=1)continue;
                paint.setColor(0xffa55528);paint.setAlpha(round(255*a*s(bite*3.14159f)));
                c.drawCircle(bx+body*(i-1)*.035f,by-body*(.31f+.094f*bite),.016f*body,paint);
            }
            paint.setAlpha(255);
        }
        if(p[BALL]>0){
            float a=p[BALL],bx=origin+p[BALL_X]*size,by=foot+body*.052f-p[BALL_Y]*body;
            bx=max(body*.143f,min(w-body*.143f,bx));
            Art.shadow(c,bx,foot+.019f*body,body*(.14f-.14f*p[BALL_Y])*a);
            c.save();c.rotate(465*p[BALL_X],bx,by-.14f*body);
            paint.setAlpha(round(255*a));Art.fit(c,objects[1],bx,by,body*.28f,body*.28f,paint);
            paint.setAlpha(255);c.restore();
        }
        if(p[SOAP]>0)for(int i=0;i<22;i++){
            float q=(clock*(.38f+.03f*(i%6))+i*.077f)%1;
            float xx=x+body*s(i*61+q)*.49f,yy=y-body*q,r=body*(.029f+(i%5)*.012f);
            float alpha=p[SOAP]*s(q*3.14159f);
            paint.setColor(0xffb5f4ff);paint.setAlpha(round(133*alpha));c.drawCircle(xx,yy,r,paint);
            paint.setColor(0xffffffff);paint.setAlpha(round(237*alpha));c.drawCircle(xx-r*.4f,yy-r*.45f,r*.24f,paint);
        }
        paint.setAlpha(255);
    }
    public boolean onTouchEvent(MotionEvent e){
        if(pat==null)return false;
        float dx=e.getX()-downX,dy=e.getY()-downY;
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                if(!bounds.contains(e.getX(),e.getY()))return false;
                downX=e.getX();downY=e.getY();baseOffset=offset;baseUp=up;
                stroke=2*(downX-bounds.centerX())/bounds.width();
                if(abs(stroke)<.22f)stroke=.72f;
                dragging=true;invalidate();return true;
            case MotionEvent.ACTION_MOVE:
                targetX=max(-getWidth()*.20f,min(getWidth()*.20f,baseOffset+dx));
                targetY=max(-getHeight()*.043f,min(getHeight()*.04f,baseUp+dy));invalidate();return true;
            case MotionEvent.ACTION_CANCEL:dragging=false;return true;
            case MotionEvent.ACTION_UP:
                dragging=false;
                if(hypot(dx,dy)<getResources().getDisplayMetrics().density*11){
                    targetX=baseOffset;targetY=baseUp;
                    if(e.getEventTime()-e.getDownTime()>470&&walk!=null)walk.run();else pat.run();
                }else if(motion!=SLEEP)play(HELLO);
                return true;
        }
        return true;
    }
}
