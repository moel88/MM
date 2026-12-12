package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.EffectMesh;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.Beat;
import dev.sangwoo.celestialfall.client.stand.StandBeatdown.Body;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import dev.sangwoo.celestialfall.client.vfx.FxMeshes;
import dev.sangwoo.celestialfall.client.vfx.FxSolids;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Book;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Paint;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import dev.sangwoo.celestialfall.client.vfx.FxToss;
import dev.sangwoo.celestialfall.stand.CrazyDiamondStance;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.on;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.up;

/**
 * The light of Crazy Diamond's G, its beatdown (2.179.0: made anew on its clip's sound, every part of it chosen here;
 * CrazyDiamondRules has the user's words), drawn with the textured effects (a new character's skills are: "새 방식") in
 * the pink of its body, and the earth's own dust and pieces where they crash. Every piece is a function of the
 * beatdown's clock (DiamondBeatdown.Beat.age), so every client draws it the same from the same word.
 * <ul>
 * <li>Its opening punch: light drawn in to its cocked fist, a smear after it as it is thrown, a burst where it lands (a
 * guard's blue on a guard it breaks), light sprayed out of the back of whom it struck.</li>
 * <li>It seizes them: a flash at their collar as its hand closes, dust kicked up off the ground as they are yanked up.</li>
 * <li>Its fist drawn back by its head: light drawn in to it, quicker and quicker, lightning crackling round it.</li>
 * <li>Its great blow: a smear after the fist, a big burst where it lands (held with its hit-stop), a cone of shock thrown
 * out along the blow, rings, light sprayed out of their back, sparks, lightning.</li>
 * <li>Its rush: every fist a smear of light from where it was drawn back to where it stops; each one landing bursts on
 * them where it lands, the heavy ones bigger, with a ring of pressure and speed lines, light sprayed out of their back,
 * sparks raining down to the ground under them, dust there for each heavy one; a faint cone of air ahead of it.</li>
 * <li>Its last blow: light gathered in the fist it draws back, a smear as it comes in, a big burst held with its hit-stop
 * (a pink impact frame: the two of the cutscene's, less for those near), a cone of shock and rings racing on along the
 * blow, light sprayed out of their back, sparks, lightning.</li>
 * <li>Their flight: a trail of pink light behind them, lines of speed streaming past, sparks falling off them.</li>
 * <li>Their crash: a burst on the ground, rings of shock and speed lines out along it, the ground heaving and its pieces
 * thrown up (solids), a crater torn in it glowing pink and cooling (the frame's decal), dust thrown up round it and
 * rising; a little more as they bounce, a trail of it as they slide.</li>
 * </ul>
 * Not over the whole screen but the last blow's impact frame. Should the textured effects not be drawable, a plain
 * version of its bursts is drawn flat.
 */
final class DiamondBeatdownFx {
    private DiamondBeatdownFx(){}
    static final FxTex.Palette PINK=FxTex.Palette.DIAMOND,GUARD_BLUE=FxTex.Palette.GUARD;
    /** How long a burst plays out (seconds): the opening punch's, a fist of the rush's, the great blow's, the last blow's, the crash's. */
    static final float OPEN_BURST=.42f,BLOW=.26f,FIRST_BURST=.5f,FINAL_BURST=.62f,CRASH_BURST=.6f;
    /** How big (blocks): a fist of the rush's burst (a heavy one's this many times), the great blow's half, the last blow's, the crash's. */
    static final double BLOW_SIZE=.44,HEAVY_SIZE=1.55,FIRST_HALF=.95,FINAL_HALF=1.15,CRASH_HALF=1.5;
    /** Where the fronts of the ring shapes are, of their halves. */
    static final double RING_B_FRONT=.76,RING_SOFT_FRONT=.66;
    /** The last blow's impact frame, in its pink. */
    static final FxFrame.ImpactLook DIAMOND_FRAME=new FxFrame.ImpactLook(0x1c0414,0xffe6f4,0xfff0f8,0x12020c,0xb0186e);
    /** The plain version's colours. */
    static final int INK=0x2c0624,DEEP=0xd2338f,PINKC=0xff79c8,PALE=0xffd4ee;
    /** How many pieces of the ground their crash throws up. */
    static final int PIECES=14;

    static double hash(int seed){return Ease.hash(seed);}

    // ───────────────────────────── this frame's ─────────────────────────────

    /** A beatdown this frame: it, how far in (seconds), its stand's body where it was drawn (null if not), the one struck (null when out of sight). */
    record Shown(Beat b,float t,StandPresence.Body body,LivingEntity victim){
        int seed(){return b.seed;}
        boolean scene(){return b.scene;}
        /** When it was cut short (NaN: not). */
        float cutAt(){return b.cut&&!Float.isNaN(b.ended)?b.ended:Float.NaN;}
        /** Whether it got as far as {@code at} (not cut short before it). */
        boolean reached(float at){float c=cutAt();return Float.isNaN(c)||c>=at;}
    }
    private static final List<Shown> FRAME=new ArrayList<>();
    private static float delta;

    /** Gathers this frame's beatdowns (within 96 blocks of the camera, where it is or where they come down); returns whether any show. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        FRAME.clear();delta=tickDelta;
        if(mc.world==null)return false;
        for(var b:DiamondBeatdown.all()){
            float t=b.age(tickDelta);
            if(t<0||t>b.over()+4f)continue;
            var user=mc.world.getPlayerByUuid(b.user);
            Vec3d near=b.scene?b.hold:user==null?null:user.getPos();
            if(near==null)continue;
            if(near.squaredDistanceTo(camera)>96*96&&(!b.scene||b.land.squaredDistanceTo(camera)>96*96))continue;
            LivingEntity v=b.scene&&mc.world.getEntityById(b.victim) instanceof LivingEntity l?l:null;
            FRAME.add(new Shown(b,t,DiamondPresence.body(b.user),v));
        }
        return !FRAME.isEmpty();
    }

    static Paint light(FxTex.Palette pal,float alpha,float heat){return Paint.light(pal,alpha,heat);}
    static Paint ink(FxTex.Palette pal,float alpha){return Paint.ink(pal,alpha);}
    /** 0 within a block of the camera, 1 from 2.6 blocks: what is at the lens is not laid over the screen. */
    static float near(FxTex.Mesh m,Vec3d p){return Ease.smooth((float)p.distanceTo(m.camera()),1f,2.6f);}

    // ───────────────────────────── where things are ─────────────────────────────

    /** {@code f} (blocks ahead, right, up from the feet at its size 1) leaned {@code lean} degrees forward about its waist, as the renderer leans it. */
    static float[] leaned(float[] f,float lean){
        if(Math.abs(lean)<.01f)return f;
        double l=Math.toRadians(lean),w=CrazyDiamondRenderer.WAIST,h=f[2]-w;
        return new float[]{(float)(f[0]*Math.cos(l)+h*Math.sin(l)),f[1],(float)(w+h*Math.cos(l)-f[0]*Math.sin(l))};
    }
    /** The stances its fists are thrown from and into outside the rush: its guard, its grip, drawn back by its head, wound up, thrown, standing over them. */
    static final int[] HELD={DiamondBeatdown.GUARD,DiamondBeatdown.GRIP,DiamondBeatdown.GRIP_COCK,DiamondBeatdown.DORA_WIND,DiamondBeatdown.DORA,DiamondBeatdown.HERO};
    /** Its fist {@code side} (0 left, 1 right) at {@code t}: its stances there, at its arms' size, leaned. Null if none of them is on. */
    static float[] fist(Beat b,float t,int side){
        float[] w=new float[CrazyDiamondStance.NAMES.size()];DiamondBeatdown.stances(b,t,w);
        float size=DiamondBeatdown.armSize(b,t),sum=0;float[] out=new float[3];
        for(int s:HELD){
            if(w[s]<=0)continue;
            float[] f=DiamondRush.grown(s,side,size);
            for(int i=0;i<3;i++)out[i]+=f[i]*w[s];sum+=w[s];
        }
        if(sum<1e-3f)return null;
        for(int i=0;i<3;i++)out[i]/=sum;
        return leaned(out,DiamondBeatdown.lean(b,t));
    }
    /** Its right fist at {@code t} where the stand is drawn now. */
    static Vec3d fistOn(Shown s,float t){
        if(s.body==null)return null;
        float[] f=fist(s.b,t,1);return f==null?null:on(f,s.body);
    }
    /** Its fist {@code side} at {@code t} where the cutscene puts the stand then (not as drawn). */
    static Vec3d fistAt(Beat b,float t,int side,double scale){
        float[] f=fist(b,t,side);if(f==null)return null;
        return on(f,new StandPresence.Body(DiamondBeatdown.standFeet(b,t),b.yaw,(float)scale,null));
    }
    static double scale(Shown s){return s.body==null?1:s.body.scale();}
    /** Where a great blow lands on them (just out of their chest's front, as they are shown then, without the fists' jolts). */
    static Vec3d landsOn(Beat b,float at){return DiamondBeatdown.point(b,DiamondBeatdown.victim(b,at,false),-.3,DiamondBeatdown.CHEST);}
    /** Where on the one struck the rush's fist {@code k} lands: their face, chest or belly as it strikes, on the side it comes in on, as they are drawn now. */
    static Vec3d hitOn(Beat b,Body v,int k){
        int h=DiamondRushHits.height(DiamondBeatdown.fistStance(b,k));
        double up=h==1?1.5:h==0?1.18:.86;
        return DiamondBeatdown.point(b,v,-.3,up).add(b.r.multiply(DiamondRushHits.side(k)*.13));
    }

