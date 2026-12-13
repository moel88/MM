package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import dev.sangwoo.celestialfall.client.vfx.FxMeshes;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Book;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Paint;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import dev.sangwoo.celestialfall.client.vfx.FxToss;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

/**
 * Star Platinum's heavy punch (R) drawn with the textured effects (2.167.0, user request: "지금 모든 캐릭터들 이펙트
 * 규모가 너무 작고 퀄리티도 별로 안 좋은데 …", "내가 원하는건 너무 큰 이펙트가 아니고 퀄리티가 좋게 나오는거야", then
 * "여기서 더 퀄리티를 올리는 방법 있어? 아예 진짜 고퀄로 가고 싶거든 나는": the first skill drawn this way, a draft, the
 * second). Its times and its size are those of its flat effects (StandPunchFx: the same moments, the same reach); what it
 * is drawn with is not. Every piece is painted light, ink or matte (FxTex), and moves within itself: shapes that are
 * played as flipbooks, light that runs along shapes in the round, things thrown that fly as thrown things do.
 * <p>
 * While it coils: light drawn in to the cocked fist, turning in round it (a flipbook), a glint at its heart, motes
 * streaking in, rings of air closing, short bolts crackling; the world round it lit by it as it gathers. As it strikes:
 * wind wound round the fist's way in three ribbons, turning fast and narrowing to the fist as a drill does, its light
 * running on to it; a smear of light following the fist out. As it lands: an impact burst played as it happens (its
 * spikes shooting out, breaking from their roots and flying on as shards, its heart going out), inked; a shock wave of
 * flowing light opening round the punch's line, its streaks swirling round it; a cone of air blasting on ahead, its light
 * running out along it, seen at its rims; a dome of air, its light running out from its front; sparks flying, slowed by
 * the air, falling, bouncing on the floor and skidding to rest; embers rising and flickering out; whom it struck
 * bursting with light; the dust of thrown lumps of it rolling out and wearing away (flipbooks on crossed planes fixed in
 * the world), lit by the blow's flash as it lands. The guard it breaks still shatters as before (StandPunchFx.shatter);
 * its scuff and chunks are as before.
 */
final class HeavyPunchFx {
    private HeavyPunchFx(){}
    static final Vec3d UP=new Vec3d(0,1,0);
    static final FxTex.Palette STAR=FxTex.Palette.STAR,GOLD=FxTex.Palette.GOLD,MIST=FxTex.Palette.MIST;
    /** The heavy punch's size (StandPunchFx.SIZE[5]) and how much larger its finishing light is (StandPunchFx.HEAVY_SCALE). */
    static final double SIZE=2.6,G=1.3;
    /** Where each ring shape's front lies (of its half). */
    static final double RING_FRONT=.8,RING_B_FRONT=.76,RING_SOFT_FRONT=.66;
    /** The burst flipbook's half (its spikes reach .81 of it: as far as the flat burst's did). */
    static final double BURST_HALF=SIZE*1.25*.95*1.15;

    static Paint light(float alpha,float heat){return Paint.light(STAR,alpha,heat);}
    static Paint ink(float alpha){return Paint.ink(STAR,alpha);}
    static Paint flow(float heat){return Paint.flow(STAR,1,heat);}

    /** Everything of one heavy punch this frame, in either pass (the mesh draws only what is its own). */
    static void draw(FxTex.Mesh m,StandPunchFx.Shown s){
        float t=s.t(),hit=s.hit();
        charge(m,s,t,hit);
        strike(m,s,t,hit);
        if(t<hit-.01f||s.blow()==null)return;
        impact(m,s,t,hit);
        finisher(m,s,t,hit);
        dust(m,s,t,hit);
    }

    // ───────────────────────────── the coil ─────────────────────────────

