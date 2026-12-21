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
 * Its H, the lasso (2.209.0). It was first a net drawn tight (2.208.0: "스톤프리 H 스킬 추천해줘", the first of four taken,
 * "1번으로 일단은 만들어봐"); seeing it, the user had it taken away whole for one of their own ("너무 별로다 다 갈아엎고
 * 새로운 아이디어를 줄게 H를 꾹 누르면 실을 카우보이처럼 공중에 돌리다가 앞에 적이 있을때 놓으면 적이 묶이고 묶인 적을
 * 크게 원을 그리며 2바퀴 정도 돌리고 광역으로 내려찍게"), and while it was being made, "그냥 H 톡 누르면 바로 실이 나가게":
 * no holding it, a tap throws it at once. Four things were asked before it was made and answered: "10칸·30·주변 15·45초
 * (추천)", "머리 위 수평 원 (추천)", "닿으면 맞고 밀려남" (whom the swung body touches are struck and thrown aside), "가드하면
 * 안 묶임" (a guard up bounces it off). With the stand out, H throws its loop ahead of its user at once (server
 * StoneFreeLasso). LASSO_CONTACT ticks on it catches the first one in its way as far as LASSO_REACH ({@link #lassoLane},
 * as T's thread); one with their guard up bounces it off. Whom it catches it binds, yanks into a level swing round its
 * user ({@link #lassoAt}: LASSO_RADIUS round a middle at their right, their chest high over the ground), swings round
 * LASSO_LAPS times, faster and faster, and over its middle down onto the ground before its user: LASSO_DAMAGE to them,
 * LASSO_AREA_DAMAGE to everyone else within LASSO_AREA of where they land. Whoever the swung body touches on its way is
 * struck LASSO_SWEEP_DAMAGE and thrown aside, once a lap. Its user is held where they stand from the press until the slam
 * (until it gets there, if it catches no one). It rested 45 seconds from its end (10 having caught no one). It has no
 * sound yet: one will be put in when the user sends a recording of it.
 * <p>
 * (2.210.0) H is the Möbius strip ("그냥 H를 원작 뫼비우스의 띠로 바꾸자 저 스킬은 명령어로만 남겨놓고"; four things asked
 * and answered with what was recommended: "받아내고 되돌림", "3초·쿨타임 40초", "/botand lasso, OP만", "가슴의 실 띠
 * (원작)"). A tap of H unravels its user's chest into a strip of thread twisted once (server StoneFreeMobius). The lasso
 * is thrown by the OP command "/botand lasso" only, and has no rest.
 * <p>
 * (2.211.0, the user: "뫼비우스의 띠를 바꾸자 쿨타임은 1분 30초로 늘리고 지속시간을 10초 늘려 10초동안은 데미지 1.5배 상승 초당
 * 피 회복 2 이렇게 바꾸자 그리고 한 번이라도 맞는 순간 뫼비우스의 띠가 방출되서 상대가 데미지를 입게 그렇게 되면 뫼비우스의 띠가 즉시
 * 끝나고 쿨타임이 흐르게"; asked and answered: "10초, 띠 있는 동안만", "둘레 4칸 안의 모두", "피해 30 + 맞은 데미지", "바로
 * 방출, 터지는 곳부터") It holds MOBIUS_LENGTH ticks, its user dealing MOBIUS_DEALT of all they deal and healed
 * MOBIUS_REGEN a second the while. The first blow of another's to come slides along it (no harm, stagger,
 * incapacitation, hold or throw) and it is let go at once: MOBIUS_BLAST and that blow's harm to everyone within
 * MOBIUS_REACH, and it is over. It rests MOBIUS_COOLDOWN ticks from its end.
 * <p>
 * Its basic attack (2.222.0, user request: "평타 만들자 이제"; four things asked and answered: "실 없이 주먹만", "날려 보냄
 * (추천)", "크레이지 다이아몬드와 같게 (추천)", "주먹 소리만 (추천)"). Until then the attack key was its user's bare-handed
 * punch, stand out or not. With the stand out it now throws the four punches every stand throws (server StoneFreeAttack):
 * a left jab, a right straight, a left hook and a finisher that throws whom it strikes some nine blocks, through any
 * guard; no thread in them. Its numbers are Crazy Diamond's (M1_CONTACT and those after it), and its sound is its fists'
 * alone, the swing and the blow, no shout.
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

    // ───────────────────────────── H: the lasso (2.209.0) ─────────────────────────────

    /** How far ahead the lasso catches (blocks): the first one in its way as far as this ({@link #lassoLane}). */
    public static final double LASSO_REACH=10;
    /**
     * The lasso's clock (ticks): its loop leaves the stand's hand at the press and comes to where it catches
     * LASSO_CONTACT ticks after it. Whom it catches is swung LASSO_SWING ticks from then: yanked into the swing over the
     * first LASSO_YANK, swung round LASSO_LAPS times and slammed down before its user, the impact at the end of it
     * (LASSO_IMPACT from the press); the loop springs off and comes home LASSO_LOOSE ticks after. Catching no one, or
     * bounced off a guard, it comes home LASSO_MISSED ticks after it got there.
     */
    public static final int LASSO_CONTACT=8,LASSO_YANK=6,LASSO_SWING=36,LASSO_IMPACT=LASSO_CONTACT+LASSO_SWING,LASSO_LOOSE=10,
        LASSO_LENGTH=LASSO_IMPACT+LASSO_LOOSE,LASSO_MISSED=12;
    /** Whom it slammed lie bound this long after the impact (ticks): bound from the catch for LASSO_SWING+LASSO_DOWN. */
    public static final int LASSO_DOWN=12;
    /**
     * The swing (blocks): round a middle LASSO_HUB to its user's right (as they faced at the press: the stand stands
     * there), LASSO_RADIUS round it, whom it swings with their feet LASSO_HEIGHT over its user's feet (a standing body's
     * chest high: they strike whoever stands in its way), LASSO_LAPS times round.
     */
    public static final double LASSO_HUB=.9,LASSO_RADIUS=4,LASSO_HEIGHT=1,LASSO_LAPS=2;
    /** How the swing speeds up: its angle goes as the swing's share of its time to this power (fastest at the slam). */
    public static final double LASSO_SPEEDUP=1.5;
    /** How far round either side of the back of its last lap the swing's plane tips up to come over its middle (radians). */
    public static final double LASSO_TIP=.9;
    /** The harms: whom it swings, slammed down; everyone else round where they are slammed; everyone the swung body touches on its way, once a lap. */
    public static final float LASSO_DAMAGE=30,LASSO_AREA_DAMAGE=15,LASSO_SWEEP_DAMAGE=5;
    /** How far round where they are slammed the slam strikes (blocks flat), and how far under and over the ground there. */
    public static final double LASSO_AREA=4,LASSO_AREA_LOW=-1.5,LASSO_AREA_HIGH=2.5;
    /** How near the swung body one must come to be touched (blocks past their two half widths). */
    public static final double LASSO_TOUCH=.25;
    /**
     * How hard whom the swung body touches are thrown out of its way (some 3 blocks: clear of its next lap), and everyone
     * round the slam out from it (some 4) (blocks a tick, out; up).
     */
    public static final double LASSO_PUSH=.6,LASSO_PUSH_UP=.3,LASSO_KNOCK=.8,LASSO_KNOCK_UP=.3;
    /**
     * One it swings is let go of: a player (their own client swings them) more than LASSO_OFF off where the swing has them
     * anywhere from LASSO_LAG ticks back (the server sees them late) to LASSO_AHEAD ticks on ({@link #lassoKept}); anything
     * the server swings, LASSO_BLOCKED short of where it was to be (a wall) or moved off where it was put.
     */
    public static final double LASSO_OFF=2.5,LASSO_BLOCKED=1;
    /**
     * (2.209.0's own check with two clients) A slow client runs the ticks it is behind on in a burst, and its moves reach the
     * server together: one swung from six blocks off was three ticks ahead of the server's swing, yanked a block a tick, and
     * was let go of as moved off it. Ahead is never a way out, so the server looks as far on as a client can catch up at once.
     */
    public static final int LASSO_LAG=20,LASSO_AHEAD=10;

    /** Whether one stands in the lasso's way: as T's thread's ({@link #severLane}), LASSO_REACH long. */
    public static boolean lassoLane(double forward,double side,double height,double halfWidth){
        return forward>=StarPlatinumRules.NEAR-halfWidth&&forward<=LASSO_REACH+halfWidth
            &&Math.abs(side)<=StarPlatinumRules.HALF_WIDTH+halfWidth&&height>=StarPlatinumRules.LOW&&height<=StarPlatinumRules.HIGH;
    }
    /** Whether one ({@code dx, dy, dz} from where whom it swung are slammed) is in the slam's reach. */
    public static boolean lassoArea(double dx,double dy,double dz,double halfWidth){
        return Math.hypot(dx,dz)<=LASSO_AREA+halfWidth&&dy>=LASSO_AREA_LOW&&dy<=LASSO_AREA_HIGH;
    }
    /** How far round past the front the slam ends, on the ground (radians). */
    public static final double LASSO_DROP=Math.asin(LASSO_HEIGHT/LASSO_RADIUS);
    /** The swing's last angle (radians round from the way its user faced, toward their right): LASSO_LAPS round and down to the ground before them. */
    public static final double LASSO_LAST=2*Math.PI*LASSO_LAPS+LASSO_DROP;
    /** The swing's angle {@code u} ticks after the catch, from {@code first} (where whom it caught stood): faster and faster. */
    public static double lassoAngle(double first,double u){
        double x=Math.max(0,Math.min(1,u/LASSO_SWING));
        return first+(LASSO_LAST-first)*Math.pow(x,LASSO_SPEEDUP);
    }
    /** How far the swing's plane has tipped up at angle {@code a} (0 level; 1 upright, over its middle and down before it): round the back of its last lap. */
    public static double lassoTip(double a){
        double back=2*Math.PI*LASSO_LAPS-Math.PI,k=(a-(back-LASSO_TIP))/(2*LASSO_TIP);
        k=Math.max(0,Math.min(1,k));return k*k*(3-2*k);
    }
    /** Which lap of the swing it is {@code u} ticks after the catch (0 the first). */
    public static int lassoLap(double first,double u){return (int)Math.floor((lassoAngle(first,u)-first)/(2*Math.PI));}
    /** Where one standing at ({@code forward}, {@code right}) of its user (as they faced) is round the swing's middle (radians from the way its user faced, toward their right). */
    public static double lassoFirst(double forward,double right){
        double r=right-LASSO_HUB;
        return forward*forward+r*r<1e-8?0:Math.atan2(r,forward);
    }
    /** Where the swing has them at angle {@code a}, as {forward, right, up} of its user's feet (as they faced at the press). */
    public static double[] lassoRound(double a){
        double tip=lassoTip(a)*Math.PI/2,c=Math.cos(a),s=Math.sin(a);
        return new double[]{LASSO_RADIUS*c,LASSO_HUB+LASSO_RADIUS*s*Math.cos(tip),LASSO_HEIGHT-LASSO_RADIUS*s*Math.sin(tip)};
    }
    /**
     * Where whom it caught are {@code u} ticks after the catch (their feet), as {forward, right, up} of its user's feet
     * (as they faced at the press), from where they stood ({@code f, r, h}, the same way): yanked from there into the swing
     * over LASSO_YANK ticks (eased in and out of it, already going round), swung round, the last of it over its middle
     * and down to the ground before its user; there from LASSO_SWING on.
     */
    public static double[] lassoLocal(double f,double r,double h,double u){
        if(u<=0)return new double[]{f,r,h};
        double first=lassoFirst(f,r);
        double[] at=lassoRound(lassoAngle(first,u));
        if(u>=LASSO_YANK)return at;
        double k=u/LASSO_YANK;k=k*k*(3-2*k);
        return new double[]{f+(at[0]-f)*k,r+(at[1]-r)*k,h+(at[2]-h)*k};
    }
    /** As {@link #lassoLocal}, in the world: its user's feet at ({@code cx, cy, cz}) facing {@code yaw} as it was thrown, whom it caught at ({@code x, y, z}). */
    public static double[] lassoAt(double cx,double cy,double cz,float yaw,double x,double y,double z,double u){
        double a=Math.toRadians(yaw),fx=-Math.sin(a),fz=Math.cos(a),rx=-fz,rz=fx;
        double dx=x-cx,dz=z-cz;
        double[] l=lassoLocal(dx*fx+dz*fz,dx*rx+dz*rz,y-cy,u);
        return new double[]{cx+fx*l[0]+rx*l[1],cy+l[2],cz+fz*l[0]+rz*l[1]};
    }
    /**
     * Whether the swung body (feet going from {@code a} to {@code b} over a tick, {@code width} wide and {@code height}
     * high) touches one standing at {@code at} ({@code w} wide, {@code h} high): within LASSO_TOUCH of them anywhere along
     * its way (flat), and the two overlapping up and down.
     */
    public static boolean lassoTouches(double ax,double ay,double az,double bx,double by,double bz,double width,double height,double x,double y,double z,double w,double h){
        double reach=(width+w)*.5+LASSO_TOUCH;
        for(int i=0;i<=4;i++){
            double k=i/4.0,px=ax+(bx-ax)*k,py=ay+(by-ay)*k,pz=az+(bz-az)*k;
            if(Math.hypot(x-px,z-pz)<=reach&&py<y+h&&py+height>y)return true;
        }
        return false;
    }
    /**
     * Whether a player it swings (their own client swings them) is still on its way {@code u} ticks after the catch, their
     * feet at ({@code x, y, z}): within LASSO_OFF of where the swing has them ({@link #lassoAt}: its user's feet at
     * ({@code cx, cy, cz}) facing {@code yaw}, caught at ({@code fx, fy, fz})) at any tick from LASSO_LAG back to LASSO_AHEAD on.
     */
    public static boolean lassoKept(double cx,double cy,double cz,float yaw,double fx,double fy,double fz,long u,double x,double y,double z){
        for(long k=Math.max(0,u-LASSO_LAG),last=Math.min(LASSO_SWING,u+LASSO_AHEAD);k<=last;k++){
            double[] a=lassoAt(cx,cy,cz,yaw,fx,fy,fz,k);
            double dx=x-a[0],dy=y-a[1],dz=z-a[2];
            if(dx*dx+dy*dy+dz*dz<=LASSO_OFF*LASSO_OFF)return true;
        }
        return false;
    }

    // ───────────────────────────── H: the Möbius strip (2.210.0; 2.211.0's rules) ─────────────────────────────

    /** How long the strip holds (ticks): 10 seconds (2.211.0, "10초, 띠 있는 동안만"; it was 3 seconds). */
    public static final int MOBIUS_LENGTH=200;
    /** Its rest from its end (90 seconds: "쿨타임은 1분 30초로"; it was 40). */
    public static final int MOBIUS_COOLDOWN=1800;
    /** What its user deals while it holds, of what they would ("데미지 1.5배 상승"). */
    public static final float MOBIUS_DEALT=1.5f;
    /** How much its user is healed a second while it holds ("초당 피 회복 2"; a twentieth of it each tick). */
    public static final float MOBIUS_REGEN=2;
    /** What it gives back when a blow lets it go, besides that blow's harm ("피해 30 + 맞은 데미지"). */
    public static final float MOBIUS_BLAST=30;
    /** How far round its user it gives it back (blocks flat from their feet, past the half width of whom it strikes; "4칸"), and how far under and over their feet. */
    public static final double MOBIUS_REACH=4,MOBIUS_LOW=-1.5,MOBIUS_HIGH=2.5;
    /** How hard whom it gives it back to are thrown out from its user (blocks a tick, out and up). */
    public static final double MOBIUS_KNOCK=.85,MOBIUS_KNOCK_UP=.32;
    /** Whether the strip holds {@code age} ticks in. */
    public static boolean mobiusOn(long age){return age>=0&&age<MOBIUS_LENGTH;}
    /** What it gives back as a blow of {@code taken} harm lets it go: MOBIUS_BLAST and that harm (all of it: no most). */
    public static float mobiusBack(float taken){return MOBIUS_BLAST+(Float.isFinite(taken)?Math.max(0,taken):0);}
    /** What {@code amount} dealt by its user comes to while it holds. */
    public static float mobiusDealt(float amount){return amount*MOBIUS_DEALT;}
    /** What it heals its user for {@code ticks} ticks of it (MOBIUS_REGEN a second: a twentieth of it a tick). */
    public static float mobiusHeal(int ticks){return Math.max(0,ticks)*MOBIUS_REGEN/20f;}
    /** Whether one ({@code dx, dy, dz} from its user's feet) is in its giving back's reach. */
    public static boolean mobiusReach(double dx,double dy,double dz,double halfWidth){
        return Math.hypot(dx,dz)<=MOBIUS_REACH+halfWidth&&dy>=MOBIUS_LOW&&dy<=MOBIUS_HIGH;
    }
    /** The tick it is ready again after ending at {@code end}. */
    public static long mobiusReady(long end){return end+MOBIUS_COOLDOWN;}

    // ───────────────────────────── G: the beatdown (2.212.0) ─────────────────────────────
    // (user request: "이제 G스킬 비트다운을 만들자 내가 아이디어가 생각이 안 나서 그러는데 이 영상을 참고해서 너가 창작해서
    // 비트다운을 만들어줘", with the anime's scene of Stone Free's naming; asked and answered: its flow as drawn ("이대로"),
    // its end "꿰매 붙이기만, 바로 풀림", its numbers "크레이지 다이아몬드와 같게", its sound "영상 소리를 쓰는데 자연스럽게".)
    // G with the stand out: its user glows (CutsceneGlow) and, as the glow ends, the stand throws its opening punch, its
    // forearm run out on thread as R's is, landing BEAT_CUT ticks on on the first one in its way as far as
    // StarPlatinumRules.REACH_BIG (Crazy Diamond's opening punch's reach and lane, {@link #beatLane}); a guard up breaks and
    // nothing more comes of it; no one there, nothing. Landing on one with no guard up, the cutscene: knocked back (as far as
    // Crazy Diamond's: BEAT_BACK, between BEAT_HOLD_MIN and BEAT_HOLD_MAX ahead of its user), the OST the user sent under
    // it all from that moment (BEAT_MUSIC: (2.221.0, the user: "처음부터 노래가 나오고 목소리만 추출하지말고 타격음도 같이
    // 추출했야함", asked when it begins: "여는 주먹이 맞을 때부터"; in 2.220.0 from the cut to ③), its user says
    // "やれやれだわ" after the clip's boom (BEAT_SOUND: the clip's voices and blows, its music taken out; (2.220.0, the user:
    // "처음에 스톤프리라고 말하지 말고 그냥 야레야레다와 라고 말하게", "노래를 없애고 목소리만 추출해 그리고 이 노래를 덮어써서
    // 노래가 안 끊기게"; before, they named it on the clip's boom, its "스톤 프리")), the rush pounds them through the clip's
    // "오라오라…" and its fists (a blow every
    // BEAT_RUSH_EVERY ticks from BEAT_RUSH_FIRST), the last blow (BEAT_FINAL) throws them up and back, threads wind round them
    // in the air and sew them to the wall behind them (or to the ground, none there) on the clip's slam (BEAT_SEWN), and at
    // its end (BEAT_END: (2.219.0, the user: "마지막에 대사치는 장면은 없애자") a second after it, where the clip cuts to the
    // two faces; before, from 2.214.0, once its user had said the clip's line to them sewn there) they are let go there at
    // once. Its damage and cooldown are Crazy Diamond's beatdown's.
    /** The opening punch lands BEAT_CUT ticks in (every beatdown's), and is over BEAT_OPENER_LENGTH in. */
    public static final int BEAT_CUT=16,BEAT_OPENER_LENGTH=30;
    /**
     * The opening punch's shout begins this many ticks in: (2.224.0) the user's "오라" (stone_free_beatdown_ora, loud from
     * its 0.03 s), so it comes on the blow; until then R's recording (stone_free_punch: its blow a tenth of a second in).
     */
    public static final int BEAT_OPENER_SOUND=BEAT_CUT-2;
    /**
     * (2.221.0) Its music (stone_free_beatdown_music, tools/stand/cut_stone_beatdown.py: the OST the user sent, one stretch
     * of it to the cutscene's end) begins this many ticks in, as the opening punch lands and the cutscene begins.
     */
    public static final int BEAT_MUSIC=BEAT_CUT;
    /** Its sound (stone_free_beatdown, tools/stand/cut_stone_beatdown.py: (2.221.0) the clip's voices and blows, its music taken out; (2.220.0) its voices alone) begins this many ticks in, at the cut to ③. */
    public static final int BEAT_SOUND=26;
    /**
     * The rush's blows: one every BEAT_RUSH_EVERY ticks from BEAT_RUSH_FIRST (3.55 s: the clip's rush begins, its 22.47 s,
     * at 3.53 s), BEAT_RUSH_HITS in all (to 6.05 s: it draws back for its last blow from 6.12 s, the clip's).
     */
    public static final int BEAT_RUSH_FIRST=71,BEAT_RUSH_EVERY=2,BEAT_RUSH_HITS=26,BEAT_RUSH_LAST=BEAT_RUSH_FIRST+BEAT_RUSH_EVERY*(BEAT_RUSH_HITS-1);
    /** The last blow lands (6.55 s: the clip's last fist, its 26.56 s, at 6.53 s) and throws them. */
    public static final int BEAT_FINAL=131;
    /**
     * They are slammed into the wall (or the ground) and sewn to it (8.95 s: the clip's slam, its 28.95 s, at 8.92 s); it is
     * over at BEAT_END (9.85 s: (2.219.0) where the clip cuts from them sewn to the two faces, its 29.88 s, the sound faded
     * out on the slam's ring by then; from 2.214.0 it was 14.6 s, after its user's line to them, and before that 10.75 s).
     */
    public static final int BEAT_SEWN=179,BEAT_END=197;
    /** Its damage at full health, more the lower it is (beatdownDamage: Crazy Diamond's). */
    public static final float BEAT_DAMAGE=55;
    /** Of it, the rush's blows deal BEAT_RUSH_SHARE between them, the last blow BEAT_FINAL_SHARE, the slam the rest. */
    public static final float BEAT_RUSH_SHARE=.5f,BEAT_FINAL_SHARE=.3f;
    /** Its cooldown (from its end: 2 min 30 s, Crazy Diamond's). */
    public static final int BEAT_COOLDOWN=3000;
    /** Where the one struck is knocked to: BEAT_BACK past where they stood, BEAT_HOLD_MIN to BEAT_HOLD_MAX ahead of its user (Crazy Diamond's). */
    public static final double BEAT_BACK=.4,BEAT_HOLD_MIN=2.8,BEAT_HOLD_MAX=4.4;
    /**
     * Where the last blow throws them: to the first wall behind them along it within BEAT_FLY_WALL blocks (looked for at
     * BEAT_FLY_HEIGHT over where they were held, their back against it, BEAT_FLY_GAP off its face); none there, onto the
     * ground BEAT_FLY_GROUND on (as far as there is room for them).
     */
    public static final double BEAT_FLY_WALL=8,BEAT_FLY_HEIGHT=1,BEAT_FLY_GAP=.06,BEAT_FLY_GROUND=5.5;
    /** Whether a body {@code forward} ahead of the user's feet, {@code side} to their side and {@code height} up, half as wide as {@code halfWidth}, is in the opening punch's way (Crazy Diamond's). */
    public static boolean beatLane(double forward,double side,double height,double halfWidth){
        return forward>=StarPlatinumRules.NEAR-halfWidth&&forward<=StarPlatinumRules.REACH_BIG+halfWidth&&Math.abs(side)<=StarPlatinumRules.HALF_WIDTH+halfWidth
            &&height>=StarPlatinumRules.LOW&&height<=StarPlatinumRules.HIGH;
    }
    /** Its damage on one at {@code health} of {@code max}: BEAT_DAMAGE, more the more they have lost (to twice it), Crazy Diamond's. */
    public static float beatdownDamage(float health,float max){
        float lost=max<=0?0:Math.max(0,Math.min(1,1-health/max));
        return BEAT_DAMAGE*(1+lost);
    }
    /** The share of its damage the blow {@code age} ticks in deals (the slam's, the rest, is not a share). */
    public static float beatShare(long age){
        if(age>=BEAT_RUSH_FIRST&&age<=BEAT_RUSH_LAST&&(age-BEAT_RUSH_FIRST)%BEAT_RUSH_EVERY==0)return BEAT_RUSH_SHARE/BEAT_RUSH_HITS;
        return age==BEAT_FINAL?BEAT_FINAL_SHARE:0;
    }
    /** Where they are held, how far ahead of its user (blocks), they standing {@code ahead}. */
    public static double beatHold(double ahead){return Math.max(BEAT_HOLD_MIN,Math.min(BEAT_HOLD_MAX,ahead+BEAT_BACK));}
    /** The tick it is ready again after ending at {@code end}. */
    public static long beatReady(long end){return end+BEAT_COOLDOWN;}

    // ───────────────────────────── M1: the basic attack (2.222.0) ─────────────────────────────
    // (user request: "평타 만들자 이제"; four things asked and answered: where its thread comes in, "실 없이 주먹만"; its
    // fourth, "날려 보냄 (추천)"; its numbers, "크레이지 다이아몬드와 같게 (추천)"; its sound, "주먹 소리만 (추천)".) With the
    // stand out, the attack key makes it throw the four punches every stand throws (server StoneFreeAttack; Star Platinum's
    // StarPlatinumAttack, Crazy Diamond's CrazyDiamondAttack): a left jab, a right straight, a left hook and a finisher, no
    // thread in them. The punch lands M1_CONTACT ticks in on everyone in its way (Star Platinum's punches' way,
    // StarPlatinumRules.lane, the fourth's 4.2 blocks). The first three a guard takes, and they stagger whom they strike; the
    // fourth no guard takes and it throws them along it (Star Platinum's finisher's throw, some nine blocks). The next may
    // start M1_STEP ticks after one began (a press up to M1_BUFFER ticks before is kept); begun later than M1_GRACE after
    // that, the combo is broken and rests M1_REST ticks; after the fourth it rests that long once it is over. Every number
    // is Crazy Diamond's (the user's answer), written out here so that a change to one stand's does not change the other's.

    /** Ticks into each punch (1 to 4) its blow lands (Crazy Diamond's). */
    public static final int[] M1_CONTACT={0,4,4,10,10};
    /** Ticks from a punch's start until the next may start (none after the fourth: the rest). */
    public static final int[] M1_STEP={0,7,7,13,0};
    /** How long each punch is (ticks): its stand back in its guard. */
    public static final int[] M1_LENGTH={0,10,10,18,24};
    /** Each punch's damage (23.5 in all, Crazy Diamond's; Star Platinum's 26, Gold Experience's 21). */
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
