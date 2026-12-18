package studio.pawpal.offline;

import android.content.Context;
import android.graphics.*;
import android.media.*;
import android.net.Uri;
import android.os.SystemClock;
import java.io.*;
import java.nio.*;
import java.util.*;
import java.util.function.IntConsumer;
import static studio.pawpal.offline.CatTalk.*;

/** Offline MP4 compositor. Decode once, burn presentation-time captions into the
 * upright luma/chroma planes, and interleave the original recording as mono AAC. */
final class Subtitles {
    static final int SECONDS=15;
    static final long CAP=SECONDS*1000000L;
    static final int YUV=MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible;
    static void check(long until)throws Exception{
        if(Thread.interrupted())throw new InterruptedException();
        if(SystemClock.elapsedRealtime()>until)throw new IOException("视频处理超时，请换较短的片段");
    }
    static final class Sound {
        final ArrayList<byte[]> frames=new ArrayList<>();
        final ArrayList<Long> times=new ArrayList<>();
        int track,next;
        Sound(short[] pcm,MediaMuxer mux,long limit,long until)throws Exception{
            MediaFormat f=MediaFormat.createAudioFormat("audio/mp4a-latm",RATE,1);
            f.setInteger(MediaFormat.KEY_AAC_PROFILE,MediaCodecInfo.CodecProfileLevel.AACObjectLC);
            f.setInteger(MediaFormat.KEY_BIT_RATE,64000);
            MediaCodec codec=MediaCodec.createEncoderByType("audio/mp4a-latm");
            try{
                codec.configure(f,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);codec.start();
                int read=0,n=Math.min(pcm.length,(int)(limit*RATE/1000000));
                boolean eos=false;MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
                while(true){
                    check(until);
                    int in=eos?-1:codec.dequeueInputBuffer(2000);
                    if(in>=0){
                        ByteBuffer bytes=codec.getInputBuffer(in);bytes.clear();bytes.order(ByteOrder.nativeOrder());
                        int count=Math.min(n-read,Math.min(4096,bytes.capacity()/2));
                        bytes.asShortBuffer().put(pcm,read,count);eos=count==0;
                        codec.queueInputBuffer(in,0,count*2,read*1000000L/RATE,eos?MediaCodec.BUFFER_FLAG_END_OF_STREAM:0);
                        read+=count;
                    }
                    int out=codec.dequeueOutputBuffer(info,2500);
                    if(out==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED)track=mux.addTrack(codec.getOutputFormat());
                    if(out<0)continue;
                    if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0&&info.presentationTimeUs>=0&&info.presentationTimeUs<limit){
                        byte[] data=new byte[info.size];ByteBuffer bytes=codec.getOutputBuffer(out);
                        bytes.position(info.offset);bytes.get(data);frames.add(data);times.add(info.presentationTimeUs);
                    }
                    codec.releaseOutputBuffer(out,false);
                    if((info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0)break;
                }
                if(frames.isEmpty())throw new IOException("未能编码声音");
            }finally{codec.release();}
        }
        void muxThrough(MediaMuxer mux,long pts){
            MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
            while(next<frames.size()&&times.get(next)<=pts){
                byte[] data=frames.get(next);info.set(0,data.length,times.get(next),MediaCodec.BUFFER_FLAG_KEY_FRAME);
                mux.writeSampleData(track,ByteBuffer.wrap(data),info);next++;
            }
        }
    }

