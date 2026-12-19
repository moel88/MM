package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import dev.sangwoo.celestialfall.client.vfx.FxMeshes;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Book;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Paint;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import dev.sangwoo.celestialfall.client.vfx.FxToss;
import dev.sangwoo.celestialfall.stand.StoneFreeMobius;
import dev.sangwoo.celestialfall.stand.StoneFreeRules;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import static dev.sangwoo.celestialfall.client.stand.DiamondRushFx.RING_B_FRONT;
import static dev.sangwoo.celestialfall.client.stand.DiamondRushFx.RING_SOFT_FRONT;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.BLUE;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.ink;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.light;

/**
 * The light of Stone Free's H, the Möbius strip (2.210.0): the thread is StoneMobiusFeature's (and the stand's,
 * StoneFreeRenderer's); this is the light on it and round it, drawn as its other skills' is (the textured effects, in the
 * pale blue of its thread, every piece a function of the strip's clock):
 * <ul>
 * <li>as it spools out of the chest: a flash there, a ring out along its plane, two heads of light running round it from
 * the front both ways as it spools, and sparks;</li>
 * <li>while it is worn: light flowing along it (brighter the more it has taken in), on its user's and its stand's;</li>
 * <li>as a blow slides along it: a flash and a burst where it met it, a ring of air square to the blow, light shot along
 * the strip both ways from there with the swells, and sparks thrown along it;</li>
 * <li>drawn tight: glints drawn in to it, its light brighter;</li>
 * <li>as it gives back: a great flash at the chest, a ring of light flung out level to its reach with a flowing band
 * behind it, a ring over the ground and dust thrown up at its edge, threads of light and sparks out all round, and a
 * burst on each it struck;</li>
 * <li>wound back: a small glint as it closes.</li>
 * </ul>
 * The flashes and the glints face the eye; the rings and the strip's own light lie where they are. Its giving back lights
 * the world round it, and gives a short impact frame (pale blue) when it gave back much. Where its user's body is not
 * drawn (their own view from their eyes) nothing on the strip itself is drawn, but its giving back is.
 */
final class StoneMobiusFx {
    private StoneMobiusFx(){}
    /** Seconds: how long the light of its spooling out plays, of a blow sliding along it, of its giving back, and of its winding back. */
    static final float FORM=.6f,SLIDE=StoneMobius.SLIDE,BURST=1.15f,WIND=.5f;
    static final int FORM_SPARKS=14,SLIDE_SPARKS=10,BURST_STREAKS=20,BURST_SPARKS=30,DUST=12,GLINTS=8;
    /** How far its ring of light is flung (blocks of the world: its reach, and a little past it). */
    static final double REACH=StoneFreeRules.MOBIUS_REACH+.3;
    /** Its impact frame (pale blue, as its other big blows'). */
    static final FxFrame.ImpactLook LOOK=StoneLassoFx.LOOK;
    private static final StoneMobius.Point P=new StoneMobius.Point();
    private static final float[] RIPPLE=new float[2];

    /** A strip this frame: where its own space is on its user (drawn, or as they stand), and on its stand (null: not drawn). */
    record Shown(UUID id,StoneMobius.Strip s,float t,Matrix4f worn,boolean drawn,Matrix4f stand,Vec3d feet,double ground,int seed){
        /** Where a point of the strip's own space on its user is in the world (blocks of the model). */
        Vec3d at(float r,float h,float f){var v=worn.transformPosition(new Vector3f(r,h,f));return new Vec3d(v.x,v.y,v.z);}
        Vec3d chest(){return at(0,0,0);}
    }
    private static final List<Shown> FRAME=new ArrayList<>();
    private static Vec3d eye=Vec3d.ZERO;
    private static float delta;
    static void clear(){FRAME.clear();}
    /** A flash of the body's drawn a little toward the eye from where it is (the body would hide half of it). */
    private static Vec3d near(Vec3d p,double by){
        Vec3d v=eye.subtract(p);double far=v.length();
        return far<by+.4?p:p.add(v.multiply(by/far));
    }

