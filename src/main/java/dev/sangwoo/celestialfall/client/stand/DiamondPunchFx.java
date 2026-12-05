package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.EffectMesh;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import dev.sangwoo.celestialfall.client.vfx.FxSolids;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Book;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Paint;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import dev.sangwoo.celestialfall.client.vfx.FxToss;
import dev.sangwoo.celestialfall.stand.CrazyDiamondPunch;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.DiamondPunch.CONTACT;
import static dev.sangwoo.celestialfall.client.stand.DiamondPunch.LOAD;
import static dev.sangwoo.celestialfall.client.stand.DiamondPunch.PULL;
import static dev.sangwoo.celestialfall.client.stand.DiamondPunch.PULL_AFTER;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.on;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.right;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.up;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.way;

/**
 * The light of Crazy Diamond's R, the blow that comes back (2.171.0), drawn with the textured effects (a new
 * character's skills are, asked and answered: "새 방식") in the pink of its body: not large (user request, 2.167.0:
 * "너무 큰 이펙트가 아니고 퀄리티가 좋게"), nothing over the whole screen. Every piece is a function of its punch's clock
 * or of the clock of whom it threw ({@link DiamondPunch.Flung}).
 * <ul>
 * <li>Wound up: light drawn in to its cocked fist, turning (the swirl), a glow and a glint swelling as it tightens, motes
 * of light streaking in, rings of air closing on it, the world round it lit.</li>
 * <li>Thrown: a smear of light after the fist (inked round its edge) and streaks of air past the arm, worn away from
 * their tails as it lands.</li>
 * <li>Landed: an impact burst where it stops (its spikes shooting out, breaking off and flying on), a glint, a ring of air
 * square to the punch and streaks shot on ahead; on whom it struck light sprayed out of their back and sparks thrown
 * along it, bouncing on their floor; a guard's blue for one a guard took.</li>
 * <li>The floor it broke under them (struck only): chunks of its own block thrown up out of it, a torn gash in it
 * glowing pink (cooling, glowing again as the piece is drawn home, closing as it goes back in), a little dust.</li>
 * <li>The piece of that floor stuck in their chest (its block, small, askew), glowing faintly; as the floor is about to be
 * mended a thread of glints runs from it back to its place, and as they are dragged home the glints race home with
 * them; home, it snaps back into the floor with a glint, a ring along the floor and glints rising. Fallen out of them,
 * it drops to the floor and is gone.</li>
 * </ul>
 * Should the textured effects not be drawable, a plain version of its blow's burst and its return is drawn flat.
 */
final class DiamondPunchFx {
    private DiamondPunchFx(){}
    static final FxTex.Palette PINK=FxTex.Palette.DIAMOND,GUARD_BLUE=FxTex.Palette.GUARD,MIST=FxTex.Palette.MIST;
    /** How long its blow's burst plays, the light out of whom it struck, the sparks at most (seconds). */
    static final float BURST=.42f,SPRAY=.36f,SPARKS=.8f;
    /** The burst's half where its fist stops (blocks at the stand's size 1). */
    static final double BURST_HALF=.78;
    /** Where each ring shape's front lies (of its half). */
    static final double RING_B_FRONT=.76;
    /** How far out the rings closing on its cocked fist begin (blocks over their least, at the stand's size 1). */
    static final double RING_REACH=.5;
    /** How big the piece of floor in them is (blocks). */
    static final double PIECE=.36;
    /** The thread of glints from the piece home: from when (seconds after the blow), and how many. */
    static final float THREAD=.45f;static final int GLINTS=7;
    /** How long the return's glint, ring and rising glints play, and how long the gash takes to close (seconds). */
    static final float SNAP=.55f,CLOSE=.28f;
    /** Flat colours for the plain version. */
    static final int INK=0x2c0624,DEEP=0xd2338f,PINKC=0xff79c8,PALE=0xffd4ee,WHITE=0xffffff,GUARD_FLAT=0x6d84ff,GUARD_PALE=0xd8e0ff;

