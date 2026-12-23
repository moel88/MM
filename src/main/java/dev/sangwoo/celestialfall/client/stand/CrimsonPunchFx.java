package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.EffectMesh;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import dev.sangwoo.celestialfall.client.vfx.FxMeshes;
import dev.sangwoo.celestialfall.client.vfx.FxSolids;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Book;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Paint;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Palette;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import dev.sangwoo.celestialfall.client.vfx.FxToss;
import dev.sangwoo.celestialfall.stand.KingCrimsonPunch;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.HeavyPunchFx.G;
import static dev.sangwoo.celestialfall.client.stand.HeavyPunchFx.RING_B_FRONT;
import static dev.sangwoo.celestialfall.client.stand.HeavyPunchFx.RING_FRONT;
import static dev.sangwoo.celestialfall.client.stand.HeavyPunchFx.RING_SOFT_FRONT;
import static dev.sangwoo.celestialfall.client.stand.HeavyPunchFx.SIZE;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.right;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.up;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.way;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.GUARD_BLUE;

/**
 * The light of King Crimson's R (2.235.0): tapped, its strong punch right through a belly; held, what it does in the time it
 * erased. The textured effects (FxTex), about as large as the other stands' strong punches, in its own colour (the deep
 * crimson of its aura, blended under its light so that it is that red against a bright sky too, never white) and with its
 * own sign: the squares its aura is made of, pieces of the time it erases, each flat and turning in the world, that crumble
 * away in small squares; and a square of four strokes thrown open where the others have only a ring.
 * <ul>
 * <li>PUNCH, winding up: squares drawn in out of the air to its fist, a swirl, rings of air closing in on it, a glint as it
 * is wound up hard;
 * <li>as it goes: a ring of air thrown open behind it, a smear of light after its fist and streaks of air past it;
 * <li>as it goes through them: a burst where it went in, a flash, lines of speed, a square of light and a ring thrown open
 * round the blow, the air blasted on out of their back, squares and sparks flung out both ways, dust and a ring over the
 * floor under them, a smear after them as they fly off its arm; and the blood ({@link CrimsonBloodFx#spray}): most of it out
 * of their back along the blow, some of it back out of where it went in, more as they come off its arm;
 * <li>on a guard: the guard's blue, smaller, and no blood; with no one there: a small burst in the air;
 * <li>ERASE, until time jumps: squares come loose from the ground round the two of them and rise; where its stand and its
 * user stood they burst away as time jumps;
 * <li>its arm through them from behind: a burst, a square and a ring where its fist comes out of their belly, and blood on
 * ahead; less of it as it drives it further in; a smear back after its fist as it tears it out, and blood both ways.
 * </ul>
 * No impact frame: the screen is only shaken ({@link CrimsonPunch#shake}, {@link CrimsonErase#shake}). Every one is a
 * function of the skill's own clock. Should the textured effects not be drawable, a plain burst is drawn instead.
 */
final class CrimsonPunchFx {
    private CrimsonPunchFx(){}
    /** Seconds: how long a blow's burst plays, its squares and its sparks fly. */
    static final float BURST=.42f,SQUARES=.95f,SPARKS=.85f;
    /** Half a burst (blocks): the punch's (nine tenths of Star Platinum's, as Stone Free's), one on a guard, in the air, where its arm comes out of a belly, and as it is driven further in. */
    static final double BURST_HALF=HeavyPunchFx.BURST_HALF*.9,GUARD_HALF=BURST_HALF*.5,AIR=.8,STAB_HALF=BURST_HALF*.72,DEEPER_HALF=BURST_HALF*.42;
    /** How far before and behind the middle of their body it goes in and comes out (blocks). */
    static final double IN=.24;
    static final int DRAWN_IN=16,FLUNG=20,SPARK_COUNT=18,GUARD_SPARKS=10,RISING=18;
    static final double FAR=96;

    static Paint light(float alpha,float heat){return Paint.light(Palette.CRIMSON,alpha,heat);}
    /** Its red blended, not light: what is seen of a piece against a bright sky, where light alone is lost. */
    static Paint matter(float alpha){return Paint.matte(Palette.CRIMSON,alpha);}
    static Paint ink(float alpha){return Paint.ink(Palette.CRIMSON,alpha);}
    static Paint flow(float heat){return Paint.flow(Palette.CRIMSON,1,heat);}
    static Paint guard(float alpha,float heat){return Paint.light(GUARD_BLUE,alpha,heat);}

    record Shown(UUID user,CrimsonPunch.Punch p,float t,double scale){
        int seed(){return p.seed;}
        /** The way it strikes. */
        Vec3d go(){return way(p.pin!=null||p.last!=null?p.pinYaw:p.yaw);}
        /** Whether its stand was drawn this frame (its fist and its shoulder are this frame's). */
        boolean arm(){return CrimsonPunch.drawn(p);}
        /** Seconds since its blow landed (negative: not yet, or never). */
        float since(){return p.landed()&&(Float.isNaN(p.stopped)||p.stopped>=p.landedAt)?t-p.landedAt:-1;}
        /** Whether its blow met someone (struck them, or a guard took it). */
        boolean met(){return p.struck>=0&&(p.hit()||p.guarded());}
    }
    /** R held: its clock, seconds since the jump (NaN: not yet). */
    record Held(UUID user,CrimsonErase.Erase e,float t,float u,Vec3d feet){
        Vec3d go(){return way(e.yaw);}
        /** The middle of whom it holds, where its arm goes through them, {@code u} seconds after the jump. */
        Vec3d middle(float u){return CrimsonErase.place(e,u).add(0,CrimsonPunch.belly(e.height),0);}
    }
    private static final List<Shown> FRAME=new ArrayList<>();
    private static final List<Held> HELD=new ArrayList<>();
    private static float delta;private static boolean blood;

