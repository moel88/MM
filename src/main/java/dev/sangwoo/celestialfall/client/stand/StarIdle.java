package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.StarPlatinumLook;
import static dev.sangwoo.celestialfall.client.stand.StandIdle.clamp;
import static dev.sangwoo.celestialfall.client.stand.StandIdle.keys;
import static dev.sangwoo.celestialfall.client.stand.StandIdle.smooth;
import static dev.sangwoo.celestialfall.client.stand.StandIdle.unit;
import static dev.sangwoo.celestialfall.client.stand.StandIdle.within;
import static dev.sangwoo.celestialfall.stand.StarPlatinumStance.GUARD;
import static dev.sangwoo.celestialfall.stand.StarPlatinumStance.IDLE_CROSS;
import static dev.sangwoo.celestialfall.stand.StarPlatinumStance.IDLE_POINT;
import static dev.sangwoo.celestialfall.stand.StarPlatinumStance.PUNCH_L;
import static dev.sangwoo.celestialfall.stand.StarPlatinumStance.PUNCH_R;
import static dev.sangwoo.celestialfall.stand.StarPlatinumStance.WIND_L;
import static dev.sangwoo.celestialfall.stand.StarPlatinumStance.WIND_R;

/**
 * (2.166.0) What Star Platinum does now and then floating at rest beside a still user, and its face (user request:
 * "가만히 있을띠 다양한 애니미이션 넣자 너가 어울리게 넣고 스타플래티나는 표정이나 그런거"); its own look's body alone (user
 * request: "스킨들은 애니메이션 넣지마"). {@link StandIdle} says when; these are what:
 * <ul>
 * <li>CROSS: it folds its arms before its chest and bows its head a little, its eyes narrowed; halfway it glances aside
 * to its user and back (5.2 s).</li>
 * <li>POINT: it throws its right arm out straight before it and points down it with its first two fingers, glaring
 * along its arm (3.6 s).</li>
 * <li>SHADOW: it shadowboxes beside its user, half thrown: a left jab, a right cross and a jab again (2.8 s).</li>
 * <li>SCAN: it looks slowly round to its left and its right and back, its head turning first, its neck and then its
 * chest a moment after it, its eyes narrowed (4.2 s).</li>
 * <li>STRETCH: it rolls its neck one way and the other, its chest arched back, its eyes shut (2.7 s).</li>
 * </ul>
 * Its face: it blinks now and then (once in each four and a half seconds or so, now and then twice), narrows its eyes as
 * it folds its arms, points and looks round, and shuts them as it stretches: its upper eyelids (bones of their own,
 * tools/stand/make_star_platinum.py) come down over its eyes as far as the look's {@code lid} says. Not through its
 * skills (StandPresence takes it all down as a skill comes on). Every value is a smooth function of the clock; a punch
 * snaps out as punches do.
 */
final class StarIdle {
    /** Its slots (seconds: StandIdle). */
    static final double SLOT=10;
    static final int CROSS=0,POINT=1,SHADOW=2,SCAN=3,STRETCH=4;
    /** How long each act lasts (seconds). */
    static final float[] LENGTHS={5.2f,3.6f,2.8f,4.2f,2.7f};
    static final String[] NAMES={"cross","point","shadow","scan","stretch"};
    /** Its blinks: one in each BLINKS seconds, somewhere in the first 3.6 of it, a share of them TWICE, the second AGAIN after. */
    static final double BLINKS=4.4,TWICE=.18,AGAIN=.28;
    /** A blink: shut in CLOSE seconds, held shut HOLD, open in OPEN. */
    static final float CLOSE=.055f,HOLD=.035f,OPEN=.11f;
    /** How far its eyes narrow (its eyelids down) as it folds its arms, points, shadowboxes and looks round. */
    static final float GLARE_CROSS=.4f,GLARE_POINT=.45f,GLARE_SHADOW=.25f,GLARE_SCAN=.28f;
    /** Its shadowboxing: through these stances at these times (seconds), each punch thrown SHADOW_AMOUNT of the way from its guard. */
    static final float[] SHADOW_T={0,.42f,.52f,.62f,.86f,.98f,1.1f,1.4f,1.52f,1.62f,1.9f};
    static final int[] SHADOW_S={GUARD,GUARD,WIND_L,PUNCH_L,GUARD,WIND_R,PUNCH_R,GUARD,WIND_L,PUNCH_L,GUARD};
    static final float SHADOW_AMOUNT=.7f;
    private StarIdle(){}

    /**
     * Its look at rest at {@code t} seconds on its clock: {@code plan} (StandIdle: the act going on, or the next) done
     * as far as its user lets it ({@code go}), and its blinks (as far as it is out of its user).
     */
    static void at(StarPlatinumLook look,long seed,double t,StandIdle.Plan plan,float go){
        if(plan!=null&&plan.on(t))act(look,plan.act(),(float)(t-plan.start()),go);
        look.lid=Math.max(look.lid,blink(seed,t)*clamp(look.out));
    }

