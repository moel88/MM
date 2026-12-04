package dev.sangwoo.celestialfall.client.stand;

import static org.junit.jupiter.api.Assertions.*;

import dev.sangwoo.celestialfall.stand.GoldExperienceLook;
import dev.sangwoo.celestialfall.stand.GoldExperienceStance;
import org.junit.jupiter.api.Test;

/** (2.166.0) What Gold Experience does at rest (GoldIdle) and the flower in its palm (GoldIdleFx): smooth, whole, begun and ended at rest. */
class GoldIdleTest {
    static GoldExperienceLook rest(){var l=new GoldExperienceLook();GoldTimeline.summon(5,l);return l;}
    static GoldExperienceLook at(int act,float u,float go){var l=rest();GoldIdle.act(l,act,u,go);return l;}
    static float sum(GoldExperienceLook l){float s=0;for(float w:l.weights)s+=w;return s;}

    /** Each act begins and ends as it floats at rest. */
    @Test void eachActBeginsAndEndsAtRest(){
        var still=rest();
        for(int a=0;a<GoldIdle.LENGTHS.length;a++)for(float u:new float[]{0,GoldIdle.LENGTHS[a]}){
            var l=at(a,u,1);
            for(int i=0;i<l.weights.length;i++)assertEquals(still.weights[i],l.weights[i],1e-4,GoldIdle.NAMES[a]+" at "+u+": stance "+i);
            assertEquals(0,l.headYaw,1e-3);assertEquals(0,l.headPitch,1e-3);assertEquals(0,l.headRoll,1e-3);assertEquals(0,l.neckYaw,1e-3);assertEquals(0,l.chestYaw,1e-3);
            assertEquals(still.glow,l.glow,1e-3);assertEquals(0,l.act,1e-4,GoldIdle.NAMES[a]+": its act's layer off at "+u);
        }
    }
    /** Its stances always make one whole; nothing jumps between two frames at 60 fps. */
    @Test void nothingJumpsInAFrame(){
        for(int a=0;a<GoldIdle.LENGTHS.length;a++){
            GoldExperienceLook last=null;
            for(int f=0;f<=Math.round(GoldIdle.LENGTHS[a]*60);f++){
                float u=f/60f;var l=at(a,u,1);
                assertEquals(1,sum(l),1e-4,GoldIdle.NAMES[a]+": stances at "+u);
                if(last!=null){
                    for(int i=0;i<l.weights.length;i++)assertTrue(Math.abs(l.weights[i]-last.weights[i])<.06f,GoldIdle.NAMES[a]+": stance "+i+" jumps at "+u);
                    assertTrue(Math.abs(l.headYaw-last.headYaw)<2.5f&&Math.abs(l.headRoll-last.headRoll)<2f&&Math.abs(l.headPitch-last.headPitch)<1f,GoldIdle.NAMES[a]+": head jumps at "+u);
                    assertTrue(Math.abs(l.glow-last.glow)<.03f,GoldIdle.NAMES[a]+": its aura jumps at "+u);
                    assertTrue(Math.abs(l.act-last.act)<.06f,GoldIdle.NAMES[a]+": its act's layer jumps at "+u);
                }
                last=l;
            }
        }
    }
    /** Its bones, posed by its own stances (its own look: the skins do none of it), turn a little in a frame. */
    @Test void itsBonesTurnSmoothly(){
        var poses=new GoldExperiencePoses(GoldSkin.ORIGINAL);
        String[] bones={"right_arm","left_arm","right_forearm","left_forearm","right_hand","head","neck","chest","torso","hips","right_leg","left_shin","root"};
        for(int a=0;a<GoldIdle.LENGTHS.length;a++){
            float most=0;String where="";
            for(String bone:bones){
                float[] p=new float[6],last=new float[6];
                for(int f=0;f<=Math.round(GoldIdle.LENGTHS[a]*60);f++){
                    var l=at(a,f/60f,1);poses.blend(bone,l,10,p);GoldIdle.add(bone,l,p);
                    if(f>0)for(int i=0;i<3;i++){float d=Math.abs(p[i]-last[i]);if(d>most){most=d;where=bone+" at "+f/60f;}}
                    System.arraycopy(p,0,last,0,6);
                }
            }
            assertTrue(most<5,GoldIdle.NAMES[a]+": "+where+" turns "+most+" degrees in a frame");
        }
    }
    static final String[] TAKEN={"right_arm","left_arm","right_forearm","left_forearm","right_hand","head","chest","torso","hips","right_leg","left_shin"};
    static final int[] SKILLS={GoldExperienceStance.GUARD,GoldExperienceStance.RUSH_L,GoldExperienceStance.RUSH_R_HI,GoldExperienceStance.OVER_WIND,GoldExperienceStance.OVER_PUNCH,
        GoldExperienceStance.MEND,GoldExperienceStance.GROUND,GoldExperienceStance.JAB_WIND,GoldExperienceStance.CROSS_WIND,GoldExperienceStance.FINISH_WIND};
    /** How far (degrees) a bone of its own look turns from one pose to another: the angle between the two whole turns, its own turn in the model included. */
    static float turn(String bone,float[] a,float[] b){
        var rest=GoldExperiencePoses.rests(GoldSkin.ORIGINAL).getOrDefault(bone,new float[6]);
        double[] qa=StarPlatinumPoses.quat(rest[0]+a[0],rest[1]+a[1],rest[2]+a[2],new double[4]),qb=StarPlatinumPoses.quat(rest[0]+b[0],rest[1]+b[1],rest[2]+b[2],new double[4]);
        return (float)Math.toDegrees(2*Math.acos(Math.min(1,Math.abs(qa[0]*qb[0]+qa[1]*qb[1]+qa[2]*qb[2]+qa[3]*qb[3]))));
    }
    /**
     * Act {@code a} begun {@code into} of the way through, a skill's stance {@code skill} taking the stand's place as
     * {@code engage} says (its skills weigh their stances in so, GoldRush and the rest) and its user letting the act go in
     * a quarter of a second, laid on as GoldPresence lays them (what it did at rest calmed, its act held: StandIdle.Hold):
     * the bone's pose frame by frame at 60 fps from six frames at rest before.
     */
    static float[][] takeover(GoldExperiencePoses poses,int a,float into,int skill,String bone,java.util.function.DoubleUnaryOperator engage,int frames){
        var hold=new StandIdle.Hold(GoldExperienceStance.NAMES.size());float start=GoldIdle.LENGTHS[a]*into;
        float[][] out=new float[frames+7][];
        for(int f=-6;f<=frames;f++){
            float s=f/60f,e=f<=0?0:(float)engage.applyAsDouble(s),go=f<=0?1:StandIdle.smooth(1-s/.25f);
            var l=at(a,start+s,go);
            for(int i=0;i<l.weights.length;i++)l.weights[i]=l.weights[i]*(1-e)+(i==skill?e:0);
            l.calm(1-e);l.act=hold.keep(l.actWeights,l.act,1-l.weights[GoldExperienceStance.IDLE],s);
            float[] p=new float[6];poses.blend(bone,l,10,p);GoldIdle.add(bone,l,p);out[f+6]=p;
        }
        return out;
    }
    /** A skill coming on in the middle of an act: no bone flips in a frame, and it turns from the act's pose about straight to the skill's. */
    @Test void aSkillTakesOverFromAnActWithoutAFlip(){
        var poses=new GoldExperiencePoses(GoldSkin.ORIGINAL);
        for(int a=0;a<GoldIdle.LENGTHS.length;a++)for(float into:new float[]{.12f,.45f,.85f})for(int skill:SKILLS)for(String bone:TAKEN){
            float[][] ps=takeover(poses,a,into,skill,bone,s->StandIdle.smooth(s/.18f),40);
            String what=GoldIdle.NAMES[a]+" "+into+" in, into "+GoldExperienceStance.NAMES.get(skill)+": "+bone;
            float way=0;
            for(int f=1;f<ps.length;f++){float t=turn(bone,ps[f-1],ps[f]);assertTrue(t<30,what+" flips at frame "+(f-6));if(f>6)way+=t;}
            assertTrue(way<turn(bone,ps[6],ps[ps.length-1])+10,what+": the way round "+way);
        }
    }
    /** A skill that comes half on and goes back, and the stand sent back into its user in the middle of an act: no bone flips in a frame. */
    @Test void halfOnAndSentBackNothingFlips(){
        var poses=new GoldExperiencePoses(GoldSkin.ORIGINAL);
        for(int a=0;a<GoldIdle.LENGTHS.length;a++)for(float into:new float[]{.12f,.45f,.85f})for(String bone:TAKEN){
            for(int skill:SKILLS){
                float[][] ps=takeover(poses,a,into,skill,bone,s->s<.09?.5*StandIdle.smooth(s/.09):.5*(1-StandIdle.smooth((s-.09)/.2)),60);
                for(int f=1;f<ps.length;f++)assertTrue(turn(bone,ps[f-1],ps[f])<30,GoldIdle.NAMES[a]+" into "+GoldExperienceStance.NAMES.get(skill)+" half on: "+bone+" flips at frame "+(f-6));
            }
            var hold=new StandIdle.Hold(GoldExperienceStance.NAMES.size());float start=GoldIdle.LENGTHS[a]*into;
            var from=at(a,start,1);float[] p=new float[6],last=new float[6];
            for(int f=-6;f<=30;f++){
                float s=f/60f;var l=f<=0?at(a,start+s,1):GoldTimeline.dismiss(s,from,new GoldExperienceLook());
                l.act=hold.keep(l.actWeights,l.act,1-l.weights[GoldExperienceStance.IDLE],s);
                java.util.Arrays.fill(p,0);poses.blend(bone,l,10,p);GoldIdle.add(bone,l,p);
                if(f>-6)assertTrue(turn(bone,last,p)<30,GoldIdle.NAMES[a]+" sent back: "+bone+" flips at frame "+f);
                System.arraycopy(p,0,last,0,6);
            }
        }
    }
    /** It looks round at its user on its left, and back. */
    @Test void itLooksRoundAtItsUser(){
        var l=at(GoldIdle.LOOK,1.8f,1);
        assertEquals(GoldIdle.GLANCE,l.headYaw+l.neckYaw+l.chestYaw,1e-3);assertTrue(l.headYaw<-25,"its head round to its left");
        assertEquals(0,at(GoldIdle.LOOK,3.5f,1).headYaw,1e-3);
    }
    /** The flower in its palm: none before the mote comes or once it has gone up, which is before the hand is lowered; it grows and opens smoothly. */
    @Test void theFlowerComesAndGoesWhileTheHandIsHeldOut(){
        assertEquals(0,GoldIdleFx.shown(GoldIdleFx.MOTE-.06f),0);assertEquals(0,GoldIdleFx.shown(GoldIdleFx.GONE),1e-6);
        assertTrue(GoldIdleFx.GONE<GoldIdle.LENGTHS[GoldIdle.PALM]-.6f+1e-4f,"gone before the hand begins to come down");
        float palmUp=StandIdle.within(GoldIdleFx.MOTE,.7f,GoldIdle.LENGTHS[GoldIdle.PALM],.6f);
        assertEquals(1,palmUp,1e-3,"the hand is held out by the time the mote comes");
        float last=0,lastOpen=0;
        for(float u=0;u<GoldIdle.LENGTHS[GoldIdle.PALM];u+=1/60f){
            float g=GoldIdleFx.grown(u),o=GoldIdleFx.open(u);
            assertTrue(g>=last-1e-6&&g-last<.1f,"it grows without a jump at "+u);assertTrue(o>=lastOpen-1e-6&&o-lastOpen<.1f,"it opens without a jump at "+u);
            last=g;lastOpen=o;
        }
        assertEquals(1,GoldIdleFx.grown(GoldIdleFx.OPEN_FROM),1e-3,"grown before it opens");assertEquals(1,GoldIdleFx.open(GoldIdleFx.OPEN),1e-3);
    }
    /** The acts' stances are its own look's: the skins' poses files have none of them. */
    @Test void theActsAreItsOwnLooksAlone(){
        for(String s:GoldExperienceStance.ORIGINAL_ONLY){
            assertTrue(GoldExperiencePoses.stances(GoldSkin.ORIGINAL).get(GoldExperienceStance.NAMES.indexOf(s)).size()>5,s+" in its own look's stances");
            for(var skin:GoldSkin.values())if(skin!=GoldSkin.ORIGINAL)assertTrue(GoldExperiencePoses.stances(skin).get(GoldExperienceStance.NAMES.indexOf(s)).isEmpty(),skin+" has no "+s);
        }
    }
}