    /** Gathers this frame's strips (within 96 blocks of the camera); returns whether anything of them shows. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        FRAME.clear();eye=camera;delta=tickDelta;
        if(mc.world==null)return false;
        long frame=StoneMobius.frames();
        for(var e:StoneMobius.all().entrySet()){
            var s=e.getValue();float t=s.age(tickDelta);
            if(t<0||!(s.on()||s.since(t)<Math.max(BURST,WIND)))continue;
            var pl=mc.world.getPlayerByUuid(e.getKey());
            if(pl==null||pl.isInvisible()||pl.getPos().squaredDistanceTo(camera)>96*96)continue;
            boolean drawn=s.wornAt==frame;
            Vec3d feet=pl.getLerpedPos(tickDelta);
            Matrix4f worn=drawn?new Matrix4f(s.worn):upright(pl,feet,tickDelta);
            Matrix4f stand=s.standAt==frame?new Matrix4f(s.stand):null;
            FRAME.add(new Shown(e.getKey(),s,t,worn,drawn,stand,feet,feet.y,s.seed()));
        }
        return !FRAME.isEmpty();
    }
    /** The strip's own space on a player standing straight (where it is not drawn this frame: their own view from their eyes). */
    static Matrix4f upright(PlayerEntity pl,Vec3d feet,float delta){
        double b=Math.toRadians(MathHelper.lerpAngleDegrees(delta,pl.prevBodyYaw,pl.bodyYaw));
        float k=StoneMobiusFeature.SCALE;
        float rx=(float)-Math.cos(b),rz=(float)-Math.sin(b),fx=(float)-Math.sin(b),fz=(float)Math.cos(b);
        float chest=k*(float)(StoneBodyFx.ORIGIN-StoneMobiusFeature.CHEST_Y);
        return new Matrix4f(rx*k,0,rz*k,0, 0,k,0,0, fx*k,0,fz*k,0, (float)feet.x,(float)feet.y+chest,(float)feet.z,1);
    }

    // ───────────────────────────── the textured passes ─────────────────────────────

    static void tex(FxTex.Mesh m){
        for(var s:FRAME){
            if(s.drawn){form(m,s);worn(m,s,s.worn,REACH_MODEL,1);tight(m,s);for(var x:s.s.slides())slide(m,s,x);wound(m,s);}
            if(s.stand!=null)worn(m,s,s.stand,StoneFreeRenderer.STRIP_REACH,.75f);
            burst(m,s);dust(m,s);
        }
    }

    /** As it spools out of the chest. */
    private static void form(FxTex.Mesh m,Shown s){
        var st=s.s;float t=s.t;if(st.late||t>=FORM)return;
        int seed=s.seed;Vec3d chest=s.chest(),front=near(s.at(0,0,.25f),.35);
        float on=Ease.smooth(t,0,.02f),kick=on*(float)Math.pow(Math.max(0,1-t/.34f),2);
        double turn=Ease.hash(seed+3)*Math.PI*2;
        if(kick>.003f){
            m.sprite(front,.85,turn,Shape.FLARE,light(.9f*kick,1.5f).seed(seed+1));
            m.sprite(front,1.2,0,Shape.GLOW,light(.4f*kick,1.1f));
        }
        float life=t/.42f;
        if(life<1){
            m.sprite(front,.9,turn,Book.BURST,life,ink(.45f*on).seed(seed+2));
            m.sprite(front,.9,turn,Book.BURST,life,light(.75f*on,1.15f).seed(seed+2));
        }
        // out along its plane
        float g=t/.5f;
        if(g<1){
            Vec3d e1=axis(s.worn,1,0,0),e2=axis(s.worn,0,0,1);
            double R=(.25+1.2*Ease.out(g,0,1))/RING_B_FRONT;
            m.plane(chest,e1.multiply(R),e2.multiply(R),Shape.RING_B,light(.6f*on*(1-g),1.05f).worn(Ease.smooth(g,.4f,1),.2f).seed(seed+4));
        }
        // two heads of light running round it from the front both ways as it spools
        float sweep=st.sweep(t),heads=Ease.window(t,0,FORM*.85f,.03f,.15f);
        if(heads>.01f){
            float radius=st.radius(t,REACH_MODEL),width=st.width(t),phase=st.phase(t);
            for(int side=-1;side<=1;side+=2){
                float u=side*sweep*MathHelper.PI;
                along(m,s.worn,st,t,u,-side*.9f,radius,width,phase,0,.55f,light(.85f*heads,1.35f).seed(seed+7+side));
                Vec3d head=at(s.worn,st,u,0,t,radius,width,phase,0);
                m.sprite(head,.22,t*4+side,Shape.FLARE,light(.95f*heads,1.55f).seed(seed+9+side));
            }
        }
        if(!m.light())return;
        for(int k=0;k<FORM_SPARKS;k++){
            int sd=seed+k*17;
            float last=.4f+.3f*(float)Ease.hash(sd+51);if(t>=last)continue;
            double az=Ease.hash(sd+53)*Math.PI*2,el=(Ease.hash(sd+57)-.4)*.9;
            Vec3d d=axis(s.worn,(float)Math.sin(az),0,(float)Math.cos(az)).multiply(Math.cos(el)).add(0,Math.sin(el),0).normalize();
            double speed=2.4+3*Ease.hash(sd+59);
            HeavyPunchFx.spark(m,FxToss.over(chest,d.multiply(speed),3.0,15,s.ground+.03,.36,.6),t,last,BLUE,Ease.smooth(t,0,.01f),sd,.035);
        }
    }

