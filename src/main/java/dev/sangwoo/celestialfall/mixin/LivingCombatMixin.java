package dev.sangwoo.celestialfall.mixin;
import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.combat.HitStun;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(LivingEntity.class)
public abstract class LivingCombatMixin {
    @Shadow protected float lastDamageTaken;
    @ModifyVariable(method="travel",at=@At("HEAD"),argsOnly=true)
    private net.minecraft.util.math.Vec3d botand$stunnedTravel(net.minecraft.util.math.Vec3d movement) {
        var entity=(LivingEntity)(Object)this;
        if(HitStun.stunned(entity)){HitStun.freeze(entity);return net.minecraft.util.math.Vec3d.ZERO;}
        return movement;
    }
    @Inject(method="jump",at=@At("HEAD"),cancellable=true)
    private void botand$noJumpDuringBreak(CallbackInfo ci) {
        if(HitStun.stunned((LivingEntity)(Object)this)||(Object)this instanceof net.minecraft.entity.player.PlayerEntity p&&CombatManager.actionLocked(p))ci.cancel();
    }
    @Inject(method="playHurtSound",at=@At("HEAD"),cancellable=true)
    private void botand$quietBlow(DamageSource source,CallbackInfo ci) {
        if(CombatManager.quiet((LivingEntity)(Object)this))ci.cancel();
    }
    @Inject(method="takeKnockback",at=@At("HEAD"),cancellable=true)
    private void botand$noEarlyKnockback(double strength,double x,double z,CallbackInfo ci) {
        if(CombatManager.suppressKnockback((LivingEntity)(Object)this)){ci.cancel();return;}
        // (2.210.0) one whose chest is Stone Free's Möbius strip is thrown by no blow of another's
        if(dev.sangwoo.celestialfall.stand.StoneFreeMobius.wearing((LivingEntity)(Object)this)){ci.cancel();return;}
        // stopped in Star Platinum's stopped time (2.67.0): it comes to them as time moves again
        if(dev.sangwoo.celestialfall.stand.StarPlatinumTimeStop.deferKnockback((LivingEntity)(Object)this,strength,x,z))ci.cancel();
    }
    @ModifyVariable(method="damage",at=@At("HEAD"),argsOnly=true)
    private float botand$shadowMark(float amount){return dev.sangwoo.celestialfall.stand.KagenoManager.incomingDamage((LivingEntity)(Object)this,amount);}
    /** (2.126.0) X Chara's weakening: what one weakened deals is less, what they take more (XCharaWeaken.scale). */
    @ModifyVariable(method="damage",at=@At("HEAD"),argsOnly=true)
    private float botand$weakened(float amount,DamageSource source){return dev.sangwoo.celestialfall.xchara.XCharaWeaken.scale((LivingEntity)(Object)this,source,amount);}
    /** (2.205.0) Stone Free's T: one whose arm its thread cut off deals less (StoneFreeSever.scale). */
    @ModifyVariable(method="damage",at=@At("HEAD"),argsOnly=true)
    private float botand$severed(float amount,DamageSource source){return dev.sangwoo.celestialfall.stand.StoneFreeSever.scale((LivingEntity)(Object)this,source,amount);}
    /** (2.211.0) Stone Free's H: one whose chest is its Möbius strip deals more while it holds (StoneFreeMobius.scale). */
    @ModifyVariable(method="damage",at=@At("HEAD"),argsOnly=true)
    private float botand$mobius(float amount,DamageSource source){return dev.sangwoo.celestialfall.stand.StoneFreeMobius.scale((LivingEntity)(Object)this,source,amount);}
    /** (2.148.0) Gold Experience's overdrive: a body whose soul is out of it takes twice all harm (GoldExperienceOverdrive.scale). */
    @ModifyVariable(method="damage",at=@At("HEAD"),argsOnly=true)
    private float botand$soulless(float amount,DamageSource source){return dev.sangwoo.celestialfall.stand.GoldExperienceOverdrive.scale((LivingEntity)(Object)this,source,amount);}
    @Inject(method="damage",at=@At("HEAD"),cancellable=true)
    private void botand$guard(DamageSource source,float amount,CallbackInfoReturnable<Boolean> cir) {
        // (2.210.0) Stone Free's H: a blow of another's on one whose chest is a Möbius strip of thread slides along it,
        // taken in for what the strip gives back as it comes undone (StoneFreeMobius.slides; harm that is no blow lands;
        // 2.211.0: the first lets it go at once)
        if((Object)this instanceof ServerPlayerEntity p&&dev.sangwoo.celestialfall.stand.StoneFreeMobius.slides(p,source,amount)){cir.setReturnValue(false);return;}
        // (2.157.0) untouchable from the evasive (Defense.EVADE_SAFE): no blow lands on them (the void and /kill still do)
        if(CombatManager.evading((LivingEntity)(Object)this)&&!source.isIn(net.minecraft.registry.tag.DamageTypeTags.BYPASSES_INVULNERABILITY)){cir.setReturnValue(false);return;}
        if((Object)this instanceof ServerPlayerEntity p && dev.sangwoo.celestialfall.AtomicManager.invulnerable(p) && !source.isIn(net.minecraft.registry.tag.DamageTypeTags.BYPASSES_INVULNERABILITY)){cir.setReturnValue(false);return;}
        // Star Platinum's beatdown's cutscene (2.64.0): nothing but its own blows harms its user or the one struck
        if(dev.sangwoo.celestialfall.stand.StarPlatinumBeatdown.shielded((LivingEntity)(Object)this,source)){cir.setReturnValue(false);return;}
        // Lee So-sang's G (2.83.0): nothing harms its user while its cutscene holds them
        if(dev.sangwoo.celestialfall.isosang.IsosangAttack.shielded((LivingEntity)(Object)this,source)){cir.setReturnValue(false);return;}
        // X Chara's G (2.112.0): nothing but its own blows harms its two from its strange space on
        if(dev.sangwoo.celestialfall.xchara.XCharaUltimate.shielded((LivingEntity)(Object)this,source)){cir.setReturnValue(false);return;}
        // the samurai's G (2.143.0): nothing but its own blows harms its two through its cutscene
        if(dev.sangwoo.celestialfall.samurai.SamuraiUltimate.shielded((LivingEntity)(Object)this,source)){cir.setReturnValue(false);return;}
        // King Crimson's E (2.241.0): what comes at its user from far off, from the front, its fists knock away (only what would land)
        if((Object)this instanceof ServerPlayerEntity p&&Float.isFinite(amount)&&amount>0&&dev.sangwoo.celestialfall.stand.KingCrimsonHeavy.striking(p)&&lands(p,source,amount)
            &&dev.sangwoo.celestialfall.stand.KingCrimsonHeavy.bats(p,source)){cir.setReturnValue(false);return;}
        // Lee So-sang's H (2.94.0): the first blow to reach her in its formation does not, and she is moved onto another of
        // its swords (only one that would land: none the moment after a blow is kept from her anyway, nor fire with fire
        // resistance, as the rest of this method has it)
        if((Object)this instanceof ServerPlayerEntity p&&Float.isFinite(amount)&&amount>0&&lands(p,source,amount)
            &&dev.sangwoo.celestialfall.isosang.IsosangAttack.dodges(p,source)){cir.setReturnValue(false);return;}
        // stopped in Star Platinum's stopped time (2.67.0): the harm is kept and comes to them all at once as time moves
        // again (the blow counts as landed now)
        if(dev.sangwoo.celestialfall.stand.StarPlatinumTimeStop.defer((LivingEntity)(Object)this,source,amount)){
            // (2.108.0) its hit counts now, as it lands (2.205.0: not a tick of a bleed, which is no blow)
            if(!dev.sangwoo.celestialfall.stand.StoneFreeSever.dripping()&&!dev.sangwoo.celestialfall.stand.KingCrimsonWound.dripping())dev.sangwoo.celestialfall.combat.HitCounter.landed((LivingEntity)(Object)this,source);
            cir.setReturnValue(true);return;
        }
        // Gold Experience's frog (2.151.0): a blow on its bearer does them nothing and comes back on its striker (only one
        // that would land)
        if((Object)this instanceof ServerPlayerEntity p&&Float.isFinite(amount)&&amount>0&&lands(p,source,amount)
            &&dev.sangwoo.celestialfall.stand.GoldExperienceLife.reflects(p,source,amount)){cir.setReturnValue(false);return;}
        // Stone Free's Y (2.202.0): a mob's own blow goes through a body come undone into thread (a guard up against it
        // takes it first; the characters', the bosses' and the dummy's basic attacks ask as they land, StoneFreeBody.passes)
        if((Object)this instanceof ServerPlayerEntity p&&Float.isFinite(amount)&&amount>0&&source.isOf(net.minecraft.entity.damage.DamageTypes.MOB_ATTACK)&&lands(p,source,amount)
            &&dev.sangwoo.celestialfall.stand.StoneFreeBody.passes(p,source,true)){cir.setReturnValue(false);return;}
        if((Object)this instanceof ServerPlayerEntity p && CombatManager.block(p,source,amount))cir.setReturnValue(false);
    }
    /** Whether vanilla would let this blow land ({@code LivingEntity.damage}): not within the moment after one that was greater, not fire on one fire cannot hurt. */
    private boolean lands(LivingEntity e,DamageSource source,float amount){
        if(source.isIn(net.minecraft.registry.tag.DamageTypeTags.IS_FIRE)&&e.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.FIRE_RESISTANCE))return false;
        return !(e.timeUntilRegen>10&&!source.isIn(net.minecraft.registry.tag.DamageTypeTags.BYPASSES_COOLDOWN)&&amount<=lastDamageTaken);
    }
    @Inject(method="damage",at=@At("RETURN"))
    private void botand$interruptComboOnDamage(DamageSource source,float amount,CallbackInfoReturnable<Boolean> cir) {
        if(!cir.getReturnValue())return;
        // (2.205.0) a tick of a bleed (Stone Free's T; 2.235.0: King Crimson's R) is no blow: it cuts nothing short and counts for no hit count
        if(dev.sangwoo.celestialfall.stand.StoneFreeSever.dripping()||dev.sangwoo.celestialfall.stand.KingCrimsonWound.dripping())return;
        var self=(LivingEntity)(Object)this;
        HitStun.attackerDamaged(self);
        // every blow a player lands counts for their hit count (2.108.0): once, a stopped one as it was kept (above), not
        // again as stopped time gives it
        if(!self.getWorld().isClient&&!dev.sangwoo.celestialfall.stand.StarPlatinumTimeStop.settling()&&!dev.sangwoo.celestialfall.stand.StarPlatinumTimeStop.stopped(self))
            dev.sangwoo.celestialfall.combat.HitCounter.landed(self,source);
        // a blow landing on one glowing before a skill with a cutscene cuts the skill short (2.109.0, CutsceneGlow)
        if(!self.getWorld().isClient)dev.sangwoo.celestialfall.combat.CutsceneGlow.struck(self,source);
        // and on X Chara's G's user before its strange space, the G (2.112.0)
        if(!self.getWorld().isClient)dev.sangwoo.celestialfall.xchara.XCharaUltimate.struck(self,source);
        // and on the samurai's G's user before its cutscene, the G (2.143.0)
        if(!self.getWorld().isClient)dev.sangwoo.celestialfall.samurai.SamuraiUltimate.struck(self,source);
        // (2.242.0) and one too great for King Crimson's T to turn aside, on its user as it foresees, has it fail (the rest it catches: CloneStruckMixin)
        if(self instanceof ServerPlayerEntity p)dev.sangwoo.celestialfall.stand.KingCrimsonCounter.struck(p,source);
        // (2.245.0) and its G, in the second it may be struck in
        if(self instanceof ServerPlayerEntity p)dev.sangwoo.celestialfall.stand.KingCrimsonFate.struck(p,source);
    }
}
