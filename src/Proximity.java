package studio.pawpal.offline;
import java.util.Arrays;

final class Proximity {
    private final int[] values=new int[5];
    private long last=-10000,since;
    private int level,count,pending;
    int sample(int db,long now){
        if(db>=0||db< -120||now-last<240)return -1;
        if(now-last>3000){count=0;pending=level;}
        last=now;
        values[count++%5]=db;
        if(count<5)return -1;
        int[] sorted=values.clone();
        Arrays.sort(sorted);
        int m=sorted[2];
        int target=level==2&&m>=-56||m>=-51?2:level>=1&&m>=-72||m>=-67?1:0;
        if(target!=pending){pending=target;since=now;}
        if(target!=level&&now-since>=(target>level?900:1800))level=target;
        return level;
    }
}
