package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
import static dev.sangwoo.celestialfall.stand.KingCrimsonStance.*;

/**
 * King Crimson coming out (2.232.0, user request: "이제 킹크림슨에게 생기를 넣자"), as smooth functions of the seconds since;
 * the times are the other stands' ({@link StandTimeline}). It is there curled up over its fists, fading in and growing to
 * its size, opens into the emperor's pose, its arms flung low and wide and its chest out, quick to gather speed and long to
 * slow down, out of a red shell of itself curled up that stays behind and crumbles, holds it looking down on whoever stands
 * before it, and settles into floating at rest. So far only its figure comes out ("/botand crimson"): the stand of a user will by it
 * too, once the user makes it one.
 */
final class CrimsonTimeline {
    static final float FADE=StandTimeline.FADE,BURST=StandTimeline.BURST,POSED=StandTimeline.POSED,HOLD=1.45f,SETTLED=2.25f;
    /** Its shell ({@link #shell}): when it begins to close over it and when the last of it has crumbled (seconds). */
    static final float SHELL=.1f,CRUMBLED=.78f;
    private CrimsonTimeline(){}
    /** Its look {@code t} seconds after it came out. */
    static KingCrimsonLook summon(float t,KingCrimsonLook into){
        into.only(SUMMON);
        into.alpha=StandTimeline.smooth(t/FADE);
        into.scale=.84f+.16f*StandTimeline.overshoot(t/.36f);
        float b=StandTimeline.burst((t-BURST)/(POSED-BURST)),settle=StandTimeline.smooth((t-HOLD)/(SETTLED-HOLD));
        into.weights[SUMMON]=1-b;into.weights[HERO]=b*(1-settle);into.weights[IDLE]=b*settle;
        return into;
    }
    /** (2.234.0) How much brighter its aura burns (0 to 1): as it bursts into its pose (the other stands': StandTimeline.summon). */
    static float flare(float t){return .9f*StandTimeline.smooth((t-BURST)/.15f)*(1-StandTimeline.smooth((t-.42f)/.4f));}
    /**
     * How much there is of the shell it breaks out of (0 to 1): a red phantom of it curled up, over the whole of it by the
     * time it opens, that stays where it was and crumbles as it comes out of it.
     */
    static float shell(float t){return StandTimeline.smooth((t-SHELL)/(BURST-SHELL))*(1-StandTimeline.smooth((t-BURST-.03f)/(CRUMBLED-BURST-.03f)));}
}
