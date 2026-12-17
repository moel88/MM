package dev.sangwoo.celestialfall.client.stand;

import static org.junit.jupiter.api.Assertions.*;

import dev.sangwoo.celestialfall.stand.StoneFreeLook;
import dev.sangwoo.celestialfall.stand.StoneFreeStance;
import org.junit.jupiter.api.Test;

/**
 * Stone Free coming out of its user and going back (2.190.0, Q, user request: "q로 소환되게"): every value a smooth
 * function of the seconds since Q, at the other stands' times. (2.197.0, user request: "스톤프리도 다른 스탠드들 처럼
 * 생기를 넣어주자") As they do, it comes out curled up, opens into its pose, holds it and settles at rest; sent back it
 * curls up again.
 */
class StoneTimelineTest {
    private static float sum(StoneFreeLook l){float s=0;for(float w:l.weights)s+=w;return s;}
    /** It starts inside its user, curled up and unseen; is out of them and solid by the other stands' times; opens into its pose; and ends floating at rest at its own size, solid, in its own colours. */
    @Test void itComesOutCurledOpensIntoItsPoseAndSettles(){
        var l=new StoneFreeLook();
        assertEquals(1,l.weights[StoneFreeStance.IDLE],0,"a look is at rest until its timeline says otherwise");
        StoneTimeline.summon(0,l);
        assertEquals(0,l.out,1e-5);assertEquals(0,l.alpha,1e-5);assertEquals(0,l.glow,1e-5);assertEquals(1,l.weights[StoneFreeStance.SUMMON],1e-5,"curled up");
        StoneTimeline.summon(StoneTimeline.EMERGE,l);
        assertEquals(1,l.out,1e-4,"out of the body");assertEquals(1,l.alpha,1e-4,"solid");
        StoneTimeline.summon(StoneTimeline.BURST,l);
        assertEquals(1,l.weights[StoneFreeStance.SUMMON],1e-5,"still curled as it starts to open");
        StoneTimeline.summon((StoneTimeline.POSED+StoneTimeline.HOLD)/2,l);
        assertEquals(1,l.weights[StoneFreeStance.HERO],1e-4,"the pose held");assertEquals(1,l.scale,.01);
        StoneTimeline.summon(StoneTimeline.SETTLED,l);
        assertEquals(1,l.weights[StoneFreeStance.IDLE],1e-4,"at rest");assertEquals(1,l.glow,1e-4,"its aura steady");
        for(float t:new float[]{2,3,60}){
            StoneTimeline.summon(t,l);
            assertEquals(1,l.out,0);assertEquals(1,l.alpha,0);assertEquals(1,l.scale,1e-5,"its own size at "+t);assertEquals(1,l.glow,1e-5,"its aura steady");
            assertEquals(1,l.red,0);assertEquals(1,l.green,0);assertEquals(1,l.blue,0);assertEquals(1,l.shadow,0);assertEquals(0,l.lean,0);assertEquals(0,l.roll,0);
            assertEquals(1,l.weights[StoneFreeStance.IDLE],0,"at rest at "+t);
        }
        // Star Platinum's, Gold Experience's and Crazy Diamond's times
        assertEquals(StandTimeline.EMERGE,StoneTimeline.EMERGE,0);assertEquals(StandTimeline.FADE,StoneTimeline.FADE,0);
        assertEquals(StandTimeline.BURST,StoneTimeline.BURST,0);assertEquals(StandTimeline.POSED,StoneTimeline.POSED,0);
        assertEquals(StandTimeline.HOLD,StoneTimeline.HOLD,0);assertEquals(StandTimeline.SETTLED,StoneTimeline.SETTLED,0);
        assertEquals(StandTimeline.GONE,StoneTimeline.GONE,0);assertEquals(StandTimeline.CATCH,StoneTimeline.CATCH,0);
        assertEquals(DiamondTimeline.GONE,StoneTimeline.GONE,0);assertEquals(DiamondTimeline.SETTLED,StoneTimeline.SETTLED,0);
    }
    /** Its aura flares past full just after it has come out, as the others' do when they open into their pose, and comes back to full. */
    @Test void itsAuraFlaresAsItArrives(){
        var l=new StoneFreeLook();float most=0;
        for(float t=0;t<2;t+=1/60f){StoneTimeline.summon(t,l);most=Math.max(most,l.glow);assertTrue(l.glow<=1.91f);}
        assertTrue(most>1.5f,"flare "+most);
    }
    /** Nothing jumps between two frames at 60 fps, coming out or going back; its stances always make up one whole. */
    @Test void nothingJumpsInAFrame(){
        var l=new StoneFreeLook();var last=new StoneFreeLook();var from=new StoneFreeLook();
        for(boolean out:new boolean[]{true,false}){
            StoneTimeline.summon(3,from);
            for(int f=0;f<=180;f++){
                float t=f/60f;StoneTimeline.at(out,t,out?null:from,l);
                assertTrue(l.out>=0&&l.out<=1&&l.alpha>=0&&l.alpha<=1,"in range at "+t);
                assertEquals(1,sum(l),1e-3,"stances at "+t);
                if(f>0){
                    assertTrue(Math.abs(l.out-last.out)<.2f,"out jumps at "+t);assertTrue(Math.abs(l.alpha-last.alpha)<.25f,"alpha jumps at "+t);
                    assertTrue(Math.abs(l.scale-last.scale)<.06f,"size jumps at "+t);assertTrue(Math.abs(l.glow-last.glow)<.3f,"glow jumps at "+t);
                    for(int i=0;i<l.weights.length;i++)assertTrue(Math.abs(l.weights[i]-last.weights[i])<.2f,"stance "+i+" jumps at "+t);
                }
                last.set(l);
            }
        }
    }
    /** Sent back it curls up, is drawn into its user and is gone in GONE, from the look it had; what trailed on it as it followed is let go. */
    @Test void sentBackItCurlsUpIsDrawnInAndGone(){
        var from=new StoneFreeLook();StoneTimeline.summon(3,from);from.lean=6;from.trailF=3;from.lead=10;
        var l=new StoneFreeLook();
        StoneTimeline.dismiss(0,from,l);
        assertEquals(1,l.out,1e-4);assertEquals(1,l.alpha,1e-4);assertEquals(1,l.scale,1e-4);assertEquals(1,l.weights[StoneFreeStance.IDLE],1e-4);
        assertEquals(0,l.lean,0);assertEquals(0,l.trailF,0);assertEquals(0,l.lead,0);
        StoneTimeline.dismiss(StoneTimeline.GONE,from,l);
        assertEquals(0,l.out,1e-4);assertEquals(0,l.alpha,1e-4);assertEquals(0,l.glow,1e-4);assertEquals(1,l.weights[StoneFreeStance.SUMMON],1e-4,"curled up");
        assertTrue(StoneTimeline.gone(StoneTimeline.GONE));assertFalse(StoneTimeline.gone(StoneTimeline.GONE-.01f));
        // one that was never seen coming out (already out as its user came into sight) goes back from rest
        StoneTimeline.at(false,0,null,l);
        assertEquals(1,l.out,1e-4);assertEquals(1,l.alpha,1e-4);assertEquals(1,l.glow,1e-4);assertEquals(1,l.weights[StoneFreeStance.IDLE],1e-4);
    }
    /** Q again while it goes back: it takes over from the look it had got to, with no jump on the first frame. */
    @Test void broughtOutAgainItTakesOverFromWhereItWas(){
        var rest=new StoneFreeLook();StoneTimeline.summon(3,rest);
        var mid=new StoneFreeLook();StoneTimeline.dismiss(.15f,rest,mid);
        var l=new StoneFreeLook();StoneTimeline.at(true,0,mid,l);
        assertEquals(mid.out,l.out,1e-4);assertEquals(mid.alpha,l.alpha,1e-4);assertEquals(mid.scale,l.scale,1e-4);
        assertArrayEquals(mid.weights,l.weights,1e-4f,"in the stance it had got to");
        StoneTimeline.at(true,StoneTimeline.CATCH,mid,l);var plain=new StoneFreeLook();StoneTimeline.summon(StoneTimeline.CATCH,plain);
        assertEquals(plain.out,l.out,1e-4,"taken over by CATCH");assertEquals(plain.alpha,l.alpha,1e-4);
        assertArrayEquals(plain.weights,l.weights,1e-4f);
    }
    /** The stances weighed together (its own movement at rest on as it settles) move no bone further in a frame than turning between them would: no bone flips the long way round. */
    @Test void theStancesBlendWithoutAJump()throws Exception{
        var poses=new StoneFreePoses();var l=new StoneFreeLook();
        float[] p=new float[6],last=new float[6];
        for(String bone:StoneFreeMotionTest.bones()){
            for(boolean out:new boolean[]{true,false}){
                var from=new StoneFreeLook();StoneTimeline.summon(3,from);
                for(int f=0;f<=150;f++){
                    float t=f/60f;StoneTimeline.at(out,t,out?null:from,l);poses.blend(bone,l,t,p);
                    if(f>0){
                        assertTrue(GoldRushTest.turn(last,p)<30,bone+" turns "+GoldRushTest.turn(last,p)+" degrees in a frame at "+t+(out?" coming out":" going back"));
                        for(int i=3;i<6;i++)assertTrue(Math.abs(p[i]-last[i])<.5f,bone+" moves "+(p[i]-last[i])+" in a frame at "+t);
                    }
                    System.arraycopy(p,0,last,0,6);
                }
            }
        }
    }
    /** It leans as the other stands do as it follows its user, never far; still, it stands upright. */
    @Test void itLeansALittleAsItFollows(){
        assertEquals(0,StonePresence.lean(0),0);assertEquals(0,StonePresence.roll(0),0);
        assertTrue(StonePresence.lean(4.3)>5&&StonePresence.lean(100)<=16,"forward as it goes forward");
        assertTrue(StonePresence.lean(-100)>=-8);assertTrue(Math.abs(StonePresence.roll(100))<=10&&Math.abs(StonePresence.roll(-100))<=10);
        assertTrue(StonePresence.roll(2)<0&&StonePresence.roll(-2)>0);
    }
    /** It is Stone Free's user's Q, and its aura is its own blue, apart from the other stands' colours. */
    @Test void itsAuraIsItsOwnBlue()throws Exception{
        String frag;
        try(var in=getClass().getResourceAsStream("/assets/celestialfall/shaders/aura/aura.frag")){assertNotNull(in);frag=new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);}
        assertTrue(frag.contains("uniform vec4 BlueBox;"),"the shader takes the blue ones' box");
        // (2.191.0) its flames' tones: deep at the tips, its colour, bright along the body
        var m=java.util.regex.Pattern.compile("within\\(BlueBox,px\\)\\)\\{kind=3;deep=vec3\\(([\\d.]+),([\\d.]+),([\\d.]+)\\);main=vec3\\(([\\d.]+),([\\d.]+),([\\d.]+)\\);lite=vec3\\(([\\d.]+),([\\d.]+),([\\d.]+)\\)").matcher(frag);
        assertTrue(m.find(),"the blue ones' colours");
        for(int i=0;i<3;i++){
            float r=Float.parseFloat(m.group(1+3*i)),g=Float.parseFloat(m.group(2+3*i)),b=Float.parseFloat(m.group(3+3*i));
            assertTrue(b>g&&g>r,"blue: "+r+", "+g+", "+b);
        }
        assertTrue(StonePresence.GHOST_BLUE>StonePresence.GHOST_GREEN&&StonePresence.GHOST_GREEN>StonePresence.GHOST_RED,"its afterimages a paler blue");
    }
}
