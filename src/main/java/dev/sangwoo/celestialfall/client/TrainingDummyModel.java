package dev.sangwoo.celestialfall.client;

import dev.sangwoo.celestialfall.combat.*;
import dev.sangwoo.celestialfall.training.*;
import net.minecraft.client.render.entity.model.BipedEntityModel;

/** The same segmented shoulders, elbows, hips and knees as the player motion engine. */
public final class TrainingDummyModel extends BipedEntityModel<TrainingDummyEntity> {
    public TrainingDummyModel(){super(MotionRig.player(false));hat.visible=false;}
    @Override public void setAngles(TrainingDummyEntity d,float phase,float amount,float animation,float yaw,float pitch) {
        MotionRig.reset(this);float delta=animation-d.age,time=d.getWorld().getTime()+delta;
        // Stopped in Star Platinum's time stop (2.67.0): it holds the pose it was drawn in as time stopped (MotionPlayerModel).
        if(dev.sangwoo.celestialfall.client.stand.StandTimeStop.stopped(d)&&PoseBlend.hold(d.getUuid(),this,animation))return;
        // Struck by Star Platinum's beatdown (2.64.0): its body as the cutscene has the one struck, as a player's would.
        // X Chara's double of it (2.125.0): drawn a second time beside its user, in the double's own pose
        var doubled=dev.sangwoo.celestialfall.client.xchara.CloneClient.doublePose(d);
        if(doubled!=null){MotionRig.apply(this,doubled,0,0);hat.visible=false;return;}
        var beat=dev.sangwoo.celestialfall.client.stand.BeatdownPose.struckOf(d,delta);
        // (2.212.0) Stone Free's beatdown: pounded, thrown up, wound in its threads and sewn to the wall
        if(beat==null)beat=dev.sangwoo.celestialfall.client.stand.StoneBeatdown.struckOf(d,delta);
        // (2.125.0) seized by X Chara's double: hanging in the air, flung, held in the wall
        boolean flung=false;
        if(beat==null){beat=dev.sangwoo.celestialfall.client.xchara.CloneClient.struckPose(d,delta);flung=beat!=null;}
        if(beat==null){beat=dev.sangwoo.celestialfall.client.samurai.SamuraiClient.struckPose(d,delta);flung=beat!=null;}
        // (2.151.0) Gold Experience's T: its own fly swatted, on its back a second
        if(beat==null){beat=dev.sangwoo.celestialfall.client.stand.GoldLife.downPose(d,delta);flung=beat!=null;}
        if(beat!=null){
            MotionRig.apply(this,beat,0,0);hat.visible=false;
            if(delta>=0&&delta<=1.001f)PoseBlend.apply(d.getUuid(),this,flung?"double":"beatdown",3,animation);
            return;
        }
        // The Atomic dummy's body plays the caster's Atomic as a player's would (user request, 2.38.2), fading in and out.
        var atomic=AtomicClient.poseCast(d.getUuid());
        if(atomic!=null){
            dev.sangwoo.celestialfall.client.kageno.AtomicPose.apply(this,atomic.age(delta)/20f);hat.visible=false;
            if(delta>=0&&delta<=1.001f)PoseBlend.apply(d.getUuid(),this,"atomic",3,animation);
            return;
        }
        MotionPose pose;
        var reaction=HitStunClient.reaction(d);
        // (2.157.0) turned back by a perfect guard: thrown back, its arms flung up (as a player's, CombatClient.pose)
        if(reaction!=null&&reaction.strike()==dev.sangwoo.celestialfall.combat.HitStun.PARRIED)pose=MotionClips.parried(time-reaction.hitAt(),reaction.until()-time);
        // (2.170.1) in Crazy Diamond's rush: one flinch from when it came to have it, its fists' jolts on top (below)
        else if(reaction!=null&&dev.sangwoo.celestialfall.client.stand.DiamondRushHits.pummeled(d))pose=MotionClips.hitReaction(dev.sangwoo.celestialfall.client.stand.DiamondRushHits.since(d,delta)*20,1);
        else if(reaction!=null)pose=MotionClips.hitReaction(time-reaction.hitAt(),reaction.strike());
        else if(time<d.brokenUntil())pose=MotionClips.broken(time-(d.brokenUntil()-CombatState.BREAK_TICKS));
        else if(d.strike()>0)pose=MotionClips.attack(d.strike(),time-d.strikeStart());
        else if(d.guarding())pose=MotionClips.guard(animation,d.guardPressure());
        else pose=MotionClips.locomotion(phase,Math.min(1,amount*3),1,0,0,d.kind()==DummyKind.ATTACK?1:0,animation);
        // (2.170.1) jolted by Crazy Diamond's rush's fists as each lands on it
        pose=dev.sangwoo.celestialfall.client.stand.DiamondRushHits.limbs(d,pose,delta);
        // (2.171.1) tugged, dragged home and set down by the piece of the floor Crazy Diamond's R left in it
        pose=dev.sangwoo.celestialfall.client.stand.DiamondPunch.limbs(d,pose,delta);
        // (2.182.0) thrown up by the ground Crazy Diamond's H breaks, slammed down as it is mended
        pose=dev.sangwoo.celestialfall.client.stand.DiamondBreak.limbs(d,pose,delta);
        // (2.205.0) bound by Stone Free's T, and where its stumps are once a part is off
        pose=dev.sangwoo.celestialfall.client.stand.StoneSever.limbs(d,pose,delta);
        // (2.208.0) caught in its net (H): dragged in, wound round and squeezed
        pose=dev.sangwoo.celestialfall.client.stand.StoneLasso.limbs(d,pose,delta);
        // (2.235.0) with King Crimson's arm through its belly (its R, tapped and held)
        pose=dev.sangwoo.celestialfall.client.stand.CrimsonErase.limbs(d,dev.sangwoo.celestialfall.client.stand.CrimsonHeavy.limbs(d,dev.sangwoo.celestialfall.client.stand.CrimsonPunch.limbs(d,pose,delta),delta),delta);
        // (2.242.0) thrown on its face by its T
        pose=dev.sangwoo.celestialfall.client.stand.CrimsonCounter.limbs(d,pose,delta);
        MotionRig.apply(this,pose,yaw,pitch);hat.visible=false;dev.sangwoo.celestialfall.client.stand.StoneSever.capture(this,d);
        if(delta>=0&&delta<=1.001f)PoseBlend.apply(d.getUuid(),this,"dummy",3,animation);
    }
}
