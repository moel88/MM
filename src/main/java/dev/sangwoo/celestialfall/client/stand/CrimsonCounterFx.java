package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.EffectMesh;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import dev.sangwoo.celestialfall.client.stand.CrimsonCounter.Counter;
import dev.sangwoo.celestialfall.client.vfx.FxDistort;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import dev.sangwoo.celestialfall.client.vfx.FxLayer;
import dev.sangwoo.celestialfall.client.vfx.FxSolids;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Book;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import dev.sangwoo.celestialfall.client.vfx.FxToss;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.CrimsonCounter.*;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.CHOPS;
import static dev.sangwoo.celestialfall.client.stand.CrimsonPunchFx.*;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.right;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.up;

/**
 * The light of King Crimson's T, the counter foreseen (2.242.0), made of what its R and its E are made of
 * ({@link CrimsonPunchFx}: its deep crimson, blended under its light, and its sign, the square):
 * <ul>
 * <li>while it foresees, the Epitaph on its user's brow burns, squares drawn in to it out of the air and square fronts
 * closing on it; and on the ground a square closes in round them as the time for it runs out, squares coming loose from its
 * sides: whoever sees it sees how long it has yet, and that a blow now is a blow into it;
 * <li>a blow caught: the square on the ground is thrown open, and between the two a burst where the blow would have met
 * them, squares flung back the way it came;
 * <li>as time jumps, where its user and its stand stood squares burst away;
 * <li>(2.243.0, the user: "손으로 가르는 느낌을 더 살려주고 이 이펙트를 올려줘") its hand cleaves. Raised over them it draws in
 * what is left of the time that is gone, pieces of which hang still in the air round the two, and an edge comes out of it,
 * dark, one keen hot line along the side it strikes with; it comes down, and what the edge has gone through is a crescent of
 * its light; it is on them, and all of it stops: an impact frame of its own, flat pale and then flat crimson, everyone by it
 * black and whole in it, and one line in the air, hair thin and white, the way its hand came, down through their neck to the
 * ground. Then all of it goes on at once: the black figures and the world slip along that line as it opens, white all through;
 * the colours come back, its hand is gone on down through them, the cut stands open on the dark of the time that is gone, a long thin sliver with a needle at both ends; squares and sparks
 * are thrown on along its way, and the ground is cloven on from there the way they face, its blocks broken up and heaved
 * aside along both sides of a channel that runs out before them; the cut draws in to where their neck was and is gone in a
 * glint, the ground closes a little after it. It is one cut: no other line is drawn, and no rays about where it lands;
 * <li>as they meet the ground a square front runs out over it from under them and squares are thrown up all along them;
 * <li>no blow: the square on the ground breaks and lies there in pieces, and what burned on the brow falls from it.
 * </ul>
 * All of it is a function of its clock. Should the textured effects not be drawable, plain bursts are drawn instead.
 */
final class CrimsonCounterFx {
    private CrimsonCounterFx(){}
    /** Half the square on the ground as it opens and as the time has run out (blocks), and how long it takes to open (seconds). */
    static final double WIDE=1.55,NARROW=.62;static final float OPENS=.09f;
    /** Half of the burst as the blow is caught (blocks; the strong punch's is about 1), and how large the squares and sparks are of the punch's: the blow caught; its hand going on through them. */
    static final double CAUGHT_HALF=.72,CAUGHT_SIZE=.72,CHOP_SIZE=.85;
    static final int DRAWN_IN=14,LOOSE=14,CHOP_FLUNG=11,CHOP_SPARKS=15,GROUND_FLUNG=12,PIECES=16;
    /** Its impact frame's colours: the world flat crimson, who is in it black, the cut white; before that for a moment all of it pale. Only what is as dark as they are made for it ({@link #black}) is black in it. */
    static final FxFrame.ImpactLook CLEAVES=new FxFrame.ImpactLook(0x9c0c26,0xfff4f0,0xfff2ee,0x1a0208,0xb3142e,.035f);
    /** So far from it (blocks) it is seen whole, and no more; so far from it everyone is black in it. */
    static final double WHOLE=11,SEEN=24,BLACK=7;
    /** The edge on its hand, on its track from the jump (seconds): it begins to come out of it, it is whole; how long after its hand has landed it has broken up. */
    static final float EDGE_FROM=.4f,EDGE_WHOLE=.63f,EDGE_BREAKS=.3f;
    /** How long what the edge has swept is seen after its hand has landed (seconds; no longer than the pale of the impact frame: then there is the line alone), and how wide it is seen at the least, edge on (blocks). */
    static final float SWEPT=.05f;static final double LEAST=.3;
    /**
     * Half of how wide the cut is, shut and wide open (blocks), and half of what the line in the air is drawn on; after how
     * long it is open, begins to close, is closed again (seconds after its hand has landed). How much of the half of what it
     * is drawn on it fills, and where along that it is widest (tools/fx/make_fx_textures.py's CUT_FILLS and CUT_WIDEST); how
     * much of its tail is gone once it is open, so that it is widest where it went through them.
     */
    static final double LINE=.012,OPEN=.062,HAIR=.066,WHITE=4.2;static final float OPENED=STOPS+.05f,CLOSING=.25f,CLOSED=.42f;
    static final double FILLS=.7,WIDEST=.56,TAIL=.3;
    /** How much nearer the camera than it is the line is drawn while all of it stops (blocks): across whoever it goes through, black in that frame, and not hidden in them; it is back in its place once all of it goes on. */
    static final double OVER=.55;
    /**
     * As it opens the world slips along it, the side its hand goes to down with it, the other up a little: how far (blocks,
     * right beside the cut), how far from the cut to its two sides that reaches (blocks), from where on along it (of its
     * length), and how much nearer the camera than the cut whatever is may be to be cut with it (blocks).
     */
    static final double SLIPS=.3,SLIP_IN=.75,SLIP_OUT=1.15,SLIP_FROM=.3,SLIP_NEAR=.8;static final int SLIP_PLACES=44;
    /** The ground: its front sets out so long after its hand has landed and is at the far end within so long; it begins to close, it is closed (seconds). Half the width of what is drawn of it (blocks). */
    static final float CLEFT_AT=STOPS+.01f,CLEFT_RUNS=.13f,CLEFT_SHUTS=.86f,CLEFT_SHUT=1.3f;static final double CLEFT_HALF=.46;
    static final int CUT_PLACES=52,CUT_FLUNG=24,CAME=16,CLEFT_FLUNG=22,LIPS=15,CHUNKS=13,HANGING=20,GATHERED=20;
    /** How long after it failed all of it is gone (seconds). */
    static final float BROKEN=.7f;
    /** The camera nearer its user's brow than this sees none of what is on it (their own eyes: blocks). */
    private static final double OWN_EYES=.75;

    private record Shown(Counter c,PlayerEntity user,float t,Vec3d feet,Vec3d brow,Vec3d look,boolean eyes){
        /** Seconds since the blow was caught, since time jumped, since its hand came down, since it was over (each less than 0: not yet). */
        float caught(){return c.caught()?t-c.caughtAt:-1;}
        float jumped(){return c.jumped()?t-c.jumpAt:-1;}
        float struck(){return c.struck()?t-c.struckAt:-1;}
        /** (2.243.0) Seconds since its hand is on them as it is drawn (LANDS after the word of it). */
        float landed(){return c.struck()?t-c.struckAt-LANDS:-1;}
        /** How much of what its hand does there still is, should it have been let be on its way down. */
        float stays(){return c.letBe()?1-Ease.smooth(t-c.overAt,0,CrimsonCounter.CUT):1;}
        float over(){return c.over()?t-c.overAt:-1;}
    }
    private static final List<Shown> FRAME=new ArrayList<>();