    /** Gathers this frame's (within 96 blocks of the camera) and throws the blood of what has come to pass; returns whether any show. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        FRAME.clear();HELD.clear();delta=Math.max(0,Math.min(1,tickDelta));blood=false;
        if(mc.world==null)return false;
        for(var entry:CrimsonPunch.all().entrySet()){
            var p=entry.getValue();float t=p.age(delta);if(t<0||t>p.end()+1.2f)continue;
            var user=mc.world.getPlayerByUuid(entry.getKey());
            if(user==null||user.getPos().squaredDistanceTo(camera)>FAR*FAR)continue;
            var body=CrimsonPresence.body(entry.getKey());
            var s=new Shown(entry.getKey(),p,t,body==null?1:body.scale());FRAME.add(s);bleed(mc,s);
        }
        for(var entry:CrimsonErase.all().entrySet()){
            var e=entry.getValue();float t=e.age(delta),u=e.since(delta);
            if(e.undone()||t<0||!Float.isNaN(u)&&u>CrimsonMoves.REST+1.4f)continue;
            var user=mc.world.getPlayerByUuid(entry.getKey());
            Vec3d feet=user==null?e.from:user.getLerpedPos(delta);
            if((e.jumped()?e.spot:feet).squaredDistanceTo(camera)>FAR*FAR)continue;
            var h=new Held(entry.getKey(),e,t,u,feet);HELD.add(h);bleed(mc,h);
        }
        blood=CrimsonBloodFx.prepare(mc,delta,camera);
        return !FRAME.isEmpty()||!HELD.isEmpty()||blood;
    }
    private static double born(float since){return StandRush.ticks+delta-since*20;}
    /** The punch's blood, each part of it thrown once as its moment has come. */
    private static void bleed(MinecraftClient mc,Shown s){
        var p=s.p;float since=s.since();if(since<0||p.hitAt==null||p.did!=KingCrimsonPunch.STRUCK)return;
        Vec3d go=s.go();
        if((p.thrown&1)==0){
            p.thrown|=1;
            CrimsonBloodFx.spray(mc,born(since),p.hitAt.add(go.multiply(IN)),go,.95,26,3.2,10,.42,p.seed+301);
            CrimsonBloodFx.spray(mc,born(since),p.hitAt.subtract(go.multiply(IN)),go.multiply(-1),.5,9,1.4,4.2,.8,p.seed+401);
        }
        float off=CrimsonMoves.LEAVES-CrimsonMoves.MEETS;
        if((p.thrown&2)==0&&since>=off&&p.fist!=null){
            // they come off its arm: off its fist and after them
            p.thrown|=2;CrimsonBloodFx.spray(mc,born(since-off),p.fist,go,.42,11,1.5,6,.5,p.seed+501);
        }
        float torn=CrimsonMoves.TORN-CrimsonMoves.MEETS-.05f;
        if((p.thrown&4)==0&&since>=torn&&p.fist!=null&&Float.isNaN(p.stopped)){
            // and off its arm as it is torn back
            p.thrown|=4;CrimsonBloodFx.spray(mc,born(since-torn),p.fist,go.multiply(-.75).add(0,.6,0).normalize(),0,8,1.8,5,.5,p.seed+601);
        }
    }
    /** The hold's: as its arm goes through them, as it drives it further in, as it tears it out. */
    private static void bleed(MinecraftClient mc,Held h){
        var e=h.e;if(Float.isNaN(h.u)||Float.isNaN(e.stabbedAt))return;
        Vec3d go=h.go();
        if((e.thrown&1)==0&&h.u>=e.stabbedAt){
            e.thrown|=1;Vec3d c=h.middle(e.stabbedAt);
            CrimsonBloodFx.spray(mc,born(h.u-e.stabbedAt),c.add(go.multiply(IN+.12)),go,.9,24,2.6,8.5,.5,e.seed+301);
            CrimsonBloodFx.spray(mc,born(h.u-e.stabbedAt),c.subtract(go.multiply(IN)),go.multiply(-1),.35,7,1,3,.8,e.seed+401);
        }
        float deep=CrimsonMoves.DEEPER;
        if((e.thrown&2)==0&&h.u>=deep&&(Float.isNaN(e.tornAt)||e.tornAt>deep)){
            e.thrown|=2;CrimsonBloodFx.spray(mc,born(h.u-deep),h.middle(deep).add(go.multiply(IN+.1)),go,.62,15,1.8,6,.55,e.seed+501);
        }
        if((e.thrown&4)==0&&!Float.isNaN(e.tornAt)&&h.u>=e.tornAt){
            e.thrown|=4;Vec3d c=h.middle(e.tornAt);
            CrimsonBloodFx.spray(mc,born(h.u-e.tornAt),c.subtract(go.multiply(IN)),go.multiply(-1),.75,20,2.2,7,.5,e.seed+601);
            CrimsonBloodFx.spray(mc,born(h.u-e.tornAt),c.add(go.multiply(IN)),go,.45,9,1.2,3.8,.7,e.seed+701);
        }
    }

    // ───────────────────────────── the passes ─────────────────────────────

