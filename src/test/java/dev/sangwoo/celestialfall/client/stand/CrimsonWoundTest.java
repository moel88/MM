package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonParser;
import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import dev.sangwoo.celestialfall.stand.KingCrimsonWound;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.client.stand.CrimsonWound.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * (2.235.0) The hole King Crimson's arm leaves ("배가 동그라미 모양으로 뚫려 그리고 출혈"): round, through the middle of the
 * belly, as wide as the arm that made it, seen through; there within a frame or three, as long as they bleed.
 */
class CrimsonWoundTest {
    private static final Path ASSETS=Path.of("src/main/resources/assets/celestialfall");
    @Test void itIsRoundThroughTheMiddleOfTheBelly()throws Exception{
        var tool=Files.readString(Path.of("tools/stand/make_crimson_wound.py"));
        assertTrue(tool.contains("HOLE_Y, HOLE_R, BACK_Y = 8.16, 2.35, 5.25"));assertEquals(8.16f/16,DOWN,1e-6);assertEquals(2.35f/16,RADIUS,1e-6);assertEquals(5.25f/16,BACK,1e-6);
        // where its arm goes through a body as tall as a player's: inside the hole on that body (a player's is drawn 15/16 as large, a dummy's whole)
        double arm=CrimsonPunch.belly(1.8);
        for(double size:new double[]{.9375,1})assertTrue(Math.abs((NECK-DOWN)*size-arm)<RADIUS*size*.5,"the arm "+arm+" up, the hole "+(NECK-DOWN)*size);
        // on the belly: under the chest, above the hips, and all of it on the torso (half a block wide, three quarters tall)
        assertTrue(DOWN-RADIUS>.3&&DOWN+RADIUS<.75-.05&&RADIUS<.25-.05);
        // (2.240.0) and the one through the back, where the Epitaph's brand lies: under the neck, over the belly's middle
        assertTrue(BACK-RADIUS>.15&&BACK+RADIUS<DOWN);
        for(int stage=0;stage<2;stage++){
            var img=javax.imageio.ImageIO.read(ASSETS.resolve("textures/entity/king_crimson_wound/blood_back_"+stage+".png").toFile());
            var belly=javax.imageio.ImageIO.read(ASSETS.resolve("textures/entity/king_crimson_wound/blood_"+stage+".png").toFile());
            assertEquals(belly.getWidth(),img.getWidth());assertEquals(belly.getHeight(),img.getHeight());
        }
    }
    @Test void itBurstsOpenAndSettles(){
        assertEquals(0,opens(0),0);assertEquals(0,opens(-1),0);assertEquals(1+BURSTS,opens(OPENS),.01);assertEquals(1,opens(OPENS+SETTLES),1e-6);
        float last=0;
        for(float t=0;t<1;t+=.002f){float o=opens(t);assertTrue(o>=0&&o<=1+BURSTS+1e-5);if(t>OPENS+.002f)assertTrue(o<=last+1e-6,"it only settles after "+t);last=o;}
        assertTrue(OPENS<=.05f,"open within three frames");
        // its blood on the body runs down while they bleed, all the way before that is over
        assertTrue(RUN0>OPENS&&RUN1<KingCrimsonRules.BLEED_LENGTH/20f);
    }
    /** The shader every body is cut with (Stone Free's too, whose body has three of its own at once): as many holes as the code tells it of. */
    @Test void theShaderKnowsItsHoles()throws Exception{
        var json=JsonParser.parseString(Files.readString(ASSETS.resolve("shaders/core/stone_free_body.json"))).getAsJsonObject();
        var frag=Files.readString(ASSETS.resolve("shaders/core/stone_free_body.fsh"));int n=0;
        for(var u:json.getAsJsonArray("uniforms"))if(u.getAsJsonObject().get("name").getAsString().matches("Hole\\d"))n++;
        assertEquals(StoneBodyHoles.SLOTS,n);
        for(int k=0;k<n;k++){assertTrue(frag.contains("uniform vec4 Hole"+k+";"));assertTrue(frag.contains("holed(Hole"+k+")"));}
        assertTrue(StoneBodyHoles.SLOTS>=StoneEight.HOLES+1,"Stone Free's own holes and King Crimson's at once");
    }
    @Test void itsPicturesAreOfASkinsSize()throws Exception{
        for(String name:new String[]{"blood_0","blood_1"}){
            var img=ImageIO.read(ASSETS.resolve("textures/entity/king_crimson_wound/"+name+".png").toFile());
            assertEquals(img.getWidth(),img.getHeight(),name);assertEquals(0,img.getWidth()%64,name);
        }
        assertTrue(Files.exists(ASSETS.resolve("textures/entity/king_crimson_wound/inside.png")));
        // whoever has the hole is a player or a training dummy; the words of it are the server's kinds
        assertEquals(6,java.util.Set.of(KingCrimsonWound.TOLD,KingCrimsonWound.OPENED,KingCrimsonWound.PIERCED,KingCrimsonWound.TORN,KingCrimsonWound.STAUNCHED,KingCrimsonWound.ENDED).size());
    }
}
