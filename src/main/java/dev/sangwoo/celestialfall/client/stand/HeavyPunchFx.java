package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Paint;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

/**
 * Star Platinum's heavy punch (R) drawn with the textured effects (2.167.0, user request: "지금 모든 캐릭터들 이펙트
 * 규모가 너무 작고 퀄리티도 별로 안 좋은데 …", "내가 원하는건 너무 큰 이펙트가 아니고 퀄리티가 좋게 나오는거야": the
 * first skill drawn this way, a draft). Its times and its size are those of its flat effects (StandPunchFx: the same
 * moments, the same reach); what it is drawn with is not. Every piece is a painted shape (FxTex): light graded from
 * night indigo through violet and lilac to a white heart, in cel bands, with a dark ink edge where it must read against
 * the sky, and every piece goes by wearing away (tips and trails first, in broken bits) instead of fading as one.
 * <p>
 * While it coils, the light in its cocked fist (a glow and a glint) swells and pulses, motes of light streak in to it,
 * rings of air close on it and short bolts crackle round it. As it strikes, a smear of light (inked round its edge)
 * follows the fist out with streaks of air past the arm, and wears away from its tail as the blow lands. As it lands: an
 * impact burst, inked, its spikes wearing away from their tips, a hotter star inside it and a glint at its heart; speed
 * lines round the blow; shock rings opening round the punch's line and breaking into arcs; a dome of rings in three
 * planes and six racing on along the punch; a short blast of streaks ahead with a ring of pressure running on; a lance of
 * light through its target; sparks flying and falling, drawn out along their way; the ground rippling out; whom it
 * struck bursting with light and a spray of it out of their backs, and trailing a smear of light as they fly. The dust is
 * pale cel-shaded puffs (lilac greys, a little sheer) on crossed planes fixed in the world (as fire and smoke must be),
 * wearing into holes as it settles.
 * The guard it breaks still shatters as before (StandPunchFx.shatter); its lights, scuff and chunks are as before.
 */
final class HeavyPunchFx {
    private HeavyPunchFx(){}
    static final Vec3d UP=new Vec3d(0,1,0);
    static final FxTex.Palette STAR=FxTex.Palette.STAR,GOLD=FxTex.Palette.GOLD,MIST=FxTex.Palette.MIST;
    /** The heavy punch's size (StandPunchFx.SIZE[5]) and how much larger its finishing light is (StandPunchFx.HEAVY_SCALE). */
    static final double SIZE=2.6,G=1.3;
    /** Where each ring shape's front lies (of its half). */
    static final double RING_FRONT=.8,RING_B_FRONT=.76,RING_SOFT_FRONT=.66;

    static Paint light(float alpha,float heat){return Paint.light(STAR,alpha,heat);}
    static Paint ink(float alpha){return Paint.ink(STAR,alpha);}

    /** Everything of one heavy punch this frame, in either pass (the mesh draws only what is its own). */
    static void draw(FxTex.Mesh m,StandPunchFx.Shown s){
        float t=s.t(),hit=s.hit();
        charge(m,s,t,hit);
        smear(m,s,t,hit);
        if(t<hit-.01f||s.blow()==null)return;
        impact(m,s,t,hit);
        finisher(m,s,t,hit);
        dust(m,s,t,hit);
    }

    // ───────────────────────────── the coil ─────────────────────────────