    static void tex(FxTex.Mesh m){
        if(blood)CrimsonBloodFx.tex(m);
        for(var s:FRAME){
            if(s.arm()){charge(m,s);goes(m,s);}
            float since=s.since();if(since<0||s.p.hitAt==null)continue;
            Vec3d go=s.go();
            if(!s.met()){if(s.p.struck<0)air(m,s,since);continue;}
            if(s.p.guarded()){guarded(m,s.p.hitAt.subtract(go.multiply(IN)),go,since,s.seed()+17);continue;}
            burst(m,s.p.hitAt.subtract(go.multiply(IN)),go,since,BURST_HALF,1,s.seed()+17);
            blast(m,s.p.hitAt.add(go.multiply(IN)),go,since,4.4,s.seed()+31);
            double floor=(s.p.struckFeet==null?s.p.hitAt.y-1:s.p.struckFeet.y)+.03;
            flung(m,s.p.hitAt,go,since,FLUNG,1,floor,s.seed()+61);
            sparks(m,s.p.hitAt.add(go.multiply(IN)),go,since,SPARK_COUNT,1,floor,s.seed()+91);
            if(s.p.struckFeet!=null)floor(m,s.p.struckFeet,since,1,s.seed()+191);
            carried(m,s,since);
        }
        for(var h:HELD){
            loose(m,h);
            if(Float.isNaN(h.u))continue;
            left(m,h);
            var e=h.e;if(Float.isNaN(e.stabbedAt))continue;
            Vec3d go=h.go();float stabbed=h.u-e.stabbedAt;double floor=e.spot.y+.03;
            if(stabbed>=0&&stabbed<1.1f){
                Vec3d c=h.middle(e.stabbedAt);
                burst(m,c.add(go.multiply(IN+.1)),go,stabbed,STAB_HALF,.8,e.seed+17);
                blast(m,c.add(go.multiply(IN+.1)),go,stabbed,3.2,e.seed+31);
                flung(m,c,go,stabbed,FLUNG*2/3,.85,floor,e.seed+61);
                sparks(m,c.add(go.multiply(IN)),go,stabbed,SPARK_COUNT*2/3,.85,floor,e.seed+91);
                floor(m,e.spot,stabbed,.8,e.seed+191);
            }
            float deeper=h.u-CrimsonMoves.DEEPER;
            if(deeper>=0&&deeper<1&&(Float.isNaN(e.tornAt)||e.tornAt>CrimsonMoves.DEEPER)){
                Vec3d c=h.middle(CrimsonMoves.DEEPER);
                burst(m,c.add(go.multiply(IN+.1)),go,deeper,DEEPER_HALF,.55,e.seed+217);
                flung(m,c,go,deeper,6,.7,floor,e.seed+261);
            }
            if(!Float.isNaN(e.tornAt)){
                float torn=h.u-e.tornAt;
                if(torn>=0&&torn<1){
                    Vec3d c=h.middle(e.tornAt),back=go.multiply(-1);
                    burst(m,c.add(back.multiply(IN)),back,torn,STAB_HALF*.8,.65,e.seed+417);
                    flung(m,c,back,torn,FLUNG/2,.8,floor,e.seed+461);
                    if(CrimsonErase.drawn(e))smear(m,c.add(go.multiply(.3)),e.fist,torn<.1f?1:1-Ease.smooth(torn,.1f,.13f),Ease.smooth(torn,.03f,.2f),.34,e.seed+421);
                }
            }
        }
    }

    // ───────────────────────────── a square of the time that is gone ─────────────────────────────

    /** A square piece {@code half} wide each way at {@code at}, flat in the world on a plane of its own (by its seed) that has turned {@code turn} radians, worn away by {@code wear}. */
    static void square(FxTex.Mesh m,Vec3d at,double half,double turn,float alpha,float heat,float wear,int seed){
        if(alpha<=.004f||half<.004||wear>=1)return;
        double z=Ease.hash(seed+1)*2-1,az=Ease.hash(seed+2)*Math.PI*2,r=Math.sqrt(1-z*z);
        Vec3d axis=new Vec3d(r*Math.cos(az),z,r*Math.sin(az)),first=axis.crossProduct(Math.abs(z)<.9?new Vec3d(0,1,0):new Vec3d(1,0,0)).normalize();
        // (turning about an axis that lies in it: it flashes its face and its edge by turns)
        Vec3d u=first,v=StandPunchFx.turn(axis,first,turn);
        m.plane(at,u.multiply(half),v.multiply(half),Shape.PIECE,matter(.95f*alpha).worn(wear,.12f).seed(seed));
        m.plane(at,u.multiply(half),v.multiply(half),Shape.PIECE,light(.6f*alpha,heat).worn(wear,.12f).seed(seed));
    }
    /** A square thrown open round {@code c}, square to the plane of {@code side} and {@code upv}, each of its four strokes run a little past its corners, turned {@code turn} radians. */
    static void frame(FxTex.Mesh m,Vec3d c,Vec3d side,Vec3d upv,double half,double turn,double width,float alpha,float heat,float wear,int seed){
        if(alpha<=.004f||wear>=1)return;
        double cos=Math.cos(turn),sin=Math.sin(turn);
        Vec3d a=side.multiply(cos).add(upv.multiply(sin)),b=upv.multiply(cos).subtract(side.multiply(sin));
        for(int k=0;k<4;k++){
            Vec3d out=k%2==0?a:b,along=k%2==0?b:a;if(k>1)out=out.multiply(-1);if(k==1||k==2)along=along.multiply(-1);
            Vec3d mid=c.add(out.multiply(half)),reach=along.multiply(half*1.22);
            m.stretch(mid.subtract(reach),mid.add(reach),out,width*1.35,Shape.SMEAR_B,matter(.8f*alpha).worn(wear,.2f).seed(seed+k));
            m.stretch(mid.subtract(reach),mid.add(reach),out,width,Shape.SMEAR_B,light(alpha,heat).worn(wear,.2f).seed(seed+k));
        }
    }

    // ───────────────────────────── the punch ─────────────────────────────

