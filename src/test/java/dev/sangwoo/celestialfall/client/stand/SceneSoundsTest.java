package dev.sangwoo.celestialfall.client.stand;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.sound.AudioStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** (2.221.0) A cutscene's long sounds: heard late, each is begun where it would be by then. */
class SceneSoundsTest {
    /** A stream of {@code frames} frames whose every sample is its frame's number, read {@code chunk} bytes at most at a time (as a game's ogg stream is, in whole frames). */
    static final class Counted implements AudioStream {
        final AudioFormat format;final int frames,chunk;int next;boolean closed;
        Counted(int rate,int channels,int frames,int chunk){format=new AudioFormat(rate,16,channels,true,false);this.frames=frames;this.chunk=chunk;}
        @Override public AudioFormat getFormat(){return format;}
        @Override public ByteBuffer getBuffer(int size){
            int frame=format.getFrameSize(),n=Math.max(0,Math.min(Math.min(size,chunk)/frame,frames-next));
            var b=ByteBuffer.allocate(n*frame).order(ByteOrder.LITTLE_ENDIAN);
            for(int i=0;i<n;i++,next++)for(int c=0;c<format.getChannels();c++)b.putShort((short)next);
            return b.flip();
        }
        @Override public void close(){closed=true;}
    }
    /** All a stream gives, frame by frame (each frame's first sample), to its end. */
    static int[] read(AudioStream s,int size) throws IOException{
        var out=new java.util.ArrayList<Integer>();int frame=s.getFormat().getFrameSize();
        for(int guard=0;guard<100000;guard++){
            var b=s.getBuffer(size);
            if(b==null||!b.hasRemaining())break;
            assertEquals(0,b.remaining()%frame,"whole frames");
            b.order(ByteOrder.LITTLE_ENDIAN);
            while(b.hasRemaining()){out.add((int)b.getShort());for(int c=1;c<s.getFormat().getChannels();c++)b.getShort();}
        }
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    @Test
    void aCueReachedLateIsBegunAsFarInAsItIsLate(){
        var c=new GoldSounds.Cue(.8f,"stone_free_beatdown_music",1);
        // on the tick that reaches it: from its start
        assertEquals(0,SceneSounds.from(c,.8f));
        assertEquals(0,SceneSounds.from(c,.78f));
        assertEquals(0,SceneSounds.from(c,.82f));
        // a tick late, half a second, three seconds: that far in
        assertEquals(.05f,SceneSounds.from(c,.85f),1e-5f);
        assertEquals(.5f,SceneSounds.from(c,1.3f),1e-5f);
        assertEquals(3f,SceneSounds.from(c,3.8f),1e-5f);
        // at its pitch
        assertEquals(1.5f,SceneSounds.from(new GoldSounds.Cue(1,"x",1,1.5f),2),1e-5f);
    }

    @Test
    void itsStreamIsReadPastWhatItWouldHavePlayed() throws IOException{
        for(int channels=1;channels<=2;channels++)
            for(int chunk:new int[]{4410,1000,64}){
                // a quarter of a second in: from the frame it would be at, every frame after it once, in order, to its end
                var in=new Counted(48000,channels,30000,chunk);
                var s=new dev.sangwoo.celestialfall.client.engine.Partway.Skipped(in,.25f);
                assertEquals(in.getFormat(),s.getFormat());
                int[] got=read(s,4096);
                assertEquals(30000-12000,got.length,channels+" channels, "+chunk);
                for(int i=0;i<got.length;i++)assertEquals((short)(12000+i),got[i],"frame "+i);
                s.close();assertTrue(in.closed);
            }
        // nothing skipped: all of it
        assertEquals(30000,read(new dev.sangwoo.celestialfall.client.engine.Partway.Skipped(new Counted(48000,1,30000,4410),0),4096).length);
        // past its end: it is over at once
        assertEquals(0,read(new dev.sangwoo.celestialfall.client.engine.Partway.Skipped(new Counted(48000,2,30000,4410),1),4096).length);
    }
}
