package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.EffectMesh;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Book;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Paint;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import dev.sangwoo.celestialfall.client.vfx.FxToss;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.DiamondRushFx.RING_B_FRONT;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.on;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.right;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.up;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.way;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.BLUE;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.ink;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.light;

/**
 * The light of Stone Free's strong punch (2.200.0, its R: "팔 중간이 실로 변하고 늘려서 주먹이 적을 맞추는거야"), drawn as its
 * rush's is ({@link StoneRushFx}: the textured effects, in the blue of its body, each piece painted light or ink and
 * moving within itself; not large, nothing over the whole screen). The arm and its cord are the model's own (drawn by
 * StoneFreeRenderer); this is only the light round them:
 * <ul>
 * <li>as it winds up, light drawn in to its cocked fist: a swirl, a glow and a glint, and motes running in to it;
 * <li>as its fist flies out on the cord, a smear of light after it (inked round its edge) and streaks of air past it,
 * worn away from their tails once it lands, and glints running out along the cord;
 * <li>where it lands on someone, a heavy blow's burst on them as the rush's heavy fists' (StoneRushFx.struck: a glint, a
 * ring of air square to the punch, a ring of pressure, light sprayed out of their back; a guard's deeper blue on a
 * guard) and sparks that fall, bounce and skid to rest;
 * <li>where it stops in the air having met no one, a smaller burst and a ring, as a fist of its rush's that meets no one;
 * <li>as the cord is wound back in, glints running home along it.
 * </ul>
 * Its gathering light and its blow light the world round them a little. Every piece is a function of the punch's clock.
 * Should the textured effects not be drawable, a plain burst is drawn flat on the effect layer where it lands instead.
 */
final class StonePunchFx {
    private StonePunchFx(){}
    /** Seconds: how long its blow's burst plays and its sparks fly; how long its smear takes to wear away once it lands. */
    static final float BURST=.42f,SPARKS=.8f,WEAR=.17f;
    /** How big its blow's burst on whom it lands is (blocks; a rush's heavy fist's is .78), and the one in the air. */
    static final double HIT=.86,AIR=.5;
    static final int SPARK_COUNT=10,GLINTS=6;

    record Shown(UUID user,StonePunch.Punch p,float t,StandPresence.Body body){
        int seed(){return p.seed();}
        Vec3d go(){return way(p.yaw());}
        /** Whether its arm was drawn this frame (its shoulder, its knuckles and where they are thrown to are this frame's). */
        boolean arm(){return StonePunch.drawn(p);}
        /** Seconds since its blow landed (negative: not yet, or never). */
        float since(){return p.landed()&&Float.isNaN(p.stopped())?t-p.landedAt():-1;}
    }
    private static final List<Shown> FRAME=new ArrayList<>();