    /** While it winds up: squares drawn in out of the air to its fist, light swirled round it, rings of air closing on it. */
    static void charge(FxTex.Mesh m,Shown s){
        var p=s.p;float t=s.t,go=CrimsonMoves.GOES;if(t>=go+.04f)return;
        float a=Ease.smooth(t,.04f,.16f)*(1-Ease.smooth(t,go-.01f,go+.03f));
        if(!Float.isNaN(p.stopped))a*=1-Ease.smooth(t,p.stopped,p.stopped+.1f);
        if(a<=.004f)return;
        Vec3d at=p.fist,way=s.go(),side=right(way),upv=up(way,side);double sc=s.scale;int seed=s.seed();
        float build=Ease.smooth(t,.05f,go-.04f),pulse=.5f+.5f*(float)Math.sin(t*43);
        double swirl=(1.12-.5*build+.03*pulse)*sc;
        m.sprite(at,swirl,-t*2,Book.SWIRL,(t-.04f)*2.3f,matter(.6f*a).seed(seed+61));
        m.sprite(at,swirl,-t*2,Book.SWIRL,(t-.04f)*2.3f,light(.65f*a,1.05f+.25f*build).seed(seed+61));
        m.sprite(at,(.42+.32*build+.05*pulse)*sc,0,Shape.GLOW,light(.4f*a,1.05f));
        m.sprite(at,(.22+.36*build+.06*pulse)*sc,t*1.3,Shape.FLARE,light(.8f*a,1.35f).seed(seed));
        for(int k=0;k<3;k++){
            float u=(t-.05f-.105f*k)/.24f;if(u<0||u>=1)continue;
            double R=(1.5-1.3*Ease.out(u,0,1))*sc/RING_FRONT;float ra=a*(float)Math.sin(Math.PI*u);
            m.plane(at,side.multiply(R),upv.multiply(R),Shape.RING,matter(.5f*ra).worn(.25f*(1-u),.18f).seed(seed+k*9+31));
            m.plane(at,side.multiply(R),upv.multiply(R),Shape.RING,light(.6f*ra,1.15f).worn(.25f*(1-u),.18f).seed(seed+k*9+31));
        }
        for(int k=0;k<DRAWN_IN;k++){
            int sd=seed+k*29+101;float life=.2f+.08f*(float)Ease.hash(sd+1),born=.02f+(go-.05f-life)*(k+(float)Ease.hash(sd+2)*.8f)/DRAWN_IN,u=(t-born)/life;if(u<0||u>=1)continue;
            // (in along a bent way, faster as it nears, smaller, gone into it)
            double az=Ease.hash(sd+3)*Math.PI*2+u*1.3,el=(Ease.hash(sd+4)-.45)*2.1,r=((1.1+.9*Ease.hash(sd+5))*(1-u*u)+.06)*sc;
            Vec3d d=new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
            square(m,at.add(d.multiply(r)),(.05+.075*Ease.hash(sd+6))*(1-.55*u)*sc,Ease.hash(sd+7)*6+t*(5+5*Ease.hash(sd+8)),a*Ease.smooth(u,0,.2f)*(1-Ease.smooth(u,.88f,1)),1.15f+.5f*u,0,sd);
        }
        float hard=FxLib.kick(t,go-.07f,.05f)*a;
        if(hard>.01f){m.sprite(at,.78*sc,.4,Shape.FLARE_B,light(hard,1.8f).seed(seed+7));m.sprite(at,.6*sc,0,Shape.GLOW,light(.45f*hard,1.2f));}
    }
    /** As it goes: a ring of air thrown open where its fist was wound up, a smear of light after its fist and streaks of air past it, worn away from their tails once it has landed. */
    static void goes(FxTex.Mesh m,Shown s){
        var p=s.p;float t=s.t,from=CrimsonMoves.GOES+.015f,meets=CrimsonMoves.MEETS;if(t<from||t>meets+.24f||!Float.isNaN(p.stopped)&&p.stopped<from)return;
        Vec3d way=s.go(),side=right(way),upv=up(way,side);double sc=s.scale;int seed=s.seed();
        float gone=Float.isNaN(p.stopped)?1:1-Ease.smooth(t,p.stopped,p.stopped+.06f);
        // how far it has come, no more than what it has come by
        double far=Math.min(2.5,.25+3.1*Ease.unit(t,from,meets))*sc;
        Vec3d tail=p.fist.subtract(way.multiply(far)),head=p.fist.add(way.multiply(.12));
        float a=Ease.smooth(t,from,from+.035f)*gone,wear=Ease.smooth(t,meets,meets+.18f);
        smear(m,tail,head,a,wear,.4*sc,seed+3);
        for(int k=0;k<7;k++){
            double ang=k*Math.PI*2/7+Ease.hash(seed+k*13)*.6,rad=(.24+.24*Ease.hash(seed+k*17))*sc;
            Vec3d off=side.multiply(Math.cos(ang)*rad).add(upv.multiply(Math.sin(ang)*rad));
            m.stretch(tail.add(off).add(way.multiply(far*.25*Ease.hash(seed+k*19))),head.add(off),.036*sc,k%2==0?Shape.STREAK:Shape.STREAK_B,light(.55f*a,1.25f).worn(wear,.2f).seed(seed+k*5));
        }
        float u=(t-from)/.26f;
        if(u>=0&&u<1){
            Vec3d c=p.fist.subtract(way.multiply(Math.min(far,1.1*sc)));double R=(.14+.95*Ease.out(u,0,.7f))*sc/RING_FRONT;float w=Ease.smooth(u,.25f,1);
            m.plane(c,side.multiply(R),upv.multiply(R),Shape.RING,matter(.55f*gone).worn(w,.18f).seed(seed+33));
            m.plane(c,side.multiply(R),upv.multiply(R),Shape.RING,light(.75f*gone,1.15f).worn(w,.18f).seed(seed+33));
        }
    }
    /** A smear of its light from {@code tail} to {@code head}, inked round its edge, a hot core in it. */
    static void smear(FxTex.Mesh m,Vec3d tail,Vec3d head,float a,float wear,double half,int seed){
        if(a<=.004f||wear>=1||tail.squaredDistanceTo(head)<.01)return;
        m.stretch(tail,head,half*1.06,Shape.SMEAR,ink(.5f*a).worn(wear,.25f).seed(seed));
        m.stretch(tail,head,half,Shape.SMEAR,matter(.7f*a).worn(wear,.25f).seed(seed));
        m.stretch(tail,head,half,Shape.SMEAR,light(.75f*a,1.15f).worn(wear,.25f).seed(seed));
        m.stretch(tail.lerp(head,.45),head,half*.48,Shape.SMEAR_B,light(.7f*a,1.5f).worn(wear,.25f).seed(seed+1));
    }

