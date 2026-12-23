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
import net.minecraft.util.math.Box;
import net.minecraft.world.World;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * King Crimson's body (2.225.0, user request: "킹크림슨으로 가자 원작을 참고해서 모델링을 만들어줘 이거 기반으로 만들면 되는데 저
 * 스킨은 눈이 너무 착하거든 원작 킹크림슨은 눈이 ㅈㄴ 살벌하니까 그거 반영해서 만들어줘", with the skin they sent). As
 * an entity it is a figure that stands where it is summoned ("/botand crimson [idle|stand|summon|hero|clear]", OP) and
 * holds a stance, as Crazy Diamond's figure does ({@link CrazyDiamondEntity}); its body, texture and stances come from
 * tools/stand/sculpt_king_crimson.py and make_king_crimson.py (2.226.0, user request: "모델링을 전체적으로 갈아엎고 새로
 * 만들어서": a body of its own in place of the one built from that skin), its motion from the client's KingCrimsonModel.
 * (2.232.0, user request: "이제 킹크림슨에게 생기를 넣자") It has a movement and acts at rest of its own, and comes out as a stand
 * does when it is summoned. (2.235.0) The stand its user calls out with Q is not this in the world but a body each client draws
 * beside them (client/stand/CrimsonPresence), with this one's look and stances.
 */
public class KingCrimsonEntity extends MobEntity implements GeoEntity {
    private static final TrackedData<Integer> STANCE=DataTracker.registerData(KingCrimsonEntity.class,TrackedDataHandlerRegistry.INTEGER);
    /** (2.232.0) Whether it was summoned just now: a client that sees it come draws it coming out as a stand does (client/stand/CrimsonFigure). */
    private static final TrackedData<Boolean> FRESH=DataTracker.registerData(KingCrimsonEntity.class,TrackedDataHandlerRegistry.BOOLEAN);
    /** For how long it is (ticks: a little longer than it takes to come out). */
    private static final int FRESH_FOR=60;
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
    /** The client's crossfade: the stance last drawn, the one before it and when (its age in ticks) the change came. */
    private int shownStance=-1,previousStance;private float changedAt=-1000;

    public KingCrimsonEntity(EntityType<? extends KingCrimsonEntity> type,World world){
        super(type,world);setNoGravity(true);setInvulnerable(true);setSilent(true);setAiDisabled(true);setPersistent();
    }
    public static DefaultAttributeContainer.Builder attributes(){return MobEntity.createMobAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH,20);}
    @Override protected void initDataTracker(){super.initDataTracker();dataTracker.startTracking(STANCE,0);dataTracker.startTracking(FRESH,false);}
    public boolean fresh(){return dataTracker.get(FRESH);}
    public void setFresh(boolean fresh){dataTracker.set(FRESH,fresh);}
    @Override public void tick(){super.tick();if(!getWorld().isClient&&fresh()&&age>FRESH_FOR)setFresh(false);}
    public int stance(){return dataTracker.get(STANCE);}
    public void setStance(int stance){dataTracker.set(STANCE,Math.floorMod(stance,KingCrimsonStance.NAMES.size()));}
    /**
     * For the client's model, once a frame: how far (0 to 1, eased) the figure has gone over from the stance before
     * ({@link #previousStance()}) to the current one. A change is seen on the frame it arrives and eased in from there.
     */
    public float blend(float delta){
        int now=stance();float clock=age+delta;
        if(shownStance<0){shownStance=now;previousStance=now;}
        else if(now!=shownStance){previousStance=shownStance;shownStance=now;changedAt=clock;}
        return KingCrimsonStance.crossfade(clock-changedAt);
    }
    public int previousStance(){return previousStance;}
    /** (2.235.0) The look of a stand beside its user this frame (client/stand/CrimsonPuppet); null: a figure, drawn as its stance and its age have it. */
    public KingCrimsonLook look(float delta){return null;}
    @Override public void writeCustomDataToNbt(NbtCompound nbt){super.writeCustomDataToNbt(nbt);nbt.putString("Stance",KingCrimsonStance.NAMES.get(stance()));}
    @Override public void readCustomDataFromNbt(NbtCompound nbt){super.readCustomDataFromNbt(nbt);setStance(Math.max(0,KingCrimsonStance.NAMES.indexOf(nbt.getString("Stance"))));}
    /** Only what gets past invulnerability (/kill, the void) removes it; "/botand crimson clear" is the usual way. */
    @Override public boolean isInvulnerableTo(DamageSource source){return !source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY);}
    /** (2.232.0) Room round it for what its acts reach: its body to its sides, its fist ahead, its phantoms. */
    @Override public Box getVisibilityBoundingBox(){return getBoundingBox().expand(1.9,.4,1.9);}
    @Override public boolean isPushable(){return false;}
    @Override protected void pushAway(Entity entity){}
    @Override public boolean isCollidable(){return false;}
    @Override public boolean cannotDespawn(){return true;}
    @Override public AnimatableInstanceCache getAnimatableInstanceCache(){return cache;}
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers){}
}
