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
 * Crazy Diamond's body (2.168.0, user request: "이름은 크레이지 다이아몬드야 원작 찾아보면서 참고해서 모델링 만들어", with the
 * skin they sent). As an entity it is a figure that stands where it is summoned ("/botand diamond [idle|hero|stand|summon]
 * [skin]", "clear"; OP) and holds a stance, as Gold Experience's figure does ({@link GoldExperienceEntity}); its body and
 * texture come from tools/stand/sculpt_crazy_diamond.py (2.229.0; its skin "픽셀"'s from import_crazy_diamond_pixel.py), its
 * stances from make_crazy_diamond.py, its motion from the client's CrazyDiamondModel. (2.170.0) It is a player's stand too: a client draws a body of its own for each user's
 * (client/stand/DiamondPuppet, never added to the world) with the look its presence gives it ({@link #look}).
 */
public class CrazyDiamondEntity extends MobEntity implements GeoEntity {
    private static final TrackedData<Integer> STANCE=DataTracker.registerData(CrazyDiamondEntity.class,TrackedDataHandlerRegistry.INTEGER);
    /** (2.229.0) The skin the figure is drawn in (its number among Crazy Diamond's skins, StandSkins: 0 its own look). */
    private static final TrackedData<Byte> SKIN=DataTracker.registerData(CrazyDiamondEntity.class,TrackedDataHandlerRegistry.BYTE);
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
    /** The client's crossfade: the stance last drawn, the one before it and when (its age in ticks) the change came. */
    private int shownStance=-1,previousStance;private float changedAt=-1000;

    public CrazyDiamondEntity(EntityType<? extends CrazyDiamondEntity> type,World world){
        super(type,world);setNoGravity(true);setInvulnerable(true);setSilent(true);setAiDisabled(true);setPersistent();
    }
    public static DefaultAttributeContainer.Builder attributes(){return MobEntity.createMobAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH,20);}
    @Override protected void initDataTracker(){super.initDataTracker();dataTracker.startTracking(STANCE,0);dataTracker.startTracking(SKIN,(byte)0);}
    /** The skin it is drawn in (2.229.0): its number among Crazy Diamond's skins (StandSkins), 0 its own look. */
    public int skin(){return dataTracker.get(SKIN);}
    public void setSkin(int number){dataTracker.set(SKIN,(byte)Math.max(0,Math.min(StandSkins.MOST,number)));}
    public int stance(){return dataTracker.get(STANCE);}
    public void setStance(int stance){dataTracker.set(STANCE,Math.floorMod(stance,CrazyDiamondStance.NAMES.size()));}
    /**
     * For the client's model, once a frame: how far (0 to 1, eased) the figure has gone over from the stance before
     * ({@link #previousStance()}) to the current one. A change is seen on the frame it arrives and eased in from there.
     */
    public float blend(float delta){
        int now=stance();float clock=age+delta;
        if(shownStance<0){shownStance=now;previousStance=now;}
        else if(now!=shownStance){previousStance=shownStance;shownStance=now;changedAt=clock;}
        return CrazyDiamondStance.crossfade(clock-changedAt);
    }
    public int previousStance(){return previousStance;}
    /** (2.170.0) How a stand beside its user looks this frame (null for the figure, which goes by its stance). */
    public CrazyDiamondLook look(float delta){return null;}
    @Override public void writeCustomDataToNbt(NbtCompound nbt){super.writeCustomDataToNbt(nbt);nbt.putString("Stance",CrazyDiamondStance.NAMES.get(stance()));nbt.putString("Skin",StandSkins.skin("crazy_diamond",skin()));}
    @Override public void readCustomDataFromNbt(NbtCompound nbt){
        super.readCustomDataFromNbt(nbt);setStance(Math.max(0,CrazyDiamondStance.NAMES.indexOf(nbt.getString("Stance"))));
        setSkin(Math.max(0,StandSkins.number("crazy_diamond",nbt.getString("Skin"))));
    }
    /** Only what gets past invulnerability (/kill, the void) removes it; "/botand diamond clear" is the usual way. */
    @Override public boolean isInvulnerableTo(DamageSource source){return !source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY);}
    @Override public boolean isPushable(){return false;}
    @Override protected void pushAway(Entity entity){}
    @Override public boolean isCollidable(){return false;}
    @Override public boolean cannotDespawn(){return true;}
    @Override public AnimatableInstanceCache getAnimatableInstanceCache(){return cache;}
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers){}
}
