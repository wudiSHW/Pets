package studio.pawpal.offline;
import android.graphics.*;
import android.media.*;
import android.os.SystemClock;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.function.IntConsumer;

/** Render the same action timeline to H.264, without capturing the phone screen. */
final class Clip {
    static final int WIDTH=432, HEIGHT=768, FPS=30, FRAMES=FPS*6;
    static void render(Stage stage,File file,IntConsumer report)throws Exception{
        MediaFormat f=MediaFormat.createVideoFormat("video/avc",WIDTH,HEIGHT);
        f.setInteger(MediaFormat.KEY_BIT_RATE,2600000);
        f.setInteger(MediaFormat.KEY_FRAME_RATE,FPS);
        f.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,1);
        f.setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
        MediaCodec codec=MediaCodec.createEncoderByType("video/avc");
        MediaMuxer out=null;
        try{
            codec.configure(f,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);
            codec.start();
            out=new MediaMuxer(file.getPath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            Bitmap image=Bitmap.createBitmap(WIDTH,HEIGHT,Bitmap.Config.ARGB_8888);
            Canvas canvas=new Canvas(image);
            int[] rgb=new int[WIDTH*HEIGHT];
            MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
            int n=0,track=-1;
            long limit=SystemClock.elapsedRealtime()+120000;
            while(true){
                if(Thread.interrupted()||SystemClock.elapsedRealtime()>limit)throw new IOException();
                int in=n>FRAMES?-1:codec.dequeueInputBuffer(5000);
                if(in>=0){
                    long stamp=n*1000000L/FPS;
                    if(n==FRAMES)codec.queueInputBuffer(in,0,0,stamp,MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                    else{
                        float t=n/(float)FPS;
                        stage.drawClip(canvas,WIDTH,HEIGHT,t);
                        Art.label(canvas,stage.b.name(),WIDTH/2,149,33,Kit.INK,true);
                        Paint tag=new Paint(3);tag.setColor(0x99533124);canvas.drawRoundRect(239,722,419,753,14,14,tag);
                        Art.label(canvas,"爪伴 · AI 生成合成",329,743,16,Kit.WHITE,false);
                        image.getPixels(rgb,0,WIDTH,0,0,WIDTH,HEIGHT);
                        Image dst=codec.getInputImage(in);
                        if(dst==null)throw new IOException();
                        convert(rgb,dst.getPlanes());
                        codec.queueInputBuffer(in,0,WIDTH*HEIGHT*3/2,stamp,0);
                        if(n%5==0)report.accept(n*100/FRAMES);
                    }
                    n++;
                }
                int id=codec.dequeueOutputBuffer(info,5000);
                if(id==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
                    track=out.addTrack(codec.getOutputFormat());out.start();
                }else if(id>=0){
                    if((info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0&&info.size>0)
                        out.writeSampleData(track,codec.getOutputBuffer(id),info);
                    codec.releaseOutputBuffer(id,false);
                    if((info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0)break;
                }
            }
            out.stop();
        }finally{
            codec.release();if(out!=null)out.release();
        }
    }
    static void convert(int[] rgb,Image.Plane[] planes){
        ByteBuffer y=planes[0].getBuffer(),u=planes[1].getBuffer(),v=planes[2].getBuffer();
        int row=planes[0].getRowStride(),cu=planes[1].getRowStride(),cv=planes[2].getRowStride();
        int stepU=planes[1].getPixelStride(),stepV=planes[2].getPixelStride();
        for(int j=0;j<HEIGHT;j++)for(int i=0;i<WIDTH;i++){
            int p=rgb[j*WIDTH+i],r=(p>>16)&255,g=(p>>8)&255,b=p&255;
            y.put(j*row+i,(byte)(16+((66*r+129*g+25*b+128)>>8)));
            if(((i|j)&1)==0){
                u.put(j/2*cu+i/2*stepU,(byte)(128+((-38*r-74*g+112*b+128)>>8)));
                v.put(j/2*cv+i/2*stepV,(byte)(128+((112*r-94*g-18*b+128)>>8)));
            }
        }
    }
}
