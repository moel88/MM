package dev.sangwoo.celestialfall.stand;

/**
 * The rules of Stone Free's skills (pure; StoneFreeRulesTest).
 * <p>
 * Its rush, its E (2.199.0, user request: "러쉬부터 만들자", with a recording of its rush's sound, "rush_continuous.ogg").
 * Star Platinum's rush (StarPlatinumRules, StarPlatinumRush, which runs every stand's rush) with its own numbers: E held,
 * the stand comes round to the front of its user and drives its fists into whoever stands there, a blow every 2.5 ticks
 * (Star Platinum's every 2, Crazy Diamond's every 2.1, Gold Experience's every 2.2) from RUSH_FIRST, RUSH_HITS in all,
 * each RUSH_DAMAGE, until E is let go or they have run out. It is as long as the recording's steady part (4.8 seconds:
 * the sound beats ten times a second for that long and then dies away over 0.7 seconds more), the longest of the four
 * rushes and the slowest: a fist is drawn on each of the sound's beats (client StoneRush.HALF, 0.1 seconds), and its
 * blows fall as far apart to its drawn fists as the other stands' do (five fists to four blows). Held to the end it
 * deals 37 to Star Platinum's 40, Crazy Diamond's 38 and Gold Experience's 30, and a second of it 7.7 to their 9.5, 9
 * and 8.6. Its way (StarPlatinumRules.rushLane), its user's slow walk, the guard that takes its blows, the hold on
 * whom it strikes and its cooldown are Star Platinum's rush's.
 * <p>
 * Its strong punch, its R (2.200.0, user request: "이번에는 R스킬 강펀치 얘는 다른 강펀치와 다르게 사거리가 길어 스톤프리가 팔
 * 중간이 실로 변하고 늘려서 주먹이 적을 맞추는거야", with a recording, "ora_strike.ogg"; and, the same day, "그리고 앞으로
 * 만들때는 질문하고 만들어": six things were asked before it was made, and answered "5 수평 6 누르자마자 틀기 나머지는
 * 추천대로"). With the stand out, R makes it wind up and throw one heavy punch the way its user faced as it began; the
 * middle of its arm comes apart into string and runs out, and its fist lands on the first one in its way as far as
 * PUNCH_REACH off (asked and answered: ten blocks; every other strong punch reaches StarPlatinumRules.REACH_BIG, 4.2),
 * PUNCH_CONTACT ticks on. Asked and answered: its damage, what goes through a guard, its cooldown and when it lands are
 * Crazy Diamond's strong punch's (12, 8 through a guard, 20 seconds, 0.6 seconds from the press); whom it strikes flies
 * off along it as the other strong punches throw them (FLING: some eight blocks on flat ground); the string is several
 * strands in the arm's own colours (client StoneFreeRenderer draws them out of the model's own texture: nothing of the
 * model nor its texture is changed); it is aimed level, as the other strong punches are ({@link #punchLane}: the way its
 * user faced, not up nor down); and the recording plays from the press (client StonePunch). A perfect guard takes it
 * all, as every blow a guard takes. Its cooldown runs from its end (2.44.0's rule).
 * <p>
 * Its Y, two skills on one key (2.202.0, user request: "Y스킬부터 만들자 Y스킬은 홀드 Y와 그냥 Y로 2개로 나뉘고 그냥 Y를
 * 누르면 몸이 실로 변해 구멍을 만들어 적의 평타를 통과 할 수 있어 최대 4회 통과 할 수 있고 지속시간은 20초 20초가 지난
 * 시점에서 쿨타임이 돌거나 20초 안에 4회 통과를 하면 쿨타임이 돌게 하게 그리고 Y홀드는 실로 자신의 몸을 꿰매서 30회복
 * 나중에 출혈딜 같은 시스템이 추가되면 출혈도 즉시 멎게 전부 퀄리티를 높게 만들어주고 특히 실 퀄리티를 높게 만들어줘";
 * eight things were asked before it was made, each with what was recommended, and answered "추천대로, 내려받기도 해").
 * With the stand out, Y let go within Y_HOLD ticks is the tap and Y held that long the hold (Gold Experience's Y's
 * split, 0.4 seconds).
 * <p>
 * The tap, the thread body (server StoneFreeBody): its user's body comes undone into thread for BODY_LENGTH ticks, and
 * a basic attack that would land on them opens a hole in it and goes through, BODY_PASSES of them: no harm, no
 * stagger, no throw. Asked and answered: every character's, the bosses' and the training dummy's basic attacks go
 * through, all four of a combo, and skills land as ever; its user walks, attacks and uses skills freely the while; its
 * user's own body is drawn coming loose into thin thread, and a hole opens where a blow comes and winds shut again
 * (client StoneBody); the thread is R's pale blue and white; it rests BODY_COOLDOWN ticks from its end (the user's
 * words: its end is the twenty seconds run out or the fourth gone through); no sound, none having been recorded for
 * it. A basic attack of several blows (a volley of swords, a knife's two cuts) is one basic attack and takes one pass:
 * its other blows go through with its first for BODY_SWING ticks.
 * <p>
 * The hold, the sewing (StoneFreeBody too): its user sews their own body with thread for SEW_LENGTH ticks, walking
 * slowly (SEW_SLOW) and doing nothing else, and is healed SEW_HEAL as the last stitch is drawn tight; a blow that lands
 * on them cuts it short, unhealed. Asked and answered: it starts at 0.4 seconds held, sews a second and heals 30 at its
 * end, and rests SEW_COOLDOWN ticks from its end, apart from the thread body's rest (Gold Experience's Y's own numbers).
 * The user's words kept a place for what was not made then: should a bleed ever be added, the sewing stops it at once
 * (StoneFreeBody.sewn; 2.205.0: there is one now, its T's, and it does).
 * <p>
 * Its T, the severing thread (2.205.0, user request: "이번에 T스킬 실을 날려서 적을 맞추면 묶고 팔이나 다리를 절단후 출혈
 * 데미지 5초 절단당한 상대는 다리가 절단당했으면 이속이 30%느려지고 팔이 절단 당했으면 공격력이 30% 감소해 절단당한 부위는
 * 10초뒤에 돌아와 이것도 고퀄리티로 만들어줘"; six things were asked before it was made, each with what was recommended,
 * and answered "3번은 가드하면 무조거 팔만 짤리게 나머지는 추천대로, 내려받기도 해"). With the stand out, T makes it throw
 * a thread the way its user faced as it began (server StoneFreeSever); the thread reaches SEVER_CONTACT ticks on and
 * catches the first one in its way as far as SEVER_REACH off ({@link #severLane}: level, as R's), winds round them and
 * holds them bound SEVER_BIND ticks, and then cuts an arm or a leg off them: SEVER_DAMAGE at the cut, a bleed of
 * BLEED_DAMAGE every BLEED_EVERY ticks BLEED_TICKS times (the user's five seconds), and for SEVER_LASTS ticks (the
 * user's ten seconds, after which the part "돌아와") one whose arm is off deals SEVER_DEALT of the harm they would (the
 * user's 30% less) and one whose leg is off walks SEVER_SLOW slower (the user's 30%).
 * <p>
 * Asked and answered: T let go within T_HOLD ticks is the tap and cuts an arm, T held that long cuts a leg; it
 * reaches twelve blocks, binds a second, cuts for 8, bleeds 2 a second for five seconds and rests SEVER_COOLDOWN ticks
 * from its end; the part is cut below the elbow or the knee (a mob of the game's own, whole: client StoneSever); its
 * sounds are ones the mod has. The third was answered in the user's own words, not as recommended: a guard does not
 * stop it, and one with their guard up loses an arm whichever was asked for ({@link #severPart}: "가드하면 무조건 팔만").
 * The bleed is the first in the mod, and Y held stops it at once (the Y request's words, above).
 * <p>
 * (2.206.0, user request on seeing it: "적은 왜 실로 돌아오는데 그냥 뿅 하고 다시 생기게 그리고 소리는 너가 새로 만들어 걍
 * 어디서 다운로드 받아서") No thread fetches the part and sews it on any more: at its time it is back with a pop (client
 * StoneSever.pop). And its sounds are no longer ones the mod had: they are its own, cut from recordings that were
 * downloaded (the user opened the site they come from: "그 사이트를 내가 허용해줄게"; tools/stand/make_stone_t_sounds.py,
 * third_party/stone-free-t-sounds/SOURCES.md). Nothing of what the server judges changed.
 * <p>
 * (2.207.0, the user on hearing and seeing that: "이 소리 하나만 써 그리고 팔이 뿅하고 생긴다는게 진짜 뿅하고 생긴다는 뜻이
 * 아니야 그냥 아무 효과도 없이 생기라고 ... 출혈소리나 그런건 넣지마", "이거는 적이 감기는 소리로", "절단 소리는 이걸로",
 * "전부다 싱크 맞춰서 만들어야돼") The pop was a misreading: the part is simply there again, with no effect at all. And
 * the downloaded sounds are gone: T's sounds are the three the user sent as screen recordings, the thread thrown,
 * the thread winding round whom it caught and the limb cut off, each on its moment (tools/stand/cut_stone_t_sounds.py
 * took the place of make_stone_t_sounds.py); the bleeding and the part's return are silent. (The cut's sound is
 * one its site keeps for its paying members; the user, asked about it: "유료 회원이야".) Nothing of what
 * the server judges changed.
 * <p>
 * Its H, the net drawn tight (2.208.0, user request: "스톤프리 H 스킬 추천해줘", four were put to the user and the first
 * was taken: "1번으로 일단은 만들어봐"; then, the user's rule "앞으로 만들때는 질문하고 만들어", four things were asked
 * before it was made, each with what was recommended, and every one was answered as recommended but its sound: "합
 * 30·반경 6·45초", "끌려오되 피해는 막힘", "바닥의 거미줄", "소리 없이 먼저"). With the stand out, H makes it throw its
 * thread out all round its user, and a web of it is laid on the ground at knee height, its user at its middle (server
 * StoneFreeNet). From NET_SPREAD ticks on, for NET_SLOW_TICKS ticks (the user's 1.5 seconds), everyone in it (within
 * NET_RADIUS blocks of its user, {@link #netArea}) walks NET_SLOW slower (40%); then the net is drawn tight: everyone
 * still in it is dragged in to lie before its user (NET_PULL ticks, {@link #netPullAt}; side by side round the
 * bundle's middle, {@link #netSlot}), held bound there NET_BIND ticks (a second), and the net is squeezed on them for
 * NET_DAMAGE (30). One with their guard up as it was drawn tight is dragged in and bound all the same, and their guard
 * takes the squeeze whole (a perfect guard as well, turning no one back). It rests NET_COOLDOWN ticks from its end
 * (45 seconds). It has no sound yet: one will be put in when the user sends a recording of it (Y's way).
 */
