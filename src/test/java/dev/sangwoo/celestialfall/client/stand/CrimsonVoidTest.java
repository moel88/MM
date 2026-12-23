package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.client.stand.CrimsonVoid.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * (2.236.0) The time King Crimson erased as its user sees it (the user's answer: "원작처럼 우주"): each block goes and comes back at
 * one moment, reckoned here for the pieces that fly and in the shader for the ground they leave; all of it is gone soon after the
 * press, and whole again as its time is up; and the one who struck the clone has the user's clip from its half.
 */
class CrimsonVoidTest {
    private static final Path SHADER=Path.of("src/main/resources/assets/celestialfall/shaders/core/crimson_void.fsh"),JSON=Path.of("src/main/resources/assets/celestialfall/shaders/core/crimson_void.json");

    @Test void theShaderReckonsAsThisDoes()throws Exception{
        String s=Files.readString(SHADER).replaceAll("\\s+"," "),j=Files.readString(JSON).replaceAll("\\s+"," ");
        // the hash of a block's place: the same odd numbers and shifts
        assertTrue(s.contains("uint h = uint(c.x) * 374761393u + uint(c.y) * 668265263u + uint(c.z) * 1274126177u;"));
        assertTrue(s.contains("h = (h ^ (h >> 13)) * 1274126177u;")&&s.contains("h ^= h >> 16;")&&s.contains("float(h & 65535u) / 65535.0"));
        assertTrue(s.contains("return Breaks.x * (1.0 - exp(-far / Breaks.y)) + Breaks.z * h;"));
        assertTrue(s.contains("return Lands.x * (1.0 - exp(-far / Lands.y)) + Lands.z * h;"));
        assertTrue(s.contains("length((mid - from - vec3(0.0, 0.9, 0.0)) * vec3(1.0, 0.8, 1.0))"));
        assertArrayEquals(new double[]{WAVE,WIDE,UNEVEN,SHRINKS},values(j,"Breaks"),1e-6);
        assertArrayEquals(new double[]{COMES,COMES_WIDE,COMES_UNEVEN,GROWS},values(j,"Lands"),1e-6);
        assertArrayEquals(new double[]{NEAR,NEAR_FADE},values(j,"Near"),1e-6);
        assertArrayEquals(new double[]{PIECES},values(j,"Pieces"),1e-6);
        assertArrayEquals(new double[]{0},values(j,"Plain"),0);
    }
    private static double[] values(String json,String name){
        var m=Pattern.compile("\"name\": \""+name+"\"[^}]*?\"values\": \\[([^\\]]*)\\]").matcher(json);assertTrue(m.find(),name);
        var v=m.group(1).trim().split("\\s*,\\s*");var out=new double[v.length];for(int i=0;i<v.length;i++)out[i]=Double.parseDouble(v[i]);return out;
    }
    @Test void aBlocksChanceIsSpreadEvenlyWhereverItIs(){
        double sum=0;int n=0,low=0;
        for(int x=-40;x<40;x+=3)for(int y=-60;y<120;y+=17)for(int z=-3000;z<3000;z+=371){float h=hash(x,y,z);assertTrue(h>=0&&h<=1);sum+=h;n++;if(h<.25f)low++;}
        assertEquals(.5,sum/n,.03);assertEquals(.25,low/(double)n,.04);
    }
    @Test void theWorldIsGoneSoonAfterThePressAndWholeAgainAsItsTimeIsUp(){
        float last=0,back=0;
        for(double far=0;far<200;far+=.5){
            assertTrue(breaks(far,.4f)>=last,"the wave goes out");last=breaks(far,.4f);
            assertTrue(lands(far,.4f)>=back,"and comes back out from where they are");back=lands(far,.4f);
            assertTrue(breaks(far,1)+SHRINKS<=.95f,"all of it has gone within a second");
            assertTrue(lands(far,1)+GROWS<=CrimsonClone.BACK,"all of it is back while this client still shows it");
        }
        // what is round them is there again as they are (its time up: it begins to come back LEAD before)
        assertTrue(lands(PIECES,1)<=CrimsonClone.LEAD,"round them it is whole as it is over");
        assertTrue(CrimsonClone.LEAD*20<KingCrimsonRules.CLONE_LENGTH/4f);
        assertEquals(0,breaks(0,0),0);assertTrue(breaks(3,0)<.12f,"at their feet it goes at once");
    }
    @Test void aFewSquaresStayRoundTheirFeet(){
        // the block they stand on is whole, one a few blocks off is gone, one high over them or deep under too
        assertEquals(1,by(.2,-.5,0,0,0,0,NEAR,NEAR_FADE),1e-6);
        assertEquals(0,by(NEAR+.1,-.5,0,0,0,0,NEAR,NEAR_FADE),1e-6);
        assertTrue(by(1,-3.5,0,0,0,0,NEAR,NEAR_FADE)<.05,"not the ground three blocks down");
        assertTrue(by(1,1.5,0,0,0,0,NEAR,NEAR_FADE)>.95,"but a wall beside them");
        assertEquals(away(new Vec3d(3,.9,4),Vec3d.ZERO),5,1e-6);
    }
    @Test void whoStruckTheCloneHasTheClipFromItsHalf(){
        float half=CrimsonEraseHud.TIMES[CrimsonEraseHud.HALF];
        assertNull(CrimsonEraseHud.struck(-.01f));assertEquals(half,CrimsonEraseHud.struck(0).clip(),1e-6);
        assertEquals(half+.1f,CrimsonEraseHud.struck(.1f).clip(),1e-6,"at the clip's own rate");
        assertEquals(CrimsonEraseHud.SHUT,CrimsonEraseHud.struck(CrimsonClone.COVERED).clip(),1e-6,"closed as the clone behind it goes and its user is there");
        assertTrue(CrimsonClone.COVERED>.1f&&CrimsonClone.COVERED<.25f);
        assertNotNull(CrimsonEraseHud.struck(CrimsonEraseHud.STRUCK-.02f));assertNull(CrimsonEraseHud.struck(CrimsonEraseHud.STRUCK));
        // the recording's burst is heard as it is torn open
        assertEquals(CrimsonEraseHud.TIMES[CrimsonEraseHud.CLOSED+1]-half,CrimsonClone.HEARD+CrimsonErase.TIME_BURST,1e-6);assertTrue(CrimsonClone.HEARD>=0);
    }
    @Test void itsUserGoesSeeThroughAndIsSolidAgainWithoutAJump(){
        assertTrue(CrimsonBodies.SEEN>.25f&&CrimsonBodies.SEEN<.6f);
        assertTrue(CrimsonBodies.SOLID<CrimsonClone.BACK);
    }
    @Test void theCloneIsNotDrawnRoundTheCameraStandingInIt(){
        // the first person, as the key is pressed: the eyes are the clone's own (the inside of its face would fill the screen)
        var at=new Vec3d(10,64,-7);var eyes=at.add(0,1.62,0);
        assertEquals(0,CrimsonBodies.there(eyes,at),0);
        // it is built up as they walk off, and whole a step and a half on, whichever way
        float last=0;for(double d=0;d<2;d+=.02){float now=CrimsonBodies.there(eyes.add(d*.6,0,d*.8),at);assertTrue(now>=last&&now-last<.06f,"without a jump");last=now;}
        assertEquals(1,CrimsonBodies.there(eyes.add(0,0,-1.5),at),0);
        // over it (they jump out of it) and with the camera behind them it is whole
        assertEquals(1,CrimsonBodies.there(at.add(0,3.5,0),at),0);assertEquals(1,CrimsonBodies.there(at.add(0,2.4,-4),at),0);
    }
}
