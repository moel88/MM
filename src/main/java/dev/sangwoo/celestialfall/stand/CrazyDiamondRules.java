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
}
