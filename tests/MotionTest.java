package studio.pawpal.offline;
import static studio.pawpal.offline.Motion.*;
import java.util.Arrays;
public class MotionTest {
    static void check(boolean ok,String what){ if(!ok)throw new AssertionError(what); }
    static float[] at(int act,float t){
        float[] p=new float[COUNT];sample(p,act,t,t,.72f);return p;
    }
    public static void main(String[] args){
        int frames=0;
        for(int a=0;a<=CUDDLE;a++){
            float[] prev=at(a,0);
            for(int j=1;j<=1200;j++){
                float t=j/200f;float[] p=at(a,t);
                for(int i=0;i<COUNT;i++)check(Float.isFinite(p[i]),"non-finite channel "+i);
                for(int i:new int[]{LIDS,LOVE,NIGHT,CURL,FOOD,BALL,SOAP,WALK,WAVE,LEFT,RIGHT})
                    check(p[i]>=0&&p[i]<=1.0001f,"opacity/envelope outside [0,1]");
                for(int i:new int[]{X,DIP,NOD,LIFT})
                    check(Math.abs(p[i]-prev[i])<.02f,"root discontinuity "+a+" "+i+" "+t);
                check(p[LIFT]>=0&&p[BALL_Y]>=0,"floor penetration");
                if(a==STROLL){
                    check(p[LEFT]*p[RIGHT]==0,"both paws airborne");
                    for(int foot:new int[]{LEFT,RIGHT}){
                        int planted=foot==LEFT?PLANT_L:PLANT_R;
                        if(p[foot]==0&&prev[foot]==0)check(Math.abs(p[X]+p[planted]-prev[X]-prev[planted])<.0001f,"foot skating");
                        check(Math.abs(p[planted])<.17f,"step reach");
                    }
                }
                if(t>=duration(a))check(Arrays.equals(p,at(-1,t)),"does not return to rest");
                prev=p;frames++;
            }
        }
        check(at(PLAY,1.48f)[REACH]>.99f&&at(PLAY,1.48f)[BALL_Y]<.001f,"missed contact");
        check(at(SLEEP,2)[CURL]==1&&at(WAKE,0)[CURL]==1,"sleep join");
        check(at(PAT,.6f)[LIDS]==1,"pat eyes");
        check(at(FEED,1)[NOD]>.14f,"feed posture");
        System.out.println("OK: "+frames+" motion samples");
    }
}
