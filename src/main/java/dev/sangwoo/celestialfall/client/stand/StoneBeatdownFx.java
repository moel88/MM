package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import dev.sangwoo.celestialfall.client.stand.StandBeatdown.Body;
import dev.sangwoo.celestialfall.client.stand.StoneBeatdown.Beat;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import dev.sangwoo.celestialfall.client.vfx.FxMeshes;
import dev.sangwoo.celestialfall.client.vfx.FxSolids;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Book;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Paint;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Palette;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import dev.sangwoo.celestialfall.client.vfx.FxToss;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.HeavyPunchFx.RING_B_FRONT;
import static dev.sangwoo.celestialfall.client.stand.HeavyPunchFx.RING_FRONT;
import static dev.sangwoo.celestialfall.client.stand.HeavyPunchFx.RING_SOFT_FRONT;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.right;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.up;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.way;
import static dev.sangwoo.celestialfall.client.stand.StonePunchFx.SKY;
import static dev.sangwoo.celestialfall.client.stand.StonePunchFx.WHITE;

/**
 * The light of Stone Free's G (2.212.0; StoneBeatdown has what it is and its clock): drawn as its R's is (the textured
 * effects: pale sky blue and white, a pale layer under the large pieces so that they are seen against a bright sky too),
 * with the violet of its gathering light. Its threads are StoneBeatdownRender's; this is everything round them. (2.213.0:
 * no flame as its user names it, at the user's word: the boom of it is the camera's, StoneBeatdown.jolt.)
 * <ul>
 * <li>① its fist cocked: violet and sky light swirled in round it, rings of air closing in, threads of light winding in,
 * motes drawn in, a hard glint as it is cocked;</li>
 * <li>② its forearm run out on thread: a ring thrown open as it leaves its arm, a smear after its fist and wind round
 * its way; on their face a burst, a flash, lines of speed, a white crescent of air bowed out past them, rings of shock,
 * light out of the back of their head, a little blood, a smear after them as they are knocked back (no cutscene: a
 * burst in the air, on a guard, or a guard broken);</li>
 * <li>④ a glint in its user's eyes;</li>
 * <li>⑤⑥ the rush: a smear after every fist, its body's and its flying arms', and on them every fist's burst (Stone
 * Free's rush's: StoneRushFx.struck) with lines of air run in to it from about them; its last blow's light gathered in
 * its fist as it draws it back, crackling;</li>
 * <li>⑦ the last blow: a big burst, a flash held through its hit-stop, a white crescent, rings, a cone of air blasted on
 * up their way, sparks, an impact frame in the thread's blue; a smear after them as they fly;</li>
 * <li>⑧ its threads: a smear and a glint at each one's end as it flies, a flash as it catches them, light along it and
 * glints running out along it to them, a whirl of light closing in round them as they are bound, glints going round
 * the coils, a snap of light along them as they are yanked;</li>
 * <li>⑨ slammed in: a burst, a flash, rings run out over what they hit, its bits and dust thrown out, the coils
 * springing off them in loose ends of light, sparks; a glint at the end of each stitch as it is sewn, a flash as it goes
 * in; glints running along the seams after.</li>
 * </ul>
 * Everything is a function of the beatdown's clock (the sparks, the bits and the dust are thrown once each, from where
 * they were, and are where their throw has them at this frame: {@link FxToss}).
 */
final class StoneBeatdownFx {
    private StoneBeatdownFx(){}
    static final double GRAVITY=StoneSeverFx.GRAVITY;
    /** How far all of it is seen from (blocks). */
    static final double FAR=96;
    /** Its gathering light's violet. */
    static final int VIOLET=0xb48cff;
    /** Half the opening blow's burst, the last blow's, the slam's (blocks). */
    static final double OPEN_HALF=StonePunchFx.BURST_HALF*.75,LAST_HALF=StonePunchFx.BURST_HALF*1.3,SLAM_HALF=StonePunchFx.BURST_HALF*1.1;
    /** The last blow's impact frame, in the thread's blue. */
    static final FxFrame.ImpactLook LOOK=StoneLassoFx.LOOK;
    /** How many sparks: the opening blow's, the last blow's, the slam's; bits of what they are slammed into; loose ends of the coils; puffs of dust off what they are slammed into. */
    static final int OPEN_SPARKS=18,LAST_SPARKS=30,SLAM_SPARKS=28,BITS=16,ENDS=9,PUFFS=10;
    /** (2.216.0) The opening blow's flash on their face, of its size before. */
    static final double FLASH=.55;

    static Paint sky(float a,float heat){return StonePunchFx.sky(a,heat);}
    static Paint white(float a,float heat){return StonePunchFx.white(a,heat);}
    static Paint pale(float a){return StonePunchFx.pale(a);}
    static Paint flow(float heat){return StonePunchFx.flow(heat);}
    static Paint ink(float a){return StoneRushFx.ink(a);}
    static Paint violet(float a,float heat){return Paint.light(Palette.WHITE,a,heat).tint(VIOLET);}
    static Paint violetFlow(float heat){return Paint.flow(Palette.WHITE,1,heat).tint(VIOLET);}

    /** A beatdown this frame: its clock, the stand's body (null: not drawn this frame), the one struck as drawn (null: none) and the way they face, and whether its hand and its thread arm are this frame's. */
    record Shown(Beat b,float t,StandPresence.Body stand,Body v,float facing,boolean hand,boolean arm){}
    private static final List<Shown> FRAME=new ArrayList<>();
    /** Where an opening blow that began no cutscene landed (found as it lands: its fist then). */
    private static final Map<Beat,Vec3d> STRUCK=new IdentityHashMap<>();
    private static Vec3d eye=Vec3d.ZERO;
    private static float delta;

    static boolean showing(){return !FRAME.isEmpty();}
    /**
     * (2.213.0) Whether this client's cutscene camera is in its face shot this frame (StoneBeatdown.povOnCamera: its
     * flurry is drawn, not its rush from outside), and whether the flurry's arms are on the screen already ({@link #under}).
     */
    static boolean pov,armsUnder;

    /** Gathers this frame's beatdowns (within 96 blocks of the camera); returns whether anything of them shows. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        FRAME.clear();eye=camera;delta=tickDelta;armsUnder=false;
        var on=StoneBeatdown.onCamera();pov=on!=null&&StoneBeatdown.povOnCamera(on,tickDelta);
        // ((2.217.0) bare for the capture tools: StoneBeatdown.BARE)
        if(mc.world==null||StoneBeatdown.BARE){STRUCK.clear();return false;}
        var all=StoneBeatdown.all();
        if(!STRUCK.isEmpty())STRUCK.keySet().removeIf(k->!all.contains(k));
        for(var b:all){
            float t=b.age(tickDelta);if(t<0||t>b.over()+3f)continue;
            var user=mc.world.getPlayerByUuid(b.user);
            Vec3d at=b.scene()&&b.from!=null?b.from:user==null?null:user.getPos();
            if(at==null||at.squaredDistanceTo(camera)>FAR*FAR)continue;
            Body v=b.scene()?StoneBeatdownRender.body(mc,b,tickDelta):null;
            float facing=v==null?0:StoneBeatdownRender.facing(mc,b,v,tickDelta);
            boolean hand=b.hand!=null&&StoneBeatdown.frames-b.handFrame<=1,arm=b.fist!=null&&b.shoulder!=null&&StoneBeatdown.frames-b.frame<=1;
            if(!b.scene()&&b.landed()&&t>=b.landedAt&&!STRUCK.containsKey(b)){
                Vec3d hit=arm?b.fist:null;
                if(hit==null&&b.met>=0&&mc.world.getEntityById(b.met) instanceof LivingEntity e)hit=e.getLerpedPos(tickDelta).add(0,e.getHeight()*.85,0).subtract(b.f.multiply(e.getWidth()*.5));
                if(hit!=null)STRUCK.put(b,hit);
            }
            FRAME.add(new Shown(b,t,StonePresence.body(b.user),v,facing,hand,arm));
        }
        return !FRAME.isEmpty();
    }

    /** A flash on a body is drawn a little toward the eye from there: at the place itself the body would hide half of it. */
    private static Vec3d near(Vec3d p,double by){
        Vec3d v=eye.subtract(p);double far=v.length();
        return far<by+.4?p:p.add(v.multiply(by/far));
    }
    private static Vec3d out(int seed,double level,double lift){
        double az=Ease.hash(seed)*Math.PI*2,el=(Ease.hash(seed+2)-.5+lift)*level;
        return new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
    }
    /** The screen's right at {@code p} turned square to {@code along} (for a stroke along it, facing the eye). */
    private static Vec3d across(Vec3d p,Vec3d along){
        Vec3d side=along.crossProduct(eye.subtract(p));double l=side.length();
        return l<1e-6?Vec3d.ZERO:side.multiply(1/l);
    }
    /** The day's light on the dust. */
    private static int dust(MinecraftClient mc){
        float day=(float)(.3+.7*Math.max(0,Math.min(1,(mc.world.getSkyBrightness(delta)-.2)/.8)));
        return HeavyPunchFx.grey(day);
    }

    // ───────────────────────────── the textured passes ─────────────────────────────

    /** Everything of this frame, in either pass (the mesh draws only what is its own). */
    static void tex(FxTex.Mesh m){
        var mc=MinecraftClient.getInstance();if(mc.world==null)return;
        for(var s:FRAME){
            if(s.hand)charge(m,s);
            if(s.arm)arm(m,s);
            opened(mc,m,s);
            if(!s.b.scene())continue;
            eyes(m,s);
            rush(m,s);
            last(mc,m,s);
            if(s.v==null)continue;
            flown(m,s);
            threads(m,s);
            slam(mc,m,s);
            stitches(m,s);
        }
    }

    // ───────────────────────────── ① its fist cocked ─────────────────────────────

    /** Its fist cocked for the opening punch: violet and sky light swirled in round it, rings of air closing in, threads of light winding in onto it, motes drawn in, and a hard glint as it is cocked. */
    private static void charge(FxTex.Mesh m,Shown s){
        float t=s.t;if(t>=StoneBeatdown.THROWN+.05f)return;
        float a=StoneBeatdown.charge(s.b,t);if(a<=.002f)return;
        Vec3d p=s.b.hand,go=s.b.f,side=right(go),upv=up(go,side);
        double sc=s.stand==null?1:s.stand.scale();int seed=s.b.seed()+3;
        float build=Ease.smooth(t,.05f,StoneBeatdown.LOAD),pulse=.5f+.5f*(float)Math.sin(t*46);
        double swirl=(1.45-.55*build+.03*pulse)*sc;
        m.sprite(p,swirl,-t*2.4,Book.SWIRL,(t-.05f)*2.4f,pale(.45f*a).seed(seed+61));
        m.sprite(p,swirl,-t*2.4,Book.SWIRL,(t-.05f)*2.4f,violet(.9f*a,1.15f+.3f*build).seed(seed+61));
        m.sprite(p,swirl*.7,t*3.1+1.3,Book.SWIRL,(t-.05f)*2.9f+.3f,sky(.75f*a,1.2f+.3f*build).seed(seed+62));
        m.sprite(p,(.6+.35*build+.05*pulse)*sc,0,Shape.GLOW,violet(.45f*a,1.1f));
        m.sprite(p,(.32+.42*build+.06*pulse)*sc,t*1.4,Shape.FLARE,white(.9f*a,1.5f).seed(seed));
        for(int k=0;k<4;k++){
            float u=(t-.04f-.065f*k)/.2f;if(u<0||u>=1)continue;
            double R=(1.8-1.6*Ease.out(u,0,1))*sc/RING_FRONT;float ra=a*(float)Math.sin(Math.PI*u);
            m.plane(p,side.multiply(R),upv.multiply(R),Shape.RING,pale(.45f*ra).worn(.25f*(1-u),.18f).seed(seed+k*9+31));
            m.plane(p,side.multiply(R),upv.multiply(R),Shape.RING,(k%2==0?violet(.8f*ra,1.2f):sky(.75f*ra,1.2f)).worn(.25f*(1-u),.18f).seed(seed+k*9+31));
        }
        Vec3d ahead=p.add(go.multiply(1.7*sc)),behind=p.subtract(go.multiply(1.2*sc));
        for(int k=0;k<3;k++){
            FxMeshes.helix(m,ahead,p,(.85-.3*build)*sc,.07*sc,1.6,t*13f+k*Math.PI*2/3,.1*sc,t*7f+k*.37f,(k==0?1f:.8f)*a*build,(k==1?flow(1.45f):violetFlow(1.4f)).seed(seed+41+k*5),28);
            if(k<2)FxMeshes.helix(m,behind,p,(.6-.2*build)*sc,.06*sc,1.2,-t*11f+k*Math.PI,.08*sc,t*6f+k*.41f,.7f*a*build,violetFlow(1.3f).seed(seed+71+k*5),22);
        }
        for(int k=0;k<24;k++){
            float born=.05f+(StoneBeatdown.LOAD-.25f)*(float)Ease.hash(seed+k*3),u=(t-born)/.2f;if(u<0||u>=1)continue;
            double az=Ease.hash(seed+k*5)*Math.PI*2+u*1.4,el=(Ease.hash(seed+k*7)-.5)*2.2,r=(2.2*(1-u)*(1-u)*(.5+.5*Ease.hash(seed+k*11))+.1)*sc;
            Vec3d d=new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
            Vec3d head=p.add(d.multiply(r)),tail=p.add(d.multiply(r+(.2+.55*u)*sc));
            float al=a*(float)Math.sin(Math.PI*Math.min(1,u*1.15+.15));double half=(.05+.03*u)*sc;
            m.stretch(tail,head,half,Shape.SPARK,pale(.5f*al).seed(seed+k));
            m.stretch(tail,head,half,Shape.SPARK,(k%3==0?white(al,1.5f):k%3==1?violet(al,1.4f):sky(al,1.35f)).seed(seed+k));
        }
        float cocked=FxLib.kick(t,StoneBeatdown.LOAD,.05f)*a;
        if(cocked>.01f){m.sprite(p,.95*sc,.4,Shape.FLARE_B,white(cocked,1.9f).seed(seed+7));m.sprite(p,.75*sc,0,Shape.GLOW,violet(.55f*cocked,1.2f));}
    }

    // ───────────────────────────── ② and ⑦: its forearm on thread ─────────────────────────────