    /** Light flowing along it while it is worn ({@code to}: its own space in the world; flung out as far as {@code reach}, blocks of the model). */
    private static void worn(FxTex.Mesh m,Shown s,Matrix4f to,float reach,float strength){
        if(!m.light())return;
        var st=s.s;float t=s.t,shown=st.shown(t);if(shown<=.01f)return;
        // (as it gives back, the flung ring has its own light: this one goes as it is flung)
        float e=st.since(t);
        if(e>0&&st.gives())shown*=1-Ease.smooth(e,0,.12f);
        float charge=st.charge(t),tight=st.tight(t);
        float a=shown*strength*(.3f+.45f*charge+.35f*tight)*Ease.smooth(t,.05f,.3f);
        if(a<=.01f)return;
        float radius=st.radius(t,reach),width=st.width(t),phase=st.phase(t),flat=st.flung(t),sweep=st.sweep(t);
        int I=96,J=3;
        Vec3d[][] pts=new Vec3d[I+1][J+1];float[] u=new float[I+1],v=new float[J+1];float[][] al=new float[I+1][J+1];
        float scroll=t*(1.4f+4f*tight)+(s.seed&63)*.1f;
        var q=new Vector3f();
        for(int j=0;j<=J;j++)v[j]=j/(float)J;
        for(int i=0;i<=I;i++){
            // (twice round its one edge to its middle is the whole of it, both its faces: it has but one)
            float U=2*MathHelper.TAU*i/I;
            u[i]=12f*i/I-scroll;
            for(int j=0;j<=J;j++){
                float across=-1+j/(float)J;
                StoneMobius.place(st,across,0,0,U,t,radius,width*1.08f,phase,flat,sweep,RIPPLE,P);
                to.transformPosition(q.set(P.r,P.h,P.f));
                pts[i][j]=new Vec3d(q.x,q.y,q.z);
                // (its edge soft; brighter where a blow's swell runs)
                al[i][j]=a*P.shown*Ease.smooth(j/(float)J,0,.67f)*(1+.9f*Math.min(1,RIPPLE[1]));
            }
        }
        m.grid(pts,u,v,al,0,StonePunchFx.flow(1.05f+.25f*charge));
    }

    /** Drawn tight before it gives back: glints drawn in to it from round it. */
    private static void tight(FxTex.Mesh m,Shown s){
        var st=s.s;float t=s.t,tight=st.tight(t);
        if(tight<=.01f||!st.gives()||st.since(t)>0||!m.light())return;
        Vec3d chest=s.chest();
        for(int k=0;k<GLINTS;k++){
            float period=.3f+.12f*(float)Ease.hash(s.seed+k*7),clock=t+(float)Ease.hash(s.seed+k*11)*period;
            int turn=(int)Math.floor(clock/period);float u=clock/period-turn;
            int sd=s.seed+k*13+turn*31;
            double az=Ease.hash(sd)*Math.PI*2+1.6*u,rad=1.6-1.1*Ease.in(u,0,1),high=(Ease.hash(sd+2)-.5)*.9*(1-u);
            Vec3d p=chest.add(axis(s.worn,(float)Math.sin(az),0,(float)Math.cos(az)).multiply(rad)).add(0,high,0);
            m.sprite(p,.11,clock*3,Shape.FLARE,light(.85f*tight*(float)Math.sin(Math.PI*u),1.5f).seed(sd));
        }
        m.sprite(near(chest,.3),.7+.4*tight,t*2,Shape.GLOW,light(.35f*tight,1.2f));
    }

