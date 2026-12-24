package dev.sangwoo.celestialfall.mixin.client;

import dev.sangwoo.celestialfall.client.stand.StandBeatdown;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Star Platinum's beatdown (2.64.0): the one struck is drawn where its cutscene shows them (StandBeatdown.offset), held,
 * thrown up, rushed in the air and sent flying, while they are held where they were: their model, name, fire and aura
 * go there together (the dispatcher moves an entity's drawing by its renderer's offset), and they are drawn wherever
 * that is, even where they are is out of sight; not at all while the cutscene's shot is from their own eyes (2.66.0).
 * While a client's camera is a cutscene's, nobody's name is drawn over their head there (2.66.0).
 */
@Mixin(EntityRenderer.class)
public abstract class BeatdownRenderMixin {
    @Inject(method="getPositionOffset",at=@At("RETURN"),cancellable=true)
    private void botand$beatdownPlace(Entity e,float delta,CallbackInfoReturnable<Vec3d> ci){
        // (2.148.0) their own soul drawn where it walks: none of the body's offsets
        if(dev.sangwoo.celestialfall.client.stand.SoulClient.drawing(e)||dev.sangwoo.celestialfall.client.stand.CrimsonBodies.drawing(e))return;
        var offset=StandBeatdown.offset(e,delta);if(offset!=null)ci.setReturnValue(ci.getReturnValue().add(offset));
        // (2.212.0) Stone Free's beatdown: the one struck knocked back, thrown up and sewn to the wall where its cutscene shows them
        var sewn=dev.sangwoo.celestialfall.client.stand.StoneBeatdown.offset(e,delta);if(sewn!=null)ci.setReturnValue(ci.getReturnValue().add(sewn));
        // (2.112.0) X Chara's G's strange space: the one marked hangs across from its user
        var space=dev.sangwoo.celestialfall.client.xchara.XCharaClient.offset(e,delta);if(space!=null)ci.setReturnValue(ci.getReturnValue().add(space));
        // (2.143.0) the samurai's G: its user where the server put them at once (beyond the one marked in its side shots), the one marked where they are held
        var flash=dev.sangwoo.celestialfall.client.samurai.SamuraiClient.offset(e,delta);if(flash!=null)ci.setReturnValue(ci.getReturnValue().add(flash));
        // (2.125.0) X Chara's double: the one seized is lifted, flung and held in the wall
        var thrown=dev.sangwoo.celestialfall.client.xchara.CloneClient.offset(e,delta);if(thrown!=null)ci.setReturnValue(ci.getReturnValue().add(thrown));
        // (2.127.0) X Chara's pull: the one pulled is drawn where the server put them at once
        var pulled=dev.sangwoo.celestialfall.client.xchara.PullClient.offset(e,delta);if(pulled!=null)ci.setReturnValue(ci.getReturnValue().add(pulled));
        // (2.138.0) X Chara's teleport: its user is drawn where the server put them at once
        var blinked=dev.sangwoo.celestialfall.client.xchara.BlinkClient.offset(e,delta);if(blinked!=null)ci.setReturnValue(ci.getReturnValue().add(blinked));
        // (2.128.0) X Chara's slam: its user is drawn up in the air over where they stand, down its dive and where it came down
        var slammed=dev.sangwoo.celestialfall.client.xchara.OverwriteSlam.offset(e.getUuid(),delta);if(slammed!=null)ci.setReturnValue(ci.getReturnValue().add(slammed));
        // (2.129.0) X Chara's three cuts going forward first: drawn along the way while they stand where they began
        var cutting=dev.sangwoo.celestialfall.client.xchara.EdgeCutter.offset(e.getUuid(),delta);if(cutting!=null)ci.setReturnValue(ci.getReturnValue().add(cutting));
        // (2.170.1) Crazy Diamond's rush: whom its fists land on knocked back by each as it lands
        var knocked=dev.sangwoo.celestialfall.client.stand.DiamondRushHits.offset(e,delta);if(knocked!=null)ci.setReturnValue(ci.getReturnValue().add(knocked));
        // (2.171.0) Crazy Diamond's R: whom a piece of the floor drags home, drawn on its way at once
        var dragged=dev.sangwoo.celestialfall.client.stand.DiamondPunch.offset(e,delta);if(dragged!=null)ci.setReturnValue(ci.getReturnValue().add(dragged));
        // (2.182.0) Crazy Diamond's H: whom it threw, drawn up and down their flight at once
        var flung=dev.sangwoo.celestialfall.client.stand.DiamondBreak.offset(e,delta);if(flung!=null)ci.setReturnValue(ci.getReturnValue().add(flung));
        // (2.235.0) King Crimson's R held: whom its arm is through, drawn on it however their place comes over the line
        var pierced=dev.sangwoo.celestialfall.client.stand.CrimsonErase.offset(e,delta);if(pierced!=null)ci.setReturnValue(ci.getReturnValue().add(pierced));
        // (2.241.0) King Crimson's E: whom its heavy blows land on knocked about by each
        var struck=dev.sangwoo.celestialfall.client.stand.CrimsonHeavy.offset(e,delta);if(struck!=null)ci.setReturnValue(ci.getReturnValue().add(struck));
        // (2.242.0) King Crimson's T: whoever struck into it kept where they struck from, however their place comes over the line
        var countered=dev.sangwoo.celestialfall.client.stand.CrimsonCounter.offset(e,delta);if(countered!=null)ci.setReturnValue(ci.getReturnValue().add(countered));
    }
    /** No names over anyone's head while this client's camera is a beatdown's cutscene's (2.66.0: its close shots had the one struck's name fill the frame), as its HUD is hidden. */
    @Inject(method="render(Lnet/minecraft/entity/Entity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",at=@At("HEAD"),cancellable=true)
    private void botand$beatdownNames(Entity e,float yaw,float delta,MatrixStack matrices,VertexConsumerProvider vertices,int light,CallbackInfo ci){
        if(StandBeatdown.cinematic()!=null||dev.sangwoo.celestialfall.client.stand.GoldBeatdown.cinematic()!=null||dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.cinematic()!=null||dev.sangwoo.celestialfall.client.stand.StoneBeatdown.cinematic()!=null||dev.sangwoo.celestialfall.client.xchara.XCharaClient.cinematic()!=null||dev.sangwoo.celestialfall.client.samurai.SamuraiClient.cinematic()!=null)ci.cancel();
        // (2.127.0) nor over a body drawn again as X Chara's pull's flat silhouette
        else if(dev.sangwoo.celestialfall.client.xchara.PullClient.silhouetting())ci.cancel();
    }
    @Inject(method="shouldRender",at=@At("HEAD"),cancellable=true)
    private void botand$beatdownSeen(Entity e,Frustum frustum,double x,double y,double z,CallbackInfoReturnable<Boolean> ci){
        // (2.236.0) King Crimson's user in the time they erased is drawn by it (see-through), and one whose clone was just struck is not there yet
        if(dev.sangwoo.celestialfall.client.stand.CrimsonClone.hides(e)){ci.setReturnValue(false);return;}
        // (2.66.0: not drawn while its shot is from their own eyes)
        if(StandBeatdown.hidden(e)){ci.setReturnValue(false);return;}
        // (2.212.0) Stone Free's beatdown: nobody but its two in its painted shots, nor whoever the camera is inside
        if(dev.sangwoo.celestialfall.client.stand.StoneBeatdown.hidden(e)){ci.setReturnValue(false);return;}
        // (2.83.0) Lee So-sang's G's own space: nobody else is in it (GStage)
        if(dev.sangwoo.celestialfall.client.isosang.GStage.hides(e)){ci.setReturnValue(false);return;}
        // (2.112.0) X Chara's G's strange space: only its two in it, drawn where it shows them
        if(dev.sangwoo.celestialfall.client.xchara.XCharaClient.hides(e)){ci.setReturnValue(false);return;}
        if(dev.sangwoo.celestialfall.client.xchara.XCharaClient.staged(e)){ci.setReturnValue(true);return;}
        // (2.143.0) the samurai's G's cutscene: nobody in its flat frames (its two are drawn there as flat shapes), its two wherever it shows them otherwise
        if(dev.sangwoo.celestialfall.client.samurai.SamuraiClient.hides(e)){ci.setReturnValue(false);return;}
        if(dev.sangwoo.celestialfall.client.samurai.SamuraiClient.staged(e)){ci.setReturnValue(true);return;}
        // (2.93.0) Lee So-sang's Z: she is the orb of light as she flies from one of her formation's swords to another (SwordStep)
        if(dev.sangwoo.celestialfall.client.isosang.SwordStep.hides(e)){ci.setReturnValue(false);return;}
        // (the user's 2.87.0 preview) she is drawn wherever the cutscene's camera looks, posed in its shot (GStage.staged)
        if(dev.sangwoo.celestialfall.client.isosang.GStage.staged(e)){ci.setReturnValue(true);return;}
        // (2.125.0) X Chara's double: the one marked drawn again beside its user, and drawn where the throw has them
        if(dev.sangwoo.celestialfall.client.xchara.CloneClient.doubling(e)){ci.setReturnValue(true);return;}
        var thrown=dev.sangwoo.celestialfall.client.xchara.CloneClient.offset(e,1);
        if(thrown!=null&&frustum.isVisible(e.getBoundingBox().offset(thrown).expand(1.5))){ci.setReturnValue(true);return;}
        var pulled=dev.sangwoo.celestialfall.client.xchara.PullClient.offset(e,1);
        if(pulled!=null&&frustum.isVisible(e.getBoundingBox().offset(pulled).expand(1))){ci.setReturnValue(true);return;}
        var blinked=dev.sangwoo.celestialfall.client.xchara.BlinkClient.offset(e,1);
        if(blinked!=null&&frustum.isVisible(e.getBoundingBox().offset(blinked).expand(1))){ci.setReturnValue(true);return;}
        var dragged=dev.sangwoo.celestialfall.client.stand.DiamondPunch.offset(e,1);
        if(dragged!=null&&frustum.isVisible(e.getBoundingBox().offset(dragged).expand(1))){ci.setReturnValue(true);return;}
        var flung=dev.sangwoo.celestialfall.client.stand.DiamondBreak.offset(e,1);
        if(flung!=null&&frustum.isVisible(e.getBoundingBox().offset(flung).expand(1))){ci.setReturnValue(true);return;}
        var pierced=dev.sangwoo.celestialfall.client.stand.CrimsonErase.offset(e,1);
        if(pierced!=null&&frustum.isVisible(e.getBoundingBox().offset(pierced).expand(1))){ci.setReturnValue(true);return;}
        var countered=dev.sangwoo.celestialfall.client.stand.CrimsonCounter.offset(e,1);
        if(countered!=null&&frustum.isVisible(e.getBoundingBox().offset(countered).expand(1))){ci.setReturnValue(true);return;}
        var sewn=dev.sangwoo.celestialfall.client.stand.StoneBeatdown.offset(e,1);
        if(sewn!=null&&frustum.isVisible(e.getBoundingBox().offset(sewn).expand(1.5))){ci.setReturnValue(true);return;}
        var offset=StandBeatdown.offset(e,1);
        if(offset!=null&&frustum.isVisible(e.getBoundingBox().offset(offset).expand(1)))ci.setReturnValue(true);
    }
}