    // ───────────────────────────── the blow ─────────────────────────────

    /** Where its arm goes through someone: the burst (its red under its light) and a hot one in it, the flash, lines of speed, the square and the ring thrown open round the blow's line. {@code size}: of the punch's own. */
    static void burst(FxTex.Mesh m,Vec3d at,Vec3d go,float since,double half,double size,int seed){
        if(since<0||since>=BURST+.05f)return;
        Vec3d side=right(go),upv=up(go,side);float on=Ease.smooth(since,0,.012f);double turn=Ease.hash(seed)*Math.PI*2;
        float life=since/BURST,gone=1-Ease.smooth(since,BURST-.04f,BURST+.02f);
        if(life<1){
            m.sprite(at,half,turn,Book.BURST,life,matter(.92f*on*gone).seed(seed));
            m.sprite(at,half,turn,Book.BURST,life,light(.72f*on*gone,1.1f).seed(seed));
        }
        float inner=(since-.03f)/.28f;
        if(inner>=0&&inner<1)m.sprite(at,half*.5,turn+1.3,Book.BURST,inner,light(.7f*on,1.3f).seed(seed+1));
        float k=FxLib.kick(since,0,.065f);
        m.sprite(at,1.4*G*size,0,Shape.GLOW,light(.5f*k,1.2f));
        m.sprite(at,1.1*G*size,turn*.3,Shape.FLARE,light(k,1.7f).seed(seed+2));
        m.sprite(at,.7*G*size,turn*.3+.78,Shape.FLARE_B,light(k,1.8f).seed(seed+4));
        m.sprite(at,2.1*G*size,turn*.7,Shape.RING_LINES,light(.65f*FxLib.kick(since,0,.1f),1.25f).worn(Ease.smooth(since,.03f,.17f),.2f).seed(seed+3));
        // the square: thrown open at once, turning a little as it goes, breaking up; a second one after it, less far, turned the other way
        double lean=(Ease.hash(seed+9)-.5)*.5;
        for(int n=0;n<2;n++){
            float v=since-.05f*n;if(v<0||v>=.3f)continue;
            double R=(.18+(n==0?1.02:.62)*SIZE*Ease.out(v,0,.17f))*size;
            frame(m,at.add(go.multiply(.1+.22*n)),side,upv,R,(n==0?.2:-.32)*(1+.6*Ease.out(v,0,.3f))+lean,(n==0?.15:.1)*size,(n==0?.95f:.7f)*Ease.smooth(v,0,.012f),n==0?1.25f:1.45f,Ease.smooth(v,.06f,.28f),seed+11+n*7);
        }
        if(since<.26f){
            double r1=(.3+1.15*SIZE*Ease.out(since,0,.2f))*size,r0=r1*.8;
            FxMeshes.ring(m,at.add(go.multiply(.2)),side,upv,r0,r1,since*7f,3,.4f*on*(1-Ease.smooth(since,.1f,.26f)),flow(.95f).worn(Ease.smooth(since,.06f,.25f),.2f).seed(seed+81),48);
        }
    }
    /** The air blasted on out of the far side of them: a cone of it, streaks shot out along the blow, a ring of pressure running on. */
    static void blast(FxTex.Mesh m,Vec3d at,Vec3d go,float since,double length,int seed){
        float a=Ease.smooth(since,0,.012f)*(1-Ease.smooth(since,.08f,.3f));if(a<=0)return;
        Vec3d side=right(go),upv=up(go,side);float grow=Ease.out(since,0,.12f),wear=Ease.smooth(since,.1f,.3f);double l=Math.max(.05,length*grow);
        FxMeshes.cone(m,at,go,l,.12,.12+l*.22,since*9f,.6f*a,flow(1.05f).worn(wear,.2f).seed(seed+1),18,30);
        for(int k=0;k<9;k++){
            double ang=Ease.hash(k*5+seed+31)*Math.PI*2,spread=.06+.32*Ease.hash(k*7+seed+37),reach=length*(.45+.55*Ease.hash(k*11+seed+41))*grow;
            Vec3d d=go.add(side.multiply(Math.cos(ang)*spread)).add(upv.multiply(Math.sin(ang)*spread)).normalize();
            Vec3d q0=at.add(d.multiply(.1+reach*.4)),q1=at.add(d.multiply(.1+reach));
            m.stretch(q0,q1,.15,Shape.STREAK,matter(.55f*a).worn(wear,.2f).seed(seed+k*3+1));
            m.stretch(q0,q1,.13,k%4==0?Shape.STREAK_B:Shape.STREAK,light(.65f*a,k%3==0?1.45f:1.2f).worn(wear,.2f).seed(seed+k*3+1));
        }
        float ur=since/.2f;
        if(ur<1){double R=(.3+.7*ur)*SIZE*.75/RING_SOFT_FRONT;m.plane(at.add(go.multiply(.2+length*.85*Ease.out(since,0,.2f))),side.multiply(R),upv.multiply(R),Shape.RING_SOFT,light(.6f*(1-ur),1.05f).seed(seed+9));}
    }
    /** Squares flung out of the blow, most of them on along it, some back: slowed by the air, falling, turning over and over, crumbling before they lie. */
    static void flung(FxTex.Mesh m,Vec3d at,Vec3d go,float since,int n,double size,double floor,int seed){
        if(since<0||since>=SQUARES)return;
        Vec3d side=right(go),upv=up(go,side);
        for(int k=0;k<n;k++){
            int sd=seed+k*31;float life=.5f+.45f*(float)Ease.hash(sd);if(since>=life)continue;float u=since/life;
            boolean on=k%3!=0;double ang=Ease.hash(sd+1)*Math.PI*2,spread=.35+.95*Ease.hash(sd+2);
            Vec3d way=go.multiply(on?1:-1),d=way.add(side.multiply(Math.cos(ang)*spread)).add(upv.multiply(Math.sin(ang)*spread*.85+.28)).normalize();
            var toss=FxToss.over(at.add(way.multiply(IN)).add(d.multiply(.12)),d.multiply((2.6+5.4*Ease.hash(sd+3))*size),2.6,8.5,floor+.08,.34,.6);
            double[] q=toss.at(since);
            square(m,new Vec3d(q[0],q[1],q[2]),(.07+.12*Math.pow(Ease.hash(sd+4),1.5))*size,Ease.hash(sd+5)*6+turned(since,8+11*Ease.hash(sd+6)),Ease.smooth(since,0,.02f),1.45f-.55f*u,Ease.smooth(u,.38f,1),sd);
        }
    }
    /** How far (radians) one flung turning {@code speed} radians a second has turned after {@code t} seconds, the air slowing it. */
    static double turned(float t,double speed){return speed*(1-Math.exp(-1.6*t))/1.6;}
    /** Sparks out of the blow: thrown on along it and aside, slowed, falling, bouncing on their floor. */
    static void sparks(FxTex.Mesh m,Vec3d at,Vec3d go,float since,int n,double size,double floor,int seed){
        if(since<0||since>=SPARKS||!m.light())return;
        Vec3d side=right(go),upv=up(go,side);float on=Ease.smooth(since,0,.01f);
        for(int k=0;k<n;k++){
            int sd=seed+k*17;float life=.4f+.4f*(float)Ease.hash(sd+51);if(since>=life)continue;
            double az=(Ease.hash(sd+53)-.5)*2.5,el=(Ease.hash(sd+57)-.32)*1.5,speed=(3+5*Ease.hash(sd+59))*SIZE*.5*size;
            Vec3d d=go.multiply(Math.cos(el)*Math.cos(az)).add(side.multiply(Math.cos(el)*Math.sin(az))).add(upv.multiply(Math.sin(el))).normalize();
            HeavyPunchFx.spark(m,FxToss.over(at,d.multiply(speed),3.0,17,floor,.36,.6),since,life,Palette.CRIMSON,on,sd,.055);
        }
    }
    /** Their floor as the blow lands: a ring of pressure run out over it under them, a square with it, and dust thrown up round their feet. Only where there is floor close under them. */
    static void floor(FxTex.Mesh m,Vec3d struckFeet,float since,double size,int seed){
        if(since<0||since>=1f)return;
        var world=MinecraftClient.getInstance().world;if(world==null)return;
        double ground=FxSolids.groundY(world,struckFeet.add(0,.3,0));if(struckFeet.y-ground>1.2||ground>struckFeet.y+.6)return;
        Vec3d feet=new Vec3d(struckFeet.x,ground,struckFeet.z);float ur=since/.34f;
        if(ur<1&&m.light()){
            double R=(.4+2*Ease.out(since,0,.3f))*size/RING_SOFT_FRONT;
            m.plane(feet.add(0,.05,0),new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_SOFT,light(.45f*Ease.smooth(since,0,.02f)*(1-ur),1.05f).seed(seed));
        }
        if(m.light())return;
        List<Vec3d> at=new ArrayList<>();List<float[]> cells=new ArrayList<>();
        FxLib.dustRing(feet,since,0,.25,1.5*size,6,.42*size,at,cells,seed+5);
        float day=(float)(.3+.7*Math.max(0,Math.min(1,(world.getSkyBrightness(delta)-.2)/.8)));
        int tint=Math.round(246*day)<<16|Math.round(226*day)<<8|Math.round(222*day);float flash=FxLib.kick(since,0,.16f);
        for(int i=0;i<at.size();i++){
            float[] c=cells.get(i);float u=c[3];double half=c[0]/(.3+.35*Ease.out(u,0,.5f))*.82;
            HeavyPunchFx.puff(m,at.get(i).add(0,half*.3-.15,0),half,.7f*Ease.smooth(u,0,.05f)*(1-Ease.smooth(u,.6f,1)),Math.min(1,u*1.2f),(int)c[4],tint,1+.45f*flash,Palette.DUST);
        }
    }
    /** Whom it struck as they fly off its arm: a smear of its light after them, a moment long. */
    static void carried(FxTex.Mesh m,Shown s,float since){
        if(since>=.6f)return;
        var world=MinecraftClient.getInstance().world;if(world==null||!(world.getEntityById(s.p.struck) instanceof LivingEntity e))return;
        Vec3d now=e.getLerpedPos(delta).add(0,e.getHeight()*.55,0),d=now.subtract(s.p.hitAt);double far=d.length();if(far<.8)return;
        Vec3d dir=d.multiply(1/far);float a=Ease.smooth(since,.16f,.24f)*(1-Ease.smooth(since,.3f,.6f))*(float)Math.min(1,(far-.8)/.6);
        smear(m,now.subtract(dir.multiply(Math.min(far,2.4))),now,.6f*a,Ease.smooth(since,.25f,.6f),.46,s.seed()+211);
    }
    /** On a guard: a smaller burst in the guard's blue (inked), a glint, a sharp ring, lines of speed, sparks thrown aside off it, and a few of its squares broken on it. */
    static void guarded(FxTex.Mesh m,Vec3d at,Vec3d go,float since,int seed){
        if(since<0||since>=SQUARES)return;
        Vec3d side=right(go),upv=up(go,side);
        flung(m,at.subtract(go.multiply(IN)),go.multiply(-1),since,6,.7,at.y-1,seed+301);
        if(since>=BURST)return;
        float on=Ease.smooth(since,0,.012f),life=since/BURST,gone=1-Ease.smooth(since,BURST-.04f,BURST);double turn=Ease.hash(seed)*Math.PI*2;
        m.sprite(at,GUARD_HALF,turn,Book.BURST,life,Paint.ink(GUARD_BLUE,.65f*on*gone).seed(seed));
        m.sprite(at,GUARD_HALF,turn,Book.BURST,life,guard(.88f*on*gone,1.12f).seed(seed));
        float k=FxLib.kick(since,0,.07f);
        m.sprite(at,.9*G,0,Shape.GLOW,guard(.45f*k,1.2f));m.sprite(at,.7*G,turn*.3,Shape.FLARE,guard(k,1.7f).seed(seed+2));
        m.sprite(at,1.4*G,turn*.7,Shape.RING_LINES,guard(.6f*FxLib.kick(since,0,.1f),1.25f).worn(Ease.smooth(since,.03f,.17f),.2f).seed(seed+3));
        if(since<.24f){
            double r=(.2+.75*SIZE*Ease.out(since,0,.18f))/RING_FRONT;float w=Ease.smooth(since,.05f,.24f);Vec3d c=at.subtract(go.multiply(.1));
            m.plane(c,side.multiply(r),upv.multiply(r),Shape.RING,Paint.ink(GUARD_BLUE,.4f*on).worn(w,.18f).seed(seed+5));
            m.plane(c,side.multiply(r),upv.multiply(r),Shape.RING,guard(.85f*on,1.15f).worn(w,.18f).seed(seed+5));
        }
        if(!m.light())return;
        for(int j=0;j<GUARD_SPARKS;j++){
            float last=.3f+.2f*(float)Ease.hash(seed+j*3);if(since>=last)continue;float u=since/last;double ang=Ease.hash(seed+j*5)*Math.PI*2;
            Vec3d d=side.multiply(Math.cos(ang)).add(upv.multiply(Math.sin(ang)*.8)).subtract(go.multiply(.35)).normalize();
            Vec3d q=at.add(d.multiply(.2+(1.2+1.4*Ease.hash(seed+j*7))*Ease.out(u,0,1)));
            m.stretch(q,q.add(d.multiply(.3*(1-.5*u))),.045,Shape.SPARK,guard(on*(1-u*u),1.6f-.4f*u).seed(seed+j));
        }
    }
    /** Where its fist stops having met no one (kept modest): a small burst, a small square thrown open, a glint, streaks shot on ahead, a few squares. */
    static void air(FxTex.Mesh m,Shown s,float since){
        Vec3d at=s.p.hitAt,go=s.go(),side=right(go),upv=up(go,side);double sc=s.scale;int seed=s.seed()+23;
        flung(m,at,go,since,6,.6,at.y-1,seed+61);
        float length=BURST*.62f;if(since>=length)return;
        float life=since/length,on=Ease.smooth(since,0,.012f),kick=on*(1-life)*(1-life);double turn=Ease.hash(seed+5)*Math.PI*2;
        m.sprite(at,AIR*sc,turn,Book.BURST,life,matter(.85f*on).seed(seed));
        m.sprite(at,AIR*sc,turn,Book.BURST,life,light(.7f*on,1.1f).seed(seed));
        m.sprite(at,.5*sc,turn*.3,Shape.FLARE,light(.85f*kick,1.55f).seed(seed+1));
        frame(m,at.add(go.multiply(.08)),side,upv,(.12+.62*Ease.out(life,0,1))*sc,.25+.2*life,.07*sc,.7f*on,1.2f,Ease.smooth(life,.3f,1),seed+2);
        for(int k=0;k<5;k++){
            double ang=Ease.hash(seed+k*5)*Math.PI*2,spread=k==0?0:.12+.2*Ease.hash(seed+k*7);
            Vec3d d=go.add(side.multiply(Math.cos(ang)*spread)).add(upv.multiply(Math.sin(ang)*spread)).normalize();
            Vec3d q=at.add(d.multiply(.1+(.8+.7*Ease.hash(seed+k*11))*sc*Ease.out(life,0,1)));
            m.stretch(q,q.add(d.multiply(.5*sc)),.04*sc,Shape.STREAK,light(.55f*on*(1-life),1.25f).seed(seed+k+3));
        }
    }

