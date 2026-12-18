package studio.pawpal.offline;
import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import android.content.res.ColorStateList;
import static android.view.ViewGroup.LayoutParams.*;

class Kit extends Activity {
    static final int INK=0xff402d26,SUB=0xff876f62,FADE=0xffa8988e,RED=0xfff56b37,CREAM=0xfffff9f2,
        WHITE=0xffffffff,PALE=0xffffeadc,LINE=0xfff3ebe4;
    static final int F=MATCH_PARENT,W=WRAP_CONTENT,CTR=Gravity.CENTER;
    FrameLayout base;
    Book book;
    Runnable previous;
    int page;
    LinearLayout content;
    float density;
    int px(float n){return Math.round(n*density);}
    protected void onCreate(Bundle saved){
        super.onCreate(saved);
        book=new Book(this);
        density=getResources().getDisplayMetrics().density;
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        base=new FrameLayout(this);
        base.setBackgroundColor(WHITE);
        setContentView(base);
        base.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
            return i.consumeSystemWindowInsets();
        });
    }
    void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}
    void pad(View v,int x,int y){v.setPadding(px(x),px(y),px(x),px(y));}
    GradientDrawable round(int color,int radius){
        GradientDrawable bg=new GradientDrawable();bg.setColor(color);bg.setCornerRadius(px(radius));return bg;
    }
    void press(View v,Runnable run){
        v.setForeground(new RippleDrawable(ColorStateList.valueOf(0x20a66030),null,round(WHITE,22)));
        v.setOnClickListener(t->run.run());
    }
    TextView text(String s,float size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextColor(color);t.setTextSize(size);t.setGravity(CTR);
        t.setIncludeFontPadding(false);t.getPaint().setFakeBoldText(bold);return t;
    }
    LinearLayout box(boolean vertical){
        LinearLayout l=new LinearLayout(this);l.setOrientation(vertical?1:0);l.setGravity(CTR);return l;
    }
    ImageView pic(Bitmap img){
        ImageView v=new ImageView(this);v.setImageBitmap(img);v.setScaleType(ImageView.ScaleType.FIT_CENTER);return v;
    }
    static LinearLayout.LayoutParams size(int w,int h){return new LinearLayout.LayoutParams(w,h);}
    static LinearLayout.LayoutParams weight(boolean vertical,float n){return new LinearLayout.LayoutParams(vertical?F:0,vertical?0:F,n);}
    void gap(LinearLayout l,int n){l.addView(new Space(this),l.getOrientation()==1?1:px(n),l.getOrientation()==1?px(n):1);}
    void place(FrameLayout frame,View v,int width,int height,int gravity,int x,int y){
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(width,height,gravity);
        if((gravity&7)==Gravity.RIGHT)p.rightMargin=px(x);else p.leftMargin=px(x);
        if((gravity&112)==Gravity.BOTTOM)p.bottomMargin=px(y);else p.topMargin=px(y);
        frame.addView(v,p);
    }
    Mark mark(String type,int color){return new Mark(this,type,color);}
    Mark icon(String type,String a11y,Runnable action){
        Mark m=mark(type,INK);m.setContentDescription(a11y);m.setBackground(round(0xf7ffffff,30));pad(m,10,10);press(m,action);return m;
    }
    void clear(int index,Runnable back){
        View focus=getCurrentFocus();
        if(focus!=null)getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(focus.getWindowToken(),0);
        base.removeAllViews();content=null;base.setBackgroundColor(CREAM);page=index;previous=back;
    }
    void sheet(int index,String title,Runnable back){
        clear(index,back);
        LinearLayout wrap=box(true);base.addView(wrap,F,F);
        FrameLayout head=new FrameLayout(this);
        place(head,text(title,19,INK,true),F,F,CTR,0,0);
        place(head,icon("back","返回",back),px(40),px(40),Gravity.LEFT|16,16,0);
        wrap.addView(head,F,px(60));
        ScrollView scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        wrap.addView(scroll,weight(true,1));content=box(true);pad(content,19,10);
        scroll.addView(content,F,W);content.setPadding(px(19),px(6),px(19),px(35));
    }
    void add(View v,int h,int space){
        gap(content,space);content.addView(v,F,h<0?h:px(h));
    }
    void subtitle(String s){
        TextView v=text(s,17,INK,true);v.setGravity(Gravity.LEFT|16);add(v,33,13);
    }
    TextView note(String s){
        TextView v=text(s,13,SUB,false);v.setLineSpacing(px(3),1);v.setGravity(Gravity.LEFT|16);add(v,W,9);return v;
    }
    TextView button(String s,boolean main,Runnable run){
        TextView b=text(s,16,main?WHITE:RED,true);
        b.setBackground(round(main?RED:PALE,25));press(b,run);add(b,50,13);return b;
    }
    LinearLayout tile(){
        LinearLayout l=box(false);l.setBackground(round(WHITE,19));pad(l,15,9);add(l,W,10);return l;
    }
    void item(String glyph,String title,String summary,Runnable run){
        LinearLayout l=tile();
        l.addView(mark(glyph,RED),px(24),px(24));gap(l,12);
        LinearLayout middle=box(true);middle.setMinimumHeight(px(43));
        TextView t=text(title,15,INK,true);t.setGravity(Gravity.LEFT|16);middle.addView(t,F,W);
        if(!summary.isEmpty()){
            gap(middle,3);t=text(summary,12,SUB,false);t.setGravity(Gravity.LEFT|16);middle.addView(t,F,W);
        }
        l.addView(middle,new LinearLayout.LayoutParams(0,W,1));
        l.addView(mark("next",FADE),px(17),px(17));press(l,run);
    }
    void toggle(String title,String desc,boolean value,java.util.function.Consumer<Boolean> change){
        LinearLayout l=tile(),inner=box(true);
        TextView t=text(title,15,INK,true);t.setGravity(3);inner.addView(t,F,W);
        if(desc.length()>0){gap(inner,3);t=text(desc,12,SUB,false);t.setGravity(3);inner.addView(t,F,W);}
        l.addView(inner,new LinearLayout.LayoutParams(0,W,1));
        Switch sw=new Switch(this);sw.setContentDescription(title);sw.setChecked(value);l.addView(sw,W,px(44));
        sw.setOnCheckedChangeListener((v,on)->change.accept(on));press(l,sw::toggle);
    }
    void tabs(String[] list,int selected,java.util.function.IntConsumer change){
        LinearLayout group=box(false);add(group,46,12);group.setBackground(round(0xfff4ebe2,18));pad(group,4,4);
        for(int i=0;i<list.length;i++){
            int index=i;
            TextView t=text(list[i],14,i==selected?RED:SUB,true);
            if(i==selected)t.setBackground(round(WHITE,15));
            group.addView(t,weight(false,1));press(t,()->{
                for(int j=0;j<group.getChildCount();j++){
                    TextView el=(TextView)group.getChildAt(j);
                    el.setBackground(j==index?round(WHITE,15):null);el.setTextColor(j==index?RED:SUB);
                }
                change.accept(index);
            });
        }
    }
    EditText input(String hint,String initial,int length){
        EditText e=new EditText(this);e.setTextSize(16);e.setTextColor(INK);e.setHintTextColor(FADE);e.setSingleLine();
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(length)});e.setText(initial);e.setHint(hint);
        e.setBackground(round(WHITE,18));pad(e,17,8);add(e,52,10);return e;
    }
    void confirm(String title,String message,String yes,Runnable action){
        new AlertDialog.Builder(this).setTitle(title).setMessage(message).setNegativeButton("取消",null).setPositiveButton(yes,(d,i)->action.run()).show();
    }
    public void onBackPressed(){if(previous!=null)previous.run();else moveTaskToBack(true);}
}

