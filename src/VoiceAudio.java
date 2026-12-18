package studio.pawpal.offline;

import android.content.*;
import android.media.*;
import android.net.Uri;
import android.os.SystemClock;
import java.io.*;
import java.nio.*;
import java.util.*;
import static studio.pawpal.offline.CatTalk.RATE;

/** All analysis paths consume signed 16-bit, mono 16 kHz samples. */
final class VoiceAudio {
    static short[] unpack(byte[] bytes){
        short[] result=new short[bytes.length/2];
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(result);
        return result;
    }
    static void save(File dst,short[] pcm)throws IOException{
        android.util.AtomicFile safe=new android.util.AtomicFile(dst);
        FileOutputStream stream=safe.startWrite();
        try{
            ByteBuffer data=ByteBuffer.allocate(pcm.length*2).order(ByteOrder.LITTLE_ENDIAN);
            data.asShortBuffer().put(pcm);stream.write(data.array());safe.finishWrite(stream);
        }catch(IOException e){safe.failWrite(stream);throw e;}
    }
    static class Player {
        AudioTrack track;
        void stop(){
            if(track!=null){try{track.stop();}catch(IllegalStateException ignored){}track.release();track=null;}
        }
        void play(short[] pcm){
            stop();
            int min=AudioTrack.getMinBufferSize(RATE,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT);
            track=new AudioTrack.Builder().setTransferMode(AudioTrack.MODE_STATIC)
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setSampleRate(RATE).build())
                .setBufferSizeInBytes(Math.max(min,pcm.length*2)).build();
            if(track.write(pcm,0,pcm.length)!=pcm.length){stop();throw new IllegalArgumentException();}
            track.setVolume(.85f);track.play();
        }
    }
    static final class Capture {
        volatile int samples,level;
        volatile boolean stop;
        short[] record(int seconds,java.util.function.Consumer<short[]> preview)throws Exception{
            int next=15600;
            int channel=AudioFormat.CHANNEL_IN_MONO,depth=AudioFormat.ENCODING_PCM_16BIT;
            int size=AudioRecord.getMinBufferSize(RATE,channel,depth);
            if(size<=0)throw new IOException("这台设备不支持 16 kHz 录音");
            AudioRecord rec=new AudioRecord(MediaRecorder.AudioSource.MIC,RATE,channel,depth,Math.max(size*2,6400));
            short[] pcm=new short[seconds*RATE];
            try{
                if(rec.getState()!=AudioRecord.STATE_INITIALIZED)throw new IOException("录音失败，请检查麦克风");
                rec.startRecording();
                long until=SystemClock.elapsedRealtime()+seconds*1000L+1500;
                while(!stop&&samples<pcm.length&&SystemClock.elapsedRealtime()<until){
                    if(Thread.interrupted())throw new InterruptedException();
                    int n=rec.read(pcm,samples,Math.min(800,pcm.length-samples),AudioRecord.READ_NON_BLOCKING);
                    if(n<0)throw new IOException("录音中断，请重试");
                    if(n==0){Thread.sleep(12);continue;}
                    int peak=0;
                    for(int i=samples;i<samples+n;i++)peak=Math.max(peak,Math.abs((int)pcm[i]));
                    level=Math.max(peak,level*3/4);samples+=n;
                    if(preview!=null&&samples>=next){
                        preview.accept(Arrays.copyOfRange(pcm,Math.max(0,next-19600),next));next+=4000;
                    }
                }
            }finally{
                if(rec.getRecordingState()==AudioRecord.RECORDSTATE_RECORDING)rec.stop();
                rec.release();
            }
            return Arrays.copyOf(pcm,samples);
        }
    }
    static int find(MediaExtractor e,String type){
        for(int i=0;i<e.getTrackCount();i++)if(e.getTrackFormat(i).getString(MediaFormat.KEY_MIME).startsWith(type+"/"))return i;
        return -1;
    }
    static int integer(MediaFormat f,String key,int def){return f.containsKey(key)?f.getInteger(key):def;}
    static long limit(MediaFormat f,long cap){return f.containsKey(MediaFormat.KEY_DURATION)?Math.min(cap,f.getLong(MediaFormat.KEY_DURATION)):cap;}
    static boolean feed(MediaExtractor e,MediaCodec decoder,long cap){
        int i=decoder.dequeueInputBuffer(3000);if(i<0)return false;
        long t=e.getSampleTime();
        // AAC encoder priming packets often precede time zero. Only the track
        // index unambiguously distinguishes these from end of stream.
        int n=e.getSampleTrackIndex()<0||t>=cap?-1:e.readSampleData(decoder.getInputBuffer(i),0);
        if(n<0){decoder.queueInputBuffer(i,0,0,cap,MediaCodec.BUFFER_FLAG_END_OF_STREAM);return true;}
        decoder.queueInputBuffer(i,0,n,Math.max(0,t),0);e.advance();return false;
    }
    static short[] decode(Context c,Uri uri,int seconds)throws Exception{
        MediaExtractor source=new MediaExtractor();MediaCodec decoder=null;
        try{
            source.setDataSource(c,uri,null);
            int index=find(source,"audio");
            if(index<0)throw new IOException("没找到声音轨道，请选择带声音的文件");
            source.selectTrack(index);
            MediaFormat f=source.getTrackFormat(index);
            int rate=f.getInteger(MediaFormat.KEY_SAMPLE_RATE),channels=f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            int encoding=integer(f,MediaFormat.KEY_PCM_ENCODING,AudioFormat.ENCODING_PCM_16BIT);
            boolean raw="audio/raw".equals(f.getString(MediaFormat.KEY_MIME));
            if(!raw){
                decoder=MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME));
                decoder.configure(f,null,null,0);decoder.start();
            }
            MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
            boolean eos=false;
            short[] pcm=new short[seconds*RATE];
            int used=0;
            long stop=SystemClock.elapsedRealtime()+40000;
            ByteBuffer wave=raw?ByteBuffer.allocateDirect(512*1024):null;
            while(used<pcm.length){
                if(Thread.interrupted())throw new InterruptedException();
                if(SystemClock.elapsedRealtime()>stop)throw new IOException("解码超时，请换一个短片");
                int id=-1;ByteBuffer bytes;
                if(raw){
                    wave.clear();long t=source.getSampleTime();int n=source.readSampleData(wave,0);
                    if(n<0||t<0)break;
                    info.set(0,n,t,0);source.advance();bytes=wave;
                }else{
                    if(!eos)eos=feed(source,decoder,seconds*1000000L);
                    id=decoder.dequeueOutputBuffer(info,5000);
                    if(id==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
                        f=decoder.getOutputFormat();rate=f.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                        channels=f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                        encoding=integer(f,MediaFormat.KEY_PCM_ENCODING,AudioFormat.ENCODING_PCM_16BIT);
                    }
                    if(id<0)continue;
                    bytes=decoder.getOutputBuffer(id);
                }
                if(info.size>0){
                    boolean fp=encoding==AudioFormat.ENCODING_PCM_FLOAT;
                    if(!fp&&encoding!=AudioFormat.ENCODING_PCM_16BIT)throw new IOException("请使用 16 位 WAV 或 AAC 音频");
                    bytes.position(info.offset);bytes.limit(info.offset+info.size);bytes.order(ByteOrder.LITTLE_ENDIAN);
                    int count=info.size/(fp?4:2)/channels;
                    int position=Math.max(0,(int)Math.min(pcm.length,Math.round(info.presentationTimeUs*RATE/1e6)));
                    int end=Math.min(pcm.length,position+(int)Math.round((double)count*RATE/rate));
                    for(int j=position;j<end;j++){
                        int at=info.offset+(int)((long)(j-position)*rate/RATE)*channels*(fp?4:2);
                        double s=0;
                        for(int k=0;k<channels;k++)s+=fp?bytes.getFloat(at+k*4)*32767:bytes.getShort(at+k*2);
                        pcm[j]=(short)Math.max(-32768,Math.min(32767,s/channels));
                    }
                    used=Math.max(used,end);
                }
                if(id>=0)decoder.releaseOutputBuffer(id,false);
                if((info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0)break;
            }
            if(used<1600)throw new IOException("音频太短，请重新录制");
            return Arrays.copyOf(pcm,used);
        }finally{if(decoder!=null)decoder.release();source.release();}
    }
}
