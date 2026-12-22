package dev.sangwoo.celestialfall.stand;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.world.World;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Stone Free's body (2.189.0). As an entity it is a figure that stands where it is summoned ("/botand stonefree [skin]",
 * "clear"; OP), as its model is built: it has no stances and does not move. (2.230.0, user requests: "스톤프리도 리메이크
 * 해줘", "본떠서 만들어줘") Its own look is sculpted out of blocks after the anime's design by
 * tools/stand/sculpt_stone_free.py; until then it was the Blockbench model the user made and sent (first
 * "StoneFree_V3.bbmodel", since 2.198.0 V8), which is its skin "픽셀" ({@link StandSkins}): its bones, cubes and texture
 * the model's own, written out by tools/stand/import_stone_free.py as Blockbench exports a Bedrock model. The client's
 * StoneFreeRenderer draws either. (2.190.0, user request: "이제 스탠드로 이식하자 화살로 나오게 하고 q로
 * 소환되게") It is a player's stand too: a client draws a body of its own for each user's (client/stand/StonePuppet,
 * never added to the world) with the look its presence gives it ({@link #look}); the model itself is the same.
 * (2.197.0, user request: "스톤프리도 다른 스탠드들 처럼 생기를 넣어주자") A stand beside its user takes stances and moves
 * (its look's stances, its idle, what trails on it: client/stand/StoneFreeModel turns the model's own bones); the figure
 * still stands as the model is built.
 */
public class StoneFreeEntity extends MobEntity implements GeoEntity {
    /** (2.230.0) The skin the figure is drawn in (its number among Stone Free's skins, StandSkins: 0 its own look). */
    private static final TrackedData<Byte> SKIN=DataTracker.registerData(StoneFreeEntity.class,TrackedDataHandlerRegistry.BYTE);
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);

    public StoneFreeEntity(EntityType<? extends StoneFreeEntity> type,World world){
        super(type,world);setNoGravity(true);setInvulnerable(true);setSilent(true);setAiDisabled(true);setPersistent();
    }
    public static DefaultAttributeContainer.Builder attributes(){return MobEntity.createMobAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH,20);}
    @Override protected void initDataTracker(){super.initDataTracker();dataTracker.startTracking(SKIN,(byte)0);}
    /** The skin it is drawn in (2.230.0): its number among Stone Free's skins (StandSkins), 0 its own look. */
    public int skin(){return dataTracker.get(SKIN);}
    public void setSkin(int number){dataTracker.set(SKIN,(byte)Math.max(0,Math.min(StandSkins.MOST,number)));}
    /** (2.190.0) How a stand beside its user looks this frame (null for the figure, drawn as it is built). */
    public StoneFreeLook look(float delta){return null;}
    @Override public void writeCustomDataToNbt(NbtCompound nbt){super.writeCustomDataToNbt(nbt);nbt.putString("Skin",StandSkins.skin("stone_free",skin()));}
    @Override public void readCustomDataFromNbt(NbtCompound nbt){super.readCustomDataFromNbt(nbt);setSkin(Math.max(0,StandSkins.number("stone_free",nbt.getString("Skin"))));}
    /** Only what gets past invulnerability (/kill, the void) removes it; "/botand stonefree clear" is the usual way. */
    @Override public boolean isInvulnerableTo(DamageSource source){return !source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY);}
    @Override public boolean isPushable(){return false;}
    @Override protected void pushAway(Entity entity){}
    @Override public boolean isCollidable(){return false;}
    @Override public boolean cannotDespawn(){return true;}
    @Override public AnimatableInstanceCache getAnimatableInstanceCache(){return cache;}
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers){}
}
