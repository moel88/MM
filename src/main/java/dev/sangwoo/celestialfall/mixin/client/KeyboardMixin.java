package dev.sangwoo.celestialfall.mixin.client;

import dev.sangwoo.celestialfall.client.CombatClient;
import net.minecraft.client.Keyboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Receive the remappable key even when another binding owns KeyBinding's key map. */
@Mixin(Keyboard.class)
public abstract class KeyboardMixin {
    @Inject(method="onKey",at=@At("HEAD"),cancellable=true)
    private void botand$dash(long window,int key,int scanCode,int action,int modifiers,CallbackInfo ci) {
        // (2.240.0) caught by King Crimson's Epitaph: a key of their body's waits before anything hears of it, and comes back here when its time has come
        if(dev.sangwoo.celestialfall.client.stand.CrimsonDelay.key(window,key,scanCode,action,modifiers)){ci.cancel();return;}
        if(dev.sangwoo.celestialfall.client.loot.FieldLootClient.key(window,key,action)){ci.cancel();return;}
        if(dev.sangwoo.celestialfall.client.commerce.CommerceClient.key(window,key,action)){ci.cancel();return;}
        // (2.236.0) King Crimson's Y, the time erased with its clone left standing (and in it Q does nothing: asked before the stands' Q)
        if(dev.sangwoo.celestialfall.client.stand.CrimsonClone.key(window,key,action,modifiers)){ci.cancel();return;}
        // (2.239.0) its H, the Epitaph
        if(dev.sangwoo.celestialfall.client.stand.CrimsonEpitaph.key(window,key,action,modifiers)){ci.cancel();return;}
        if(dev.sangwoo.celestialfall.client.stand.StandPresence.key(window,key,action,modifiers)){ci.cancel();return;}
        // (2.241.0) its E, held: the heavy blows (the other stands' rush)
        if(dev.sangwoo.celestialfall.client.stand.CrimsonHeavy.key(window,key,action,modifiers)){ci.cancel();return;}
        // (2.242.0) its T, the counter foreseen
        if(dev.sangwoo.celestialfall.client.stand.CrimsonCounter.key(window,key,action,modifiers)){ci.cancel();return;}
        if(dev.sangwoo.celestialfall.client.stand.StandRush.key(window,key,action,modifiers)){ci.cancel();return;}
        if(dev.sangwoo.celestialfall.client.stand.StandAttack.heavyKey(window,key,action,modifiers)){ci.cancel();return;}
        // (2.148.0) Gold Experience's R, the overdrive punch
        if(dev.sangwoo.celestialfall.client.stand.GoldPunch.key(window,key,action,modifiers)){ci.cancel();return;}
        // (2.171.0) Crazy Diamond's R: the blow that comes back
        if(dev.sangwoo.celestialfall.client.stand.DiamondPunch.key(window,key,action,modifiers)){ci.cancel();return;}
        // (2.200.0) Stone Free's R: its strong punch on a string
        if(dev.sangwoo.celestialfall.client.stand.StonePunch.key(window,key,action,modifiers)){ci.cancel();return;}
        if(dev.sangwoo.celestialfall.client.stand.StoneBody.key(window,key,action,modifiers)){ci.cancel();return;}
        // (2.235.0) King Crimson's R: tapped its strong punch, held the time erased
        if(dev.sangwoo.celestialfall.client.stand.CrimsonPunch.key(window,key,action,modifiers)){ci.cancel();return;}
        if(dev.sangwoo.celestialfall.client.stand.StoneSever.key(window,key,action,modifiers)){ci.cancel();return;}
        // (2.208.0) Stone Free's H: the net drawn tight
        // (2.210.0) Stone Free's H is the Möbius strip (the lasso is the OP command's only)
        if(dev.sangwoo.celestialfall.client.stand.StoneMobius.key(window,key,action,modifiers)){ci.cancel();return;}
        // (2.212.0) Stone Free's G, its beatdown
        if(dev.sangwoo.celestialfall.client.stand.StoneBeatdown.key(window,key,action,modifiers)){ci.cancel();return;}
        // (2.172.0) Crazy Diamond's Y: its restoration mode
        if(dev.sangwoo.celestialfall.client.stand.DiamondMode.key(window,key,action,modifiers)){ci.cancel();return;}
        // (2.173.0) Crazy Diamond's T, its blood (its chat on Enter)
        if(dev.sangwoo.celestialfall.client.stand.DiamondBlood.key(window,key,action,modifiers)){ci.cancel();return;}
        // (2.149.0) Gold Experience's Y, its healing (tapped: another's; held: its user's own)
        if(dev.sangwoo.celestialfall.client.stand.GoldHeal.key(window,key,action,modifiers)){ci.cancel();return;}
        // (2.151.0) Gold Experience's T, giving life (chat on Enter for its user)
        if(dev.sangwoo.celestialfall.client.stand.GoldLife.key(window,key,action,modifiers)){ci.cancel();return;}
        if(dev.sangwoo.celestialfall.client.stand.StandAttack.fingerKey(window,key,action,modifiers)){ci.cancel();return;}
        if(dev.sangwoo.celestialfall.client.stand.StandAttack.beatdownKey(window,key,action,modifiers)){ci.cancel();return;}
        // (2.176.0) Crazy Diamond's G, its beatdown
        if(dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.key(window,key,action,modifiers)){ci.cancel();return;}
        // (2.182.0) Crazy Diamond's H, break and restore
        if(dev.sangwoo.celestialfall.client.stand.DiamondBreak.key(window,key,action,modifiers)){ci.cancel();return;}
        // (2.150.0) Gold Experience's G, its beatdown
        if(dev.sangwoo.celestialfall.client.stand.GoldBeatdown.key(window,key,action,modifiers)){ci.cancel();return;}
        // (2.152.0) Gold Experience's H, the tree of life
        if(dev.sangwoo.celestialfall.client.stand.GoldTree.key(window,key,action,modifiers)){ci.cancel();return;}
        if(dev.sangwoo.celestialfall.client.stand.StandInhale.key(window,key,action,modifiers)){ci.cancel();return;}
        if(dev.sangwoo.celestialfall.client.stand.StandTimeStop.key(window,key,action,modifiers)){ci.cancel();return;}
        // (2.80.0) Lee So-sang's E (their inventory on I)
        if(dev.sangwoo.celestialfall.client.isosang.IsosangClient.key(window,key,action,modifiers)){ci.cancel();return;}
        // (2.112.0) X Chara's G
        if(dev.sangwoo.celestialfall.client.xchara.XCharaClient.key(window,key,action,modifiers)){ci.cancel();return;}
        // (2.143.0) the samurai's G
        if(dev.sangwoo.celestialfall.client.samurai.SamuraiClient.key(window,key,action,modifiers)){ci.cancel();return;}
        if(dev.sangwoo.celestialfall.client.StandClient.key(window,key,action,modifiers)){ci.cancel();return;}
        if(dev.sangwoo.celestialfall.client.stand.StandArrowClient.key(window,key,action,modifiers)){ci.cancel();return;}
        CombatClient.dashKey(window,key,scanCode,action);
    }
}
