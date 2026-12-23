package dev.sangwoo.celestialfall.mixin.client;

import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** (2.239.0) Where the renderers have it that they look from: a body drawn about a place of its own, not about the camera (CrimsonGhost), is drawn as if from there. */
@Mixin(Camera.class)
public interface CameraPlaceAccess {
    @Accessor("pos") void botand$place(Vec3d at);
}
