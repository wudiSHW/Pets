package studio.pawpal.offline;

import android.content.pm.ActivityInfo;
import android.os.*;
import android.view.*;
import android.app.AlertDialog;
import java.util.*;
import java.security.*;
import java.nio.charset.StandardCharsets;

/** Lives with Visit across orientation changes. Rendering is deliberately stateless. */
final class Match {
    static final int INTRO=0,SELECT=1,SHOW=2,WIN=3,OUT=4;
    final Visit v;
    final java.util.function.Consumer<String> transport;
    final Handler timer=new Handler(Looper.getMainLooper());
    final Random rng=new SecureRandom();
    final int mine,other;
    Duel d;
    Arena arena;
    View lounge;
    String key="",localHash,remoteHash,secret,early;
    String[] names=new String[2];
    int phase,selected,discard,near,school,energy,lockNear,bot;
    long start,flip;
    boolean sender,revealed,accepted;
    final int[] beforeHp=new int[2],beforeShield=new int[2],beforeQi=new int[2];
    StringBuilder log=new StringBuilder();
    String report="";
    Match(Visit v){this(v,v::send);}
    Match(Visit v,java.util.function.Consumer<String> transport){
        this.transport=transport;
        this.v=v;mine=v.local;other=1-mine;
        for(int i=0;i<2;i++)names[i]=Parlor.shortName(v.room.pets[i].name);
        if(names[0].equals(names[1])){names[0]+="·主";names[1]+="·客";}
    }
    static String stamps(Book b){
        StringBuilder t=new StringBuilder();
        for(int i=0;i<3;i++)t.append(Duel.SCHOOL[i]).append(" ").append(b.get("seal"+i,0)).append("  ");
        return t.toString();
    }
    boolean busy(){return !key.isEmpty();}
    long now(){return SystemClock.elapsedRealtime();}
    void send(String msg){transport.accept("wu2 "+key+" "+msg);}
    int school(){
        int breed=Kitten.SILVER.id.equals(v.book.id)?1:Kitten.CLOUD.id.equals(v.book.id)?2:0;
        return (breed+v.book.trait()+2)%3;
    }
    void setup(String token,boolean initiator){
        key=token;sender=initiator;near=v.room.distance;
        school=school();accepted=initiator;
        energy=Math.min(4,1+v.book.needs()[1]/45+(near==2||v.me.mood==0?1:0));
        report="";log.setLength(0);early=null;d=null;
        timer.postDelayed(()->{if(arena==null&&token.equals(key)){quit();v.toast("邀战超时，请双方使用 1.5.1 版");}},20000);
    }
    void invite(){
        if(busy()||v.turn>=0){v.toast("请先完成当前互动");return;}
        int s=school();
        v.prompt("双宠论武  ·  "+Duel.SCHOOL[s],"血量归零才分胜负，不限回合。每轮 10 秒，超时自动出牌。选中卡牌后锁定，每局可重抽一张。\n\n攻克身，身克护，护克攻。克制伤害翻倍，护体按段抵挡。越靠近，回气越快。\n\n双方都能一击制胜时，先出手者胜。"+(v.demo?"\n试玩不累计印章。":""),v.demo?"进入擂台":"发出战帖",()->{
            if(v.turn>=0||busy())return;
            setup(UUID.randomUUID().toString(),true);
            if(v.demo)deal((school+1+rng.nextInt(2))%3,3);
            else{
                send("invite");
                v.prompt("战帖已送达","等待朋友应战…","撤回战帖",this::quit,this::quit);
            }
        },()->{});
    }
    void deal(int s,int q){
        int a=mine==0?school:s,b=mine==1?school:s;
        int x=mine==0?energy:q,y=mine==1?energy:q;
        String cards=Duel.deal(rng,a,b);
        d=new Duel(cards,a,b,x,y);
        send("deal "+cards+" "+a+" "+b+" "+x+" "+y);
        open();
    }
    int num(String value){return Integer.parseInt(value);}
    void message(String[] t){
        if(t.length<3)return;
        String id=UUID.fromString(t[1]).toString(),op=t[2];
        if(op.equals("invite")){
            if(busy()||v.turn>=0){v.send("wu2 "+id+" stop");return;}
            setup(id,false);
            v.prompt("收到"+names[other]+"的战帖","血量归零才分胜负，不限回合。每轮 10 秒，超时自动出牌。攻克身，身克护，护克攻。每局可重抽一张。\n\n应战后将转入横屏，当前门派为"+Duel.SCHOOL[school]+"。","应战",()->{accepted=true;send("accept "+school+" "+energy);},this::quit);
            return;
        }
        if(!key.equals(id))return;
        if(op.equals("stop")){close();v.toast("本次切磋已结束");return;}
        if(d==null){
            if(sender&&op.equals("accept"))deal(num(t[3]),num(t[4]));
            else if(!sender&&accepted&&op.equals("deal")){
                d=new Duel(t[3],num(t[4]),num(t[5]),num(t[6]),num(t[7]));
                if(d.p[mine].school!=school||d.p[mine].qi!=energy){quit();return;}
                open();
            }
            return;
        }
        if(!op.equals("lock")&&!op.equals("open")||num(t[3])!=d.round||d.winning>=0)return;
        if(op.equals("lock")){
            if(phase!=SELECT){early=t[4];return;}
            if(remoteHash==null)remoteHash=t[4];
            reveal();
        }else if(phase==SELECT&&revealed&&remoteHash.equals(hash(t[4]))){
            String[] c=t[4].split(",");
            int redraw=num(c[0]),slot=num(c[1]),dist=num(c[2]);
            if(redraw!=-1)d.p[other].redraw(redraw,d.round);
            settle(slot,mine==0?lockNear:dist);
        }
    }
    void open(){
        timer.removeCallbacksAndMessages(null);v.dismiss();
        ViewGroup root=v.findViewById(android.R.id.content);
        lounge=root.getChildAt(0);
        arena=new Arena(this);
        root.addView(arena,new ViewGroup.LayoutParams(-1,-1));
        phase=INTRO;start=now();
        timer.postDelayed(()->{
            lounge.setVisibility(View.INVISIBLE);
            v.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        },420);
        timer.postDelayed(this::select,1550);
    }
    void select(){
        phase=SELECT;start=flip=now();discard=-1;
        selected=d.p[mine].playable(d.round);
        localHash=null;remoteHash=early;early=null;revealed=false;
        if(v.demo){
            Duel.Pet b=d.p[other];bot=b.playable(d.round);
            for(int i=0;i<4;i++)if(b.legal(i,d.round)&&rng.nextBoolean())bot=i;
        }
        timer.postDelayed(this::lock,10000);
        timer.postDelayed(()->{quit();v.toast("未收到对方出牌，已回到客厅");},19000);
    }
    void redraw(){
        if(phase!=SELECT||localHash!=null)return;
        Duel.Pet a=d.p[mine];
        if(a.redrawn){v.toast("本局已经重抽过了");return;}
        discard=selected;a.redraw(discard,d.round);flip=now();
    }
    String hash(String s){
        try{
            byte[] data=(key+"|"+d.round+"|"+s).getBytes(StandardCharsets.UTF_8);
            return android.util.Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(data),2);
        }catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    void lock(){
        if(phase!=SELECT||localHash!=null)return;
        if(!d.p[mine].legal(selected,d.round))selected=d.p[mine].playable(d.round);
        lockNear=near;
        if(v.demo){settle(bot,near);return;}
        secret=discard+","+selected+","+lockNear+","+UUID.randomUUID();
        localHash=hash(secret);send("lock "+d.round+" "+localHash);reveal();
    }
    void reveal(){
        if(localHash==null||remoteHash==null||revealed)return;
        revealed=true;send("open "+d.round+" "+secret);
    }
    void settle(int remote,int dist){
        timer.removeCallbacksAndMessages(null);
        phase=SHOW;start=now();
        int round=d.round;
        for(int i=0;i<2;i++){
            beforeHp[i]=d.p[i].hp;beforeShield[i]=d.p[i].shield;beforeQi[i]=d.p[i].qi;
        }
        d.resolve(mine==0?selected:remote,mine==0?remote:selected,dist);
        log.append("\n第 ").append(round).append(" 回  ").append(Duel.NAME[d.used[0]]).append(" 对 ").append(Duel.NAME[d.used[1]])
            .append("   ").append(d.p[0].hp).append(" ∶ ").append(d.p[1].hp);
        if(round>10)log.delete(0,log.indexOf("\n",1));
        if(d.winning>=0)reward();
        timer.postDelayed(()->{
            if(d.winning<0)select();
            else{
                phase=WIN;start=now();
                v.room.actors[d.winning].play(Motion.HELLO);
                v.room.actors[1-d.winning].play(Motion.SHY);
                timer.postDelayed(this::close,2800);
            }
        },2550);
    }
    void reward(){
        int w=d.winning;
        String title=mine==w?"擂台得胜":"惜败江湖";
        String move=Duel.NAME[d.finishingCard];
        String seal=Duel.SCHOOL[d.p[w].school];
        String story="第 "+d.round+" 回合，"+names[w]+"以「"+move+"」击败"+names[1-w]+"。"+(d.round>10?"\n最近 10 回合":"");
        if(!v.demo&&mine==w){
            String pref="seal"+school;
            v.book.prefs.edit().putInt(v.book.id+pref,v.book.get(pref,0)+1).apply();
        }
        report=title+"  ·  "+(v.demo?"试玩":mine==w?seal+"印章 +1":"下次再战")+"\n"+story+log;
        v.battle+=(v.battle.isEmpty()?"":"\n")+report;
        if(v.battle.length()>1400)v.battle=report;
        v.journal(false);
    }
    void quit(){if(!busy())return;send("stop");close();}
    void close(){
        timer.removeCallbacksAndMessages(null);v.dismiss();
        if(arena==null){detach();return;}
        phase=OUT;start=now();
        timer.postDelayed(()->v.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT),380);
        timer.postDelayed(()->{
            detach();
            if(!report.isEmpty()&&!v.ended)v.dialog=new AlertDialog.Builder(v).setTitle("双宠论武 · 战报")
                .setMessage(report+"\n\n回家后可分享见闻卡。").setPositiveButton("回到客厅",null).show();
        },1050);
    }
    void detach(){
        timer.removeCallbacksAndMessages(null);key="";
        if(arena!=null){
            ((ViewGroup)arena.getParent()).removeView(arena);arena=null;
            lounge.setVisibility(View.VISIBLE);
            v.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            v.previous=-1;
            for(Stage stage:v.room.actors)stage.play(Motion.CHAT);
        }
    }
}
