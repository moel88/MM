package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.joml.Matrix4f;

/**
 * The holes through the body of Stone Free's user as a basic attack goes through it (2.202.0, its Y tapped): cut out of
 * the body itself as it is drawn, so that what is behind them is seen through them. While a hole is open their body is
 * drawn by a shader of its own (stone_free_body: the game's own for a player's body, but for the holes), told where on
 * the torso each hole is and how wide (mixin.client.StoneBodyHoleMixin swaps the layer in and tells it, each body on its
 * own). The thread round a hole is StoneBodyFeature's.
 * <p>
 * Where the body cannot be drawn that way (a shader pack draws bodies its own way; a glowing outline or the aura's mask,
 * which gather bodies up and draw them later), it is drawn whole and StoneBodyFeature lays a dark ground in each hole
 * instead.
 * <p>
 * (2.235.0) The round hole King Crimson's arm leaves through a belly ({@link CrimsonWound}) is cut the same way, out of any
 * player's body and out of a training dummy's ({@link #tellDummy}); its flesh and its blood are CrimsonWoundFeature's.
 */
public final class StoneBodyHoles {
    private static net.minecraft.client.gl.ShaderProgram shader;
    /** Whether the body being drawn now is drawn cut (the mixin's word to the feature drawn after it). */
    private static boolean cutting;
    private static final float[] AT=new float[2],EIGHT=new float[3];
    /** How many holes one body can have at once: the four of Stone Free's (its H's loops, or its Y's), and King Crimson's. */
    static final int SLOTS=5;
    private StoneBodyHoles(){}