    /** As a blow slides along it. */
    private static void slide(FxTex.Mesh m,Shown s,StoneMobius.Slide x){
        var st=s.s;float t=s.t,a=t-x.at();if(a<0||a>=SLIDE)return;
        float shown=st.shown(t);if(shown<=.01f)return;
        float radius=st.radius(t,REACH_MODEL),width=st.width(t),phase=st.phase(t),flat=st.flung(t);
        float g=x.weight();int sd=x.seed;
        float la=Ease.smooth(a,0,.012f),kick=la*(float)Math.pow(Math.max(0,1-a/.3f),2);
        // where it met the strip, and the way the blow went
        Vec3d hit=at(s.worn,st,x.round(),0,t,radius,width,phase,flat);
        Vec3d out=hit.subtract(s.chest()).multiply(1,0,1);out=out.lengthSquared()<1e-6?new Vec3d(1,0,0):out.normalize();
        Vec3d w=out.multiply(-1),r=new Vec3d(-w.z,0,w.x),up=new Vec3d(0,1,0);
        Vec3d front=near(hit.add(out.multiply(.08)),.15);
        double turn=Ease.hash(sd)*Math.PI*2,sc=.75+.35*g;
        float life=a/.4f;
        if(life<1){
            m.sprite(front,.6*sc,turn,Book.BURST,life,ink(.45f*la).seed(sd));
            m.sprite(front,.6*sc,turn,Book.BURST,life,light(.85f*la,1.2f).seed(sd));
        }
        if(kick>.003f){
            m.sprite(front,.55*sc,turn*.3,Shape.FLARE,light(.95f*kick,1.6f).seed(sd+1));
            m.sprite(front,.8*sc,0,Shape.GLOW,light(.45f*kick,1.15f));
        }
        // a ring of air square to the blow where it met it
        float rl=a/.35f;
        if(rl<1){
            double R=(.12+.6*sc*Ease.out(rl,0,1))/RING_B_FRONT;
            m.plane(hit.add(out.multiply(.1+.25*Ease.out(rl,0,1))),r.multiply(R),up.multiply(R),Shape.RING_B,light(.6f*la*(1-rl),1.05f).worn(Ease.smooth(rl,.4f,1),.2f).seed(sd+2));
        }
        // light shot along the strip both ways from there, with the swells (it slides along it)
        float env=Ease.smooth(a,0,.04f)*(float)Math.exp(-a/.32f)*shown;
        if(env>.01f)for(int side=-1;side<=1;side+=2){
            float head=x.round()+side*StoneMobius.RUN*a;
            along(m,s.worn,st,t,head,-side*1.1f,radius,width,phase,flat,.75f,light(.9f*env*g,1.4f).seed(sd+5+side));
            m.sprite(at(s.worn,st,head,0,t,radius,width,phase,flat),.2*sc,t*5+side,Shape.FLARE,light(.9f*env,1.55f).seed(sd+7+side));
        }
        if(!m.light())return;
        // sparks thrown along it from where it met it, both ways
        for(int k=0;k<SLIDE_SPARKS;k++){
            int q=sd+k*17;
            float last=.28f+.22f*(float)Ease.hash(q+51);if(a>=last)continue;
            int side=k%2==0?1:-1;
            Vec3d tangent=at(s.worn,st,x.round()+side*.3f,0,t,radius,width,phase,flat).subtract(hit);
            tangent=tangent.lengthSquared()<1e-6?r:tangent.normalize();
            Vec3d d=tangent.multiply(.9).add(out.multiply(.35+.4*Ease.hash(q+53))).add(0,(Ease.hash(q+57)-.3)*.7,0).normalize();
            double speed=2.6+3.2*Ease.hash(q+59);
            HeavyPunchFx.spark(m,FxToss.over(hit,d.multiply(speed),3.0,17,s.ground+.03,.36,.6),a,last,BLUE,Ease.smooth(a,0,.01f),q,.033);
        }
    }

