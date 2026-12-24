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
 * What King Crimson's H knows of fighting (2.239.0, KingCrimsonEpitaph): of every character's basic attack and keys, when
 * its blow comes and what ground it passes over, how long it holds its user and how their legs go meanwhile, and when it is
 * ready again. Two go by it:
 * <ul>
 * <li>What is to come of a caught player's own keys, worked out from them while they are on their way to their body
 * (2.240.0, {@link EpitaphForecast}, {@link #hands}): any key of theirs, tapped or held, G, H and Z too.</li>
 * <li>The minds that play the bosses and the dummies ({@link EpitaphMind}, {@link #arts}): their basic attack and their E,
 * R, T and Y (the user's choice: "평타와 일반 스킬", no G and no H), from how near and how far each is thrown.</li>
 * </ul>
 * <b>A new character or a new skill needs no line here</b>: what is not named is taken for the concept every character's keys
 * follow (CLAUDE.md: E a rush held close up, R one strong blow, T and Y anything: a blow close up, G the ultimate, H all
 * round, Z the way to go somewhere; {@link #concept}), its cooldown learnt from its own word. A line only tells it better
 * ({@code hand(…)}: when its blow lands, how far it reaches, how long it holds its user, tapped or held).
 * EpitaphKitTest asks that every skill of the engine's be thought of: named here, or there with why it need not be.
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
     * (engine.Swings.Combo: the same rules its server keeps). (2.240.0) {@code roots}: for how many ticks each of its swings
     * holds its user where they stand (0: they walk as it swings); such a swing gives way to no skill before the next may begin.
     */
    public record Basic(double reach,IntUnaryOperator contact,IntPredicate last,IntFunction<Ground> ground,Function<ServerPlayerEntity,Swings.Combo> machine,IntUnaryOperator roots){
        Basic(double reach,IntUnaryOperator contact,IntPredicate last,IntFunction<Ground> ground,Function<ServerPlayerEntity,Swings.Combo> machine){this(reach,contact,last,ground,machine,swing->0);}
        Basic(double reach,IntUnaryOperator contact,IntPredicate last,Function<ServerPlayerEntity,Swings.Combo> machine){this(reach,contact,last,swing->new Ground(reach,0),machine);}
        Basic(double reach,IntUnaryOperator contact,Function<ServerPlayerEntity,Swings.Combo> machine){this(reach,contact,swing->swing%4==0,machine);}
        Basic roots(IntUnaryOperator held){return new Basic(reach,contact,last,ground,machine,held);}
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
        /**
         * (2.240.0) How its user's legs go meanwhile, for one whose own keys it is: what share of their pace they have until
         * {@code until} ticks into it, and what share after that (1: as ever; less than 1: neither a run nor a jump, nor
         * another key of theirs; 0: they stand where they are).
         */
        private double first=1,then=1;private int until;
        /** It takes nothing of its user's hands: they go on with whatever they are at. */
        boolean free;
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
        Art legs(double first,int until,double then){this.first=first;this.until=until;this.then=then;return this;}
        Art free(){free=true;line=m->{};return this;}
        /** The same with nothing asked first (what a mind holds back from, a player does). */
        private Art whenever(){
            var a=new Art(use,near,far,contact,length);a.flags=flags;a.least=least;a.most=most;a.walk=walk;a.turns=turns;a.ready=ready;a.line=line;a.ground=ground;a.first=first;a.then=then;a.until=until;a.free=free;
            return a;
        }
        /** What share of their pace its user has {@code age} ticks into it; {@code held}: its key is down yet (one that is held lets go of the legs with it). */
        double legs(long age,boolean held){return most>0&&!held?1:age<=until?first:then;}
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
    /** A stand's G as far as it can be foreseen: the glow before a cutscene (neither a run nor a jump in it), then its opening punch. */
    private static Art opener(double reach){return strike(0,3.7,GLOW+StarPlatinumRules.BEAT_CUT,GLOW+30).over(reach,0).legs(1-dev.sangwoo.celestialfall.combat.CutsceneGlow.SLOW,GLOW,1);}
    private static final int GLOW=dev.sangwoo.celestialfall.combat.CutsceneGlow.TICKS;
    /** One key in a player's own hands (2.240.0): what comes of it tapped, and held down ({@link #HOLD} ticks); the same (or none held) if it makes no difference: then it is used as it goes down. */
    record Hand(Art tap,Art hold){boolean waits(){return hold!=null&&hold!=tap;}}
    /** How long a key is held down before it is held and not tapped (ticks: every character's that tells them apart). */
    static final int HOLD=KingCrimsonRules.R_HOLD;

    /** (Its bare hands' four, engine.Moves.BARE, as a machine to plan by: CombatState keeps the real ones.) */
    static final class Fists extends Swings.Combo {
        @Override public long settle(long t){if(combo>0&&t>start+length(combo)+Moves.BARE.reset)combo=0;return -1;}
        /** (A press in a swing's last ticks is kept for the next, but none after the last: CombatState.requestAttack.) */
        @Override public int press(long t){
            if(combo>0&&t<start+length(combo)){
                if(combo>=Moves.BARE.size()||t<start+length(combo)-KEEPS)return Swings.NOTHING;
                queued=true;return Swings.KEPT;
            }
            begin(t);return Swings.STARTED;
        }
        private static final int KEEPS=6;
        @Override public void begin(long t){combo=next(combo);start=t;queued=false;}
        @Override public long due(){return queued?start+length(combo):Long.MAX_VALUE;}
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
            basic(KingCrimsonAttack.ENGINE,stand(StandSwings.CRIMSON));
            basic(KagenoManager.ENGINE,new Basic(3.1,swing->KagenoRules.M1_HIT,p->new KagenoSwings()).roots(swing->KagenoRules.inputEnd(KagenoRules.M1)));
            basic(XCharaAttack.ENGINE,new Basic(3.2,swing->XCharaCombo.blowAt(swing,0),p->{var m=new KnifeSwings();m.plain=!XCharaHack.on(p);return m;}).roots(swing->XCharaCombo.HOLD[swing]));
            basic(IsosangAttack.ENGINE,new Basic(3.8,swing->IsosangRules.blowAt(swing,0),swing->IsosangRules.position(swing)==4,EpitaphKit::hers,p->{var m=new IsosangSwings();if(IsosangAttack.charged(p))m.empower();return m;}).roots(swing->IsosangRules.HOLD[swing]));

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

            // King Crimson, caught by another's: its heavy blows, held as a rush is; its punch (its R held, its T, its Y and its H are not for a mind)
            art(KingCrimsonHeavy.SKILL,SkillKeys.E,strike(0,3.7,KingCrimsonRules.heavyAt(0),KingCrimsonRules.HEAVY_AFTER).held(16,KingCrimsonRules.HEAVY_LENGTH).walks(.1).turns(99).ready(KingCrimsonHeavy::ready));
            art(KingCrimsonPunch.SKILL,SkillKeys.R,strike(0,3.7,KingCrimsonRules.PUNCH_CONTACT,KingCrimsonRules.PUNCH_LENGTH).walks(.35).ready(KingCrimsonPunch::ready));
            art(KingCrimsonClone.SKILL,SkillKeys.Y);
            art(KingCrimsonCounter.SKILL,SkillKeys.T);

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
        /** (2.240.0) What comes of a key in its player's own hands, where it is not the minds' first way of using it; {@code hold} null: held down it is the same. */
        static final Map<Attacks.Skill,Map<Integer,Hand>> HANDS=new IdentityHashMap<>();
        static void hand(Attacks.Skill s,int code,Art tap,Art hold){HANDS.computeIfAbsent(s,k->new HashMap<>()).put(code,new Hand(tap,hold));}
        static {
            // the four stands: the rush until its key is let go or its last blow has fallen; the opening punch of G after its glow
            hand(StarPlatinumRush.SKILL,SkillKeys.E,strike(0,3.2,StarPlatinumRules.RUSH_FIRST,StarPlatinumRules.RUSH_SETTLE).held(1,StarPlatinumRules.RUSH_LENGTH).legs(1-StarPlatinumRules.RUSH_SLOW,999,1).ready(StarPlatinumRush::ready),null);
            hand(StarPlatinumAttack.SKILLS,SkillKeys.G,opener(3.7).ready(StarPlatinumAttack::beatdownReady),null);
            hand(StarPlatinumInhale.SKILL,SkillKeys.Y,strike(0,2.7,StarPlatinumRules.INHALE_CATCH,2).held(1,StarPlatinumRules.INHALE_LENGTH).legs(1-StarPlatinumRules.INHALE_SLOW,999,1).ready(StarPlatinumInhale::ready),null);
            hand(StarPlatinumTimeStop.SKILL,SkillKeys.H,strike(0,3,StarPlatinumRules.TS_WIND,StarPlatinumRules.TS_WIND+2).over(StarPlatinumRules.TS_RANGE,180).legs(0,999,0).ready(StarPlatinumTimeStop::ready),null);
            hand(GoldExperienceHeal.SKILL,SkillKeys.Y,strike(0,3,GoldExperienceRules.MEND_CONTACT,GoldExperienceRules.MEND_LENGTH).ready(GoldExperienceHeal::ready),
                self(GoldExperienceRules.SELF_LENGTH).flags(SkillKeys.HOLD).legs(1-GoldExperienceRules.SELF_SLOW,999,1).ready(GoldExperienceHeal::ready));
            hand(GoldExperienceBeatdown.SKILL,SkillKeys.G,opener(3.7).ready(GoldExperienceBeatdown::ready),null);
            hand(GoldExperienceTree.SKILL,SkillKeys.H,strike(0,4,GoldExperienceRules.TREE_BURST,GoldExperienceRules.TREE_GROWN).over(GoldExperienceRules.TREE_AHEAD+GoldExperienceRules.TREE_RADIUS,180).legs(0,999,0).ready(GoldExperienceTree::ready),null);
            hand(CrazyDiamondMode.SKILL,SkillKeys.Y,self(0).free(),null);
            hand(CrazyDiamondBlood.SKILL,SkillKeys.T,strike(1.2,4.9,CrazyDiamondRules.SPLASH_LEAVES,CrazyDiamondRules.SPLASH_LENGTH).over(CrazyDiamondRules.BODY_HALF+CrazyDiamondRules.SPLASH_REACH,0).ready(CrazyDiamondBlood::splashReady),null);
            hand(CrazyDiamondBeatdown.SKILL,SkillKeys.G,opener(3.7).ready(CrazyDiamondBeatdown::ready),null);
            hand(CrazyDiamondBreak.SKILL,SkillKeys.H,strike(0,4,CrazyDiamondRules.BREAK_AT,CrazyDiamondRules.BREAK_LENGTH).over(CrazyDiamondRules.BREAK_AHEAD+CrazyDiamondRules.BREAK_RADIUS,180).legs(0,CrazyDiamondRules.HOLD,1).ready(CrazyDiamondBreak::ready),null);
            hand(StoneFreeSever.SKILL,SkillKeys.T,sever(SkillKeys.TAP),sever(SkillKeys.HOLD));
            hand(StoneFreeBody.SKILL,SkillKeys.Y,self(0).free().ready(StoneFreeBody::ready).when(p->!StoneFreeBody.unravelled(p)),self(StoneFreeRules.SEW_LENGTH).flags(SkillKeys.HOLD).legs(.1,999,1).ready(StoneFreeBody::sewReady));
            hand(StoneFreeBeatdown.SKILL,SkillKeys.G,opener(StoneFreeRules.PUNCH_REACH).ready(StoneFreeBeatdown::ready),null);
            hand(StoneFreeMobius.SKILL,SkillKeys.H,self(0).free().ready(StoneFreeMobius::ready),null);
            // King Crimson, caught by another's: its R held takes them out of all this (what is erased is nobody's future), its Y too
            hand(KingCrimsonHeavy.SKILL,SkillKeys.E,strike(0,3.7,KingCrimsonRules.heavyAt(0),KingCrimsonRules.HEAVY_AFTER).held(1,KingCrimsonRules.HEAVY_LENGTH).legs(1-StarPlatinumRules.RUSH_SLOW,999,1).ready(KingCrimsonHeavy::ready),null);
            hand(KingCrimsonPunch.SKILL,SkillKeys.R,strike(0,3.7,KingCrimsonRules.PUNCH_CONTACT,KingCrimsonRules.PUNCH_LENGTH).ready(KingCrimsonPunch::ready),self(KingCrimsonRules.ERASE_JUMP).flags(SkillKeys.HOLD).legs(0,999,0).ready(KingCrimsonPunch::ready));
            hand(KingCrimsonClone.SKILL,SkillKeys.Y,self(0).free().ready(KingCrimsonClone::ready),null);
            hand(KingCrimsonCounter.SKILL,SkillKeys.T,self(KingCrimsonRules.COUNTER_WINDOW).legs(0,999,0).ready(KingCrimsonCounter::ready),null);
            // (2.245.0) G: held through its glow (a slow walk), then the second it may be struck in
            hand(KingCrimsonFate.SKILL,SkillKeys.G,self(KingCrimsonRules.FATE_WINDOW).held(1,KingCrimsonRules.FATE_HOLD).legs(1-dev.sangwoo.celestialfall.combat.CutsceneGlow.SLOW,999,1).ready(KingCrimsonFate::ready),null);
            hand(KingCrimsonEpitaph.SKILL,SkillKeys.H,self(0).free().ready(KingCrimsonEpitaph::ready),null);
            // Kageno: rooted by what he does, but he walks slowly through R's stopped time and E's thrusts
            hand(KagenoManager.SKILLS,SkillKeys.E,kageno(KagenoRules.E,3,16,0,0).legs(.2,KagenoRules.E_PLANT,0),null);
            hand(KagenoManager.SKILLS,SkillKeys.R,kageno(KagenoRules.R,6.2,10,KagenoRules.STOP_RADIUS,90).legs(.5,999,.5),null);
            hand(KagenoManager.SKILLS,SkillKeys.T,kageno(KagenoRules.T,6.4,KagenoRules.T_STRIKE,8.6,40).flags(KagenoRules.T_PRESS,SkillKeys.TAP),
                new Art(Use.STRIKE,0,8,KagenoRules.RUSH_SLASHES[0],KagenoRules.inputEnd(KagenoRules.RUSH)).over(14,0).flags(SkillKeys.HOLD).legs(0,999,0));
            hand(KagenoManager.SKILLS,SkillKeys.Y,kageno(KagenoRules.Y,3.6,10,4,180),null);
            hand(KagenoManager.SKILLS,SkillKeys.H,strike(0,5,GLOW+KagenoRules.H_BURST,GLOW+KagenoRules.inputEnd(KagenoRules.H)).over(KagenoRules.HIGHEST_RADIUS,180).legs(1-dev.sangwoo.celestialfall.combat.CutsceneGlow.SLOW,GLOW,0).ready(p->KagenoManager.ready(p,KagenoRules.H)),null);
            hand(KagenoManager.SKILLS,SkillKeys.G,self(KagenoRules.inputEnd(KagenoRules.G)).legs(0,999,0),null);
            hand(KagenoManager.SKILLS,SkillKeys.Q,self(0).free(),null);
            // X Chara: the knife's (rooted for as long as each holds), and what the hack does
            hand(XCharaAttack.KNIFE,SkillKeys.E,knife(XCharaCombo.CUTTER,3).ready(XCharaAttack::cutterReady),null);
            hand(XCharaAttack.KNIFE,SkillKeys.R,knife(XCharaCombo.JAB,3.4).ready(XCharaAttack::jabReady),null);
            hand(XCharaAttack.KNIFE,SkillKeys.T,knife(XCharaCombo.KNIVES,15).ready(XCharaAttack::knivesReady),null);
            hand(XCharaAttack.KNIFE,SkillKeys.Y,knife(XCharaCombo.SHOT,18).ready(XCharaAttack::shotReady),null);
            hand(XCharaAttack.KNIFE,SkillKeys.G,strike(0,4,dev.sangwoo.celestialfall.xchara.SlamRules.LAND,dev.sangwoo.celestialfall.xchara.SlamRules.END).over(dev.sangwoo.celestialfall.xchara.SlamRules.RADIUS,180).legs(0,dev.sangwoo.celestialfall.xchara.SlamRules.FREE,1).ready(XCharaAttack::slamReady),null);
            hand(XCharaUltimate.CASTS,SkillKeys.E,self(XCharaRules.HEAL_LENGTH).legs(0,XCharaRules.HEAL_HOLD,1).ready(XCharaHeal::ready),null);
            hand(XCharaUltimate.CASTS,SkillKeys.R,mark(1.5,9.5,17,30).legs(0,999,0).ready(XCharaClone::ready),null);
            hand(XCharaUltimate.CASTS,SkillKeys.T,mark(1.5,9.5,15,26).legs(0,999,0).ready(XCharaWeaken::ready),null);
            hand(XCharaUltimate.CASTS,SkillKeys.Y,mark(3,9.5,7,30).legs(0,999,0).ready(XCharaPull::ready),null);
            hand(XCharaUltimate.CASTS,SkillKeys.G,mark(0,XCharaRules.AIM_RANGE,XCharaRules.SHOT_C,XCharaRules.END).legs(0,999,0).ready(XCharaUltimate::ready),null);
            hand(XCharaUltimate.CASTS,SkillKeys.Q,self(0).free(),null);
            hand(XCharaUltimate.CASTS,SkillKeys.Z,self(0).free().ready(dev.sangwoo.celestialfall.xchara.XCharaBlink::ready),null);
            // Lee So-sang: the sweep, tapped or held; her formation and G hold her where they put her
            hand(IsosangAttack.LINE,SkillKeys.E,self(0).free().ready(IsosangAttack::eReady).when(p->!IsosangAttack.charged(p)).line(m->{if(m instanceof IsosangSwings i)i.empower();}),null);
            hand(IsosangAttack.LINE,SkillKeys.R,sweep(SkillKeys.TAP),sweep(SkillKeys.HOLD));
            hand(IsosangAttack.LINE,SkillKeys.G,strike(0,8,GLOW+IsosangRules.G_IMPACT,GLOW+IsosangRules.G_HOLD).legs(1-dev.sangwoo.celestialfall.combat.CutsceneGlow.SLOW,GLOW,0).ready(IsosangAttack::gReady),null);
            hand(IsosangAttack.LINE,SkillKeys.H,strike(0,6,IsosangRules.FORMATION_IMPACT_AT,60).over(6,180).legs(0,999,0).ready(IsosangAttack::hReady),null);
            hand(dev.sangwoo.celestialfall.samurai.SamuraiUltimate.SKILL,SkillKeys.G,strike(0,6,dev.sangwoo.celestialfall.samurai.SamuraiRules.ARRIVE,dev.sangwoo.celestialfall.samurai.SamuraiRules.END).legs(0,999,0).ready(dev.sangwoo.celestialfall.samurai.SamuraiUltimate::ready),null);
        }
        private static Art sever(int flags){return strike(1.5,10.5,StoneFreeRules.SEVER_CONTACT,StoneFreeRules.SEVER_LENGTH).over(StoneFreeRules.SEVER_REACH,0).flags(flags).ready(StoneFreeSever::ready);}
        private static Art kageno(int skill,double far,int contact,double reach,int wide){
            return strike(0,far,contact,KagenoRules.inputEnd(skill)).over(reach,wide).legs(0,999,0).ready(p->KagenoManager.ready(p,skill));
        }
        private static Art knife(int swing,double far){return strike(0,far,XCharaCombo.blowAt(swing,0),XCharaCombo.LENGTH[swing]).legs(0,XCharaCombo.HOLD[swing],1);}
        private static Art sweep(int flags){return strike(0,7.6,IsosangRules.blowAt(IsosangRules.SWEEP,0),IsosangRules.LENGTH[IsosangRules.SWEEP]).over(IsosangRules.SWEEP_REACH,100).flags(flags).legs(0,IsosangRules.HOLD[IsosangRules.SWEEP],1).ready(IsosangAttack::rReady);}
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
    /** (2.240.0) Whether {@code swing} of their line of swings is their basic attack's (some characters' skills run in the same line). */
    static boolean punch(ServerPlayerEntity p,int swing){
        var a=Attacks.of(p);
        return a==StarPlatinumAttack.ENGINE?!StarPlatinumRules.skill(swing):a==XCharaAttack.ENGINE?!XCharaCombo.skill(swing):a!=IsosangAttack.ENGINE||IsosangRules.basic(swing);
    }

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
            case SkillKeys.G->opener(3.7);
            case SkillKeys.H->strike(0,3.1,12,40).over(6,180);
            case SkillKeys.Z,SkillKeys.Q,SkillKeys.P->self(0).free();
            default->strike(0,3.1,10,26);
        });
    }
    private static final Map<Integer,Hand> UNNAMED=new HashMap<>();
    /** (2.240.0) What comes of {@code p}'s key {@code code} in their own hands, by the skill it is now (null: none; what none has named is taken for its concept). */
    static Hand hands(ServerPlayerEntity p,int code){
        var s=code<=0?null:Attacks.skill(p,code);if(s==null)return null;
        var named=Table.HANDS.get(s);if(named!=null&&named.containsKey(code))return named.get(code);
        // (as the minds use it, its first way, but whenever they like)
        var ways=Table.ARTS.get(s);if(ways!=null&&ways.containsKey(code)&&!ways.get(code).isEmpty()){Table.hand(s,code,ways.get(code).get(0).whenever(),null);return Table.HANDS.get(s).get(code);}
        return UNNAMED.computeIfAbsent(code,c->new Hand(concept(c),null));
    }
    /** The names of the classes whose skills and basic attacks are named here (EpitaphKitTest). */
    static List<Object> named(){var out=new ArrayList<Object>(Table.BASICS.keySet());out.addAll(Table.ARTS.keySet());return out;}
}
