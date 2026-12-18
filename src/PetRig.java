package studio.pawpal.offline;

import android.graphics.*;
import static java.lang.Math.*;
import static studio.pawpal.offline.Motion.*;

/** Separate rigid parts, occluded at the joints. The stage is 1000 units tall,
 * soles at y=1000. The face rotates about the neck independently of the chest. */
final class PetRig {
    private final Paint ink=new Paint(3);
    private final Path temp=new Path();
    private final boolean cat;
    private final Eyes eyes;
    private final KittenRig illustrated;
    private Part head,chest,tail,legL,legR,mitten,earL,earR,belly;
    private float hinge=480,axis=500,ph=1000,pw=1000;
    private final Part[] lids=new Part[2];

    /** Build once, in the source's own color space. Soft joint boundaries remain
     * attached to their parent even where the underlying coat is translucent. */
    static final class Part {
        final RectF dst=new RectF();
        final Bitmap bitmap;
        Part(Bitmap src,Path outline,float feather){
            this(src,outline,feather,1000);
        }
        Part(Bitmap src,Path outline,float feather,float side){
            RectF box=new RectF();
            outline.computeBounds(box,true);
            box.inset(-2*feather,-2*feather);
            box.intersect(0,0,side,side);
            float sx=src.getWidth()/side,sy=src.getHeight()/side;
            int x=(int)(box.left*sx),y=(int)(box.top*sy);
            int w=max(1,(int)ceil(box.right*sx)-x),h=max(1,(int)ceil(box.bottom*sy)-y);
            bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(bitmap);c.translate(-x,-y);c.scale(sx,sy);
            Paint p=new Paint(3);
            if(feather>0)p.setMaskFilter(new BlurMaskFilter(feather,BlurMaskFilter.Blur.NORMAL));
            c.drawPath(outline,p);p.setMaskFilter(null);
            p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
            c.drawBitmap(src,null,new RectF(0,0,side,side),p);
            dst.set(x/sx,y/sy,(x+w)/sx,(y+h)/sy);
        }
        void put(Canvas c,Paint p){c.drawBitmap(bitmap,null,dst,p);}
    }
    PetRig(Bitmap src,Bitmap wave,Bitmap happy,boolean cat,String calibration,Kitten kitten){
        this.cat=cat;eyes=cat?null:Eyes.read(src,calibration);
        illustrated=kitten==null?null:new KittenRig(kitten,src,wave,happy);
        if(illustrated!=null)return;
        if(!cat){photoRig(src);return;}
        // The head ends at the blue neckerchief. Ear roots overlap the skull.
        Path q=new Path();
        q.moveTo(0,0);q.lineTo(791,0);q.lineTo(791,427);
        q.cubicTo(745,492,692,522,615,511);
        q.cubicTo(536,516,468,611,242,505);
        q.lineTo(0,530);q.close();head=new Part(src,q,5);
        q.reset();q.moveTo(121,127);q.lineTo(125,0);q.lineTo(347,0);q.lineTo(308,70);
        q.lineTo(203,190);q.close();earL=new Part(src,q,8);
        q.reset();q.moveTo(482,62);q.lineTo(530,0);q.lineTo(772,0);q.lineTo(764,199);
        q.lineTo(679,175);q.close();earR=new Part(src,q,9);
        q.reset();q.moveTo(205,409);q.lineTo(648,415);q.lineTo(701,507);
        q.lineTo(724,576);q.lineTo(719,582);q.lineTo(764,680);
        q.cubicTo(812,820,746,969,655,977);
        q.quadTo(627,985,602,966);q.lineTo(589,875);q.lineTo(279,875);
        q.lineTo(260,968);q.lineTo(0,1000);q.lineTo(0,523);
        q.lineTo(171,512);q.close();chest=new Part(src,q,3.2f);
        q.reset();q.moveTo(704,535);q.lineTo(769,428);q.lineTo(1000,411);
        q.lineTo(1000,1000);q.lineTo(653,1000);q.lineTo(673,769);q.lineTo(759,643);
        q.lineTo(735,584);q.close();tail=new Part(src,q,3);
        q.reset();q.addOval(277,728,600,893,Path.Direction.CW);belly=new Part(src,q,12);
        q.reset();q.moveTo(278,689);q.lineTo(425,728);q.lineTo(445,853);q.lineTo(441,982);
        q.quadTo(358,1012,272,980);q.quadTo(225,893,278,689);q.close();legL=new Part(src,q,6);
        q.reset();q.moveTo(448,695);q.lineTo(603,680);q.quadTo(663,858,606,1000);
        q.lineTo(439,992);q.lineTo(438,834);q.close();legR=new Part(src,q,6);
        q.reset();q.moveTo(194,468);q.cubicTo(142,314,339,277,368,450);
        q.cubicTo(375,500,349,574,344,689);
        q.lineTo(207,691);q.cubicTo(162,620,221,556,194,468);q.close();mitten=new Part(wave,q,6);
        for(int i=0;i<2;i++){
            float x=i==0?381:555,y=i==0?370:316;
            q.reset();q.addOval(x-64,y-60,x+64,y+60,Path.Direction.CW);
            lids[i]=new Part(happy,q,9);
        }
    }
    private void photoRig(Bitmap source){
        // Find the narrowest supported shoulder cross-section just below the
        // upper silhouette. Keep one solid backing for irregular cutouts.
        int w=source.getWidth(),h=source.getHeight();
        int[] row=new int[w];
        int best=Integer.MAX_VALUE;
        for(int i=42;i<=65;i+=2){
            source.getPixels(row,0,w,0,h*i/100,w,1);
            int a=0,b=w-1;
            while(a<b&&Color.alpha(row[a])<90)a++;
            while(b>a&&Color.alpha(row[b])<90)b--;
            int score=(b-a)+abs(i-54)*w/60;
            if(b-a>w*.27f&&score<best){
                best=score;hinge=i*10;axis=max(330,min(670,(a+b)*500f/w));
            }
        }
        if(eyes!=null){
            float[] pts=eyes.marks;
            float eyeLine=max(pts[1],pts[3])*1000;
            hinge=min(950,max(hinge,eyeLine+max(130,eyes.r*1400/h)));
            axis=(pts[0]+pts[2])*500;
        }
        pw=1000f*w/max(w,h);ph=1000f*h/max(w,h);
        Path q=new Path();q.moveTo(0,0);q.lineTo(1000,0);q.lineTo(1000,hinge-36);
        q.quadTo(axis,hinge+70,0,hinge-36);q.close();head=new Part(source,q,25);
        q.reset();q.moveTo(0,hinge-134);q.quadTo(axis,hinge-220,1000,hinge-134);
        q.lineTo(1000,1000);q.lineTo(0,1000);q.close();chest=new Part(source,q,20);
    }
    void draw(Canvas c,float[] p,int dress){
        if(illustrated!=null){illustrated.draw(c,p,dress);return;}
        if(!cat){drawPhoto(c,p,dress);return;}
        float dip=p[DIP]*1000,breath=p[BREATH],look=p[LOOK];
        // Tail in back; feet come down to fixed support points rather than
        // sliding along with the head. Shoulder counter-rotates on each step.
        c.save();c.rotate(p[TAIL]*.68f,718,874);tail.put(c,ink);c.restore();
        c.save();c.rotate(p[LEAN],448,933);c.translate(look*10,dip*.32f-breath*3);
        chest.put(c,ink);
        c.restore();
        // Fur behind the forelegs is revealed only as the wrist lifts.
        c.save();c.translate(437,854);c.scale(1.16f,1.12f);c.translate(-437,-799);
        belly.put(c,ink);c.restore();
        paw(c,p,false);paw(c,p,true);
        float turn=p[TILT]+p[LEAN]*.54f;
        c.save();
        float settle=ease(.075f,.12f,p[DIP])*p[NIGHT];
        c.translate(look*31-p[LEAN]*3-64*settle,dip+p[NOD]*1000+85*settle);
        c.rotate(turn,454,480);
        // Project the yaw and pitch about the neck. Pitch exposes the crown
        // while keeping the muzzle above the dish.
        c.save();c.translate(454,495);
        float pitch=max(0,p[NOD])*2.7f,yaw=look*.24f;
        c.scale((float)cos(yaw),(float)cos(pitch));c.translate(-454,-495);
        c.save();c.rotate(-5*p[EAR]+1.4f*breath,244,156);earL.put(c,ink);c.restore();
        c.save();c.rotate(3*p[EAR]-breath,634,147);earR.put(c,ink);c.restore();
        head.put(c,ink);
        if(p[LIDS]>.005f){closeEye(c,356,p[LIDS],0);closeEye(c,551,p[LIDS],1);}
        if(dress!=0)Art.dress(c,451,112,935,dress);
        c.restore();c.restore();
        if(p[WAVE]>.001f)wave(c,p);
    }
    private void paw(Canvas c,float[] p,boolean left){
        float side=left?-1:1,shoulder=left?362:524;
        float lift=(left?p[LEFT]:p[RIGHT])*62;
        float dx=1000*p[left?PLANT_L:PLANT_R];
        // A 205 unit shoulder-to-pad link swings around a fixed pivot. Offset
        // the shoulder in height so the planted pad stays on the carpet.
        float swing=-(float)toDegrees(asin(max(-.83f,min(.83f,dx/205))));
        float angle=swing+(left?1:0)*p[REACH]*24;
        float z=1+.00045f*lift;
        float y=lift-205*(1-(float)cos(toRadians(swing)))+(left?175*p[WAVE]:0);
        if(left)ink.setAlpha(round(255*(1-ease(.23f,.67f,p[WAVE]))));
        c.save();c.translate(shoulder+side*p[TWIST]*16,742-y);
        c.rotate(angle);c.scale(z,z);c.translate(-shoulder,-742);
        (left?legL:legR).put(c,ink);ink.setAlpha(255);c.restore();
    }
    private void wave(Canvas c,float[] p){
        float a=p[WAVE],swing=p[SWING];
        c.save();c.translate(337-86*a,856-157*a);
        c.rotate(-14+27*a+swing*14);c.scale(.76f+.27f*a,.76f+.27f*a);c.translate(-274,-641);
        ink.setAlpha((int)(255*ease(.12f,.48f,a)));mitten.put(c,ink);ink.setAlpha(255);c.restore();
    }
    private void closeEye(Canvas c,float x,float amount,int index){
        // Close along the natural lid line. The two patches share the coat of
        // the smiling pose, with separate eye sockets and feathered margins.
        c.save();c.translate(x,278);
        if(amount<.99f){
            float gap=62*(1-amount);
            temp.reset();temp.addRect(-90,-90,90,90,Path.Direction.CW);
            temp.addOval(-62,-gap,62,gap,Path.Direction.CCW);
            c.clipPath(temp);
        }
        c.rotate(16.8f);c.scale(1.12f,1.12f);
        c.translate(index==0?-381:-555,index==0?-370:-316);
        lids[index].put(c,ink);c.restore();
    }
    private void drawPhoto(Canvas c,float[] p,int dress){
        // Work in the original aspect ratio. The base stands still while the
        // upper part follows the interaction; avoid inventing facial landmarks.
        float step=p[WALK]*p[STRIDE];
        c.save();c.translate(500-pw/2,1000-ph);
        c.translate(0,-abs(step)*13);
        c.rotate(p[LEAN]*.52f,pw*.5f,ph*.94f);
        c.save();c.scale(pw/1000,ph/1000);chest.put(c,ink);c.restore();
        float hx=axis*pw/1000,hy=hinge*ph/1000;
        c.translate(pw*(p[LOOK]*.025f-.015f*p[WAVE]),ph*(p[NOD]*.32f+p[DIP]*.25f-.006f*p[BREATH]));
        c.rotate(p[TILT]*.48f+p[SWING]*2.2f+step*1.3f,hx,hy);
        c.save();c.scale(pw/1000,ph/1000);head.put(c,ink);c.restore();
        if(eyes!=null)eyes.draw(c,pw,ph,p[LIDS],p[NIGHT]>.05f);
        if(dress!=0)Art.dress(c,hx,ph*.1f,min(pw,ph*1.1f),dress);
        c.restore();
    }
}
