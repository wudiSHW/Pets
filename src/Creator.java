package studio.pawpal.offline;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import android.provider.MediaStore;
import android.net.Uri;
import java.util.*;
import java.io.*;
import static studio.pawpal.offline.Kit.*;

final class Creator {
    final Home h;
    final List<Cutout> cuts=new ArrayList<>();
    final List<Bitmap> pics=new ArrayList<>();
    final Map<Bitmap,String> eyes=new WeakHashMap<>();
    String calibration(){return eyes.getOrDefault(pics.get(0),"");}
    int active,trait;
    volatile int job;
    String name="";
    EditText field;
    Creator(Home h){this.h=h;}
    void remember(){if(field!=null)name=field.getText().toString().trim();field=null;}
    void reset(){
        job++;name="";field=null;cuts.clear();pics.clear();eyes.clear();active=trait=0;
        CameraFile.file(h).delete();
    }
    Runnable exit;
    void open(){open(h::home);}
    void open(Runnable target){exit=target;reset();layout();}
    void quit(){
        Runnable leave=()->{reset();exit.run();};
        if(cuts.isEmpty())leave.run();else h.confirm("退出生成？","未保存的照片和抠图会被丢弃。","退出",leave);
    }
    void layout(){
        remember();
        if(pics.isEmpty()){
            new Adopt(this).show();
        }else{
            h.sheet(2,"预览与确认",this::quit);
            Stage sample=new Stage(h,h.book,false,pics,calibration());
            sample.setBackground(h.round(WHITE,24));sample.setClipToOutline(true);h.add(sample,194,4);
            h.tabs(new String[]{"待机","走动","招手","睡觉"},0,i->sample.play(new int[]{-1,5,6,3}[i]));
            LinearLayout strip=h.box(false);h.add(strip,66,12);
            for(int j=0;j<pics.size();j++){
                int slot=j;
                ImageView image=h.pic(pics.get(j));image.setBackground(h.round(j==active?0xffffceaa:WHITE,16));h.pad(image,4,4);
                strip.addView(image,h.px(66),F);h.press(image,()->{active=slot;layout();});h.gap(strip,8);
            }
            if(pics.size()<3){
                Mark plus=h.icon("plus","添加角度",()->pick(false));plus.setBackground(h.round(PALE,16));h.pad(plus,19,19);
                strip.addView(plus,h.px(66),F);
            }
            String quality=cuts.get(active).warning;
            h.note("第 "+(active+1)+" 张 · "+new String[]{"主形象","走动","睡姿"}[active]+"　"+(quality.isEmpty()?"亮度和清晰度良好":quality)).setTextColor(quality.isEmpty()?0xff288875:0xffc45123);
            LinearLayout tools=h.box(false);h.add(tools,40,6);
            String[] labels={"手动修边","设为首图","移除照片","眨眼设置"};
            for(int j=0;j<labels.length;j++){
                int index=j;
                TextView tool=h.text(labels[j],14,RED,true);tools.addView(tool,weight(false,1));
                h.press(tool,()->{
                    if(index==0){edit();return;}
                    if(index==3){
                        remember();
                        Bitmap first=pics.get(0);
                        Eyes.setup(h,first,calibration(),this::layout,s->{eyes.put(first,s);layout();});
                        return;
                    }
                    if(index==1){Collections.swap(cuts,0,active);Collections.swap(pics,0,active);}
                    else{cuts.remove(active);pics.remove(active);}
                    active=0;layout();
                });
            }
            field=h.input("给它取个名字",name,8);
            h.tabs(Book.TRAITS,trait,i->trait=i);
            h.button("确认，开始陪伴",true,this::commit);
            h.note("AI 抠图 · 动作为本地模板。可反复移除和重选，不限次数。保存后到「我的」切换宠物。");
            h.button("重选全部照片",false,()->h.confirm("重新选择照片？","这会丢弃本次尚未保存的预览和修边。","重新选择",()->{reset();layout();pick(false);}));
            if(pics.size()<3)h.button("再拍一张",false,()->pick(true));
        }
    }
    void pick(boolean camera){
        Intent intent;
        if(camera){
            CameraFile.file(h).delete();
            intent=new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT,CameraFile.URI)
               .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            intent.setClipData(ClipData.newRawUri("camera",CameraFile.URI));
        }else{
            intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE)
                .putExtra(Intent.EXTRA_LOCAL_ONLY,true).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,pics.size()<2);
        }
        try{h.startActivityForResult(intent,camera?1:2);}catch(ActivityNotFoundException|SecurityException e){h.toast("无法打开，请检查相机或文件应用");}
    }
    void result(int req,int status,Intent data){
        if(status!=Activity.RESULT_OK){CameraFile.file(h).delete();return;}
        List<Uri> uris=new ArrayList<>();
        if(req==1)uris.add(CameraFile.URI);
        else if(data!=null&&data.getClipData()!=null){
            ClipData clip=data.getClipData();
            for(int i=0;i<clip.getItemCount();i++)uris.add(clip.getItemAt(i).getUri());
        }else if(data!=null&&data.getData()!=null)uris.add(data.getData());
        if(uris.size()+pics.size()>3){h.toast("一次最多 3 张，请重新选择");return;}
        if(uris.isEmpty())return;
        remember();int token=++job;
        h.sheet(2,"正在生成",()->{job++;layout();});
        h.add(h.pic(Art.piece(h,true,0)),190,24);
        TextView state=h.text("准备照片",17,INK,true);h.add(state,42,10);
        ProgressBar bar=new ProgressBar(h,null,android.R.attr.progressBarStyleHorizontal);h.add(bar,20,8);
        h.note("正在本机分析轮廓，保留毛色和花纹。请稍候。");
        new Thread(()->{
            List<Cutout> ready=new ArrayList<>();List<Bitmap> images=new ArrayList<>();
            for(int i=0;i<uris.size();i++){
                if(job!=token||h.isDestroyed())break;
                int current=i;
                try{
                    Uri uri=uris.get(i);
                    if(!"content".equals(uri.getScheme()))continue;
                    Cutout cut=new Cutout(h,uri,p->h.runOnUiThread(()->{
                        int value=(current*100+p)/uris.size();
                        state.setText((p<30?"检查照片":p<80?"AI 分离主体":"精修边缘")+"　"+value+"%");
                        bar.setProgress(value,true);
                    }));
                    Bitmap image=cut.apply(true);
                    if(image!=null){ready.add(cut);images.add(image);}
                }catch(Exception|OutOfMemoryError e){android.util.Log.w("PawPal","Cannot decode photo");}
                finally{if(req==1)CameraFile.file(h).delete();}
            }
            h.runOnUiThread(()->{
                if(token!=job||h.isDestroyed())return;
                if(ready.size()<uris.size())h.toast("部分照片无法读取或分辨率太低，请重选");
                active=ready.isEmpty()?0:cuts.size();cuts.addAll(ready);pics.addAll(images);layout();
            });
        },"paw-cutout").start();
    }
    void edit(){
        remember();Cutout cut=cuts.get(active);Bitmap backup=cut.mask.copy(Bitmap.Config.ARGB_8888,false);
        h.sheet(2,"手动修边",()->{new Canvas(cut.mask).drawBitmap(backup,0,0,replace());layout();});
        Brush brush=new Brush(h,cut);h.add(brush,330,8);
        h.tabs(new String[]{"擦除","还原"},0,i->brush.restore=i==1);
        h.note("在照片上涂抹，半透明部分将被移除。拖动滑块调整笔刷粗细。");
        SeekBar width=new SeekBar(h);width.setProgress(30);h.add(width,45,4);brush.slider=width;
        h.button("应用修边",true,()->{
            Bitmap next=cut.apply(true);
            if(next==null){h.toast("请至少保留一部分主体");return;}
            pics.set(active,next);layout();
        });
        h.button("撤销本轮修改",false,h.previous);
    }
    Paint replace(){Paint p=new Paint();p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC));return p;}
    void commit(){
        String title=field.getText().toString().trim();
        if(title.isEmpty()){h.toast("请给宠物起个名字");field.requestFocus();return;}
        int token=++job;
        remember();h.sheet(2,"保存中",()->{});h.add(new ProgressBar(h),55,140);
        String id=UUID.randomUUID().toString();
        List<Bitmap> copy=new ArrayList<>(pics);
        new Thread(()->{
            try{
                for(int i=0;i<copy.size();i++)Book.store(copy.get(i),h.book.path(id,i));
                h.runOnUiThread(()->{
                    if(token!=job||h.isDestroyed()){for(int i=0;i<copy.size();i++)h.book.path(id,i).delete();return;}
                    h.book.init(id,title,trait,copy.size());
                    h.book.prefs.edit().putString(id+"eyes",calibration()).apply();
                    h.book.choose(id);reset();h.home();h.act(6);
                });
            }catch(IOException e){
                for(int i=0;i<copy.size();i++)h.book.path(id,i).delete();
                h.runOnUiThread(()->{h.toast("存储空间不足，请清理空间");layout();});
            }
        }).start();
    }
    static class Brush extends View {
        final Cutout cut;final Canvas mask;
        boolean restore;float scale,x,y,px,py;
        SeekBar slider;
        Brush(Context c,Cutout cut){super(c);this.cut=cut;mask=new Canvas(cut.mask);}
        protected void onDraw(Canvas c){
            c.drawColor(0xff9fc9d3);scale=Math.min((float)getWidth()/cut.mask.getWidth(),(float)getHeight()/cut.mask.getHeight());
            x=(getWidth()-cut.mask.getWidth()*scale)/2;y=(getHeight()-cut.mask.getHeight()*scale)/2;
            c.translate(x,y);c.scale(scale,scale);Paint p=new Paint(3);p.setAlpha(65);c.drawBitmap(cut.original,0,0,p);
            int layer=c.saveLayer(0,0,cut.mask.getWidth(),cut.mask.getHeight(),null);
            p.setAlpha(255);c.drawBitmap(cut.original,0,0,p);
            p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));c.drawBitmap(cut.mask,0,0,p);c.restoreToCount(layer);
        }
        public boolean onTouchEvent(MotionEvent e){
            getParent().requestDisallowInterceptTouchEvent(true);
            float a=(e.getX()-x)/scale,b=(e.getY()-y)/scale;
            if(e.getAction()==0){px=a;py=b;}
            Paint p=new Paint(3);p.setStrokeWidth((5+slider.getProgress())/scale);p.setColor(Color.WHITE);
            p.setStrokeCap(Paint.Cap.ROUND);
            if(!restore)p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            mask.drawLine(px,py,a,b,p);mask.drawPoint(a,b,p);px=a;py=b;invalidate();return true;
        }
    }
}
