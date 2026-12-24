package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
import static dev.sangwoo.celestialfall.stand.KingCrimsonStance.*;

/**
 * King Crimson coming out (2.232.0, user request: "이제 킹크림슨에게 생기를 넣자"), as smooth functions of the seconds since;
 * the times are the other stands' ({@link StandTimeline}). It is there curled up over its fists, fading in and growing to
 * its size, opens into the emperor's pose, its arms flung low and wide and its chest out, quick to gather speed and long to
 * slow down, out of a red shell of itself curled up that stays behind and crumbles, holds it looking down on whoever stands
 * before it, and settles into floating at rest. Its figure comes out so ("/botand crimson"), and (2.235.0) the stand of a
 * user: out of their body to its place beside them; and going back it curls up again and is drawn into them, faster and
 * faster as it fades, as the other stands do.
 */
final class CrimsonTimeline {
    static final float FADE=StandTimeline.FADE,BURST=StandTimeline.BURST,POSED=StandTimeline.POSED,HOLD=1.45f,SETTLED=2.25f;
    /** (2.235.0) Out of its user's body by EMERGE; going back takes GONE; Q again while the last change is under way: the new one takes over in CATCH (seconds). */
    static final float EMERGE=StandTimeline.EMERGE,GONE=StandTimeline.GONE,CATCH=StandTimeline.CATCH;
    /** Its shell ({@link #shell}): when it begins to close over it and when the last of it has crumbled (seconds). */
    static final float SHELL=.1f,CRUMBLED=.78f;
    private CrimsonTimeline(){}
    /** Its look {@code t} seconds after it came out. */
    static KingCrimsonLook summon(float t,KingCrimsonLook into){
        into.only(SUMMON);
        float r=1-StandTimeline.clamp(t/EMERGE);into.out=1-r*r*r;
        into.alpha=StandTimeline.smooth(t/FADE);
        into.scale=.84f+.16f*StandTimeline.overshoot(t/.36f);
        float b=StandTimeline.burst((t-BURST)/(POSED-BURST)),settle=StandTimeline.smooth((t-HOLD)/(SETTLED-HOLD));
        into.weights[SUMMON]=1-b;into.weights[HERO]=b*(1-settle);into.weights[IDLE]=b*settle;
        into.glow=into.alpha*(1+flare(t));
        return into;
    }
    /** (2.235.0) The look {@code t} seconds after it was sent back, from {@code from}, the look it had then: what it did at rest is let go of as it curls up. */
    static KingCrimsonLook dismiss(float t,KingCrimsonLook from,KingCrimsonLook into){
        float u=StandTimeline.clamp(t/GONE),curl=StandTimeline.smooth(t/.22f),fade=1-StandTimeline.smooth((t-.05f)/.25f);
        float out=from.out,alpha=from.alpha,glow=from.glow,scale=from.scale,go=from.go,skill=from.skillGo;
        into.set(from);
        for(int i=0;i<into.weights.length;i++)into.weights[i]=into.weights[i]*(1-curl)+(i==SUMMON?curl:0);
        into.out=out*(1-u*u*u);into.alpha=alpha*fade;into.glow=glow*fade;into.scale=scale*(1-.14f*u*u);into.go=go*(1-curl);into.skillGo=skill*(1-curl);
        for(int i=0;i<into.underGo.length;i++)into.underGo[i]*=1-curl;
        into.lean=into.roll=0;into.still();
        return into;
    }
    /**
     * (2.235.0) The look {@code t} seconds after the last change: brought out ({@code out}) or sent back. {@code from} is the
     * look it had when that change came (null if there was none before it): going back starts from it, and coming out takes
     * over from it within CATCH.
     */
    static KingCrimsonLook at(boolean out,float t,KingCrimsonLook from,KingCrimsonLook into){
        if(!out)return dismiss(t,from==null?REST:from,into);
        summon(t,into);
        if(from!=null&&t<CATCH)into.mix(from,into,StandTimeline.smooth(t/CATCH));
        return into;
    }
    private static final KingCrimsonLook REST=new KingCrimsonLook().only(IDLE);
    static{REST.glow=1;}
    /** Whether a stand sent back {@code t} seconds ago is gone. */
    static boolean gone(float t){return t>=GONE;}
    /** (2.234.0) How much brighter its aura burns (0 to 1): as it bursts into its pose (the other stands': StandTimeline.summon). */
    static float flare(float t){return .9f*StandTimeline.smooth((t-BURST)/.15f)*(1-StandTimeline.smooth((t-.42f)/.4f));}
    /**
     * How much there is of the shell it breaks out of (0 to 1): a red phantom of it curled up, over the whole of it by the
     * time it opens, that stays where it was and crumbles as it comes out of it.
     */
    static float shell(float t){return StandTimeline.smooth((t-SHELL)/(BURST-SHELL))*(1-StandTimeline.smooth((t-BURST-.03f)/(CRUMBLED-BURST-.03f)));}
}