public final class StoneFreeRules {
    private StoneFreeRules(){}
    /** The rush's first blow (ticks in: the stand has come round to the front) and how many there are. */
    public static final int RUSH_FIRST=3,RUSH_HITS=37;
    /** Tenths of a tick from one blow to the next: 2.5 ticks, so they fall two and three ticks apart in turn. */
    public static final int RUSH_STEP=25;
    /** Each blow's damage, and all of them. */
    public static final float RUSH_DAMAGE=1,RUSH_TOTAL=RUSH_DAMAGE*RUSH_HITS;
    /** The tick (into the rush) blow {@code k} (from 0) lands on. */
    public static int rushBlowAt(int k){return RUSH_FIRST+(RUSH_STEP*k+5)/10;}
    /** The last blow, and the rush's end if E is held all the way (its fists have gone back by then): 4.8 seconds, as long as the recording's steady part. */
    public static final int RUSH_LAST=rushBlowAt(RUSH_HITS-1),RUSH_LENGTH=RUSH_LAST+3;
    /** Ticks from its end until it is ready again (Star Platinum's rush's, as the other stands'). */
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

    /** The strong punch: the tick its fist lands (0.6 seconds from the press), and its length (the string wound back in, the arm whole again). */
    public static final int PUNCH_CONTACT=12,PUNCH_LENGTH=28;
    /** Its damage, and what of it goes through a guard (Crazy Diamond's strong punch's). */
    public static final float PUNCH_DAMAGE=12,PUNCH_GUARDED=8;
    /** Ticks from its end until it is ready again: 20 seconds. */
    public static final int PUNCH_COOLDOWN=400;
    /** How far off its fist lands (blocks from its user, the way they faced): the string its arm runs out on. */
    public static final double PUNCH_REACH=10;
    /** How whom it strikes flies off: along the punch and up (blocks a tick; some eight blocks on flat ground, as Crazy Diamond's throws them). */
    public static final double FLING=1.5,FLING_UP=.45;
    /**
     * Whether someone stands in the punch's way: {@code forward} and {@code side} blocks from its user along and across
     * the way they faced as it began, {@code height} blocks above their feet, {@code halfWidth} half their own width.
     * The strong punches' way (StarPlatinumRules: as wide, as low and as high, and level), PUNCH_REACH long.
     */
    public static boolean punchLane(double forward,double side,double height,double halfWidth){
        return forward>=StarPlatinumRules.NEAR-halfWidth&&forward<=PUNCH_REACH+halfWidth
            &&Math.abs(side)<=StarPlatinumRules.HALF_WIDTH+halfWidth&&height>=StarPlatinumRules.LOW&&height<=StarPlatinumRules.HIGH;
    }
    /** The tick the punch is ready again after ending at {@code end}. */
    public static long punchReady(long end){return end+PUNCH_COOLDOWN;}