    /** Wound back into the chest, giving nothing back: a small glint as it closes. */
    private static void wound(FxTex.Mesh m,Shown s){
        var st=s.s;float e=st.since(s.t);if(st.gives()||e<0||e>=WIND)return;
        Vec3d chest=s.chest();
        float g=Ease.window(e,StoneMobius.WIND*.55f,StoneMobius.WIND+.1f,.05f,.15f);
        if(g>.01f)m.sprite(near(chest,.35),.45,e*3,Shape.FLARE,light(.8f*g,1.5f).seed(s.seed+61));
        float r=e/StoneMobius.WIND;
        if(r<1){
            Vec3d e1=axis(s.worn,1,0,0),e2=axis(s.worn,0,0,1);
            double R=(.9-.7*Ease.out(r,0,1))/RING_B_FRONT;
            m.plane(chest,e1.multiply(R),e2.multiply(R),Shape.RING_B,light(.45f*(1-r),1.05f).seed(s.seed+62));
        }
    }

    /** As it gives back: flung out as a ring of light to its reach, and all it took in with it. */
    private static void burst(FxTex.Mesh m,Shown s){
        var st=s.s;if(!st.gives())return;
        float e=st.since(s.t);if(e<0||e>=BURST)return;
        int seed=s.seed+97;Vec3d chest=s.chest(),level=chest;
        float strong=.65f+.35f*Math.min(1,st.back()/30f);
        float on=Ease.smooth(e,0,.02f),kick=on*(float)Math.pow(Math.max(0,1-e/.4f),2);
        float K=Ease.out(e,0,StoneMobius.FLING*1.15f);
        double turn=Ease.hash(seed)*Math.PI*2;
        Vec3d front=s.drawn?near(chest,.4):chest;
        // a great flash at the chest
        if(kick>.003f){
            m.sprite(front,1.5*strong,turn,Shape.FLARE,light(.95f*kick,1.7f).seed(seed+1));
            m.sprite(front,2.4*strong,0,Shape.GLOW,light(.55f*kick,1.2f));
            m.sprite(front,1.2*strong,turn+1.1,Shape.FLARE_B,light(.8f*kick,1.6f).seed(seed+2));
        }
        float life=e/.55f;
        if(life<1){
            m.sprite(front,1.6*strong,turn,Book.BURST,life,ink(.5f*on).seed(seed+3));
            m.sprite(front,1.6*strong,turn,Book.BURST,life,light(.85f*on,1.25f).seed(seed+3));
        }
        // the ring of light flung out level to its reach, a flowing band behind it
        Vec3d e1=new Vec3d(1,0,0),e2=new Vec3d(0,0,1);
        double R=.6+(REACH-.6)*K;
        float fade=1-Ease.smooth(e,.12f,.62f);
        if(fade>.003f){
            m.plane(level,e1.multiply(R/RING_B_FRONT),e2.multiply(R/RING_B_FRONT),Shape.RING_B,light(.85f*on*fade,1.15f).worn(Ease.smooth(e,.25f,.62f),.2f).seed(seed+4));
            m.plane(level,e1.multiply(R*.94/RING_SOFT_FRONT),e2.multiply(R*.94/RING_SOFT_FRONT),Shape.RING_SOFT,light(.5f*on*fade,1.1f).seed(seed+5));
            FxMeshes.ring(m,level,e1,e2,Math.max(.1,R*.78),R*1.03,e*3.5f,10,.6f*on*fade,StonePunchFx.flow(1.2f),72);
            // (a second ring a breath behind it, thinner)
            double R2=.5+(REACH*.82-.5)*Ease.out(e,.05f,.05f+StoneMobius.FLING*1.3f);
            if(e>.05f)m.plane(level.add(0,.04,0),e1.multiply(R2/RING_B_FRONT),e2.multiply(R2/RING_B_FRONT),Shape.RING,light(.45f*fade,1.05f).worn(Ease.smooth(e,.2f,.6f),.25f).seed(seed+6));
        }
        // a ring over the ground
        float gl=e/.75f;
        if(gl<1){
            double Rg=(.7+(REACH+.2)*Ease.out(gl,0,.45f))/RING_SOFT_FRONT;
            m.plane(new Vec3d(chest.x,s.ground+.05,chest.z),e1.multiply(Rg),e2.multiply(Rg),Shape.RING_SOFT,light(.45f*on*(1-gl),1.05f).seed(seed+7));
        }
        // threads of light out all round, level
        for(int k=0;k<BURST_STREAKS;k++){
            float born=.03f*(float)Ease.hash(seed+k*3),u=(e-born)/.42f;if(u<0||u>=1)continue;
            double az=(k+Ease.hash(seed+k*5)*.6)*Math.PI*2/BURST_STREAKS,high=(Ease.hash(seed+k*11)-.5)*.7;
            Vec3d d=new Vec3d(Math.cos(az),0,Math.sin(az));
            double head=.5+REACH*Ease.out(u,0,1),tail=.5+REACH*.8*Ease.out(Math.max(0,u-.2f),0,1);
            float a=(float)Math.sin(Math.PI*Math.min(1,u*1.1+.08));
            Vec3d from=level.add(0,high,0);
            m.stretch(from.add(d.multiply(tail)),from.add(d.multiply(head)),.05,k%2==0?Shape.STREAK:Shape.STREAK_B,light(.8f*a,1.35f).seed(seed+k));
        }
        // a burst on each it struck (a guard's, smaller)
        var mc=MinecraftClient.getInstance();
        for(int i=0;i<st.hit.length;i++){
            var o=mc.world.getEntityById(st.hit[i]);if(!(o instanceof LivingEntity l))continue;
            Vec3d c=l.getLerpedPos(delta).add(0,l.getHeight()*.55,0);
            double far=Math.sqrt(MathHelper.square(c.x-chest.x)+MathHelper.square(c.z-chest.z));
            float h=e-(float)(StoneMobius.FLING*Math.min(1,far/REACH)*.7);if(h<0||h>=.5f)continue;
            boolean struck=st.did.length>i&&st.did[i]==StoneFreeMobius.STRUCK;
            double sc=struck?1:.6;
            Vec3d p=near(c,.4);float hl=Ease.smooth(h,0,.015f),hk=hl*(float)Math.pow(Math.max(0,1-h/.3f),2);
            m.sprite(p,.75*sc,turn+i,Book.BURST,h/.5f,ink(.4f*hl).seed(seed+31+i));
            m.sprite(p,.75*sc,turn+i,Book.BURST,h/.5f,light(.85f*hl,1.2f).seed(seed+31+i));
            if(hk>.003f)m.sprite(p,.6*sc,turn*.5+i,Shape.FLARE,light(.9f*hk,1.6f).seed(seed+41+i));
        }
        if(!m.light())return;
        for(int k=0;k<BURST_SPARKS;k++){
            int sd=seed+k*17;
            float last=.5f+.4f*(float)Ease.hash(sd+51);if(e>=last)continue;
            double az=Ease.hash(sd+53)*Math.PI*2,el=(Ease.hash(sd+57)-.3)*.8;
            Vec3d d=new Vec3d(Math.cos(az)*Math.cos(el),Math.sin(el),Math.sin(az)*Math.cos(el));
            double speed=4+5*Ease.hash(sd+59);
            HeavyPunchFx.spark(m,FxToss.over(level,d.multiply(speed),2.6,15,s.ground+.03,.36,.6),e,last,BLUE,Ease.smooth(e,0,.01f),sd,.04);
        }
    }
    /** Dust thrown up at the edge of its ring over the ground (blended: the effect layer's ink pass). */
    static void dust(FxTex.Mesh m,Shown s){
        var st=s.s;if(!st.gives())return;
        float e=st.since(s.t);if(e<0||e>=BURST)return;
        var mc=MinecraftClient.getInstance();if(mc.world==null)return;
        float day=(float)(.3+.7*Math.max(0,Math.min(1,(mc.world.getSkyBrightness(delta)-.2)/.8)));
        int tint=HeavyPunchFx.grey(day);
        Vec3d chest=s.chest();
        for(int k=0;k<DUST;k++){
            int sd=s.seed+k*23+5;
            double az=(k+Ease.hash(sd)*.7)*Math.PI*2/DUST,far=REACH*(.7+.3*Ease.hash(sd+1));
            // (thrown up as the ring over the ground passes)
            float born=.06f+(float)(.35*far/REACH),u=(e-born)/.7f;if(u<0||u>=1)continue;
            Vec3d at=new Vec3d(chest.x+Math.cos(az)*far,s.ground,chest.z+Math.sin(az)*far);
            double half=.45+.3*Ease.hash(sd+2);
            HeavyPunchFx.puff(m,at.add(0,half*.3-.1,0),half,.55f*(1-Ease.smooth(u,.6f,1)),u,sd,tint,1,FxTex.Palette.DUST);
        }
    }

