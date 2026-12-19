package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.AbstractSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.TickableSoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.joml.Vector3f;

/**
 * Stone Free's H's sounds as each client plays them (2.211.0): the three the user sent, each a screen recording with one
 * sound in it ("이 효과음은 방출할때", "이 효과음은 뫼비우스의 띠가 순환하는 소리 가까이 화면을 뫼비우스의 띠 쪽으로 대야 들림", "이 소리는
 * 뫼비우스띠의 공격이 막히는 소리"; tools/stand/cut_stone_h_sounds.py cuts them, third_party/stone-free-h-sounds/SOURCES.md
 * has where they are from). As the stands' other sounds they are not placed in the world (GoldSounds):
 * <ul>
 * <li>{@link #BLOCK}: a blow stopped by the strip, the moment it comes (the server's word that it slid along it), loud for
 * its user and its striker, fading out to GoldSounds.CARRY blocks for everyone else;</li>
 * <li>{@link #RELEASE}: the strip let go, flung out, the moment it is (the server's word; the same tick as the blow:
 * "바로 방출, 터지는 곳부터", its file beginning at its burst), loud for its user and whom it struck, fading out for the
 * rest;</li>
 * <li>{@link #CIRCULATE}: its light going round it, all the while it shows, heard only with the camera near it: all of it
 * within NEAR blocks of the strip, nothing past FAR (the game's camera is 5.5 blocks off by default: drawn in to it, or
 * looking from one's own eyes, it is heard). Longer than its file, the file is begun again OVERLAP before its end, the
 * two overlapping: its own tail fading as the next one's beginning rises.</li>
 * </ul>
 */
public final class StoneMobiusSounds {
    private StoneMobiusSounds(){}
    static final String RELEASE="stone_free_mobius_release",CIRCULATE="stone_free_mobius_circulate",BLOCK="stone_free_mobius_block";
    /** How loud each is (all three at -1 dB at their peaks: the release the loudest of them, its going round about as loud, kept under it). */
    static final float RELEASE_VOLUME=1,BLOCK_VOLUME=1,CIRCULATE_VOLUME=.6f;
    /** The circulating sound's length (seconds: its file's), and how long before its end it is begun again. */
    static final float CIRCULATE_LENGTH=8.609f,OVERLAP=.9f;
    /** How near the camera must be to the strip to hear it going round (blocks): all of it within NEAR, nothing past FAR. */
    static final double NEAR=.9,FAR=3;

    /** A blow stopped by {@code s}: its sound now. {@code ours}: this client's player is its user or its striker. */
    static void block(MinecraftClient mc,boolean ours,Vec3d user){
        GoldSounds.play(mc,BLOCK,BLOCK_VOLUME*GoldSounds.volume(mc,ours,user),1);
    }
    /** {@code s} let go, flung out: its sound now. {@code ours}: this client's player is its user or one it struck. */
    static void release(MinecraftClient mc,boolean ours,Vec3d user){
        GoldSounds.play(mc,RELEASE,RELEASE_VOLUME*GoldSounds.volume(mc,ours,user),1);
    }

    /** A strip's light going round it, as loud as {@link Circling} says each tick (it plays silent while the camera is far off: heard as it comes near). */
    static final class Hum extends AbstractSoundInstance implements TickableSoundInstance {
        private boolean done;private int fading=-1;private float full;
        Hum(){
            super(CelestialFall.id(CIRCULATE),SoundCategory.PLAYERS,Random.create());
            volume=0;attenuationType=SoundInstance.AttenuationType.NONE;relative=true;x=y=z=0;
        }
        /** How loud it is now (0 to 1). */
        void loud(float v){full=v;if(fading<0)volume=v;}
        /** How loud it was last told to be. */
        float loudness(){return full;}
        /** Faded out over GoldSounds.FADE ticks, and done. */
        void fade(){if(fading<0)fading=0;}
        @Override public boolean shouldAlwaysPlay(){return true;}
        @Override public boolean canPlay(){return !done;}
        @Override public boolean isDone(){return done;}
        @Override public void tick(){
            if(fading<0)return;
            fading++;volume=full*Math.max(0,1-fading/(float)GoldSounds.FADE);
            if(fading>=GoldSounds.FADE)done=true;
        }
    }
    /** One strip's sound of its light going round it: the one playing, the one before it playing out, and when on its clock this one was begun. */
    private static final class Circling {
        final long start;Hum now,before;float begun;
        Circling(long start){this.start=start;}
        void fade(){if(now!=null)now.fade();if(before!=null)before.fade();}
    }
    private static final Map<UUID,Circling> CIRCLING=new HashMap<>();

