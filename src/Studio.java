package studio.pawpal.offline;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.widget.*;
import android.app.Activity;
import android.net.Uri;
import java.io.*;
import java.util.*;
import java.text.SimpleDateFormat;
import static studio.pawpal.offline.Kit.*;

final class Studio {
    final Home h;
    Bitmap pending;
    Stage scene;
    int look,theme;
    float time,clock;
    boolean memory;
    File video;
    Studio(Home home){h=home;}
    void capture(){
        scene=h.stage;look=0;theme=scene.style;memory=false;
        time=(scene.last-scene.start)/1000f;clock=(scene.last-scene.epoch)/1000f;scene.freeze();
        h.chime(0);compose();
    }
    void memory(){scene=h.stage;theme=scene.style;look=3;memory=true;time=clock=0;compose();}
    void compose(){
        h.sheet(11,look==3?"陪伴纪念卡":"影像工坊",()->{pending=null;scene=null;h.home();});
        ImageView photo=h.pic(make());photo.setBackground(h.round(0xfff6e9da,24));photo.setClipToOutline(true);h.add(photo,283,4);
        h.tabs(new String[]{"留影","壁纸","表情","纪念卡"},look,i->{look=i;photo.setImageBitmap(make());});
        h.tabs(new String[]{"暖阳","夕照","星夜","晴蓝","蜜桃"},theme,i->{theme=i;photo.setImageBitmap(make());});
        h.button("存入专属影集",true,()->save(photo));
        h.button("导出 PNG 到手机",false,()->{pending=make();destination(false);});
        h.button("制作 6 秒陪伴短片",false,this::clip);
        h.note("轻点影集作品可分享。壁纸为 1080 × 1920，表情为透明背景。作品包含 AI 合成标识。");
    }
    Thread rendering;
    void clip(){
        if(rendering!=null)return;
        Stage actor=new Stage(h,h.book,false,null);actor.style=theme;
        h.sheet(13,"制作陪伴短片",()->{if(rendering!=null)rendering.interrupt();compose();});
        h.add(h.pic(actor.frames[0]),164,20);
        TextView status=h.text("正在准备画面",18,INK,true);h.add(status,55,12);
        h.note("招手、追球、入睡。正在本机合成 6 秒无声 MP4，请稍候。");
        File output=new File(h.getCacheDir(),"paw-"+System.currentTimeMillis()+".mp4");
        rendering=new Thread(()->{
            try{
                Clip.render(actor,output,n->h.runOnUiThread(()->status.setText("正在合成   "+n+"%")));
                h.runOnUiThread(()->{
                    rendering=null;
                    if(h.page!=13||h.isDestroyed()){output.delete();return;}
                    video=output;compose();destination(true);
                });
            }catch(Exception ex){
                output.delete();android.util.Log.w("PawPal","video",ex);
                h.runOnUiThread(()->{
                    rendering=null;
                    if(h.page==13&&!h.isDestroyed()){compose();h.toast("视频编码不可用，可以导出图片");}
                });
            }
        },"paw-video");
        rendering.start();
    }
    Bitmap make(){
        int w=look==2?800:1080,height=new int[]{1350,1920,800,1480}[look];
        Bitmap img=Bitmap.createBitmap(w,height,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(img);
        if(look==2){
            Art.fit(c,scene.frames[scene.builtin?1:0],400,730,720,704,new Paint(3));
            Art.label(c,"Hi !",650,190,87,RED,true);
        }else{
            int prior=scene.style;scene.style=theme;
            scene.drawStill(c,w,look==3?1150:height,clock,time,memory);
            scene.style=prior;
            Paint p=new Paint(3);
            if(look==3){
                p.setColor(CREAM);c.drawRoundRect(-5,1000,w+5,1600,55,55,p);
                Art.label(c,"陪 伴 纪 念",540,1110,48,RED,true);
                Art.label(c,h.book.name()+"   ·   相伴第 "+h.book.days()+" 天",540,1215,63,INK,true);
                Art.label(c,"谢谢你，让平凡的日子有了光。",540,1310,36,SUB,false);
                Art.label(c,new SimpleDateFormat("yyyy.MM.dd",Locale.CHINA).format(new Date()),540,1385,29,SUB,false);
            }else if(look==0){
                p.setColor(0xe6fff9f2);c.drawRoundRect(145,1190,935,1300,55,55,p);
                Art.label(c,h.book.name()+"   /   第 "+h.book.days()+" 天",540,1260,44,INK,true);
            }
        }
        Paint tag=new Paint(3);tag.setColor(0x99533124);
        c.drawRoundRect(w-279,height-56,w-14,height-10,20,20,tag);
        Art.label(c,"爪伴 · AI 生成合成",w-146,height-24,24,WHITE,false);
        return img;
    }
    void save(ImageView photo){
        Bitmap image=((android.graphics.drawable.BitmapDrawable)photo.getDrawable()).getBitmap();
        String owner=h.book.id;
        File file=new File(h.getFilesDir(),owner+"_art"+System.currentTimeMillis()+".png");
        h.toast("正在保存…");int mode=h.page;
        new Thread(()->{
            try{
                Book.store(image,file);h.runOnUiThread(()->{
                    if(!h.book.prefs.contains(owner+"name"))file.delete();
                    else if(!h.isDestroyed()&&h.page==mode&&owner.equals(h.book.id))gallery();
                });
            }catch(IOException ex){h.runOnUiThread(()->h.toast("无法保存，请检查空间"));}
        }).start();
    }
    void gallery(){gallery(0);}
    void gallery(int start){
        h.sheet(1,h.book.name()+"的影集",h::home);
        File[] files=h.getFilesDir().listFiles(f->f.getName().startsWith(h.book.id+"_art"));
        h.button("拍一张新照片",true,this::capture);
        if(files==null||files.length==0){
            h.add(h.pic(Art.piece(h,true,0)),155,44);h.add(h.text("记录第一个瞬间吧",17,INK,true),45,14);
            h.note("喂食、玩耍或睡着时，轻点首页相机就能留下那一刻。这里的作品只保存在本机。");
            h.button("制作纪念卡",false,this::memory);return;
        }
        Arrays.sort(files,Comparator.reverseOrder());
        if(start>=files.length){gallery(0);return;}
        if(start>0)h.button("上一页",false,()->gallery(start-12));
        for(int i=start;i<Math.min(files.length,start+12);i+=2){
            LinearLayout line=h.box(false);h.add(line,178,14);
            for(int j=i;j<i+2;j++){
                if(j>i)h.gap(line,12);
                if(j==files.length){line.addView(new Space(h),weight(false,1));break;}
                File file=files[j];ImageView pic=h.pic(Art.read(h,file.getPath(),4));
                pic.setBackground(h.round(WHITE,18));pic.setClipToOutline(true);line.addView(pic,weight(false,1));
                h.press(pic,()->detail(file));
            }
        }
        if(start+12<files.length)h.button("下一页",false,()->gallery(start+12));
    }
    void detail(File f){
        h.sheet(12,"珍藏的瞬间",this::gallery);
        Bitmap photo=Art.read(h,f.getPath(),1);h.add(h.pic(photo),368,5);
        h.button("导出到手机",true,()->{pending=photo;destination(false);});
        h.button("分享这张作品",false,()->{
            Uri uri=Uri.parse("content://studio.pawpal.offline.camera/"+f.getName());
            Intent send=new Intent(Intent.ACTION_SEND).setType("image/png")
                .putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            send.setClipData(ClipData.newUri(h.getContentResolver(),"PawPal",uri));
            try{h.startActivity(Intent.createChooser(send,"选择分享应用"));}
            catch(ActivityNotFoundException e){h.toast("请先保存到手机");}
        });
        h.button("删除作品",false,()->h.confirm("删除这张作品？","只会移除影集内的副本。","删除",()->{
            if(!f.delete())h.toast("删除失败");Art.cache.evictAll();gallery();
        }));
    }
    void destination(boolean clip){
        String name="PawPal-"+System.currentTimeMillis()+(clip?".mp4":".png");
        try{
            h.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType(clip?"video/mp4":"image/png").putExtra(Intent.EXTRA_LOCAL_ONLY,true).putExtra(Intent.EXTRA_TITLE,name),clip?10:9);
        }catch(Exception e){h.toast("无法打开文件选择器");}
    }
    void result(int req,int status,Intent i){
        Bitmap image=pending;pending=null;
        final File src=video;video=null;
        if(status!=Activity.RESULT_OK||i==null||i.getData()==null){if(src!=null)src.delete();return;}
        Uri uri=i.getData();if(!"content".equals(uri.getScheme()))return;
        new Thread(()->{
            try(OutputStream out=h.getContentResolver().openOutputStream(uri,"wt")){
                if(req==10){
                    try(InputStream in=new FileInputStream(src)){byte[] buf=new byte[16384];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);}
                }else if(image==null||!image.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException();
                out.flush();h.runOnUiThread(()->h.toast("已导出到所选位置"));
            }catch(Exception e){h.runOnUiThread(()->h.toast("未能导出，请重试"));}
            finally{if(src!=null)src.delete();}
        }).start();
    }
}
