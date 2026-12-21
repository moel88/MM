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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.DiamondRushFx.RING_B_FRONT;
import static dev.sangwoo.celestialfall.client.stand.DiamondRushFx.RING_SOFT_FRONT;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.BLUE;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.BLUEC;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.DEEP;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.GUARD_BLUE;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.GUARD_FLAT;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.GUARD_PALE;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.INK;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.PALE;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.WHITE;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.on;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.right;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.up;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.way;

/**
 * The light of Stone Free's punches (2.222.0, its basic attack, user request: "평타 만들자 이제", asked and answered: "실 없이
 * 주먹만"), Crazy Diamond's punches' light ({@link DiamondComboFx}) in the blue of Stone Free's body, as its rush's is
 * ({@link StoneRushFx}: Lee So-sang's blue ramp tinted towards its cyan; a guard's burst keeps the guard's own deeper
 * blue). The textured effects, small (user request, 2.167.0: "너무 큰 이펙트가 아니고 퀄리티가 좋게"); nothing over the whole
 * screen; no thread.
 * <p>
 * While a punch is loaded a little light gathers at the drawn-back fist (the fourth's all through its long load, more of
 * it, with sparks of light drawn in); as it strikes a smear of light follows the fist out along the way it goes (the
 * hook's curling round the front), wearing away from its tail once it lands. Where it lands in the air an impact burst
 * plays (inked round its edge) with a glint and a ring of air square to the punch; whom it struck burst with light where
 * they were hit, with a ring, and light sprays out of their backs; sparks fly, slowed by the air, falling and bouncing. A
 * guard that took it turns the burst the guard's blue and throws its sparks aside. The fourth lands bigger: a ring of
 * pressure thrown on ahead, speed lines round the blow, a little dust where its target stood and its target trailing
 * light as it flies. Each blow lights whom it strikes. Every effect is a function of its punch's clock; whatever happens
 * after the contact stays where the blow landed.
 * <p>
 * Should the textured effects not be drawable, a plain version is drawn flat on the effect layer instead (its smears,
 * bursts and rings), as its rush's is.
 */
final class StoneComboFx {
    private StoneComboFx(){}
    /** How big each punch's light is (blocks: the fourth's most), how long its burst lasts after its contact (seconds). */
    static final float[] SIZE={0,.42f,.44f,.5f,.68f},BURST={0,.16f,.16f,.18f,.26f};
    /** A punch's effects are over this long after its contact (seconds): the fourth's target flies a while, its sparks settle. */
    static final float AFTER=1.1f;
    /** Where the blow landed, held from the first frame at or past it: the fist, the way the punch went, its right, its user's feet. */
    record Blow(Vec3d fist,Vec3d way,Vec3d right,Vec3d feet){}
    private static final Map<Long,Blow> BLOWS=new LinkedHashMap<>();
    record Shown(UUID user,StoneCombo.Punch punch,float t,StandPresence.Body body,Blow blow){
        int combo(){return punch.combo;}
        float hit(){return StoneCombo.HIT[combo()];}
        boolean big(){return combo()==4;}
        long key(){return punch.id*31+user.getLeastSignificantBits();}
        int seed(){return (int)(key()&0x7fff);}
        Vec3d fistAt(float when){return on(StoneCombo.fist(punch,when),body);}
        boolean guarded(){return punch.struck.length==0&&punch.guarded.length>0;}
        float size(){return SIZE[combo()]*(body==null?1:(float)body.scale());}
        float age(){return t-hit();}
        float burstU(){return Ease.unit(t,hit(),hit()+BURST[combo()]);}
    }
    private static final List<Shown> FRAME=new ArrayList<>();
    private static float delta;