    /** Gathers this frame's strong punches (within 96 blocks of the camera); returns whether any show. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        FRAME.clear();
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
            if(s.body!=null){charge(m,s);if(s.arm()){flight(m,s);glints(m,s);}}
            float since=s.since();
            if(since<0||s.p.hitAt==null)continue;
            if(s.p.struck()>=0&&s.p.did()!=dev.sangwoo.celestialfall.stand.StoneFreePunch.NOBODY){struck(m,s,since);sparks(m,s,since);}
            else if(s.p.struck()<0)air(m,s,since);
        }
    }
    /** While it winds up: light drawn in to its cocked fist. */
    static void charge(FxTex.Mesh m,Shown s){
        float t=s.t;if(t>=StonePunch.THROWN)return;
        float a=StonePunch.charge(s.p,t);if(a<=.002f)return;
        Vec3d p=on(StonePunch.fist(s.p,t),s.body);
        double sc=s.body.scale();int seed=s.seed();
        float build=Ease.smooth(t,.05f,StonePunch.LOAD),pulse=.5f+.5f*(float)Math.sin(t*46);
        m.sprite(p,(.34+.24*build+.03*pulse)*sc,-t*1.4,Book.SWIRL,(t-.05f)*2.4f,light(.66f*a,1.1f+.3f*build).seed(seed+61));
        m.sprite(p,(.26+.16*build+.04*pulse)*sc,0,Shape.GLOW,light(.3f*a,1.05f));
        m.sprite(p,(.18+.22*build+.04*pulse)*sc,t*1.4,Shape.FLARE,light(.75f*a,1.4f).seed(seed));
        // motes of light drawn in to it, each a streak that runs faster as it nears
        for(int k=0;k<10;k++){
            float born=.06f+(StonePunch.LOAD-.06f-.2f)*(float)Ease.hash(seed+k*3),u=(t-born)/.2f;if(u<0||u>=1)continue;
            double az=Ease.hash(seed+k*5)*Math.PI*2+u*1.4,el=(Ease.hash(seed+k*7)-.5)*2.2,r=(1.2*(1-u)*(1-u)*(.5+.5*Ease.hash(seed+k*11))+.1)*sc;
            Vec3d d=new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
            Vec3d head=p.add(d.multiply(r)),tail=p.add(d.multiply(r+(.12+.34*u)*sc));
            float al=a*(float)Math.sin(Math.PI*Math.min(1,u*1.15+.15));
            m.stretch(tail,head,(.035+.02*u)*sc,Shape.SPARK,light(al,1.3f).seed(seed+k));
        }
    }
    /** As its fist flies out on the cord: a smear of light after it (inked round its edge) and streaks of air past it, worn away from their tails once it lands. */
    static void flight(FxTex.Mesh m,Shown s){
        float t=s.t,from=StonePunch.RUN+.02f;if(t<from)return;
        var p=s.p;
        float a=Ease.smooth(t,from,from+.05f);
        if(!Float.isNaN(p.stopped()))a*=1-Ease.smooth(t,p.stopped(),p.stopped()+.06f);
        float wear=p.landed()?Ease.smooth(t,p.landedAt()-.005f,p.landedAt()+WEAR):Ease.smooth(t,StonePunch.CONTACT+.1f,StonePunch.CONTACT+.1f+WEAR);
        if(a<=0||wear>=1)return;
        Vec3d along=p.fist.subtract(p.shoulder);double far=along.length();if(far<.4)return;
        Vec3d dir=along.multiply(1/far);
        // no longer than a few blocks behind the fist: a long cord is not all alight
        double len=Math.min(far*.8,3.2);
        Vec3d head=p.fist.add(dir.multiply(.14)),tail=p.fist.subtract(dir.multiply(len));
        double sc=s.body.scale();int seed=s.seed();
        m.stretch(tail,head,.26*sc,Shape.SMEAR,ink(.4f*a).worn(wear,.25f).seed(seed+3));
        m.stretch(tail,head,.26*sc,Shape.SMEAR,light(.78f*a,1.2f).worn(wear,.25f).seed(seed+3));
        Vec3d side=right(dir),upv=up(dir,side);
        for(int k=0;k<4;k++){
            double ang=k*Math.PI*.5+Ease.hash(seed+k*13)*.6,rad=(.15+.1*Ease.hash(seed+k*17))*sc;
            Vec3d off=side.multiply(Math.cos(ang)*rad).add(upv.multiply(Math.sin(ang)*rad));
            m.stretch(tail.add(off).add(dir.multiply(len*.2)),head.add(off),.028*sc,k%2==0?Shape.STREAK:Shape.STREAK_B,light(.5f*a,1.25f).worn(wear,.2f).seed(seed+k*5));
        }
    }
    /** Glints running along the cord: out with the fist as it flies, home as it is wound back in. */
    static void glints(FxTex.Mesh m,Shown s){
        var p=s.p;float t=s.t;if(!m.light()||p.reach<=.02f)return;
        Vec3d along=p.fist.subtract(p.shoulder);double far=along.length();if(far<1.2)return;
        Vec3d dir=along.multiply(1/far);
        boolean home=t>=StonePunch.HELD;
        float a=Math.min(1,p.reach*3)*(home?.8f:.6f);
        double sc=s.body.scale();int seed=s.seed();
        for(int k=0;k<GLINTS;k++){
            float period=.28f+.14f*(float)Ease.hash(seed+k*7),u=((t+(float)Ease.hash(seed+k*11)*period)%period)/period;
            double at=home?1-u:u;
            // (clear of the arm's ends: the cord is only the middle of it)
            Vec3d q=p.shoulder.add(dir.multiply(far*(.12+.76*at)));
            float al=a*(float)Math.sin(Math.PI*u);
            m.stretch(q,q.add(dir.multiply((home?-.3:.3)*sc)),.03*sc,Shape.SPARK,light(al,1.35f).seed(seed+k*3));
        }
    }
    /** Where it lands on someone: a heavy blow's burst on them, as its rush's heavy fists' (a guard's blue on a guard). */
    static void struck(FxTex.Mesh m,Shown s,float since){
        if(since>=BURST)return;
        var p=s.p;
        StoneRushFx.struck(m,new DiamondRushFx.Hit(p.hitAt,HIT,since,since/BURST,s.go(),p.guarded(),p.struckFeet==null?p.hitAt.y-1:p.struckFeet.y,s.seed()+17,0,true));
    }
    /** Sparks out of the blow on whom it struck (none off a guard): thrown on along it and aside, slowed by the air, falling, bouncing on their floor and skidding to rest. */
    static void sparks(FxTex.Mesh m,Shown s,float since){
        var p=s.p;if(!m.light()||p.guarded()||since>=SPARKS)return;
        Vec3d go=s.go(),side=right(go),upv=up(go,side);double floor=(p.struckFeet==null?p.hitAt.y-1:p.struckFeet.y)+.03;
        for(int k=0;k<SPARK_COUNT;k++){
            int sd=s.seed()+k*17;
            float life=.4f+.3f*(float)Ease.hash(sd+51);if(since>=life)continue;
            double az=(Ease.hash(sd+53)-.5)*2.6,el=(Ease.hash(sd+57)-.3)*1.5,speed=2.6+3.6*Ease.hash(sd+59);
            Vec3d d=go.multiply(Math.cos(el)*Math.cos(az)).add(side.multiply(Math.cos(el)*Math.sin(az))).add(upv.multiply(Math.sin(el))).normalize();
            HeavyPunchFx.spark(m,FxToss.over(p.hitAt.add(go.multiply(.3)),d.multiply(speed),3.0,17,floor,.36,.6),since,life,BLUE,Ease.smooth(since,0,.01f),sd,.035);
        }
    }
    /** Where its fist stops in the air having met no one: a small burst, a glint, a ring of air square to the punch and a streak shot on ahead. */
    static void air(FxTex.Mesh m,Shown s,float since){
        float length=BURST*.6f;if(since>=length)return;
        float life=since/length,la=Ease.smooth(since,0,.012f);
        Vec3d at=s.p.hitAt,w=s.go(),r=right(w),upv=up(w,r);
        double sc=s.body==null?1:s.body.scale(),turn=Ease.hash(s.seed()+5)*Math.PI*2;int sd=s.seed()+23;
        m.sprite(at,AIR*sc,turn,Book.BURST,life,ink(.6f*la).seed(sd));
        m.sprite(at,AIR*sc,turn,Book.BURST,life,light(.85f*la,1.15f).seed(sd));
        float kick=la*(1-life)*(1-life);
        m.sprite(at,.34*sc,turn*.3,Shape.FLARE,light(.85f*kick,1.55f).seed(sd+1));
        double R=(.06+.5*sc*Ease.out(life,0,1))/RING_B_FRONT;
        m.plane(at.add(w.multiply(.08)),r.multiply(R),upv.multiply(R),Shape.RING_B,light(.55f*la*(1-life),1.05f).worn(Ease.smooth(life,.4f,1),.2f).seed(sd+2));
        Vec3d q=at.add(w.multiply(.1+.9*sc*Ease.out(life,0,1)));
        m.stretch(q,q.add(w.multiply(.45*sc)),.04*sc,Shape.STREAK,light(.6f*la*(1-life),1.2f).seed(sd+3));
    }

