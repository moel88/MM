package dev.sangwoo.celestialfall.mixin.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** (2.239.0) How far into its tick what is drawn is: a body a second ahead is drawn at its own share of one (CrimsonGhost). */
@Mixin(MinecraftClient.class)
public interface TickShareAccess {
    @Accessor("renderTickCounter") RenderTickCounter botand$ticks();
}
