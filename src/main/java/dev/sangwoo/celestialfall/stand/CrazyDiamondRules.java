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

    // ---- T, its blood (2.173.0, user request: "이번에는 T스킬 만들자 그냥 t스킬은 내 몸에소 피를 뿌려 적에게 맞히고 적은
    // 1초동안 80% 슬로우 되고 1초동안 피가 화면을 가려 그리고 피는 20초까지 묻어 이제 피가 묻은 상태에서 y를 활성화하고 t를
    // 쓰면 몸에서 유리병을 꺼내 깨트리고 유리 조각에 피를 묻허 적에게 T를 3초마다 누르면 하나씩 날릴 수 있고 최대 6번 날릴 수
    // 있어"; asked and answered: the splash "몸에서 앞으로 1블록 범위로 한명만 맞을 수 있음", the shards "유도 · 한 조각 6",
    // its numbers "피해 5 · 15초/30초", its sounds from real recordings downloaded). T flicks its user's blood at the one
    // nearest in front of them, within SPLASH_REACH of their body's front (CrazyDiamondBlood): a guard takes it all; else it
    // deals SPLASH_DAMAGE, slows them SPLASH_SLOW for SPLASH_SLOW_TICKS, covers their screen with blood for BLIND_TICKS
    // (their client draws it), and leaves the blood on them BLOOD_TICKS. With that blood on someone, T in the restoration
    // mode takes a glass bottle out of its user's coat and has the stand smash it, the shards wetted with the blood: the
    // first flies BOTTLE_FIRST ticks on, and every T at least SHARD_EVERY ticks after the last throws one more, SHARDS in
    // all. Each flies to the blood it was wetted with (the blood mended back to its own: Crazy Diamond's restoring), curving
    // in on whom it is on and striking them SHARD_DAMAGE (a guard takes it), unless a block is in its way. The splash's
    // cooldown runs SPLASH_COOLDOWN from its end; the bottle's BOTTLE_COOLDOWN from its end: the last shard's flight over,
    // or the shards left fallen as the blood dries off them, whom it is on is gone, or the stand is not there to mend it.

    /** Ticks into the splash its blood leaves the hand and lands (the flick: the wind-up, then the snap), and how long the splash is. */
    public static final int SPLASH_CONTACT=5,SPLASH_LENGTH=14;
    /** What it deals. */
    public static final float SPLASH_DAMAGE=5;
    /** How long it slows whom it lands on (ticks) and by how much (0.8: a fifth of their speed). */
    public static final int SPLASH_SLOW_TICKS=20;public static final double SPLASH_SLOW=.8;
    /** How long the blood covers the screen of whom it lands on (ticks: their client draws it), and how long it stays on them. */
    public static final int BLIND_TICKS=20,BLOOD_TICKS=400;
    /** Ticks from its end until it is ready again (15 s). */
    public static final int SPLASH_COOLDOWN=300;
    /**
     * Its reach: one block from its user's body's front (blocks), its user's half width (the body's front from its middle),
     * half the width it covers, and the heights (above its user's feet) it covers.
     */
    public static final double SPLASH_REACH=1,BODY_HALF=.3,SPLASH_HALF=.5,SPLASH_LOW=.2,SPLASH_TOP=2;
    /**
     * Whether a body {@code forward} ahead of its user's feet, {@code side} to their side and {@code height} up (its feet), half
     * as wide as {@code halfWidth} and {@code tall} high, is in the splash's reach: some of it within a block of the front of
     * its user's body, a block wide, at a body's height.
     */
    public static boolean splashLane(double forward,double side,double height,double halfWidth,double tall){
        return forward-halfWidth<=BODY_HALF+SPLASH_REACH&&forward+halfWidth>=0&&Math.abs(side)<=SPLASH_HALF+halfWidth
            &&height<=SPLASH_TOP&&height+tall>=SPLASH_LOW;
    }
    /** The tick the splash is ready again after ending at {@code end}. */
    public static long splashReady(long end){return end+SPLASH_COOLDOWN;}
    /** Whether blood that landed at {@code landed} is still on them at {@code now}. */
    public static boolean bloodied(long now,long landed){return now>=landed&&now<landed+BLOOD_TICKS;}

    /** How many shards the bottle breaks into, what each deals, and the least ticks from one throw to the next (3 s). */
    public static final int SHARDS=6;public static final float SHARD_DAMAGE=6,SHARDS_TOTAL=SHARD_DAMAGE*SHARDS;
    public static final int SHARD_EVERY=60;
    /**
     * The bottle's timeline from T (ticks): taken out of the coat and tossed up, the stand's fist smashes it at BOTTLE_BREAK,
     * the shards wetted with the blood its user flicks over them, and the first thrown at BOTTLE_FIRST; its user does
     * nothing else until then (they may walk).
     */
    public static final int BOTTLE_BREAK=9,BOTTLE_FIRST=22;
    /** Ticks from a later throw's T to its shard leaving (the stand's flick), and how long the flick is. */
    public static final int THROW_LEAD=3,THROW_LENGTH=10;
    /** Ticks from its end until the bottle is ready again (30 s). */
    public static final int BOTTLE_COOLDOWN=600;
    /** How far off whom the blood is on may be for a shard to be thrown at them (blocks). */
    public static final double SHARD_RANGE=30;
    /** How fast a shard flies to them (blocks a tick, along its first way), and the least and most ticks its flight takes. */
    public static final double SHARD_SPEED=1.5;public static final int SHARD_LEAST=5,SHARD_MOST=20;
    /**
     * The shards' ring round their user, where they hang until they are thrown (blocks): its radius, its height above their
     * feet, how fast it goes round (degrees a tick), and how far each bobs up and down. It is the world's way round, not
     * their facing: the server and every client hang them alike.
     */
    public static final double RING=.95,RING_UP=1.2,RING_TURN=3,RING_BOB=.06;
    /** Where the {@code k}th shard hangs off its user's feet {@code age} ticks after the bottle began ({x, y, z} off them): on its ring, turned as it goes round, bobbing. */
    public static double[] hangs(int k,double age){
        double a=Math.toRadians(k*360.0/SHARDS+RING_TURN*age);
        return new double[]{Math.cos(a)*RING,RING_UP+RING_BOB*Math.sin(age*.21+k*1.7),Math.sin(a)*RING};
    }
    /** The tick the bottle is ready again after ending at {@code end}. */
    public static long bottleReady(long end){return end+BOTTLE_COOLDOWN;}
    /** Whether the {@code thrown}th shard (from 0; {@code thrown} have flown) may be thrown at {@code now}, the last having flown at {@code last}. */
    public static boolean mayThrow(int thrown,long now,long last){return thrown<SHARDS&&now>=last+SHARD_EVERY;}
    /** How many ticks a shard takes to reach whom it flies at {@code distance} off. */
    public static int flight(double distance){return Math.max(SHARD_LEAST,Math.min(SHARD_MOST,(int)Math.ceil(distance/SHARD_SPEED)));}
    /** How far the shard bows out on its way (its bend point, along its first heading, as a share of the way). */
    public static final double BOW=.38;
    /**
     * Where a shard is {@code u} of the way through its flight (0 to 1): a quadratic curve from where it left ({@code from}),
     * bowed through {@code bend}, to where whom it flies at is now ({@code to}): it leaves along its first heading and
     * curves in on them, faster and faster as the blood pulls it home (its speed from twice the first leg to twice the last).
     */
    public static double[] shardAt(double[] from,double[] bend,double[] to,double u){
        u=Math.max(0,Math.min(1,u));double a=(1-u)*(1-u),b=2*u*(1-u),c=u*u;
        return new double[]{a*from[0]+b*bend[0]+c*to[0],a*from[1]+b*bend[1]+c*to[1],a*from[2]+b*bend[2]+c*to[2]};
    }
    /**
     * The bend of a shard leaving {@code from} for {@code to} (whom it flies at as it leaves), {@code out} its heading away
     * from its user (a unit vector, flat): it goes out and up a little first, then turns in on them.
     */
    public static double[] bend(double[] from,double[] to,double[] out){
        double dx=to[0]-from[0],dy=to[1]-from[1],dz=to[2]-from[2],len=Math.sqrt(dx*dx+dy*dy+dz*dz);
        if(len<1e-6)return from.clone();
        double hx=dx/len*.62+out[0]*.55,hy=dy/len*.62+.5,hz=dz/len*.62+out[2]*.55,hl=Math.sqrt(hx*hx+hy*hy+hz*hz);
        double k=BOW*len/hl;
        return new double[]{from[0]+hx*k,from[1]+hy*k,from[2]+hz*k};
    }
}
