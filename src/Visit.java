package studio.pawpal.offline;

import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import static android.Manifest.permission.*;

public final class Visit extends Activity implements VisitLink.Events {
    static final int INK=0xff49352d,SUB=0xff836b60,RED=0xffbf4927,CREAM=0xfffffaf4;
    final Handler ui=new Handler(Looper.getMainLooper());
    Book book;
    LinearLayout body;
    BluetoothAdapter adapter;
    VisitLink link;
    Nearby radar;
    Parlor room;
    Match match;
    String battle="";
    TextView status,signal,play,ask,photo;
    CheckBox keep,sense;
    RadioGroup avatars;
    Guest me,friend;
    boolean host,demo,approved,accepted,transferred,ended,remember,confirmed,manual;
    int local,count,greetings,round,turn=-1,first,pose;
    String history,summary="",session,relation,winner="",pendingPhoto="";
    long heard,lastSignal,cue;
    AlertDialog dialog;
    UUID beacon;
    int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    GradientDrawable shape(int color,int r){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(r));return g;
    }
    TextView label(String s,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLineSpacing(dp(2),1);t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }
    <T extends View>T add(T v,int height,int margin){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,height<0?height:dp(height));
        p.topMargin=dp(margin);body.addView(v,p);return v;
    }
    TextView note(String text){return add(label(text,14,SUB,false),-2,10);}
    TextView action(String text,boolean primary,Runnable tap){
        TextView t=label(text,16,primary?Color.WHITE:RED,true);
        t.setGravity(Gravity.CENTER);t.setBackground(shape(primary?RED:0xffffeadd,17));
        t.setOnClickListener(v->tap.run());return add(t,49,10);
    }
    void page(String title){
        dismiss();
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        scroll.setBackgroundColor(CREAM);
        scroll.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(0,i.getSystemWindowInsetTop(),0,i.getSystemWindowInsetBottom());return i;
        });
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(21),dp(8),dp(21),dp(30));scroll.addView(body);
        TextView back=add(label("‹  返回      /      爪伴 · 附近",14,RED,true),42,0);
        back.setOnClickListener(v->onBackPressed());
        add(label(title,26,INK,true),-2,3);
        setContentView(scroll);
    }
    void dismiss(){if(dialog!=null){dialog.dismiss();dialog=null;}}
    void prompt(String title,String message,String ok,Runnable yes,Runnable no){
        dismiss();
        dialog=new AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setPositiveButton(ok,(d,i)->yes.run()).setNegativeButton("取消",(d,i)->no.run())
            .setOnCancelListener(d->no.run()).show();
    }
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    protected void onCreate(Bundle b){
        super.onCreate(b);
        book=new Book(this);
        adapter=getSystemService(BluetoothManager.class).getAdapter();
        history=book.id+"visitDiary";
        lobby();
    }
    void lobby(){
        page("带"+book.name()+"去串门");
        note("两台手机先在系统蓝牙中配对，再分别选择迎客和串门。请让双方都停留在本页。");
        ImageView img=new ImageView(this);img.setScaleType(ImageView.ScaleType.FIT_CENTER);
        img.setBackground(shape(0xffffefdf,24));add(img,146,14);
        avatars=null;
        String[] ids={Book.SAMPLE,Kitten.SILVER.id,Kitten.CLOUD.id};
        boolean custom=!Arrays.asList(ids).contains(book.id);
        img.setImageBitmap(Art.face(this,book,custom?ids[0]:book.id,0,2));
        if(custom){
            HorizontalScrollView choices=add(new HorizontalScrollView(this),-2,6);
            avatars=new RadioGroup(this);choices.addView(avatars);
            String[] titles={"奶盖","小暖","团子","我的抠图"};
            avatars.setOrientation(LinearLayout.HORIZONTAL);
            for(int i=0;i<4;i++){
                RadioButton rb=new RadioButton(this);rb.setText(titles[i]);rb.setTextSize(12);rb.setId(100+i);
                avatars.addView(rb);
            }
            avatars.setOnCheckedChangeListener((group,id)->img.setImageBitmap(Art.face(this,book,id==103?book.id:ids[id-100],0,2)));
            avatars.check(100);
            note("默认使用替身。选「我的抠图」将分享透明小图和眨眼位置，对方可截图。");
        }
        keep=add(new CheckBox(this),-2,4);keep.setText("记住这只朋友 · 双方同意后累计好感");
        sense=add(new CheckBox(this),-2,0);sense.setText("靠近时自动打招呼 · 可随时手动操作");sense.setChecked(true);
        action("开门迎客",true,()->prepare(true));
        action("去朋友家",false,()->prepare(false));
        action("单机试玩  ·  武侠决斗",false,()->{
            if(!prepareGuest())return;
            demo=host=true;friend=new Guest();friend.id=me.id.equals(Kitten.CLOUD.id)?Kitten.SILVER.id:Kitten.CLOUD.id;
            friend.name=Kitten.find(friend.id).name;friend.mood=new Random().nextInt(4);
            enter();
        });
        action("查看见闻卡",false,this::diary);
        note("我的门派印章   ·   "+Match.stamps(book));
        TextView settings=note("打开系统蓝牙设置  ›");
        settings.setTextColor(RED);settings.setOnClickListener(v->{
            try{startActivity(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS));}
            catch(Exception ex){toast("请手动打开系统蓝牙设置");}
        });
    }
    boolean prepareGuest(){
        String choice=avatars==null?book.id:new String[]{Book.SAMPLE,Kitten.SILVER.id,Kitten.CLOUD.id,"photo"}[avatars.getCheckedRadioButtonId()-100];
        try{me=Guest.make(book,choice,keep.isChecked());return true;}
        catch(Exception error){toast("抠图不可用，请选择替身");return false;}
    }
    boolean granted(String p){return checkSelfPermission(p)==0;}
    boolean sensorAllowed(){
        return sense.isChecked()&&(Build.VERSION.SDK_INT>=31?granted(host?BLUETOOTH_ADVERTISE:BLUETOOTH_SCAN):host||granted(ACCESS_FINE_LOCATION));
    }
    void prepare(boolean serving){
        if(adapter==null){toast("此设备没有蓝牙，可单机试玩");return;}
        if(!prepareGuest())return;
        host=serving;
        ArrayList<String> permissions=new ArrayList<>();
        if(Build.VERSION.SDK_INT>=31){
            if(!granted(BLUETOOTH_CONNECT))permissions.add(BLUETOOTH_CONNECT);
            if(sense.isChecked()&&!sensorAllowed())permissions.add(host?BLUETOOTH_ADVERTISE:BLUETOOTH_SCAN);
        }else if(!host&&sense.isChecked()&&!sensorAllowed())permissions.add(ACCESS_FINE_LOCATION);
        if(!permissions.isEmpty())requestPermissions(permissions.toArray(new String[0]),41);
        else connect();
    }
    public void onRequestPermissionsResult(int code,String[] keys,int[] results){
        super.onRequestPermissionsResult(code,keys,results);
        if(code==41)connect();
    }
    void connect(){
        if(Build.VERSION.SDK_INT>=31&&!granted(BLUETOOTH_CONNECT)){toast("双机串门需要附近设备连接权限");return;}
        try{
            if(!adapter.isEnabled()){toast("请先在系统设置中打开蓝牙");return;}
            if(host){begin(null);return;}
            ArrayList<BluetoothDevice> peers=new ArrayList<>(adapter.getBondedDevices());
            if(peers.isEmpty()){toast("请先在系统蓝牙设置中配对朋友的手机");return;}
            String[] names=new String[peers.size()];
            for(int i=0;i<peers.size();i++)names[i]=peers.get(i).getName()+" · "+peers.get(i).getAddress().substring(12);
            dialog=new AlertDialog.Builder(this).setTitle("选择已开门的朋友").setItems(names,(d,i)->begin(peers.get(i))).show();
        }catch(RuntimeException e){toast("请检查蓝牙及附近设备权限");}
    }
    void begin(BluetoothDevice peer){
        page(host?"门开啦":"正在敲门");
        status=note(host?"等朋友在另一部手机上选择「去朋友家」。90 秒后自动关门。":"请让朋友保持在迎客页…");
        action("取消连接",false,this::finish);
        link=new VisitLink(adapter,this);link.start(peer);
        ui.postDelayed(()->{if(room==null&&!ended)end("连接超时，请重新邀请");},95000);
    }
    public void ready(String name,String code){
        status.setText("已连接，正在等待双方同意");
        prompt(name+"  ·  "+code,"请核对两台手机的数字。接受后互发昵称、情绪和形象，也可能收到对方的抠图。\n\n我方展示  "+me.name+" · "+(me.custom()?"透明小图，可被截图":Kitten.find(me.id)==null?"奶盖":Kitten.find(me.id).name),
            "一致，接受",()->{approved=true;send(keep.isChecked()?"remember":"ok");exchange();},this::finish);
    }
    void send(String s){if(link!=null&&!ended)link.send(s,null);}
    void exchange(){
        if(!approved||!accepted||transferred)return;
        transferred=true;
        if(!remember)me.token="-";
        link.send(me.header(),me.bytes);
        status.setText("正在布置客厅…");
    }

    public void receive(String msg,byte[] raw){
        if(ended)return;
        try{
            if(room==null){
                if(!accepted&&(msg.equals("ok")||msg.equals("remember"))){
                    accepted=true;remember=msg.equals("remember")&&keep.isChecked();exchange();
                }else if(transferred&&msg.startsWith("pet|")){
                    friend=Guest.read(msg,raw);enter();
                }else throw new IOException();
                return;
            }
            heard=SystemClock.elapsedRealtime();
            if(msg.equals("ping"))return;
            if(msg.equals("bye")){end("朋友挥了挥爪，回家啦");return;}
            if(msg.startsWith("radar ")&&!host&&radar==null&&sensorAllowed()){
                sense(UUID.fromString(msg.substring(6)));return;
            }
            if(msg.startsWith("rssi ")&&host){
                auto(Integer.parseInt(msg.substring(5)));return;
            }
            if(msg.startsWith("wu2 ")){match.message(msg.split(" "));return;}
            if(match.busy())return;
            if(msg.equals("invite")){
                if(turn>=0){send("decline");return;}
                prompt("朋友伸出了爪子","要让两只宠物凑近打个招呼吗？","凑过去",()->request("hug"),()->send("decline"));return;
            }
            if(msg.equals("decline")){status.setText("朋友想再等一会儿");return;}
            if(msg.startsWith("snap ")){approvePhoto(UUID.fromString(msg.substring(5)).toString());return;}
            if(msg.startsWith("yes ")&&!pendingPhoto.isEmpty()&&msg.substring(4).equals(pendingPhoto)){
                pendingPhoto="";picture();return;
            }
            if(host&&msg.startsWith("do "))decide(msg.substring(3),1);
            if(!host&&msg.startsWith("event "))apply(msg.substring(6));
        }catch(Exception bad){end("收到不兼容的串门数据");}
    }
    void enter(){
        local=host?0:1;
        session=UUID.randomUUID().toString();
        remember=!me.token.equals("-")&&!friend.token.equals("-");
        if(remember){
            relation=book.id+"friend."+friend.token;
            count=book.prefs.getInt(relation,0)+1;
            book.prefs.edit().putInt(relation,count).apply();
        }
        page(demo?"双宠客厅 · 试玩":"双宠客厅");
        room=new Parlor(this,host?me:friend,host?friend:me);
        match=new Match(this);
        Guest[] p=room.pets;
        note("主人 · "+Guest.MOODS[p[0].mood]+"          来客 · "+Guest.MOODS[p[1].mood]+(remember?"     第 "+count+" 次相遇":""));
        add(room,Math.min(308,Math.round(getResources().getDisplayMetrics().widthPixels/getResources().getDisplayMetrics().density*.78f)),12);
        room.setOutlineProvider(ViewOutlineProvider.BACKGROUND);room.setBackground(shape(CREAM,22));room.setClipToOutline(true);
        room.setOnClickListener(v->request("wave"));
        status=add(label(friend.name+"来打招呼啦",17,INK,true),-2,14);
        signal=note(demo?"轻触宠物招手，点下方按钮模拟靠近":"轻触宠物招手，也可以手动邀请靠近");
        action("武侠决斗   ·   血量归零决胜",true,()->match.invite());
        ask=action(demo?"走近一点":"伸爪邀请",false,this::approach);
        play=action("才艺 PK",false,this::game);
        photo=action("拍一张合影",false,this::snap);
        if(count>=3)action(count>=10?"默契打盹":count>=5?"一起玩耍":"同步招手",false,()->request("duo"));
        action(host?"送客 · 看见闻卡":"回家 · 看见闻卡",false,this::depart);
        heard=SystemClock.elapsedRealtime();
        if(!demo){
            if(host&&sensorAllowed()){
                beacon=UUID.randomUUID();send("radar "+beacon);sense(beacon);
            }
            ui.postDelayed(this::pulse,2000);
        }
        journal(false);
    }
    void pulse(){
        if(ended)return;
        long now=SystemClock.elapsedRealtime();
        if(now-heard>10000){end("连接中断，已安全回家");return;}
        if(now-lastSignal>4800&&lastSignal!=0)signal.setText("信号不稳定，可手动伸爪邀请");
        send("ping");ui.postDelayed(this::pulse,2000);
    }
    void sense(UUID token){
        radar=new Nearby(value->{
            if(ended)return;
            if(value<0){signal.setText("距离感应不可用，可手动邀请");return;}
            lastSignal=SystemClock.elapsedRealtime();
            signal.setText("距离感应中 · 慢慢移动手机，无需碰撞");
            send("rssi "+value);
        });
        radar.start(adapter,token,host);
    }
    int previous=-1;
    void auto(int n){
        if(n<0||n>2||!sensorAllowed()||ended)return;
        lastSignal=SystemClock.elapsedRealtime();
        signal.setText("距离感应中 · 慢慢移动手机，无需碰撞");
        if(match.busy()){match.near=n;return;}
        if(turn>=0||previous==n)return;
        previous=n;
        if(manual){if(n==0)manual=false;else return;}
        if(n==2&&(me.mood==3||friend.mood==3)&&!confirmed)n=1;
        if(room.distance!=n)broadcast("move "+n);
    }
    void approach(){
        if(turn>=0)return;
        if(room.distance==2){request("apart");return;}
        if(demo)request(room.distance==0?"step":"hug");
        else{
            send("invite");status.setText("伸出小爪，等朋友回应…");
        }
    }
    void request(String cmd){
        if(ended)return;
        if(match.busy())return;
        if(host)decide(cmd,0);else send("do "+cmd);
    }
    void broadcast(String cmd){send("event "+cmd);apply(cmd);}
    void decide(String cmd,int from){
        if(turn>=0){
            if(cmd.startsWith("time ")&&from==turn){
                String[] tokens=cmd.split(" ");
                if(Integer.parseInt(tokens[1])!=round)return;
                int ms=Integer.parseInt(tokens[2]);
                if(ms>=0&&ms<=8000)broadcast("score "+ms);
            }
            return;
        }
        switch(cmd){
            case "hug":manual=true;confirmed=true;if(room.distance!=2)broadcast("move 2");break;
            case "apart":manual=previous>0;broadcast("move 0");break;
            case "step":if(demo)broadcast("move 1");break;
            case "wave":broadcast("wave "+from);break;
            case "duo":if(count>=3)broadcast("duo "+(count>=10?3:count>=5?1:6));break;
            case "play":broadcast("start "+new Random().nextInt(3));break;
        }
    }
    void apply(String cmd){
        if(ended)return;
        String[] parts=cmd.split(" ");int n=Integer.parseInt(parts[1]);
        switch(parts[0]){
            case "move":
                if(n<0||n>2)return;
                room.move(n);
                if(n==2)greetings++;
                status.setText(n==0?"隔着地毯，偷偷看你":n==1?(me.mood==3||friend.mood==3?"有点紧张，等你伸爪":"再靠近一点点…"):
                    me.mood==2||friend.mood==2?"靠在一起，打个哈欠":me.mood==1||friend.mood==1?"试探着碰了碰鼻尖":"蹭蹭，记住你的气味啦");
                ask.setText(n==2?"退回地毯两边":demo?(n==0?"走近一点":"碰一碰鼻尖"):"伸爪邀请");
                journal(false);break;
            case "wave":room.actors[n].play(Motion.HELLO);break;
            case "duo":
                if(n==3||n==1||n==6)for(Stage s:room.actors)s.play(n);
                break;
            case "start":
                if(turn>=0||n<0||n>2)return;
                pose=n;round++;turn=0;
                ask.setEnabled(false);photo.setEnabled(false);next();break;
            case "score":
                if(turn<0||n<0||n>8000)return;
                room.actors[turn].play(n==8000?Motion.SHY:new int[]{Motion.HELLO,Motion.PAT,Motion.CUDDLE}[pose]);
                if(turn==0){first=n;turn=1;next();}
                else{
                    turn=-1;ask.setEnabled(true);photo.setEnabled(true);play.setEnabled(true);
                    winner=Math.abs(first-n)<=150?"势均力敌，平局！":room.pets[first<n?0:1].name+" 赢了！";
                    status.setText(winner+"  "+time(first)+" / "+time(n));
                    play.setText("再比一轮");journal(false);
                }
        }
    }
    String time(int ms){return ms==8000?"超时":ms+" ms";}
    void next(){
        int ticket=round*2+turn;
        cue=0;play.setEnabled(false);
        status.setText("轮到"+room.pets[turn].name+" · "+new String[]{"招手","点头","贴贴"}[pose]);
        play.setText(turn==local?"等提示出现再点":"朋友表演中…");
        ui.postDelayed(()->{
            if(ended||turn<0||ticket!=round*2+turn)return;
            if(local==turn){
                play.setEnabled(true);play.setText("现在点我！");cue=SystemClock.elapsedRealtime();
            }
            if(host){
                int lag=demo&&turn==1?320+new Random().nextInt(620):9000;
                ui.postDelayed(()->{
                    if(!ended&&turn>=0&&ticket==round*2+turn)broadcast("score "+(lag==9000?8000:lag));
                },lag);
            }
        },1100+new Random().nextInt(650));
    }
    void game(){
        if(turn<0){request("play");return;}
        if(turn==local&&cue!=0){
            long ms=Math.min(8000,SystemClock.elapsedRealtime()-cue);cue=0;
            play.setEnabled(false);request("time "+round+" "+ms);
        }
    }

    void snap(){
        if(demo){picture();return;}
        pendingPhoto=UUID.randomUUID().toString();
        send("snap "+pendingPhoto);
        status.setText("等待朋友同意合影…");
    }
    void approvePhoto(String id){
        prompt("一起拍张合影？","同意后，双方都可以保存这张双宠合照。","同意",()->{
            send("yes "+id);picture();
        },()->send("decline"));
    }
    void picture(){
        dismiss();
        Bitmap shot=room.picture();
        ImageView preview=new ImageView(this);preview.setImageBitmap(shot);preview.setAdjustViewBounds(true);
        dialog=new AlertDialog.Builder(this).setTitle("今天，我们见面了").setView(preview)
            .setNegativeButton("关闭",null).setPositiveButton("存入专属影集",(d,i)->{
                File file=new File(getFilesDir(),book.id+"_art"+System.currentTimeMillis()+".png");
                new Thread(()->{
                    try{Book.store(shot,file);runOnUiThread(()->toast("已存入专属影集"));}
                    catch(IOException e){runOnUiThread(()->toast("保存失败，请检查可用空间"));}
                }).start();
            }).show();
    }
    void journal(boolean done){
        String when=new java.text.SimpleDateFormat("M 月 d 日  HH:mm",Locale.CHINA).format(new Date());
        summary=when+(demo?"   ·   试玩":"")+"\n"+me.name+"  ×  "+friend.name+"\n"+
            "见面时，我"+new String[]{"很开心","有点害羞","直打哈欠","有点紧张"}[me.mood]+"，"+friend.name+
            new String[]{"开心地挥了挥爪","害羞地探了探头","困得睁不开眼","在一旁悄悄观察"}[friend.mood]+"。\n"+
            (greetings==0?"隔着地毯打了声招呼。":"我们凑近问候了 "+greetings+" 次。")+
            (winner.isEmpty()?"":"\n才艺赛  "+winner)+
            (battle.isEmpty()?"":"\n"+battle)+
            (remember?"\n第 "+count+" 次相遇  ·  好感 "+count*5+(count>=10?"  ·  默契打盹":count>=5?"  ·  一起玩耍":count>=3?"  ·  同步招手":""):"")+
            (done?"\n已经安全回家。":"");
        if(demo)return;
        String prev=book.prefs.getString(history,"");
        String[] cards=prev.split("~CARD~");
        StringBuilder out=new StringBuilder(session+"\n"+summary.replace("~","～"));
        int kept=1;
        for(String card:cards)if(!card.isEmpty()&&!card.startsWith(session+"\n")&&kept++<20)out.append("~CARD~").append(card);
        book.prefs.edit().putString(history,out.toString()).apply();
    }
    void card(String text){
        TextView t=add(label(text,16,INK,false),-2,16);
        t.setLineSpacing(dp(6),1);t.setBackground(shape(0xffffead8,22));t.setPadding(dp(20),dp(20),dp(20),dp(20));
    }
    boolean browsing;
    void diary(){
        browsing=true;page("串门见闻卡");
        String data=book.prefs.getString(history,"");
        if(data.isEmpty())note("还没出过门。和朋友见面后，这里会留下你们的故事。");
        else{
            note("只保存在这台手机 · 最近 20 次");
            for(String s:data.split("~CARD~"))card(s.substring(s.indexOf('\n')+1));
            action("清空见闻卡",false,()->prompt("清空见闻卡？","不会影响好感和影集。","清空",()->{
                book.prefs.edit().remove(history).apply();diary();
            },()->{}));
        }
    }
    void depart(){send("bye");end("下次再一起玩吧");}
    public void lost(){end(room==null?"未能连接，请确认已配对、版本一致且对方已开门":"蓝牙连接已断开");}
    void end(String message){
        if(ended)return;
        ended=true;dismiss();ui.removeCallbacksAndMessages(null);
        if(match!=null)match.detach();
        if(radar!=null)radar.stop();
        if(room==null){toast(message);finish();return;}
        status.setText(message);room.goodbye();journal(true);
        ask.setEnabled(false);play.setEnabled(false);photo.setEnabled(false);
        ui.postDelayed(()->{
            cleanup();
            page("回家啦");note(message);card(summary);
            action("分享文字卡",false,()->startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND)
                .setType("text/plain").putExtra(Intent.EXTRA_TEXT,summary),"分享见闻卡")));
            action("回到我的陪伴",true,this::finish);
            room=null;friend=null;me=null;
        },1650);
    }
    void cleanup(){
        if(match!=null)match.detach();
        ui.removeCallbacksAndMessages(null);
        if(radar!=null)radar.stop();
        if(link!=null)link.close();
        dismiss();
    }
    public void onBackPressed(){
        if(match!=null&&match.busy()){match.quit();return;}
        if(browsing){browsing=false;lobby();}
        else if(room!=null&&!ended)depart();
        else finish();
    }
    protected void onStop(){
        super.onStop();
        if(!ended&&(link!=null||room!=null)){
            if(room!=null)journal(true);
            ended=true;cleanup();finish();
        }else if(ended&&room!=null){cleanup();finish();}
    }
    protected void onDestroy(){cleanup();super.onDestroy();}
}
