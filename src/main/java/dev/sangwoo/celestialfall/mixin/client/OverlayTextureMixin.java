package dev.sangwoo.celestialfall.mixin.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.texture.NativeImageBackedTexture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** (2.243.1) The game's overlay texture (the red of being hurt, the white before a burst) has another colour in rows the game leaves unused: the pale red of a body that foresees (CrimsonFlush). */
@Mixin(OverlayTexture.class)
public abstract class OverlayTextureMixin {
    @Shadow @Final private NativeImageBackedTexture texture;
    @Inject(method="<init>",at=@At("TAIL"))
    private void botand$rows(CallbackInfo ci){
        var image=texture.getImage();if(image==null)return;
        dev.sangwoo.celestialfall.client.stand.CrimsonCounter.paintOverlay(image);
        // (as the game has just done it: its second texture's place, then the first's again)
        RenderSystem.activeTexture(33985);texture.bindTexture();
        image.upload(0,0,0,0,0,image.getWidth(),image.getHeight(),false,true,false,false);
        RenderSystem.activeTexture(33984);
    }
}