    // ───────────────────────────── the time erased ─────────────────────────────

    /** Until time jumps: squares come loose from the ground round its user and it, and rise, turning, more and more of them. */
    static void loose(FxTex.Mesh m,Held h){
        var e=h.e;float jump=e.jumped()?e.jumpAt():Float.MAX_VALUE,t=h.t;if(t>=jump||e.over()&&t>e.overAt+.3f)return;
        var world=MinecraftClient.getInstance().world;if(world==null)return;
        float a=e.over()?1-Ease.smooth(t,e.overAt,e.overAt+.3f):1;double ground=FxSolids.groundY(world,h.feet.add(0,.3,0));if(h.feet.y-ground>2.5)return;
        for(int k=0;k<RISING;k++){
            int sd=e.seed+k*41+11;float born=.02f+.4f*(float)Math.sqrt((k+Ease.hash(sd))/RISING),life=.42f+.2f*(float)Ease.hash(sd+1),u=(t-born)/life;if(u<0||u>=1)continue;
            double ang=Ease.hash(sd+2)*Math.PI*2+k,r=.55+1.15*Ease.hash(sd+3),rise=(.9+1.5*Ease.hash(sd+4))*(.35*u+.65*u*u);
            square(m,new Vec3d(h.feet.x+Math.cos(ang)*r,ground+.04+rise,h.feet.z+Math.sin(ang)*r),(.05+.085*Ease.hash(sd+5)),Ease.hash(sd+6)*6+t*(3+4*Ease.hash(sd+7)),a*Ease.smooth(u,0,.15f),1.1f+.3f*u,Ease.smooth(u,.45f,1),sd);
        }
    }
    /** As time has jumped, where its stand and its user stood: a square thrown open round each and squares burst away. */
    static void left(FxTex.Mesh m,Held h){
        var e=h.e;float u=h.u;if(u<0||u>=SQUARES)return;
        Vec3d go=way(e.fromYaw),side=right(go),upv=new Vec3d(0,1,0);
        for(int n=0;n<2;n++){
            Vec3d feet=n==0?e.leftAt:e.from;if(feet==null||n==1&&e.from.squaredDistanceTo(e.to)<.25)continue;
            Vec3d c=feet.add(0,n==0?1.05:.95,0);int sd=e.seed+n*131+71;
            if(u<.3f)frame(m,c,side,upv,.35+.75*Ease.out(u,0,.2f),.12+.25*Ease.out(u,0,.3f),.08,.7f*Ease.smooth(u,0,.02f),1.2f,Ease.smooth(u,.05f,.28f),sd);
            for(int k=0;k<(n==0?14:9);k++){
                int q=sd+k*37+5;float life=.45f+.45f*(float)Ease.hash(q),v=u/life;if(v>=1)continue;
                double ang=Ease.hash(q+1)*Math.PI*2,lift=(Ease.hash(q+2)-.35)*1.5;Vec3d d=new Vec3d(Math.cos(ang),lift,Math.sin(ang)).normalize();
                double[] w=FxToss.free(c.add(d.multiply(.2)).add(0,(Ease.hash(q+3)-.5)*1.2,0),d.multiply(1.2+2.4*Ease.hash(q+4)),2.8,-.6).at(u);
                square(m,new Vec3d(w[0],w[1],w[2]),.06+.09*Ease.hash(q+5),Ease.hash(q+6)*6+turned(u,5+6*Ease.hash(q+7)),Ease.smooth(u,0,.02f),1.3f-.4f*v,Ease.smooth(v,.3f,1),q);
            }
        }
    }

