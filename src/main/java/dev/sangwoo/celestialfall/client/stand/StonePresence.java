package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.stand.StandHolder;
import dev.sangwoo.celestialfall.stand.StandManager;
import dev.sangwoo.celestialfall.stand.StoneFreeLook;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Every Stone Free that is out, as this client sees it (2.190.0, user request: "이제 스탠드로 이식하자 화살로 나오게 하고
 * q로 소환되게"). It is a stand as Star Platinum, Gold Experience and Crazy Diamond are ({@link StandPresence},
 * {@link GoldPresence}, {@link DiamondPresence}, whose place beside its user and whose way of following them this keeps):
 * the server says whose is out (StandSummon, tracked on the player: the same Q and the same word); here each one comes out
 * of its user, floats at their right shoulder a little behind them and goes back ({@link StoneTimeline}). One already out
 * when its user comes into sight is simply there. It follows its user once a tick by a critically damped spring and is
 * drawn between ticks (GoldFollow), its look worked out for the frame's own moment, its whole body leaning as it goes.
 * Coming out and going back, faint blue afterimages trail it. While it is out it and its user are wrapped in a blue aura
 * (StandAuraLayer's blue: the blue of its body), which comes and goes with its glow.
 * <p>
 * (2.197.0, user request: "스톤프리도 다른 스탠드들 처럼 생기를 넣어주자") It is alive as the others are: it comes out curled
 * up, opens into a pose and settles into floating at rest, where it breathes, sways and ripples its fingers (StoneTimeline,
 * StoneFreeMotion); following its user its head looks round first, its legs trail and its arms drift back (GoldFollow).
 * All of it is the model's own bones turned; the model the user made is drawn as it is (StoneFreeRenderer).
 * <p>
 * What it has none of: it has no skills; and it is silent coming and going (the other stands' calls are cut from
 * recordings the user sent, and none was sent for it).
 */
public final class StonePresence {
    private static final Map<UUID,Presence> ALL=new HashMap<>();
    private static Set<Integer> seen=new HashSet<>(),seenNow=new HashSet<>();
    private static long ticks;private static Object world;
    private static final StoneFreeLook ghost=new StoneFreeLook(),trail=new StoneFreeLook();
    /** Its afterimages' colour coming out and going back: the blue of its body, paler. */
    static final float GHOST_RED=.6f,GHOST_GREEN=.84f,GHOST_BLUE=1f;
    private StonePresence(){}
    public static void initialize(){ClientTickEvents.END_CLIENT_TICK.register(StonePresence::tick);}

    /** Whether this player's Stone Free is out, as far as this client can tell. */
    static boolean out(PlayerEntity p){return MapClient.enabled()&&StandManager.stoneFree(p)&&!p.isSleeping()&&((StandHolder)p).botand$isStandOut();}
    /** The look this player's stand was last drawn with (null when none is drawn): for the capture tools' logs. */
    public static StoneFreeLook shown(UUID owner){var s=ALL.get(owner);return s==null||!s.drawn?null:s.puppet.look;}
    /** Seconds since this player's stand last came out or went back, and whether it is out (null when there is none). */
    public static float[] state(UUID owner){var s=ALL.get(owner);return s==null?null:new float[]{(ticks-1-s.since)/20f,s.out?1:0};}
    /** For the capture tools: where this player's stand was last drawn from them (blocks ahead of them and to their right, the way they face). */
    public static String describe(PlayerEntity p,float delta){
        var s=ALL.get(p.getUuid());if(s==null||s.body==null)return "no stand drawn";
        var d=s.body.at().subtract(p.getLerpedPos(delta));double r=Math.toRadians(p.getHeadYaw()),fx=-Math.sin(r),fz=Math.cos(r);
        return String.format(java.util.Locale.ROOT,"stand drawn %.2f ahead, %.2f to the right, %.2f up",d.x*fx+d.z*fz,-d.x*fz+d.z*fx,d.y);
    }
    /** How many are out or going back in this client's sight (for the capture tools' logs). */
    public static int count(){return ALL.size();}

    private static void tick(MinecraftClient mc){
        if(mc.world!=world){ALL.clear();seen.clear();world=mc.world;}
        if(mc.world==null||mc.isPaused())return;
        ticks++;
        seenNow.clear();
        for(var p:mc.world.getPlayers()){
            seenNow.add(p.getId());
            boolean out=out(p);
            var s=ALL.get(p.getUuid());
            if(s!=null&&s.entity!=p.getId()){ALL.remove(p.getUuid());s=null;}
            if(s==null){
                if(!out)continue;
                s=new Presence(p,mc);
                // out before this body came into sight (a respawned or newly seen player): already at rest
                s.since=seen.contains(p.getId())?ticks-1:Long.MIN_VALUE/4;
                ALL.put(p.getUuid(),s);
            }else if(out!=s.out){
                // the frames to come show the tick before this one to this one: the change starts where they start,
                // from the look the last one had got to there, so nothing jumps
                s.look(ticks-1,trail);s.from.set(trail);s.hasFrom=true;s.out=out;s.since=ticks-1;
            }
            // its user stopped in a time stop: it stands as it stood, neither following nor stirring
            if(StandTimeStop.stopped(p))continue;
            s.follow(p);s.puppet.age++;
        }
        ALL.values().removeIf(s->!seenNow.contains(s.entity)||!s.out&&StoneTimeline.gone((ticks-1-s.since)/20f));
        var swap=seen;seen=seenNow;seenNow=swap;
    }

    /**
     * Draws them this frame (StandPresence calls it before the auras are laid, so theirs wrap bodies already drawn);
     * {@code hidden}: none show (a strange space's, a flat frame's or a painted shot's cutscene has the screen).
     */
    static void render(MinecraftClient mc,WorldRenderContext c,boolean hidden,List<StandPresence.Drawn> drawn){
        for(var s:ALL.values())s.drawn=false;
        if(hidden||ALL.isEmpty())return;
        float delta=c.tickDelta();var cam=c.camera().getPos();var dispatcher=mc.getEntityRenderDispatcher();
        for(var s:ALL.values()){
            if(!(mc.world.getEntityById(s.entity) instanceof PlayerEntity p)||p.isInvisible())continue;
            var look=s.puppet.look;
            // its user stopped in a time stop: as it stood on the last frame drawn before, nothing of it stirring
            if(StandTimeStop.stopped(p)&&s.heldAt!=null){
                look.set(s.held);s.puppet.place(s.heldAt,s.heldYaw);
                if(look.alpha<.003f||c.frustum()!=null&&!c.frustum().isVisible(s.puppet.getBoundingBox().expand(1.2)))continue;
                s.drawn=true;
                dispatcher.render(s.puppet,s.heldAt.x-cam.x,s.heldAt.y-cam.y,s.heldAt.z-cam.z,s.heldYaw,s.heldDelta,c.matrixStack(),c.consumers(),dispatcher.getLight(s.puppet,s.heldDelta));
                drawn.add(new StandPresence.Drawn(s.puppet,p,s.heldDelta));
                continue;
            }
            s.place(p,delta,look);
            s.held.set(look);s.heldAt=s.puppet.getPos();s.heldYaw=s.puppet.getYaw();s.heldDelta=delta;
            if(look.alpha<.003f)continue;
            if(c.frustum()!=null&&!c.frustum().isVisible(s.puppet.getBoundingBox().expand(1.2)))continue;
            s.drawn=true;
            var at=s.puppet.getPos();float yaw=s.puppet.getYaw();
            dispatcher.render(s.puppet,at.x-cam.x,at.y-cam.y,at.z-cam.z,yaw,delta,c.matrixStack(),c.consumers(),dispatcher.getLight(s.puppet,delta));
            drawn.add(new StandPresence.Drawn(s.puppet,p,delta));
            s.body=new StandPresence.Body(at,yaw,look.scale);
            // coming out or going back: faint blue afterimages where it was a moment ago (the same pose: GeckoLib poses a
            // body once a frame)
            float main=look.out;ghost.set(look);
            for(int i=1;i<=3;i++){
                s.look(ticks-1-i*.7+delta,trail);
                float a=ghost.alpha*Math.min(1,Math.abs(main-trail.out)*6)*(.42f-.11f*i);
                if(a<.02f)continue;
                look.set(ghost);look.out=trail.out;look.alpha=a;look.red=GHOST_RED;look.green=GHOST_GREEN;look.blue=GHOST_BLUE;look.shadow=0;look.glow=0;
                s.put(p,delta,look);
                var g=s.puppet.getPos();
                dispatcher.render(s.puppet,g.x-cam.x,g.y-cam.y,g.z-cam.z,yaw,delta,c.matrixStack(),c.consumers(),dispatcher.getLight(s.puppet,delta));
            }
            look.set(ghost);s.put(p,delta,look);
        }
    }
    /**
     * The blue aura's bearers this frame: each stand that shows and its user, as strong as its glow (none round one
     * stopped in a time stop: its flames would stir). Returns how much brighter it burns just after one has come out.
     */
    static float bearers(MinecraftClient mc,WorldRenderContext c,List<StandAuraLayer.Bearer> into){
        float flare=0;
        for(var s:ALL.values()){
            if(!(mc.world.getEntityById(s.entity) instanceof PlayerEntity p)||p.isInvisible()||StandTimeStop.stopped(p))continue;
            var look=s.puppet.look;float k=MathHelper.clamp(look.glow,0,1);
            if(k<.01f)continue;
            if(s.drawn)into.add(StandAuraLayer.Bearer.blue(s.puppet,StandAuraLayer.STAND,k));
            if(StandPresence.shows(c,p))into.add(StandAuraLayer.Bearer.blue(p,StandAuraLayer.USER,k));
            flare=Math.max(flare,look.glow-1);
        }
        return flare;
    }

    private static final class Presence {
        final int entity;final UUID owner;final StonePuppet puppet;
        boolean out=true,hasFrom,drawn;long since;
        /** The look when the last change came, which the next one starts from. */
        final StoneFreeLook from=new StoneFreeLook();
        /** Where it floats and faces and how fast it goes, followed once a tick and drawn between ticks on the cubic through them (GoldFollow). */
        final GoldFollow follow=new GoldFollow();
        /** Where it was last drawn. */
        StandPresence.Body body;
        /** Its look, place and facing on the last frame drawn and that frame's moment: how it stands while its user is stopped in a time stop. */
        final StoneFreeLook held=new StoneFreeLook();Vec3d heldAt;float heldYaw,heldDelta=1;
        Presence(PlayerEntity p,MinecraftClient mc){entity=p.getId();owner=p.getUuid();puppet=new StonePuppet(mc.world);}

        /** Its look at the client clock {@code clock} (ticks): coming out, at rest, or going back. */
        StoneFreeLook look(double clock,StoneFreeLook into){return StoneTimeline.at(out,(float)((clock-since)/20),hasFrom?from:null,into);}
        /** Once a tick: swing round to its user's facing (their head's) and close in on its place beside them, each by a critically damped spring (GoldFollow). */
        void follow(PlayerEntity p){
            float target=p.getHeadYaw();
            if(!follow.started){var slot=slot(p,target);follow.start(slot.x,slot.y,slot.z,target);return;}
            follow.turn(target);
            var slot=slot(p,(float)follow.yaw);
            follow.move(slot.x,slot.y,slot.z,p.getX(),p.getZ(),StandPresence.GAP,StandPresence.JUMP);
        }
        static Vec3d slot(PlayerEntity p,float yaw){
            double r=Math.toRadians(yaw),fx=-Math.sin(r),fz=Math.cos(r);
            // Minecraft's yaw: 0 faces south (+z); the right hand is then west (-x)
            return p.getPos().add(-fz*StandPresence.RIGHT-fx*StandPresence.BACK,StandPresence.UP,fx*StandPresence.RIGHT-fz*StandPresence.BACK);
        }
        /** This frame: the look for the frame's moment, how it leans and what trails on it as it follows, and the body put where it floats. */
        void place(PlayerEntity p,float delta,StoneFreeLook look){
            if(!follow.started)follow(p);
            look(ticks-1d+delta,look);
            float yawNow=(float)follow.yaw(delta);
            double vx=follow.vx(delta),vz=follow.vz(delta);
            double r=Math.toRadians(yawNow),fx=-Math.sin(r),fz=Math.cos(r);
            double forward=vx*fx+vz*fz,side=-vx*fz+vz*fx;
            look.lean=lean(forward)*look.out;
            look.roll=roll(side)*look.out;
            // (2.197.0) what trails on it as it goes, and its head looking round ahead of it
            follow.trail(delta,look.out,look);
            put(p,delta,look);
        }
        /** The body where the look puts it: {@code out} of the way from its user's feet to its place, facing as it follows. */
        void put(PlayerEntity p,float delta,StoneFreeLook look){
            var home=p.getLerpedPos(delta);var at=new Vec3d(follow.x(delta),follow.y(delta),follow.z(delta));
            puppet.place(home.lerp(at,look.out),(float)follow.yaw(delta));
        }
    }
    /** How far its whole body leans forward going {@code forward} blocks a second its own way (degrees), as the other stands'. */
    static float lean(double forward){return MathHelper.clamp((float)forward*2.4f,-8,16);}
    /** How far it tips to the side going {@code side} blocks a second to its right (degrees), as the other stands'. */
    static float roll(double side){return MathHelper.clamp((float)side*-2f,-10,10);}
}
