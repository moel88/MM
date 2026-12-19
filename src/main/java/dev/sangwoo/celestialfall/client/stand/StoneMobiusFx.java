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
 * The light of Stone Free's H, the Möbius strip (2.210.0): the thread is StoneMobiusFeature's (two figure eights on its
 * user's body, StoneEight); this is the light on it and round it, drawn as its other skills' is (the textured effects,
 * in the pale blue of its thread, every piece a function of the strip's clock):
 * <ul>
 * <li>as it is drawn out of the chest: a flash there, a ring out in the body's own plane, heads of light drawing each
 * eight out from its crossing both ways, and sparks;</li>
 * <li>while it is worn: light flowing along both eights, front and back (brighter the more it has taken in);</li>
 * <li>as a blow slides along it: a flash and a burst where it met the band, a ring of air there, light shot along the
 * eight both ways from there through its crossing and round the whole of it, the eights lit up, and sparks thrown
 * along it;</li>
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
    private static final StoneMobius.Frame F=new StoneMobius.Frame(),AT=new StoneMobius.Frame();

    /** A strip this frame: where its own space is on its user (drawn, or as they stand). */
    record Shown(UUID id,StoneMobius.Strip s,float t,Matrix4f worn,boolean drawn,Vec3d feet,double ground,int seed){
        /** Where a point of the strip's own space on its user is in the world (blocks of the model). */
        Vec3d at(float r,float h,float f){var v=worn.transformPosition(new Vector3f(r,h,f));return new Vec3d(v.x,v.y,v.z);}
        Vec3d chest(){return at(0,0,0);}
        /** The middle of the big eight on the front of the body. */
        Vec3d heart(){return at(StoneEight.BIG.r(),StoneEight.BIG.h(),StoneEight.FACE);}
    }
    private static final List<Shown> FRAME=new ArrayList<>();
    private static Vec3d eye=Vec3d.ZERO;
    private static float delta;
    static void clear(){FRAME.clear();}
    /**
     * How far toward the eye the strip's own light is drawn from where it is (blocks: past the effect layer's melting
     * of an effect into what it lies on, KagenoRenderer.LAYER_SOFT a tenth as far where it lies along it).
     */
    static final double LIFT=.06;
    /** How many glows fade behind a packet's head along its tail, and how far apart (of the way between two heads). */
    static final int TRAIL=3;static final float TRAIL_STEP=.07f;
    /**
     * A packet's head sheds a glint each SHED seconds as it goes, each drifting SHED_DRIFT blocks off the band (slowing)
     * and fading out over SHED_LIFE: SHEDS of them at once at most.
     */
    static final float SHED=.07f,SHED_LIFE=.4f;static final double SHED_DRIFT=.1;static final int SHEDS=6;
    /** A flash of the body's drawn a little toward the eye from where it is (the body would hide half of it). */
    private static Vec3d near(Vec3d p,double by){
        Vec3d v=eye.subtract(p);double far=v.length();
        return far<by+.4?p:p.add(v.multiply(by/far));
    }
    /**
     * How far toward the eye a glint or a glow on the strip is drawn (blocks): past nearly all of the effect layer's
     * melting of an effect into what it lies on (KagenoRenderer.LAYER_SOFT: a glint faces the eye, and the band it lies
     * on is round), at most nearly half way to the eye.
     */
    static final double GLINT_LIFT=.32;
    /**
     * A glint or a glow on the strip at {@code p}, {@code size} across there: drawn toward the eye (GLINT_LIFT) and as
     * much smaller, so that it is where it is on the screen and as big.
     */
    private static void glint(FxTex.Mesh m,Vec3d p,double size,double turn,Shape shape,Paint paint){
        Vec3d v=eye.subtract(p);double far=v.length();
        double by=far<1e-3?0:Math.min(GLINT_LIFT,far*.45);
        m.sprite(by<=0?p:p.add(v.multiply(by/far)),by<=0?size:size*(far-by)/far,turn,shape,paint);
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
            FRAME.add(new Shown(e.getKey(),s,t,worn,drawn,feet,feet.y,s.seed()));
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
            if(s.drawn){form(m,s);worn(m,s);tight(m,s);for(var x:s.s.slides())slide(m,s,x);wound(m,s);}
            burst(m,s);dust(m,s);
        }
    }

    /** As it is drawn out of the chest. */
    private static void form(FxTex.Mesh m,Shown s){
        var st=s.s;float t=s.t;if(st.late||t>=FORM)return;
        int seed=s.seed;Vec3d heart=s.heart(),front=near(heart,.3);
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
        // a ring out from it in the body's own plane
        float g=t/.5f;
        if(g<1){
            Vec3d e1=axis(s.worn,1,0,0),e2=axis(s.worn,0,1,0);
            double R=(.2+1.0*Ease.out(g,0,1))/RING_B_FRONT;
            m.plane(heart,e1.multiply(R),e2.multiply(R),Shape.RING_B,light(.6f*on*(1-g),1.05f).worn(Ease.smooth(g,.4f,1),.2f).seed(seed+4));
        }
        // heads of light drawing each eight out from its crossing both ways (on its front and its back)
        float size=st.size(t),band=st.band(t);
        for(var e:StoneEight.EIGHTS){
            boolean small=e==StoneEight.SMALL;float from=small?.08f:0;
            float drawn=st.drawn(t,small),heads=Ease.window(t,from,from+FORM*.8f,.03f,.12f);
            if(heads<=.01f)continue;
            for(int face=1;face>=-1;face-=2)for(int side=-1;side<=1;side+=2){
                float v=StoneEight.CROSS+side*drawn*MathHelper.PI;
                along(m,s.worn,st,e,face,t,v,-side*.9f,size,band,1.3f,light(.85f*heads,1.35f).seed(seed+7+side+(small?4:0)+face));
                glint(m,at(s.worn,st,e,face,v,0,t,size,band),small?.14:.22,t*4+side,Shape.FLARE,light(.95f*heads,1.55f).seed(seed+9+side+face));
            }
        }
        if(!m.light())return;
        for(int k=0;k<FORM_SPARKS;k++){
            int sd=seed+k*17;
            float last=.4f+.3f*(float)Ease.hash(sd+51);if(t>=last)continue;
            double az=Ease.hash(sd+53)*Math.PI*2,out=.3+.5*Ease.hash(sd+57);
            Vec3d d=axis(s.worn,(float)Math.cos(az),(float)Math.sin(az),(float)out).normalize();
            double speed=2.4+3*Ease.hash(sd+59);
            HeavyPunchFx.spark(m,FxToss.over(heart,d.multiply(speed),3.0,15,s.ground+.03,.36,.6),t,last,BLUE,Ease.smooth(t,0,.01f),sd,.035);
        }
    }

    /**
     * Light flowing along both eights while it is worn, front and back, over the band's face: as the band's own light is
     * above its least (StoneMobius.light: its packets going round with their tails, a blow's swells, its flash; its glow
     * kept within its edges, as its dark outline shows round it); and a glint and a glow riding each packet's head round.
     * All of it drawn a little toward the eye from where it is (where it is on the screen: the effect layer would melt it
     * into the band it lies on, as it does an effect meeting the world).
     */
    private static void worn(FxTex.Mesh m,Shown s){
        if(!m.light())return;
        var st=s.s;float t=s.t,shown=st.shown(t);if(shown<=.01f)return;
        // (as it gives back, the flung ring has its own light: this one goes as it is flung)
        float e=st.since(t);
        if(e>0&&st.gives())shown*=1-Ease.smooth(e,0,.18f);
        float charge=st.charge(t),flash=st.flash(t),round=st.circulated(t),least=.1f+.38f*charge;
        float a=shown*.5f*Ease.smooth(t,.05f,.3f);
        if(a<=.01f)return;
        float size=st.size(t),band=st.band(t);
        var q=new Vector3f();
        for(var eight:StoneEight.EIGHTS){
            boolean small=eight==StoneEight.SMALL;
            float drawn=st.drawn(t,small);if(drawn<=.01f)continue;
            float half=drawn>=1?MathHelper.PI:drawn*MathHelper.PI;
            float s0=StoneEight.along(eight,StoneEight.CROSS-half),s1=StoneEight.along(eight,StoneEight.CROSS+half);
            int I=Math.max(6,Math.round((small?56:112)*(s1-s0))),J=4;
            for(int face=1;face>=-1;face-=2){
                Vec3d[][] pts=new Vec3d[I+1][J+1];float[] u=new float[I+1],v=new float[J+1];float[][] al=new float[I+1][J+1];
                for(int j=0;j<=J;j++)v[j]=j/(float)J;
                for(int i=0;i<=I;i++){
                    float sa=s0+(s1-s0)*i/I,V=StoneEight.v(eight,sa);
                    StoneMobius.frame(st,eight,face,V,t,size,band,drawn,F);
                    float lit=StoneMobius.light(st,eight,V,sa,t,drawn,F.lit,flash);
                    u[i]=(small?5f:10f)*(sa-round);
                    // (on the band's face on the eye's side of the body)
                    float out=face*F.thick;
                    for(int j=0;j<=J;j++){
                        // (across the band, fading out at its edges)
                        float x=-1+2f*j/J,across=x*F.half;
                        s.worn.transformPosition(q.set(F.r+F.wr*across,F.h+F.wh*across,F.f+F.wf*across+out));
                        pts[i][j]=near(new Vec3d(q.x,q.y,q.z),LIFT);
                        al[i][j]=Math.min(1,a*F.shown*(1-Ease.smooth(Math.abs(x),.35f,1))*(.08f+1.3f*Math.max(0,lit-least)));
                    }
                }
                m.grid(pts,u,v,al,0,StonePunchFx.flow(1.05f+.25f*charge));
                // a glint and a glow riding each packet's head round, glows fading behind it along its tail, and glints
                // shed by its head as it goes, drifting off the band
                if(t<.3f)continue;
                int packets=small?StoneMobius.PACKETS_SMALL:StoneMobius.PACKETS;
                float glint=shown*(.7f+.3f*charge)*(1+.6f*st.tight(t))*Ease.smooth(t,.3f,.55f);
                double big=(small?.6:1)*(.9+.3*charge);
                Vec3d out=axis(s.worn,0,0,face),up=axis(s.worn,0,1,0);
                for(int k=0;k<packets;k++){
                    float head=round+k/(float)packets;
                    head-=(float)Math.floor(head-s0);
                    for(int j=TRAIL;j>=0;j--){
                        float sp=head-j*TRAIL_STEP/packets;
                        if(sp<s0||sp>s1)continue;
                        StoneMobius.frame(st,eight,face,StoneEight.v(eight,sp),t,size,band,drawn,F);
                        s.worn.transformPosition(q.set(F.r,F.h,F.f+face*F.thick));
                        Vec3d at=new Vec3d(q.x,q.y,q.z);
                        float fade=F.shown*(float)Math.pow(.62,j);
                        glint(m,at,(.32-.05*j)*big,0,Shape.GLOW,light(.66f*glint*fade,1.2f));
                        if(j==0)glint(m,at,.17*big,t*2.4+k+face,Shape.FLARE,light(glint*fade,1.6f).seed(s.seed+k*7+(small?3:0)+face));
                    }
                    for(int g=0;g<SHEDS;g++){
                        long born=(long)Math.floor(t/SHED)-g;
                        float then=born*SHED,age=t-then;
                        if(then<.35f||age<0||age>=SHED_LIFE)continue;
                        int sd=s.seed+(int)born*31+k*7+(small?101:0)+face*13;
                        float sp=st.circulated(then)+k/(float)packets;
                        sp-=(float)Math.floor(sp-s0);
                        if(sp>s1)continue;
                        StoneMobius.frame(st,eight,face,StoneEight.v(eight,sp),t,size,band,drawn,F);
                        float across=((float)Ease.hash(sd)-.5f)*1.6f*F.half;
                        s.worn.transformPosition(q.set(F.r+F.wr*across,F.h+F.wh*across,F.f+F.wf*across+face*F.thick));
                        double off=SHED_DRIFT*(1-Math.exp(-age/.16f));
                        Vec3d at=new Vec3d(q.x,q.y,q.z).add(out.multiply(off*(.5+Ease.hash(sd+1)))).add(up.multiply(off*(Ease.hash(sd+2)-.5)));
                        float life=age/SHED_LIFE,a2=Ease.smooth(age,0,.03f)*(1-life)*(1-life);
                        glint(m,at,.06*big*(1-.5*life),age*6+(sd&7),Shape.FLARE,light(.9f*glint*F.shown*a2,1.55f).seed(sd));
                    }
                }
            }
        }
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
        float size=st.size(t),band=st.band(t);
        float g=x.weight();int sd=x.seed,face=x.face;
        float la=Ease.smooth(a,0,.012f),kick=la*(float)Math.pow(Math.max(0,1-a/.32f),2);
        var B=StoneEight.BIG;
        // where it met the band, out of the body on that face, and along the band there
        Vec3d hit=at(s.worn,st,B,face,x.contact,0,t,size,band);
        Vec3d out=axis(s.worn,0,0,face);
        Vec3d way=at(s.worn,st,B,face,x.contact+.15f,0,t,size,band).subtract(hit);
        way=way.lengthSquared()<1e-8?axis(s.worn,1,0,0):way.normalize();
        Vec3d front=near(hit.add(out.multiply(.06)),.12);
        double turn=Ease.hash(sd)*Math.PI*2,sc=.95+.45*g;
        float life=a/.45f;
        if(life<1){
            m.sprite(front,1.0*sc,turn,Book.BURST,life,ink(.45f*la).seed(sd));
            m.sprite(front,1.0*sc,turn,Book.BURST,life,light(.9f*la,1.25f).seed(sd));
        }
        if(kick>.003f){
            m.sprite(front,.9*sc,turn*.3,Shape.FLARE,light(.95f*kick,1.65f).seed(sd+1));
            m.sprite(front,1.3*sc,0,Shape.GLOW,light(.5f*kick,1.2f));
            m.sprite(front,.7*sc,turn+1.3,Shape.FLARE_B,light(.8f*kick,1.55f).seed(sd+3));
        }
        // a ring of air where it met it, in the body's own plane
        float rl=a/.38f;
        if(rl<1){
            double R=(.15+.95*sc*Ease.out(rl,0,1))/RING_B_FRONT;
            Vec3d e1=axis(s.worn,1,0,0),e2=axis(s.worn,0,1,0);
            m.plane(hit.add(out.multiply(.05+.3*Ease.out(rl,0,1))),e1.multiply(R),e2.multiply(R),Shape.RING_B,light(.7f*la*(1-rl),1.05f).worn(Ease.smooth(rl,.4f,1),.2f).seed(sd+2));
        }
        // light shot along the eight both ways from there, through its crossing and round the whole of it
        float env=Ease.smooth(a,0,.04f)*(float)Math.exp(-a/.38f)*shown;
        if(env>.01f)for(int side=-1;side<=1;side+=2){
            float head=x.contact+side*StoneMobius.RUN*a;
            along(m,s.worn,st,B,face,t,head,-side*1.2f,size,band,1.3f,light(.95f*env*g,1.45f).seed(sd+5+side));
            glint(m,at(s.worn,st,B,face,head,0,t,size,band),.28*sc,t*5+side,Shape.FLARE,light(.95f*env,1.6f).seed(sd+7+side));
        }
        if(!m.light())return;
        // sparks thrown along the band both ways from where it met it, and off it
        for(int k=0;k<SLIDE_SPARKS;k++){
            int q=sd+k*17;
            float last=.28f+.22f*(float)Ease.hash(q+51);if(a>=last)continue;
            int side=k%2==0?1:-1;
            Vec3d d=way.multiply(side*.9).add(out.multiply(.35+.5*Ease.hash(q+53))).add(0,(Ease.hash(q+57)-.3)*.7,0).normalize();
            double speed=2.8+3.4*Ease.hash(q+59);
            HeavyPunchFx.spark(m,FxToss.over(hit,d.multiply(speed),3.0,17,s.ground+.03,.36,.6),a,last,BLUE,Ease.smooth(a,0,.01f),q,.034);
        }
    }

    /** Wound back into the chest, giving nothing back: a small glint as it closes. */
    private static void wound(FxTex.Mesh m,Shown s){
        var st=s.s;float e=st.since(s.t);if(st.gives()||e<0||e>=WIND)return;
        Vec3d heart=s.heart();
        float g=Ease.window(e,StoneMobius.WIND*.55f,StoneMobius.WIND+.1f,.05f,.15f);
        if(g>.01f)m.sprite(near(heart,.3),.45,e*3,Shape.FLARE,light(.8f*g,1.5f).seed(s.seed+61));
        float r=e/StoneMobius.WIND;
        if(r<1){
            Vec3d e1=axis(s.worn,1,0,0),e2=axis(s.worn,0,1,0);
            double R=(.9-.7*Ease.out(r,0,1))/RING_B_FRONT;
            m.plane(heart,e1.multiply(R),e2.multiply(R),Shape.RING_B,light(.45f*(1-r),1.05f).seed(s.seed+62));
        }
    }

    /** As it gives back: flung out as a ring of light to its reach, and all it took in with it. */
    private static void burst(FxTex.Mesh m,Shown s){
        var st=s.s;if(!st.gives())return;
        float e=st.since(s.t);if(e<0||e>=BURST)return;
        int seed=s.seed+97;Vec3d chest=s.chest(),level=chest,heart=s.heart();
        float strong=.65f+.35f*Math.min(1,st.back()/30f);
        float on=Ease.smooth(e,0,.02f),kick=on*(float)Math.pow(Math.max(0,1-e/.4f),2);
        float K=Ease.out(e,0,StoneMobius.FLING*1.15f);
        double turn=Ease.hash(seed)*Math.PI*2;
        Vec3d front=s.drawn?near(heart,.4):chest;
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

    /**
     * Where a point of eight {@code e}'s band on face {@code face} is in the world: {@code v} along it, {@code across} it,
     * on its face away from the body; drawn a little toward the eye (LIFT, as the strip's own light is).
     */
    private static Vec3d at(Matrix4f to,StoneMobius.Strip st,StoneEight.Shape e,int face,float v,float across,float t,float size,float band){
        StoneMobius.frame(st,e,face,v,t,size,band,1,AT);
        float off=across*AT.half,w=AT.thick;
        var q=to.transformPosition(new Vector3f(AT.r+AT.wr*off+AT.qr*w,AT.h+AT.wh*off+AT.qh*w,AT.f+AT.wf*off+AT.qf*w));
        return near(new Vec3d(q.x,q.y,q.z),LIFT);
    }
    /** A way in the strip's own space, as the world has it (of unit length). */
    private static Vec3d axis(Matrix4f to,float r,float h,float f){
        var v=to.transformDirection(new Vector3f(r,h,f));
        double l=Math.sqrt(v.x*v.x+v.y*v.y+v.z*v.z);
        return l<1e-6?new Vec3d(r,h,f):new Vec3d(v.x/l,v.y/l,v.z/l);
    }
    /** A stroke of light lying on eight {@code e}'s band, from {@code length} (radians of v) behind {@code head} (its sign the way back) to it, {@code share} of the band's half width each way. */
    private static void along(FxTex.Mesh m,Matrix4f to,StoneMobius.Strip st,StoneEight.Shape e,int face,float t,float head,float length,float size,float band,float share,Paint p){
        int n=16;Vec3d[] lo=new Vec3d[n],hi=new Vec3d[n];
        for(int i=0;i<n;i++){
            float v=head+length*(1-i/(float)(n-1));
            lo[i]=at(to,st,e,face,v,-share,t,size,band);
            hi[i]=at(to,st,e,face,v,share,t,size,band);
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
