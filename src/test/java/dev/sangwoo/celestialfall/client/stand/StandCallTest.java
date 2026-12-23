package dev.sangwoo.celestialfall.client.stand;

import java.nio.file.Files;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.client.stand.StandArrowSoundsTest.ogg;
import static dev.sangwoo.celestialfall.client.stand.StandArrowSoundsTest.seconds;
import static dev.sangwoo.celestialfall.client.stand.StandArrowSoundsTest.sounds;
import static dev.sangwoo.celestialfall.client.stand.StandCall.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Star Platinum called out and back (2.72.0): the call as it comes out and the sound of it going as it goes back, only
 * when its user called it so (Q), never when it comes out or goes back otherwise; the two cut recordings in the mod's
 * sounds, mono, the lengths tools/stand/cut_summon.py cut them to. (2.187.0) Crazy Diamond called out and back: its own
 * call as it comes out, the same sound as Star Platinum's as it goes back, as silent otherwise; its cut recording
 * (tools/stand/cut_diamond_summon.py). (2.188.0) Gold Experience the same way: its own
 * call (tools/stand/cut_gold_summon.py), the same sound going back. (2.224.0) Stone Free the same way: its own call,
 * "Stone Free" said softly (tools/stand/cut_stone_sounds.py), the same sound going back, heard as it starts to come out
 * or go back on each client (StonePresence).
 */
class StandCallTest {
    @Test void onlyACallIsHeard(){
        assertEquals(SUMMON,cue(true,true,true),"called out: the call");
        assertEquals(DISMISS,cue(false,false,true),"called back: the sound of it going");
        assertNull(cue(true,true,false),"out otherwise (the arrow's awakening): silent");
        assertNull(cue(false,false,false),"back otherwise (its user dead, asleep, off the map, another stand): silent");
        // this client's own reasons: its user asleep or off the map while the server still has it out (called)
        assertNull(cue(false,true,true));
        assertNull(cue(true,false,true));
    }
    @Test void goldExperienceIsCalledByItsOwnCallAndGoesAsStarPlatinumDoes(){
        assertEquals("gold_experience_summon",GOLD_SUMMON);
        assertNotEquals(SUMMON,GOLD_SUMMON,"its own call, not Star Platinum's");
        assertNotEquals(DIAMOND_SUMMON,GOLD_SUMMON,"nor Crazy Diamond's");
        assertEquals(GOLD_SUMMON,cue(GOLD_SUMMON,true,true,true),"called out: its own call");
        assertEquals(DISMISS,cue(GOLD_SUMMON,false,false,true),"called back: the sound Star Platinum goes with");
        assertEquals(cue(false,false,true),cue(GOLD_SUMMON,false,false,true));
        assertNull(cue(GOLD_SUMMON,true,true,false),"out otherwise (the arrow's awakening): silent");
        assertNull(cue(GOLD_SUMMON,false,false,false),"back otherwise (its user dead, asleep, off the map, another stand): silent");
        assertNull(cue(GOLD_SUMMON,false,true,true));
        assertNull(cue(GOLD_SUMMON,true,false,true));
    }