    /** The cocked fist now (between its wound place and its blow, as it strikes). */
    static Vec3d cocked(StandPunchFx.Shown s,float t){
        int combo=s.combo();
        return StandPunchFx.windFist(combo,s.body()).lerp(StandPunchFx.fist(combo,s.body()),StandPunch.striking(s.seen().punch,t));
    }
    /** How strongly it gathers (0 before 0.1 s, gone as the blow lands) and how far it has (0..1). */
    static float gathering(float t,float hit){return Ease.smooth(t,.1f,.2f)*(1-Ease.smooth(t,hit-.03f,hit+.01f));}

    /** While it coils (from 0.1 s to the blow): the light gathering into the cocked fist. */
    static void charge(FxTex.Mesh m,StandPunchFx.Shown s,float t,float hit){
        if(s.body()==null||t>=hit+.01f)return;
        int seed=s.seed();
        Vec3d p=cocked(s,t);
        float a=gathering(t,hit);if(a<=0)return;
        float build=Ease.smooth(t,.1f,hit-.06f),pulse=.5f+.5f*(float)Math.sin(t*46);
        // light drawn in to it, turning in round the fist (a flipbook, looping), itself turned slowly on
        m.sprite(p,(.62+.48*build+.06*pulse)*G,-t*1.3,Book.SWIRL,(t-.1f)*2.2f,light(.8f*a,1.15f+.35f*build).seed(seed+61));
        // the light in the fist: a glow and a glint, swelling as the coil tightens
        m.sprite(p,(.45+.3*build+.08*pulse)*G,0,Shape.GLOW,light(.4f*a,1.05f));
        m.sprite(p,(.35+.4*build+.07*pulse)*G,t*1.4,Shape.FLARE,light(.85f*a,1.45f).seed(seed));
        // motes of light drawn in to it, each a streak that runs faster as it nears
        for(int k=0;k<22;k++){
            float born=.1f+(hit-.1f-.24f)*(float)Ease.hash(seed+k*3),u=(t-born)/.24f;if(u<0||u>=1)continue;
            double az=Ease.hash(seed+k*5)*Math.PI*2+u*1.6,el=(Ease.hash(seed+k*7)-.5)*2.4,r=2.3*G*(1-u)*(1-u)*(.5+.5*Ease.hash(seed+k*11))+.14;
            Vec3d d=new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
            Vec3d head=p.add(d.multiply(r)),tail=p.add(d.multiply(r+.2+.55*u));
            float al=a*(float)Math.sin(Math.PI*Math.min(1,u*1.15+.15));
            m.stretch(tail,head,.055+.03*u,Shape.SPARK,(k%5==0?Paint.light(GOLD,al,1.3f):light(al,1.35f)).seed(seed+k));
        }
        // rings of air closing on the fist, square to the punch, faster and brighter as they close
        Vec3d w=StandPunchFx.way(s.body().yaw()),side=StandPunchFx.right(w);
        for(int k=0;k<5;k++){
            float at=.12f+.075f*k,end=at+.2f;if(t<at||t>=end||end>hit)continue;
            float u=Ease.in(t,at,end);double r=(.18+1.6*(1-u))/RING_B_FRONT;
            m.plane(p,side.multiply(r),UP.multiply(r),Shape.RING_B,light(a*.8f*Ease.smooth(t,at,at+.05f)*(.35f+.65f*u),1.15f).seed(seed+k*7));
        }
        // short bolts crackling round it (a new set fifteen times a second), more as it tightens
        if(build>.25f){
            int frame=(int)Math.floor(t*15);float on=a*Ease.unit(build,.25f,.8f);
            for(int k=0;k<4;k++){
                int n=seed+frame*31+k*17;
                double az=Ease.hash(n)*Math.PI*2,el=(Ease.hash(n+1)-.5)*2.2,len=(.4+.45*Ease.hash(n+2))*G;
                Vec3d d=new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
                Shape bolt=k%3==0?Shape.BOLT_A:k%3==1?Shape.BOLT_B:Shape.BOLT_C;
                m.stretch(p.add(d.multiply(.12)),p.add(d.multiply(.12+len)),len*.16,bolt,light(.9f*on,1.6f).seed(n));
            }
        }
    }