    /** A punch this frame: its user, it, how far in (seconds), and the stand's body where it was drawn (null if it was not). */
    record Shown(UUID user,DiamondPunch.Punch p,float t,StandPresence.Body body){
        int seed(){return p.seed();}
        /** Its right fist's knuckles {@code at} seconds into it, where the stand stands now. */
        Vec3d fistAt(float at){return body==null?null:on(DiamondPunch.fist(p,at),body);}
        Vec3d go(){return way(p.yaw());}
        FxTex.Palette palette(){return p.guarded()?GUARD_BLUE:PINK;}
    }
    /** One it threw this frame: the record, how long since their blow (seconds), and their body (null when out of sight). */
    record Thrown(DiamondPunch.Flung f,float t,LivingEntity e){
        Vec3d go(){return way(f.yaw());}
        float home(){return PULL_AFTER+PULL;}
        /** How far through being dragged home they are (0 before, 1 home). */
        float dragged(){return f.pulls()?Ease.unit(t,PULL_AFTER,PULL_AFTER+PULL):0;}
    }
    private static final List<Shown> FRAME=new ArrayList<>();
    private static final List<Thrown> THROWN=new ArrayList<>();
    private static float delta;

    /** Gathers this frame's punches (within 96 blocks of the camera) and those they threw; returns whether any show. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        FRAME.clear();THROWN.clear();delta=tickDelta;
        if(mc.world==null)return false;
        for(var e:DiamondPunch.all().entrySet()){
            var p=e.getValue();float t=p.age(tickDelta);
            if(t<0||t>p.end()+1.2f)continue;
            var user=mc.world.getPlayerByUuid(e.getKey());
            if(user==null||user.getPos().squaredDistanceTo(camera)>96*96)continue;
            FRAME.add(new Shown(e.getKey(),p,t,DiamondPresence.body(e.getKey())));
        }
        for(var f:DiamondPunch.flung().values()){
            float t=f.age(tickDelta);if(t<0)continue;
            var e=mc.world.getEntityById(f.target()) instanceof LivingEntity l?l:null;
            if(f.home()!=null&&f.home().squaredDistanceTo(camera)>96*96&&(e==null||e.squaredDistanceTo(camera)>96*96))continue;
            THROWN.add(new Thrown(f,t,e));
        }
        return !FRAME.isEmpty()||!THROWN.isEmpty();
    }

    static Paint light(FxTex.Palette pal,float alpha,float heat){return Paint.light(pal,alpha,heat);}
    static Paint ink(FxTex.Palette pal,float alpha){return Paint.ink(pal,alpha);}

    // ───────────────────────────── where things are ─────────────────────────────

    /** Leans an offset from the feet by {@code lean} degrees along {@code go} (positive: its top toward {@code go}), as DiamondPunch.turn leans the body. */
    static Vec3d leaned(Vec3d offset,Vec3d go,float lean){
        if(Math.abs(lean)<.01f)return offset;
        double a=offset.x*go.x+offset.z*go.z,y=offset.y,r=Math.toRadians(lean),c=Math.cos(r),s=Math.sin(r);
        Vec3d side=offset.subtract(go.x*a,0,go.z*a).subtract(0,y,0);
        double a2=a*c+y*s,y2=y*c-a*s;
        return side.add(go.x*a2,y2,go.z*a2);
    }
    /** Where the piece of floor sits in them now (their chest, on the side the blow came from), leaned as their body is drawn. */
    static Vec3d piece(Thrown h){
        if(h.e==null)return null;
        Vec3d go=h.go(),feet=DiamondPunch.drawnFeet(h.e,delta);
        Vec3d off=DiamondPunch.pieceOff(h.e,go);
        return feet.add(leaned(off,go,DiamondPunch.lean(h.f,h.t)));
    }
    /** The floor where they were struck: its top (as the world stands there), where the piece goes back in. */
    static Vec3d floor(Thrown h){return h.f.home();}
    /** Whether the camera is in this one's own eyes (the local player in first person): what sits in their chest is not drawn for them. */
    static boolean ownEyes(LivingEntity e){
        var mc=MinecraftClient.getInstance();
        return e!=null&&e==mc.getCameraEntity()&&mc.options.getPerspective().isFirstPerson();
    }

