package studio.pawpal.offline;

import android.content.Context;
import java.io.*;
import java.util.*;
import java.nio.*;
import java.util.zip.*;
import org.json.JSONObject;
import org.tensorflow.lite.Interpreter;
import org.vosk.Model;
import org.vosk.Recognizer;

/** Offline sound event detection and a separate, deliberately playful caption layer. */
final class CatTalk {
    static final int RATE=16000;
    static final String[] LABEL={"打招呼","开饭","喜欢你","抱抱","别淘气","晚安","一起玩"};
    static final String[] SAMPLE={"你好呀","快来吃饭啦","我爱你","过来抱抱","不许调皮","晚安","一起玩球吧"};
    static final int[] ACTION={Motion.HELLO,Motion.FEED,Motion.PAT,Motion.CUDDLE,Motion.SHY,Motion.SLEEP,Motion.PLAY};
    static final String[] REPLY={"喵～ 我在听呢","喵喵！开饭啦","呼噜呼噜，喜欢你","喵呜，来贴贴","喵？我乖乖坐好","呼噜… 晚安啦","喵喵！追上你啦"};
    static int intent(String raw){
        String s=raw.replaceAll("[\\p{P}\\s]+","");
        if(s.matches(".*(不许|不要|别|不行|调皮|淘气|下来|不可以).*"))return 4;
        if(s.matches(".*(晚安|睡|困|休息|早些歇).*"))return 5;
        if(s.matches(".*(饭|吃|饿|粮|罐头|开餐|零食|鱼干|小鱼|喂你).*"))return 1;
        if(s.matches(".*(抱|贴贴|蹭|摸摸|亲亲|过来).*"))return 3;
        if(s.matches(".*(爱|喜欢|想你|想我|乖|可爱|宝贝|好看|漂亮).*"))return 2;
        if(s.matches(".*(玩|球|散步|跑|跳|出去|来追).*"))return 6;
        return 0;
    }
    static final String[] TYPES={"没有听清宠物叫声","轻短的喵声","连续的喵声","拖长的喵声","呼噜声","嘶叫声","较强的长叫","犬吠声","嚎叫声","狗狗呜咽声","低吼声"};
    static final String[] LINES={"请靠近宠物，在安静时再试试","你来啦，看看我呀","喵喵，能过来陪我吗？","我有事想告诉你呀","呼噜呼噜，想再待一会儿","给我一点空间好吗？","我在这儿，听见了吗？","汪汪！快看这边","嗷呜～有人回应我吗？","呜，陪我一会儿吧","我想先静一静"};
    static final class Cue {
        final int kind;
        final long start,end;
        Cue(int kind,long start,long end){this.kind=kind;this.start=start;this.end=end;}
    }
    static final class Reading {
        final List<Cue> cues=new ArrayList<>();
        int main;
        int at(long us){
            for(Cue q:cues)if(us>=q.start&&us<q.end)return q.kind;
            return 0;
        }
    }
    // Voice library samples are 16 kHz mono PCM in the private per-pet namespace.
    static File personal(Book book,int slot){return new File(book.ctx.getFilesDir(),book.id+"_call"+slot+".pcm");}
    static short[] builtin(Context c,String name)throws IOException{
        try(InputStream in=c.getAssets().open("voice/"+name+".pcm")){
            return VoiceAudio.unpack(read(in));
        }
    }
    static byte[] read(InputStream in)throws IOException{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] block=new byte[32768];int n;
        while((n=in.read(block))!=-1)bytes.write(block,0,n);
        return bytes.toByteArray();
    }
    static short[] sound(Book book,int slot)throws IOException{
        File file=personal(book,slot);
        if(file.isFile())try(InputStream in=new FileInputStream(file)){return VoiceAudio.unpack(read(in));}
        boolean fluffy=book.id.equals(Kitten.CLOUD.id);
        boolean purr=slot==2||slot==5;
        boolean bright=book.id.equals(Kitten.SILVER.id)||!fluffy&&(book.trait()==1);
        short[] src=builtin(book.ctx,purr?"purr":bright?"bright":"soft");
        float speed=new float[]{1,1.13f,1,.92f,1.24f,.84f,1.19f}[slot]*(fluffy?.95f:1.028f);
        int len=(int)(src.length/speed);
        if(slot==4)len=Math.min(len,7000);
        if(slot==5)len=Math.min(len,33500);
        int times=slot==1||slot==6?2:1,space=slot==6?3400:1650;
        short[] result=new short[len*times+(times-1)*space];
        for(int t=0;t<times;t++)for(int i=0;i<len;i++){
            double pos=i*speed*(t==0?1:.94f);
            int j=Math.min((int)pos,src.length-2);
            double value=src[j]+(src[j+1]-src[j])*(pos-j);
            double fade=Math.min(1,Math.min(i,len-1-i)/280.0);
            double gain=purr?(slot==5?.53:.83):bright?1.85:.79;
            result[t*(len+space)+i]=(short)Math.max(-32000,Math.min(32000,value*gain*fade));
        }
        return result;
    }
    static boolean audible(short[] pcm){
        if(pcm.length<4000)return false;
        int hits=0;
        for(short x:pcm)if(Math.abs((int)x)>150&&++hits>=90)return true;
        return false;
    }

    private Model model;
    private Interpreter net;
    private ByteBuffer modelData;
    synchronized void close(){
        if(model!=null){model.close();model=null;}
        if(net!=null){net.close();net=null;modelData=null;}
    }
    private static File unpackModel(Context c)throws Exception{
        File root=new File(c.getNoBackupFilesDir(),"cn022");
        File marker=new File(root,"complete");
        if(marker.isFile())return root;
        String path=root.getCanonicalPath()+File.separator;
        byte[] block=new byte[65536];
        try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(c.getAssets().open("voice/mandarin.zip")))){
            ZipEntry entry;
            while((entry=zip.getNextEntry())!=null){
                if(entry.isDirectory()||entry.getName().contains(".DS_Store"))continue;
                File out=new File(root,entry.getName());
                if(!out.getCanonicalPath().startsWith(path))throw new IOException();
                out.getParentFile().mkdirs();
                try(OutputStream dst=new FileOutputStream(out)){
                    int n;while((n=zip.read(block))!=-1){
                        if(Thread.interrupted())throw new InterruptedException();
                        dst.write(block,0,n);
                    }
                }
            }
        }
        if(!new File(root,"am/final.mdl").isFile())throw new IOException();
        marker.createNewFile();return root;
    }
    String mandarin(Context c,short[] pcm)throws Exception{
        if(!audible(pcm))return "";
        if(model==null)model=new Model(unpackModel(c).getPath());
        StringBuilder text=new StringBuilder();
        try(Recognizer rec=new Recognizer(model,(float)RATE)){
            short[] chunk=new short[4000];
            for(int offset=0;offset<pcm.length;offset+=chunk.length){
                int n=Math.min(chunk.length,pcm.length-offset);
                System.arraycopy(pcm,offset,chunk,0,n);
                if(Thread.interrupted())throw new InterruptedException();
                if(rec.acceptWaveForm(chunk,n))text.append(new JSONObject(rec.getResult()).optString("text"));
            }
            text.append(new JSONObject(rec.getFinalResult()).optString("text"));
        }
        return text.toString().replace(" ","").replace("[unk]","").trim();
    }

    Reading classify(Context ctx,short[] pcm)throws Exception{
        return detect(ctx,pcm,false);
    }
    synchronized Reading detect(Context ctx,short[] pcm,boolean live)throws Exception{
        Reading out=new Reading();
        if(!audible(pcm))return out;
        if(net==null){
            try(InputStream in=ctx.getAssets().open("voice/yamnet.tflite")){
                byte[] data=read(in);modelData=ByteBuffer.allocateDirect(data.length).order(ByteOrder.nativeOrder());
                modelData.put(data);modelData.rewind();
            }
            net=new Interpreter(modelData,new Interpreter.Options().setNumThreads(2));
        }
        int n=net.getInputTensor(0).numElements(),hop=4000;
        ByteBuffer input=ByteBuffer.allocateDirect(n*4).order(ByteOrder.nativeOrder());
        ByteBuffer output=ByteBuffer.allocateDirect(net.getOutputTensor(0).numBytes()).order(ByteOrder.nativeOrder());
        int count=live?Math.max(1,1+(pcm.length-n)/hop):(pcm.length+hop-1)/hop;
        int[] event=new int[count];
        float[] confidence=new float[count];
        // Centred, overlapping windows. Reject speech, music, hiss without a feline
        // signal, and ambiguous audio. Model scores are never shown as intent probabilities.
        for(int i=0;i<count;i++){
            if(Thread.interrupted())throw new InterruptedException();
            int start=live?i*hop:i*hop+hop/2-n/2;
            double energy=0;
            for(int j=Math.max(start,0);j<Math.min(start+n,pcm.length);j++)energy+=(double)pcm[j]*pcm[j];
            double rms=Math.sqrt(energy/n);
            if(rms<50)continue;
            float gain=(float)(Math.min(7,3100/rms)/32768);
            input.rewind();output.rewind();
            for(int j=start;j<start+n;j++)input.putFloat(j<0||j>=pcm.length?0:Math.max(-1,Math.min(1,pcm[j]*gain)));
            input.rewind();net.run(input,output);output.rewind();
            FloatBuffer scores=output.asFloatBuffer();
            float cat=scores.get(76),purr=scores.get(77),meow=scores.get(78),hiss=scores.get(79),cry=scores.get(80);
            float peak=Math.max(Math.max(cat,meow),Math.max(purr,cry));
            float bark=Math.max(scores.get(70),Math.max(scores.get(71),scores.get(73)));
            float howl=scores.get(72),growl=scores.get(74),whimper=scores.get(75),dog=scores.get(69);
            float dogPeak=Math.max(Math.max(bark,howl),Math.max(whimper,growl));
            float competing=Math.max(scores.get(0),scores.get(132));
            float dogEvidence=Math.max(dogPeak,dog);
            if(dogEvidence>peak&&dogEvidence>=.20f&&dogEvidence>competing&&scores.get(494)<.6f){
                if(dogPeak<.06f)continue;
                event[i]=dogPeak==howl?8:dogPeak==whimper?9:dogPeak==growl?10:7;
                confidence[i]=dogEvidence;continue;
            }
            competing=Math.max(competing,dog);
            if(peak<.16f||peak<competing*.92f||scores.get(494)>.67f)continue;
            int kind=hiss>.20f&&cat>.15f?5:purr>.12f&&purr>meow&&purr>cry?4:cry>.14f&&cry>meow?6:1;
            event[i]=kind;confidence[i]=peak;
        }
        float best=0;
        for(int i=0;i<count;){
            if(event[i]==0){i++;continue;}
            int first=i,kind=event[i];float peak=0;
            while(i<count&&event[i]!=0){
                if(confidence[i]>peak){peak=confidence[i];kind=event[i];}
                i++;
            }
            if(i-first==1&&peak<.32f)continue;
            int a=Math.max(0,first*hop-2000),b=live?pcm.length:Math.min(pcm.length,i*hop+2000);
            if(kind==1)kind=contour(pcm,a,b);
            long start=(long)a*1000000/RATE,end=(long)b*1000000/RATE;
            if(!out.cues.isEmpty()){
                Cue last=out.cues.get(out.cues.size()-1);
                if(kind<=3&&last.kind<=3&&start-last.end<=600000){
                    kind=2;start=last.start;out.cues.remove(out.cues.size()-1);
                    if(peak<best&&out.main<=3)out.main=2;
                }
            }
            out.cues.add(new Cue(kind,start,end));
            if(peak>=best){best=peak;out.main=kind;}
        }
        return out;
    }
    private static int contour(short[] x,int a,int b){
        double[] powers=new double[(b-a+799)/800];double peak=0;
        for(int j=a;j<b;j++){int i=(j-a)/800;powers[i]+=(double)x[j]*x[j];peak=Math.max(peak,powers[i]);}
        int last=-9,parts=0,active=0;
        for(int i=0;i<powers.length;i++)if(powers[i]>.036*peak){
            if(i-last>=4)parts++;last=i;active++;
        }
        return parts>=2?2:active>=17?3:1;
    }
}
