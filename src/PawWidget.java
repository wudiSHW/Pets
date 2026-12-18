package studio.pawpal.offline;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.widget.RemoteViews;
import android.os.*;

public final class PawWidget extends AppWidgetProvider {
    static PendingIntent launch(Context ctx,boolean feed){
        Intent intent=new Intent(ctx,Home.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if(feed)intent.setAction("feed");
        return PendingIntent.getActivity(ctx,feed?1:0,intent,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    public void onUpdate(Context ctx,AppWidgetManager m,int[] ids){update(ctx);}
    static void update(Context c){
        AppWidgetManager mgr=AppWidgetManager.getInstance(c);
        ComponentName key=new ComponentName(c,PawWidget.class);
        int[] ids=mgr.getAppWidgetIds(key);
        if(ids.length==0)return;
        Book b=new Book(c);RemoteViews tile=new RemoteViews(c.getPackageName(),R.layout.tile);
        tile.setImageViewBitmap(R.id.pet,Art.thumb(c,b));
        tile.setTextViewText(R.id.who,b.name()+"  Lv."+b.level());
        tile.setTextViewText(R.id.state,b.state());
        tile.setOnClickPendingIntent(R.id.tile,launch(c,false));tile.setOnClickPendingIntent(R.id.feed,launch(c,true));
        mgr.updateAppWidget(ids,tile);
    }
    static NotificationManager manager(Context ctx){
        NotificationManager m=ctx.getSystemService(NotificationManager.class);
        NotificationChannel channel=new NotificationChannel("pet","陪伴状态",NotificationManager.IMPORTANCE_LOW);
        channel.setShowBadge(false);channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        m.createNotificationChannel(channel);return m;
    }
    static Notification notice(Context c,Book b,boolean overlay){
        boolean lock=b.prefs.getBoolean("lock",false);
        Notification.Builder n=new Notification.Builder(c,"pet").setContentIntent(launch(c,false))
            .setContentTitle(b.name()+"   ·   Lv."+b.level()).setSmallIcon(R.drawable.notice)
            .setContentText(b.state()+"   饱腹 "+b.needs()[0]+"   心情 "+b.needs()[1])
            .setOngoing(true).setShowWhen(false).setOnlyAlertOnce(true).setColor(Kit.RED)
            .setLargeIcon(Art.thumb(c,b)).setVisibility(lock?Notification.VISIBILITY_PUBLIC:Notification.VISIBILITY_SECRET);
        if(overlay){
            PendingIntent stop=PendingIntent.getService(c,42,new Intent(c,Companion.class).setAction("hide"),PendingIntent.FLAG_IMMUTABLE);
            n.addAction(new Notification.Action.Builder(null,"隐藏桌宠",stop).build());
        }
        if(Build.VERSION.SDK_INT>=31)n.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        return n.build();
    }
    static void lock(Context c){
        NotificationManager m=manager(c);Book b=new Book(c);
        if(b.prefs.getBoolean("lock",false)&&Companion.live==null&&m.areNotificationsEnabled())m.notify(18,notice(c,b,false));
        else m.cancel(18);
    }
    static void schedule(Context c,int minutes){
        AlarmManager m=c.getSystemService(AlarmManager.class);
        PendingIntent timer=PendingIntent.getBroadcast(c,33,new Intent(c,PawWidget.class).setAction("break"),PendingIntent.FLAG_IMMUTABLE);
        m.cancel(timer);
        new Book(c).prefs.edit().putInt("remind",minutes).apply();
        if(minutes==0){manager(c).cancel(24);return;}
        long delta=minutes*60000L,first=System.currentTimeMillis()+delta;
        if(minutes==60)first=first/3600000L*3600000L;
        m.setInexactRepeating(AlarmManager.RTC,first,delta,timer);
    }
    public void onReceive(Context c,Intent i){
        if(!"break".equals(i.getAction())){super.onReceive(c,i);return;}
        Book b=new Book(c);NotificationManager m=manager(c);
        int hour=java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        if(Book.quiet(c)||b.flag("rest")||!m.areNotificationsEnabled()||hour<8||hour>=22)return;
        m.createNotificationChannel(new NotificationChannel("breaks","休息提醒",NotificationManager.IMPORTANCE_DEFAULT));
        m.notify(24,new Notification.Builder(c,"breaks").setSmallIcon(R.drawable.notice).setContentIntent(launch(c,false))
            .setContentTitle(b.name()+" 想陪你歇一会儿").setContentText("喝口水，起身活动一下吧。").setAutoCancel(true).build());
    }
}
