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
    /** (2.184.0) Crazy Diamond's four punches (CrazyDiamondRules: contact 4·4·10·10, length 10·10·18·24, harm 4.5·4.5·5.5·9; Star Platinum's lanes). */
    public static final Chain DIAMOND=lanes("diamond",PUNCHES,dev.sangwoo.celestialfall.stand.CrazyDiamondRules.M1_CONTACT,dev.sangwoo.celestialfall.stand.CrazyDiamondRules.M1_LENGTH,
        dev.sangwoo.celestialfall.stand.CrazyDiamondRules.M1_DAMAGE,star(dev.sangwoo.celestialfall.stand.StarPlatinumRules.REACH,dev.sangwoo.celestialfall.stand.StarPlatinumRules.REACH_BIG),
        dev.sangwoo.celestialfall.stand.CrazyDiamondRules.M1_BUFFER,dev.sangwoo.celestialfall.stand.CrazyDiamondRules.M1_GRACE);
    /** (2.222.0) Stone Free's four punches (StoneFreeRules: Crazy Diamond's numbers, contact 4·4·10·10, length 10·10·18·24, harm 4.5·4.5·5.5·9; Star Platinum's lanes). */
    public static final Chain STONE=lanes("stone",PUNCHES,dev.sangwoo.celestialfall.stand.StoneFreeRules.M1_CONTACT,dev.sangwoo.celestialfall.stand.StoneFreeRules.M1_LENGTH,
        dev.sangwoo.celestialfall.stand.StoneFreeRules.M1_DAMAGE,star(dev.sangwoo.celestialfall.stand.StarPlatinumRules.REACH,dev.sangwoo.celestialfall.stand.StarPlatinumRules.REACH_BIG),
        dev.sangwoo.celestialfall.stand.StoneFreeRules.M1_BUFFER,dev.sangwoo.celestialfall.stand.StoneFreeRules.M1_GRACE);
    /** (2.244.0) King Crimson's four (KingCrimsonRules: Star Platinum's numbers, contact 4·4·9·10, length 10·10·17·23, harm 5·5·6·10, and its lanes): the back of a hand, a fist, the edge of a hand, and the other's with its whole body. */
    public static final Chain CRIMSON=lanes("crimson",new String[]{"backhand","fist","edge","cleave"},dev.sangwoo.celestialfall.stand.KingCrimsonRules.M1_CONTACT,dev.sangwoo.celestialfall.stand.KingCrimsonRules.M1_LENGTH,
        dev.sangwoo.celestialfall.stand.KingCrimsonRules.M1_DAMAGE,star(dev.sangwoo.celestialfall.stand.StarPlatinumRules.REACH,dev.sangwoo.celestialfall.stand.StarPlatinumRules.REACH_BIG),
        dev.sangwoo.celestialfall.stand.KingCrimsonRules.M1_BUFFER,dev.sangwoo.celestialfall.stand.KingCrimsonRules.M1_GRACE);

    /** (2.158.0) X Chara's knife's four (XCharaCombo: blows at 4·4·6·8, length 15·16·19·25, harm 6·6·6·10, their lanes; the hack on or off alike). */
    public static final Chain KNIFE=knife();
    private static Chain knife(){
        int[] contact=new int[5],length=new int[5];float[] damage=new float[5];var lanes=new Hitbox.Lane[4];
        for(int place=1;place<=4;place++){
            int hit=dev.sangwoo.celestialfall.xchara.XCharaCombo.hit(place,true);
            contact[place]=dev.sangwoo.celestialfall.xchara.XCharaCombo.blowAt(hit,0);length[place]=dev.sangwoo.celestialfall.xchara.XCharaCombo.LENGTH[hit];
            damage[place]=dev.sangwoo.celestialfall.xchara.XCharaCombo.damage(hit,0);lanes[place-1]=knifeLane(hit);
        }
        return lanes("knife",new String[]{"slash","rise","chop","lunge"},contact,length,damage,lanes,dev.sangwoo.celestialfall.xchara.XCharaCombo.BUFFER,dev.sangwoo.celestialfall.xchara.XCharaCombo.GRACE);
    }
    /** X Chara's hit {@code hit}'s lane (its first blow's). */
    public static Hitbox.Lane knifeLane(int hit){
        return new Hitbox.Lane(dev.sangwoo.celestialfall.xchara.XCharaCombo.near(hit,0),dev.sangwoo.celestialfall.xchara.XCharaCombo.reach(hit,0),dev.sangwoo.celestialfall.xchara.XCharaCombo.halfWidth(hit,0),
            dev.sangwoo.celestialfall.xchara.XCharaCombo.LOW,dev.sangwoo.celestialfall.xchara.XCharaCombo.HIGH);
    }

    /** (2.158.0) Lee So-sang's sword's four (IsosangRules: first blows at 6·3·2·10, length 18·18·25·32; the fourth's is its slash's throw). */
    public static final Chain SWORD=sword();
    private static Chain sword(){
        int[] contact=new int[5],length=new int[5];float[] damage=new float[5];var lanes=new Hitbox.Lane[4];
        for(int hit=1;hit<=4;hit++){
            contact[hit]=dev.sangwoo.celestialfall.isosang.IsosangRules.blowAt(hit,0);length[hit]=dev.sangwoo.celestialfall.isosang.IsosangRules.LENGTH[hit];
            damage[hit]=dev.sangwoo.celestialfall.isosang.IsosangRules.damage(hit,0);lanes[hit-1]=swordLane(hit,0);
        }
        return lanes("sword",new String[]{"cut","ring","cross","slash"},contact,length,damage,lanes,dev.sangwoo.celestialfall.isosang.IsosangRules.BUFFER,dev.sangwoo.celestialfall.isosang.IsosangRules.GRACE);
    }
    /** Lee So-sang's hit {@code hit}'s blow {@code blow}'s lane (the ring's drawn as the square round it). */
    public static Hitbox.Lane swordLane(int hit,int blow){
        double reach=dev.sangwoo.celestialfall.isosang.IsosangRules.reach(hit,blow);
        double near=hit==2?-reach:dev.sangwoo.celestialfall.isosang.IsosangRules.near(hit,blow);
        return new Hitbox.Lane(near,reach,dev.sangwoo.celestialfall.isosang.IsosangRules.halfWidth(hit,blow),dev.sangwoo.celestialfall.isosang.IsosangRules.LOW,dev.sangwoo.celestialfall.isosang.IsosangRules.HIGH);
    }

    /**
     * (2.158.0) Kageno's sword's four (KagenoRules: each blow 6 ticks in, each cast 24 long, harm 6·6·6·10; the fourth
     * takes no guard). Its reach is the half round its user's feet ahead of where they faced (3.4 blocks, KagenoManager),
     * drawn as the square round it.
     */
    public static final Chain KAGENO=kageno();
    private static Chain kageno(){
        int[] contact=new int[5],length=new int[5];float[] damage=new float[5];var lanes=new Hitbox.Lane[4];
        var lane=new Hitbox.Lane(0,KAGENO_REACH,KAGENO_REACH,-KAGENO_REACH,KAGENO_REACH);
        for(int hit=1;hit<=4;hit++){
            contact[hit]=dev.sangwoo.celestialfall.stand.KagenoRules.M1_HIT;length[hit]=dev.sangwoo.celestialfall.stand.KagenoRules.DURATION[dev.sangwoo.celestialfall.stand.KagenoRules.M1];
            damage[hit]=dev.sangwoo.celestialfall.stand.KagenoRules.damage(dev.sangwoo.celestialfall.stand.KagenoRules.M1,dev.sangwoo.celestialfall.stand.KagenoRules.M1_HIT,hit);lanes[hit-1]=lane;
        }
        return lanes("kageno",new String[]{"draw","return","spin","thrust"},contact,length,damage,lanes,0,
            dev.sangwoo.celestialfall.stand.KagenoRules.M1_WINDOW-dev.sangwoo.celestialfall.stand.KagenoRules.M1_STEP);
    }
    /**
     * (2.159.0) Star Platinum's skills in its punches' line, by swing number (StarPlatinumRules: the heavy punch R lands at
     * 12 of 28 ticks for 15, no guard taking it; the Star Finger T at 9 of 25 for 10 in its narrow lane, a guard taking
     * it; the beatdown's opening punch G at 16 of 30, no guard taking it, its harm the cutscene's).
     */
    public static final Move STAR_HEAVY=starSkill("star.heavy",dev.sangwoo.celestialfall.stand.StarPlatinumRules.HEAVY,Move.Guard.UNBLOCKABLE),
        STAR_FINGER=starSkill("star.finger",dev.sangwoo.celestialfall.stand.StarPlatinumRules.FINGER,Move.Guard.BLOCKABLE),
        STAR_BEATDOWN=starSkill("star.beatdown",dev.sangwoo.celestialfall.stand.StarPlatinumRules.BEATDOWN,Move.Guard.UNBLOCKABLE);
    private static Move starSkill(String id,int swing,Move.Guard guard){
        return Move.of(id).length(dev.sangwoo.celestialfall.stand.StarPlatinumRules.LENGTH[swing])
            .hit(dev.sangwoo.celestialfall.stand.StarPlatinumRules.CONTACT[swing],starLane(swing),dev.sangwoo.celestialfall.stand.StarPlatinumRules.DAMAGE[swing],guard).build();
    }
    /** (2.159.0) Star Platinum's swing {@code swing} as a move: its four punches and its skills (null if none). */
    public static Move star(int swing){
        if(swing>=1&&swing<=4)return STAR.move(swing);
        return swing==dev.sangwoo.celestialfall.stand.StarPlatinumRules.HEAVY?STAR_HEAVY:swing==dev.sangwoo.celestialfall.stand.StarPlatinumRules.FINGER?STAR_FINGER
            :swing==dev.sangwoo.celestialfall.stand.StarPlatinumRules.BEATDOWN?STAR_BEATDOWN:null;
    }
    /** (2.159.0) The lane Star Platinum's swing {@code swing} strikes in (StarPlatinumRules.lane: the four's, the Star Finger's narrow one). */
    public static Hitbox.Lane starLane(int swing){
        if(swing==dev.sangwoo.celestialfall.stand.StarPlatinumRules.FINGER)return new Hitbox.Lane(dev.sangwoo.celestialfall.stand.StarPlatinumRules.NEAR,dev.sangwoo.celestialfall.stand.StarPlatinumRules.FINGER_REACH,
            dev.sangwoo.celestialfall.stand.StarPlatinumRules.FINGER_HALF_WIDTH,dev.sangwoo.celestialfall.stand.StarPlatinumRules.LOW,dev.sangwoo.celestialfall.stand.StarPlatinumRules.HIGH);
        return new Hitbox.Lane(dev.sangwoo.celestialfall.stand.StarPlatinumRules.NEAR,swing>=4?dev.sangwoo.celestialfall.stand.StarPlatinumRules.REACH_BIG:dev.sangwoo.celestialfall.stand.StarPlatinumRules.REACH,
            dev.sangwoo.celestialfall.stand.StarPlatinumRules.HALF_WIDTH,dev.sangwoo.celestialfall.stand.StarPlatinumRules.LOW,dev.sangwoo.celestialfall.stand.StarPlatinumRules.HIGH);
    }
    /** Kageno's sword's reach (blocks: KagenoManager's). */
    public static final double KAGENO_REACH=3.4;

    private static final List<Move> ALL=new ArrayList<>();
    private static final Map<String,Integer> NUMBERS=new HashMap<>();
    static{
        for(var chain:new Chain[]{BARE,STAR,GOLD,DIAMOND,KNIFE,SWORD,KAGENO})for(int i=1;i<=chain.size();i++)add(chain.move(i));
        add(STAR_HEAVY);add(STAR_FINGER);add(STAR_BEATDOWN);
        for(int i=1;i<=STONE.size();i++)add(STONE.move(i));
        for(int i=1;i<=CRIMSON.size();i++)add(CRIMSON.move(i));
    }
    private static void add(Move m){if(NUMBERS.putIfAbsent(m.id,ALL.size())!=null)throw new IllegalStateException("two moves named "+m.id);ALL.add(m);}
    /** A move's number (-1 if the engine runs no such move). */
    public static int number(Move m){return m==null?-1:NUMBERS.getOrDefault(m.id,-1);}
    /** The move of a number (null if none). */
    public static Move byNumber(int n){return n<0||n>=ALL.size()?null:ALL.get(n);}
    /** How many moves the engine runs. */
    public static int count(){return ALL.size();}
}
