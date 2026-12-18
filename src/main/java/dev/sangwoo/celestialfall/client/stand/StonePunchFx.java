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
import dev.sangwoo.celestialfall.stand.StoneFreePunch;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.HeavyPunchFx.RING_B_FRONT;
import static dev.sangwoo.celestialfall.client.stand.HeavyPunchFx.RING_FRONT;
import static dev.sangwoo.celestialfall.client.stand.HeavyPunchFx.RING_SOFT_FRONT;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.on;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.right;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.up;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.way;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.GUARD_BLUE;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.ink;

/**
 * The light of Stone Free's strong punch (2.200.0, its R: "팔 중간이 실로 변하고 늘려서 주먹이 적을 맞추는거야"). The arm and
 * its thread are the model's own (drawn by StoneFreeRenderer); this is everything round them.
 * <p>
 * (2.204.0) Raised: "지금 R스킬 전체적으로 너무 짜치니까 이펙트를 확 올려줘 누가봐도 멋있게". Asked first (their rule: "앞으로
 * 만들때는 질문하고 만들어"), they took the four recommendations ("2 추천대로"): the screen only shaken as it lands (no
 * impact frame: {@link StonePunch#shake}), pale sky blue and white as its new thread is, about the size of Star
 * Platinum's strong punch ({@link HeavyPunchFx}: its SIZE and G are used here) with pieces of its own made for a thread,
 * and a hit sound as it lands (StonePunch's blow). The textured effects (FxTex), each piece painted light or ink and
 * moving within itself, every one a function of the punch's clock:
 * <ul>
 * <li>as it winds up: a swirl, a glow and a glint at its cocked fist, rings of air closing in on it, threads of light
 * winding in onto it from ahead, motes running in to it, and a hard glint as it is cocked;
 * <li>as its fist leaves its arm: a ring of air thrown open round the thread there, a glint and lines of speed;
 * <li>as its fist flies out: a smear of light after it (inked round its edge, a hot core in it), three ribbons of wind
 * wound round its way, streaks of air past it, rings of air left open along its way one after another (a tunnel of
 * them seen from behind it), a line of light along the thread and glints running out along it;
 * <li>where it lands on someone: a burst as large as Star Platinum's (inked) and a second white one in it, a flash,
 * lines of speed, a sharp ring of shock breaking into arcs and a ring of flowing light in it, a white ring after them,
 * the air blasted on behind whom it struck (a cone of flowing light, streaks, a ring of pressure running on), light
 * sprayed out of their back, loose ends of thread curling out of the blow, sparks that fall, bounce and skid to rest,
 * motes of light rising, dust thrown up round their feet and a ring over the floor under them, a smear of light
 * after them as they are thrown back; and, the thread's own, the shock running back along the taut thread to the arm
 * (a streak of white, a ring round it, frays thrown off it, a glint as it arrives);
 * <li>on a guard: a smaller burst in the guard's blue, a ring, sparks thrown aside, and the shock along the thread;
 * <li>where it stops in the air having met no one: a small burst, a ring and streaks shot on ahead (kept modest);
 * <li>as the thread is wound back in: glints running home along it, and a glint and a small ring as the fist is home.
 * </ul>
 * Its gathering light, its fist in flight and its blow light the world round them. Should the textured effects not be
 * drawable, a plain burst is drawn flat on the effect layer where it lands instead.
 */
final class StonePunchFx {
    private StonePunchFx(){}
    /** Seconds: how long its blow's burst plays and its sparks fly; how long its smear takes to wear away once it lands; how long the shock takes to run back along the thread. */
    static final float BURST=.42f,SPARKS=.9f,WEAR=.17f,SNAP=.2f;
    /** (Asked, "추천대로": about the size of Star Platinum's strong punch, no larger.) Its measures are Star Platinum's. */
    static final double SIZE=HeavyPunchFx.SIZE,G=HeavyPunchFx.G;
    /** Half its blow's burst (blocks: nine tenths of Star Platinum's, which is at its fist with another on whom it strikes; this one is on whom it strikes), a guard's, and the one in the air. */
    static final double BURST_HALF=HeavyPunchFx.BURST_HALF*.9,GUARD_HALF=BURST_HALF*.5,AIR=.8;
    static final int SPARK_COUNT=26,GUARD_SPARKS=10,MOTES=12,WISPS=7,GLINTS=7,CHARGE_MOTES=22;
    /** How far along its way (of the whole of it) the rings of air are left open. */
    static final float[] RINGS={.24f,.5f,.78f};
    /** (Asked, "추천대로": pale sky blue and white, as its new thread is.) The two colours of its light (the white ramp tinted). */
    static final int SKY=0x9fdcff,WHITE=0xeef9ff;
    static Paint sky(float alpha,float heat){return Paint.light(Palette.WHITE,alpha,heat).tint(SKY);}
    static Paint white(float alpha,float heat){return Paint.light(Palette.WHITE,alpha,heat).tint(WHITE);}
    static Paint flow(float heat){return Paint.flow(Palette.WHITE,1,heat).tint(SKY);}
    static Paint guard(float alpha,float heat){return Paint.light(GUARD_BLUE,alpha,heat);}
    /**
     * Pale sky blended, not light (the mist's tones in a tint of the sky, a slate blue at its edge): what is seen of a
     * piece against a bright sky, where light alone is lost, and what keeps its large pieces pale and not the deep
     * blue of an ink.
     */
    static final int PALE=0xb4e2ff;
    static Paint pale(float alpha){return Paint.matte(Palette.MIST,alpha).tint(PALE);}

    record Shown(UUID user,StonePunch.Punch p,float t,StandPresence.Body body){
        int seed(){return p.seed();}
        Vec3d go(){return way(p.yaw());}
        /** Whether its arm was drawn this frame (its shoulder, its knuckles and where they are thrown to are this frame's). */
        boolean arm(){return StonePunch.drawn(p);}
        /** Seconds since its blow landed (negative: not yet, or never). */
        float since(){return p.landed()&&Float.isNaN(p.stopped())?t-p.landedAt():-1;}
        /** Whether its blow got through to someone (struck them, or through their guard a little), and whether a guard took it. */
        boolean met(){return p.struck()>=0&&p.did()!=StoneFreePunch.NOBODY;}
    }
    private static final List<Shown> FRAME=new ArrayList<>();
    private static float delta;

