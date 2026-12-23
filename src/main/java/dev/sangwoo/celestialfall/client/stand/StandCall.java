package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.stand.StandHolder;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Star Platinum called out and back (2.72.0, user request: "하나는 스타플래티나 q로 꺼낼때 나는 소리고 하나는 q로 다시
 * 넣을때 나는 소리야", the user's two recordings: "Stand Summon (Voiceline)", the call "Star Platinum!", and "Stand
 * Disappear"). As a stand starts to come out at its user's call (Q), every client that sees it come out hears the call;
 * as it starts to go back at their call, the sound of it going. Each starts as the stand does on this client
 * (StandPresence), the call's "s" with its first frame, its "Taa" as it bursts into its pose. A stand that comes out or
 * goes back otherwise (the arrow's awakening, its user dead, asleep, off the map, a beatdown's cutscene taking it in and
 * out) is silent: the server says which were called (StandHolder.botand$standCalled). Called again before the last
 * sound is over, that one fades out over a few ticks (StandAttack.Shout) as the next starts. Loud for its user and
 * those near, fading out to CARRY blocks (not placed in the world: as the stand's other sounds). The cut recordings:
 * tools/stand/cut_summon.py.
 * <p>
 * (2.187.0, user request: "이번에는 Q소환 효과음 q해제 효과음은 스타플래티나랑 골익이랑 똑같이", the user's recording
 * "STAND SUMMON (VOICE)" of Crazy Diamond's sounds) Crazy Diamond called out and back is heard the same way
 * (DiamondPresence): its own call as it comes out (tools/stand/cut_diamond_summon.py), and going back the same sound
 * Star Platinum goes with.
 * <p>
 * (2.188.0, asked whether Gold Experience, which had neither sound by the user's choice at 2.146.0, should go back
 * with the same sound: "넣기"; then "Q활성화 소리도 아예 없는거야?" and the user's recording "Stand Summon (VOICED)" of
 * Gold Experience) Gold Experience called out and back is heard the same way too (GoldPresence): its own call as it
 * comes out (tools/stand/cut_gold_summon.py), and going back the same sound Star Platinum goes with.
 * <p>
 * (2.224.0, user request: "일단 q부터 q활성화는 스톤프리라고 작게 말하는거 저 소리 쓰면 되고 q비활성화는 다른 스탠드들 비활성화
 * 소리랑 똑같이", the user's recording stone_free.ogg) Stone Free, silent coming and going until then, is heard the same
 * way too (StonePresence): its own call, "Stone Free" said softly, as it comes out (tools/stand/cut_stone_sounds.py), and
 * going back the same sound the other stands go with.
 * <p>
 * (2.235.0) King Crimson, a stand of its own now, comes out silent, no recording having been sent for it yet, and goes back
 * with the sound the other stands go with (CrimsonPresence).
 */
public final class StandCall {
    static final String SUMMON="star_platinum_summon",DISMISS="star_platinum_dismiss";
    /** (2.187.0) Crazy Diamond's own call; going back it sounds as Star Platinum does ({@link #DISMISS}). */
    static final String DIAMOND_SUMMON="crazy_diamond_summon";
    /** (2.188.0) Gold Experience's own call; going back it sounds as Star Platinum does ({@link #DISMISS}). */
    static final String GOLD_SUMMON="gold_experience_summon";
    /** (2.224.0) Stone Free's own call; going back it sounds as the other stands do ({@link #DISMISS}). */
    static final String STONE_SUMMON="stone_free_summon";
    static final float VOLUME=1f,CARRY=40;
    /** Each user's last call heard, while it may still be sounding. */
    private static final Map<UUID,StandAttack.Shout> PLAYING=new HashMap<>();
    private StandCall(){}

    /**
     * The sound for a stand starting to come out ({@code out}) or go back, its user's tracked value saying whether it
     * is out ({@code isOut}) and whether its user called it so ({@code called}): the call or the going, or none (it
     * did not come out or go back at its user's call, or this client has its own reason, such as its user asleep).
     */
    static String cue(boolean out,boolean isOut,boolean called){return cue(SUMMON,out,isOut,called);}
    /** (2.187.0) The same for a stand whose call is {@code summon}: its own call coming out (null, 2.235.0: it has none), the one sound of going back. */
    static String cue(String summon,boolean out,boolean isOut,boolean called){
        if(!called||isOut!=out)return null;
        return out?summon:DISMISS;
    }

    /** This user's stand starts to come out ({@code out}) or go back now, as this client draws it. */
    static void changed(MinecraftClient mc,PlayerEntity p,boolean out){changed(mc,p,out,SUMMON);}
    /**
     * (2.187.0) The same for a stand whose call is {@code summon} (Crazy Diamond's: {@link #DIAMOND_SUMMON}; Gold
     * Experience's: {@link #GOLD_SUMMON}, 2.188.0; Stone Free's: {@link #STONE_SUMMON}, 2.224.0; King Crimson's: null,
     * silent, 2.235.0).
     */
    static void changed(MinecraftClient mc,PlayerEntity p,boolean out,String summon){
        var last=PLAYING.remove(p.getUuid());
        if(last!=null&&!last.isDone())last.fade();
        var holder=(StandHolder)p;
        String sound=cue(summon,out,holder.botand$isStandOut(),holder.botand$standCalled());
        if(sound==null)return;
        float volume=volume(mc,p);if(volume<=.01f)return;
        var s=new StandAttack.Shout(CelestialFall.id(sound),volume);
        mc.getSoundManager().play(s);
        PLAYING.put(p.getUuid(),s);
    }

    /** How loud a stand's call is here (0 if too far), as its other sounds. */
    private static float volume(MinecraftClient mc,PlayerEntity user){
        if(mc.player==null)return 0;
        double far=user==mc.player?0:user.getPos().distanceTo(mc.player.getPos());
        return (float)(CelestialFall.CONFIG.effectVolume*VOLUME*Math.max(0,1-far/CARRY));
    }

    /** A world left behind: whatever is still sounding stops. */
    static void clear(MinecraftClient mc){
        for(var s:PLAYING.values())if(!s.isDone())mc.getSoundManager().stop(s);
        PLAYING.clear();
    }

    /** This user's last call heard while it is still sounding (for the capture tools' logs; null if none). */
    public static net.minecraft.client.sound.SoundInstance playing(UUID user){
        var s=PLAYING.get(user);return s==null||!MinecraftClient.getInstance().getSoundManager().isPlaying(s)?null:s;
    }
}
