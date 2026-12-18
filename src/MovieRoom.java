package studio.pawpal.offline;

import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import static studio.pawpal.offline.Kit.*;
import static studio.pawpal.offline.VoiceRoom.*;

final class MovieRoom {
    final Home h;
    final VoiceRoom room;
    File output;
    VideoView video;
    int kind;
    boolean shared;
    MovieRoom(VoiceRoom room){
        this.room=room;h=room.h;
        File[] stale=h.getCacheDir().listFiles(f->f.getName().matches("catclip-[0-9a-f-]{36}[.]mp4|voice-capture[.]mp4")
            &&System.currentTimeMillis()-f.lastModified()>86400000L);
        if(stale!=null)for(File f:stale)f.delete();
    }
    void pause(){
        if(video!=null){if(video.isPlaying())video.pause();if(!video.isAttachedToWindow()){video.stopPlayback();video=null;}}
    }
    void dispose(){
        if(video!=null){video.stopPlayback();video=null;}
        if(output!=null&&!shared)output.delete();output=null;shared=false;
    }
    void saveState(Bundle state){
        if(output!=null){state.putString("movie",output.getName());state.putInt("caption",kind);state.putBoolean("shared",shared);}
    }
    void restore(Bundle state){
        String name=state.getString("movie","");
        if(name.matches("catclip-[0-9a-f-]{36}[.]mp4")){
            output=new File(h.getCacheDir(),name);kind=state.getInt("caption");shared=state.getBoolean("shared");
            if(output.isFile()){preview();return;}
        }
        open();
    }
    void open(){
        dispose();room.page(FILM,"录像翻译",room::open);
        room.hero(192,false);
        room.line("把叫声变成中文气泡","拍下猫咪或狗狗，或从手机选择一段有声视频");
        h.button("开始录像",true,this::record);
        h.button("从相册选视频",false,()->room.launch(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("video/*")
            .putExtra(Intent.EXTRA_LOCAL_ONLY,true).addCategory(Intent.CATEGORY_OPENABLE),VIDEO));
        h.note("分析前 15 秒的声音，完成后自动添加字幕，可预览、导出和分享。仅根据声音趣味配文，不分析画面。");
        h.note("系统相机可能另存原片。请避开他人对话和私人画面。");
    }
    void record(){
        CameraFile.movie(h).delete();
        Intent i=new Intent(MediaStore.ACTION_VIDEO_CAPTURE).putExtra(MediaStore.EXTRA_DURATION_LIMIT,Subtitles.SECONDS)
            .putExtra(MediaStore.EXTRA_VIDEO_QUALITY,1).putExtra(MediaStore.EXTRA_OUTPUT,CameraFile.MOVIE)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        i.setClipData(ClipData.newRawUri("video",CameraFile.MOVIE));
        room.launch(i,SHOOT);
    }
    void result(int req,int code,Uri uri){
        if(req==SAVE){if(uri!=null&&output!=null)copy(uri);return;}
        if(req!=SHOOT&&req!=VIDEO)return;
        File source=CameraFile.movie(h);
        if(code!=Activity.RESULT_OK){if(req==SHOOT)source.delete();return;}
        Uri selected=req==SHOOT&&source.length()>0?CameraFile.MOVIE:uri;
        if(selected==null){h.toast("未读取到视频，可从相册重新选择");return;}
        room.page(FILM,"制作趣味字幕",this::open);
        room.hero(162,false);
        room.line("正在听宠物的声音","正在读取前 15 秒的音轨");
        ProgressBar bar=new ProgressBar(h,null,android.R.attr.progressBarStyleHorizontal);h.add(bar,18,18);
        h.note("视频只在本机处理，请留在本页。");
        h.button("取消制作",false,this::open);
        TextView title=room.feedback,detail=room.detail;
        File target=new File(h.getCacheDir(),"catclip-"+UUID.randomUUID()+".mp4");
        room.run(()->{
            boolean success=false;
            try{
                short[] pcm=VoiceAudio.decode(h,selected,Subtitles.SECONDS);
                CatTalk.Reading reading=room.engine.classify(h.getApplicationContext(),pcm);
                if(reading.main==0)return 0;
                h.runOnUiThread(()->{title.setText("正在把气泡写进视频");detail.setText(CatTalk.TYPES[reading.main]+" · 趣味解读");});
                Subtitles.burn(h,selected,target,pcm,reading,p->h.runOnUiThread(()->bar.setProgress(p,true)));
                success=true;return reading.main;
            }finally{if(req==SHOOT)source.delete();if(!success)target.delete();}
        },n->{
            if(n==0){open();room.error("没有听清宠物叫声");room.detail.setText("换一段叫声清晰的视频，尽量避开人声和音乐");}
            else{kind=n;output=target;preview();}
        },s->{open();room.feedback.setText(s);room.detail.setText("建议使用带声音的普通 H.264 / AAC 视频");});
    }
    void preview(){
        room.page(FILM,"字幕预览",this::open);
        FrameLayout frame=new FrameLayout(h);frame.setBackground(h.round(0xff302727,20));frame.setClipToOutline(true);
        video=new VideoView(h);h.place(frame,video,F,F,Gravity.CENTER,0,0);
        h.add(frame,284,0);
        VideoView player=video;
        player.setOnPreparedListener(m->{if(player==video){m.setLooping(true);if(h.started)player.start();else player.seekTo(1);}});
        player.setOnErrorListener((m,w,e)->{h.toast("无法在此设备预览，可导出后播放");return true;});
        player.setVideoPath(output.getPath());
        player.setOnClickListener(v->{if(player.isPlaying())player.pause();else player.start();});
        room.line(CatTalk.LINES[kind],CatTalk.TYPES[kind]+" · 趣味配文   /   点视频播放或暂停");
        h.button("保存带字幕的 MP4",true,()->room.launch(new Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType("video/mp4").putExtra(Intent.EXTRA_LOCAL_ONLY,true)
            .putExtra(Intent.EXTRA_TITLE,"PawPal-Meow-"+System.currentTimeMillis()+".mp4"),SAVE));
        room.pair("分享视频",this::share,"再录一段",this::open);
        h.note("原声随片保留。请先保存想留下的作品，再返回录像页。");
    }
    void copy(Uri dest){
        File src=output;
        room.run(()->{
            try(InputStream in=new FileInputStream(src);OutputStream out=h.getContentResolver().openOutputStream(dest,"wt")){
                byte[] bytes=new byte[65536];int n;
                while((n=in.read(bytes))>=0)out.write(bytes,0,n);
                out.flush();
            }
            return true;
        },ok->h.toast("已保存带字幕的视频"),err->h.toast("保存失败，请重新选择位置"));
    }
    void share(){
        Uri uri=Uri.parse("content://studio.pawpal.offline.camera/"+output.getName());
        Intent i=new Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM,uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.setClipData(ClipData.newUri(h.getContentResolver(),"PawPal",uri));
        try{shared=true;h.startActivity(Intent.createChooser(i,"分享带字幕的视频"));}
        catch(Exception e){shared=false;h.toast("请先导出到手机");}
    }
}