    // ───────────────────────────── the textured passes ─────────────────────────────

    /** Everything of this frame's beatdowns, in either pass (the mesh draws only what is its own). */
    static void tex(FxTex.Mesh m){
        for(var s:FRAME){
            float t=s.t;
            if(t<DiamondBeatdown.LANDS+OPEN_BURST+.4f){charge(m,s);strike(m,s);opened(m,s);}
            if(!s.scene())continue;
            if(t>=DiamondBeatdown.GRAB-.05f&&t<DiamondBeatdown.GRAB+.6f)grip(m,s);
            if(t>=DiamondBeatdown.COCK-.05f&&t<DiamondBeatdown.FIRST+.05f)cock(m,s);
            if(t>=DiamondBeatdown.COCKED&&t<DiamondBeatdown.FIRST+FIRST_BURST+.9f)first(m,s);
            if(t>=DiamondBeatdown.BARRAGE_FROM&&t<DiamondBeatdown.DRAW+1f){rush(m,s);blows(m,s);}
            if(t>=DiamondBeatdown.DRAW&&t<DiamondBeatdown.FINAL+.05f)load(m,s);
            if(t>=DiamondBeatdown.LOADED&&t<DiamondBeatdown.FINAL+FINAL_BURST+1f)last(m,s);
            if(t>=DiamondBeatdown.LAUNCH&&t<DiamondBeatdown.CRASH+.3f)flight(m,s);
            if(t>=DiamondBeatdown.CRASH-.02f&&s.reached(DiamondBeatdown.CRASH))crash(m,s);
            if(!m.light())dust(m,s);
        }
    }
    /** The opening punch's charge: light drawn in to its cocked fist as it winds up, gone as it lands (or stops short). */
    static void charge(FxTex.Mesh m,Shown s){
        float t=s.t,LANDS=DiamondBeatdown.LANDS;if(t>=LANDS+.01f||s.body==null)return;
        float a=Ease.smooth(t,.05f,DiamondBeatdown.WOUND);
        if(!Float.isNaN(s.b.stopped))a*=1-Ease.smooth(t,s.b.stopped,s.b.stopped+.06f);
        if(a<=.002f)return;
        Vec3d p=fistOn(s,t);if(p==null)return;
        double sc=s.body.scale();int seed=s.seed();
        float build=Ease.smooth(t,.05f,LANDS-.06f),pulse=.5f+.5f*(float)Math.sin(t*46);
        m.sprite(p,(.42+.3*build+.04*pulse)*sc,-t*1.4,Book.SWIRL,(t-.05f)*2.4f,light(PINK,.72f*a,1.1f+.35f*build).seed(seed+61));
        m.sprite(p,(.3+.2*build+.05*pulse)*sc,0,Shape.GLOW,light(PINK,.34f*a,1.05f));
        m.sprite(p,(.22+.26*build+.05*pulse)*sc,t*1.4,Shape.FLARE,light(PINK,.8f*a,1.45f).seed(seed));
        motes(m,p,t,.06f,LANDS,a,sc,seed,PINK,1.4);
    }
    /** Motes of light drawn in to {@code p} from {@code from} to {@code to} (seconds), each a streak that runs faster as it nears. */
    static void motes(FxTex.Mesh m,Vec3d p,float t,float from,float to,float a,double sc,int seed,FxTex.Palette pal,double reach){
        for(int k=0;k<12;k++){
            float born=from+(to-from-.22f)*(float)hash(seed+k*3),u=(t-born)/.22f;if(u<0||u>=1)continue;
            double az=hash(seed+k*5)*Math.PI*2+u*1.4,el=(hash(seed+k*7)-.5)*2.2,r=(reach*(1-u)*(1-u)*(.5+.5*hash(seed+k*11))+.1)*sc;
            Vec3d d=new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
            Vec3d head=p.add(d.multiply(r)),tail=p.add(d.multiply(r+(.14+.4*u)*sc));
            float al=a*(float)Math.sin(Math.PI*Math.min(1,u*1.15+.15));
            m.stretch(tail,head,(.04+.02*u)*sc,Shape.SPARK,light(pal,al,1.35f).seed(seed+k));
        }
    }
    /** The opening punch thrown: a smear of light after the fist (inked round its edge), worn away from its tail as it lands. */
    static void strike(FxTex.Mesh m,Shown s){
        float t=s.t,LOAD=DiamondBeatdown.LOAD,LANDS=DiamondBeatdown.LANDS;
        if(s.body==null||t<LOAD+.02f||t>LANDS+.2f)return;
        float a=Ease.smooth(t,LOAD+.02f,LOAD+.06f);
        if(!Float.isNaN(s.b.stopped)&&s.b.stopped<LANDS)a*=1-Ease.smooth(t,s.b.stopped,s.b.stopped+.06f);
        if(a<=0)return;
        float wear=Ease.smooth(t,LANDS-.005f,LANDS+.17f);if(wear>=1)return;
        Vec3d start=fistOn(s,LOAD),end=fistOn(s,Math.min(t,LANDS));if(start==null||end==null)return;
        smear(m,start,end,.3*s.body.scale(),a,wear,s.seed()+3);
    }
    /** A streak of light over a great blow's last stretch, from {@code start} to {@code end} (light only), worn {@code wear} from its tail. */
    static void streak(FxTex.Mesh m,Vec3d start,Vec3d end,double half,float a,float wear,int seed){
        Vec3d along=end.subtract(start);if(along.lengthSquared()<1e-4||a<=0||wear>=1)return;
        Vec3d dir=along.normalize(),tail=start.lerp(end,.5),head=end.add(dir.multiply(.1));
        float shown=Math.min(near(m,end),near(m,tail));if(shown<=0)return;
        m.stretch(tail,head,half,Shape.SMEAR,light(PINK,.7f*a*shown,1.25f).worn(wear,.3f).seed(seed));
    }
    /** A smear of light from {@code start} to {@code end} (inked round its edge), worn {@code wear} from its tail. */
    static void smear(FxTex.Mesh m,Vec3d start,Vec3d end,double half,float a,float wear,int seed){
        Vec3d along=end.subtract(start);if(along.lengthSquared()<1e-4||a<=0||wear>=1)return;
        Vec3d dir=along.normalize(),tail=start.add(along.multiply(.06)),head=end.add(dir.multiply(.12));
        float shown=Math.min(near(m,end),near(m,start.lerp(end,.35)));if(shown<=0)return;
        m.stretch(tail,head,half,Shape.SMEAR,ink(PINK,.3f*a*shown).worn(wear,.25f).seed(seed));
        m.stretch(tail,head,half,Shape.SMEAR,light(PINK,.82f*a*shown,1.2f).worn(wear,.25f).seed(seed));
    }
    /**
     * Where the opening punch lands: a burst playing out (inked), a glint, a ring square to the punch (a guard's blue on
     * one it breaks; small, in the air, on no one); on whom it struck, light sprayed out of their back.
     */
    static void opened(FxTex.Mesh m,Shown s){
        var b=s.b;float LANDS=DiamondBeatdown.LANDS,at=b.scene?LANDS:b.landedAt;
        if(Float.isNaN(at)||!Float.isNaN(b.stopped)&&b.stopped<LANDS)return;
        float age=s.t-at;if(age<-.01f||age>=OPEN_BURST)return;
        Vec3d p=b.scene?DiamondBeatdown.point(b,DiamondBeatdown.victim(b,LANDS,false),-.32,1.25):fistOn(s,LANDS);
        if(p==null)return;
        boolean guard=!b.scene&&b.broke,none=!b.scene&&b.met<0;
        burst(m,b,p,b.f,age,OPEN_BURST,none?.55:.9,guard?GUARD_BLUE:PINK,s.seed()+5,b.scene?10:0,1);
    }
    /**
     * A blow's burst at {@code p} going {@code go}, {@code age} into its {@code life}: the burst playing out (inked), a
     * glint, a ring square to the blow; {@code rays} lines of light sprayed out the far side, {@code far} times as long.
     */
    static void burst(FxTex.Mesh m,Beat b,Vec3d p,Vec3d go,float age,float lifeTime,double half,FxTex.Palette pal,int seed,int rays,double far){
        float life=Math.max(0,age)/lifeTime,la=Ease.smooth(age,-.006f,.012f)*near(m,p);
        if(life>=1||la<=0)return;
        Vec3d side=b.r,upv=up(go,side);double turn=hash(seed)*Math.PI*2;
        m.sprite(p,half,turn,Book.BURST,life,ink(pal,.72f*la).seed(seed+7));
        m.sprite(p,half,turn,Book.BURST,life,light(pal,.92f*la,1.15f).seed(seed+7));
        float kick=la*(1-life)*(1-life);
        m.sprite(p,half*.6,turn*.3,Shape.FLARE,light(pal,kick,1.6f).seed(seed+1));
        double R=(.1+.85*half*Ease.out(life,0,1))/RING_B_FRONT;
        m.plane(p.add(go.multiply(.1)),side.multiply(R),upv.multiply(R),Shape.RING_B,light(pal,.6f*la*(1-life),1.05f).worn(Ease.smooth(life,.4f,1),.2f).seed(seed+3));
        float sp=la*(1-Ease.smooth(life,.3f,1));
        if(sp>0)for(int k=0;k<rays;k++){
            double ang=hash(seed+k*5)*Math.PI*2,spread=.12+.35*hash(seed+k*7);
            Vec3d d=go.add(side.multiply(Math.cos(ang)*spread)).add(upv.multiply(Math.sin(ang)*spread)).normalize();
            double len=(.5+.9*hash(seed+k*11))*far*Ease.out(life,0,.6f);
            Vec3d q=p.add(go.multiply(.55)).add(d.multiply(.15+len*.5));
            m.stretch(q,q.add(d.multiply(len*.6+.05)),.05,Shape.STREAK,light(pal,sp,k%4==0?1.5f:1.15f).worn(Ease.smooth(life,.4f,1),.2f).seed(seed+k*3));
        }
    }
    /** It seizes them: a flash at their collar as its hand closes on it, a ring square to its arm. */
    static void grip(FxTex.Mesh m,Shown s){
        var b=s.b;float age=s.t-DiamondBeatdown.GRAB;if(age<-.01f||age>=.32f)return;
        Vec3d p=DiamondBeatdown.point(b,DiamondBeatdown.victim(b,Math.max(s.t,DiamondBeatdown.GRAB),false),-.24,DiamondBeatdown.COLLAR);
        float life=Math.max(0,age)/.32f,la=Ease.smooth(age,-.006f,.01f)*near(m,p);if(la<=0)return;
        int seed=s.seed()+211;double turn=hash(seed)*Math.PI*2;
        m.sprite(p,.42,turn,Book.BURST,life,ink(PINK,.5f*la).seed(seed));
        m.sprite(p,.42,turn,Book.BURST,life,light(PINK,.8f*la,1.2f).seed(seed));
        m.sprite(p,.32,turn*.4,Shape.FLARE,light(PINK,la*(1-life)*(1-life),1.6f).seed(seed+1));
        Vec3d upv=up(b.f,b.r);double R=(.08+.5*Ease.out(life,0,1))/RING_B_FRONT;
        m.plane(p,b.r.multiply(R),upv.multiply(R),Shape.RING_B,light(PINK,.5f*la*(1-life),1.05f).seed(seed+3));
    }
    /** Its fist drawn back by its head: light drawn in to it, quicker and quicker, lightning crackling round it, gone as it is thrown. */
    static void cock(FxTex.Mesh m,Shown s){
        float t=s.t,from=DiamondBeatdown.COCK,to=DiamondBeatdown.FIRST;
        float a=Ease.smooth(t,from,from+.06f)*(1-Ease.smooth(t,to-.02f,to+.02f));if(a<=.002f)return;
        Vec3d p=fistOn(s,t);if(p==null)return;
        double sc=scale(s);int seed=s.seed()+301;
        float build=Ease.smooth(t,from,DiamondBeatdown.COCKED),pulse=.5f+.5f*(float)Math.sin(t*(50+40*build));
        m.sprite(p,(.46+.32*build+.05*pulse)*sc,-t*2.2,Book.SWIRL,(t-from)*3.2f,light(PINK,.8f*a,1.2f+.4f*build).seed(seed+61));
        m.sprite(p,(.34+.22*build+.06*pulse)*sc,0,Shape.GLOW,light(PINK,.42f*a,1.05f));
        m.sprite(p,(.26+.3*build+.06*pulse)*sc,t*1.8,Shape.FLARE,light(PINK,.9f*a,1.55f).seed(seed));
        motes(m,p,t,from-.04f,to,a,sc,seed,PINK,1.6);
        for(int k=0;k<3;k++){
            int sd=seed+k*13+(int)(t*24)*7;
            Vec3d d=new Vec3d(hash(sd)-.5,hash(sd+1)-.2,hash(sd+2)-.5);if(d.lengthSquared()<1e-4)continue;
            crackle(m,p,d.normalize(),(.3+.3*hash(sd+3))*sc,sd,.6f*a*build);
        }
    }
    /** A crackle of pink lightning from {@code p} out along {@code d}, {@code len} blocks: a jagged line of light, white at its heart. */
    static void crackle(FxTex.Mesh m,Vec3d p,Vec3d d,double len,int seed,float a){
        if(a<=.01f)return;
        Vec3d sd=d.crossProduct(new Vec3d(0,1,0));if(sd.lengthSquared()<1e-6)sd=new Vec3d(1,0,0);sd=sd.normalize();Vec3d upv=sd.crossProduct(d).normalize();
        Vec3d prev=p;int n=5;
        for(int i=1;i<=n;i++){
            double u=i/(double)n;
            Vec3d q=p.add(d.multiply(len*u));
            if(i<n)q=q.add(sd.multiply((hash(seed+i*7)-.5)*len*.32)).add(upv.multiply((hash(seed+i*11)-.5)*len*.32));
            m.stretch(prev,q,.03,Shape.STREAK,light(PINK,a,1.75f).seed(seed+i));
            prev=q;
        }
    }
    /**
     * Its great blow: a smear after the fist; where it lands, a big burst (its life held through the hit-stop), a cone of
     * shock thrown out along the blow beyond them, a soft ring of pressure, rings of speed lines, light sprayed out of
     * their back, sparks raining down, lightning.
     */
    static void first(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t,from=DiamondBeatdown.COCKED,at=DiamondBeatdown.FIRST;
        double sc=scale(s);int seed=s.seed()+401;
        if(t<at+.25f){
            Vec3d start=fistAt(b,from,1,sc),head=fistAt(b,Math.min(t,at),1,sc);
            if(start!=null&&head!=null)streak(m,start,head,.2*sc,Ease.smooth(t,from,from+.03f),Ease.smooth(t,at+DiamondBeatdown.FIRST_STOP,at+DiamondBeatdown.FIRST_STOP+.12f),seed+3);
        }
        if(t<at-.01f)return;
        // its life held through the hit-stop
        float age=DiamondBeatdown.held(t,at,DiamondBeatdown.FIRST_STOP)-at;
        Vec3d p=landsOn(b,at),go=b.f;
        burst(m,b,p,go,age,FIRST_BURST,FIRST_HALF,PINK,seed+5,14,1.5);
        float life=Math.min(1,Math.max(0,age)/FIRST_BURST),la=Ease.smooth(age,-.006f,.012f)*near(m,p);
        Vec3d side=b.r,upv=up(go,side);
        if(life<1&&la>0){
            m.sprite(p,.55,hash(seed)*6,Shape.FLARE_B,light(PINK,.85f*la*(1-life)*(1-life),1.75f).seed(seed+9));
            m.sprite(p,.9,0,Shape.GLOW,light(PINK,.3f*la*(1-life),1.05f));
            double L=1.4+1.6*Ease.out(life,0,1);
            m.plane(p.add(go.multiply(.2)),side.multiply(L),upv.multiply(L),Shape.RING_LINES,light(PINK,.6f*la*(1-life),1.2f).worn(Ease.smooth(life,.3f,.85f),.2f).seed(seed+11));
        }
        // a cone of shock out of their back, along the blow
        float cone=Math.max(0,age)/.42f;
        if(cone<1&&la>0)FxMeshes.cone(m,p.add(go.multiply(.2)),go,(1.2+1.4*Ease.out(cone,0,1))*sc,.12*sc,(.5+.6*Ease.out(cone,0,1))*sc,t*9f,.42f*la*(1-cone),Paint.flow(PINK,1,1.1f).seed(seed+13),12,24);
        // a soft ring of pressure racing on along it
        float ring=Math.max(0,age)/.5f;
        if(ring<1&&la>0){double P=(.4+1.3*Ease.out(ring,0,1))/RING_SOFT_FRONT;m.plane(p.add(go.multiply(.5+1.6*Ease.out(ring,0,1))),side.multiply(P),upv.multiply(P),Shape.RING_SOFT,light(PINK,.45f*la*(1-ring),1.05f).seed(seed+15));}
        if(m.light()&&age>=0){
            double ground=b.hold.y+.03;
            for(int k=0;k<14;k++){
                int sd=seed+k*17;float sl=.45f+.35f*(float)hash(sd+51);if(age>=sl)continue;
                double az=(hash(sd+53)-.5)*2.6,el=(hash(sd+57)-.3)*1.6,speed=3+3.5*hash(sd+59);
                Vec3d d=go.multiply(Math.cos(el)*Math.cos(az)).add(side.multiply(Math.cos(el)*Math.sin(az))).add(upv.multiply(Math.sin(el))).normalize();
                HeavyPunchFx.spark(m,FxToss.over(p.add(go.multiply(.3)),d.multiply(speed),3.0,17,ground,.36,.6),age,sl,PINK,Ease.smooth(age,0,.01f),sd,.04);
            }
            float zap=1-Ease.smooth(age,.05f,.3f);
            for(int k=0;k<3;k++){int sd=seed+k*29+(int)(t*20)*3;Vec3d d=go.add(side.multiply((hash(sd)-.5)*1.6)).add(upv.multiply((hash(sd+1)-.5)*1.6)).normalize();crackle(m,p,d,.5+.5*hash(sd+2),sd,.7f*zap*la);}
        }
    }
    /** The rush: its fists' smears (the body's, inked), a faint cone of air ahead of it. Their bursts are on whom they land ({@link #blows}). */
    static void rush(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t,u=t-DiamondBeatdown.FISTS_FROM,end=DiamondBeatdown.DRAW-DiamondBeatdown.FISTS_FROM;
        if(s.body==null||u<0)return;
        float arms=DiamondBeatdown.armSize(b,t),half=DiamondRush.HALF;double sc=s.body.scale(),sz=DiamondRushFx.SIZE*arms*sc;
        int now=(int)Math.floor(u/half),seed=b.seed;
        for(int k=Math.max(0,now-2);k<=now;k++){
            float begins=k*half,impact=DiamondRushHits.impact(k,seed),lands=begins+impact*half;if(begins>=end)break;
            float[] from=DiamondRush.grown(k==0?DiamondBeatdown.READY:DiamondBeatdown.fistStance(b,k-1),k&1,arms);
            float[] stop=DiamondRush.grown(DiamondBeatdown.fistStance(b,k),k&1,arms*(1+DiamondRush.STRETCH));
            Vec3d f0=on(from,s.body),f1=on(stop,s.body),along=f1.subtract(f0);
            if(along.lengthSquared()<1e-4)continue;
            float struck=Math.min(u,Math.min(lands,end)),strike=(struck-begins)/half;
            float landed=lands<=end?u-lands:u-end;
            float a=Ease.smooth(strike/impact,.05f,.3f),wear=Ease.smooth(landed,-.01f,.07f);
            if(a<=0||wear>=1)continue;
            Vec3d head=f0.lerp(f1,DiamondRushHits.out(strike,impact)),tail=f0.add(along.multiply(.12));
            if(head.subtract(tail).lengthSquared()<1e-4)continue;
            a*=near(m,head);if(a<=.003f)continue;
            int sd=seed+k*7;
            m.stretch(tail,head,.24*sz,Shape.SMEAR,ink(PINK,.42f*a).worn(wear,.25f).seed(sd));
            m.stretch(tail,head,.24*sz,Shape.SMEAR,light(PINK,.75f*a,1.15f).worn(wear,.25f).seed(sd));
        }
        float on=DiamondBeatdown.barrage(t);
        if(on>0){
            Vec3d w=b.f,c=DiamondRushFx.front(s.body,arms);
            float flicker=.78f+.22f*(float)Math.sin(t*Math.PI/half);
            FxMeshes.cone(m,c.subtract(w.multiply(.15*sc)),w,1.8*sc,.16*sc,.62*sc,t*7f,.18f*on*flicker*near(m,c.add(w.multiply(.9*sc))),Paint.flow(PINK,1,1.0f).seed(seed+91),12,24);
        }
    }
    /** A rush fist landed on them, on them now: where, how long ago (seconds), which, how hard. */
    record Hit(Vec3d at,float age,int k,boolean heavy,int seed){}
    /** The rush's fists that landed on them within {@code within} seconds of now. */
    static List<Hit> hits(Shown s,float within){
        var out=new ArrayList<Hit>();var b=s.b;float t=s.t;
        int n=DiamondBeatdown.fists(b,t);if(n<=0)return out;
        Body v=DiamondBeatdown.victim(b,Math.min(t,DiamondBeatdown.FINAL-.01f));
        for(int k=n-1;k>=0;k--){
            float at=DiamondBeatdown.fistAt(b,k),age=t-at;if(age>=within)break;if(age<0)continue;
            out.add(new Hit(hitOn(b,v,k),age,k,DiamondRushHits.heavy(k,b.seed),b.seed+k*131));
        }
        return out;
    }
    /** Each fist's burst on them as it lands (a heavy one's bigger, with a ring of pressure and speed lines), light sprayed out of their back, sparks down to the ground. */
    static void blows(FxTex.Mesh m,Shown s){
        Vec3d go=s.b.f,side=s.b.r,upv=up(go,side);
        for(var h:hits(s,DiamondRushFx.SPARKS)){
            float life=h.age/BLOW,a=Ease.smooth(h.age,0,.015f)*(float)Math.pow(1-Math.min(1,life),.8)*near(m,h.at);
            double size=BLOW_SIZE*(.85+.3*hash(h.seed+5))*(h.heavy?HEAVY_SIZE:1),half=size/.81*1.05;
            double turn=hash(h.seed)*Math.PI*2;
            if(life<1&&a>0){
                float kick=a*(1-life)*(1-life);
                m.sprite(h.at,half,turn,Book.BURST,life,ink(PINK,.6f*a).seed(h.seed));
                m.sprite(h.at,half,turn,Book.BURST,life,light(PINK,.88f*a,1.15f).seed(h.seed));
                m.sprite(h.at,size*.75,turn*.3,Shape.FLARE,light(PINK,kick,1.55f).seed(h.seed+1));
                double R=(.18+.75*Ease.out(life,0,1))/RING_B_FRONT;
                m.plane(h.at.subtract(go.multiply(.1)),side.multiply(R),upv.multiply(R),Shape.RING_B,light(PINK,.55f*a*(1-life),1.05f).worn(Ease.smooth(life,.3f,1),.2f).seed(h.seed+2));
                if(h.heavy){
                    double P=(.3+1.1*Ease.out(life,0,.8f))/RING_SOFT_FRONT;
                    m.plane(h.at.add(go.multiply(.35)),side.multiply(P),upv.multiply(P),Shape.RING_SOFT,light(PINK,.5f*a*(1-life),1.1f).seed(h.seed+9));
                    m.sprite(h.at,size*1.15,turn*.7+.8,Shape.FLARE,light(PINK,.7f*kick,1.7f).seed(h.seed+10));
                    m.sprite(h.at,size*(1.6+1.1*Ease.out(life,0,.5f)),turn,Shape.RING_LINES,light(PINK,.7f*a*(1-life),1.25f).worn(Ease.smooth(life,.25f,.8f),.2f).seed(h.seed+12));
                }
                float sp=a*(1-Ease.smooth(life,.3f,1));int rays=h.heavy?12:7;double far=h.heavy?1.5:1;
                if(sp>0)for(int k=0;k<rays;k++){
                    double ang=hash(h.seed+k*5+3)*Math.PI*2,spread=.15+.4*hash(h.seed+k*7);
                    Vec3d d=go.add(side.multiply(Math.cos(ang)*spread)).add(upv.multiply(Math.sin(ang)*spread)).normalize();
                    double len=(.4+.8*hash(h.seed+k*11))*far*Ease.out(life,0,.6f);
                    Vec3d q=h.at.add(go.multiply(.5)).add(d.multiply(.15+len*.5));
                    m.stretch(q,q.add(d.multiply(len*.6+.05)),.045,Shape.STREAK,light(PINK,sp,k%4==0?1.5f:1.15f).worn(Ease.smooth(life,.4f,1),.2f).seed(h.seed+k*3));
                }
            }
            if(!m.light())continue;
            double ground=s.b.hold.y+.03;
            for(int k=0;k<(h.heavy?8:3);k++){
                int sd=h.seed+k*17;float sl=.35f+.25f*(float)hash(sd+51);if(h.age>=sl)continue;
                double az=(hash(sd+53)-.5)*2.8,el=(hash(sd+57)-.3)*1.5,speed=2.2+3.2*hash(sd+59);
                Vec3d d=go.multiply(Math.cos(el)*Math.cos(az)).add(side.multiply(Math.cos(el)*Math.sin(az))).add(upv.multiply(Math.sin(el))).normalize();
                HeavyPunchFx.spark(m,FxToss.over(h.at.add(go.multiply(.3)),d.multiply(speed),3.0,17,ground,.36,.6),h.age,sl,PINK,Ease.smooth(h.age,0,.01f),sd,.035);
            }
        }
    }
    /** Loading its last blow: light gathered in its drawn-back fist (a swirl, motes, rings closing on it), stronger and stronger. */
    static void load(FxTex.Mesh m,Shown s){
        float t=s.t,DRAW=DiamondBeatdown.DRAW,FINAL=DiamondBeatdown.FINAL;
        float a=Ease.smooth(t,DRAW+.04f,DRAW+.2f)*(1-Ease.smooth(t,FINAL-.01f,FINAL+.03f));if(a<=.002f)return;
        Vec3d p=fistOn(s,t);if(p==null)return;
        double sc=scale(s);int seed=s.seed()+501;
        float build=Ease.smooth(t,DRAW,DiamondBeatdown.LOADED),pulse=.5f+.5f*(float)Math.sin(t*(30+50*build));
        m.sprite(p,(.55+.5*build+.06*pulse)*sc,-t*2.0,Book.SWIRL,(t-DRAW)*3f,light(PINK,.82f*a,1.2f+.5f*build).seed(seed+61));
        m.sprite(p,(.45+.35*build+.06*pulse)*sc,0,Shape.GLOW,light(PINK,.45f*a,1.05f));
        m.sprite(p,(.32+.4*build+.07*pulse)*sc,t*1.6,Shape.FLARE,light(PINK,.95f*a,1.6f).seed(seed));
        motes(m,p,t,DRAW,FINAL,a,sc,seed,PINK,2.4);
        Vec3d w=s.b.f,side=s.b.r,upv=up(w,side);
        for(int k=0;k<3;k++){
            float at=DRAW+.04f+.07f*k,end=at+.14f;if(t<at||t>=end)continue;
            float u=Ease.in(t,at,end);double R=(.12+.75*(1-u))*sc/RING_B_FRONT;
            m.plane(p,side.multiply(R),upv.multiply(R),Shape.RING_B,light(PINK,a*.55f*Ease.smooth(t,at,at+.03f)*(.35f+.65f*u),.95f).seed(seed+k*7));
        }
        for(int k=0;k<4;k++){int sd=seed+k*13+(int)(t*24)*7;Vec3d d=new Vec3d(hash(sd)-.5,hash(sd+1)-.3,hash(sd+2)-.5);if(d.lengthSquared()>1e-4)crackle(m,p,d.normalize(),(.35+.35*hash(sd+3))*sc,sd,.65f*a*build);}
    }
    /**
     * Its last blow: a smear after the fist as it comes in; where it lands, a big burst (held through its hit-stop), a cone
     * of shock and rings racing on along the blow, light sprayed out of their back, sparks thrown on, lightning.
     */
    static void last(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t,FINAL=DiamondBeatdown.FINAL,from=DiamondBeatdown.LOADED;
        double sc=scale(s);int seed=s.seed()+601;
        if(t<FINAL+.25f){
            Vec3d start=fistAt(b,from,1,sc),head=fistAt(b,Math.min(t,FINAL),1,sc);
            if(start!=null&&head!=null)streak(m,start,head,.24*sc,Ease.smooth(t,from,from+.03f),Ease.smooth(t,DiamondBeatdown.LAUNCH,DiamondBeatdown.LAUNCH+.14f),seed+3);
        }
        if(t<FINAL-.01f)return;
        float age=DiamondBeatdown.held(t,FINAL,DiamondBeatdown.FINAL_STOP)-FINAL;
        Vec3d p=landsOn(b,FINAL-.01f),go=b.f,side=b.r,upv=up(go,side);
        burst(m,b,p,go,age,FINAL_BURST,FINAL_HALF,PINK,seed+5,18,2);
        float life=Math.min(1,Math.max(0,age)/FINAL_BURST),la=Ease.smooth(age,-.006f,.012f)*near(m,p),kick=la*(1-life)*(1-life);
        if(life<1&&la>0){
            m.sprite(p,.85,hash(seed)*6,Shape.FLARE,light(PINK,kick,1.7f).seed(seed+1));
            m.sprite(p,.5,hash(seed)*6+.7,Shape.FLARE_B,light(PINK,.9f*kick,1.8f).seed(seed+2));
            m.sprite(p,1.2,0,Shape.GLOW,light(PINK,.34f*la*(1-life),1.05f));
            double L=1.6+2.2*Ease.out(life,0,1);
            m.plane(p.add(go.multiply(.25)),side.multiply(L),upv.multiply(L),Shape.RING_LINES,light(PINK,.65f*la*(1-life),1.25f).worn(Ease.smooth(life,.3f,.85f),.2f).seed(seed+11));
        }
        // a cone of shock along the blow, and rings racing on ahead of them
        float cone=Math.max(0,age)/.5f;
        if(cone<1&&la>0)FxMeshes.cone(m,p.add(go.multiply(.2)),go,(1.6+2.4*Ease.out(cone,0,1))*sc,.14*sc,(.7+.9*Ease.out(cone,0,1))*sc,t*10f,.5f*la*(1-cone),Paint.flow(PINK,1,1.15f).seed(seed+13),12,24);
        for(int k=0;k<3;k++){
            float rl=(Math.max(0,age)-.04f*k)/.55f;if(rl<0||rl>=1||la<=0)continue;
            double R=(.5+.9*Ease.out(rl,0,1)-.12*k)/RING_B_FRONT;
            m.plane(p.add(go.multiply(.6+(2.2+.8*k)*Ease.out(rl,0,1))),side.multiply(R),upv.multiply(R),Shape.RING_B,light(PINK,.3f*la*(1-rl),1.05f).worn(Ease.smooth(rl,.4f,1),.2f).seed(seed+20+k));
        }
        if(m.light()&&age>=0){
            double ground=b.hold.y+.03;
            for(int k=0;k<22;k++){
                int sd=seed+k*17;float sl=.55f+.4f*(float)hash(sd+51);if(age>=sl)continue;
                double az=(hash(sd+53)-.5)*2,el=(hash(sd+57)-.25)*1.3,speed=4+5*hash(sd+59);
                Vec3d d=go.multiply(Math.cos(el)*Math.cos(az)).add(side.multiply(Math.cos(el)*Math.sin(az))).add(upv.multiply(Math.sin(el))).normalize();
                HeavyPunchFx.spark(m,FxToss.over(p.add(go.multiply(.3)),d.multiply(speed),2.6,17,ground,.36,.6),age,sl,PINK,Ease.smooth(age,0,.01f),sd,.045);
            }
            float zap=1-Ease.smooth(age,.08f,.4f);
            for(int k=0;k<4;k++){int sd=seed+k*29+(int)(t*20)*3;Vec3d d=go.add(side.multiply((hash(sd)-.5)*1.8)).add(upv.multiply((hash(sd+1)-.5)*1.8)).normalize();crackle(m,p,d,.6+.6*hash(sd+2),sd,.75f*zap*la);}
        }
    }
    /** Their flight: a trail of pink light behind them (a comet's), lines of speed streaming past them, sparks falling off them. */
    static void flight(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t,from=DiamondBeatdown.LAUNCH,to=DiamondBeatdown.CRASH;
        float a=Ease.smooth(t,from,from+.05f)*(1-Ease.smooth(t,to-.06f,to+.04f));if(a<=.003f)return;
        Vec3d now=mid(b,t),back=mid(b,Math.max(from,t-.14f));
        Vec3d along=now.subtract(back);double len=along.length();
        int seed=s.seed()+701;
        if(len>.05){
            float shown=near(m,now);
            m.stretch(back,now.add(along.multiply(.06/len)),.42,Shape.SMEAR,light(PINK,.5f*a*shown,1.15f).worn(.15f,.3f).seed(seed));
            Vec3d dir=along.multiply(1/len),side=dir.crossProduct(new Vec3d(0,1,0));
            if(side.lengthSquared()<1e-6)side=b.r;side=side.normalize();Vec3d upv=side.crossProduct(dir).normalize();
            // lines of speed streaming back past them
            for(int k=0;k<7;k++){
                float cyc=(t*5.5f+(float)hash(seed+k*3))%1f;
                double ang=hash(seed+k*5)*Math.PI*2,r=.45+.35*hash(seed+k*7);
                Vec3d c=now.add(side.multiply(Math.cos(ang)*r)).add(upv.multiply(Math.sin(ang)*r)).subtract(dir.multiply(cyc*1.6));
                m.stretch(c.subtract(dir.multiply(.6)),c,.025,Shape.STREAK,light(PINK,.55f*a*(float)Math.sin(Math.PI*cyc)*shown,1.3f).seed(seed+k));
            }
        }
        if(!m.light())return;
        // sparks falling off them as they go
        double ground=Math.min(b.hold.y,b.land.y)+.03;
        for(int k=0;k<10;k++){
            float born=from+(to-from-.2f)*k/10f,age=t-born,sl=.5f;if(age<0||age>=sl)continue;
            int sd=seed+k*17;Vec3d at=mid(b,born);
            Vec3d v=new Vec3d(hash(sd)-.5,hash(sd+1)*.6,hash(sd+2)-.5).multiply(2.4);
            HeavyPunchFx.spark(m,FxToss.over(at,v,2.0,14,ground,.3,.6),age,sl,PINK,a,sd,.035);
        }
    }
    /** The middle of the one struck at {@code t}, as the cutscene shows them (without the fists' jolts). */
    static Vec3d mid(Beat b,float t){return DiamondBeatdown.middle(b,DiamondBeatdown.victim(b,t,false));}
    /**
     * Their crash: a burst laid on the ground (pink, inked), a flash, rings of shock, speed lines and a soft ring of pressure
     * out along it, sparks and earth thrown up; a little ring as they bounce.
     */
    static void crash(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t,at=DiamondBeatdown.CRASH,age=t-at;if(age<-.02f||age>=1.4f)return;
        Vec3d c=DiamondBeatdown.crashAt(b),g=c.add(0,.06,0),fwd=new Vec3d(b.f.x,0,b.f.z).normalize(),side=new Vec3d(-fwd.z,0,fwd.x);
        int seed=s.seed()+801;float a0=Math.max(0,age),la=Ease.smooth(age,-.01f,.015f);
        float life=a0/CRASH_BURST;
        if(life<1){
            double turn=hash(seed)*Math.PI*2,H=CRASH_HALF;
            Vec3d u=new Vec3d(Math.cos(turn)*H,0,Math.sin(turn)*H),v=new Vec3d(-Math.sin(turn)*H,0,Math.cos(turn)*H);
            m.plane(g,u,v,Book.BURST,life,ink(PINK,.5f*la).seed(seed+3));
            m.plane(g,u,v,Book.BURST,life,light(PINK,.3f*la,1.1f).seed(seed+3));
            float kick=la*(1-life)*(1-life);
            Vec3d over=c.add(0,.5,0);
            m.sprite(over,.8,turn*.3,Shape.FLARE,light(PINK,.85f*kick*near(m,over),1.6f).seed(seed+1));
            m.sprite(over,1.1,0,Shape.GLOW,light(PINK,.3f*la*(1-life)*near(m,over),1.05f));
        }
        float lr=a0/.55f;
        if(lr<1){
            double R=(.5+4.6*Ease.out(lr,0,1))/RING_B_FRONT;
            m.plane(g.add(0,.01,0),new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_B,light(PINK,.65f*la*(1-lr),.95f).worn(Ease.smooth(lr,.35f,1),.2f).seed(seed+6));
            double L=1.4+3.2*Ease.out(lr,0,1);
            m.plane(g.add(0,.02,0),new Vec3d(L,0,0),new Vec3d(0,0,L),Shape.RING_LINES,light(PINK,.55f*la*(1-lr),1.1f).seed(seed+8));
        }
        float ls=a0/.85f;
        if(ls<1){double P=(.8+3.8*Ease.out(ls,0,1))/RING_SOFT_FRONT;m.plane(g.add(0,.03,0),new Vec3d(P,0,0),new Vec3d(0,0,P),Shape.RING_SOFT,light(PINK,.4f*la*(1-ls),1.0f).seed(seed+10));}
        // a small ring as they bounce and come down again
        float bo=(t-DiamondBeatdown.BOUNCED)/.4f;
        if(bo>=0&&bo<1){Vec3d q=c.lerp(b.land,.5).add(0,.06,0);double R=(.3+1.6*Ease.out(bo,0,1))/RING_B_FRONT;m.plane(q,new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_B,light(PINK,.45f*(1-bo),.95f).seed(seed+12));}
        if(m.light()&&age>=0){
            for(int k=0;k<26;k++){
                int sd=seed+k*17;float sl=.55f+.45f*(float)hash(sd+51);if(a0>=sl)continue;
                double az=hash(sd+53)*Math.PI*2,el=.3+hash(sd+57)*1.0,speed=3.2+4.2*hash(sd+59);
                Vec3d d=fwd.multiply(Math.cos(el)*Math.cos(az)).add(side.multiply(Math.cos(el)*Math.sin(az))).add(0,Math.sin(el),0).normalize();
                HeavyPunchFx.spark(m,FxToss.over(c.add(0,.25,0),d.multiply(speed),2.6,17,c.y+.03,.36,.6),a0,sl,PINK,la,sd,.045);
            }
        }
    }
    /**
     * Dust: kicked up as they are yanked off their feet; thrown up as they crash (a ring out along the ground and a plume
     * rising), as they bounce, along their slide (matte, lit by the day). (None under the blows that land on them held up
     * in the air: it read as grey pebbles on the ground.)
     */
    static void dust(FxTex.Mesh m,Shown s){
        var world=MinecraftClient.getInstance().world;if(world==null||!s.scene())return;
        var b=s.b;float t=s.t;
        List<Vec3d> at=new ArrayList<>();List<float[]> cells=new ArrayList<>();
        Vec3d foot=b.hold;
        if(t>=DiamondBeatdown.GRAB&&t<DiamondBeatdown.GRAB+1f)FxLib.dustRing(foot,t,DiamondBeatdown.GRAB+.04f,.15,.6,5,.3,at,cells,b.seed+61);
        if(s.reached(DiamondBeatdown.CRASH)){
            Vec3d c=DiamondBeatdown.crashAt(b);
            if(t>=DiamondBeatdown.CRASH&&t<DiamondBeatdown.CRASH+1.6f){
                FxLib.dustRing(c,t,DiamondBeatdown.CRASH,.4,2.6,10,.32,at,cells,b.seed+773);
                FxLib.dustRing(c,t,DiamondBeatdown.CRASH+.06f,.2,1.1,5,.42,at,cells,b.seed+777);
                // a plume rising out of it
                for(int k=0;k<4;k++){
                    float s0=t-DiamondBeatdown.CRASH-.04f*k,life=.75f+.2f*(float)hash(b.seed+k*3);if(s0<0||s0>=life)continue;float u=s0/life;
                    double az=hash(b.seed+k*5)*Math.PI*2,r=.25+.45*u;
                    at.add(c.add(Math.cos(az)*r,.3+.55*Ease.out(u,0,1)+.1*k*u,Math.sin(az)*r));
                    cells.add(new float[]{(float)(.4*(.4+.6*Ease.out(u,0,.4f))),.7f*Ease.smooth(s0,0,.05f)*(1-Ease.smooth(u,.45f,1)),.5f*(1-u),u,b.seed+k*37+5});
                }
            }
            if(t>=DiamondBeatdown.BOUNCED&&t<DiamondBeatdown.BOUNCED+1f)FxLib.dustRing(c.lerp(b.land,.5),t,DiamondBeatdown.BOUNCED,.2,1.1,6,.3,at,cells,b.seed+781);
            // a trail of it along their slide
            for(int k=0;k<5;k++){
                float born=DiamondBeatdown.CRASH+.05f+(DiamondBeatdown.STILL-DiamondBeatdown.CRASH-.1f)*k/5f;
                if(t<born||t>=born+1f)continue;
                FxLib.dustRing(c.lerp(b.land,(k+.5)/5.0),t,born,.1,.5,3,.26,at,cells,b.seed+791+k*7);
            }
        }
        puffs(m,at,cells,world);
    }
    /**
     * Its dust puffs: the earth's (the warm greys of DUST: it is the ground's), lit by the day, faded within a few blocks
     * of the camera (its low shots are at the ground: a puff there would cover the screen).
     */
    static void puffs(FxTex.Mesh m,List<Vec3d> at,List<float[]> cells,net.minecraft.client.world.ClientWorld world){
        if(at.isEmpty())return;
        float day=(float)(.3+.7*Math.max(0,Math.min(1,(world.getSkyBrightness(delta)-.2)/.8)));
        int tint=HeavyPunchFx.grey(day);
        for(int i=0;i<at.size();i++){
            float[] c=cells.get(i);float u=c[3];
            double size=c[0]/(.3+.35*Ease.out(u,0,.5f)),half=size*.82;
            Vec3d p=at.get(i).add(0,half*.3-.15,0);
            float alpha=.7f*Ease.smooth(u,0,.05f)*(1-Ease.smooth(u,.6f,1))*Ease.smooth((float)p.distanceTo(m.camera()),2.4f,4.6f);
            puff(m,p,half,alpha,Math.min(1,u*1.2f),(int)c[4],tint);
        }
    }
    /** A puff of earth's dust {@code half} blocks across each way, {@code u} through its life, on three upright planes turned by its seed (as fire and smoke are drawn). */
    static void puff(FxTex.Mesh m,Vec3d c,double half,float alpha,float u,int seed,int tint){
        if(alpha<=.002f||half<=0)return;
        double yaw=Ease.hash(seed)*Math.PI;Vec3d v=new Vec3d(0,half,0);
        Book book=Math.floorMod(seed,2)==0?Book.SMOKE_A:Book.SMOKE_B;
        Paint paint=Paint.matte(FxTex.Palette.DUST,alpha).tint(tint).heat(1).seed(seed);
        for(int i=0;i<3;i++){double a=yaw+i*Math.PI/3;m.plane(c,new Vec3d(Math.cos(a)*half,0,Math.sin(a)*half),v,book,u,paint);}
    }