    /** Gathers this frame's strong punches (within 96 blocks of the camera); returns whether any show. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        FRAME.clear();delta=tickDelta;
        if(mc.world==null)return false;
        for(var e:StonePunch.all().entrySet()){
            var p=e.getValue();float t=p.age(tickDelta);
            if(t<0||t>p.end()+1.2f)continue;
            var user=mc.world.getPlayerByUuid(e.getKey());
            if(user==null||user.getPos().squaredDistanceTo(camera)>96*96)continue;
            FRAME.add(new Shown(e.getKey(),p,t,StonePresence.body(e.getKey())));
        }
        return !FRAME.isEmpty();
    }

    // ───────────────────────────── the textured passes ─────────────────────────────

    /** Everything of this frame's punches, in either pass (the mesh draws only what is its own). */
    static void tex(FxTex.Mesh m){
        for(var s:FRAME){
            if(s.body!=null){
                charge(m,s);
                if(s.arm()){launch(m,s);flight(m,s);tunnel(m,s);thread(m,s);glints(m,s);home(m,s);}
            }
            float since=s.since();
            if(since<0||s.p.hitAt==null)continue;
            if(s.met()){
                if(s.p.guarded())guarded(m,s,since);
                else{blow(m,s,since);blast(m,s,since);wisps(m,s,since);sparks(m,s,since);motes(m,s,since);floor(m,s,since);carried(m,s,since);}
                if(s.body!=null&&s.arm())snap(m,s,since);
            }else if(s.p.struck()<0)air(m,s,since);
        }
    }

    // ───────────────────────────── winding up ─────────────────────────────

    /** While it winds up: light drawn in to its cocked fist. */
    static void charge(FxTex.Mesh m,Shown s){
        float t=s.t;if(t>=StonePunch.THROWN)return;
        float a=StonePunch.charge(s.p,t);if(a<=.002f)return;
        Vec3d p=on(StonePunch.fist(s.p,t),s.body),go=s.go(),side=right(go),upv=up(go,side);
        double sc=s.body.scale();int seed=s.seed();
        float build=Ease.smooth(t,.05f,StonePunch.LOAD),pulse=.5f+.5f*(float)Math.sin(t*46);
        // air and light swirled in round it, closing as it gathers (pale under its light: seen against a bright sky too)
        double swirl=(1.25-.5*build+.03*pulse)*sc;
        m.sprite(p,swirl,-t*2.2,Book.SWIRL,(t-.05f)*2.4f,pale(.5f*a).seed(seed+61));
        m.sprite(p,swirl,-t*2.2,Book.SWIRL,(t-.05f)*2.4f,sky(.8f*a,1.15f+.3f*build).seed(seed+61));
        m.sprite(p,(.5+.35*build+.05*pulse)*sc,0,Shape.GLOW,sky(.4f*a,1.1f));
        m.sprite(p,(.3+.4*build+.06*pulse)*sc,t*1.4,Shape.FLARE,white(.9f*a,1.5f).seed(seed));
        // rings of air closing in on it, square to the punch, one after another
        for(int k=0;k<4;k++){
            float u=(t-.04f-.065f*k)/.2f;if(u<0||u>=1)continue;
            double R=(1.7-1.5*Ease.out(u,0,1))*sc/RING_FRONT;float ra=a*(float)Math.sin(Math.PI*u);
            m.plane(p,side.multiply(R),upv.multiply(R),Shape.RING,pale(.5f*ra).worn(.25f*(1-u),.18f).seed(seed+k*9+31));
            m.plane(p,side.multiply(R),upv.multiply(R),Shape.RING,sky(.7f*ra,1.2f).worn(.25f*(1-u),.18f).seed(seed+k*9+31));
        }
        // threads of light winding in onto it from ahead and from behind, their light running in to the fist
        Vec3d ahead=p.add(go.multiply(1.6*sc)),behind=p.subtract(go.multiply(1.1*sc));
        for(int k=0;k<3;k++){
            FxMeshes.helix(m,ahead,p,(.8-.3*build)*sc,.07*sc,1.5,t*13f+k*Math.PI*2/3,.1*sc,t*7f+k*.37f,(k==0?1f:.8f)*a*build,flow(1.45f).seed(seed+41+k*5),28);
            if(k<2)FxMeshes.helix(m,behind,p,(.6-.2*build)*sc,.06*sc,1.2,-t*11f+k*Math.PI,.08*sc,t*6f+k*.41f,.7f*a*build,flow(1.3f).seed(seed+71+k*5),22);
        }
        // motes of light drawn in to it, each a streak that runs faster as it nears
        for(int k=0;k<CHARGE_MOTES;k++){
            float born=.05f+(StonePunch.LOAD-.05f-.2f)*(float)Ease.hash(seed+k*3),u=(t-born)/.2f;if(u<0||u>=1)continue;
            double az=Ease.hash(seed+k*5)*Math.PI*2+u*1.4,el=(Ease.hash(seed+k*7)-.5)*2.2,r=(2.1*(1-u)*(1-u)*(.5+.5*Ease.hash(seed+k*11))+.1)*sc;
            Vec3d d=new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
            Vec3d head=p.add(d.multiply(r)),tail=p.add(d.multiply(r+(.2+.55*u)*sc));
            float al=a*(float)Math.sin(Math.PI*Math.min(1,u*1.15+.15));double half=(.05+.03*u)*sc;
            m.stretch(tail,head,half,Shape.SPARK,pale(.55f*al).seed(seed+k));
            m.stretch(tail,head,half,Shape.SPARK,(k%3==0?white(al,1.5f):sky(al,1.35f)).seed(seed+k));
        }
        // a hard glint as it is cocked
        float cocked=FxLib.kick(t,StonePunch.LOAD,.05f)*a;
        if(cocked>.01f){m.sprite(p,.9*sc,.4,Shape.FLARE_B,white(cocked,1.9f).seed(seed+7));m.sprite(p,.7*sc,0,Shape.GLOW,sky(.5f*cocked,1.2f));}
    }

