package studio.pawpal.offline;

import android.graphics.*;
import static studio.pawpal.offline.Motion.*;
import studio.pawpal.offline.PetRig.Part;
import static java.lang.Math.*;

/** The artists' coordinates below are local to a 627px atlas cell. Each kitten has
 * its own jaw, paw silhouettes, wrists, tail root and eye registration. */
final class KittenRig {
    private final Paint ink=new Paint(3);
    private final Path clip=new Path();
    private final boolean fluffy;
    private final float center,neck;
    private final Part head,torso,tail,left,right,belly,pad,haunch;
    private final Part[] lids=new Part[2];
    private final float[] eyes,closed;
    private static Part cut(Bitmap src,Path q,float feather){
        q.close();Part result=new Part(src,q,feather,627);q.reset();return result;
    }
    KittenRig(Kitten k,Bitmap src,Bitmap wave,Bitmap smile){
        fluffy=k==Kitten.CLOUD;
        center=fluffy?304:314;neck=fluffy?285:275;
        Path q=new Path();
        q.moveTo(0,0);q.lineTo(627,0);q.lineTo(627,258);
        if(fluffy){
            q.lineTo(451,260);q.cubicTo(398,311,370,305,314,329);
            q.quadTo(230,309,171,274);q.lineTo(90,273);
        }else{
            q.lineTo(432,261);q.cubicTo(397,319,242,331,191,260);
        }
        q.lineTo(0,254);head=cut(src,q,fluffy?4:2.5f);
        // A wide overlap behind the chin keeps the knit collar attached during head turns.
        q.moveTo(0,263);q.lineTo(211,259);q.lineTo(294,225);q.lineTo(403,248);
        if(fluffy){
            q.lineTo(450,279);q.lineTo(459,399);q.quadTo(520,540,421,604);
            q.lineTo(373,606);q.lineTo(355,543);q.lineTo(246,543);q.lineTo(227,601);
        }else{
            q.lineTo(441,287);q.lineTo(438,343);q.quadTo(535,503,431,602);
            q.lineTo(390,606);q.lineTo(385,538);q.lineTo(241,538);q.lineTo(234,608);
        }
        q.lineTo(0,625);torso=cut(src,q,2);
        // Keep the edge of the collar out of the tail when the tail swings out.
        q.moveTo(fluffy?464:451,fluffy?271:261);q.lineTo(627,259);q.lineTo(627,610);
        q.lineTo(427,596);q.lineTo(403,492);q.lineTo(433,391);
        q.lineTo(fluffy?452:442,326);tail=cut(src,q,1.5f);
        q.addOval(center-88,424,center+88,541,Path.Direction.CW);belly=cut(src,q,8);
        if(fluffy){
            q.moveTo(190,424);q.lineTo(300,414);q.lineTo(305,608);
            q.quadTo(273,629,228,613);q.lineTo(236,555);
            left=cut(src,q,2);
            q.moveTo(300,414);q.lineTo(409,424);q.lineTo(367,558);
            q.lineTo(375,613);q.lineTo(301,625);
            right=cut(src,q,2);
            q.moveTo(129,266);q.cubicTo(104,172,226,166,211,259);
            q.cubicTo(210,299,241,369,219,388);q.quadTo(197,415,141,384);
            q.quadTo(109,362,129,266);
        }else{
            q.moveTo(198,400);q.lineTo(313,421);q.lineTo(315,613);
            q.quadTo(261,631,231,610);q.lineTo(244,560);
            left=cut(src,q,2);
            q.moveTo(312,420);q.lineTo(425,396);q.lineTo(383,554);
            q.lineTo(397,610);q.quadTo(359,626,312,616);
            right=cut(src,q,2);
            q.moveTo(112,290);q.cubicTo(57,210,153,179,177,236);
            q.cubicTo(186,289,213,320,216,376);
            q.quadTo(212,411,172,405);q.quadTo(123,378,112,290);
        }
        pad=cut(wave,q,2.6f);
        // The raised arm uncovers the back paw in the alternate drawing.
        q.moveTo(171,452);q.lineTo(290,448);q.lineTo(297,590);
        q.lineTo(267,613);q.lineTo(162,612);q.lineTo(145,545);
        haunch=cut(wave,q,3);
        eyes=fluffy?new float[]{261,166,360,164}:new float[]{262,167,369,164};
        closed=fluffy?new float[]{253,169,361,166}:new float[]{251,151,367,151};
        for(int i=0;i<2;i++){
            float x=closed[2*i],y=closed[2*i+1];
            q.addOval(x-41,y-34,x+41,y+34,Path.Direction.CW);lids[i]=cut(smile,q,3.1f);
        }
    }

