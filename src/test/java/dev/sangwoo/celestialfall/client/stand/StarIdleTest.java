package dev.sangwoo.celestialfall.client.stand;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import dev.sangwoo.celestialfall.stand.StarPlatinumLook;
import dev.sangwoo.celestialfall.stand.StarPlatinumStance;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** (2.166.0) What Star Platinum does at rest and its face (StarIdle): smooth, whole, and begun and ended at rest. */
class StarIdleTest {
    static StarPlatinumLook rest(){var l=new StarPlatinumLook();StandTimeline.summon(5,l);return l;}
    static StarPlatinumLook at(int act,float u,float go){var l=rest();StarIdle.act(l,act,u,go);return l;}
    static float sum(StarPlatinumLook l){float s=0;for(int i=0;i<l.weights.length;i++)s+=l.share(i);return s;}

    /** Each act begins and ends as it floats at rest: nothing of it there at its first moment or its last. */
    @Test void eachActBeginsAndEndsAtRest(){
        var still=rest();
        for(int a=0;a<StarIdle.LENGTHS.length;a++)for(float u:new float[]{0,StarIdle.LENGTHS[a]}){
            var l=at(a,u,1);
            for(int i=0;i<l.weights.length;i++)assertEquals(still.weights[i],l.share(i),1e-4,StarIdle.NAMES[a]+" at "+u+": stance "+i);
            assertEquals(0,l.headYaw,1e-3);assertEquals(0,l.headPitch,1e-3);assertEquals(0,l.headRoll,1e-3);assertEquals(0,l.neckYaw,1e-3);
            assertEquals(0,l.chestYaw,1e-3);assertEquals(0,l.chestPitch,1e-3);assertEquals(0,l.lid,1e-3);assertEquals(0,l.fingerOpen,1e-3);
            assertEquals(0,l.act,1e-4,StarIdle.NAMES[a]+": its act's layer off at "+u);
        }
    }
    /** Not let be ({@code go} 0), an act does nothing. */
    @Test void notLetItDoesNothing(){
        var still=rest();
        for(int a=0;a<StarIdle.LENGTHS.length;a++)for(float u=0;u<StarIdle.LENGTHS[a];u+=.1f){
            var l=at(a,u,0);
            for(int i=0;i<l.weights.length;i++)assertEquals(still.weights[i],l.share(i),1e-6);
            assertEquals(0,l.headYaw+l.headPitch+l.headRoll+l.neckYaw+l.chestYaw+l.chestPitch+l.lid+l.fingerOpen+l.act,1e-6);
        }
    }
    /** Its stances always make one whole; nothing jumps between two frames at 60 fps (but a shadowboxing punch snapping out, a little more). */
    @Test void nothingJumpsInAFrame(){
        for(int a=0;a<StarIdle.LENGTHS.length;a++){
            StarPlatinumLook last=null;
            for(int f=0;f<=Math.round(StarIdle.LENGTHS[a]*60);f++){
                float u=f/60f;var l=at(a,u,1);
                assertEquals(1,sum(l),1e-4,StarIdle.NAMES[a]+": stances at "+u);
                assertTrue(l.lid>=0&&l.lid<=1);
                if(last!=null){
                    for(int i=0;i<l.weights.length;i++){
                        assertTrue(Math.abs(l.share(i)-last.share(i))<.2f,StarIdle.NAMES[a]+": stance "+i+" jumps at "+u);
                        assertTrue(Math.abs(l.act*l.actWeights[i]-last.act*last.actWeights[i])<.2f,StarIdle.NAMES[a]+": its act's stance "+i+" jumps at "+u);
                    }
                    assertTrue(Math.abs(l.act-last.act)<.1f,StarIdle.NAMES[a]+": its act's layer jumps at "+u);
                    assertTrue(Math.abs(l.headYaw-last.headYaw)<2.5f&&Math.abs(l.headRoll-last.headRoll)<2.5f&&Math.abs(l.headPitch-last.headPitch)<2f,StarIdle.NAMES[a]+": head jumps at "+u);
                    assertTrue(Math.abs(l.chestYaw-last.chestYaw)<2f&&Math.abs(l.neckYaw-last.neckYaw)<2f&&Math.abs(l.chestPitch-last.chestPitch)<2f,StarIdle.NAMES[a]+": chest jumps at "+u);
                    assertTrue(Math.abs(l.lid-last.lid)<.12f,StarIdle.NAMES[a]+": eyelids jump at "+u);
                    assertTrue(Math.abs(l.fingerOpen-last.fingerOpen)<.1f,StarIdle.NAMES[a]+": fingers jump at "+u);
                }
                last=l;
            }
        }
    }
    /** Its bones, posed by its own stances, turn no further in a frame than the act's pace allows. */
    @Test void itsBonesTurnSmoothly(){
        var poses=new StarPlatinumPoses();
        String[] bones={"right_arm","left_arm","right_forearm","left_forearm","right_hand","head","neck","chest","torso","hips","right_leg","left_shin","root"};
        for(int a=0;a<StarIdle.LENGTHS.length;a++){
            float most=0;String where="";
            for(String bone:bones){
                float[] p=new float[6],last=new float[6];
                for(int f=0;f<=Math.round(StarIdle.LENGTHS[a]*60);f++){
                    var l=at(a,f/60f,1);poses.pose(bone,l,10,p);
                    if(f>0){float t=StandPunchTest.turn(bone,last,p);if(t>most){most=t;where=bone+" at "+f/60f;}}
                    System.arraycopy(p,0,last,0,6);
                }
            }
            // (its arm thrown out to point, a little quicker; a shadowboxing punch snapping out, quicker still)
            float cap=a==StarIdle.SHADOW?24:a==StarIdle.POINT?6.5f:5;
            assertTrue(most<cap,StarIdle.NAMES[a]+": "+where+" turns "+most+" degrees in a frame");
        }
    }
    static final String[] TAKEN={"right_arm","left_arm","right_forearm","left_forearm","head","chest","torso","hips","right_leg"};
    static final int[] SKILLS={StarPlatinumStance.GUARD,StarPlatinumStance.WIND_L,StarPlatinumStance.WIND_R,StarPlatinumStance.PUNCH_R,StarPlatinumStance.RUSH_R,
        StarPlatinumStance.WIND_HEAVY,StarPlatinumStance.SUCTION,StarPlatinumStance.WORLD_GATHER,StarPlatinumStance.BEAT_WIND};
    /**
     * Act {@code a} begun {@code into} of the way through, a skill's stance {@code skill} coming on as {@code engage} says
     * (seconds to 0..1) and its user letting the act go in a quarter of a second (StandIdle.Rest, eased), laid on as
     * StandPresence lays them (the punches' shape, what it did at rest calmed, its act held: StandIdle.Hold): the bone's
     * pose frame by frame at 60 fps from six frames at rest before.
     */
    static float[][] takeover(StarPlatinumPoses poses,int a,float into,int skill,String bone,java.util.function.DoubleUnaryOperator engage,int frames){
        var hold=new StandIdle.Hold(StarPlatinumStance.NAMES.size());float start=StarIdle.LENGTHS[a]*into;
        float[][] out=new float[frames+7][];
        for(int f=-6;f<=frames;f++){
            float s=f/60f,e=f<=0?0:(float)engage.applyAsDouble(s),go=f<=0?1:StandIdle.smooth(1-s/.25f);
            var l=at(a,start+s,go);
            var shape=new StandPunch.Shape();shape.clear();shape.weights[skill]=1;shape.engage=e;shape.onto(l);
            l.calm(1-e);l.act=hold.keep(l.actWeights,l.act,1-l.share(StarPlatinumStance.IDLE),s);
            float[] p=new float[6];poses.pose(bone,l,10,p);out[f+6]=p;
        }
        return out;
    }
    /**
     * A skill coming on in the middle of an act (each act fading in, held and fading out; skills drawn far from it): no
     * bone flips in a frame, and the stand turns from the act's pose about straight to the skill's (the act turns the
     * stance at rest, which the skill takes the place of, and is held as it was while it does).
     */
    @Test void aSkillTakesOverFromAnActWithoutAFlip(){
        var poses=new StarPlatinumPoses();
        for(int a=0;a<StarIdle.LENGTHS.length;a++)for(float into:new float[]{.12f,.45f,.85f})for(int skill:SKILLS)for(String bone:TAKEN){
            float[][] ps=takeover(poses,a,into,skill,bone,s->StandIdle.smooth(s/.18f),40);
            String what=StarIdle.NAMES[a]+" "+into+" in, into "+StarPlatinumStance.NAMES.get(skill)+": "+bone;
            float way=0;
            for(int f=1;f<ps.length;f++){float t=StandPunchTest.turn(bone,ps[f-1],ps[f]);assertTrue(t<30,what+" flips at frame "+(f-6));if(f>6)way+=t;}
            assertTrue(way<StandPunchTest.turn(bone,ps[6],ps[ps.length-1])+10,what+": the way round "+way);
        }
    }
    /** A skill that comes half on and goes back (its act held still as it goes), and the stand sent back into its user in the middle of an act: no bone flips in a frame. */
    @Test void halfOnAndSentBackNothingFlips(){
        var poses=new StarPlatinumPoses();
        for(int a=0;a<StarIdle.LENGTHS.length;a++)for(float into:new float[]{.12f,.45f,.85f})for(String bone:TAKEN){
            for(int skill:SKILLS){
                float[][] ps=takeover(poses,a,into,skill,bone,s->s<.09?.5*StandIdle.smooth(s/.09):.5*(1-StandIdle.smooth((s-.09)/.2)),60);
                for(int f=1;f<ps.length;f++)assertTrue(StandPunchTest.turn(bone,ps[f-1],ps[f])<30,StarIdle.NAMES[a]+" into "+StarPlatinumStance.NAMES.get(skill)+" half on: "+bone+" flips at frame "+(f-6));
            }
            var hold=new StandIdle.Hold(StarPlatinumStance.NAMES.size());float start=StarIdle.LENGTHS[a]*into;
            var from=at(a,start,1);float[] p=new float[6],last=new float[6];
            for(int f=-6;f<=30;f++){
                float s=f/60f;var l=f<=0?at(a,start+s,1):StandTimeline.dismiss(s,from,new StarPlatinumLook());
                l.act=hold.keep(l.actWeights,l.act,1-l.share(StarPlatinumStance.IDLE),s);
                poses.pose(bone,l,10,p);
                if(f>-6)assertTrue(StandPunchTest.turn(bone,last,p)<30,StarIdle.NAMES[a]+" sent back: "+bone+" flips at frame "+f);
                System.arraycopy(p,0,last,0,6);
            }
        }
    }
    /** Its two fingers show only while it points. */
    @Test void itsFingersShowOnlyAsItPoints(){
        for(int a=0;a<StarIdle.LENGTHS.length;a++){
            float most=0;for(float u=0;u<StarIdle.LENGTHS[a];u+=1/60f)most=Math.max(most,at(a,u,1).fingerOpen);
            if(a==StarIdle.POINT)assertEquals(1,most,1e-3,"held out as it points");else assertEquals(0,most,0,StarIdle.NAMES[a]);
        }
    }
    /** It narrows its eyes as it folds its arms, points and looks round, and shuts them as it stretches. */
    @Test void itsEyesNarrowAndShut(){
        assertEquals(StarIdle.GLARE_CROSS,at(StarIdle.CROSS,2.5f,1).lid,1e-3);
        assertEquals(StarIdle.GLARE_POINT,at(StarIdle.POINT,1.5f,1).lid,1e-3);
        assertEquals(StarIdle.GLARE_SCAN,at(StarIdle.SCAN,2f,1).lid,1e-3);
        assertEquals(1,at(StarIdle.STRETCH,1f,1).lid,1e-3,"shut as it stretches");
        assertTrue(at(StarIdle.STRETCH,2.35f,1).lid<.01f,"open again");
    }
    /** It blinks once in about each four and a half seconds (a share of them twice), each blink shut and open in a fifth of a second. */
    @Test void itBlinksNowAndThen(){
        long seed=StandIdle.seed(new java.util.UUID(1,2),0);
        int blinks=0,doubles=0;double shut=0;float last=0;boolean was=false;
        double span=4.4*2000;
        for(double t=0;t<span;t+=1/120.0){
            float b=StarIdle.blink(seed,t);
            assertTrue(b>=0&&b<=1);
            assertTrue(Math.abs(b-last)<.3f,"a blink jumps at "+t);last=b;
            if(b>.99f&&!was){blinks++;}
            was=b>.99f;
            if(b>.01f)shut+=1/120.0;
        }
        for(long j=0;j<2000;j++)if(StandIdle.unit(seed,j,12)<StarIdle.TWICE)doubles++;
        assertEquals(2000+doubles,blinks,2,"one a slot, and the doubles");
        assertEquals(StarIdle.TWICE,doubles/2000.0,.03);
        assertTrue(shut/span<.06,"its eyes are open nearly all the time: "+shut/span);
        assertEquals(1,StarIdle.once(StarIdle.CLOSE+StarIdle.HOLD/2),0);assertEquals(0,StarIdle.once(StarIdle.CLOSE+StarIdle.HOLD+StarIdle.OPEN),0);
    }
    /** Its own look's model has its eyelids on its head, each over an eye; no skin has them. */
    @Test void itsEyelidsAreOnItsHead()throws Exception{
        for(String side:new String[]{"right_lid","left_lid"}){
            var b=bone("/assets/celestialfall/geo/entity/star_platinum.geo.json",side);
            assertNotNull(b,side);
            assertEquals("head",b.get("parent").getAsString());
            assertEquals(1,b.getAsJsonArray("cubes").size());
            var cube=b.getAsJsonArray("cubes").get(0).getAsJsonObject();
            assertTrue(cube.getAsJsonObject("uv").has("north"),"faces the front");
            // the pivot (where it closes from) is its top edge
            float top=cube.getAsJsonArray("origin").get(1).getAsFloat()+cube.getAsJsonArray("size").get(1).getAsFloat();
            assertEquals(b.getAsJsonArray("pivot").get(1).getAsFloat(),top,1e-3,side+" closes down from its top");
        }
        assertNull(bone("/assets/celestialfall/geo/entity/star_platinum_pixel.geo.json","right_lid"),"the skin does none of it");
        for(String g:new String[]{"gold_experience","gold_experience_hq","gold_experience_classic"})
            assertNull(bone("/assets/celestialfall/geo/entity/"+g+".geo.json","right_lid"),g+" never shuts its eyes");
        for(String s:StarPlatinumStance.ORIGINAL_ONLY)assertTrue(StarPlatinumStance.NAMES.contains(s));
    }
    static com.google.gson.JsonObject bone(String path,String name)throws Exception{
        try(var in=StarIdleTest.class.getResourceAsStream(path)){
            var bones=JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones");
            for(var b:bones)if(b.getAsJsonObject().get("name").getAsString().equals(name))return b.getAsJsonObject();
        }
        return null;
    }
}
