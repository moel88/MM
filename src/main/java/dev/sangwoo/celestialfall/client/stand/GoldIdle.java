package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.GoldExperienceLook;
import dev.sangwoo.celestialfall.stand.GoldExperienceStance;
import static dev.sangwoo.celestialfall.client.stand.StandIdle.keys;
import static dev.sangwoo.celestialfall.client.stand.StandIdle.smooth;
import static dev.sangwoo.celestialfall.client.stand.StandIdle.within;

/**
 * (2.166.0) What Gold Experience does now and then floating at rest beside a still user (user request: "가만히 있을띠
 * 다양한 애니미이션 넣자 ... 골익도 너가 알아서 잘테니까"); its own look's body alone (user request: "스킨들은 애니메이션
 * 넣지마"). It never shuts its eyes (user request: "골익은 눈 감지말고"). {@link StandIdle} says when; these are what:
 * <ul>
 * <li>HERO: it strikes the pose of the picture the user sent (its left hand on its hip, its legs crossed), its golden
 * aura flaring a little as it does (4.6 s).</li>
 * <li>HIPS: its fists on its hips, elbows out wide, its chest out and its head up, proud (5 s).</li>
 * <li>PALM: it holds its right hand out open to its right and before it at its shoulders' height (away from its user:
 * seen past its shoulder from behind them), turns to it and looks into the palm, where a mote of gold comes down, a
 * shoot grows, opens into a little golden flower and goes again in motes of light ({@link GoldIdleFx}: it gives life),
 * its left fist on its hip; and it lowers its hand (5.2 s).</li>
 * <li>LOOK: it turns to look at its user (on its left, a little before it), its head first and its neck and chest a
 * moment after, holds their look a moment and turns back (3.8 s).</li>
 * <li>TILT: it tilts its head, curious (2.8 s).</li>
 * </ul>
 * Every value is a smooth function of the clock.
 */
final class GoldIdle {
    /** Its slots (seconds: StandIdle). */
    static final double SLOT=11;
    static final int HERO=0,HIPS=1,PALM=2,LOOK=3,TILT=4;
    /** How long each act lasts (seconds). */
    static final float[] LENGTHS={4.6f,5f,5.2f,3.8f,2.8f};
    static final String[] NAMES={"hero","hips","palm","look","tilt"};
    /** How far round it turns to look at its user (degrees: to its left), and how far down. */
    static final float GLANCE=-58,GLANCE_DOWN=6;
    private GoldIdle(){}

    /** Its look at rest at {@code t} seconds on its clock: {@code plan} (StandIdle) done as far as its user lets it ({@code go}). */
    static void at(GoldExperienceLook look,double t,StandIdle.Plan plan,float go){
        if(plan!=null&&plan.on(t))act(look,plan.act(),(float)(t-plan.start()),go);
    }

    /** Act {@code act} at {@code u} seconds into it, let be {@code go} of the way (0 to 1), on top of the look at rest. */
    static void act(GoldExperienceLook look,int act,float u,float go){
        switch(act){
            case HERO->{
                float w=go*within(u,.7f,LENGTHS[HERO],.8f);
                layer(look,GoldExperienceStance.HERO,w);
                // its aura flares a little as it strikes the pose
                float flare=smooth((u-.35f)/.25f)*(1-smooth((u-.9f)/.7f));
                look.glow=Math.max(look.glow,look.glow*(1+.25f*go*flare));
            }
            case HIPS->layer(look,GoldExperienceStance.IDLE_HIPS,go*within(u,.6f,LENGTHS[HIPS],.7f));
            case PALM->layer(look,GoldExperienceStance.IDLE_PALM,go*within(u,.7f,LENGTHS[PALM],.6f));
            case LOOK->{
                // its head first, its neck and then its chest a moment after it
                float y=go*glance(u);
                look.headYaw+=.55f*y;look.neckYaw+=.3f*go*glance(u-LAG);look.chestYaw+=.15f*go*glance(u-2*LAG);
                look.headPitch+=GLANCE_DOWN*y/GLANCE;
            }
            case TILT->{
                float r=go*keys(u,0,0,.4f,0,.9f,14,1.9f,14,2.5f,0);
                look.headRoll+=r;look.headYaw+=r*10/14f;
            }
            default->{}
        }
    }

    /** How far round it looks at its user {@code u} seconds into it (degrees, its head, neck and chest together). */
    static float glance(float u){return keys(u,0,0,.35f,0,1f,GLANCE,2.6f,GLANCE,3.4f,0);}
    /** How long its neck, and then its chest, turn after its head as it looks round (seconds). */
    static final float LAG=.08f;
    /** Its act's own stances, wholly this one ({@code actWeights}), turning its stance at rest {@code w} of the way. */
    static void layer(GoldExperienceLook look,int stance,float w){java.util.Arrays.fill(look.actWeights,0);look.actWeights[stance]=1;look.act=w;}
    /**
     * Adds to a bone's pose (turn x, y, z in degrees as Blockbench writes them) its head's, neck's and chest's turns at
     * rest in {@code look} (GoldExperienceModel, after its stance, its own movement and what trails on it).
     */
    static void add(String bone,GoldExperienceLook look,float[] p){
        switch(bone){
            case "head"->{p[0]+=look.headPitch;p[1]+=look.headYaw;p[2]+=look.headRoll;}
            case "neck"->p[1]+=look.neckYaw;
            case "chest"->{p[0]+=look.chestPitch;p[1]+=look.chestYaw;}
            default->{}
        }
    }
}
