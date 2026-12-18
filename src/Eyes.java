package studio.pawpal.offline;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import static java.lang.Math.*;
import static studio.pawpal.offline.Motion.*;

/** Optional two-point calibration. Coordinates are fractions of the transparent
 * original, so they work with both the thumbnail and the full size image. */
final class Eyes {
    final float[] marks;
    final Bitmap[] lids=new Bitmap[2];
    final float distance,angle,r;
    final Path path=new Path();
    final Paint paint=new Paint(3);
    static float[] decode(String saved){
        if(saved==null||saved.isEmpty())return null;
        try{
            String[] nums=saved.split(",");
            float[] xy=new float[5];
            for(int i=0;i<5;i++){
                xy[i]=Float.parseFloat(nums[i]);
                if(!Float.isFinite(xy[i])||xy[i]<0||xy[i]>1)return null;
            }
            return xy;
        }catch(RuntimeException bad){return null;}
    }
    static Eyes read(Bitmap src,String saved){
        float[] xy=decode(saved);return xy==null?null:new Eyes(src,xy);
    }
    Eyes(Bitmap src,float[] xy){
        marks=xy.clone();
        float dx=(xy[2]-xy[0])*src.getWidth(),dy=(xy[3]-xy[1])*src.getHeight();
        distance=(float)hypot(dx,dy);angle=(float)toDegrees(atan2(dy,dx));
        r=max(2,distance*xy[4]);
        for(int i=0;i<2;i++)lids[i]=eyelid(src,xy[i*2]*src.getWidth(),xy[i*2+1]*src.getHeight());
    }
    // Sample the actual coat above and below the eye in head-local coordinates.
    // Keep its fine detail and soften the outer seam. Never modify the source.
    Bitmap eyelid(Bitmap src,float cx,float cy){
        int n=96;
        Bitmap skin=Bitmap.createBitmap(n,n,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(skin);c.translate(48,48);c.scale(32/r,32/r);
        c.rotate(-angle);c.drawBitmap(src,-cx,-cy,paint);
        int[] pixels=new int[n*n],cover=new int[n*n];
        skin.getPixels(pixels,0,n,0,0,n,n);
        for(int y=0;y<n;y++)for(int x=0;x<n;x++){
            float u=(x-48)/32f,v=(y-48)/32f;
            float radius=(float)hypot(u,v*1.17f);
            if(radius>=1.42f)continue;
            // Mirror a band of coat from just outside the socket; follow the
            // curvature of the lids to avoid streaks at high zoom.
            float edge=1.04f-.14f*u*u;
            float band=edge+.48f*max(0,edge-abs(v));
            int delta=min(46,round(31*band));
            int tx=max(0,min(95,x+round((1-clamp(abs(v)))*u*3)));
            int top=pixels[(48-delta)*n+tx];
            int bottom=pixels[(48+delta)*n+tx];
            if(Color.alpha(top)<120)top=bottom;
            if(Color.alpha(bottom)<120)bottom=top;
            float f=ease(-.46f,.56f,v);
            float seam=1-ease(.89f,1.42f,radius);
            float shade=1-.24f*(1-ease(0,.44f,abs(v-.12f+.18f*u*u)));
            cover[y*n+x]=Color.argb((int)(seam*max(Color.alpha(top),Color.alpha(bottom))),
                blend(top,bottom,16,f,shade),blend(top,bottom,8,f,shade),blend(top,bottom,0,f,shade));
        }
        skin.setPixels(cover,0,n,0,0,n,n);
        return skin;
    }
    static int blend(int a,int b,int shift,float f,float shade){
        return (int)((((a>>shift)&255)*(1-f)+((b>>shift)&255)*f)*shade);
    }
    void draw(Canvas c,float width,float height,float amount,boolean sleeping){
        if(amount<.025f)return;
        float R=(float)hypot((marks[2]-marks[0])*width,(marks[3]-marks[1])*height)*marks[4];
        for(int i=0;i<2;i++){
            c.save();c.translate(marks[2*i]*width,marks[2*i+1]*height);c.rotate(angle);c.scale(R/32,R/32);
            if(amount<.992f){
                path.reset();path.addRect(-48,-48,48,48,Path.Direction.CW);
                float gap=30*(1-amount);path.addOval(-34,-gap,34,gap,Path.Direction.CCW);c.clipPath(path);
            }
            paint.setAlpha(round(255*ease(0,.4f,amount)));
            c.drawBitmap(lids[i],-48,-48,paint);
            paint.setColor(0xff28180f);paint.setAlpha(round(233*ease(.67f,.97f,amount)));
            float curve=sleeping?9:-10;
            path.reset();path.moveTo(-29,-1);path.quadTo(0,curve-4.4f,29,-1);
            path.quadTo(0,curve+4.4f,-29,-1);path.close();c.drawPath(path,paint);
            paint.setStyle(Paint.Style.FILL);c.restore();
        }
    }
    static void setup(Home h,Bitmap src,String value,Runnable back,java.util.function.Consumer<String> accept){
        h.sheet(14,"眨眼设置",back);
        TextView tip=h.note("先点画面左边的眼睛中心，再点右边。");
        Calibrate board=new Calibrate(h,src,value,tip);
        board.setBackground(h.round(0xffffe8ce,24));board.setClipToOutline(true);
        h.add(board,302,12);
        h.note("拖动圆点微调位置。调整范围，让圆圈刚好包住眼睛。");
        SeekBar size=new SeekBar(h);size.setMax(100);
        size.setProgress(round((board.xy[4]-.12f)/.0023f));size.setContentDescription("眼睛大小");
        h.add(size,38,3);
        size.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
            public void onProgressChanged(SeekBar s,int value,boolean user){
                board.xy[4]=.12f+value*.0023f;board.stopPreview();board.invalidate();
            }
        });
        h.button("预览眨眼与入睡",false,()->{
            if(!board.valid())return;
            board.test=new Eyes(src,board.xy);board.start=android.os.SystemClock.uptimeMillis();board.invalidate();
        });
        h.button("保存眼睛位置",true,()->{
            if(!board.valid())return;
            float[] a=board.xy;accept.accept(a[0]+","+a[1]+","+a[2]+","+a[3]+","+a[4]);
        });
        h.button("关闭照片眨眼",false,()->accept.accept(""));
    }
    static final class Calibrate extends View{
        final Home h;final Bitmap src;final TextView tip;
        final Paint p=new Paint(3);final RectF box=new RectF();
        final float[] xy={0,0,0,0,.24f};
        int count,drag;
        Eyes test;long start;
        Calibrate(Home h,Bitmap src,String value,TextView tip){
            super(h);this.h=h;this.src=src;this.tip=tip;
            float[] old=decode(value);
            if(old!=null){System.arraycopy(old,0,xy,0,5);count=2;help();}
        }
        float x(int i){return box.left+xy[2*i]*box.width();}
        float y(int i){return box.top+xy[2*i+1]*box.height();}
        float distance(){return (float)hypot(x(1)-x(0),y(1)-y(0));}
        void help(){tip.setText(count==2?"两个圆点已放好，可以预览闭眼效果。":"再点另一只眼睛的中心。");}
        void stopPreview(){test=null;if(count>0)help();}
        boolean valid(){
            if(count<2||distance()<h.px(14)){h.toast("请分别点选两只眼睛的中心");return false;}
            if(x(0)>x(1))for(int i=0;i<2;i++){float saved=xy[i];xy[i]=xy[i+2];xy[i+2]=saved;}
            return true;
        }
        protected void onDraw(Canvas c){
            float k=.94f*min(getWidth()/(float)src.getWidth(),getHeight()/(float)src.getHeight());
            float w=src.getWidth()*k,l=(getWidth()-w)/2,height=src.getHeight()*k,t=(getHeight()-height)/2;
            box.set(l,t,l+w,t+height);p.setStyle(Paint.Style.FILL);p.setAlpha(255);c.drawBitmap(src,null,box,p);
            if(test!=null){
                float time=(android.os.SystemClock.uptimeMillis()-start)/1000f;
                c.save();c.translate(l,t);
                test.draw(c,w,height,pulse(time,.12f,.25f,.38f,.53f)+pulse(time,.91f,1.28f,2.35f,2.65f),time>.8f);
                c.restore();if(time<2.72f){postInvalidateOnAnimation();return;}stopPreview();
            }
            for(int i=0;i<count;i++){
                p.setStyle(Paint.Style.STROKE);p.setColor(0xffdc5320);p.setStrokeWidth(h.px(3));
                float r=count==1?h.px(15):distance()*xy[4];
                c.drawCircle(x(i),y(i),r,p);p.setStrokeWidth(h.px(1));p.setColor(Color.WHITE);
                c.drawCircle(x(i),y(i),r,p);p.setStyle(Paint.Style.FILL);c.drawCircle(x(i),y(i),h.px(2),p);
            }
        }
        public boolean onTouchEvent(MotionEvent e){
            float xx=e.getX(),yy=e.getY();
            if(e.getAction()==0){
                if(!box.contains(xx,yy))return false;
                stopPreview();getParent().requestDisallowInterceptTouchEvent(true);
                if(count<2){drag=count++;help();}
                else drag=hypot(xx-x(0),yy-y(0))<hypot(xx-x(1),yy-y(1))?0:1;
            }
            if(e.getAction()==0||e.getAction()==2){
                xy[drag*2]=clamp((xx-box.left)/box.width());xy[drag*2+1]=clamp((yy-box.top)/box.height());invalidate();
            }
            return true;
        }
    }
}
