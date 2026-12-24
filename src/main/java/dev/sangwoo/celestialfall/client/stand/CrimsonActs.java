package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.StandClient;
import dev.sangwoo.celestialfall.client.isosang.IsosangClient;
import dev.sangwoo.celestialfall.client.kageno.KagenoClips;
import dev.sangwoo.celestialfall.client.xchara.HackMode;
import dev.sangwoo.celestialfall.client.xchara.KnifeClient;
import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.isosang.IsosangRules;
import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import dev.sangwoo.celestialfall.stand.KingCrimsonEpitaph;
import dev.sangwoo.celestialfall.stand.GoldExperienceRules;
import dev.sangwoo.celestialfall.stand.KagenoRules;
import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import dev.sangwoo.celestialfall.stand.StandManager;
import dev.sangwoo.celestialfall.stand.StarPlatinumRules;
import dev.sangwoo.celestialfall.stand.StarPlatinumRush;
import dev.sangwoo.celestialfall.stand.StoneFreeRules;
import dev.sangwoo.celestialfall.xchara.XCharaCombo;
import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntUnaryOperator;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * How a double (CrimsonGhost: someone a second ahead of themselves) does what they will do (2.239.0): their own attacks, in
 * their own motions, by the very classes that draw them for the one in the world. Each of those keeps whom it draws by
 * their id; a double has an id of its own, and what it does is put there under it while it is drawn, and taken out again
 * ({@link #put}, {@link #take}): nothing is heard, told or drawn of it otherwise.
 * <p>
 * <b>For a new character or skill</b>: one line in {@link #SKILLS} (or {@link #combo} for a line of punches of its own) and
 * its phantom does it as they do. Without one it goes and turns as they will all the same, and how far the attack reaches
 * and when it lands is marked (CrimsonFuture): CrimsonActsTest names the attacks that have none and says why.
 */
final class CrimsonActs {
    private CrimsonActs(){}

    /** Whose attacks someone has now: a stand's that is out, a sword's, a knife's, or their bare hands'. */
    enum Who{STAR,GOLD,DIAMOND,STONE,CRIMSON,KAGENO,ISOSANG,XCHARA,HANDS}
    static Who of(PlayerEntity p){
        return StandPresence.out(p)?Who.STAR:GoldPresence.out(p)?Who.GOLD:DiamondPresence.out(p)?Who.DIAMOND:StonePresence.out(p)?Who.STONE:CrimsonPresence.out(p)?Who.CRIMSON
            :StandManager.kageno(p)?Who.KAGENO:StandManager.isosang(p)?Who.ISOSANG:StandManager.xChara(p)?Who.XCHARA:Who.HANDS;
    }

    /** Something a double did: at which tick of its own, what (KingCrimsonEpitaph's act; its key or its swing); when its key was let go (MAX: it is held yet). */
    static final class Act {
        final long at;final int act,code,swing,flags;final float yaw;final Vec3d feet;long let=Long.MAX_VALUE;
        final UUID id=UUID.randomUUID();
        Act(long at,int act,int code,int swing,int flags,float yaw,Vec3d feet){this.at=at;this.act=act;this.code=code;this.swing=swing;this.flags=flags;this.yaw=yaw;this.feet=feet;}
        boolean basic(){return act==KingCrimsonEpitaph.BASIC;}
        /** The tick it was begun, or let go. */
        long last(){return let==Long.MAX_VALUE?at:let;}
        int seed(){return (int)(id.getLeastSignificantBits()&0x7fffffff);}
    }

    /** Where an attack's class keeps whom it draws: its private map, by the user's id. (CrimsonActsTest holds every name to the class.) */
    record Kept(String of,String name){}
    static final Kept STAR=new Kept("StandAttack","USERS"),GOLD=new Kept("GoldCombo","USERS"),DIAMOND=new Kept("DiamondCombo","USERS"),STONE=new Kept("StoneCombo","USERS"),CRIMSON=new Kept("CrimsonCombo","USERS"),
        RUSH=new Kept("StandRush","RUSHES"),INHALE=new Kept("StandInhale","INHALES"),OVER=new Kept("GoldPunch","PUNCHES"),LIFE=new Kept("GoldLife","LIVES"),HEAL=new Kept("GoldHeal","HEALS"),
        RETURN=new Kept("DiamondPunch","PUNCHES"),BLOOD=new Kept("DiamondBlood","SPLASHES"),THREAD=new Kept("StonePunch","PUNCHES"),SEVER=new Kept("StoneSever","CASTS"),SEW=new Kept("StoneBody","SEWINGS"),
        HOLE=new Kept("CrimsonPunch","PUNCHES"),HEAVY=new Kept("CrimsonHeavy","HEAVIES"),FORESEEN=new Kept("CrimsonCounter","COUNTERS"),STOP=new Kept("StandTimeStop","STOPS"),TREE=new Kept("GoldTree","TREES"),SMASH=new Kept("DiamondBreak","SMASHES"),
        GOLD_BEAT=new Kept("GoldBeatdown","BEATS"),DIAMOND_BEAT=new Kept("DiamondBeatdown","BEATS"),STONE_BEAT=new Kept("StoneBeatdown","BEATS");
    static final List<Kept> ALL=List.of(STAR,GOLD,DIAMOND,STONE,CRIMSON,RUSH,INHALE,OVER,LIFE,HEAL,RETURN,BLOOD,THREAD,SEVER,SEW,HOLE,HEAVY,FORESEEN,STOP,TREE,SMASH,GOLD_BEAT,DIAMOND_BEAT,STONE_BEAT);
    private static Map<Kept,Map<UUID,Object>> maps;private static boolean failed;
    @SuppressWarnings("unchecked")
    private static Map<UUID,Object> map(Kept k){
        if(maps==null){
            maps=new HashMap<>();
            for(var of:ALL)try{
                var f=Class.forName(CrimsonActs.class.getPackageName()+"."+of.of).getDeclaredField(of.name);f.setAccessible(true);maps.put(of,(Map<UUID,Object>)f.get(null));
            }catch(ReflectiveOperationException|RuntimeException e){failed=true;CelestialFall.LOGGER.error("What will be shows without {}'s motions",of.of,e);}
        }
        return maps.get(k);
    }

    /** The glow before a cutscene skill is cast (ticks): what comes of its key begins as that is over. */
    private static final int GLOW=dev.sangwoo.celestialfall.combat.CutsceneGlow.TICKS;
    /** One skill as it is drawn: where it is kept, how long it is drawn for (ticks; a held one: on past when it is let go), how long after its key it begins, and how one that began {@code ticks} ago by the stands' clock is made. */
    private record Line(Kept kept,int length,boolean held,int after,Make make){}
    private interface Make{Object of(Act a,long received,CrimsonGhost g);}
    private static Line line(Kept kept,int length,Make make){return new Line(kept,length,false,0,make);}
    private static Line held(Kept kept,int on,Make make){return new Line(kept,on,true,0,make);}
    private static Line glows(Kept kept,int length,Make make){return new Line(kept,length,false,GLOW,make);}
    /** A skill of the swords' and the knife's: its number, and its swing's, as their clips know them, and how long after its key it begins. */
    private record Cut(int skill,int combo,int after){}
    /** How long the opening punch of a stand's G is seen (ticks). */
    private static final int BEATS=30;
    /** (A key held down is another skill of some: its line is by this number more.) */
    static final int HELD=100;

    private static final Map<Who,Map<Integer,Line>> SKILLS=new EnumMap<>(Who.class);
    private static final Map<Who,Map<Integer,Cut>> CUTS=new EnumMap<>(Who.class);
    private static void skill(Who who,int code,Line line){SKILLS.computeIfAbsent(who,k->new HashMap<>()).put(code,line);}
    private static void cut(Who who,int code,int skill,int combo){CUTS.computeIfAbsent(who,k->new HashMap<>()).put(code,new Cut(skill,combo,0));}
    private static void glows(Who who,int code,int skill,int combo){CUTS.computeIfAbsent(who,k->new HashMap<>()).put(code,new Cut(skill,combo,GLOW));}
    static {
        // the four stands' rush
        for(var who:new Who[]{Who.STAR,Who.GOLD,Who.DIAMOND,Who.STONE})skill(who,SkillKeys.E,held(RUSH,14,(a,r,g)->{
            var o=new StandRush.Rush(a.at,0,r,a.seed());o.kind=who==Who.STAR?StarPlatinumRush.STAR:who==Who.GOLD?StarPlatinumRush.GOLD:who==Who.DIAMOND?StarPlatinumRush.DIAMOND:StarPlatinumRush.STONE;
            o.aim=g.yaw();o.prevAim=g.prevYaw();o.aimed=true;if(a.let!=Long.MAX_VALUE)o.ended=(a.let-a.at)/20f;return o;
        }));
        // Star Platinum (its heavy punch and its finger are punches of its line: combo)
        skill(Who.STAR,SkillKeys.Y,held(INHALE,12,(a,r,g)->{
            var o=new StandInhale.Inhale(a.at,0,r);o.aim=g.yaw();o.prevAim=g.prevYaw();o.aimed=true;if(a.let!=Long.MAX_VALUE)o.ended=(a.let-a.at)/20f;return o;
        }));
        // (G's opening punch is one of its line too) H, the call that stops time, till it does
        skill(Who.STAR,SkillKeys.H,line(STOP,StarPlatinumRules.TS_WIND,(a,r,g)->new StandTimeStop.Stop(g.id,a.at,0,StandTimeStop.ticks-(g.tick-a.at))));
        // Gold Experience
        skill(Who.GOLD,SkillKeys.R,line(OVER,GoldExperienceRules.OVER_LENGTH,(a,r,g)->new GoldPunch.Punch(a.at,0,r,a.yaw,Float.NaN,a.seed())));
        skill(Who.GOLD,SkillKeys.T,line(LIFE,GoldExperienceRules.FLY_PUNCH_LENGTH,(a,r,g)->new GoldLife.Life(false,a.at,0,r,a.yaw,Float.NaN,a.seed(),net.minecraft.item.ItemStack.EMPTY)));
        skill(Who.GOLD,SkillKeys.Y,line(HEAL,GoldExperienceRules.SELF_LENGTH,(a,r,g)->a.flags!=SkillKeys.HOLD&&g.tick-a.at>=GoldExperienceRules.MEND_LENGTH?null:new GoldHeal.Heal(a.flags==SkillKeys.HOLD,a.at,0,r,a.yaw,Float.NaN,a.seed())));
        skill(Who.GOLD,SkillKeys.G,glows(GOLD_BEAT,BEATS,(a,r,g)->{var o=new GoldBeatdown.Beat(g.id,a.at,0,a.yaw,Float.NaN);o.received=GoldBeatdown.ticks-(g.tick-a.at-GLOW);return o;}));
        skill(Who.GOLD,SkillKeys.H,line(TREE,GoldExperienceRules.TREE_GROWN,(a,r,g)->new GoldTree.Tree(a.at,0,r,a.yaw,ahead(a,GoldExperienceRules.TREE_AHEAD))));
        // Crazy Diamond
        skill(Who.DIAMOND,SkillKeys.R,line(RETURN,CrazyDiamondRules.PUNCH_LENGTH,(a,r,g)->new DiamondPunch.Punch(a.at,0,r,a.yaw,Float.NaN,a.seed())));
        skill(Who.DIAMOND,SkillKeys.T,line(BLOOD,CrazyDiamondRules.SPLASH_LENGTH,(a,r,g)->new DiamondBlood.Splash(a.at,0,r,a.yaw,a.seed())));
        skill(Who.DIAMOND,SkillKeys.G,glows(DIAMOND_BEAT,BEATS,(a,r,g)->{var o=new DiamondBeatdown.Beat(g.id,a.at,0,a.yaw,Float.NaN);o.received=DiamondBeatdown.ticks-(g.tick-a.at-GLOW);return o;}));
        skill(Who.DIAMOND,SkillKeys.H,line(SMASH,CrazyDiamondRules.BREAK_LENGTH,(a,r,g)->new DiamondBreak.Smash(a.at,0,r,a.yaw,ahead(a,CrazyDiamondRules.BREAK_AHEAD),a.seed())));
        // Stone Free (its Y tapped, its body come undone, moves nothing of it; nor does its H, its chest a strip)
        skill(Who.STONE,SkillKeys.R,line(THREAD,StoneFreeRules.PUNCH_LENGTH,(a,r,g)->new StonePunch.Punch(a.at,0,r,a.yaw,Float.NaN,a.seed())));
        skill(Who.STONE,SkillKeys.T,line(SEVER,StoneFreeRules.SEVER_LENGTH,(a,r,g)->new StoneSever.Cast(a.at,0,r,a.yaw,a.flags==SkillKeys.HOLD,Float.NaN,a.seed())));
        skill(Who.STONE,SkillKeys.Y,line(SEW,StoneFreeRules.SEW_LENGTH,(a,r,g)->a.flags==SkillKeys.HOLD?new StoneBody.Sewing(a.at,0,r,a.seed()):null));
        skill(Who.STONE,SkillKeys.G,glows(STONE_BEAT,BEATS,(a,r,g)->{var o=new StoneBeatdown.Beat(g.id,a.at,0,a.yaw,Float.NaN);o.received=StoneBeatdown.ticks-(g.tick-a.at-GLOW);return o;}));
        // King Crimson
        // (2.241.0) its heavy blows, held: the last lands by itself here
        skill(Who.CRIMSON,SkillKeys.E,held(HEAVY,14,(a,r,g)->{
            var o=new CrimsonHeavy.Heavy(a.at,0,r,a.yaw,a.seed());o.apart=true;if(a.let!=Long.MAX_VALUE)o.let=o.heard=(a.let-a.at)/20f;
            if(o.last()==KingCrimsonRules.HEAVY_CUT&&g.tick-a.at>=KingCrimsonRules.heavyAt(KingCrimsonRules.HEAVY_CUT))o.cutAt=CrimsonMoves.lands(KingCrimsonRules.HEAVY_CUT);
            return o;
        }));
        skill(Who.CRIMSON,SkillKeys.R,line(HOLE,KingCrimsonRules.PUNCH_LENGTH,(a,r,g)->new CrimsonPunch.Punch(a.at,0,r,a.yaw,Float.NaN,a.seed())));
        // (2.242.0) and its counter: it foresees as long as it may (that a blow will be caught nobody can say)
        skill(Who.CRIMSON,SkillKeys.T,line(FORESEEN,KingCrimsonRules.COUNTER_WINDOW,(a,r,g)->CrimsonCounter.foreseen(a.at,r,a.seed(),a.feet,a.yaw)));
        // Kageno, X Chara's knife (the hack off), Lee So-sang
        cut(Who.KAGENO,SkillKeys.E,KagenoRules.E,0);cut(Who.KAGENO,SkillKeys.R,KagenoRules.R,0);cut(Who.KAGENO,SkillKeys.T,KagenoRules.T,0);cut(Who.KAGENO,SkillKeys.Y,KagenoRules.Y,0);
        cut(Who.XCHARA,SkillKeys.E,XCharaCombo.SKILL,XCharaCombo.CUTTER);cut(Who.XCHARA,SkillKeys.R,XCharaCombo.SKILL,XCharaCombo.JAB);
        cut(Who.XCHARA,SkillKeys.T,XCharaCombo.SKILL,XCharaCombo.KNIVES);cut(Who.XCHARA,SkillKeys.Y,XCharaCombo.SKILL,XCharaCombo.SHOT);
        cut(Who.ISOSANG,SkillKeys.R,IsosangRules.SKILL,IsosangRules.SWEEP);
        // (in a player's own hands: T held, the cutscene skills after their glow, the slam, the formation)
        cut(Who.KAGENO,SkillKeys.T+HELD,KagenoRules.RUSH,0);glows(Who.KAGENO,SkillKeys.H,KagenoRules.H,0);
        cut(Who.XCHARA,SkillKeys.G,XCharaCombo.SKILL,XCharaCombo.SLAM);
        cut(Who.ISOSANG,SkillKeys.H,IsosangRules.SKILL,IsosangRules.FORMATION);glows(Who.ISOSANG,SkillKeys.G,IsosangRules.SKILL,IsosangRules.ULTIMATE);
    }
    private static Vec3d ahead(Act a,double by){return a.feet.add(Vec3d.fromPolar(0,a.yaw).multiply(by));}
    /** Whether {@code who}'s key {@code code} has a line here (for the test). */
    static boolean named(Who who,int code){
        return SKILLS.containsKey(who)&&SKILLS.get(who).containsKey(code)||CUTS.containsKey(who)&&CUTS.get(who).containsKey(code)||who==Who.STAR&&(code==SkillKeys.R||code==SkillKeys.T||code==SkillKeys.G);
    }

    /** Whether {@code who}'s key {@code code} is held for as long as it strikes (a rush). */
    static boolean held(Who who,int code){var m=SKILLS.get(who);var l=m==null?null:m.get(code);return l!=null&&l.held;}

    /** The line of punches of a stand (oldest first): what its class keeps for one user. */
    private static Object combo(Who who,Iterable<Act> acts,long tick){
        switch(who){
            case STAR->{
                var u=new StandAttack.User();
                for(var a:acts){
                    int n=a.basic()?a.swing:a.act!=KingCrimsonEpitaph.PRESS?0:a.code==SkillKeys.R?StarPlatinumRules.HEAVY:a.code==SkillKeys.T?StarPlatinumRules.FINGER:a.code==SkillKeys.G?StarPlatinumRules.BEATDOWN:0;
                    long at=n==StarPlatinumRules.BEATDOWN?a.at+GLOW:a.at;
                    if(n>0&&n<StarPlatinumRules.LENGTH.length&&tick>=at)u.punches.addLast(new StandAttack.Seen(at,new StandPunch.Punch(n,a.yaw,Float.NaN,Float.NaN),0,StandAttack.ticks-(tick-at)));
                }
                return u.punches.isEmpty()?null:u;
            }
            case GOLD->{
                var u=new GoldCombo.User();for(var a:acts)if(a.basic())u.punches.addLast(new GoldCombo.Punch(a.at,0,StandRush.ticks-(tick-a.at),fists(a.swing),a.yaw,Float.NaN));
                return u.punches.isEmpty()?null:u;
            }
            case DIAMOND->{
                var u=new DiamondCombo.User();for(var a:acts)if(a.basic())u.punches.addLast(new DiamondCombo.Punch(a.at,0,StandRush.ticks-(tick-a.at),fists(a.swing),a.yaw,Float.NaN));
                return u.punches.isEmpty()?null:u;
            }
            case STONE->{
                var u=new StoneCombo.User();for(var a:acts)if(a.basic())u.punches.addLast(new StoneCombo.Punch(a.at,0,StandRush.ticks-(tick-a.at),fists(a.swing),a.yaw,Float.NaN));
                return u.punches.isEmpty()?null:u;
            }
            case CRIMSON->{
                // (2.244.0)
                var u=new CrimsonCombo.User();for(var a:acts)if(a.basic())u.punches.addLast(new CrimsonCombo.Punch(a.at,0,StandRush.ticks-(tick-a.at),fists(a.swing),a.yaw,Float.NaN));
                return u.punches.isEmpty()?null:u;
            }
            default->{return null;}
        }
    }
    private static int fists(int swing){return MathHelper.clamp(swing,1,4);}
    private static Kept line(Who who){return switch(who){case STAR->STAR;case GOLD->GOLD;case DIAMOND->DIAMOND;case STONE->STONE;case CRIMSON->CRIMSON;default->null;};}

    // ───────────────────────────── put, and taken away ─────────────────────────────

    /** What a sword's or a knife's act is drawn as, {@code tick} the double's now (null: nothing of theirs). */
    private static StandClient.Cast cast(CrimsonGhost g,Act a,long tick){
        if(g.who!=Who.KAGENO&&g.who!=Who.ISOSANG&&g.who!=Who.XCHARA)return null;
        // (the hack on, X Chara's keys are its own: their hand does nothing)
        if(g.who==Who.XCHARA&&!a.basic()&&hacked(g))return null;
        int skill,combo;long at=a.at;
        if(a.basic()){skill=g.who==Who.KAGENO?KagenoRules.M1:g.who==Who.ISOSANG?IsosangRules.SKILL:XCharaCombo.SKILL;combo=a.swing;}
        else{var c=cut(g.who,a);if(c==null)return null;skill=c.skill;combo=c.combo;at+=c.after;if(tick<at)return null;}
        Identifier where=g.body.getWorld().getRegistryKey().getValue();
        return new StandClient.Cast(a.id,g.id,where,skill,combo,0,0,StandClient.ticks()-(tick-at),a.feet,a.yaw,List.of());
    }
    private static Cut cut(Who who,Act a){
        var m=a.act==KingCrimsonEpitaph.PRESS?CUTS.get(who):null;if(m==null)return null;
        var held=a.flags==SkillKeys.HOLD?m.get(a.code+HELD):null;return held!=null?held:m.get(a.code);
    }
    private static boolean hacked(CrimsonGhost g){return g.source instanceof PlayerEntity p&&HackMode.on(p);}
    /** A tick of a double's in which an act of it may begin: a swing's motion goes on from the pose it has (KagenoClips.begin). */
    static void begins(CrimsonGhost g){
        Act on=null;for(var a:g.acts){var c=a.basic()?null:cut(g.who,a);if(a.at+(c==null?0:c.after)==g.tick)on=a;}
        var cast=on==null?null:cast(g,on,g.tick);if(cast==null)return;
        var all=List.copyOf(g.acts);g.acts.remove(on);put(g);
        try{KagenoClips.begin(cast);}finally{take(g);g.acts.clear();g.acts.addAll(all);}
    }
    /** Puts what the double does where it is drawn from, as it is at its own tick. */
    static void put(CrimsonGhost g){
        if(failed||g.acts.isEmpty())return;long tick=g.tick;
        // its bare hands' punch
        if(g.who==Who.HANDS&&g.body instanceof PlayerEntity){
            Act last=null;for(var a:g.acts)if(a.basic())last=a;
            boolean on=last!=null&&tick-last.at<20;
            CombatClient.doubled(g.id,on?fists(last.swing):0,on?g.body.getWorld().getTime()-(tick-last.at):-1000);
        }
        for(var a:g.acts){
            var c=cast(g,a,tick);if(c==null)continue;
            (g.who==Who.KAGENO?StandClient.CASTS:g.who==Who.ISOSANG?IsosangClient.SWINGS:KnifeClient.SWINGS).put(a.id,c);
            if(g.who==Who.ISOSANG&&c.combo()==IsosangRules.SWEEP)IsosangClient.SWEEPS.put(a.id,new IsosangClient.Sweep(a.feet,a.yaw,-1));
            if(g.who==Who.XCHARA&&c.combo()==XCharaCombo.SLAM)KnifeClient.doubled(a.id,true);
        }
        var own=line(g.who);if(own!=null&&map(own)!=null){var u=combo(g.who,g.acts,tick);if(u!=null)map(own).put(g.id,u);}
        var skills=SKILLS.get(g.who);if(skills==null)return;
        for(var a:g.acts){
            if(a.act!=KingCrimsonEpitaph.PRESS)continue;
            var l=skills.get(a.code);if(l==null||map(l.kept)==null)continue;
            long at=a.at+l.after,over=l.held?a.let==Long.MAX_VALUE?Long.MAX_VALUE:a.let+l.length:at+l.length;
            if(tick<at||tick>=over)continue;
            var o=l.make.of(a,StandRush.ticks-(tick-at),g);if(o!=null)map(l.kept).put(g.id,o);
        }
    }
    /** Takes it all out again. */
    static void take(CrimsonGhost g){
        if(maps!=null)for(var m:maps.values())m.remove(g.id);
        for(var a:g.acts){
            if(g.who==Who.KAGENO)StandClient.CASTS.remove(a.id);
            else if(g.who==Who.ISOSANG){IsosangClient.SWINGS.remove(a.id);IsosangClient.SWEEPS.remove(a.id);}
            else if(g.who==Who.XCHARA){KnifeClient.SWINGS.remove(a.id);KnifeClient.doubled(a.id,false);}
        }
    }
    /** How long an act is remembered (ticks): the punches before the last one are what it goes on from; and how long one of the long skills, G and H. */
    static final int KEPT=70,LONG=130;
    static void forget(ArrayDeque<Act> acts,long tick){
        while(!acts.isEmpty()){
            var a=acts.peekFirst();if(acts.size()<=5&&tick-a.last()<=(a.act==KingCrimsonEpitaph.PRESS&&(a.code==SkillKeys.G||a.code==SkillKeys.H)?LONG:KEPT))return;
            acts.removeFirst();
        }
    }
    /** For the test: the length of every skill's drawing. */
    static IntUnaryOperator lengths(Who who){return code->{var m=SKILLS.get(who);var l=m==null?null:m.get(code);return l==null?0:l.length;};}
}
