package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;

/**
 * (2.210.0, as it was polished) The band of Stone Free's H, the Möbius strip, as a body of its own: a flat tube of
 * thread laid round each figure eight (StoneMobiusFeature lays it out), drawn by a shader of its own (stone_free_band:
 * the anime's band, its threads, the light running round in it, its gloss and its dark outline). Its layer is the game's
 * see-through one for a body, its quads drawn far to near, only its outside drawn.
 * <p>
 * Where it cannot be (a shader pack draws bodies its own way), the band is drawn plain on Stone Free's thread layer.
 */
public final class StoneBand {
    private static net.minecraft.client.gl.ShaderProgram shader;
    private StoneBand(){}

    public static void initialize(){
        CoreShaderRegistrationCallback.EVENT.register(c->c.register(CelestialFall.id("stone_free_band"),VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,s->shader=s));
    }
    /** Whether the band can be drawn by its own shader here. */
    static boolean available(){
        if(shader==null)return false;
        var loader=FabricLoader.getInstance();
        return !loader.isModLoaded("iris")&&!loader.isModLoaded("oculus");
    }
    /** For the checks: whether its shader is here. */
    public static boolean loaded(){return shader!=null;}
    static RenderLayer layer(){return Layer.LAYER;}

    private static final class Layer extends RenderLayer {
        private Layer(){super("celestialfall_unused",VertexFormats.POSITION,VertexFormat.DrawMode.QUADS,0,false,false,()->{},()->{});}
        static final ShaderProgram PROGRAM=new ShaderProgram(()->shader);
        static final RenderLayer LAYER=RenderLayer.of("celestialfall_stone_free_band",
            VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,VertexFormat.DrawMode.QUADS,1<<18,false,true,
            MultiPhaseParameters.builder().program(PROGRAM).transparency(TRANSLUCENT_TRANSPARENCY)
                .cull(ENABLE_CULLING).lightmap(ENABLE_LIGHTMAP).build(false));
    }
}
