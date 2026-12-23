package dev.sangwoo.celestialfall.client.stand;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.stand.KingCrimsonEpitaph;
import dev.sangwoo.celestialfall.training.TrainingDummyEntity;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;

/**
 * Someone a second ahead of themselves (2.239.0): the double King Crimson's Epitaph shows of a body whose future is known
 * (CrimsonEpitaph.Future). It is a body of the same kind, not in the world, that goes through the plan step by step as they
 * will: it walks their walk, their stand floats beside it, and it does what they will do in their own motions (CrimsonActs).
 * Nothing here draws it on the screen: {@link #draw} has its own renderers draw it, into whatever it is given.
 */
final class CrimsonGhost {
    /** Ids no server's entity has (and the stands' puppets do not: GeckoLib keeps a body's animation by its id). */
    private static int next=-7_000_000;
    final CrimsonEpitaph.Future future;final UUID id=UUID.randomUUID();
    /** Whom it is the double of, as they are in the world here. */
    LivingEntity source;LivingEntity body;
    CrimsonActs.Who who=CrimsonActs.Who.HANDS;private StandDouble stand;private CrimsonActs.Who standOf;
    /** Its own tick: its body goes from where the plan has it as this tick ends to where it is as the next does. */
    long tick;final ArrayDeque<CrimsonActs.Act> acts=new ArrayDeque<>();
    private final Set<Integer> told=new HashSet<>();
    CrimsonGhost(CrimsonEpitaph.Future future,LivingEntity source,long tick){
        this.future=future;this.source=source;this.tick=tick-1;make();to(tick);
    }

    /** A player's double: with their skin and their build, and no name. */
    private static final class Player extends OtherClientPlayerEntity {
        private final UUID of;
        Player(ClientWorld world,UUID id,AbstractClientPlayerEntity of){super(world,new GameProfile(id,of.getGameProfile().getName()));this.of=of.getUuid();setId(next--);}
        @Override protected PlayerListEntry getPlayerListEntry(){var h=MinecraftClient.getInstance().getNetworkHandler();return h==null||of==null?null:h.getPlayerListEntry(of);}
        @Override public boolean isSpectator(){return false;}
        @Override public boolean shouldRenderName(){return false;}
        @Override public boolean isCustomNameVisible(){return false;}
    }
    private void make(){
        var was=body;var world=(ClientWorld)source.getWorld();told.clear();
        if(source instanceof AbstractClientPlayerEntity p){body=new Player(world,id,p);CombatClient.doubled(id,p.getUuid());}
        else{
            var e=source.getType().create(world);
            if(!(e instanceof LivingEntity l))throw new IllegalStateException("no double of "+source.getType());
            l.setId(next--);l.setUuid(id);body=l;
        }
        body.age=was==null?source.age:was.age;body.limbAnimator.setSpeed(source.limbAnimator.getSpeed());
        body.setPosition(source.getPos());look(source.getYaw(),source.getPitch());look(source.getYaw(),source.getPitch());
        if(body instanceof AbstractClientPlayerEntity)stand=null;
    }
    /** What it is, wears and holds: as they do now (the stand they have out, their armour, what is in their hands). */
    private void same(){
        var changed=source.getDataTracker().getChangedEntries();var now=new HashSet<Integer>();
        if(changed!=null)for(var e:changed)now.add(e.id());
        // (something that is as it was at first is not told of: made anew)
        if(!now.containsAll(told)&&!told.isEmpty()){make();}
        told.addAll(now);
        if(changed!=null)body.getDataTracker().writeUpdatedEntries(changed);
        for(var slot:EquipmentSlot.values()){
            var has=source.getEquippedStack(slot);if(!ItemStack.areEqual(body.getEquippedStack(slot),has))body.equipStack(slot,has.copy());
        }
        body.hurtTime=0;body.deathTime=0;body.setSneaking(false);body.setInvisible(false);
    }
    private void look(float yaw,float pitch){
        body.prevYaw=body.getYaw();float to=body.prevYaw+MathHelper.wrapDegrees(yaw-body.prevYaw);body.setYaw(to);
        body.prevHeadYaw=body.headYaw;body.headYaw=body.headYaw+MathHelper.wrapDegrees(yaw-body.headYaw);
        body.prevBodyYaw=body.bodyYaw;body.bodyYaw=body.bodyYaw+MathHelper.wrapDegrees(yaw-body.bodyYaw);
        body.prevPitch=body.getPitch();body.setPitch(pitch);
    }
    float yaw(){return body.getYaw();}
    float prevYaw(){return body.prevYaw;}

