package studio.pawpal.offline;
public final class ProximityTest {
    static long clock;
    static final Proximity filter=new Proximity();
    static void expect(int db,int n,int expected){
        int result=-1;
        while(n-->0)result=filter.sample(db,clock+=250);
        if(result!=expected)throw new AssertionError(result+" expected "+expected);
    }
    public static void main(String[] args){
        expect(-88,8,0);
        expect(-43,1,0);
        expect(-85,6,0);
        expect(-63,9,1);
        expect(-69,12,1);
        expect(-46,10,2);
        expect(-54,12,2);
        expect(-90,5,2);
        expect(-87,10,0);
        clock+=5000;
        expect(-40,4,-1);
        expect(-44,6,2);
        System.out.println("RSSI median, dwell, hysteresis, stale samples OK");
    }
}