    // ───────────────────────────── the strike ─────────────────────────────

    /**
     * As it strikes: wind wound round the fist's way (three ribbons turning fast, narrowing to the fist as a drill does,
     * their light running on to it), a smear of light following the fist out (inked round its edge) and streaks of air
     * past the arm; all wearing away from their tails as the blow lands.
     */
    static void strike(FxTex.Mesh m,StandPunchFx.Shown s,float t,float hit){
        if(s.body()==null)return;
        int combo=s.combo();float from=StandPunch.strikeFrom(combo);
        float a=Ease.smooth(t,from,from+.03f);if(a<=0)return;
        float wear=Ease.smooth(t,hit-.005f,hit+.17f);if(wear>=1)return;
        Vec3d start=StandPunchFx.windFist(combo,s.body()),end=s.blow()!=null?s.blow().fist():cocked(s,t);
        Vec3d along=end.subtract(start);if(along.lengthSquared()<1e-4)return;
        Vec3d dir=along.normalize(),tail=start.add(along.multiply(.04)),head=end.add(dir.multiply(.3));
        // the wind: three ribbons round the fist's way, turning on fast, their light running on to the fist
        float spin=(t-from)*16f,run=(t-from)*9f,windWear=Ease.smooth(t,hit-.005f,hit+.2f);
        Vec3d wa=start.add(along.multiply(.02)),wb=end.add(dir.multiply(.45));
        for(int k=0;k<3;k++)
            FxMeshes.helix(m,wa,wb,.46*G,.14*G,1.7,spin+k*Math.PI*2/3,.16*G,run+k*.37f,(k==0?.9f:.7f)*a,flow(1.25f).worn(windWear,.22f).seed(s.seed()+71+k*5),40);
        double half=.3*SIZE;
        m.stretch(tail,head,half,Shape.SMEAR,ink(.6f*a).worn(wear,.25f).seed(s.seed()+3));
        m.stretch(tail,head,half,Shape.SMEAR,light(.8f*a,1.2f).worn(wear,.25f).seed(s.seed()+3));
        Vec3d r=StandPunchFx.right(StandPunchFx.way(s.body().yaw())),upv=StandPunchFx.up(dir,r);
        for(int k=0;k<5;k++){
            double off=(Ease.hash(k*7+combo)-.5)*.56*SIZE,lift=(Ease.hash(k*11+combo)-.5)*.44*SIZE,len=(.8+.9*Ease.hash(k*13+combo))*.6*SIZE;
            Vec3d q=end.add(r.multiply(off)).add(upv.multiply(lift)).subtract(dir.multiply(.12));
            m.stretch(q.subtract(dir.multiply(len)),q,.05*SIZE,Shape.STREAK,light(.55f*a,1.1f).worn(wear,.2f).seed(s.seed()+k*13+5));
        }
    }

    // ───────────────────────────── the blow ─────────────────────────────