    /** Gathers this frame's (within FAR blocks of the camera); returns whether any show. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        FRAME.clear();if(mc.world==null)return false;
        float delta=Math.max(0,Math.min(1,tickDelta));
        for(var entry:CrimsonCounter.all().entrySet()){
            var c=entry.getValue();float t=c.age(delta);
            if(t<0||c.struck()&&t>c.struckAt+LANDS+CLEFT_SHUT+.15f||c.over()&&!c.struck()&&t>c.overAt+1.2f)continue;
            var user=mc.world.getPlayerByUuid(entry.getKey());
            Vec3d feet=user==null?c.from:user.getLerpedPos(delta);
            if((c.jumped()?c.spot:feet).squaredDistanceTo(camera)>FAR*FAR)continue;
            float head=user==null?c.fromYaw:MathHelper.lerpAngleDegrees(delta,user.prevHeadYaw,user.headYaw),down=user==null?0:MathHelper.lerp(delta,user.prevPitch,user.getPitch());
            Vec3d brow=brow(feet,head,down+10);
            FRAME.add(new Shown(c,user,t,feet,brow,Vec3d.fromPolar(0,head),brow.squaredDistanceTo(camera)<OWN_EYES*OWN_EYES));
        }
        return !FRAME.isEmpty();
    }
    /** Where the Epitaph is on a player whose feet are at {@code feet}, their head turned {@code yaw} and bowed {@code pitch} (degrees): on their brow, a little before it. */
    static Vec3d brow(Vec3d feet,float yaw,float pitch){
        double a=Math.toRadians(pitch),up=.33,ahead=.31;Vec3d f=Vec3d.fromPolar(0,yaw);
        double y=up*Math.cos(a)-ahead*Math.sin(a),z=up*Math.sin(a)+ahead*Math.cos(a);
        return feet.add(f.x*z,1.38+y,f.z*z);
    }

    static void tex(FxTex.Mesh m){
        for(var s:FRAME){
            var c=s.c;
            if(s.jumped()<0){brow(m,s);ground(m,s);loose(m,s);}
            if(s.caught()>=0)caught(m,s);
            if(s.jumped()>=0){left(m,s);came(m,s);hanging(m,s);cleft(m,s);gathering(m,s);edge(m,s);swing(m,s);cut(m,s);}
            if(s.landed()>=0)struck(m,s);
            if(c.failed&&s.over()>=0)broken(m,s);
        }
    }

    // ───────────────────────────── it foresees ─────────────────────────────

    /** How much of what burns while it foresees there is: come in with it, gone once it is over or time has jumped. */
    private static float burns(Shown s){return Ease.smooth(s.t,0,.07f)*(s.over()>=0?1-Ease.smooth(s.over(),0,.1f):1);}
    /** On its user's brow: a glow and a glint in it, square fronts closing on it one after another, squares drawn in to it out of the air. */
    private static void brow(FxTex.Mesh m,Shown s){
        float a=burns(s),t=s.t;if(a<=.004f||s.eyes)return;
        int seed=s.c.seed;Vec3d at=s.brow,side=right(s.look),upv=up(s.look,side);float pulse=.5f+.5f*(float)Math.sin(t*21);
        float hard=Math.max(FxLib.kick(t,.04f,.09f),s.caught()>=0?FxLib.kick(s.caught(),0,.08f):0);
        m.sprite(at,.34+.06*pulse+.3*hard,0,Shape.GLOW,light((.34f+.12f*pulse+.4f*hard)*a,1.1f));
        m.sprite(at,.34+.08*pulse+.5*hard,t*.9,Shape.FLARE,light((.5f+.2f*pulse+.3f*hard)*a,1.4f).seed(seed));
        for(int k=0;k<4;k++){
            // (the first as it comes out, then one after another for as long as it may foresee)
            float u=(t-.02f-.145f*k)/.26f;if(u<0||u>=1)continue;
            CrimsonPunchFx.frame(m,at.add(s.look.multiply(.04+.22*(1-u))),side,upv,.78-.62*Ease.out(u,0,1),.45*(k%2==0?1:-1)*(1-u),a*(float)Math.sin(Math.PI*u),.35f*(1-u),seed+k*9+31);
        }
        for(int k=0;k<DRAWN_IN;k++){
            int sd=seed+k*29+101;float life=.2f+.09f*(float)Ease.hash(sd+1),born=.01f+(WINDOW-.05f-life)*(k+(float)Ease.hash(sd+2)*.8f)/DRAWN_IN,u=(t-born)/life;if(u<0||u>=1)continue;
            // (from before them and above, so that none passes through their face)
            double az=(Ease.hash(sd+3)-.5)*2.7,el=(Ease.hash(sd+4)-.3)*1.7,r=(.75+.65*Ease.hash(sd+5))*(1-u*u)+.04;
            Vec3d d=s.look.multiply(Math.cos(el)*Math.cos(az)).add(side.multiply(Math.cos(el)*Math.sin(az))).add(upv.multiply(Math.sin(el)));
            square(m,at.add(d.multiply(r)),(.035+.055*Ease.hash(sd+6))*(1-.5*u),Ease.hash(sd+7)*6+t*(4+4*Ease.hash(sd+8)),a*Ease.smooth(u,0,.2f)*(1-Ease.smooth(u,.88f,1)),1.15f+.5f*u,0,sd);
        }
    }
    /** Half the square on the ground {@code t} seconds in: opened at once, closing in evenly until the time has run out. */
    static double half(float t){return (WIDE-(WIDE-NARROW)*Ease.unit(t,OPENS,WINDOW))*(.35+.65*Ease.out(t,0,OPENS));}
    /** How it is turned (radians): on its corner as it opens, lying as the world's blocks lie once the time has run out. */
    static double turned(float t){return Math.PI/4*(1-Ease.smooth(t,.05f,WINDOW));}
    /** The ground under {@code feet}, or NaN: none close under them. */
    private static double under(Vec3d feet){
        var world=MinecraftClient.getInstance().world;if(world==null)return Double.NaN;
        double y=FxSolids.groundY(world,feet.add(0,.3,0));return feet.y-y>2.5?Double.NaN:y;
    }
    /** The square on the ground round its user, closing in on them; and as the blow is caught, thrown open. */
    private static void ground(FxTex.Mesh m,Shown s){
        double y=under(s.feet);if(Double.isNaN(y)||s.c.failed)return;
        float t=s.t,a=Ease.smooth(t,0,.04f),caught=s.caught();int seed=s.c.seed+501;
        if(s.over()>=0&&!s.c.caught())a*=1-Ease.smooth(s.over(),0,.12f);
        Vec3d at=new Vec3d(s.feet.x,y+.035,s.feet.z),x=new Vec3d(1,0,0),z=new Vec3d(0,0,1);
        if(caught>=0){
            // thrown open: twice as wide as it ever was within a few frames, worn away as it goes
            double from=half(Math.min(s.c.caughtAt,WINDOW)),turn=turned(Math.min(s.c.caughtAt,WINDOW));
            if(caught<.3f)CrimsonPunchFx.frame(m,at,x,z,from+(2.9-from)*Ease.out(caught,0,.24f),turn,a,Ease.smooth(caught,.05f,.3f),seed);
            return;
        }
        double half=half(t),turn=turned(t);
        CrimsonPunchFx.frame(m,at,x,z,half,turn,a,0,seed);
        // a second, slighter one inside it, turned the other way: the two lie together as the time has run out
        CrimsonPunchFx.frame(m,at.add(0,.012,0),x,z,half*(.62+.3*Ease.unit(t,0,WINDOW)),-turn,.55f*a,.12f,seed+7);
    }
    /** Squares come loose from the sides of that square and rise, more and more of them. */
    private static void loose(FxTex.Mesh m,Shown s){
        double y=under(s.feet);if(Double.isNaN(y))return;
        float a=burns(s);if(a<=.004f)return;
        for(int k=0;k<LOOSE;k++){
            int sd=s.c.seed+k*41+2011;float born=.05f+.5f*(float)Math.sqrt((k+Ease.hash(sd))/LOOSE),life=.38f+.18f*(float)Ease.hash(sd+1),u=(s.t-born)/life;if(u<0||u>=1)continue;
            double half=half(born),turn=turned(born),along=(Ease.hash(sd+2)*2-1)*half;int side=k&3;
            double px=side==0?along:side==1?-along:side==2?half:-half,pz=side==0?half:side==1?-half:side==2?-along:along;
            double rise=(.6+1.1*Ease.hash(sd+4))*(.35*u+.65*u*u);
            square(m,new Vec3d(s.feet.x+px*Math.cos(turn)-pz*Math.sin(turn),y+.05+rise,s.feet.z+px*Math.sin(turn)+pz*Math.cos(turn)),.045+.07*Ease.hash(sd+5),Ease.hash(sd+6)*6+s.t*(3+4*Ease.hash(sd+7)),
                a*Ease.smooth(u,0,.15f),1.1f+.3f*u,Ease.smooth(u,.45f,1),sd);
        }
    }

    // ───────────────────────────── the blow caught, time jumped ─────────────────────────────

