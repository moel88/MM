package dev.sangwoo.celestialfall.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Runs in GUI projection even with F1 enabled, before pause/chat screens. */
public final class CinematicHud {
    private CinematicHud() {}
    public static void render(float delta) {
        var mc=MinecraftClient.getInstance();
        // (2.143.0) the samurai's G: its flat frames over the screen, and the white the world comes back through
        dev.sangwoo.celestialfall.client.samurai.SamuraiInk.render(delta);
        // (2.173.0) Crazy Diamond's blood over the screen of whom its splash struck, a second (not in a cutscene): under the
        // HUD (InGameHudMixin draws it first of the HUD); here only when the game draws no HUD (F1, no screen up)
        // ((2.235.0) and time going, over the screen of King Crimson's user)
        if(!CinematicDirector.isActive()&&mc.options.hudHidden&&mc.currentScreen==null){
            dev.sangwoo.celestialfall.client.stand.DiamondBloodHud.render(delta);
            dev.sangwoo.celestialfall.client.stand.CrimsonEraseHud.render(delta);
            dev.sangwoo.celestialfall.client.stand.CrimsonEpitaphHud.render(delta);
        }
        // (2.87.0) Lee So-sang's G: a moment of black as its cutscene cuts back to the game, under the HUD (the videos')
        float black=dev.sangwoo.celestialfall.client.isosang.IsosangCinema.afterBlack(delta);
        if(black>.003f&&!CinematicDirector.isActive()){
            var bc=new DrawContext(mc,mc.getBufferBuilders().getEntityVertexConsumers());
            bc.fill(0,0,mc.getWindow().getScaledWidth(),mc.getWindow().getScaledHeight(),Math.round(black*255)<<24);bc.draw();
        }
        if(!CinematicDirector.isActive())return;
        // (2.87.0) Lee So-sang's G: the shots of her hand turned back left for right, as the videos' (GMirror)
        dev.sangwoo.celestialfall.client.isosang.IsosangCinema.mirror(delta);
        // (2.238.0) King Crimson's clone struck from within a cutscene (Kageno's H): time going, over its shots too
        dev.sangwoo.celestialfall.client.stand.CrimsonEraseHud.struckInCutscene(delta);
        var c=new DrawContext(mc,mc.getBufferBuilders().getEntityVertexConsumers());
        // Star Platinum's beatdown (2.64.0): black bars sliding in from the top and the bottom as its cutscene begins
        if(dev.sangwoo.celestialfall.client.stand.StandBeatdown.cinematic()!=null)letterbox(mc,c,dev.sangwoo.celestialfall.client.stand.StandBeatdown.bars(delta));
        // (2.150.0) Gold Experience's beatdown: the same bars (2.161.0: none, as the user's video has none; the video's
        // lines down the eyes' sides, the black after them, the lines into the last blow and through their flight)
        else if(dev.sangwoo.celestialfall.client.stand.GoldBeatdown.cinematic()!=null)dev.sangwoo.celestialfall.client.stand.GoldBeatdown.overlay(c,delta);
        // (2.176.0) Crazy Diamond's beatdown (2.179.0: nothing over it: its shots are of the world, as they are)
        // (2.181.0: from its own eyes, lines rushing in at them)
        else if(dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.cinematic()!=null)dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.overlay(c,delta);
        // (2.212.0) Stone Free's beatdown (its painted backgrounds are the world's: StoneStage); (2.213.0) over its face
        // shot, lines rushing in from the edges
        else if(dev.sangwoo.celestialfall.client.stand.StoneBeatdown.cinematic()!=null)dev.sangwoo.celestialfall.client.stand.StoneBeatdown.overlay(c,delta);
        // (Kageno's: nothing over it but its hit count, below as every cutscene's)
        else if(StandClient.cinematic()!=null){}
        // (the samurai's G, 2.143.0: its own frames are drawn above)
        else if(dev.sangwoo.celestialfall.client.samurai.SamuraiClient.cinematic()!=null){}
        else if(HeavenClient.cinematic()!=null)HeavenHud.render(c,delta);
        else if(AtomicClient.cinematic()!=null)AtomicHud.render(c,delta);
        // Lee So-sang's G (2.83.0): its frame dims as its cutscene ends, as the videos'
        else if(dev.sangwoo.celestialfall.client.isosang.IsosangCinema.active()){
            float d=dev.sangwoo.celestialfall.client.isosang.IsosangCinema.dim(delta);
            if(d>.003f)c.fill(0,0,mc.getWindow().getScaledWidth(),mc.getWindow().getScaledHeight(),Math.round(d*255)<<24);
            // the user's 2.87.0 preview: the videos' wide (21:9) frame between black bars in the cutscene
            letterbox(mc,c,dev.sangwoo.celestialfall.client.isosang.IsosangCinema.bars());
        }
        else CelestialHud.render(c,delta);
        // every cutscene shows its viewer's hit count, where the HUD has it (2.108.0: Kageno's H's alone did)
        // (not over the samurai's G's flat frames, 2.143.0: nothing is on them but their ink)
        if(!dev.sangwoo.celestialfall.client.samurai.SamuraiClient.flat())HitCounterHud.render(c,delta);
        c.draw();
    }
    /** Black bars {@code bar} of the screen's height each at the top and the bottom, to the window's own pixel (not the GUI's coarser one) as they slide. */
    static void letterbox(MinecraftClient mc,DrawContext c,float bar){
        if(bar<=0)return;
        var window=mc.getWindow();int w=window.getFramebufferWidth(),h=window.getFramebufferHeight();
        int px=Math.round(bar*h);if(px<=0)return;
        float k=(float)(1/window.getScaleFactor());
        var m=c.getMatrices();m.push();m.scale(k,k,1);
        c.fill(0,0,w,px,0xff000000);c.fill(0,h-px,w,h,0xff000000);
        m.pop();
    }
}
