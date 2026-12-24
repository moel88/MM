package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
import dev.sangwoo.celestialfall.stand.KingCrimsonStance;
import dev.sangwoo.celestialfall.stand.StandHolder;
import dev.sangwoo.celestialfall.stand.StandManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Every King Crimson that is out, as this client sees it (2.235.0; until then it was a figure alone, "/botand crimson":
 * {@link CrimsonFigure}). It is a stand as the others are ({@link StonePresence}, whose place beside its user and whose way
 * of following them this keeps): the server says whose is out (StandSummon, tracked on the player: Q, and the same word);
 * here each one comes out of its user, floats at their right shoulder a little behind them and goes back ({@link
 * CrimsonTimeline}). One already out when its user comes into sight is simply there. It follows its user once a tick by a
 * critically damped spring and is drawn between ticks ({@link GoldFollow}), its look worked out for the frame's own moment,
 * its whole body leaning as it goes. Coming out it breaks out of a red shell of itself, and pale crimson afterimages trail
 * it coming and going.
 * <p>
 * At rest beside a still user it does now and then what its figure does (2.232.0, "이제 킹크림슨에게 생기를 넣자": {@link
 * CrimsonIdle}; when: {@link StandIdle}). While it is out it and its user are wrapped in its aura (2.234.0:
 * StandAuraLayer.Look.CRIMSON), the clock at its waist breaking as it erases time itself.
 * <p>
 * What its skills have it do is laid over that ({@link CrimsonPunch}, {@link CrimsonErase}: R, tapped and held; {@link CrimsonHeavy}: E): one curve
 * through its stances ({@link CrimsonMoves}), and a place of its own.
 * <p>
 * Called out it is silent (no recording has been sent for it yet), and called back it goes with the sound the other stands
 * go with ({@link StandCall}).
 */
public final class CrimsonPresence {
    private static final Map<UUID,Presence> ALL=new HashMap<>();
    private static Set<Integer> seen=new HashSet<>(),seenNow=new HashSet<>();
    private static long ticks;private static Object world;
    private static final KingCrimsonLook ghost=new KingCrimsonLook(),trail=new KingCrimsonLook();
    private static final List<KingCrimsonLook> kept=new ArrayList<>();
    /** The clock its acts at rest go by (StandIdle). */
    static final StandIdle.Clock CLOCK=new StandIdle.Clock();
    /** Frames drawn (a body's place is this frame's only: {@link #body}). */
    private static long frames;
    /** Its afterimages' colour coming out and going back: its crimson, paler. */
    static final float GHOST_RED=1f,GHOST_GREEN=.62f,GHOST_BLUE=.7f;
    /** (Filmed, CrimsonFigure.demo) when the acts asked for begin (seconds on its clock): a moment after it is first seen settled. */
    private static double demoFrom=Double.NaN;
    /** Seconds it takes to come over to where it is to be when what it does is taken over by something else (a skill cut off, one right after another). */
    static final float CARRY=.22f;
    private CrimsonPresence(){}
    public static void initialize(){ClientTickEvents.END_CLIENT_TICK.register(CrimsonPresence::tick);}

    /** Whether this player's King Crimson is out, as far as this client can tell. */
    static boolean out(PlayerEntity p){return MapClient.enabled()&&StandManager.kingCrimson(p)&&!p.isSleeping()&&((StandHolder)p).botand$isStandOut();}
    /** The look this player's stand was last drawn with (null when none is drawn): for the capture tools' logs. */
    public static KingCrimsonLook shown(UUID owner){var s=ALL.get(owner);return s==null||!s.drawn?null:s.puppet.look;}
    /** Seconds since this player's stand last came out or went back, and whether it is out (null when there is none). */
    public static float[] state(UUID owner){var s=ALL.get(owner);return s==null?null:new float[]{(ticks-1-s.since)/20f,s.out?1:0};}
    /** Where this player's stand was drawn this frame (null if it was not): for its skills' light. */
    static StandPresence.Body body(UUID owner){var s=ALL.get(owner);return s==null||s.bodyFrame!=frames?null:s.body;}
    /** For the capture tools: where this player's stand was last drawn (null if it was not), whatever the frame. */
    public static StandPresence.Body lastDrawn(UUID owner){var s=ALL.get(owner);return s==null?null:s.body;}
    /** For the capture tools: where this player's stand was last drawn from them (blocks ahead of them and to their right, the way they face), and what it does. */
    public static String describe(PlayerEntity p,float delta){
        var s=ALL.get(p.getUuid());if(s==null||s.body==null)return "no stand drawn";
        var d=s.body.at().subtract(p.getLerpedPos(delta));double r=Math.toRadians(p.getHeadYaw()),fx=-Math.sin(r),fz=Math.cos(r);var l=s.puppet.look;
        return String.format(java.util.Locale.ROOT,"stand drawn %.2f ahead, %.2f to the right, %.2f up, %s",d.x*fx+d.z*fz,-d.x*fz+d.z*fx,d.y,
            l.skill>=0?CrimsonMoves.NAMES[l.skill]+String.format(java.util.Locale.ROOT," %.2f s in (%.2f)",l.skillInto,l.skillGo):l.act>=0?CrimsonIdle.NAMES[l.act]+String.format(java.util.Locale.ROOT," %.2f s in (%.2f)",l.into,l.go):"at rest");
    }
    /** How many are out or going back in this client's sight (for the capture tools' logs). */
    public static int count(){return ALL.size();}