    /**
     * Its forearm run out on thread (the opening punch, and its last blow): a ring of air thrown open round the thread
     * as the fist leaves its arm, a smear of light after the fist (inked round its edge, a hot core in it), wind wound
     * round its way, worn away from their tails once it lands.
     */
    private static void arm(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t;
        boolean last=b.scene()&&t>=StoneBeatdown.DRAW;
        float from=last?StoneBeatdown.LOADED+.06f:StoneBeatdown.RUN+.02f;if(t<from)return;
        float lands=last?StoneBeatdown.FINAL:b.scene()?StoneBeatdown.LANDS:b.landed()?b.landedAt:Float.NaN;
        float a=Ease.smooth(t,from,from+.05f);
        if(!last&&!Float.isNaN(b.stopped))a*=1-Ease.smooth(t,b.stopped,b.stopped+.06f);
        float wear=!Float.isNaN(lands)?Ease.smooth(t,lands-.005f,lands+StonePunchFx.WEAR):Ease.smooth(t,StoneBeatdown.LANDS+.12f,StoneBeatdown.LANDS+.3f);
        if(a<=0||wear>=1)return;
        Vec3d along=b.fist.subtract(b.shoulder);double far=along.length();if(far<.4)return;
        Vec3d dir=along.multiply(1/far),side=right(dir),upv=up(dir,side);
        double sc=(s.stand==null?1:s.stand.scale())*(last?1.15:1);int seed=b.seed()+(last?211:11);
        // ((2.217.0, the user's notes on the clip's C: "마지막 팔이 어깨부터 크게 돌아 왼쪽 위로 프레임을 덮는 순간") in ⑥ on
        // this client's cutscene camera: only its arm's blur, wide and pale lavender, over the frame (no ring of air, no wind)
        if(last&&StoneBeatdown.onCamera()==b&&StoneBeatdown.sideShot(b,t)){
            double len=Math.min(far*.8,4.2);Vec3d head=b.fist.add(dir.multiply(.18)),tail=b.fist.subtract(dir.multiply(len));
            m.stretch(tail,head,.9*sc,Shape.SMEAR,lavender(.75f*a).worn(wear,.25f).seed(seed+3));
            m.stretch(b.fist.subtract(dir.multiply(len*.5)),head,.16*sc,Shape.SMEAR_B,white(.25f*a,1.2f).worn(wear,.25f).seed(seed+4));
            return;
        }
        // as it leaves its arm
        float lu=(t-from)/.26f;
        if(lu>=0&&lu<1&&b.to!=null&&b.to.distanceTo(b.shoulder)>1.5){
            Vec3d c=b.shoulder.add(dir.multiply(Math.min(1.0*sc,far*.3)));
            float on=Ease.smooth(lu,0,.06f),w=Ease.smooth(lu,.25f,1);
            double R=(.12+(last?1.2:.95)*Ease.out(lu,0,.7f))*sc/RING_FRONT;
            m.plane(c,side.multiply(R),upv.multiply(R),Shape.RING,ink(.4f*on).worn(w,.18f).seed(seed+33));
            m.plane(c,side.multiply(R),upv.multiply(R),Shape.RING,sky(.85f*on,1.2f).worn(w,.18f).seed(seed+33));
            float k=on*(1-lu)*(1-lu);
            m.sprite(c,.7*sc,.3,Shape.FLARE,white(k,1.7f).seed(seed+35));
            m.sprite(c,1.25*sc,.9,Shape.RING_LINES,sky(.6f*k,1.3f).worn(Ease.smooth(lu,.2f,.8f),.2f).seed(seed+37));
        }
        double len=Math.min(far*.8,4.2);
        Vec3d head=b.fist.add(dir.multiply(.18)),tail=b.fist.subtract(dir.multiply(len));
        m.stretch(tail,head,.44*sc,Shape.SMEAR,ink(.45f*a).worn(wear,.25f).seed(seed+3));
        m.stretch(tail,head,.44*sc,Shape.SMEAR,sky(.8f*a,1.2f).worn(wear,.25f).seed(seed+3));
        m.stretch(b.fist.subtract(dir.multiply(len*.45)),head,.21*sc,Shape.SMEAR_B,white(.7f*a,1.5f).worn(wear,.25f).seed(seed+4));
        m.stretch(b.fist.subtract(dir.multiply(len*.3)),head,.12*sc,Shape.SMEAR_B,violet(.5f*a,1.4f).worn(wear,.25f).seed(seed+5));
        double hl=Math.min(far*.85,5.2);
        if(hl>1){
            float spin=(t-from)*18f,run=(t-from)*10f;
            Vec3d wa=b.fist.subtract(dir.multiply(hl)),wb=b.fist.add(dir.multiply(.4));
            for(int k=0;k<3;k++)
                FxMeshes.helix(m,wa,wb,.5*sc,.13*sc,.42*hl,spin+k*Math.PI*2/3,.15*sc,run+k*.37f,(k==0?.85f:.65f)*a,(k==2?violetFlow(1.25f):flow(1.25f)).worn(wear,.22f).seed(seed+71+k*5),40);
        }
        for(int k=0;k<6;k++){
            double ang=k*Math.PI/3+Ease.hash(seed+k*13)*.6,rad=(.2+.16*Ease.hash(seed+k*17))*sc;
            Vec3d off=side.multiply(Math.cos(ang)*rad).add(upv.multiply(Math.sin(ang)*rad));
            m.stretch(tail.add(off).add(dir.multiply(len*.2)),head.add(off),.035*sc,k%2==0?Shape.STREAK:Shape.STREAK_B,(k%3==0?white(.5f*a,1.35f):sky(.5f*a,1.25f)).worn(wear,.2f).seed(seed+k*5));
        }
    }

    // ───────────────────────────── ② the opening blow ─────────────────────────────

    /** Where on their face the opening blow lands (the front of their head as they stand held on it). */
    static Vec3d facePoint(Beat b){
        Body v=StoneBeatdown.victim(b,StoneBeatdown.LANDS,false);
        return StoneBeatdown.head(b,v,StoneBeatdown.LANDS).subtract(b.f.multiply(.24)).add(0,-.04,0);
    }
    /** The opening blow, as it came out: on their face (the cutscene), or, none, in the air, on a guard, through a guard it broke. */
    private static void opened(MinecraftClient mc,FxTex.Mesh m,Shown s){
        var b=s.b;
        if(b.scene()){float since=s.t-StoneBeatdown.LANDS;if(since>=0&&since<1.2f)face(mc,m,s,since);return;}
        if(!b.landed())return;
        float since=s.t-b.landedAt;if(since<0||since>=.7f)return;
        Vec3d at=STRUCK.get(b);if(at==null)return;
        if(b.met<0)air(m,s,at,since);
        else guarded(m,s,at,since,b.broke);
    }
    /**
     * A crescent of light round {@code c} on the screen, bowed out along {@code way} as the screen sees it (a flash,
     * seen square on): {@code r} out, {@code w} thick at its middle, thinning to its tips {@code span} radians each way.
     */
    static void crescent(FxTex.Mesh m,Vec3d c,Vec3d way,double r,double w,double span,Paint under,Paint over){
        Vec3d[] f=m.facing(c);if(f==null)return;
        double x=way.dotProduct(f[0]),y=way.dotProduct(f[1]),l=Math.hypot(x,y);
        if(l<1e-4){x=1;y=0;l=1;}
        x/=l;y/=l;
        Vec3d d=f[0].multiply(x).add(f[1].multiply(y)),n=f[0].multiply(-y).add(f[1].multiply(x));
        int N=12;
        for(int half=-1;half<=1;half+=2){
            Vec3d[] lo=new Vec3d[N],hi=new Vec3d[N];
            for(int i=0;i<N;i++){
                double u=i/(double)(N-1),a=half*span*(1-u),thick=w*Math.pow(Math.sin(Math.PI*.5*u),.7);
                Vec3d dir=d.multiply(Math.cos(a)).add(n.multiply(Math.sin(a)));
                // (its middle a little further out: a crescent, not a ring's arc)
                double rr=r*(1+.08*Math.cos(Math.PI*.5*(1-u)));
                lo[i]=c.add(dir.multiply(rr-thick*.5));hi[i]=c.add(dir.multiply(rr+thick*.5));
            }
            if(under!=null)m.strip(lo,hi,N,Shape.SMEAR,under);
            m.strip(lo,hi,N,Shape.SMEAR,over);
        }
    }
    /**
     * Its fist on their face: the burst (inked pale) and a white one in it, the flash, lines of speed, a white crescent of
     * air bowed out past them and a thinner one after it, rings of shock round the blow, light out of the back of their
     * head, a little blood, sparks, and a smear after them as they are knocked back.
     */
    private static void face(MinecraftClient mc,FxTex.Mesh m,Shown s,float since){
        var b=s.b;Vec3d go=b.f,side=right(go),upv=up(go,side),at=facePoint(b),p=near(at,.3);
        int seed=b.seed()+17;double G=StonePunchFx.G,SIZE=StonePunchFx.SIZE;
        float on=Ease.smooth(since,0,.012f);double turn=Ease.hash(seed)*Math.PI*2;
        float life=since/StonePunchFx.BURST;
        if(life<1){
            float gone=1-Ease.smooth(since,StonePunchFx.BURST-.04f,StonePunchFx.BURST+.02f);
            // ((2.216.0) white, inked, as the clip's: before, sky blue)
            m.sprite(p,OPEN_HALF,turn,Book.BURST,life,Paint.ink(Palette.INK,.6f*on*gone).seed(seed));
            m.sprite(p,OPEN_HALF,turn,Book.BURST,life,white(.78f*on*gone,1.08f).seed(seed));
        }
        float inner=(since-.035f)/.3f;
        if(inner>=0&&inner<1)m.sprite(p.add(go.multiply(.15)),OPEN_HALF*.55,turn+1.3,Book.BURST,inner,white(.8f*on,1.25f).seed(seed+1));
        // the flash, held a moment through the hit-stop
        float k=FxLib.kick(StoneBeatdown.held(since,0,StoneBeatdown.STOP),0,.07f);
        if(k>.01f){
            // (2.212.0: smaller than R's, the camera close on their face: R's size hid it; (2.216.0) smaller again, ②'s
            // lens a block off their face: it went white, the fist in their face lost in it)
            m.sprite(p,FLASH*1.1*G,0,Shape.GLOW,white(.2f*k,1.1f));
            m.sprite(p,FLASH*.95*G,turn*.3,Shape.FLARE,white(k,1.8f).seed(seed+2));
            m.sprite(p,FLASH*.65*G,turn*.3+.78,Shape.FLARE_B,white(k,1.9f).seed(seed+4));
        }
        m.sprite(p,1.8*G,turn*.7,Shape.RING_LINES,white(.75f*FxLib.kick(since,0,.1f),1.25f).worn(Ease.smooth(since,.03f,.17f),.2f).seed(seed+3));
        // the white crescent of air, bowed out past them along the blow, and a thinner one after it
        float cu=since/.26f;
        if(cu<1){
            double r=.25+1.15*Ease.out(cu,0,.8f),w=.34*(1-.6*cu);float a=on*(1-Ease.smooth(cu,.45f,1));
            crescent(m,at.add(go.multiply(.1)),go,r,w,1.15,ink(.35f*a).worn(Ease.smooth(cu,.5f,1),.2f),white(.95f*a,1.6f).worn(Ease.smooth(cu,.5f,1),.2f).seed(seed+8));
        }
        float cv=(since-.05f)/.24f;
        if(cv>=0&&cv<1){
            double r=.2+1.5*Ease.out(cv,0,.8f);float a=1-Ease.smooth(cv,.35f,1);
            crescent(m,at.add(go.multiply(.2)),go,r,.14*(1-.5*cv),.9,null,white(.7f*a,1.3f).worn(Ease.smooth(cv,.4f,1),.2f).seed(seed+9));
        }
        if(since<.22f){
            double r=(.2+1.3*SIZE*Ease.out(since,0,.16f))/RING_FRONT;Vec3d c=at.add(go.multiply(.15));
            float w=Ease.smooth(since,.05f,.22f);
            m.plane(c,side.multiply(r),upv.multiply(r),Shape.RING,ink(.45f*on).worn(w,.18f).seed(seed+5));
            m.plane(c,side.multiply(r),upv.multiply(r),Shape.RING,white(.8f*on,1.1f).worn(w,.18f).seed(seed+5));
        }
        if(since<.28f){
            double r1=.3+1.2*SIZE*Ease.out(since,0,.2f),r0=r1*.78;
            FxMeshes.ring(m,at.add(go.multiply(.25)),side,upv,r0,r1,since*7f,3,.45f*on*(1-Ease.smooth(since,.12f,.28f)),Paint.flow(Palette.WHITE,1,.85f).worn(Ease.smooth(since,.06f,.26f),.2f).seed(seed+81),56);
        }
        float u2=(since-.06f)/.24f;
        if(u2>=0&&u2<1){
            double R=(.25+.8*SIZE*Ease.out(u2,0,.8f))/RING_B_FRONT;
            m.plane(at.add(go.multiply(.4)),side.multiply(R),upv.multiply(R),Shape.RING_B,white(.6f*(1-u2),1.15f).worn(Ease.smooth(u2,.35f,1),.2f).seed(seed+6));
        }
        // light out of the back of their head, along the blow
        float sp=on*(1-Ease.smooth(since,.06f,.3f));
        if(sp>0)for(int j=0;j<7;j++){
            double ang=Ease.hash(j*5+seed+3)*Math.PI*2,spread=.15+.4*Ease.hash(j*7+seed);
            Vec3d d=go.add(side.multiply(Math.cos(ang)*spread)).add(upv.multiply(Math.sin(ang)*spread)).normalize();
            double len=(.6+1.2*Ease.hash(j*11+seed))*SIZE*Ease.out(since,0,.16f);
            Vec3d q=at.add(go.multiply(.45)).add(d.multiply(.25+len*.45));
            m.stretch(q,q.add(d.multiply(len*.55)),.05*SIZE,Shape.STREAK,white(.8f*sp,1.3f).worn(Ease.smooth(since,.1f,.3f),.2f).seed(seed+j*3));
        }
        // a little blood (matte: its own pass), and a few drops flung on along the blow, falling
        if(!m.light()){
            float bl=since/.45f;
            // ((2.216.0) more of it, burst up and back off their face as the clip's: before, a little; going with their face
            // as they are knocked back, most of the way: left where it burst, it hung in the air like a stamp)
            Vec3d moved=s.v==null?Vec3d.ZERO:StoneBeatdown.head(b,s.v,s.t).subtract(StoneBeatdown.head(b,StoneBeatdown.victim(b,StoneBeatdown.LANDS,false),StoneBeatdown.LANDS));
            if(bl<1)m.sprite(at.add(moved.multiply(.8)).add(go.multiply(.08)).add(0,.02,0),.28,Ease.hash(seed+31)*6.3,Book.SPLATTER,bl,Paint.matte(Palette.BLOOD,.92f*(1-Ease.smooth(bl,.6f,1))).seed(seed+31));
            double floor=b.victimFrom.y+.03;
            for(int j=0;j<11;j++){
                int sd=seed+j*19+33;float last=.5f+.3f*(float)Ease.hash(sd);if(since>=last)continue;
                Vec3d d=go.multiply(.8).add(side.multiply((Ease.hash(sd+1)-.5)*1.2)).add(0,.35+.7*Ease.hash(sd+2),0).normalize();
                double[] q=FxToss.over(at.add(go.multiply(.1)),d.multiply(2.2+2*Ease.hash(sd+3)),1.5,GRAVITY,floor,.1,.8).at(since);
                Vec3d pos=new Vec3d(q[0],q[1],q[2]),vel=new Vec3d(q[3],q[4],q[5]);double vl=vel.length();
                if(vl<1e-3)continue;Vec3d dir=vel.multiply(1/vl);
                m.stretch(pos.subtract(dir.multiply(Math.min(.14,vl*.025))),pos,.022+.012*Ease.hash(sd+4),Shape.DROP,Paint.matte(Palette.BLOOD,.92f*(1-Ease.smooth(since/last,.75f,1))).seed(sd));
            }
        }
        double floor=b.victimFrom.y+.03;
        for(int j=0;j<OPEN_SPARKS;j++){
            int sd=seed+j*17+51;float last=.4f+.35f*(float)Ease.hash(sd);if(since>=last)continue;
            double az=(Ease.hash(sd+3)-.5)*2.6,el=(Ease.hash(sd+5)-.3)*1.6;
            Vec3d d=go.multiply(Math.cos(el)*Math.cos(az)).add(side.multiply(Math.cos(el)*Math.sin(az))).add(upv.multiply(Math.sin(el))).normalize();
            StonePunchFx.spark(m,FxToss.over(at.add(go.multiply(.25)),d.multiply((3+4.5*Ease.hash(sd+7))*SIZE*.5),3.0,17,floor,.36,.6),since,last,WHITE,on,sd,.05);
        }
        // knocked back: a smear of light after their head and a glow on it
        float ks=since-StoneBeatdown.STOP;
        if(ks>0&&ks<.55f&&s.v!=null){
            Vec3d now=StoneBeatdown.head(b,s.v,s.t),d=now.subtract(at);double far=d.length();
            if(far>.5){
                Vec3d dir=d.multiply(1/far);
                float a=Ease.smooth(ks,0,.06f)*(1-Ease.smooth(ks,.2f,.55f))*(float)Math.min(1,(far-.5)/.5),wear=Ease.smooth(ks,.15f,.55f);
                Vec3d tail=now.subtract(dir.multiply(Math.min(far,2.2)));
                m.stretch(tail,now,.42,Shape.SMEAR_B,ink(.3f*a).worn(wear,.25f).seed(seed+41));
                m.stretch(tail,now,.42,Shape.SMEAR_B,white(.45f*a,1.05f).worn(wear,.25f).seed(seed+41));
            }
        }
    }
    /** Its fist stopped in the air having met no one (kept modest): a small burst, a glint, a ring of air and streaks shot on ahead. */
    private static void air(FxTex.Mesh m,Shown s,Vec3d at,float since){
        float length=StonePunchFx.BURST*.6f;if(since>=length)return;
        float life=since/length,la=Ease.smooth(since,0,.012f);
        Vec3d w=s.b.f,r=right(w),upv=up(w,r);double turn=Ease.hash(s.b.seed()+5)*Math.PI*2;int sd=s.b.seed()+23;
        m.sprite(at,StonePunchFx.AIR,turn,Book.BURST,life,pale(.75f*la).seed(sd));
        m.sprite(at,StonePunchFx.AIR,turn,Book.BURST,life,sky(.85f*la,1.15f).seed(sd));
        float kick=la*(1-life)*(1-life);
        m.sprite(at,.5,turn*.3,Shape.FLARE,white(.85f*kick,1.55f).seed(sd+1));
        double R=(.08+.85*Ease.out(life,0,1))/RING_B_FRONT;
        m.plane(at.add(w.multiply(.08)),r.multiply(R),upv.multiply(R),Shape.RING_B,sky(.6f*la*(1-life),1.05f).worn(Ease.smooth(life,.4f,1),.2f).seed(sd+2));
        for(int k=0;k<5;k++){
            double ang=Ease.hash(sd+k*5)*Math.PI*2,spread=k==0?0:.12+.2*Ease.hash(sd+k*7);
            Vec3d d=w.add(r.multiply(Math.cos(ang)*spread)).add(upv.multiply(Math.sin(ang)*spread)).normalize();
            Vec3d q=at.add(d.multiply(.1+(.8+.7*Ease.hash(sd+k*11))*Ease.out(life,0,1)));
            m.stretch(q,q.add(d.multiply(.5)),.04,Shape.STREAK,(k==0?white(.65f*la*(1-life),1.3f):sky(.55f*la*(1-life),1.2f)).seed(sd+k+3));
        }
    }
    /** On a guard: a burst in the guard's blue (inked), a glint, a sharp ring, lines of speed and sparks thrown aside; through a guard it broke, a white burst over it and bigger. */
    private static void guarded(FxTex.Mesh m,Shown s,Vec3d at,float since,boolean broke){
        float length=StonePunchFx.BURST*(broke?1.2f:1);if(since>=length)return;
        Vec3d go=s.b.f,side=right(go),upv=up(go,side);int seed=s.b.seed()+19;double G=StonePunchFx.G,SIZE=StonePunchFx.SIZE;
        float on=Ease.smooth(since,0,.012f),life=since/length,gone=1-Ease.smooth(since,length-.04f,length);double turn=Ease.hash(seed)*Math.PI*2;
        double half=StonePunchFx.GUARD_HALF*(broke?1.6:1);
        m.sprite(at,half,turn,Book.BURST,life,Paint.ink(StoneRushFx.GUARD_BLUE,.65f*on*gone).seed(seed));
        m.sprite(at,half,turn,Book.BURST,life,StonePunchFx.guard(.88f*on*gone,1.12f).seed(seed));
        if(broke){
            float wl=(since-.03f)/(length*.8f);
            if(wl>=0&&wl<1)m.sprite(at.add(go.multiply(.15)),half*.7,turn+1.1,Book.BURST,wl,white(.8f*on,1.3f).seed(seed+1));
        }
        float k=FxLib.kick(since,0,.07f);
        m.sprite(at,(broke?1.3:.9)*G,0,Shape.GLOW,StonePunchFx.guard(.45f*k,1.2f));
        m.sprite(at,(broke?1.0:.7)*G,turn*.3,Shape.FLARE,(broke?white(k,1.8f):StonePunchFx.guard(k,1.7f)).seed(seed+2));
        m.sprite(at,(broke?2:1.4)*G,turn*.7,Shape.RING_LINES,StonePunchFx.guard(.6f*FxLib.kick(since,0,.1f),1.25f).worn(Ease.smooth(since,.03f,.17f),.2f).seed(seed+3));
        if(since<.24f){
            double r=(.2+(broke?1.1:.75)*SIZE*Ease.out(since,0,.18f))/RING_FRONT;float w=Ease.smooth(since,.05f,.24f);Vec3d c=at.subtract(go.multiply(.1));
            m.plane(c,side.multiply(r),upv.multiply(r),Shape.RING,Paint.ink(StoneRushFx.GUARD_BLUE,.4f*on).worn(w,.18f).seed(seed+5));
            m.plane(c,side.multiply(r),upv.multiply(r),Shape.RING,StonePunchFx.guard(.85f*on,1.15f).worn(w,.18f).seed(seed+5));
        }
        if(!m.light())return;
        for(int j=0;j<(broke?14:10);j++){
            float last=.3f+.2f*(float)Ease.hash(seed+j*3);if(since>=last)continue;float u=since/last;
            double ang=Ease.hash(seed+j*5)*Math.PI*2;
            Vec3d d=side.multiply(Math.cos(ang)).add(upv.multiply(Math.sin(ang)*.8)).subtract(go.multiply(broke?-.3:.35)).normalize();
            Vec3d q=at.add(d.multiply(.2+(1.2+1.4*Ease.hash(seed+j*7))*Ease.out(u,0,1)));
            m.stretch(q,q.add(d.multiply(.3*(1-.5*u))),.045,Shape.SPARK,(broke&&j%3==0?white(on*(1-u*u),1.6f):StonePunchFx.guard(on*(1-u*u),1.6f-.4f*u)).seed(seed+j));
        }
    }