    /** Gathers this frame's punches (within 96 blocks of the camera); returns whether any show. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        FRAME.clear();delta=tickDelta;
        if(mc.world==null)return false;
        for(var e:StoneCombo.all().entrySet()){
            var user=mc.world.getPlayerByUuid(e.getKey());if(user==null||user.getPos().squaredDistanceTo(camera)>96*96)continue;
            var body=StonePresence.body(e.getKey());
            for(var p:e.getValue()){
                float t=p.age(tickDelta),hit=StoneCombo.HIT[p.combo];
                float from=p.combo==4?.08f:StoneCombo.strikeFrom(p.combo)-.08f;
                if(t<from||t>hit+AFTER)continue;
                // stopped before it landed: nothing lands
                if(!Float.isNaN(p.stopped())&&p.stopped()<hit)continue;
                var shown=new Shown(e.getKey(),p,t,body,null);
                Blow blow=BLOWS.get(shown.key());
                if(blow==null&&t>=hit&&body!=null){
                    Vec3d w=way(body.yaw());
                    blow=new Blow(shown.fistAt(hit),w,right(w),user.getLerpedPos(tickDelta));
                    BLOWS.put(shown.key(),blow);while(BLOWS.size()>48)BLOWS.remove(BLOWS.keySet().iterator().next());
                }
                if(blow==null&&body==null)continue;
                FRAME.add(new Shown(e.getKey(),p,t,body,blow));
            }
        }
        return !FRAME.isEmpty();
    }
    /** Where whom it struck were as it landed (their chests), held; or where a guard took it. */
    static Vec3d[] struck(Shown s){return s.punch.struck.length>0?s.punch.struckAt:new Vec3d[0];}
    static Paint light(float alpha,float heat){return StoneRushFx.light(alpha,heat);}
    static Paint ink(float alpha){return StoneRushFx.ink(alpha);}

    // ───────────────────────────── the textured passes ─────────────────────────────

