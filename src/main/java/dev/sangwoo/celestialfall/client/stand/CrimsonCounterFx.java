package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.EffectMesh;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import dev.sangwoo.celestialfall.client.stand.CrimsonCounter.Counter;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import dev.sangwoo.celestialfall.client.vfx.FxSolids;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import dev.sangwoo.celestialfall.client.vfx.FxToss;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.CrimsonCounter.*;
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
 * <li>its hand comes down with a smear of its light after it along the very way it goes; it lands: a burst, squares and
 * sparks thrown down and on, its impact frame for a frame or two; and as they meet the ground a square front runs out over it
 * from under them and dust and squares are thrown up all along them;
 * <li>no blow: the square on the ground breaks and lies there in pieces, and what burned on the brow falls from it.
 * </ul>
 * All of it is a function of its clock. Should the textured effects not be drawable, plain bursts are drawn instead.
 */
final class CrimsonCounterFx {
    private CrimsonCounterFx(){}
    /** Half the square on the ground as it opens and as the time has run out (blocks), and how long it takes to open (seconds). */
    static final double WIDE=1.55,NARROW=.62;static final float OPENS=.09f;
    /** Half of the bursts (blocks; the strong punch's is about 1) and how large their squares and sparks are of the punch's: the blow caught; its hand coming down. */
    static final double CAUGHT_HALF=.72,CAUGHT_SIZE=.72,CHOP_HALF=1,CHOP_SIZE=.92;
    static final int DRAWN_IN=14,LOOSE=14,THROWN_BACK=11,CHOP_FLUNG=15,CHOP_SPARKS=15,GROUND_FLUNG=12,PIECES=16;
    /** How long after it failed all of it is gone (seconds). */
    static final float BROKEN=.7f;
    /** The camera nearer its user's brow than this sees none of what is on it (their own eyes: blocks). */
    private static final double OWN_EYES=.75;

    private record Shown(Counter c,PlayerEntity user,float t,Vec3d feet,Vec3d brow,Vec3d look,boolean eyes){
        /** Seconds since the blow was caught, since time jumped, since its hand came down, since it was over (each less than 0: not yet). */
        float caught(){return c.caught()?t-c.caughtAt:-1;}
        float jumped(){return c.jumped()?t-c.jumpAt:-1;}
        float struck(){return c.struck()?t-c.struckAt:-1;}
        float over(){return c.over()?t-c.overAt:-1;}
    }
    private static final List<Shown> FRAME=new ArrayList<>();

    /** Gathers this frame's (within FAR blocks of the camera); returns whether any show. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        FRAME.clear();if(mc.world==null)return false;
        float delta=Math.max(0,Math.min(1,tickDelta));
        for(var entry:CrimsonCounter.all().entrySet()){
            var c=entry.getValue();float t=c.age(delta);
            if(t<0||c.struck()&&t>c.struckAt+FALL+1.2f||c.over()&&!c.struck()&&t>c.overAt+1.2f)continue;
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
            if(s.jumped()>=0)left(m,s);
            swing(m,s);
            if(s.struck()>=0)struck(m,s);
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
    /** Where the blow would have met them: a burst before their chest, a square thrown open there, squares flung back the way it came. */
    private static void caught(FxTex.Mesh m,Shown s){
        float since=s.caught();if(since>=SQUARES)return;
        Vec3d go=toward(s),feet=s.c.jumped()?s.c.from:s.feet,at=feet.add(go.multiply(.62)).add(0,1.22,0);int seed=s.c.seed+811;
        if(m.camera().squaredDistanceTo(at)<.5)return;
        burst(m,at,go,since,CAUGHT_HALF,CAUGHT_SIZE,seed);
        flung(m,at,go,since,THROWN_BACK,CAUGHT_SIZE,feet.y+.03,seed+61);
        sparks(m,at,go,since,8,.7,feet.y+.03,seed+91);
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

    /** What its hand leaves behind it as it comes down, worn away from its tail once it is down (CrimsonHeavyFx.swing). */
    private static void swing(FxTex.Mesh m,Shown s){
        var c=s.c;if(s.jumped()<0||c.letBe()||s.struck()>CrimsonHeavyFx.WEARS)return;
        var way=CrimsonCounter.swing(c,s.t);if(way==null)return;
        float since=s.struck();
        CrimsonHeavyFx.swing(m,way,.95f,since<0?0:Ease.smooth(since,.03f,CrimsonHeavyFx.WEARS),CrimsonHeavyFx.SMEAR*1.12*c.scale,c.seed+3);
    }
    /** Its hand lands on the nape of their neck; then they meet the ground. */
    private static void struck(FxTex.Mesh m,Shown s){
        var c=s.c;float since=s.struck();if(since>=FALL+1.2f)return;
        Vec3d at=nape(c),go=way(c);int seed=c.seed+1031;double floor=c.spot.y+.03;
        if(since<SQUARES){
            burst(m,at,go,since,CHOP_HALF,CHOP_SIZE,seed);
            flung(m,at,go,since,CHOP_FLUNG,CHOP_SIZE,floor,seed+44);
            sparks(m,at.add(go.multiply(.1)),go,since,CHOP_SPARKS,CHOP_SIZE,floor,seed+74);
        }
        float down=since-FALL;if(down<0||!Float.isNaN(c.raisedAt)&&c.raisedAt<c.struckAt+FALL)return;
        // all along them: under their chest, and up past their head
        Vec3d f=Vec3d.fromPolar(0,c.yaw),side=right(f),chest=c.spot.add(f.multiply(c.height*.6-c.slide));
        floor(m,chest,down,1.15,seed+174);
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
            float since=s.struck();if(since<0||since>=.8f)continue;
            f.light(nape(c).add(0,.3,0),0xff5a66,7.5f,2.2f*FxLib.kick(since,0,.14f));
            if(since>=FALL)f.light(c.spot.add(Vec3d.fromPolar(0,c.yaw).multiply(c.height*.6-c.slide)).add(0,.5,0),0xff4a5e,5,.9f*FxLib.kick(since,FALL,.12f));
            float near=(float)Math.max(0,1-nape(c).distanceTo(camera)/24)*Ease.smooth(since,-.01f,.02f)*(1-Ease.smooth(since,.07f,.11f));
            if(near>0)f.impact(near,0,LOOK);
        }
    }
    /** For the checks: how many of these show this frame. */
    static int showing(){return FRAME.size();}
}