    void draw(Canvas c,float[] p,int dress){
        c.save();c.translate(500,1000);c.scale(1.61f,1.61f);c.translate(-center,-617);
        float look=p[LOOK],dip=p[DIP],breath=p[BREATH],lean=p[LEAN];
        c.save();c.rotate(p[TAIL]*(fluffy?.46f:.76f),449,528);tail.put(c,ink);c.restore();
        c.save();c.translate(look*4,0);c.rotate(lean*.67f,center,574);
        c.translate(0,597);c.scale(1,1+.008f*breath-.47f*dip);c.translate(0,-597);
        torso.put(c,ink);c.restore();
        // Soft undercoat behind the two wrists. The paws themselves stay grounded.
        c.save();c.translate(center,535);c.scale(.96f,1.1f);c.translate(-center,-482);
        belly.put(c,ink);c.restore();
        if(p[WAVE]>.1f){
            ink.setAlpha(round(255*ease(.1f,.52f,p[WAVE])));
            c.save();c.translate(fluffy?6:14,0);haunch.put(c,ink);c.restore();
            ink.setAlpha(255);
        }
        foot(c,p,false);foot(c,p,true);
        c.save();
        float settle=ease(.07f,.12f,dip)*p[NIGHT];
        float nod=p[NOD];
        c.translate(16*look-1.7f*lean-26*settle,560*dip+480*nod+55*settle);
        c.rotate(p[TILT]*.91f+lean*.57f,center,neck);
        c.translate(center,neck);c.scale((float)cos(look*.19f),(float)cos(max(0,nod)*2.24f));c.translate(-center,-neck);
        head.put(c,ink);
        if(p[LIDS]>.005f)for(int i=0;i<2;i++)blink(c,i,p[LIDS]);
        if(dress!=0)Art.dress(c,center,58,518,dress);
        c.restore();
        if(p[WAVE]>.01f)greet(c,p);
        c.restore();
    }
    private void blink(Canvas c,int i,float amount){
        c.save();c.translate(eyes[2*i],eyes[2*i+1]);
        if(amount<.99f){
            float gap=24*(1-amount);
            clip.reset();clip.addRect(-56,-50,56,50,Path.Direction.CW);
            clip.addOval(-31,-gap,31,gap,Path.Direction.CCW);
            c.clipPath(clip);
        }
        c.translate(-closed[2*i],-closed[2*i+1]);lids[i].put(c,ink);
        c.restore();
    }
    private void foot(Canvas c,float[] p,boolean west){
        float cx=fluffy?(west?266:338):(west?273:354);
        float dx=p[west?PLANT_L:PLANT_R]*1000/1.61f;
        float step=-(float)asin(max(-.8f,min(.8f,dx/157)));
        float wave=west?p[WAVE]:0;
        float up=41*p[west?LEFT:RIGHT]+wave*92;
        c.save();c.translate(cx,450-up+157*(1-(float)cos(step)));
        c.rotate((float)toDegrees(step)+(west?23*p[REACH]:0));
        c.translate(-cx,-450);
        ink.setAlpha(round(255*(1-ease(.22f,.66f,wave))));
        (west?left:right).put(c,ink);ink.setAlpha(255);c.restore();
    }
    private void greet(Canvas c,float[] p){
        float a=p[WAVE];
        c.save();c.translate((fluffy?253:264)-a*50,518-107*a);
        c.rotate(-13+17*a+13*p[SWING]);c.scale(.67f+.33f*a,.67f+.33f*a);
        c.translate(fluffy?-180:-175,fluffy?-373:-381);
        ink.setAlpha(round(255*ease(.15f,.48f,a)));
        pad.put(c,ink);ink.setAlpha(255);c.restore();
    }
}
