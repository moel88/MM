package dev.sangwoo.celestialfall.mixin;

import dev.sangwoo.celestialfall.isosang.IsosangAttack;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lee So-sang standing up over H's middle (2.82.0: on its middle sword; 2.82.3: on the air) is up over the ground with nothing under her for some 39 s: the server
 * must not take her for flying and kick her ("multiplayer.disconnect.flying" after 80 ticks of floating).
 */
@Mixin(ServerPlayNetworkHandler.class)
public abstract class FormationFloatMixin {
    @Shadow public ServerPlayerEntity player;
    @Shadow private boolean floating;
    @Shadow private int floatingTicks;
    @Inject(method="tick",at=@At("HEAD"))
    private void botand$standOnSword(CallbackInfo ci){
        if(IsosangAttack.raised(player)){floating=false;floatingTicks=0;}
        // (2.133.0) nor one standing on X Chara's delete slash's cube of ground for its 15 s (no block under them: it is the cube's shape)
        else if(dev.sangwoo.celestialfall.xchara.XCharaErase.carried(player)){floating=false;floatingTicks=0;}
        // (2.183.0) nor one Crazy Diamond's H holds up in the air for its three seconds (their own client lifts them)
        else if(dev.sangwoo.celestialfall.stand.CrazyDiamondBreak.lifted(player)){floating=false;floatingTicks=0;}
        // (2.235.0) nor one hanging on King Crimson's arm for its three seconds
        else if(dev.sangwoo.celestialfall.stand.KingCrimsonErase.held(player)){floating=false;floatingTicks=0;}
        // (2.236.0) nor its user's clone, wherever its user was when they left it (their moves are not the body's meanwhile)
        else if(dev.sangwoo.celestialfall.stand.KingCrimsonClone.away(player)){floating=false;floatingTicks=0;}
        // (2.239.0) nor one a mind plays (King Crimson's H): their client's moves, by which the game tells it, are not heard
        else if(dev.sangwoo.celestialfall.stand.KingCrimsonEpitaph.drives(player)){floating=false;floatingTicks=0;}
    }
}