    /** Y held this many ticks is the hold, the sewing; let go sooner, the tap, the thread body (0.4 seconds, as Gold Experience's Y's). */
    public static final int Y_HOLD=8;
    /** The thread body: how long it lasts (20 seconds), how many basic attacks go through it, and the ticks from its end until it is ready again (30 seconds). */
    public static final int BODY_LENGTH=400,BODY_PASSES=4,BODY_COOLDOWN=600;
    /** How long a basic attack's other blows go through with its first (ticks from the first): one basic attack takes one pass, however many blows it is. */
    public static final int BODY_SWING=40;
    /** Whether the thread body is on {@code age} ticks in, {@code used} basic attacks gone through it. */
    public static boolean bodyOn(long age,int used){return age>=0&&age<BODY_LENGTH&&used>=0&&used<BODY_PASSES;}
    /** How many more basic attacks go through it, {@code age} ticks in with {@code used} gone through (0: it is over). */
    public static int bodyLeft(long age,int used){return bodyOn(age,used)?BODY_PASSES-used:0;}
    /** The tick the thread body is ready again after ending at {@code end} (the twenty seconds run out, the fourth gone through, or the stand gone in). */
    public static long bodyReady(long end){return end+BODY_COOLDOWN;}
    /** The sewing: the tick it heals on, its end (1 second). */
    public static final int SEW_LENGTH=20;
    /** What it heals. */
    public static final float SEW_HEAL=30;
    /** Ticks from its end until it is ready again: 45 seconds (apart from the thread body's rest). */
    public static final int SEW_COOLDOWN=900;
    /** How much slower its user walks as they sew (the rushes' slow walk). */
    public static final double SEW_SLOW=StarPlatinumRules.RUSH_SLOW;
    /** The tick the sewing is ready again after ending at {@code end} (healed, or cut short). */
    public static long sewReady(long end){return end+SEW_COOLDOWN;}
    /** T held this many ticks is the hold, a leg; let go sooner, the tap, an arm (Y's split, 0.4 seconds). */
    public static final int T_HOLD=Y_HOLD;
    /** The parts the thread cuts off. */
    public static final int ARM=0,LEG=1;
    /** How far off the thread catches someone (blocks from its user, the way they faced). */
    public static final double SEVER_REACH=12;
    /**
     * The severing thread's clock (ticks from the press): it reaches whom it catches, holds them bound a second, cuts,
     * and is reeled back in ({@link #SEVER_LENGTH}: its end when it cut; {@link #SEVER_MISSED}: when it caught no one).
     */
    public static final int SEVER_CONTACT=8,SEVER_BIND=20,SEVER_CUT=SEVER_CONTACT+SEVER_BIND,SEVER_REEL=10,SEVER_LENGTH=SEVER_CUT+SEVER_REEL,SEVER_MISSED=SEVER_CONTACT+SEVER_REEL;
    /** The cut's harm. */
    public static final float SEVER_DAMAGE=8;
    /** Ticks from its end until it is ready again: 30 seconds. */
    public static final int SEVER_COOLDOWN=600;
    /** How long the part is off (ticks from the cut): 10 seconds, and then it is back. */
    public static final int SEVER_LASTS=200;
    /** What one whose arm is off deals of the harm they would (30% less), and how much slower one whose leg is off walks. */
    public static final float SEVER_DEALT=.7f;
    public static final double SEVER_SLOW=.3;
    /** The bleed: a tick of it every second from the cut, five of them, each this much (10 in all over the five seconds). */
    public static final int BLEED_EVERY=20,BLEED_TICKS=5,BLEED_LENGTH=BLEED_EVERY*BLEED_TICKS;
    public static final float BLEED_DAMAGE=2,BLEED_TOTAL=BLEED_DAMAGE*BLEED_TICKS;
    /** How far the bound one may come to be from the thread's user before it cuts (blocks): further, and the thread snaps. */
    public static final double SEVER_LEASH=16;
    /**
     * Whether someone stands in the thread's way: as {@link #punchLane} (level, as wide, as low and as high),
     * SEVER_REACH long.
     */
    public static boolean severLane(double forward,double side,double height,double halfWidth){
        return forward>=StarPlatinumRules.NEAR-halfWidth&&forward<=SEVER_REACH+halfWidth
            &&Math.abs(side)<=StarPlatinumRules.HALF_WIDTH+halfWidth&&height>=StarPlatinumRules.LOW&&height<=StarPlatinumRules.HIGH;
    }
    /**
     * The part the thread cuts: the leg if T was held, the arm if tapped; and the arm whichever was asked if whom it
     * caught had their guard up (the user's words: "가드하면 무조건 팔만 잘리게").
     */
    public static int severPart(boolean held,boolean guarding){return guarding||!held?ARM:LEG;}
    /** The tick it is ready again after ending at {@code end} (reeled in after the cut, after catching no one, or snapped). */
    public static long severReady(long end){return end+SEVER_COOLDOWN;}
    /** Whether a tick of the bleed falls {@code age} ticks after the cut. */
    public static boolean bleeds(long age){return age>0&&age<=BLEED_LENGTH&&age%BLEED_EVERY==0;}
    /** How many ticks of the bleed are still to come {@code age} ticks after the cut. */
    public static int bleedsLeft(long age){return age<0?BLEED_TICKS:(int)Math.max(0,BLEED_TICKS-age/BLEED_EVERY);}
    /** Whether the part is still off {@code age} ticks after the cut. */
    public static boolean severed(long age){return age>=0&&age<SEVER_LASTS;}
    /** What {@code amount} of harm comes to, dealt by one whose arm is off ({@code armOff}). */
    public static float severedHarm(float amount,boolean armOff){return armOff?amount*SEVER_DEALT:amount;}
    /**
     * A basic attack among its striker's, for the thread body's count: the tick it began and which of the combo it is
     * (a striker's blows that say the same are one basic attack's).
     */
    public static long swing(long start,int combo){return start*64+(combo&63);}