    // ───────────────────────────── ④ its eyes ─────────────────────────────

    /** A glint in its user's eyes as the camera is on them, and a hard one as the rush begins. */
    private static void eyes(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t;if(t<StoneBeatdown.EYES-.05f||t>StoneBeatdown.RUSH+.2f||!m.light()||b.from==null)return;
        float on=Ease.smooth(t,StoneBeatdown.EYES+.05f,StoneBeatdown.EYES+.3f)*(1-Ease.smooth(t,StoneBeatdown.RUSH-.02f,StoneBeatdown.RUSH+.12f));
        float glint=FxLib.kick(t,StoneBeatdown.RUSH-.22f,.09f);
        for(int e=-1;e<=1;e+=2){
            Vec3d p=b.at(b.from,.245,StoneBeatdown.EYES_UP+.005,e*.088);
            m.sprite(p,.045+.02*on,t*.8+e,Shape.GLOW,sky(.4f*on,1.1f));
            m.sprite(p,.03+.11*glint,.3+e*.2,Shape.FLARE_B,white(.45f*on+glint,1.6f).seed(b.seed()+e));
        }
    }

    // ───────────────────────────── ⑤⑥ the rush ─────────────────────────────

    /** How strongly afterimage {@code i} of its flying arms shows (StoneBeatdown.phantom's). */
    static float phantom(float t,int i){
        if(i>=StoneBeatdown.BEAT_PHANTOMS)return 0;
        return StoneBeatdown.smooth((t-StoneBeatdown.FISTS_FROM-.06f)/.1f)*(1-StoneBeatdown.smooth((t-StoneBeatdown.DRAW)/.1f))*StoneRush.PHANTOMS[i][4]*StoneRush.PHANTOM_SHOW;
    }
    /**
     * The rush from outside (⑤ ⑥). (2.216.0, the user: "주먹 효과도 너무 별로야 타격감도"; the clip's) A smear after every
     * fist, its body's and its many arms' (pale lavender inked: the clip's arms blurred by their speed, not light), and on
     * them every fist's blow ({@link #blow}: before, Stone Free's own rush's sky-blue bursts and glow, blots of light);
     * (2.213.0) from right in front of their face on this client's camera, its flurry instead ({@link #flurry}).
     */
    private static void rush(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t;
        if(t<StoneBeatdown.FISTS_FROM-.05f||t>StoneBeatdown.DRAW+.6f)return;
        if(pov&&StoneBeatdown.pov(b,t)){if(s.v!=null)flurry(m,s);return;}
        // (⑥: its user from beside them, its fists thrown on across the frame, longer smears)
        boolean side=StoneBeatdown.sideShot(b,t);
        // ((2.217.0) ⑤ through the fence on this client's cutscene camera: thin blows, their face seen through them)
        thin=StoneBeatdown.onCamera()==b&&StoneBeatdown.fenced(b,t);
        // ((2.218.0) through the fence on this client's camera: every fist's smear run on into their face, where it lands)
        Vec3d aim=thin&&s.v!=null?StoneBeatdown.onBody(s.v,s.facing,0,FACE_Y,.22):null;
        if(s.stand!=null&&t<StoneBeatdown.DRAW+.12f){
            float on=StoneBeatdown.barrage(t);
            fists(m,b,s.stand,t-StoneBeatdown.FISTS_FROM,b.seed(),1,on,true,side,aim);
            for(int i=0;i<StoneRush.PHANTOMS.length;i++){
                float a=phantom(t,i);if(a<.02f)continue;
                fists(m,b,StoneRush.phantomBody(s.stand,i),t-StoneBeatdown.FISTS_FROM-StoneRush.phantomLag(i),b.seed()+101*(i+1),DiamondRushFx.PHANTOM,a*PHANTOM_SMEAR,false,side,aim);
            }
        }
        if(side){if(m.light()&&StoneBeatdown.onCamera()==b)edges(m,b,t);return;}
        if(s.v==null)return;
        for(int k=0;k<StoneBeatdown.FISTS;k++){
            float at=StoneBeatdown.fistAt(b,k),age=t-at;
            if(age<0)break;
            if(age>=BLOW_LIVES)continue;
            boolean heavy=DiamondRushHits.heavy(k,b.seed());
            int h=StoneBeatdown.height(b,k),sd=StoneBeatdown.side(k),seed=b.seed()+k*131;
            // ((2.218.0) through the fence every one on their face, as its fists are thrown there)
            double y=thin?FACE_Y+.12*(Ease.hash(seed+77)-.5):h==1?1.5:h==0?1.18:.95;
            Vec3d on=StoneBeatdown.onBody(s.v,s.facing,-sd*.1,y,.22),p=near(on,.2);
            Vec3d go=b.f.subtract(b.r.multiply(sd*.2)).normalize();
            blow(m,b,p,on,go,age,seed,heavy,s.v.feet().y);
        }
    }
    /**
     * (2.218.0, the user: "옆에서 때리는 장면도 타격감이 엄청 부족하고", "타격감과 러쉬 이펙트를 살려서") Beside its user (⑥)
     * on this client's cutscene camera (the one struck behind the lens, out past the frame's left, where its fists' smears
     * go): each fist's blow flaring in at the frame's left edge as it lands, a white flash and a burst, lavender, inked,
     * lines of impact thrown in from it across the frame; a heavy one's bigger, held through its hit-stop. Each its own
     * height on the edge, none reaching its user's face.
     */
    static void edges(FxTex.Mesh m,Beat b,float t){
        var shot=StoneBeatdown.at(b,Math.min(t,b.over()));
        Vec3d eye=m.camera(),d=shot.look().subtract(shot.eye());if(d.lengthSquared()<1e-6)return;d=d.normalize();
        Vec3d right=d.crossProduct(new Vec3d(0,1,0));if(right.lengthSquared()<1e-6)return;right=right.normalize();
        Vec3d up=right.crossProduct(d);
        var window=net.minecraft.client.MinecraftClient.getInstance().getWindow();
        double aspect=window.getFramebufferWidth()/(double)Math.max(1,window.getFramebufferHeight());
        double th=Math.tan(Math.toRadians(StoneBeatdown.lens(b,delta))/2),half=EDGE_AT*th;
        for(int k=0;k<StoneBeatdown.FISTS;k++){
            float at=StoneBeatdown.fistAt(b,k),age=t-at;
            if(age<0)break;
            boolean heavy=DiamondRushHits.heavy(k,b.seed());float lives=heavy?EDGE_HEAVY_LIVES:EDGE_LIVES;
            if(age>=lives+.02f)continue;
            int seed=b.seed()+k*131+61;
            // where it flares in: on the frame's left edge, its own height (over the middle, where its fists' way leaves it)
            double y=EDGE_LOW+(EDGE_HIGH-EDGE_LOW)*Ease.hash(seed);
            Vec3d p=eye.add(d.multiply(EDGE_AT)).subtract(right.multiply(half*aspect*.97)).add(up.multiply(half*y));
            double turn=Ease.hash(seed+1)*Math.PI*2,size=half*(heavy?EDGE_HEAVY:EDGE_SIZE)*(.85+.3*Ease.hash(seed+2));
            float k0=heavy?FxLib.kick(StoneBeatdown.held(age,0,StoneBeatdown.HEAVY_HOLD),0,.06f):FxLib.kick(age,0,.04f);
            if(k0>.01f){
                m.sprite(p,size*1.1,turn*.3,Shape.FLARE,white(k0,1.7f).seed(seed+3));
                if(heavy)m.sprite(p,size*.8,turn*.3+.78,Shape.FLARE_B,white(k0,1.9f).seed(seed+4));
            }
            float u=age/lives;
            if(u<1){
                float a=Ease.smooth(age,0,.01f)*(float)Math.pow(1-u,.6);
                m.sprite(p,size,turn,Book.BURST,u,Paint.ink(Palette.INK,.6f*a).seed(seed));
                m.sprite(p,size,turn,Book.BURST,u,lavender(.95f*a).seed(seed));
                m.sprite(p,size*.5,turn+1.1,Book.BURST,u,white(.85f*a,1.35f).seed(seed+5));
            }
            // its lines of impact thrown in across the frame from it (to the right, up and down)
            if(age<EDGE_LINES_LIVE){
                float lu=age/EDGE_LINES_LIVE,la=Ease.smooth(age,0,.008f)*(1-lu);double o=Ease.out(lu,0,1);
                int n=heavy?10:5;
                for(int j=0;j<n;j++){
                    double az=(Ease.hash(seed+j*5+7)-.5)*2.3;
                    Vec3d dir=right.multiply(Math.cos(az)).add(up.multiply(Math.sin(az)));
                    double r0=size*(.35+.2*Ease.hash(seed+j*9)),len=half*(heavy?1:.7)*(.55+.9*Ease.hash(seed+j*13));
                    Vec3d a0=p.add(dir.multiply(r0+len*.5*o));
                    m.stretch(a0,a0.add(dir.multiply(len*(1-.5*o))),half*(heavy?.03:.022)*(.7+.6*Ease.hash(seed+j*17)),j%2==0?Shape.STREAK:Shape.STREAK_B,(j%3==0?white(.9f*la,1.5f):gold(.95f*la)).seed(seed+j*3+50));
                }
            }
        }
    }
    /**
     * (2.218.0) ⑥'s blows at the frame's edge: how far before the lens they are drawn (blocks), how low and how high on the
     * edge (of the frame's half height, from its middle), how big a plain one's and a heavy one's are (of it), how long
     * each lasts and its lines of impact (seconds).
     */
    static final double EDGE_AT=1,EDGE_LOW=-.15,EDGE_HIGH=.55,EDGE_SIZE=.62,EDGE_HEAVY=1;
    static final float EDGE_LIVES=.1f,EDGE_HEAVY_LIVES=.18f,EDGE_LINES_LIVE=.1f;
    /**
     * (2.216.0) How long a fist's blow on them is seen (seconds: longer, those of the fists before it piled up into a white
     * fog that hid them), how big its burst is (blocks: a heavy one's HEAVY of it), and how strongly its many arms' smears
     * show (of theirs).
     */
    static final float BLOW_LIVES=.2f,PHANTOM_SMEAR=1.1f;
    /** (2.218.0) How high on them their face is struck through the fence (blocks over their feet, as drawn: onBody's). */
    static final double FACE_Y=1.5;
    /**
     * (2.217.0, the user's notes on the clip's A: "금색·흰색의 가는 선이 타점으로 모이고", "파란 빛은 닿는 순간 짧게 끊고",
     * "타격·번쩍임·반동은 닿는 순간에만") Whether the blows now are ⑤'s through the fence on this client's cutscene camera
     * (seen from far back, close in: before, each one's white burst and its bloom hid their face from the first fists on):
     * no burst and no ring of lines, a flash for a frame or two the moment it lands (a heavy one's held through its
     * hit-stop), thin gold and white lines run in to where it lands, a heavy one's small crescent; its fist's smear gone
     * as it lands.
     */
    static boolean thin;
    /**
     * (2.218.0) ⑤'s blows through the fence on this client's cutscene camera: how long a plain one's burst and a heavy
     * one's last (seconds) and how big they are (of BLOW_HALF), how big its flash is (of it), how many lines of impact each
     * flings out and for how long, how many sparks a heavy one and a plain one throw, and how long a plain one's ring of
     * shock lasts (seconds).
     */
    static final float FENCED_LIVES=.11f,FENCED_HEAVY_LIVES=.21f,FENCED_LINES_LIVE=.12f,FENCED_RING=.1f;
    static final double FENCED_BURST=1.05,FENCED_HEAVY_BURST=1.75,FENCED_FLASH=.95,FENCED_HEAVY_FLASH=1.45;
    static final int FENCED_LINES=10,FENCED_HEAVY_LINES=20,FENCED_SPARKS=16,FENCED_PLAIN_SPARKS=4;
    static final int GOLD=0xffdf8a;
    static Paint gold(float alpha){return Paint.light(Palette.WHITE,alpha,1.2f).tint(GOLD);}
    static final double BLOW_HALF=.36,HEAVY=1.6;
    /**
     * (2.216.0) A fist's blow on them from outside, at {@code p} (just off {@code on}, where it lands), along {@code go},
     * {@code age} seconds on: a burst in white, inked, and a white flash; lines of air run in to it; a little blood flung
     * on along it (matte: its own pass). A heavy one's bigger: its burst, its flash held a moment (StoneBeatdown's hit-stop),
     * lines of impact round it, a white crescent of air bowed out past them, more blood, splashed on them.
     */
    static void blow(FxTex.Mesh m,Beat b,Vec3d p,Vec3d on,Vec3d go,float age,int seed,boolean heavy,double feet){
        float lives=heavy?BLOW_LIVES:BLOW_LIVES*.7f;if(age<0||age>=lives)return;
        float u=age/lives,in=Ease.smooth(age,0,.012f),a=in*(float)Math.pow(1-u,.8);
        double half=BLOW_HALF*(heavy?HEAVY:1)*(.85+.3*Ease.hash(seed+5)),turn=Ease.hash(seed)*Math.PI*2;
        Vec3d side=right(go),upv=up(go,side);
        if(m.light()&&thin){
            // (2.218.0, the user: "타격감이 너무 적고 때리는 이펙트도 너무 적어 타격감과 때리는 이펙트 러쉬를 더 격하고
            // 극명하게 더 강하게") Every fist bursts on them, sharp and short (before, 2.217.0, a flash and a few thin
            // lines only, their face kept clear through the long lens: it hardly looked struck)
            float k=heavy?FxLib.kick(StoneBeatdown.held(age,0,StoneBeatdown.HEAVY_HOLD),0,.06f):FxLib.kick(age,0,.04f);
            // a hard white flash the moment it lands (a heavy one's held through its hit-stop), its own size
            if(k>.01f){
                m.sprite(p,half*(heavy?FENCED_HEAVY_FLASH:FENCED_FLASH),turn*.3,Shape.FLARE,white(k,1.7f).seed(seed+1));
                if(heavy)m.sprite(p,half*FENCED_HEAVY_FLASH*.65,turn*.3+.78,Shape.FLARE_B,white(k,1.9f).seed(seed+2));
            }
            // its burst: inked, lavender with a white heart, gone in a blink (a plain one's FENCED_LIVES: two of them never
            // pile up into a fog over their face)
            float bu=age/(heavy?FENCED_HEAVY_LIVES:FENCED_LIVES);
            if(bu<1){
                double bh=half*(heavy?FENCED_HEAVY_BURST:FENCED_BURST);float ba=in*(float)Math.pow(1-bu,.6);
                m.sprite(p,bh,turn,Book.BURST,bu,Paint.ink(Palette.INK,.65f*ba).seed(seed));
                m.sprite(p,bh,turn,Book.BURST,bu,lavender(.95f*ba).seed(seed));
                m.sprite(p,bh*.55,turn+1.1,Book.BURST,bu,white(.85f*ba,1.35f).seed(seed+4));
            }
            // lines of impact flung out of it (white and gold, the clip's), a heavy one's twice as many and longer
            if(age<FENCED_LINES_LIVE){
                float lu=age/FENCED_LINES_LIVE,la=Ease.smooth(age,0,.008f)*(1-lu);double o=Ease.out(lu,0,1);
                int nl=heavy?FENCED_HEAVY_LINES:FENCED_LINES;
                for(int j=0;j<nl;j++){
                    double az=turn+j*(Math.PI*2/nl)+.5*(Ease.hash(seed+j*5)-.5);
                    Vec3d d=side.multiply(Math.cos(az)).add(upv.multiply(Math.sin(az)));
                    double r0=half*(.4+.25*Ease.hash(seed+j*9)),len=half*(heavy?2.6:1.6)*(.55+.9*Ease.hash(seed+j*13));
                    Vec3d a0=p.add(d.multiply(r0+len*.55*o));
                    m.stretch(a0,a0.add(d.multiply(len*(1-.55*o))),(heavy?.02:.015)*(.7+.6*Ease.hash(seed+j*17)),j%2==0?Shape.STREAK:Shape.STREAK_B,(j%3==0?white(.9f*la,1.5f):gold(.95f*la)).seed(seed+j*3+50));
                }
            }
            // and thin gold and white lines run in to it from about them as it lands (2.217.0, the clip's)
            if(age<.12f){
                float la=Ease.smooth(age,0,.008f)*(1-age/.12f);
                for(int j=0;j<(heavy?9:5);j++){
                    Vec3d d=go.multiply(-.6).add(side.multiply((Ease.hash(seed+j*7)-.5)*2.6)).add(0,(Ease.hash(seed+j*11)-.45)*2,0).normalize();
                    double far=(.6+1.1*Ease.hash(seed+j*13))*(1-.6*age/.12f);
                    m.stretch(p.add(d.multiply(far+.7)),p.add(d.multiply(far*.3+.08)),.012,j%2==0?Shape.STREAK:Shape.STREAK_B,(j%3==0?white(.7f*la,1.3f):gold(.75f*la)).seed(seed+j*3));
                }
            }
            if(!heavy){
                // (2.218.0) a plain one's quick ring of shock and a few sparks
                float ru=age/FENCED_RING;
                if(ru<1)m.sprite(p,half*(.45+1.05*Ease.out(ru,0,.5f)),turn,Shape.RING,lavender(.75f*in*(1-ru)).worn(Ease.smooth(ru,.25f,.85f),.2f).seed(seed+6));
                float on0=Ease.smooth(age,0,.01f);
                for(int j=0;j<FENCED_PLAIN_SPARKS;j++){
                    int sd=seed+j*17+400;float life=.1f+.06f*(float)Ease.hash(sd+1);if(age>=life)continue;
                    double az=Ease.hash(sd+2)*Math.PI*2;
                    Vec3d d=side.multiply(Math.cos(az)).add(upv.multiply(Math.sin(az))).add(go.multiply(.4+.4*Ease.hash(sd+3))).normalize();
                    StonePunchFx.spark(m,FxToss.over(on,d.multiply(2.6+2.4*Ease.hash(sd+4)),3.0,GRAVITY,feet,.36,.6),age,life,j%2==0?GOLD:WHITE,on0,sd,.018);
                }
            }
            if(heavy){
                // a ring of shock and a ring of lines thrown out round it, its crescent of air bowed out past them,
                // sparks flung out across the frame
                float ru=age/.22f;
                if(ru<1){
                    m.sprite(p,half*(1.1+1.7*Ease.out(ru,0,.6f)),turn*.7,Shape.RING_LINES,white(.9f*in*(1-ru),1.35f).worn(Ease.smooth(ru,.3f,.9f),.2f).seed(seed+3));
                    m.sprite(p,half*(.5+1.3*Ease.out(ru,0,.5f)),turn,Shape.RING,lavender(.8f*in*(1-ru)).worn(Ease.smooth(ru,.25f,.85f),.2f).seed(seed+6));
                }
                float cu=age/.2f;
                if(cu<1){
                    double r=.16+.6*Ease.out(cu,0,.8f),w=.15*(1-.6*cu);float ca=in*(1-Ease.smooth(cu,.45f,1));
                    crescent(m,on.add(go.multiply(.08)),go,r,w,1.1,ink(.3f*ca).worn(Ease.smooth(cu,.5f,1),.2f),white(.9f*ca,1.5f).worn(Ease.smooth(cu,.5f,1),.2f).seed(seed+8));
                }
                float on0=Ease.smooth(age,0,.01f);
                for(int j=0;j<FENCED_SPARKS;j++){
                    int sd=seed+j*17+400;float life=.12f+.075f*(float)Ease.hash(sd+1);if(age>=life)continue;
                    double az=Ease.hash(sd+2)*Math.PI*2;
                    Vec3d d=side.multiply(Math.cos(az)).add(upv.multiply(Math.sin(az))).add(go.multiply(.4+.4*Ease.hash(sd+3))).normalize();
                    StonePunchFx.spark(m,FxToss.over(on,d.multiply(3.2+3*Ease.hash(sd+4)),3.0,GRAVITY,feet,.36,.6),age,life,j%3==0?GOLD:WHITE,on0,sd,.022);
                }
            }
            return;
        }
        if(m.light()){
            m.sprite(p,half,turn,Book.BURST,u,Paint.ink(Palette.INK,.55f*a).seed(seed));
            m.sprite(p,half,turn,Book.BURST,u,white(.75f*a,1.05f).seed(seed));
            float k=heavy?FxLib.kick(StoneBeatdown.held(age,0,StoneBeatdown.HEAVY_HOLD),0,.08f):FxLib.kick(age,0,.05f);
            m.sprite(p,half*(heavy?1:.55),turn*.3,Shape.FLARE,white(k,1.6f).seed(seed+1));
            if(heavy){
                m.sprite(p,half*.6,turn*.3+.78,Shape.FLARE_B,white(k,1.8f).seed(seed+2));
                m.sprite(p,half*(1.5+1.1*Ease.out(u,0,.5f)),turn*.7,Shape.RING_LINES,white(.8f*a,1.2f).worn(Ease.smooth(u,.25f,.8f),.2f).seed(seed+3));
                float cu=age/.2f;
                if(cu<1){
                    double r=.18+.75*Ease.out(cu,0,.8f),w=.2*(1-.6*cu);float ca=in*(1-Ease.smooth(cu,.45f,1));
                    crescent(m,on.add(go.multiply(.08)),go,r,w,1.1,ink(.3f*ca).worn(Ease.smooth(cu,.5f,1),.2f),white(.9f*ca,1.5f).worn(Ease.smooth(cu,.5f,1),.2f).seed(seed+8));
                }
            }
            // lines of air run in to it as it lands, from about them
            if(age<.1f){
                float la=Ease.smooth(age,0,.01f)*(1-age/.1f);
                for(int j=0;j<(heavy?6:3);j++){
                    Vec3d d=go.multiply(-1).add(side.multiply((Ease.hash(seed+j*7)-.5)*2.4)).add(0,(Ease.hash(seed+j*11)-.45)*1.6,0).normalize();
                    double far=(.5+.8*Ease.hash(seed+j*13))*(1-.5*age/.1f);
                    m.stretch(p.add(d.multiply(far+.45)),p.add(d.multiply(far*.25+.1)),.026,j%2==0?Shape.STREAK:Shape.STREAK_B,white(.6f*la,1.3f).seed(seed+j*3));
                }
            }
            return;
        }
        // its blood, flung on along it off their face, falling; a heavy one's splashed on them too
        if(heavy){float bl=age/.35f;if(bl<1)m.sprite(on.add(go.multiply(.04)),.16,Ease.hash(seed+31)*6.3,Book.SPLATTER,bl,Paint.matte(Palette.BLOOD,.9f*(1-Ease.smooth(bl,.7f,1))).seed(seed+31));}
        for(int j=0;j<(heavy?7:2);j++){
            int sd=seed+j*19+33;float last=.28f+.2f*(float)Ease.hash(sd);if(age>=last)continue;
            Vec3d d=go.multiply(.7).add(side.multiply((Ease.hash(sd+1)-.5)*1.6)).add(0,.2+.6*Ease.hash(sd+2),0).normalize();
            blood(m,on.add(go.multiply(.06)),d.multiply((heavy?2.4:1.8)+1.8*Ease.hash(sd+3)),feet,age,last,.016+.01*Ease.hash(sd+4),sd);
        }
    }
    /** A drop of blood thrown from {@code from} at {@code velocity}, {@code since} seconds on, gone by {@code last}, {@code half} thick (matte; falling, on the ground at {@code floor}). */
    static void blood(FxTex.Mesh m,Vec3d from,Vec3d velocity,double floor,float since,float last,double half,int seed){
        double[] q=FxToss.over(from,velocity,1.5,GRAVITY,floor+.03,.1,.8).at(since);
        Vec3d pos=new Vec3d(q[0],q[1],q[2]),vel=new Vec3d(q[3],q[4],q[5]);double vl=vel.length();
        if(vl<1e-3)return;Vec3d dir=vel.multiply(1/vl);
        m.stretch(pos.subtract(dir.multiply(Math.min(.12,vl*.022))),pos,half,Shape.DROP,Paint.matte(Palette.BLOOD,.92f*(1-Ease.smooth(since/last,.75f,1))).seed(seed));
    }
    /**
     * A body's fists in the rush ({@code u} seconds into it, {@code size} and {@code alpha} of the body's): the one
     * striking now and the two before it, each trailing a smear from where it was drawn back to the fist, worn away from
     * its tail once it lands (StoneRushFx.fists': every fist lands on them, and bursts there: {@link #rush}), the body's
     * with a streak shot on ahead. (2.216.0, the clip's) Pale lavender light, a thin white core along it (before, sky
     * light; then lavender inked and matte, which drew a dark smudge after each fist); from beside its user (⑥,
     * {@code across}) wider and shot on with the fist as it flies on past its arm's reach to them, out of the frame: the
     * clip's long smears thrown across it.
     */
    private static void fists(FxTex.Mesh m,Beat b,StandPresence.Body body,float u,int seed,float size,float alpha,boolean main,boolean across,Vec3d aim){
        if(u<=0||alpha<=0)return;
        float end=StoneBeatdown.DRAW-StoneBeatdown.FISTS_FROM,arms=StoneRush.ARMS,half=StoneRush.HALF;
        double sz=DiamondRushFx.SIZE*size*arms*body.scale();
        int now=(int)Math.floor(u/half);
        Vec3d w=way(body.yaw());
        for(int k=Math.max(0,now-2);k<=now;k++){
            float begins=k*half,impact=DiamondRushHits.impact(k,seed),lands=begins+impact*half;if(begins>=end)break;
            Vec3d[] f=StoneRushFx.fist(body,k,seed,arms);Vec3d from=f[0],stop=f[1];
            // ((2.218.0) {@code aim}: on into it, each its own spot on it)
            if(aim!=null){int sa=seed+k*29;stop=aim.add((Ease.hash(sa)-.5)*.18,(Ease.hash(sa+1)-.5)*.14,(Ease.hash(sa+2)-.5)*.18);}
            Vec3d along=stop.subtract(from);
            if(along.lengthSquared()<1e-4)continue;
            float struck=Math.min(u,Math.min(lands,end)),strike=(struck-begins)/half;
            float landed=lands<=end?u-lands:u-end;
            float a=alpha*Ease.smooth(strike/impact,.05f,.3f),wear=Ease.smooth(landed,-.01f,across?.1f:thin?.06f:.07f);
            if(a>0&&wear<1&&m.light()){
                Vec3d head=from.lerp(across?stop.add(along.multiply(SMEAR_ON)):stop,DiamondRushHits.out(strike,impact)),tail=from.add(along.multiply(across?-.1:.12));
                if(head.subtract(tail).lengthSquared()>1e-4){
                    // ((2.217.0) ⑥: lavender, its white core thin (before, white over its user's face); ⑤ through the
                    // fence: (2.218.0, the user: "러쉬 이펙트를 엄청 강하고") from close behind it wide and strong,
                    // lavender, a thin white core (2.217.0's faint ones, through the long lens, hardly showed)
                    double h=(main?.26:.22)*sz*(across?SMEAR_WIDE:thin?FENCED_SMEAR_WIDE:1);int sd=seed+k*7;
                    float la=main?(across?.72f:thin?.68f:.5f):(across?.42f:thin?.32f:.32f),wa=main?(across?.2f:thin?.26f:.45f):(across?.08f:thin?.06f:.28f);
                    m.stretch(tail,head,h,Shape.SMEAR,lavender(la*a).worn(wear,.25f).seed(sd));
                    if(wa>0)m.stretch(tail,head,h*(across?.16:.3),Shape.SMEAR_B,white(wa*a,1.1f).worn(wear,.25f).seed(sd+1));
                }
            }
            if(!main||lands>end||landed<0||landed>=DiamondRushFx.FIST)continue;
            float life=landed/DiamondRushFx.FIST,la=alpha*Ease.smooth(landed,0,.012f);
            Vec3d q=stop.add(w.multiply(.1+.9*sz*Ease.out(life,0,1)));
            m.stretch(q,q.add(w.multiply((across?.9:.45)*sz)),.04*sz,k%3==0?Shape.STREAK_B:Shape.STREAK,white(.55f*la*(1-life),1.2f).seed(seed+k*13+3));
        }
    }
    /** (2.216.0) From beside its user (⑥): how far on past its arm's reach its smear is shot (of its flight), and how much wider it is ((2.217.0, the user: "너무 짜리게 때림 영상처럼 타격감이 크게") past the lens and as wide as the clip's: before, 2.2 and 1.8). */
    static final double SMEAR_ON=3.4,SMEAR_WIDE=3.4;
    /** (2.218.0) Through the fence (⑤) from close behind it: how much wider its smears are (of its rush's own; 2.217.0's .8). */
    static final double FENCED_SMEAR_WIDE=1.3;
    /** (2.216.0) Pale lavender light (its arms blurred by their speed, the clip's). */
    static Paint lavender(float alpha){return Paint.light(Palette.WHITE,alpha,.95f).tint(LAVENDER);}
    static final int LAVENDER=0xc9bfff;
    // ───────────────────────────── ⑤′ (2.213.0) the rush from right in front of their face ─────────────────────────────

