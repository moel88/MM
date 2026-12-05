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
    /**
     * The soonest after the blow lands that the floor is mended and the piece of it pulls them back (2.171.0's fixed time:
     * since 2.172.0 it pulls only when R calls it in the restoration mode, RESTORE_LEAD after the call, never sooner than
     * this), and how long it takes them back.
     */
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
    /** The tick (into the punch) the one it struck is pulled back from at the soonest, and the tick they are back where they were struck then. */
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

    // ---- Y, the restoration mode (2.172.0, user request: "Y스킬을 만들자 모드 전환이고 Y를 누르면 수복 모드로 전환 크레이지
    // 다이아몬드 주변 아우라가 핑크색에서 노란색으로 변하게 평타 러쉬가 전부 힐로 바뀌고 지금 R스킬은 그냥 강펀치만 나가게
    // 바꾸고 5초안에 Y로 모드전환해서 수복 모드로 다시 R 누르면 돌아오게", then "그냥 Y 수복모드 상태에서 R을 쓰면 강펀치 힐이
    // 나가게", with the recording of its sound ("저 효과음은 모드 전환할때 나오는 효과음"); asked and answered: what it heals
    // "피해의 2배", the basic attack "아직은 구현 X" (it stays the bare hands' as it was), the heal punch's cooldown "강펀치와
    // 함께 20초", Y's cooldown none ("아니다 Y쿨 X")). Y turns the stand's restoration mode on and off (CrazyDiamondMode).
    // Off, R is the strong punch alone: it throws whom it strikes with a piece of the floor in them, and nothing pulls them
    // back by itself; the piece waits WINDOW ticks in them. On, the rush heals whom its blows strike (RUSH_HEAL each,
    // nothing of its harm), and R is the heal punch (PUNCH_HEAL to the first one in its way, nothing more), unless a piece
    // of its strong punch waits in someone: then R calls it back (the restoring light from callAt, the pull RESTORE_LEAD
    // after, PULL_TICKS long, as 2.171.1's), whatever its cooldown. The strong punch and the heal punch share their
    // cooldown, from the end of the whole: the punch over, the one it struck home, or the piece fallen out of them.

    /** Ticks between two Y's that are heard: none to wait (the user's word), only a double press's guard. */
    public static final int MODE_RATE=2;
    /** The mode after Y: on if it was off and its user may have it on, off if it was on. */
    public static boolean modeAfter(boolean on,boolean may){return !on&&may;}
    /** What each of the rush's blows heals in the restoration mode (twice what it deals), and all of them held to the end. */
    public static final float RUSH_HEAL=2*RUSH_DAMAGE,RUSH_HEAL_TOTAL=RUSH_HEAL*RUSH_HITS;
    /** What the heal punch (R in the restoration mode) heals: twice the strong punch's damage. */
    public static final float PUNCH_HEAL=2*PUNCH_DAMAGE;
    /** How long after the strong punch's blow the piece of the floor waits in whom it struck for R in the restoration mode (ticks: five seconds); then it falls out of them. */
    public static final int WINDOW=100;
    /** Ticks from the restoring light's coming (the call) to the pull: the light and the piece's two tugs, 2.171.1's half second to eight tenths. */
    public static final int RESTORE_LEAD=PULL_AFTER-10;
    /** The soonest after the blow the restoring light comes (ticks): so the pull is never sooner than PULL_AFTER, as before. */
    public static final int CALL_SOONEST=PULL_AFTER-RESTORE_LEAD;
    /** Whether R at {@code now} can still call back the piece of a blow at {@code struck}: within its window. */
    public static boolean waits(long now,long struck){return now>=struck&&now<struck+WINDOW;}
    /** The tick the restoring light comes for R pressed at {@code press} (the window open) on a blow at {@code struck}: at once, or the soonest. */
    public static long callAt(long press,long struck){return Math.max(press,struck+CALL_SOONEST);}
    /** The tick the pull begins for a call at {@code call}, and the tick they are home. */
    public static long pullBegins(long call){return call+RESTORE_LEAD;}
    public static long homeBy(long call){return pullBegins(call)+PULL_TICKS;}
    /** The latest the one struck at {@code struck} can be home (its window's last call): the strong punch's cooldown runs from no later than this. */
    public static long latestHome(long struck){return homeBy(struck+WINDOW-1);}
}
