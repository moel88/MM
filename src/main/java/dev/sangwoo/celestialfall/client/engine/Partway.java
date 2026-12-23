package dev.sangwoo.celestialfall.client.engine;

import dev.sangwoo.celestialfall.CelestialFall;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;
import javax.sound.sampled.AudioFormat;
import net.fabricmc.fabric.api.client.sound.v1.FabricSoundInstance;
import net.minecraft.client.sound.AbstractSoundInstance;
import net.minecraft.client.sound.AudioStream;
import net.minecraft.client.sound.Sound;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundLoader;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.client.sound.TickableSoundInstance;
import net.minecraft.client.sound.WeightedSoundSet;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.random.Random;

/**
 * A recording heard from partway on (2.238.0). Some skills have one recording for the whole of them (a rush's cry,
 * Kageno's skills): time erased out of such a skill (TimeSkips) is erased out of its recording too, which goes on from
 * where the skill is by then ({@link Voice}). Skills whose sounds are cues on their clock need nothing: the cues between
 * are never reached.
 * <p>
 * Only a sound read as a stream can be read past its start, and the game asks one for its stream only if sounds.json has
 * it streamed. Those recordings are not (they are kept in memory, to begin at once), so what begins partway is played as
 * a streamed sound of the same file ({@link #streamed}): sounds.json needs no second entry for it.
 */
public final class Partway {
    private Partway(){}
    /** The sound to play from partway on: the same file, streamed. */
    public static Sound streamed(Sound s){
        return s==null||s==SoundManager.MISSING_SOUND||s==SoundManager.INTENTIONALLY_EMPTY_SOUND||s.isStreamed()?s
            :new Sound(s.getIdentifier().toString(),s.getVolume(),s.getPitch(),s.getWeight(),Sound.RegistrationType.FILE,true,false,s.getAttenuation());
    }
    /** A streamed sound's stream, read past its first {@code seconds}. */
    public static CompletableFuture<AudioStream> stream(SoundLoader loader,Identifier id,boolean repeat,float seconds){
        var stream=loader.loadStreamed(id,repeat);
        return seconds>0?stream.thenApply(in->new Skipped(in,seconds)):stream;
    }
    /** A sound's stream read past its first {@code seconds} (whole frames): the rest comes as it would have. */
    public static final class Skipped implements AudioStream {
        private final AudioStream in;private long left;
        public Skipped(AudioStream in,float seconds){
            this.in=in;var f=in.getFormat();
            left=f.getFrameSize()>0&&seconds>0?(long)(seconds*f.getSampleRate())*f.getFrameSize():0;
        }
        @Override public AudioFormat getFormat(){return in.getFormat();}
        @Override public ByteBuffer getBuffer(int size) throws IOException{
            while(left>0){
                var b=in.getBuffer(size);
                // (it ran out first: as it ends)
                if(b==null||!b.hasRemaining()){left=0;return b;}
                if(b.remaining()>left){b.position(b.position()+(int)left);left=0;return b;}
                left-=b.remaining();
            }
            return in.getBuffer(size);
        }
        @Override public void close() throws IOException{in.close();}
    }
    /**
     * A skill's recording as it goes on from {@code seconds} into it: not placed in the world (as loud as it is here,
     * {@code volume}), as those of the skills are; it can fade (its skill stopped short).
     */
    public static final class Voice extends AbstractSoundInstance implements TickableSoundInstance,FabricSoundInstance {
        /** How many ticks it takes to fade out. */
        static final int FADE=3;
        private final float full,seconds;private int fading=-1;private boolean done;
        public Voice(String sound,float volume,float seconds){
            super(CelestialFall.id(sound),SoundCategory.PLAYERS,Random.create());
            this.volume=full=volume;this.seconds=seconds;pitch=1;attenuationType=SoundInstance.AttenuationType.NONE;relative=true;x=y=z=0;
        }
        public void fade(){if(fading<0)fading=0;}
        @Override public WeightedSoundSet getSoundSet(SoundManager manager){var set=super.getSoundSet(manager);sound=streamed(sound);return set;}
        @Override public CompletableFuture<AudioStream> getAudioStream(SoundLoader loader,Identifier id,boolean repeatInstantly){return stream(loader,id,repeatInstantly,seconds);}
        @Override public boolean canPlay(){return !done;}
        @Override public boolean isDone(){return done;}
        @Override public void tick(){
            if(fading<0)return;
            fading++;volume=full*Math.max(0,1-fading/(float)FADE);
            if(fading>=FADE)done=true;
        }
    }
}
