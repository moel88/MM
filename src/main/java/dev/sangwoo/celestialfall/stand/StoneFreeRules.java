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
 * The user's words keep a place for what is not made yet: should a bleed ever be added, the sewing stops it at once
 * (StoneFreeBody.sewn is where).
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
    /**
     * A basic attack among its striker's, for the thread body's count: the tick it began and which of the combo it is
     * (a striker's blows that say the same are one basic attack's).
     */
    public static long swing(long start,int combo){return start*64+(combo&63);}
}
