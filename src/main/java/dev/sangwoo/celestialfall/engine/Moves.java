package dev.sangwoo.celestialfall.engine;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Every move the combat engine runs, by name and by number (2.157.0). The numbers go over the network (EngineNet) and
 * into the debug view; a move's place in this list is its number, so a new one is added at the end.
 * <p>
 * Bare hands' four strikes are the first chain the engine runs ({@link #BARE}): the same numbers as before it
 * (2.141.0's: startups 3·4·5·6, lengths 10·11·13·19, harm 3·3·4·6, a ray of 3.15 blocks from the eye meeting boxes
 * grown by 0.14, the fourth throwing as Minecraft's knockback of 0.95). The characters' moves come in as they are moved
 * onto the engine.
 */
public final class Moves {
    private Moves(){}
    /** Bare hands' reach: a ray this long from the eye, meeting boxes grown by this much. */
    public static final Hitbox.Ray BARE_RAY=new Hitbox.Ray(3.15,.14);
    /** Bare hands' four strikes: a press within the last 6 ticks of one is kept, the combo resets 14 ticks after one ends, presses at most every 3 ticks. */
    public static final Chain BARE=new Chain("bare",new Move[]{
        Move.of("bare.jab").length(10).hit(3,BARE_RAY,3,Move.Guard.BLOCKABLE).build(),
        Move.of("bare.cross").length(11).hit(4,BARE_RAY,3,Move.Guard.BLOCKABLE).build(),
        Move.of("bare.hook").length(13).hit(5,BARE_RAY,4,Move.Guard.BLOCKABLE).build(),
        Move.of("bare.finisher").length(19).hit(6,BARE_RAY,6,Move.Guard.BLOCKABLE,.95).build(),
    },6,14,3);

    /**
     * (2.158.0) A character's basic attack's four as data: each swing's length and its blow at its contact, in a lane
     * ahead of its user's feet (engine.Swings: the character's combo machine runs them, its own numbers kept). The
     * fourth takes no guard. Each swing's lane, harm and timing are the character's (its rules); they are here for the
     * debug view's frame data and for whoever reads a move's shape.
     */
    private static Chain lanes(String id,String[] names,int[] contact,int[] length,float[] damage,Hitbox.Lane[] lanes,int buffer,int grace){
        Move[] moves=new Move[names.length];
        for(int i=0;i<names.length;i++)moves[i]=Move.of(id+"."+names[i]).length(length[i+1]).hit(contact[i+1],lanes[i],damage[i+1],i==names.length-1?Move.Guard.UNBLOCKABLE:Move.Guard.BLOCKABLE).build();
        return new Chain(id,moves,buffer,grace,1);
    }
    private static Hitbox.Lane[] star(double reach,double big){
        var r=new Hitbox.Lane(dev.sangwoo.celestialfall.stand.StarPlatinumRules.NEAR,reach,dev.sangwoo.celestialfall.stand.StarPlatinumRules.HALF_WIDTH,dev.sangwoo.celestialfall.stand.StarPlatinumRules.LOW,dev.sangwoo.celestialfall.stand.StarPlatinumRules.HIGH);
        var b=new Hitbox.Lane(r.fwdMin(),big,r.half(),r.low(),r.high());
        return new Hitbox.Lane[]{r,r,r,b};
    }
    private static final String[] PUNCHES={"jab","cross","hook","finisher"};
    /** (2.158.0) Star Platinum's four punches (StarPlatinumRules: contact 4·4·9·10, length 10·10·17·23, harm 5·5·6·10). */
    public static final Chain STAR=lanes("star",PUNCHES,dev.sangwoo.celestialfall.stand.StarPlatinumRules.CONTACT,dev.sangwoo.celestialfall.stand.StarPlatinumRules.LENGTH,
        dev.sangwoo.celestialfall.stand.StarPlatinumRules.DAMAGE,star(dev.sangwoo.celestialfall.stand.StarPlatinumRules.REACH,dev.sangwoo.celestialfall.stand.StarPlatinumRules.REACH_BIG),
        dev.sangwoo.celestialfall.stand.StarPlatinumRules.BUFFER,dev.sangwoo.celestialfall.stand.StarPlatinumRules.GRACE);
    /** (2.158.0) Gold Experience's four punches (GoldExperienceRules: contact 4·4·10·11, length 11·11·19·25, harm 4·4·5·8; Star Platinum's lanes). */
    public static final Chain GOLD=lanes("gold",PUNCHES,dev.sangwoo.celestialfall.stand.GoldExperienceRules.M1_CONTACT,dev.sangwoo.celestialfall.stand.GoldExperienceRules.M1_LENGTH,
        dev.sangwoo.celestialfall.stand.GoldExperienceRules.M1_DAMAGE,star(dev.sangwoo.celestialfall.stand.StarPlatinumRules.REACH,dev.sangwoo.celestialfall.stand.StarPlatinumRules.REACH_BIG),
        dev.sangwoo.celestialfall.stand.GoldExperienceRules.M1_BUFFER,dev.sangwoo.celestialfall.stand.GoldExperienceRules.M1_GRACE);

    private static final List<Move> ALL=new ArrayList<>();
    private static final Map<String,Integer> NUMBERS=new HashMap<>();
    static{
        for(var chain:new Chain[]{BARE,STAR,GOLD})for(int i=1;i<=chain.size();i++)add(chain.move(i));
    }
    private static void add(Move m){if(NUMBERS.putIfAbsent(m.id,ALL.size())!=null)throw new IllegalStateException("two moves named "+m.id);ALL.add(m);}
    /** A move's number (-1 if the engine runs no such move). */
    public static int number(Move m){return m==null?-1:NUMBERS.getOrDefault(m.id,-1);}
    /** The move of a number (null if none). */
    public static Move byNumber(int n){return n<0||n>=ALL.size()?null:ALL.get(n);}
    /** How many moves the engine runs. */
    public static int count(){return ALL.size();}
}