    /** While it coils (from 0.1 s to the blow): the light gathering into the cocked fist. */
    static void charge(FxTex.Mesh m,StandPunchFx.Shown s,float t,float hit){
        if(s.body()==null||t>=hit+.01f)return;
        int combo=s.combo(),seed=s.seed();
        Vec3d p=StandPunchFx.windFist(combo,s.body()).lerp(StandPunchFx.fist(combo,s.body()),StandPunch.striking(s.seen().punch,t));
        float a=Ease.smooth(t,.1f,.2f)*(1-Ease.smooth(t,hit-.03f,hit+.01f));if(a<=0)return;
        float build=Ease.smooth(t,.1f,hit-.06f),pulse=.5f+.5f*(float)Math.sin(t*46);
        // the light in the fist: a glow and a glint, swelling as the coil tightens
        m.sprite(p,(.55+.35*build+.1*pulse)*G,0,Shape.GLOW,light(.5f*a,1.05f));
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

    /** As it strikes: a smear of light following the fist out (inked round its edge), streaks of air past the arm; both wear away from their tails as the blow lands. */
    static void smear(FxTex.Mesh m,StandPunchFx.Shown s,float t,float hit){
        if(s.body()==null)return;
        int combo=s.combo();float from=StandPunch.strikeFrom(combo);
        float a=Ease.smooth(t,from,from+.03f);if(a<=0)return;
        float wear=Ease.smooth(t,hit-.005f,hit+.17f);if(wear>=1)return;
        Vec3d start=StandPunchFx.windFist(combo,s.body()),end=s.blow()!=null?s.blow().fist():start.lerp(StandPunchFx.fist(combo,s.body()),StandPunch.striking(s.seen().punch,t));
        Vec3d along=end.subtract(start);if(along.lengthSquared()<1e-4)return;
        Vec3d dir=along.normalize(),tail=start.add(along.multiply(.04)),head=end.add(dir.multiply(.3));
        double half=.3*SIZE;
        m.stretch(tail,head,half,Shape.SMEAR,ink(.7f*a).worn(wear,.25f).seed(s.seed()+3));
        m.stretch(tail,head,half,Shape.SMEAR,light(.9f*a,1.2f).worn(wear,.25f).seed(s.seed()+3));
        Vec3d r=StandPunchFx.right(StandPunchFx.way(s.body().yaw())),upv=StandPunchFx.up(dir,r);
        for(int k=0;k<7;k++){
            double off=(Ease.hash(k*7+combo)-.5)*.56*SIZE,lift=(Ease.hash(k*11+combo)-.5)*.44*SIZE,len=(.8+.9*Ease.hash(k*13+combo))*.6*SIZE;
            Vec3d q=end.add(r.multiply(off)).add(upv.multiply(lift)).subtract(dir.multiply(.12));
            m.stretch(q.subtract(dir.multiply(len)),q,.05*SIZE,Shape.STREAK,light(.6f*a,1.1f).worn(wear,.2f).seed(s.seed()+k*13+5));
        }
    }

    // ───────────────────────────── the blow ─────────────────────────────

    /** As it lands: the burst, the flash, speed lines, shock rings, the blast ahead, sparks, and whom it struck. */
    static void impact(FxTex.Mesh m,StandPunchFx.Shown s,float t,float hit){
        Vec3d p=s.blow().fist(),go=s.blow().way(),side=s.blow().right(),up=StandPunchFx.up(go,side);
        int seed=s.seed();
        float on=Ease.smooth(t,hit-.01f,hit+.01f);
        double turn=Ease.hash(seed)*Math.PI*2,br=StandPunchFx.burstSize(s)*.95;
        // the burst: inked, its spikes wearing away from their tips in broken bits; a hotter star inside it
        float gone=1-Ease.smooth(t,hit+.38f,hit+.44f),wear=Ease.smooth(t,hit+.05f,hit+.4f);
        if(on*gone>0){
            m.sprite(p,br,turn,Shape.BURST_A,ink(.85f*on*gone).worn(wear,.14f).seed(seed));
            m.sprite(p,br,turn,Shape.BURST_A,light(.95f*on*gone,1.15f).worn(wear,.14f).seed(seed));
            m.sprite(p,br*.55,turn+.5,Shape.BURST_C,light(.9f*on*gone,1.5f).worn(Ease.smooth(t,hit+.02f,hit+.22f),.12f).seed(seed+1));
        }
        // the flash: a glow and a glint, a moment long
        float k=StandPunchFx.kick(t,hit,.07f);
        m.sprite(p,1.5*G,0,Shape.GLOW,light(.6f*k,1.35f));
        m.sprite(p,1.15*G,turn*.3,Shape.FLARE,light(k,1.8f).seed(seed+2));
        // speed lines round the blow
        float lines=StandPunchFx.kick(t,hit,.1f);
        m.sprite(p,2.2*G,turn*.7,Shape.RING_LINES,light(.75f*lines,1.3f).worn(Ease.smooth(t,hit+.03f,hit+.17f),.2f).seed(seed+3));
        // shock rings opening round the punch's line, one quick and bright, one wider after it, breaking into arcs
        float u1=Ease.unit(t,hit,hit+.22f);
        if(u1<1){
            double r=(.2+1.35*SIZE*Ease.out(t,hit,hit+.16f))/RING_FRONT;Vec3d c=p.add(go.multiply(.15));
            float w1=Ease.smooth(t,hit+.05f,hit+.22f);
            m.plane(c,side.multiply(r),up.multiply(r),Shape.RING,ink(.5f*on).worn(w1,.18f).seed(seed+5));
            m.plane(c,side.multiply(r),up.multiply(r),Shape.RING,light(.95f*on,1.2f).worn(w1,.18f).seed(seed+5));
        }
        if(t>=hit+.03f&&t<hit+.36f){
            double r=(.3+2.3*SIZE*Ease.out(t,hit+.03f,hit+.3f))/RING_B_FRONT;
            m.plane(p.add(go.multiply(.35)),side.multiply(r),up.multiply(r),Shape.RING_B,light(.6f*Ease.smooth(t,hit+.03f,hit+.05f),1.05f).worn(Ease.smooth(t,hit+.12f,hit+.36f),.2f).seed(seed+6));
        }
        blast(m,s,p,t,hit,on);
        sparks(m,s,p,go,side,up,t,hit,on);
        // whom it struck: a burst on them, a glow, a ring round them and a spray of light out of their backs
        for(var c:StandPunchFx.struck(s)){
            float uc=Ease.unit(t,hit,hit+.3f);if(uc>=1)break;
            float wc=Ease.smooth(t,hit+.05f,hit+.3f);double turn2=turn+1.3;
            m.sprite(c,br*.72,turn2,Shape.BURST_B,ink(.7f*on).worn(wc,.14f).seed(seed+17));
            m.sprite(c,br*.72,turn2,Shape.BURST_B,light(.85f*on,1.1f).worn(wc,.14f).seed(seed+17));
            m.sprite(c,.9*G,0,Shape.GLOW,light(.45f*on*(1-uc),1.15f));
            double R=(.35+1.6*SIZE*Ease.out(t,hit,hit+.22f))/RING_B_FRONT;
            m.plane(c,side.multiply(R),up.multiply(R),Shape.RING_B,light(.6f*on,1.1f).worn(Ease.smooth(t,hit+.08f,hit+.3f),.2f).seed(seed+19));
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
    /** The air blasted on ahead of the fist: streaks shot out along the punch (shorter than the flat ones were), and a ring of pressure running on along it. */
    static void blast(FxTex.Mesh m,StandPunchFx.Shown s,Vec3d p,float t,float hit,float on){
        float a=on*(1-Ease.smooth(t,hit+.08f,hit+.3f));if(a<=0)return;
        int seed=s.seed();
        Vec3d go=s.blow().ahead(),side=StandPunchFx.right(go),up=StandPunchFx.up(go,side);
        double length=(1.5+.45*5)*SIZE*.82*.7;float grow=Ease.out(t,hit,hit+.12f),wear=Ease.smooth(t,hit+.1f,hit+.3f);
        for(int k=0;k<14;k++){
            double ang=Ease.hash(k*5+seed+31)*Math.PI*2,spread=.06+.3*Ease.hash(k*7+seed+37);
            Vec3d d=go.add(side.multiply(Math.cos(ang)*spread)).add(up.multiply(Math.sin(ang)*spread)).normalize();
            double reach=length*(.45+.55*Ease.hash(k*11+seed+41))*grow;
            m.stretch(p.add(d.multiply(.1+reach*.4)),p.add(d.multiply(.1+reach)),.065*SIZE,k%4==0?Shape.STREAK_B:Shape.STREAK,light(.75f*a,1.25f).worn(wear,.2f).seed(seed+k*3+1));
        }
        float ur=Ease.unit(t,hit,hit+.2f);
        if(ur<1){Vec3d o=p.add(go.multiply(.2+length*.85*Ease.out(t,hit,hit+.2f)));double R=(.3+.7*ur)*SIZE/RING_SOFT_FRONT;
            m.plane(o,side.multiply(R),up.multiply(R),Shape.RING_SOFT,light(.8f*on*(1-ur),1.1f).seed(seed+9));}
    }
    /** Sparks thrown out ahead of the blow, slowing and falling, each drawn out along its way; some gold. */
    static void sparks(FxTex.Mesh m,StandPunchFx.Shown s,Vec3d p,Vec3d go,Vec3d side,Vec3d up,float t,float hit,float on){
        float age=t-hit;if(age<0||age>=.5f)return;
        int seed=s.seed();
        for(int k=0;k<34;k++){
            float life=.2f+.25f*(float)Ease.hash(k*3+seed+51),u=age/life;if(u>=1)continue;
            double az=(Ease.hash(k*5+seed+53)-.5)*2.6,el=(Ease.hash(k*7+seed+57)-.35)*1.6,speed=(3+5*Ease.hash(k*11+seed+59))*SIZE*.8;
            Vec3d d=go.multiply(Math.cos(el)*Math.cos(az)).add(side.multiply(Math.cos(el)*Math.sin(az))).add(up.multiply(Math.sin(el))).normalize();
            spark(m,p,d,speed,life,age,k%4==0?GOLD:STAR,on,seed+k);
        }
    }
    /** A spark thrown out from {@code p} along {@code d} at {@code speed}, slowing over its {@code life} and falling: drawn out along its way now, wearing from its tail. */
    static void spark(FxTex.Mesh m,Vec3d p,Vec3d d,double speed,float life,float age,FxTex.Palette palette,float on,int seed){
        float u=age/life;if(u<0||u>=1)return;
        Vec3d q=p.add(d.multiply(speed*life*(1-(1-u)*(1-u))*.5)).add(0,-2.2*age*age,0);
        Vec3d vel=d.multiply(speed*(1-u)).add(0,-4.4*age,0);double vl=vel.length();
        Vec3d dir=vl<1e-4?d:vel.multiply(1/vl);double len=Math.max(.07,Math.min(.65,vl*.05));
        m.stretch(q.subtract(dir.multiply(len)),q,.04+.03*(1-u),Shape.SPARK,Paint.light(palette,(1-u*u)*on,1.5f).worn(Ease.smooth(u,.55f,1),.2f).seed(seed));
    }

    // ───────────────────────────── the finisher ─────────────────────────────

    /** The dome of rings, six racing on, the lance, the ground's ripple, more sparks, and whom it threw trailing light. */
    static void finisher(FxTex.Mesh m,StandPunchFx.Shown s,float t,float hit){
        Vec3d p=s.blow().fist(),go=s.blow().way(),side=s.blow().right(),up=StandPunchFx.up(go,side);
        int seed=s.seed();
        float in=Ease.smooth(t,hit-.01f,hit+.012f);
        // the dome: rings in three planes opening out round the blow and breaking into arcs
        if(t<hit+.42f){
            Vec3d c=p.add(go.multiply(.6));double r=(.5+3.4*G*Ease.out(t,hit,hit+.36f))/RING_B_FRONT;float wd=Ease.smooth(t,hit+.1f,hit+.42f);
            m.plane(c,side.multiply(r),up.multiply(r),Shape.RING_B,light(.65f*in,.95f).worn(wd,.2f).seed(seed+21));
            m.plane(c,go.multiply(r*.92),side.multiply(r*.92),Shape.RING_B,light(.45f*in,.85f).worn(wd,.2f).seed(seed+22));
            m.plane(c,go.multiply(r*.88),up.multiply(r*.88),Shape.RING_B,light(.35f*in,.85f).worn(wd,.2f).seed(seed+23));
        }
        // six rings racing on along the punch, one after another
        for(int k=0;k<6;k++){
            float at=hit+.035f*k;if(t<at||t>=at+.36f)continue;
            Vec3d o=p.add(go.multiply((.4+1.3*k+2.0*Ease.out(t,at,at+.34f))*G));
            double R=(.45+(1.4+.6*k)*G*Ease.out(t,at,at+.28f))/RING_FRONT;
            float al=.85f*Ease.smooth(t,at,at+.015f),wr=Ease.smooth(t,at+.08f,at+.36f);
            if(k<2)m.plane(o,side.multiply(R),up.multiply(R),Shape.RING,ink(.45f*al).worn(wr,.2f).seed(seed+31+k));
            m.plane(o,side.multiply(R),up.multiply(R),k%2==0?Shape.RING:Shape.RING_B,light(.8f*al,1f).worn(wr,.2f).seed(seed+31+k));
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
        if(ug<1){double R=(.5+6*G*Ease.out(t,hit,hit+.5f))/RING_SOFT_FRONT;m.plane(floor,ex.multiply(R),ez.multiply(R),Shape.RING_SOFT,light(.55f*in*(1-ug),1f).seed(seed+43));}
        if(t>=hit+.07f&&t<hit+.6f){double R=(.4+4.2*G*Ease.out(t,hit+.07f,hit+.55f))/RING_FRONT;
            m.plane(floor.add(0,.01,0),ex.multiply(R),ez.multiply(R),Shape.RING,light(.55f,1f).worn(Ease.smooth(t,hit+.2f,hit+.6f),.2f).seed(seed+44));}
        // sparks flying high and far
        float age=t-hit;
        if(age>=0&&age<.6f)for(int k=0;k<40;k++){
            float life=.32f+.26f*(float)Ease.hash(k*3+711);
            double az=(Ease.hash(k*3+711)-.5)*1.8,el=(Ease.hash(k*5+712)-.4)*1.3,speed=(1.4+4.2*Ease.hash(k*7+713))*G*3.1;
            Vec3d d=go.multiply(Math.cos(el)*Math.cos(az)).add(side.multiply(Math.cos(el)*Math.sin(az))).add(up.multiply(Math.sin(el))).normalize();
            spark(m,p.add(d.multiply(.3)),d,speed,life,age,k%5==0?GOLD:STAR,in,seed+300+k);
        }
        // whom it threw, trailing a smear of light as they fly
        float fly=t<hit?0:Ease.smooth(t,hit,hit+.04f);
        float flyWear=Ease.smooth(t,hit+.85f,hit+1.3f);
        if(fly>0&&flyWear<1)for(var f:StandPunchFx.flying(s)){
            Vec3d q=f[1],back=f[0].subtract(q);double l=back.length();if(l<.3)continue;
            Vec3d end=q.add(back.multiply(Math.min(1,7/l)));
            m.stretch(end,q,.55,Shape.SMEAR_B,ink(.45f*fly).worn(flyWear,.25f).seed(seed+51));
            m.stretch(end,q,.55,Shape.SMEAR_B,light(.85f*fly,1.35f).worn(flyWear,.25f).seed(seed+51));
            m.sprite(q,1.1,0,Shape.GLOW,light(.35f*fly*(1-flyWear),1.1f));
        }
    }

    // ───────────────────────────── the dust ─────────────────────────────

    /**
     * The dust: cel-shaded puffs thrown out over the floor under the blow and where its targets come down (the cells of
     * StandPunchFx's dust), each on three upright planes crossed at sixty degrees and fixed in the world (smoke and dust
     * never turn to the camera), wearing into holes and away from its edges as it settles; lit by the day.
     */
    static void dust(FxTex.Mesh m,StandPunchFx.Shown s,float t,float hit){
        if(m.light())return;
        List<Vec3d> at=new ArrayList<>();List<float[]> cells=new ArrayList<>();
        StandPunchFx.dustCells(s,at,cells);
        var world=MinecraftClient.getInstance().world;
        float day=world==null?1:(float)(.3+.7*Math.max(0,Math.min(1,(world.getSkyBrightness(StandPunchFx.delta())-.2)/.8)));
        int tint=grey(day);
        for(int i=0;i<at.size();i++){
            float[] c=cells.get(i);
            puff(m,at.get(i),c[0]*1.35,Math.min(.9f,c[1]),c[3],(int)c[4],tint);
        }
    }
    static int grey(float v){int g=Math.max(0,Math.min(255,Math.round(v*255)));return g<<16|g<<8|g;}
    static final Shape[] PUFFS={Shape.PUFF_A,Shape.PUFF_B,Shape.PUFF_C};
    /** A puff of dust {@code half} blocks across each way, {@code u} through its life, on three upright planes turned by its seed. */
    static void puff(FxTex.Mesh m,Vec3d c,double half,float alpha,float u,int seed,int tint){
        if(alpha<=.002f||half<=0)return;
        Shape shape=PUFFS[Math.floorMod(seed,3)];
        double yaw=Ease.hash(seed)*Math.PI;
        Paint paint=Paint.matte(MIST,alpha).worn(.95f*Ease.smooth(u,.2f,1),.16f).tint(tint).seed(seed);
        Vec3d v=new Vec3d(0,half,0);
        for(int i=0;i<3;i++){
            double a=yaw+i*Math.PI/3;
            m.plane(c,new Vec3d(Math.cos(a)*half,0,Math.sin(a)*half),v,shape,paint);
        }
    }
}