    // ───────────────────────────── along the strip ─────────────────────────────

    /** Blocks of the model it is flung out to on its user (as StoneMobiusFeature draws it). */
    static final float REACH_MODEL=(float)StoneFreeRules.MOBIUS_REACH/StoneMobiusFeature.SCALE+.2f;
    /** Where a point of the strip is in the world: {@code u} round it, {@code across} it. */
    private static Vec3d at(Matrix4f to,StoneMobius.Strip st,float u,float across,float t,float radius,float width,float phase,float flat){
        StoneMobius.place(st,across,0,0,u,t,radius,width,phase,flat,1,RIPPLE,P);
        var v=to.transformPosition(new Vector3f(P.r,P.h,P.f));
        return new Vec3d(v.x,v.y,v.z);
    }
    /** A way in the strip's own space, as the world has it (not of unit length: its scale's). */
    private static Vec3d axis(Matrix4f to,float r,float h,float f){
        var v=to.transformDirection(new Vector3f(r,h,f));
        double l=Math.sqrt(v.x*v.x+v.y*v.y+v.z*v.z);
        return l<1e-6?new Vec3d(r,h,f):new Vec3d(v.x/l,v.y/l,v.z/l);
    }
    /** A stroke of light lying on the strip, from {@code length} radians behind {@code head} (its sign the way back) to it, {@code share} of the strip's width across. */
    private static void along(FxTex.Mesh m,Matrix4f to,StoneMobius.Strip st,float t,float head,float length,float radius,float width,float phase,float flat,float share,Paint p){
        int n=14;Vec3d[] lo=new Vec3d[n],hi=new Vec3d[n];
        for(int i=0;i<n;i++){
            float u=head+length*(1-i/(float)(n-1));
            lo[i]=at(to,st,u,-share,t,radius,width,phase,flat);
            hi[i]=at(to,st,u,share,t,radius,width,phase,flat);
        }
        m.strip(lo,hi,n,Shape.SMEAR,p);
    }

