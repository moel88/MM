package dev.sangwoo.celestialfall.stand;

/**
 * The rules of Crazy Diamond's skills (pure; CrazyDiamondRulesTest).
 * <p>
 * Its rush, its E (2.170.0, user request: "E스킬 러쉬부터 만들어줘", with a recording of its "도라라라…" voice, the video
 * "Dorararara 2 (SFX)"; asked and answered: "스타플래티나 보다는 조금 약하게 골익보다는 세게", no blow at its end that
 * throws, "아니요, 연타만"). Star Platinum's rush (StarPlatinumRules, StarPlatinumRush, which runs all three stands' rushes)
 * between Star Platinum's and Gold Experience's: E held, the stand comes round to the front of its user and drives its
 * fists into whoever stands there, a blow every 2.1 ticks (Star Platinum's every 2, Gold Experience's every 2.2: some nine
 * and a half a second to their ten and nine) from RUSH_FIRST, RUSH_HITS in all, each RUSH_DAMAGE, until E is let go or
 * they have run out. It is as long as the recording (its last blow 4.05 seconds in, as the voice's long last shout ends;
 * Star Platinum's is as long, Gold Experience's 3.5), so held to the end it deals 38 to Star Platinum's 40 and Gold
 * Experience's 30, and a second of it 9.5 to their 10 and 9.1. Its way (StarPlatinumRules.rushLane), its user's slow
 * walk, the guard that takes its blows, the hold on whom it strikes and its cooldown are Star Platinum's rush's.
 */
public final class CrazyDiamondRules {
    private CrazyDiamondRules(){}
    /** The rush's first blow (ticks in: the stand has come round to the front) and how many there are. */
    public static final int RUSH_FIRST=3,RUSH_HITS=38;
    /** Tenths of a tick from one blow to the next: 2.1 ticks, so they fall two ticks apart, three once in ten. */
    public static final int RUSH_STEP=21;
    /** Each blow's damage, and all of them. */
    public static final float RUSH_DAMAGE=1,RUSH_TOTAL=RUSH_DAMAGE*RUSH_HITS;
    /** The tick (into the rush) blow {@code k} (from 0) lands on. */
    public static int rushBlowAt(int k){return RUSH_FIRST+(RUSH_STEP*k+5)/10;}
    /** The last blow, and the rush's end if E is held all the way (its fists have gone back by then): 4.2 seconds, as long as the recording. */
    public static final int RUSH_LAST=rushBlowAt(RUSH_HITS-1),RUSH_LENGTH=RUSH_LAST+3;
    /** Ticks from its end until it is ready again (Star Platinum's rush's, and Gold Experience's). */
    public static final int RUSH_COOLDOWN=StarPlatinumRules.RUSH_COOLDOWN;
    /** How long a blow holds whom it strikes (ticks): past the next, which is three ticks on at most. */
    public static final int RUSH_HOLD=6;
    /** Whether a blow lands {@code age} ticks into the rush. */
    public static boolean rushBlow(long age){
        if(age<RUSH_FIRST||age>RUSH_LAST)return false;
        int k=(int)((age-RUSH_FIRST)*10/RUSH_STEP);
        for(int i=Math.max(0,k-1);i<=Math.min(RUSH_HITS-1,k+1);i++)if(rushBlowAt(i)==age)return true;
        return false;
    }
    /** How many blows have landed {@code age} ticks into the rush. */
    public static int rushBlows(long age){int n=0;while(n<RUSH_HITS&&rushBlowAt(n)<=age)n++;return n;}
    /** The tick it is ready again after ending at {@code end}. */
    public static long rushReady(long end){return end+RUSH_COOLDOWN;}