    // ───────────────────────────── the throw ─────────────────────────────

    /** As its fist leaves its arm: a ring of air thrown open round the thread there, a glint and lines of speed. */
    static void launch(FxTex.Mesh m,Shown s){
        float from=StonePunch.RUN+.02f,u=(s.t-from)/.26f;if(u<0||u>=1)return;
        var p=s.p;if(!Float.isNaN(p.stopped())&&p.stopped()<from||p.to==null)return;
        Vec3d along=p.to.subtract(p.shoulder);double far=along.length();if(far<1.5)return;
        Vec3d dir=along.multiply(1/far),side=right(dir),upv=up(dir,side);
        double sc=s.body.scale();int seed=s.seed();
        Vec3d c=p.shoulder.add(dir.multiply(Math.min(1.0*sc,far*.3)));
        float on=Ease.smooth(u,0,.06f),w=Ease.smooth(u,.25f,1);
        double R=(.12+.95*Ease.out(u,0,.7f))*sc/RING_FRONT;
        m.plane(c,side.multiply(R),upv.multiply(R),Shape.RING,ink(.4f*on).worn(w,.18f).seed(seed+33));
        m.plane(c,side.multiply(R),upv.multiply(R),Shape.RING,sky(.85f*on,1.2f).worn(w,.18f).seed(seed+33));
        float k=on*(1-u)*(1-u);
        m.sprite(c,.7*sc,.3,Shape.FLARE,white(k,1.7f).seed(seed+35));
        m.sprite(c,1.25*sc,.9,Shape.RING_LINES,sky(.6f*k,1.3f).worn(Ease.smooth(u,.2f,.8f),.2f).seed(seed+37));
    }
    /**
     * As its fist flies out on the thread: a smear of light after it (inked round its edge, a hot core in it), three
     * ribbons of wind wound round its way turning fast, and streaks of air past it; worn away from their tails once it lands.
     */
    static void flight(FxTex.Mesh m,Shown s){
        float t=s.t,from=StonePunch.RUN+.02f;if(t<from)return;
        var p=s.p;
        float a=Ease.smooth(t,from,from+.05f);
        if(!Float.isNaN(p.stopped()))a*=1-Ease.smooth(t,p.stopped(),p.stopped()+.06f);
        float wear=p.landed()?Ease.smooth(t,p.landedAt()-.005f,p.landedAt()+WEAR):Ease.smooth(t,StonePunch.CONTACT+.1f,StonePunch.CONTACT+.1f+WEAR);
        if(a<=0||wear>=1)return;
        Vec3d along=p.fist.subtract(p.shoulder);double far=along.length();if(far<.4)return;
        Vec3d dir=along.multiply(1/far),side=right(dir),upv=up(dir,side);
        double sc=s.body.scale();int seed=s.seed();
        // no longer than a few blocks behind the fist: a long thread is not all alight
        double len=Math.min(far*.8,4.2);
        Vec3d head=p.fist.add(dir.multiply(.18)),tail=p.fist.subtract(dir.multiply(len));
        m.stretch(tail,head,.42*sc,Shape.SMEAR,ink(.45f*a).worn(wear,.25f).seed(seed+3));
        m.stretch(tail,head,.42*sc,Shape.SMEAR,sky(.8f*a,1.2f).worn(wear,.25f).seed(seed+3));
        m.stretch(p.fist.subtract(dir.multiply(len*.45)),head,.2*sc,Shape.SMEAR_B,white(.7f*a,1.5f).worn(wear,.25f).seed(seed+4));
        // the wind: three ribbons round its way, turning fast, their light running on to the fist
        double hl=Math.min(far*.85,5.2);
        if(hl>1){
            float spin=(t-from)*18f,run=(t-from)*10f,windWear=p.landed()?Ease.smooth(t,p.landedAt()-.005f,p.landedAt()+.2f):wear;
            Vec3d wa=p.fist.subtract(dir.multiply(hl)),wb=p.fist.add(dir.multiply(.4));
            for(int k=0;k<3;k++)
                FxMeshes.helix(m,wa,wb,.5*sc,.13*sc,.42*hl,spin+k*Math.PI*2/3,.15*sc,run+k*.37f,(k==0?.85f:.65f)*a,flow(1.25f).worn(windWear,.22f).seed(seed+71+k*5),40);
        }
        for(int k=0;k<6;k++){
            double ang=k*Math.PI/3+Ease.hash(seed+k*13)*.6,rad=(.2+.16*Ease.hash(seed+k*17))*sc;
            Vec3d off=side.multiply(Math.cos(ang)*rad).add(upv.multiply(Math.sin(ang)*rad));
            m.stretch(tail.add(off).add(dir.multiply(len*.2)),head.add(off),.035*sc,k%2==0?Shape.STREAK:Shape.STREAK_B,(k%3==0?white(.5f*a,1.35f):sky(.5f*a,1.25f)).worn(wear,.2f).seed(seed+k*5));
        }
    }
    /**
     * Rings of air left open along its way as its fist passes, one after another (seen from behind it, a tunnel of
     * them): each thrown open square to the thread, sharp and inked, breaking into arcs, a soft one inside it.
     */
    static void tunnel(FxTex.Mesh m,Shown s){
        var p=s.p;float t=s.t;if(p.to==null)return;
        Vec3d along=p.to.subtract(p.shoulder);double far=along.length();if(far<2.2)return;
        Vec3d dir=along.multiply(1/far),side=right(dir),upv=up(dir,side);
        // smaller on a short way (they would crowd it)
        double sc=s.body.scale()*Math.min(1,.45+far/12);int seed=s.seed();
        for(int k=0;k<RINGS.length;k++){
            float born=ringAt(k),u=(t-born)/.28f;
            if(u<0||u>=1||!Float.isNaN(p.stopped())&&p.stopped()<born)continue;
            Vec3d c=p.shoulder.add(along.multiply(RINGS[k]));
            float on=Ease.smooth(u,0,.07f),w=Ease.smooth(u,.3f,1);
            double R=(.1+(.6+.16*k)*Ease.out(u,0,.75f))*sc/RING_FRONT;
            m.plane(c,side.multiply(R),upv.multiply(R),Shape.RING,ink(.32f*on).worn(w,.18f).seed(seed+k*7+43));
            m.plane(c,side.multiply(R),upv.multiply(R),Shape.RING,sky(.8f*on,1.2f).worn(w,.18f).seed(seed+k*7+43));
            double S=R*.62*RING_FRONT/RING_SOFT_FRONT;
            m.plane(c.subtract(dir.multiply(.25)),side.multiply(S),upv.multiply(S),Shape.RING_SOFT,white(.4f*on*(1-u),1.1f).seed(seed+k*7+44));
        }
    }
    /** When (on the punch's clock) its fist is {@code RINGS[k]} of its way out: its ring of air is thrown open there then. */
    static float ringAt(int k){return StonePunch.RUN+(StonePunch.CONTACT-StonePunch.RUN)*(float)Math.pow(RINGS[k],1/1.7);}
    /** A line of light along the thread while its fist is out: faint as it flies, bright a moment as it lands. */
    static void thread(FxTex.Mesh m,Shown s){
        var p=s.p;if(!m.light()||p.reach<=.05f)return;
        Vec3d along=p.fist.subtract(p.shoulder);double far=along.length();if(far<1.6)return;
        Vec3d dir=along.multiply(1/far);double sc=s.body.scale();
        float since=s.since(),flash=since<0||!s.met()?0:FxLib.kick(since,0,.12f);
        float a=Math.min(1,p.reach*3)*(.26f+.6f*flash);
        m.stretch(p.shoulder.add(dir.multiply(.7*sc)),p.fist,(.05+.05*flash)*sc,Shape.STREAK,sky(a,1.2f+.4f*flash).seed(s.seed()+97));
    }
    /** Glints running along the thread: out with the fist as it flies, home as it is wound back in. */
    static void glints(FxTex.Mesh m,Shown s){
        var p=s.p;float t=s.t;if(!m.light()||p.reach<=.02f)return;
        Vec3d along=p.fist.subtract(p.shoulder);double far=along.length();if(far<1.2)return;
        Vec3d dir=along.multiply(1/far);
        boolean home=t>=StonePunch.HELD;
        float a=Math.min(1,p.reach*3)*(home?.9f:.7f);
        double sc=s.body.scale();int seed=s.seed();
        for(int k=0;k<GLINTS;k++){
            float period=.28f+.14f*(float)Ease.hash(seed+k*7),u=((t+(float)Ease.hash(seed+k*11)*period)%period)/period;
            double at=home?1-u:u;
            // (clear of the arm's ends: the thread is only the middle of it)
            Vec3d q=p.shoulder.add(dir.multiply(far*(.12+.76*at)));
            float al=a*(float)Math.sin(Math.PI*u);
            m.stretch(q,q.add(dir.multiply((home?-.34:.34)*sc)),.034*sc,Shape.SPARK,(k%2==0?white(al,1.45f):sky(al,1.35f)).seed(seed+k*3));
        }
    }
    /** As its fist is home on its arm again: a glint there and a small ring round it. */
    static void home(FxTex.Mesh m,Shown s){
        var p=s.p;float t=s.t;if(!m.light()||!Float.isNaN(p.stopped()))return;
        float k=FxLib.kick(t,StonePunch.REELED,.07f);if(k<=.01f)return;
        Vec3d go=s.go(),side=right(go),upv=up(go,side);double sc=s.body.scale();int seed=s.seed();
        m.sprite(p.fist,.4*sc,.5,Shape.FLARE_B,white(.9f*k,1.7f).seed(seed+111));
        double R=(.1+.4*Ease.out(t,StonePunch.REELED,StonePunch.REELED+.14f))*sc/RING_B_FRONT;
        m.plane(p.fist,side.multiply(R),upv.multiply(R),Shape.RING_B,sky(.6f*k,1.15f).seed(seed+113));
    }

