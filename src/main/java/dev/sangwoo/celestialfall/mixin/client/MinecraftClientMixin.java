package dev.sangwoo.celestialfall.mixin.client;

import dev.sangwoo.celestialfall.client.CinematicDirector;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import dev.sangwoo.celestialfall.client.BotandCamera;
import dev.sangwoo.celestialfall.client.CombatClient;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    @Inject(method="doAttack",at=@At("HEAD"),cancellable=true)
    private void botand$punch(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
        // (2.148.0) their soul out of their body (Gold Experience's overdrive): its blows, which pass through everything
        if(dev.sangwoo.celestialfall.client.stand.SoulClient.attack()){cir.setReturnValue(false);return;}
        if(CombatClient.actionLocked()){cir.setReturnValue(false);return;}
        // (2.236.0) away in the time King Crimson erased: their blows are on their own screen alone, and pass through everything
        if(dev.sangwoo.celestialfall.client.stand.CrimsonClone.localAway()){dev.sangwoo.celestialfall.client.stand.CrimsonClone.attack();cir.setReturnValue(false);return;}
        if(dev.sangwoo.celestialfall.client.commerce.CommerceClient.clickFruit()){cir.setReturnValue(false);return;}
        // the meteor pickaxe strikes meteors (2.49.0) and does nothing else, the stand's attack included
        if(dev.sangwoo.celestialfall.client.meteor.MeteorClient.attack()){cir.setReturnValue(false);return;}
        BotandCamera.prepareInteraction();
        // Star Platinum out: its punches (2.54.0); Lee So-sang: their sword's hits (2.77.0); X Chara: their knife's (2.114.0)
        // (2.154.0) Gold Experience out: its punches; (2.184.0) Crazy Diamond's; (2.222.0) Stone Free's; (2.244.0) King Crimson's
        if(dev.sangwoo.celestialfall.client.StandClient.punch()||dev.sangwoo.celestialfall.client.stand.StandAttack.punch()||dev.sangwoo.celestialfall.client.stand.GoldCombo.punch()||dev.sangwoo.celestialfall.client.stand.DiamondCombo.punch()||dev.sangwoo.celestialfall.client.stand.StoneCombo.punch()||dev.sangwoo.celestialfall.client.stand.CrimsonCombo.punch()||dev.sangwoo.celestialfall.client.isosang.IsosangClient.punch()
            ||dev.sangwoo.celestialfall.client.xchara.KnifeClient.punch()||CombatClient.punch())cir.setReturnValue(false);
    }
    @Inject(method="doItemUse",at=@At("HEAD"),cancellable=true)
    private void botand$use(CallbackInfo ci){if(CombatClient.actionLocked()||dev.sangwoo.celestialfall.client.stand.CrimsonClone.localAway())ci.cancel();else {BotandCamera.prepareInteraction();if(dev.sangwoo.celestialfall.client.StandClient.useSkill())ci.cancel();}}
    @Inject(method="doItemPick",at=@At("HEAD"),cancellable=true)
    private void botand$pick(CallbackInfo ci){if(CombatClient.actionLocked()||dev.sangwoo.celestialfall.client.stand.CrimsonClone.localAway())ci.cancel();}
    @Inject(method="handleBlockBreaking",at=@At("HEAD"),cancellable=true)
    private void botand$break(boolean breaking,CallbackInfo ci) {
        if(dev.sangwoo.celestialfall.client.meteor.MeteorClient.breaking(breaking)){var mc=(MinecraftClient)(Object)this;if(mc.interactionManager!=null)mc.interactionManager.cancelBlockBreaking();ci.cancel();return;}
        if(CombatClient.actionLocked()||dev.sangwoo.celestialfall.client.stand.CrimsonClone.localAway()||dev.sangwoo.celestialfall.client.StandClient.visible(((MinecraftClient)(Object)this).player)||dev.sangwoo.celestialfall.client.isosang.IsosangClient.attacks(((MinecraftClient)(Object)this).player)||dev.sangwoo.celestialfall.client.xchara.KnifeClient.attacks(((MinecraftClient)(Object)this).player)||dev.sangwoo.celestialfall.client.stand.StandAttack.punching()||dev.sangwoo.celestialfall.client.stand.GoldCombo.punching()||dev.sangwoo.celestialfall.client.stand.DiamondCombo.punching()||dev.sangwoo.celestialfall.client.stand.StoneCombo.punching()||dev.sangwoo.celestialfall.client.stand.CrimsonCombo.punching()||dev.sangwoo.celestialfall.client.commerce.CommerceClient.fruitInHand()) {var mc=(MinecraftClient)(Object)this;if(mc.interactionManager!=null)mc.interactionManager.cancelBlockBreaking();ci.cancel();}
    }
    @Redirect(method="handleInputEvents",at=@At(value="INVOKE",target="Lnet/minecraft/client/Mouse;isCursorLocked()Z"))
    private boolean botand$freeCursorMining(net.minecraft.client.Mouse mouse){return mouse.isCursorLocked()||BotandCamera.controls();}
    @Inject(method="handleInputEvents",at=@At("HEAD"))
    private void botand$drainLockedActions(CallbackInfo ci) {
        var mc=(MinecraftClient)(Object)this;
        // (2.148.0) their soul out of their body (Gold Experience's overdrive): the body can do nothing, but the attack key
        // is the soul's (its blows pass through everything: nothing is sent)
        if(dev.sangwoo.celestialfall.client.stand.SoulClient.out())while(mc.options.attackKey.wasPressed())dev.sangwoo.celestialfall.client.stand.SoulClient.attack();
        // (2.236.0) away in the time King Crimson erased: the attack key is their own screen's, nothing else of these goes through
        if(dev.sangwoo.celestialfall.client.stand.CrimsonClone.localAway()&&!CombatClient.actionLocked()){
            for(var key:new net.minecraft.client.option.KeyBinding[]{mc.options.useKey,mc.options.pickItemKey,mc.options.dropKey,mc.options.swapHandsKey,mc.options.inventoryKey})while(key.wasPressed()){}
            for(var key:mc.options.hotbarKeys)while(key.wasPressed()){}
            return;
        }
        if(!CombatClient.actionLocked())return;
        for(var key:new net.minecraft.client.option.KeyBinding[]{mc.options.attackKey,mc.options.useKey,mc.options.pickItemKey,mc.options.dropKey,mc.options.swapHandsKey,mc.options.inventoryKey})while(key.wasPressed()){}
        for(var key:mc.options.hotbarKeys)while(key.wasPressed()){}
    }
    /**
     * On the Botand map Esc opens the sky-blue pause menu instead of Minecraft's (2.45.0). F3+Esc in a world of your own
     * keeps Minecraft's bare pause; the game pauses and its sounds stop as they would for Minecraft's menu.
     */
    @Inject(method="openPauseMenu",at=@At("HEAD"),cancellable=true)
    private void botand$pauseMenu(boolean pauseOnly,CallbackInfo ci) {
        var mc=(MinecraftClient)(Object)this;
        if(mc.currentScreen!=null||!dev.sangwoo.celestialfall.client.ui.BotandPauseScreen.replaces())return;
        boolean local=mc.isIntegratedServerRunning()&&mc.getServer()!=null&&!mc.getServer().isRemote();
        if(pauseOnly&&local)return;
        mc.setScreen(new dev.sangwoo.celestialfall.client.ui.BotandPauseScreen());
        if(local)mc.getSoundManager().pauseAll();
        ci.cancel();
    }
    /**
     * (2.107.0) Dead on the Botand map, with a server that brings its dead back (DeathView): closing a screen (the chat,
     * the pause menu) leaves none open, where Minecraft would open its death screen or ask to come back at once.
     */
    @Redirect(method="setScreen",at=@At(value="INVOKE",target="Lnet/minecraft/client/network/ClientPlayerEntity;isDead()Z"))
    private boolean botand$deathScreenOnClose(net.minecraft.client.network.ClientPlayerEntity player){return player.isDead()&&!dev.sangwoo.celestialfall.client.DeathView.handled();}
    /** (2.107.0) and nor does the game open its death screen of itself each tick the player is dead with nothing open. */
    @Redirect(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/client/network/ClientPlayerEntity;isDead()Z"))
    private boolean botand$deathScreenEachTick(net.minecraft.client.network.ClientPlayerEntity player){return player.isDead()&&!dev.sangwoo.celestialfall.client.DeathView.handled();}
    @Inject(method="setScreen",at=@At("HEAD"),cancellable=true)
    private void celestialfall$blockInventory(Screen screen,CallbackInfo ci) {
        if(screen instanceof HandledScreen<?> && (CinematicDirector.isActive()||CombatClient.actionLocked())) {
            ci.cancel();
            // Also close the server handler, so a chest opened by a packet cannot stay stuck.
            var mc=(MinecraftClient)(Object)this;
            if(mc.player!=null)mc.player.closeHandledScreen();
        }
    }
}