    private static void tick(MinecraftClient mc){
        if(mc.world!=world){ALL.clear();seen.clear();world=mc.world;CLOCK.now=Double.NaN;demoFrom=Double.NaN;}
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
                if(seen.contains(p.getId()))StandCall.changed(mc,p,true,null);
            }else if(out!=s.out){
                // the frames to come show the tick before this one to this one: the change starts where they start,
                // from the look the last one had got to there (its skill's too), so nothing jumps
                s.look(ticks-1,trail);s.acting(p,0,trail);s.from.set(trail);s.hasFrom=true;s.out=out;s.since=ticks-1;
                StandCall.changed(mc,p,out,null);
            }
            // its user stopped in a time stop: it stands as it stood, neither following nor stirring
            if(StandTimeStop.stopped(p))continue;
            s.follow(p);s.puppet.age++;s.rest(p);
        }
        ALL.values().removeIf(s->!seenNow.contains(s.entity)||!s.out&&CrimsonTimeline.gone((ticks-1-s.since)/20f));
        var swap=seen;seen=seenNow;seenNow=swap;
    }

    /**
     * Draws them this frame (StandPresence calls it before the auras are laid, so theirs wrap bodies already drawn);
     * {@code hidden}: none show (a strange space's, a flat frame's or a painted shot's cutscene has the screen).
     */
    static void render(MinecraftClient mc,WorldRenderContext c,boolean hidden,List<StandPresence.Drawn> drawn){
        frames++;CrimsonPunch.frame();
        for(var s:ALL.values())s.drawn=false;
        if(hidden||ALL.isEmpty())return;
        float delta=c.tickDelta();var cam=c.camera().getPos();var dispatcher=mc.getEntityRenderDispatcher();
        for(var s:ALL.values()){
            if(!(mc.world.getEntityById(s.entity) instanceof PlayerEntity p)||p.isInvisible())continue;
            var look=s.puppet.look;
            // its user stopped in a time stop: as it stood on the last frame drawn before, nothing of it stirring
            if(StandTimeStop.stopped(p)&&s.heldAt!=null){
                look.set(s.held);s.puppet.place(s.heldAt,s.heldYaw);
                if(look.alpha<.003f||c.frustum()!=null&&!c.frustum().isVisible(bounds(s.puppet)))continue;
                s.drawn=true;
                draw(s.puppet,s.heldAt,s.heldYaw,s.heldDelta,cam,c);
                drawn.add(new StandPresence.Drawn(s.puppet,p,s.heldDelta));
                continue;
            }
            s.place(p,delta,look);
            s.held.set(look);s.heldAt=s.puppet.getPos();s.heldYaw=s.puppet.getYaw();s.heldDelta=delta;
            if(look.alpha<.003f)continue;
            var at=s.puppet.getPos();float yaw=s.puppet.getYaw();
            // (2.236.0) its user away in the time they erased: they see it see-through beside them (CrimsonBodies); or, their
            // clone struck by this client's player, the painting not over the screen yet: the clone's is seen
            boolean apart=CrimsonClone.hides(p);
            s.body=new StandPresence.Body(at,yaw,look.scale);s.bodyFrame=frames;
            // (where its skill's fist is, now that its body is placed)
            if(s.at instanceof CrimsonPunch.Punch f)CrimsonPunch.drawn(f,delta,at,yaw,look.scale);
            else if(s.at instanceof CrimsonErase.Erase f)CrimsonErase.drawn(f,delta,at,yaw,look.scale);
            else if(s.at instanceof CrimsonHeavy.Heavy f)CrimsonHeavy.drawn(f,delta,at,yaw,look.scale);
            else if(s.at instanceof CrimsonCounter.Counter f)CrimsonCounter.drawn(f,delta,at,yaw,look.scale);
            else if(s.at instanceof CrimsonCombo.User f)CrimsonCombo.drawn(f,delta,at,yaw,look.scale);
            if(apart){s.puppet.phantoms.clear();CrimsonBodies.stand(p,s.puppet,at);continue;}
            if(c.frustum()!=null&&!c.frustum().isVisible(bounds(s.puppet)))continue;
            s.drawn=true;
            s.puppet.flush=CrimsonCounter.flush(s.owner,delta);draw(s.puppet,at,yaw,delta,cam,c);s.puppet.flush=0;
            drawn.add(new StandPresence.Drawn(s.puppet,p,delta));
            // coming out or going back: pale crimson afterimages where it was a moment ago (the same pose: GeckoLib poses a
            // body once a frame), its phantoms its own alone
            float main=look.out;ghost.set(look);kept.clear();kept.addAll(s.puppet.phantoms);s.puppet.phantoms.clear();
            for(int i=1;i<=3;i++){
                s.look(ticks-1-i*.7+delta,trail);
                float a=ghost.alpha*Math.min(1,Math.abs(main-trail.out)*6)*(.42f-.11f*i);
                if(a<.02f)continue;
                look.set(ghost);look.out=trail.out;look.alpha=a;look.red=GHOST_RED;look.green=GHOST_GREEN;look.blue=GHOST_BLUE;look.shadow=0;look.glow=0;
                // leaving no depth on the screen, so no hole in the aura of its user behind it (StandAfterimage)
                look.afterimage=true;
                s.put(p,delta,look);
                draw(s.puppet,s.puppet.getPos(),yaw,delta,cam,c);
            }
            look.set(ghost);s.puppet.place(at,yaw);s.puppet.phantoms.addAll(kept);
        }
        CrimsonErase.left(mc,c);CrimsonHeavy.left(mc,c);CrimsonCounter.left(mc,c);
    }
    /** Its place beside one whose feet are at {@code feet}, facing {@code yaw} (StandPresence's: behind their right shoulder). */
    static Vec3d slot(Vec3d feet,float yaw){
        double r=Math.toRadians(yaw),fx=-Math.sin(r),fz=Math.cos(r);
        // Minecraft's yaw: 0 faces south (+z); the right hand is then west (-x)
        return feet.add(-fz*StandPresence.RIGHT-fx*StandPresence.BACK,StandPresence.UP,fx*StandPresence.RIGHT-fz*StandPresence.BACK);
    }
    /** (2.236.0) This player is somewhere else from one frame to the next (out of the time they erased): their stand is by them there at once. */
    static void jumped(UUID owner){var s=ALL.get(owner);if(s!=null){s.follow.started=false;s.lastAt=null;s.carried=Vec3d.ZERO;}}
    static void draw(CrimsonPuppet puppet,Vec3d at,float yaw,float delta,Vec3d cam,WorldRenderContext c){
        var dispatcher=MinecraftClient.getInstance().getEntityRenderDispatcher();VertexConsumerProvider buffers=c.consumers();
        dispatcher.render(puppet,at.x-cam.x,at.y-cam.y,at.z-cam.z,yaw,delta,c.matrixStack(),buffers,dispatcher.getLight(puppet,delta));
    }
    /** (2.239.0) A stand of this kind beside a body of its own that is not in the world, there from the start and drawn by whoever has it (StandDouble). */
    static StandDouble doubled(PlayerEntity p){
        var s=new Presence(p,MinecraftClient.getInstance());s.since=Long.MIN_VALUE/4;
        return new StandDouble(){
            @Override public void follow(PlayerEntity p){s.follow(p);s.puppet.age++;}
            @Override public void place(PlayerEntity p,float delta,java.util.function.Consumer<net.minecraft.entity.Entity> bodies){
                var look=s.puppet.look;s.place(p,delta,look);s.puppet.phantoms.clear();
                if(look.alpha>=.003f)bodies.accept(s.puppet);
            }
        };
    }
    /** What of it has to be in sight for it to be drawn: as far as its arm reaches out of it, and as its acts glide it. */
    static Box bounds(CrimsonPuppet puppet){return puppet.getBoundingBox().expand(1.9,.6,1.9);}
    /**
     * The aura's bearers this frame: each stand that shows (where what it does has glided it, its clock broken as it erases
     * time itself) and its user, as strong as its glow (none round one stopped in a time stop: it would stir).
     */
    static void bearers(MinecraftClient mc,WorldRenderContext c,List<StandAuraLayer.Bearer> into){
        for(var s:ALL.values()){
            if(!(mc.world.getEntityById(s.entity) instanceof PlayerEntity p)||p.isInvisible()||StandTimeStop.stopped(p)||CrimsonClone.hides(p))continue;
            var look=s.puppet.look;float k=MathHelper.clamp(look.glow,0,1)*(1-CrimsonCounter.quiet(s.owner,c.tickDelta()));
            if(k<.01f)continue;
            if(s.drawn)into.add(StandAuraLayer.Bearer.stand(s.puppet,p,k,StandAuraLayer.Look.CRIMSON,0,look.glow-1,s.puppet.off,look.cut));
            if(StandPresence.shows(c,p))into.add(StandAuraLayer.Bearer.user(p,k,StandAuraLayer.Look.CRIMSON,0,look.glow-1,s.userCut));
        }
    }

    /**
     * An act at rest as a skill takes the place of the stance at rest it turns (StandIdle.Hold, for a stand whose acts and
     * skills both turn that one stance): held as it was the last frame at rest while the skill comes on, gone once that has
     * it wholly; should the skill go back before then, held still as it goes and let go of after it.
     */
    static final class Kept {
        private int act=-1;private float into,go,shown;private double at=Double.NEGATIVE_INFINITY,since;int state=StandIdle.Hold.REST;
        /** The act in {@code look} at {@code now} (seconds on its clock) with {@code over} (0 to 1) of a skill's on it: left in {@code look} as it is to be drawn. */
        void keep(KingCrimsonLook look,float over,double now){
            if(over>1e-4f){
                if(state==StandIdle.Hold.REST){
                    // the act last seen at rest, or (none seen just now) as it is
                    if(now-at>StandIdle.Hold.STALE){act=look.act;into=look.into;go=look.go;}
                    state=StandIdle.Hold.COMING;
                }else if(state==StandIdle.Hold.AFTER){go=shown;state=StandIdle.Hold.COMING;}
                if(state==StandIdle.Hold.COMING&&over>=1-1e-4f)state=StandIdle.Hold.ON;
                if(state==StandIdle.Hold.ON){shown=0;look.act=-1;look.into=look.go=0;return;}
                show(look,go);return;
            }
            if(state==StandIdle.Hold.COMING||state==StandIdle.Hold.ON){state=StandIdle.Hold.AFTER;since=now;go=shown;}
            if(state==StandIdle.Hold.AFTER){
                float k=go*(1-StandIdle.smooth((now-since)/StandIdle.Hold.FADE));
                if(k>1e-4f&&act>=0){show(look,k);return;}
                state=StandIdle.Hold.REST;
            }
            act=look.act;into=look.into;go=shown=look.go;at=now;
        }
        private void show(KingCrimsonLook look,float k){shown=k;look.act=act;look.into=act<0?0:into;look.go=act<0?0:k;}
    }

    private static final class Presence {
        final int entity;final UUID owner;final CrimsonPuppet puppet;
        boolean out=true,hasFrom,drawn;long since;
        /** The look when the last change came, which the next one starts from. */
        final KingCrimsonLook from=new KingCrimsonLook();
        /** Where it floats and faces and how fast it goes, followed once a tick and drawn between ticks on the cubic through them (GoldFollow). */
        final GoldFollow follow=new GoldFollow();
        /** Where it was last drawn and the frame it was drawn in, and the place its skill has it at this frame (engaged 0: none). */
        StandPresence.Body body;long bodyFrame=-1;final GoldRush.Shape shape=new GoldRush.Shape();
        /** (2.244.0) What {@link #acting} tries a skill on, and the place of the one under it, which has none. */
        final KingCrimsonLook trial=new KingCrimsonLook();final GoldRush.Shape aside=new GoldRush.Shape();
        /** (2.244.0) The skill {@link #acting} last had it do, how far into it and how much of it; and those two of the one before it as that one came (KingCrimsonLook.came). */
        Object doing;float lastInto,lastGo,cameInto,cameGo;
        /** Its look, place and facing on the last frame drawn and that frame's moment: how it stands while its user is stopped in a time stop. */
        final KingCrimsonLook held=new KingCrimsonLook();Vec3d heldAt;float heldYaw,heldDelta=1;
        /** What it does at rest: its own seed, whether it is at rest, and the act held as a skill comes on. */
        final long seed;final StandIdle.Rest rest=new StandIdle.Rest();final Kept act=new Kept();
        /** When it last erased time itself in an act (seconds on its clock; NaN: not), and the seconds since its user's R did (StandAuraLayer.Bearer.cut). */
        double cutAt=Double.NaN;float userCut=KingCrimsonLook.NEVER;
        /** What it was at on the last frame (its skill, or being out or not), and what is left of the way from where that had it (blocks, degrees; since when, seconds on this client's clock). */
        Object at;Vec3d carried=Vec3d.ZERO;float carriedYaw;double carriedAt=Double.NEGATIVE_INFINITY;Vec3d lastAt,step=Vec3d.ZERO;float lastYaw;long lastFrame=-9;
        Presence(PlayerEntity p,MinecraftClient mc){entity=p.getId();owner=p.getUuid();puppet=new CrimsonPuppet(mc.world);seed=StandIdle.seed(owner,4);}

        /** Its look at the client clock {@code clock} (ticks): coming out, at rest with what it does there, or going back. */
        KingCrimsonLook look(double clock,KingCrimsonLook into){
            CrimsonTimeline.at(out,(float)((clock-since)/20),hasFrom?from:null,into);
            if(out&&CLOCK.started()){double t=CLOCK.seconds(clock,ticks);CrimsonIdle.at(into,t,plan(t),rest.go(clock-(ticks-1)));}
            return into;
        }
        /** The act going on at {@code t} (seconds on its clock), or the next: its slots', or while filmed the capture tools'. */
        StandIdle.Plan plan(double t){
            int[] demo=CrimsonFigure.demo;
            if(demo!=null)return Double.isNaN(demoFrom)?StandIdle.Plan.NONE:StandIdle.demo(demo,demoFrom,t,CrimsonIdle.LENGTHS);
            return StandIdle.around(seed,t,CrimsonIdle.SLOT,CrimsonIdle.LENGTHS);
        }
        /** A tick: whether it is at rest beside its user (out and settled, its user still, it not swinging round them) and how far it lets its act be. */
        void rest(PlayerEntity p){
            if(!CLOCK.started()||!follow.started)return;
            double now=CLOCK.now/20;float been=(ticks-1-since)/20f;
            boolean settled=out&&been>=CrimsonTimeline.SETTLED+.25f;
            // (filmed) the acts from a moment after it settled, once it came out (again: a filmed entry brings it out anew)
            if(settled&&CrimsonFigure.demo!=null&&(Double.isNaN(demoFrom)||demoFrom<now-been))demoFrom=now+StandIdle.DEMO_LEAD;
            rest.tick(p,Math.hypot(follow.vx(1),follow.vz(1)),settled,now,plan(now));
        }
        /** Once a tick: swing round to its user's facing (their head's) and close in on its place beside them, each by a critically damped spring (GoldFollow). */
        void follow(PlayerEntity p){
            float target=p.getHeadYaw();
            if(!follow.started){var slot=slot(p,target);follow.start(slot.x,slot.y,slot.z,target);return;}
            follow.turn(target);
            var slot=slot(p,(float)follow.yaw);
            follow.move(slot.x,slot.y,slot.z,p.getX(),p.getZ(),StandPresence.GAP,StandPresence.JUMP);
        }
        static Vec3d slot(PlayerEntity p,float yaw){return CrimsonPresence.slot(p.getPos(),yaw);}
        /**
         * What its user's skill has it do at the moment {@code delta} of the tick, over what it did ({@code look}) and where
         * it floats ({@link #shape}): the newest that shows of R tapped, R held, (2.241.0) E, (2.242.0) T and (2.244.0) its
         * basic attack (never two together, but one may begin as another goes back or is broken off). (2.244.0) What the
         * stand was at before that one is under it until it has the stand wholly: its body goes on from where it was into the
         * next skill, and does not start each from its stance at rest. Returns which it is (null: none).
         */
        Object acting(PlayerEntity p,float delta,KingCrimsonLook look){
            shape.clear();
            if(!out)return null;
            Object[] all={CrimsonPunch.of(owner),CrimsonErase.of(owner),CrimsonHeavy.of(owner),CrimsonCounter.of(owner),CrimsonCombo.of(owner)};
            Object now=null;
            for(int n=0;n<all.length;n++){
                int newest=-1;float least=0;
                for(int i=0;i<all.length;i++)if(all[i]!=null){float a=age(all[i],delta);if(!Float.isNaN(a)&&(newest<0||a<least)){newest=i;least=a;}}
                if(newest<0)break;
                var one=all[newest];all[newest]=null;
                if(now==null){
                    // (how much of it the stand has says whether anything still shows under it: asked on a look of its own)
                    if(!does(one,p,delta,trial.set(look),shape))continue;
                    now=one;if(trial.skillGo>=1-1e-4f)break;
                }else if(does(one,p,delta,look,aside))break;
            }
            if(now==null){doing=null;return null;}
            // (the skill has changed since the last frame: what it was at was then as that last had it)
            if(now!=doing){doing=now;cameInto=lastInto;cameGo=lastGo;}
            does(now,p,delta,look.came(cameInto,cameGo),shape);
            lastInto=look.skillInto;lastGo=look.skillGo;
            return now;
        }
        /** Seconds since skill {@code o} began (NaN: a basic attack none of whose blows has). */
        private static float age(Object o,float delta){
            return o instanceof CrimsonPunch.Punch f?f.age(delta):o instanceof CrimsonErase.Erase f?f.age(delta):o instanceof CrimsonHeavy.Heavy f?f.age(delta)
                :o instanceof CrimsonCounter.Counter f?f.age(delta):((CrimsonCombo.User)o).age(delta);
        }
        /** Skill {@code o}'s stances and place this frame, over what {@code look} had: whether it shows (false: nothing of either is touched). */
        private static boolean does(Object o,PlayerEntity p,float delta,KingCrimsonLook look,GoldRush.Shape shape){
            return o instanceof CrimsonPunch.Punch f?CrimsonPunch.pose(f,p,delta,look,shape):o instanceof CrimsonErase.Erase f?CrimsonErase.pose(f,p,delta,look,shape)
                :o instanceof CrimsonHeavy.Heavy f?CrimsonHeavy.pose(f,p,delta,look,shape):o instanceof CrimsonCounter.Counter f?CrimsonCounter.pose(f,p,delta,look,shape)
                :CrimsonCombo.pose((CrimsonCombo.User)o,p,delta,look,shape);
        }
        /**
         * This frame: the look for the frame's moment, its act at rest and its phantoms, what its user's skill has it do,
         * how it leans and what trails on it as it follows, and the body put where it is.
         */
        void place(PlayerEntity p,float delta,KingCrimsonLook look){
            if(!follow.started)follow(p);
            double clock=ticks-1d+delta,now=CLOCK.started()?CLOCK.seconds(clock,ticks):0;
            look(clock,look);
            var doing=acting(p,delta,look);
            float over=look.fighting(),calm=1-Math.max(over,shape.engage);
            if(calm<.999f)rest.busy(now);
            if(out)act.keep(look,over,now);
            // its phantoms: the shell it breaks out of as it comes out, those of its act, those of its skill
            puppet.phantoms.clear();
            if(out){
                CrimsonFigure.shell((float)((clock-since)/20),look,puppet.phantoms);
                CrimsonFigure.acting(look,1-over,puppet.phantoms);
                if(look.act>=0)look.glow*=1+look.go*(1-over)*CrimsonIdle.flare(look.act,look.into);
            }
            // its aura's clock: broken as it erases time itself, in an act or for its user's R (which breaks theirs too; E and T as well)
            userCut=doing instanceof CrimsonErase.Erase e?e.cut(delta):doing instanceof CrimsonHeavy.Heavy h?CrimsonHeavy.since(h,delta):doing instanceof CrimsonCounter.Counter t?CrimsonCounter.cut(t,delta):KingCrimsonLook.NEVER;
            look.cut=cut(now,look,userCut);
            if(doing!=null)look.glow=Math.max(look.glow,look.out*(1+(doing instanceof CrimsonPunch.Punch f?CrimsonPunch.glow(f,f.age(delta)):doing instanceof CrimsonHeavy.Heavy h?CrimsonHeavy.glow(h,h.age(delta)):doing instanceof CrimsonCounter.Counter t?CrimsonCounter.glow(t,delta):doing instanceof CrimsonCombo.User u?CrimsonCombo.glow(u,delta):CrimsonErase.glow((CrimsonErase.Erase)doing,delta))));
            float yawNow=(float)follow.yaw(delta);
            double vx=follow.vx(delta),vz=follow.vz(delta),r=Math.toRadians(yawNow),fx=-Math.sin(r),fz=Math.cos(r);
            look.lean=StonePresence.lean(vx*fx+vz*fz)*look.out*calm;
            look.roll=StonePresence.roll(-vx*fz+vz*fx)*look.out*calm;
            follow.trail(delta,look.out*calm,look);
            // from where what it was at a frame ago had it to where it is now, over a moment
            var at=out?doing:this;
            var b=where(p,delta,look);
            double seconds=clock/20;
            if(at!=this.at&&frames-lastFrame<=2&&lastAt!=null){
                // (where it would be had it gone on as it went: nothing to carry where one follows from the other)
                var off=lastAt.add(step).subtract(b.at());double far=off.length();
                if(far>.05&&far<StandPresence.JUMP){carried=off;carriedYaw=MathHelper.wrapDegrees(lastYaw-b.yaw());carriedAt=seconds;}
            }
            this.at=at;
            float left=1-StandIdle.smooth((seconds-carriedAt)/CARRY);
            if(left>0)b=new StandPresence.Body(b.at().add(carried.multiply(left)),b.yaw()+carriedYaw*left,b.scale());
            puppet.place(b.at(),b.yaw());
            step=lastAt==null||frames-lastFrame>2?Vec3d.ZERO:b.at().subtract(lastAt);lastAt=b.at();lastYaw=b.yaw();lastFrame=frames;
        }
        /**
         * The seconds since it last erased time itself (StandAuraLayer.Bearer.cut; NEVER: it has not of late): for its
         * user's R as that says ({@code skill}), or in the act of it going on in {@code look} (let go of before it came to
         * it: not).
         */
        private float cut(double now,KingCrimsonLook look,float skill){
            if(skill>KingCrimsonLook.NEVER){cutAt=now-skill;return skill;}
            if(look.act==CrimsonIdle.ERASE&&look.go>.6f)cutAt=now-(look.into-CrimsonIdle.GONE_FROM);
            else if(cutAt>now)cutAt=Double.NaN;
            return Double.isNaN(cutAt)||now-cutAt>30?KingCrimsonLook.NEVER:(float)(now-cutAt);
        }
        /** The body where the look puts it: {@code out} of the way from its user's feet to its place. */
        void put(PlayerEntity p,float delta,KingCrimsonLook look){var b=where(p,delta,look);puppet.place(b.at(),b.yaw());}
        /**
         * Where it is: {@code out} of the way from its user's feet to its place beside them, facing as it follows; or as
         * far as a skill has it at a place of its own ({@link #shape}), round to there on an arc (never through them), a
         * spot on the ground it stands round taking its user's place in it (GoldPresence.where).
         */
        StandPresence.Body where(PlayerEntity p,float delta,KingCrimsonLook look){
            var home=p.getLerpedPos(delta);var at=new Vec3d(follow.x(delta),follow.y(delta),follow.z(delta));float y=(float)follow.yaw(delta);
            if(shape.engage>0){
                float e=shape.engage;
                if(shape.pin>0)home=home.lerp(new Vec3d(shape.gx,shape.gy,shape.gz),Math.min(1,shape.pin)*Math.min(1,e*4));
                double r=Math.toRadians(shape.yaw),fx=-Math.sin(r),fz=Math.cos(r);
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
