package studio.pawpal.offline;
import android.app.*;
import android.content.*;
import android.os.*;
import android.graphics.*;
import android.view.*;
import android.provider.Settings;

public final class Companion extends Service {
    static Companion live;
    WindowManager wm;
    WindowManager.LayoutParams layout;
    Stage pet;
    Book b;
    Handler handler=new Handler(Looper.getMainLooper());
    static void refresh(Context c){
        if(live!=null)live.show();else if(new Book(c).prefs.getBoolean("lock",false))PawWidget.lock(c);
    }
    public IBinder onBind(Intent i){return null;}
    public void onCreate(){
        super.onCreate();
        wm=getSystemService(WindowManager.class);
        b=new Book(this);live=this;
        PawWidget.manager(this).cancel(18);
        startForeground(17,PawWidget.notice(this,b,true));
        handler.postDelayed(check,5000);
    }
    public int onStartCommand(Intent i,int flags,int id){
        if(i!=null&&"hide".equals(i.getAction()))stopSelf();else show();
        return START_NOT_STICKY;
    }
    Runnable check=new Runnable(){
        public void run(){
            if(!Settings.canDrawOverlays(Companion.this)){stopSelf();return;}
            if(pet!=null){
                boolean quiet=Book.quiet(Companion.this)||!getSystemService(PowerManager.class).isInteractive();
                if(quiet!=pet.silent){pet.silent=quiet;pet.invalidate();}
            }
            handler.postDelayed(this,5000);
        }
    };
    int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
    void bound(){
        android.util.DisplayMetrics metrics=getResources().getDisplayMetrics();
        layout.x=Math.max(0,Math.min(layout.x,metrics.widthPixels-layout.width));
        layout.y=Math.max(0,Math.min(layout.y,metrics.heightPixels-layout.height-dp(66)));
    }
    void adjust(){
        boolean through=b.prefs.getBoolean("through",false);
        layout.width=layout.height=dp(b.prefs.getInt("size",105));
        layout.alpha=Math.min(through?.75f:1f,b.prefs.getInt("opacity",95)*.01f);
        layout.flags=WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|
            (through?WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE:0);
        bound();if(pet.isAttachedToWindow())wm.updateViewLayout(pet,layout);
    }
    void show(){
        if(!Settings.canDrawOverlays(this)){stopSelf();return;}
        b=new Book(this);
        if(pet!=null&&pet.b.id.equals(b.id)&&pet.isAttachedToWindow()
            &&pet.calibration.equals(b.prefs.getString(b.id+"eyes",""))){
            pet.accessory=b.get("dress",0);
            if(b.flag("rest"))pet.play(Motion.SLEEP);
            else if(pet.motion==Motion.SLEEP)pet.play(Motion.WAKE);
            else if(System.currentTimeMillis()-b.prefs.getLong(b.id+"last",0)<450)
                pet.play(b.get("action",-1));
            PawWidget.manager(this).notify(17,PawWidget.notice(this,b,true));
            return;
        }
        if(pet!=null)wm.removeViewImmediate(pet);
        pet=new Stage(this,b,true,null);pet.silent=Book.quiet(this);
        layout=new WindowManager.LayoutParams();
        layout.type=WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        layout.format=PixelFormat.TRANSLUCENT;layout.gravity=Gravity.TOP|Gravity.LEFT;
        layout.x=b.prefs.getInt("x",dp(240));layout.y=b.prefs.getInt("y",dp(185));
        adjust();
        pet.setOnTouchListener(new View.OnTouchListener(){
            float x,y;int ox,oy;
            public boolean onTouch(View v,MotionEvent e){
                if(e.getAction()==0){x=e.getRawX();y=e.getRawY();ox=layout.x;oy=layout.y;}
                float dx=e.getRawX()-x,dy=e.getRawY()-y;
                if(e.getAction()==2){
                    layout.x=ox+Math.round(dx);layout.y=oy+Math.round(dy);bound();wm.updateViewLayout(v,layout);
                }else if(e.getAction()==1){
                    if(Math.hypot(dx,dy)<dp(9)){
                        if(e.getEventTime()-e.getDownTime()>600){stopSelf();return true;}
                        if(!pet.silent){
                            int act=b.flag("rest")?7:4;b.care(act);pet.play(act);PawWidget.update(Companion.this);
                            PawWidget.manager(Companion.this).notify(17,PawWidget.notice(Companion.this,b,true));
                        }
                    }
                    b.prefs.edit().putInt("x",layout.x).putInt("y",layout.y).apply();
                }
                return true;
            }
        });
        try{wm.addView(pet,layout);PawWidget.manager(this).notify(17,PawWidget.notice(this,b,true));}
        catch(RuntimeException error){stopSelf();}
    }
    public void onConfigurationChanged(android.content.res.Configuration cfg){
        super.onConfigurationChanged(cfg);if(pet!=null)adjust();
    }
    public void onDestroy(){
        handler.removeCallbacks(check);if(pet!=null&&pet.isAttachedToWindow())wm.removeViewImmediate(pet);
        live=null;stopForeground(true);PawWidget.lock(this);super.onDestroy();
    }
}