    // ───────────────────────────── the plain version (no textured effects) ─────────────────────────────

    private static final int DARK=0x2c0410,RED=0xe03048,PALE=0xffb0a4,GUARD_FLAT=StoneRushFx.GUARD_FLAT,GUARD_PALE=StoneRushFx.GUARD_PALE;
    private interface Plain {void at(Vec3d at,Vec3d go,double size,float since,boolean guarded,int seed);}
    private static void plain(Plain to){
        for(var s:FRAME){
            float since=s.since();if(since<0||since>=BURST||s.p.hitAt==null||s.p.struck>=0&&!s.met())continue;
            to.at(s.p.hitAt,s.go(),s.p.struck>=0?.62:.4,since,s.p.guarded(),s.seed());
        }
        for(var h:HELD){
            float since=Float.isNaN(h.u)||Float.isNaN(h.e.stabbedAt)?-1:h.u-h.e.stabbedAt;if(since<0||since>=BURST)continue;
            to.at(h.middle(h.e.stabbedAt).add(h.go().multiply(IN)),h.go(),.55,since,false,h.e.seed);
        }
    }
    private static float shown(float since){return Ease.smooth(since,0,.012f)*(float)Math.pow(1-since/BURST,.7);}
    /** Dark ink under the light (only when the textured effects cannot be drawn): the blow's burst. */
    static void alpha(EffectMesh m){
        if(FxTex.ready())return;
        plain((at,go,size,since,guarded,seed)->{float a=.62f*shown(since);StandPunchFx.burst(m,at,size*1.14,.36,10,seed,DARK,DARK,a,a);});
    }
    /** The light (only when the textured effects cannot be drawn): the blow's burst and a ring. */
    static void additive(EffectMesh m){
        if(FxTex.ready())return;
        plain((at,go,size,since,guarded,seed)->{
            float a=shown(since),u=since/BURST;Vec3d side=right(go),upv=up(go,side);
            StandPunchFx.burst(m,at,size,.36,10,seed,guarded?GUARD_PALE:PALE,guarded?GUARD_FLAT:RED,.85f*a,.75f*a);
            FxLib.ringPlane(m,at.add(go.multiply(.1)),side,upv,.18+.75*Ease.out(u,0,1),.07,guarded?GUARD_FLAT:RED,.6f*a*(1-u));
        });
    }

