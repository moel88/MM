package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.KingCrimsonEntity;
import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
import dev.sangwoo.celestialfall.stand.KingCrimsonStance;
import java.util.List;

/**
 * (2.232.0) How King Crimson's figure ("/botand crimson") is drawn in a frame: summoned just now it comes out as a stand
 * does ({@link CrimsonTimeline}), and floating at rest it does something now and then ({@link CrimsonIdle}, when: {@link
 * StandIdle}'s slots, each figure's by its own id, the first with an act in it beginning START seconds after it came into
 * sight). All of it goes by the figure's own age, as its breath does: held in a time stop, it stands as it stood.
 */
public final class CrimsonFigure {
    /** How long after it comes into sight its first slot begins (seconds). */
    static final double START=3;
    /** For filming (the capture tools' "crimsonidle=…"): every figure does these acts one after the other from DEMO seconds after it came into sight. Null but while filmed. */
    static volatile int[] demo;
    static final double DEMO=2.6;
    private CrimsonFigure(){}
    /** Its clock (seconds): its age. */
    static double seconds(KingCrimsonEntity e,float delta){return (e.age+(double)delta)/20;}
    static KingCrimsonLook look(KingCrimsonEntity e,float delta,KingCrimsonLook into){
        double t=seconds(e,delta);float k=e.blend(delta);
        if(coming(e,t)){CrimsonTimeline.summon((float)t,into);return into;}
        into.only(e.stance());
        if(k<1&&e.previousStance()!=e.stance()){into.weights[e.previousStance()]=1-k;into.weights[e.stance()]=k;}
        if(into.weights[KingCrimsonStance.IDLE]>0)acting(StandIdle.seed(e.getUuid(),4),t,into);
        return into;
    }
    /** Whether it is still coming out (summoned just now, to float at rest). */
    static boolean coming(KingCrimsonEntity e,double t){return e.fresh()&&e.stance()==KingCrimsonStance.IDLE&&t<CrimsonTimeline.SETTLED;}
    /** What it does at rest {@code t} seconds after it came into sight. */
    static void acting(long seed,double t,KingCrimsonLook into){
        if(demo!=null){CrimsonIdle.at(into,t,StandIdle.demo(demo,DEMO,t,CrimsonIdle.LENGTHS),1);return;}
        double at=t-START+first(seed);
        var plan=StandIdle.around(seed,at,CrimsonIdle.SLOT,CrimsonIdle.LENGTHS);
        if(plan.start()>=first(seed))CrimsonIdle.at(into,at,plan,1);
    }
    /** Where the first of its slots with an act in it begins on its slots' clock (seconds): it begins with that one. */
    static double first(long seed){
        long j=0;while(StandIdle.slot(seed,j,CrimsonIdle.SLOT,CrimsonIdle.LENGTHS).act()<0)j++;
        return j*CrimsonIdle.SLOT-StandIdle.phase(seed,CrimsonIdle.SLOT);
    }
    /** (2.234.0) How much brighter its aura burns than at rest (0 to 1): as it bursts into its pose, and at the height of an act. */
    static float flare(KingCrimsonEntity e,float delta,KingCrimsonLook look){
        double t=seconds(e,delta);
        return coming(e,t)?CrimsonTimeline.flare((float)t):look.act<0?0:look.go*CrimsonIdle.flare(look.act,look.into);
    }
    /** (2.234.0) The seconds since it erased time itself, which breaks the clock in its aura ({@link CrimsonIdle#cut}). */
    static float cut(KingCrimsonLook look){return look.act<0?StandAuraLayer.NEVER:CrimsonIdle.cut(look.act,look.into);}
    /** For the capture tools' logs: what a figure does this tick, and how many phantoms the last frame drew. */
    public static String now(KingCrimsonEntity e){
        var l=look(e,0,new KingCrimsonLook());double t=seconds(e,0);
        return String.format(java.util.Locale.ROOT,"%.2f s old%s, %s, phantoms %d",t,coming(e,t)?", coming out":"",l.act<0?"at rest":CrimsonIdle.NAMES[l.act]+String.format(java.util.Locale.ROOT," %.2f s in",l.into),StandPhantoms.drawnLast);
    }
    /** The phantoms of it to draw this frame, each its look and how strong it is ({@code alpha}). */
    static void phantoms(KingCrimsonEntity e,float delta,KingCrimsonLook look,List<KingCrimsonLook> out){
        out.clear();double t=seconds(e,delta);
        if(coming(e,t)){
            float a=CrimsonTimeline.shell((float)t);
            if(a>=.01f){var p=new KingCrimsonLook().only(KingCrimsonStance.SUMMON);p.alpha=a;p.scale=look.scale;out.add(p);}
            return;
        }
        acting(look,1,out);
    }
    /** (2.235.0) Those of the act going on in {@code look} (a figure's, or a stand's beside its user: client/stand/CrimsonPresence), {@code k} of them. */
    static void acting(KingCrimsonLook look,float k,List<KingCrimsonLook> out){
        if(look.act<0||k<=0)return;
        var acts=new java.util.ArrayList<CrimsonIdle.Phantom>();CrimsonIdle.phantoms(look,acts);
        for(var a:acts){var p=new KingCrimsonLook().set(look);p.into=a.into();p.alpha=k*look.alpha*a.alpha();if(p.alpha>=.01f)out.add(p);}
    }
    /** (2.235.0) The shell a stand breaks out of {@code t} seconds after it came out ({@link CrimsonTimeline#shell}); none before or after. */
    static void shell(float t,KingCrimsonLook look,List<KingCrimsonLook> out){
        float a=CrimsonTimeline.shell(t)*look.alpha;if(a<.01f)return;
        var p=new KingCrimsonLook().only(KingCrimsonStance.SUMMON);p.alpha=a;p.scale=look.scale;out.add(p);
    }
}
