package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import javax.sound.sampled.AudioFormat;
import net.fabricmc.fabric.api.client.sound.v1.FabricSoundInstance;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.AbstractSoundInstance;
import net.minecraft.client.sound.AudioStream;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundLoader;
import net.minecraft.client.sound.TickableSoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.random.Random;

/**
 * Long sounds that go with a whole cutscene (2.221.0: Stone Free's G, its music from the moment its opening punch lands
 * and its clip's sound from the cut to ③, StoneBeatdown.SCENE_SOUNDS). Each begins on the tick that reaches its time on
 * the cutscene's clock, as a {@link GoldSounds.Run}'s cue does, and is not placed in the world (as loud as it is here,
 * GoldSounds.volume). One reached late is not let go as a Run's cue heard more than GoldSounds.LATE late is: it is begun
 * where it would be by then (its stream read past what it would have played, {@link Skipped}), so that it still goes
 * with the scene. A client hears of a cutscene late when the server's word is slow to come, or when its clock (the
 * opening punch's, kept on from its own word) has run ahead of a slow server's. Each must be streamed ("stream": true in
 * sounds.json): a sound not streamed is not read through a stream and would begin at its start. A cue's {@code until} is
 * not used (they play out, unless the scene is cut short).
 */
final class SceneSounds {
    final GoldSounds.Cue[] cues;final BitSet played=new BitSet();
    private final List<Sound> playing=new ArrayList<>();
    private boolean cut;
    SceneSounds(GoldSounds.Cue... cues){this.cues=cues;}
    /**
     * Where a cue reached at {@code t} seconds on its clock begins, in seconds of its sound: from its start on the tick
     * that reaches its time (the cues are on whole ticks), else as far in as it is late (at its pitch).
     */
    static float from(GoldSounds.Cue c,float t){float late=t-c.at();return late>.026f?late*c.pitch():0;}
    /** A tick at {@code t} seconds on the cutscene's clock, its sounds {@code volume} loud here (0: out of hearing). */
    void tick(MinecraftClient mc,float t,float volume){
        if(cut)return;
        for(int i=0;i<cues.length;i++){
            var c=cues[i];
            if(played.get(i)||t+.026f<c.at())continue;
            played.set(i);
            if(volume<=.01f)continue;
            var s=new Sound(c.sound(),volume*c.volume(),c.pitch(),from(c,t));
            mc.getSoundManager().play(s);playing.add(s);
        }
        playing.removeIf(Sound::isDone);
    }
    /** Cut short: what plays fades out, and no more comes. */
    void cut(){cut=true;for(var s:playing)s.fade();}
    /** Gone (the world left): stopped at once. */
    void stop(MinecraftClient mc){
        for(var s:playing)if(!s.isDone())mc.getSoundManager().stop(s);
        playing.clear();cut=true;
    }
    /** One of them as it plays: as a GoldSounds.Sound (faded out over GoldSounds.FADE ticks when cut short), begun {@code skip} seconds into its sound. */
    static final class Sound extends AbstractSoundInstance implements TickableSoundInstance,FabricSoundInstance {
        private final float full,skip;private int fading=-1;private boolean done,begun;
        Sound(String id,float volume,float pitch,float skip){
            super(CelestialFall.id(id),SoundCategory.PLAYERS,Random.create());
            this.volume=full=volume;this.pitch=pitch;this.skip=skip;
            attenuationType=SoundInstance.AttenuationType.NONE;relative=true;x=y=z=0;
        }
        void fade(){if(fading<0)fading=0;}
        @Override public boolean canPlay(){return !done&&(fading<0||begun);}
        @Override public boolean isDone(){return done;}
        @Override public void tick(){
            begun=true;
            if(fading<0)return;
            fading++;volume=full*Math.max(0,1-fading/(float)GoldSounds.FADE);
            if(fading>=GoldSounds.FADE)done=true;
        }
        @Override public CompletableFuture<AudioStream> getAudioStream(SoundLoader loader,Identifier id,boolean repeatInstantly){
            var stream=loader.loadStreamed(id,repeatInstantly);
            return skip>0?stream.thenApply(in->new Skipped(in,skip)):stream;
        }
    }
    /** A sound's stream read past its first {@code seconds} (whole frames): the rest comes as it would have. */
    static final class Skipped implements AudioStream {
        private final AudioStream in;private long left;
        Skipped(AudioStream in,float seconds){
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
}