    // ───────────────────────────── the textured passes ─────────────────────────────

    /** Everything of this frame's punches and those they threw, in either pass (the mesh draws only what is its own). */
    static void tex(FxTex.Mesh m){
        for(var s:FRAME){
            if(s.body!=null){charge(m,s);strike(m,s);impact(m,s);}
            if(s.p.landed()&&s.p.struckAt!=null&&!s.p.guarded())spray(m,s);
            if(s.p.landed()&&s.p.struckAt!=null)sparks(m,s);
        }
        for(var h:THROWN){
            if(!h.f.struck())continue;
            if(!m.light())dust(m,h);
            pieceLight(m,h);
            thread(m,h);
            snap(m,h);
        }
    }
    /** While it winds up (from .05 s to the blow): light drawn in to its cocked fist. */
    static void charge(FxTex.Mesh m,Shown s){
        float t=s.t;if(t>=CONTACT+.01f)return;
        float a=DiamondPunch.charge(s.p,t);if(a<=.002f)return;
        Vec3d p=s.fistAt(t);if(p==null)return;
        double sc=s.body.scale();int seed=s.seed();
        float build=Ease.smooth(t,.05f,CONTACT-.08f),pulse=.5f+.5f*(float)Math.sin(t*46);
        // light drawn in to it, turning in round the fist (a flipbook, looping), itself turned slowly on
        m.sprite(p,(.42+.3*build+.04*pulse)*sc,-t*1.4,Book.SWIRL,(t-.05f)*2.4f,light(PINK,.72f*a,1.1f+.35f*build).seed(seed+61));
        // the light in the fist: a glow and a glint, swelling as it tightens
        m.sprite(p,(.3+.2*build+.05*pulse)*sc,0,Shape.GLOW,light(PINK,.34f*a,1.05f));
        m.sprite(p,(.22+.26*build+.05*pulse)*sc,t*1.4,Shape.FLARE,light(PINK,.8f*a,1.45f).seed(seed));
        // motes of light drawn in to it, each a streak that runs faster as it nears
        for(int k=0;k<12;k++){
            float born=.06f+(CONTACT-.06f-.22f)*(float)Ease.hash(seed+k*3),u=(t-born)/.22f;if(u<0||u>=1)continue;
            double az=Ease.hash(seed+k*5)*Math.PI*2+u*1.4,el=(Ease.hash(seed+k*7)-.5)*2.2,r=(1.5*(1-u)*(1-u)*(.5+.5*Ease.hash(seed+k*11))+.1)*sc;
            Vec3d d=new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
            Vec3d head=p.add(d.multiply(r)),tail=p.add(d.multiply(r+(.14+.4*u)*sc));
            float al=a*(float)Math.sin(Math.PI*Math.min(1,u*1.15+.15));
            m.stretch(tail,head,(.04+.02*u)*sc,Shape.SPARK,light(PINK,al,1.35f).seed(seed+k));
        }
        // rings of air closing on the fist, square to the punch, faster and brighter as they close: small and pink (the
        // first shots had them from 1.24 blocks, bright as white, over the whole stand)
        Vec3d w=s.go(),side=right(w),upv=up(w,side);
        for(int k=0;k<3;k++){
            float at=.14f+.09f*k,end=at+.18f;if(t<at||t>=end||end>CONTACT)continue;
            float u=Ease.in(t,at,end);double r=(.1+RING_REACH*(1-u))*sc/RING_B_FRONT;
            m.plane(p,side.multiply(r),upv.multiply(r),Shape.RING_B,light(PINK,a*.5f*Ease.smooth(t,at,at+.05f)*(.35f+.65f*u),.95f).seed(seed+k*7));
        }
    }
    /** As it strikes: a smear of light after the fist (inked round its edge) and streaks of air past the arm, worn away from their tails as it lands. */
    static void strike(FxTex.Mesh m,Shown s){
        float t=s.t,from=LOAD+.02f;if(t<from||t>CONTACT+.2f)return;
        float a=Ease.smooth(t,from,from+.04f);
        // stopped short before it lands: gone at once
        if(!Float.isNaN(s.p.stopped)&&s.p.stopped<CONTACT)a*=1-Ease.smooth(t,s.p.stopped,s.p.stopped+.06f);
        if(a<=0)return;
        float wear=Ease.smooth(t,CONTACT-.005f,CONTACT+.17f);if(wear>=1)return;
        Vec3d start=s.fistAt(LOAD),end=s.fistAt(Math.min(t,CONTACT));if(start==null||end==null)return;
        Vec3d along=end.subtract(start);if(along.lengthSquared()<1e-4)return;
        Vec3d dir=along.normalize(),tail=start.add(along.multiply(.06)),head=end.add(dir.multiply(.12));
        double sc=s.body.scale();int seed=s.seed();
        m.stretch(tail,head,.3*sc,Shape.SMEAR,ink(PINK,.45f*a).worn(wear,.25f).seed(seed+3));
        m.stretch(tail,head,.3*sc,Shape.SMEAR,light(PINK,.82f*a,1.2f).worn(wear,.25f).seed(seed+3));
        Vec3d side=right(dir),upv=up(dir,side);
        for(int k=0;k<4;k++){
            double ang=k*Math.PI*.5+Ease.hash(seed+k*13)*.6,rad=(.16+.12*Ease.hash(seed+k*17))*sc;
            Vec3d off=side.multiply(Math.cos(ang)*rad).add(upv.multiply(Math.sin(ang)*rad));
            m.stretch(tail.add(off).add(along.multiply(.2)),head.add(off),.03*sc,k%2==0?Shape.STREAK:Shape.STREAK_B,light(PINK,.55f*a,1.25f).worn(wear,.2f).seed(seed+k*5));
        }
    }
    /** Where its fist stops as it lands: a burst playing out (inked), a glint, a ring of air square to the punch and streaks shot on ahead (a guard's blue for one a guard took). */
    static void impact(FxTex.Mesh m,Shown s){
        float t=s.t;if(t<CONTACT||t>=CONTACT+BURST||!Float.isNaN(s.p.stopped)&&s.p.stopped<CONTACT)return;
        Vec3d p=s.fistAt(CONTACT);if(p==null)return;
        float life=(t-CONTACT)/BURST,la=Ease.smooth(t,CONTACT-.006f,CONTACT+.012f);
        double sc=s.body.scale();int seed=s.seed();var pal=s.palette();
        Vec3d w=s.go(),side=right(w),upv=up(w,side);
        double turn=Ease.hash(seed+5)*Math.PI*2;
        m.sprite(p,BURST_HALF*sc,turn,Book.BURST,life,ink(pal,.72f*la).seed(seed+7));
        m.sprite(p,BURST_HALF*sc,turn,Book.BURST,life,light(pal,.92f*la,1.15f).seed(seed+7));
        float kick=la*(1-life)*(1-life);
        m.sprite(p,.5*sc,turn*.3,Shape.FLARE,light(pal,kick,1.6f).seed(seed+1));
        m.sprite(p,.26*sc,turn*1.3+.7,Shape.FLARE_B,light(pal,kick,1.8f).seed(seed+2));
        double R=(.08+.75*sc*Ease.out(life,0,1))/RING_B_FRONT;
        m.plane(p.add(w.multiply(.08)),side.multiply(R),upv.multiply(R),Shape.RING_B,light(pal,.6f*la*(1-life),1.05f).worn(Ease.smooth(life,.4f,1),.2f).seed(seed+3));
        for(int k=0;k<3;k++){
            Vec3d q=p.add(w.multiply((.1+1.1*Ease.out(life,0,1))*sc)).add(side.multiply((k-1)*.14*sc)).add(upv.multiply((Ease.hash(seed+k*3)-.5)*.2*sc));
            m.stretch(q,q.add(w.multiply(.5*sc)),.04*sc,k==1?Shape.STREAK_B:Shape.STREAK,light(pal,.6f*la*(1-life),1.25f).seed(seed+k*9));
        }
    }
    /** Out of whom it struck: light sprayed out of their back along the blow, worn away. */
    static void spray(FxTex.Mesh m,Shown s){
        float t=s.t-s.p.landedAt;if(t<0||t>=SPRAY)return;
        float life=t/SPRAY,a=Ease.smooth(t,0,.015f)*(1-Ease.smooth(life,.3f,1));if(a<=0)return;
        Vec3d at=s.p.struckAt,go=s.go(),side=right(go),upv=up(go,side);int seed=s.seed()+31;
        for(int k=0;k<10;k++){
            double ang=Ease.hash(seed+k*5)*Math.PI*2,spread=.12+.35*Ease.hash(seed+k*7);
            Vec3d d=go.add(side.multiply(Math.cos(ang)*spread)).add(upv.multiply(Math.sin(ang)*spread)).normalize();
            double len=(.5+.9*Ease.hash(seed+k*11))*Ease.out(life,0,.6f);
            Vec3d q=at.add(go.multiply(.55)).add(d.multiply(.15+len*.5));
            m.stretch(q,q.add(d.multiply(len*.6+.05)),.05,Shape.STREAK,light(PINK,a,k%4==0?1.5f:1.15f).worn(Ease.smooth(life,.4f,1),.2f).seed(seed+k*3));
        }
        m.sprite(at,.7,Ease.hash(seed)*6,Shape.GLOW,light(PINK,.3f*a,1.0f));
    }
    /** Sparks out of the blow, thrown along it and aside, slowed by the air, falling, bouncing on the floor and skidding to rest (blue and aside off a guard). */
    static void sparks(FxTex.Mesh m,Shown s){
        if(!m.light())return;
        float age=s.t-s.p.landedAt;if(age<0||age>=SPARKS)return;
        boolean guard=s.p.guarded();Vec3d at=s.p.struckAt,go=s.go(),side=right(go),upv=up(go,side);
        double floor=at.y-1.1;int seed=s.seed()+57;
        for(int k=0;k<(guard?8:12);k++){
            int sd=seed+k*17;float life=.4f+.35f*(float)Ease.hash(sd+51);if(age>=life)continue;
            double az=(Ease.hash(sd+53)-.5)*(guard?3.6:2.4),el=(Ease.hash(sd+57)-.3)*1.5,speed=2.6+3.6*Ease.hash(sd+59);
            Vec3d d=(guard?go.multiply(-.2):go).multiply(Math.cos(el)*Math.cos(az)).add(side.multiply(Math.cos(el)*Math.sin(az)*(guard?1.6:1))).add(upv.multiply(Math.sin(el))).normalize();
            HeavyPunchFx.spark(m,FxToss.over(at.add(go.multiply(.2)),d.multiply(speed),3.0,17,floor,.36,.6),age,life,guard?GUARD_BLUE:PINK,Ease.smooth(age,0,.01f),sd,.04);
        }
    }
    /** A little dust thrown up as the floor breaks under whom it struck (flipbooks on three crossed upright planes, lit by the day). */
    static void dust(FxTex.Mesh m,Thrown h){
        if(h.t>1.2f||h.f.home()==null)return;
        var world=MinecraftClient.getInstance().world;if(world==null)return;
        List<Vec3d> at=new ArrayList<>();List<float[]> cells=new ArrayList<>();
        FxLib.dustRing(h.f.home(),h.t,0,.15,.9,5,.34,at,cells,h.f.seed()+71);
        float day=(float)(.3+.7*Math.max(0,Math.min(1,(world.getSkyBrightness(delta)-.2)/.8)));
        int tint=HeavyPunchFx.grey(day);
        for(int i=0;i<at.size();i++){
            float[] c=cells.get(i);float u=c[3];
            double size=c[0]/(.3+.35*Ease.out(u,0,.5f)),half=size*.82;
            float alpha=.72f*Ease.smooth(u,0,.05f)*(1-Ease.smooth(u,.6f,1));
            HeavyPunchFx.puff(m,at.get(i).add(0,half*.3-.15,0),half,alpha,Math.min(1,u*1.2f),(int)c[4],tint,1);
        }
    }
    /** The piece of floor in them glowing faintly, brighter as the floor is about to be mended and as it drags them home. */
    static void pieceLight(FxTex.Mesh m,Thrown h){
        if(!h.f.holds(h.t)||ownEyes(h.e))return;
        Vec3d p=piece(h);if(p==null)return;
        float calling=Ease.smooth(h.t,THREAD,PULL_AFTER),drag=h.dragged(),tw=.6f+.4f*(float)Math.sin(h.t*31+h.f.seed());
        float a=(.22f+.4f*calling+.3f*drag)*Ease.smooth(h.t,.05f,.2f);
        m.sprite(p,.42+.18*calling,0,Shape.GLOW,light(PINK,.4f*a,1.05f));
        m.sprite(p,.22+.1*calling,h.t*2.3,Shape.FLARE_B,light(PINK,a*tw,1.5f).seed(h.f.seed()+3));
    }
    /**
     * As the floor is about to be mended: a thread of glints from the piece back to its place, twinkling in; as it drags
     * them home, the glints race on home ahead of them, each going out as it reaches the floor.
     */
    static void thread(FxTex.Mesh m,Thrown h){
        if(!h.f.pulls()||h.t<THREAD||h.t>=h.home()+.05f)return;
        Vec3d p=piece(h),home=floor(h);if(p==null||home==null)return;
        Vec3d to=home.add(0,.15,0);
        float in=Ease.smooth(h.t,THREAD,PULL_AFTER-.05f),drag=h.dragged();
        for(int k=0;k<GLINTS;k++){
            float u=(k+.5f)/GLINTS;
            // dragged: each runs on home, faster and faster, ahead of them
            float along=u+(1-u)*(float)Math.pow(drag,.8);if(along>=.995f)continue;
            Vec3d q=p.lerp(to,along).add(0,Math.sin(Math.PI*along)*.25,0);
            float tw=.55f+.45f*(float)Math.sin(h.t*(26+5*k)+k*1.7);
            float a=in*tw*(1-Ease.smooth(along,.85f,.995f));
            m.sprite(q,.13+.05*Math.sin(Math.PI*u),h.t*3+k,Shape.FLARE_B,light(PINK,.85f*a,1.55f).seed(h.f.seed()+k*7));
        }
        if(drag>0&&drag<1){
            // a streak after them on their way home
            Vec3d go=h.go();
            m.stretch(p.add(go.multiply(.2+1.1*drag)),p,.09,Shape.STREAK,light(PINK,.55f*(1-drag*.4f),1.3f).seed(h.f.seed()+41));
        }
    }
    /** Home: the piece snaps back into its place with a glint, a ring running out along the floor and glints rising. */
    static void snap(FxTex.Mesh m,Thrown h){
        if(!h.f.pulls())return;
        float age=h.t-h.home();if(age<0||age>=SNAP)return;
        Vec3d home=floor(h);if(home==null)return;
        float life=age/SNAP,la=Ease.smooth(age,0,.012f),kick=la*(1-life)*(1-life);int seed=h.f.seed()+91;
        Vec3d at=home.add(0,.08,0);
        m.sprite(at.add(0,.25,0),.55,Ease.hash(seed)*6,Shape.FLARE,light(PINK,kick,1.7f).seed(seed));
        m.sprite(at.add(0,.25,0),.8,0,Shape.GLOW,light(PINK,.4f*la*(1-life),1.05f));
        double R=(.2+1.3*Ease.out(life,0,.7f))/RING_B_FRONT;
        m.plane(at,new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_B,light(PINK,.7f*la*(1-life),1.1f).worn(Ease.smooth(life,.35f,1),.2f).seed(seed+2));
        for(int k=0;k<10;k++){
            float born=.02f*k,u=(age-born)/(.35f+.15f*(float)Ease.hash(seed+k*3));if(u<0||u>=1)continue;
            double az=Ease.hash(seed+k*5)*Math.PI*2,r=.2+.45*Ease.hash(seed+k*7);
            Vec3d q=at.add(Math.cos(az)*r,.1+1.1*Ease.out(u,0,1),Math.sin(az)*r);
            m.sprite(q,.09+.04*(1-u),u*3+k,Shape.FLARE_B,light(PINK,(1-u)*(1-u)*la,1.5f).seed(seed+k*11));
        }
    }