    // ───────────────────────────── the blow ─────────────────────────────

    /**
     * Where it lands on someone: the burst (inked) and a second white one in it, the flash, lines of speed, a sharp
     * ring of shock breaking into arcs with a ring of flowing light in it, a white ring after them, and light sprayed
     * out of their back along the blow.
     */
    static void blow(FxTex.Mesh m,Shown s,float since){
        if(since>=BURST+.05f)return;
        Vec3d at=s.p.hitAt,go=s.go(),side=right(go),upv=up(go,side);int seed=s.seed()+17;
        float on=Ease.smooth(since,0,.012f);double turn=Ease.hash(seed)*Math.PI*2;
        // the burst, played as it happens (spikes shooting out, breaking off and flying on as shards, the heart going out)
        float life=since/BURST,gone=1-Ease.smooth(since,BURST-.04f,BURST+.02f);
        if(life<1){
            m.sprite(at,BURST_HALF,turn,Book.BURST,life,pale(.9f*on*gone).seed(seed));
            m.sprite(at,BURST_HALF,turn,Book.BURST,life,sky(.95f*on*gone,1.2f).seed(seed));
        }
        float inner=(since-.035f)/.3f;
        if(inner>=0&&inner<1)m.sprite(at.add(go.multiply(.2)),BURST_HALF*.55,turn+1.3,Book.BURST,inner,white(.75f*on,1.25f).seed(seed+1));
        // the flash: a glow and two glints, a moment long
        float k=FxLib.kick(since,0,.07f);
        m.sprite(at,1.5*G,0,Shape.GLOW,sky(.55f*k,1.3f));
        m.sprite(at,1.15*G,turn*.3,Shape.FLARE,white(k,1.8f).seed(seed+2));
        m.sprite(at,.75*G,turn*.3+.78,Shape.FLARE_B,white(k,1.9f).seed(seed+4));
        // lines of speed round the blow
        float lines=FxLib.kick(since,0,.1f);
        m.sprite(at,2.2*G,turn*.7,Shape.RING_LINES,sky(.7f*lines,1.3f).worn(Ease.smooth(since,.03f,.17f),.2f).seed(seed+3));
        // rings of shock opening round the punch's line: one quick and sharp (inked) breaking into arcs, a ring of
        // flowing light inside it, its streaks swirling round it as it opens, and a white one a moment after them
        if(since<.22f){
            double r=(.2+1.35*SIZE*Ease.out(since,0,.16f))/RING_FRONT;Vec3d c=at.add(go.multiply(.15));
            float w=Ease.smooth(since,.05f,.22f);
            m.plane(c,side.multiply(r),upv.multiply(r),Shape.RING,ink(.45f*on).worn(w,.18f).seed(seed+5));
            m.plane(c,side.multiply(r),upv.multiply(r),Shape.RING,sky(.9f*on,1.2f).worn(w,.18f).seed(seed+5));
        }
        if(since<.28f){
            double r1=.3+1.25*SIZE*Ease.out(since,0,.2f),r0=r1*.78;
            FxMeshes.ring(m,at.add(go.multiply(.25)),side,upv,r0,r1,since*7f,3,.45f*on*(1-Ease.smooth(since,.12f,.28f)),flow(.9f).worn(Ease.smooth(since,.06f,.26f),.2f).seed(seed+81),56);
        }
        float u2=(since-.06f)/.24f;
        if(u2>=0&&u2<1){
            double R=(.25+.8*SIZE*Ease.out(u2,0,.8f))/RING_B_FRONT;
            m.plane(at.add(go.multiply(.4)),side.multiply(R),upv.multiply(R),Shape.RING_B,white(.6f*(1-u2),1.15f).worn(Ease.smooth(u2,.35f,1),.2f).seed(seed+6));
        }
        // light sprayed out of their back, along the blow
        float sp=on*(1-Ease.smooth(since,.06f,.3f));
        if(sp>0)for(int j=0;j<14;j++){
            double ang=Ease.hash(j*5+seed+3)*Math.PI*2,spread=.15+.4*Ease.hash(j*7+seed);
            Vec3d d=go.add(side.multiply(Math.cos(ang)*spread)).add(upv.multiply(Math.sin(ang)*spread)).normalize();
            double len=(.7+1.4*Ease.hash(j*11+seed))*SIZE*Ease.out(since,0,.16f);
            Vec3d q=at.add(go.multiply(.4)).add(d.multiply(.25+len*.45));
            m.stretch(q,q.add(d.multiply(len*.55)),.05*SIZE,Shape.STREAK,(j%4==0?white(sp,1.4f):sky(sp,1.3f)).worn(Ease.smooth(since,.1f,.3f),.2f).seed(seed+j*3));
        }
    }
    /**
     * The air blasted on behind whom it struck: a cone of it, its light running out along it and seen at its rims, a
     * few streaks shot out along the punch, and a ring of pressure running on along it.
     */
    static void blast(FxTex.Mesh m,Shown s,float since){
        float a=Ease.smooth(since,0,.012f)*(1-Ease.smooth(since,.08f,.3f));if(a<=0)return;
        Vec3d go=s.go(),side=right(go),upv=up(go,side),p=s.p.hitAt.add(go.multiply(.35));int seed=s.seed()+17;
        double length=4.6;float grow=Ease.out(since,0,.12f),wear=Ease.smooth(since,.1f,.3f);
        double l=Math.max(.05,length*grow);
        FxMeshes.cone(m,p,go,l,.12,.12+l*.24,since*9f,.7f*a,flow(1.1f).worn(wear,.2f).seed(seed+91),18,32);
        for(int k=0;k<8;k++){
            double ang=Ease.hash(k*5+seed+31)*Math.PI*2,spread=.06+.3*Ease.hash(k*7+seed+37);
            Vec3d d=go.add(side.multiply(Math.cos(ang)*spread)).add(upv.multiply(Math.sin(ang)*spread)).normalize();
            double reach=length*(.45+.55*Ease.hash(k*11+seed+41))*grow;
            m.stretch(p.add(d.multiply(.1+reach*.4)),p.add(d.multiply(.1+reach)),.06*SIZE,k%4==0?Shape.STREAK_B:Shape.STREAK,(k%3==0?white(.7f*a,1.35f):sky(.7f*a,1.25f)).worn(wear,.2f).seed(seed+k*3+1));
        }
        float ur=since/.2f;
        if(ur<1){
            Vec3d o=p.add(go.multiply(.2+length*.85*Ease.out(since,0,.2f)));double R=(.3+.7*ur)*SIZE*.8/RING_SOFT_FRONT;
            m.plane(o,side.multiply(R),upv.multiply(R),Shape.RING_SOFT,sky(.65f*(1-ur),1.1f).seed(seed+9));
        }
    }
    /**
     * The thread's own: the shock of the blow running back along the taut thread to the arm. A streak of white light
     * along it, a ring round it closing as it goes, frays thrown off it, and a glint at the arm as it arrives.
     */
    static void snap(FxTex.Mesh m,Shown s,float since){
        var p=s.p;if(!m.light()||since>=SNAP+.2f)return;
        Vec3d along=p.fist.subtract(p.shoulder);double far=along.length();if(far<1.6)return;
        Vec3d dir=along.multiply(1/far),side=right(dir),upv=up(dir,side);
        double sc=s.body.scale();int seed=s.seed()+131;
        Vec3d arm=p.shoulder.add(dir.multiply(Math.min(.9*sc,far*.3)));
        if(since<SNAP){
            float u=since/SNAP,a=Ease.smooth(since,0,.015f)*(1-u*u);
            // where it is: from the fist to the arm, fast at first
            Vec3d q=p.fist.lerp(arm,Ease.out(since,0,SNAP));
            double len=Math.min(1.8,far*.3);
            m.stretch(q.add(dir.multiply(len*.75)),q.subtract(dir.multiply(len*.25)),.12*sc,Shape.STREAK_B,white(a,1.75f).seed(seed));
            double R=(.46-.24*u)*sc/RING_B_FRONT;
            m.plane(q,side.multiply(R),upv.multiply(R),Shape.RING_B,sky(.8f*a,1.25f).seed(seed+1));
            for(int j=0;j<5;j++){
                double ang=Ease.hash(seed+j*5)*Math.PI*2+since*9;
                Vec3d d=side.multiply(Math.cos(ang)).add(upv.multiply(Math.sin(ang)));
                Vec3d o=q.add(dir.multiply(len*.4*Ease.hash(seed+j*7))).add(d.multiply((.08+.3*u)*sc));
                m.stretch(o,o.add(d.multiply(.2*sc)).add(dir.multiply(.12*sc)),.03*sc,Shape.SPARK,white(a,1.5f).seed(seed+j*3+2));
            }
        }
        float jolt=FxLib.kick(since,SNAP-.02f,.06f);
        if(jolt>.01f){
            m.sprite(arm,.5*sc,.2,Shape.FLARE_B,white(.9f*jolt,1.8f).seed(seed+21));
            double R=(.12+.5*Ease.out(since,SNAP-.02f,SNAP+.14f))*sc/RING_B_FRONT;
            m.plane(arm,side.multiply(R),upv.multiply(R),Shape.RING_B,sky(.6f*jolt,1.15f).seed(seed+22));
        }
    }
    /** Loose ends of thread curling out of the blow: thin ribbons of light, each wound wider as it goes, thrown out round it and wearing away. */
    static void wisps(FxTex.Mesh m,Shown s,float since){
        float last=.5f;if(since>=last)return;
        Vec3d at=s.p.hitAt,go=s.go(),side=right(go),upv=up(go,side);int seed=s.seed()+151;
        float a=Ease.smooth(since,0,.015f)*(1-Ease.smooth(since,.2f,last)),wear=Ease.smooth(since,.22f,last);
        for(int k=0;k<WISPS;k++){
            double ang=(k+Ease.hash(seed+k*5)*.7)*Math.PI*2/WISPS,fwd=-.25+.9*Ease.hash(seed+k*7);
            Vec3d d=go.multiply(fwd).add(side.multiply(Math.cos(ang))).add(upv.multiply(Math.sin(ang)*.85+.1)).normalize();
            double len=(1.0+1.3*Ease.hash(seed+k*11))*Ease.out(since,0,.24f);
            Vec3d a0=at.add(d.multiply(.3)),b0=a0.add(d.multiply(len+.05));
            FxMeshes.helix(m,a0,b0,.03,.14+.12*Ease.hash(seed+k*13),1.3+1.2*Ease.hash(seed+k*17),Ease.hash(seed+k*19)*6.28+since*5,.05,since*6f+k*.3f,a,flow(1.4f).worn(wear,.2f).seed(seed+k*23),18);
        }
    }
    /** Sparks out of the blow on whom it struck: thrown on along it and aside, slowed by the air, falling, bouncing on their floor and skidding to rest. */
    static void sparks(FxTex.Mesh m,Shown s,float since){
        var p=s.p;if(since>=SPARKS)return;
        Vec3d go=s.go(),side=right(go),upv=up(go,side);double floor=(p.struckFeet==null?p.hitAt.y-1:p.struckFeet.y)+.03;
        float on=Ease.smooth(since,0,.01f);
        for(int k=0;k<SPARK_COUNT;k++){
            int sd=s.seed()+k*17;
            float life=.45f+.4f*(float)Ease.hash(sd+51);if(since>=life)continue;
            double az=(Ease.hash(sd+53)-.5)*2.6,el=(Ease.hash(sd+57)-.32)*1.6,speed=(3+5*Ease.hash(sd+59))*SIZE*.5;
            Vec3d d=go.multiply(Math.cos(el)*Math.cos(az)).add(side.multiply(Math.cos(el)*Math.sin(az))).add(upv.multiply(Math.sin(el))).normalize();
            spark(m,FxToss.over(p.hitAt.add(go.multiply(.3)),d.multiply(speed),3.0,17,floor,.36,.6),since,life,k%3==0?WHITE:SKY,on,sd,.07);
        }
    }
    /** A spark where its throw has it now (HeavyPunchFx.spark's, in a tint of the white ramp): drawn out along its way, cooling and wearing from its tail. */
    static void spark(FxTex.Mesh m,FxToss toss,float age,float life,int tint,float on,int seed,double width){
        float u=age/life;if(u<0||u>=1)return;
        double[] q=toss.at(age);
        Vec3d at=new Vec3d(q[0],q[1],q[2]),vel=new Vec3d(q[3],q[4],q[5]);double vl=vel.length();
        Vec3d dir=vl>1e-3?vel.multiply(1/vl):new Vec3d(toss.vx(),0,toss.vz()).lengthSquared()>1e-8?new Vec3d(toss.vx(),0,toss.vz()).normalize():new Vec3d(1,0,0);
        double len=Math.max(.05,Math.min(.7,vl*.035));
        double half=width*(.55+.45*(1-u));float wear=Ease.smooth(u,.6f,1);
        m.stretch(at.subtract(dir.multiply(len)),at,half,Shape.SPARK,pale(.6f*(1-u*u)*on).worn(wear,.2f).seed(seed));
        m.stretch(at.subtract(dir.multiply(len)),at,half,Shape.SPARK,Paint.light(Palette.WHITE,(1-u*u)*on,1.7f-.5f*u).tint(tint).worn(wear,.2f).seed(seed));
    }
    /** Motes of light rising from the blow, slowed by the air, twinkling out. */
    static void motes(FxTex.Mesh m,Shown s,float since){
        if(!m.light()||since>=1.2f)return;
        Vec3d at=s.p.hitAt,go=s.go(),side=right(go),upv=up(go,side);int seed=s.seed()+171;
        for(int k=0;k<MOTES;k++){
            float life=.7f+.5f*(float)Ease.hash(k*13+seed+1);if(since>=life)continue;float u=since/life;
            double az=Ease.hash(k*5+seed+3)*Math.PI*2,speed=1.2+2.4*Ease.hash(k*11+seed+9);
            Vec3d d=go.multiply(.6).add(side.multiply(Math.cos(az))).add(upv.multiply(Math.sin(az)*.6+.45)).normalize();
            double[] q=FxToss.free(at.add(d.multiply(.25)),d.multiply(speed),2.4,-1.2).at(since);
            float flick=.62f+.38f*(float)Math.sin(since*(24+3*(k%5))+k*2.1);
            float al=(float)Math.pow(1-u,1.4)*flick*Ease.smooth(since,0,.05f);
            m.sprite(new Vec3d(q[0],q[1],q[2]),(.07+.05*Ease.hash(k+seed))*(1-.4*u),since*3+k,Shape.FLARE_B,(k%2==0?white(al,1.6f-.5f*u):sky(al,1.5f-.5f*u)).seed(seed+k*7));
        }
    }
    /**
     * Their floor as the blow lands: a ring of pressure run out over it under them, and dust thrown up round their feet
     * (puffs played as flipbooks on three upright planes fixed in the world, lit by the day and by the blow's flash).
     * Only where there is floor close under them.
     */
    static void floor(FxTex.Mesh m,Shown s,float since){
        var p=s.p;if(since>=1f||p.struckFeet==null)return;
        var world=MinecraftClient.getInstance().world;if(world==null)return;
        double ground=FxSolids.groundY(world,p.struckFeet.add(0,.3,0));
        if(p.struckFeet.y-ground>1.2||ground>p.struckFeet.y+.6)return;
        Vec3d feet=new Vec3d(p.struckFeet.x,ground,p.struckFeet.z);int seed=s.seed()+191;
        float ur=since/.34f;
        if(ur<1&&m.light()){
            double R=(.4+2.1*Ease.out(since,0,.3f))/RING_SOFT_FRONT;
            m.plane(feet.add(0,.05,0),new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_SOFT,sky(.5f*Ease.smooth(since,0,.02f)*(1-ur),1.1f).seed(seed));
            double Q=(.3+1.5*Ease.out(since,0,.22f))/RING_FRONT;
            m.plane(feet.add(0,.06,0),new Vec3d(Q,0,0),new Vec3d(0,0,Q),Shape.RING,white(.45f*Ease.smooth(since,0,.02f)*(1-ur),1.15f).worn(Ease.smooth(since,.08f,.3f),.2f).seed(seed+1));
        }
        if(m.light())return;
        List<Vec3d> at=new ArrayList<>();List<float[]> cells=new ArrayList<>();
        FxLib.dustRing(feet,since,0,.25,1.5,6,.42,at,cells,seed+5);
        float day=(float)(.3+.7*Math.max(0,Math.min(1,(world.getSkyBrightness(delta)-.2)/.8)));
        int tint=dust(day);float flash=FxLib.kick(since,0,.16f);
        for(int i=0;i<at.size();i++){
            float[] c=cells.get(i);float u=c[3];
            double size=c[0]/(.3+.35*Ease.out(u,0,.5f)),half=size*.82;
            float alpha=.7f*Ease.smooth(u,0,.05f)*(1-Ease.smooth(u,.6f,1));
            HeavyPunchFx.puff(m,at.get(i).add(0,half*.3-.15,0),half,alpha,Math.min(1,u*1.2f),(int)c[4],tint,1+.45f*flash);
        }
    }
    /** The dust's tint by the day's light: the mist's tones (a lilac) turned to a pale blue grey. */
    static int dust(float day){return Math.round(220*day)<<16|Math.round(250*day)<<8|Math.round(236*day);}
    /** Whom it struck as they are thrown back: a smear of light after them (inked round its edge) and a glow on them, a moment long. */
    static void carried(FxTex.Mesh m,Shown s,float since){
        if(since>=.5f)return;
        var world=MinecraftClient.getInstance().world;if(world==null||!(world.getEntityById(s.p.struck()) instanceof LivingEntity e))return;
        Vec3d now=e.getLerpedPos(delta).add(0,e.getHeight()*.55,0),d=now.subtract(s.p.hitAt);double far=d.length();if(far<.8)return;
        Vec3d dir=d.multiply(1/far);int seed=s.seed()+211;
        float a=Ease.smooth(since,.03f,.1f)*(1-Ease.smooth(since,.22f,.5f))*(float)Math.min(1,(far-.8)/.6),wear=Ease.smooth(since,.15f,.5f);
        Vec3d tail=now.subtract(dir.multiply(Math.min(far,2.6)));
        m.stretch(tail,now,.5,Shape.SMEAR_B,ink(.35f*a).worn(wear,.25f).seed(seed));
        m.stretch(tail,now,.5,Shape.SMEAR_B,sky(.7f*a,1.15f).worn(wear,.25f).seed(seed));
        m.sprite(now,.8,0,Shape.GLOW,sky(.3f*a,1.05f));
    }
    /** On a guard: a smaller burst in the guard's blue (inked), a glint, a sharp ring and lines of speed, and sparks thrown aside off it. */
    static void guarded(FxTex.Mesh m,Shown s,float since){
        if(since>=BURST)return;
        Vec3d at=s.p.hitAt,go=s.go(),side=right(go),upv=up(go,side);int seed=s.seed()+17;
        float on=Ease.smooth(since,0,.012f),life=since/BURST,gone=1-Ease.smooth(since,BURST-.04f,BURST);double turn=Ease.hash(seed)*Math.PI*2;
        m.sprite(at,GUARD_HALF,turn,Book.BURST,life,Paint.ink(GUARD_BLUE,.65f*on*gone).seed(seed));
        m.sprite(at,GUARD_HALF,turn,Book.BURST,life,guard(.88f*on*gone,1.12f).seed(seed));
        float k=FxLib.kick(since,0,.07f);
        m.sprite(at,.9*G,0,Shape.GLOW,guard(.45f*k,1.2f));
        m.sprite(at,.7*G,turn*.3,Shape.FLARE,guard(k,1.7f).seed(seed+2));
        m.sprite(at,1.4*G,turn*.7,Shape.RING_LINES,guard(.6f*FxLib.kick(since,0,.1f),1.25f).worn(Ease.smooth(since,.03f,.17f),.2f).seed(seed+3));
        if(since<.24f){
            double r=(.2+.75*SIZE*Ease.out(since,0,.18f))/RING_FRONT;float w=Ease.smooth(since,.05f,.24f);Vec3d c=at.subtract(go.multiply(.1));
            m.plane(c,side.multiply(r),upv.multiply(r),Shape.RING,Paint.ink(GUARD_BLUE,.4f*on).worn(w,.18f).seed(seed+5));
            m.plane(c,side.multiply(r),upv.multiply(r),Shape.RING,guard(.85f*on,1.15f).worn(w,.18f).seed(seed+5));
        }
        if(!m.light())return;
        for(int j=0;j<GUARD_SPARKS;j++){
            float last=.3f+.2f*(float)Ease.hash(seed+j*3);if(since>=last)continue;float u=since/last;
            double ang=Ease.hash(seed+j*5)*Math.PI*2;
            Vec3d d=side.multiply(Math.cos(ang)).add(upv.multiply(Math.sin(ang)*.8)).subtract(go.multiply(.35)).normalize();
            Vec3d q=at.add(d.multiply(.2+(1.2+1.4*Ease.hash(seed+j*7))*Ease.out(u,0,1)));
            m.stretch(q,q.add(d.multiply(.3*(1-.5*u))),.045,Shape.SPARK,guard(on*(1-u*u),1.6f-.4f*u).seed(seed+j));
        }
    }
    /** Where its fist stops in the air having met no one (kept modest): a small burst, a glint, a ring of air square to the punch and streaks shot on ahead. */
    static void air(FxTex.Mesh m,Shown s,float since){
        float length=BURST*.6f;if(since>=length)return;
        float life=since/length,la=Ease.smooth(since,0,.012f);
        Vec3d at=s.p.hitAt,w=s.go(),r=right(w),upv=up(w,r);
        double sc=s.body==null?1:s.body.scale(),turn=Ease.hash(s.seed()+5)*Math.PI*2;int sd=s.seed()+23;
        m.sprite(at,AIR*sc,turn,Book.BURST,life,pale(.75f*la).seed(sd));
        m.sprite(at,AIR*sc,turn,Book.BURST,life,sky(.85f*la,1.15f).seed(sd));
        float kick=la*(1-life)*(1-life);
        m.sprite(at,.5*sc,turn*.3,Shape.FLARE,white(.85f*kick,1.55f).seed(sd+1));
        double R=(.08+.85*sc*Ease.out(life,0,1))/RING_B_FRONT;
        m.plane(at.add(w.multiply(.08)),r.multiply(R),upv.multiply(R),Shape.RING_B,sky(.6f*la*(1-life),1.05f).worn(Ease.smooth(life,.4f,1),.2f).seed(sd+2));
        for(int k=0;k<5;k++){
            double ang=Ease.hash(sd+k*5)*Math.PI*2,spread=k==0?0:.12+.2*Ease.hash(sd+k*7);
            Vec3d d=w.add(r.multiply(Math.cos(ang)*spread)).add(upv.multiply(Math.sin(ang)*spread)).normalize();
            Vec3d q=at.add(d.multiply(.1+(.8+.7*Ease.hash(sd+k*11))*sc*Ease.out(life,0,1)));
            m.stretch(q,q.add(d.multiply(.5*sc)),.04*sc,Shape.STREAK,(k==0?white(.65f*la*(1-life),1.3f):sky(.55f*la*(1-life),1.2f)).seed(sd+k+3));
        }
    }