    static void tex(FxTex.Mesh m){
        for(var s:FRAME){
            charge(m,s);smear(m,s);
            if(s.blow==null||s.t<s.hit()-.01f)continue;
            if(s.guarded())guard(m,s);
            else if(struck(s).length==0)air(m,s);
            else for(int i=0;i<struck(s).length;i++)blow(m,s,struck(s)[i],i);
            if(!s.guarded()&&m.light())sparks(m,s);
            if(s.big()&&!s.guarded())finisher(m,s);
            if(s.big()&&!s.guarded()&&!m.light())dust(m,s);
        }
    }
    /** While the punch is loaded: a little light gathering into the drawn-back fist (the fourth's all through its load, with sparks of light drawn in). */
    static void charge(FxTex.Mesh m,Shown s){
        if(s.body==null||s.t>=s.hit()+.01f)return;
        float t=s.t,hit=s.hit(),sz=s.size();Vec3d p=s.fistAt(t);
        if(s.big()){
            float a=StoneCombo.charge(s.punch,t);if(a<=0)return;
            float pulse=.5f+.5f*(float)Math.sin(t*38);
            m.sprite(p,(.55+.15*pulse)*sz*a+.05,0,Shape.GLOW,light(.4f*a,1.0f));
            m.sprite(p,(.3+.1*pulse)*sz*a+.04,t*2.5,Shape.FLARE,light(.7f*a,1.5f).seed(s.seed()+1));
            // sparks of light drawn in to the fist from round it
            for(int k=0;k<8;k++){
                float period=.22f+.1f*(float)Ease.hash(k*7+s.seed()),u=((t+(float)Ease.hash(k*11+s.seed())*period)%period)/period;
                double az=Ease.hash(k*13+s.seed())*Math.PI*2,el=(Ease.hash(k*19+s.seed())-.5)*2;
                Vec3d d=new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
                double r=(1-u)*.9*sz+.06;Vec3d q=p.add(d.multiply(r));
                m.stretch(q,q.subtract(d.multiply(.18*sz)),.025,Shape.SPARK,light(.8f*a*(float)Math.sin(Math.PI*u),1.5f).seed(s.seed()+k));
            }
            return;
        }
        float from=StoneCombo.strikeFrom(s.combo());
        float a=Ease.smooth(t,from-.08f,from)*(1-Ease.smooth(t,hit-.03f,hit+.01f));if(a<=0)return;
        m.sprite(p,.35*sz,0,Shape.GLOW,light(.3f*a,1.0f));
        m.sprite(p,.2*sz,t*3,Shape.FLARE,light(.5f*a,1.4f).seed(s.seed()+1));
    }
    /**
     * As the punch strikes, a smear of light follows the fist out from where it was loaded along the very way it went (the
     * hook's curling round the front: a few pieces along its path), inked under it, worn away from its tail once it lands.
     */
    static void smear(FxTex.Mesh m,Shown s){
        if(s.body==null)return;
        float t=s.t,hit=s.hit(),from=StoneCombo.strikeFrom(s.combo()),sz=s.size();
        float a=Ease.smooth(t,from,from+.03f);if(a<=0)return;
        float wear=Ease.smooth(t,hit-.005f,hit+.1f);if(wear>=1)return;
        float to=Math.min(t,hit);int n=s.combo()==3?4:2;
        Vec3d prev=s.fistAt(from+(to-from)*.1f);
        for(int i=1;i<=n;i++){
            Vec3d q=s.fistAt(from+(to-from)*(.1f+.9f*i/n));
            if(q.squaredDistanceTo(prev)>1e-4){
                double h=(.12+.14*i/n)*sz*(s.big()?1.25:1);int sd=s.seed()+i*7;
                m.stretch(prev,q,h,Shape.SMEAR,ink(.38f*a).worn(wear,.25f).seed(sd));
                m.stretch(prev,q,h,Shape.SMEAR,light(.75f*a,1.15f).worn(wear,.25f).seed(sd));
            }
            prev=q;
        }
        // streaks of air past the fist as it goes
        if(t<hit+.04f){
            Vec3d w=s.blow!=null?s.blow.way:way(s.body.yaw()),r=right(w),upv=up(w,r);Vec3d end=s.fistAt(to);
            for(int k=0;k<4;k++){
                double off=(Ease.hash(k*7+s.combo())-.5)*.5*sz,lift=(Ease.hash(k*11+s.combo())-.5)*.4*sz,len=(.4+.4*Ease.hash(k*13+s.combo()))*sz;
                Vec3d q=end.add(r.multiply(off)).add(upv.multiply(lift));
                m.stretch(q.subtract(w.multiply(len)),q,.025*sz/.5,k%2==0?Shape.STREAK_B:Shape.STREAK,light(.55f*a*(1-wear),1.2f).seed(s.seed()+k*3));
            }
        }
    }
    /** A punch that landed in the air: its burst where the fist stopped (inked), a glint, a ring of air square to it, a streak shot on ahead. */
    static void air(FxTex.Mesh m,Shown s){
        float age=s.age(),life=s.burstU();if(age<0||life>=1)return;
        Vec3d p=s.blow.fist,w=s.blow.way,r=s.blow.right,upv=up(w,r);
        float sz=s.size(),la=Ease.smooth(age,0,.012f),kick=la*(1-life)*(1-life);
        double turn=Ease.hash(s.seed())*Math.PI*2;int sd=s.seed()+13;
        m.sprite(p,DiamondRushFx.BURST*sz,turn,Book.BURST,life,ink(.65f*la).seed(sd));
        m.sprite(p,DiamondRushFx.BURST*sz,turn,Book.BURST,life,light(.9f*la,1.15f).seed(sd));
        m.sprite(p,.45*sz,turn*.3,Shape.FLARE,light(.85f*kick,1.55f).seed(sd+1));
        double R=(.06+.6*sz*Ease.out(life,0,1))/RING_B_FRONT;
        m.plane(p.add(w.multiply(.08)),r.multiply(R),upv.multiply(R),Shape.RING_B,light(.55f*la*(1-life),1.05f).worn(Ease.smooth(life,.4f,1),.2f).seed(sd+2));
        Vec3d q=p.add(w.multiply(.1+.9*sz*Ease.out(life,0,1)));
        m.stretch(q,q.add(w.multiply(.45*sz)),.04*sz/.5,Shape.STREAK_B,light(.6f*la*(1-life),1.2f).seed(sd+3));
    }
    /** How long a blow's light on whom it struck lasts (seconds). */
    static final float BLOW=.26f;
    /** A blow on whom it struck, where they were hit: a burst played as it happens, a glint, a ring, and light sprayed out of their back. */
    static void blow(FxTex.Mesh m,Shown s,Vec3d at,int i){
        float age=s.age(),life=age/(s.big()?BLOW*1.3f:BLOW);if(age<0||life>=1)return;
        Vec3d go=s.blow.way,side=right(go),upv=up(go,side);
        float a=Ease.smooth(age,0,.015f)*(float)Math.pow(1-life,.8),kick=a*(1-life)*(1-life);
        int sd=s.seed()+i*31+17;double turn=Ease.hash(sd)*Math.PI*2,size=s.size()*(s.big()?1.25:1),half=size/.81*1.05;
        m.sprite(at,half,turn,Book.BURST,life,ink(.6f*a).seed(sd));
        m.sprite(at,half,turn,Book.BURST,life,light(.88f*a,1.15f).seed(sd));
        m.sprite(at,size*.75,turn*.3,Shape.FLARE,light(kick,1.55f).seed(sd+1));
        m.sprite(at,size*1.5,0,Shape.GLOW,light(.3f*a,1.0f));
        double R=(.18+.75*size*Ease.out(life,0,1))/RING_B_FRONT;
        m.plane(at.add(go.multiply(.1)),side.multiply(R),upv.multiply(R),Shape.RING_B,light(.55f*a*(1-life),1.05f).worn(Ease.smooth(life,.3f,1),.2f).seed(sd+2));
        // light sprayed out of their back, along the blow
        float sp=a*(1-Ease.smooth(life,.3f,1));int rays=s.big()?11:6;double far=s.big()?1.4:1;
        if(sp>0)for(int k=0;k<rays;k++){
            double ang=Ease.hash(sd+k*5+3)*Math.PI*2,spread=.15+.4*Ease.hash(sd+k*7);
            Vec3d d=go.add(side.multiply(Math.cos(ang)*spread)).add(upv.multiply(Math.sin(ang)*spread)).normalize();
            double len=(.35+.7*Ease.hash(sd+k*11))*far*Ease.out(life,0,.6f);
            Vec3d q=at.add(go.multiply(.45)).add(d.multiply(.15+len*.5));
            m.stretch(q,q.add(d.multiply(len*.6+.05)),.04,Shape.STREAK,light(sp,k%4==0?1.5f:1.15f).worn(Ease.smooth(life,.4f,1),.2f).seed(sd+k*3));
        }
    }
    /** A blow a guard took: a blue burst on it, a ring, and sparks of blue light thrown aside. */
    static void guard(FxTex.Mesh m,Shown s){
        float age=s.age(),life=age/BLOW;if(age<0||life>=1)return;
        Vec3d at=s.punch.guardedAt.length>0?s.punch.guardedAt[0]:s.blow.fist,go=s.blow.way,side=right(go),upv=up(go,side);
        float a=Ease.smooth(age,0,.015f)*(float)Math.pow(1-life,.8);
        int sd=s.seed()+23;double turn=Ease.hash(sd)*Math.PI*2,half=s.size()/.81*.9;
        m.sprite(at,half,turn,Book.BURST,life,Paint.ink(GUARD_BLUE,.55f*a).seed(sd));
        m.sprite(at,half,turn,Book.BURST,life,Paint.light(GUARD_BLUE,.8f*a,1.1f).seed(sd));
        double R=(.2+.6*Ease.out(life,0,1))/RING_B_FRONT;
        m.plane(at,side.multiply(R),upv.multiply(R),Shape.RING_B,Paint.light(GUARD_BLUE,.65f*a*(1-life),1.05f).seed(sd+2));
        for(int k=0;k<6;k++){
            double ang=(Ease.hash(sd+k*5)-.5)*2.6;
            Vec3d d=side.multiply(Math.sin(ang)*(k%2==0?1:-1)).add(upv.multiply(Math.cos(ang)*.6)).subtract(go.multiply(.3)).normalize();
            Vec3d q=at.add(d.multiply(.15+.6*Ease.out(life,0,1)));
            m.stretch(q,q.add(d.multiply(.22)),.04,Shape.SPARK,Paint.light(GUARD_BLUE,.85f*a*(1-life),1.5f).seed(sd+k));
        }
    }
    /** Sparks out of the blow (whom it struck, or the fist in the air): thrown on along it, slowed by the air, falling, bouncing on the floor. */
    static void sparks(FxTex.Mesh m,Shown s){
        float age=s.age();if(age<0)return;
        Vec3d go=s.blow.way,side=right(go),upv=up(go,side);
        Vec3d[] at=struck(s);if(at.length==0)at=new Vec3d[]{s.blow.fist};
        int n=s.big()?9:3;
        for(int i=0;i<at.length;i++)for(int k=0;k<n;k++){
            int sd=s.seed()+i*53+k*17;
            float life=.35f+.25f*(float)Ease.hash(sd+51);if(age>=life)continue;
            double az=(Ease.hash(sd+53)-.5)*2.8,el=(Ease.hash(sd+57)-.3)*1.5,speed=2+3*Ease.hash(sd+59)*(s.big()?1.3:1);
            Vec3d d=go.multiply(Math.cos(el)*Math.cos(az)).add(side.multiply(Math.cos(el)*Math.sin(az))).add(upv.multiply(Math.sin(el))).normalize();
            HeavyPunchFx.spark(m,FxToss.over(at[i].add(go.multiply(.3)),d.multiply(speed),3.0,17,s.blow.feet.y+.03,.36,.6),age,life,BLUE,Ease.smooth(age,0,.01f),sd,.035);
        }
    }
    /** The fourth: a ring of pressure thrown on ahead, speed lines round the blow, and whom it threw trailing light as they fly. */
    static void finisher(FxTex.Mesh m,Shown s){
        float age=s.age();if(age<0)return;
        Vec3d p=s.blow.fist,go=s.blow.way,side=s.blow.right,upv=up(go,side);
        float in=Ease.smooth(age,0,.012f),sz=s.size();
        float u=Ease.unit(age,0,.32f);
        if(u<1){
            double P=(.3+1.4*sz*Ease.out(u,0,.8f))/RING_SOFT_FRONT;
            m.plane(p.add(go.multiply(.3+1.2*Ease.out(u,0,1))),side.multiply(P),upv.multiply(P),Shape.RING_SOFT,light(.5f*in*(1-u),1.1f).seed(s.seed()+9));
            m.sprite(p,sz*(1.6+1.0*Ease.out(u,0,.5f)),Ease.hash(s.seed())*Math.PI*2,Shape.RING_LINES,light(.65f*in*(1-u),1.25f).worn(Ease.smooth(u,.25f,.8f),.2f).seed(s.seed()+12));
        }
        float fly=Ease.smooth(age,0,.04f)*(1-Ease.smooth(age,.5f,.85f));
        if(fly<=0)return;
        var world=MinecraftClient.getInstance().world;if(world==null)return;
        for(int i=0;i<s.punch.struck.length;i++){
            if(!(world.getEntityById(s.punch.struck[i]) instanceof LivingEntity e))continue;
            Vec3d q=e.getLerpedPos(delta).add(0,e.getHeight()*.55,0),back=s.punch.struckAt[i].subtract(q);double l=back.length();if(l<.3)continue;
            Vec3d end=q.add(back.multiply(Math.min(1,3.5/l)));
            m.stretch(end,q,.35*e.getHeight()/1.8,Shape.SMEAR,light(.5f*fly,1.1f).seed(s.seed()+31+i));
        }
    }
    /** A little dust where the fourth's target stood as it was thrown (flipbooks on crossed planes fixed in the world, lit by the day). */
    static void dust(FxTex.Mesh m,Shown s){
        var world=MinecraftClient.getInstance().world;if(world==null)return;
        List<Vec3d> at=new ArrayList<>();List<float[]> cells=new ArrayList<>();
        for(int i=0;i<s.punch.struck.length;i++){
            Vec3d c=s.punch.struckAt[i];
            FxLib.dustRing(new Vec3d(c.x,s.blow.feet.y,c.z),s.t,s.hit(),.2,.8,5,.32,at,cells,s.seed()+71+i*7);
        }
        if(at.isEmpty())return;
        float day=(float)(.3+.7*Math.max(0,Math.min(1,(world.getSkyBrightness(delta)-.2)/.8)));
        int tint=HeavyPunchFx.grey(day);
        for(int i=0;i<at.size();i++){
            float[] c=cells.get(i);float u=c[3];
            double size=c[0]/(.3+.35*Ease.out(u,0,.5f)),half=size*.82;
            float alpha=.7f*Ease.smooth(u,0,.05f)*(1-Ease.smooth(u,.6f,1));
            HeavyPunchFx.puff(m,at.get(i).add(0,half*.3-.15,0),half,alpha,Math.min(1,u*1.2f),(int)c[4],tint,1);
        }
    }