final class Mark extends View {
    String type;
    int color;
    static final String HEART="M12 21 C9 18 2 14 2 8 C2 2 9 1 12 6 C15 1 22 2 22 8 C22 14 15 18 12 21 Z";
    static String path(String name){
        switch(name){
            case "wave":return "M3 10 L3 14 M7.5 6 L7.5 18 M12 3 L12 21 M16.5 8 L16.5 16 M21 10 L21 14";
            case "mic":return "M9 6 Q9 2 12 2 Q15 2 15 6 L15 11 Q15 14 12 14 Q9 14 9 11 Z M5 10 Q5 18 12 18 Q19 18 19 10 M12 18 L12 22 M9 22 L15 22";
            case "movie":return "M3 7 Q3 5 5 5 L13 5 Q15 5 15 7 L15 17 Q15 19 13 19 L5 19 Q3 19 3 17 Z M15 10 L22 6 L22 18 L15 14";
            case "play":return "M6 4 L20 12 L6 20 Z";
            case "stop":return "M5 5 L19 5 L19 19 L5 19 Z";
            case "sound":case "mute":return "M3 9 L7 9 L12 5 L12 19 L7 15 L3 15 Z "+(name.equals("sound")?"M16 8 Q19 12 16 16 M19 5 Q25 12 19 19":"M16 10 L21 15 M16 15 L21 10");
            case "camera":return "M5 6 L8 6 L10 3 L14 3 L16 6 L19 6 Q22 6 22 9 L22 17 Q22 20 19 20 L5 20 Q2 20 2 17 L2 9 Q2 6 5 6 Z";
            case "back":return "M15 5 L8 12 L15 19";
            case "next":return "M9 5 L16 12 L9 19";
            case "down":return "M5 9 L12 16 L19 9";
            case "close":return "M6 6 L18 18 M6 18 L18 6";
            case "plus":return "M12 5 L12 19 M5 12 L19 12";
            case "album":return "M4 16 L9 11 L14 16 L17 13 L21 17";
            case "desktop":return "M10 18 L14 18 M10 5 L14 5";
            case "me":return "M4 21 C4 12 20 12 20 21 Z";
            case "chat":return "M6 19 Q2 17 2 12 C2 0 22 0 22 12 Q22 21 11 20 L5 22 Z M8 11 L8 12 M12 11 L12 12 M16 11 L16 12";
            case "sun":return "M12 1 L12 3 M12 21 L12 23 M1 12 L3 12 M21 12 L23 12 M4 4 L6 6 M18 18 L20 20 M4 20 L6 18 M18 6 L20 4";
            case "star":return "M12 2 Q13 11 22 12 Q13 13 12 22 Q11 13 2 12 Q11 11 12 2 Z";
            case "clean":return "M12 1 Q20 11 20 15 C20 25 4 25 4 15 Q4 11 12 1 Z";
            case "paw":return "M4 18 Q4 15 9 11 Q12 8 15 11 Q20 15 20 18 Q20 22 16 21 Q12 20 8 21 Q4 22 4 18 Z";
            case "food":return "M2 10 L22 10 Q21 21 12 21 Q3 21 2 10 Z M6 7 Q6 4 9 4 Q10 1 14 4 Q18 3 19 7 Z";
            case "smile":return "M7 14 Q12 21 17 14 M8 8 L8 10 M16 8 L16 10";
            default:return HEART;
        }
    }
    Mark(Context c,String type,int color){super(c);this.type=type;this.color=color;}
    static Path parse(String key){
        Path p=new Path();
        String[] parts=path(key).replaceAll("([MLCQ])","$1 ").split(" +");
        for(int i=0;i<parts.length;){
            String op=parts[i++];
            if(op.equals("Z")){p.close();continue;}
            float x=Float.parseFloat(parts[i++]),y=Float.parseFloat(parts[i++]);
            if(op.equals("M"))p.moveTo(x,y);
            else if(op.equals("L"))p.lineTo(x,y);
            else{
                float a=Float.parseFloat(parts[i++]),b=Float.parseFloat(parts[i++]);
                if(op.equals("Q"))p.quadTo(x,y,a,b);
                else p.cubicTo(x,y,a,b,Float.parseFloat(parts[i++]),Float.parseFloat(parts[i++]));
            }
        }
        return p;
    }
    protected void onDraw(Canvas c){
        float unit=Math.min(getWidth()-getPaddingLeft()*2,getHeight()-getPaddingTop()*2)/24f;
        c.translate(getWidth()/2f-12*unit,getHeight()/2f-12*unit);c.scale(unit,unit);
        Paint p=new Paint(3);p.setColor(color);p.setStrokeWidth(2);p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeCap(Paint.Cap.ROUND);
        if(!" heart food star paw clean ".contains(" "+type+" "))p.setStyle(Paint.Style.STROKE);
        c.drawPath(parse(type),p);
        switch(type){
            case "paw":for(int i=0;i<4;i++)c.drawOval(1+i*5.9f,(i==0||i==3)?6:1,5.5f+i*5.9f,(i==0||i==3)?12:7,p);break;
            case "sun":c.drawCircle(12,12,5,p);break;
            case "camera":c.drawCircle(12,13,4,p);break;
            case "me":c.drawCircle(12,7,4.3f,p);break;
            case "desktop":c.drawRoundRect(5,2,19,22,3,3,p);break;
            case "album":c.drawRoundRect(2.5f,3,21.5f,21,4,4,p);c.drawCircle(15,8,1.25f,p);break;
            case "smile":c.drawCircle(12,12,10,p);break;
        }
    }
}
