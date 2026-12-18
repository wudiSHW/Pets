package studio.pawpal.offline;
import android.app.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import android.nfc.*;
import android.speech.tts.*;
import android.util.Base64;
import java.util.*;
import org.json.JSONArray;
import static studio.pawpal.offline.Kit.*;

final class More {
    Home h;
    TextToSpeech voice;
    boolean ready;
    NfcAdapter nfc;
    More(Home home){h=home;nfc=NfcAdapter.getDefaultAdapter(h);}
    void profile(){
        h.sheet(4,"我的陪伴",h::home);
        Book b=h.book;
        LinearLayout top=h.tile();
        top.addView(h.pic(Art.face(h,b,b.id,0,2)),h.px(85),h.px(88));
        LinearLayout meta=h.box(true);h.gap(top,10);
        meta.addView(h.text(b.name()+"  ·  "+Book.TRAITS[b.trait()],17,INK,true));
        h.gap(meta,6);meta.addView(h.text("相伴 "+b.days()+" 天   亲密度 Lv."+b.level(),13,RED,true));
        h.gap(meta,3);meta.addView(h.text("再互动 "+(20-b.get("points",0)%20)+" 次升级",12,SUB,false));
        top.addView(meta,new LinearLayout.LayoutParams(0,-2,1));h.press(top,this::edit);
        h.note("累计喂食 "+b.get("a0",0)+" 次，玩耍 "+b.get("a1",0)+" 次，摸头 "+b.get("a4",0)+" 次。");
        h.item("heart","蓝牙串门","武侠决斗、双宠合影与见闻卡",()->h.startActivity(new Intent(h,Visit.class)));
        h.item("paw","我的宠物 · "+b.list().length+" 只","切换、添加和管理宠物",this::pets);
        h.item("me","宠物档案","修改昵称、性格、纪念模式或删除",this::edit);
        if(!Book.SAMPLE.equals(b.id)&&Kitten.find(b.id)==null)h.item("smile","眨眼设置","标记双眼，摸头或入睡时自然闭眼",()->{
            String key=b.id+"eyes";
            Eyes.setup(h,Art.face(h,b,b.id,0,1),b.prefs.getString(key,""),this::profile,setting->{
                b.prefs.edit().putString(key,setting).apply();
                h.home();if(!setting.isEmpty())h.stage.play(b.flag("rest")?Motion.SLEEP:Motion.PAT);
            });
        });
        h.item("chat","说说话","本地回应与离线语音",this::chat);
        h.item("wave","专属声音库","为当前宠物录制不同场景的声音",()->h.voices.library());
        h.item("star","装扮和动作","场景、配饰、招手、散步与打滚",this::looks);
        h.item("heart","纪念卡","留住在一起的时光",h.studio::memory);
        h.item("desktop","NFC 碰一碰","在应用内轻触标签切换宠物",this::tag);
        h.item("sun","关于与隐私","离线处理、存储位置及删除方式",this::privacy);
    }
    void privacy(){
        h.sheet(5,"关于爪伴",this::profile);
        h.subtitle("爪伴 1.5.1  ·  Android 离线版");
        h.note("串门会向双方确认的蓝牙设备发送昵称和选定形象，可选分享透明小图。对方可截图。见闻卡和关系保存在本机，导出合影由各自管理。");
        h.note("无需注册，应用没有互联网权限。原照片由你选取，仅读入内存处理。相机临时文件处理后清理。保存后的抠图、状态、文字、标签关联和影集保留在应用私有目录，直到你删除或卸载。");
        h.subtitle("管理自己的数据");
        h.note("在宠物档案中删除单只宠物及其数据。聊天和影集也可以单独删除。导出到手机其他目录的作品需自行管理。开启锁屏通知会让旁人看到宠物和状态，随时可以关闭。");
        h.note("预置角色和场景使用 AI 制作。自定义形象采用 U²-NetP 做前景分割，以本地动作和照片合成展示。主体可能包含其他动物或人，请只使用有权使用的照片。");
        h.note("文字回复来自本地规则。语音需系统安装离线中文音色。NFC 只关联标签编号，无需写入标签，不能用于真伪核验。");
        h.note("宠物翻译仅供娱乐。普通话由 Vosk 在本机识别，YAMNet 检测声音类型，字幕为趣味配文。麦克风仅在主动录音时使用。专属录音保存在宠物档案中，可在声音库删除。视频由系统相机拍摄，相机可能在相册另存原片。");
        h.note("内置猫声来自 Wikimedia Commons。Meow.ogg 由 Dan Crosby 录制，CC BY-SA 3.0。Felis silvestris catus.ogg 由 Jeanot 录制，CC BY-SA 2.5。Purring cat.oga 由 Mysid 录制，公有领域。音频已转换格式并调整播放节奏。详细来源见安装包内 assets/voice。");
        h.note("U²-Net · Apache 2.0  /  ONNX Runtime 1.20 · MIT。许可与第三方声明随安装包保存于 assets。");
    }
    void pets(){
        h.sheet(6,"我的宠物",h::home);
        Book b=h.book;
        h.button("添加宠物",true,()->h.creator.open(this::pets));
        for(String id:b.list()){
            LinearLayout l=h.tile();
            l.addView(h.pic(Art.face(h,b,id,0,4)),h.px(63),h.px(68));
            h.gap(l,10);
            TextView name=h.text(b.prefs.getString(id+"name","")+(id.equals(Book.SAMPLE)?" · 示例":""),16,INK,true);
            name.setGravity(3|16);l.addView(name,weight(false,1));
            l.addView(h.text(id.equals(b.id)?"陪伴中":"切换",14,RED,true));h.gap(l,5);
            h.press(l,()->{b.choose(id);h.home();});
        }
        h.button("编辑当前档案",false,this::edit);
    }
    void edit(){
        h.sheet(7,"宠物档案",this::profile);Book b=h.book;
        h.add(h.pic(Art.face(h,b,b.id,0,2)),132,7);
        h.subtitle("名字与性格");EditText name=h.input("宠物名字",b.name(),8);
        int[] type={b.trait()};h.tabs(Book.TRAITS,type[0],i->type[0]=i);
        boolean[] memo={b.flag("memo")};
        h.toggle("纪念模式","健康值始终满格，让温柔的记忆长久留在这里。",memo[0],v->memo[0]=v);
        h.button("保存档案",true,()->{
            String label=name.getText().toString().trim();if(label.isEmpty()){h.toast("名字不能为空");return;}
            b.prefs.edit().putString(b.id+"name",label).putInt(b.id+"trait",type[0]).putBoolean(b.id+"memo",memo[0]).apply();h.home();
        });
        if(!b.id.equals(Book.SAMPLE)){
            h.button("删除这只宠物",false,()->h.confirm("删除 "+b.name()+"？","将清除它的形象、状态、对话和应用内影集，此操作无法撤销。","确认删除",()->{
                b.delete();Art.cache.evictAll();h.home();
            }));
        }else h.note("奶盖是内置示例。在首页点头像，再点「添加宠物」，可以选择猫咪或导入自己的照片。");
    }
    void looks(){
        h.sheet(8,"装扮和动作",this::profile);Book b=h.book;
        Stage sample=Stage.preview(h,b,b.id);
        sample.setBackground(h.round(WHITE,24));sample.setClipToOutline(true);h.add(sample,220,5);
        h.subtitle("背景");
        h.tabs(new String[]{"暖阳","夕照","星夜","晴蓝","蜜桃"},sample.style,i->{sample.style=i;sample.invalidate();});
        h.subtitle("配饰");
        h.tabs(new String[]{"原样","小皇冠","蝴蝶结"},sample.accessory,i->{sample.accessory=i;sample.invalidate();});
        Runnable save=()->b.prefs.edit().putInt(b.id+"room",sample.style).putInt(b.id+"dress",sample.accessory).apply();
        h.button("保存装扮",true,()->{save.run();h.home();});
        h.subtitle("带着新装回家表演");
        for(int a:new int[]{6,5,9})h.item("star",Book.ACTS[a],"",()->{save.run();h.home();h.act(a);});
    }
    String reply(Book b,String msg){
        String line;
        if(msg.matches(".*(累|难过|烦|伤心|哭|焦虑|失眠).*"))line="我把小爪子放在你手心，我们就这样坐一会儿吧。";
        else if(msg.matches(".*(饿|吃|饭|喂).*"))line=b.needs()[0]<60?"有点饿了，给我来一口吧。":"肚子圆滚滚的，已经吃饱了。";
        else if(msg.matches(".*(多久|几天|认识).*"))line="这是我们一起度过的第 "+b.days()+" 天。";
        else if(msg.matches(".*(玩|球|散步).*"))line="我们已经玩了 "+b.get("a1",0)+" 次球。今天还想再来一次！";
        else if(msg.matches(".*(名字|是谁).*"))line="我是"+b.name()+"，你的小搭档。";
        else if(msg.matches(".*(想你|爱你|喜欢|抱抱).*"))line="那就靠近一点，让我蹭蹭你。";
        else if(msg.matches(".*(晚安|睡).*"))line="把今天的烦恼放在门外吧。晚安。";
        else if(msg.matches(".*(记得|上次|刚才).*"))line="我记得你给我喂过 "+b.get("a0",0)+" 次饭，还摸过我 "+b.get("a4",0)+" 次。";
        else{
            String[] lines={"耳朵竖好啦，今天有什么想告诉我的？","我给你留了窗边最暖的位置。","陪我看看窗外吧，好像有只小鸟飞过去了。","你说话的时候，我的尾巴就停不下来。"};
            line=lines[b.get("a8",0)%lines.length];
        }
        return new String[]{"贴贴！","嘿嘿，","嗯… "}[b.trait()]+line;
    }
    void chat(){
        h.sheet(9,"和"+h.book.name()+"说说话",h::home);Book b=h.book;
        h.note("离线短句回应 · 可以问我「认识多久了」，或聊聊今天的心情。");
        h.toggle("朗读回复","使用本机离线中文音色，遵循音效开关。",b.prefs.getBoolean("voice",false),on->{
            b.prefs.edit().putBoolean("voice",on).apply();if(on)speak("你好，我是"+b.name());else stopVoice();
        });
        JSONArray rows;
        try{rows=new JSONArray(b.prefs.getString(b.id+"chat","[]"));}catch(Exception e){rows=new JSONArray();}
        final JSONArray log=rows;
        EditText input=h.input("想说点什么？","",100);
        Runnable send=()->{
            String msg=input.getText().toString().trim();if(msg.isEmpty())return;
            String response=reply(b,msg);log.put(msg).put(response);while(log.length()>60)log.remove(0);
            b.prefs.edit().putString(b.id+"chat",log.toString()).apply();b.care(8);h.sync();speak(response);chat();
        };
        input.setOnEditorActionListener((t,i,e)->{send.run();return true;});h.button("发送",true,send);
        if(rows.length()==0)h.note("还没有聊天记录。最近 30 轮对话只保留在本机。");
        for(int i=rows.length()-2;i>=0;i-=2){
            TextView msg=h.text("我　"+rows.optString(i),14,INK,false);msg.setGravity(5|16);h.pad(msg,12,8);h.add(msg,W,10);
            TextView res=h.text(b.name()+"　"+rows.optString(i+1),15,INK,false);res.setGravity(3|16);res.setBackground(h.round(WHITE,17));h.pad(res,15,13);h.add(res,W,3);
        }
        if(rows.length()>0)h.button("清空聊天记录",false,()->h.confirm("清空记录？","仅清空当前宠物的对话。","清空",()->{b.prefs.edit().remove(b.id+"chat").apply();chat();}));
    }
    void speak(String text){
        if(!h.book.prefs.getBoolean("voice",false)||!h.sound()||Book.quiet(h))return;
        if(voice==null){
            voice=new TextToSpeech(h,status->h.runOnUiThread(()->{
                if(voice==null)return;
                if(status==TextToSpeech.SUCCESS&&voice.getVoices()!=null)for(Voice v:voice.getVoices()){
                    if(!v.isNetworkConnectionRequired()&&"zh".equals(v.getLocale().getLanguage())&&voice.setVoice(v)==TextToSpeech.SUCCESS){ready=true;break;}
                }
                if(ready)speak(text);else h.toast("未找到本机离线中文音色");
            }));
        }else if(ready)voice.speak(text,TextToSpeech.QUEUE_FLUSH,null,"pet");
        else h.toast("本机离线中文语音未就绪");
    }
    void stopVoice(){if(voice!=null)voice.stop();}
    void release(){if(voice!=null){voice.shutdown();voice=null;}}
    boolean binding=false;
    void tag(){
        h.sheet(10,"NFC 碰一碰",()->{nfcPause();profile();});
        if(nfc==null||!nfc.isEnabled()){h.note("设备没有 NFC 或尚未启用。仍可通过首页头像切换宠物。");return;}
        h.add(h.pic(Art.face(h,h.book,h.book.id,0,2)),130,5);
        h.note("将已绑定的标签贴近手机背面，即可在本页切换宠物。只在本机保存关联，不修改实体标签。");
        h.button("绑定当前宠物",true,()->{binding=true;h.toast("请将标签靠近手机");});
        h.button("清除当前绑定",false,()->{binding=false;h.book.prefs.edit().remove(h.book.id+"tag").apply();h.toast("已清除");});nfcResume();
    }
    void nfcPause(){if(nfc!=null&&h.page==10)nfc.disableReaderMode(h);binding=false;}
    void nfcResume(){
        if(nfc==null||h.page!=10||!nfc.isEnabled())return;
        nfc.enableReaderMode(h,tag->h.runOnUiThread(()->{
            if(h.page!=10||tag.getId()==null||tag.getId().length==0)return;
            String code=Base64.encodeToString(tag.getId(),Base64.NO_WRAP);
            Book b=h.book;
            if(binding){
                for(String id:b.list())if(code.equals(b.prefs.getString(id+"tag",null)))b.prefs.edit().remove(id+"tag").apply();
                b.prefs.edit().putString(b.id+"tag",code).apply();binding=false;h.toast("已绑定 "+b.name());return;
            }
            for(String id:b.list())if(code.equals(b.prefs.getString(id+"tag",null))){nfcPause();b.choose(id);h.home();return;}
            h.toast("这个标签还未绑定");
        }),NfcAdapter.FLAG_READER_NFC_A|NfcAdapter.FLAG_READER_NFC_B|NfcAdapter.FLAG_READER_NFC_F|NfcAdapter.FLAG_READER_NFC_V|NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK,null);
    }
}