    @Test void crazyDiamondIsCalledByItsOwnCallAndGoesAsStarPlatinumDoes(){
        assertEquals("crazy_diamond_summon",DIAMOND_SUMMON);
        assertNotEquals(SUMMON,DIAMOND_SUMMON,"its own call, not Star Platinum's");
        assertEquals(DIAMOND_SUMMON,cue(DIAMOND_SUMMON,true,true,true),"called out: its own call");
        assertEquals(DISMISS,cue(DIAMOND_SUMMON,false,false,true),"called back: the sound Star Platinum goes with");
        assertEquals(cue(false,false,true),cue(DIAMOND_SUMMON,false,false,true),"the same sound going back, whichever the stand");
        assertNull(cue(DIAMOND_SUMMON,true,true,false),"out otherwise (the arrow's awakening): silent");
        assertNull(cue(DIAMOND_SUMMON,false,false,false),"back otherwise (its user dead, asleep, off the map, another stand): silent");
        assertNull(cue(DIAMOND_SUMMON,false,true,true));
        assertNull(cue(DIAMOND_SUMMON,true,false,true));
        // Star Platinum's own is as it was
        assertEquals(SUMMON,cue(SUMMON,true,true,true));
    }
    @Test void stoneFreeIsCalledByItsOwnCallAndGoesAsTheOthersDo()throws Exception{
        assertEquals("stone_free_summon",STONE_SUMMON);
        for(String other:new String[]{SUMMON,DIAMOND_SUMMON,GOLD_SUMMON})assertNotEquals(other,STONE_SUMMON,"its own call, not "+other);
        assertEquals(STONE_SUMMON,cue(STONE_SUMMON,true,true,true),"called out: its own call");
        assertEquals(DISMISS,cue(STONE_SUMMON,false,false,true),"called back: the sound the other stands go with");
        for(String other:new String[]{SUMMON,DIAMOND_SUMMON,GOLD_SUMMON})assertEquals(cue(other,false,false,true),cue(STONE_SUMMON,false,false,true),"the same sound going back as "+other);
        assertNull(cue(STONE_SUMMON,true,true,false),"out otherwise (the arrow's awakening): silent");
        assertNull(cue(STONE_SUMMON,false,false,false),"back otherwise (its user dead, asleep, off the map, another stand): silent");
        assertNull(cue(STONE_SUMMON,false,true,true));
        assertNull(cue(STONE_SUMMON,true,false,true));
        // heard as it starts to come out in sight (not when it was out before it came into sight) and as it starts to
        // come out or go back, as the other stands' (DiamondPresence, GoldPresence)
        String presence=Files.readString(java.nio.file.Path.of("src/main/java/dev/sangwoo/celestialfall/client/stand/StonePresence.java"));
        assertTrue(presence.contains("if(seen.contains(p.getId()))StandCall.changed(mc,p,true,StandCall.STONE_SUMMON);"),"its call as it comes out in sight");
        assertTrue(presence.contains("s.out=out;s.since=ticks-1;")&&presence.indexOf("StandCall.changed(mc,p,out,StandCall.STONE_SUMMON);")>presence.indexOf("s.out=out;s.since=ticks-1;"),
            "its call or the going as it starts to come out or go back");
        assertFalse(presence.contains("StandCall.changed(mc,p,out);")||presence.contains("StandCall.changed(mc,p,true);"),"not Star Platinum's call");
    }
    /** (2.235.0) King Crimson has no call of his own yet (the user has sent none): he comes out silently, and goes as the others do. */
    @Test void kingCrimsonComesOutSilentUntilHeHasACall()throws Exception{
        assertNull(cue(null,true,true,true),"called out: nothing of another stand's");
        assertEquals(DISMISS,cue(null,false,false,true),"called back: the sound the other stands go with");
        assertNull(cue(null,true,true,false));assertNull(cue(null,false,false,false));
        String presence=Files.readString(java.nio.file.Path.of("src/main/java/dev/sangwoo/celestialfall/client/stand/CrimsonPresence.java"));
        assertTrue(presence.contains("StandCall.changed(mc,p,out,null);")&&presence.contains("StandCall.changed(mc,p,true,null);"));
    }
    @Test void theRecordingsAreTheMods()throws Exception{
        var json=sounds();
        for(String name:new String[]{SUMMON,DISMISS,DIAMOND_SUMMON,GOLD_SUMMON,STONE_SUMMON}){
            assertTrue(json.has(name),name+" in sounds.json");
            assertTrue(Files.exists(ogg(name)),name+".ogg");
            byte[] b=Files.readAllBytes(ogg(name));
            int id=-1;
            for(int i=0;i+16<b.length&&id<0;i++)if(b[i]==1&&b[i+1]=='v'&&b[i+2]=='o'&&b[i+3]=='r'&&b[i+4]=='b'&&b[i+5]=='i'&&b[i+6]=='s')id=i;
            assertEquals(1,b[id+11],name+" mono");
            int rate=(b[id+12]&255)|(b[id+13]&255)<<8|(b[id+14]&255)<<16|(b[id+15]&255)<<24;
            assertEquals(48000,rate,name+" at 48 kHz");
        }
        assertEquals(1.435f,seconds(ogg(SUMMON)),.01f,"the call, \"Star Platinum!\", and its echo (cut_summon.py)");
        assertEquals(1.247f,seconds(ogg(DISMISS)),.01f,"the stand going, as the recording ends (cut_summon.py)");
        assertEquals(1.795f,seconds(ogg(DIAMOND_SUMMON)),.01f,"Crazy Diamond's call, to where the user's recording ends (cut_diamond_summon.py)");
        assertEquals(2.053f,seconds(ogg(GOLD_SUMMON)),.01f,"Gold Experience's call, whole (cut_gold_summon.py)");
        assertEquals(1.207f,seconds(ogg(STONE_SUMMON)),.01f,"Stone Free's call, the user's recording whole (cut_stone_sounds.py)");
    }
}
