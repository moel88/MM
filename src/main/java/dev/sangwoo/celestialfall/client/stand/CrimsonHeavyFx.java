package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.EffectMesh;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import dev.sangwoo.celestialfall.client.stand.CrimsonHeavy.Blow;
import dev.sangwoo.celestialfall.client.stand.CrimsonHeavy.Heavy;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import dev.sangwoo.celestialfall.client.vfx.FxSolids;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Book;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import dev.sangwoo.celestialfall.client.vfx.FxToss;
import dev.sangwoo.celestialfall.stand.KingCrimsonHeavy;
import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.HOLDS;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.STRIKES;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.lands;
import static dev.sangwoo.celestialfall.client.stand.CrimsonPunchFx.*;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.right;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.up;

/**
 * The light of King Crimson's E, its heavy blows (2.241.0), made of what its R is made of ({@link CrimsonPunchFx}: its deep
 * crimson, blended under its light so that it is that red against a bright sky too, and its sign, the square), each blow
 * with the way it goes:
 * <ul>
 * <li>wound up, squares are drawn in out of the air to its fist, a few for each blow; for the last, many, a swirl, square
 * fronts closing on it one after another, and squares coming loose from the ground round it, as wherever it erases time;
 * <li>its fist goes in with a smear of its light after it along the very way it went: straight, round from its left, down
 * from over its head, up from below; worn away from its tail once it has landed;
 * <li>it lands: a burst, squares thrown open round the blow's line, squares and sparks flung on along it; brought down on
 * them, a square front runs out over the floor under them and dust is thrown up;
 * <li>the last: nothing of the blow is seen but what it has done: the largest of the bursts, its impact frame in its own
 * crimson for a frame or two, the air blasted on out of where they stood, pieces of the time that is gone hanging all along
 * the way they were taken, crumbling, and where its stand stood wound up squares bursting away from its phantom;
 * <li>on a guard, the guard's blue; with no one there, a small burst in the air;
 * <li>something from far off knocked out of its way: a small burst on it, and an arc of light after the phantom's arm.
 * </ul>
 * All of it is a function of the blows' own clock. Should the textured effects not be drawable, plain bursts are drawn
 * instead.
 */
final class CrimsonHeavyFx {
    private CrimsonHeavyFx(){}
    private static final int CUT=KingCrimsonRules.HEAVY_CUT;
    /** Half of each blow's burst (blocks; the strong punch's is about 1), how large its squares and its sparks are of the punch's, how many of them there are, and how far its air is blasted on (0: not). */
    static final double[] HALVES={.74,.8,.88,.88,1.18},SIZES={.72,.74,.82,.82,1.08},BLASTS={2.4,0,0,0,5};
    static final int[] FLUNG_BY={9,9,11,11,22},SPARKS_BY={9,10,12,12,20};
    /** How wide each way the smear after a fist is (blocks), how long it takes to wear away once it has landed (seconds), and how many places along it are looked up. */
    static final double SMEAR=.27;static final float WEARS=.2f;static final int PLACES=16;
    /** How much slimmer one is seen edge on than square on (of its width). */
    static final double EDGE_ON=.6;
    /** Squares drawn in while a blow is wound up, and for the last; those that come loose from the ground; those left along the way the last one took them. */
    static final int GATHERED=7,GATHERED_LAST=20,LOOSE=16,ALONG=15;

    private record Shown(Heavy h,float t,double scale,Vec3d feet){
        boolean arm(){return CrimsonHeavy.drawn(h);}
        boolean gone(){return h.cut()&&t>=h.cutAt;}
    }
    private static final List<Shown> FRAME=new ArrayList<>();