    // ---- R, the blow that comes back (2.171.0, user request: "R스킬 아이디어 좀", then of the four ideas "2번으로 하는데
    // 한 번 더 도라는 안 꽂게", with the recording of its "도라!" ("효과음은 이거임"); asked and answered: damage 12 and a
    // cooldown of 20 s; a guard up takes it as "가드로 막으면 8데미지로 들어가고 날아가기만하고 끌려오지 않음"; once back,
    // "경직 없음"). With the stand out, R makes it wind up and drive one heavy punch into the first one in its way (Gold
    // Experience's overdrive's way and timing: PUNCH_CONTACT ticks on), the floor under them breaking with it. Whoever it
    // lands on with no guard up takes PUNCH_DAMAGE and flies off along the punch (FLING, some eight blocks on flat ground)
    // with a piece of that floor stuck in them; PULL_AFTER ticks after the blow Crazy Diamond mends the floor, and the piece
    // flies back into its place, dragging them back with it to where they were struck (PULL_TICKS, faster and faster, a
    // little up off the ground on the way: pulled, and pulled). There they are let go: no stagger, no hold. A guard up
    // takes it: PUNCH_GUARDED of it goes through the guard and they fly off as far, but nothing of the floor is stuck in
    // them and nothing pulls them back. A perfect guard takes it all (engine.Defense), as every blow a guard takes.

    /** Ticks into the punch its blow lands, and how long the punch is (Star Platinum's heavy punch's, Gold Experience's overdrive's). */
    public static final int PUNCH_CONTACT=12,PUNCH_LENGTH=28;
    /** What it deals with no guard up, and what of it goes through a guard. */
    public static final float PUNCH_DAMAGE=12,PUNCH_GUARDED=8;
    /** Ticks from its end until it is ready again (20 s). */
    public static final int PUNCH_COOLDOWN=400;
    /**
     * How it throws whom it strikes (blocks a tick, out along the punch and up): some eight blocks on flat ground, as the
     * game moves a body (the first tick from the ground, the air's drag, gravity, the slide), landing some twelve ticks on
     * and at rest before they are pulled back.
     */
    public static final double FLING=1.5,FLING_UP=.45;
    /** Ticks after the blow lands that the floor is mended and the piece of it pulls them back, and how long it takes them back. */
    public static final int PULL_AFTER=16,PULL_TICKS=8;
    /** How high over the straight way back they are lifted at its middle (blocks), and how far off the piece can still pull them back (blocks). */
    public static final double PULL_ARC=.6,PULL_RANGE=24;
    /** Whether a body {@code forward} ahead of the user's feet, {@code side} to their side and {@code height} up, half as wide as {@code halfWidth}, is in the punch's way (Star Platinum's finisher's reach). */
    public static boolean punchLane(double forward,double side,double height,double halfWidth){
        return forward>=StarPlatinumRules.NEAR-halfWidth&&forward<=StarPlatinumRules.REACH_BIG+halfWidth&&Math.abs(side)<=StarPlatinumRules.HALF_WIDTH+halfWidth
            &&height>=StarPlatinumRules.LOW&&height<=StarPlatinumRules.HIGH;
    }
    /** The tick it is ready again after ending (its punch over, or the one it struck back where they were struck) at {@code end}. */
    public static long punchReady(long end){return end+PUNCH_COOLDOWN;}
    /** The tick (into the punch) the one it struck is pulled back from, and the tick they are back where they were struck. */
    public static final int PULL_FROM=PUNCH_CONTACT+PULL_AFTER,PULL_BACK=PULL_FROM+PULL_TICKS;
    /** How far along their way back they are {@code u} of the way through it (0 to 1): from rest, faster and faster, home at full speed as the piece snaps into its place. */
    public static double pulled(double u){u=Math.max(0,Math.min(1,u));return Math.pow(u,1.8);}
    /** How far above the straight way back they are lifted {@code u} of the way through it (blocks). */
    public static double lifted(double u){u=Math.max(0,Math.min(1,u));return 4*u*(1-u)*PULL_ARC;}
    /** Where they are {@code u} of the way back from {@code from} to {@code home} ({x, y, z}). */
    public static double[] pullAt(double fx,double fy,double fz,double hx,double hy,double hz,double u){
        double k=pulled(u);
        return new double[]{fx+(hx-fx)*k,fy+(hy-fy)*k+lifted(u),fz+(hz-fz)*k};
    }
}
