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
import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.DiamondPunch.CONTACT;
import static dev.sangwoo.celestialfall.client.stand.DiamondPunch.LEAD;
import static dev.sangwoo.celestialfall.client.stand.DiamondPunch.LOAD;
import static dev.sangwoo.celestialfall.client.stand.DiamondPunch.PULL;
import static dev.sangwoo.celestialfall.client.stand.DiamondPunch.PULL_AFTER;
import static dev.sangwoo.celestialfall.client.stand.DiamondPunch.WINDOW;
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
 * <li>(2.171.1, user request: "원작은 복원할때 노란색 이펙트가 둘러지거든 바위에 노란색 이펙트 둘러줘 원작처럼 그리고 뭔가
 * 끌려오는게 슴슴해 너무") The restoring light, yellow (DiamondRestore's clock): from DiamondRestore.CALL a glowing rim
 * wraps the piece in them and every chip of the floor (FxSolids.rim), a yellow glow and glints turn on the piece with
 * twinkles popping round it, the piece trembles, the chips rise trembling off the floor and turn upright, the gash
 * glows yellow, the light gathers in the stand's fist. As the pull begins: a flash on the piece and rings left where
 * it tore them away (dust kicked up there); the chips fly back down into the gash one after another, a glint where
 * each goes in; behind whom it drags a ribbon of the light along its way (a comet's tail, a streak at its head) and
 * lines of speed past them. Home, the last of the floor: a big flash, rings and a ring of speed lines along the floor,
 * a column of light up out of it, the gash zipped shut by a line of light, glints rising, dust thrown out round them.</li>
 * </ul>
 * (2.172.0) The restoration mode splits it (DiamondMode; CrazyDiamondRules has the user's words). The strong punch
 * (the mode off) is drawn as above but nothing pulls whom it struck back by itself: the piece sits in them glowing pink
 * through its window, beating faster and faster over its last {@link #DUE} as it is about to fall out, the gash open and
 * the chips at rest on the floor; then it pops out of them with a glint, the chips shrink away and the gash closes. R in
 * the restoration mode calls it back while it waits: everything of the restore above on the call's clock (Flung.rt), the
 * light in the stand's fist as it reaches for them ({@link Called}). With no piece waiting, R in the restoration mode is
 * the heal punch: the same punch in the restoring light's yellow, and on whom it heals the light wrapping them, a ring
 * running up them and glints rising ({@link #bloom}).
 * <p>
 * Should the textured effects not be drawable, a plain version of its blow's burst and its return is drawn flat.
 */
final class DiamondPunchFx {
    private DiamondPunchFx(){}
    static final FxTex.Palette PINK=FxTex.Palette.DIAMOND,GUARD_BLUE=FxTex.Palette.GUARD,MIST=FxTex.Palette.MIST;
    /** (2.171.1) The restoring light: its palette, the rims' yellow round what it restores and how faint their near side is (of their far side: what they wrap glows through it). */
    static final FxTex.Palette RESTORE=FxTex.Palette.RESTORE;
    static final int RIM=0xffe04a;static final float RIM_TINT=.22f;
    /**
     * (2.172.0) The waiting piece's pink rim (the palette's bright pink): how strong as it waits, how much more at the top
     * of each beat over the last of its window, and as it pops out (falling away over 0.4 s).
     */
    static final int PINK_RIM=0xff88d4;static final float WAIT_RIM=.3f,BEAT_RIM=.7f,POP_RIM=.95f;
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
    /** The thread of glints from the piece home: from when (seconds after the blow: as the restoring light comes, 2.171.1), and how many. */
    static final float THREAD=DiamondRestore.CALL;static final int GLINTS=7;
    /** How long the return's glint, ring and rising glints play, and how long the gash takes to close (seconds). */
    static final float SNAP=.6f,CLOSE=.28f;
    /** (2.171.1) How far behind whom it drags the ribbon of its light reaches (of the pull's time), and how fast its light flows on home along it. */
    static final float TAIL=.45f,FLOW=5;
    /** (2.171.1) How long the rings left where it tore them away play (seconds). */
    static final float LAUNCH=.32f;
    /** Flat colours for the plain version (2.172.0: the heal punch's in the restoring light's, OLIVE its ink). */
    static final int INK=0x2c0624,DEEP=0xd2338f,PINKC=0xff79c8,PALE=0xffd4ee,WHITE=0xffffff,GUARD_FLAT=0x6d84ff,GUARD_PALE=0xd8e0ff,GOLD=0xffd84a,LEMON=0xfff6b0,AMBER=0xf0c010,OLIVE=0x2a1f00;
    /**
     * (2.172.0) The last of the piece's window over which its pink beats faster and faster as it is about to fall out of
     * them (seconds), and its beats' rate from and to (a second).
     */
    static final float DUE=1.5f,BEAT0=2,BEAT1=6;
    /** (2.172.0) How long the piece's glint as it pops out of them plays, and the heal punch's bloom on whom it heals (seconds). */
    static final float POP=.35f,BLOOM=1.1f;
    /** When the restore has them home, on its clock (seconds). */
    static final float HOME=DiamondRestore.HOME;

    /** A punch this frame: its user, it, how far in (seconds), and the stand's body where it was drawn (null if it was not). */
    record Shown(UUID user,DiamondPunch.Punch p,float t,StandPresence.Body body){
        int seed(){return p.seed();}
        /** Its right fist's knuckles {@code at} seconds into it, where the stand stands now. */
        Vec3d fistAt(float at){return body==null?null:on(DiamondPunch.fist(p,at),body);}
        Vec3d go(){return way(p.yaw());}
        /** Its own colour: the pink of its body, (2.172.0) the restoring light's yellow for the heal punch. */
        FxTex.Palette pal(){return p.heal()?RESTORE:PINK;}
        FxTex.Palette palette(){return p.guarded()?GUARD_BLUE:pal();}
    }
    /** (2.172.0) A call this frame (R in the restoration mode calling a piece back): its user, it, how far in (seconds since its light came), the stand's body (null if it was not drawn). */
    record Called(UUID user,DiamondPunch.Call k,float c,StandPresence.Body body){
        int seed(){return (int)(k.call*31+user.getLeastSignificantBits());}
        /** Its right fist's knuckles {@code at} seconds into the call, where the stand stands now. */
        Vec3d fistAt(float at){return body==null?null:on(DiamondPunch.fist(k,at),body);}
        /** How strongly the restoring light is in its fist (0 to 1), and the yank's flash (none if it was stopped short before it). */
        float lit(){return DiamondPunch.callLight(k,c);}
        float snap(){return !Float.isNaN(k.stopped)&&k.stopped<LEAD?0:DiamondRestore.snapFlash(c+DiamondRestore.CALL);}
    }
    /** One it threw this frame: the record, how long since their blow (seconds), their body (null when out of sight), and the top of the floor where they were struck. */
    record Thrown(DiamondPunch.Flung f,float t,LivingEntity e,double floorY){
        Vec3d go(){return way(f.yaw());}
        /**
         * (2.172.0) The restore's clock now: 2.171.1's (the light coming at DiamondRestore.CALL, the pull at PULL_AFTER, home
         * at HOME), shifted to the call; far before anything of it while the piece is not called back.
         */
        float r(){return f.rt(t);}
        /** Whether R in the restoration mode called the piece back and it pulls them (or will). */
        boolean back(){return f.pulls()&&f.called();}
        /** How far through being dragged home they are (0 before, 1 home). */
        float dragged(){return f.pulls()?Ease.unit(r(),PULL_AFTER,PULL_AFTER+PULL):0;}
        /** When the piece fell out of them before it pulled (the floor's chips are not called back then), NaN if it pulls them, will, or still waits. */
        float dropped(){return f.pulls()?Float.NaN:f.droppedAt;}
        /**
         * (2.172.0) When the gash begins to close with nothing called back (seconds after the blow): a little after the
         * piece fell out of them, or (should the word never come) a second past its window.
         */
        float closes(){return Float.isNaN(f.droppedAt)?WINDOW+1:f.droppedAt+.6f;}
        /** (2.171.1) Floor chip {@code k} now (null: none). */
        DiamondRestore.Chip chip(int k){return f.home()==null?null:DiamondRestore.chip(f.home(),floorY,go(),k,f.seed()+13,t,f.called()?f.calledAt:Float.NaN,dropped());}
    }
    private static final List<Shown> FRAME=new ArrayList<>();
    private static final List<Called> CALLED=new ArrayList<>();
    private static final List<Thrown> THROWN=new ArrayList<>();
    private static float delta;

    /** Gathers this frame's punches (within 96 blocks of the camera) and those they threw; returns whether any show. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        FRAME.clear();CALLED.clear();THROWN.clear();delta=tickDelta;
        if(mc.world==null)return false;
        for(var e:DiamondPunch.all().entrySet()){
            var p=e.getValue();float t=p.age(tickDelta);
            if(t<0||t>p.end()+1.2f)continue;
            var user=mc.world.getPlayerByUuid(e.getKey());
            if(user==null||user.getPos().squaredDistanceTo(camera)>96*96)continue;
            FRAME.add(new Shown(e.getKey(),p,t,DiamondPresence.body(e.getKey())));
        }
        for(var e:DiamondPunch.calls().entrySet()){
            var k=e.getValue();float c=k.age(tickDelta);
            if(!DiamondPunch.shows(k,c))continue;
            var user=mc.world.getPlayerByUuid(e.getKey());
            if(user==null||user.getPos().squaredDistanceTo(camera)>96*96)continue;
            CALLED.add(new Called(e.getKey(),k,c,DiamondPresence.body(e.getKey())));
        }
        for(var f:DiamondPunch.flung().values()){
            float t=f.age(tickDelta);if(t<0)continue;
            var e=mc.world.getEntityById(f.target()) instanceof LivingEntity l?l:null;
            if(f.home()!=null&&f.home().squaredDistanceTo(camera)>96*96&&(e==null||e.squaredDistanceTo(camera)>96*96))continue;
            double floor=f.home()==null?0:FxSolids.groundY(mc.world,f.home().add(0,.3,0));
            THROWN.add(new Thrown(f,t,e,floor));
        }
        return !FRAME.isEmpty()||!CALLED.isEmpty()||!THROWN.isEmpty();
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
    /** (2.171.1) 0 within a block of the camera, 1 from 2.6 blocks: what passes by the lens is not laid over the screen. */
    static float near(FxTex.Mesh m,Vec3d p){return Ease.smooth((float)p.distanceTo(m.camera()),1f,2.6f);}
    static boolean ownEyes(LivingEntity e){
        var mc=MinecraftClient.getInstance();
        return e!=null&&e==mc.getCameraEntity()&&mc.options.getPerspective().isFirstPerson();
    }

    // ───────────────────────────── the textured passes ─────────────────────────────

    /** Everything of this frame's punches and those they threw, in either pass (the mesh draws only what is its own). */
    static void tex(FxTex.Mesh m){
        for(var s:FRAME){
            if(s.body!=null){charge(m,s);strike(m,s);impact(m,s);}
            if(!s.p.landed()||s.p.struckAt==null)continue;
            // (2.172.0) the heal punch: nothing of a blow on whom it meets, the restoring light over them
            if(s.p.heal()){if(s.p.did()==CrazyDiamondPunch.HEALED)bloom(m,s);continue;}
            if(!s.p.guarded())spray(m,s);
            sparks(m,s);
        }
        for(var k:CALLED)restoreFist(m,k);
        for(var h:THROWN){
            if(!h.f.struck())continue;
            if(!m.light())dust(m,h);
            pieceLight(m,h);
            pop(m,h);
            chipLight(m,h);
            thread(m,h);
            launch(m,h);
            trail(m,h);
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
        var pal=s.pal();
        m.sprite(p,(.42+.3*build+.04*pulse)*sc,-t*1.4,Book.SWIRL,(t-.05f)*2.4f,light(pal,.72f*a,1.1f+.35f*build).seed(seed+61));
        // the light in the fist: a glow and a glint, swelling as it tightens
        m.sprite(p,(.3+.2*build+.05*pulse)*sc,0,Shape.GLOW,light(pal,.34f*a,1.05f));
        m.sprite(p,(.22+.26*build+.05*pulse)*sc,t*1.4,Shape.FLARE,light(pal,.8f*a,1.45f).seed(seed));
        // motes of light drawn in to it, each a streak that runs faster as it nears
        for(int k=0;k<12;k++){
            float born=.06f+(CONTACT-.06f-.22f)*(float)Ease.hash(seed+k*3),u=(t-born)/.22f;if(u<0||u>=1)continue;
            double az=Ease.hash(seed+k*5)*Math.PI*2+u*1.4,el=(Ease.hash(seed+k*7)-.5)*2.2,r=(1.5*(1-u)*(1-u)*(.5+.5*Ease.hash(seed+k*11))+.1)*sc;
            Vec3d d=new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
            Vec3d head=p.add(d.multiply(r)),tail=p.add(d.multiply(r+(.14+.4*u)*sc));
            float al=a*(float)Math.sin(Math.PI*Math.min(1,u*1.15+.15));
            m.stretch(tail,head,(.04+.02*u)*sc,Shape.SPARK,light(pal,al,1.35f).seed(seed+k));
        }
        // rings of air closing on the fist, square to the punch, faster and brighter as they close: small and pink (the
        // first shots had them from 1.24 blocks, bright as white, over the whole stand)
        Vec3d w=s.go(),side=right(w),upv=up(w,side);
        for(int k=0;k<3;k++){
            float at=.14f+.09f*k,end=at+.18f;if(t<at||t>=end||end>CONTACT)continue;
            float u=Ease.in(t,at,end);double r=(.1+RING_REACH*(1-u))*sc/RING_B_FRONT;
            m.plane(p,side.multiply(r),upv.multiply(r),Shape.RING_B,light(pal,a*.5f*Ease.smooth(t,at,at+.05f)*(.35f+.65f*u),.95f).seed(seed+k*7));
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
        double sc=s.body.scale();int seed=s.seed();var pal=s.pal();
        m.stretch(tail,head,.3*sc,Shape.SMEAR,ink(pal,.45f*a).worn(wear,.25f).seed(seed+3));
        m.stretch(tail,head,.3*sc,Shape.SMEAR,light(pal,.82f*a,1.2f).worn(wear,.25f).seed(seed+3));
        Vec3d side=right(dir),upv=up(dir,side);
        for(int k=0;k<4;k++){
            double ang=k*Math.PI*.5+Ease.hash(seed+k*13)*.6,rad=(.16+.12*Ease.hash(seed+k*17))*sc;
            Vec3d off=side.multiply(Math.cos(ang)*rad).add(upv.multiply(Math.sin(ang)*rad));
            m.stretch(tail.add(off).add(along.multiply(.2)),head.add(off),.03*sc,k%2==0?Shape.STREAK:Shape.STREAK_B,light(pal,.55f*a,1.25f).worn(wear,.2f).seed(seed+k*5));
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
    /**
     * (2.172.0) The heal punch on whom it heals: the restoring light wrapping them (a glow over them breathing out), a
     * ring of it running up them from their feet, and glints rising round them, as the piece's home snaps up its floor.
     * Nothing of a blow (no spray, no sparks). Not over the screen of the one healed in their own first person.
     */
    static void bloom(FxTex.Mesh m,Shown s){
        float t=s.t-s.p.landedAt;if(t<0||t>=BLOOM)return;
        var mc=MinecraftClient.getInstance();
        LivingEntity e=mc.world!=null&&mc.world.getEntityById(s.p.struck()) instanceof LivingEntity l?l:null;
        if(ownEyes(e))return;
        Vec3d feet=e!=null?e.getLerpedPos(delta):s.p.struckAt.add(0,-1.1,0);
        double tall=e!=null?e.getHeight():1.8,round=(e!=null?e.getWidth():.6)*.5+.28;
        float life=t/BLOOM,la=Ease.smooth(t,0,.02f);int seed=s.seed()+301;
        Vec3d mid=feet.add(0,tall*.55,0);
        float fade=1-Ease.smooth(life,.25f,1);
        m.sprite(mid,tall*.62*(1+.15*Ease.out(life,0,.5f)),0,Shape.GLOW,light(RESTORE,.34f*la*fade*near(m,mid),1.05f));
        m.sprite(s.p.struckAt,.5,Ease.hash(seed)*6,Shape.FLARE,light(RESTORE,la*(1-life)*(1-life)*near(m,s.p.struckAt),1.55f).seed(seed+1));
        // a ring running up them from their feet, and one out along the floor
        float up=Ease.out(Math.min(1,t/.6f),0,1);
        double R=round/RING_B_FRONT;
        m.plane(feet.add(0,.05+tall*up,0),new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_B,light(RESTORE,.6f*la*(1-up),.9f).seed(seed+2));
        float lf=Math.min(1,life*1.6f);double RF=(round+1.3*Ease.out(lf,0,1))/RING_B_FRONT;
        m.plane(feet.add(0,.04,0),new Vec3d(RF,0,0),new Vec3d(0,0,RF),Shape.RING_B,light(RESTORE,.45f*la*(1-lf),.85f).worn(Ease.smooth(lf,.35f,1),.2f).seed(seed+3));
        // glints rising round them
        for(int k=0;k<14;k++){
            float born=.02f*k,u=(t-born)/(.55f+.25f*(float)Ease.hash(seed+k*3));if(u<0||u>=1)continue;
            double az=Ease.hash(seed+k*5)*Math.PI*2+u*1.3,r=round*(.7+.5*Ease.hash(seed+k*7));
            Vec3d q=feet.add(Math.cos(az)*r,.1+tall*(.2+.95*Ease.out(u,0,1)),Math.sin(az)*r);
            m.sprite(q,.08+.05*(1-u),u*3+k,Shape.FLARE_B,light(RESTORE,(1-u)*(1-u)*la*near(m,q),1.6f).seed(seed+k*11));
        }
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
    /**
     * A little dust thrown up as the floor breaks under whom it struck (flipbooks on three crossed upright planes, lit by
     * the day). (2.171.1: no more of it as the piece tears them away or sets them down, and the blow's own is gone
     * before the restoring light comes (0.3 to 0.5 s): in the first shots its lilac puffs read as flowers round its yellow.)
     */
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
            float alpha=.72f*Ease.smooth(u,0,.05f)*(1-Ease.smooth(u,.6f,1))*(1-Ease.smooth(h.t,DiamondRestore.CALL-.2f,DiamondRestore.CALL));
            HeavyPunchFx.puff(m,at.get(i).add(0,half*.3-.15,0),half,alpha,Math.min(1,u*1.2f),(int)c[4],tint,1);
        }
    }
    /**
     * The piece of floor in them: glowing faintly pink as it sits in them; (2.171.1) from DiamondRestore.CALL the
     * restoring light comes over it, yellow: a glow, glints turning on it and twinkles popping round it again and again,
     * a flash as it yanks them (its rim, FxSolids.rim, is drawn with it among the solids).
     */
    static void pieceLight(FxTex.Mesh m,Thrown h){
        if(!h.f.holds(h.t)||ownEyes(h.e))return;
        Vec3d p=piece(h);if(p==null)return;
        float t=h.t,r=h.r(),on=h.f.onto(t),lit=DiamondRestore.light(r)*on,snap=DiamondRestore.snapFlash(r)*on;int seed=h.f.seed();
        // its own faint pink as it sits in them, until the restoring light comes over it; (2.172.0) beating faster and
        // faster over the last of its window, as it is about to fall out of them
        float b=h.f.called()?0:beat(t),pink=.22f*Ease.smooth(t,.05f,.2f)*(1-lit)*(1+1.8f*b);
        if(pink>.003f){
            float tw=.6f+.4f*(float)Math.sin(t*31+seed);
            m.sprite(p,.42+.12*b,0,Shape.GLOW,light(PINK,.4f*pink,1.05f));
            m.sprite(p,.22+.1*b,t*2.3,Shape.FLARE_B,light(PINK,Math.min(1,pink*tw),1.5f).seed(seed+3));
        }
        if(lit<=.003f&&snap<=.003f)return;
        // a yellow glow round it (breathing), two glints turning on it
        float breath=.88f+.12f*(float)Math.sin(t*24);t=r;
        m.sprite(p,(.5+.22*lit)*breath+.55*snap,0,Shape.GLOW,light(RESTORE,.4f*lit+.35f*snap,1.1f));
        m.sprite(p,.3+.1*lit+.5*snap,t*1.7,Shape.FLARE,light(RESTORE,Math.min(1,.7f*lit+.9f*snap),1.55f).seed(seed+5));
        m.sprite(p,.22+.07*lit,-t*2.6+.8,Shape.FLARE_B,light(RESTORE,.75f*lit,1.7f).seed(seed+9));
        // twinkles popping up round it, each again and again somewhere else
        for(int k=0;k<6;k++){
            float per=.3f+.08f*(float)Ease.hash(seed+k*5),run=t/per+(float)Ease.hash(seed+k*7),cyc=run-(float)Math.floor(run);int n=(int)Math.floor(run);
            double az=Ease.hash(seed+k*11+n*13)*Math.PI*2,el=(Ease.hash(seed+k*17+n*19)-.5)*2.4,rad=.22+.2*Ease.hash(seed+k*23+n*29);
            Vec3d q=p.add(Math.cos(el)*Math.cos(az)*rad,Math.sin(el)*rad,Math.cos(el)*Math.sin(az)*rad);
            float s=(float)Math.sin(Math.PI*cyc);
            m.sprite(q,.07+.05*s,cyc*2+k,Shape.FLARE_B,light(RESTORE,lit*s,1.6f).seed(seed+k*31));
        }
    }
    /**
     * (2.172.0) The piece's beat {@code t} seconds after its blow (0 to 1; none until the last DUE of its window): its pink
     * pulsing faster and faster (BEAT0 to BEAT1 a second) as it is about to fall out of them, coming in from nothing.
     */
    static float beat(float t){
        float s=t-(WINDOW-DUE);if(s<=0)return 0;
        s=Math.min(s,DUE);
        double phase=BEAT0*s+(BEAT1-BEAT0)*s*s/(2*DUE);
        return Ease.smooth(s,0,.3f)*(float)(.5-.5*Math.cos(2*Math.PI*phase));
    }
    /**
     * (2.172.0) How strong the waiting piece's pink rim is {@code t} seconds after its blow: faint as it waits (coming in
     * with it), swelling with its beat over the last of its window; none once it is called back, and giving way to the
     * restoring light's yellow rim ({@code yellow}, as strong as that is drawn).
     */
    static float waitRim(float t,boolean called,float yellow){
        if(called)return 0;
        return Math.min(1,(WAIT_RIM+BEAT_RIM*beat(t))*Ease.smooth(t,.05f,.2f)*(1-Math.min(1,yellow/.85f)));
    }
    /** (2.172.0) As the piece falls out of them, nothing having called it back: a glint of pink where it was in them. */
    static void pop(FxTex.Mesh m,Thrown h){
        var f=h.f;if(f.pulls()||Float.isNaN(f.droppedAt)||f.fellFrom==null||ownEyes(h.e))return;
        float age=h.t-f.droppedAt;if(age<0||age>=POP)return;
        float life=age/POP,la=Ease.smooth(age,0,.015f),kick=la*(1-life)*(1-life)*near(m,f.fellFrom);int seed=f.seed()+241;
        m.sprite(f.fellFrom,.38,Ease.hash(seed)*6,Shape.FLARE_B,light(PINK,kick,1.6f).seed(seed));
        m.sprite(f.fellFrom,.45,0,Shape.GLOW,light(PINK,.4f*kick,1.05f));
        for(int k=0;k<6;k++){
            double az=Ease.hash(seed+k*5)*Math.PI*2,el=(Ease.hash(seed+k*7)-.3)*1.6,len=.18+.3*Ease.out(life,0,1);
            Vec3d d=new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
            Vec3d q=f.fellFrom.add(d.multiply(.08+.25*Ease.out(life,0,1)));
            m.stretch(q,q.add(d.multiply(len*.4)),.025,Shape.STREAK_B,light(PINK,.7f*kick,1.35f).seed(seed+k*3));
        }
    }
    /** (2.171.1) The restoring light in the stand's fist as it calls the piece back (2.172.0: its call's), a flash as it yanks them home. */
    static void restoreFist(FxTex.Mesh m,Called s){
        if(s.body==null)return;
        float a=s.lit(),snap=s.snap();
        if(a<=.003f&&snap<=.003f)return;
        Vec3d p=s.fistAt(s.c);if(p==null)return;
        double sc=s.body.scale();float tw=.72f+.28f*(float)Math.sin(s.c*29+s.seed());
        m.sprite(p,(.32+.24*snap)*sc,0,Shape.GLOW,light(RESTORE,.3f*a+.3f*snap,1.05f));
        m.sprite(p,(.18+.3*snap)*sc,s.c*1.9,Shape.FLARE_B,light(RESTORE,Math.min(1,.65f*a*tw+.85f*snap),1.5f).seed(s.seed()+5));
    }
    /**
     * (2.171.1) The restoring light on the floor's chips as it calls them back (a glow and a twinkle on each, its rim is
     * drawn among the solids), and a glint as each goes back down into the gash.
     */
    static void chipLight(FxTex.Mesh m,Thrown h){
        if(h.f.home()==null)return;
        int seed=h.f.seed()+13;Vec3d go=h.go();boolean called=h.back();float r=h.r();
        for(int k=0;k<DiamondRestore.CHIPS;k++){
            var c=h.chip(k);
            if(c!=null&&c.glow()>.003f){
                float tw=.55f+.45f*(float)Math.sin(h.t*(21+3*k)+k*2.3);
                m.sprite(c.at(),c.size()*1.9,0,Shape.GLOW,light(RESTORE,.32f*c.glow(),1.05f));
                m.sprite(c.at(),c.size()*1.35,h.t*2+k,Shape.FLARE_B,light(RESTORE,.7f*c.glow()*tw,1.6f).seed(seed+k*7));
            }
            if(!called)continue;
            // down into the gash: a glint there
            float in=r-DiamondRestore.chipHome(k,seed);if(in<-.02f||in>=.3f)continue;
            float la=Ease.smooth(in,-.02f,.005f),kick=la*(1-Ease.unit(in,0,.3f));kick*=kick;
            Vec3d at=DiamondRestore.chipTarget(h.f.home(),h.floorY,go,k,seed);at=new Vec3d(at.x,h.floorY+.06,at.z);
            m.sprite(at,.28,Ease.hash(seed+k*3)*6,Shape.FLARE_B,light(RESTORE,kick,1.75f).seed(seed+k*11));
            m.sprite(at,.32,0,Shape.GLOW,light(RESTORE,.35f*kick,1.05f));
        }
    }
    /**
     * As the floor is about to be mended: a thread of glints from the piece back to its place, twinkling in; as it drags
     * them home, the glints race on home ahead of them, each going out as it reaches the floor.
     */
    static void thread(FxTex.Mesh m,Thrown h){
        float r=h.r();if(!h.back()||r<THREAD||r>=HOME+.05f)return;
        Vec3d p=piece(h),home=floor(h);if(p==null||home==null)return;
        Vec3d to=home.add(0,.15,0);
        float in=Ease.smooth(r,THREAD,PULL_AFTER-.05f),drag=h.dragged();
        for(int k=0;k<GLINTS;k++){
            float u=(k+.5f)/GLINTS;
            // dragged: each runs on home, faster and faster, ahead of them
            float along=u+(1-u)*(float)Math.pow(drag,.8);if(along>=.995f)continue;
            Vec3d q=p.lerp(to,along).add(0,Math.sin(Math.PI*along)*.25,0);
            float tw=.55f+.45f*(float)Math.sin(h.t*(26+5*k)+k*1.7);
            float a=in*tw*(1-Ease.smooth(along,.85f,.995f))*h.f.onto(h.t);
            m.sprite(q,.14+.06*Math.sin(Math.PI*u),h.t*3+k,Shape.FLARE_B,light(RESTORE,.9f*a,1.6f).seed(h.f.seed()+k*7));
        }
    }
    /** (2.171.1) Where the piece is on its way home {@code u} of the pull's time through it (from their feet there, as they are drawn unleaned). */
    static Vec3d along(Thrown h,double u){
        var f=h.f;double[] at=CrazyDiamondRules.pullAt(f.from.x,f.from.y,f.from.z,f.home().x,f.home().y,f.home().z,Math.max(0,Math.min(1,u)));
        return new Vec3d(at[0],at[1],at[2]).add(h.e==null?new Vec3d(0,.85,0):DiamondPunch.pieceOff(h.e,h.go()));
    }
    /** (2.171.1) The way the piece drags them (level, from where it tore them away home). */
    static Vec3d pullWay(Thrown h){
        Vec3d d=h.f.home().subtract(h.f.from);d=new Vec3d(d.x,0,d.z);
        return d.lengthSquared()<1e-6?h.go().multiply(-1):d.normalize();
    }
    /** (2.171.1) As the piece yanks them: a flash on it (drawn with its light) and rings left where it tore them away, shot back off it. */
    static void launch(FxTex.Mesh m,Thrown h){
        var f=h.f;if(!h.back()||f.from==null||f.home()==null)return;
        float age=h.r()-PULL_AFTER;if(age<0||age>=LAUNCH)return;
        Vec3d at=along(h,0),way=pullWay(h),side=right(way),upv=up(way,side);
        float life=age/LAUNCH,la=Ease.smooth(age,0,.012f);int seed=f.seed()+201;
        for(int k=0;k<2;k++){
            float lk=Math.min(1,life*(k==0?1:1.3f));
            double R=(.15+(k==0?1.05:.7)*Ease.out(lk,0,1))/RING_B_FRONT;
            m.plane(at.add(way.multiply(-.15-.4*(k+1)*Ease.out(lk,0,1))),side.multiply(R),upv.multiply(R),Shape.RING_B,light(RESTORE,.55f*la*(1-lk),.8f).worn(Ease.smooth(lk,.35f,1),.2f).seed(seed+k*5));
        }
        m.sprite(at,.6,Ease.hash(seed)*6,Shape.FLARE,light(RESTORE,.8f*la*(1-life)*(1-life),1.45f).seed(seed+9));
    }
    /**
     * (2.171.1) As the piece drags them home: a ribbon of the restoring light along its way behind them (where it was a
     * moment ago: longer as they go faster), its light flowing on home along it, a streak at its head; lines of speed
     * past them. Gone as they are home (the ribbon drawn in after them). It all fades within 2.6 blocks of the camera and is
     * gone within one (a camera by their way had a yellow wedge over the screen's edge).
     */
    static void trail(FxTex.Mesh m,Thrown h){
        var f=h.f;if(!h.back()||f.from==null||f.home()==null||ownEyes(h.e))return;
        float t=h.r(),home=HOME;if(t<PULL_AFTER||t>=home+.15f)return;
        float on=Ease.smooth(t,PULL_AFTER,PULL_AFTER+.03f)*(1-Ease.smooth(t,home,home+.15f));if(on<=.003f)return;
        double head=Math.min(1,(t-PULL_AFTER)/PULL),drawIn=Ease.smooth(t,home,home+.12f),tail=Math.max(0,head-TAIL*(1-drawIn));
        if(head-tail<.01)return;
        Vec3d tip=piece(h);if(tip==null)tip=along(h,head);
        int n=14;Vec3d[][] pts=new Vec3d[n+1][2];float[] u=new float[n+1];float[][] al=new float[n+1][2];
        double run=0;Vec3d last=null;
        for(int i=0;i<=n;i++){
            double s=i/(double)n,at=tail+(head-tail)*s;
            Vec3d c=i==n?tip:along(h,at);
            Vec3d d=along(h,Math.min(1,at+.02)).subtract(along(h,Math.max(0,at-.02)));
            if(d.lengthSquared()<1e-8)d=pullWay(h);
            Vec3d side=d.crossProduct(m.camera().subtract(c));
            side=side.lengthSquared()<1e-8?new Vec3d(0,1,0):side.normalize();
            double w=(.04+.2*s)*on;
            pts[i][0]=c.subtract(side.multiply(w));pts[i][1]=c.add(side.multiply(w));
            if(last!=null)run+=c.distanceTo(last);last=c;
            u[i]=(float)(run/1.2)-t*FLOW;
            al[i][0]=al[i][1]=(float)Math.pow(s,1.3)*on*near(m,c);
        }
        m.grid(pts,u,new float[]{0,1},al,.8f,Paint.flow(RESTORE,.75f,1.1f).seed(f.seed()+211));
        // a streak at its head, where the piece leads them (yellow: white only at its heart)
        Vec3d back=along(h,Math.max(tail,head-.18));
        m.stretch(back,tip,.07*on,Shape.STREAK,light(RESTORE,.7f*on*near(m,tip),1.15f).seed(f.seed()+217));
        // lines of speed past them, as fast as they go (faster and faster)
        if(h.e==null)return;
        Vec3d way=pullWay(h),side=right(way);
        Vec3d mid=DiamondPunch.drawnFeet(h.e,delta).add(0,h.e.getHeight()*.5,0);
        float pace=(float)(.35+.65*Math.min(1,1.8*Math.pow(Math.max(head,.05),.8)/1.8));
        int seed=f.seed()+223;
        for(int k=0;k<10;k++){
            float per=.1f+.05f*(float)Ease.hash(seed+k*3),run2=(t-PULL_AFTER)/per+(float)Ease.hash(seed+k*5),cyc=run2-(float)Math.floor(run2);int nk=(int)Math.floor(run2);
            double ang=(k+Ease.hash(seed+k*7+nk*11)*.7)*Math.PI*2/10,rad=.48+.3*Ease.hash(seed+k*13+nk*17);
            Vec3d o=mid.add(side.multiply(Math.cos(ang)*rad)).add(0,Math.sin(ang)*(rad+.35),0);
            double len=.7+.6*Ease.hash(seed+k*19+nk*23);
            Vec3d a0=o.add(way.multiply(.7-1.9*cyc)),a1=a0.subtract(way.multiply(len));
            float a=on*pace*(float)Math.sin(Math.PI*cyc)*(1-(float)drawIn)*near(m,o);
            m.stretch(a1,a0,.022,Shape.STREAK_B,light(RESTORE,.7f*a,1.35f).seed(seed+k*29));
        }
    }
    /**
     * Home: the piece, the last of the floor, snaps back into its place (2.171.1: in the restoring light's yellow, and
     * big): a flash, rings running out along the floor and a ring of speed lines, a column of light up out of it, the
     * gash zipped shut by a line of light, glints rising.
     */
    static void snap(FxTex.Mesh m,Thrown h){
        if(!h.back())return;
        float age=h.r()-HOME;if(age<-.02f||age>=SNAP)return;
        Vec3d home=floor(h);if(home==null)return;
        float a0=Math.max(0,age),life=a0/SNAP,la=Ease.smooth(age,-.015f,.01f),kick=la*(1-life)*(1-life);int seed=h.f.seed()+91;
        Vec3d at=new Vec3d(home.x,h.floorY+.06,home.z);
        m.sprite(at.add(0,.45,0),1.15,Ease.hash(seed)*6,Shape.FLARE,light(RESTORE,kick,1.75f).seed(seed));
        m.sprite(at.add(0,.45,0),.62,Ease.hash(seed+1)*6+.4,Shape.FLARE_B,light(RESTORE,kick,1.9f).seed(seed+1));
        m.sprite(at.add(0,.5,0),1.5,0,Shape.GLOW,light(RESTORE,.45f*la*(1-life),1.1f));
        // rings out along the floor, and a ring of speed lines
        double R=(.3+2.3*Ease.out(life,0,.7f))/RING_B_FRONT;
        m.plane(at,new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_B,light(RESTORE,.6f*la*(1-life),.8f).worn(Ease.smooth(life,.35f,1),.2f).seed(seed+2));
        float lq=Math.min(1,life*1.8f);double R2=(.2+1.5*Ease.out(lq,0,1))/RING_B_FRONT;
        m.plane(at.add(0,.02,0),new Vec3d(R2,0,0),new Vec3d(0,0,R2),Shape.RING,light(RESTORE,.45f*la*(1-lq),.85f).seed(seed+4));
        float ll=Math.min(1,life*2.4f);double RL=.9+1.4*Ease.out(ll,0,1);
        m.plane(at.add(0,.03,0),new Vec3d(RL,0,0),new Vec3d(0,0,RL),Shape.RING_LINES,light(RESTORE,.5f*la*(1-ll),.85f).seed(seed+6));
        // a column of light up out of the floor
        float cl=Math.min(1,a0/.3f);
        if(cl<1)m.stretch(at,at.add(0,.4+2.2*Ease.out(cl,0,1),0),.22*(1-cl*.6),Shape.STREAK,light(RESTORE,.85f*la*(1-cl)*(1-cl),1.3f).seed(seed+8));
        // the gash zipped shut: a line of light run along it, end to end
        Vec3d go=h.go();float z=Ease.unit(age,-.02f,.12f);
        if(z>0&&age<.3f){
            Vec3d z0=at.subtract(go.multiply(.95)),z1=z0.add(go.multiply(1.9*Ease.out(z,0,1)));
            m.stretch(z0,z1,.08,Shape.STREAK,light(RESTORE,.9f*(1-Ease.smooth(age,.12f,.3f)),1.5f).seed(seed+10));
        }
        // glints rising
        for(int k=0;k<16;k++){
            float born=.015f*k,u=(age-born)/(.45f+.2f*(float)Ease.hash(seed+k*3));if(u<0||u>=1)continue;
            double az=Ease.hash(seed+k*5)*Math.PI*2,r=.2+.7*Ease.hash(seed+k*7);
            Vec3d q=at.add(Math.cos(az)*r,.1+1.8*Ease.out(u,0,1),Math.sin(az)*r);
            m.sprite(q,.1+.05*(1-u),u*3+k,Shape.FLARE_B,light(RESTORE,(1-u)*(1-u)*la,1.6f).seed(seed+k*11));
        }
    }

    // ───────────────────────────── the solids ─────────────────────────────

    /** The floor's block under where they were struck (the piece of it in them), or null. */
    static net.minecraft.block.BlockState block(FxSolids s,Vec3d home){
        double floor=s.groundY(home.add(0,.3,0));
        return s.ground(new Vec3d(home.x,floor-.5,home.z));
    }
    /**
     * Chunks of the floor thrown up as it breaks under whom it struck (2.171.1: called back into it, DiamondRestore.chip);
     * the piece of it in them; the piece back into its place or fallen out of them. (2.171.1) The restoring light's
     * yellow rim round the piece and each chip as it calls them back (FxSolids.rim).
     */
    static void solids(FxSolids s){
        for(var h:THROWN){
            if(!h.f.struck()||h.f.home()==null)continue;
            float t=h.t,r=h.r();var f=h.f;
            var block=block(s,f.home());if(block==null)continue;
            // (2.172.0) the chips rest on the floor through the piece's window: each is gone once back in it or shrunk away
            for(int k=0;k<DiamondRestore.CHIPS;k++){
                var c=h.chip(k);if(c==null)continue;
                s.chunk(block,c.at(),c.size(),c.yaw(),c.pitch(),c.roll());
                if(c.glow()>.004f)s.rim(c.at(),c.size(),c.yaw(),c.pitch(),c.roll(),RIM,.85f*c.glow(),RIM_TINT);
            }
            float turn=(float)(Ease.hash(f.seed()+1)*360);
            if(f.holds(t)){
                if(ownEyes(h.e))continue;
                Vec3d p=piece(h);if(p==null)continue;
                // in them, askew, a little unsteady as they fly (2.172.0: settling as they come to rest, for it may wait in
                // them a while); (2.171.1) trembling as the restoring light calls it
                float on=f.onto(t),tr=DiamondRestore.tremble(r)*on;
                float wob=(float)(Math.sin(t*9.3)*6*(1-h.dragged())*(1-.7*Ease.smooth(t,.8f,1.6f))),jit=tr*(float)Math.sin(t*61+1.3)*10;
                if(tr>.001f)p=p.add(.03*tr*Math.sin(t*57),.025*tr*Math.sin(t*49+.7),.03*tr*Math.sin(t*63+2.1));
                float yaw=turn+wob+jit,pitch=28+wob*.5f+jit*.6f,roll=18-jit*.4f;
                s.chunk(block,p,PIECE,yaw,pitch,roll);
                float rim=Math.min(1,.85f*DiamondRestore.light(r)*on+.4f*DiamondRestore.snapFlash(r)*on);
                // (2.172.0) a faint pink rim as it waits in them, swelling with its beat over the last of its window,
                // gone as the restoring light comes over it
                float wait=waitRim(t,f.called(),rim);
                if(wait>.004f)s.rim(p,PIECE,yaw,pitch,roll,PINK_RIM,wait,RIM_TINT);
                if(rim>.004f)s.rim(p,PIECE,yaw,pitch,roll,RIM,rim,RIM_TINT);
            }else if(h.back()&&Float.isNaN(f.droppedAt)&&r>=HOME&&r<HOME+.12f){
                // home: it goes back down into its place, set straight as it goes, its rim with it
                float u=Ease.unit(r,HOME,HOME+.12f);
                Vec3d from=h.e==null?f.home().add(0,1,0):DiamondPunch.drawnFeet(h.e,delta).add(DiamondPunch.pieceOff(h.e,h.go()));
                Vec3d into=f.home().add(0,-.1,0),p=from.lerp(into,Ease.in(u,0,1));
                double size=PIECE*(1-.5*u);float yaw=turn*(1-u),pitch=28*(1-u),roll=18*(1-u);
                s.chunk(block,p,size,yaw,pitch,roll);
                float rim=.85f*DiamondRestore.light(r);
                if(rim>.004f)s.rim(p,size,yaw,pitch,roll,RIM,rim,RIM_TINT);
            }else if(!Float.isNaN(f.droppedAt)&&f.fellFrom!=null&&t>=f.droppedAt&&t<f.droppedAt+1.3f){
                // fallen out of them: down to the floor, bouncing, and gone
                float age=t-f.droppedAt;Vec3d v=f.fellWay.multiply(1.2).add(0,2.2,0);
                double ground=s.groundY(f.fellFrom.add(0,.3,0))+PIECE*.5;
                Vec3d p=FxSolids.flight(f.fellFrom,v,ground,age);
                double size=PIECE*(1-Ease.smooth(age,.9f,1.3f));
                s.chunk(block,p,size,turn+age*220,28+age*160,18+age*90);
                // (2.172.0) its pink rim lit as it pops out, fading as it falls
                float out=POP_RIM*(1-Ease.smooth(age,0,.4f));
                if(out>.004f)s.rim(p,size,turn+age*220,28+age*160,18+age*90,PINK_RIM,out,RIM_TINT);
            }
        }
    }

    // ───────────────────────────── the plain version (no textured effects) ─────────────────────────────

    /** Dark ink under the light (only when the textured effects cannot be drawn): its blow's burst. */
    static void alpha(EffectMesh m){
        if(FxTex.ready())return;
        for(var s:FRAME){
            float a=plainBurst(s);if(a<=0)continue;
            float u=(s.t-CONTACT)/BURST;int ink=s.p.heal()?OLIVE:INK;
            StandPunchFx.burst(m,s.fistAt(CONTACT),.62*(.75+.25*Ease.out(u,0,.4f))*1.14,.36,10,s.seed(),ink,ink,.62f*a,.62f*a);
        }
    }
    /** The light (only when the textured effects cannot be drawn): its blow's burst, the piece in them and its return. */
    static void additive(EffectMesh m){
        if(FxTex.ready())return;
        for(var s:FRAME){
            float a=plainBurst(s);if(a<=0)continue;
            float u=(s.t-CONTACT)/BURST;boolean g=s.p.guarded(),heal=s.p.heal();
            Vec3d p=s.fistAt(CONTACT);
            StandPunchFx.burst(m,p,.62*(.75+.25*Ease.out(u,0,.4f)),.36,10,s.seed(),g?GUARD_PALE:heal?LEMON:PALE,g?GUARD_FLAT:heal?GOLD:PINKC,.85f*a,.75f*a);
            m.softDisc(p,.5,heal?AMBER:DEEP,.3f*a);
        }
        for(var h:THROWN){
            if(!h.f.struck())continue;
            float r=h.r(),lit=DiamondRestore.light(r)*h.f.onto(h.t);
            if(h.f.holds(h.t)&&!ownEyes(h.e)){
                Vec3d p=piece(h);
                if(p!=null){m.softDisc(p,.22,PINKC,.5f*(1-lit)*(1+(h.f.called()?0:beat(h.t))));if(lit>.01f)m.softDisc(p,.3+.15*DiamondRestore.snapFlash(r),GOLD,.6f*lit);}
            }
            float age=r-HOME;
            if(h.back()&&age>=0&&age<SNAP){
                float k=1-age/SNAP;Vec3d at=floor(h).add(0,.08,0);
                FxLib.ringPlane(m,at,new Vec3d(1,0,0),new Vec3d(0,0,1),.3+2.3*Ease.out(age/SNAP,0,.7f),.09,GOLD,.75f*k);
                m.softDisc(at.add(0,.35,0),.6,LEMON,.65f*k*k);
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
     * whom it struck, glowing pink, cooling, glowing again as the piece is drawn home (2.171.1: turning yellow as the
     * restoring light comes) and closing as it goes back in; (2.171.1) the restoring light's yellow round the stand's
     * fist, the piece and the floor, and burst out of it as the last of the floor goes back in.
     */
    static void frame(FxFrame f,Vec3d camera){
        for(var s:FRAME){
            if(s.body==null)continue;
            boolean heal=s.p.heal();
            float c=DiamondPunch.charge(s.p,s.t);
            if(c>.01f&&s.t<CONTACT)f.light(s.fistAt(s.t),heal?0xffd84a:0xff8ad0,3.2,1.3f*c);
            if(s.t>=CONTACT&&s.t<CONTACT+.4f&&(Float.isNaN(s.p.stopped)||s.p.stopped>=CONTACT)){
                float k=Ease.smooth(s.t,CONTACT-.01f,CONTACT+.01f)*(float)Math.exp(-(s.t-CONTACT)/.12f);
                f.light(s.fistAt(CONTACT),s.p.guarded()?0xb8c8ff:heal?0xffe070:0xffa0dc,7,2.4f*k);
            }
            // (2.172.0) on whom the heal punch heals, the restoring light round them
            if(heal&&s.p.did()==CrazyDiamondPunch.HEALED&&s.p.struckAt!=null){
                float b=s.t-s.p.landedAt;
                if(b>=0&&b<BLOOM)f.light(s.p.struckAt,0xffd84a,4,1.4f*Ease.smooth(b,0,.03f)*(1-Ease.smooth(b,.2f,BLOOM)));
            }
        }
        // (2.171.1) the restoring light in its fist (2.172.0: its call's)
        for(var s:CALLED){
            if(s.body==null)continue;
            float r=s.lit()+s.snap();
            if(r>.01f)f.light(s.fistAt(s.c),0xffd84a,2.6,.8f*r);
        }
        for(var h:THROWN){
            if(!h.f.struck()||h.f.home()==null)continue;
            float t=h.t,r=h.r(),on=h.f.onto(t);Vec3d along=h.go();
            boolean back=h.back();
            // the gash: torn open hot, cooling; (2.172.0) beating with the piece over the last of its window; glowing again
            // as the piece is drawn home, (2.171.1) yellow as the restoring light comes, white-hot as the last of the floor
            // goes back in; closing then, or (2.172.0) a little after the piece fell out of them
            float heat=Ease.smooth(t,0,.03f)*(1-.75f*Ease.smooth(t,.05f,.5f));
            if(!h.f.called())heat+=.35f*beat(t)*on;
            if(back)heat=Math.max(heat,Math.max(.25f+.75f*Ease.smooth(r,THREAD,HOME),DiamondRestore.homeFlash(r)));
            float alpha=Ease.smooth(t,0,.04f);
            if(back)alpha*=1-Ease.smooth(r,HOME,HOME+CLOSE);
            else{float gone=h.closes();alpha*=1-Ease.smooth(t,gone,gone+1);}
            float tone=Ease.smooth(r,DiamondRestore.CALL-.02f,DiamondRestore.CALL+.1f)*on;
            if(alpha>.01f)f.decal(h.f.home().add(0,.02,0),along,.95,.62,heat,alpha,h.f.seed()*.37f%97,tone);
            // (2.171.1) the floor lit by the restoring light as it calls the floor back and drags them home, a burst of it home
            float fl=DiamondRestore.floorLight(r)*on;
            if(fl>.01f)f.light(h.f.home().add(0,.5,0),0xffd24a,3,1.1f*fl);
            float hf=back?DiamondRestore.homeFlash(r):0;
            if(hf>.01f)f.light(h.f.home().add(0,.6,0),0xffe070,6.5,2.8f*hf);
            if(h.f.holds(t)){
                float lit=(DiamondRestore.light(r)+DiamondRestore.snapFlash(r))*on;
                // (2.172.0) a little pink with its beat at the last of its window
                float b=h.f.called()?0:beat(t)*on;
                Vec3d p=lit>.01f||b>.01f?piece(h):null;
                if(p!=null&&lit>.01f)f.light(p,0xffd84a,3.2,1.2f*lit);
                if(p!=null&&b>.01f)f.light(p,0xff79c8,2.2,.7f*b);
            }
        }
    }
}