    /** Gathers this frame's (within FAR blocks of the camera); returns whether any show. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        FRAME.clear();if(mc.world==null)return false;
        float delta=Math.max(0,Math.min(1,tickDelta));
        for(var e:CrimsonHeavy.all().entrySet()){
            var h=e.getValue();float t=h.age(delta);if(t<0||t>h.end()+1.2f)continue;
            var user=mc.world.getPlayerByUuid(e.getKey());
            if(user==null||user.getPos().squaredDistanceTo(camera)>FAR*FAR)continue;
            FRAME.add(new Shown(h,t,h.scale,user.getLerpedPos(delta)));
        }
        return !FRAME.isEmpty();
    }

    static void tex(FxTex.Mesh m){
        for(var s:FRAME){
            var h=s.h;
            if(s.arm()&&!s.gone()){charge(m,s);loose(m,s);}
            swings(m,s);
            for(var b:h.blows){
                if(b==null||b.hitAt==null||s.t<b.at||h.isStopped()&&h.stopped<b.at)continue;
                landed(m,s,b,s.t-b.at);
            }
            if(s.gone())left(m,s,s.t-h.cutAt);
            for(var b:h.bats)batted(m,b,s.t-b.at(),s.feet.y);
        }
    }

    // ───────────────────────────── wound up ─────────────────────────────

    /** While a blow is wound up: squares drawn in out of the air to its fist, a glint in it; the last: a swirl round it, and square fronts closing on it one after another, faster and faster. */
    private static void charge(FxTex.Mesh m,Shown s){
        var h=s.h;float t=s.t,ends=h.ends();int n=CrimsonHeavy.blow(t);boolean last=n==CUT;
        float from=n==0?.03f:lands(n-1)+HOLDS+.02f,go=last?lands(n):lands(n)-STRIKES+.02f;
        if(t<from||!last&&t>=go+.04f||t>=ends+.12f)return;
        float a=Ease.smooth(t,from,from+.12f)*(last?1:1-Ease.smooth(t,go-.01f,go+.03f))*(1-Ease.smooth(t,ends,ends+.1f));if(a<=.004f)return;
        Vec3d at=h.fist,way=way(h),side=right(way),upv=up(way,side);double sc=s.scale*(last?1.05:.74);int seed=h.seed+n*517;
        float build=Ease.smooth(t,from,go-.04f),pulse=.5f+.5f*(float)Math.sin(t*(last?51:43));
        if(last){
            double swirl=(1.15-.5*build+.04*pulse)*sc;
            m.sprite(at,swirl,-t*2.4,Book.SWIRL,(t-from)*1.7f,matter(.62f*a).seed(seed+61));
            m.sprite(at,swirl,-t*2.4,Book.SWIRL,(t-from)*1.7f,light(.7f*a,1.05f+.3f*build).seed(seed+61));
        }
        m.sprite(at,(.4+.34*build+.05*pulse)*sc,0,Shape.GLOW,light((last?.42f:.3f)*a,1.05f));
        m.sprite(at,(.2+.36*build+.06*pulse)*sc,t*1.3,Shape.FLARE,light((last?.85f:.6f)*a,1.35f).seed(seed));
        int fronts=last?5:1;float span=go-from-.06f;
        for(int k=0;k<fronts;k++){
            // (one after another, the later the quicker)
            float born=from+.02f+span*(float)(1-Math.pow(1-k/(double)fronts,1.5)),life=last?.24f-.02f*k:Math.min(.26f,span),u=(t-born)/life;if(u<0||u>=1)continue;
            CrimsonPunchFx.frame(m,at,side,upv,(1.08-.9*Ease.out(u,0,1))*sc,.5*(k%3-1)+.9*(1-u),a*(float)Math.sin(Math.PI*u),.5f*(1-u),seed+k*9+31);
        }
        int in=last?GATHERED_LAST:GATHERED;
        for(int k=0;k<in;k++){
            int sd=seed+k*29+101;float life=.2f+.08f*(float)Ease.hash(sd+1),born=from+(span-life)*(k+(float)Ease.hash(sd+2)*.8f)/in,u=(t-born)/life;if(u<0||u>=1)continue;
            double az=Ease.hash(sd+3)*Math.PI*2+u*1.3,el=(Ease.hash(sd+4)-.45)*2.1,r=((1.1+.9*Ease.hash(sd+5))*(1-u*u)+.06)*sc;
            Vec3d d=new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
            square(m,at.add(d.multiply(r)),(.05+.075*Ease.hash(sd+6))*(1-.55*u)*sc,Ease.hash(sd+7)*6+t*(5+5*Ease.hash(sd+8)),a*Ease.smooth(u,0,.2f)*(1-Ease.smooth(u,.88f,1)),1.15f+.5f*u,0,sd);
        }
        float hard=FxLib.kick(t,go-(last?.12f:.07f),.05f)*a*(last?1:.7f);
        if(hard>.01f){m.sprite(at,.8*sc,.4,Shape.FLARE_B,light(hard,1.8f).seed(seed+7));m.sprite(at,.6*sc,0,Shape.GLOW,light(.45f*hard,1.2f));}
    }
    /** As the last is wound up squares come loose from the ground round the stand and rise, more and more of them, as wherever it erases time. */
    private static void loose(FxTex.Mesh m,Shown s){
        var h=s.h;float t=s.t,go=lands(CUT),from=go-.5f,ends=h.ends();if(t<from||h.at==null||h.last()<CUT)return;
        var world=MinecraftClient.getInstance().world;if(world==null)return;
        Vec3d way=way(h),c=h.at.add(way.multiply(.6));double ground=FxSolids.groundY(world,c.add(0,.4,0));if(c.y-ground>2.5)return;
        float gone=1-Ease.smooth(t,ends,ends+.2f);
        for(int k=0;k<LOOSE;k++){
            int sd=h.seed+k*41+2011;float born=from+.46f*(float)Math.sqrt((k+Ease.hash(sd))/LOOSE),life=.4f+.2f*(float)Ease.hash(sd+1),u=(t-born)/life;if(u<0||u>=1)continue;
            double ang=Ease.hash(sd+2)*Math.PI*2+k,r=.5+1.2*Ease.hash(sd+3),rise=(.9+1.5*Ease.hash(sd+4))*(.35*u+.65*u*u);
            square(m,new Vec3d(c.x+Math.cos(ang)*r,ground+.04+rise,c.z+Math.sin(ang)*r),.05+.085*Ease.hash(sd+5),Ease.hash(sd+6)*6+t*(3+4*Ease.hash(sd+7)),gone*Ease.smooth(u,0,.15f),1.1f+.3f*u,Ease.smooth(u,.45f,1),sd);
        }
    }

