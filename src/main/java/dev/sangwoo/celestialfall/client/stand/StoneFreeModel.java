package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.stand.StoneFreeEntity;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.model.GeoModel;

/**
 * Stone Free's GeckoLib model (2.189.0): the model the user made, as it is. Its bones carry its cubes (the other stands'
 * skeletons carry none and are drawn from a mesh of ours), each face on its own place of the model's own texture; nothing
 * turns a bone yet (the model came with no animation).
 */
public final class StoneFreeModel extends GeoModel<StoneFreeEntity> {
    static final Identifier MODEL=CelestialFall.id("geo/entity/stone_free.geo.json");
    static final Identifier TEXTURE=CelestialFall.id("textures/entity/stone_free.png");
    static final Identifier ANIMATION=CelestialFall.id("animations/entity/stone_free.animation.json");

    @Override public Identifier getModelResource(StoneFreeEntity e){return MODEL;}
    @Override public Identifier getTextureResource(StoneFreeEntity e){return TEXTURE;}
    @Override public Identifier getAnimationResource(StoneFreeEntity e){return ANIMATION;}
}