    // ───────────────────────────── the plain version (no textured effects) ─────────────────────────────

    /** Dark ink under the light (only when the textured effects cannot be drawn): every burst's edge. */
    static void alpha(EffectMesh m){
        if(FRAME.isEmpty()||FxTex.ready())return;
        for(var s:FRAME){
            if(s.blow==null||s.t<s.hit()-.01f||s.guarded())continue;
            float a=plainAlpha(s),r=plainSize(s);if(a<=0)continue;
            for(var c:points(s))StandPunchFx.burst(m,c,r*1.14,.36,9,s.seed(),INK,INK,.6f*a,.6f*a);
        }
    }
    static void additive(EffectMesh m){
        if(FRAME.isEmpty()||FxTex.ready())return;
        for(var s:FRAME){
            float sz=s.size(),t=s.t,hit=s.hit();
            if(s.body!=null&&t<hit+.1f){
                // its smear
                float from=StoneCombo.strikeFrom(s.combo()),a=Ease.smooth(t,from,from+.03f)*(1-Ease.smooth(t,hit,hit+.1f));
                if(a>0){Vec3d tail=s.fistAt(from+(Math.min(t,hit)-from)*.1f),head=s.fistAt(Math.min(t,hit));
                    if(head.squaredDistanceTo(tail)>1e-4){m.softTaper(tail,head,.02,.5*sz,DEEP,.5f*a);m.needle(tail,head,.08*sz,.85,WHITE,.4f*a);}}
                float c=StoneCombo.charge(s.punch,t);if(c>0){Vec3d p=s.fistAt(t);m.softDisc(p,.4*sz*c+.05,BLUEC,.45f*c);m.softDisc(p,.15*sz*c+.03,WHITE,.6f*c);}
            }
            if(s.blow==null||t<hit-.01f)continue;
            float a=plainAlpha(s),r=plainSize(s);if(a<=0)continue;
            boolean g=s.guarded();Vec3d go=s.blow.way,side=s.blow.right,upv=up(go,side);
            for(var c:points(s)){
                StandPunchFx.burst(m,c,r,.36,9,s.seed(),g?GUARD_PALE:PALE,g?GUARD_FLAT:BLUEC,.85f*a,.75f*a);
                m.softDisc(c,r*1.6,g?GUARD_FLAT:DEEP,.24f*a);
                FxLib.ringPlane(m,c.add(go.multiply(.1)),side,upv,.18+.75*sz*Ease.out(s.burstU(),0,1),.07,g?GUARD_FLAT:BLUEC,.6f*a*(1-s.burstU()));
            }
        }
    }
    static Vec3d[] points(Shown s){
        if(s.guarded())return new Vec3d[]{s.punch.guardedAt.length>0?s.punch.guardedAt[0]:s.blow.fist};
        Vec3d[] at=struck(s);return at.length>0?at:new Vec3d[]{s.blow.fist};
    }
    static float plainAlpha(Shown s){return Ease.smooth(s.t,s.hit()-.006f,s.hit()+.012f)*(float)Math.pow(1-s.burstU(),.7);}
    static float plainSize(Shown s){return (float)((.62+.38*Ease.out(s.t,s.hit(),s.hit()+.07f))*s.size()*1.5*(1-.15*s.burstU()));}

    // ───────────────────────────── the light it casts ─────────────────────────────

    /** The effect layer: the gathering fist lights the world about it, the blow lights where it lands. */
    static void frame(FxFrame f,Vec3d camera){
        for(var s:FRAME){
            float c=StoneCombo.charge(s.punch,s.t);
            if(c>0&&s.body!=null)f.light(s.fistAt(s.t),0x8fd8ff,5,1.1f*c);
            if(s.blow==null)continue;
            float a=plainAlpha(s);
            if(a>0)f.light(points(s)[0],s.guarded()?0xb8c8ff:0xb4e6ff,s.big()?6:4,(s.big()?1.6f:1f)*a);
        }
    }
}