    /**
     * (2.213.0) Its flurry from right in front of their face (StoneFlurry): each fist's arm behind it back out past the
     * frame's edge it came from (the clip's blue arm, stitched with its thread: {@link #arms}), white air along its flight,
     * a small flash where it leaves; each one's burst on their face as it lands ({@link #blows}); a pale glow behind their
     * head, flaring with a heavy fist ({@link #halo}).
     */
    static void flurry(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t;
        // its arms, unless they are on the screen already (drawn before the effect layer: solid, not light)
        if(m.light()||!armsUnder)arms(m,s);
        halo(m,s);
        if(m.light())for(var f:StoneFlurry.seen(b,t,delta)){
            int sd=b.seed()+f.k()*131;
            // fired: a small flash where it leaves (no ring of air: so near the lens it would be a ring across the frame)
            float fired=t-(StoneFlurry.lands(b,f.k())-StoneFlurry.thrust(f.k()));
            if(fired>=0&&fired<.07f){float k=1-fired/.07f;m.sprite(f.at(.06f),.045+.05*(1-k),fired*20,Shape.FLARE,white(.5f*k*k,1.4f).seed(sd+3));}
            // white air along its flight behind it (the clip's pale streaks), gone as it lands; (2.216.0) its arm blurred
            // by its speed round it, wide and faint
            if(f.in()>.15f&&f.in()<1){
                Vec3d head=f.at(f.in()),tail=f.at(Math.max(0,f.in()-.5f));
                m.stretch(tail,head,AIR_HALF*f.size()/StoneFlurry.SIZE,Shape.STREAK,white(.32f*f.alpha(),1.2f).seed(sd+7));
                m.stretch(f.at(Math.max(0,f.in()-.8f)),head,ARM_HALF*f.size()*BLUR_WIDE,Shape.SMEAR,white(.2f*f.alpha(),1.05f).seed(sd+9));
            }
        }
        blows(m,s);
    }
    /** How strongly a flurry fist's white air shows, and its half width at the fist's full size (blocks); (2.216.0) how much wider than its arm the blur round it is. */
    static final double AIR_HALF=.034,BLUR_WIDE=2.2;
    /**
     * (2.213.0) The flurry's arms: from where each fist was shot out of the frame's edge to the fist, the clip's blue arm
     * (cel-shaded in three tones, lit from above, its ink round it, stitched along with its thread; the matte pass), a
     * heavy one's streak of sky light down it (the light pass), worn from its tail once it has landed; the far ones first
     * (they are drawn without depth of their own: the near over them).
     */
    static void arms(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t;
        var fists=new ArrayList<>(StoneFlurry.seen(b,t,delta));
        Vec3d eye=m.camera();
        fists.sort((x,y)->Double.compare(y.at(Math.min(1,y.in())).squaredDistanceTo(eye),x.at(Math.min(1,x.in())).squaredDistanceTo(eye)));
        for(var f:fists){
            int sd=b.seed()+f.k()*131;float in=Math.min(1,f.in());
            float since=t-StoneFlurry.lands(b,f.k());
            float wear=Ease.smooth(since,-.005f,StoneFlurry.SEEN*.55f),a=f.alpha()*(1-wear);
            if(a<=.01f||in<=ARM_SHOWS)continue;
            // from out past the frame's edge (on back along its line toward the lens, no nearer than ARM_NEAR) to the fist
            Vec3d head=f.at(in),tail=armTail(eye,f);
            Vec3d d=head.subtract(tail),side=d.crossProduct(eye.subtract(tail.add(head).multiply(.5)));
            if(d.lengthSquared()<=1e-4||side.lengthSquared()<=1e-10)continue;
            // lit from above: its lit half (the shape's +v) up
            side=side.normalize();if(side.y<0)side=side.multiply(-1);
            // as wide as its fist's forearm all along (the frame's perspective widens it toward the lens)
            double w=ARM_HALF*f.size();
            m.stretch(tail,head,side,w,ARM_SHAPE,Paint.matte(Palette.STONE_ARM,ARM_SHOWN*a).worn(wear,.3f).seed(sd+5));
            if(f.heavy())m.stretch(tail,head,side,w*.3,Shape.STREAK,sky(.24f*a,1.4f).worn(wear,.3f).seed(sd+1));
        }
    }
    /** The flurry's arms' shape (the LIMB, stitched with its thread). */
    static final Shape ARM_SHAPE=Shape.LIMB_STITCH;
    /**
     * How far along its flight a flurry fist is before its arm is drawn, and how strongly it shows; its stroke's half width
     * (blocks, of its fist's size: the arm in the LIMB shape fills .58 of it all along, a little narrower than the forearm
     * of a fist its full size: the frame full of them, their face between); how near the lens its far end may come (blocks) and how far back along its line it reaches past where the
     * fist was shot (of its flight: out past the frame's edge). Its colours are its own blue's (FxTex.Palette.STONE_ARM).
     */
    static final float ARM_SHOWS=.02f,ARM_SHOWN=.96f;
    static final double ARM_HALF=.105,ARM_NEAR=.13,ARM_BACK=.6;
    /** Where a flurry fist's arm comes in from: back along its line from where it was shot (toward the lens, out past the frame's edge) as far as ARM_BACK of its flight, but no nearer the lens than ARM_NEAR blocks. */
    static Vec3d armTail(Vec3d eye,StoneFlurry.Fist f){
        Vec3d from=f.from(),back=from.subtract(f.to());
        double lo=0,hi=ARM_BACK;
        if(from.add(back.multiply(hi)).distanceTo(eye)<ARM_NEAR){
            if(from.distanceTo(eye)<=ARM_NEAR)return from;
            for(int i=0;i<12;i++){double mid=(lo+hi)/2;if(from.add(back.multiply(mid)).distanceTo(eye)<ARM_NEAR)hi=mid;else lo=mid;}
            hi=lo;
        }
        return from.add(back.multiply(hi));
    }
    /**
     * (2.213.0) Each flurry fist's burst on their face as it lands (Stone Free's rush's, {@link #burst}: smaller than from
     * outside, their face is near the lens; the last the biggest), thrown on into their face from the lens; a heavy one's
     * sparks flung out round it across the frame.
     */
    static void blows(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t;
        for(var w:StoneFlurry.blows(b,t,40)){
            float age=t-w.at();if(age>=POV_BLOOD)break;if(age<0)continue;
            boolean last=w.k()>=StoneFlurry.BUTTON;float lives=POV_LIVES[last?2:w.heavy()?1:0];
            int seed=b.seed()+w.k()*131+7;
            // (2.217.0) where its fist met their face as it was drawn as it landed (snapped by the fists, as the fists are:
            // StoneFlurry.seen; before, where it was held)
            Body v=StoneBeatdown.victim(b,w.at(),true);float facing=StoneBeatdown.facing(b,w.at());
            Vec3d on=StoneFlurry.hit(b,v,facing,w.k()),p=near(on,.05);
            Vec3d go=on.subtract(eye);if(go.lengthSquared()<1e-6)continue;go=go.normalize();
            double size=RUSH_BLOW*(w.heavy()?POV_HEAVY_BLOW:POV_BLOW)*(.85+.3*Ease.hash(seed+5))*(last?POV_LAST:1);
            if(age<lives)burst(m,new DiamondRushFx.Hit(p,size,age,age/lives,go,false,v.feet().y,seed,w.k(),w.heavy()));
            // (2.216.0) its blood, flung off their face across the frame (a heavy one more, splashed on them; matte)
            if(!m.light()){
                Vec3d side=right(go),upv=up(go,side);
                if(w.heavy()){float bl=age/.3f;if(bl<1)m.sprite(on.subtract(go.multiply(.02)),last?.2:.13,Ease.hash(seed+31)*6.3,Book.SPLATTER,bl,Paint.matte(Palette.BLOOD,.9f*(1-Ease.smooth(bl,.7f,1))).seed(seed+31));}
                for(int j=0;j<(last?10:w.heavy()?6:2);j++){
                    int sd=seed+j*19+33;float life=.3f+.2f*(float)Ease.hash(sd);if(age>=life)continue;
                    double az=Ease.hash(sd+2)*Math.PI*2;
                    Vec3d d=side.multiply(Math.cos(az)).add(upv.multiply(Math.sin(az)*.8+.25)).subtract(go.multiply(.35*Ease.hash(sd+5))).normalize();
                    blood(m,on.subtract(go.multiply(.03)),d.multiply(1.1+1.4*Ease.hash(sd+3)),v.feet().y,age,life,.014+.012*Ease.hash(sd+4),sd);
                }
            }
            if(!m.light()||age>=lives+.3f)continue;
            // sparks flung out round it (and a little back toward the lens), across the frame; (2.218.0) a few off every
            // other fist too, quicker
            Vec3d side=right(go),upv=up(go,side);float on0=Ease.smooth(age,0,.01f);
            for(int j=0;j<(last?POV_LAST_SPARKS:w.heavy()?POV_SPARKS:POV_PLAIN_SPARKS);j++){
                int sd=seed+j*17;float life=w.heavy()?.28f+.2f*(float)Ease.hash(sd+1):.12f+.08f*(float)Ease.hash(sd+1);if(age>=life)continue;
                double az=Ease.hash(sd+2)*Math.PI*2;
                Vec3d d=side.multiply(Math.cos(az)).add(upv.multiply(Math.sin(az))).subtract(go.multiply(.3+.3*Ease.hash(sd+3))).normalize();
                StonePunchFx.spark(m,FxToss.over(on.subtract(go.multiply(.04)),d.multiply(1.3+1.6*Ease.hash(sd+4)),3.0,GRAVITY,v.feet().y,.36,.6),age,life,WHITE,on0,sd,.022);
            }
        }
    }
    /**
     * (2.213.0) A flurry fist's burst on their face. (2.217.0, the user's notes on the clip's B: "닿는 순간 흰 번쩍임과 짧은
     * 파란 사선, 작은 검붉은 파편, 같은 크기의 흰 원은 줄여") A white flash the moment it lands, gone in a frame or two, each
     * its own size; short blue strokes on the slant thrown off it; a heavy one's burst, inked, its own size (before, a white
     * burst on every fist, a ring and a ring of lines on a heavy one: the same white circles over and over).
     */
    static void burst(FxTex.Mesh m,DiamondRushFx.Hit h){
        float a=h.alpha();if(a<=0||h.u()>=1)return;
        Vec3d go=h.way(),side=right(go),upv=up(go,side);
        double turn=Ease.hash(h.seed())*Math.PI*2;
        float life=h.u(),kick=a*(1-life)*(1-life),flash=a*(1-Ease.smooth(life,0,.35f));
        m.sprite(h.at(),h.size()*(.55+.5*Ease.hash(h.seed()+3)),turn*.3,Shape.FLARE,white(flash,1.5f).seed(h.seed()+1));
        // ((2.218.0, the user: "얼굴 연타도 똑같이 타격감이 부족해 얘는 러쉬와 타격감 이펙트를 더욱 강하고 격정적으로")
        // every fist's own burst now, inked sky blue round a white heart, each its own size and turn, gone in a blink
        // (POV_BURST of its life: their face seen between them); more strokes thrown off it, longer, white among them)
        if(!h.heavy()&&life<POV_BURST){
            float bu=life/POV_BURST,ba=a*(float)Math.pow(1-bu,.7);double bh=h.size()*(.6+.35*Ease.hash(h.seed()+9));
            m.sprite(h.at(),bh,turn,Book.BURST,bu,Paint.ink(Palette.INK,.5f*ba).seed(h.seed()));
            m.sprite(h.at(),bh,turn,Book.BURST,bu,sky(.85f*ba,1.2f).seed(h.seed()));
            m.sprite(h.at(),bh*.5,turn+1.1,Book.BURST,bu,white(.8f*ba,1.4f).seed(h.seed()+4));
        }
        int n=h.heavy()?8:4;float out=Ease.out(life,0,1);
        for(int j=0;j<n;j++){
            int sd=h.seed()+j*23+5;
            double az=turn+j*(Math.PI*2/n)+.6*(Ease.hash(sd)-.5);
            Vec3d d=side.multiply(Math.cos(az)).add(upv.multiply(Math.sin(az)));
            double r0=h.size()*(.22+.15*Ease.hash(sd+1)),len=h.size()*(.45+.45*Ease.hash(sd+2));
            Vec3d p0=h.at().add(d.multiply(r0+len*.7*out));
            m.stretch(p0,p0.add(d.multiply(len*(1-.5*out))),h.size()*.07,Shape.STREAK,(j%3==2?white(a*(1-life),1.5f):sky(a*(1-life),1.35f)).seed(sd));
        }
        if(!h.heavy())return;
        // (2.218.0) a ring of lines thrown out round a heavy one
        m.sprite(h.at(),h.size()*(.9+1.1*out),turn*.7,Shape.RING_LINES,white(.85f*a*(1-life),1.35f).worn(Ease.smooth(life,.3f,.9f),.2f).seed(h.seed()+13));
        double half=h.size()/.81*(.85+.4*Ease.hash(h.seed()+7));
        m.sprite(h.at(),half,turn,Book.BURST,life,Paint.ink(Palette.INK,.6f*a).seed(h.seed()));
        m.sprite(h.at(),half,turn,Book.BURST,life,white(.9f*a,1.05f).seed(h.seed()));
        m.sprite(h.at(),h.size()*.5,turn*1.3,Shape.FLARE_B,white(kick,1.8f).seed(h.seed()+11));
    }
    /** How big a fist's burst on them is from outside (blocks: Stone Free's rush's). */
    static final double RUSH_BLOW=.42;
    /**
     * How big the flurry's bursts are (of its rush's from outside: a plain one small, their face seen through the flurry;
     * a heavy one's), the last's (of a heavy one's); how long a plain one's, a heavy one's and the last's last (seconds:
     * sixty a second, the rush's own would be a cloud over their face); how many sparks a heavy one flings, and the last.
     */
    static final double POV_BLOW=.38,POV_HEAVY_BLOW=.78,POV_LAST=1.6;
    static final float[] POV_LIVES={.14f,.22f,.28f};
    /** (2.218.0) For how much of a plain flurry fist's life its burst is seen. */
    static final float POV_BURST=.6f;
    /** (2.216.0) How long the flurry's blood is seen after its fist lands at the most (seconds). */
    static final float POV_BLOOD=.5f;
    static final int POV_SPARKS=10,POV_LAST_SPARKS=18,POV_PLAIN_SPARKS=3;
    /** (2.213.0) A pale glow behind their head (rimming it against the red), flickering with the fists, flaring with a heavy one. */
    static void halo(FxTex.Mesh m,Shown s){
        if(!m.light())return;
        var b=s.b;float t=s.t;
        float in=Ease.smooth(t,StoneBeatdown.POV_FROM,StoneBeatdown.POV_FROM+.08f);if(in<=.003f)return;
        Vec3d back=StoneBeatdown.onBody(s.v,s.facing,0,StoneFlurry.FACE+.04,-.4);
        float heavy=0;
        for(var x:StoneFlurry.felt(b,t))if(x.heavy())heavy=Math.max(heavy,FxLib.kick(t,x.at(),.08f)*(x.k()>=StoneFlurry.BUTTON?1.3f:1));
        float pulse=.85f+.15f*(float)Math.sin(t*41);
        // ((2.216.0) warm against the red, not sky blue)
        m.sprite(back,.8*pulse,t*.6,Shape.GLOW,white(.22f*in,1.05f).tint(0xffd6cc).seed(b.seed()+899));
        m.sprite(back,.55+.2*heavy,-t*.9,Shape.GLOW,white((.14f+.4f*heavy)*in,1.25f).seed(b.seed()+901));
    }
    /**
     * (2.213.0) What of it is solid and drawn like the effects, on the screen before the effect layer: its flurry's arms
     * from right in front of their face (in the layer their blue over the red would be taken for light added, and bloom
     * and linger). Tested against the scene's depth (their fists' far ends sink into the face they strike), not written to it.
     */
    static void under(org.joml.Matrix4f matrix,Vec3d camera,double ticks){
        armsUnder=false;
        if(!pov)return;
        List<Shown> rushing=new ArrayList<>();
        for(var s:FRAME)if(s.b.scene()&&s.v!=null&&StoneBeatdown.pov(s.b,s.t))rushing.add(s);
        if(rushing.isEmpty())return;
        var m=FxTex.begin(matrix,camera,false,ticks);if(m==null)return;
        for(var s:rushing)arms(m,s);
        com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();com.mojang.blaze3d.systems.RenderSystem.depthMask(false);com.mojang.blaze3d.systems.RenderSystem.disableCull();
        FxTex.end(m,false,1,0);
        com.mojang.blaze3d.systems.RenderSystem.depthMask(true);com.mojang.blaze3d.systems.RenderSystem.enableCull();
        armsUnder=true;
    }