    // ───────────────────────────── the solids ─────────────────────────────

    /** The floor's block under where they were struck (the piece of it in them), or null. */
    static net.minecraft.block.BlockState block(FxSolids s,Vec3d home){
        double floor=s.groundY(home.add(0,.3,0));
        return s.ground(new Vec3d(home.x,floor-.5,home.z));
    }
    /** Chunks of the floor thrown up as it breaks under whom it struck; the piece of it in them; the piece back into its place or fallen out of them. */
    static void solids(FxSolids s){
        for(var h:THROWN){
            if(!h.f.struck()||h.f.home()==null)continue;
            float t=h.t;var f=h.f;
            if(t<1.3f)FxLib.chunks(s,f.home(),t,9,f.seed()+13,2.1,5.2,.15,.55f);
            var block=block(s,f.home());if(block==null)continue;
            float turn=(float)(Ease.hash(f.seed()+1)*360);
            if(f.holds(t)){
                if(ownEyes(h.e))continue;
                Vec3d p=piece(h);if(p==null)continue;
                // in them, askew, a little unsteady as they fly
                float wob=(float)(Math.sin(t*9.3)*6*(1-h.dragged()));
                s.chunk(block,p,PIECE,turn+wob,28+wob*.5f,18);
            }else if(f.pulls()&&Float.isNaN(f.droppedAt)&&t>=h.home()&&t<h.home()+.12f){
                // home: it goes back down into its place, set straight as it goes
                float u=Ease.unit(t,h.home(),h.home()+.12f);
                Vec3d from=h.e==null?f.home().add(0,1,0):DiamondPunch.drawnFeet(h.e,delta).add(DiamondPunch.pieceOff(h.e,h.go()));
                Vec3d into=f.home().add(0,-.1,0);
                s.chunk(block,from.lerp(into,Ease.in(u,0,1)),PIECE*(1-.5*u),turn*(1-u),28*(1-u),18*(1-u));
            }else if(!Float.isNaN(f.droppedAt)&&f.fellFrom!=null&&t>=f.droppedAt&&t<f.droppedAt+1.3f){
                // fallen out of them: down to the floor, bouncing, and gone
                float age=t-f.droppedAt;Vec3d v=f.fellWay.multiply(1.2).add(0,2.2,0);
                double ground=s.groundY(f.fellFrom.add(0,.3,0))+PIECE*.5;
                Vec3d p=FxSolids.flight(f.fellFrom,v,ground,age);
                double size=PIECE*(1-Ease.smooth(age,.9f,1.3f));
                s.chunk(block,p,size,turn+age*220,28+age*160,18+age*90);
            }
        }
    }