    static final class Frame {
        final int w,h,rotation;
        final byte[] pixels;
        byte[] source=new byte[0];
        int lastKind=-1;
        int[] rgba;
        final int strip,top;
        Frame(int w,int h,int rotation){
            this.w=w;this.h=h;this.rotation=rotation;pixels=new byte[w*h];
            strip=Math.min(h/2,Math.min(146,Math.max(82,w/4)))&~1;top=(h-strip-h/14)&~1;
        }
        void label(int kind){
            if(lastKind==kind)return;
            lastKind=kind;
            if(kind==0){rgba=null;return;}
            Bitmap stamp=Bitmap.createBitmap(w,strip,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(stamp);
            Paint p=new Paint(3);p.setTextAlign(Paint.Align.CENTER);p.setFakeBoldText(true);
            float font=Math.min(strip*.34f,w*.061f);p.setTextSize(font);
            String caption=LINES[kind];
            float line=p.measureText(caption);
            if(line>w*.85f){font*=w*.85f/line;p.setTextSize(font);line=p.measureText(caption);}
            float width=Math.max(line+font*1.25f,w*.54f);
            float x=(w-width)/2;
            p.setColor(0xde342720);c.drawRoundRect(x,1,w-x,strip-1,strip*.25f,strip*.25f,p);
            p.setColor(Color.WHITE);c.drawText(caption,w/2f,strip*.50f,p);
            p.setColor(0xffffcca1);p.setTextSize(Math.min(strip*.19f,w*.037f));
            c.drawText("爪伴  ·  AI 趣味配文",w/2f,strip*.82f,p);
            rgba=new int[w*strip];stamp.getPixels(rgba,0,w,0,0,w,strip);stamp.recycle();
        }
        void copy(Image src,Image dst,int kind)throws IOException{
            if(src==null||dst==null)throw new IOException("手机视频编解码器不支持字幕合成");
            label(kind);
            Rect crop=src.getCropRect();
            Image.Plane[] from=src.getPlanes(),to=dst.getPlanes();
            for(int k=0;k<3;k++){
                int sub=k==0?1:2,ow=w/sub,oh=h/sub;
                int sx=crop.left/sub,sy=crop.top/sub,sw=crop.width()/sub,sh=crop.height()/sub;
                int stride=from[k].getRowStride(),step=from[k].getPixelStride();
                ByteBuffer input=from[k].getBuffer().duplicate();
                int length=input.remaining();
                if(source.length<length)source=new byte[length];
                input.get(source,0,length);
                int origin=sy*stride+sx*step;
                if(origin+(sh-1)*stride+(sw-1)*step>=length)throw new IOException("不支持此视频的像素布局");
                int[] offsets=new int[ow];
                for(int x=0;x<ow;x++){
                    int a=x*sw/ow,b=x*sh/ow;
                    offsets[x]=rotation==90?(sh-1-b)*stride:rotation==180?(sw-1-a)*step:rotation==270?b*stride:a*step;
                }
                for(int y=0;y<oh;y++){
                    int a=y*sw/oh,b=y*sh/oh;
                    int line=origin+(rotation==90?a*step:rotation==180?(sh-1-b)*stride:rotation==270?(sw-1-a)*step:b*stride);
                    for(int x=0;x<ow;x++)pixels[y*ow+x]=source[line+offsets[x]];
                }
                if(rgba!=null)for(int y=0;y<strip/sub;y++)for(int x=0;x<ow;x++){
                    int color=rgba[y*sub*w+x*sub],alpha=color>>>24;if(alpha==0)continue;
                    int r=color>>16&255,g=color>>8&255,b=color&255;
                    int v=k==0?16+((66*r+129*g+25*b+128)>>8):k==1?128+((-38*r-74*g+112*b+128)>>8):128+((112*r-94*g-18*b+128)>>8);
                    int i=(y+top/sub)*ow+x;
                    pixels[i]=(byte)((v*alpha+(pixels[i]&255)*(255-alpha)+127)/255);
                }
                ByteBuffer result=to[k].getBuffer();int row=to[k].getRowStride(),inc=to[k].getPixelStride();
                for(int y=0;y<oh;y++){
                    if(inc==1){result.position(y*row);result.put(pixels,y*ow,ow);}
                    else for(int x=0;x<ow;x++)result.put(y*row+x*inc,pixels[y*ow+x]);
                }
            }
        }
    }
    static void burn(Context c,Uri uri,File file,short[] pcm,Reading reading,IntConsumer progress)throws Exception{
        MediaExtractor video=new MediaExtractor();MediaCodec dec=null,enc=null;MediaMuxer mux=null;
        try{
            video.setDataSource(c,uri,null);int index=VoiceAudio.find(video,"video");
            if(index<0)throw new IOException("没有找到视频画面");
            video.selectTrack(index);MediaFormat format=video.getTrackFormat(index);
            long limit=VoiceAudio.limit(format,CAP),until=SystemClock.elapsedRealtime()+180000;
            int width=format.getInteger(MediaFormat.KEY_WIDTH),height=format.getInteger(MediaFormat.KEY_HEIGHT);
            int rot=VoiceAudio.integer(format,MediaFormat.KEY_ROTATION,0);
            if(rot==90||rot==270){int a=width;width=height;height=a;}
            if(width<96||height<96||Math.max(width,height)>4096)throw new IOException("请选择常规分辨率的视频");
            float scale=Math.min(1,720f/Math.max(width,height));
            int w=Math.max(96,16*Math.round(width*scale/16)),h=Math.max(96,16*Math.round(height*scale/16));
            Frame frame=new Frame(w,h,rot);
            mux=new MediaMuxer(file.getPath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            Sound audio=new Sound(pcm,mux,limit,until);
            format.setInteger(MediaFormat.KEY_ROTATION,0);format.setInteger(MediaFormat.KEY_COLOR_FORMAT,YUV);
            dec=MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));
            dec.configure(format,null,null,0);dec.start();
            MediaFormat target=MediaFormat.createVideoFormat("video/avc",w,h);
            target.setInteger(MediaFormat.KEY_COLOR_FORMAT,YUV);target.setInteger(MediaFormat.KEY_BIT_RATE,2400000);
            target.setInteger(MediaFormat.KEY_FRAME_RATE,24);target.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,1);
            enc=MediaCodec.createEncoderByType("video/avc");enc.configure(target,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);enc.start();
            MediaCodec.BufferInfo stamp=new MediaCodec.BufferInfo(),info=new MediaCodec.BufferInfo();
            int track=-1,waiting=-1,previous=-1;long last=-100000;
            boolean sent=false,decoded=false,end=false;
            while(true){
                check(until);
                if(!decoded&&waiting<0){
                    if(!sent)sent=VoiceAudio.feed(video,dec,limit);
                    int out=dec.dequeueOutputBuffer(stamp,2500);
                    if(out>=0){
                        decoded=(stamp.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;
                        if(stamp.size>0&&stamp.presentationTimeUs>=last+39000&&stamp.presentationTimeUs<limit)waiting=out;
                        else dec.releaseOutputBuffer(out,false);
                    }
                }
                if(waiting>=0){
                    int in=enc.dequeueInputBuffer(2000);
                    if(in>=0){
                        long pts=Math.max(0,stamp.presentationTimeUs);
                        frame.copy(dec.getOutputImage(waiting),enc.getInputImage(in),reading.at(pts));
                        enc.queueInputBuffer(in,0,w*h*3/2,pts,0);last=pts;
                        dec.releaseOutputBuffer(waiting,false);waiting=-1;
                        int pct=(int)(pts*100/Math.max(1,limit));
                        if(pct!=previous){progress.accept(pct);previous=pct;}
                    }
                }
                if(decoded&&waiting<0&&!end){
                    if(last<0)throw new IOException("视频解码失败，请选另一段视频");
                    int in=enc.dequeueInputBuffer(2000);
                    if(in>=0){enc.queueInputBuffer(in,0,0,Math.min(last+60000,limit),MediaCodec.BUFFER_FLAG_END_OF_STREAM);end=true;}
                }
                int out=enc.dequeueOutputBuffer(info,end?6000:500);
                if(out==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){track=mux.addTrack(enc.getOutputFormat());mux.start();}
                else if(out>=0){
                    if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){
                        audio.muxThrough(mux,info.presentationTimeUs);
                        mux.writeSampleData(track,enc.getOutputBuffer(out),info);
                    }
                    enc.releaseOutputBuffer(out,false);
                    if((info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0)break;
                }
            }
            audio.muxThrough(mux,limit);mux.stop();
        }finally{
            video.release();if(dec!=null)dec.release();if(enc!=null)enc.release();if(mux!=null)mux.release();
        }
    }
}