    // ───────────────────────────── ⑦ the last blow ─────────────────────────────

    /** Where its last blow lands (their chest as they stand held on it), and the way it throws them (up their flight). */
    static Vec3d lastPoint(Beat b){
        Body v=StoneBeatdown.victim(b,StoneBeatdown.FINAL,false);
        return StoneBeatdown.chest(b,v,StoneBeatdown.FINAL).subtract(b.f.multiply(.24));
    }
    static Vec3d thrownWay(Beat b){
        Vec3d d=StoneBeatdown.apex(b).subtract(b.hold);
        return d.lengthSquared()<1e-4?b.f:d.normalize().add(b.f).normalize();
    }
    /**
     * Its last blow: a big burst (inked pale) and a white one in it, a flash held through its hit-stop, lines of speed, a
     * white crescent bowed out along their way, rings of shock, a cone of air blasted on up their way with streaks, sparks.
     */
    private static void last(MinecraftClient mc,FxTex.Mesh m,Shown s){
        var b=s.b;float since=s.t-StoneBeatdown.FINAL;if(since<0||since>=1.2f)return;
        // (2.217.0, the user's notes: "D: 발 근처의 큰 흰 폭발은 빼") none of it in ⑥ (they are not in it, and no flash on
        // its user's face), and on this client's cutscene camera no big burst: its crescent of air and the air blasted on
        boolean own=StoneBeatdown.onCamera()==b;
        if(own&&StoneBeatdown.sideShot(b,s.t))return;
        Vec3d at=lastPoint(b),p=near(at,.35),go=thrownWay(b),side=right(go),upv=up(go,side);
        int seed=b.seed()+401;double G=StonePunchFx.G,SIZE=StonePunchFx.SIZE*1.25;
        float on=Ease.smooth(since,0,.012f);double turn=Ease.hash(seed)*Math.PI*2;
        float life=since/.5f;
        if(life<1&&!own){
            float gone=1-Ease.smooth(since,.44f,.5f);
            m.sprite(p,LAST_HALF,turn,Book.BURST,life,pale(.9f*on*gone).seed(seed));
            m.sprite(p,LAST_HALF,turn,Book.BURST,life,sky(.95f*on*gone,1.25f).seed(seed));
        }
        float inner=(since-.03f)/.38f;
        if(inner>=0&&inner<1&&!own)m.sprite(p.add(go.multiply(.2)),LAST_HALF*.58,turn+1.3,Book.BURST,inner,white(.85f*on,1.3f).seed(seed+1));
        float vi=(since-.06f)/.34f;
        if(vi>=0&&vi<1&&!own)m.sprite(p,LAST_HALF*.8,turn+2.1,Book.BURST,vi,violet(.5f*on*(1-vi),1.2f).seed(seed+2));
        float k=FxLib.kick(StoneBeatdown.held(since,0,StoneBeatdown.FINAL_STOP),0,.09f);
        if(k>.01f&&!own){
            m.sprite(p,2.6*G,0,Shape.GLOW,sky(.6f*k,1.35f));
            m.sprite(p,1.8*G,turn*.3,Shape.FLARE,white(k,1.9f).seed(seed+3));
            m.sprite(p,1.2*G,turn*.3+.78,Shape.FLARE_B,white(k,2f).seed(seed+4));
        }
        if(!own)m.sprite(p,3.6*G,turn*.7,Shape.RING_LINES,sky(.8f*FxLib.kick(since,0,.12f),1.3f).worn(Ease.smooth(since,.04f,.22f),.2f).seed(seed+5));
        float cu=since/.3f;
        if(cu<1){
            double r=.35+1.7*Ease.out(cu,0,.8f),w=.5*(1-.6*cu);float a=on*(1-Ease.smooth(cu,.45f,1));
            crescent(m,at.add(go.multiply(.15)),go,r,w,1.2,ink(.35f*a).worn(Ease.smooth(cu,.5f,1),.2f),white(.95f*a,1.7f).worn(Ease.smooth(cu,.5f,1),.2f).seed(seed+6));
        }
        if(since<.26f&&!own){
            double r=(.3+1.6*SIZE*Ease.out(since,0,.18f))/RING_FRONT;Vec3d c=at.add(go.multiply(.2));
            float w=Ease.smooth(since,.06f,.26f);
            m.plane(c,side.multiply(r),upv.multiply(r),Shape.RING,ink(.45f*on).worn(w,.18f).seed(seed+7));
            m.plane(c,side.multiply(r),upv.multiply(r),Shape.RING,sky(.95f*on,1.25f).worn(w,.18f).seed(seed+7));
        }
        if(since<.32f&&!own){
            double r1=.4+1.5*SIZE*Ease.out(since,0,.22f),r0=r1*.76;
            FxMeshes.ring(m,at.add(go.multiply(.3)),side,upv,r0,r1,since*7f,4,.5f*on*(1-Ease.smooth(since,.14f,.32f)),flow(1f).worn(Ease.smooth(since,.08f,.3f),.2f).seed(seed+8),64);
        }
        float u2=(since-.07f)/.3f;
        if(u2>=0&&u2<1&&!own){
            double R=(.3+1.1*SIZE*Ease.out(u2,0,.8f))/RING_B_FRONT;
            m.plane(at.add(go.multiply(.5)),side.multiply(R),upv.multiply(R),Shape.RING_B,white(.65f*(1-u2),1.15f).worn(Ease.smooth(u2,.35f,1),.2f).seed(seed+9));
        }
        // the air blasted on up their way
        float ba=on*(1-Ease.smooth(since,.1f,.36f));
        if(ba>0){
            double length=5.5*Ease.out(since,0,.14f),l=Math.max(.05,length);float wear=Ease.smooth(since,.12f,.36f);
            Vec3d c=at.add(go.multiply(.4));
            FxMeshes.cone(m,c,go,l,.15,.15+l*.26,since*9f,.7f*ba,flow(1.15f).worn(wear,.2f).seed(seed+10),18,32);
            for(int j=0;j<10;j++){
                double ang=Ease.hash(j*5+seed+31)*Math.PI*2,spread=.06+.32*Ease.hash(j*7+seed+37);
                Vec3d d=go.add(side.multiply(Math.cos(ang)*spread)).add(upv.multiply(Math.sin(ang)*spread)).normalize();
                double reach=l*(.45+.55*Ease.hash(j*11+seed+41));
                m.stretch(c.add(d.multiply(.1+reach*.4)),c.add(d.multiply(.1+reach)),.065*SIZE,j%4==0?Shape.STREAK_B:Shape.STREAK,(j%3==0?white(.7f*ba,1.4f):sky(.7f*ba,1.3f)).worn(wear,.2f).seed(seed+j*3+11));
            }
        }
        double floor=FxSolids.groundY(mc.world,b.hold.add(0,.3,0))+.03;
        for(int j=0;j<LAST_SPARKS;j++){
            int sd=seed+j*17+61;float last=.45f+.4f*(float)Ease.hash(sd);if(since>=last)continue;
            double az=(Ease.hash(sd+3)-.5)*2.8,el=(Ease.hash(sd+5)-.35)*1.8;
            Vec3d d=go.multiply(Math.cos(el)*Math.cos(az)).add(side.multiply(Math.cos(el)*Math.sin(az))).add(upv.multiply(Math.sin(el))).normalize();
            StonePunchFx.spark(m,FxToss.over(at.add(go.multiply(.3)),d.multiply((3.5+5*Ease.hash(sd+7))*.6),3.0,17,floor,.36,.6),since,last,j%3==0?WHITE:j%3==1?SKY:VIOLET,on,sd,.07);
        }
    }
    /** Thrown up off it: a smear of light after them (inked round its edge), a glow on them and streaks of air past them, as they fly. */
    private static void flown(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t;float since=t-StoneBeatdown.FLIGHT;if(since<0||since>=.9f)return;
        float a=Ease.smooth(since,0,.05f)*(1-Ease.smooth(since,.4f,.9f));if(a<=.01f)return;
        Vec3d now=StoneBeatdown.chest(b,s.v,t),was=StoneBeatdown.chest(b,StoneBeatdown.victim(b,Math.max(StoneBeatdown.FLIGHT,t-.14f),false),Math.max(StoneBeatdown.FLIGHT,t-.14f));
        Vec3d d=now.subtract(was);double far=d.length();if(far<.15)return;
        Vec3d dir=d.multiply(1/far);int seed=b.seed()+501;
        Vec3d tail=now.subtract(dir.multiply(Math.min(3.2,far*2.2+.4)));
        m.stretch(tail,now,.55,Shape.SMEAR_B,ink(.3f*a).seed(seed));
        m.stretch(tail,now,.55,Shape.SMEAR_B,sky(.7f*a,1.15f).seed(seed));
        m.stretch(now.subtract(dir.multiply(Math.min(1.6,far*1.2+.2))),now,.25,Shape.SMEAR_B,white(.5f*a,1.4f).seed(seed+1));
        if(!m.light())return;
        Vec3d side=right(dir),upv=up(dir,side);
        for(int j=0;j<8;j++){
            float period=.14f+.08f*(float)Ease.hash(seed+j*7),u=((t+(float)Ease.hash(seed+j*11)*period)%period)/period;
            double ang=Ease.hash(seed+j*13)*Math.PI*2,rad=.45+.5*Ease.hash(seed+j*17);
            Vec3d o=now.add(side.multiply(Math.cos(ang)*rad)).add(upv.multiply(Math.sin(ang)*rad)).subtract(dir.multiply(.3+2.2*u));
            m.stretch(o.subtract(dir.multiply(.7)),o,.03,j%2==0?Shape.STREAK:Shape.STREAK_B,(j%3==0?white(.55f*a*(float)Math.sin(Math.PI*u),1.35f):sky(.55f*a*(float)Math.sin(Math.PI*u),1.25f)).seed(seed+j*3));
        }
    }