    // ───────────────────────────── the plain version (no textured effects) ─────────────────────────────

    private static float plain(Shown s){
        float since=s.since();
        if(since<0||since>=BURST||s.p.hitAt==null||s.p.struck()>=0&&s.p.did()==StoneFreePunch.NOBODY)return 0;
        return Ease.smooth(since,0,.012f)*(float)Math.pow(1-since/BURST,.7);
    }
    /** Dark ink under the light (only when the textured effects cannot be drawn): its blow's burst. */
    static void alpha(EffectMesh m){
        if(FRAME.isEmpty()||FxTex.ready())return;
        for(var s:FRAME){
            float a=plain(s);if(a<=0)continue;
            double size=s.p.struck()>=0?.62:.4;
            StandPunchFx.burst(m,s.p.hitAt,size*1.14,.36,10,s.seed(),StoneRushFx.INK,StoneRushFx.INK,.62f*a,.62f*a);
        }
    }
    /** The light (only when the textured effects cannot be drawn): its blow's burst and a ring. */
    static void additive(EffectMesh m){
        if(FRAME.isEmpty()||FxTex.ready())return;
        for(var s:FRAME){
            float a=plain(s);if(a<=0)continue;
            boolean g=s.p.guarded();double size=s.p.struck()>=0?.62:.4;float u=s.since()/BURST;
            Vec3d go=s.go(),side=right(go),upv=up(go,side);
            StandPunchFx.burst(m,s.p.hitAt,size,.36,10,s.seed(),g?StoneRushFx.GUARD_PALE:StoneRushFx.PALE,g?StoneRushFx.GUARD_FLAT:StoneRushFx.BLUEC,.85f*a,.75f*a);
            m.softDisc(s.p.hitAt,size*.8,StoneRushFx.DEEP,.28f*a);
            FxLib.ringPlane(m,s.p.hitAt.add(go.multiply(.1)),side,upv,.18+.75*Ease.out(u,0,1),.07,g?StoneRushFx.GUARD_FLAT:StoneRushFx.BLUEC,.6f*a*(1-u));
        }
    }