    // ───────────────────────────── H: the net drawn tight (2.208.0) ─────────────────────────────

    /** How far round its user the net is laid (blocks, flat from their feet), and how far under and over their feet one may stand and be in it. */
    public static final double NET_RADIUS=6,NET_LOW=-1.5,NET_HIGH=2.5;
    /**
     * The net's clock (ticks from the press): its thread is thrown out and the web is laid (NET_SPREAD), everyone in it is
     * slowed NET_SLOW_TICKS ticks (the user's 1.5 seconds), the net is drawn tight (NET_TIGHT) and drags them in
     * (NET_PULL), holds them bound a second (NET_BIND, from NET_BOUND), is squeezed on them (NET_SQUEEZE: the harm) and is
     * let go (NET_LOOSE), its end (NET_LENGTH).
     */
    public static final int NET_SPREAD=7,NET_SLOW_TICKS=30,NET_TIGHT=NET_SPREAD+NET_SLOW_TICKS,NET_PULL=8,NET_BOUND=NET_TIGHT+NET_PULL,
        NET_BIND=20,NET_SQUEEZE=NET_BOUND+NET_BIND,NET_LOOSE=12,NET_LENGTH=NET_SQUEEZE+NET_LOOSE;
    /** Its user is held where they stand (the web's middle) from the press until the squeeze (as Crazy Diamond's H holds its own). */
    public static final int NET_HOLD=NET_SQUEEZE;
    /**
     * Holding no one (drawn tight on no one, or the last it held let go of before the squeeze), it is over this many ticks
     * after (its threads hauled home empty, the stand back in its guard), its user let go of at once, its cooldown from
     * then: as its T, that ends early when its thread catches no one.
     */
    public static final int NET_EMPTY=16;
    /** How much slower one in the net walks while it is laid (40%), and how long each tick's slow lasts (ticks: it lapses at once once they are out of it, or it is drawn tight). */
    public static final double NET_SLOW=.4;
    public static final int NET_SLOW_HOLD=3;
    /** The squeeze's harm. */
    public static final float NET_DAMAGE=30;
    /** Ticks from its end until it is ready again: 45 seconds. */
    public static final int NET_COOLDOWN=900;
    /** Where the net drags them: the bundle's middle this far ahead of its user (blocks), the ones dragged in this far apart round it. */
    public static final double NET_FRONT=1.8,NET_GAP=.75;
    /** How high over the straight way in they are lifted at its middle (blocks): the net drags them a little up off the ground. */
    public static final double NET_ARC=.45;
    /**
     * One dragged in or held bound that comes to be this far off where the net has them (blocks: something else moved
     * them) is let go of: a player, whom the server sees late, NET_OFF off the way in or their place; anything dragged
     * by the server, NET_DRIVEN off where it was put the tick before.
     */
    public static final double NET_OFF=2.5,NET_DRIVEN=1;
    /**
     * Whether someone stands in the net: {@code dx}, {@code dz} blocks from its user's feet (flat), {@code dy} above
     * them, {@code halfWidth} half their own width.
     */
    public static boolean netArea(double dx,double dy,double dz,double halfWidth){
        return Math.hypot(dx,dz)<=NET_RADIUS+halfWidth&&dy>=NET_LOW&&dy<=NET_HIGH;
    }
    /** Whether the net slows whoever is in it {@code age} ticks into the cast (laid, not yet drawn tight). */
    public static boolean netSlows(long age){return age>=NET_SPREAD&&age<NET_TIGHT;}
    /**
     * Whether the bind the net put on one it drew tight {@code into} ticks ago is still due (dragged and bound, until the
     * squeeze): a player no longer bound before then got out by their evasive. At the squeeze it has just run its
     * length, which is no evasive (2.208.0: the multiplayer check saw the watcher let go of unharmed just then; as its T
     * cuts before it asks).
     */
    public static boolean netBound(long into){return into>=0&&into<NET_PULL+NET_BIND;}
    /** How far of the way in one dragged by the net is {@code u} of the way through the drag (0 to 1): faster and faster, as a net hauled in. */
    public static double netPulled(double u){u=Math.max(0,Math.min(1,u));return Math.pow(u,1.8);}
    /** How far above the straight way in they are lifted {@code u} of the way through it (blocks). */
    public static double netLifted(double u){u=Math.max(0,Math.min(1,u));return 4*u*(1-u)*NET_ARC;}
    /** Where one dragged from ({@code fx}, {@code fy}, {@code fz}) to ({@code hx}, {@code hy}, {@code hz}) is {@code u} of the way through the drag. */
    public static double[] netPullAt(double fx,double fy,double fz,double hx,double hy,double hz,double u){
        double k=netPulled(u);
        return new double[]{fx+(hx-fx)*k,fy+(hy-fy)*k+netLifted(u),fz+(hz-fz)*k};
    }
    /** How many places there are before its user for the ones dragged in (more are laid on the last). */
    public static final int NET_SLOTS=96;
    private static final double[][] SLOTS=slots();
    /**
     * The places before its user, nearest the bundle's middle first: a close-packed lattice NET_GAP apart round the middle
     * (NET_FRONT ahead), none of it nearer its user than one row short of the middle, so that a crowd is laid out ahead
     * of them, never on or behind them.
     */
    private static double[][] slots(){
        var all=new java.util.ArrayList<double[]>();double row=NET_GAP*Math.sqrt(3)/2;
        for(int j=-1;j<=12;j++)for(int i=-14;i<=14;i++)all.add(new double[]{NET_GAP*(i+.5*(j&1)),NET_FRONT+row*j});
        // the nearest the middle first; of two as near, the one in the middle's own row (so that up to three stand side by
        // side in a line before its user), then the one farther ahead (the row nearer its user stays clear the longest),
        // then the right
        all.sort((a,b)->{
            double da=Math.hypot(a[0],a[1]-NET_FRONT),db=Math.hypot(b[0],b[1]-NET_FRONT);
            if(Math.abs(da-db)>1e-6)return Double.compare(da,db);
            double ra=Math.abs(a[1]-NET_FRONT),rb=Math.abs(b[1]-NET_FRONT);
            if(Math.abs(ra-rb)>1e-6)return Double.compare(ra,rb);
            if(Math.abs(a[1]-b[1])>1e-6)return Double.compare(b[1],a[1]);
            return Double.compare(b[0],a[0]);
        });
        return all.subList(0,NET_SLOTS).toArray(new double[0][]);
    }
    /**
     * Where the {@code k}th one dragged in lies (from 0): {blocks to its user's right, blocks ahead of them}. The first at
     * the bundle's middle, NET_FRONT ahead, the rest round it nearest first, no two closer than NET_GAP.
     */
    public static double[] netSlot(int k){var s=SLOTS[Math.max(0,Math.min(NET_SLOTS-1,k))];return new double[]{s[0],s[1]};}
    /** The tick it is ready again after ending at {@code end} (let go after the squeeze, or stopped short). */
    public static long netReady(long end){return end+NET_COOLDOWN;}
}
