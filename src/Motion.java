package studio.pawpal.offline;

import static java.lang.Math.*;

/** A deterministic choreography shared by the player, camera and H.264 renderer.
 * Positions use one pet height as the unit, angles are in degrees, time in seconds.
 * Only the clock in Stage is stateful. */
final class Motion {
    static final int X=0, LIFT=1, LEAN=2, DIP=3, NOD=4, TILT=5, LOOK=6, LIDS=7,
        TAIL=8, EAR=9, WAVE=10, SWING=11, LEFT=12, RIGHT=13, STRIDE=14, WALK=15,
        NIGHT=16, CURL=17, ROLL=18, FOOD=19, BALL=20, BALL_X=21, BALL_Y=22,
        SOAP=23, LOVE=24, BREATH=25, CHEW=26, REACH=27, TWIST=28,
        PLANT_L=29,PLANT_R=30,COUNT=31;
    // World-space targets for the left and right wrists. The first and last
    // stance are neutral, with a wider base while moving through the turns.
    private static final float[] L_TRACK={0,-.153f,-.072f,.099f,0};
    private static final float[] R_TRACK={0,-.099f,.072f,.153f,0};
    static float wrist(float cycle,float[] targets){
        int i=max(0,min(3,(int)cycle));
        return targets[i]+(targets[i+1]-targets[i])*ease(0,.5f,cycle-i);
    }
    static final int FEED=0, PLAY=1, BATH=2, SLEEP=3, PAT=4, STROLL=5, HELLO=6, WAKE=7, CHAT=8, TUMBLE=9;
    static final int SHY=10,CUDDLE=11;
    static final float TAU=(float)(2*PI);
    static float duration(int action){
        switch(action){
            case FEED:return 3.6f;
            case PLAY:return 3.8f;
            case STROLL:return 4.3f;
            case SLEEP:return Float.POSITIVE_INFINITY;
            case BATH:return 3.2f;
            case WAKE:return 2.55f;
            case PAT:return 2.15f;
            case TUMBLE:return 2.3f;
            case HELLO:case CHAT:case SHY:case CUDDLE:return 2.7f;
            default:return 0;
        }
    }
    static float s(float x){return (float)sin(x);}
    static float clamp(float n){return max(0,min(1,n));}
    static float ease(float a,float b,float t){
        float u=clamp((t-a)/(b-a));return u*u*(3-2*u);
    }
    static float pulse(float t,float a,float b,float c,float d){
        return ease(a,b,t)*(1-ease(c,d,t));
    }
    // A flight with constant downward acceleration and exact ground contact at both ends.
    static float arc(float t,float a,float b){
        float u=clamp((t-a)/(b-a));return 4*u*(1-u);
    }
    static float blink(float t){
        float p=t%8.9f;
        return pulse(p,1.84f,1.92f,1.96f,2.09f)+pulse(p,5.4f,5.49f,5.55f,5.69f)
            +pulse(p,5.84f,5.91f,5.93f,6.06f);
    }
    static void sample(float[] p,int act,float t,float clock,float touch){
        java.util.Arrays.fill(p,0);
        float awake=act==SLEEP?1-ease(.05f,1.25f,t):1;
        p[BREATH]=awake*(.76f*s(2.28f*clock)+.24f*s(4.56f*clock-.5f))+(1-awake)*s(1.48f*clock);
        p[LOOK]=awake*(.17f*s(.86f*clock)+.09f*s(1.71f*clock));
        p[TILT]=awake*(1.65f*s(1.19f*clock)+.85f*s(.73f*clock));
        p[NOD]=awake*(.006f*s(1.85f*clock)-.006f*p[BREATH]);
        p[LIDS]=blink(clock);
        p[TAIL]=awake*(6*s(clock*2.3f)+2.7f*s(clock*3.52f-.3f));
        p[EAR]=awake*pulse(clock%5.4f,.26f,.33f,.38f,.6f);
        if(act<0||t>=duration(act))return;
        float env=pulse(t,0,.32f,duration(act)-.44f,duration(act));
        switch(act){
            case FEED:{
                p[FOOD]=pulse(t,0,.46f,3.04f,3.59f);
                float down=pulse(t,.27f,.87f,2.69f,3.25f);
                float bite=pulse(t,.65f,.93f,1.03f,1.29f)+pulse(t,1.36f,1.57f,1.69f,1.97f)
                    +pulse(t,2.07f,2.36f,2.46f,2.77f);
                p[DIP]=.081f*down+.026f*bite;
                p[NOD]+=.105f*down+.057f*bite-.022f*pulse(t,2.86f,3.11f,3.19f,3.53f);
                p[CHEW]=bite;
                p[TILT]+=down*3.2f*s(t*4-.7f);
                p[LOOK]+=.4f*down;
                p[LIDS]=max(p[LIDS],ease(.52f,.92f,bite));
                p[TAIL]+=env*7*s(t*5.1f);
                break;
            }
            case SHY:{
                float duck=pulse(t,0,.52f,1.47f,2.45f);
                p[DIP]=.048f*duck;p[NOD]+=.062f*duck;p[TILT]-=6*duck;
                p[EAR]-=.92f*duck;p[LOOK]-=.66f*duck;
                p[LIDS]=max(p[LIDS],pulse(t,.21f,.46f,.84f,1.16f));
                p[TAIL]*=1-.85f*duck;
                break;
            }
            case CUDDLE:{
                float rub=pulse(t,.02f,.52f,1.96f,2.68f);
                p[LOVE]=rub;p[LOOK]+=rub*.63f*s(t*4.8f);p[TILT]+=rub*10*s(t*4.8f-.8f);
                p[NOD]-=.029f*rub;p[LEAN]=rub*3*s(t*4.8f-.3f);
                p[TAIL]+=rub*7*s(t*5.4f);
                p[LIDS]=max(p[LIDS],pulse(t,.25f,.48f,1.7f,2.13f));
                break;
            }
            case BATH:{
                p[SOAP]=pulse(t,0,.49f,2.4f,3.2f);
                float shake=pulse(t,.72f,1.14f,1.83f,2.6f);
                p[DIP]=.04f*pulse(t,.12f,.56f,.79f,1.3f);
                p[LEAN]=shake*3*s(17*t);
                p[TILT]+=shake*9*s(17*t-.55f)+6*pulse(t,.09f,.4f,.55f,.89f);
                p[TAIL]+=shake*9*s(13*t-1.6f);
                p[EAR]+=shake*s(17*t-1.2f);
                p[LIDS]=max(p[LIDS],pulse(t,.33f,.52f,2.16f,2.47f));
                break;
            }
            case PAT:{
                float rub=pulse(t,0,.24f,1.32f,2.12f);
                p[LIDS]=max(p[LIDS],pulse(t,.08f,.22f,1.1f,1.51f));
                p[TILT]+=rub*(touch*8+3.3f*s(5.3f*t));
                p[LOOK]+=touch*.65f*rub;
                p[NOD]+=rub*(.022f*s(t*6.6f)-.005f);
                p[DIP]=.032f*pulse(t,0,.18f,.23f,.5f);
                p[EAR]+=rub*.8f*s(t*8-1);
                p[TAIL]+=rub*9*s(t*5-.55f);
                p[LOVE]=env;
                break;
            }
            case HELLO:case CHAT:{
                p[DIP]=.048f*pulse(t,.03f,.2f,.21f,.43f);
                p[WAVE]=pulse(t,.15f,.64f,1.85f,2.47f);
                p[SWING]=p[WAVE]*s(9*t-1.4f);
                p[TILT]+=p[WAVE]*(5.5f+2*s(6*t));
                p[LEAN]=p[WAVE]*2.2f;p[LOVE]=env;
                p[TAIL]+=env*8*s(6*t);
                break;
            }
            case SLEEP:{
                p[NIGHT]=ease(.08f,1.42f,t);
                p[LIDS]=max(p[LIDS],ease(.09f,.62f,t));
                p[CURL]=ease(.96f,1.16f,t);
                p[TILT]+=12*ease(.08f,1.1f,t);
                p[DIP]=.12f*ease(.27f,1.16f,t);
                p[NOD]+=.122f*ease(.26f,1.11f,t);
                break;
            }
            case WAKE:{
                float rise=1-ease(.24f,1.19f,t);
                p[CURL]=1-ease(.1f,.31f,t);
                p[NIGHT]=1-ease(.02f,1.07f,t);
                p[DIP]=.12f*rise;p[NOD]+=.122f*rise-.026f*pulse(t,.95f,1.34f,1.53f,2.06f);
                p[LIDS]=max(p[LIDS],1-ease(.51f,.96f,t));
                p[TILT]+=12*rise-6*pulse(t,.78f,1.32f,1.6f,2.26f);
                p[EAR]+=pulse(t,1.33f,1.41f,1.48f,1.72f);
                p[LOVE]=pulse(t,.75f,1.12f,1.75f,2.5f);
                break;
            }
            case STROLL:{
                // Each foot spends more than half its cycle planted, with a short double support.
                float a=ease(.03f,1.22f,t),b=ease(1.23f,3.01f,t),d=ease(3.11f,4.3f,t);
                p[X]=-.171f*a+.342f*b-.171f*d;
                p[LOOK]+=-.91f*pulse(t,0,.33f,.92f,1.33f)+.97f*pulse(t,1,1.55f,2.59f,3.09f)
                    -.7f*pulse(t,2.83f,3.27f,3.92f,4.3f);
                float cycle=a+2*b+d,angle=TAU*cycle;
                p[PLANT_L]=wrist(cycle,L_TRACK)-p[X];
                p[PLANT_R]=wrist(cycle-.5f,R_TRACK)-p[X];
                float step=s(angle);
                p[LEFT]=env*max(0,step)*max(0,step);
                p[RIGHT]=env*min(0,step)*min(0,step);
                p[STRIDE]=env*step;
                p[LEAN]=env*2.5f*s(angle-.3f);
                p[DIP]=env*.019f*(1-step*step);
                p[TAIL]+=env*9*s(angle*.5f-1.2f);
                p[WALK]=pulse(t,.14f,.42f,3.86f,4.22f);
                break;
            }
            case PLAY:{
                // Rebound at .65, paw contact near 1.47, then energy lost on successive bounces.
                p[BALL]=pulse(t,0,.25f,3.38f,3.8f);
                float bx=.48f-.28f*ease(0,.65f,t)-.56f*ease(.65f,1.48f,t)
                    +.83f*ease(1.48f,2.57f,t)-.22f*ease(2.57f,3.8f,t);
                p[BALL_X]=bx;
                p[BALL_Y]=.47f*(1-clamp(t/.65f)*clamp(t/.65f))+.31f*arc(t,.65f,1.48f)
                    +.42f*arc(t,1.48f,2.57f)+.135f*arc(t,2.57f,3.18f)+.039f*arc(t,3.18f,3.51f);
                p[LOOK]+=env*bx*2.4f;
                p[TILT]+=env*bx*11;
                p[NOD]+=env*(.056f-.143f*p[BALL_Y]);
                p[DIP]=.069f*pulse(t,.58f,.93f,.98f,1.12f)+.05f*pulse(t,1.34f,1.51f,1.55f,1.88f);
                p[LIFT]=.072f*arc(t,1.02f,1.48f);
                p[REACH]=pulse(t,.99f,1.31f,1.51f,1.79f);
                p[LEFT]=pulse(t,1.0f,1.22f,1.32f,1.5f);
                p[RIGHT]=pulse(t,1.07f,1.3f,1.39f,1.57f);
                p[X]=.044f*pulse(t,0,.71f,.92f,1.36f)-.128f*pulse(t,.99f,1.5f,1.6f,2.33f)+.066f*pulse(t,1.93f,2.59f,2.9f,3.8f);
                p[TAIL]+=env*10*s(6*t);
                break;
            }
            case TUMBLE:{
                p[ROLL]=360*ease(.39f,1.71f,t)-8*pulse(t,.02f,.28f,.36f,.63f)+6*pulse(t,1.54f,1.77f,1.79f,2.21f);
                p[TWIST]=pulse(t,.18f,.64f,1.42f,1.94f);
                p[X]=-.132f*ease(0,.39f,t)+.264f*ease(.39f,1.71f,t)-.132f*ease(1.71f,2.3f,t);
                p[LIDS]=max(p[LIDS],pulse(t,.35f,.66f,1.52f,1.82f));
                p[DIP]=.062f*(pulse(t,.02f,.28f,.34f,.53f)+pulse(t,1.43f,1.74f,1.81f,2.28f));
                break;
            }
        }
    }
}
