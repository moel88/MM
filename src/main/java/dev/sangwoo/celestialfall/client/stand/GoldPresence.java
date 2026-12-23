package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.stand.GoldExperienceLook;
import dev.sangwoo.celestialfall.stand.StandHolder;
import dev.sangwoo.celestialfall.stand.StandManager;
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
 * Every Gold Experience that is out, as this client sees it (2.146.0, user request: "이제 이걸 플레이어 q스킬로 이식하고
 * q누르면 나오게 바꾸고 골익과 플레이어에게 황금색 아우라가 생기게"). It is a stand as Star Platinum is
 * ({@link StandPresence}, whose place beside its user and whose way of following them this keeps): the server says whose
 * is out (StandSummon, tracked on the player: the same Q and the same word); here each one comes out of its user with
 * its pose, floats at their right shoulder a little behind them and goes back ({@link GoldTimeline}). One already out
 * when its user comes into sight is simply there. It follows its user once a tick and is drawn between ticks from the
 * tick before and the tick after, its look worked out for the frame's own moment. Coming out and going back, faint
 * golden afterimages trail it. While it is out it and its user are wrapped in its golden aura (StandAuraLayer.Look.LIFE:
 * vines of light growing round them), which comes and goes with its glow. Called out or back by its user (Q) it is heard as Star Platinum is (2.188.0,
 * StandCall; it had no sound till then, the user's answer at 2.146.0): its own call as it starts to come out (the
 * user's recording), the sound Star Platinum goes with as it starts to go back (the user's answer "넣기").
 * <p>
 * (2.147.0) Its muda rush (E; the rush is heard by StandRush, what it does through it is GoldRush): it goes round to
 * the front of its user on an arc past their shoulder (never through them), facing where they face, throws its fists,
 * afterimages of its arms flying with it (each a body of its own: GeckoLib poses a body once a frame), and goes back.
 * <p>
 * (2.166.0) Floating at rest beside a still user it does something now and then (GoldIdle; when, StandIdle: on its own
 * look's body alone); for the flower in its palm (GoldIdleFx) it tells where its right hand was drawn.
 */
public final class GoldPresence {
    private static final Map<UUID,Presence> ALL=new HashMap<>();
    private static Set<Integer> seen=new HashSet<>(),seenNow=new HashSet<>();
    private static long ticks;private static Object world;
    /** (2.166.0) The time its acts at rest go by (StandIdle: the world's, eased). */
    static final StandIdle.Clock CLOCK=new StandIdle.Clock();
    private static final GoldExperienceLook ghost=new GoldExperienceLook(),trail=new GoldExperienceLook();
    /** Frames drawn (a body's place is this frame's only: {@link #body}). */
    private static long frames;
    private GoldPresence(){}
    public static void initialize(){ClientTickEvents.END_CLIENT_TICK.register(GoldPresence::tick);}

    /** Whether this player's Gold Experience is out, as far as this client can tell. */
    static boolean out(PlayerEntity p){return MapClient.enabled()&&StandManager.goldExperience(p)&&!p.isSleeping()&&((StandHolder)p).botand$isStandOut();}
    /** The look this player's stand was last drawn with (null when none is drawn): for the capture tools' logs. */
    public static GoldExperienceLook shown(UUID owner){var s=ALL.get(owner);return s==null||!s.drawn?null:s.puppet.look;}
    /** Seconds since this player's stand last came out or went back, and whether it is out (null when there is none). */
    public static float[] state(UUID owner){var s=ALL.get(owner);return s==null?null:new float[]{(ticks-1-s.since)/20f,s.out?1:0};}
    /** Where this player's stand was drawn this frame (null if it was not): for its rush's light (GoldRushFx). */
    static StandPresence.Body body(UUID owner){var s=ALL.get(owner);return s==null||s.bodyFrame!=frames?null:s.body;}
    /** For the capture tools: where this player's stand was last drawn (null if it was not), whatever the frame. */
    public static StandPresence.Body lastDrawn(UUID owner){var s=ALL.get(owner);return s==null?null:s.body;}
    /** For the capture tools: where this player's stand was last drawn from them (blocks ahead of them and to their right, the way they face) and how many of its rush's arms' bodies it has. */
    public static String describe(PlayerEntity p,float delta){
        var s=ALL.get(p.getUuid());if(s==null||s.body==null)return "no stand drawn";
        var d=s.body.at().subtract(p.getLerpedPos(delta));double r=Math.toRadians(p.getHeadYaw()),fx=-Math.sin(r),fz=Math.cos(r);int arms=0;for(var a:s.arms)if(a!=null)arms++;
        return String.format(java.util.Locale.ROOT,"stand drawn %.2f ahead, %.2f to the right, %.2f up, %d arms' bodies",d.x*fx+d.z*fz,-d.x*fz+d.z*fx,d.y,arms);
    }
    /** For the capture tools: the skin this player's stand was last drawn in (null when none is drawn; 2.156.0). */
    public static GoldSkin drawnIn(UUID owner){var s=ALL.get(owner);return s==null||!s.drawn?null:s.puppet.skin;}
    /** How many are out or going back in this client's sight (for the capture tools' logs). */
    public static int count(){return ALL.size();}
    /**
     * (2.166.0) A stand holding a flower in its palm this frame (GoldIdle's PALM): whose, how far into it (seconds), how
     * far its user lets it be, where it stands and where its right hand was drawn (null if it was not this frame).
     */
    record Palm(UUID owner,float u,float go,StandPresence.Body body,Vec3d hand){}
    /** The stands holding out their palms this frame (for GoldIdleFx). */
    static List<Palm> palms(){
        var out=new java.util.ArrayList<Palm>();
        for(var s:ALL.values())if(s.drawn&&s.palm>=0&&s.palmGo>.003f&&s.bodyFrame==frames)out.add(new Palm(s.owner,s.palm,s.palmGo,s.body,s.handFrame==frames?s.hand:null));
        return out;
    }
    /** Where {@code owner}'s stand's right hand was drawn this frame (GoldExperienceRenderer tells, as it draws the body itself). */
    static void handDrawn(UUID owner,Vec3d at){var s=ALL.get(owner);if(s!=null){s.hand=at;s.handFrame=frames;}}
    /** (2.166.0) For the capture tools' logs: what this player's stand does at rest now (null when none is drawn). */
    public static String idle(UUID owner){
        var s=ALL.get(owner);if(s==null||!s.drawn||!CLOCK.started())return null;
        double t=CLOCK.seconds(ticks-1+(double)MinecraftClient.getInstance().getTickDelta(),ticks);var plan=s.plan(t);var look=s.puppet.look;
        return String.format(java.util.Locale.ROOT,"%s %.2fs, let %.2f, act drawn %.2f, head yaw %.1f pitch %.1f roll %.1f, palm %.2f",
            plan.on(t)?GoldIdle.NAMES[plan.act()]:"none (next in "+String.format(java.util.Locale.ROOT,"%.1f",plan.start()-t)+"s)",plan.on(t)?t-plan.start():0,s.rest.go,look.act,look.headYaw,look.headPitch,look.headRoll,s.palm);
    }

    private static void tick(MinecraftClient mc){
        if(mc.world!=world){ALL.clear();seen.clear();world=mc.world;CLOCK.now=Double.NaN;}
        if(mc.world==null||mc.isPaused())return;
        ticks++;CLOCK.tick(mc.world.getTime());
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
                // (2.188.0) called out (Q): its call, as it starts to come out
                if(seen.contains(p.getId()))StandCall.changed(mc,p,true,StandCall.GOLD_SUMMON);
            }else if(out!=s.out){
                // the frames to come show the tick before this one to this one: the change starts where they start,
                // from the look the last one had got to there, so nothing jumps
                s.look(ticks-1,trail);s.from.set(trail);s.hasFrom=true;s.out=out;s.since=ticks-1;
                // (2.188.0) called back (Q): the sound Star Platinum goes with, as it starts to go (or out again
                // before it was gone: its call)
                StandCall.changed(mc,p,out,StandCall.GOLD_SUMMON);
            }
            // its user stopped in a time stop: it stands as it stood, neither following nor stirring
            if(StandTimeStop.stopped(p))continue;
            s.follow(p);s.puppet.age++;
            // (2.166.0) whether it is at rest, for what it does now and then
            s.rest(p);
        }
        ALL.values().removeIf(s->!seenNow.contains(s.entity)||!s.out&&GoldTimeline.gone((ticks-1-s.since)/20f));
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
            var rush=s.place(p,delta,look);
            s.held.set(look);s.heldAt=s.puppet.getPos();s.heldYaw=s.puppet.getYaw();s.heldDelta=delta;
            if(look.alpha<.003f)continue;
            // (2.161.0) the beatdown's cutscene: its user's eyes with the stand behind the eye, the one struck's startled
            // face and the close shots of them from where the stand is: it is not drawn (the video's)
            if(s.beat!=null&&GoldBeatdown.standHidden(s.beat,delta))continue;
            if(c.frustum()!=null&&!c.frustum().isVisible(s.puppet.getBoundingBox().expand(1.2)))continue;
            s.drawn=true;
            var at=s.puppet.getPos();float yaw=s.puppet.getYaw();
            // (2.166.0) the body itself tells where its right hand is drawn (for the flower in its palm, GoldIdleFx)
            GoldExperienceRenderer.recording=s.palm>=0?s.owner:null;
            dispatcher.render(s.puppet,at.x-cam.x,at.y-cam.y,at.z-cam.z,yaw,delta,c.matrixStack(),c.consumers(),dispatcher.getLight(s.puppet,delta));
            GoldExperienceRenderer.recording=null;
            drawn.add(new StandPresence.Drawn(s.puppet,p,delta));
            s.body=new StandPresence.Body(at,yaw,look.scale);s.bodyFrame=frames;
            // the muda rush (2.147.0): the afterimages of its flying arms, golden, each a body of its own
            if(rush!=null){
                for(int i=0;i<GoldRush.PHANTOMS.length;i++){
                    var arm=arm(s,rush,i,delta);if(arm==null)continue;var b=arm.getPos();
                    dispatcher.render(arm,b.x-cam.x,b.y-cam.y,b.z-cam.z,arm.getYaw(),delta,c.matrixStack(),c.consumers(),dispatcher.getLight(arm,delta));
                }
            }
            // (2.150.0) the beatdown's rush: afterimages of its arms, leaning as it leans (2.161.3: its own eighteen, see-through
            // ghosts kept off the lens and off the camera's side of the stand: there each is a slab of gold over the frame)
            if(rush==null&&s.beat!=null){
                for(int i=0;i<GoldBeatdown.PHANTOMS.length;i++){
                    if(s.arms[i]==null)s.arms[i]=new GoldPuppet(mc.world);
                    var arm=s.arms[i];
                    float a=GoldBeatdown.phantom(s.beat,i,delta,arm.look)*look.alpha;if(a<.02f)continue;
                    var b=GoldBeatdown.phantomBody(s.body,i);
                    a*=GoldBeatdown.clearOfTheLens(s.beat,s.beat.age(delta),s.body,b,cam);if(a<.02f)continue;
                    arm.look.armsOnly=true;arm.look.ghost=true;arm.look.alpha=a;arm.look.out=1;arm.look.scale=look.scale;arm.look.shadow=0;arm.look.glow=0;arm.look.lean=look.lean;arm.look.roll=0;
                    arm.look.red=GoldBeatdown.GHOST_RED;arm.look.green=GoldBeatdown.GHOST_GREEN;arm.look.blue=GoldBeatdown.GHOST_BLUE;
                    arm.age=s.puppet.age;arm.skin=s.puppet.skin;
                    arm.place(b.at(),b.yaw());
                    dispatcher.render(arm,b.at().x-cam.x,b.at().y-cam.y,b.at().z-cam.z,b.yaw(),delta,c.matrixStack(),c.consumers(),dispatcher.getLight(arm,delta));
                }
            }
            // (2.154.0) the basic attack's strikes: faint golden afterimages of the whole stand a moment behind it, each a
            // body of its own (GeckoLib poses a body once a frame)
            float strike=s.combo?GoldCombo.ghost(s.owner,delta)*look.alpha:0;
            if(strike>.02f)for(int i=0;i<s.ghosts.length;i++){
                if(s.ghosts[i]==null)s.ghosts[i]=new GoldPuppet(mc.world);
                var ghostPuppet=s.ghosts[i];var gl=ghostPuppet.look;
                s.look(ticks-1d+delta,gl);gl.armL=gl.armR=1;gl.showL=gl.showR=1;gl.armsOnly=false;gl.ghost=false;
                s.ghostShape.clear();
                if(!GoldCombo.pose(s.owner,delta,GoldCombo.GHOST_BACK[i],gl,s.ghostShape,s.scratch))continue;
                gl.alpha=strike*GoldCombo.GHOST_ALPHA[i];gl.out=look.out;gl.scale=look.scale;gl.shadow=0;gl.glow=0;gl.lean=look.lean;gl.roll=look.roll;
                gl.red=GoldRush.RED;gl.green=GoldRush.GREEN;gl.blue=GoldRush.BLUE;
                ghostPuppet.age=s.puppet.age;ghostPuppet.skin=s.puppet.skin;
                var b=s.where(p,delta,gl,s.ghostShape);ghostPuppet.place(b.at(),b.yaw());
                dispatcher.render(ghostPuppet,b.at().x-cam.x,b.at().y-cam.y,b.at().z-cam.z,b.yaw(),delta,c.matrixStack(),c.consumers(),dispatcher.getLight(ghostPuppet,delta));
            }
            // coming out or going back: faint golden afterimages where it was a moment ago (the same pose: GeckoLib
            // poses a body once a frame)
            float main=look.out;ghost.set(look);
            for(int i=1;i<=3;i++){
                s.look(ticks-1-i*.7+delta,trail);
                float a=ghost.alpha*Math.min(1,Math.abs(main-trail.out)*6)*(.42f-.11f*i);
                if(a<.02f)continue;
                look.set(ghost);look.out=trail.out;look.alpha=a;look.red=1;look.green=.86f;look.blue=.42f;look.shadow=0;look.glow=0;
                // (2.223.0) leaving no depth on the screen, so no hole in the aura of its user behind it (StandAfterimage)
                look.afterimage=true;
                s.put(p,delta,look,s.front?s.shape:null);
                var g=s.puppet.getPos();
                dispatcher.render(s.puppet,g.x-cam.x,g.y-cam.y,g.z-cam.z,yaw,delta,c.matrixStack(),c.consumers(),dispatcher.getLight(s.puppet,delta));
            }
            look.set(ghost);s.put(p,delta,look,s.front?s.shape:null);
        }
    }
    /** One of its rush's flying arms as it is this frame, put where it is by the body {@code s} has (null: that one does not show). */
    private static GoldPuppet arm(Presence s,StandRush.Rush rush,int i,float delta){
        if(s.arms[i]==null)s.arms[i]=new GoldPuppet(MinecraftClient.getInstance().world);
        var arm=s.arms[i];var look=s.puppet.look;
        float a=GoldRush.phantom(rush,i,delta,arm.look)*look.alpha;if(a<.02f)return null;
        arm.look.armsOnly=true;arm.look.ghost=false;arm.look.alpha=a;arm.look.out=1;arm.look.scale=look.scale;arm.look.shadow=0;arm.look.glow=0;arm.look.lean=arm.look.roll=0;
        arm.look.red=GoldRush.RED;arm.look.green=GoldRush.GREEN;arm.look.blue=GoldRush.BLUE;
        arm.age=s.puppet.age;arm.skin=s.puppet.skin;
        var b=GoldRush.phantomBody(s.body,i);arm.place(b.at(),b.yaw());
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
                for(int i=0;i<GoldRush.PHANTOMS.length;i++){var arm=arm(s,rush,i,delta);if(arm!=null)bodies.accept(arm);}
            }
        };
    }
    /**
     * The golden aura's bearers this frame: each stand that shows and its user, as strong as its glow (none round one
     * stopped in a time stop: its flames would stir).
     */
    static void bearers(MinecraftClient mc,WorldRenderContext c,List<StandAuraLayer.Bearer> into){
        for(var s:ALL.values()){
            if(!(mc.world.getEntityById(s.entity) instanceof PlayerEntity p)||p.isInvisible()||StandTimeStop.stopped(p))continue;
            var look=s.puppet.look;float k=MathHelper.clamp(look.glow,0,1);
            if(k<.01f)continue;
            if(s.drawn)into.add(StandAuraLayer.Bearer.stand(s.puppet,p,k,StandAuraLayer.Look.LIFE,0,look.glow-1));
            if(StandPresence.shows(c,p))into.add(StandAuraLayer.Bearer.user(p,k,StandAuraLayer.Look.LIFE,0,look.glow-1));
        }
    }

    private static final class Presence {
        final int entity;final UUID owner;final GoldPuppet puppet;
        boolean out=true,hasFrom,drawn;long since;
        /** The look when the last change came, which the next one starts from. */
        final GoldExperienceLook from=new GoldExperienceLook();
        /** (2.162.0) Where it floats and faces and how fast it goes, followed once a tick and drawn between ticks on the cubic through them (GoldFollow). */
        final GoldFollow follow=new GoldFollow();
        /** Where it was last drawn and the frame it was drawn in; the bodies of its rush's flying arms; the rush's place for it this frame. */
        StandPresence.Body body;long bodyFrame=-1;final GoldPuppet[] arms=new GoldPuppet[Math.max(GoldRush.PHANTOMS.length,GoldBeatdown.PHANTOMS.length)];
        final GoldRush.Shape shape=new GoldRush.Shape(),shape2=new GoldRush.Shape();
        /** Whether it stands in front of its user this frame (its rush's, its punch's or its healing's place: {@code shape}). */
        boolean front;
        /** Its user's healing if it shows this frame (2.149.0). */
        GoldHeal.Heal heal;
        /** Its user's beatdown if it shows this frame (2.150.0). */
        GoldBeatdown.Beat beat;
        /** Its user's giving life if it shows this frame (2.151.0). */
        GoldLife.Life life;
        /** Its user's tree of life if it shows this frame (2.152.0). */
        GoldTree.Tree tree;
        /** Whether its user's punches show this frame (2.154.0), and the bodies of a strike's afterimages. */
        boolean combo;final GoldPuppet[] ghosts=new GoldPuppet[GoldCombo.GHOST_BACK.length];
        final GoldExperienceLook ghostLook=new GoldExperienceLook();final GoldRush.Shape ghostShape=new GoldRush.Shape();
final float[] scratch=new float[dev.sangwoo.celestialfall.stand.GoldExperienceStance.NAMES.size()];
        /** Its look, place and facing on the last frame drawn and that frame's moment: how it stands while its user is stopped in a time stop. */
        final GoldExperienceLook held=new GoldExperienceLook();Vec3d heldAt;float heldYaw,heldDelta=1;
        /** (2.166.0) Whether it is at rest, and its own seed for what it does then (StandIdle). */
        final StandIdle.Rest rest=new StandIdle.Rest();final StandIdle.Hold hold=new StandIdle.Hold(dev.sangwoo.celestialfall.stand.GoldExperienceStance.NAMES.size());final long seed;
        /** (2.166.0) How far into holding out its palm it is this frame (seconds; -1 not), how far its user lets it be, and where its right hand was drawn (and in which frame). */
        float palm=-1,palmGo;Vec3d hand;long handFrame=-1;
        Presence(PlayerEntity p,MinecraftClient mc){entity=p.getId();owner=p.getUuid();puppet=new GoldPuppet(mc.world);seed=StandIdle.seed(owner,1);}
        /** Whether it is drawn in its own look (its acts at rest are its own look's alone: "스킨들은 애니메이션 넣지마"). */
        boolean original(){return puppet.skin==GoldSkin.ORIGINAL;}
        /** (2.166.0) The act going on at {@code t} (seconds on its clock), or the next: its slots', or while filmed the capture tools'. */
        StandIdle.Plan plan(double t){
            int[] demo=StandIdle.demoGold;
            // (filmed: from a moment after it was first seen settled, StandIdle.demoGoldFrom; none till then)
            if(demo!=null)return Double.isNaN(StandIdle.demoGoldFrom)?StandIdle.Plan.NONE:StandIdle.demo(demo,StandIdle.demoGoldFrom,t,GoldIdle.LENGTHS);
            return StandIdle.around(seed,t,GoldIdle.SLOT,GoldIdle.LENGTHS);
        }
        /** A tick: whether it is at rest beside its user (out and settled, its user still, it not swinging round them) and how far it lets its act be. */
        void rest(PlayerEntity p){
            if(!CLOCK.started()||!follow.started)return;
            double now=CLOCK.now/20;
            boolean settled=out&&original()&&(ticks-1-since)/20f>=StandIdle.SETTLED;
            // (filmed) the acts from a moment after it settled, once it came out (again: a filmed entry brings it out anew)
            if(settled&&StandIdle.demoGold!=null){double came=now-(ticks-1-since)/20.0;if(Double.isNaN(StandIdle.demoGoldFrom)||StandIdle.demoGoldFrom<came)StandIdle.demoGoldFrom=now+StandIdle.DEMO_LEAD;}
            rest.tick(p,Math.hypot(follow.vx(1),follow.vz(1)),settled,now,plan(now));
        }
        /** Its acts at rest on the look at the client clock {@code clock} (ticks). */
        void idle(double clock,GoldExperienceLook into){
            if(!CLOCK.started())return;
            double t=CLOCK.seconds(clock,ticks);
            GoldIdle.at(into,t,plan(t),rest.go(clock-(ticks-1)));
        }

        /** Its look at the client clock {@code clock} (ticks): coming out, at rest, or going back. */
        GoldExperienceLook look(double clock,GoldExperienceLook into){
            GoldTimeline.at(out,(float)((clock-since)/20),hasFrom?from:null,into);
            // (2.166.0) at rest, now and then, it does something (its own look alone)
            if(out&&original())idle(clock,into);
            return into;
        }
        /**
         * Once a tick: swing round to its user's facing (their head's, as Star Platinum's does) and close in on its place
         * beside them, each by a critically damped spring (2.162.0, GoldFollow: before, each a share of the way a tick).
         */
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
        StandRush.Rush place(PlayerEntity p,float delta,GoldExperienceLook look){
            if(!follow.started)follow(p);
            // (2.156.0) the skin its user's stand is drawn in, as the server says: its body and its skills' fists go by it
            // (2.164.0: going back once its user's stand is another's, in the skin it was in; 2.166.0: told before its
            // look, which does what it does at rest in its own look alone)
            if(GoldSkin.theirs(p))puppet.skin=GoldSkin.of(p);
            look(ticks-1d+delta,look);
            look.armL=look.armR=1;look.showL=look.showR=1;look.armsOnly=false;
            shape.lean=0;shape2.lean=0;
            // the stand's skills, each with its stances over the pose it has and where it stands (2.154.0: laid in the
            // order they began, the newest taking over from those before it, as its punches come between the others):
            // (2.147.0) the muda rush; (2.148.0) the overdrive punch; (2.149.0) the healing (the tap in front of its user;
            // the hold at their front right, turned on them, by the way they face as it follows it); (2.150.0) the
            // beatdown (in front of the one struck, then under them, leaning back); (2.151.0) giving life's punch (the
            // frog it plays no part in, 2.151.1: the item held up turns of itself, the stand where it was); (2.152.0) the
            // tree of life (down on its knee at its user's front right, its palm on the ground, pinned where it touched it
            // while the tree bursts up and flings them); (2.154.0) the basic attack's punches
            var rush=StandRush.of(owner);if(rush!=null&&(!rush.gold()||!out))rush=null;
            var punch=out?GoldPunch.of(owner):null;
            heal=out?GoldHeal.of(owner):null;beat=out?GoldBeatdown.of(owner):null;life=out?GoldLife.of(owner):null;tree=out?GoldTree.of(owner):null;
            var skin=puppet.skin;
            if(rush!=null)rush.skin=skin;if(punch!=null)punch.skin=skin;if(heal!=null)heal.skin=skin;if(beat!=null)beat.skin=skin;if(life!=null)life.skin=skin;if(tree!=null)tree.skin=skin;
            GoldCombo.skin(owner,skin);
            float[] ages={rush==null?Float.NaN:rush.age(delta),punch==null?Float.NaN:punch.age(delta),heal==null?Float.NaN:heal.age(delta),
                beat==null?Float.NaN:beat.age(delta),life==null?Float.NaN:life.age(delta),tree==null?Float.NaN:tree.age(delta),out?GoldCombo.newest(owner,delta):Float.NaN};
            Integer[] order={0,1,2,3,4,5,6};
            // oldest first (the longest since it began), the newest last, over the rest
            java.util.Arrays.sort(order,(x,y)->Float.compare(Float.isNaN(ages[y])?-1:ages[y],Float.isNaN(ages[x])?-1:ages[x]));
            boolean rushing=false,punching=false,healing=false,beating=false,living=false,treeing=false;combo=false;
            shape.clear();boolean first=true;
            float yawNow=(float)follow.yaw(delta);
            for(int k:order){
                if(Float.isNaN(ages[k]))continue;
                var into=first?shape:shape2;if(!first)shape2.clear();
                boolean shown=switch(k){
                    case 0->GoldRush.pose(rush,delta,look,into,scratch);
                    case 1->GoldPunch.pose(punch,delta,look,into,scratch);
                    case 2->GoldHeal.pose(heal,delta,look,into,scratch,yawNow);
                    case 3->GoldBeatdown.pose(beat,delta,look,into,scratch);
                    case 4->GoldLife.pose(life,delta,look,into,scratch);
                    case 5->GoldTree.pose(tree,delta,look,into,scratch);
                    default->GoldCombo.pose(owner,delta,0,look,into,scratch);
                };
                if(!shown)continue;
                if(!first)shape.over(shape2);
                first=false;
                switch(k){case 0->rushing=true;case 1->punching=true;case 2->healing=true;case 3->beating=true;case 4->living=true;case 5->treeing=true;default->combo=true;}
            }
            if(!rushing)rush=null;if(!healing)heal=null;if(!beating)beat=null;if(!living)life=null;if(!treeing)tree=null;
            front=!first;
            float calm=front?1-shape.engage:1;
            // (2.166.0) a skill on it: not at rest, and what it did at rest on top of its stances (its head turned) goes as the
            // skill comes on; its act, which turns its stance at rest, held as it was while the skill takes that stance's
            // place (StandIdle.Hold)
            double now=CLOCK.started()?CLOCK.seconds(ticks-1d+delta,ticks):0;
            if(calm<.999f)rest.busy(now);
            look.calm(calm);
            look.act=hold.keep(look.actWeights,look.act,1-look.weights[dev.sangwoo.celestialfall.stand.GoldExperienceStance.IDLE],now);
            // and the flower in its palm (GoldIdleFx): how far into it, as far as it is let be
            palm=-1;
            if(out&&original()&&CLOCK.started()){var plan=plan(now);if(plan.on(now)&&plan.act()==GoldIdle.PALM){palm=(float)(now-plan.start());palmGo=rest.go(delta)*calm;}}
            double vx=follow.vx(delta),vz=follow.vz(delta);
            double r=Math.toRadians(yawNow),fx=-Math.sin(r),fz=Math.cos(r);
            double forward=vx*fx+vz*fz,side=-vx*fz+vz*fx;
            look.lean=MathHelper.clamp((float)forward*2.4f,-8,16)*look.out*calm;
            look.roll=MathHelper.clamp((float)side*-2f,-10,10)*look.out*calm;
            // (2.162.0) and what trails and swings on it as it goes, and its head looking round ahead of it
            follow.trail(delta,look.out*calm,look);
            if(front)look.lean+=shape.lean*shape.engage;
            // its aura burns a little brighter through the barrage
            if(rush!=null)look.glow=Math.max(look.glow,look.out*(1+.45f*GoldRush.on(rush,rush.age(delta))));
            // and brighter still as its fist's light gathers for the overdrive punch
            if(punching)look.glow=Math.max(look.glow,look.out*(1+.7f*GoldPunch.charge(punch,punch.age(delta))));
            // and a little brighter as it heals
            if(heal!=null)look.glow=Math.max(look.glow,look.out*(1+.4f*GoldHeal.glow(heal,heal.age(delta))));
            // and through its beatdown
            if(beat!=null)look.glow=Math.max(look.glow,look.out*(1+GoldBeatdown.glow(beat,beat.age(delta))));
            // (2.161.0) but none for its own cutscene's camera: the video's stand and its user burn with no aura (its
            // flames over the whole frame in the close shots hid the bubbles and the fists)
            if(beat!=null&&GoldBeatdown.cinematic()==beat)look.glow=0;
            // and as it gives life
            if(life!=null)look.glow=Math.max(look.glow,look.out*(1+.5f*GoldLife.glow(life,life.age(delta))));
            // and as life goes into the ground for the tree
            if(tree!=null)look.glow=Math.max(look.glow,look.out*(1+.7f*GoldTree.glow(tree,tree.age(delta))));
            // (2.154.0) and as the light gathers in its fist for the basic attack's fourth punch
            if(combo)look.glow=Math.max(look.glow,look.out*(1+.5f*GoldCombo.charge(owner,delta)));
            put(p,delta,look,front?shape:null);
            return rush;
        }
        void put(PlayerEntity p,float delta,GoldExperienceLook look){put(p,delta,look,null);}
        /**
         * The body where the look puts it: {@code out} of the way from its user's feet to its place, facing as it
         * follows; through its rush ({@code shape}), round to the front of its user on an arc past their shoulder (never
         * through them), to stand right in front of them facing where they face (as Star Platinum does, StandPresence).
         */
        void put(PlayerEntity p,float delta,GoldExperienceLook look,GoldRush.Shape shape){
            var b=where(p,delta,look,shape);puppet.place(b.at(),b.yaw());
        }
        /** Where the look and the shape put the body this frame (as {@link #put} does), without moving it there. */
        StandPresence.Body where(PlayerEntity p,float delta,GoldExperienceLook look,GoldRush.Shape shape){
            var home=p.getLerpedPos(delta);var at=new Vec3d(follow.x(delta),follow.y(delta),follow.z(delta));float y=(float)follow.yaw(delta);
            // (2.152.0) kneeling where it touched the ground for the tree, while its user is flung up off it
            if(shape!=null&&shape.engage>0&&shape.pin>0)home=home.lerp(new Vec3d(shape.gx,shape.gy,shape.gz),Math.min(1,shape.pin)*Math.min(1,shape.engage*4));
            if(shape!=null&&shape.engage>0){
                float e=shape.engage;
                double r=Math.toRadians(shape.yaw),fx=-Math.sin(r),fz=Math.cos(r);
                // where it is now and where it strikes from, as a turn round its user and a distance from them
                double ax=at.x-home.x,az=at.z-home.z;
                double fromAngle=Math.atan2(ax*-fz+az*fx,ax*fx+az*fz),fromDist=Math.hypot(ax,az);
                double ang=fromAngle+wrapRad(Math.toRadians(shape.side)-fromAngle)*e,dist=fromDist+(shape.ahead-fromDist)*e;
                double ux=Math.cos(ang),us=Math.sin(ang);
                at=new Vec3d(home.x+fx*ux*dist-fz*us*dist,at.y+(home.y+StandPresence.UP+shape.raise-at.y)*e,home.z+fz*ux*dist+fx*us*dist);
                // the way it faces: where its user faces, or (the healing of its user) in on them
                float to=shape.yaw;
                if(shape.inward>0)to=MathHelper.lerpAngleDegrees(shape.inward,to,(float)Math.toDegrees(Math.atan2(-(home.x-at.x),home.z-at.z)));
                y=y+MathHelper.wrapDegrees(to-y)*e;
            }
            return new StandPresence.Body(home.lerp(at,look.out),y,look.scale);
        }
        static double wrapRad(double a){a%=Math.PI*2;if(a>Math.PI)a-=Math.PI*2;if(a<-Math.PI)a+=Math.PI*2;return a;}
    }
}