    // ───────────────────────────── the light it casts ─────────────────────────────

    /** The light it throws on the world round it, a short impact frame as it gives back much, and short afterglow as its ring is flung. */
    static void frame(FxFrame f,Vec3d camera){
        for(var s:FRAME){
            var st=s.s;float t=s.t;Vec3d chest=s.chest();
            if(st.on()&&!st.late&&t<.5f)f.light(chest,0x8fd8ff,6,1.6f*Ease.smooth(t,0,.02f)*(float)Math.pow(1-t/.5f,.8));
            float shown=st.shown(t);
            if(st.on()&&shown>.01f)f.light(chest,0x8fd8ff,4,(.35f+.9f*st.charge(t)+.6f*st.tight(t))*shown);
            for(var x:st.slides()){
                float a=t-x.at();
                if(a>=0&&a<.4f)f.light(chest,0xb4e6ff,5.5,1.9f*x.weight()*Ease.smooth(a,0,.015f)*(float)Math.pow(1-a/.4f,.8));
            }
            if(!st.gives())continue;
            float e=st.since(t);if(e<0||e>=BURST)continue;
            float strong=.65f+.35f*Math.min(1,st.back()/30f);
            if(e<.7f)f.light(chest,0xc8ecff,12,3.4f*strong*Ease.smooth(e,0,.02f)*(float)Math.pow(1-e/.7f,.8));
            // (and round its ring as it goes)
            double R=.6+(REACH-.6)*Ease.out(e,0,StoneMobius.FLING*1.15f);
            if(e<.5f)for(int k=0;k<4;k++){
                double az=k*Math.PI*.5+.4;
                f.light(chest.add(Math.cos(az)*R,0,Math.sin(az)*R),0x9fdcff,4,.9f*(1-e/.5f));
            }
            if(e<.35f)f.afterglow(.05f);
            double far=camera.distanceTo(chest);
            float near=(float)Math.max(0,Math.min(1,1-(far-8)/20));
            if(near>0&&st.back()>=20&&e<.16f){
                float imp=Ease.smooth(e,0,.025f)*(1-Ease.smooth(e,.07f,.16f));
                if(imp>0)f.impact(.6f*near*imp*strong,0,LOOK);
            }
        }
    }
}