    /** The way whoever struck is from its user as the blow was caught (level; right before them: the way they face). */
    private static Vec3d toward(Shown s){
        var c=s.c;var from=c.jumped()?c.from:s.feet;var them=MinecraftClient.getInstance().world==null?null:MinecraftClient.getInstance().world.getEntityById(c.target);
        Vec3d d=(c.jumped()||!(them instanceof LivingEntity)?c.spot:them.getPos()).subtract(from).multiply(1,0,1);
        return d.lengthSquared()<1e-4?Vec3d.fromPolar(0,c.fromYaw):d.normalize();
    }
    /** Where the blow would have met them: a burst before their chest, and (2.243.0) a pane of squares there, the time it was to come in, whole for a moment and broken by it back the way it came. */
    private static void caught(FxTex.Mesh m,Shown s){
        float since=s.caught();if(since>=SQUARES)return;
        Vec3d go=toward(s),feet=s.c.jumped()?s.c.from:s.feet,at=feet.add(go.multiply(.62)).add(0,1.22,0);int seed=s.c.seed+811;
        if(m.camera().squaredDistanceTo(at)<.5)return;
        burst(m,at,go,since,CAUGHT_HALF,CAUGHT_SIZE,seed);
        pane(m,at,go,since,feet.y+.03,seed+61);
        sparks(m,at,go,since,8,.7,feet.y+.03,seed+91);
    }
    /** That pane, {@code since} seconds after the blow was caught: PANE squares wide and high but for its corners, its squares lit from its middle out; from BREAKS on they fly apart, those in its middle the fastest, turning over, falling, crumbling. */
    static final int PANE=5;static final float BREAKS=.045f;private static final double TILE=.135;
    private static void pane(FxTex.Mesh m,Vec3d at,Vec3d go,float since,double floor,int seed){
        if(since>=BREAKS+.7f)return;
        Vec3d side=right(go),upv=up(go,side);
        for(int k=0;k<PANE*PANE;k++){
            int i=k%PANE,j=k/PANE;double x=i-(PANE-1)/2.,y=j-(PANE-1)/2.,far=Math.hypot(x,y);if(far>PANE*.5+.2)continue;
            int sd=seed+k*31;float lit=Ease.smooth(since,(float)(far*.006),(float)(far*.006)+.014f),u=since-BREAKS,life=.32f+.36f*(float)Ease.hash(sd);if(lit<=0||u>=life)continue;
            Vec3d p=at.add(side.multiply(x*TILE*2.06)).add(upv.multiply(y*TILE*2.06)),a=side,b=upv;float wear=0,w=Math.max(0,u)/life;
            if(u>0){
                Vec3d d=go.multiply(2.6+4.4*Math.exp(-far*.6)*(.6+.8*Ease.hash(sd+1))).add(side.multiply(x*(.8+1.1*Ease.hash(sd+2)))).add(upv.multiply(y*(.7+.9*Ease.hash(sd+3))+.9));
                double[] q=FxToss.over(p,d,2.2,8.5,floor+.05,.32,.6).at(u);p=new Vec3d(q[0],q[1],q[2]);
                double z=Ease.hash(sd+4)*2-1,az=Ease.hash(sd+5)*Math.PI*2,r=Math.sqrt(1-z*z),turn=CrimsonPunchFx.turned(u,(7+11*Ease.hash(sd+6))*(Ease.hash(sd+7)<.5?-1:1));
                Vec3d axis=new Vec3d(r*Math.cos(az),z,r*Math.sin(az));a=about(axis,side,turn);b=about(axis,upv,turn);wear=Ease.smooth(w,.36f,1);
            }
            float heat=(u<0?1.7f:1.5f-.6f*w)-.12f*(float)far;
            m.plane(p,a.multiply(TILE),b.multiply(TILE),Shape.PIECE,matter(.95f*lit).worn(wear,.12f).seed(sd));
            m.plane(p,a.multiply(TILE),b.multiply(TILE),Shape.PIECE,light(.7f*lit,heat).worn(wear,.12f).seed(sd));
        }
    }
    /** {@code v} turned {@code angle} radians about {@code axis} (a unit vector). */
    static Vec3d about(Vec3d axis,Vec3d v,double angle){
        double c=Math.cos(angle),s=Math.sin(angle);return v.multiply(c).add(axis.crossProduct(v).multiply(s)).add(axis.multiply(axis.dotProduct(v)*(1-c)));
    }
    /** As time has jumped, where its stand and its user stood: a square thrown open round each and squares burst away (CrimsonPunchFx.left's). */
    private static void left(FxTex.Mesh m,Shown s){
        var c=s.c;float u=s.jumped();if(u>=SQUARES)return;
        Vec3d go=Vec3d.fromPolar(0,c.fromYaw),side=right(go),upv=new Vec3d(0,1,0);
        for(int n=0;n<2;n++){
            Vec3d feet=n==0?c.leftAt:c.from;if(feet==null||n==1&&c.from.squaredDistanceTo(c.to)<.25)continue;
            burstAway(m,feet.add(0,n==0?1.05:.95,0),side,upv,u,n==0?13:10,c.seed+n*131+71);
        }
    }
    /** (2.243.0) And behind whoever struck, where its stand is from the jump on: squares fly together into it, and a square front closes on it. */
    private static void came(FxTex.Mesh m,Shown s){
        var c=s.c;float u=s.jumped();if(u>=.3f||!drawn(c))return;
        Vec3d f=Vec3d.fromPolar(0,c.facing),side=right(f),upv=new Vec3d(0,1,0),at=c.at.add(0,1.15*c.scale,0);int seed=c.seed+5101;float a=s.stays();
        for(int k=0;k<2;k++){float w=(u-.05f*k)/.2f;if(w>0&&w<1)CrimsonPunchFx.frame(m,at,side,upv,(1.5-1.05*Ease.out(w,0,1))*c.scale,(k==0?.5:-.35)*(1-w),a*(float)Math.sin(Math.PI*w),.45f*(1-w),seed+k*7);}
        for(int k=0;k<CAME;k++){
            int sd=seed+k*37+5;float life=.13f+.13f*(float)Ease.hash(sd),w=(u-.03f*(float)Ease.hash(sd+8))/life;if(w<0||w>=1)continue;
            double az=Ease.hash(sd+1)*Math.PI*2,el=(Ease.hash(sd+2)-.42)*2,r=(.3+(1.1+1.1*Ease.hash(sd+3))*(1-w*w))*c.scale;
            Vec3d d=new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az)),p=at.add(0,(Ease.hash(sd+4)-.5)*1.2*c.scale,0).add(d.multiply(r));
            if(p.squaredDistanceTo(m.camera())<1.2)continue;
            square(m,p,.06+.1*Ease.hash(sd+5),Ease.hash(sd+6)*6+s.t*(6+5*Ease.hash(sd+7)),a*Ease.smooth(w,0,.15f)*(1-Ease.smooth(w,.85f,1)),1.2f+.5f*w,0,sd);
        }
    }
    private static void burstAway(FxTex.Mesh m,Vec3d at,Vec3d side,Vec3d upv,float u,int n,int seed){
        if(u<.32f)CrimsonPunchFx.frame(m,at,side,upv,.35+.6*Ease.out(u,0,.22f),.1+.25*Ease.out(u,0,.3f),.8f*Ease.smooth(u,0,.02f),Ease.smooth(u,.06f,.3f),seed);
        for(int k=0;k<n;k++){
            int q=seed+k*37+5;float life=.45f+.45f*(float)Ease.hash(q),v=u/life;if(v>=1)continue;
            double ang=Ease.hash(q+1)*Math.PI*2,lift=(Ease.hash(q+2)-.35)*1.5;Vec3d d=new Vec3d(Math.cos(ang),lift,Math.sin(ang)).normalize();
            double[] w=FxToss.free(at.add(d.multiply(.2)).add(0,(Ease.hash(q+3)-.5)*1.2,0),d.multiply(1.2+2.4*Ease.hash(q+4)),2.8,-.6).at(u);
            square(m,new Vec3d(w[0],w[1],w[2]),.06+.09*Ease.hash(q+5),Ease.hash(q+6)*6+CrimsonPunchFx.turned(u,5+6*Ease.hash(q+7)),Ease.smooth(u,0,.02f),1.3f-.4f*v,Ease.smooth(v,.3f,1),q);
        }
    }

    // ───────────────────────────── its hand ─────────────────────────────

    /** How much of all but the line is out {@code v} seconds after its hand has landed (0 to 1): as long as the impact frame is there it is one line that opens, with nothing beside it; what is thrown is seen as the colours come back. */
    static float alone(float v){return Ease.smooth(v,.008f,.03f)*(1-Ease.smooth(v,STOPS+.04f,STOPS+.075f));}
    /**
     * Until it falls: pieces of the time that is gone hang in the air round the two, all but still; its hand draws them a
     * little toward it, and as it cleaves they are blown away to both sides of the cut.
     */
    private static void hanging(FxTex.Mesh m,Shown s){
        var c=s.c;float u=s.jumped(),v=s.landed()-(s.landed()<0?0:STOPS);if(v>=.7f)return;
        float stays=s.stays()*(1-alone(s.landed())),g=gathers(c,s.t);if(stays<=.004f)return;
        Vec3d f=Vec3d.fromPolar(0,c.yaw),side=right(f),middle=c.spot.subtract(f.multiply(.7));
        for(int k=0;k<HANGING;k++){
            int sd=c.seed+k*59+7001;float comes=.1f+.2f*(float)Ease.hash(sd),there=Ease.smooth(u,comes,comes+.16f);if(there<=0)continue;
            double az=Math.PI*2*(k+Ease.hash(sd+1)*.8)/HANGING,r=1.05+1.35*Ease.hash(sd+2);
            Vec3d at=middle.add(f.multiply(Math.cos(az)*r)).add(side.multiply(Math.sin(az)*r)).add(0,.3+2.5*Ease.hash(sd+3)-.1*u,0);
            if(c.fist!=null&&g>0)at=at.add(c.fist.subtract(at).multiply(.12*g*g*(1-Ease.smooth(into(c,s.t),CHOPS-CrimsonMoves.STRIKES-.07f,CHOPS-CrimsonMoves.STRIKES))));
            float wear=1-there;double turn=Ease.hash(sd+4)*6+u*.4;
            if(v>=0){
                float life=.34f+.34f*(float)Ease.hash(sd+5),w=v/life;if(w>=1)continue;
                Vec3d away=side.multiply((Math.sin(az)<0?-1:1)*(1+.7*Ease.hash(sd+6))).add(f.multiply(Math.cos(az)*.5)).add(0,.15+.7*Ease.hash(sd+7),0).normalize();
                double[] q=FxToss.free(at,away.multiply(4.5+5*Ease.hash(sd+8)),3.4,4).at(v);at=new Vec3d(q[0],q[1],q[2]);turn+=CrimsonPunchFx.turned(v,14);wear=Ease.smooth(w,.3f,1);
            }
            // (none right before the camera)
            float near=Ease.smooth((float)at.distanceTo(m.camera()),1.4f,2.3f);if(near<=0)continue;
            square(m,at,.045+.075*Ease.hash(sd+9),turn,near*stays,1.05f+.5f*g,wear,sd);
        }
    }
    /** As its arm is up over them its hand gathers what is left of that time: squares drawn into it out of the air, light swirled round it, square fronts closing on it one after another, the later the quicker. */
    private static void gathering(FxTex.Mesh m,Shown s){
        var c=s.c;if(!drawn(c))return;
        float u=into(c,s.t),from=.2f,falls=CHOPS-CrimsonMoves.STRIKES,a=Ease.smooth(u,from,from+.14f)*(1-Ease.smooth(u,falls-.01f,falls+.04f))*s.stays();if(a<=.004f)return;
        Vec3d at=c.fist,side=right(Vec3d.fromPolar(0,c.yaw)),upv=new Vec3d(0,1,0);double sc=c.scale;int seed=c.seed+2203;
        float build=Ease.smooth(u,from,falls-.03f),pulse=.5f+.5f*(float)Math.sin(s.t*51);
        double swirl=(.98-.46*build+.03*pulse)*sc;
        m.sprite(at,swirl,-s.t*2.6,Book.SWIRL,(u-from)*1.8f,matter(.55f*a).seed(seed+61));
        m.sprite(at,swirl,-s.t*2.6,Book.SWIRL,(u-from)*1.8f,light(.6f*a,1.05f+.35f*build).seed(seed+61));
        m.sprite(at,(.34+.24*build+.04*pulse)*sc,0,Shape.GLOW,light(.4f*a,1.1f));
        for(int k=0;k<5;k++){
            float span=falls-from-.05f,born=from+.02f+span*(float)(1-Math.pow(1-k/5.0,1.6)),life=.24f-.026f*k,w=(u-born)/life;if(w<0||w>=1)continue;
            CrimsonPunchFx.frame(m,at,side,upv,(1.12-.96*Ease.out(w,0,1))*sc,.42*(k%2==0?1:-1)*(1-w)+Math.PI/4*(k%2),a*(float)Math.sin(Math.PI*w),.5f*(1-w),seed+k*9+31);
        }
        for(int k=0;k<GATHERED;k++){
            int sd=seed+k*29+101;float life=.2f+.1f*(float)Ease.hash(sd+1),born=from+(falls-from-.02f-life)*(k+(float)Ease.hash(sd+2)*.8f)/GATHERED,w=(u-born)/life;if(w<0||w>=1)continue;
            double az=Ease.hash(sd+3)*Math.PI*2+w*1.6,el=(Ease.hash(sd+4)-.45)*2.1,r=((.95+.95*Ease.hash(sd+5))*(1-w*w)+.05)*sc;
            Vec3d d=new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az)),p=at.add(d.multiply(r));
            if(p.squaredDistanceTo(m.camera())<1.2)continue;
            square(m,p,(.045+.065*Ease.hash(sd+6))*(1-.55*w)*sc,Ease.hash(sd+7)*6+s.t*(5+5*Ease.hash(sd+8)),a*Ease.smooth(w,0,.2f)*(1-Ease.smooth(w,.88f,1)),1.15f+.5f*w,0,sd);
        }
    }
    /** The edge that comes out of its hand: from its wrist on past its knuckles, its keen side the way it strikes; a glint runs out along it before it falls; it is broken up once it has cut. */
    private static void edge(FxTex.Mesh m,Shown s){
        var c=s.c;if(!drawn(c)||c.shoulder==null)return;
        float u=into(c,s.t),v=s.landed(),out=Ease.out(u,EDGE_FROM,EDGE_WHOLE),a=Ease.smooth(u,EDGE_FROM,EDGE_FROM+.05f)*s.stays()*(1-alone(v)),wear=v<0?0:Ease.smooth(v,STOPS+.06f,EDGE_BREAKS);
        if(a<=.004f||wear>=1)return;
        double sc=c.scale;Vec3d arm=c.fist.subtract(c.shoulder);if(arm.lengthSquared()<1e-6)return;arm=arm.normalize();
        Vec3d from=c.fist.subtract(arm.multiply(.34*sc)),to=point(c.shoulder,c.fist,EDGE*sc*out),f=Vec3d.fromPolar(0,c.yaw),keen=f.multiply(arm.y).add(0,-arm.dotProduct(f),0);
        Vec3d across=arm.crossProduct(m.camera().subtract(c.fist));if(across.lengthSquared()<1e-8)return;across=across.normalize();
        double seen=across.dotProduct(keen);if(seen<0){across=across.multiply(-1);seen=-seen;}
        // (it is not quite still: what it is made of is not there)
        double half=.3*sc*(.6+.4*Math.min(1,seen))*(.75+.25*out)*(1+.05*Math.sin(s.t*67)*(v<0?1:0));int seed=c.seed+5;
        m.stretch(from,to,across,half*1.03,Shape.EDGE,ink(.85f*a).worn(wear,.16f).seed(seed));
        m.stretch(from,to,across,half,Shape.EDGE,matter(a).worn(wear,.16f).seed(seed));
        m.stretch(from,to,across,half,Shape.EDGE,light(.85f*a,1.15f+.45f*gathers(c,s.t)).worn(wear,.16f).seed(seed));
        float w=(u-(CHOPS-CrimsonMoves.STRIKES-.1f))/.11f;
        if(w>0&&w<1){Vec3d on=from.lerp(to,.25+.75*w).add(across.multiply(half*.55*(1-w*w*.8)));float k=(float)Math.sin(Math.PI*w)*a;m.sprite(on,.34*sc*(.5+.5*k),.35,Shape.FLARE_B,light(k,1.8f).seed(seed+7));m.sprite(on,.3*sc,0,Shape.GLOW,light(.5f*k,1.3f));}
    }
    /** What the edge has gone through as it comes down: from its hand out to its point all along the way they came, keen on the outside, worn away from its tail once it is down. */
    private static void swing(FxTex.Mesh m,Shown s){
        var c=s.c;float v=s.landed();if(v>SWEPT)return;
        var way=CrimsonCounter.swing(c,s.t);if(way==null)return;
        // (its light first, and then all of it: what is left as all of it stands still is the line)
        float a=.96f*s.stays(),wear=v<0?0:Ease.smooth(v,.004f,SWEPT),lit=v<0?1:1-.8f*Ease.smooth(v,.004f,SWEPT);if(a<=.004f||wear>=1)return;
        int n=way[0].length;var in=new Vec3d[n];var out=way[1].clone();
        for(int i=0;i<n;i++)in[i]=way[0][i].lerp(way[1][i],-.3);
        seen(m.camera(),in,out,LEAST*c.scale);int seed=c.seed+3;
        m.strip(in,out,n,Shape.SWEEP,ink(.5f*a).worn(wear,.25f).seed(seed));
        m.strip(in,out,n,Shape.SWEEP,matter(.8f*a).worn(wear,.25f).seed(seed));
        m.strip(in,out,n,Shape.SWEEP,light(.75f*a*lit,1.15f).worn(wear,.25f).seed(seed));
    }
    /** Makes a band from {@code in} to {@code out} nowhere narrower to the camera than {@code least} blocks: from right behind it, edge on, it is a line still. */
    static void seen(Vec3d camera,Vec3d[] in,Vec3d[] out,double least){
        int n=in.length;Vec3d was=null;var from=in.clone();var to=out.clone();
        for(int i=0;i<n;i++){
            Vec3d x=to[Math.min(n-1,i+1)].subtract(to[Math.max(0,i-1)]).crossProduct(camera.subtract(from[i].lerp(to[i],.5)));
            x=x.lengthSquared()<1e-10?was==null?new Vec3d(0,1,0):was:x.normalize();
            double wide=to[i].subtract(from[i]).dotProduct(x);
            // (as it lies; edge on, where that cannot be told, as beside it)
            if(Math.abs(wide)>.02||was==null?wide<0:x.dotProduct(was)<0){x=x.multiply(-1);wide=-wide;}
            was=x;if(wide>=least)continue;
            Vec3d more=x.multiply((least-wide)*.5);in[i]=from[i].subtract(more);out[i]=to[i].add(more);
        }
    }
    /** Unit vectors across {@code way} as the camera sees it, toward the outside of its bend. */
    static Vec3d[] across(Vec3d camera,Vec3d[] way){
        int n=way.length;var side=new Vec3d[n];Vec3d was=null;double outer=0;
        for(int i=0;i<n;i++){
            Vec3d x=way[Math.min(n-1,i+1)].subtract(way[Math.max(0,i-1)]).crossProduct(camera.subtract(way[i]));
            x=x.lengthSquared()<1e-10?was==null?new Vec3d(0,1,0):was:x.normalize();
            if(was!=null&&x.dotProduct(was)<0)x=x.multiply(-1);
            was=side[i]=x;if(i>0&&i<n-1)outer-=x.dotProduct(way[i-1].add(way[i+1]).subtract(way[i].multiply(2)));
        }
        if(outer<0)for(int i=0;i<n;i++)side[i]=side[i].multiply(-1);
        return side;
    }
    /** Half of how wide the cut stands open {@code v} seconds after its hand has landed (blocks; less than 0: on its way): shut until all of it goes on again, then open at once, closed again. */
    static double open(float v){
        return v<=STOPS?LINE:(LINE+(OPEN-LINE)*Ease.out(v,STOPS,OPENED))*(1-Ease.smooth(v,CLOSING,CLOSED));
    }
    /** How much of the cut's tail is gone (of its length): it draws in to over their head as it opens; and as it closes on to where it was widest. */
    static double tail(float v){double t=TAIL*Ease.out(v,STOPS-.01f,OPENED+.02f);return t+(middle()-t)*.9*Ease.smooth(v,CLOSING,CLOSED);}
    /** And up to where on it there is some: to the ground, and as it closes back up to there. */
    static double head(float v){return 1-(1-middle())*.9*Ease.smooth(v,CLOSING,CLOSED);}
    /** Where along it (of its length) it is widest. */
    static double middle(){return TAIL+(1-TAIL)*WIDEST;}
    /** How far the two sides of the world have slipped along it (0 to 1, a little over at first): not while all of it stops, then at once, and back as it closes. */
    static float slips(float v){
        return v<=STOPS||v>=CLOSED?0:(Ease.out(v,STOPS,STOPS+.045f)+.14f*(float)Math.sin(Math.PI*Ease.unit(v,STOPS+.01f,STOPS+.15f)))*(1-Ease.smooth(v,CLOSING-.02f,CLOSED));
    }
    /** The cut: one line of light as its hand goes and while all of it stops; then it opens on the dark, a hot line along each side; it draws in from both ends to where it was widest and is gone there in a glint. */
    private static void cut(FxTex.Mesh m,Shown s){
        var c=s.c;float v=s.landed();if(!c.struck()||v<-.012f||v>=CLOSED+.09f)return;
        var whole=CrimsonCounter.cloves(c,s.t);if(whole==null||length(whole)<.15)return;
        // (its hand on its way: what the edge goes through is seen, and no line yet)
        float a=s.stays()*Ease.smooth(v,-.012f,.002f),white=1-Ease.smooth(v,STOPS+.035f,STOPS+.07f);if(a<=.004f)return;
        int seed=c.seed+11;double sc=c.scale;
        if(v<CLOSED){
            var way=nearer(m.camera(),part(whole,tail(v),head(v),CUT_PLACES),OVER*(1-Ease.smooth(v,STOPS+.02f,STOPS+.1f)));var side=across(m.camera(),way);
            if(v>STOPS-.02f){
                float on=Ease.smooth(v,STOPS-.02f,STOPS+.008f)*a;double half=Math.max(.004,open(v))/FILLS*sc;
                strip(m,way,side,half,Shape.CUT,matter(on).seed(seed));
                strip(m,way,side,half,Shape.CUT,light(on,1.15f+.6f*FxLib.kick(v,STOPS,.09f)).seed(seed));
            }
            // the line; white all through as it opens for as long as the frame is there, and then there is the dark in it
            if(white>.01f)strip(m,way,side,HAIR*(1+(WHITE-1)*Ease.out(v,STOPS,OPENED))*sc,Shape.STREAK,light(a*white,1.7f).seed(seed));
        }
        // shut: a glint where it was widest
        float shut=(v-CLOSED+.05f)/.14f;
        if(shut>0&&shut<1&&c.cut!=null){
            Vec3d on=part(c.cut,middle(),1,2)[0];float k=(float)Math.sin(Math.PI*Math.sqrt(shut))*a;
            m.sprite(on,(.12+.2*k)*sc,.4,Shape.FLARE_B,light(k,1.7f).seed(seed+7));m.sprite(on,.22*sc,0,Shape.GLOW,light(.45f*k,1.2f));
        }
        if(v<STOPS)return;
        // as it opens squares are thrown out of it to both sides
        float since=v-STOPS;Vec3d f=Vec3d.fromPolar(0,c.yaw),aside=right(f);
        for(int k=0;k<CUT_FLUNG;k++){
            int sd=seed+k*37+611;float life=.3f+.36f*(float)Ease.hash(sd);if(since>=life)continue;float u=since/life;
            Vec3d from=c.cut[(int)((TAIL+(.98-TAIL)*(k+Ease.hash(sd+1))/CUT_FLUNG)*(c.cut.length-1))];
            Vec3d d=aside.multiply(((k&1)==0?1:-1)*(.8+.5*Ease.hash(sd+2))).add(f.multiply((Ease.hash(sd+3)-.35)*.9)).add(0,(Ease.hash(sd+4)-.3)*1.1,0).normalize();
            double[] q=FxToss.over(from,d.multiply(2.2+4.2*Ease.hash(sd+5)),3,8,c.spot.y+.05,.3,.6).at(since);
            square(m,new Vec3d(q[0],q[1],q[2]),.035+.075*Math.pow(Ease.hash(sd+6),1.4),Ease.hash(sd+7)*6+CrimsonPunchFx.turned(since,8+10*Ease.hash(sd+8)),(1-alone(v))*Ease.smooth(since,0,.015f),1.5f-.6f*u,Ease.smooth(u,.4f,1),sd);
        }
    }
    /** {@code way} brought so much nearer the camera (blocks, never more than half the way), each place where it is seen from there. */
    static Vec3d[] nearer(Vec3d camera,Vec3d[] way,double by){
        if(by<=1e-3)return way;
        var out=new Vec3d[way.length];for(int i=0;i<way.length;i++)out[i]=way[i].lerp(camera,Math.min(.5,by/Math.max(1e-3,way[i].distanceTo(camera))));
        return out;
    }
    /** A band along {@code way}, {@code half} blocks to each side of it ({@link #across}). */
    static void strip(FxTex.Mesh m,Vec3d[] way,Vec3d[] side,double half,Shape shape,FxTex.Paint p){
        int n=way.length;var lo=new Vec3d[n];var hi=new Vec3d[n];
        for(int i=0;i<n;i++){Vec3d x=side[i].multiply(half);lo[i]=way[i].subtract(x);hi[i]=way[i].add(x);}
        m.strip(lo,hi,n,shape,p);
    }
    /** The world cut in two (the effect layer's refraction): along the cut its two sides slip, each its own way, bodies and all, and are one again as it closes; and the air right beside it shivers as it opens. */
    static void distort(FxDistort d,Vec3d camera){
        for(var s:FRAME){
            var c=s.c;float v=s.landed();if(v<0||v>=CLOSED||c.cut==null)continue;
            float slips=slips(v)*s.stays();
            if(slips>.004f){
                // (a block beside it is so much of the screen's height as it is seen from here)
                double tall=2*Math.tan(Math.toRadians(MinecraftClient.getInstance().options.getFov().getValue())/2)*Math.max(1.2,nape(c).distanceTo(camera));
                band(camera,part(c.cut,SLIP_FROM,1,SLIP_PLACES),SLIP_IN*c.scale,SLIP_OUT*c.scale,SLIP_NEAR,(in,out)->d.slip(in,out,in.length,(float)Math.min(1,slips*SLIPS*c.scale/tall/FxDistort.SLIP)));
            }
            float k=.6f*Ease.smooth(v,STOPS,STOPS+.03f)*(1-Ease.smooth(v,OPENED,OPENED+.12f));if(k<=.004f)continue;
            double half=(.24+.3*Ease.out(v,STOPS,STOPS+.17f))*c.scale;
            band(camera,part(c.cut,.3,1,CUT_PLACES),half,half,0,(in,out)->d.ribbon(in,out,in.length,k));
        }
    }
    private interface Band {void draw(Vec3d[] in,Vec3d[] out);}
    /** A band along {@code way}, so far to its inside and to its outside as {@code camera} sees it, {@code nearer} blocks nearer the camera than it is where it is seen (never more than half the way). */
    private static void band(Vec3d camera,Vec3d[] way,double inside,double outside,double nearer,Band to){
        var side=across(camera,way);int n=way.length;var in=new Vec3d[n];var out=new Vec3d[n];
        for(int i=0;i<n;i++){
            double near=1-Math.min(.5,nearer/Math.max(1e-3,way[i].distanceTo(camera)));
            in[i]=camera.lerp(way[i].subtract(side[i].multiply(inside)),near);out[i]=camera.lerp(way[i].add(side[i].multiply(outside)),near);
        }
        to.draw(in,out);
    }

    // ───────────────────────────── the ground it cleaves ─────────────────────────────

    /** When the front of it is {@code u} of the way along (seconds after its hand has landed). */
    static float reaches(double u){return CLEFT_AT+CLEFT_RUNS*(float)u;}
    /** How much of what is drawn of it is not there {@code v} seconds after its hand has landed (0 to 1; it is there from its near end on, then to its full width; and goes from its far end back). */
    static float shut(float v){
        float run=1-.6f*Ease.unit(v,CLEFT_AT,CLEFT_AT+CLEFT_RUNS)-.4f*Ease.smooth(v,CLEFT_AT+CLEFT_RUNS*.7f,CLEFT_AT+CLEFT_RUNS+.09f);
        return Math.max(run,Ease.smooth(v,CLEFT_SHUTS,CLEFT_SHUT));
    }
    /** The place {@code u} of the way along it. */
    private static Vec3d on(Vec3d[] at,double u){double x=MathHelper.clamp(u,0,1)*(at.length-1);int i=Math.min(at.length-2,(int)x);return at[i].lerp(at[i+1],x-i);}
    /** Where it is cloven: a channel in the ground, dark, its broken sides hot and cooling, hot again as they are thrown down by it; squares spurt out of it as its front goes by. */
    private static void cleft(FxTex.Mesh m,Shown s){
        var c=s.c;float v=s.landed();if(v<CLEFT_AT||v>=CLEFT_SHUT)return;
        var at=CrimsonCounter.cleft(c);if(at==null)return;
        int n=at.length,seed=c.seed+4001;Vec3d f=Vec3d.fromPolar(0,c.yaw),side=right(f);var lo=new Vec3d[n];var hi=new Vec3d[n];
        for(int i=0;i<n;i++){Vec3d p=at[i].add(0,.03,0),x=side.multiply(CLEFT_HALF);lo[i]=p.subtract(x);hi[i]=p.add(x);}
        float wear=shut(v),heat=.8f+1.1f*(float)Math.exp(-Math.max(0,v-CLEFT_AT)/.22)+.5f*FxLib.kick(v,FALL-LANDS,.12f),gone=1-Ease.smooth(v,CLEFT_SHUT-.12f,CLEFT_SHUT);
        m.strip(lo,hi,n,Shape.CLEFT,matter(gone).worn(wear,.05f).seed(seed));
        // (its light, and what it throws up, as the colours are back: in the frame there is the cut alone)
        float back=1-alone(v);
        if(back>.004f)m.strip(lo,hi,n,Shape.CLEFT,light(.85f*back*gone*(1-.55f*Ease.smooth(v,.3f,CLEFT_SHUTS)),heat).worn(wear,.05f).seed(seed));
        for(int k=0;k<CLEFT_FLUNG;k++){
            int sd=seed+k*37+61;double u=(k+Ease.hash(sd))/CLEFT_FLUNG;float since=v-reaches(u),life=.34f+.36f*(float)Ease.hash(sd+1);if(since<0||since>=life)continue;float w=since/life;
            Vec3d d=side.multiply((Ease.hash(sd+2)-.5)*1.1).add(f.multiply(.2+.5*Ease.hash(sd+3))).add(0,1,0).normalize();
            double[] q=FxToss.over(on(at,u).add(0,.06,0),d.multiply(2.4+3*Ease.hash(sd+4)),2,10,on(at,u).y+.05,.3,.6).at(since);
            square(m,new Vec3d(q[0],q[1],q[2]),.04+.075*Ease.hash(sd+5),Ease.hash(sd+6)*6+CrimsonPunchFx.turned(since,7+9*Ease.hash(sd+7)),back*Ease.smooth(since,0,.02f),1.45f-.5f*w,Ease.smooth(w,.42f,1),sd);
        }
    }
    /** How far up out of the ground a block of its sides is {@code since} seconds after the front has gone by (0 to 1, a little over at first). */
    static float heaved(float since){return since<=0?0:Ease.out(since,0,.07f)+.3f*(float)Math.sin(Math.PI*Ease.unit(since,0,.18f));}
    /** The solid pieces of the world: broken blocks of the ground heaved up and aside along both sides of it, lower and wider apart where they lie; and pieces of it thrown. All of them sink away as it closes. */
    static void solids(FxSolids o){
        for(var s:FRAME){
            var c=s.c;float v=s.landed();if(v<CLEFT_AT||v>=CLEFT_SHUT)continue;
            var at=CrimsonCounter.cleft(c);if(at==null)continue;
            Vec3d f=Vec3d.fromPolar(0,c.yaw),side=right(f);double all=at[0].distanceTo(at[at.length-1]),first=at[0].subtract(c.spot).dotProduct(f);
            for(int k=0;k<LIPS*2;k++){
                int sd=c.seed+k*53+3001,out=(k&1)==0?1:-1;double u=(k/2+.15+.7*Ease.hash(sd))/LIPS;float since=v-reaches(u);if(since<=0)continue;
                double ahead=first+all*u,lying=Ease.smooth((float)ahead,-.5f,-.1f)*(1-Ease.smooth((float)ahead,c.height-c.slide+.05f,c.height-c.slide+.45f));
                double size=(.25+.22*Ease.hash(sd+1))*(1-.55*Ease.smooth((float)u,.6f,1))*(1-.25*lying),off=.13+.13*(1-u)+size*.42+.17*lying+.07*Ease.hash(sd+2);
                float sinks=CLEFT_SHUTS-.1f+.22f*(float)Ease.hash(sd+3),up=heaved(since)*(1-Ease.smooth(v,sinks,sinks+.26f));if(up<=.01f)continue;
                Vec3d p=on(at,u).add(side.multiply(out*off)).add(f.multiply((Ease.hash(sd+4)-.5)*.1));
                var block=o.ground(p.add(0,-.5,0));if(block==null)continue;
                o.chunk(block,p.add(0,size*(-.56+(.66-.24*lying+.2*Ease.hash(sd+5))*up),0),size,-c.yaw+(float)(Ease.hash(sd+6)-.5)*30,(float)(Ease.hash(sd+7)-.5)*26*up,out*(24+22*(float)Ease.hash(sd+8))*up,BlockPos.ofFloored(p.x,p.y-.5,p.z));
            }
            for(int k=0;k<CHUNKS;k++){
                int sd=c.seed+k*61+3701;double u=.1+.85*(k+Ease.hash(sd))/CHUNKS;float since=v-reaches(u);if(since<=0)continue;
                double size=(.07+.09*Ease.hash(sd+1))*(1-Ease.smooth(since,.6f,.85f));if(size<.012)continue;
                Vec3d from=on(at,u);var block=o.ground(from.add(0,-.5,0));if(block==null)continue;
                Vec3d go=side.multiply(((k&1)==0?1:-1)*(.7+1.7*Ease.hash(sd+2))).add(f.multiply(.4+1.8*Ease.hash(sd+3))).add(0,2.8+2.8*Ease.hash(sd+4),0);
                float spin=(float)((300+500*Ease.hash(sd+5))*.5*(1-Math.exp(-since/.5)));
                o.chunk(block,FxSolids.flight(from.add(0,.05,0),go,from.y+size*.5,since),size,spin+k*41,spin*.8f+k*13,spin*.5f,BlockPos.ofFloored(from.x,from.y-.5,from.z));
            }
        }
    }

    // ───────────────────────────── the blow ─────────────────────────────

    /** Its hand is on the nape of their neck: a glint there and nothing else while all of it stops; as it goes on through them squares and sparks thrown along its way; then they meet the ground. */
    private static void struck(FxTex.Mesh m,Shown s){
        var c=s.c;float since=s.landed(),goes=since-STOPS;if(since>=FALL+1.2f)return;
        Vec3d at=nape(c),go=way(c);int seed=c.seed+1031;double floor=c.spot.y+.03;
        float there=Ease.smooth(since,-.01f,.006f)*(1-Ease.smooth(since,STOPS,STOPS+.05f));
        if(there>.004f&&c.cut!=null){
            // (on the line, where it goes through their neck)
            Vec3d on=nearer(m.camera(),part(c.cut,middle(),1,2),OVER+.05)[0];
            m.sprite(on,.26*c.scale,.35,Shape.FLARE_B,light(there,1.8f).seed(seed+2));m.sprite(on,.4*c.scale,0,Shape.GLOW,light(.4f*there,1.1f));
        }
        if(goes>=0&&goes<SQUARES&&alone(since)<.5f){
            flung(m,at,go,goes,CHOP_FLUNG,CHOP_SIZE,floor,seed+44);
            sparks(m,at.add(go.multiply(.1)),go,goes,CHOP_SPARKS,CHOP_SIZE,floor,seed+74);
        }
        float down=s.struck()-FALL;if(down<0||!Float.isNaN(c.raisedAt)&&c.raisedAt<c.struckAt+FALL)return;
        // all along them: under their chest, and up past their head
        Vec3d f=Vec3d.fromPolar(0,c.yaw),side=right(f),chest=c.spot.add(f.multiply(c.height*.6-c.slide));
        // (a square front over the ground, as its blocks lie; no dust: the cloven ground is thrown up already)
        if(down<.38f)CrimsonPunchFx.frame(m,new Vec3d(chest.x,floor+.015,chest.z),new Vec3d(1,0,0),new Vec3d(0,0,1),.35+1.4*Ease.out(down,0,.3f),0,.8f*Ease.smooth(down,0,.02f),Ease.smooth(down,.09f,.36f),seed+174);
        Vec3d up=new Vec3d(0,1,0);
        for(int k=0;k<GROUND_FLUNG;k++){
            int sd=seed+k*31+401;float life=.42f+.4f*(float)Ease.hash(sd);if(down>=life)continue;float u=down/life;
            double along=(Ease.hash(sd+1)-.5)*c.height*.95,out=Ease.hash(sd+2)<.5?-1:1;
            Vec3d from=chest.add(f.multiply(along)).add(side.multiply(out*c.width*(.4+.3*Ease.hash(sd+3)))).add(0,.08,0);
            Vec3d d=side.multiply(out*(.6+.6*Ease.hash(sd+4))).add(up.multiply(.9+.8*Ease.hash(sd+5))).add(f.multiply((Ease.hash(sd+6)-.5)*.8)).normalize();
            double[] q=FxToss.over(from,d.multiply(2+2.6*Ease.hash(sd+7)),2.4,9,floor+.05,.3,.6).at(down);
            square(m,new Vec3d(q[0],q[1],q[2]),.05+.085*Ease.hash(sd+8),Ease.hash(sd+9)*6+CrimsonPunchFx.turned(down,7+9*Ease.hash(sd+10)),Ease.smooth(down,0,.02f),1.35f-.45f*u,Ease.smooth(u,.4f,1),sd);
        }
    }

    // ───────────────────────────── no blow ─────────────────────────────

    /** It has failed: the square on the ground breaks up where it lies and its pieces scatter, and what burned on the brow falls from it. */
    private static void broken(FxTex.Mesh m,Shown s){
        var c=s.c;float u=s.over();if(u>=BROKEN)return;int seed=c.seed+501;
        double y=under(s.feet);float was=Math.min(c.overAt,WINDOW);double half=half(was),turn=turned(was);
        if(!Double.isNaN(y)){
            Vec3d at=new Vec3d(s.feet.x,y+.035,s.feet.z);
            if(u<.34f)CrimsonPunchFx.frame(m,at,new Vec3d(1,0,0),new Vec3d(0,0,1),half+.12*Ease.out(u,0,.3f),turn,1,Ease.smooth(u,.02f,.34f),seed);
            for(int k=0;k<PIECES;k++){
                int sd=seed+k*43+7;float life=.36f+.32f*(float)Ease.hash(sd),v=u/life;if(v>=1)continue;
                double along=(k%4+Ease.hash(sd+1))/2-1;int side=k/4;double px=side==0?along:side==1?-along:side==2?1:-1,pz=side==0?1:side==1?-1:side==2?-along:along;px*=half;pz*=half;
                double wx=px*Math.cos(turn)-pz*Math.sin(turn),wz=px*Math.sin(turn)+pz*Math.cos(turn),far=Math.hypot(wx,wz);
                Vec3d d=new Vec3d(wx/far,.55+.9*Ease.hash(sd+2),wz/far).normalize();
                double[] q=FxToss.over(at.add(wx,.05,wz),d.multiply(.7+1.2*Ease.hash(sd+3)),2.2,9,y+.05,.25,.6).at(u);
                square(m,new Vec3d(q[0],q[1],q[2]),.05+.08*Ease.hash(sd+4),Ease.hash(sd+5)*6+CrimsonPunchFx.turned(u,4+5*Ease.hash(sd+6)),Ease.smooth(u,0,.02f),1.15f-.5f*v,Ease.smooth(v,.35f,1),sd);
            }
        }
        if(s.eyes)return;
        Vec3d side=right(s.look),upv=up(s.look,side);
        if(u<.26f)CrimsonPunchFx.frame(m,s.brow.add(s.look.multiply(.05)),side,upv,.2+.34*Ease.out(u,0,.2f),.3*Ease.out(u,0,.26f),.9f*Ease.smooth(u,0,.012f),Ease.smooth(u,.04f,.26f),seed+3);
        for(int k=0;k<9;k++){
            int sd=seed+k*47+301;float life=.4f+.3f*(float)Ease.hash(sd),v=u/life;if(v>=1)continue;
            Vec3d d=s.look.multiply(.7+.6*Ease.hash(sd+1)).add(side.multiply((Ease.hash(sd+2)-.5)*1.6)).add(0,.25+.5*Ease.hash(sd+3),0);
            double[] q=FxToss.over(s.brow.add(side.multiply((Ease.hash(sd+4)-.5)*.3)),d.multiply(.9),1.6,8.5,s.feet.y+.05,.25,.6).at(u);
            square(m,new Vec3d(q[0],q[1],q[2]),.03+.045*Ease.hash(sd+5),Ease.hash(sd+6)*6+CrimsonPunchFx.turned(u,5+6*Ease.hash(sd+7)),Ease.smooth(u,0,.015f),1.2f-.5f*v,Ease.smooth(v,.4f,1),sd);
        }
    }

    // ───────────────────────────── the plain version (no textured effects) ─────────────────────────────

    private static final int DARK=0x2c0410,RED=0xe03048,PALE=0xffb0a4;
    private interface Plain {void at(Vec3d at,double size,float since,int seed);}
    private static void plain(Plain to){
        for(var s:FRAME){
            float caught=s.caught(),struck=s.struck();
            if(caught>=0&&caught<BURST)to.at((s.c.jumped()?s.c.from:s.feet).add(toward(s).multiply(.62)).add(0,1.22,0),.45,caught,s.c.seed);
            if(struck>=0&&struck<BURST)to.at(nape(s.c),.62,struck,s.c.seed+31);
        }
    }
    private static float shown(float since){return Ease.smooth(since,0,.012f)*(float)Math.pow(1-since/BURST,.7);}
    static void alpha(EffectMesh m){
        if(FxTex.ready())return;
        plain((at,size,since,seed)->{float a=.62f*shown(since);StandPunchFx.burst(m,at,size*1.14,.36,10,seed,DARK,DARK,a,a);});
        for(var s:FRAME)if(s.jumped()<0&&!s.c.over()){double y=under(s.feet);if(!Double.isNaN(y))FxLib.ring(m,new Vec3d(s.feet.x,y+.05,s.feet.z),half(s.t),.09,DARK,.6f*burns(s));}
    }
    static void additive(EffectMesh m){
        if(FxTex.ready())return;
        plain((at,size,since,seed)->{float a=shown(since);StandPunchFx.burst(m,at,size,.36,10,seed,PALE,RED,.85f*a,.75f*a);});
        for(var s:FRAME)if(s.jumped()<0&&!s.c.over()){double y=under(s.feet);if(!Double.isNaN(y))FxLib.ring(m,new Vec3d(s.feet.x,y+.06,s.feet.z),half(s.t),.06,RED,.7f*burns(s));}
    }

    // ───────────────────────────── the light it casts ─────────────────────────────

    /** The effect layer: the brow that burns, the blow caught and its hand light the world round them; its hand's impact frame, in and out over a frame or two, for those near it. */
    static void frame(FxFrame f,Vec3d camera){
        for(var s:FRAME){
            var c=s.c;
            if(s.jumped()<0){float a=burns(s);if(a>.01f)f.light(s.brow.add(s.look.multiply(.3)),0xff3a50,4.2f,(.8f+.15f*(float)Math.sin(s.t*21))*a);}
            if(s.caught()>=0&&s.caught()<.4f)f.light((c.jumped()?c.from:s.feet).add(toward(s).multiply(.3)).add(0,1.2,0),0xff5a66,6,1.7f*FxLib.kick(s.caught(),0,.11f));
            float gathered=gathers(c,s.t);if(gathered>.01f&&drawn(c))f.light(c.fist,0xff4a5e,4.8f,.85f*gathered);
            // (what its edge goes through is drawn already: the afterglow would leave a row of edges beside one another in it)
            if(c.jumped()&&into(c,s.t)>CHOPS-CrimsonMoves.STRIKES-.02f&&s.landed()<STOPS+.12f)f.afterglow(.01f);
            float since=s.landed();if(since<-.02f||since>=CLEFT_SHUT||!c.struck())continue;
            Vec3d ahead=Vec3d.fromPolar(0,c.yaw);
            f.light(nape(c).add(0,.3,0),0xff5a66,7.5f,1.6f*FxLib.kick(since,0,.14f));
            if(c.cleft!=null)f.light(on(c.cleft,.55).add(0,.35,0),0xff3a50,5.5f,.95f*FxLib.kick(since,CLEFT_AT+CLEFT_RUNS*.6f,.2f)+.3f*Ease.smooth(since,CLEFT_AT,.2f)*(1-Ease.smooth(since,.5f,CLEFT_SHUTS+.2f)));
            if(since>=FALL)f.light(c.spot.add(ahead.multiply(c.height*.6-c.slide)).add(0,.5,0),0xff4a5e,5,.9f*FxLib.kick(since,FALL,.12f));
            float near=near(nape(c).distanceTo(camera));if(near<=0)continue;
            float hit=near*flash(since);
            if(hit>0)f.impact(hit,1-Ease.smooth(since,.028f,.044f),CLEAVES);
            f.chroma(.011f*near*Math.max(.5f*FxLib.kick(since,0,.05f),FxLib.kick(since,STOPS,.1f)));
        }
    }
    /** How much of its impact frame there is {@code v} seconds after its hand has landed (0 to 1): there as it lands, for as long as all of it stops, and until the figures in it have slipped along the cut. */
    static float flash(float v){return Ease.smooth(v,-.014f,.008f)*(1-Ease.smooth(v,STOPS+.04f,STOPS+.075f));}
    /** And how much of it is seen from so far (blocks) away. */
    static float near(double far){return (float)MathHelper.clamp((SEEN-far)/(SEEN-WHOLE),0,1);}
    /** How black {@code e} is this frame (0 to 1): everyone by its hand is, in that frame, so that they stand in it whole, clear of all that is on them. */
    static float black(Entity e,float delta){
        if(!FxLayer.flashes()||!FxLayer.available())return 0;
        float black=0;
        for(var c:CrimsonCounter.all().values()){
            if(!c.struck())continue;float v=c.age(delta)-c.struckAt-LANDS;if(v<-.02f||v>STOPS+.08f)continue;
            Vec3d at=nape(c);if(e.squaredDistanceTo(at)>BLACK*BLACK)continue;
            black=Math.max(black,flash(v)*near(at.distanceTo(MinecraftClient.getInstance().gameRenderer.getCamera().getPos())));
        }
        return Math.min(1,black);
    }
    /** For the checks: how many of these show this frame. */
    static int showing(){return FRAME.size();}
    /** How much of its own light and colour is left to what is so black (0 to 1): none well before the frame is whole. */
    static float left(float black){return Math.max(0,1-black*2.2f);}
    /** The light it is drawn in then, {@code own} being what it would be. */
    static int dimmed(float black,int own){
        if(black<=.01f)return own;
        float k=left(black);
        return LightmapTextureManager.pack(Math.round(LightmapTextureManager.getBlockLightCoordinates(own)*k),Math.round(LightmapTextureManager.getSkyLightCoordinates(own)*k));
    }
    /**
     * What a body so black is drawn with: its own layers, the colour gone out of every corner, for no light alone does not
     * make it black (a bright screen, night vision); a glint on what it wears not at all. What shines of itself still does:
     * King Crimson's eyes.
     */
    static final class Black implements VertexConsumerProvider {
        private final VertexConsumerProvider own;private final float left;
        Black(VertexConsumerProvider own,float black){this.own=own;left=left(black);}
        @Override public VertexConsumer getBuffer(RenderLayer layer){return layer.toString().contains("glint")?new Corners(null,0):new Corners(own.getBuffer(layer),left);}
    }
    /** Corners with {@code left} of their colour ({@code to} null: none of them). */
    record Corners(VertexConsumer to,float left) implements VertexConsumer {
        @Override public VertexConsumer vertex(double x,double y,double z){if(to!=null)to.vertex(x,y,z);return this;}
        @Override public VertexConsumer color(int r,int g,int b,int a){if(to!=null)to.color(Math.round(r*left),Math.round(g*left),Math.round(b*left),a);return this;}
        @Override public VertexConsumer texture(float u,float v){if(to!=null)to.texture(u,v);return this;}
        @Override public VertexConsumer overlay(int u,int v){if(to!=null)to.overlay(u,v);return this;}
        @Override public VertexConsumer light(int u,int v){if(to!=null)to.light(u,v);return this;}
        @Override public VertexConsumer normal(float x,float y,float z){if(to!=null)to.normal(x,y,z);return this;}
        @Override public void next(){if(to!=null)to.next();}
        @Override public void fixedColor(int r,int g,int b,int a){if(to!=null)to.fixedColor(Math.round(r*left),Math.round(g*left),Math.round(b*left),a);}
        @Override public void unfixColor(){if(to!=null)to.unfixColor();}
        @Override public void vertex(float x,float y,float z,float r,float g,float b,float a,float u,float v,int overlay,int light,float nx,float ny,float nz){
            if(to==null)return;float k=light==LightmapTextureManager.MAX_LIGHT_COORDINATE?1:left;
            to.vertex(x,y,z,r*k,g*k,b*k,a,u,v,overlay,light,nx,ny,nz);
        }
    }
}