    // ───────────────────────────── the blows ─────────────────────────────

    /** The way its stand faces. */
    private static Vec3d way(Heavy h){return Vec3d.fromPolar(0,h.facing);}
    /** The smears of light after its fists: each along the very way the fist goes, until it lands; then left where it is, worn away from its tail. */
    private static void swings(FxTex.Mesh m,Shown s){
        var h=s.h;
        for(int n=0;n<CUT;n++){
            float from=lands(n)-STRIKES,u=s.t-lands(n);if(s.t<from||u>WEARS)continue;
            if(h.last()<n||h.isStopped()&&h.stopped<lands(n)||h.cut()&&h.cutAt<lands(n))continue;
            var way=CrimsonHeavy.swing(h,n,s.t);if(way==null)continue;
            float a=Ease.smooth(s.t,from,from+.03f),wear=Ease.smooth(u,.02f,WEARS);
            swing(m,way,.85f*a,wear,SMEAR*s.scale,h.seed+n*13+3);
        }
    }
    /**
     * What a fist leaves behind it along {@code way} (its tail first): a crescent, turned to the camera all along, its keen
     * edge on the outer side of the bend, as wide as the bend is seen square on and slimmer the more it is seen edge on (a
     * hook's from its side: a wide one was a pencil there).
     */
    static void swing(FxTex.Mesh m,Vec3d[] way,float a,float wear,double half,int seed){swing(m,way,a,wear,half,EDGE_ON,seed);}
    /** {@code slim}: how much of its width it loses seen quite edge on. */
    static void swing(FxTex.Mesh m,Vec3d[] way,float a,float wear,double half,double slim,int seed){
        int n=way.length;if(a<=.004f||wear>=1||n<3)return;
        double far=0;for(int i=1;i<n;i++)far+=way[i].distanceTo(way[i-1]);if(far<.12)return;
        // the plane it bends in, and how much it bends (0: straight on)
        Vec3d plane=Vec3d.ZERO;for(int i=1;i<n-1;i++)plane=plane.add(way[i].subtract(way[i-1]).crossProduct(way[i+1].subtract(way[i])));
        double bends=Math.min(1,plane.length()*(n-1)/(far*far)/.35);plane=plane.lengthSquared()<1e-14?Vec3d.ZERO:plane.normalize();
        Vec3d[] side=new Vec3d[n];Vec3d was=null;double outer=0;
        for(int i=0;i<n;i++){
            Vec3d d=way[Math.min(n-1,i+1)].subtract(way[Math.max(0,i-1)]),to=m.camera().subtract(way[i]),x=d.crossProduct(to);
            x=x.lengthSquared()<1e-10?was==null?new Vec3d(0,1,0):was:x.normalize();
            if(was!=null&&x.dotProduct(was)<0)x=x.multiply(-1);
            was=x;
            if(i>0&&i<n-1)outer-=x.dotProduct(way[i-1].add(way[i+1]).subtract(way[i].multiply(2)));
            side[i]=x.multiply(1-bends*slim*(1-Math.abs(plane.dotProduct(to.normalize()))));
        }
        if(outer<0)for(int i=0;i<n;i++)side[i]=side[i].multiply(-1);
        strip(m,way,side,half*1.06,ink(.5f*a).worn(wear,.25f).seed(seed));
        strip(m,way,side,half,matter(.72f*a).worn(wear,.25f).seed(seed));
        strip(m,way,side,half,light(.8f*a,1.2f).worn(wear,.25f).seed(seed));
    }
    private static void strip(FxTex.Mesh m,Vec3d[] way,Vec3d[] side,double half,FxTex.Paint p){
        int n=way.length;Vec3d[] lo=new Vec3d[n],hi=new Vec3d[n];
        for(int i=0;i<n;i++){Vec3d x=side[i].multiply(half);lo[i]=way[i].subtract(x);hi[i]=way[i].add(x);}
        m.strip(lo,hi,n,Shape.SWEEP,p);
    }
    /** What a blow does as it lands. */
    private static void landed(FxTex.Mesh m,Shown s,Blow b,float since){
        if(since>=1.2f)return;
        int n=b.n,seed=s.h.seed+n*1031+17;Vec3d go=b.go;double size=SIZES[n];
        if(b.met.isEmpty()){air(m,b.hitAt,go,since,s.scale*(n==CUT?1.25:.9),seed+6);return;}
        for(int k=0;k<b.met.size()&&k<4;k++){
            var x=b.met.get(k);Vec3d at=k==0?b.hitAt:x.stood().add(0,x.tall()*CrimsonHeavy.HIGH[n],0);double floor=x.stood().y+.03;int sd=seed+k*97;
            if(x.did()==KingCrimsonHeavy.GUARDED){guarded(m,at.subtract(go.multiply(.12)),go,since,sd);continue;}
            // (those behind the first: the same, smaller)
            double less=k==0?1:.62;
            burst(m,at,go,since,HALVES[n]*less,size*less,sd);
            if(BLASTS[n]>0)blast(m,at.add(go.multiply(IN)),go,since,BLASTS[n]*less,sd+14);
            flung(m,at,go,since,k==0?FLUNG_BY[n]:FLUNG_BY[n]/2,size*less,floor,sd+44);
            sparks(m,at.add(go.multiply(.1)),go,since,k==0?SPARKS_BY[n]:SPARKS_BY[n]/2,size*less,floor,sd+74);
            // brought down on them, the ground takes it; and the last
            if(n==2||n==CUT)floor(m,x.stood(),since-(n==2?.03f:0),n==2?.85:1.1,sd+174);
            if(n==CUT&&x.did()==KingCrimsonHeavy.THROWN){along(m,x,since,sd+301);carried(m,x.id(),x.is().add(0,x.tall()*.55,0),since,sd+211);}
        }
    }
    /** The way the last one took them, that no one saw: pieces of the time that is gone hang along it, from where they stood to where they are, and crumble one after another. */
    private static void along(FxTex.Mesh m,CrimsonHeavy.Met x,float since,int seed){
        if(since>=.95f)return;
        Vec3d from=x.stood().add(0,x.tall()*.55,0),d=x.is().subtract(x.stood());if(d.lengthSquared()<.1)return;
        Vec3d go=d.normalize(),side=right(go),upv=up(go,side);
        for(int k=0;k<ALONG;k++){
            int sd=seed+k*37;double f=(k+.2+.6*Ease.hash(sd))/ALONG;float life=.34f+.34f*(float)f+.2f*(float)Ease.hash(sd+1),u=since/life;if(u>=1)continue;
            double ang=Ease.hash(sd+2)*Math.PI*2,r=(.12+.42*Ease.hash(sd+3))*(1+.35*Ease.out(u,0,1));
            Vec3d at=from.add(d.multiply(f)).add(side.multiply(Math.cos(ang)*r)).add(upv.multiply(Math.sin(ang)*r)).add(go.multiply(.3*Ease.out(u,0,1)));
            square(m,at,.07+.12*Ease.hash(sd+4),Ease.hash(sd+5)*6+turned(since,3+4*Ease.hash(sd+6)),Ease.smooth(since,0,.012f),1.4f-.5f*u,Ease.smooth(u,.3f,1),sd);
        }
    }
    /** Where its stand was wound up as time was erased: a square thrown open round its phantom, and squares bursting away from it. */
    private static void left(FxTex.Mesh m,Shown s,float u){
        var h=s.h;if(h.leftAt==null||u>=SQUARES)return;
        Vec3d go=Vec3d.fromPolar(0,h.leftYaw),side=right(go),upv=new Vec3d(0,1,0),c=h.leftAt.add(0,1.05,0);int sd=h.seed+4071;
        if(u<.32f)CrimsonPunchFx.frame(m,c,side,upv,.35+.6*Ease.out(u,0,.22f),.1+.25*Ease.out(u,0,.3f),.8f*Ease.smooth(u,0,.02f),Ease.smooth(u,.06f,.3f),sd);
        for(int k=0;k<14;k++){
            int q=sd+k*37+5;float life=.45f+.45f*(float)Ease.hash(q),v=u/life;if(v>=1)continue;
            double ang=Ease.hash(q+1)*Math.PI*2,lift=(Ease.hash(q+2)-.35)*1.5;Vec3d d=new Vec3d(Math.cos(ang),lift,Math.sin(ang)).normalize();
            double[] w=FxToss.free(c.add(d.multiply(.2)).add(0,(Ease.hash(q+3)-.5)*1.2,0),d.multiply(1.2+2.4*Ease.hash(q+4)),2.8,-.6).at(u);
            square(m,new Vec3d(w[0],w[1],w[2]),.06+.09*Ease.hash(q+5),Ease.hash(q+6)*6+turned(u,5+6*Ease.hash(q+7)),Ease.smooth(u,0,.02f),1.3f-.4f*v,Ease.smooth(v,.3f,1),q);
        }
    }
    /** Something knocked out of its way: an arc of light after the phantom's arm, a small burst on it, a square thrown open, and squares and sparks sent back the way it came. */
    private static void batted(FxTex.Mesh m,CrimsonHeavy.Bat b,float since,double ground){
        if(since<0||since>=1)return;
        Vec3d go=Vec3d.fromPolar(-14,b.yaw());int seed=b.seed();
        if(since<.24f)swing(m,CrimsonHeavy.arc(b),.85f*Ease.smooth(since,0,.012f),Ease.smooth(since,.04f,.24f),.22,seed+5);
        burst(m,b.place(),go,since,.56,.6,seed+17);
        flung(m,b.place(),go,since,7,.62,ground,seed+61);
        sparks(m,b.place(),go,since,9,.75,ground,seed+91);
    }

