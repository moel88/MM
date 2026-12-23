package dev.sangwoo.celestialfall.client;
import dev.sangwoo.celestialfall.CelestialFall;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.*;
import net.minecraft.sound.SoundCategory;
import java.util.*;
import static dev.sangwoo.celestialfall.stand.KagenoRules.*;

/** Original effects; H intentionally retains its original music. State refreshes never replay cues; Q owns a separate music instance. */
final class KagenoAudio {
    private static final Map<UUID,SoundInstance> PLAYING=new HashMap<>();
    /**
     * M1: client ticks before a hit's sound starts and where its attack sits in it (seconds). A sound held back a tick
     * or more starts on a client tick, the grid the cast clock counts on; one played at once starts whenever the packet
     * is handled, up to a tick late.
     */
    static final int M1_LEAD=1;
    static final float M1_ATTACK=.25f;
    private KagenoAudio(){}
    static void begin(StandClient.Cast c){
        var mc=MinecraftClient.getInstance();if(mc.player==null||c.age(0)>3||PLAYING.containsKey(c.id()))return;
        String name=name(c);if(name==null)return;
        float volume=volume(mc,c);
        // (2.160.0) one drawn here ahead of the server's word may be undone: its sound then fades (Voice); (2.238.0) so may one
        // time can be erased out of (skip), however it came here
        SoundInstance sound=KagenoCastClient.predicted(c.id())||skips(c.skill())?new Voice(CelestialFall.id("kageno_"+name),volume)
            :new PositionedSoundInstance(CelestialFall.id("kageno_"+name),SoundCategory.PLAYERS,volume,1,net.minecraft.util.math.random.Random.create(),false,0,SoundInstance.AttenuationType.NONE,0,0,0,true);
        // Start offsets measured by cross-correlating each recording with the 60 fps review's audio
        // (spectral flux, r = 0.64-0.93): the sounds belong this long after the first motion frame.
        // E's is the user's own recording, trimmed to start with the cast: its first sound falls on the neon flare,
        // the barrage's end on the pull-back and the blast on the finisher. T held's was re-cut to its remade timeline
        // (tools/kageno/recut_rush.py) and starts with the cast too. Each M1 hit's sound has its attack M1_ATTACK
        // seconds in (tools/kageno/recut_m1.py) and starts M1_LEAD ticks after the cast, so the attack lands on the
        // hit's impact (user report, 2.38.2: it was heard 0.3-0.45 s after the blade connected).
        int delay=Math.max(0,lead(c.skill())-(int)c.age(0));
        PLAYING.put(c.id(),sound);if(delay>0)mc.getSoundManager().play(sound,delay);else mc.getSoundManager().play(sound);
    }
    private static String name(StandClient.Cast c){return switch(c.skill()){case M1->"m1_"+c.combo();case E->"e";case R->"r";case T->"t";case RUSH->"rush";case Y->"y";case H->"h";default->null;};}
    private static float volume(MinecraftClient mc,StandClient.Cast c){return (float)(CelestialFall.CONFIG.effectVolume*(c.includes(mc.player.getUuid())?1:Math.max(0,1-mc.player.getPos().distanceTo(c.origin())/40)));}
    /** How long after the cast began its recording starts (ticks: see {@link #begin}). */
    private static int lead(int skill){return switch(skill){case M1->M1_LEAD;case R->7;case T,Y->12;case H->3;default->0;};}
    /**
     * (2.238.0) Time was erased out of {@code c} (engine/TimeSkips; its clock taken on already): the recording of a skill
     * whose own was, if it was playing here, fades and goes on from where the skill is now. (M1's rings out, over in a
     * moment; T's is its fire's, which keeps its own time.)
     */
    static void skip(StandClient.Cast c){
        var mc=MinecraftClient.getInstance();
        if(mc.player==null||!skips(c.skill())||!PLAYING.containsKey(c.id()))return;
        fade(c.id());
        var sound=new dev.sangwoo.celestialfall.client.engine.Partway.Voice("kageno_"+name(c),volume(mc,c),Math.max(0,(c.age(0)-lead(c.skill()))/20f));
        PLAYING.put(c.id(),sound);mc.getSoundManager().play(sound);
    }
    static void stop(UUID id){var sound=PLAYING.remove(id);if(sound instanceof Voice v)v.done=true;if(sound!=null)MinecraftClient.getInstance().getSoundManager().stop(sound);}
    /**
     * (2.160.0) The sound of a cast drawn here that the server did not begin (KagenoCastClient): faded out over
     * {@link Voice#FADE} ticks, or never started if it was still held back (a sound stopped before its delayed start
     * would still start, SoundSystem's start ticks).
     */
    static void fade(UUID id){
        var sound=PLAYING.remove(id);
        if(sound instanceof Voice v)v.fade();else if(sound instanceof dev.sangwoo.celestialfall.client.engine.Partway.Voice v)v.fade();
        else if(sound!=null)MinecraftClient.getInstance().getSoundManager().stop(sound);
    }
    /**
     * (2.160.0) A cast's recording as {@link #begin} plays it (heard everywhere at one loudness, set as it starts), that
     * can fade: the sound of a cast drawn on its user's client ahead of the server's word.
     */
    static final class Voice extends AbstractSoundInstance implements TickableSoundInstance {
        static final int FADE=3;
        private final float full;private int fading=-1;private boolean done,begun,early;
        Voice(net.minecraft.util.Identifier id,float volume){
            super(id,SoundCategory.PLAYERS,net.minecraft.util.math.random.Random.create());
            this.volume=full=volume;pitch=1;attenuationType=SoundInstance.AttenuationType.NONE;relative=true;x=y=z=0;
        }
        /** Fades it out over FADE ticks; one not started yet never starts. */
        void fade(){if(fading<0){fading=0;if(!begun)early=true;}}
        /** Asked as it starts (and each tick after): true from its start on unless it was faded before it, or is done. */
        @Override public boolean canPlay(){if(done||early)return false;begun=true;return true;}
        @Override public boolean isDone(){return done||early;}
        @Override public void tick(){
            if(fading<0||early)return;
            fading++;volume=full*Math.max(0,1-fading/(float)FADE);
            if(fading>=FADE)done=true;
        }
    }
    /** A cast that ran its full length lets its (delayed) recording finish instead of cutting it. */
    static void finish(UUID id){PLAYING.remove(id);}
    static void retain(Set<UUID> ids){for(var id:new ArrayList<>(PLAYING.keySet()))if(!ids.contains(id))finish(id);}
    static void clear(){for(var id:new ArrayList<>(PLAYING.keySet()))stop(id);}
}