    // ───────────────────────────── the ground's pieces ─────────────────────────────

    /** The ground where they crash: heaving in a ring out from it, its pieces thrown up, falling, rolling, gone. */
    static void solids(FxSolids s){
        for(var sh:FRAME){
            var b=sh.b;if(!b.scene||!sh.reached(DiamondBeatdown.CRASH))continue;
            float since=sh.t-DiamondBeatdown.CRASH;if(since<0||since>1.6f)continue;
            Vec3d c=DiamondBeatdown.crashAt(b);
            if(since<.7f)FxLib.heave(s,c,since,3.4,.38,9,1.1,.9);
            var top=s.ground(new Vec3d(c.x,c.y-.5,c.z));if(top==null)continue;
            var under=s.ground(new Vec3d(c.x,c.y-1.5,c.z));
            Vec3d fwd=new Vec3d(b.f.x,0,b.f.z).normalize(),side=new Vec3d(-fwd.z,0,fwd.x);
            for(int k=0;k<PIECES;k++){
                int sd=b.seed+k*53+11;float life=1.1f+.4f*(float)hash(sd);if(since>=life)continue;
                double az=(hash(sd+1)-.5)*Math.PI*1.6,el=.5+.8*hash(sd+2),speed=2.8+3.6*hash(sd+3);
                // thrown up and on, the way they were going
                Vec3d d=fwd.multiply(Math.cos(el)*Math.cos(az)).add(side.multiply(Math.cos(el)*Math.sin(az))).add(0,Math.sin(el),0).normalize();
                Vec3d o=c.add(side.multiply((hash(sd+4)-.5)*.8)).add(0,.15,0);
                double[] q=FxToss.over(o,d.multiply(speed),1.6,20,c.y+.06,.3,.5).at(since);
                double size=(.16+.2*hash(sd+5))*(1-Ease.smooth(since,life-.3f,life));
                if(size<=.01)continue;
                float spin=(float)(hash(sd+6)-.5)*900*Math.min(since,.8f);
                BlockState state=k%4==3&&under!=null?under:top;
                s.chunk(state,new Vec3d(q[0],q[1]+size*.5,q[2]),size,(float)hash(sd+7)*360+spin,(float)(hash(sd+8)-.5)*80+spin*.6f,(float)(hash(sd+9)-.5)*80);
            }
        }
    }

