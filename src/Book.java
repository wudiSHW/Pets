package studio.pawpal.offline;
import android.content.*;
import android.graphics.*;
import android.app.NotificationManager;
import java.io.*;
import java.util.*;

final class Book {
    static final String SAMPLE="sample";
    static final String[] TRAITS={"黏人","活泼","高冷"};
    static final String[] NEEDS={"饱腹","心情","清洁","健康"};
    static final String[] ACTS={"喂食","玩耍","洗澡","睡觉","摸头","散步","招手","起床","聊天","打滚"};
    final Context ctx;
    final SharedPreferences prefs;
    String id;
    Book(Context c){
        ctx=c.getApplicationContext();
        prefs=ctx.getSharedPreferences("pawbook",0);
        id=prefs.getString("chosen",SAMPLE);
        if(!prefs.contains(SAMPLE+"name"))init(SAMPLE,"奶盖",1,0);
    }
    void init(String key,String name,int trait,int count){
        long now=System.currentTimeMillis();
        prefs.edit().putString(key+"name",name).putLong(key+"born",now).putInt(key+"trait",trait)
            .putInt(key+"count",count).putString("list",prefs.getString("list","")+key+",").apply();
    }
    String[] list(){return prefs.getString("list","sample,").split(",");}
    void choose(String key){id=key;prefs.edit().putString("chosen",key).apply();}
    String name(){return prefs.getString(id+"name","奶盖");}
    int trait(){return get("trait",1);}
    int get(String field,int def){return prefs.getInt(id+field,def);}
    boolean flag(String key){return prefs.getBoolean(id+key,false);}
    int days(){return (int)Math.max(1,(System.currentTimeMillis()-prefs.getLong(id+"born",System.currentTimeMillis()))/86400000+1);}
    int level(){return 1+get("points",0)/20;}
    int[] needs(){
        int[] vals={86,96,90,98};
        double hours=Math.max(0,(System.currentTimeMillis()-prefs.getLong(id+"last",prefs.getLong(id+"born",System.currentTimeMillis())))/3600000.0);
        double[] rates={2.2,1.4,1,0.4};
        for(int i=0;i<4;i++){
            int previous=get("n"+i,vals[i]);
            vals[i]=(int)Math.round(Math.max(10,previous-hours*rates[i]*(flag("rest")?.4:1)));
        }
        if(flag("memo"))vals[3]=100;
        return vals;
    }
    String state(){
        int[] n=needs();
        return flag("rest")?"正在打盹":n[0]<35?"想吃点东西":n[2]<35?"想洗澡啦":n[1]<50?"想和你玩":"心情很好";
    }
    void care(int act){
        long now=System.currentTimeMillis();
        if(now-prefs.getLong(id+"last",0)<650 && act!=3 && act!=7&&!flag("rest"))return;
        int[] n=needs();
        if(act==0){n[0]+=24;n[1]+=3;n[3]+=2;}
        if(act==1||act==5||act==9){n[0]-=3;n[1]+=15;n[2]-=4;n[3]+=3;}
        if(act==2){n[2]+=35;n[1]+=3;n[3]+=3;}
        if(act==3)n[3]+=9;
        if(act==4||act==6||act==8)n[1]+=5;
        SharedPreferences.Editor e=prefs.edit().putLong(id+"last",now).putBoolean(id+"rest",act==3)
           .putInt(id+"points",get("points",0)+1).putInt(id+"action",act).putInt(id+"a"+act,get("a"+act,0)+1);
        for(int i=0;i<4;i++)e.putInt(id+"n"+i,Math.max(10,Math.min(100,n[i])));
        e.apply();
    }
    File path(String key,int slot){return new File(ctx.getFilesDir(),key+"_"+slot+".png");}
    void delete(){
        if(SAMPLE.equals(id))return;
        SharedPreferences.Editor edit=prefs.edit();
        for(String key:prefs.getAll().keySet())if(key.startsWith(id))edit.remove(key);
        File[] files=ctx.getFilesDir().listFiles();
        if(files!=null)for(File f:files)if(f.getName().startsWith(id+"_"))f.delete();
        edit.putString("list",prefs.getString("list","").replace(id+",","")).apply();
        choose(SAMPLE);
    }
    static boolean quiet(Context c){
        int filter=c.getSystemService(NotificationManager.class).getCurrentInterruptionFilter();
        return filter!=NotificationManager.INTERRUPTION_FILTER_ALL && filter!=NotificationManager.INTERRUPTION_FILTER_UNKNOWN;
    }
    static void store(Bitmap bmp,File file)throws IOException{
        try(OutputStream out=new BufferedOutputStream(new FileOutputStream(file))){
            if(!bmp.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException();
        }catch(IOException ex){file.delete();throw ex;}
    }
}