    // ───────────────────────────── the plain version (no textured effects) ─────────────────────────────

    private static final int DARK=0x2c0410,RED=0xe03048,PALE=0xffb0a4;
    private interface Plain {void at(Vec3d at,Vec3d go,double size,float since,boolean guarded,int seed);}
    private static void plain(Plain to){
        for(var s:FRAME)for(var b:s.h.blows){
            float since=b==null||b.hitAt==null?-1:s.t-b.at;if(since<0||since>=BURST)continue;
            to.at(b.hitAt,b.go,b.met.isEmpty()?.38:HALVES[b.n]*.62,since,b.guarded(),s.h.seed+b.n*31);
        }
    }
    private static float shown(float since){return Ease.smooth(since,0,.012f)*(float)Math.pow(1-since/BURST,.7);}
    static void alpha(EffectMesh m){
        if(FxTex.ready())return;
        plain((at,go,size,since,guarded,seed)->{float a=.62f*shown(since);StandPunchFx.burst(m,at,size*1.14,.36,10,seed,DARK,DARK,a,a);});
    }
    static void additive(EffectMesh m){
        if(FxTex.ready())return;
        plain((at,go,size,since,guarded,seed)->{
            float a=shown(since);StandPunchFx.burst(m,at,size,.36,10,seed,guarded?StoneRushFx.GUARD_PALE:PALE,guarded?StoneRushFx.GUARD_FLAT:RED,.85f*a,.75f*a);
        });
    }