    // ───────────────────────────── the plain version (no textured effects) ─────────────────────────────

    /** Dark ink under the light (only when the textured effects cannot be drawn): its blow's burst. */
    static void alpha(EffectMesh m){
        if(FxTex.ready())return;
        for(var s:FRAME){
            float a=plainBurst(s);if(a<=0)continue;
            float u=(s.t-CONTACT)/BURST;
            StandPunchFx.burst(m,s.fistAt(CONTACT),.62*(.75+.25*Ease.out(u,0,.4f))*1.14,.36,10,s.seed(),INK,INK,.62f*a,.62f*a);
        }
    }
    /** The light (only when the textured effects cannot be drawn): its blow's burst, the piece in them and its return. */
    static void additive(EffectMesh m){
        if(FxTex.ready())return;
        for(var s:FRAME){
            float a=plainBurst(s);if(a<=0)continue;
            float u=(s.t-CONTACT)/BURST;boolean g=s.p.guarded();
            Vec3d p=s.fistAt(CONTACT);
            StandPunchFx.burst(m,p,.62*(.75+.25*Ease.out(u,0,.4f)),.36,10,s.seed(),g?GUARD_PALE:PALE,g?GUARD_FLAT:PINKC,.85f*a,.75f*a);
            m.softDisc(p,.5,DEEP,.3f*a);
        }
        for(var h:THROWN){
            if(!h.f.struck())continue;
            if(h.f.holds(h.t)&&!ownEyes(h.e)){Vec3d p=piece(h);if(p!=null)m.softDisc(p,.22,PINKC,.5f);}
            float age=h.t-h.home();
            if(h.f.pulls()&&age>=0&&age<SNAP){
                float k=1-age/SNAP;Vec3d at=floor(h).add(0,.08,0);
                FxLib.ringPlane(m,at,new Vec3d(1,0,0),new Vec3d(0,0,1),.2+1.3*Ease.out(age/SNAP,0,.7f),.07,PINKC,.7f*k);
                m.softDisc(at.add(0,.25,0),.4,PALE,.6f*k*k);
            }
        }
    }
    static float plainBurst(Shown s){
        if(s.body==null||s.t<CONTACT||s.t>=CONTACT+BURST||!Float.isNaN(s.p.stopped)&&s.p.stopped<CONTACT)return 0;
        float u=(s.t-CONTACT)/BURST;
        return Ease.smooth(s.t,CONTACT-.006f,CONTACT+.012f)*(float)Math.pow(1-u,.7);
    }