    // ───────────────────────────── ⑧ its threads ─────────────────────────────

    /**
     * Its threads: a smear and a glint at each one's end as it flies, a flash and a ring as it catches them, a line of light
     * along it with glints running out along it to them, a whirl of light round them closing in as they are bound, glints
     * going round the coils, a snap of light along each as they are yanked down.
     */
    private static void threads(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t;
        if(t<StoneBeatdownRender.leaves(0)||t>=StoneBeatdown.SLAM+.3f)return;
        Vec3d hand=StoneBeatdownRender.hand(b,t);int seed=b.seed()+601;
        float back=StoneBeatdownRender.home(t),yank=FxLib.kick(t,StoneBeatdown.YANK,.12f);
        // the whirl closing in round them as they are bound
        float bound=0;for(int i=0;i<StoneBeatdownRender.THREADS;i++)bound+=StoneBeatdownRender.wound(i,t)/StoneBeatdownRender.THREADS;
        // ((2.217.0, the user's notes on the clip's E: "사다리나 스프링처럼 보이지 않게") on this client's cutscene camera
        // no whirl round them)
        float whirl=StoneBeatdown.onCamera()==b?0:Ease.smooth(t,StoneBeatdownRender.reaches(0)-.02f,StoneBeatdownRender.reaches(0)+.08f)*(1-Ease.smooth(t,StoneBeatdown.YANK-.3f,StoneBeatdown.YANK+.05f));
        if(whirl>.01f){
            Vec3d lo=StoneBeatdown.onBody(s.v,s.facing,0,.3,0),hi=StoneBeatdown.onBody(s.v,s.facing,0,1.45,0);
            double r=.55+1.0*(1-bound);
            for(int j=0;j<2;j++)
                FxMeshes.helix(m,lo,hi,r*(j==0?1:.85),r*(j==0?.9:.75),1.6,(t*14f+j*Math.PI)*(((b.seed()>>4)&1)==0?1:-1),.14,t*8f+j*.4f,.5f*whirl*(j==0?1:.75f),(j==0?flow(1.35f):violetFlow(1.3f)).seed(seed+j*5),36);
        }
        for(int i=0;i<StoneBeatdownRender.THREADS;i++){
            if(t<StoneBeatdownRender.leaves(i))continue;
            float from=StoneBeatdownRender.from(b,i),fl=StoneBeatdownRender.flown(i,t);
            Vec3d to=StoneBeatdownRender.coil(b,i,0,t,s.v,s.facing,from);
            int sd=seed+i*37;
            if(fl<1){
                // its end as it flies
                Vec3d tip=StoneBeatdownRender.cord(b,i,1,t,hand,to),tail=StoneBeatdownRender.cord(b,i,.72f,t,hand,to);
                float a=Ease.smooth(t,StoneBeatdownRender.leaves(i),StoneBeatdownRender.leaves(i)+.04f);
                if(tip.distanceTo(tail)>.1){
                    m.stretch(tail,tip,.2,Shape.SMEAR,ink(.3f*a).seed(sd));
                    m.stretch(tail,tip,.2,Shape.SMEAR,sky(.8f*a,1.25f).seed(sd));
                    m.stretch(StoneBeatdownRender.cord(b,i,.88f,t,hand,to),tip,.09,Shape.SMEAR_B,white(.8f*a,1.6f).seed(sd+1));
                }
                m.sprite(tip,.5,t*4+i,Shape.GLOW,sky(.4f*a,1.2f));
                m.sprite(tip,.26,t*6+i,Shape.FLARE_B,white(.9f*a,1.7f).seed(sd+2));
                continue;
            }
            // caught: a flash where it catches them, a ring round them there
            float since=t-StoneBeatdownRender.reaches(i),k=FxLib.kick(since,0,.08f);
            if(since<.4f){
                Vec3d p=near(to,.2);
                if(k>.01f){m.sprite(p,.75,Ease.hash(sd)*6.3,Shape.FLARE,white(k,1.8f).seed(sd+3));m.sprite(p,1,0,Shape.GLOW,sky(.45f*k,1.25f));}
                float ru=StoneBeatdown.onCamera()==b?1:since/.3f;
                if(ru<1){
                    Vec3d c=StoneBeatdown.onBody(s.v,s.facing,0,(StoneBeatdownRender.BANDS[i][0]+StoneBeatdownRender.BANDS[i][1])/2,0);
                    double R=(.3+1.3*Ease.out(ru,0,.7f))/RING_B_FRONT;
                    m.plane(c,new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_B,sky(.7f*(1-ru),1.2f).worn(Ease.smooth(ru,.3f,1),.2f).seed(sd+4));
                }
            }
            if(!m.light()||back>=1)continue;
            // a line of light along it, brighter as it catches them and as it is wrenched
            int N=12;Vec3d[] lo=new Vec3d[N],hi=new Vec3d[N];
            float glow=(.28f+.5f*k+.7f*yank)*(1-back);
            double w=.045+.035*yank;
            for(int q=0;q<N;q++){
                float u=q/(float)(N-1);
                Vec3d c=StoneBeatdownRender.cord(b,i,u,t,hand,to),n=StoneBeatdownRender.cord(b,i,Math.min(1,u+.04f),t,hand,to).subtract(StoneBeatdownRender.cord(b,i,Math.max(0,u-.04f),t,hand,to));
                Vec3d x=across(c,n.lengthSquared()<1e-8?b.f:n);
                lo[q]=c.subtract(x.multiply(w));hi[q]=c.add(x.multiply(w));
            }
            m.strip(lo,hi,N,Shape.STREAK,sky(Math.min(1,glow),1.3f+.4f*yank).seed(sd+5));
            // glints running out along it to them (home along it once they are slammed in)
            for(int g=0;g<4;g++){
                float period=.32f+.12f*(float)Ease.hash(sd+g*7),u=((t+(float)Ease.hash(sd+g*11)*period)%period)/period;
                float at=.08f+.84f*u;
                Vec3d q=StoneBeatdownRender.cord(b,i,at,t,hand,to),n=StoneBeatdownRender.cord(b,i,Math.min(1,at+.06f),t,hand,to).subtract(q);
                if(n.lengthSquared()<1e-8)continue;
                float al=(.7f+.6f*yank)*(float)Math.sin(Math.PI*u)*(1-back);
                m.stretch(q,q.add(n.normalize().multiply(.3)),.03,Shape.SPARK,(g%2==0?white(al,1.5f):sky(al,1.4f)).seed(sd+g*3+6));
            }
            // the snap as they are yanked: a streak of white from them to the hand
            float su=(t-StoneBeatdown.YANK)/.16f;
            if(su>=0&&su<1){
                Vec3d q=StoneBeatdownRender.cord(b,i,1-su,t,hand,to),q2=StoneBeatdownRender.cord(b,i,Math.min(1,1-su+.18f),t,hand,to);
                m.stretch(q2,q,.1,Shape.STREAK_B,white((1-su*su),1.75f).seed(sd+9));
            }
            // glints going round its coil
            float wnd=StoneBeatdownRender.wound(i,t);
            if(wnd>.05f&&t<StoneBeatdown.SLAM){
                for(int g=0;g<3;g++){
                    float period=.45f+.2f*(float)Ease.hash(sd+g*13),u=((t+(float)Ease.hash(sd+g*17)*period)%period)/period;
                    float at=wnd*u;
                    Vec3d q=StoneBeatdownRender.coil(b,i,at,t,s.v,s.facing,from);
                    float al=.8f*(float)Math.sin(Math.PI*u);
                    m.sprite(near(q,.08),.1,t*5+g,Shape.FLARE_B,(g%2==0?white(al,1.6f):sky(al,1.45f)).seed(sd+g*5+11));
                }
            }
        }
    }

