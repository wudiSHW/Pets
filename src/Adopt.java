package studio.pawpal.offline;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import static studio.pawpal.offline.Kit.*;

/** Both entry points share this gallery. Looking at a pet never changes the active profile. */
final class Adopt {
    final Home h;
    final Creator flow;
    Adopt(Creator flow){this.flow=flow;h=flow.h;}

    void show(){
        h.sheet(2,"添加宠物",flow::quit);
        LinearLayout label=h.box(false);
        label.addView(h.text("选一只猫咪",21,INK,true));
        label.addView(new Space(h),weight(false,1));
        label.addView(h.text("点开看看它的动作",12,SUB,false));
        h.add(label,36,1);
        LinearLayout pair=h.box(false);
        boolean compact=h.getResources().getDisplayMetrics().heightPixels/h.density<665;
        int height=compact?231:270;
        h.add(pair,height,10);
        for(Kitten k:Kitten.values()){
            if(pair.getChildCount()>0)h.gap(pair,12);
            boolean saved=k.adopted(h.book);
            String name=k.nickname(h.book);
            FrameLayout tile=new FrameLayout(h);
            GradientDrawable gradient=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{k.top,k.bottom});
            gradient.setCornerRadius(h.px(23));tile.setBackground(gradient);tile.setClipToOutline(true);
            pair.addView(tile,weight(false,1));
            h.place(tile,new Portrait(h,k),F,h.px(height-69),Gravity.TOP,0,0);
            LinearLayout info=h.box(false);h.pad(info,12,0);
            LinearLayout column=h.box(true);
            TextView nickname=h.text(name,18,INK,true);
            nickname.setSingleLine();nickname.setEllipsize(android.text.TextUtils.TruncateAt.END);
            nickname.setGravity(Gravity.START|16);column.addView(nickname,F,W);h.gap(column,3);
            TextView coat=h.text(k.coat,12,k.accent,false);coat.setGravity(Gravity.START|16);
            column.addView(coat,F,W);info.addView(column,weight(false,1));h.gap(info,3);
            Mark arrow=h.mark("next",k.accent);arrow.setBackground(h.round(0xeaffffff,20));h.pad(arrow,7,7);
            info.addView(arrow,h.px(30),h.px(30));
            h.place(tile,info,F,h.px(57),Gravity.BOTTOM,0,10);
            if(saved){
                TextView tag=h.text(k.id.equals(h.book.id)?"陪伴中":"已添加",11,k.accent,true);
                tag.setBackground(h.round(0xf3ffffff,14));h.pad(tag,9,4);
                h.place(tile,tag,W,W,Gravity.TOP|Gravity.LEFT,9,8);
            }
            tile.setContentDescription(name+"，"+k.coat+"，"+(saved?"已添加，查看":"预览并添加"));
            h.press(tile,()->preview(k));
        }
        h.gap(h.content,compact?5:12);
        h.subtitle("用自己的照片生成");
        TextView hint=h.text("选 1–3 张同一只宠物的照片，首张建议用清晰正脸。",13,SUB,false);
        hint.setGravity(Gravity.START);hint.setLineSpacing(h.px(3),1);h.add(hint,W,3);
        LinearLayout actions=h.box(false);h.add(actions,54,14);
        photoButton(actions,"album","从相册选择",true);
        h.gap(actions,10);
        photoButton(actions,"camera","拍一张照片",false);
        h.note("第二张可用走路侧影，第三张可用睡姿。照片仅在本机处理，确认后保存抠图。");
    }

    void photoButton(LinearLayout group,String icon,String label,boolean album){
        LinearLayout item=h.box(false);int color=album?WHITE:RED;
        item.setBackground(h.round(album?RED:PALE,18));
        item.addView(h.mark(icon,color),h.px(20),h.px(20));h.gap(item,6);
        item.addView(h.text(label,14.5f,color,true));group.addView(item,weight(false,1));
        h.press(item,()->flow.pick(!album));
    }

    void preview(Kitten k){
        Book b=h.book;boolean saved=k.adopted(b);
        String nickname=k.nickname(b);
        h.sheet(2,saved?"陪伴预览":"认识"+k.name,this::show);
        Stage scene=Stage.preview(h,b,k.id);
        scene.setBackground(h.round(WHITE,23));scene.setClipToOutline(true);
        scene.pat=()->scene.play(scene.motion==Motion.SLEEP?Motion.WAKE:Motion.PAT);
        scene.walk=()->scene.play(Motion.STROLL);
        h.add(scene,h.getResources().getDisplayMetrics().heightPixels/h.density<665?191:236,3);
        scene.play(Motion.HELLO);
        LinearLayout row=h.box(false);h.add(row,43,10);
        int[] acts={Motion.HELLO,Motion.STROLL,Motion.PAT,Motion.SLEEP};
        for(int act:acts){
            if(row.getChildCount()>0)h.gap(row,7);
            TextView play=h.text(Book.ACTS[act],14,k.accent,true);
            play.setBackground(h.round(k.bottom,15));row.addView(play,weight(false,1));
            h.press(play,()->scene.play(act));
        }
        if(saved){
            h.subtitle(nickname+"  ·  "+Book.TRAITS[b.prefs.getInt(k.id+"trait",k.trait)]);
            h.note("它已经在「我的宠物」里了，可以在宠物档案里修改名字和性格。");
            h.button(k.id.equals(b.id)?"回到首页":"切换到"+nickname,true,()->{b.choose(k.id);h.home();});
        }else{
            h.subtitle("给它取个名字");
            EditText input=h.input("最多 8 个字",nickname,8);input.setSelectAllOnFocus(true);
            int[] type={k.trait};
            h.tabs(Book.TRAITS,type[0],i->type[0]=i);
            h.button("确认添加，带它回家",true,()->{
                String name=input.getText().toString().trim();
                if(name.isEmpty()){input.requestFocus();input.setError("请给它起个名字");return;}
                if(!k.adopted(b))b.init(k.id,name,type[0],0);
                b.choose(k.id);flow.reset();h.home();h.act(Motion.HELLO);
            });
            h.note(k.detail+"。名字和性格随时可改。");
        }
    }

    static final class Portrait extends View {
        final Bitmap cat;
        final float offset;
        final Paint paint=new Paint(3);
        final Path shine=Mark.parse("star");
        Portrait(Home h,Kitten k){super(h);cat=k.pose(h,0,1);offset=k==Kitten.CLOUD?.036f:.012f;}
        void star(Canvas c,float x,float y,float r){
            c.save();c.translate(x,y);c.scale(r/24,r/24);c.translate(-12,-12);c.drawPath(shine,paint);c.restore();
        }
        protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight(),x=w*.5f;
            paint.setColor(0x48ffffff);c.drawOval(-w*.4f,h*.74f,w*1.4f,h*2,paint);
            paint.setColor(0xefffffff);
            star(c,w*.135f,h*.32f,w*.12f);star(c,w*.84f,h*.20f,w*.08f);
            c.drawCircle(w*.18f,h*.19f,w*.014f,paint);c.drawCircle(w*.90f,h*.3f,w*.012f,paint);
            float size=Math.min(w*1.035f,h*.88f),foot=h*.945f;
            Art.shadow(c,x,foot-size*.035f,size*.39f);
            paint.setColor(WHITE);Art.fit(c,cat,x-size*offset,foot,size,size,paint);
        }
    }
}
