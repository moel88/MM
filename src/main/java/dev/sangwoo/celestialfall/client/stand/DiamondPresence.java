package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.stand.CrazyDiamondLook;
import dev.sangwoo.celestialfall.stand.CrazyDiamondStance;
import dev.sangwoo.celestialfall.stand.StandHolder;
import dev.sangwoo.celestialfall.stand.StandManager;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Every Crazy Diamond that is out, as this client sees it (2.170.0: its rush, E, needs it out). It is a stand as Star
 * Platinum and Gold Experience are ({@link StandPresence}, {@link GoldPresence}, whose place beside its user and whose way
 * of following them this keeps): the server says whose is out (StandSummon, tracked on the player: the same Q and the same
 * word); here each one comes out of its user curled up, opens into the pose it strikes, floats at their right shoulder a
 * little behind them breathing heavily (its own idle) and goes back ({@link DiamondTimeline}). One already out when its
 * user comes into sight is simply there. It follows its user once a tick by a critically damped spring and is drawn
 * between ticks (GoldFollow), its look worked out for the frame's own moment. Coming out and going back, faint pink
 * afterimages trail it. While it is out it and its user are wrapped in its aura (StandAuraLayer.Look.GEM: pink, light
 * cut as a gem is), which comes and goes with its glow. (2.187.0, user request: "이번에는 Q소환 효과음 q해제 효과음은 스타플래티나랑 골익이랑 똑같이")
 * Called out or back by its user (Q) it is heard as Star Platinum is (StandCall): its own call as it starts to come
 * out, the same sound as Star Platinum's as it starts to go back; out or back otherwise, it is silent.
 * <p>
 * Its rush (E; the rush is heard by StandRush, what it does through it is DiamondRush): it goes round to the front of its
 * user on an arc past their shoulder (never through them), facing where they face, throws its fists, afterimages of its
 * arms flying with it (each a body of its own: GeckoLib poses a body once a frame), and goes back. (2.171.0) Its R (the
 * blow that comes back, DiamondPunch): the same way round to the front, its one heavy punch thrown, and whom it struck held
 * out at until the floor is mended and they are drawn home; laid over its rush in the order the two began.
 */
public final class DiamondPresence {
    private static final Map<UUID,Presence> ALL=new HashMap<>();
    private static Set<Integer> seen=new HashSet<>(),seenNow=new HashSet<>();
    private static long ticks;private static Object world;
    private static final CrazyDiamondLook ghost=new CrazyDiamondLook(),trail=new CrazyDiamondLook();
    /** Frames drawn (a body's place is this frame's only: {@link #body}). */
    private static long frames;
    /** Its afterimages' colour coming out and going back: the pink of its body, paler. */
    static final float GHOST_RED=1f,GHOST_GREEN=.62f,GHOST_BLUE=.88f;
    /** (2.172.0) Their colour, and its rush's flying arms', in its restoration mode: the restoring light's yellow, paler. */
    static final float YELLOW_GREEN=.9f,YELLOW_BLUE=.5f;
    private DiamondPresence(){}
    public static void initialize(){ClientTickEvents.END_CLIENT_TICK.register(DiamondPresence::tick);}

