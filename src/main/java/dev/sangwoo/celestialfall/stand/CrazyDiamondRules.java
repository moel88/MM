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
    // its numbers "피해 5 · 15초/30초", its sounds from real recordings downloaded. 2.174.0, user request: "피 뿌리는 범위를
    // 플레이어가 보는 방향 세로로 5블록으로 늘려주고 유리 조각이 플레이어 폼속에서 꺼내서 플레이어가 던지게 그리고 이펙트들을 더
    // 잘 만들어줘"; asked and answered: "앞으로 5블록, 한 명" (landing later the further it flies), "병은 깨고, 조각은 품속에").
    // T flicks its user's blood at the one nearest in front of them, within SPLASH_REACH of their body's front
    // (CrazyDiamondBlood): judged as it leaves the hand (SPLASH_LEAVES), it flies to them (splashFlight) and lands: a guard
    // takes it all; else it deals SPLASH_DAMAGE, slows them SPLASH_SLOW for SPLASH_SLOW_TICKS, covers their screen with
    // blood for BLIND_TICKS (their client draws it), and leaves the blood on them BLOOD_TICKS. With that blood on someone,
    // T in the restoration mode takes a glass bottle out of its user's coat and has the stand smash it: the shards fall into
    // its user's other hand, are wetted with the blood and tucked into the coat; the first is drawn out and thrown by its
    // user's hand BOTTLE_FIRST ticks on, and every T at least SHARD_EVERY after the last draws out and throws one more,
    // SHARDS in all. Each flies to the blood it was wetted with (the blood mended back to its own: Crazy Diamond's
    // restoring), curving in on whom it is on and striking them SHARD_DAMAGE (a guard takes it), unless a block is in its
    // way. The splash's cooldown runs SPLASH_COOLDOWN from its end; the bottle's BOTTLE_COOLDOWN from its end: its last
    // shard leaving the hand (all thrown: the user's 'all six thrown'; it flies on and strikes), or the shards left fall out of the coat as the blood dries off them, whom it is on is gone, or
    // the stand is not there to mend it.

    /**
     * Ticks into the splash its blood leaves the hand (the slash: nothing stops it from then, and whom it is for is judged
     * where its presser saw them then), and how long the splash is. (2.175.0, user request: "원작은 머리에서 흘러내리는 피를
     * 손에 묻히고 스탠드가 피를 참격처럼 날리는거야"; asked and answered: "0.45초로 늦춤": its user wipes the blood running
     * down from their head onto their hand and swings it, the stand behind them swinging with them, and it flies as a
     * slash. 2.173.0 to 2.174.1's left at 0.2 s and was over at 0.7 s.)
     */
    public static final int SPLASH_LEAVES=9,SPLASH_LENGTH=19;
    /** What it deals. */
    public static final float SPLASH_DAMAGE=5;
    /** How long it slows whom it lands on (ticks) and by how much (0.8: a fifth of their speed). */
    public static final int SPLASH_SLOW_TICKS=20;public static final double SPLASH_SLOW=.8;
    /** How long the blood covers the screen of whom it lands on (ticks: their client draws it), and how long it stays on them. */
    public static final int BLIND_TICKS=20,BLOOD_TICKS=400;
    /** Ticks from its end until it is ready again (15 s). */
    public static final int SPLASH_COOLDOWN=300;
    /**
     * Its reach: five blocks from its user's body's front (2.174.0; 2.173.0's was one), its user's half width (the body's
     * front from its middle), half the width it covers, and the heights (above its user's feet) it covers.
     */
    public static final double SPLASH_REACH=5,BODY_HALF=.3,SPLASH_HALF=.5,SPLASH_LOW=.2,SPLASH_TOP=2;
    /**
     * Whether a body {@code forward} ahead of its user's feet, {@code side} to their side and {@code height} up (its feet), half
     * as wide as {@code halfWidth} and {@code tall} high, is in the splash's reach: some of it within five blocks of the front
     * of its user's body, a block wide, at a body's height.
     */
    public static boolean splashLane(double forward,double side,double height,double halfWidth,double tall){
        return forward-halfWidth<=BODY_HALF+SPLASH_REACH&&forward+halfWidth>=0&&Math.abs(side)<=SPLASH_HALF+halfWidth
            &&height<=SPLASH_TOP&&height+tall>=SPLASH_LOW;
    }
    /** How fast the blood flies (blocks a tick: 30 a second). */
    public static final double SPLASH_SPEED=1.5;
    /** The ticks the blood flies to a body whose near side is {@code near} blocks ahead of its user's feet: from the front of its user's body at SPLASH_SPEED, at least one. */
    public static int splashFlight(double near){return Math.max(1,(int)Math.ceil(Math.max(0,near-BODY_HALF)/SPLASH_SPEED-1e-9));}
    /** The most it flies (to the far end of its reach), and the latest it lands (ticks into the splash). */
    public static final int SPLASH_FLIGHT_MOST=splashFlight(BODY_HALF+SPLASH_REACH),SPLASH_LATEST=SPLASH_LEAVES+SPLASH_FLIGHT_MOST;
    /** How far whom it flies at may have gone from its user's feet by the time it lands for it still to land on them (blocks). */
    public static final double SPLASH_HOLDS=BODY_HALF+SPLASH_REACH+3;
    /** The tick the splash is ready again after ending at {@code end}. */
    public static long splashReady(long end){return end+SPLASH_COOLDOWN;}
    /** Whether blood that landed at {@code landed} is still on them at {@code now}. */
    public static boolean bloodied(long now,long landed){return now>=landed&&now<landed+BLOOD_TICKS;}

    /** How many shards the bottle breaks into, what each deals, and the least ticks from one throw to the next (3 s). */
    public static final int SHARDS=6;public static final float SHARD_DAMAGE=6,SHARDS_TOTAL=SHARD_DAMAGE*SHARDS;
    public static final int SHARD_EVERY=60;
    /**
     * The bottle's timeline from T (ticks): taken out of the coat and tossed up, the stand's fist smashes it at BOTTLE_BREAK;
     * the shards fall into its user's other hand, are wetted with the blood its user flicks over them and tucked into the
     * coat; the first is drawn out of the coat and thrown at BOTTLE_FIRST (2.174.0); its user does nothing else until then
     * (they may walk).
     */
    public static final int BOTTLE_BREAK=9,BOTTLE_FIRST=27;
    /** Ticks from a throw's T to its shard leaving its user's hand (2.174.0: the hand into the coat, the shard drawn out, raised beside the head and thrown). */
    public static final int THROW_LEAD=7;
    /** Ticks from its end until the bottle is ready again (30 s). */
    public static final int BOTTLE_COOLDOWN=600;
    /** How far off whom the blood is on may be for a shard to be thrown at them (blocks). */
    public static final double SHARD_RANGE=30;
    /** How fast a shard flies to them (blocks a tick, along its first way), and the least and most ticks its flight takes. */
    public static final double SHARD_SPEED=1.5;public static final int SHARD_LEAST=5,SHARD_MOST=20;
    /**
     * Where the throwing hand lets a shard go (2.174.0; 2.174.1: further out in front, the whole body thrown into it;
     * 2.175.0: thrown like a discus, the arm swung round flat at the shoulders' height and let go out at the right front),
     * off its user's feet as they face (blocks: ahead, to the side of their throwing arm, up): the client's throwing hand
     * at its release (DiamondFling.throwing, tested to agree).
     */
    public static final double THROW_AHEAD=.311,THROW_SIDE=.776,THROW_UP=1.118;
    /** Where a shard leaves the hand of its user at {@code x y z} facing {@code yaw} (degrees), {@code right}-handed or not: {x, y, z}. */
    public static double[] thrownFrom(double x,double y,double z,float yaw,boolean right){
        double r=Math.toRadians(yaw),fx=-Math.sin(r),fz=Math.cos(r),side=right?THROW_SIDE:-THROW_SIDE;
        // its right (the game's: -z of where it faces turned a quarter) is (-fz, fx)
        return new double[]{x+fx*THROW_AHEAD-fz*side,y+THROW_UP,z+fz*THROW_AHEAD+fx*side};
    }
    /** How far each shard swerves off its thrower's facing as it leaves (degrees, by its number): no two curve in alike. */
    static final double[] SWERVE={-16,14,-8,20,-22,9};
    /** The flat way shard {@code k} heads out as it leaves a hand facing {@code yaw}: its thrower's facing swerved a little. */
    public static double[] thrownOut(float yaw,int k){
        double r=Math.toRadians(yaw+SWERVE[Math.floorMod(k,SWERVE.length)]);
        return new double[]{-Math.sin(r),0,Math.cos(r)};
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
     * The bend of a shard leaving {@code from} for {@code to} (whom it flies at as it leaves), {@code out} its heading as
     * it was thrown (a unit vector, flat): it goes out along its heading and turns in on them, flat as a discus (2.175.0,
     * user request: "포물선으로 던지지말고 약간 원반 던지기 처럼 간지나게 던지면 좋을 거 같아": 2.173.0 to 2.174.1's went
     * up a little first, a hump over its way); its height runs straight from the hand to them.
     */
    public static double[] bend(double[] from,double[] to,double[] out){
        double dx=to[0]-from[0],dy=to[1]-from[1],dz=to[2]-from[2],len=Math.sqrt(dx*dx+dy*dy+dz*dz);
        if(len<1e-6)return from.clone();
        double hx=dx/len*.62+out[0]*.55,hy=dy/len*.62,hz=dz/len*.62+out[2]*.55,hl=Math.sqrt(hx*hx+hy*hy+hz*hz);
        double k=BOW*len/hl;
        return new double[]{from[0]+hx*k,from[1]+hy*k,from[2]+hz*k};
    }

    // ---- G, the beatdown (2.176.0, user request: "G스킬 비트다운을 만들어줘 도라라라 소리나 비트다운 소리는 너가 알아서
    // 다운받고 나 자러갈거니까 질문하지 말고 만들어놔 그냥"). Star Platinum's and Gold Experience's beatdowns' ways
    // (StarPlatinumBeatdown, GoldExperienceBeatdown), with this one's script: G makes its user glow first (CutsceneGlow), and
    // as the glow ends the stand throws its opening "도라!" (R's recording, BEAT_OPENER_SOUND, its crack on the blow),
    // landing BEAT_CUT ticks on on the first one in its way; a guard up breaks and nothing more comes of it; no one there,
    // nothing. Landing on one with no guard up, the cutscene, on the sound of the user's clip alone (BEAT_SOUND, the clip's
    // from 0.9 s: 2.179.0, "아니면 소리만 이용하고 비트다운을 새로 만드는 방법도 있어"). (2.180.0, user request: "뭔가 크레이지
    // 다이아몬드만에 특색이 없어"; asked and answered: "마지막타 말고 비트다운에도 만들고 싶은데", "적 뒤에 바위를 소환하고
    // 벽에 몰아놓고 패고 마지막에 안잴로 바위 만들기", my reading of it "맞음, 이대로", and after it "4초 갇힘".) Crazy
    // Diamond's own: the one struck knocked back (BEAT_BACK), the ground behind them broken and mended into a rock (BEAT_WALL
    // behind where they are pinned, drawn by every client); the stand seizes them and slams them back against it (BEAT_SLAM,
    // as far as there is room), its first great blow on the sound's first crack (BEAT_RUSH_FIRST) and its rush pounding
    // them pinned there through its "도라라라…", a blow every BEAT_RUSH_EVERY ticks; its last blow (BEAT_FINAL) breaks them and
    // the rock together, and the pieces come back on the sound's rising whine and close round them on its boom (BEAT_FUSED):
    // Angelo's rock in the original. What is left of its damage is dealt then, killing them if it was more than they had;
    // none of its blows before takes them below one health. Alive, the rock holds them ROCK_HOLD ticks past the cutscene's
    // end (BEAT_END) unless they evade out of it (or something moves them ROCK_SLIP off).

    /** The opening punch lands BEAT_CUT ticks in (Star Platinum's and Gold Experience's), and is over BEAT_OPENER_LENGTH in. */
    public static final int BEAT_CUT=16,BEAT_OPENER_LENGTH=30;
    /** The opening "도라!" starts here: R's recording, its crack 0.4 s in (CrazyDiamondPunch's), on the blow. */
    public static final int BEAT_OPENER_SOUND=BEAT_CUT-8;
    /** The cutscene's sound (the clip's from 0.9 s, tools/stand/cut_diamond_beatdown.py) starts here (1.7 s). */
    public static final int BEAT_SOUND=BEAT_CUT+18;
    /**
     * The rush's blows: one every BEAT_RUSH_EVERY ticks from BEAT_RUSH_FIRST (2.4 s: the first great blow, on the sound's
     * first crack), BEAT_RUSH_HITS in all (to 6.7 s, as its "도라라라…" ends).
     */
    public static final int BEAT_RUSH_FIRST=BEAT_CUT+32,BEAT_RUSH_EVERY=2,BEAT_RUSH_HITS=44,BEAT_RUSH_LAST=BEAT_RUSH_FIRST+BEAT_RUSH_EVERY*(BEAT_RUSH_HITS-1);
    /** Its last blow, breaking them and the rock together (7.0 s, as the sound's roar rises). */
    public static final int BEAT_FINAL=BEAT_CUT+124;
    /** The rock closes round them on the sound's boom (8.65 s): the rest of its damage; the cutscene's end (9.7 s). */
    public static final int BEAT_FUSED=BEAT_CUT+157,BEAT_END=BEAT_CUT+178;
    /** How long the rock holds them past the cutscene's end (ticks: "4초 갇힘"). */
    public static final int ROCK_HOLD=80;
    /** How far off where the rock closed they must be moved to be out of it (blocks: something moved them, not its evasive). */
    public static final double ROCK_SLIP=.75;
    /** Its damage at full health, more the lower it is (beatdownDamage: between Star Platinum's 60 and Gold Experience's 45, as its rush is between theirs). */
    public static final float BEAT_DAMAGE=55;
    /** The rush's share of it (its blows' together), and the last blow's (what is left: what cannot be dealt yet, the rock's as it closes). */
    public static final float BEAT_RUSH_SHARE=.6f,BEAT_FINAL_SHARE=1-BEAT_RUSH_SHARE;
    /** Ticks from its end until it is ready again (2.5 minutes: between Star Platinum's 2 and Gold Experience's 3). */
    public static final int BEAT_COOLDOWN=3000;
    /** Where the one struck is knocked to: BEAT_BACK past where they stood, BEAT_HOLD_MIN to BEAT_HOLD_MAX ahead of its user. */
    public static final double BEAT_BACK=.4,BEAT_HOLD_MIN=2.8,BEAT_HOLD_MAX=4.4;
    /** How far it slams them on back from there against the rock (blocks, as far as there is room: where they are pinned, in steps of .05). */
    public static final double BEAT_SLAM=.55;
    /** The rock's middle behind where they are pinned (blocks along the blow, on the ground): their back against its face. */
    public static final double BEAT_WALL=1.35;
    public static float beatdownDamage(float health,float max){
        float lost=max<=0?0:Math.max(0,Math.min(1,1-health/max));
        return BEAT_DAMAGE*(1+lost);
    }
    /** The share of its damage the blow {@code age} ticks into it deals (0: none then). */
    public static float beatShare(long age){
        if(age>=BEAT_RUSH_FIRST&&age<=BEAT_RUSH_LAST&&(age-BEAT_RUSH_FIRST)%BEAT_RUSH_EVERY==0)return BEAT_RUSH_SHARE/BEAT_RUSH_HITS;
        return age==BEAT_FINAL?BEAT_FINAL_SHARE:0;
    }
    /** How far ahead of its user the one struck is knocked, from how far ahead they stood. */
    public static double beatHold(double ahead){return Math.max(BEAT_HOLD_MIN,Math.min(BEAT_HOLD_MAX,ahead+BEAT_BACK));}
    /** The tick it is ready again after ending at {@code end}. */
    public static long beatReady(long end){return end+BEAT_COOLDOWN;}
    /** The tick the rock round them crumbles: ROCK_HOLD past the end of the cutscene its punch began at {@code start}. */
    public static long rockUntil(long start){return start+BEAT_END+ROCK_HOLD;}

    // ---- H, break and restore (2.182.0, user request: "H스킬 추천 해줘", then of the four ideas "1번으로 해줘 그리고 광역
    // 회복은 원작 파괴니까 아직은 넣지마"; asked and answered: "합 30 · 반경 6 · 45초", "가드로 막힘", "같은 공격" in the
    // restoration mode, its sound cut from downloaded real recordings). (2.183.0, user request: "이펙트를 더 크게 만들자
    // 엘든링에 내리는 별의 짐승 성체가 2페이즈가 되면 하는 패턴이랑 비슷 할 정도로 이펙트를 만들어줘 일단 어떤 패턴인지
    // 파악하고 질문해": the Full-Grown Fallingstar Beast's Reverse Gravity, read from its fight and confirmed ("맞음, 이
    // 패턴"); asked and answered: "원작처럼 약 3초 붙잡음", "맞는 범위도 넓힘 (약 10블록)", "분홍·노랑 그대로 (추천)".)
    // (2.186.0, user request: "이제 H스킬을 조정하자 범위를 대폭 줄이고 공중에 떠 있는 블록은 떠있을때부터 노란색 이펙트가
    // 둘러져있게"; asked how far and answered: "5블록". Its reach is 5 again, half of 2.183.0's; the rest of it as it was.)
    // Its user on the ground with the stand out, H makes it come round to the front, raise both fists high over its head
    // and hammer them down on the ground BREAK_AHEAD in front of its user, BREAK_AT ticks in: the ground round where they
    // land breaks, and everyone within BREAK_RADIUS of it (their near side; from BREAK_LOW under its ground to BREAK_HIGH
    // over it; in its sight) takes BREAK_DAMAGE and is lifted off the ground (2.183.0: no longer thrown; the stand rears
    // up and they rise with the ground's boulders, {@link #lifted}: up some FLOAT blocks in LIFT_TICKS, hanging there
    // bobbing and drifting a little higher, staggered, nothing they do going through, until the ground is mended). An
    // evasive takes them out of it (CombatManager.untouchable), as does anything else that moves them off where they
    // hang or holds them. RESTORE_AFTER ticks after the blow Crazy Diamond mends the ground, both fists hammered down
    // again: the boulders fly back down into their places, and everyone still hanging is slammed down with them
    // (SLAM_DOWN), striking the ground SLAM_LAG ticks on for SLAM_DAMAGE. A guard up against the blow takes it whole (the
    // guard's own way, CombatManager.block: a perfect one turns its user back, a worn one may break): nothing through,
    // not lifted, nothing slams them down. Its user is held where they stand from the press until the slam (HOLD); its
    // cooldown runs from its end (BREAK_LENGTH; stopped short, from then).

    /**
     * Ticks into it the two fists land and the ground breaks; the ground is mended RESTORE_AFTER after (2.183.0: 2.9 s,
     * the beast's three seconds aloft); whom it slams strike the ground SLAM_LAG after that.
     */
    public static final int BREAK_AT=9,RESTORE_AFTER=58,RESTORE_AT=BREAK_AT+RESTORE_AFTER,SLAM_LAG=2,SLAM_AT=RESTORE_AT+SLAM_LAG;
    /** How long its user is held where they stand (ticks: until the slam), and its length (its end, the stand back in its guard). */
    public static final int HOLD=SLAM_AT,BREAK_LENGTH=SLAM_AT+11;
    /** What the breaking blow deals and what the slam does after it (the user's 30 in all). */
    public static final float BREAK_DAMAGE=18,SLAM_DAMAGE=12,BREAK_TOTAL=BREAK_DAMAGE+SLAM_DAMAGE;
    /** Ticks from its end until it is ready again (45 s). */
    public static final int BREAK_COOLDOWN=900;
    /** The ground breaks round the point BREAK_AHEAD in front of its user's feet (where the two fists land), out to BREAK_RADIUS (2.186.0: 5, the user's "범위를 대폭 줄이고" and "5블록"; 2.183.0: 10, "약 10블록"; 2.182.0: 6). */
    public static final double BREAK_AHEAD=1.7,BREAK_RADIUS=5;
    /** How far under and over that ground one's feet may be for it to reach them (blocks). */
    public static final double BREAK_LOW=1.5,BREAK_HIGH=3;
    /**
     * (2.183.0) Whom the blow reaches is lifted: up over LIFT_TICKS (fast at first, slowing to a stop), to FLOAT blocks
     * over where they stood, give or take FLOAT_SPREAD each (no two hang at one height), no higher than the space over
     * them lets them; hanging there they drift DRIFT higher until the ground is mended and bob BOB up and down every
     * BOB_PERIOD ticks, coming in over BOB_IN.
     */
    public static final int LIFT_TICKS=10;
    public static final double FLOAT=3.4,FLOAT_SPREAD=.4,DRIFT=.35,BOB=.1,BOB_PERIOD=30,BOB_IN=12;
    /**
     * How fast the slam brings them down (blocks a tick): from as high as they hang they strike the ground within SLAM_LAG
     * ticks (2.183.0: 2.4, as they hang up to 4.25 blocks up; 2.0 brought the highest down a tick late).
     */
    public static final double SLAM_DOWN=2.4;
    /** How far from where the ground broke one lifted may be (blocks, flat) and still be slammed down with the boulders. */
    public static final double SLAM_REACH=BREAK_RADIUS+3;
    /** How long the slam staggers them after it (ticks: a moment on the ground). */
    public static final int SLAM_STAGGER=6;
    /**
     * (2.183.0) While they hang they are staggered a little at a time (HELD_FOR ticks, again every HELD_EVERY): let go of,
     * it runs out within HELD_FOR.
     */
    public static final int HELD_FOR=10,HELD_EVERY=5;
    /**
     * (2.183.0) How far off where they hang one may be moved by something else and still be held (blocks): a player (whose
     * own client lifts them, and whom the server sees late: their place at the word and at the blow may differ by the
     * road they ran between) by OFF_PLAN, flat, or up and down once they hang; one the server lifts by OFF_DRIVEN from
     * where it put them.
     */
    public static final double OFF_PLAN=2.5,OFF_DRIVEN=1.0;
    /** The longest one lifted is spared the fall's harm (ticks: until they have stood on the ground again after the slam). */
    public static final int SPARED=200;
    /** The tick it is ready again after ending at {@code end}. */
    public static long breakReady(long end){return end+BREAK_COOLDOWN;}
    /** Where the ground breaks for a user at ({@code x},{@code y},{@code z}) facing {@code yaw} (degrees, the game's: 0 south). */
    public static double[] breakCenter(double x,double y,double z,float yaw){
        double r=Math.toRadians(yaw);return new double[]{x-Math.sin(r)*BREAK_AHEAD,y,z+Math.cos(r)*BREAK_AHEAD};
    }
    /** Whether one standing ({@code dx},{@code dy},{@code dz}) off where the ground breaks, {@code halfWidth} wide each way, is in its reach. */
    public static boolean breakArea(double dx,double dy,double dz,double halfWidth){
        return dy>=-BREAK_LOW&&dy<=BREAK_HIGH&&Math.hypot(dx,dz)-halfWidth<=BREAK_RADIUS;
    }
    /** A number from 0 to 1 for {@code seed}, the same on the server and every client. */
    public static double unit(long seed){
        long z=seed*0x9E3779B97F4A7C15L;z=(z^(z>>>30))*0xBF58476D1CE4E5B9L;z=(z^(z>>>27))*0x94D049BB133111EBL;z^=z>>>31;
        return (z>>>11)*0x1.0p-53;
    }
    /**
     * (2.183.0) How high {@code entity} (its network id) is to hang (blocks over where it stood): FLOAT give or take
     * FLOAT_SPREAD, no higher than {@code room} (the space over its head) lets it drift and bob in.
     */
    public static double liftTop(int entity,double room){
        double h=FLOAT+FLOAT_SPREAD*(2*unit(entity*31L+7)-1);
        return Math.max(0,Math.min(h,room-DRIFT-BOB));
    }
    /** How far up the space over a body lets it be lifted at most (blocks over its head): its height and the drift and bob over it, a little more. */
    public static final double ROOM=FLOAT+FLOAT_SPREAD+DRIFT+BOB+.5;
    /**
     * (2.183.0) How high one lifted to {@code top} is {@code ticks} after the blow (blocks over where they stood, between
     * the ticks too): rising fast at first and slowing to a stop at {@code top} after LIFT_TICKS, then drifting DRIFT
     * higher until the ground is mended and bobbing (its phase {@code entity}'s own), the drift and bob as small as the
     * room they have left (one with none is not lifted at all).
     */
    public static double lifted(double ticks,double top,int entity){
        if(ticks<=0||top<=0)return 0;
        if(ticks<LIFT_TICKS){double u=1-ticks/LIFT_TICKS;return top*(1-u*u*u);}
        double s=ticks-LIFT_TICKS,k=Math.min(1,top),hover=RESTORE_AFTER-LIFT_TICKS;
        double d=Math.min(1,s/hover);d=d*d*(3-2*d);
        double bob=Math.sin(2*Math.PI*s/BOB_PERIOD+unit(entity*53L+11)*2*Math.PI)*Math.min(1,s/BOB_IN);
        return top+k*(DRIFT*d+BOB*bob);
    }
    /** How many ticks a body {@code height} up takes to strike the ground once slammed (SLAM_DOWN, then as it falls). */
    public static int slamFall(double height){
        double y=height,v=-SLAM_DOWN;int n=0;
        while(y>0&&n<40){y+=v;v=(v-.08)*.98;n++;}
        return n;
    }

    // ---- Its basic attack (2.184.0, user request: "그럼 일단은 만들고 있던 크레이지 다이아몬드를 이어서 제작해보자"; to the
    // proposal "주먹 4타(왼 잽, 오른 스트레이트, 왼 훅, 4타에 상대를 날려 보냄), 세기 스타플래티나보다 조금 약하고 골드
    // 익스피리언스보다 셈, 소리 주먹 소리만('도라!' 외침 없음)": "이대로 만들어"). With the stand out, the attack key makes it
    // throw Star Platinum's four punches (StarPlatinumAttack; Gold Experience's are the same four, GoldExperienceAttack),
    // between the two as its rush is: the punch lands M1_CONTACT ticks in on everyone in its way (Star Platinum's punches'
    // way, StarPlatinumRules.lane). The first three a guard takes, and they stagger whom they strike; the fourth no guard
    // takes and it throws them along it (Star Platinum's finisher's throw). The next may start M1_STEP ticks after one
    // began (a press up to M1_BUFFER ticks before is kept); begun later than M1_GRACE after that, the combo is broken and
    // rests M1_REST ticks; after the fourth it rests that long once it is over. My own choices (the user may change them):
    // Star Platinum's CONTACT 4, 4, 9, 10, STEP 6, 6, 13, LENGTH 10, 10, 17, 23, harm 5, 5, 6, 10; Gold Experience's 4, 4,
    // 10, 11, 7, 7, 14, 11, 11, 19, 25 and 4, 4, 5, 8; these between.

    /** Ticks into each punch (1 to 4) its blow lands. */
    public static final int[] M1_CONTACT={0,4,4,10,10};
    /** Ticks from a punch's start until the next may start (none after the fourth: the rest). */
    public static final int[] M1_STEP={0,7,7,13,0};
    /** How long each punch is (ticks): its stand back in its guard. */
    public static final int[] M1_LENGTH={0,10,10,18,24};
    /** Each punch's damage (23.5 in all; Star Platinum's 26, Gold Experience's 21). */
    public static final float[] M1_DAMAGE={0,4.5f,4.5f,5.5f,9};
    /** A press this many ticks before the next punch may start is kept for it; begun no later than M1_GRACE after it may, the combo holds; it rests M1_REST (Star Platinum's). */
    public static final int M1_BUFFER=StarPlatinumRules.BUFFER,M1_GRACE=StarPlatinumRules.GRACE,M1_REST=StarPlatinumRules.REST;
    /** The fourth's throw (blocks a tick, along it and up: Star Platinum's finisher's). */
    public static final double M1_FLY=StarPlatinumRules.FLY,M1_FLY_UP=StarPlatinumRules.FLY_UP;
    /** Whether a body ahead along a punch (blocks from its user's feet) is in its way: Star Platinum's punches' (the fourth's longer). */
    public static boolean m1Lane(int combo,double forward,double side,double height,double halfWidth){return StarPlatinumRules.lane(combo>=4?4:combo,forward,side,height,halfWidth);}
    /**
     * Until when punch {@code combo} begun at {@code start} and landing {@code now} staggers whom it strikes: until the
     * next could land if it came as soon as it may, and {@code past} ticks more; the fourth, which throws them, {@code last}.
     */
    public static long m1Stagger(int combo,long start,long now,int past,int last){
        return combo>=1&&combo<4?Math.max(now,start+M1_STEP[combo]+M1_CONTACT[combo+1])+past:now+last;
    }
}
