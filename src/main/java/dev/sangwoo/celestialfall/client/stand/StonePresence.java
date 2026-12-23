package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.stand.StandHolder;
import dev.sangwoo.celestialfall.stand.StandManager;
import dev.sangwoo.celestialfall.stand.StoneFreeLook;
import dev.sangwoo.celestialfall.stand.StoneFreeStance;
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
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Every Stone Free that is out, as this client sees it (2.190.0, user request: "이제 스탠드로 이식하자 화살로 나오게 하고
 * q로 소환되게"). It is a stand as Star Platinum, Gold Experience and Crazy Diamond are ({@link StandPresence},
 * {@link GoldPresence}, {@link DiamondPresence}, whose place beside its user and whose way of following them this keeps):
 * the server says whose is out (StandSummon, tracked on the player: the same Q and the same word); here each one comes out
 * of its user, floats at their right shoulder a little behind them and goes back ({@link StoneTimeline}). One already out
 * when its user comes into sight is simply there. It follows its user once a tick by a critically damped spring and is
 * drawn between ticks (GoldFollow), its look worked out for the frame's own moment, its whole body leaning as it goes.
 * Coming out and going back, faint blue afterimages trail it. While it is out it and its user are wrapped in its blue aura
 * (StandAuraLayer.Look.THREAD: threads winding round them), which comes and goes with its glow.
 * <p>
 * (2.197.0, user request: "스톤프리도 다른 스탠드들 처럼 생기를 넣어주자") It is alive as the others are: it comes out curled
 * up, opens into a pose and settles into floating at rest, where it breathes, sways and ripples its fingers (StoneTimeline,
 * StoneFreeMotion); following its user its head looks round first, its legs trail and its arms drift back (GoldFollow).
 * All of it is the model's own bones turned; its body is drawn in its user's skin (2.230.0, {@link StoneSkin}: sculpted
 * out of blocks, or the model the user made as it is) by StoneFreeRenderer.
 * <p>
 * (2.199.0, user request: "러쉬부터 만들자") Its rush (E; the rush is heard by StandRush, what it does through it is
 * StoneRush): it goes round to the front of its user on an arc past their shoulder (never through them), facing where
 * they face, throws its fists, afterimages of its arms flying with it (each a body of its own: GeckoLib poses a body once
 * a frame), and goes back, as Crazy Diamond does through its own (DiamondPresence).
 * <p>
 * (2.222.0, user request: "평타 만들자 이제", asked and answered: "실 없이 주먹만") Its basic attack's four punches
 * ({@link StoneCombo}): it comes round to the front of its user as through its rush and throws each fist, faint blue
 * afterimages of its whole body a moment behind each strike (each a body of its own), as Crazy Diamond does through its
 * own. Its rush, its strong punch, its T, the lasso, its G and its punches are laid over the pose it has in the order
 * they began, the newer taking over from the older.
 * <p>
 * (2.224.0, user request: "q활성화는 스톤프리라고 작게 말하는거 저 소리 쓰면 되고 q비활성화는 다른 스탠드들 비활성화 소리랑
 * 똑같이") Called out (Q), its own call is heard as it starts to come out, "Stone Free" said softly (the user's
 * recording); called back, the sound the other stands go with, as it starts to go (StandCall, as the other stands').
 * Until then it was silent coming and going, no recording having been sent for it.
 */
public final class StonePresence {
    private static final Map<UUID,Presence> ALL=new HashMap<>();
    private static Set<Integer> seen=new HashSet<>(),seenNow=new HashSet<>();
    private static long ticks;private static Object world;
    private static final StoneFreeLook ghost=new StoneFreeLook(),trail=new StoneFreeLook();
    /** Frames drawn (a body's place is this frame's only: {@link #body}). */
    private static long frames;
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
    /** (2.199.0) Where this player's stand was drawn this frame (null if it was not): for its rush's light (StoneRushFx). */
    static StandPresence.Body body(UUID owner){var s=ALL.get(owner);return s==null||s.bodyFrame!=frames?null:s.body;}
    /** For the capture tools: where this player's stand was last drawn (null if it was not), whatever the frame. */
    public static StandPresence.Body lastDrawn(UUID owner){var s=ALL.get(owner);return s==null?null:s.body;}
    /** For the capture tools: where this player's stand was last drawn from them (blocks ahead of them and to their right, the way they face) and how many of its rush's arms' bodies it has. */
    public static String describe(PlayerEntity p,float delta){
        var s=ALL.get(p.getUuid());if(s==null||s.body==null)return "no stand drawn";
        var d=s.body.at().subtract(p.getLerpedPos(delta));double r=Math.toRadians(p.getHeadYaw()),fx=-Math.sin(r),fz=Math.cos(r);int arms=0;for(var a:s.arms)if(a!=null)arms++;
        return String.format(java.util.Locale.ROOT,"stand drawn %.2f ahead, %.2f to the right, %.2f up, %d arms' bodies",d.x*fx+d.z*fz,-d.x*fz+d.z*fx,d.y,arms);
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
                // (2.224.0) coming out in sight: its call heard as it starts (if its user called it), as the other stands'
                if(seen.contains(p.getId()))StandCall.changed(mc,p,true,StandCall.STONE_SUMMON);
            }else if(out!=s.out){
                // the frames to come show the tick before this one to this one: the change starts where they start,
                // from the look the last one had got to there, so nothing jumps
                s.look(ticks-1,trail);s.from.set(trail);s.hasFrom=true;s.out=out;s.since=ticks-1;
                // (2.224.0) and so does its sound: its call, or the sound the other stands go with, if its user called it so
                StandCall.changed(mc,p,out,StandCall.STONE_SUMMON);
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
        frames++;StonePunch.frame();StoneSever.frame();StoneLasso.frame();StoneBeatdown.frame();
        for(var s:ALL.values())s.drawn=false;
        if(hidden||ALL.isEmpty())return;
        float delta=c.tickDelta();var cam=c.camera().getPos();var dispatcher=mc.getEntityRenderDispatcher();
        // (2.212.0) its beatdown's painted shots: only its own stand is in them
        var painted=StoneStage.standsOut()?StoneBeatdown.onCamera():null;
        for(var s:ALL.values()){
            if(!(mc.world.getEntityById(s.entity) instanceof PlayerEntity p)||p.isInvisible())continue;
            if(painted!=null&&!painted.user.equals(s.owner))continue;
            var look=s.puppet.look;
            // its user stopped in a time stop: as it stood on the last frame drawn before, nothing of it stirring
            if(StandTimeStop.stopped(p)&&s.heldAt!=null){
                look.set(s.held);s.puppet.place(s.heldAt,s.heldYaw);
                if(look.alpha<.003f||c.frustum()!=null&&!c.frustum().isVisible(bounds(s.puppet,look)))continue;
                s.drawn=true;
                dispatcher.render(s.puppet,s.heldAt.x-cam.x,s.heldAt.y-cam.y,s.heldAt.z-cam.z,s.heldYaw,s.heldDelta,c.matrixStack(),c.consumers(),dispatcher.getLight(s.puppet,s.heldDelta));
                drawn.add(new StandPresence.Drawn(s.puppet,p,s.heldDelta));
                continue;
            }
            var rush=s.place(p,delta,look);
            s.held.set(look);s.heldAt=s.puppet.getPos();s.heldYaw=s.puppet.getYaw();s.heldDelta=delta;
            if(look.alpha<.003f)continue;
            // (2.213.0) its beatdown's rush from right in front of their face on this client's cutscene camera: not it
            // (behind the lens) but the flurry of its fists shot into their face out of the frame's edges (StoneFlurry)
            if(s.beat!=null&&StoneBeatdown.povOnCamera(s.beat,delta)){
                s.body=new StandPresence.Body(s.puppet.getPos(),s.puppet.getYaw(),look.scale);s.bodyFrame=frames;
                flurry(mc,c,s,delta);
                continue;
            }
            // (2.214.0) nor from in front of the one struck thrown up and wound round (⑦ ⑧: it is behind the lens)
            if(s.beat!=null&&StoneBeatdown.outOfFrame(s.beat,delta)){
                s.body=new StandPresence.Body(s.puppet.getPos(),s.puppet.getYaw(),look.scale);s.bodyFrame=frames;
                continue;
            }
            if(c.frustum()!=null&&!c.frustum().isVisible(bounds(s.puppet,look)))continue;
            s.drawn=true;
            var at=s.puppet.getPos();float yaw=s.puppet.getYaw();
            // (2.218.0, the clip's A and C; the user: "더 격하게 때려") its beatdown's rush through the fence (⑤) and beside its
            // user (⑥) on this client's cutscene camera: its own arms a blur, seen through (its body drawn without them,
            // then they alone, see-through): solid, so near the lens they were great blocks hiding the one it pounds
            boolean blur=s.beat!=null&&StoneBeatdown.blurred(s.beat,delta);
            look.armless=blur;
            dispatcher.render(s.puppet,at.x-cam.x,at.y-cam.y,at.z-cam.z,yaw,delta,c.matrixStack(),c.consumers(),dispatcher.getLight(s.puppet,delta));
            look.armless=false;
            if(blur){
                float alpha=look.alpha,shadow=look.shadow,showL=look.showL,showR=look.showR;boolean solid=look.solid,forearms=look.forearms;
                look.armsOnly=true;look.solid=true;look.forearms=false;look.showL=look.showR=1;look.alpha=alpha*StoneBeatdown.BLUR_ARMS;look.shadow=0;
                dispatcher.render(s.puppet,at.x-cam.x,at.y-cam.y,at.z-cam.z,yaw,delta,c.matrixStack(),c.consumers(),dispatcher.getLight(s.puppet,delta));
                look.armsOnly=false;look.solid=solid;look.forearms=forearms;look.showL=showL;look.showR=showR;look.alpha=alpha;look.shadow=shadow;
            }
            drawn.add(new StandPresence.Drawn(s.puppet,p,delta));
            s.body=new StandPresence.Body(at,yaw,look.scale);s.bodyFrame=frames;
            // (2.199.0) the rush: the afterimages of its flying arms, pale blue, each a body of its own (2.212.0: and its beatdown's rush's)
            if(rush!=null||s.beat!=null){
                for(int i=0;i<StoneRush.PHANTOMS.length;i++){
                    var arm=arm(s,rush,i,delta);if(arm==null)continue;var b=arm.getPos();
                    // added light, lit by themselves (StoneFreeRenderer), as Crazy Diamond's
                    dispatcher.render(arm,b.x-cam.x,b.y-cam.y,b.z-cam.z,arm.getYaw(),delta,c.matrixStack(),c.consumers(),net.minecraft.client.render.LightmapTextureManager.MAX_LIGHT_COORDINATE);
                }
            }
            // (2.222.0) its basic attack's strikes: faint blue afterimages of the whole stand a moment behind it, each a body
            // of its own, lit by themselves as its rush's arms are (Crazy Diamond's)
            float strike=s.combo?StoneCombo.ghost(s.owner,delta)*look.alpha:0;
            if(strike>.02f)for(int i=0;i<s.ghosts.length;i++){
                if(s.ghosts[i]==null)s.ghosts[i]=new StonePuppet(mc.world);
                var ghostPuppet=s.ghosts[i];var gl=ghostPuppet.look;ghostPuppet.skin=s.puppet.skin;
                s.look(ticks-1d+delta,gl);gl.armL=gl.armR=1;gl.showL=gl.showR=1;gl.armsOnly=false;gl.armless=false;gl.solid=false;gl.forearms=false;gl.frame=null;
                // an afterimage throws no fist on a string and has no acting: its arms as its stances hold them
                gl.aim=0;gl.reach=0;gl.slack=0;gl.spin=0;gl.quiver=0;gl.ripple=0;gl.acted=false;
                s.ghostShape.clear();
                if(!StoneCombo.pose(s.owner,delta,StoneCombo.GHOST_BACK[i],gl,s.ghostShape,s.scratch))continue;
                // none across its user while it still comes round for the first punch (StoneCombo.settled)
                gl.alpha=strike*StoneCombo.GHOST_ALPHA[i]*StoneCombo.settled(s.owner,delta,StoneCombo.GHOST_BACK[i]);
                if(gl.alpha<.004f)continue;
                gl.out=look.out;gl.scale=look.scale;gl.shadow=0;gl.glow=0;gl.lean=look.lean;gl.roll=look.roll;
                // leaving no depth on the screen, so no hole in the aura of its user or the stand behind it (StoneFreeLook.afterimage)
                gl.afterimage=true;
                gl.red=StoneRush.RED;gl.green=StoneRush.GREEN;gl.blue=StoneRush.BLUE;
                gl.trailF=gl.trailS=gl.lagF=gl.lagS=gl.swingF=gl.swingS=gl.lead=0;
                ghostPuppet.age=s.puppet.age;
                var b=s.where(p,delta,gl,s.ghostShape);ghostPuppet.place(b.at(),b.yaw());
                dispatcher.render(ghostPuppet,b.at().x-cam.x,b.at().y-cam.y,b.at().z-cam.z,b.yaw(),delta,c.matrixStack(),c.consumers(),net.minecraft.client.render.LightmapTextureManager.MAX_LIGHT_COORDINATE);
            }
            // coming out or going back: faint blue afterimages where it was a moment ago (the same pose: GeckoLib poses a
            // body once a frame)
            float main=look.out;ghost.set(look);
            for(int i=1;i<=3;i++){
                s.look(ticks-1-i*.7+delta,trail);
                float a=ghost.alpha*Math.min(1,Math.abs(main-trail.out)*6)*(.42f-.11f*i);
                if(a<.02f)continue;
                look.set(ghost);look.out=trail.out;look.alpha=a;look.red=GHOST_RED;look.green=GHOST_GREEN;look.blue=GHOST_BLUE;look.shadow=0;look.glow=0;
                // (2.223.0) leaving no depth on the screen, so no hole in the aura of its user behind it (StandAfterimage)
                look.afterimage=true;
                // (2.200.0) an afterimage throws no fist: its arm as its stance holds it
                look.aim=0;look.reach=0;
                s.put(p,delta,look,s.front?s.shape:null);
                var g=s.puppet.getPos();
                dispatcher.render(s.puppet,g.x-cam.x,g.y-cam.y,g.z-cam.z,yaw,delta,c.matrixStack(),c.consumers(),dispatcher.getLight(s.puppet,delta));
            }
            look.set(ghost);s.put(p,delta,look,s.front?s.shape:null);
        }
    }
    /**
     * (2.213.0) Its beatdown's rush from right in front of their face on this client's cutscene camera (StoneFlurry): each
     * fist its forearm alone, smaller than its own, solid and lit full (its own texture), turned onto its flight; a pale
     * blue afterimage or two behind it as it flies (added light, as its rush's flying arms).
     */
    private static void flurry(MinecraftClient mc,WorldRenderContext c,Presence s,float delta){
        var b=s.beat;float t=b.age(delta);var cam=c.camera();Vec3d eye=cam.getPos();
        var f=cam.getHorizontalPlane();Vec3d look=eye.add(f.x(),f.y(),f.z());
        var window=mc.getWindow();double aspect=window.getFramebufferWidth()/(double)Math.max(1,window.getFramebufferHeight());
        double lens=StoneBeatdown.lens(b,delta),tan=Math.tan(Math.toRadians(lens)/2);Vec3d z=new Vec3d(f.x(),f.y(),f.z());
        // (2.217.0) onto them as they are drawn, snapped by the fists (StoneFlurry.seen)
        var fists=StoneFlurry.fists(b,t,StoneBeatdown.victim(b,t,true),StoneBeatdown.facing(b,t),eye,look,lens,aspect,Math.toRadians(StoneBeatdown.tilt(b,t)));
        var dispatcher=mc.getEntityRenderDispatcher();int i=0;
        for(var fist:fists){
            int stance=fist.side()>0?StoneFreeStance.RUSH_R:StoneFreeStance.RUSH_L,arm=fist.side()>0?1:0;
            float[] fr=StoneRush.fists()[stance][arm],sr=StoneRush.shoulders()[stance][arm];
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
                Vec3d at=fist.at(in);
                var frame=new Matrix3f().set(turn).scale(StoneFlurry.capped(fist,at.subtract(eye).dotProduct(z),tan));
                if(i>=s.flurry.length)return;
                if(s.flurry[i]==null)s.flurry[i]=new StonePuppet(mc.world);
                var puppet=s.flurry[i++];var l=puppet.look;puppet.skin=s.puppet.skin;
                l.only(stance);l.armL=l.armR=1;l.showL=arm==0?1:0;l.showR=arm==1?1:0;
                l.armsOnly=true;l.forearms=true;l.solid=g==0;l.frame=frame;l.scale=1;l.out=1;l.shadow=0;l.glow=0;l.lean=l.roll=0;
                l.alpha=g==0?fist.alpha():fist.alpha()*(g==1?FLURRY_GHOST:FLURRY_GHOST*.45f);
                if(g==0){l.red=l.green=l.blue=1;}else{l.red=StoneRush.RED;l.green=StoneRush.GREEN;l.blue=StoneRush.BLUE;}
                l.trailF=l.trailS=l.lagF=l.lagS=l.swingF=l.swingS=l.lead=0;
                l.aim=0;l.reach=0;l.slack=0;l.spin=0;l.quiver=0;l.ripple=0;
                puppet.age=s.puppet.age;
                var off=frame.transform(new Vector3f(fistRest));
                Vec3d put=at.subtract(off.x,off.y,off.z);
                puppet.place(put,0);
                dispatcher.render(puppet,put.x-eye.x,put.y-eye.y,put.z-eye.z,0,delta,c.matrixStack(),c.consumers(),net.minecraft.client.render.LightmapTextureManager.MAX_LIGHT_COORDINATE);
            }
        }
    }
    /** How many afterimages follow each flying fist, how far behind each the next is (of its flight), how strongly the first shows. */
    static final int FLURRY_GHOSTS=2;static final float FLURRY_GAP=.16f,FLURRY_GHOST=.32f;
    /**
     * (2.200.0) What of a body has to be in sight for it to be drawn: the body itself, and through its strong punch the
     * whole way to where its fist is thrown (its arm reaches far from its body).
     */
    static net.minecraft.util.math.Box bounds(StonePuppet puppet,StoneFreeLook look){
        var box=puppet.getBoundingBox().expand(1.2);
        if(look.reach<=0)return box;
        var at=puppet.getPos();
        return box.union(new net.minecraft.util.math.Box(at,at.add(look.toX,look.toY,look.toZ)).expand(.6));
    }
    /** One of its rush's flying arms (no rush: its beatdown's, 2.212.0) as it is this frame, put where it is by the body {@code s} has (null: that one does not show). */
    private static StonePuppet arm(Presence s,StandRush.Rush rush,int i,float delta){
        if(s.arms[i]==null)s.arms[i]=new StonePuppet(MinecraftClient.getInstance().world);
        var arm=s.arms[i];arm.skin=s.puppet.skin;var look=s.puppet.look;
        java.util.Arrays.fill(arm.look.weights,0);
        float a=(rush!=null?StoneRush.phantom(rush,i,delta,arm.look):StoneBeatdown.phantom(s.beat,i,delta,arm.look))*look.alpha;if(a<.02f)return null;
        arm.look.armsOnly=true;arm.look.alpha=a;arm.look.out=1;arm.look.scale=look.scale;arm.look.shadow=0;arm.look.glow=0;arm.look.lean=arm.look.roll=0;
        arm.look.red=StoneRush.RED;arm.look.green=StoneRush.GREEN;arm.look.blue=StoneRush.BLUE;arm.look.solid=false;
        // (2.216.0, the clip's: its many arms see-through, pale lavender, fainter, no glow) its beatdown's
        if(rush==null){arm.look.alpha=a*GHOST_SEEN;arm.look.red=GHOST_ARM_RED;arm.look.green=GHOST_ARM_GREEN;arm.look.blue=GHOST_ARM_BLUE;}
        arm.look.trailF=arm.look.trailS=arm.look.lagF=arm.look.lagS=arm.look.swingF=arm.look.swingS=arm.look.lead=0;
        // (2.215.0) its beatdown's: its flying arms from where its acting has its shoulders
        arm.look.acted=look.acted;if(look.acted)System.arraycopy(look.act,0,arm.look.act,0,look.act.length);
        arm.age=s.puppet.age;
        var b=StoneRush.phantomBody(s.body,i);arm.place(b.at(),b.yaw());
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
                for(int i=0;i<StoneRush.PHANTOMS.length;i++){var arm=arm(s,rush,i,delta);if(arm!=null)bodies.accept(arm);}
            }
        };
    }
    /**
     * The blue aura's bearers this frame: each stand that shows and its user, as strong as its glow (none round one
     * stopped in a time stop: its flames would stir).
     */
    static void bearers(MinecraftClient mc,WorldRenderContext c,List<StandAuraLayer.Bearer> into){
        for(var s:ALL.values()){
            if(!(mc.world.getEntityById(s.entity) instanceof PlayerEntity p)||p.isInvisible()||StandTimeStop.stopped(p))continue;
            // (2.216.0) none round it and its user through its beatdown's shots on this client's cutscene camera (the
            // clip's have none: it made blots of light of both)
            if(StoneBeatdown.unlit(s.owner,mc.getTickDelta()))continue;
            var look=s.puppet.look;float k=MathHelper.clamp(look.glow,0,1);
            if(k<.01f)continue;
            if(s.drawn)into.add(StandAuraLayer.Bearer.stand(s.puppet,p,k,StandAuraLayer.Look.THREAD,0,look.glow-1));
            if(StandPresence.shows(c,p))into.add(StandAuraLayer.Bearer.user(p,k,StandAuraLayer.Look.THREAD,0,look.glow-1));
        }
    }

    /** (2.216.0) Its beatdown's rush's many arms: how strongly they show (of the E rush's: added light, as its), and their pale lavender (the clip's). */
    static final float GHOST_SEEN=.48f,GHOST_ARM_RED=.8f,GHOST_ARM_GREEN=.74f,GHOST_ARM_BLUE=1f;

    private static final class Presence {
        final int entity;final UUID owner;final StonePuppet puppet;
        boolean out=true,hasFrom,drawn;long since;
        /** The look when the last change came, which the next one starts from. */
        final StoneFreeLook from=new StoneFreeLook();
        /** Where it floats and faces and how fast it goes, followed once a tick and drawn between ticks on the cubic through them (GoldFollow). */
        final GoldFollow follow=new GoldFollow();
        /** Where it was last drawn and the frame it was drawn in; (2.199.0) the bodies of its rush's flying arms; the rush's place for it this frame. */
        StandPresence.Body body;long bodyFrame=-1;final StonePuppet[] arms=new StonePuppet[StoneRush.PHANTOMS.length];
        final GoldRush.Shape shape=new GoldRush.Shape(),shape2=new GoldRush.Shape();
        /** (2.205.0) How long each of its skills has been going this frame (its rush, its strong punch, its T; 2.208.0, its H; 2.212.0, its G; 2.222.0, its basic attack's newest punch; none: no time at all) and the order they are laid in. */
        private final float[] ages=new float[6];private final int[] order=new int[6];
        /** (2.222.0) Whether its user's basic attack shows this frame, and the bodies of a strike's afterimages and where they stand. */
        boolean combo;final StonePuppet[] ghosts=new StonePuppet[StoneCombo.GHOST_BACK.length];
        final GoldRush.Shape ghostShape=new GoldRush.Shape();
        /** (2.212.0) Its beatdown this frame, if its stances are on it (null: not). */
        StoneBeatdown.Beat beat;
        /** (2.213.0) The fists of its beatdown's rush from right in front of their face and their afterimages (StoneFlurry). */
        final StonePuppet[] flurry=new StonePuppet[72];
        /** Whether it stands in front of its user this frame (its rush's place: {@code shape}). */
        boolean front;
        final float[] scratch=new float[StoneFreeStance.NAMES.size()];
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
        /**
         * This frame: the look for the frame's moment with its rush and (2.200.0) its strong punch, how it leans and what
         * trails on it as it follows, and the body put where it floats. Returns its user's rush if it shows (null if none
         * does).
         */
        StandRush.Rush place(PlayerEntity p,float delta,StoneFreeLook look){
            if(!follow.started)follow(p);
            // (2.230.0) its user's skin as the server says; the one it had if it is going back as they changed stands
            if(StoneSkin.theirs(p))puppet.skin=StoneSkin.of(p);
            look(ticks-1d+delta,look);
            look.armL=look.armR=1;look.showL=look.showR=1;look.armsOnly=false;
            look.aim=0;look.reach=0;look.slack=0;look.spin=0;
            // (2.215.0) its beatdown's acting is its own frame's (StoneBeatdown.pose sets it while it shows)
            look.acted=false;
            shape.clear();shape.lean=0;shape2.clear();front=false;
            // (2.199.0) its rush and (2.200.0) its strong punch: their stances over the pose it had and where it stands
            // through them, laid in the order they began, the newer taking over from the older (as Crazy Diamond's: its
            // rush can begin once its punch is over, while the stand still goes back)
            var rush=out?StandRush.of(owner):null;if(rush!=null&&!rush.stone())rush=null;
            var punch=out?StonePunch.of(owner):null;
            // (2.205.0) and its T, the thread it throws to cut with: the three laid oldest first (begun together: the rush under the punch under the T)
            var sever=out?StoneSever.of(owner):null;
            // (2.209.0) and its H, the lasso (laid with them the same way: begun together, it is the last)
            var lasso=out?StoneLasso.of(owner):null;
            // (2.212.0) and its G, the beatdown (laid with them the same way: begun together, it is the last)
            var beatdown=out?StoneBeatdown.of(owner):null;
            ages[0]=rush==null?Float.NEGATIVE_INFINITY:rush.age(delta);ages[1]=punch==null?Float.NEGATIVE_INFINITY:punch.age(delta);ages[2]=sever==null?Float.NEGATIVE_INFINITY:sever.age(delta);
            ages[3]=lasso==null?Float.NEGATIVE_INFINITY:lasso.age(delta);ages[4]=beatdown==null?Float.NEGATIVE_INFINITY:beatdown.age(delta);
            // (2.222.0) and its basic attack's punches (StoneCombo: its newest punch's age, NaN when none shows)
            float newest=out?StoneCombo.newest(owner,delta):Float.NaN;ages[5]=Float.isNaN(newest)?Float.NEGATIVE_INFINITY:newest;
            order[0]=0;order[1]=1;order[2]=2;order[3]=3;order[4]=4;order[5]=5;
            for(int i=1;i<6;i++)for(int j=i;j>0&&ages[order[j]]>ages[order[j-1]];j--){int o=order[j];order[j]=order[j-1];order[j-1]=o;}
            boolean rushing=false,punching=false,severing=false,lassoing=false,beating=false;combo=false;
            var home=p.getLerpedPos(delta);
            for(int n=0;n<6;n++){
                int of=order[n];
                if(of==0?rush==null:of==1?punch==null:of==2?sever==null:of==3?lasso==null:of==4?beatdown==null:Float.isNaN(newest))continue;
                var into=front?shape2:shape;if(front)shape2.clear();
                if(!(of==0?StoneRush.pose(rush,delta,look,into,scratch):of==1?StonePunch.pose(punch,delta,look,into,scratch):of==2?StoneSever.pose(sever,delta,look,into,scratch)
                    :of==3?StoneLasso.pose(lasso,delta,look,into,scratch):of==4?StoneBeatdown.pose(beatdown,delta,look,into,scratch,home)
                    :StoneCombo.pose(owner,delta,0,look,into,scratch)))continue;
                if(front)shape.over(shape2);
                front=true;
                if(of==0)rushing=true;else if(of==1)punching=true;else if(of==2)severing=true;else if(of==3)lassoing=true;else if(of==4)beating=true;else combo=true;
            }
            if(!rushing)rush=null;
            beat=beating?beatdown:null;
            float calm=front?1-shape.engage:1;
            float yawNow=(float)follow.yaw(delta);
            double vx=follow.vx(delta),vz=follow.vz(delta);
            double r=Math.toRadians(yawNow),fx=-Math.sin(r),fz=Math.cos(r);
            double forward=vx*fx+vz*fz,side=-vx*fz+vz*fx;
            look.lean=lean(forward)*look.out*calm;
            look.roll=roll(side)*look.out*calm;
            // (2.197.0) what trails on it as it goes, and its head looking round ahead of it
            follow.trail(delta,look.out*calm,look);
            // its aura burns a little brighter through the barrage
            if(rush!=null)look.glow=Math.max(look.glow,look.out*(1+.45f*StoneRush.on(rush,rush.age(delta))));
            // (2.200.0) and brighter still as the light gathers in its fist for its strong punch
            if(punching)look.glow=Math.max(look.glow,look.out*(1+.7f*StonePunch.charge(punch,punch.age(delta))));
            // (2.205.0) and as its T's thread is out
            if(severing)look.glow=Math.max(look.glow,look.out*(1+.6f*StoneSever.glow(sever,sever.age(delta))));
            // (2.209.0) and as its H's lasso is thrown, swung and slammed down
            if(lassoing)look.glow=Math.max(look.glow,look.out*(1+.6f*StoneLasso.glow(lasso,lasso.age(delta))));
            // (2.212.0) its G: leaning into its rush and its last blow, and burning brighter through it
            if(beating){float bt=beatdown.age(delta);look.lean+=StoneBeatdown.lean(beatdown,bt)*look.out;look.glow=Math.max(look.glow,look.out*(1+StoneBeatdown.glow(beatdown,bt)));}
            // (2.210.0) and as its H's strip is worn, brighter as it takes blows in
            var strip=out?StoneMobius.of(owner):null;
            if(strip!=null){float st=strip.age(delta);if(strip.shows(st))look.glow=Math.max(look.glow,look.out*(1+(.25f+.55f*strip.charge(st))*strip.shown(st)));}
            // (2.222.0) its basic attack: leaning into its blows, a little brighter as the light gathers in its fist for the fourth
            if(combo){look.lean+=shape.lean*shape.engage;look.glow=Math.max(look.glow,look.out*(1+.5f*StoneCombo.charge(owner,delta)));}
            put(p,delta,look,front?shape:null);
            // (2.205.0) its T's thread, from where its fingers now are
            if(severing)StoneSever.hand(sever,look,puppet.getPos(),puppet.getYaw());
            // (2.209.0) its H's thread, from where its right hand now is
            if(lassoing)StoneLasso.hands(lasso,look,puppet.getPos(),puppet.getYaw());
            // (2.200.0) its strong punch's arm, from where its body now stands: where its fist is thrown to and how far out its cord has run
            if(punching)StonePunch.arm(MinecraftClient.getInstance(),punch,p,delta,look,puppet.getPos(),puppet.getYaw());
            // (2.212.0) its G's thread arm (its opening punch's and its last blow's), and the hand its threads go out of
            if(beating){StoneBeatdown.arm(MinecraftClient.getInstance(),beatdown,p,delta,look,puppet.getPos(),puppet.getYaw());StoneBeatdown.hand(beatdown,puppet.getPos(),puppet.getYaw(),look.scale);}
            return rush;
        }
        /**
         * The body where the look puts it: {@code out} of the way from its user's feet to its place, facing as it
         * follows; through its rush ({@code shape}), round to the front of its user on an arc past their shoulder (never
         * through them), to stand right in front of them facing where they face (as Crazy Diamond's).
         */
        void put(PlayerEntity p,float delta,StoneFreeLook look,GoldRush.Shape shape){
            var b=where(p,delta,look,shape);puppet.place(b.at(),b.yaw());
        }
        StandPresence.Body where(PlayerEntity p,float delta,StoneFreeLook look,GoldRush.Shape shape){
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
    /** How far its whole body leans forward going {@code forward} blocks a second its own way (degrees), as the other stands'. */
    static float lean(double forward){return MathHelper.clamp((float)forward*2.4f,-8,16);}
    /** How far it tips to the side going {@code side} blocks a second to its right (degrees), as the other stands'. */
    static float roll(double side){return MathHelper.clamp((float)side*-2f,-10,10);}
}