    // ───────────────────────────── the light it casts ─────────────────────────────

    /**
     * The effect layer: the world lit round its fist as it gathers and as it lands; the gash it tears in the floor under
     * whom it struck, glowing pink, cooling, glowing again as the piece is drawn home and closing as it goes back in;
     * the floor lit as it snaps back in.
     */
    static void frame(FxFrame f,Vec3d camera){
        for(var s:FRAME){
            if(s.body==null)continue;
            float c=DiamondPunch.charge(s.p,s.t);
            if(c>.01f&&s.t<CONTACT)f.light(s.fistAt(s.t),0xff8ad0,3.2,1.3f*c);
            if(s.t>=CONTACT&&s.t<CONTACT+.4f&&(Float.isNaN(s.p.stopped)||s.p.stopped>=CONTACT)){
                float k=Ease.smooth(s.t,CONTACT-.01f,CONTACT+.01f)*(float)Math.exp(-(s.t-CONTACT)/.12f);
                f.light(s.fistAt(CONTACT),s.p.guarded()?0xb8c8ff:0xffa0dc,7,2.4f*k);
            }
        }
        for(var h:THROWN){
            if(!h.f.struck()||h.f.home()==null)continue;
            float t=h.t,home=h.home();Vec3d along=h.go();
            boolean pulls=h.f.pulls();
            // the gash: torn open hot, cooling; glowing again as the piece is drawn home; closing as it goes back in
            float heat=Ease.smooth(t,0,.03f)*(1-.75f*Ease.smooth(t,.05f,.5f));
            if(pulls)heat=Math.max(heat,.25f+.75f*Ease.smooth(t,THREAD,home));
            float alpha=Ease.smooth(t,0,.04f);
            if(pulls)alpha*=1-Ease.smooth(t,home,home+CLOSE);
            else alpha*=1-Ease.smooth(t,2f,3f);
            if(alpha>.01f)f.decal(h.f.home().add(0,.02,0),along,.95,.62,heat,alpha,h.f.seed()*.37f%97);
            if(pulls&&t>=home&&t<home+.4f){
                float k=Ease.smooth(t,home-.01f,home+.01f)*(float)Math.exp(-(t-home)/.14f);
                f.light(h.f.home().add(0,.4,0),0xff9ad6,5,2f*k);
            }
            if(h.f.holds(t)&&h.dragged()>0){Vec3d p=piece(h);if(p!=null)f.light(p,0xff8ad0,3,.9f*(1-.5f*h.dragged()));}
        }
    }
}
