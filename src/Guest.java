package studio.pawpal.offline;
import android.graphics.*;
import android.util.Base64;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class Guest {
    static final String[] MOODS={"开心","害羞","犯困","警惕"};
    String name,id,eyes="",token="-";
    int mood;
    Bitmap image;
    byte[] bytes;
    boolean custom(){return "photo".equals(id);}
    static Guest make(Book b,String choice,boolean remember)throws IOException{
        Guest g=new Guest();
        g.name=b.name();
        g.id=choice;
        Random r=new Random();
        g.mood=r.nextInt(5);
        if(g.mood==4)g.mood=b.trait()==2?3:0;
        if(remember){
            String key=b.id+"visitKey";
            g.token=b.prefs.getString(key,UUID.randomUUID().toString());
            b.prefs.edit().putString(key,g.token).apply();
        }
        if(g.custom()){
            Bitmap src=BitmapFactory.decodeFile(b.path(b.id,0).getPath());
            if(src==null)throw new IOException();
            g.eyes=b.prefs.getString(b.id+"eyes","");
            for(int side=384;side>=144;side-=48){
                float factor=Math.min(1f,side/(float)Math.max(src.getWidth(),src.getHeight()));
                Bitmap thumb=Bitmap.createScaledBitmap(src,Math.max(1,Math.round(src.getWidth()*factor)),Math.max(1,Math.round(src.getHeight()*factor)),true);
                ByteArrayOutputStream stream=new ByteArrayOutputStream();
                if(thumb.compress(Bitmap.CompressFormat.WEBP,84,stream)&&stream.size()<=VisitLink.LIMIT){
                    g.bytes=stream.toByteArray();
                    g.image=decode(g.bytes);
                    return g;
                }
            }
            throw new IOException();
        }
        return g;
    }
    static Bitmap decode(byte[] raw)throws IOException{
        BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(raw,0,raw.length,opts);
        if(!"image/webp".equals(opts.outMimeType)||opts.outWidth<1||opts.outHeight<1||opts.outHeight>384||opts.outWidth>384)throw new IOException();
        Bitmap image=BitmapFactory.decodeByteArray(raw,0,raw.length);
        if(image==null)throw new IOException();
        return image;
    }
    String header(){
        return "pet|"+id+"|"+Base64.encodeToString(name.getBytes(StandardCharsets.UTF_8),Base64.NO_WRAP)+"|"+mood+"|"+token+"|"+eyes;
    }
    static Guest read(String line,byte[] raw)throws IOException{
        String[] p=line.split("[|]",-1);
        if(p.length!=6)throw new IOException();
        Guest g=new Guest();g.id=p[1];
        g.name=new String(Base64.decode(p[2],Base64.NO_WRAP),StandardCharsets.UTF_8).replaceAll("[\\p{Cntrl}\\p{Cf}]","");
        g.mood=Integer.parseInt(p[3]);
        if(g.name.length()>48||g.mood<0||g.mood>3)throw new IOException();
        if(!"-".equals(p[4]))g.token=UUID.fromString(p[4]).toString();
        if(g.custom()){
            g.image=decode(raw);
            if(Eyes.decode(p[5])!=null)g.eyes=p[5];
        }else if(raw.length!=0||!Book.SAMPLE.equals(g.id)&&Kitten.find(g.id)==null)throw new IOException();
        return g;
    }
}