    // ───────────────────────────── the plain version (no textured effects) ─────────────────────────────

    /** Dark ink under the light (only when the textured effects cannot be drawn): its bursts. */
    static void alpha(EffectMesh m){
        if(FxTex.ready())return;
        for(var s:FRAME)for(var p:plain(s)){float a=(float)p[4];if(a>0)StandPunchFx.burst(m,new Vec3d(p[0],p[1],p[2]),p[3]*1.14,.36,10,s.seed(),INK,INK,.6f*a,.6f*a);}
    }
    /** The light (only when the textured effects cannot be drawn): its bursts. */
    static void additive(EffectMesh m){
        if(FxTex.ready())return;
        for(var s:FRAME)for(var p:plain(s)){float a=(float)p[4];if(a>0){Vec3d at=new Vec3d(p[0],p[1],p[2]);StandPunchFx.burst(m,at,p[3],.36,10,s.seed(),PALE,PINKC,.85f*a,.75f*a);m.softDisc(at,p[3]*.8,DEEP,.3f*a);}}
    }
    /** The plain bursts of {@code s} now: {x, y, z, radius, alpha} each (its opening punch, its great blow, its heavy fists, its last blow, the crash). */
    static List<double[]> plain(Shown s){
        var out=new ArrayList<double[]>();var b=s.b;float t=s.t,LANDS=DiamondBeatdown.LANDS;
        float landed=b.scene?LANDS:b.landedAt;
        if(!Float.isNaN(landed)&&(Float.isNaN(b.stopped)||b.stopped>=LANDS)&&t>=landed&&t<landed+.3f){
            Vec3d p=b.scene?DiamondBeatdown.point(b,DiamondBeatdown.victim(b,LANDS,false),-.32,1.25):fistOn(s,LANDS);
            if(p!=null)out.add(new double[]{p.x,p.y,p.z,.6,Math.pow(1-(t-landed)/.3,.7)});
        }
        if(!b.scene)return out;
        float age=t-DiamondBeatdown.FIRST;
        if(age>=0&&age<.35f){Vec3d p=landsOn(b,DiamondBeatdown.FIRST);out.add(new double[]{p.x,p.y,p.z,.85,Math.pow(1-age/.35,.7)});}
        for(var h:hits(s,.12f))if(h.heavy)out.add(new double[]{h.at.x,h.at.y,h.at.z,.5,Math.pow(1-h.age/.12,.7)});
        age=t-DiamondBeatdown.FINAL;
        if(age>=0&&age<.4f){Vec3d p=landsOn(b,DiamondBeatdown.FINAL-.01f);out.add(new double[]{p.x,p.y,p.z,1.1,Math.pow(1-age/.4,.7)});}
        age=t-DiamondBeatdown.CRASH;
        if(age>=0&&age<.4f&&s.reached(DiamondBeatdown.CRASH)){Vec3d p=DiamondBeatdown.crashAt(b).add(0,.3,0);out.add(new double[]{p.x,p.y,p.z,1.2,Math.pow(1-age/.4,.7)});}
        return out;
    }

