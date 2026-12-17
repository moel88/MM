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
}