    /** Goes on to {@code to}, living through every tick on the way. */
    void to(long to){
        if(to-tick>80)tick=to-80;
        while(tick<to){tick++;step();}
    }
    private void step(){
        var from=future.at(tick);var on=future.at(tick+1);
        if(from==null)from=on;if(from==null)return;if(on==null)on=from;
        same();
        body.prevX=body.lastRenderX=from.x();body.prevY=body.lastRenderY=from.y();body.prevZ=body.lastRenderZ=from.z();
        body.setPosition(on.x(),on.y(),on.z());body.setOnGround(on.ground());look(on.yaw(),on.pitch());body.setSprinting(on.run());
        body.age++;body.updateLimbs(false);
        var p=body instanceof AbstractClientPlayerEntity a?a:null;
        var now=p==null?CrimsonActs.Who.HANDS:CrimsonActs.of(p);if(now!=who){who=now;acts.clear();}
        CrimsonActs.forget(acts,tick);
        if(from.act()==KingCrimsonEpitaph.LET){for(var a:acts)if(a.act==KingCrimsonEpitaph.PRESS&&a.code==from.code()&&a.let==Long.MAX_VALUE)a.let=tick;}
        else if(from.act()==KingCrimsonEpitaph.DASH){dashed=tick;dashForward=from.swing()/3-1;dashSide=from.swing()%3-1;}
        else if(from.act()!=KingCrimsonEpitaph.NOTHING){
            var a=new CrimsonActs.Act(tick,from.act(),from.code(),from.swing(),from.flags(),from.yaw(),from.at());acts.addLast(a);
            // (a weapon or a tool in the hand: Minecraft's own swing of the arm)
            if(p!=null&&a.basic()&&!p.getMainHandStack().isEmpty()&&(who==CrimsonActs.Who.HANDS||who==CrimsonActs.Who.CRIMSON))swung=tick;
        }
        if(p!=null)CrimsonActs.begins(this);
        body.lastHandSwingProgress=body.handSwingProgress;float swing=(tick+1-swung)/6f;body.handSwingProgress=swing>=0&&swing<1?swing:0;
        if(body.lastHandSwingProgress>body.handSwingProgress)body.lastHandSwingProgress=0;
        if(p!=null){
            CombatClient.doubled(p,on.guard(),p.getWorld().getTime()-Math.min(1000,tick-dashed),dashForward,dashSide);
            if(standOf!=who||stand==null){standOf=who;stand=StandDouble.of(p);}
            if(stand!=null)stand.follow(p);
        }
    }
    private long swung=Long.MIN_VALUE/4;
    /** (2.240.0) When its last dash began, and which way it went. */
    private long dashed=Long.MIN_VALUE/4;private int dashForward=1,dashSide;
    void gone(){CombatClient.undoubled(id);}

    /** Where its feet are {@code delta} into its tick. */
    Vec3d feet(float delta){return new Vec3d(MathHelper.lerp(delta,body.prevX,body.getX()),MathHelper.lerp(delta,body.prevY,body.getY()),MathHelper.lerp(delta,body.prevZ,body.getZ()));}
    /** What there is of it to be told apart as it is drawn (its own body, its stand's, its stand's flying arms). */
    interface Parts{void next(int part);}
    static final int BODY=0,STAND=1,ARMS=2;
    /** Its own renderers draw it {@code delta} into its tick into {@code into}, the world's axes about {@code anchor}. */
    void draw(MinecraftClient mc,Vec3d anchor,float delta,VertexConsumerProvider into,Parts parts){
        var dispatcher=mc.getEntityRenderDispatcher();var m=new MatrixStack();
        CrimsonActs.put(this);
        // (the afterimages of a fast body are of bodies in the world: not of this one)
        dev.sangwoo.celestialfall.client.kageno.BodyGhost.world(false);
        var clock=((dev.sangwoo.celestialfall.mixin.client.TickShareAccess)mc).botand$ticks();float share=clock.tickDelta;clock.tickDelta=delta;
        // (a renderer that takes a place of the world to where it is drawn, or back, as a finger stretched out to somebody:
        // it is as if seen from the anchor, looking the way the world's axes go)
        var camera=mc.gameRenderer.getCamera();var eye=camera.getPos();var turn=new Matrix3f(RenderSystem.getInverseViewRotationMatrix());
        ((dev.sangwoo.celestialfall.mixin.client.CameraPlaceAccess)camera).botand$place(anchor);RenderSystem.setInverseViewRotationMatrix(new Matrix3f());
        try{
            if(body instanceof TrainingDummyEntity d){
                CrimsonActs.Act last=null;for(var a:acts)if(a.basic())last=a;
                boolean on=last!=null&&tick-last.at<20;d.shows(on?last.swing:0,on?d.getWorld().getTime()-(tick-last.at):-1000);
            }
            parts.next(BODY);
            var renderer=dispatcher.getRenderer(body);var off=renderer.getPositionOffset(body,delta);var at=feet(delta);
            m.push();m.translate(at.x-anchor.x+off.x,at.y-anchor.y+off.y,at.z-anchor.z+off.z);
            renderer.render(body,MathHelper.lerp(delta,body.prevYaw,body.getYaw()),delta,m,into,LightmapTextureManager.MAX_LIGHT_COORDINATE);m.pop();
            if(stand!=null&&body instanceof AbstractClientPlayerEntity p){
                boolean[] first={true};
                stand.place(p,delta,e->{
                    parts.next(first[0]?STAND:ARMS);first[0]=false;stands(mc,e,anchor,delta,m,into);
                });
            }
        }finally{
            clock.tickDelta=share;CrimsonActs.take(this);
            ((dev.sangwoo.celestialfall.mixin.client.CameraPlaceAccess)camera).botand$place(eye);RenderSystem.setInverseViewRotationMatrix(turn);
            dev.sangwoo.celestialfall.client.kageno.BodyGhost.world(true);
        }
    }
    private static <E extends Entity> void stands(MinecraftClient mc,E e,Vec3d anchor,float delta,MatrixStack m,VertexConsumerProvider into){
        var at=e.getPos();m.push();m.translate(at.x-anchor.x,at.y-anchor.y,at.z-anchor.z);
        mc.getEntityRenderDispatcher().getRenderer(e).render(e,e.getYaw(),delta,m,into,LightmapTextureManager.MAX_LIGHT_COORDINATE);m.pop();
    }
}
