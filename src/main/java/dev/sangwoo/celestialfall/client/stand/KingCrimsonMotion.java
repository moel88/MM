package dev.sangwoo.celestialfall.client.stand;

/**
 * A bone of King Crimson's model moving on top of its stance: its idle (2.232.0, user request: "이제 킹크림슨에게 생기를
 * 넣자"), as the other stands have theirs ({@link StarPlatinumMotion}, {@link GoldExperienceMotion}, {@link
 * CrazyDiamondMotion}, {@link StoneFreeMotion}); what it does is mine to choose. The emperor's stand, a killer who sees
 * what is to come and waits for it: it breathes slower and heavier than any of them, quick in and long out, its chest
 * swelling and its shoulders rising with it; it floats lower and steadier; its weight goes slowly from one side to the
 * other and its legs hang after it. And its eyes never leave what is before it: however its body breathes and sways, its
 * head turns back by as much and stays where it was. Once every two breaths, at the top of the breath, its right fist
 * comes up and clenches, trembling, its chest closing over it, and its head tips slowly to one side, as a beast's does
 * over what it is about to kill; it holds that a moment, and lets go as it breathes out. Standing to be looked at ({@code
 * calm} 0) only its breath moves. Every movement is a smooth function of the clock in seconds, so each frame between
 * ticks has its own pose.
 */
record KingCrimsonMotion(int kind,float side) {
    static final int STILL=0,ROOT=1,HIPS=2,TORSO=3,CHEST=4,NECK=5,HEAD=6,ARM=7,FOREARM=8,HAND=9,LEG=10,SHIN=11;
    /** One breath (seconds), and how far the float rises and sinks with it (units; 0.08 of a block at its size). */
    static final double BREATH=5.0;
    static final float BOB=1.3f;
    /** How much sooner than halfway a breath is all the way in (a share of it: quick in, long out). */
    static final double SOONER=.12;
    /** Its habit comes once every two breaths; how fast its fist trembles in it (a second); how far its head tips (degrees). */
    static final double HABIT=2*BREATH,TREMBLE=8.5;
    static final float TIP=11;
    /** What part a bone of the model is, by its name in tools/stand/make_king_crimson.py. */
    static KingCrimsonMotion of(String name){
        float side=name.startsWith("right")?1:-1;
        switch(name){
            case "root":return new KingCrimsonMotion(ROOT,0);
            case "hips":return new KingCrimsonMotion(HIPS,0);
            case "torso":return new KingCrimsonMotion(TORSO,0);
            case "chest":return new KingCrimsonMotion(CHEST,0);
            case "neck":return new KingCrimsonMotion(NECK,0);
            case "head":return new KingCrimsonMotion(HEAD,0);
            default:break;
        }
        if(name.endsWith("_arm"))return new KingCrimsonMotion(ARM,side);
        if(name.endsWith("_forearm"))return new KingCrimsonMotion(FOREARM,side);
        if(name.endsWith("_hand"))return new KingCrimsonMotion(HAND,side);
        if(name.endsWith("_leg"))return new KingCrimsonMotion(LEG,side);
        if(name.endsWith("_shin"))return new KingCrimsonMotion(SHIN,side);
        // its eyes go with its head
        return new KingCrimsonMotion(STILL,0);
    }
    static float wave(double t,double period,double phase){return (float)Math.sin(2*Math.PI*t/period+phase);}
    /** The breath as a swing from -1 (breathed out) to 1 (all the way in), {@code lag} seconds late: quick in, long out. */
    static float breath(double t,double lag){
        double x=(t-lag)/BREATH;
        return (float)-Math.cos(2*Math.PI*(x+SOONER*(1-Math.cos(2*Math.PI*x))/2));
    }
    /** The same from 0 to 1. */
    static float inhale(double t,double lag){return .5f+.5f*breath(t,lag);}
    private static float rise(double a,double b,double x){double k=Math.max(0,Math.min(1,(x-a)/(b-a)));return (float)(k*k*(3-2*k));}
    private static double turn(double t){return t-HABIT*Math.floor(t/HABIT);}
    /** How hard its right fist clenches (0 to 1): coming in as it breathes in, held over the top of the breath, let go as it breathes out. */
    static float clench(double t){double u=turn(t);return rise(.9,2.1,u)*(1-rise(3.3,4.7,u));}
    /** How far its head is tipped (0 to 1): a moment after its fist, slower, and back after it. */
    static float tip(double t){double u=turn(t);return rise(1.7,2.7,u)*(1-rise(3.9,5.3,u));}
    /** The weight going over from one side to the other and back once every two breaths (-1 to 1). */
    static float shift(double t){return wave(t,HABIT,.4);}

