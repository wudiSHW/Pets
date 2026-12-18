package studio.pawpal.offline;
import java.util.*;
public class DuelTest {
    static void check(boolean pass){if(!pass)throw new AssertionError();}
    static Duel base(){return new Duel("0BBBBBBBBBBBBBBBB",0,1,4,4);}
    static void resolve(Duel d,int a,int b){
        d.p[0].hand[0]=a;d.p[1].hand[0]=b;d.resolve(0,0,1);
    }
    static String state(Duel d){
        String s=d.round+":"+d.line+d.finishingCard+d.winning;
        for(Duel.Pet p:d.p)s+=":"+Arrays.toString(p.hand)+":"+p.hp+":"+p.qi+":"+p.shield+":"+p.charge+":"+p.redrawn+":"+p.drawn;
        return s;
    }
    public static void main(String[] args){
        Duel d=base();resolve(d,8,4);check(d.p[0].shield==1&&d.p[0].hp==10&&d.blocked[0]==2);
        resolve(d,1,3);check(d.p[0].shield==0&&d.p[0].hp==10);
        d=base();resolve(d,5,15);check(d.p[0].charge&&d.p[1].hp==10);
        resolve(d,15,6);check(d.blocked[1]==1&&d.p[1].shield==0&&d.p[1].hp==10);
        d=base();resolve(d,4,12);check(d.dodge[1]==1&&d.p[1].hp==8);
        d=base();resolve(d,17,16);resolve(d,1,15);check(d.p[1].hp==8);
        d=base();resolve(d,7,1);check(d.p[1].hp==7&&d.p[0].spikes==0);
        d=base();resolve(d,15,15);resolve(d,15,15);resolve(d,15,15);check(d.winning==-1&&d.round==4);
        for(int i=0;i<1000;i++)resolve(d,15,15);
        check(d.round==1004&&d.winning==-1);
        resolve(d,5,15);resolve(d,15,15);check(d.p[1].hp==5);
        d=base();d.p[1].hp=1;resolve(d,0,16);check(d.p[1].hp==0&&d.winning==0);
        boolean rejected=false;
        try{resolve(d,1,1);}catch(IllegalArgumentException expected){rejected=true;}
        check(rejected);
        d=base();d.p[0].hp=d.p[1].hp=1;resolve(d,1,1);check(d.winning==0&&d.p[0].hp==1);
        d=base();d.p[0].hp=1;resolve(d,4,7);check(d.winning==1&&d.finishingCard==7&&d.p[1].hp==10);
        d=base();resolve(d,15,15);resolve(d,15,15);resolve(d,5,15);resolve(d,1,15);
        check(d.p[1].hp==4&&d.winning==-1);
        int longest=0;
        Random rand=new Random(82);int[] freq=new int[3];
        for(int i=0;i<10000;i++){
            String deck=Duel.deal(rand,i%3,(i+1)%3);
            for(int k=1;k<deck.length();k++)freq[Duel.RARE[deck.charAt(k)-65]]++;
            Duel a=new Duel(deck,0,1,1,2),b=new Duel(deck,0,1,1,2);
            for(int r=1;r<=10000&&a.winning<0;r++){
                int[] slot=new int[2];
                for(int j=0;j<2;j++){
                    if(!a.p[j].redrawn&&rand.nextBoolean()){
                        int s=rand.nextInt(4);a.p[j].redraw(s,r);b.p[j].redraw(s,r);
                    }
                    slot[j]=a.p[j].playable(r);check(slot[j]>=0);
                }
                int near=rand.nextInt(3);
                a.resolve(slot[0],slot[1],near);b.resolve(slot[0],slot[1],near);
                check(state(a).equals(state(b)));
            }
            check(a.winning>=0&&a.p[1-a.winning].hp==0&&a.p[a.winning].hp>0);longest=Math.max(longest,a.round);
        }
        System.out.println("10000 deterministic duels PASS, longest "+longest+", distribution "+Arrays.toString(freq));
    }
}
