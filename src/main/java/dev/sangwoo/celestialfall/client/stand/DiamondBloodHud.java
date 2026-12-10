package dev.sangwoo.celestialfall.client.stand;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.sangwoo.celestialfall.CelestialFall;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

/**
 * The blood over the screen of whom Crazy Diamond's splash struck (2.173.0, the user's words: "1초동안 피가 화면을 가려"):
 * for BLIND_TICKS (a second) after it landed on them as heard here, a screen of blood (tools/stand/make_blood.py: pools,
 * splashes, drops and drips, a dark red edge) comes in at once and fades out over its last quarter second, its drips
 * running down as it goes (a second texture coming in over the first). Under the HUD (InGameHudMixin draws it first of
 * the HUD: the hearts, the hotbar and the cooldowns stay readable; CinematicHud, when the game draws no HUD), not in a
 * cutscene. (The first multiplayer check had it drawn after the HUD, over the hearts and the player list.)
 */
public final class DiamondBloodHud {
    private DiamondBloodHud(){}
    static final Identifier[] SCREEN={CelestialFall.id("textures/gui/crazy_diamond_blood_screen_0.png"),CelestialFall.id("textures/gui/crazy_diamond_blood_screen_1.png")};
    /** The textures' size (pixels). */
    static final int W=1024,H=576;

    public static void render(float delta){
        float a=DiamondBlood.blind(delta);if(a<=.003f)return;
        var mc=MinecraftClient.getInstance();
        int w=mc.getWindow().getScaledWidth(),h=mc.getWindow().getScaledHeight();
        float run=DiamondBlood.blindRun(delta);
        var c=new DrawContext(mc,mc.getBufferBuilders().getEntityVertexConsumers());
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();RenderSystem.disableDepthTest();
        c.setShaderColor(1,1,1,a*(1-.6f*run));
        c.drawTexture(SCREEN[0],0,0,w,h,0,0,W,H,W,H);
        if(run>.003f){c.setShaderColor(1,1,1,a*run);c.drawTexture(SCREEN[1],0,0,w,h,0,0,W,H,W,H);}
        c.setShaderColor(1,1,1,1);
        c.draw();
        RenderSystem.enableDepthTest();
    }
}