    // ───────────────────────────── ⑨ slammed in, sewn ─────────────────────────────

    /** Where they are slammed in (on the face of what they hit, at their back), and two ways along that face. */
    static Vec3d slamPoint(Beat b,Body v,float facing){
        Vec3d mid=StoneBeatdown.onBody(v,facing,0,b.wall()?1.05:StoneBeatdown.MIDDLE,0);
        Vec3d o=StoneBeatdownRender.surface(b),n=StoneBeatdownRender.out(b);
        return mid.subtract(n.multiply(mid.subtract(o).dotProduct(n)));
    }
    static Vec3d[] along(Beat b){
        Vec3d n=StoneBeatdownRender.out(b);
        if(b.wall())return new Vec3d[]{new Vec3d(-n.z,0,n.x).normalize(),new Vec3d(0,1,0)};
        return new Vec3d[]{b.f,b.r};
    }
    /**
     * Slammed in: a burst before them (inked pale) and a white one in it, a flash, lines of speed, rings run out over what
     * they hit (one sharp, a ring of flowing light, a white one after, a soft one far out), bits of it and dust thrown
     * out of it, the coils springing off them in loose ends of light, sparks.
     */
    private static void slam(MinecraftClient mc,FxTex.Mesh m,Shown s){
        var b=s.b;float since=s.t-StoneBeatdown.SLAM;if(since<0||since>=1.6f)return;
        if(StoneBeatdown.gateOn(b,s.t)){gateSlam(m,b,since);return;}
        Body v=StoneBeatdown.victim(b,Math.min(s.t,b.over()-.001f),false);float facing=StoneBeatdown.facing(b,Math.min(s.t,StoneBeatdown.END));
        Vec3d at=slamPoint(b,v,facing),n=StoneBeatdownRender.out(b);Vec3d[] e=along(b);
        int seed=b.seed()+701;double turn=Ease.hash(seed)*Math.PI*2;
        float on=Ease.smooth(since,0,.01f);
        Vec3d p=near(at.add(n.multiply(.45)),.3);
        float life=since/.48f;
        if(life<1){
            float gone=1-Ease.smooth(since,.42f,.48f);
            m.sprite(p,SLAM_HALF,turn,Book.BURST,life,pale(.85f*on*gone).seed(seed));
            m.sprite(p,SLAM_HALF,turn,Book.BURST,life,sky(.9f*on*gone,1.25f).seed(seed));
        }
        float inner=(since-.035f)/.34f;
        if(inner>=0&&inner<1)m.sprite(p,SLAM_HALF*.55,turn+1.3,Book.BURST,inner,white(.75f*on,1.3f).seed(seed+1));
        float k=FxLib.kick(since,0,.09f);
        if(k>.01f){
            m.sprite(p,3,0,Shape.GLOW,sky(.55f*k,1.35f));
            m.sprite(p,2.1,turn*.3,Shape.FLARE,white(k,1.9f).seed(seed+2));
            m.sprite(p,1.4,turn*.3+.78,Shape.FLARE_B,white(k,2f).seed(seed+3));
        }
        m.sprite(p,4.2,turn*.7,Shape.RING_LINES,sky(.7f*FxLib.kick(since,0,.12f),1.3f).worn(Ease.smooth(since,.04f,.22f),.2f).seed(seed+4));
        Vec3d face=at.add(n.multiply(.04));
        if(since<.4f){
            double R=(.4+3*Ease.out(since,0,.32f))/RING_FRONT;float w=Ease.smooth(since,.08f,.4f);
            m.plane(face,e[0].multiply(R),e[1].multiply(R),Shape.RING,ink(.5f*on).worn(w,.18f).seed(seed+5));
            m.plane(face,e[0].multiply(R),e[1].multiply(R),Shape.RING,sky(.95f*on,1.25f).worn(w,.18f).seed(seed+5));
        }
        if(since<.45f){
            double r1=.5+2.6*Ease.out(since,0,.34f),r0=r1*.72;
            FxMeshes.ring(m,face.add(n.multiply(.02)),e[0],e[1],r0,r1,since*7f,4,.55f*on*(1-Ease.smooth(since,.2f,.45f)),flow(1f).worn(Ease.smooth(since,.1f,.42f),.2f).seed(seed+6),72);
        }
        float u2=(since-.07f)/.35f;
        if(u2>=0&&u2<1){
            double R=(.4+2.8*Ease.out(u2,0,.8f))/RING_B_FRONT;
            m.plane(face.add(n.multiply(.03)),e[0].multiply(R),e[1].multiply(R),Shape.RING_B,white(.6f*(1-u2),1.15f).worn(Ease.smooth(u2,.35f,1),.2f).seed(seed+7));
        }
        float u3=since/.7f;
        if(u3<1){
            double S=(.8+3.8*Ease.out(u3,0,.6f))/RING_SOFT_FRONT;
            m.plane(face.add(n.multiply(.01)),e[0].multiply(S),e[1].multiply(S),Shape.RING_SOFT,sky(.5f*on*(1-u3)*(1-u3),1.15f).seed(seed+8));
        }
        // the coils springing off them: loose ends of light thrown out round them
        if(since<.55f){
            float a=on*(1-Ease.smooth(since,.22f,.55f)),wear=Ease.smooth(since,.25f,.55f);
            for(int j=0;j<ENDS;j++){
                double ang=(j+Ease.hash(seed+j*5)*.7)*Math.PI*2/ENDS;
                Vec3d d=e[0].multiply(Math.cos(ang)).add(e[1].multiply(Math.sin(ang))).add(n.multiply(.5+.6*Ease.hash(seed+j*7))).normalize();
                double len=(1.1+1.5*Ease.hash(seed+j*11))*Ease.out(since,0,.3f);
                Vec3d a0=at.add(n.multiply(.25)).add(d.multiply(.35)),b0=a0.add(d.multiply(len+.05));
                FxMeshes.helix(m,a0,b0,.04,.16+.12*Ease.hash(seed+j*13),1.3+1.1*Ease.hash(seed+j*17),Ease.hash(seed+j*19)*6.28+since*5,.06,since*6f+j*.3f,a,flow(1.45f).worn(wear,.2f).seed(seed+j*23),18);
            }
        }
        double floor=FxSolids.groundY(mc.world,at.add(n.multiply(.6)).add(0,.5,0))+.03;
        if(!m.light()){
            int tint=dust(mc);float flash=FxLib.kick(since,0,.16f);
            // dust blown out of it all round over its face, and drifting off it (2.212.0: fewer, smaller and gone sooner than
            // at first, which hid the wall round them through ⑨ and ⑩)
            for(int j=0;j<PUFFS;j++){
                int sd=seed+j*7+41;float last=.55f+.35f*(float)Ease.hash(sd),u=since/last;if(u>=1)continue;
                double ang=(j+Ease.hash(sd+1)*.6)*Math.PI*2/PUFFS,rr=.45+1.5*Ease.out(u,0,.55f)*(.7+.3*Ease.hash(sd+2));
                Vec3d c=at.add(e[0].multiply(Math.cos(ang)*rr)).add(e[1].multiply(Math.sin(ang)*rr)).add(n.multiply(.2+.45*Ease.out(u,0,.7f)));
                double half=(.2+.3*Ease.out(u,0,.6f))*(.8+.4*Ease.hash(sd+3));
                HeavyPunchFx.puff(m,c,half,.42f*Ease.smooth(u,0,.05f)*(1-Ease.smooth(u,.45f,1)),Math.min(1,u*1.15f),sd,tint,1+.5f*flash,Palette.DUST);
            }
            // bits of what they hit flung out of it
            for(int j=0;j<BITS;j++){
                float last=.7f+.45f*(float)Ease.hash(seed+j*3+101);if(since>=last)continue;
                Vec3d d=n.multiply(.6+.6*Ease.hash(seed+j*5+103)).add(e[0].multiply((Ease.hash(seed+j*7+105)-.5)*1.8)).add(e[1].multiply((Ease.hash(seed+j*9+107)-.5)*1.8)).normalize();
                double[] q=FxToss.over(at.add(n.multiply(.15)),d.multiply(2.5+4*Ease.hash(seed+j*11+109)),1.6,GRAVITY,floor,.3,.5).at(since);
                float a=1-Ease.smooth(since/last,.7f,1);
                m.sprite(new Vec3d(q[0],q[1],q[2]),.05+.06*Ease.hash(seed+j+111),since*9+j,Shape.SHARD,Paint.matte(Palette.DUST,.95f*a).seed(seed+j));
            }
        }
        for(int j=0;j<SLAM_SPARKS;j++){
            int sd=seed+j*13+81;float last=.45f+.4f*(float)Ease.hash(sd);if(since>=last)continue;
            Vec3d d=n.multiply(.5+.7*Ease.hash(sd+1)).add(e[0].multiply((Ease.hash(sd+2)-.5)*2.2)).add(e[1].multiply((Ease.hash(sd+3)-.5)*2.2)).normalize();
            StonePunchFx.spark(m,FxToss.over(at.add(n.multiply(.3)),d.multiply(3.5+4.5*Ease.hash(sd+4)),3.0,GRAVITY,floor,.36,.6),since,last,j%3==0?WHITE:SKY,on,sd,.065);
        }
    }
    /**
     * (2.217.0, the user's notes on the clip's G: "머리가 철창에 닿는 지점의 작은 밝은 초승달", "작은 파편만", "충돌 직후 큰
     * 이펙트가 사라지고 두 얼굴을 읽을 시간") On this client's cutscene camera, their face on the bars: a small bright
     * crescent hugging the top of their head where it meets them and a flash there for a frame or two, a few flakes of the
     * bars' paint and a few sparks thrown off them; nothing big (the camera and the bars shake once: StoneBeatdown, StoneCage).
     */
    private static void gateSlam(FxTex.Mesh m,Beat b,float since){
        if(since>=.6f)return;
        Vec3d at=StoneBeatdown.set(b,.02,StoneBeatdown.GATE_UP+.08,0);
        int seed=b.seed()+703;float on=Ease.smooth(since,0,.008f);
        float cu=since/.16f;
        if(cu<1){
            // (out past the top of their head from the first frame: before, from .2, hidden behind it at first)
            double r=.3+.2*Ease.out(cu,0,.8f),w=.09*(1-.5*cu);float a=on*(1-Ease.smooth(cu,.4f,1));
            crescent(m,at,new Vec3d(0,1,0).add(b.f.multiply(.35)),r,w,1.25,ink(.3f*a),white(.95f*a,1.7f).worn(Ease.smooth(cu,.5f,1),.2f).seed(seed));
        }
        float k=FxLib.kick(since,0,.05f);
        if(k>.01f)m.sprite(at.add(b.f.multiply(.1)),.4,Ease.hash(seed)*3,Shape.FLARE,white(.9f*k,1.8f).seed(seed+1));
        double floor=b.from.y+.03;
        if(!m.light())for(int j=0;j<GATE_BITS;j++){
            float last=.45f+.3f*(float)Ease.hash(seed+j*3+11);if(since>=last)continue;
            Vec3d d=b.f.multiply(.5+.5*Ease.hash(seed+j*5+13)).add(b.r.multiply((Ease.hash(seed+j*7+15)-.5)*2)).add(0,.3+.8*Ease.hash(seed+j*9+17),0).normalize();
            double[] q=FxToss.over(at.add(b.f.multiply(.05)),d.multiply(1.5+2*Ease.hash(seed+j*11+19)),1.6,GRAVITY,floor,.3,.5).at(since);
            m.sprite(new Vec3d(q[0],q[1],q[2]),.03+.03*Ease.hash(seed+j+21),since*9+j,Shape.SHARD,Paint.matte(j%2==0?Palette.DUST:Palette.BLOOD,.95f*(1-Ease.smooth(since/last,.7f,1))).seed(seed+j));
        }
        for(int j=0;j<GATE_SPARKS;j++){
            int sd=seed+j*13+31;float last=.25f+.2f*(float)Ease.hash(sd);if(since>=last)continue;
            Vec3d d=b.f.multiply(.4+.5*Ease.hash(sd+1)).add(b.r.multiply((Ease.hash(sd+2)-.5)*2.2)).add(0,(Ease.hash(sd+3)-.3)*1.6,0).normalize();
            StonePunchFx.spark(m,FxToss.over(at.add(b.f.multiply(.06)),d.multiply(2+2.5*Ease.hash(sd+4)),3.0,GRAVITY,floor,.36,.6),since,last,WHITE,on,sd,.03);
        }
    }
    /** (2.217.0) How many flakes and sparks their face on the bars throws off (few: small). */
    static final int GATE_BITS=6,GATE_SPARKS=5;
    /** A glint at the end of each stitch as it is sewn, a flash as it goes in; glints running along the seams after, as they hang there. */
    private static void stitches(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t;if(t<StoneBeatdownRender.sewnFrom(0)||!m.light())return;
        float alpha=StoneBeatdownRender.gone(b,t);if(alpha<=.01f)return;
        int seed=b.seed()+801;Vec3d n=StoneBeatdownRender.out(b);Vec3d[] e=along(b);
        for(int j=0;j<StoneBeatdownRender.STITCHES;j++){
            float g=StoneBeatdownRender.sewn(j,t);if(g<=0)continue;
            int sd=seed+j*29;
            if(g<1){
                Vec3d tip=near(StoneBeatdownRender.stitch(b,j,g,s.v,s.facing),.08);
                m.sprite(tip,.3,t*6+j,Shape.GLOW,sky(.45f*alpha,1.2f));
                m.sprite(tip,.17,t*8+j,Shape.FLARE_B,white(.95f*alpha,1.8f).seed(sd));
            }
            float k=FxLib.kick(t,StoneBeatdownRender.sewnFrom(j)+.085f,.08f);
            if(k>.01f){
                Vec3d end=StoneBeatdownRender.stitch(b,j,1,s.v,s.facing).add(n.multiply(.03));
                m.sprite(near(end,.05),.32,Ease.hash(sd+1)*6.3,Shape.FLARE,white(k*alpha,1.8f).seed(sd+1));
                double R=(.06+.3*Ease.out(t,StoneBeatdownRender.sewnFrom(j)+.085f,StoneBeatdownRender.sewnFrom(j)+.3f))/RING_B_FRONT;
                m.plane(end,e[0].multiply(R),e[1].multiply(R),Shape.RING_B,sky(.65f*k*alpha,1.2f).seed(sd+2));
            }
            // glints running along the seams once all are in, as they hang there
            if(j>=3||g<1)continue;
            for(int q=0;q<2;q++){
                float period=.9f+.4f*(float)Ease.hash(sd+q*7),u=((t+(float)Ease.hash(sd+q*11)*period)%period)/period;
                float al=.55f*alpha*(float)Math.sin(Math.PI*u)*Ease.smooth(t,StoneBeatdownRender.sewnFrom(StoneBeatdownRender.STITCHES-1)+.1f,StoneBeatdownRender.sewnFrom(StoneBeatdownRender.STITCHES-1)+.4f);
                if(al<=.01f)continue;
                m.sprite(near(StoneBeatdownRender.stitch(b,j,u,s.v,s.facing),.06),.09,t*4+q,Shape.FLARE_B,(q==0?white(al,1.55f):sky(al,1.45f)).seed(sd+q*3+5));
            }
        }
    }

