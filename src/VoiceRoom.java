package studio.pawpal.offline;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import static studio.pawpal.offline.Kit.*;
import static studio.pawpal.offline.CatTalk.*;

/** One lifecycle for playback, audio analysis, recording and the video worker.
 * Views can be replaced while a job is running, so only its owner may publish. */
final class VoiceRoom {
    static final int MAIN=20,TALK=21,LISTEN=22,LIB=23,RECORD=24,FILM=25;
    static final int PICK=71,SHOOT=72,VIDEO=73,SAVE=74,MIC=75;
    final Home h;
    final CatTalk engine=new CatTalk();
    final VoiceAudio.Player player=new VoiceAudio.Player();
    final ExecutorService executor=Executors.newSingleThreadExecutor();
    final ExecutorService realtime=Executors.newSingleThreadExecutor();
    final java.util.concurrent.atomic.AtomicBoolean detecting=new java.util.concurrent.atomic.AtomicBoolean();
    final MovieRoom movie;
    Future<?> job;
    VoiceAudio.Capture capture;
    View meter;
    Stage mascot;
    TextView feedback,detail;
    EditText input;
    int epoch,slot,request,permissionEpoch=-1;
    String owner="";
    short[] last;
    int lastIntent=-1;
    VoiceRoom(Home home){h=home;movie=new MovieRoom(this);}

    void leavePage(){
        epoch++;
        if(capture!=null)capture.stop=true;
        capture=null;player.stop();h.more.stopVoice();
        if(job!=null){job.cancel(true);job=null;}
        movie.pause();mascot=null;input=null;meter=null;last=null;
        feedback=null;detail=null;lastIntent=-1;
    }
    void pause(){
        player.stop();movie.pause();
        if(capture!=null){
            capture.stop=true;capture=null;epoch++;
            if(job!=null)job.cancel(true);
            if(feedback!=null)feedback.setText("已停止录音，回到前台后可重录");
            idleMic();
        }
    }
    void close(){leavePage();realtime.shutdownNow();executor.execute(engine::close);executor.shutdown();}
    void saveState(Bundle out){
        out.putInt("voicePage",h.page);out.putInt("voiceSlot",slot);out.putString("voiceOwner",owner);
        out.putInt("voiceReq",request);movie.saveState(out);
    }
    void restore(Bundle in){
        int p=in.getInt("voicePage");if(p<MAIN)return;
        owner=in.getString("voiceOwner","");request=in.getInt("voiceReq");
        if(!owner.isEmpty()&&!owner.equals(h.book.id)){request=0;return;}
        slot=in.getInt("voiceSlot");
        if(p==FILM)movie.restore(in);else if(p==LIB)library();else if(p==MAIN)open();else audio(p);
    }
    void page(int index,String title,Runnable back){
        h.sheet(index,title,back);owner=h.book.id;
    }
    <T>void run(Callable<T> work,Consumer<T> done,Consumer<String> error){
        final int ticket=++epoch;
        if(job!=null)job.cancel(true);
        job=executor.submit(()->{
            try{
                T value=work.call();
                h.runOnUiThread(()->{if(ticket==epoch&&!h.isDestroyed()){job=null;done.accept(value);}});
            }catch(InterruptedException cancelled){Thread.currentThread().interrupt();}
            catch(Exception|LinkageError|OutOfMemoryError ex){
                android.util.Log.w("PawVoice","Local processing failed: "+ex.getClass().getSimpleName(),ex);
                String message=ex instanceof IOException&&ex.getMessage()!=null&&ex.getMessage().matches(".*[一-龥].*")?ex.getMessage():"处理失败，请换一段录音或视频重试";
                h.runOnUiThread(()->{if(ticket==epoch&&!h.isDestroyed()){job=null;error.accept(message);}});
            }
        });
    }