    /** Act {@code act} at {@code u} seconds into it, let be {@code go} of the way (0 to 1), on top of the look at rest. */
    static void act(StarPlatinumLook look,int act,float u,float go){
        switch(act){
            case CROSS->{
                float w=go*within(u,.55f,LENGTHS[CROSS],.6f);
                layer(look,IDLE_CROSS,w);
                look.headRoll+=2.5f*w;
                // a glance aside to its user (on its left) and back
                look.headYaw-=9f*w*keys(u,0,0,1.4f,0,2.2f,1,3.3f,1,4.1f,0);
                look.lid=Math.max(look.lid,GLARE_CROSS*w);
            }
            case POINT->{
                float w=go*within(u,.55f,LENGTHS[POINT],.6f);
                layer(look,IDLE_POINT,w);
                // its two fingers out once its arm is there, in again before it comes back
                look.fingerOpen=Math.max(look.fingerOpen,go*smooth((u-.28f)/.3f)*(1-smooth((u-2.95f)/.3f)));
                look.headPitch-=3*w;
                look.lid=Math.max(look.lid,GLARE_POINT*w);
            }
            case SHADOW->shadow(look,u,go);
            case SCAN->{
                float w=go*within(u,.4f,LENGTHS[SCAN],.5f);
                // its head first, its neck and then its chest after it, each a moment behind
                look.headYaw+=.4f*go*scan(u);look.neckYaw+=.35f*go*scan(u-LAG);look.chestYaw+=.25f*go*scan(u-2*LAG);
                look.headPitch-=3*w;
                look.lid=Math.max(look.lid,GLARE_SCAN*w);
            }
            case STRETCH->{
                float r=go*keys(u,0,0,.3f,0,.75f,-20,.95f,-20,1.5f,18,1.7f,18,2.2f,0);
                look.headRoll+=r;
                float arch=go*within(u,.5f,2.15f,.5f);
                look.chestPitch-=8*arch;look.headPitch-=6*arch;
                look.lid=Math.max(look.lid,go*within(u-.3f,.25f,1.65f,.3f));
            }
            default->{}
        }
    }

    /** How far round it looks {@code u} seconds into looking round (degrees, its head, neck and chest together; to its left first). */
    static float scan(float u){return keys(u,0,0,.25f,0,.85f,-38,1.6f,-38,2.45f,38,3.25f,38,3.95f,0);}
    /** How long its neck, and then its chest, turn after its head as it looks round (seconds). */
    static final float LAG=.08f;
    /** Its act's own stances, wholly this one ({@code actWeights}), turning its stance at rest {@code w} of the way. */
    static void layer(StarPlatinumLook look,int stance,float w){java.util.Arrays.fill(look.actWeights,0);look.actWeights[stance]=1;look.act=w;}
    /**
     * Its shadowboxing {@code u} seconds in: up into its guard, from one stance to the next (a punch thrown SHADOW_AMOUNT
     * of the way from the guard, quick to gather speed and snapping out), and back down to rest, all in its act's stances
     * (the fighting stances weighed together, close to each other, turning its stance at rest).
     */
    static void shadow(StarPlatinumLook look,float u,float go){
        float a=go*within(u,.35f,LENGTHS[SHADOW],.6f);
        if(a<=0)return;
        int i=0;while(i+1<SHADOW_T.length&&u>=SHADOW_T[i+1])i++;
        int from=SHADOW_S[i],to=i+1<SHADOW_S.length?SHADOW_S[i+1]:from;
        float k=i+1<SHADOW_T.length?clamp((u-SHADOW_T[i])/(SHADOW_T[i+1]-SHADOW_T[i])):1;
        k=to==PUNCH_L||to==PUNCH_R?(float)Math.pow(k,1.6):smooth(k);
        java.util.Arrays.fill(look.actWeights,0);
        look.actWeights[GUARD]+=1-SHADOW_AMOUNT;look.actWeights[from]+=SHADOW_AMOUNT*(1-k);look.actWeights[to]+=SHADOW_AMOUNT*k;
        look.act=a;
        look.lid=Math.max(look.lid,GLARE_SHADOW*a);
    }

    /** How far shut its eyes are in a blink at {@code t} seconds on its clock (0 to 1). */
    static float blink(long seed,double t){
        long j=(long)Math.floor(t/BLINKS);
        double at=j*BLINKS+.4+3.2*unit(seed,j,11);
        float b=once(t-at);
        if(unit(seed,j,12)<TWICE)b=Math.max(b,once(t-at-AGAIN));
        return b;
    }
    /** One blink {@code u} seconds after it began. */
    static float once(double u){
        if(u<0||u>=CLOSE+HOLD+OPEN)return 0;
        if(u<CLOSE)return smooth(u/CLOSE);
        if(u<CLOSE+HOLD)return 1;
        return 1-smooth((u-CLOSE-HOLD)/OPEN);
    }
}
