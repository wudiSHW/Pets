package studio.pawpal.offline;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import java.util.*;
import java.io.*;

/** Standalone instrumentation, never included in the release. Exercises the post-link handlers. */
public final class VisitProbe extends Instrumentation {
    public void onCreate(Bundle b){super.onCreate(b);start();}
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    public void onStart(){
        Bundle report=new Bundle();
        try{
            Context ctx=getTargetContext();
            Book temp=new Book(ctx);
            String owner=temp.id;
            temp.id=UUID.randomUUID().toString();
            Guest g;
            File file=temp.path(temp.id,0);
            try{
                Book.store(Art.face(ctx,temp,Kitten.CLOUD.id,0,1),file);
                g=Guest.make(temp,"photo",false);
            }finally{file.delete();}
            g.name="测试访客";g.mood=1;
            Guest other=Guest.read(g.header(),g.bytes);
            check(other.image.sameAs(g.image)&&other.name.equals(g.name),"guest codec");
            try{Guest.read(g.header(),new byte[3]);throw new AssertionError("bad image");}catch(IOException expected){}
            report.putInt("webp",g.bytes.length);
            Visit v=(Visit)startActivitySync(new Intent(ctx,Visit.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            runOnMainSync(()->{
                try{
                    v.sense.setChecked(false);v.history="probe"+UUID.randomUUID();
                    v.me=Guest.make(v.book,Kitten.SILVER.id,false);
                    v.me.mood=0;v.transferred=true;v.host=true;
                    v.receive(g.header(),g.bytes);
                    check(v.room!=null&&v.room.pets[1].custom(),"transfer");
                    v.receive("do hug",null);v.receive("do hug",null);
                    check(v.room.distance==2&&v.greetings==1,"repeated contact");
                    v.receive("do play",null);v.decide("time 1 600",0);
                    v.receive("do time 1 800",null);
                    check(v.turn==-1&&!v.winner.isEmpty(),"score");
                    Bitmap host=v.room.picture();
                    Guest a=v.me;v.me=v.friend;v.friend=a;v.host=false;v.enter();
                    v.receive("event move 2",null);
                    check(host.sameAs(v.room.picture()),"photo mismatch");
                    report.putString("snapshot",host.getWidth()+"x"+host.getHeight()+" identical");
                    v.receive("bye",null);
                    check(v.ended&&v.book.prefs.getString(v.history,"").contains("已经安全回家"),"return");
                    check(owner.equals(new Book(ctx).id),"owner changed");
                    report.putString("guest","ok");
                }catch(Throwable ex){report.putString("error",android.util.Log.getStackTraceString(ex));}
                finally{v.book.prefs.edit().remove(v.history).apply();v.finish();}
            });
            finish(report.containsKey("error")?0:-1,report);
        }catch(Throwable ex){report.putString("error",android.util.Log.getStackTraceString(ex));finish(0,report);}
    }
}
