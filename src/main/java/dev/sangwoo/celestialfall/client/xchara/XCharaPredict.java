package dev.sangwoo.celestialfall.client.xchara;

import dev.sangwoo.celestialfall.client.BotandCamera;
import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.engine.EngineClient;
import dev.sangwoo.celestialfall.engine.CastPrediction;
import dev.sangwoo.celestialfall.engine.Prediction;
import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.xchara.HackToggles;
import dev.sangwoo.celestialfall.xchara.XCharaAttack;
import dev.sangwoo.celestialfall.xchara.XCharaCombo;
import dev.sangwoo.celestialfall.xchara.XCharaRules;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;

/**
 * (2.160.0) X Chara's keys on the combat engine as their user's client predicts them: each press goes in the engine's
 * input (numbered, with this client's time; the crosshair's target with it for the hack's "!!!" casts) and what it
 * begins begins here the frame the key goes down, held to the server's word (engine.CastPrediction, SwingPrediction):
 * <ul>
 * <li>Q, the hack (XCharaHack): turned here at once ({@link HackToggles}: the knife's glow, the panel, the arm, its
 * sound), held to the tracked bit once the server turns it, turned back if it does not; the hack as drawn here picks
 * what a key pressed right after it is (Q then E: the restore, not the cuts).</li>
 * <li>With the hack on, E the restore, T the weakening, Y the pull, R the double, G the sword dance (HealClient,
 * WeakenClient, PullClient, CloneClient, XCharaClient): their start (the panel's press, the "!!!" over the one aimed at,
 * the sounds); what the server decides after (a guard during the "!!!", the strange space, the pull's place, the heal)
 * its word as before.</li>
 * <li>With it off, E, R, T, Y and G are the knife's skills, in its machine (KnifeClient.PREDICTED, KnifeSwings.requestSkill).</li>
 * <li>Z, the blink (BlinkClient): its flicker; the move is the server's (this client moves as it is told).</li>
 * </ul>
 * A server with no engine input (before 2.157.0) is asked by the old key as before.
 */
public final class XCharaPredict {
    private XCharaPredict(){}
    /** The hack's turns predicted here. */
    static final HackToggles TOGGLES=new HackToggles();
    /** The hack's presses on the engine (what it did, its answer): one the server did not take is turned back here. */
    static final CastPrediction HACK=EngineClient.register(new CastPrediction("x_chara_hack",here->{if(TOGGLES.refused(here))HackMode.refresh();}));

    /** The hack as drawn for {@code p} with the tracked bit {@code bit}: the local player's turned once more for each of its presses on its way. */
    static boolean hackOn(PlayerEntity p,boolean bit){
        var mc=MinecraftClient.getInstance();
        if(p==null||mc.player==null||p!=mc.player||mc.world==null)return bit;
        long took=TOGGLES.observe(bit);
        // the server turned it for a press of this client's: that press's turn is the server's now
        if(took!=Long.MIN_VALUE)HACK.began(took,mc.world.getTime());
        return TOGGLES.on(bit);
    }
    /** Whether the local player is free to begin one of X Chara's skills as far as this client knows: free to act, nothing of their own holding them (a hit's hold or a skill of the knife's in its motion, the restore, the blink). */
    static boolean free(MinecraftClient mc,long now){
        var p=mc.player;if(p==null||!p.isAlive()||p.isSpectator()||p.isSleeping()||p.hasVehicle())return false;
        if(!CombatClient.combatInput()||!EngineClient.free()||HealClient.movementLocked()||BlinkClient.castingHere(mc))return false;
        var m=(dev.sangwoo.celestialfall.xchara.KnifeSwings)KnifeClient.PREDICTED.machine;
        if(XCharaCombo.valid(m.combo)&&now>=m.start&&now<m.start+(XCharaCombo.skill(m.combo)?XCharaCombo.LENGTH[m.combo]:XCharaCombo.HOLD[m.combo]))return false;
        return true;
    }
    /**
     * A skill key of X Chara's pressed here ({@code code}, SkillKeys; the old key's byte {@code old}): through the engine's
     * input, begun here if it may. False if the server takes no engine input (the caller asks by the old key).
     */
    static boolean press(MinecraftClient mc,int code){
        if(!EngineClient.canEngine()||mc.world==null||mc.player==null)return false;
        long now=mc.world.getTime();
        if(code==SkillKeys.Q){
            // (the server hears the hack's key no more often than HACK_RATE: a press sooner is left to it)
            boolean may=free(mc,now)&&now-TOGGLES.last>XCharaRules.HACK_RATE;
            int did=HACK.press(now,may);
            if(did==Prediction.STARTED){TOGGLES.pressed(now);HackMode.refresh();}
            return EngineClient.skill(HACK,code,0,null,did);
        }
        if(code==SkillKeys.Z){
            BotandCamera.prepareInteraction();
            int did=BlinkClient.press(mc,now);
            if(did==Prediction.STARTED)KnifeClient.castBegan(2,now);
            return EngineClient.skill(BlinkClient.PREDICTION,code,0,null,did);
        }
        if(HackMode.on(mc.player)){
            if(code==SkillKeys.E){
                int did=HealClient.press(mc,now);
                return EngineClient.skill(HealClient.PREDICTION,code,0,null,did);
            }
            // the "!!!" casts: with the one the camera's middle looks at, as the old key sent it
            LivingEntity target=XCharaClient.aim(mc);
            BotandCamera.prepareInteraction();
            var b=PacketByteBufs.create();b.writeVarInt(target==null?-1:target.getId());
            byte[] payload=new byte[b.readableBytes()];b.readBytes(payload);
            CastPrediction owner;int did,how=0;
            if(code==SkillKeys.T){did=WeakenClient.press(mc,target,now);owner=WeakenClient.PREDICTION;}
            else if(code==SkillKeys.Y){did=PullClient.press(mc,target,now);owner=PullClient.PREDICTION;}
            else if(code==SkillKeys.R){did=CloneClient.press(mc,target,now);owner=CloneClient.PREDICTION;}
            else{did=XCharaClient.press(mc,target,now);owner=XCharaClient.PREDICTION;how=1;}
            if(did==Prediction.STARTED)KnifeClient.castBegan(how,now);
            return EngineClient.skill(owner,code,0,payload,did);
        }
        // the knife's skills (the hack off): in its machine; the three cuts going forward first or not as this client sees who stands ahead
        BotandCamera.prepareInteraction();
        if(code==SkillKeys.E){
            var p=mc.player;
            KnifeClient.nextDash=XCharaAttack.goes(mc.world,p,net.minecraft.util.math.MathHelper.wrapDegrees(p.getYaw()),LivingEntity::getPos,
                e->e!=p&&e.isAlive()&&!e.isSpectator()&&e.canHit()&&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity),0);
        }
        KnifeClient.beforeSkill(now);
        try{return EngineClient.swingSkill(KnifeClient.PREDICTED,code,0);}
        finally{KnifeClient.nextDash=null;}
    }
    static void clear(){TOGGLES.clear();HACK.clear();}
}
