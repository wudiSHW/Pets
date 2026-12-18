package studio.pawpal.offline;
import android.content.Context;
import android.graphics.*;
import android.util.LruCache;
import java.io.*;
import java.util.*;

final class Art {
    static final LruCache<String,Bitmap> cache=new LruCache<String,Bitmap>(18*1024){
        protected int sizeOf(String k,Bitmap b){return b.getByteCount()/1024;}
    };
    static Bitmap read(Context c,String key,int sample){
        String tag=key+"@"+sample;
        Bitmap bitmap=cache.get(tag);
        if(bitmap!=null)return bitmap;
        BitmapFactory.Options opt=new BitmapFactory.Options();
        opt.inSampleSize=sample;
        try(InputStream input=key.startsWith("/")?new FileInputStream(key):c.getAssets().open(key)){
            bitmap=BitmapFactory.decodeStream(input,null,opt);
        }catch(IOException e){return null;}
        if(bitmap!=null)cache.put(tag,bitmap);
        return bitmap;
    }
    static Bitmap face(Context c,Book b,String key,int slot,int step){
        if(key.equals(Book.SAMPLE))return slot==0?read(c,"milk.png",step*2):piece(c,true,slot-1);
        Kitten kitten=Kitten.find(key);
        if(kitten!=null)return kitten.pose(c,slot,step);
        Bitmap im=read(c,b.path(key,slot).getPath(),step);
        return im==null?read(c,"milk.png",step*2):im;
    }
    static Bitmap piece(Context c,boolean pose,int index){
        String tag=(pose?"pose":"care")+index;
        Bitmap out=cache.get(tag);
        if(out==null){
            Bitmap src=read(c,pose?"poses.png":"care.png",pose?1:2);
            int w=src.getWidth()/2,h=src.getHeight()/2;
            int visible=pose&&index==1?Math.round(h*.80f):h;
            out=Bitmap.createBitmap(src,(index%2)*w,(index/2)*h,w,visible);
            cache.put(tag,out);
        }
        return out;
    }
    static Bitmap thumb(Context c,Book b){
        Bitmap a=face(c,b,b.id,0,4);
        return Bitmap.createScaledBitmap(a,130,Math.min(210,130*a.getHeight()/a.getWidth()),true);
    }
    static void scene(Canvas c,Bitmap bg,float w,float h,int style){
        Paint p=new Paint(3);
        if(style==3||style==4){
            int[] colors=style==3?new int[]{0xffa7d4fa,0xffedf8ff,0xffa2c3e9}:new int[]{0xffffc5b8,0xfffff1dc,0xffffbc99};
            p.setShader(new LinearGradient(0,0,0,h,colors,null,Shader.TileMode.CLAMP));
            c.drawRect(0,0,w,h,p);
            p.setShader(null);p.setColor(0x55ffffff);
            for(int i=0;i<24;i++)c.drawCircle(w*(i*43%97)/97f,h*(i*17%89)/89f,w*(.005f+.006f*(i%4)),p);
            return;
        }
        float bw=Math.max(w,h*.55f),bh=Math.max(h*1.23f,bw*1.33f);
        float x=(w-bw)/2,y=h*.81f-bh*.68f;
        c.drawBitmap(bg,null,new RectF(x,y,x+bw,y+bh),p);
        if(style==1)c.drawColor(0x4bff815f);
        if(style==2)dusk(c,w,h,1);
    }
    static void dusk(Canvas c,float w,float h,float fraction){
        Paint p=new Paint(3);
        c.drawColor((Math.round(153*fraction)<<24)|0x312563);
        p.setColor(0xfffbe6b9);p.setAlpha(Math.round(255*fraction));
        for(int i=1;i<=22;i++)c.drawCircle(w*(i*43%89)/89f,h*(i*17%53)/112f,2+i%4,p);
    }
    static void fit(Canvas c,Bitmap bitmap,float x,float bottom,float width,float height,Paint p){
        if(bitmap==null)return;
        float s=Math.min(width/bitmap.getWidth(),height/bitmap.getHeight());
        float w=s*bitmap.getWidth(),h=s*bitmap.getHeight();
        c.drawBitmap(bitmap,null,new RectF(x-w*.5f,bottom-h,x+w*.5f,bottom),p);
    }
    static void shadow(Canvas c,float x,float y,float size){
        Paint p=new Paint(3);
        p.setShader(new RadialGradient(0,0,size,new int[]{0x865d3417,0x585b2e0d,0x005b3010},new float[]{0,.55f,1},Shader.TileMode.CLAMP));
        c.save();c.translate(x,y);c.scale(1,.18f);c.drawCircle(0,0,size,p);c.restore();
    }
    static void label(Canvas c,String text,float x,float y,float size,int color,boolean bold){
        Paint p=new Paint(3);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(size);p.setFakeBoldText(bold);p.setColor(color);
        c.drawText(text,x,y,p);
    }
    static void dress(Canvas c,float x,float y,float w,int kind){
        if(kind==0)return;
        c.save();c.translate(x,y);c.rotate(-13);c.scale(w/100,w/100);
        Paint p=new Paint(3);
        if(kind==1){
            Path crown=new Path();crown.moveTo(-12,3);crown.lineTo(-15,-11);crown.lineTo(-6,-6);
            crown.lineTo(0,-15);crown.lineTo(6,-6);crown.lineTo(15,-11);crown.lineTo(12,3);crown.close();
            p.setShader(new LinearGradient(-10,-4,8,4,0xffffef86,0xfff79813,Shader.TileMode.CLAMP));
            c.drawPath(crown,p);p.setShader(null);p.setColor(0xffef6547);c.drawCircle(0,-4,2.6f,p);
        }else{
            p.setColor(0xffe75055);for(int s:new int[]{-1,1}){
                c.save();c.rotate(s*18);c.drawRoundRect(s*8-8,-7,s*8+8,7,4,4,p);c.restore();
            }
            p.setColor(0xffffa898);c.drawCircle(0,0,5,p);
        }
        c.restore();
    }
}