    void open(){
        page(MAIN,"宠物翻译",h::home);
        hero(176,true);
        entry("mic","我说给它听","说句普通话，听听"+h.book.name()+"的叫声",0xffed6739,0xffffebe0,()->audio(TALK));
        entry("wave","听听它在说什么","实时辨认猫叫、犬吠和嚎叫",0xff257d70,0xffdff6ed,()->audio(LISTEN));
        entry("movie","录像翻译","拍摄或选取视频，生成中文气泡",0xff5268ac,0xffe7edff,movie::open);
        h.item("sound","专属声音库",savedCount()+" / "+LABEL.length+" 个场景已录制",this::library);
        h.note("声音只在本机分析。猫叫和中文配文用于趣味互动，不能准确翻译动物语言。");
    }
    void hero(int height,boolean switchable){
        FrameLayout frame=new FrameLayout(h);
        frame.setBackground(h.round(PALE,23));frame.setClipToOutline(true);
        mascot=Stage.preview(h,h.book,h.book.id);frame.addView(mascot,F,F);
        mascot.pat=switchable?this::choose:()->mascot.play(Motion.PAT);
        if(switchable){
            mascot.setContentDescription("点猫咪切换宠物");
            mascot.play(Motion.HELLO);
            LinearLayout tag=h.box(false);tag.setBackground(h.round(0xfafffffc,17));h.pad(tag,11,0);
            TextView name=h.text(h.book.name(),14,INK,true);name.setSingleLine();name.setMaxWidth(h.px(98));name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            tag.addView(name);h.gap(tag,5);tag.addView(h.mark("down",INK),h.px(14),h.px(14));h.press(tag,this::choose);
            h.place(frame,tag,W,h.px(34),Gravity.TOP|Gravity.LEFT,10,10);
            Mark test=h.icon("sound","试听猫叫",()->{mascot.play(Motion.HELLO);playSlot(0);});
            h.place(frame,test,h.px(39),h.px(39),Gravity.RIGHT|Gravity.BOTTOM,11,10);
        }
        h.add(frame,height,1);
    }
    void choose(){
        String[] ids=h.book.list(),names=new String[ids.length];
        for(int i=0;i<ids.length;i++)names[i]=h.book.prefs.getString(ids[i]+"name","猫咪");
        new AlertDialog.Builder(h).setTitle("选择宠物").setSingleChoiceItems(names,Arrays.asList(ids).indexOf(h.book.id),(d,i)->{
            d.dismiss();h.book.choose(ids[i]);h.sync();open();
        }).setNeutralButton("添加宠物",(d,i)->h.creator.open(this::open)).show();
    }
    void entry(String glyph,String title,String hint,int accent,int tint,Runnable press){
        LinearLayout row=h.box(false);h.pad(row,13,12);row.setBackground(h.round(WHITE,20));
        Mark symbol=h.mark(glyph,accent);h.pad(symbol,11,11);symbol.setBackground(h.round(tint,16));row.addView(symbol,h.px(46),h.px(46));h.gap(row,12);
        LinearLayout body=h.box(true);
        TextView heading=h.text(title,16,INK,true);heading.setGravity(3);body.addView(heading,F,W);h.gap(body,4);
        TextView note=h.text(hint,12,SUB,false);note.setGravity(3);body.addView(note,F,W);
        row.addView(body,new LinearLayout.LayoutParams(0,W,1));row.addView(h.mark("next",FADE),h.px(17),h.px(17));
        h.add(row,W,11);h.press(row,press);
    }
    void line(String title,String hint){
        LinearLayout column=h.box(true);h.pad(column,12,13);column.setBackground(h.round(WHITE,18));
        feedback=h.text(title,17,INK,true);column.addView(feedback,F,W);h.gap(column,5);
        detail=h.text(hint,12.5f,SUB,false);column.addView(detail,F,W);h.add(column,W,10);
    }
    TextView chip(String label,Runnable run){
        TextView v=h.text(label,14,0xffb44821,true);v.setBackground(h.round(PALE,16));h.press(v,run);return v;
    }
    LinearLayout row(){LinearLayout row=h.box(false);h.add(row,44,9);return row;}
    void pair(String a,Runnable one,String b,Runnable two){
        LinearLayout row=row();row.addView(chip(a,one),weight(false,1));h.gap(row,9);
        row.addView(chip(b,two),weight(false,1));
    }

