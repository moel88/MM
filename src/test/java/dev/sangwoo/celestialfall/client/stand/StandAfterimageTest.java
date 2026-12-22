package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.CrazyDiamondLook;
import dev.sangwoo.celestialfall.stand.GoldExperienceLook;
import dev.sangwoo.celestialfall.stand.StarPlatinumLook;
import dev.sangwoo.celestialfall.stand.StarPlatinumStance;
import dev.sangwoo.celestialfall.stand.StoneFreeLook;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * (2.223.0) Every stand's afterimages leave no depth on the screen (user request: "응 둘 다 고쳐줘", to whether Crazy
 * Diamond's basic attack's afterimages and the four stands' afterimages as they come out and go back should leave the
 * aura alone as Stone Free's basic attack's have since 2.222.0). The aura's masks are drawn against the screen's depth: a
 * see-through body that left its depth there cut its shape out of the aura of whoever stood behind it, and the aura round
 * that hole is white at its heart. They are drawn in one layer (StandAfterimage): the game's own see-through layer for a
 * body, writing its colour alone.
 */
class StandAfterimageTest {
    static String source(String name)throws Exception{return Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/client/stand/"+name+".java"));}

    @Test void theLayerIsTheGamesSeeThroughLayerForABodyWithoutItsDepth()throws Exception{
        String layer=source("StandAfterimage");
        for(String part:new String[]{"program(ENTITY_TRANSLUCENT_PROGRAM)","transparency(TRANSLUCENT_TRANSPARENCY)",".cull(cull)",
                "lightmap(ENABLE_LIGHTMAP)","overlay(ENABLE_OVERLAY_COLOR)","writeMaskState(COLOR_MASK)","VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL"})
            assertTrue(layer.contains(part),"as entity_translucent: "+part);
        // sorted back to front as the game's own see-through bodies are (its sixth argument)
        assertTrue(layer.contains("VertexFormat.DrawMode.QUADS,256,true,true,"),"sorted as entity_translucent is");
        // seen from both its sides as entity_translucent; (2.227.0) a body sculpted out of blocks only from outside it
        assertTrue(layer.contains("OF=Util.memoize(texture->layer(\"celestialfall_stand_afterimage\",texture,DISABLE_CULLING))"));
        assertTrue(layer.contains("SCULPTED=Util.memoize(texture->layer(\"celestialfall_stand_afterimage_cull\",texture,ENABLE_CULLING))"));
    }

    @Test void eachLookCarriesItWithItsOwnCopyAndNoMixOfTwoIsOne(){
        var sp=new StarPlatinumLook();assertFalse(sp.afterimage,"the stand itself is none");sp.afterimage=true;
        assertTrue(new StarPlatinumLook().set(sp).afterimage,"copied with the rest of a look");
        assertFalse(new StarPlatinumLook().mix(sp,sp,.5f).afterimage,"a look mixed of two is no afterimage");
        assertFalse(sp.only(StarPlatinumStance.IDLE).afterimage,"nor one made anew in a stance");
        var ge=new GoldExperienceLook();assertFalse(ge.afterimage);ge.afterimage=true;
        assertTrue(new GoldExperienceLook().set(ge).afterimage);assertFalse(new GoldExperienceLook().mix(ge,ge,.5f).afterimage);
        var cd=new CrazyDiamondLook();assertFalse(cd.afterimage);cd.afterimage=true;
        assertTrue(new CrazyDiamondLook().set(cd).afterimage);assertFalse(new CrazyDiamondLook().mix(cd,cd,.5f).afterimage);
        var sf=new StoneFreeLook();assertFalse(sf.afterimage);sf.afterimage=true;
        assertTrue(new StoneFreeLook().set(sf).afterimage);assertFalse(new StoneFreeLook().mix(sf,sf,.5f).afterimage);
    }

    @Test void eachStandDrawsItsAfterimagesInIt()throws Exception{
        for(String renderer:new String[]{"StarPlatinumRenderer","GoldExperienceRenderer","CrazyDiamondRenderer","StoneFreeRenderer"}){
            String s=source(renderer);
            int type=s.indexOf("public RenderLayer getRenderType(");assertTrue(type>0,renderer);
            int layer=s.indexOf("look.afterimage)return StandAfterimage.of(texture",type);
            assertTrue(layer>0,renderer+" draws an afterimage in the layer without depth");
            // before any see-through layer that writes depth
            int depth=s.indexOf("RenderLayer.getEntityTranslucent",type);
            assertTrue(depth>layer,renderer+": the afterimage's layer comes first");
        }
    }

    /**
     * (2.227.0) A body sculpted out of blocks is closed all round and only the outsides of its faces are drawn, solid, fading
     * or an afterimage (what reaches past an edge is seen from its back alone: tools/stand/sculpt.py); a body built from a
     * skin has plates seen from both their sides.
     */
    @Test void onlyTheOutsidesOfASculptedBodyAreDrawn()throws Exception{
        assertTrue(StarPlatinumSkin.ORIGINAL.sculpted);assertFalse(StarPlatinumSkin.PIXEL.sculpted);assertFalse(StarPlatinumSkin.CLASSIC.sculpted);
        assertTrue(StoneSkin.ORIGINAL.sculpted);assertFalse(StoneSkin.PIXEL.sculpted);
        for(String renderer:new String[]{"StarPlatinumRenderer","StoneFreeRenderer"}){
            String s=source(renderer);
            for(String part:new String[]{"StandAfterimage.of(texture,sculpted)","sculpted?RenderLayer.getEntityTranslucentCull(texture):RenderLayer.getEntityTranslucent(texture)","sculpted?RenderLayer.getEntityCutout(texture):"})
                assertTrue(s.contains(part),renderer+": "+part);
        }
    }

    @Test void theAfterimagesAsEachComesOutAndGoesBackAreAfterimages()throws Exception{
        for(String presence:new String[]{"StandPresence","GoldPresence","DiamondPresence","StonePresence"}){
            String s=source(presence);
            // the trail: the stand's own body drawn again where it was a moment ago, then its look put back
            int trail=s.indexOf("look.set(ghost);look.out=trail.out;");assertTrue(trail>0,presence);
            int set=s.indexOf("look.afterimage=true;",trail),drawn=s.indexOf("dispatcher.render(s.puppet",trail);
            assertTrue(set>trail&&set<drawn,presence+": each of its trail is an afterimage");
            int back=s.indexOf("look.set(ghost);s.put(",drawn);
            assertTrue(back>drawn,presence+": its own look put back after (the stand itself leaves its depth)");
        }
    }

    @Test void theBasicAttacksAfterimagesAreAfterimages()throws Exception{
        for(String[] p:new String[][]{{"DiamondPresence","DiamondCombo.GHOST_BACK[i],gl,s.ghostShape"},{"StonePresence","StoneCombo.GHOST_BACK[i],gl,s.ghostShape"}}){
            String s=source(p[0]);
            int pose=s.indexOf(p[1]);assertTrue(pose>0,p[0]);
            int set=s.indexOf("gl.afterimage=true;",pose);
            assertTrue(set>pose&&set<s.indexOf("dispatcher.render(ghostPuppet",pose),p[0]+": each strike's afterimage is one");
        }
    }
}