    public static void initialize(){
        CoreShaderRegistrationCallback.EVENT.register(c->c.register(CelestialFall.id("stone_free_body"),VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,s->shader=s));
    }
    /** Whether bodies can be cut at all here. */
    static boolean available(){
        if(shader==null)return false;
        var loader=FabricLoader.getInstance();
        return !loader.isModLoaded("iris")&&!loader.isModLoaded("oculus");
    }
    /** Whether this player's body has a hole open this frame. */
    public static boolean open(AbstractClientPlayerEntity player,float delta){
        var body=StoneBody.of(player.getUuid());
        if(body==null)return false;
        float t=body.age(delta);
        for(var h:body.holes())if(h.shows(t)&&h.open(t)>.01f)return true;
        return false;
    }
    /** (2.203.0) Whether this player's body is thread this frame: undone at all, or a hole still open in it. */
    public static boolean thread(AbstractClientPlayerEntity player,float delta){
        // (2.235.0) or King Crimson's arm has gone through it
        if(CrimsonWound.open(player,delta)>.01f)return true;
        // (2.210.0) or its H's Möbius strip on it: its eights' holes open, or the body come undone for it a moment
        if(StoneMobius.holes(player.getUuid(),delta)>.01f||StoneMobius.chest(player.getUuid(),delta)>.002f)return true;
        var body=StoneBody.of(player.getUuid());
        if(body==null)return false;
        float t=body.age(delta);
        return body.shows(t)&&body.undone(t)>.002f||open(player,delta);
    }
    /** The layer their body is drawn with while it is thread (null: it cannot be). */
    public static RenderLayer layer(AbstractClientPlayerEntity player,float delta,Identifier skin){
        if(skin==null||!available()||!thread(player,delta))return null;
        return Layer.OF.apply(skin);
    }
    /** Tells the shader where this body's holes are: called with the body's own matrices, right after it is given to be drawn. */
    public static void tell(MatrixStack matrices,BipedEntityModel<?> model,AbstractClientPlayerEntity player,float delta){
        if(shader==null)return;
        matrices.push();model.body.rotate(matrices);
        var inverse=new Matrix4f(matrices.peek().getPositionMatrix()).invert();
        matrices.pop();
        var mat=shader.getUniform("HoleMat");if(mat!=null)mat.set(inverse);
        var body=StoneBody.of(player.getUuid());
        int n=0;
        // (2.235.0) King Crimson's, round, first
        float through=CrimsonWound.open(player,delta);
        if(through>.01f){var u=shader.getUniform("Hole0");if(u!=null)u.set(0f,CrimsonWound.down(player),CrimsonWound.RADIUS*through,-1f);n++;}
        // (2.203.0) how far the body is undone into thread, its clock, a blow's pulse, and how far round an arm is on the skin
        var thread=shader.getUniform("Thread");
        if(thread!=null){
            float t=body==null?0:body.age(delta),undone=body==null?0:body.undone(t),pulse=body==null?0:body.pulse(t);
            // (2.210.0) its H: the body come undone a moment for the Möbius strip (on its own clock), a blow sliding along it throwing its thread wide
            float chest=StoneMobius.chest(player.getUuid(),delta);
            if(chest>undone){undone=chest;var strip=StoneMobius.of(player.getUuid());if(strip!=null)t=strip.age(delta);}
            pulse=Math.max(pulse,StoneMobius.pulse(player.getUuid(),delta));
            thread.set(undone,t,pulse,"slim".equals(player.getModel())?14f:16f);
        }
        // (2.210.0) its H's Möbius strip: the inside of each loop of its two eights, first
        var strip=StoneMobius.of(player.getUuid());
        float open=StoneMobius.holes(player.getUuid(),delta);
        if(strip!=null&&open>.01f){
            float size=Math.min(strip.size(strip.age(delta)),1.04f);
            for(int k=0;k<StoneEight.HOLES&&n<SLOTS;k++){
                StoneEight.hole(k,size,EIGHT);
                float radius=EIGHT[2]*open;if(radius<=.002f)continue;
                // (the torso's own measure: x to its left, y down from the neck; the strip's is its right and up from the chest;
                // round, its band's inner edge lying over its edge: an edge number below 0)
                var u=shader.getUniform("Hole"+n);
                if(u!=null)u.set(-EIGHT[0],StoneMobiusFeature.CHEST_Y-EIGHT[1],radius,-1f);
                n++;
            }
        }
        if(body!=null){
            float t=body.age(delta);
            for(var h:body.holes()){
                if(n>=SLOTS)break;
                float o=h.shows(t)?h.open(t):0;if(o<=.01f)continue;
                StoneBodyShapes.centre(h.pass,h.seed,h.height(),AT);
                var u=shader.getUniform("Hole"+n);
                if(u!=null)u.set(AT[0]*StoneBodyShapes.PX,AT[1]*StoneBodyShapes.PX,StoneBodyShapes.HOLE*o*StoneBodyShapes.PX,StoneBodyShapes.turn(h.seed));
                n++;
            }
        }
        for(;n<SLOTS;n++){var u=shader.getUniform("Hole"+n);if(u!=null)u.set(0f,0f,0f,0f);}
    }
    /**
     * (2.235.0) The same for a training dummy, whose body is GeckoLib's: {@code torso} its torso bone's own matrix as it is
     * drawn (blocks, up from its feet), {@code open} how far King Crimson's hole is open in it, {@code down} how far down from the neck it is.
     */
    static void tellDummy(Matrix4f torso,float open,float down){
        if(shader==null)return;
        var mat=shader.getUniform("HoleMat");if(mat!=null)mat.set(new Matrix4f(torso).invert());
        var thread=shader.getUniform("Thread");if(thread!=null)thread.set(0f,0f,0f,16f);
        for(int n=0;n<SLOTS;n++){
            var u=shader.getUniform("Hole"+n);if(u==null)continue;
            if(n==0)u.set(0f,CrimsonWound.NECK-down,CrimsonWound.RADIUS*open,-1f);else u.set(0f,0f,0f,0f);
        }
    }
    /** The layer that cuts, over a picture on a skin's layout ({@link #tell} or {@link #tellDummy} before it is drawn). */
    static RenderLayer over(Identifier picture){return Layer.OF.apply(picture);}
    /** Whether bodies are being gathered for the aura's mask now (drawn later, all at once: none of them is cut). */
    public static boolean masked(){return StandAuraLayer.masking;}
    /** For the checks: how many bodies have been drawn cut since the game started, and whether the program that cuts them is here. */
    public static int cuts;
    public static boolean loaded(){return shader!=null;}
    public static void cutting(boolean now){cutting=now;if(now)cuts++;}
    /** Whether the body drawn just now was cut (else its holes are laid on it). */
    static boolean cut(){return cutting;}

    private static final class Layer extends RenderLayer {
        private Layer(){super("celestialfall_unused",VertexFormats.POSITION,VertexFormat.DrawMode.QUADS,0,false,false,()->{},()->{});}
        static final ShaderProgram PROGRAM=new ShaderProgram(()->shader);
        /** As the game's own layer for a player's body (entity_translucent), but for its shader. */
        static final Function<Identifier,RenderLayer> OF=Util.memoize(skin->RenderLayer.of("celestialfall_stone_free_body",
            VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,VertexFormat.DrawMode.QUADS,256,true,true,
            MultiPhaseParameters.builder().program(PROGRAM).texture(new Texture(skin,false,false)).transparency(TRANSLUCENT_TRANSPARENCY)
                .cull(DISABLE_CULLING).lightmap(ENABLE_LIGHTMAP).overlay(ENABLE_OVERLAY_COLOR).build(true)));
    }
}