    int savedCount(){int n=0;for(int i=0;i<LABEL.length;i++)if(personal(h.book,i).isFile())n++;return n;}
    void library(){
        page(LIB,"专属声音库",this::open);
        h.subtitle(h.book.name()+"的声音");
        h.note("每个场景可以保存一段叫声。说出对应的话时，会优先播放这只猫的录音。删除后恢复内置声音。");
        for(int i=0;i<LABEL.length;i++){
            int j=i;boolean saved=personal(h.book,j).isFile();
            LinearLayout row=h.tile();Mark play=h.icon("play","试听"+LABEL[i],()->playSlot(j));play.setBackground(h.round(saved?0xffe0f5ea:PALE,22));
            row.addView(play,h.px(41),h.px(41));h.gap(row,11);
            LinearLayout col=h.box(true);
            TextView label=h.text(LABEL[i],15,INK,true);label.setGravity(3);col.addView(label,F,W);h.gap(col,3);
            TextView example=h.text((saved?"专属":"内置")+" · "+SAMPLE[i],12,saved?0xff23735a:SUB,false);example.setGravity(3);col.addView(example,F,W);
            row.addView(col,new LinearLayout.LayoutParams(0,W,1));
            TextView edit=h.text(saved?"管理":"录制",14,RED,true);row.addView(edit,h.px(46),h.px(44));
            h.press(row,()->{slot=j;audio(RECORD);});
        }
    }

