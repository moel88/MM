package dev.sangwoo.celestialfall.client.stand;

/**
 * A bone of Crazy Diamond's model moving on top of its stance: its idle (2.169.0, user request: "기본 대기모션 만들어줘
 * 원작 참고해서", and asked which of the original's poses, "원작 설정을 보고 얘는 이런 대기 자세를 지을거다라고 상상하면서 너가
 * 창작"). Josuke's guardian, a close-range brawler with his short fuse, hangs behind its user like a heavyweight bodyguard
 * (its stance: tools/stand/make_crazy_diamond.py's idle): it breathes slow and deep, its chest heaving and its shoulders
 * rising, the whole body rising and sinking a little after each breath, heavier than Star Platinum's or Gold
 * Experience's float ({@link StarPlatinumMotion}, {@link GoldExperienceMotion}); its weight shifts from one side to the
 * other as a fighter's does; its head keeps a slow watch; and once every two breaths, at the top of the breath in, its
 * fists clench harder (its forearms curling, its elbows going out, its chest swelling and its body rising a little, its
 * chin going down to glare, its fists trembling: the temper it holds back) and let go as it breathes out, a lesser
 * clench on the breath between. Its legs hang, each a little after the one above. Standing to be looked at ({@code
 * calm} 0) only its breath moves. Every movement is a smooth function of the clock in seconds, so each frame between
 * ticks has its own pose.
 */
record CrazyDiamondMotion(int kind,float index) {
    static final int STILL=0,ROOT=1,HIPS=2,TORSO=3,CHEST=4,NECK=5,HEAD=6,ARM=7,FOREARM=8,HAND=9,LEG=10,SHIN=11,FOOT=12;
    /** One breath (seconds), and how far the float rises and sinks with it (units; 0.09 of a block at its size). */
    static final double BREATH=4.4;
    static final float BOB=1.8f;
    /** The clench comes once every two breaths; how fast its fists tremble while it does (per second). */
    static final double FLEX=2*BREATH,TREMBLE=7.5;
    /** What part a bone of the model is, by its name in tools/stand/make_crazy_diamond.py. */
    static CrazyDiamondMotion of(String name){
        float side=name.startsWith("right")?1:-1;
        switch(name){
            case "root":return new CrazyDiamondMotion(ROOT,0);
            case "hips":return new CrazyDiamondMotion(HIPS,0);
            case "torso":return new CrazyDiamondMotion(TORSO,0);
            case "chest":return new CrazyDiamondMotion(CHEST,0);
            case "neck":return new CrazyDiamondMotion(NECK,0);
            case "head":return new CrazyDiamondMotion(HEAD,0);
            default:break;
        }
        if(name.endsWith("_arm"))return new CrazyDiamondMotion(ARM,side);
        if(name.endsWith("_forearm"))return new CrazyDiamondMotion(FOREARM,side);
        if(name.endsWith("_hand"))return new CrazyDiamondMotion(HAND,side);
        if(name.endsWith("_leg"))return new CrazyDiamondMotion(LEG,side);
        if(name.endsWith("_shin"))return new CrazyDiamondMotion(SHIN,side);
        if(name.endsWith("_foot"))return new CrazyDiamondMotion(FOOT,side);
        return new CrazyDiamondMotion(STILL,0);
    }
    static float wave(double t,double period,double phase){return (float)Math.sin(2*Math.PI*t/period+phase);}
    /** How far into a breath in it is: 0 breathed out, 1 at the top of the breath (the first top half a breath on). */
    static float inhale(double t){return (float)(.5-.5*Math.cos(2*Math.PI*t/BREATH));}
    /** The breath as a swing from -1 (breathed out) to 1 (the top of the breath in), a little later by {@code lag} seconds. */
    static float breath(double t,double lag){return (float)-Math.cos(2*Math.PI*(t-lag)/BREATH);}
    private static float rise(double a,double b,double x){double k=Math.max(0,Math.min(1,(x-a)/(b-a)));return (float)(k*k*(3-2*k));}
    /**
     * How hard its fists clench (0 to 1): coming in over 0.7 s up to the top of the first breath of two (half a breath
     * in), held 0.4 s and let go over 1.3 s as it breathes out; a third as hard at the top of the next breath. Smooth
     * (eased in and out, nothing at either end of the two breaths), so no joint starts or stops with a jolt.
     */
    static float clench(double t){
        double u=t-FLEX*Math.floor(t/FLEX),top=BREATH/2;
        return rise(top-.85,top-.15,u)*(1-rise(top+.25,top+1.55,u))
            +.3f*rise(top+BREATH-.7,top+BREATH-.1,u)*(1-rise(top+BREATH+.2,top+BREATH+1.2,u));
    }
    /** The weight going over from one side to the other and back once every two breaths (-1 to 1). */
    static float shift(double t){return wave(t,FLEX,.4);}
    /**
     * Adds this bone's movement at t seconds to its pose (turn x, y, z in degrees as Blockbench writes them, offset x, y,
     * z in units); {@code calm} is how far it floats at rest (1) rather than stands to be looked at (0). A positive x turn
     * tips a bone's top forward and swings a hanging one back; a positive z turn takes the right arm out (the left in).
     */
    void add(float[] p,double t,float calm){
        float c=calm*clench(t),shake=c*(float)Math.sin(2*Math.PI*TREMBLE*t+index*1.3);
        switch(kind){
            case ROOT->{
                p[4]+=calm*BOB*breath(t,.35)+.3f*c;
                p[3]+=calm*.35f*wave(t,9.7,1);p[5]+=calm*.3f*wave(t,7.1,2);
                p[1]+=calm*1.8f*wave(t,12.3,0);p[2]+=calm*.6f*wave(t,10.9,.4);
            }
            case HIPS->{p[0]+=.4f*calm*breath(t,-.3);p[2]+=calm*1.5f*shift(t);p[1]+=calm*1.2f*wave(t,10.9,1.7);}
            case TORSO->p[0]+=.5f*breath(t,0);
            case CHEST->{p[0]-=1.5f*breath(t,.1)+2.6f*c;p[2]-=calm*.7f*shift(t);}
            case NECK->p[0]+=.4f*breath(t,.25);
            case HEAD->{
                p[0]+=.8f*breath(t,.4)+3f*c;
                p[1]+=calm*(4.5f*wave(t,13.1,0)+1.2f*wave(t,5.3,.8));
                p[2]+=calm*(1f*wave(t,9.1,.7)-.6f*shift(t));
            }
            case ARM->{
                p[2]+=index*((.4f+.9f*calm)*inhale(t)+4f*c);
                p[0]+=calm*1.4f*wave(t,5.7,index)+2.5f*c;
            }
            case FOREARM->p[0]-=calm*(1f+wave(t,BREATH,.9))+8f*c+.5f*shake;
            case HAND->p[0]+=calm*1.6f*breath(t,.55)-4f*c+.8f*shake;
            case LEG->{p[0]+=calm*1.8f*wave(t,BREATH,-.9+index*.5);p[2]+=index*calm*.9f*wave(t,BREATH,-.6);}
            case SHIN->p[0]+=calm*2.4f*wave(t,BREATH,-1.5+index*.5)+1.5f*c;
            case FOOT->p[0]+=calm*3.2f*wave(t,BREATH,-2.1+index*.5);
            default->{}
        }
    }
}