    /** As it lands: the burst, the flash, speed lines, the shock waves, the blast ahead, sparks and embers, and whom it struck. */
    static void impact(FxTex.Mesh m,StandPunchFx.Shown s,float t,float hit){
        Vec3d p=s.blow().fist(),go=s.blow().way(),side=s.blow().right(),up=StandPunchFx.up(go,side);
        int seed=s.seed();
        float on=Ease.smooth(t,hit-.01f,hit+.01f);
        double turn=Ease.hash(seed)*Math.PI*2;
        // the burst, played as it happens (spikes shooting out, breaking off and flying on as shards, the heart going out), inked
        float life=(t-hit)/.42f,gone=1-Ease.smooth(t,hit+.38f,hit+.44f);
        if(on*gone>0&&life<1){
            m.sprite(p,BURST_HALF,turn,Book.BURST,life,ink(.85f*on*gone).seed(seed));
            m.sprite(p,BURST_HALF,turn,Book.BURST,life,light(.95f*on*gone,1.2f).seed(seed));
        }
        // the flash: a glow and a glint, a moment long
        float k=StandPunchFx.kick(t,hit,.07f);
        m.sprite(p,1.5*G,0,Shape.GLOW,light(.55f*k,1.35f));
        m.sprite(p,1.15*G,turn*.3,Shape.FLARE,light(k,1.8f).seed(seed+2));
        // speed lines round the blow
        float lines=StandPunchFx.kick(t,hit,.1f);
        m.sprite(p,2.2*G,turn*.7,Shape.RING_LINES,light(.7f*lines,1.3f).worn(Ease.smooth(t,hit+.03f,hit+.17f),.2f).seed(seed+3));
        // shock rings opening round the punch's line, one quick and sharp (inked) breaking into arcs, and a shock wave of
        // flowing light inside it, its streaks swirling round it as it opens
        float u1=Ease.unit(t,hit,hit+.22f);
        if(u1<1){
            double r=(.2+1.35*SIZE*Ease.out(t,hit,hit+.16f))/RING_FRONT;Vec3d c=p.add(go.multiply(.15));
            float w1=Ease.smooth(t,hit+.05f,hit+.22f);
            m.plane(c,side.multiply(r),up.multiply(r),Shape.RING,ink(.45f*on).worn(w1,.18f).seed(seed+5));
            m.plane(c,side.multiply(r),up.multiply(r),Shape.RING,light(.9f*on,1.2f).worn(w1,.18f).seed(seed+5));
        }
        float uw=Ease.unit(t,hit,hit+.28f);
        if(uw<1){
            double r1=.3+1.25*SIZE*Ease.out(t,hit,hit+.2f),r0=r1*.78;
            FxMeshes.ring(m,p.add(go.multiply(.25)),side,up,r0,r1,(t-hit)*7f,3,.45f*on*(1-Ease.smooth(t,hit+.12f,hit+.28f)),flow(.9f).worn(Ease.smooth(t,hit+.06f,hit+.26f),.2f).seed(seed+81),56);
        }
        blast(m,s,p,t,hit,on);
        sparks(m,s,p,go,side,up,t,hit,on);
        embers(m,s,p,go,side,up,t,hit,on);
        // whom it struck: a burst on them (played as the blow's is, a little after it), a glow, a ring round them and a spray of light out of their backs
        for(var c:StandPunchFx.struck(s)){
            float uc=Ease.unit(t,hit,hit+.3f);if(uc>=1)break;
            double turn2=turn+1.3;float lc=(t-hit)/.34f;
            if(lc<1){
                m.sprite(c,BURST_HALF*.7,turn2,Book.BURST,lc,ink(.65f*on).seed(seed+17));
                m.sprite(c,BURST_HALF*.7,turn2,Book.BURST,lc,light(.8f*on,1.1f).seed(seed+17));
            }
            m.sprite(c,.9*G,0,Shape.GLOW,light(.4f*on*(1-uc),1.15f));
            double R=(.35+1.6*SIZE*Ease.out(t,hit,hit+.22f))/RING_B_FRONT;
            m.plane(c,side.multiply(R),up.multiply(R),Shape.RING_B,light(.55f*on,1.1f).worn(Ease.smooth(t,hit+.08f,hit+.3f),.2f).seed(seed+19));
            float sp=on*(1-Ease.smooth(t,hit+.06f,hit+.3f));
            if(sp>0)for(int j=0;j<15;j++){
                double ang=Ease.hash(j*5+seed+3)*Math.PI*2,spread=.15+.4*Ease.hash(j*7+seed);
                Vec3d d=go.add(side.multiply(Math.cos(ang)*spread)).add(up.multiply(Math.sin(ang)*spread)).normalize();
                double len=(.7+1.4*Ease.hash(j*11+seed))*SIZE*Ease.out(t,hit,hit+.16f);
                Vec3d q=c.add(d.multiply(.25+len*.45));
                m.stretch(q,q.add(d.multiply(len*.55)),.05*SIZE,Shape.STREAK,(j%5==0?Paint.light(GOLD,sp,1.3f):light(sp,1.3f)).worn(Ease.smooth(t,hit+.1f,hit+.3f),.2f).seed(seed+j*3));
            }
        }
    }
    /**
     * The air blasted on ahead of the fist: a cone of it, its light running out along it and seen at its rims, a few
     * streaks shot out along the punch, and a ring of pressure running on along it.
     */
    static void blast(FxTex.Mesh m,StandPunchFx.Shown s,Vec3d p,float t,float hit,float on){
        float a=on*(1-Ease.smooth(t,hit+.08f,hit+.3f));if(a<=0)return;
        int seed=s.seed();
        Vec3d go=s.blow().ahead(),side=StandPunchFx.right(go),up=StandPunchFx.up(go,side);
        double length=(1.5+.45*5)*SIZE*.82*.7;float grow=Ease.out(t,hit,hit+.12f),wear=Ease.smooth(t,hit+.1f,hit+.3f);
        double l=Math.max(.05,length*grow);
        FxMeshes.cone(m,p.add(go.multiply(.1)),go,l,.12,.12+l*.24,(t-hit)*9f,.75f*a,flow(1.1f).worn(wear,.2f).seed(seed+91),18,32);
        for(int k=0;k<8;k++){
            double ang=Ease.hash(k*5+seed+31)*Math.PI*2,spread=.06+.3*Ease.hash(k*7+seed+37);
            Vec3d d=go.add(side.multiply(Math.cos(ang)*spread)).add(up.multiply(Math.sin(ang)*spread)).normalize();
            double reach=length*(.45+.55*Ease.hash(k*11+seed+41))*grow;
            m.stretch(p.add(d.multiply(.1+reach*.4)),p.add(d.multiply(.1+reach)),.06*SIZE,k%4==0?Shape.STREAK_B:Shape.STREAK,light(.7f*a,1.25f).worn(wear,.2f).seed(seed+k*3+1));
        }
        float ur=Ease.unit(t,hit,hit+.2f);
        if(ur<1){Vec3d o=p.add(go.multiply(.2+length*.85*Ease.out(t,hit,hit+.2f)));double R=(.3+.7*ur)*SIZE/RING_SOFT_FRONT;
            m.plane(o,side.multiply(R),up.multiply(R),Shape.RING_SOFT,light(.7f*on*(1-ur),1.1f).seed(seed+9));}
    }
    /** Sparks thrown out ahead of the blow: slowed by the air, falling, bouncing on the floor and skidding to rest; some gold. */
    static void sparks(FxTex.Mesh m,StandPunchFx.Shown s,Vec3d p,Vec3d go,Vec3d side,Vec3d up,float t,float hit,float on){
        float age=t-hit;if(age<0||age>=.9f)return;
        int seed=s.seed();double floor=s.blow().feet().y+.03;
        for(int k=0;k<34;k++){
            float life=.5f+.38f*(float)Ease.hash(k*3+seed+51);if(age>=life)continue;
            double az=(Ease.hash(k*5+seed+53)-.5)*2.6,el=(Ease.hash(k*7+seed+57)-.35)*1.6,speed=(3+5*Ease.hash(k*11+seed+59))*SIZE*.8*.62;
            Vec3d d=go.multiply(Math.cos(el)*Math.cos(az)).add(side.multiply(Math.cos(el)*Math.sin(az))).add(up.multiply(Math.sin(el))).normalize();
            spark(m,FxToss.over(p,d.multiply(speed),3.0,17,floor,.36,.6),age,life,k%4==0?GOLD:STAR,on,seed+k,.045);
        }
    }
    /** A spark where its throw has it now: drawn out along its way by how far it goes in a thirtieth of a second (a point of light as it lies), cooling and wearing from its tail. */
    static void spark(FxTex.Mesh m,FxToss toss,float age,float life,FxTex.Palette palette,float on,int seed,double width){
        float u=age/life;if(u<0||u>=1)return;
        double[] q=toss.at(age);
        Vec3d at=new Vec3d(q[0],q[1],q[2]),vel=new Vec3d(q[3],q[4],q[5]);double vl=vel.length();
        Vec3d dir=vl>1e-3?vel.multiply(1/vl):new Vec3d(toss.vx(),0,toss.vz()).lengthSquared()>1e-8?new Vec3d(toss.vx(),0,toss.vz()).normalize():new Vec3d(1,0,0);
        double len=Math.max(.05,Math.min(.7,vl*.035));
        m.stretch(at.subtract(dir.multiply(len)),at,width*(.55+.45*(1-u)),Shape.SPARK,Paint.light(palette,(1-u*u)*on,1.65f-.55f*u).worn(Ease.smooth(u,.6f,1),.2f).seed(seed));
    }
    /** Embers rising from the blow, slowed by the air, flickering out. */
    static void embers(FxTex.Mesh m,StandPunchFx.Shown s,Vec3d p,Vec3d go,Vec3d side,Vec3d up,float t,float hit,float on){
        float age=t-hit;if(age<0||age>=1.3f)return;
        int seed=s.seed();
        for(int k=0;k<16;k++){
            float life=.75f+.5f*(float)Ease.hash(k*13+seed+601);if(age>=life)continue;float u=age/life;
            double az=Ease.hash(k*5+seed+603)*Math.PI*2,speed=1.2+2.6*Ease.hash(k*11+seed+609);
            Vec3d d=go.multiply(.7).add(side.multiply(Math.cos(az))).add(up.multiply(Math.sin(az)*.6+.45)).normalize();
            double[] q=FxToss.free(p.add(d.multiply(.25)),d.multiply(speed),2.4,-1.3).at(age);
            float flick=.62f+.38f*(float)Math.sin(age*(24+3*(k%5))+k*2.1);
            float al=on*(float)Math.pow(1-u,1.4)*flick*Ease.smooth(age,0,.05f);
            m.sprite(new Vec3d(q[0],q[1],q[2]),(.07+.05*Ease.hash(k+seed))*(1-.4*u),age*3+k,Shape.FLARE_B,Paint.light(k%3==0?GOLD:STAR,al,1.5f-.5f*u).seed(seed+k*7));
        }
    }