    // ───────────────────────────── the light it casts ─────────────────────────────

    /**
     * The effect layer: the world lit round its fist as it gathers, at each blow (the rush flickering on whom it strikes),
     * hard at its great blow and its last (and the last's impact frame: the cutscene's two, less for those near); round
     * them as they fly; hard where they crash, and the crater torn there, hot pink, cooling; the afterglow kept short
     * through its fast parts (its smears and their flight would leave copies of themselves).
     */
    static void frame(FxFrame f,Vec3d camera){
        for(var s:FRAME){
            var b=s.b;float t=s.t,LANDS=DiamondBeatdown.LANDS,FINAL=DiamondBeatdown.FINAL;
            if(s.body!=null&&t<LANDS){
                float c=Ease.smooth(t,.05f,DiamondBeatdown.WOUND)*(Float.isNaN(b.stopped)?1:1-Ease.smooth(t,b.stopped,b.stopped+.06f));
                Vec3d p=c>.01f?fistOn(s,t):null;if(p!=null)f.light(p,0xff8ad0,3.2,1.3f*c);
            }
            float landed=b.scene?LANDS:b.landedAt;
            if(!Float.isNaN(landed)&&t>=landed&&t<landed+.4f&&(Float.isNaN(b.stopped)||b.stopped>=LANDS)){
                Vec3d p=b.scene?DiamondBeatdown.point(b,DiamondBeatdown.victim(b,LANDS,false),-.32,1.25):fistOn(s,LANDS);
                if(p!=null)f.light(p,!b.scene&&b.broke?0xb8c8ff:0xffa0dc,7,2.4f*FxLib.kick(t,landed,.12f));
            }
            if(!b.scene)continue;
            if(t>=DiamondBeatdown.GRAB&&t<DiamondBeatdown.GRAB+.4f)f.light(DiamondBeatdown.point(b,DiamondBeatdown.victim(b,t,false),-.24,DiamondBeatdown.COLLAR),0xffa0dc,4,1.2f*FxLib.kick(t,DiamondBeatdown.GRAB,.1f));
            float cock=Ease.smooth(t,DiamondBeatdown.COCK,DiamondBeatdown.COCKED)*(1-Ease.smooth(t,DiamondBeatdown.FIRST-.02f,DiamondBeatdown.FIRST+.02f));
            if(cock>.01f){Vec3d p=fistOn(s,t);if(p!=null)f.light(p,0xff8ad0,3.5+2*cock,1.6f*cock);}
            float first=FxLib.kick(DiamondBeatdown.held(t,DiamondBeatdown.FIRST,DiamondBeatdown.FIRST_STOP),DiamondBeatdown.FIRST,.2f);
            if(first>.01f)f.light(landsOn(b,DiamondBeatdown.FIRST),0xffd6ef,9,2.8f*first);
            for(var h:hits(s,BLOW))f.light(h.at,0xffb6e2,h.heavy?7:5,(h.heavy?2.2f:1.4f)*Ease.smooth(h.age,0,.015f)*(1-h.age/BLOW));
            float load=Ease.smooth(t,DiamondBeatdown.DRAW+.04f,DiamondBeatdown.DRAW+.25f)*(1-Ease.smooth(t,FINAL-.01f,FINAL+.03f));
            if(load>.01f){Vec3d p=fistOn(s,t);if(p!=null)f.light(p,0xff8ad0,4+4*load,1.9f*load);}
            float last=FxLib.kick(DiamondBeatdown.held(t,FINAL,DiamondBeatdown.FINAL_STOP),FINAL,.26f);
            Vec3d end=last>.01f||t>=FINAL-.02f&&t<FINAL+.2f?landsOn(b,FINAL-.01f):null;
            if(end!=null&&last>.01f)f.light(end,0xffd6ef,13,3.2f*last);
            // the last blow's impact frame, in pink: in over two frames as it lands, held through its hit-stop, out over two
            if(end!=null&&t<FINAL+DiamondBeatdown.FINAL_STOP+.05f){
                float near=DiamondBeatdown.cinematic()==b?1:(float)Math.max(0,1-end.distanceTo(camera)/24)*.6f;
                float k=Ease.smooth(t,FINAL-.01f,FINAL+.02f)*(1-Ease.smooth(t,FINAL+.075f,FINAL+.115f));
                if(near*k>0)f.impact(near*k,0,DIAMOND_FRAME);
            }
            // their flight: the light they carry; the afterglow short (their trail and the last blow's smear)
            if(t>=DiamondBeatdown.LOADED&&t<DiamondBeatdown.CRASH+.2f)f.afterglow(.18f);
            if(t>=DiamondBeatdown.BARRAGE_FROM&&t<DiamondBeatdown.DRAW)f.afterglow(.35f);
            if(t>=DiamondBeatdown.LAUNCH&&t<DiamondBeatdown.CRASH)f.light(mid(b,t),0xff9ad8,4,.6f*Ease.smooth(t,DiamondBeatdown.LAUNCH,DiamondBeatdown.LAUNCH+.1f));
            // the crash: hard light, and the crater torn along their slide, hot, cooling
            if(t>=DiamondBeatdown.CRASH-.02f&&s.reached(DiamondBeatdown.CRASH)){
                Vec3d c=DiamondBeatdown.crashAt(b);
                f.light(c.add(0,.6,0),0xffe4f2,8,1.5f*FxLib.kick(t,DiamondBeatdown.CRASH,.2f));
                float heat=.3f*Ease.smooth(t,DiamondBeatdown.CRASH,DiamondBeatdown.CRASH+.03f)*(1-Ease.smooth(t,DiamondBeatdown.CRASH+.05f,DiamondBeatdown.CRASH+.5f));
                float alpha=Ease.smooth(t,DiamondBeatdown.CRASH,DiamondBeatdown.CRASH+.04f)*(1-Ease.smooth(t,DiamondBeatdown.END+.6f,DiamondBeatdown.END+2f));
                if(alpha>.01f){Vec3d mid=c.lerp(b.land,.5);f.decal(mid.add(0,.02,0),b.f,1.1+.5*DiamondBeatdown.skid(b),.8,heat,.8f*alpha,b.seed*.37f%97,0);}
            }
        }
    }
}
