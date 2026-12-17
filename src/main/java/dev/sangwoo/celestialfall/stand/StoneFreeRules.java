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
}