    // ───────────────────────────── the light it casts ─────────────────────────────

    /** The effect layer: its gathering light and its blows light the world round them; the last one's impact frame, in and out over a frame or two, for those near it. */
    static void frame(FxFrame f,Vec3d camera){
        for(var s:FRAME){
            var h=s.h;
            if(s.arm()&&!s.gone()){float a=CrimsonHeavy.gathers(h,s.t);if(a>.01f)f.light(h.fist,0xff4a5e,CrimsonHeavy.blow(s.t)==CUT?5:3.6f,1.1f*a);}
            for(var b:h.blows){
                float since=b==null||b.hitAt==null?-1:s.t-b.at;if(since<0||since>=.45f)continue;
                boolean last=b.n==CUT,met=!b.met.isEmpty();float k=FxLib.kick(since,0,last?.15f:.11f);
                f.light(b.hitAt.subtract(b.go.multiply(.4)),b.guarded()?0x9cc4ff:0xff5a66,met?last?8:5.5f:3.5f,(met?last?2.4f:1.6f:.8f)*k);
                if(last&&b.struck()){
                    float near=(float)Math.max(0,1-b.hitAt.distanceTo(camera)/24)*Ease.smooth(since,-.01f,.02f)*(1-Ease.smooth(since,.07f,.11f));
                    if(near>0)f.impact(near,0,LOOK);
                }
            }
            for(var b:h.bats){float since=s.t-b.at();if(since>=0&&since<.35f)f.light(b.place(),0xff5a66,4,1.2f*FxLib.kick(since,0,.1f));}
        }
    }
    /** For the checks: how many of these show this frame. */
    static int showing(){return FRAME.size();}
}