    // ───────────────────────────── the plain version (no textured effects) ─────────────────────────────

    private static float plain(Shown s){
        float since=s.since();
        if(since<0||since>=BURST||s.p.hitAt==null||s.p.struck()>=0&&s.p.did()==dev.sangwoo.celestialfall.stand.StoneFreePunch.NOBODY)return 0;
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

    /** The effect layer: its gathering light and its blow light the world round them a little. */
    static void frame(FxFrame f,Vec3d camera){
        for(var s:FRAME){
            if(s.body!=null&&s.t<StonePunch.THROWN){
                float a=StonePunch.charge(s.p,s.t);
                if(a>.01f)f.light(on(StonePunch.fist(s.p,s.t),s.body),0x8fd8ff,4,.9f*a);
            }
            float since=s.since();
            if(since>=0&&since<BURST&&s.p.hitAt!=null&&!(s.p.struck()>=0&&s.p.did()==dev.sangwoo.celestialfall.stand.StoneFreePunch.NOBODY)){
                float a=Ease.smooth(since,0,.015f)*(float)Math.pow(1-since/BURST,.8);
                boolean on=s.p.struck()>=0;
                f.light(s.p.hitAt,s.p.guarded()?0xb8c8ff:0xb4e6ff,on?7:5,(on?2.2f:1.2f)*a);
            }
        }
    }
}
