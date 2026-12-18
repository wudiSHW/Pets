package studio.pawpal.offline;
import ai.onnxruntime.*;
import java.io.*;
import java.nio.FloatBuffer;
import java.util.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import static java.lang.Math.*;

final class Cutout {
    static final int N=320,S=N*N;
    final Bitmap original,mask;
    String warning="";
    Cutout(Context ctx,Uri uri,java.util.function.IntConsumer progress)throws Exception{
        ImageDecoder.Source src=ImageDecoder.createSource(ctx.getContentResolver(),uri);
        original=ImageDecoder.decodeBitmap(src,(decoder,info,source)->{
            int w=info.getSize().getWidth(),h=info.getSize().getHeight();
            double ratio=min(1,960.0/max(w,h));
            decoder.setTargetSize(max(1,(int)(w*ratio)),max(1,(int)(h*ratio)));
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
        });
        int w=original.getWidth(),h=original.getHeight();
        if(min(w,h)<96||max(w,h)>5*min(w,h))throw new IOException("too small");
        progress.accept(18);
        Bitmap input=Bitmap.createScaledBitmap(original,N,N,true);
        int[] rgb=new int[S];input.getPixels(rgb,0,N,0,0,N,N);
        float[] tensor=new float[3*S];
        double light=0,detail=0;
        for(int i=0;i<S;i++){
            int x=rgb[i];int r=Color.red(x),g=Color.green(x),b=Color.blue(x);
            tensor[i]=(r/255f-.485f)/.229f;
            tensor[i+S]=(g/255f-.456f)/.224f;
            tensor[i+S*2]=(b/255f-.406f)/.225f;
            light+=(.3*r+.59*g+.11*b)/S;
            if(i>N&&i<S-N)detail+=abs(g*2-Color.green(rgb[i-N])-Color.green(rgb[i+N]))/(double)S;
        }
        if(min(w,h)<420)warning="照片偏小，建议用高清原图";
        else if(light<51||light>230)warning="光线偏暗或过亮，建议换张照片";
        else if(detail<3)warning="细节偏少，建议检查是否清晰";
        progress.accept(32);
        float[] prob=new float[S];
        try{
            byte[] model;
            try(InputStream in=ctx.getAssets().open("u2netp.onnx");ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
                byte[] buf=new byte[32768];int n;
                while((n=in.read(buf))!=-1)bytes.write(buf,0,n);
                model=bytes.toByteArray();
            }
            OrtEnvironment env=OrtEnvironment.getEnvironment();
            try(OrtSession.SessionOptions options=new OrtSession.SessionOptions()){
                options.setIntraOpNumThreads(2);options.setInterOpNumThreads(1);
                try(OrtSession session=env.createSession(model,options);
                    OnnxTensor x=OnnxTensor.createTensor(env,FloatBuffer.wrap(tensor),new long[]{1,3,N,N})){
                    progress.accept(49);
                    try(OrtSession.Result result=session.run(Collections.singletonMap(session.getInputNames().iterator().next(),x))){
                        ((OnnxTensor)result.get(0)).getFloatBuffer().get(prob);
                    }
                }
            }
        }catch(Exception|LinkageError err){
            android.util.Log.e("PawPal","segmentation",err);
            warning="设备未能运行模型，请手动修边";
            Arrays.fill(prob,1);
        }
        progress.accept(83);
        // Upsample the soft mask. Use local color agreement to move uncertain edges onto fur.
        int count=0;
        for(int i=0;i<S;i++){
            int a=(int)max(0,min(255,255*(prob[i]-.08f)/.84f));
            if(a>128)count++;
            rgb[i]=Color.argb(255,a,a,a);
        }
        input=Bitmap.createBitmap(rgb,N,N,Bitmap.Config.ARGB_8888);
        Bitmap full=Bitmap.createScaledBitmap(input,w,h,true);
        int[] alpha=new int[w*h],colors=new int[w*h];
        full.getPixels(alpha,0,w,0,0,w,h);original.getPixels(colors,0,w,0,0,w,h);
        boolean failed=count<S*.015||count>S*.978;
        if(failed&&!warning.contains("设备"))warning="主体不够明确，请手动修边或换照片";
        int[] refined=new int[colors.length];
        for(int i=0;i<alpha.length;i++){
            int a=failed?255:alpha[i]&255;
            if(a>0&&a<255&&i%w>3&&i%w<w-4&&i>=w*4&&i<w*(h-4)){
                float sum=0,div=0;
                int pixel=colors[i];
                for(int v=-3;v<=3;v+=2)for(int u=-3;u<=3;u+=2){
                    int j=i+v*w+u,sample=colors[j];
                    int d=abs(Color.red(pixel)-Color.red(sample))+abs(Color.green(pixel)-Color.green(sample))+abs(Color.blue(pixel)-Color.blue(sample));
                    float weight=1f/(2+d*d*.01f+u*u+v*v);
                    sum+=weight*(alpha[j]&255);div+=weight;
                }
                a=(int)(.35*a+.65*sum/div);
            }
            refined[i]=(a<<24)|0xffffff;
        }
        mask=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        mask.setPixels(refined,0,w,0,0,w,h);progress.accept(94);
    }
    Bitmap apply(boolean trim){
        int w=original.getWidth(),h=original.getHeight();
        Bitmap out=original.copy(Bitmap.Config.ARGB_8888,true);
        out.setHasAlpha(true);
        Paint p=new Paint(3);p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        new Canvas(out).drawBitmap(mask,0,0,p);
        if(!trim)return out;
        int left=w,top=h,right=0,bottom=0;
        int[] line=new int[w];
        for(int y=0;y<h;y++){
            out.getPixels(line,0,w,0,y,w,1);
            for(int x=0;x<w;x++)if(Color.alpha(line[x])>90){
                left=min(left,x);right=max(right,x);top=min(top,y);bottom=max(bottom,y);
            }
        }
        if(right-left<20||bottom-top<20)return null;
        left=max(0,left-5);right=min(w,right+6);top=max(0,top-5);bottom=min(h,bottom+6);
        // Soften only edges where a portrait was already cut off by the camera.
        boolean base=bottom==h,sideL=left==0,sideR=right==w;
        if(base||sideL||sideR){
            for(int y=top;y<bottom;y++){
                out.getPixels(line,0,w,0,y,w,1);
                float v=(y-top)/(float)(bottom-top);
                for(int x=left;x<right;x++){
                    if(Color.alpha(line[x])==0)continue;
                    float u=(x-left)/(float)(right-left),q=u*2-1;
                    float fade=base?min(1,(1-v-.025f-.125f*q*q)*16):1;
                    float edge=.015f+.115f*(v-.55f)*(v-.55f)*4;
                    if(sideL)fade=min(fade,(u-edge)*19);
                    if(sideR)fade=min(fade,(1-u-edge)*19);
                    int a=(int)(Color.alpha(line[x])*max(0,fade));
                    line[x]=(a<<24)|(line[x]&0xffffff);
                }
                out.setPixels(line,0,w,0,y,w,1);
            }
        }
        Bitmap clipped=Bitmap.createBitmap(out,left,top,right-left,bottom-top);
        clipped.setHasAlpha(true);
        return clipped;
    }
}