    // ───────────────────────────── the light it casts ─────────────────────────────

    /** The effect layer: its gathering light, its fist in flight and its blow light the world round them. */
    static void frame(FxFrame f,Vec3d camera){
        for(var s:FRAME){
            if(s.body!=null&&s.t<StonePunch.THROWN){
                float a=StonePunch.charge(s.p,s.t);
                if(a>.01f)f.light(on(StonePunch.fist(s.p,s.t),s.body),0x9fdcff,4.5,1.1f*a);
            }
            if(s.body!=null&&s.arm()&&s.t>=StonePunch.RUN&&s.p.reach>.05f&&!s.p.landed()&&Float.isNaN(s.p.stopped()))
                f.light(s.p.fist,0xb4e6ff,4,.9f*Ease.smooth(s.t,StonePunch.RUN,StonePunch.RUN+.06f));
            float since=s.since();
            if(since>=0&&since<BURST&&s.p.hitAt!=null&&!(s.p.struck()>=0&&s.p.did()==StoneFreePunch.NOBODY)){
                float a=Ease.smooth(since,0,.015f)*(float)Math.pow(1-since/BURST,.8);
                boolean met=s.met(),g=s.p.guarded();
                f.light(s.p.hitAt,g?0xb8c8ff:0xc8ecff,met?(g?6:9):5,(met?(g?1.6f:3f):1.2f)*a);
            }
        }
    }
}
