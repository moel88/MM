package dev.sangwoo.celestialfall.mixin;

import dev.sangwoo.celestialfall.stand.StandHolder;
import net.minecraft.entity.data.*;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntity.class)
public abstract class PlayerStandMixin implements StandHolder,dev.sangwoo.celestialfall.map.VanillaHolder {
    @Unique private static final TrackedData<String> BOTAND_STAND=DataTracker.registerData(PlayerEntity.class,TrackedDataHandlerRegistry.STRING);
    /**
     * Whether the stand is out (bit 0) and whether its user called it so (bit 1: Q, 2.72.0, for the sound of it), one value
     * so the two come together; and (bit 2, 2.110.0) whether the player plays as plain Minecraft (VanillaMode), kept as the
     * stand's bits change; and (bit 3, 2.115.0) whether X Chara's hack is on (XCharaHack), kept the same way; and (bits 4
     * to 6, 2.156.0) the skin their stand is drawn in (its number among its skins, StandSkins), kept the same way; and (bit
     * 7, 2.172.0) whether Crazy Diamond's restoration mode is on (CrazyDiamondMode), kept the same way. A client that does
     * not know a bit passes it by.
     */
    @Unique private static final TrackedData<Byte> BOTAND_STAND_OUT=DataTracker.registerData(PlayerEntity.class,TrackedDataHandlerRegistry.BYTE);
    @Inject(method="initDataTracker",at=@At("TAIL"))
    private void botand$initializeStand(CallbackInfo ci){
        var tracker=((PlayerEntity)(Object)this).getDataTracker();tracker.startTracking(BOTAND_STAND,"none");tracker.startTracking(BOTAND_STAND_OUT,(byte)0);
    }
    @Override public String botand$getStand(){return ((PlayerEntity)(Object)this).getDataTracker().get(BOTAND_STAND);}
    @Override public void botand$setStand(String stand){((PlayerEntity)(Object)this).getDataTracker().set(BOTAND_STAND,stand);}
    @Override public boolean botand$isStandOut(){return (((PlayerEntity)(Object)this).getDataTracker().get(BOTAND_STAND_OUT)&1)!=0;}
    @Override public boolean botand$standCalled(){return (((PlayerEntity)(Object)this).getDataTracker().get(BOTAND_STAND_OUT)&2)!=0;}
    @Override public void botand$setStandOut(boolean out){((PlayerEntity)(Object)this).getDataTracker().set(BOTAND_STAND_OUT,(byte)((out?1:0)|kept()));}
    @Override public void botand$callStand(boolean out){((PlayerEntity)(Object)this).getDataTracker().set(BOTAND_STAND_OUT,(byte)((out?3:2)|kept()));}
    @Override public boolean botand$isVanilla(){return vanillaBit()!=0;}
    @Override public void botand$setVanilla(boolean on){
        var tracker=((PlayerEntity)(Object)this).getDataTracker();int b=tracker.get(BOTAND_STAND_OUT);
        tracker.set(BOTAND_STAND_OUT,(byte)(on?b|4:b&~4));
    }
    @Override public boolean botand$isHacking(){return (((PlayerEntity)(Object)this).getDataTracker().get(BOTAND_STAND_OUT)&8)!=0;}
    @Override public void botand$setHacking(boolean on){
        var tracker=((PlayerEntity)(Object)this).getDataTracker();int b=tracker.get(BOTAND_STAND_OUT);
        tracker.set(BOTAND_STAND_OUT,(byte)(on?b|8:b&~8));
    }
    @Override public boolean botand$isRestoring(){return (((PlayerEntity)(Object)this).getDataTracker().get(BOTAND_STAND_OUT)&0x80)!=0;}
    @Override public void botand$setRestoring(boolean on){
        var tracker=((PlayerEntity)(Object)this).getDataTracker();int b=tracker.get(BOTAND_STAND_OUT);
        tracker.set(BOTAND_STAND_OUT,(byte)(on?b|0x80:b&~0x80));
    }
    @Override public int botand$standSkin(){return (((PlayerEntity)(Object)this).getDataTracker().get(BOTAND_STAND_OUT)>>4)&7;}
    @Override public void botand$setStandSkin(int number){
        var tracker=((PlayerEntity)(Object)this).getDataTracker();int b=tracker.get(BOTAND_STAND_OUT);
        int next=(b&~0x70)|((Math.max(0,Math.min(7,number)))<<4);
        if(next!=b)tracker.set(BOTAND_STAND_OUT,(byte)next);
    }
    @Unique private int vanillaBit(){return ((PlayerEntity)(Object)this).getDataTracker().get(BOTAND_STAND_OUT)&4;}
    /** The bits that are not the stand's own coming and going (the vanilla mode's, the hack's, the skin's, the restoration mode's), kept as those change. */
    @Unique private int kept(){return ((PlayerEntity)(Object)this).getDataTracker().get(BOTAND_STAND_OUT)&0xfc;}
}