    // ───────────────────────────── the light it casts ─────────────────────────────

    /** The light its gathering fists, its blows, its threads and its slam throw on the world round them; its last blow's impact frame; short afterglow as they fly and are yanked. */
    /** (2.217.0) How much of the frame before stays on the effect layer through ⑤ on this client's cutscene camera. */
    static final float FENCED_GLOW=.03f;
    static void frame(FxFrame f,Vec3d camera){
        var mc=MinecraftClient.getInstance();if(mc.world==null)return;
        for(var s:FRAME){
            var b=s.b;float t=s.t;
            if(s.hand){
                float a=StoneBeatdown.charge(b,t);if(a>.01f)f.light(b.hand,VIOLET,4.5,1.1f*a);
            }
            // ((2.217.0) not in ⑥ on this client's cutscene camera: its last thrown past the lens would light its user's face)
            boolean own=StoneBeatdown.onCamera()==b;
            if(s.arm&&b.reach>.05f&&!(own&&StoneBeatdown.sideShot(b,t)))f.light(b.fist,0xb4e6ff,4,.9f);
            if(b.scene()){
                float since=t-StoneBeatdown.LANDS;
                if(since>=0&&since<.5f)f.light(facePoint(b),0xc8ecff,9,3f*Ease.smooth(since,0,.015f)*(float)Math.pow(1-since/.5f,.8));
                float r=StoneBeatdown.barrage(t);
                // ((2.217.0) ⑤ through the fence on this client's cutscene camera: no light on them (before, it washed
                // their face out pale from the first fists on) and short afterglow (before, its flashes piled up over it))
                boolean fenced=own&&StoneBeatdown.fenced(b,t);
                if(r>.01f&&s.v!=null&&!fenced)f.light(StoneBeatdown.chest(b,s.v,t),0xa8f0ff,5,.9f*r*(.75f+.25f*(float)Math.sin(t*Math.PI/StoneRush.HALF)));
                if(fenced)f.afterglow(FENCED_GLOW);
                float last=t-StoneBeatdown.FINAL;
                if(last>=0&&last<.7f){
                    f.light(lastPoint(b),0xc8ecff,12,3.4f*Ease.smooth(last,0,.015f)*(float)Math.pow(1-last/.7f,.8));
                    double far=camera.distanceTo(lastPoint(b));
                    float near=StoneBeatdown.cinematic()==b?1:(float)Math.max(0,Math.min(1,1-(far-8)/20));
                    if(near>0&&last<.16f){
                        float imp=Ease.smooth(last,0,.025f)*(1-Ease.smooth(last,.07f,.16f));
                        if(imp>0)f.impact(.75f*near*imp,0,LOOK);
                    }
                }
                if(t>=StoneBeatdown.FLIGHT&&t<StoneBeatdown.FLIGHT+.6f||t>=StoneBeatdown.YANK&&t<StoneBeatdown.SLAM+.1f)f.afterglow(.06f);
                if(s.v!=null&&t>=StoneBeatdownRender.leaves(0)&&t<StoneBeatdown.SLAM){
                    float w=Ease.smooth(t,StoneBeatdownRender.reaches(0),StoneBeatdownRender.reaches(0)+.2f);
                    if(w>.01f)f.light(StoneBeatdown.chest(b,s.v,t),0xb4e6ff,4.5,(.7f+1.2f*FxLib.kick(t,StoneBeatdown.YANK,.15f))*w);
                }
                float slam=t-StoneBeatdown.SLAM;
                if(s.v!=null&&slam>=-.02f&&slam<.7f){
                    Body v=StoneBeatdown.victim(b,Math.min(t,b.over()-.001f),false);
                    Vec3d at=slamPoint(b,v,StoneBeatdown.facing(b,Math.min(t,StoneBeatdown.END)));
                    f.light(at.add(StoneBeatdownRender.out(b).multiply(.8)),0xc8ecff,11,3f*Ease.smooth(slam,0,.02f)*(float)Math.pow(Math.max(0,1-slam/.7f),.8));
                }
                if(slam>=0&&slam<4.5f&&!b.wall()){
                    float a=.7f*(1-Ease.smooth(slam,2.5f,4.5f))*Ease.smooth(slam,0,.04f);
                    Body v=StoneBeatdown.victim(b,Math.min(t,b.over()-.001f),false);
                    Vec3d at=slamPoint(b,v,StoneBeatdown.facing(b,Math.min(t,StoneBeatdown.END)));
                    f.decal(at.add(0,.02,0),b.f,2.2,.7,0,a,(b.seed()&255)*.37f);
                    f.decal(at.add(0,.021,0),b.r,1.8,.5,0,.85f*a,(b.seed()&255)*.53f+7);
                }
            }
        }
    }
}
