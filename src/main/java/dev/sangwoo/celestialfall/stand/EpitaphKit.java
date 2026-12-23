package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.engine.Attacks;
import dev.sangwoo.celestialfall.engine.Moves;
import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.engine.Swings;
import dev.sangwoo.celestialfall.isosang.IsosangAttack;
import dev.sangwoo.celestialfall.isosang.IsosangRules;
import dev.sangwoo.celestialfall.isosang.IsosangSwings;
import dev.sangwoo.celestialfall.xchara.KnifeSwings;
import dev.sangwoo.celestialfall.xchara.XCharaAttack;
import dev.sangwoo.celestialfall.xchara.XCharaClone;
import dev.sangwoo.celestialfall.xchara.XCharaCombo;
import dev.sangwoo.celestialfall.xchara.XCharaHack;
import dev.sangwoo.celestialfall.xchara.XCharaHeal;
import dev.sangwoo.celestialfall.xchara.XCharaPull;
import dev.sangwoo.celestialfall.xchara.XCharaRules;
import dev.sangwoo.celestialfall.xchara.XCharaUltimate;
import dev.sangwoo.celestialfall.xchara.XCharaWeaken;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * What the minds of King Crimson's H know of fighting (2.239.0, {@link EpitaphMind}): how one who is played by them uses
 * their character's basic attack and their E, R, T and Y (the user's choice: "평타와 일반 스킬", no G and no H) — from how near
 * and how far each is thrown, when its blow comes, how long it holds its user and when it is ready again.
 * <p>
 * <b>A new character or a new skill needs no line here to be fought with</b>: what is not named is used by the concept every
 * character's keys follow (CLAUDE.md: E a rush held close up, R one strong blow, T and Y anything: a blow close up,
 * {@link #concept}), its cooldown learnt from its own word (a press it turns down is not tried again for a while). A line
 * only makes the mind use it better. EpitaphKitTest names every skill of the engine's that has none and says why.
 */
public final class EpitaphKit {
    private EpitaphKit(){}

    /**
     * What ground a blow passes over: how far from its user's feet it reaches (blocks) and how wide to each side of the way
     * they face (degrees; 0: straight on, 180: all round). Whoever foresees it is shown it where it goes beyond the fist or
     * the blade that throws it (client.stand.CrimsonFuture); the minds do not go by it.
     */
    public record Ground(double reach,int wide){}
    /**
     * A basic attack: how far from its target's middle it is thrown (blocks), the tick into each of its swings that its blow
     * lands on, which of them end its combo, what ground each passes over, and a machine of its own line of swings to plan by
     * (engine.Swings.Combo: the same rules its server keeps).
     */
    public record Basic(double reach,IntUnaryOperator contact,IntPredicate last,IntFunction<Ground> ground,Function<ServerPlayerEntity,Swings.Combo> machine){
        Basic(double reach,IntUnaryOperator contact,IntPredicate last,Function<ServerPlayerEntity,Swings.Combo> machine){this(reach,contact,last,swing->new Ground(reach,0),machine);}
        Basic(double reach,IntUnaryOperator contact,Function<ServerPlayerEntity,Swings.Combo> machine){this(reach,contact,swing->swing%4==0,machine);}
    }

    static final Consumer<Swings.Combo> BREAKS=m->{};

    /** How a skill is used: on the one it fights, in front of it; on itself; by a mark on the one it fights, in its sight (their entity's id with the press). */
    public enum Use{STRIKE,SELF,MARK}

    /** One way of using a skill's key. */
    public static final class Art {
        final Use use;
        /** From how near and how far to its target's middle it is used (blocks). */
        final double near,far;
        /** The tick into it its first blow comes, and the tick it leaves its user free again (a held one: after it is let go). */
        final int contact,length;
        /** What the press carries (engine.SkillKeys' flags; more than one: one press after another in the same tick). */
        int[] flags={SkillKeys.TAP};
        /** How long the key is held down, at least and at most (0: a press alone). */
        int least,most;
        /** What share of its running pace its user goes on closing in with meanwhile, and until which tick they go on turning to their target (0: they face the way they pressed it). */
        double walk;int turns;
        /** When it is ready again (null: it is not known, and it is taken to rest a while after each use). */
        ToLongFunction<ServerPlayerEntity> ready;
        Predicate<ServerPlayerEntity> when=p->true;
        /** What it does to the line of basic attacks its user plans by (BREAKS: it breaks it off). */
        Consumer<Swings.Combo> line=BREAKS;
        /** What ground it passes over (not said: as far as it is used, straight on). */
        Ground ground;
        private Art(Use use,double near,double far,int contact,int length){this.use=use;this.near=near;this.far=far;this.contact=contact;this.length=length;ground=new Ground(far,0);}
        /** (never less than it is thrown from) */
        Art over(double reach,int wide){ground=new Ground(Math.max(reach,far),wide);return this;}
        Art flags(int... flags){this.flags=flags;return this;}
        Art held(int least,int most){this.least=least;this.most=most;return this;}
        Art walks(double share){walk=share;return this;}
        Art turns(int until){turns=until;return this;}
        Art ready(ToLongFunction<ServerPlayerEntity> at){ready=at;return this;}
        Art when(Predicate<ServerPlayerEntity> may){when=may;return this;}
        Art line(Consumer<Swings.Combo> does){line=does;return this;}
        public Use use(){return use;}
        public double near(){return near;}
        public double far(){return far;}
        public int contact(){return contact;}
        public int length(){return length;}
        public int most(){return most;}
    }
    private static Art strike(double near,double far,int contact,int length){return new Art(Use.STRIKE,near,far,contact,length);}
    private static Art self(int length){return new Art(Use.SELF,0,99,0,length);}
    private static Art mark(double near,double far,int contact,int length){return new Art(Use.MARK,near,far,contact,length);}

    /** (Its bare hands' four, engine.Moves.BARE, as a machine to plan by: CombatState keeps the real ones.) */
    static final class Fists extends Swings.Combo {
        @Override public long settle(long t){if(combo>0&&t>start+length(combo)+Moves.BARE.reset)combo=0;return -1;}
        @Override public int press(long t){if(combo>0&&t<start+length(combo))return Swings.NOTHING;begin(t);return Swings.STARTED;}
        @Override public void begin(long t){combo=next(combo);start=t;queued=false;}
        @Override public long due(){return Long.MAX_VALUE;}
        @Override public boolean open(long now){return combo>0&&now<=start+length(combo)+Moves.BARE.reset;}
        @Override public int next(int swing){return swing<1||swing>=Moves.BARE.size()?1:swing+1;}
        @Override public long mayAfter(int swing,long start){return start+length(swing);}
        @Override public int length(int swing){return swing<1?0:Moves.BARE.move(swing).length;}
    }
    /** (What the hand holds swung as Minecraft has it: one blow, as soon as its rest is over.) */
    static final class Held extends Swings.Combo {
        final int rest;Held(int rest){this.rest=rest;}
        @Override public long settle(long t){return -1;}
        @Override public int press(long t){if(combo>0&&t<start+rest)return Swings.NOTHING;begin(t);return Swings.STARTED;}
        @Override public void begin(long t){combo=1;start=t;queued=false;}
        @Override public long due(){return Long.MAX_VALUE;}
        @Override public boolean open(long now){return false;}
        @Override public int next(int swing){return 1;}
        @Override public long mayAfter(int swing,long start){return start+rest;}
        @Override public int length(int swing){return rest;}
    }

    /** Bare hands: a straight line of 3.15 from the eyes. */
    static final Basic BARE=new Basic(2.9,swing->Moves.BARE.move(swing).startup(),p->new Fists());
    /** A weapon or a tool in the hand (Minecraft's own attack: it lands as the arm swings). */
    static final Basic HELD=new Basic(2.7,swing->0,swing->true,p->new Held(p==null?12:Math.max(6,(int)Math.ceil(p.getAttackCooldownProgressPerTick())+1)));

    /** What ground each of Lee So-sang's swings passes over: the ring all round her, the slash flying on, her swords thrown. */
    static Ground hers(int swing){
        return swing==2?new Ground(IsosangRules.SPIN_RADIUS,180):swing==4?new Ground(IsosangRules.WAVE_RANGE,22)
            :swing==IsosangRules.THROWS?new Ground(10,0):swing==IsosangRules.THRUST?new Ground(IsosangRules.GIANT_RANGE,0):new Ground(3.8,0);
    }
    private static Basic stand(StandSwings.Rules rules){return new Basic(3.35,swing->rules.contact()[swing],p->new StandSwings(rules));}

    /** (Made as it is first asked for: every character's attack is there then.) */
    private static final class Table {
        static final Map<Attacks.Attack,Basic> BASICS=new IdentityHashMap<>();
        static final Map<Attacks.Skill,Map<Integer,List<Art>>> ARTS=new IdentityHashMap<>();
        static void basic(Attacks.Attack a,Basic b){BASICS.put(a,b);}
        /** The ways key {@code code} of {@code s} is used, the first that may be; none: the minds leave it alone. */
        static void art(Attacks.Skill s,int code,Art... ways){ARTS.computeIfAbsent(s,k->new HashMap<>()).put(code,List.of(ways));}
        static {
            basic(StarPlatinumAttack.ENGINE,stand(StandSwings.STAR));
            basic(GoldExperienceAttack.ENGINE,stand(StandSwings.GOLD));
            basic(CrazyDiamondAttack.ENGINE,stand(StandSwings.DIAMOND));
            basic(StoneFreeAttack.ENGINE,stand(StandSwings.STONE));
            basic(KagenoManager.ENGINE,new Basic(3.1,swing->KagenoRules.M1_HIT,p->new KagenoSwings()));
            basic(XCharaAttack.ENGINE,new Basic(3.2,swing->XCharaCombo.blowAt(swing,0),p->{var m=new KnifeSwings();m.plain=!XCharaHack.on(p);return m;}));
            basic(IsosangAttack.ENGINE,new Basic(3.8,swing->IsosangRules.blowAt(swing,0),swing->IsosangRules.position(swing)==4,EpitaphKit::hers,p->{var m=new IsosangSwings();if(IsosangAttack.charged(p))m.empower();return m;}));

            // E: the four stands' rush, held while the one it fights is in front of it (their user walks at a tenth of their pace
            // and it goes the way they face). Crazy Diamond's heals in its restoration mode: not then.
            art(StarPlatinumRush.SKILL,SkillKeys.E,strike(0,3.2,StarPlatinumRules.RUSH_FIRST,StarPlatinumRules.RUSH_SETTLE+3).held(16,56).walks(.1).turns(99).ready(StarPlatinumRush::ready).when(p->!CrazyDiamondMode.on(p)));

            // Star Platinum: the heavy punch, the Star Finger, the inhale (held till it has had someone a while)
            art(StarPlatinumAttack.SKILLS,SkillKeys.R,strike(0,3.7,StarPlatinumRules.CONTACT[StarPlatinumRules.HEAVY],StarPlatinumRules.LENGTH[StarPlatinumRules.HEAVY]).walks(.35).ready(StarPlatinumAttack::heavyReady));
            art(StarPlatinumAttack.SKILLS,SkillKeys.T,strike(1.8,4.7,StarPlatinumRules.CONTACT[StarPlatinumRules.FINGER],StarPlatinumRules.LENGTH[StarPlatinumRules.FINGER]).over(StarPlatinumRules.FINGER_REACH,0).ready(StarPlatinumAttack::fingerReady));
            art(StarPlatinumInhale.SKILL,SkillKeys.Y,strike(0,2.7,StarPlatinumRules.INHALE_CATCH,6).held(20,34).walks(.3).turns(99).ready(StarPlatinumInhale::ready));

            // Gold Experience: the overdrive punch; the punch that leaves a fly (with a thing in the hand T makes a frog: not by
            // itself); itself healed as it is hurt
            art(GoldExperienceOverdrive.SKILL,SkillKeys.R,strike(0,3.7,GoldExperienceRules.OVER_CONTACT,GoldExperienceRules.OVER_LENGTH).walks(.35).ready(GoldExperienceOverdrive::ready));
            art(GoldExperienceLife.SKILL,SkillKeys.T,strike(0,3.7,GoldExperienceRules.FLY_CONTACT,GoldExperienceRules.FLY_PUNCH_LENGTH).walks(.35).ready(GoldExperienceLife::ready).when(p->p.getMainHandStack().isEmpty()));
            art(GoldExperienceHeal.SKILL,SkillKeys.Y,self(GoldExperienceRules.SELF_LENGTH+2).flags(SkillKeys.HOLD).ready(GoldExperienceHeal::ready).when(EpitaphKit::hurt));

            // Crazy Diamond: its punch and the flick of blood (Y turns its restoration mode on or off, where its fists heal: left
            // alone, and so is what it does in that mode)
            art(CrazyDiamondPunch.SKILL,SkillKeys.R,strike(0,3.7,CrazyDiamondRules.PUNCH_CONTACT,CrazyDiamondRules.PUNCH_LENGTH).walks(.35).ready(CrazyDiamondPunch::ready).when(p->!CrazyDiamondMode.on(p)));
            art(CrazyDiamondBlood.SKILL,SkillKeys.T,strike(1.2,4.9,CrazyDiamondRules.SPLASH_LEAVES,CrazyDiamondRules.SPLASH_LENGTH+2).over(CrazyDiamondRules.BODY_HALF+CrazyDiamondRules.SPLASH_REACH,0).ready(CrazyDiamondBlood::splashReady).when(p->!CrazyDiamondMode.on(p)&&!CrazyDiamondBlood.open(p)));
            art(CrazyDiamondMode.SKILL,SkillKeys.Y);

            // Stone Free: the punch on its thread, the severing thread, the body sewn up as it is hurt or come undone
            art(StoneFreePunch.SKILL,SkillKeys.R,strike(1.5,9,StoneFreeRules.PUNCH_CONTACT,StoneFreeRules.PUNCH_LENGTH).over(StoneFreeRules.PUNCH_REACH,0).walks(.35).ready(StoneFreePunch::ready));
            art(StoneFreeSever.SKILL,SkillKeys.T,strike(1.5,10.5,StoneFreeRules.SEVER_CONTACT,StoneFreeRules.SEVER_LENGTH+2).over(StoneFreeRules.SEVER_REACH,0).ready(StoneFreeSever::ready));
            art(StoneFreeBody.SKILL,SkillKeys.Y,self(StoneFreeRules.SEW_LENGTH+2).flags(SkillKeys.HOLD).ready(StoneFreeBody::sewReady).when(EpitaphKit::hurt),
                self(4).ready(StoneFreeBody::ready).when(p->!StoneFreeBody.unravelled(p)).line(m->{}));

            // King Crimson, caught by another's: its punch (its R held, its Y and its H are not for a mind)
            art(KingCrimsonPunch.SKILL,SkillKeys.R,strike(0,3.7,KingCrimsonRules.PUNCH_CONTACT,KingCrimsonRules.PUNCH_LENGTH).walks(.35).ready(KingCrimsonPunch::ready));
            art(KingCrimsonClone.SKILL,SkillKeys.Y);

            // Kageno: the thrusts, the stopped time and its cuts, the burning cut (T tapped: down, then up), the stomp
            art(KagenoManager.SKILLS,SkillKeys.E,strike(0,3,16,KagenoRules.inputEnd(KagenoRules.E)+2).turns(KagenoRules.E_PLANT).ready(p->KagenoManager.ready(p,KagenoRules.E)));
            art(KagenoManager.SKILLS,SkillKeys.R,strike(0,6.2,10,KagenoRules.inputEnd(KagenoRules.R)+2).over(KagenoRules.STOP_RADIUS,90).ready(p->KagenoManager.ready(p,KagenoRules.R)));
            art(KagenoManager.SKILLS,SkillKeys.T,strike(0,6.4,KagenoRules.T_STRIKE,KagenoRules.inputEnd(KagenoRules.T)+8).over(8.6,40).flags(KagenoRules.T_PRESS,SkillKeys.TAP).ready(p->KagenoManager.ready(p,KagenoRules.T)));
            art(KagenoManager.SKILLS,SkillKeys.Y,strike(0,3.6,10,KagenoRules.inputEnd(KagenoRules.Y)+2).over(4,180).ready(p->KagenoManager.ready(p,KagenoRules.Y)));

            // X Chara, the hack off: the three cuts (where they stand: XCharaAttack), the jab, the knives thrown and shot
            art(XCharaAttack.KNIFE,SkillKeys.E,strike(0,3,XCharaCombo.blowAt(XCharaCombo.CUTTER,0),XCharaCombo.LENGTH[XCharaCombo.CUTTER]).ready(XCharaAttack::cutterReady));
            art(XCharaAttack.KNIFE,SkillKeys.R,strike(0,3.4,XCharaCombo.blowAt(XCharaCombo.JAB,0),XCharaCombo.LENGTH[XCharaCombo.JAB]).ready(XCharaAttack::jabReady));
            art(XCharaAttack.KNIFE,SkillKeys.T,strike(3,15,XCharaCombo.blowAt(XCharaCombo.KNIVES,0),XCharaCombo.LENGTH[XCharaCombo.KNIVES]).turns(XCharaCombo.lastBlow(XCharaCombo.KNIVES)).ready(XCharaAttack::knivesReady));
            art(XCharaAttack.KNIFE,SkillKeys.Y,strike(4,18,XCharaCombo.blowAt(XCharaCombo.SHOT,0),XCharaCombo.LENGTH[XCharaCombo.SHOT]).turns(XCharaCombo.lastBlow(XCharaCombo.SHOT)).ready(XCharaAttack::shotReady));
            // the hack on: itself restored as it is hurt, its double, the weakening and the pull on the one it fights
            art(XCharaUltimate.CASTS,SkillKeys.E,self(XCharaRules.HEAL_LENGTH+2).ready(XCharaHeal::ready).when(EpitaphKit::hurt));
            art(XCharaUltimate.CASTS,SkillKeys.R,mark(1.5,9.5,17,30).ready(XCharaClone::ready));
            art(XCharaUltimate.CASTS,SkillKeys.T,mark(1.5,9.5,15,26).ready(XCharaWeaken::ready));
            art(XCharaUltimate.CASTS,SkillKeys.Y,mark(3,9.5,7,30).ready(XCharaPull::ready));

            // Lee So-sang: her next combo empowered, the giant sword's sweep (T and Y are her formation's: H's, not a mind's)
            art(IsosangAttack.LINE,SkillKeys.E,self(3).ready(IsosangAttack::eReady).when(p->!IsosangAttack.charged(p)).line(m->{if(m instanceof IsosangSwings i)i.empower();}));
            art(IsosangAttack.LINE,SkillKeys.R,strike(0,7.6,IsosangRules.blowAt(IsosangRules.SWEEP,0),IsosangRules.LENGTH[IsosangRules.SWEEP]+1).over(IsosangRules.SWEEP_REACH,100).ready(IsosangAttack::rReady));
            art(IsosangAttack.CASTS,SkillKeys.T);
            art(IsosangAttack.CASTS,SkillKeys.Y);
        }
    }
    /** Hurt enough to see to itself: a third of its health gone, and thirty of it at least (what the heals give). */
    static boolean hurt(ServerPlayerEntity p){return p.getHealth()<=p.getMaxHealth()*.67f&&p.getHealth()<=p.getMaxHealth()-30;}

    /** The basic attack {@code p} has now: their character's, their bare hands', or what their hand holds. */
    static Basic basic(ServerPlayerEntity p){
        var a=Attacks.of(p);
        if(a==null)return CombatManager.bare(p)?BARE:HELD;
        var named=Table.BASICS.get(a);
        // (a character with no line here: a stand's four punches)
        return named==null?DEFAULT:named;
    }
    private static final Basic DEFAULT=stand(StandSwings.DIAMOND);

    /** The keys a mind uses (the user's choice: no G, no H; Z is the way to go somewhere, and it walks). */
    static final int[] KEYS={SkillKeys.E,SkillKeys.R,SkillKeys.T,SkillKeys.Y};
    /** The ways {@code p}'s key {@code code} may be used by the skill it is now (empty: none, or left alone). */
    static List<Art> arts(ServerPlayerEntity p,int code){
        var s=Attacks.skill(p,code);
        if(s==null)return List.of();
        var named=Table.ARTS.get(s);
        if(named==null||!named.containsKey(code))return List.of(concept(code));
        return named.get(code);
    }
    private static final Map<Integer,Art> CONCEPTS=new HashMap<>();
    /** A key not named here, used by the concept every character's keys follow (CLAUDE.md). */
    static Art concept(int code){
        return CONCEPTS.computeIfAbsent(code,c->switch(c){
            case SkillKeys.E->strike(0,3.1,3,6).held(16,50).walks(.1).turns(99);
            case SkillKeys.R->strike(0,3.5,12,30).walks(.3);
            default->strike(0,3.1,10,26);
        });
    }
    /** The names of the classes whose skills and basic attacks are named here (EpitaphKitTest). */
    static List<Object> named(){var out=new ArrayList<Object>(Table.BASICS.keySet());out.addAll(Table.ARTS.keySet());return out;}
}
