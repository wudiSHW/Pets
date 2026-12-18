package studio.pawpal.offline;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.provider.Settings;
import android.os.*;
import android.widget.*;
import android.appwidget.*;

final class Desktop {
    final Home h;Runnable pending;boolean granting;
    Desktop(Home h){this.h=h;}
    void open(){
        h.sheet(3,"桌面陪伴",h::home);
        Book b=h.book;
        Stage preview=new Stage(h,b,true,null);
        preview.setBackground(h.round(0xffffebd9,25));
        h.add(preview,128,5);
        h.button(Companion.live==null?"开启悬浮桌宠":"隐藏桌宠",true,()->{
            if(Companion.live!=null){h.stopService(new Intent(h,Companion.class));h.base.postDelayed(()->{if(h.page==3)open();},250);}
            else enable();
        });
        h.note("轻触回应，拖动换位置，长按隐藏。开启后会显示常驻通知，系统勿扰时自动休眠。");
        slider("尺寸","size",62,176,105," dp");
        slider("不透明度","opacity",22,100,95,"%");
        h.toggle("触摸穿透","打开后可操作下方应用，透明度上限 75%。",b.prefs.getBoolean("through",false),on->{
            b.prefs.edit().putBoolean("through",on).apply();if(Companion.live!=null)Companion.live.adjust();
        });
        h.subtitle("更多陪伴方式");
        h.item("desktop","添加桌面小组件","查看状态，轻点「喂一口」互动",()->{
            AppWidgetManager mgr=AppWidgetManager.getInstance(h);
            if(!mgr.isRequestPinAppWidgetSupported()||!mgr.requestPinAppWidget(new ComponentName(h,PawWidget.class),null,null))
                h.toast("请长按桌面，在小组件中查找「爪伴」");
        });
        h.toggle("锁屏状态","通过通知显示宠物图像、名字和状态。实际显示取决于系统隐私设置。",b.prefs.getBoolean("lock",false),on->{
            Runnable change=()->{b.prefs.edit().putBoolean("lock",on).apply();PawWidget.lock(h);h.sync();};
            if(on)permission(change);else change.run();
        });
        h.subtitle("喝水与活动提醒");
        h.tabs(new String[]{"关闭","30 分钟","每整点"},b.prefs.getInt("remind",0)/30,i->{
            if(i==0)PawWidget.schedule(h,0);else permission(()->PawWidget.schedule(h,i*30));
        });
        h.note("每天 8–22 时提醒，睡眠和勿扰时静默。系统省电策略可能导致延迟。重启手机后请重新开启提醒及桌宠。");
        h.item("star","系统通知设置","控制锁屏可见性与声音",()->{
            try{h.startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,h.getPackageName()));}
            catch(Exception err){h.toast("请前往系统设置查看应用通知");}
        });
    }
    void slider(String title,String key,int min,int max,int initial,String unit){
        int value=h.book.prefs.getInt(key,initial);
        TextView t=h.note(title+"    "+value+unit);
        SeekBar seek=new SeekBar(h);seek.setContentDescription(title);seek.setMin(min);seek.setMax(max);seek.setProgress(value);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int n,boolean user){
                h.book.prefs.edit().putInt(key,n).apply();t.setText(title+"    "+n+unit);
                if(Companion.live!=null)Companion.live.adjust();
            }
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
        });h.add(seek,36,2);
    }
    void permission(Runnable action){
        if(PawWidget.manager(h).areNotificationsEnabled()){action.run();return;}
        if(Build.VERSION.SDK_INT>=33){
            pending=action;
            h.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},60);
        }else{h.toast("请先在系统设置中开启通知");open();}
    }
    void granted(){
        if(PawWidget.manager(h).areNotificationsEnabled()&&pending!=null)pending.run();
        else h.toast("通知未开启，仍可使用应用内陪伴");
        pending=null;if(h.page==3)open();
    }
    void enable(){
        if(!Settings.canDrawOverlays(h)){
            try{
                granting=true;h.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+h.getPackageName())));
                h.toast("请找到「爪伴」，允许显示在其他应用上层");
            }catch(Exception e){granting=false;h.toast("设备不支持悬浮窗，可使用桌面小组件");}
        }else{
            try{h.startForegroundService(new Intent(h,Companion.class));}
            catch(Exception e){h.toast("无法开启，请检查后台运行设置");}
            h.base.postDelayed(()->{if(h.page==3)open();},350);
        }
    }
    void resume(){
        if(h.page!=3)return;
        if(granting&&Settings.canDrawOverlays(h))enable();else open();
        granting=false;
    }
}