    /** Each tick: every strip that shows has its going round heard, as near as the camera is to it. */
    static void tick(MinecraftClient mc,Map<UUID,StoneMobius.Strip> strips){
        if(mc.world==null||mc.player==null){clear(mc);return;}
        for(var it=CIRCLING.entrySet().iterator();it.hasNext();){
            var e=it.next();var s=strips.get(e.getKey());
            if(s==null||s.start!=e.getValue().start||!s.shows(s.age(0))){e.getValue().fade();it.remove();}
        }
        for(var e:strips.entrySet()){
            var s=e.getValue();float t=s.age(0);
            if(t<0||!s.shows(t))continue;
            var c=CIRCLING.get(e.getKey());
            if(c==null){
                // (only begun while it holds: one heard of as it ended is not)
                if(!s.on())continue;
                c=new Circling(s.start);CIRCLING.put(e.getKey(),c);
            }
            // begun as it is made, and again OVERLAP before each runs out while it holds
            if(s.on()&&(c.now==null||t-c.begun>=CIRCULATE_LENGTH-OVERLAP)){
                c.before=c.now;c.now=new Hum();c.begun=t;
                mc.getSoundManager().play(c.now);
            }
            float v=loud(mc,e.getKey(),s,t);
            if(c.now!=null)c.now.loud(v);
            if(c.before!=null){if(t-c.begun>OVERLAP+.2f)c.before=null;else c.before.loud(v);}
        }
    }
    /** How loud strip {@code s} of {@code id}'s going round is here at {@code t}: as much of it as shows, all of it with the camera within NEAR of it, nothing past FAR. */
    static float loud(MinecraftClient mc,UUID id,StoneMobius.Strip s,float t){
        var camera=mc.gameRenderer==null?null:mc.gameRenderer.getCamera();
        if(camera==null||!camera.isReady()||mc.world==null)return 0;
        Vec3d at=where(mc,id,s);if(at==null)return 0;
        double d=camera.getPos().distanceTo(at);
        return (float)(CelestialFall.CONFIG.effectVolume*CIRCULATE_VOLUME*s.shown(t)*near(d));
    }
    /** How much of it is heard {@code d} blocks off: all of it within NEAR, nothing past FAR, smooth between. */
    static double near(double d){
        double x=Math.max(0,Math.min(1,(d-NEAR)/(FAR-NEAR)));
        return 1-x*x*(3-2*x);
    }
    /** Where the strip is: the middle of its big eight on its user's chest (as drawn last, or as it would be drawn), or null if its user is not here. */
    private static Vec3d where(MinecraftClient mc,UUID id,StoneMobius.Strip s){
        var user=mc.world.getPlayerByUuid(id);if(user==null)return null;
        var space=s.wornAt>=StoneMobius.frames()-2?s.worn:StoneMobiusFx.upright(user,user.getPos(),1);
        var v=space.transformPosition(new Vector3f(StoneEight.BIG.r(),0,StoneEight.FACE),new Vector3f());
        return new Vec3d(v.x,v.y,v.z);
    }
    /** The world left: everything stopped at once. */
    static void clear(MinecraftClient mc){
        for(var c:CIRCLING.values()){
            if(c.now!=null)mc.getSoundManager().stop(c.now);
            if(c.before!=null)mc.getSoundManager().stop(c.before);
        }
        CIRCLING.clear();
    }
    /** For the checks: how many strips are heard going round, and how loud the loudest is here now. */
    public static String describe(){
        float most=0;for(var c:CIRCLING.values())if(c.now!=null)most=Math.max(most,c.now.loudness());
        return CIRCLING.size()+","+String.format(java.util.Locale.ROOT,"%.2f",most);
    }
}
