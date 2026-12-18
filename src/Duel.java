package studio.pawpal.offline;
import java.util.*;

/** Both peers use identical opening cards and an independent refill stream per pet. */
final class Duel {
    static final String[] NAME={"猛虎扑","肉垫拍","甩尾扫","铁山靠","连环挠","裂地扑","缩头功","炸毛","铁布衫","金钟罩","不动如山","蹑云步","翻滚闪","影遁","草上飞","吐纳","打盹","晒太阳","暖阳功"};
    static final int[] COST={1,0,0,2,2,4,1,1,2,3,4,1,1,2,3,0,0,0,0};
    static final int[] RARE={0,0,0,1,1,2,0,0,1,1,2,0,0,1,2,0,0,1,2};
    static final String[] DESC={"扑击 2 点","轻拍 1 点","横扫 1 点","撞击 3 点","连击 1 + 1","下回合扑击 5 点","护体 +1 层","护体 +1 · 反伤 1","护体 +3 层","护体 +5 层","护体 +3 · 免疫失衡","抢先手","闪避 1 次","先手 · 闪避 1 次","先手 · 闪避 2 次","回气 2 点","回血 1 点","回气 3 · 下次攻击 +1","回满内力 · 清除失衡"};
    static final String[] SCHOOL={"烈爪门","绵云阁","逐风谷"}, STYLE={"刚猛","柔劲","轻灵"}, TYPE={"攻击","护体","身法","内功"};
    static int type(int id){return id<6?0:id<11?1:id<15?2:3;}
    static int draw(Random rng,int school){
        int r=rng.nextInt(100),tier=r<60?0:r<90?1:2,total=0,card=-1;
        for(int i=0;i<19;i++)if(RARE[i]==tier){
            int w=type(i)==school||school==2&&i==17?3:1;
            total+=w;if(rng.nextInt(total)<w)card=i;
        }
        return card;
    }
    static String deal(Random rng,int a,int b){
        StringBuilder out=new StringBuilder(rng.nextBoolean()?"0":"1");
        for(int s:new int[]{a,b})for(int i=0;i<8;i++)out.append((char)('A'+draw(rng,s)));
        return out.toString();
    }
    static final class Pet {
        int hp=10,qi,shield,bonus,school,drawn,spikes;
        final Random refill;
        boolean charge,redrawn,weak;
        final int[] deck=new int[8],hand=new int[4];
        Pet(String cards,int school,int qi){
            if(school<0||school>2||qi<1||qi>4)throw new IllegalArgumentException();
            this.school=school;this.qi=qi;
            long seed=0;
            for(int i=0;i<8;i++){
                deck[i]=cards.charAt(i)-'A';
                seed=seed*19+deck[i];
            }
            refill=new Random(seed);
            for(int i=0;i<4;i++)replace(i);
        }
        void replace(int slot){hand[slot]=drawn<deck.length?deck[drawn++]:draw(refill,school);}
        boolean legal(int slot,int round){return slot>=0&&slot<4&&COST[hand[slot]]<=qi;}
        int playable(int round){
            for(int i=0;i<4;i++)if(legal(i,round))return i;
            return -1;
        }
        void ensure(int round,int slot){if(playable(round)<0)hand[slot]=1;}
        void redraw(int slot,int round){
            if(redrawn||slot<0||slot>3)throw new IllegalArgumentException();
            redrawn=true;replace(slot);ensure(round,slot);
        }
    }
    final Pet[] p=new Pet[2];
    int round=1,lot,winning=-1,adv=-1;
    String line="";
    int finishingCard=-1;
    final int[] used=new int[2],loss=new int[2],evade=new int[2],blocked=new int[2],dodge=new int[2];
    final boolean[] fired=new boolean[2];
    Duel(String deck,int school0,int school1,int qi0,int qi1){
        if(!deck.matches("[01][A-S]{16}"))throw new IllegalArgumentException();
        lot=deck.charAt(0)-'0';
        p[0]=new Pet(deck.substring(1,9),school0,qi0);
        p[1]=new Pet(deck.substring(9),school1,qi1);
        for(Pet pet:p)pet.ensure(1,3);
    }
    static boolean fast(int id){return id==11||id==13||id==14;}
    void hit(int side,int damage,boolean doubled,int move){
        if(winning>=0)return;
        int target=1-side;Pet a=p[side],b=p[target];
        if(evade[target]>0){evade[target]--;dodge[target]++;return;}
        if(b.shield>0){
            blocked[target]++;b.shield--;
            if(b.spikes>0){
                b.spikes--;
                if(--a.hp==0){winning=target;finishingCard=7;}
            }
            return;
        }
        b.hp=Math.max(0,b.hp-damage*(doubled?2:1));
        if(b.hp==0){winning=side;finishingCard=move;}
        if(doubled&&used[target]!=10)b.weak=true;
    }
    void strike(int side){
        int id=used[side];Pet a=p[side];
        boolean strong=adv==side;
        if(fired[side]){
            hit(side,5+a.bonus,type(used[1-side])==2,5);a.bonus=0;
        }
        if(id<5){
            hit(side,new int[]{2,1,1,3,1}[id]+a.bonus,strong,id);a.bonus=0;
            if(id==4)hit(side,1,strong,id);
        }else if(id!=5&&strong)hit(side,1,true,id);
    }
    void resolve(int x,int y,int distance){
        if(winning>=0||!p[0].legal(x,round)||!p[1].legal(y,round)||distance<0||distance>2)throw new IllegalArgumentException();
        int[] slots={x,y};
        for(int i=0;i<2;i++){
            Pet a=p[i];int id=used[i]=a.hand[slots[i]];
            loss[i]=a.hp;blocked[i]=dodge[i]=0;
            a.qi-=COST[id];fired[i]=a.charge;a.charge=id==5;
            evade[i]=id==14?2:id==12||id==13?1:0;
            if(type(id)==1)a.shield+=new int[]{1,1,3,5,3}[id-6];
            if(id==7)a.spikes++;
            if(id==10)a.weak=false;
        }
        int a=type(used[0]),b=type(used[1]);
        adv=a==b||a==3||b==3?-1:(a+2)%3==b?0:1;
        int first=fast(used[0])==fast(used[1])?lot:fast(used[0])?0:1;
        strike(first);
        if(winning<0)strike(1-first);
        for(int i=0;i<2;i++){
            Pet pet=p[i];
            if(winning>=0){loss[i]-=pet.hp;continue;}
            switch(used[i]){
                case 15:pet.qi+=2;break;
                case 16:pet.hp++;break;
                case 17:pet.qi+=3;pet.bonus=1;break;
                case 18:pet.qi=4;pet.weak=false;break;
            }
            pet.hp=Math.max(0,Math.min(10,pet.hp));loss[i]-=pet.hp;
            pet.qi=Math.min(4,pet.qi+Math.max(0,distance-(pet.weak?1:0)));
            pet.weak=false;
            pet.replace(slots[i]);pet.ensure(round+1,slots[i]);
        }
        line=(fired[0]||fired[1]?"裂地扑爆发 · ":"")+(adv<0?"":TYPE[type(used[adv])]+"克"+TYPE[type(used[1-adv])]+" · ")+
            (blocked[0]+blocked[1]>0?"护体抵挡 "+(blocked[0]+blocked[1])+" 段":dodge[0]+dodge[1]>0?"身法闪避":"两招相逢");
        if(winning>=0)line=NAME[finishingCard]+" · 一招定胜负";
        else round++;
    }
}