    /** Its body's turns under its head (degrees): what its head turns back by. */
    private static float pitch(double t,float calm,float c){return .4f*calm*breath(t,-.3)+.6f*breath(t,0)-1.9f*breath(t,.1)+2.2f*c+.5f*breath(t,.25);}
    private static float yaw(double t,float calm){return calm*(1.5f*wave(t,13.7,0)+1.3f*wave(t,11.3,1.7));}
    private static float roll(double t,float calm){return calm*(.5f*wave(t,12.1,.4)+1.3f*shift(t)-.7f*shift(t));}

    /**
     * Adds this bone's movement at t seconds to its pose (turn x, y, z in degrees as Blockbench writes them, offset x, y,
     * z in units); {@code calm} is how far it floats at rest (1) rather than stands to be looked at (0), {@code habit} how
     * far its habit is let be (its stance at rest, doing nothing else). A positive x turn tips a bone's top forward and
     * swings a hanging one back; a positive z turn takes the right arm out (the left in).
     */
    void add(float[] p,double t,float calm,float habit){
        float c=calm*habit*clench(t),shake=c*c*(float)Math.sin(2*Math.PI*TREMBLE*t);
        switch(kind){
            case ROOT->{
                p[4]+=calm*BOB*breath(t,.4);
                p[3]+=calm*.3f*wave(t,10.7,1);p[5]+=calm*.25f*wave(t,8.3,2);
                p[1]+=calm*1.5f*wave(t,13.7,0);p[2]+=calm*.5f*wave(t,12.1,.4);
            }
            case HIPS->{p[0]+=.4f*calm*breath(t,-.3);p[2]+=calm*1.3f*shift(t);p[1]+=calm*1.3f*wave(t,11.3,1.7);}
            case TORSO->p[0]+=.6f*breath(t,0);
            case CHEST->{p[0]+=-1.9f*breath(t,.1)+2.2f*c;p[2]-=calm*.7f*shift(t);}
            case NECK->p[0]+=.5f*breath(t,.25);
            case HEAD->{
                // turned back by as much as the body under it has turned: its eyes stay where they were
                p[0]-=pitch(t,calm,c);p[1]-=yaw(t,calm);p[2]-=roll(t,calm);
                p[2]+=TIP*calm*habit*tip(t);p[0]+=2f*calm*habit*tip(t);
            }
            case ARM->{
                // its shoulders rise and its arms go out a little with its breath
                p[4]+=(.12f+.2f*calm)*inhale(t,.05);p[2]+=side*(.4f+1.1f*calm)*inhale(t,.1);
                p[0]+=calm*1.3f*wave(t,6.7,side*.9);
                if(side>0){p[0]-=5f*c;p[2]+=2.5f*c;}else p[0]+=3f*c;
            }
            case FOREARM->p[0]-=calm*(1f+wave(t,BREATH,.9-side*.3))+(side>0?17f*c+.8f*shake:4f*c);
            case HAND->p[0]+=calm*1.5f*breath(t,.6)-(side>0?6f*c-1.3f*shake:2f*c);
            // its legs hang under its hips, each part a little after the one above
            case LEG->{p[0]+=calm*1.6f*wave(t,BREATH,-1+side*.45);p[2]+=calm*(side*.6f*wave(t,BREATH,-.7)-1f*shift(t));}
            case SHIN->p[0]+=calm*2.6f*wave(t,BREATH,-1.7+side*.45)+1.5f*c;
            default->{}
        }
    }
}