    // ───────────────────────────── the finisher ─────────────────────────────

    /** The dome, six rings racing on, the lance, the ground's ripple, more sparks, and whom it threw trailing light. */
    static void finisher(FxTex.Mesh m,StandPunchFx.Shown s,float t,float hit){
        Vec3d p=s.blow().fist(),go=s.blow().way(),side=s.blow().right(),up=StandPunchFx.up(go,side);
        int seed=s.seed();
        float in=Ease.smooth(t,hit-.01f,hit+.012f);
        // the dome: a cap of air opening round the blow, its light running out from its front, seen at its rims; a ring at its edge breaking into arcs
        if(t<hit+.42f){
            Vec3d c=p.add(go.multiply(.6));double r=.5+3.4*G*Ease.out(t,hit,hit+.36f);float wd=Ease.smooth(t,hit+.1f,hit+.42f);
            FxMeshes.cap(m,c,go,r,1.75,(t-hit)*5f,.34f*in,flow(.85f).worn(wd,.2f).seed(seed+21),14,40);
            m.plane(c,side.multiply(r/RING_B_FRONT),up.multiply(r/RING_B_FRONT),Shape.RING_B,light(.4f*in,.9f).worn(wd,.2f).seed(seed+22));
        }
        // six rings racing on along the punch, one after another
        for(int k=0;k<6;k++){
            float at=hit+.035f*k;if(t<at||t>=at+.36f)continue;
            Vec3d o=p.add(go.multiply((.4+1.3*k+2.0*Ease.out(t,at,at+.34f))*G));
            double R=(.45+(1.4+.6*k)*G*Ease.out(t,at,at+.28f))/RING_FRONT;
            float al=.8f*Ease.smooth(t,at,at+.015f),wr=Ease.smooth(t,at+.08f,at+.36f);
            if(k<2)m.plane(o,side.multiply(R),up.multiply(R),Shape.RING,ink(.4f*al).worn(wr,.2f).seed(seed+31+k));
            m.plane(o,side.multiply(R),up.multiply(R),k%2==0?Shape.RING:Shape.RING_B,light(.75f*al,1f).worn(wr,.2f).seed(seed+31+k));
        }
        // the lance through the target and on past it, a moment long
        float lance=StandPunchFx.lance(t,hit);
        if(lance>0){
            Vec3d a0=p.subtract(go.multiply(.5)),a1=p.add(go.multiply(StandPunchFx.lanceLength(s)*Ease.out(t,hit-.02f,hit+.05f)));
            m.stretch(a0,a1,.8*G,Shape.STREAK,light(.4f*lance,.9f).seed(seed+41));
            m.stretch(a0,a1,.3*G,Shape.STREAK_B,light(lance,1.6f).seed(seed+42));
        }
        // the ground ripples out from under the blow: a soft ring of pressure and a sharp one after it
        Vec3d floor=new Vec3d(p.x,s.blow().feet().y+.06,p.z),ex=new Vec3d(1,0,0),ez=new Vec3d(0,0,1);
        float ug=Ease.unit(t,hit,hit+.55f);
        if(ug<1){double R=(.5+6*G*Ease.out(t,hit,hit+.5f))/RING_SOFT_FRONT;m.plane(floor,ex.multiply(R),ez.multiply(R),Shape.RING_SOFT,light(.5f*in*(1-ug),1f).seed(seed+43));}
        if(t>=hit+.07f&&t<hit+.6f){double R=(.4+4.2*G*Ease.out(t,hit+.07f,hit+.55f))/RING_FRONT;
            m.plane(floor.add(0,.01,0),ex.multiply(R),ez.multiply(R),Shape.RING,light(.5f,1f).worn(Ease.smooth(t,hit+.2f,hit+.6f),.2f).seed(seed+44));}
        // sparks flying high and far, coming down, bouncing and skidding
        float age=t-hit;double ground=s.blow().feet().y+.03;
        if(age>=0&&age<1.1f)for(int k=0;k<40;k++){
            float life=.6f+.45f*(float)Ease.hash(k*3+711);if(age>=life)continue;
            double az=(Ease.hash(k*3+711)-.5)*1.8,el=(Ease.hash(k*5+712)-.4)*1.3,speed=(1.4+4.2*Ease.hash(k*7+713))*G*3.1*.72;
            Vec3d d=go.multiply(Math.cos(el)*Math.cos(az)).add(side.multiply(Math.cos(el)*Math.sin(az))).add(up.multiply(Math.sin(el))).normalize();
            spark(m,FxToss.over(p.add(d.multiply(.3)),d.multiply(speed),2.6,17,ground,.34,.58),age,life,k%5==0?GOLD:STAR,in,seed+300+k,.05);
        }
        // whom it threw, trailing a smear of light as they fly
        float fly=t<hit?0:Ease.smooth(t,hit,hit+.04f);
        float flyWear=Ease.smooth(t,hit+.85f,hit+1.3f);
        if(fly>0&&flyWear<1)for(var f:StandPunchFx.flying(s)){
            Vec3d q=f[1],back=f[0].subtract(q);double l=back.length();if(l<.3)continue;
            Vec3d end=q.add(back.multiply(Math.min(1,7/l)));
            m.stretch(end,q,.5,Shape.SMEAR_B,ink(.4f*fly).worn(flyWear,.25f).seed(seed+51));
            m.stretch(end,q,.5,Shape.SMEAR_B,light(.8f*fly,1.35f).worn(flyWear,.25f).seed(seed+51));
            m.sprite(q,1.1,0,Shape.GLOW,light(.3f*fly*(1-flyWear),1.1f));
        }
    }