    // ───────────────────────────── the light it casts ─────────────────────────────

    /** The effect layer: its gathering light, its blow, and its arm going through them light the world round them. */
    static void frame(FxFrame f,Vec3d camera){
        for(var s:FRAME){
            var p=s.p;
            if(s.arm()&&s.t<CrimsonMoves.MEETS){float a=CrimsonPunch.gathers(s.t,p.stopped);if(a>.01f)f.light(p.fist,0xff4a5e,4.5f,1.2f*a);}
            float since=s.since();if(since<0||since>=.4f||p.hitAt==null)continue;
            float k=FxLib.kick(since,0,.12f);
            f.light(p.hitAt.subtract(s.go().multiply(.4)),p.guarded()?0x9cc4ff:0xff5a66,p.struck<0?4:7,(p.struck<0?1f:2.1f)*k);
        }
        for(var h:HELD){
            var e=h.e;
            if(Float.isNaN(h.u)){float a=Ease.smooth(h.t,0,.4f)*(e.over()?1-Ease.smooth(h.t,e.overAt,e.overAt+.2f):1);if(a>.01f)f.light(h.feet.add(0,1.2,0),0xff3a50,4.5f,.8f*a);continue;}
            if(Float.isNaN(e.stabbedAt))continue;
            float k=1.7f*FxLib.kick(h.u,e.stabbedAt,.13f);
            if(Float.isNaN(e.tornAt)||e.tornAt>CrimsonMoves.DEEPER)k=Math.max(k,FxLib.kick(h.u,CrimsonMoves.DEEPER,.12f));
            if(!Float.isNaN(e.tornAt))k=Math.max(k,1.5f*FxLib.kick(h.u,e.tornAt,.13f));
            if(k>.01f)f.light(h.middle(h.u).add(h.go().multiply(.6)),0xff5a66,6,k);
        }
    }
    /** For the checks: how many punches and holds have their light shown this frame. */
    static int[] showing(){return new int[]{FRAME.size(),HELD.size()};}
}
