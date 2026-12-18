package studio.pawpal.offline;
import android.app.*;
import android.content.*;
import android.os.*;
import java.util.*;
import java.util.concurrent.*;

public final class DuelProbe extends Instrumentation {
    final Bundle out=new Bundle();
    final Match[] pair=new Match[2];
    Visit v;
    final CountDownLatch done=new CountDownLatch(1);
    final Handler main=new Handler(Looper.getMainLooper());
    String temp=UUID.randomUUID().toString();
    public void onCreate(Bundle args){super.onCreate(args);start();}
    void check(boolean ok,String stage){if(!ok)throw new AssertionError(stage);}
    void relay(int to,String line){
        main.postDelayed(()->{
            try{pair[to].message(line.split(" "));}
            catch(Throwable t){fail(t);}
        },25);
    }
    void fail(Throwable t){out.putString("error",android.util.Log.getStackTraceString(t));done.countDown();}
    void checkRound(int round){
        try{
            Match a=pair[0],b=pair[1];
            check(a.phase==Match.SELECT&&b.phase==Match.SELECT,"select "+round);
            check(a.d.round==round&&b.d.round==round,"round");
            if(round==1){a.selected=3;a.redraw();}
            if(round==2){b.selected=3;b.redraw();}
            a.near=(round-1)%3;
            // Exercise the former limit, the original deck boundary and a decisive fifth round.
            for(Match m:pair){
                for(Duel.Pet pet:m.d.p)pet.hand[0]=round<=4?15:1;
                m.selected=0;
                if(round==5)m.d.p[1].hp=1;
            }
            if(round%2==0){b.lock();a.lock();}else{a.lock();b.lock();}
            main.postDelayed(()->{
                try{
                    check(a.phase==Match.SHOW&&b.phase==Match.SHOW,"show "+round);
                    for(int i=0;i<2;i++){
                        Duel.Pet x=a.d.p[i],y=b.d.p[i];
                        check(x.hp==y.hp&&x.qi==y.qi&&x.shield==y.shield&&Arrays.equals(x.hand,y.hand),"desync");
                    }
                    if(round<5)main.postDelayed(()->checkRound(round+1),2440);
                    else{
                        check(a.d.winning==b.d.winning&&a.d.winning>=0,"winner");
                        check(a.report.contains("得胜")!=b.report.contains("得胜"),"cards");
                        check(v.book.get("seal0",0)+v.book.get("seal1",0)+v.book.get("seal2",0)==1,"stamp");
                        out.putString("match","five rounds, two redraws, mirrored state, one stamp PASS");
                        done.countDown();
                    }
                }catch(Throwable t){fail(t);}
            },720);
        }catch(Throwable t){fail(t);}
    }
    public void onStart(){
        try{
            v=(Visit)startActivitySync(new Intent(getTargetContext(),Visit.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            runOnMainSync(()->{
                try{
                    v.book.id=temp;v.history=temp+"history";v.demo=v.host=true;
                    v.me=Guest.make(v.book,Kitten.SILVER.id,false);v.friend=Guest.make(v.book,Kitten.CLOUD.id,false);
                    v.enter();v.demo=false;
                    v.local=0;Match a=pair[0]=new Match(v,msg->relay(1,msg));
                    v.local=1;Match b=pair[1]=new Match(v,msg->relay(0,msg));
                    v.local=0;v.match=a;
                    String key=UUID.randomUUID().toString();
                    b.setup(key,true);a.setup(key,false);a.accepted=true;
                    a.send("accept "+a.school+" "+a.energy);
                    main.postDelayed(()->checkRound(1),3000);
                }catch(Throwable t){fail(t);}
            });
            check(done.await(32,TimeUnit.SECONDS),"timeout");
        }catch(Throwable t){fail(t);}
        finally{
            if(v!=null)runOnMainSync(()->{
                for(Match m:pair)if(m!=null)m.detach();
                SharedPreferences.Editor editor=v.book.prefs.edit();
                for(String s:v.book.prefs.getAll().keySet())if(s.startsWith(temp))editor.remove(s);
                editor.apply();v.ended=true;v.finish();
            });
            finish(out.containsKey("error")?0:-1,out);
        }
    }
}
