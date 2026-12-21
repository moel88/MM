package dev.sangwoo.celestialfall.client.stand;

import java.util.function.Function;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

/**
 * (2.223.0) The layer every stand's afterimages are drawn in: those that follow it as it comes out and goes back (Star
 * Platinum, Gold Experience, Crazy Diamond, Stone Free) and those of Crazy Diamond's and Stone Free's basic attacks (user
 * request: "응 둘 다 고쳐줘", to whether they should leave the aura alone as Stone Free's basic attack's have since
 * 2.222.0). It is the game's own see-through layer for a body (entity_translucent: its shader, its light, seen from both
 * its sides, sorted back to front), but it leaves no depth on the screen. The aura's masks (StandAuraLayer) are drawn
 * against the screen's depth: an afterimage that left its depth cut its own shape out of the aura of whoever stood behind
 * it, and the aura round that hole is white at its heart. What is drawn after it in the world still shows through it, as
 * through anything see-through.
 */
public final class StandAfterimage {
    private StandAfterimage(){}
    /** The layer for an afterimage of a body in {@code texture}. */
    public static RenderLayer of(Identifier texture){return Layer.OF.apply(texture);}

    private static final class Layer extends RenderLayer {
        private Layer(){super("celestialfall_unused",VertexFormats.POSITION,VertexFormat.DrawMode.QUADS,0,false,false,()->{},()->{});}
        /** As the game's entity_translucent, with only its colour written (no depth). */
        static final Function<Identifier,RenderLayer> OF=Util.memoize(texture->RenderLayer.of("celestialfall_stand_afterimage",
            VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,VertexFormat.DrawMode.QUADS,256,true,true,
            MultiPhaseParameters.builder().program(ENTITY_TRANSLUCENT_PROGRAM).texture(new Texture(texture,false,false)).transparency(TRANSLUCENT_TRANSPARENCY)
                .cull(DISABLE_CULLING).lightmap(ENABLE_LIGHTMAP).overlay(ENABLE_OVERLAY_COLOR).writeMaskState(COLOR_MASK).build(true)));
    }
}
