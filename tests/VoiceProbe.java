package studio.pawpal.offline;

import android.app.*;
import android.content.*;
import android.os.*;
import java.io.*;
import java.util.*;

/** Emulator-only probe packaged separately from the application. */
public final class VoiceProbe extends Instrumentation {
    @Override public void onCreate(Bundle args){super.onCreate(args);start();}
    short[] clip(String asset)throws Exception{
        try(InputStream in=getContext().getAssets().open(asset+".raw")){return VoiceAudio.unpack(CatTalk.read(in));}
    }
    public void onStart(){
        Bundle out=new Bundle();CatTalk engine=new CatTalk();Context target=getTargetContext();
        try{
            for(String key:new String[]{"bright","soft","purr","bark","howl","mandarin","quiet"}){
                short[] data=key.equals("quiet")?new short[32000]:key.matches("bright|soft|purr")?CatTalk.builtin(target,key):clip(key);
                int main=engine.classify(target,data).main;
                int live=0;
                for(int end=15600;end<=Math.max(data.length,15600);end+=4000){
                    int detected=engine.detect(target,Arrays.copyOfRange(data,Math.max(0,end-19600),end),true).main;
                    if(detected!=0)live=detected;
                }
                out.putString(key,"clip "+CatTalk.TYPES[main]+" / live "+CatTalk.TYPES[live]);
            }
            short[] window=Arrays.copyOf(CatTalk.builtin(target,"bright"),19600);
            long[] times=new long[40];
            for(int i=0;i<times.length;i++){
                long tick=System.nanoTime();engine.detect(target,window,true);times[i]=(System.nanoTime()-tick)/1000;
            }
            Arrays.sort(times);
            out.putString("warm_us","median "+times[20]+" p95 "+times[37]);
            String phrase=engine.mandarin(target,clip("mandarin"));
            out.putString("asr",phrase+" / "+CatTalk.LABEL[CatTalk.intent(phrase)]);
            for(int i=0;i<CatTalk.SAMPLE.length;i++)if(CatTalk.intent(CatTalk.SAMPLE[i])!=i)throw new AssertionError(i);
            out.putString("intent","7/7");
            engine.close();finish(Activity.RESULT_OK,out);
        }catch(Throwable ex){out.putString("error",android.util.Log.getStackTraceString(ex));finish(Activity.RESULT_CANCELED,out);}
    }
}
