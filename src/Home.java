package studio.pawpal.offline;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.net.Uri;
import java.util.*;

public final class Home extends Kit {
    Stage stage;
    LinearLayout stats;
    final TextView[] amounts=new TextView[4];
    final View[] bars=new View[4],remainders=new View[4];
    final Runnable publishStatus=this::sync;
    Mark speaker;
    TextView bubble,bond,rest;
    Creator creator;
    Studio studio;
    More more;
    Desktop desktop;
    VoiceRoom voices;
    ToneGenerator tone;
    int panel;
    boolean started;
    final Random random=new Random();
    final Runnable refresh=new Runnable(){
        public void run(){
            if(page==0&&stage!=null){
                book=new Book(Home.this);
                if(!current.equals(book.id))home();else{
                    meters();
                    if(stage.motion==3&&!book.flag("rest"))stage.play(7);
                }
            }
            if(started)base.postDelayed(this,30000);
        }
    };
    String current="";
    public void onCreate(Bundle saved){
        super.onCreate(saved);
        creator=new Creator(this);studio=new Studio(this);desktop=new Desktop(this);more=new More(this);
        voices=new VoiceRoom(this);
        home();
        if(saved!=null&&saved.getBoolean("creating"))creator.open();
        if(saved!=null)voices.restore(saved);
        route(getIntent());
    }
    void route(Intent i){
        if("feed".equals(i.getAction())){
            i.setAction(null);home();act(0);
        }
    }
    protected void onNewIntent(Intent i){super.onNewIntent(i);route(i);}
    protected void onResume(){
        super.onResume();started=true;refresh.run();
        if(desktop!=null)desktop.resume();
        if(more!=null)more.nfcResume();
    }
    protected void onPause(){
        if(voices!=null)voices.pause();
        started=false;base.removeCallbacks(refresh);
        if(more!=null)more.nfcPause();
        super.onPause();
    }
    protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);out.putBoolean("creating",page==2);voices.saveState(out);
    }
    protected void onDestroy(){
        base.removeCallbacks(publishStatus);
        if(voices!=null)voices.close();
        if(studio!=null&&studio.rendering!=null)studio.rendering.interrupt();
        if(tone!=null)tone.release();if(more!=null)more.release();super.onDestroy();
    }
    protected void onActivityResult(int req,int code,Intent result){
        super.onActivityResult(req,code,result);
        if(req>=VoiceRoom.PICK)voices.result(req,code,result);
        else if(req<=3)creator.result(req,code,result);else studio.result(req,code,result);
    }
    public void onRequestPermissionsResult(int req,String[] names,int[] granted){
        super.onRequestPermissionsResult(req,names,granted);
        if(req==60)desktop.granted();
        if(req==VoiceRoom.MIC)voices.permission(granted);
    }
    @Override void clear(int index,Runnable back){
        if(voices!=null&&page>=VoiceRoom.MAIN)voices.leavePage();
        super.clear(index,back);
    }
    void sync(){
        PawWidget.update(this);
        Companion.refresh(this);
    }
    void home(){
        book=new Book(this);clear(0,null);current=book.id;
        if(studio!=null){studio.pending=null;studio.scene=null;}
        sync();
        int units=(int)(getResources().getDisplayMetrics().heightPixels/density);
        panel=Math.min(292,Math.max(201,(int)(units*.346f)));
        boolean compact=panel<240;
        FrameLayout scene=new FrameLayout(this);
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(F,F);
        p.bottomMargin=px(panel-32);
        base.addView(scene,p);
        stage=new Stage(this,book,false,null);
        scene.addView(stage,F,F);
        stage.pat=()->act(book.flag("rest")?7:4);
        stage.walk=()->act(5);
        LinearLayout toolbar=box(false);
        place(scene,toolbar,F,px(54),Gravity.TOP,0,compact?8:14);pad(toolbar,16,0);
        LinearLayout card=box(false);card.setBackground(round(0xf8fffefa,32));card.setPadding(px(4),0,px(12),0);
        ImageView head=pic(stage.frames[0]);head.setBackground(round(0xffffdfb9,30));head.setClipToOutline(true);head.setScaleType(ImageView.ScaleType.CENTER_CROP);
        card.addView(head,px(41),px(41));gap(card,8);
        LinearLayout names=box(true);names.setGravity(3|16);LinearLayout who=box(false);
        TextView title=text(book.name(),17,INK,true);title.setSingleLine();title.setMaxWidth(px(95));title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        who.addView(title);gap(who,4);who.addView(mark("down",INK),px(13),px(13));
        names.addView(who,W,W);gap(names,1);
        LinearLayout points=box(false);points.addView(mark("heart",0xfffc7266),px(13),px(13));gap(points,3);
        bond=text("",11,0xffb75738,true);points.addView(bond);
        names.addView(points,W,W);card.addView(names,W,F);press(card,more::pets);
        toolbar.addView(card,W,px(49));toolbar.addView(new Space(this),weight(false,1));
        speaker=icon(sound()?"sound":"mute","音效",()->{
            boolean on=!sound();book.prefs.edit().putBoolean("sound",on).apply();
            speaker.type=on?"sound":"mute";speaker.invalidate();chime(1);toast(on?"音效已开启":"已静音");
            if(!on)more.stopVoice();
        });
        toolbar.addView(speaker,px(43),px(43));gap(toolbar,10);
        toolbar.addView(icon("camera","拍照创作",studio::capture),px(43),px(43));
        FrameLayout talk=new FrameLayout(this);
        View tip=new View(this);tip.setBackground(round(WHITE,3));tip.setRotation(45);
        place(talk,tip,px(14),px(14),Gravity.BOTTOM|1,0,3);
        LinearLayout words=box(false);words.setBackground(round(WHITE,23));pad(words,15,0);
        bubble=text("",compact?13:15,INK,true);bubble.setMaxWidth(px(222));bubble.setSingleLine();bubble.setEllipsize(android.text.TextUtils.TruncateAt.END);
        words.addView(bubble);gap(words,6);words.addView(mark("chat",RED),px(17),px(17));press(words,more::chat);
        place(talk,words,W,px(compact?34:40),Gravity.TOP|1,0,0);
        place(scene,talk,W,px(compact?42:48),Gravity.TOP|1,0,compact?73:91);
        scene.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            int h=b-t;
            int top=Math.max(px(compact?65:78),(int)((h*.856f-Math.min((r-l)*.73f,h*.55f)-talk.getHeight()+px(compact?54:73))*.5f));
            talk.setTranslationY(top-talk.getTop());
        });
        say(book.flag("rest")?"呼噜… 让我再睡一会儿":book.needs()[0]<35?"肚子咕噜咕噜啦":new String[]{"你回来啦，抱抱我吧！","今天也要一起玩呀！","我给你留了个位置。"}[book.trait()]);
        LinearLayout deck=box(true);GradientDrawable shape=round(0xfffffdfa,30);
        float a=px(30);shape.setCornerRadii(new float[]{a,a,a,a,0,0,0,0});deck.setBackground(shape);
        place(base,deck,F,px(panel),Gravity.BOTTOM,0,0);
        stats=box(false);deck.addView(stats,F,px(compact?59:72));
        LinearLayout actions=box(false);pad(actions,10,0);
        deck.addView(actions,weight(true,1));
        for(int i=0;i<4;i++){
            final int index=i;
            LinearLayout block=box(true);actions.addView(block,weight(false,1));
            ImageView toy=pic(stage.objects[i]);block.addView(toy,px(compact?50:63),px(compact?50:63));
            TextView name=text(Book.ACTS[i],compact?13:15,INK,true);if(i==3)rest=name;
            gap(block,3);block.addView(name);
            press(block,()->{toy.animate().scaleX(1.14f).scaleY(1.14f).setDuration(110).withEndAction(()->toy.animate().scaleX(1).scaleY(1).setDuration(150)).start();act(index==3&&book.flag("rest")?7:index);});
        }
        gap(deck,compact?5:12);
        View rule=new View(this);rule.setBackgroundColor(LINE);deck.addView(rule,F,px(1));
        LinearLayout nav=box(false);pad(nav,6,0);nav.setBackgroundColor(WHITE);deck.addView(nav,F,px(compact?65:76));
        String[] glyph={"paw","album","wave","desktop","me"},tabs={"陪伴","影集","宠物翻译","桌宠","我的"};
        Runnable[] open={()->act(6),studio::gallery,voices::open,desktop::open,more::profile};
        for(int i=0;i<5;i++){
            LinearLayout tab=box(true);nav.addView(tab,weight(false,1));boolean create=i==2;
            int color=i==0||create?RED:SUB;
            Mark m=mark(glyph[i],create?WHITE:color);
            int d=px(create?(compact?34:40):24);
            if(create){m.setBackground(round(RED,24));pad(m,5,5);m.setElevation(px(3));}
            tab.addView(m,d,d);gap(tab,create?2:5);
            tab.addView(text(tabs[i],11.5f,color,i==0||create));press(tab,open[i]);
        }
        meters();
    }
    void meters(){
        bond.setText("Lv."+book.level()+"  ·  "+book.days()+" 天");
        rest.setText(book.flag("rest")?"叫醒":"睡觉");
        int[] values=book.needs();
        if(stats.getChildCount()==4){
            for(int i=0;i<4;i++){
                amounts[i].setText(Integer.toString(values[i]));
                ((LinearLayout.LayoutParams)bars[i].getLayoutParams()).weight=values[i];
                ((LinearLayout.LayoutParams)remainders[i].getLayoutParams()).weight=100-values[i];
                bars[i].requestLayout();
            }
            return;
        }
        pad(stats,13,0);
        int[] colors={0xffff9937,0xffff6e77,0xff54b7ef,0xff48b797};
        String[] marks={"food","smile","clean","heart"};
        for(int i=0;i<4;i++){
            LinearLayout col=box(true);pad(col,7,0);stats.addView(col,weight(false,1));
            LinearLayout row=box(false);
            row.addView(mark(marks[i],colors[i]),px(15),px(15));gap(row,3);
            row.addView(text(Book.NEEDS[i],12,SUB,false));row.addView(new Space(this),weight(false,1));
            amounts[i]=text(""+values[i],12,INK,true);
            row.addView(amounts[i]);
            col.addView(row,F,px(21));gap(col,6);
            LinearLayout meter=box(false);meter.setBackground(round(colors[i]&0xffffff|0x29000000,6));
            View progress=new View(this);progress.setBackground(round(colors[i],6));meter.addView(progress,weight(false,values[i]));
            bars[i]=progress;remainders[i]=new Space(this);
            meter.addView(remainders[i],weight(false,100-values[i]));col.addView(meter,F,px(6));
        }
        press(stats,more::profile);
    }
    boolean sound(){return book.prefs.getBoolean("sound",true);}
    void chime(int i){
        if(!sound()||Book.quiet(this)||getSystemService(AudioManager.class).getRingerMode()!=AudioManager.RINGER_MODE_NORMAL)return;
        try{
            if(tone==null)tone=new ToneGenerator(AudioManager.STREAM_MUSIC,22);
            tone.startTone(i==3?ToneGenerator.TONE_PROP_ACK:ToneGenerator.TONE_PROP_BEEP2,115);
        }catch(RuntimeException ignored){}
    }
    void say(String s){bubble.setText(s);bubble.setAlpha(0);bubble.animate().alpha(1).setDuration(170).start();}
    void act(int i){
        if(page!=0)home();
        int lv=book.level();book.care(i);stage.play(i);
        String[][] lines={{"咔嚓咔嚓，真香！","谢谢你开饭啦！"},{"球球往哪儿跑！","我来接住它！"},{"香喷喷的，快闻闻！","好多小泡泡呀！"},
          {"晚安，梦里见…"},{"再摸摸我的头嘛～","好舒服呀！","最喜欢你了！"},{"走，一起去散步！"},{"嗨，我在这儿！"},{"睡饱啦，早安！"},{"我在听哦。"},{"转个圈给你看！"}};
        say(lines[i][random.nextInt(lines[i].length)]);chime(i);meters();
        base.removeCallbacks(publishStatus);base.postDelayed(publishStatus,120);
        if(lv<book.level())toast("亲密度升到了 Lv."+book.level());
    }
}
