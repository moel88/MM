package dev.sangwoo.celestialfall.client.stand;

import static org.junit.jupiter.api.Assertions.*;

import dev.sangwoo.celestialfall.stand.StoneFreeLook;
import org.junit.jupiter.api.Test;

/**
 * Stone Free coming out of its user and going back (2.190.0, Q, user request: "q로 소환되게"): every value a smooth
 * function of the seconds since Q, at the other stands' times; once out it is the model as it is built.
 */
class StoneTimelineTest {
    /** It starts inside its user unseen, is out of them and solid by the other stands' times, and ends at its own size, solid, in its own colours. */
    @Test void itComesOutOfItsUserAndIsThereAsItIsBuilt(){
        var l=new StoneFreeLook();
        StoneTimeline.summon(0,l);
        assertEquals(0,l.out,1e-5);assertEquals(0,l.alpha,1e-5);assertEquals(0,l.glow,1e-5);
        StoneTimeline.summon(StoneTimeline.EMERGE,l);
        assertEquals(1,l.out,1e-4,"out of the body");assertEquals(1,l.alpha,1e-4,"solid");
        for(float t:new float[]{1.5f,3,60}){
            StoneTimeline.summon(t,l);
            assertEquals(1,l.out,0);assertEquals(1,l.alpha,0);assertEquals(1,l.scale,1e-5,"its own size at "+t);assertEquals(1,l.glow,1e-5,"its aura steady");
            assertEquals(1,l.red,0);assertEquals(1,l.green,0);assertEquals(1,l.blue,0);assertEquals(1,l.shadow,0);assertEquals(0,l.lean,0);assertEquals(0,l.roll,0);
        }
        // Star Platinum's, Gold Experience's and Crazy Diamond's times
        assertEquals(StandTimeline.EMERGE,StoneTimeline.EMERGE,0);assertEquals(StandTimeline.FADE,StoneTimeline.FADE,0);
        assertEquals(StandTimeline.GONE,StoneTimeline.GONE,0);assertEquals(StandTimeline.CATCH,StoneTimeline.CATCH,0);
        assertEquals(DiamondTimeline.GONE,StoneTimeline.GONE,0);
    }
    /** Its aura flares past full just after it has come out, as the others' do when they open into their pose, and comes back to full. */
    @Test void itsAuraFlaresAsItArrives(){
        var l=new StoneFreeLook();float most=0;
        for(float t=0;t<2;t+=1/60f){StoneTimeline.summon(t,l);most=Math.max(most,l.glow);assertTrue(l.glow<=1.91f);}
        assertTrue(most>1.5f,"flare "+most);
    }
    /** Nothing jumps between two frames at 60 fps, coming out or going back. */
    @Test void nothingJumpsInAFrame(){
        var l=new StoneFreeLook();var last=new StoneFreeLook();var from=new StoneFreeLook();
        for(boolean out:new boolean[]{true,false}){
            StoneTimeline.summon(3,from);
            for(int f=0;f<=180;f++){
                float t=f/60f;StoneTimeline.at(out,t,out?null:from,l);
                assertTrue(l.out>=0&&l.out<=1&&l.alpha>=0&&l.alpha<=1,"in range at "+t);
                if(f>0){
                    assertTrue(Math.abs(l.out-last.out)<.2f,"out jumps at "+t);assertTrue(Math.abs(l.alpha-last.alpha)<.25f,"alpha jumps at "+t);
                    assertTrue(Math.abs(l.scale-last.scale)<.06f,"size jumps at "+t);assertTrue(Math.abs(l.glow-last.glow)<.3f,"glow jumps at "+t);
                }
                last.set(l);
            }
        }
    }
    /** Sent back it is drawn into its user and is gone in GONE, from the look it had. */
    @Test void sentBackItIsDrawnInAndGone(){
        var from=new StoneFreeLook();StoneTimeline.summon(3,from);
        var l=new StoneFreeLook();
        StoneTimeline.dismiss(0,from,l);
        assertEquals(1,l.out,1e-4);assertEquals(1,l.alpha,1e-4);assertEquals(1,l.scale,1e-4);
        StoneTimeline.dismiss(StoneTimeline.GONE,from,l);
        assertEquals(0,l.out,1e-4);assertEquals(0,l.alpha,1e-4);assertEquals(0,l.glow,1e-4);
        assertTrue(StoneTimeline.gone(StoneTimeline.GONE));assertFalse(StoneTimeline.gone(StoneTimeline.GONE-.01f));
        // one that was never seen coming out (already out as its user came into sight) goes back from rest
        StoneTimeline.at(false,0,null,l);
        assertEquals(1,l.out,1e-4);assertEquals(1,l.alpha,1e-4);assertEquals(1,l.glow,1e-4);
    }
    /** Q again while it goes back: it takes over from the look it had got to, with no jump on the first frame. */
    @Test void broughtOutAgainItTakesOverFromWhereItWas(){
        var rest=new StoneFreeLook();StoneTimeline.summon(3,rest);
        var mid=new StoneFreeLook();StoneTimeline.dismiss(.15f,rest,mid);
        var l=new StoneFreeLook();StoneTimeline.at(true,0,mid,l);
        assertEquals(mid.out,l.out,1e-4);assertEquals(mid.alpha,l.alpha,1e-4);assertEquals(mid.scale,l.scale,1e-4);
        StoneTimeline.at(true,StoneTimeline.CATCH,mid,l);var plain=new StoneFreeLook();StoneTimeline.summon(StoneTimeline.CATCH,plain);
        assertEquals(plain.out,l.out,1e-4,"taken over by CATCH");assertEquals(plain.alpha,l.alpha,1e-4);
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