    /** Whether this player's Crazy Diamond is out, as far as this client can tell. */
    static boolean out(PlayerEntity p){return MapClient.enabled()&&StandManager.crazyDiamond(p)&&!p.isSleeping()&&((StandHolder)p).botand$isStandOut();}
    /** The look this player's stand was last drawn with (null when none is drawn): for the capture tools' logs. */
    public static CrazyDiamondLook shown(UUID owner){var s=ALL.get(owner);return s==null||!s.drawn?null:s.puppet.look;}
    /** Seconds since this player's stand last came out or went back, and whether it is out (null when there is none). */
    public static float[] state(UUID owner){var s=ALL.get(owner);return s==null?null:new float[]{(ticks-1-s.since)/20f,s.out?1:0};}
    /** Where this player's stand was drawn this frame (null if it was not): for its rush's light (DiamondRushFx). */
    static StandPresence.Body body(UUID owner){var s=ALL.get(owner);return s==null||s.bodyFrame!=frames?null:s.body;}
    /** For the capture tools: where this player's stand was last drawn (null if it was not), whatever the frame. */
    public static StandPresence.Body lastDrawn(UUID owner){var s=ALL.get(owner);return s==null?null:s.body;}
    /** For the capture tools: where this player's stand was last drawn from them (blocks ahead of them and to their right, the way they face) and how many of its rush's arms' bodies it has. */
    public static String describe(PlayerEntity p,float delta){
        var s=ALL.get(p.getUuid());if(s==null||s.body==null)return "no stand drawn";
        var d=s.body.at().subtract(p.getLerpedPos(delta));double r=Math.toRadians(p.getHeadYaw()),fx=-Math.sin(r),fz=Math.cos(r);int arms=0;for(var a:s.arms)if(a!=null)arms++;
        return String.format(java.util.Locale.ROOT,"stand drawn %.2f ahead, %.2f to the right, %.2f up, %d arms' bodies",d.x*fx+d.z*fz,-d.x*fz+d.z*fx,d.y,arms);
    }
    /** For the capture tools: the skin this player's stand was last drawn in this frame (null if it was not). */
    public static DiamondSkin drawnIn(UUID owner){var s=ALL.get(owner);return s==null||!s.drawn?null:s.puppet.skin;}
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
                // (2.187.0) coming out in sight: its call heard as it starts (if its user called it), as Star Platinum's
                if(seen.contains(p.getId()))StandCall.changed(mc,p,true,StandCall.DIAMOND_SUMMON);
            }else if(out!=s.out){
                // the frames to come show the tick before this one to this one: the change starts where they start,
                // from the look the last one had got to there, so nothing jumps
                s.look(ticks-1,trail);s.from.set(trail);s.hasFrom=true;s.out=out;s.since=ticks-1;
                // (2.187.0) and so does its sound: its call, or the sound of it going, if its user called it so
                StandCall.changed(mc,p,out,StandCall.DIAMOND_SUMMON);
            }
            // its user stopped in a time stop: it stands as it stood, neither following nor stirring
            if(StandTimeStop.stopped(p))continue;
            s.follow(p);s.puppet.age++;
        }
        ALL.values().removeIf(s->!seenNow.contains(s.entity)||!s.out&&DiamondTimeline.gone((ticks-1-s.since)/20f));
        var swap=seen;seen=seenNow;seenNow=swap;
    }

    /**
     * Draws them this frame (StandPresence calls it before the auras are laid, so theirs wrap bodies already drawn);
     * {@code hidden}: none show (a strange space's or a flat frame's cutscene has the screen).
     */
    static void render(MinecraftClient mc,WorldRenderContext c,boolean hidden,List<StandPresence.Drawn> drawn){
        frames++;
        for(var s:ALL.values())s.drawn=false;
        if(hidden||ALL.isEmpty())return;
        float delta=c.tickDelta();var cam=c.camera().getPos();var dispatcher=mc.getEntityRenderDispatcher();
        // (2.177.0; 2.181.0) a painted shot of a beatdown on this client's camera: only its stand is in it; the shot of their
        // hand out of its rock: none
        var painting=DiamondStage.painting(delta);
        if(DiamondStage.handing(delta)!=null)return;
        // (2.181.0) the shots of their face beaten: its stand not drawn (the clip's: only its fists' light), but placed (its effects go by it)
        var standless=DiamondStage.standless(delta);
        for(var s:ALL.values()){
            if(!(mc.world.getEntityById(s.entity) instanceof PlayerEntity p)||p.isInvisible())continue;
            if(painting!=null&&!painting.user.equals(s.owner))continue;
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
            var rush=s.place(p,delta,look);
            s.held.set(look);s.heldAt=s.puppet.getPos();s.heldYaw=s.puppet.getYaw();s.heldDelta=delta;
            if(look.alpha<.003f)continue;
            // (2.181.0) its beatdown's rush from its own eyes on this client's cutscene camera: not it (it is round the
            // lens) but the flurry of its fists shot out of the screen (DiamondFlurry)
            if(s.beat!=null&&DiamondBeatdown.povOnCamera(s.beat,delta)){
                s.body=new StandPresence.Body(s.puppet.getPos(),s.puppet.getYaw(),look.scale);s.bodyFrame=frames;
                flurry(mc,c,s,delta);
                continue;
            }
            if(standless!=null&&s.beat==standless){s.body=new StandPresence.Body(s.puppet.getPos(),s.puppet.getYaw(),look.scale);s.bodyFrame=frames;continue;}
            if(c.frustum()!=null&&!c.frustum().isVisible(s.puppet.getBoundingBox().expand(1.2)))continue;
            s.drawn=true;
            var at=s.puppet.getPos();float yaw=s.puppet.getYaw();
            dispatcher.render(s.puppet,at.x-cam.x,at.y-cam.y,at.z-cam.z,yaw,delta,c.matrixStack(),c.consumers(),dispatcher.getLight(s.puppet,delta));
            drawn.add(new StandPresence.Drawn(s.puppet,p,delta));
            s.body=new StandPresence.Body(at,yaw,look.scale);s.bodyFrame=frames;
            // the rush: the afterimages of its flying arms, pink, each a body of its own
            if(rush!=null){
                for(int i=0;i<DiamondRush.PHANTOMS.length;i++){
                    var arm=arm(s,rush,i,delta);if(arm==null)continue;var b=arm.getPos();
                    // added light, lit by themselves (CrazyDiamondRenderer): its armour is dark steel, and see-through in the
                    // world's light they read as dark smoke (the first test shots)
                    dispatcher.render(arm,b.x-cam.x,b.y-cam.y,b.z-cam.z,arm.getYaw(),delta,c.matrixStack(),c.consumers(),net.minecraft.client.render.LightmapTextureManager.MAX_LIGHT_COORDINATE);
                }
            }
            // (2.176.0) its beatdown's rush: the afterimages of its flying arms, pink, as its rush's (2.179.0: drawn in close by its shoulders, DiamondBeatdown.phantomBody)
            else if(s.beat!=null){
                for(int i=0;i<DiamondRush.PHANTOMS.length;i++){
                    if(s.arms[i]==null)s.arms[i]=new DiamondPuppet(mc.world);
                    var arm=s.arms[i];
                    float a=DiamondBeatdown.phantom(s.beat,i,delta,arm.look)*look.alpha;if(a<.02f)continue;
                    arm.look.armsOnly=true;arm.look.alpha=a;arm.look.out=1;arm.look.scale=look.scale;arm.look.shadow=0;arm.look.glow=0;arm.look.lean=look.lean;arm.look.roll=0;
                    arm.look.red=DiamondRush.RED;arm.look.green=DiamondRush.GREEN;arm.look.blue=DiamondRush.BLUE;
                    arm.look.trailF=arm.look.trailS=arm.look.lagF=arm.look.lagS=arm.look.swingF=arm.look.swingS=arm.look.lead=0;
                    arm.age=s.puppet.age;arm.skin=s.puppet.skin;
                    var b=DiamondBeatdown.phantomBody(s.body,i);arm.place(b.at(),b.yaw());
                    dispatcher.render(arm,b.at().x-cam.x,b.at().y-cam.y,b.at().z-cam.z,b.yaw(),delta,c.matrixStack(),c.consumers(),net.minecraft.client.render.LightmapTextureManager.MAX_LIGHT_COORDINATE);
                }
            }
            // (2.184.0) its basic attack's strikes: faint pink afterimages of the whole stand a moment behind it, each a body of
            // its own (GoldPresence's), lit by themselves as its rush's arms are
            float strike=s.combo?DiamondCombo.ghost(s.owner,delta)*look.alpha:0;
            if(strike>.02f)for(int i=0;i<s.ghosts.length;i++){
                if(s.ghosts[i]==null)s.ghosts[i]=new DiamondPuppet(mc.world);
                var ghostPuppet=s.ghosts[i];var gl=ghostPuppet.look;
                s.look(ticks-1d+delta,gl);gl.armL=gl.armR=1;gl.showL=gl.showR=1;gl.armsOnly=false;gl.solid=false;gl.forearms=false;
                s.ghostShape.clear();
                if(!DiamondCombo.pose(s.owner,delta,DiamondCombo.GHOST_BACK[i],gl,s.ghostShape,s.scratch))continue;
                gl.alpha=strike*DiamondCombo.GHOST_ALPHA[i];gl.out=look.out;gl.scale=look.scale;gl.shadow=0;gl.glow=0;gl.lean=look.lean;gl.roll=look.roll;
                // (2.223.0) leaving no depth on the screen, so no hole in the aura of its user or the stand behind it (StandAfterimage)
                gl.afterimage=true;
                gl.red=DiamondRush.RED;gl.green=DiamondRush.GREEN;gl.blue=DiamondRush.BLUE;
                gl.trailF=gl.trailS=gl.lagF=gl.lagS=gl.swingF=gl.swingS=gl.lead=0;
                ghostPuppet.age=s.puppet.age;ghostPuppet.skin=s.puppet.skin;
                var b=s.where(p,delta,gl,s.ghostShape);ghostPuppet.place(b.at(),b.yaw());
                dispatcher.render(ghostPuppet,b.at().x-cam.x,b.at().y-cam.y,b.at().z-cam.z,b.yaw(),delta,c.matrixStack(),c.consumers(),net.minecraft.client.render.LightmapTextureManager.MAX_LIGHT_COORDINATE);
            }
            // coming out or going back: faint pink afterimages where it was a moment ago (the same pose: GeckoLib poses a
            // body once a frame)
            float main=look.out;ghost.set(look);
            for(int i=1;i<=3;i++){
                s.look(ticks-1-i*.7+delta,trail);
                float a=ghost.alpha*Math.min(1,Math.abs(main-trail.out)*6)*(.42f-.11f*i);
                if(a<.02f)continue;
                // (2.172.0) yellow in its restoration mode
                float y=DiamondMode.amount(p,delta);
                look.set(ghost);look.out=trail.out;look.alpha=a;look.red=GHOST_RED;look.green=GHOST_GREEN+(YELLOW_GREEN-GHOST_GREEN)*y;look.blue=GHOST_BLUE+(YELLOW_BLUE-GHOST_BLUE)*y;look.shadow=0;look.glow=0;
                // (2.223.0) leaving no depth on the screen, so no hole in the aura of its user behind it (StandAfterimage)
                look.afterimage=true;
                s.put(p,delta,look,s.front?s.shape:null);
                var g=s.puppet.getPos();
                dispatcher.render(s.puppet,g.x-cam.x,g.y-cam.y,g.z-cam.z,yaw,delta,c.matrixStack(),c.consumers(),dispatcher.getLight(s.puppet,delta));
            }
            look.set(ghost);s.put(p,delta,look,s.front?s.shape:null);
        }
    }
    /**
     * (2.181.0) Its beatdown's rush from its own eyes on this client's cutscene camera (DiamondFlurry): each fist its
     * forearm alone, smaller than its own, solid, lit full and khaki in the clip's light (its own shading in the clip's
     * khaki), turned onto its flight; a warm yellow afterimage or two behind it as it flies (added light).
     */
    private static void flurry(MinecraftClient mc,WorldRenderContext c,Presence s,float delta){
        var b=s.beat;float t=b.age(delta);var cam=c.camera();Vec3d eye=cam.getPos();
        var f=cam.getHorizontalPlane();Vec3d look=eye.add(f.x(),f.y(),f.z());
        var window=mc.getWindow();double aspect=window.getFramebufferWidth()/(double)Math.max(1,window.getFramebufferHeight());
        double lens=DiamondBeatdown.lens(b,delta),tan=Math.tan(Math.toRadians(lens)/2);Vec3d z=new Vec3d(f.x(),f.y(),f.z());
        var fists=DiamondFlurry.fists(b,t,DiamondBeatdown.victim(b,t,false),eye,look,lens,aspect);
        var dispatcher=mc.getEntityRenderDispatcher();int i=0;
        for(var fist:fists){
            int stance=fist.side()>0?CrazyDiamondStance.RUSH_R:CrazyDiamondStance.RUSH_L,arm=fist.side()>0?1:0;
            float[] fr=s.puppet.skin.fists()[stance][arm],sr=s.puppet.skin.shoulders()[stance][arm];
            // its arm at rest (its frame facing south): from its shoulder to its fist, turned onto the fist's flight
            var fistRest=new Vector3f(-fr[1],fr[2],fr[0]);var along=new Vector3f(fistRest).sub(-sr[1],sr[2],sr[0]);
            if(along.lengthSquared()<1e-8f)continue;along.normalize();
            Vec3d line=fist.to().subtract(fist.from());double len=line.length();if(len<1e-4)continue;
            var to=new Vector3f((float)(line.x/len),(float)(line.y/len),(float)(line.z/len));
            var turn=new Quaternionf().rotationTo(along,to);
            for(int g=0;g<=FLURRY_GHOSTS;g++){
                // the fist itself, then its afterimages behind it as it flies
                float in=fist.in()-g*FLURRY_GAP;
                if(g>0&&(fist.in()>=1||in<=.08f))continue;
                // no bigger than its share of the frame where it is (close to the lens, not a slab across it)
                Vec3d p=fist.at(in);
                var frame=new Matrix3f().set(turn).scale(DiamondFlurry.capped(fist,p.subtract(eye).dotProduct(z),tan));
                if(i>=s.flurry.length)return;
                if(s.flurry[i]==null)s.flurry[i]=new DiamondPuppet(mc.world);
                var puppet=s.flurry[i++];var l=puppet.look;
                l.only(stance);l.armL=l.armR=1;l.showL=arm==0?1:0;l.showR=arm==1?1:0;
                l.armsOnly=true;l.forearms=true;l.solid=g==0;l.frame=frame;l.scale=1;l.out=1;l.shadow=0;l.glow=0;l.lean=l.roll=0;
                l.alpha=g==0?fist.alpha():fist.alpha()*(g==1?FLURRY_GHOST:FLURRY_GHOST*.45f);
                // (2.181.0) in the clip's light: khaki (its own texture's shading in the clip's khaki), its afterimages warm yellow
                l.khaki=true;
                if(g==0){l.red=FLURRY_RED;l.green=FLURRY_GREEN;l.blue=FLURRY_BLUE;}else{l.red=1;l.green=.9f;l.blue=.5f;}
                l.trailF=l.trailS=l.lagF=l.lagS=l.swingF=l.swingS=l.lead=0;
                puppet.age=s.puppet.age;puppet.skin=s.puppet.skin;
                var off=frame.transform(new Vector3f(fistRest));
                Vec3d at=p.subtract(off.x,off.y,off.z);
                puppet.place(at,0);
                dispatcher.render(puppet,at.x-eye.x,at.y-eye.y,at.z-eye.z,0,delta,c.matrixStack(),c.consumers(),net.minecraft.client.render.LightmapTextureManager.MAX_LIGHT_COORDINATE);
            }
        }
    }
    /** How many afterimages follow each flying fist, how far behind each the next is (of its flight), how strongly the first shows. */
    static final int FLURRY_GHOSTS=2;static final float FLURRY_GAP=.16f,FLURRY_GHOST=.3f;
    /** (2.181.0) Its flying arms' tint over their khaki (CrazyDiamondModel.khaki): a little warmer in the clip's yellow light. */
    static final float FLURRY_RED=1f,FLURRY_GREEN=.98f,FLURRY_BLUE=.9f;
    /** One of its rush's flying arms as it is this frame, put where it is by the body {@code s} has (null: that one does not show). */
    private static DiamondPuppet arm(Presence s,StandRush.Rush rush,int i,float delta){
        if(s.arms[i]==null)s.arms[i]=new DiamondPuppet(MinecraftClient.getInstance().world);
        var arm=s.arms[i];var look=s.puppet.look;
        float a=DiamondRush.phantom(rush,i,delta,arm.look)*look.alpha;if(a<.02f)return null;
        arm.look.armsOnly=true;arm.look.alpha=a;arm.look.out=1;arm.look.scale=look.scale;arm.look.shadow=0;arm.look.glow=0;arm.look.lean=arm.look.roll=0;
        // (2.172.0) yellow for a rush that heals
        boolean heals=rush.heals();
        arm.look.red=DiamondRush.RED;arm.look.green=heals?YELLOW_GREEN:DiamondRush.GREEN;arm.look.blue=heals?YELLOW_BLUE:DiamondRush.BLUE;
        arm.look.trailF=arm.look.trailS=arm.look.lagF=arm.look.lagS=arm.look.swingF=arm.look.swingS=arm.look.lead=0;
        arm.age=s.puppet.age;arm.skin=s.puppet.skin;
        var b=DiamondRush.phantomBody(s.body,i);arm.place(b.at(),b.yaw());
        return arm;
    }
    /** (2.239.0) A stand of this kind beside a body of its own that is not in the world, there from the start and drawn by whoever has it (StandDouble). */
    static StandDouble doubled(PlayerEntity p){
        var s=new Presence(p,MinecraftClient.getInstance());s.since=Long.MIN_VALUE/4;
        return new StandDouble(){
            @Override public void follow(PlayerEntity p){s.follow(p);s.puppet.age++;}
            @Override public void place(PlayerEntity p,float delta,java.util.function.Consumer<net.minecraft.entity.Entity> bodies){
                var look=s.puppet.look;var rush=s.place(p,delta,look);if(look.alpha<.003f)return;
                bodies.accept(s.puppet);if(rush==null)return;
                s.body=new StandPresence.Body(s.puppet.getPos(),s.puppet.getYaw(),look.scale);
                for(int i=0;i<DiamondRush.PHANTOMS.length;i++){var arm=arm(s,rush,i,delta);if(arm!=null)bodies.accept(arm);}
            }
        };
    }
    /**
     * The pink aura's bearers this frame: each stand that shows and its user, as strong as its glow (none round one
     * stopped in a time stop: its flames would stir).
     */
    static void bearers(MinecraftClient mc,WorldRenderContext c,List<StandAuraLayer.Bearer> into){
        for(var s:ALL.values()){
            if(!(mc.world.getEntityById(s.entity) instanceof PlayerEntity p)||p.isInvisible()||StandTimeStop.stopped(p))continue;
            var look=s.puppet.look;float k=MathHelper.clamp(look.glow,0,1);
            if(k<.01f)continue;
            // (2.172.0) yellow as far as its restoration mode has turned it
            float yellow=DiamondMode.amount(p,c.tickDelta());
            // (2.181.0) none round its arms seen from its own eyes (round the lens it would wash the frame)
            if(s.drawn&&!(s.beat!=null&&DiamondBeatdown.povOnCamera(s.beat,c.tickDelta())))into.add(StandAuraLayer.Bearer.stand(s.puppet,p,k,StandAuraLayer.Look.GEM,yellow,look.glow-1));
            if(StandPresence.shows(c,p))into.add(StandAuraLayer.Bearer.user(p,k,StandAuraLayer.Look.GEM,yellow,look.glow-1));
        }
    }

    private static final class Presence {
        final int entity;final UUID owner;final DiamondPuppet puppet;
        boolean out=true,hasFrom,drawn;long since;
        /** The look when the last change came, which the next one starts from. */
        final CrazyDiamondLook from=new CrazyDiamondLook();
        /** Where it floats and faces and how fast it goes, followed once a tick and drawn between ticks on the cubic through them (GoldFollow). */
        final GoldFollow follow=new GoldFollow();
        /** Where it was last drawn and the frame it was drawn in; the bodies of its rush's flying arms; the rush's place for it this frame. */
        StandPresence.Body body;long bodyFrame=-1;final DiamondPuppet[] arms=new DiamondPuppet[DiamondRush.PHANTOMS.length];
        /** (2.181.0) The fists of its beatdown's rush from its own eyes and their afterimages (DiamondFlurry). */
        final DiamondPuppet[] flurry=new DiamondPuppet[72];
        final GoldRush.Shape shape=new GoldRush.Shape(),shape2=new GoldRush.Shape();
        /** Whether it stands in front of its user this frame (its rush's place: {@code shape}). */
        boolean front;
        /** (2.184.0) Whether its user's basic attack shows this frame, and the bodies of a strike's afterimages. */
        boolean combo;final DiamondPuppet[] ghosts=new DiamondPuppet[DiamondCombo.GHOST_BACK.length];
        final GoldRush.Shape ghostShape=new GoldRush.Shape();
        /** (2.176.0) Its beatdown this frame, if its stances are on it (its rush's flying arms through it). */
        DiamondBeatdown.Beat beat;
        final float[] scratch=new float[CrazyDiamondStance.NAMES.size()];
        /** Its look, place and facing on the last frame drawn and that frame's moment: how it stands while its user is stopped in a time stop. */
        final CrazyDiamondLook held=new CrazyDiamondLook();Vec3d heldAt;float heldYaw,heldDelta=1;
        Presence(PlayerEntity p,MinecraftClient mc){entity=p.getId();owner=p.getUuid();puppet=new DiamondPuppet(mc.world);}

        /** Its look at the client clock {@code clock} (ticks): coming out, at rest, or going back. */
        CrazyDiamondLook look(double clock,CrazyDiamondLook into){return DiamondTimeline.at(out,(float)((clock-since)/20),hasFrom?from:null,into);}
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
        /**
         * This frame: the look for the frame's moment with its rush, how it leans as it follows, and the body put where it
         * floats. Returns its user's rush if it shows (null if none does).
         */
        StandRush.Rush place(PlayerEntity p,float delta,CrazyDiamondLook look){
            if(!follow.started)follow(p);
            // (2.229.0) in its user's skin; one going back as its user's stand changed keeps the one it was in
            if(DiamondSkin.theirs(p))puppet.skin=DiamondSkin.of(p);
            look(ticks-1d+delta,look);
            look.armL=look.armR=1;look.showL=look.showR=1;look.armsOnly=false;look.solid=false;look.forearms=false;
            shape.clear();shape.lean=0;shape2.clear();front=false;
            // (2.171.0) its R and its rush, laid in the order they began, the newer taking over from the older (its rush can
            // begin once its punch is over while the stand still holds whom it struck or goes back); (2.172.0) and its call
            var rush=out?StandRush.of(owner):null;if(rush!=null&&!rush.diamond())rush=null;
            var punch=out?DiamondPunch.of(owner):null;
            var call=out?DiamondPunch.callOf(owner):null;
            // (2.173.0) and its T's act (the bottle smashed: DiamondBlood; 2.174.0: the throws are its user's own); (2.176.0)
            // and its G, the beatdown (DiamondBeatdown)
            var beat=out?DiamondBeatdown.of(owner):null;
            // (2.182.0) and its H, break and restore (DiamondBreak)
            var smash=out?DiamondBreak.of(owner):null;
            float[] ages={punch==null?Float.NaN:punch.age(delta),rush==null?Float.NaN:rush.age(delta),call==null?Float.NaN:call.age(delta)+DiamondPunch.REACH,
                out?DiamondBlood.actAge(owner,delta):Float.NaN,beat==null?Float.NaN:beat.age(delta),smash==null?Float.NaN:smash.age(delta),
                // (2.184.0) and its basic attack's punches (DiamondCombo)
                out?DiamondCombo.newest(owner,delta):Float.NaN};
            // (2.229.0) its fists where its skin has them
            var skin=puppet.skin;
            if(rush!=null)rush.diamondSkin=skin;if(punch!=null)punch.skin=skin;if(call!=null)call.skin=skin;if(beat!=null)beat.skin=skin;if(smash!=null)smash.skin=skin;
            DiamondBlood.skin(owner,skin);DiamondCombo.skin(owner,skin);
            boolean punching=false,rushing=false,calling=false,blooding=false,beating=false,smashing=false;combo=false;
            boolean[] done=new boolean[ages.length];
            for(int n=0;n<ages.length;n++){
                // the oldest left first (the one begun longest ago: its age the greatest)
                int k=-1;for(int i=0;i<ages.length;i++)if(!done[i]&&!Float.isNaN(ages[i])&&(k<0||ages[i]>ages[k]))k=i;
                if(k<0)break;done[k]=true;
                var into=front?shape2:shape;if(front)shape2.clear();
                boolean shown=k==0?DiamondPunch.pose(punch,delta,look,into,scratch):k==1?DiamondRush.pose(rush,delta,look,into,scratch)
                    :k==2?DiamondPunch.pose(call,delta,look,into,scratch):k==3?DiamondBlood.pose(owner,delta,look,into,scratch)
                    :k==4?DiamondBeatdown.pose(beat,delta,look,into,scratch):k==5?DiamondBreak.pose(smash,delta,look,into,scratch)
                    :DiamondCombo.pose(owner,delta,0,look,into,scratch);
                if(!shown)continue;
                if(front)shape.over(shape2);
                front=true;
                if(k==0)punching=true;else if(k==1)rushing=true;else if(k==2)calling=true;else if(k==3)blooding=true;else if(k==4)beating=true;else if(k==5)smashing=true;else combo=true;
            }
            if(!rushing)rush=null;
            float calm=front?1-shape.engage:1;
            float yawNow=(float)follow.yaw(delta);
            double vx=follow.vx(delta),vz=follow.vz(delta);
            double r=Math.toRadians(yawNow),fx=-Math.sin(r),fz=Math.cos(r);
            double forward=vx*fx+vz*fz,side=-vx*fz+vz*fx;
            look.lean=MathHelper.clamp((float)forward*2.4f,-8,16)*look.out*calm;
            look.roll=MathHelper.clamp((float)side*-2f,-10,10)*look.out*calm;
            // what trails and swings on it as it goes, and its head looking round ahead of it
            follow.trail(delta,look.out*calm,look);
            // its aura burns a little brighter through the barrage
            if(rush!=null)look.glow=Math.max(look.glow,look.out*(1+.45f*DiamondRush.on(rush,rush.age(delta))));
            // (2.171.0) and brighter still as the light gathers in its fist for its R
            if(punching)look.glow=Math.max(look.glow,look.out*(1+.7f*DiamondPunch.charge(punch,punch.age(delta))));
            // (2.172.0) and as it calls a piece of the floor back, and as its mode turns
            if(calling)look.glow=Math.max(look.glow,look.out*(1+.6f*DiamondPunch.callLight(call,call.age(delta))));
            look.glow=Math.max(look.glow,look.out*(1+.8f*DiamondMode.flare(p,delta)));
            // (2.176.0) its beatdown: leaning into its last blow over them, burning brighter through it
            this.beat=beating?beat:null;
            if(beating){float bt=beat.age(delta);look.lean+=DiamondBeatdown.lean(beat,bt)*look.out;look.glow=Math.max(look.glow,look.out*(1+DiamondBeatdown.glow(beat,bt)));}
            // (2.182.0) its H: brighter as the light gathers in its fists and as it mends the ground
            if(smashing)look.glow=Math.max(look.glow,look.out*(1+DiamondBreak.glow(smash,smash.age(delta))));
            // (2.184.0) its basic attack: leaning into its blows, a little brighter as the light gathers in its fist for the fourth
            if(combo){look.lean+=shape.lean*shape.engage;look.glow=Math.max(look.glow,look.out*(1+.5f*DiamondCombo.charge(owner,delta)));}
            put(p,delta,look,front?shape:null);
            return rush;
        }
        /**
         * The body where the look puts it: {@code out} of the way from its user's feet to its place, facing as it
         * follows; through its rush ({@code shape}), round to the front of its user on an arc past their shoulder (never
         * through them), to stand right in front of them facing where they face.
         */
        void put(PlayerEntity p,float delta,CrazyDiamondLook look,GoldRush.Shape shape){
            var b=where(p,delta,look,shape);puppet.place(b.at(),b.yaw());
        }
        StandPresence.Body where(PlayerEntity p,float delta,CrazyDiamondLook look,GoldRush.Shape shape){
            var home=p.getLerpedPos(delta);var at=new Vec3d(follow.x(delta),follow.y(delta),follow.z(delta));float y=(float)follow.yaw(delta);
            if(shape!=null&&shape.engage>0){
                float e=shape.engage;
                double r=Math.toRadians(shape.yaw),fx=-Math.sin(r),fz=Math.cos(r);
                // where it is now and where it strikes from, as a turn round its user and a distance from them
                double ax=at.x-home.x,az=at.z-home.z;
                double fromAngle=Math.atan2(ax*-fz+az*fx,ax*fx+az*fz),fromDist=Math.hypot(ax,az);
                double ang=fromAngle+wrapRad(Math.toRadians(shape.side)-fromAngle)*e,dist=fromDist+(shape.ahead-fromDist)*e;
                double ux=Math.cos(ang),us=Math.sin(ang);
                at=new Vec3d(home.x+fx*ux*dist-fz*us*dist,at.y+(home.y+StandPresence.UP+shape.raise-at.y)*e,home.z+fz*ux*dist+fx*us*dist);
                y=y+MathHelper.wrapDegrees(shape.yaw-y)*e;
            }
            return new StandPresence.Body(home.lerp(at,look.out),y,look.scale);
        }
        static double wrapRad(double a){a%=Math.PI*2;if(a>Math.PI)a-=Math.PI*2;if(a<-Math.PI)a+=Math.PI*2;return a;}
    }
}
