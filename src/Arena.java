package studio.pawpal.offline;
import android.graphics.*;
import android.view.*;
import static java.lang.Math.*;
import static studio.pawpal.offline.Duel.*;

final class Arena extends View {
    static final int PAPER=0xffffefd0,INK=0xff482615,GOLD=0xffffce69,JADE=0xff157064,RED=0xffac381d;
    final int[] colors={RED,0xff95501b,0xff276388,JADE};
    final Paint pen=new Paint(3);
    final RectF box=new RectF();
    final Match m;
    final Bitmap bg;
    final Duel d;
    float sx,sy;
    int left,top,right,bottom;
    Arena(Match match){
        super(match.v);m=match;d=m.d;bg=Art.read(m.v,"arena.png",1);
        setClickable(true);setContentDescription("双宠论武，点选手牌，再点锁定");
        setOnApplyWindowInsetsListener((v,i)->{
            left=i.getSystemWindowInsetLeft();right=i.getSystemWindowInsetRight();
            top=i.getSystemWindowInsetTop();bottom=i.getSystemWindowInsetBottom();return i;
        });
    }
    void panel(Canvas c,float x,float y,float w,float h,float r,int fill,int edge){
        box.set(x,y,x+w,y+h);pen.setColor(fill);c.drawRoundRect(box,r,r,pen);
        if(edge!=0){
            pen.setColor(edge);pen.setStrokeWidth(2);pen.setStyle(Paint.Style.STROKE);
            c.drawRoundRect(box,r,r,pen);pen.setStyle(Paint.Style.FILL);
        }
    }
    void txt(Canvas c,String s,float x,float y,float size,int color,float max){
        pen.setColor(color);pen.setTextSize(size);pen.setTextAlign(Paint.Align.CENTER);
        pen.setFakeBoldText(true);float width=pen.measureText(s);
        if(width>max)pen.setTextSize(size*max/width);
        c.drawText(s,x,y-(pen.ascent()+pen.descent())*.5f,pen);
    }
    void ring(Canvas c,float x,float y,float r,int color,float width){
        pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(width);pen.setColor(color);
        c.drawCircle(x,y,r,pen);pen.setStyle(Paint.Style.FILL);
    }
    void scroll(Canvas c,float t){
        float w=getWidth(),h=getHeight(),a=m.phase==Match.OUT?min(1,t/.34f):min(1,t/.39f);
        float u=m.phase==Match.OUT?Motion.ease(.64f,1.03f,t):Motion.ease(.82f,1.51f,t);
        if(u>=1)return;
        float r=(float)hypot(w,h)*.58f;
        c.save();c.translate(w/2,h/2);c.rotate((m.phase==Match.OUT?-1:1)*80*(1-a));
        float span=r*a*(1-u);
        panel(c,-span,-r,2*span,2*r,1,PAPER,0);
        for(int i:new int[]{-1,1}){
            panel(c,i*span-w*.016f,-r,w*.032f,2*r,5,INK,GOLD);
            panel(c,i*span-w*.005f,-r,w*.01f,2*r,2,0xffad601c,0);
        }
        if(span>w*.22f)txt(c,"双 宠 论 武",0,0,min(w,h)*.114f,RED,span*1.7f);
        c.restore();
    }
    protected void onDraw(Canvas c){
        float t=(m.now()-m.start)*.001f;
        int w=getWidth(),h=getHeight();
        if(w==0||h==0)return;
        boolean rotate=w<h;
        if(m.phase!=Match.INTRO||t>.39f){
            c.save();
            if(rotate){c.translate(w,0);c.rotate(90);}
            int width=rotate?h:w,height=rotate?w:h;
            box.set(0,0,width,height);c.drawBitmap(bg,null,box,pen);
            float l=rotate?top:left,b=rotate?right:bottom,r=rotate?bottom:right,a=rotate?left:top;
            c.translate(l,a);sx=(width-l-r)/1000;sy=(height-a-b)/500;
            c.scale(sx,sy);
            stage(c,t);
            c.restore();
        }
        if(m.phase==Match.INTRO||m.phase==Match.OUT)scroll(c,t);
        if(isShown())postInvalidateOnAnimation();
    }
    void stats(Canvas c,int side,boolean old){
        Pet p=d.p[side];float x=side==0?28:625;
        int hp=old?m.beforeHp[side]:p.hp,qi=old?m.beforeQi[side]:p.qi,shield=old?m.beforeShield[side]:p.shield;
        panel(c,x,9,347,85,17,0xeb392417,GOLD);
        txt(c,m.names[side]+(m.mine==side?" · 我":""),x+96,30,22,PAPER,163);
        txt(c,SCHOOL[p.school]+"  "+STYLE[p.school],x+261,30,17,GOLD,146);
        panel(c,x+16,47,251,10,5,0xff765141,0);
        if(hp>0)panel(c,x+16,47,25.1f*hp,10,5,0xffff6f4f,0);
        txt(c,hp+" / 10",x+305,52,16,PAPER,67);
        for(int k=0;k<4;k++){
            pen.setColor(k<qi?0xff51e5b4:0xff826552);c.drawCircle(x+26+21*k,75,7,pen);
            ring(c,x+26+21*k,75,7,0xffffd593,1);
        }
        txt(c,"内力 "+qi,x+139,75,16,PAPER,65);
        txt(c,"护体 "+shield+" 层",x+275,75,18,GOLD,111);
        if(!old&&(p.charge||p.bonus>0||p.spikes>0))txt(c,p.charge?"蓄力中":p.bonus>0?"下击 +1":"反伤待发",x+197,75,13,Color.WHITE,55);
    }
    void actor(Canvas c,int side,float t){
        int sign=side==0?1:-1;
        boolean show=m.phase==Match.SHOW;
        int id=d.used[side],type=type(id);
        float wave=show?(float)sin(PI*Motion.ease(.36f,1.57f,t)):0;
        boolean attack=type==0&&id!=5||d.fired[side];
        float dash=wave*(attack?152:type==2?-63:0);
        float leap=wave*(attack?29:type==2?(d.p[side].school==2?48:29):4);
        float x=(side==0?270:730)+sign*dash;
        if(m.phase==Match.INTRO)x-=sign*270*(1-Motion.ease(.74f,1.54f,t));
        float foot=330;
        Art.shadow(c,x,foot,118);
        Stage pet=m.v.room.actors[side];
        c.save();c.translate(x,foot-leap);
        c.rotate(sign*(attack?wave*10:-wave*8));
        float size=249;
        if(m.phase==Match.WIN&&d.winning==side)size+=11;
        if(side==0)c.scale(-1,1);
        c.translate(-size/2,-size*.95f);
        float clock=m.now()%60000*.001f;
        if(m.phase==Match.WIN)pet.visitorPose(c,size,clock,-.65f,false);
        else{
            float impact=show&&d.loss[side]>0?(float)sin(PI*Motion.ease(.85f,1.33f,t)):0;
            pet.duelPose(c,size,clock,attack?0:id==5?3:type,wave,impact,d.p[side].school);
        }
        c.restore();
        if(show&&t>.35f&&t<1.9f){
            if(type==1||d.blocked[side]>0){
                pen.setColor(0x36ffb720);c.drawCircle(x,217,116,pen);
                ring(c,x,217,113,GOLD,5);ring(c,x,217,119,0xfffff3ab,2);
            }
            for(int k=0;k<14;k++){
                float angle=k*6.283f/14+t;
                float radius=40+78*wave;
                pen.setColor(type==3?0xff4ce6b1:type==2?0xffd3faff:GOLD);
                c.drawCircle(x+radius*(float)cos(angle),215+radius*(float)sin(angle),3+k%4,pen);
            }
            if(attack&&wave>.55f)for(int k=0;k<3;k++){
                pen.setStrokeWidth(6);pen.setColor(k==1?Color.WHITE:GOLD);
                c.drawLine(x+sign*58,170+k*14,x+sign*125,135+k*14,pen);
            }
        }
        if(show&&t>.84f){
            int loss=d.loss[side];
            String damage=loss==0?(d.blocked[side]>0?"抵挡":d.dodge[side]>0?"闪避":"守住"):loss<0?"+"+(-loss):"−"+loss;
            x=side==0?100:900;
            float y=191-47*Motion.ease(.84f,1.43f,t);
            panel(c,x-45,y-20,90,40,18,loss>0?RED:JADE,GOLD);
            txt(c,damage,x,y,26,Color.WHITE,83);
        }
    }
    void stage(Canvas c,float t){
        boolean show=m.phase==Match.SHOW;
        for(int i=0;i<2;i++)actor(c,i,t);
        stats(c,0,show&&t<.86f);stats(c,1,show&&t<.86f);
        panel(c,393,12,214,68,16,PAPER,0xffba7735);
        txt(c,"第 "+min(3,d.round-(show?1:0))+" 回合",500,33,24,INK,197);
        String line="先手签 · "+m.names[d.lot];
        if(m.phase==Match.SELECT)line=m.localHash!=null?"已锁定 · 等对方":m.remoteHash!=null?"对方已锁定 · "+max(0,10-(int)t)+" s":"选牌  "+max(0,10-(int)t)+" s";
        txt(c,line,500,62,17,RED,194);
        if(m.phase==Match.WIN||m.phase==Match.OUT&&d.winning>=0){
            panel(c,234,342,532,125,18,0xf4362118,GOLD);
            txt(c,m.names[d.winning]+"  胜",500,379,36,GOLD,492);
            txt(c,SCHOOL[d.p[d.winning].school]+"  ·  "+d.reason+"取胜    "+d.p[0].hp+" ∶ "+d.p[1].hp,500,432,22,PAPER,488);
        }else if(show){
            panel(c,193,352,614,127,18,0xf03c2012,GOLD);
            float turn=abs((float)cos(PI*min(1,t/.54f)));
            for(int i=0;i<2;i++){
                float x=355+i*290;
                c.save();c.scale(max(.01f,turn),1,x,395);
                panel(c,x-132,366,264,56,11,PAPER,GOLD);
                txt(c,t<.27f?"封 招":NAME[d.used[i]],x,394,29,colors[type(d.used[i])],243);c.restore();
            }
            txt(c,t>1.16f?d.line:"同时揭招",500,448,22,GOLD,565);
        }else if(m.phase==Match.SELECT){
            hand(c);
        }
    }
    final Path glyph=new Path();
    void emblem(Canvas c,float x,float y,int kind){
        c.save();c.translate(x,y);pen.setColor(PAPER);
        if(kind==0){
            c.drawOval(-6,-1,6,8,pen);
            for(int i=0;i<4;i++)c.drawCircle(-8+5.3f*i,i==0||i==3?-2:-7,2.4f,pen);
        }else if(kind==1){
            glyph.reset();glyph.moveTo(0,-10);glyph.lineTo(9,-6);glyph.quadTo(9,6,0,10);
            glyph.quadTo(-9,6,-9,-6);glyph.close();c.drawPath(glyph,pen);
            pen.setColor(colors[1]);c.drawRect(-1,-6,1,6,pen);
        }else if(kind==2){
            pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(2);
            for(int j=-1;j<=1;j++){
                glyph.reset();glyph.moveTo(-10,j*5+2);glyph.cubicTo(-4,j*5-5,4,j*5+5,10,j*5-3);c.drawPath(glyph,pen);
            }
            pen.setStyle(Paint.Style.FILL);
        }else{
            for(int i=-1;i<=1;i++){
                c.save();c.rotate(46*i,0,7);c.drawOval(-3,-10,3,7,pen);c.restore();
            }
        }
        c.restore();
    }
    void hand(Canvas c){
        Pet p=d.p[m.mine];
        int id=p.hand[m.selected];
        String hint=id==5&&d.round==3?"末回合无法蓄力":p.qi<COST[id]?"内力不足":DESC[id];
        panel(c,369,268,262,63,15,0xe83d2719,GOLD);
        txt(c,hint,500,286,19,Color.WHITE,247);
        txt(c,"先手签 "+m.names[d.lot]+"   ·   回气 +"+m.near,500,313,15,GOLD,244);
        for(int i=0;i<4;i++){
            int card=p.hand[i],cat=type(card),accent=colors[cat];
            float x=176+164*i,y=i==m.selected?342:355;
            float u=Motion.ease(0,440,m.now()-m.flip);
            c.save();
            if((m.discard<0||m.discard==i)&&u<1)c.scale(max(.03f,abs((float)cos(u*PI))),1,x+78,y);
            if(i==m.selected||RARE[card]==2){
                panel(c,x-4,y-4,164,145,16,0x95ffbc30,GOLD);
                if(RARE[card]==2)for(int k=0;k<9;k++){
                    pen.setColor(0xfffff39b);c.drawCircle(x+k*19,y-5-(float)sin(m.now()*.006+k)*5,3,pen);
                }
            }
            panel(c,x,y,156,137,12,p.legal(i,d.round)?PAPER:0xffd4c3ab,i==m.selected?RED:0xff955a30);
            panel(c,x+7,y+7,142,30,8,accent,0);
            emblem(c,x+27,y+22,cat);
            txt(c,TYPE[cat]+"  ·  "+new String[]{"普通","稀有","传说"}[RARE[card]],x+90,y+22,16,Color.WHITE,106);
            txt(c,NAME[card],x+78,y+62,26,INK,143);
            txt(c,DESC[card],x+78,y+91,16,accent,143);
            txt(c,"内力 "+COST[card]+(i==m.selected?"  ✓":""),x+78,y+117,17,INK,140);
            c.restore();
        }
        panel(c,15,375,142,85,16,0xfdfce6c1,INK);
        txt(c,p.redrawn?"已重抽":"重抽",86,402,23,INK,128);
        txt(c,p.redrawn?"本局已用":"弃选中牌",86,435,16,INK,128);
        panel(c,843,375,142,85,16,p.legal(m.selected,d.round)?RED:0xff756155,GOLD);
        txt(c,m.localHash==null?"锁定":"已锁定",914,417,26,Color.WHITE,129);
    }
    public boolean onTouchEvent(MotionEvent e){
        if(e.getAction()!=MotionEvent.ACTION_UP||m.phase!=Match.SELECT||m.localHash!=null||sx<=0)return true;
        boolean r=getWidth()<getHeight();
        float x=(r?e.getY()-top:e.getX()-left)/sx,y=(r?getWidth()-e.getX()-right:e.getY()-top)/sy;
        if(y<338)return true;
        if(x<164)m.redraw();
        else if(x>=836){
            if(d.p[m.mine].legal(m.selected,d.round))m.lock();
            else m.v.toast("请选择可用的招式");
        }else m.selected=max(0,min(3,(int)((x-172)/164)));
        performClick();return true;
    }
    public boolean performClick(){super.performClick();return true;}
}
