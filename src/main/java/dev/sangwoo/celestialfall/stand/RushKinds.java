package dev.sangwoo.celestialfall.stand;

/**
 * The stands whose rush the server's one rush runs (StarPlatinumRush; 2.170.0: Star Platinum's, Gold Experience's and
 * Crazy Diamond's; 2.199.0: Stone Free's), and each one's numbers: when its blows land, how long it lasts held to its end, what each blow and
 * all of them deal, how long a blow holds whom it strikes, when it is ready again and whose stand it is. Pure (no game):
 * the server, the client and the tests read it.
 */
public final class RushKinds {
    public static final int STAR=0,GOLD=1,DIAMOND=2,STONE=3;
    private RushKinds(){}
    /** Whether this kind of rush lands a blow {@code age} ticks in. */
    public static boolean blowAt(int kind,long age){return kind==GOLD?GoldExperienceRules.rushBlow(age):kind==DIAMOND?CrazyDiamondRules.rushBlow(age):kind==STONE?StoneFreeRules.rushBlow(age):StarPlatinumRules.rushBlow(age);}
    /** How long this kind of rush lasts held to its end (ticks), and what it deals in all (for a boss reading it). */
    public static int length(int kind){return kind==GOLD?GoldExperienceRules.RUSH_LENGTH:kind==DIAMOND?CrazyDiamondRules.RUSH_LENGTH:kind==STONE?StoneFreeRules.RUSH_LENGTH:StarPlatinumRules.RUSH_LENGTH;}
    public static float total(int kind){return kind==GOLD?GoldExperienceRules.RUSH_TOTAL:kind==DIAMOND?CrazyDiamondRules.RUSH_TOTAL:kind==STONE?StoneFreeRules.RUSH_TOTAL:StarPlatinumRules.RUSH_TOTAL;}
    /** Each blow's damage and how long it holds whom it strikes (ticks), for this kind of rush. */
    public static float damage(int kind){return kind==GOLD?GoldExperienceRules.RUSH_DAMAGE:kind==DIAMOND?CrazyDiamondRules.RUSH_DAMAGE:kind==STONE?StoneFreeRules.RUSH_DAMAGE:StarPlatinumRules.RUSH_DAMAGE;}
    public static int hold(int kind){return kind==GOLD?GoldExperienceRules.RUSH_HOLD:kind==DIAMOND?CrazyDiamondRules.RUSH_HOLD:kind==STONE?StoneFreeRules.RUSH_HOLD:StarPlatinumRules.RUSH_HOLD;}
    /** The tick this kind of rush is ready again after ending at {@code end}. */
    public static long readyAfter(int kind,long end){return kind==GOLD?GoldExperienceRules.rushReady(end):kind==DIAMOND?CrazyDiamondRules.rushReady(end):kind==STONE?StoneFreeRules.rushReady(end):StarPlatinumRules.rushReady(end);}
    /** The stand whose rush this kind is (its id). */
    public static String stand(int kind){return kind==GOLD?"gold_experience":kind==DIAMOND?"crazy_diamond":kind==STONE?"stone_free":"star_platinum";}
}
