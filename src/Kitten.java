package studio.pawpal.offline;

import android.content.Context;
import android.graphics.Bitmap;

/** Stable local profile keys, independent of the editable nicknames. */
enum Kitten {
    SILVER("silver","小暖","银白短毛","绿眼睛，红蝴蝶结",1,0xffffd9ca,0xfffff0e2,0xffa44836),
    CLOUD("cloud","团子","蓝眼长毛","蓝眼睛，毛绒大尾巴",0,0xffcee5fb,0xffeaf4ff,0xff37638e);

    final String asset,id,name,coat,detail;
    final int trait,top,bottom,accent;
    Kitten(String asset,String name,String coat,String detail,int trait,int top,int bottom,int accent){
        this.asset=asset;id="cat_"+asset;this.name=name;this.coat=coat;this.detail=detail;
        this.trait=trait;this.top=top;this.bottom=bottom;this.accent=accent;
    }
    static Kitten find(String id){
        for(Kitten k:values())if(k.id.equals(id))return k;
        return null;
    }
    boolean adopted(Book b){return b.prefs.contains(id+"name");}
    String nickname(Book b){return b.prefs.getString(id+"name",name);}

    // 2 x 2 atlas. Keep the sleep pose aligned to the paws, without its empty lower margin.
    Bitmap pose(Context c,int slot,int step){
        int cell=slot==3?0:slot==4?3:slot;
        String tag=asset+"/"+cell+"@"+step;
        Bitmap pose=Art.cache.get(tag);
        if(pose==null){
            Bitmap atlas=Art.read(c,asset+".png",1);
            int w=atlas.getWidth()/2,h=atlas.getHeight()/2;
            int y=cell/2*h, height=h;
            if(cell==2){y+=128;height=this==SILVER?375:414;}
            pose=Bitmap.createBitmap(atlas,cell%2*w,y,w,height);
            if(step>1)pose=Bitmap.createScaledBitmap(pose,w/step,height/step,true);
            Art.cache.put(tag,pose);
        }
        return pose;
    }
}