    MicView mic;
    TextView commit;
    void audio(int mode){
        boolean talk=mode==TALK,lib=mode==RECORD;
        page(mode,talk?"我说给它听":lib?"录制 · "+LABEL[slot]:"听听它在说什么",lib?this::library:this::open);
        hero(146,false);
        line(talk?"想对"+h.book.name()+"说什么？":lib?"为"+h.book.name()+"录一段叫声":"听听身边的猫咪和狗狗",
            talk?"试着说「快来吃饭啦」":lib?"录好后试听，确认后才会保存":"录音时显示声音类型，结束后生成配文");
        mic=new MicView(h);meter=mic;h.add(mic,62,12);mic.setContentDescription("点按开始录音，再次点按结束，或按住说话");
        mic.setOnClickListener(v->toggle());
        pair("导入音频",this::pickAudio,"重听录音",()->{
            if(capture!=null||job!=null)return;
            if(last==null)h.toast("还没有录音");else play(last);
        });
        if(talk){
            LinearLayout send=row();input=new EditText(h);input.setSingleLine();input.setTextSize(14);input.setHint("也可以打字说");input.setTextColor(INK);input.setHintTextColor(FADE);
            input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(80)});
            input.setBackground(h.round(WHITE,15));h.pad(input,12,0);
            send.addView(input,weight(false,1));h.gap(send,7);
            Runnable submit=()->{
                if(capture!=null||job!=null)return;
                String s=input.getText().toString().trim();
                if(s.isEmpty()){input.requestFocus();h.toast("先说一句或输入文字");return;}
                h.getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(input.getWindowToken(),0);
                respond(s);
            };
            input.setOnEditorActionListener((v,k,e)->{submit.run();return true;});
            send.addView(chip("转猫语",submit),h.px(76),F);
            h.subtitle("点一句试试");
            for(int start:new int[]{1,4}){
                LinearLayout line=row();
                for(int i=start;i<start+3;i++){
                    int j=i;if(i>start)h.gap(line,6);
                    TextView quick=chip(new String[]{"","吃饭啦","我爱你","抱抱","别淘气","晚安","玩球吧"}[j],()->{if(capture==null&&job==null)respond(SAMPLE[j]);});
                    quick.setBackground(h.round(WHITE,15));line.addView(quick,weight(false,1));
                }
            }
            h.note("普通话离线识别，可编辑识别结果。按关键词选择叫声和动作，其他话语用招呼声回应。点上方白色卡片重播。");
            h.press((View)feedback.getParent(),()->{if(lastIntent>=0&&job==null&&capture==null){mascot.play(ACTION[lastIntent]);playSlot(lastIntent);}});
        }else if(lib){
            commit=h.button("保存为「"+LABEL[slot]+"」",true,this::saveCall);
            commit.setEnabled(false);commit.setAlpha(.45f);
            File old=personal(h.book,slot);
            if(old.isFile()){
                h.button("试听已保存的声音",false,()->{if(job==null)playSlot(slot);});
                h.button("删除这段声音",false,()->{if(job==null)h.confirm("删除录音？","此场景将恢复为内置声音。","删除",()->{
                    if(!old.delete())h.toast("删除失败");library();
                });});
            }
            h.note("仅保存清晰、由你选择的声音，最多 8 秒。录音将保存在当前宠物的本地档案中。");
        }else{
            h.subtitle("试听真实猫声");
            pair("短喵",()->demo("bright"),"长喵",()->demo("soft"));
            h.note("本机识别猫叫、呼噜、犬吠和嚎叫等声音。根据类别与节奏生成趣味配文，无法判断宠物的真实想法。");
        }
        idleMic();
    }
    void demo(String name){
        if(job!=null||capture!=null)return;
        try{short[] pcm=builtin(h,name);play(pcm);analyze(pcm);}
        catch(IOException ex){h.toast("示例音频不可用");}
    }
    void playSlot(int i){try{play(sound(h.book,i));}catch(IOException e){h.toast("无法读取录音，请重新录制");}}
    void play(short[] data){
        if(!h.sound()){h.toast("请先打开首页音效");return;}
        try{player.play(data);}catch(RuntimeException ex){player.stop();h.toast("声音播放失败，请检查媒体音量");}
    }
    void respond(String s){
        int i=intent(s);lastIntent=i;
        input.setText(s);input.setSelection(s.length());
        feedback.setText(REPLY[i]);detail.setText(h.book.name()+" · "+(personal(h.book,i).isFile()?"专属录音":"内置猫声")+" · "+LABEL[i]+"   ↻");
        mascot.play(ACTION[i]);playSlot(i);
    }
    void analyze(short[] pcm){
        last=pcm;
        if(!audible(pcm)){error(pcm.length<4000?"声音太短，请再录一次":"声音太轻，请靠近一点再录");return;}
        if(h.page==RECORD){
            idleMic();feedback.setText("录好了，先听听吧");detail.setText(String.format(Locale.CHINA,"%.1f 秒 · 确认后仅用于当前场景",pcm.length/16000f));
            commit.setEnabled(true);commit.setAlpha(1);play(pcm);return;
        }
        busy(h.page==TALK?"正在识别普通话":"正在分辨声音");
        if(h.page==TALK){
            run(()->engine.mandarin(h.getApplicationContext(),pcm),s->{
                idleMic();if(s.isEmpty())error("没听清普通话，请再说一遍");else respond(s);
            },this::error);
        }else{
            run(()->engine.classify(h.getApplicationContext(),pcm),reading->{
                idleMic();int k=reading.main;
                feedback.setText(k==0?TYPES[0]:LINES[k]);
                detail.setText(k==0?LINES[0]:TYPES[k]+" · 趣味解读，仅供娱乐");
                if(k>0)mascot.play(k==4?Motion.PAT:Motion.CHAT);
            },this::error);
        }
    }
    void saveCall(){
        if(job!=null||last==null||!audible(last))return;
        File f=personal(h.book,slot);short[] pcm=last;
        Runnable write=()->{
            try{VoiceAudio.save(f,pcm);library();h.toast("已保存到"+h.book.name()+"的声音库");}
            catch(IOException ex){h.toast("未保存，请检查剩余空间");}
        };
        if(f.isFile())h.confirm("替换已保存的叫声？","只替换当前场景的录音。","替换",write);else write.run();
    }
    void busy(String title){
        mic.state=2;mic.invalidate();feedback.setText(title);detail.setText("本机处理 · 请稍候");
    }
    void error(String msg){
        idleMic();feedback.setText(msg);detail.setText(h.page==TALK?"也可以打字，或点下方例句":"点下方按钮重新录制");
    }
    void idleMic(){
        if(meter==null)return;
        mic.state=0;mic.level=0;mic.invalidate();
        mic.setContentDescription("点击录音，最长 8 秒");
    }
    void resetInput(){
        last=null;lastIntent=-1;player.stop();h.more.stopVoice();
        if(h.page==RECORD){commit.setEnabled(false);commit.setAlpha(.45f);}
    }
    void toggle(){
        if(capture!=null){capture.stop=true;return;}
        if(job!=null)return;
        if(h.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            permissionEpoch=epoch;h.requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},MIC);return;
        }
        startMic();
    }
    void permission(int[] result){
        if(permissionEpoch!=epoch||meter==null)return;
        permissionEpoch=-1;
        if(result.length==0||result[0]!=PackageManager.PERMISSION_GRANTED){
            error("未开启麦克风，可导入音频");
            h.confirm("需要麦克风权限","仅在你录音时使用。可以到系统设置允许，也可以取消并导入音频。","去设置",()->{
                try{h.startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+h.getPackageName())));}catch(Exception ignored){}
            });
        }else startMic();
    }
    void startMic(){
        resetInput();
        VoiceAudio.Capture take=new VoiceAudio.Capture();capture=take;
        mic.state=1;mic.setContentDescription("结束录音");mic.invalidate();
        mic.elapsed=0;mic.level=0;
        feedback.setText(h.page==TALK?"我在听…":"正在听宠物的声音…");detail.setText("再次点按结束 · 最长 8 秒");
        Consumer<short[]> preview=h.page==LISTEN?window->{
            if(take.stop||!detecting.compareAndSet(false,true))return;
            realtime.execute(()->{
                try{
                    int k=engine.detect(h.getApplicationContext(),window,true).main;
                    h.runOnUiThread(()->{
                        if(capture==take&&k>0){feedback.setText("听到了"+(k<=3?"喵声":TYPES[k]));detail.setText("实时识别 · 停止录音后查看配文");}
                    });
                }catch(Exception|LinkageError ignored){}finally{detecting.set(false);}
            });
        }:null;
        run(()->take.record(8,preview),data->{capture=null;analyze(data);},s->{capture=null;error(s);});
        meter.post(new Runnable(){public void run(){
            if(capture!=take||meter==null)return;
            mic.level=take.level;mic.elapsed=take.samples/16000f;mic.invalidate();
            meter.postDelayed(this,55);
        }});
    }
    void pickAudio(){
        if(job!=null)return;
        launch(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*").addCategory(Intent.CATEGORY_OPENABLE)
            .putExtra(Intent.EXTRA_LOCAL_ONLY,true),PICK);
    }
    void launch(Intent intent,int req){
        request=req;
        try{h.startActivityForResult(intent,req);}
        catch(Exception e){request=0;h.toast("无法打开系统应用，请尝试导入本地文件");}
    }
    void result(int req,int code,Intent i){
        if(req!=request||!owner.equals(h.book.id)||h.page<MAIN)return;
        request=0;
        Uri uri=code==Activity.RESULT_OK&&i!=null?i.getData():null;
        if(uri!=null&&!"content".equals(uri.getScheme()))uri=null;
        if(req==PICK){
            if(uri==null||meter==null)return;
            Uri selected=uri;resetInput();busy("正在读取前 8 秒");
            run(()->VoiceAudio.decode(h,selected,8),this::analyze,this::error);
        }else movie.result(req,code,uri);
    }

    final class MicView extends View {
        final Paint p=new Paint(3);
        final Path sound=Mark.parse("mic");
        int state,level;float elapsed;long down;
        MicView(Context c){super(c);setFocusable(true);}
        public boolean onTouchEvent(MotionEvent e){
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    down=e.getEventTime();if(state==0)performClick();else if(state==1){toggle();down=0;}return true;
                case MotionEvent.ACTION_UP:
                    if(down>0&&e.getEventTime()-down>410&&capture!=null)capture.stop=true;
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    if(capture!=null)capture.stop=true;return true;
            }
            return true;
        }
        protected void onDraw(Canvas c){
            float w=getWidth(),y=getHeight()/2f;
            p.setStyle(Paint.Style.FILL);p.setColor(state==1?0xffdb5348:state==2?0xff947a6c:RED);c.drawRoundRect(0,0,w,y*2,h.px(22),h.px(22),p);
            p.setColor(WHITE);p.setStrokeWidth(h.px(2));p.setStrokeCap(Paint.Cap.ROUND);
            if(state==1)c.drawRoundRect(h.px(22),y-h.px(7),h.px(36),y+h.px(7),h.px(3),h.px(3),p);
            else{c.save();c.translate(h.px(19),y-h.px(12));c.scale(h.density,h.density);p.setStrokeWidth(2);p.setStyle(Paint.Style.STROKE);c.drawPath(sound,p);c.restore();p.setStrokeWidth(h.px(2));}
            p.setStyle(Paint.Style.FILL);p.setTextSize(h.px(15));p.setFakeBoldText(true);
            String s=state==1?String.format(Locale.CHINA,"结束录音  %.1f s",elapsed):state==2?"正在处理…":"点按或按住录音";
            c.drawText(s,h.px(53),y-(p.ascent()+p.descent())/2,p);
            float amp=state==1?Math.min(1,(float)Math.sqrt(level/12000f)):.55f;
            for(int i=0;i<13;i++){
                float a=h.px(2+amp*(8+7*(float)Math.sin(i*1.8+elapsed*13)));
                float x=w-h.px(20+i*4);if(x>h.px(189))c.drawLine(x,y-a,x,y+a,p);
            }
        }
    }
}