    // ───────────────────────────── the dust ─────────────────────────────

    /**
     * The dust: puffs thrown out over the floor under the blow and where its targets come down (the cells of
     * StandPunchFx's dust), each played as a flipbook (lumps thrown out, swelling, rising, wearing away in bits) on three
     * upright planes crossed at sixty degrees and fixed in the world (smoke and dust never turn to the camera), the same
     * puff on each; lit by the day, and by the blow's flash as it lands.
     */
    static void dust(FxTex.Mesh m,StandPunchFx.Shown s,float t,float hit){
        if(m.light())return;
        List<Vec3d> at=new ArrayList<>();List<float[]> cells=new ArrayList<>();
        StandPunchFx.dustCells(s,at,cells);
        var world=MinecraftClient.getInstance().world;
        float day=world==null?1:(float)(.3+.7*Math.max(0,Math.min(1,(world.getSkyBrightness(StandPunchFx.delta())-.2)/.8)));
        int tint=grey(day);
        float flash=StandPunchFx.kick(t,hit,.16f);
        // every other cell (each puff is many lumps), a little larger
        for(int i=0;i<at.size();i+=2){
            float[] c=cells.get(i);float u=c[3];
            // the cell's size without its own growth (the flipbook grows): its share of the ring's size
            double size=c[0]/(.3+.35*Ease.out(u,0,.5f)),half=size*.82;
            float alpha=.85f*Ease.smooth(u,0,.05f)*(1-Ease.smooth(u,.6f,1));
            // its flipbook a little ahead of its life: it has thrown its lumps out by a third of it and wears away after
            puff(m,at.get(i).add(0,half*.3-.15,0),half,alpha,Math.min(1,u*1.2f),(int)c[4],tint,1+.45f*flash);
        }
    }
    static int grey(float v){int g=Math.max(0,Math.min(255,Math.round(v*255)));return g<<16|g<<8|g;}
    /** A puff of dust {@code half} blocks across each way, {@code u} through its life, on three upright planes turned by its seed (the same puff on each, as fire and smoke are drawn). */
    static void puff(FxTex.Mesh m,Vec3d c,double half,float alpha,float u,int seed,int tint,float lit){puff(m,c,half,alpha,u,seed,tint,lit,MIST);}
    /** The same in {@code palette}'s tones (2.182.0: Crazy Diamond's H, the dust of broken stone in DUST's warm greys). */
    static void puff(FxTex.Mesh m,Vec3d c,double half,float alpha,float u,int seed,int tint,float lit,FxTex.Palette palette){
        if(alpha<=.002f||half<=0)return;
        double yaw=Ease.hash(seed)*Math.PI;
        Vec3d v=new Vec3d(0,half,0);
        Book book=Math.floorMod(seed,2)==0?Book.SMOKE_A:Book.SMOKE_B;
        Paint paint=Paint.matte(palette,alpha).tint(tint).heat(lit).seed(seed);
        for(int i=0;i<3;i++){
            double a=yaw+i*Math.PI/3;
            m.plane(c,new Vec3d(Math.cos(a)*half,0,Math.sin(a)*half),v,book,u,paint);
        }
    }

    // ───────────────────────────── the light it casts ─────────────────────────────

    /** The world round the cocked fist lit as it gathers (violet, swelling): the effect layer's lights. */
    static void frame(FxFrame f,StandPunchFx.Shown s){
        float t=s.t(),hit=s.hit();
        if(s.body()==null||t>=hit+.01f)return;
        float a=gathering(t,hit);if(a<=0)return;
        float build=Ease.smooth(t,.1f,hit-.06f),pulse=.5f+.5f*(float)Math.sin(t*46);
        f.light(cocked(s,t),0xb8a4ff,3.5+4.5*build,(1.0f+2.2f*build+.4f*pulse)*a);
    }
}
