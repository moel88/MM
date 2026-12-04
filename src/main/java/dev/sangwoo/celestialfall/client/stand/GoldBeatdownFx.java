package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.GoldExperienceStance;
import dev.sangwoo.celestialfall.client.EffectMesh;
import dev.sangwoo.celestialfall.client.KagenoFire;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import dev.sangwoo.celestialfall.client.stand.GoldBeatdown.Beat;
import dev.sangwoo.celestialfall.client.stand.StandBeatdown.Body;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import dev.sangwoo.celestialfall.client.vfx.FxLayer;
import dev.sangwoo.celestialfall.client.vfx.FxSolids;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import static dev.sangwoo.celestialfall.client.stand.GoldBeatdown.*;
import static dev.sangwoo.celestialfall.client.stand.GoldBeatdownCamera.*;
import static dev.sangwoo.celestialfall.client.stand.GoldRushFx.*;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.burst;
import static dev.sangwoo.celestialfall.stand.GoldExperienceStance.*;

/**
 * What Gold Experience's beatdown looks like besides its bodies, on the effect layer with the muda rush's (StandRushFx
 * draws it), nothing over the whole screen (but for what CinematicHud draws: the lines down the eyes' sides, the black,
 * the lines into the last blow).
 * <p>
 * (2.161.0, the remake: "이 영상처럼", the user's video of the scene made over in Minecraft; its reading answered
 * "배경만 실제 월드 그대로": its shots and its effects, the world behind them) The video's, in place of 2.150.0's golden
 * light that whitened the whole frame: where every fist lands on the one struck a bubble swells, clear with a white rim
 * (a glass ball, a little dark inside on the side away from the light), blood flies off them in dark red bits and
 * pale gold bits off the stand's arms, white lines of air run along the fists; the close shots have white lines
 * falling past them; from their eyes, white and black lines run at the lens off the stand, a green light by its side,
 * and twice a white flash behind it as a great arm comes round; through the "WRYYY" every fist rings them round with
 * white and the bits fly up; high up, white swirls of air wrap round them; the last blow's light gathers into the drawn
 * fist and lands in the biggest bubble and rings. The opening punch: light gathers into the drawn fist and trails it,
 * and it lands in a bubble (blue on a guard it breaks). As they fly and come down (the end as it was): a trail of
 * light after them, rings over the ground, dust and chunks of the floor. Each lights the world round it, a little.
 * All of it follows the bodies as the cutscene shows them, on the beatdown's clock.
 */
public final class GoldBeatdownFx {
    /** A beatdown near the camera this frame: its clock and the stand's body as drawn. */
    record Shown(Beat b,float t,StandPresence.Body stand){}
    private static final List<Shown> FRAME=new ArrayList<>();
    private static Vec3d eye=Vec3d.ZERO;
    private GoldBeatdownFx(){}
    static final Vec3d UP=new Vec3d(0,1,0);
    /** The video's colours: the bubbles' rim, the dark inside them, blood, the stand's bits, the green light by it. */
    static final int RIM=0xf6faff,DARK=0x0e1626,BLOOD=0x6b0d10,BLOOD_LIGHT=0x9a1a1a,BIT_PALE=0xf2e6a0,BIT_GOLD=0xd8b040,BIT_GREEN=0xa8d070,TEAL=0x3ee6c4,LEAF=0x6cff58;
    /** How long a fist's bubble stays (seconds), and how big it is at their face, chest or belly (blocks, its radius). */
    static final float BUBBLE=.17f;
    static final double[] BUBBLE_SIZE={.36,.27,.32};

    static boolean prepare(MinecraftClient mc,float delta,Vec3d camera){
        FRAME.clear();eye=camera;
        if(mc.world==null)return false;
        for(var b:GoldBeatdown.all()){
            float t=b.age(delta);
            if(t<0||t>b.over()+1.6f)continue;
            Vec3d at=b.scene?b.from:null;
            if(at==null){var user=mc.world.getPlayerByUuid(b.user);if(user==null)continue;at=user.getPos();}
            if(at.squaredDistanceTo(camera)>96*96)continue;
            FRAME.add(new Shown(b,t,GoldPresence.body(b.user)));
        }
        return !FRAME.isEmpty();
    }

    // ───────────────────────────── where ─────────────────────────────

    static Vec3d way(Beat b,float t){
        double l=Math.toRadians(lean(b,t));
        return b.f.multiply(Math.cos(l)).add(0,Math.sin(l),0);
    }
    /** The stand's right fist where it is drawn at {@code t} in the punch's stances (the opening punch and the last blow). */
    static Vec3d fist(Shown s,float t){
        var body=s.stand;if(body==null)return null;
        float[] w=new float[NAMES.size()];stances(s.b,t,w);
        float size=armSize(s.b,t);double a=0,rt=0,up=0,sum=0;
        for(int st:new int[]{GUARD,OVER_WIND,OVER_PUNCH,FINISH_WIND,FINISH,PULL_BACK,PULL_LOAD,THROW_1,THROW_2,THROW_3,GoldExperienceStance.BLOW}){
            if(w[st]<=0)continue;
            float[] f=GoldRush.grown(s.b.skin,st,1,size);a+=f[0]*w[st];rt+=f[1]*w[st];up+=f[2]*w[st];sum+=w[st];
        }
        if(sum<=.2)return null;
        a/=sum;rt/=sum;up/=sum;
        // tipped as the stand leans about its waist
        double waist=s.b.skin.waist,l=Math.toRadians(-lean(s.b,t)),q=up-waist;
        Vec3d f=StandPunchFx.way(body.yaw()),r=StandPunchFx.right(f);
        return body.at().add(f.multiply(a*Math.cos(l)+q*Math.sin(l))).add(r.multiply(rt)).add(0,waist+q*Math.cos(l)-a*Math.sin(l),0);
    }
    /** Where the rush's fist {@code k} lands on the one struck: on their front at their face, chest or belly, a little to the side it comes in on, as they are when it lands. */
    static Vec3d spot(Beat b,int k){
        int seed=b.seed+k*7919,h=fistHeight(fistStance(b,k));
        double up=(h==1?1.6:h==0?1.3:.95)+(Ease.hash(seed+6)-.5)*.14,rt=fistSide(k)*.08+(Ease.hash(seed+5)-.5)*.16;
        Body v=victim(b,fistAt(k));
        return point(b,v,-.3,up).add(b.r.multiply(rt));
    }
    /** How much what is at {@code p} shows from where the camera is: none right in front of it (a shot from the one struck's eyes), all from a block on. */
    static float near(Vec3d p){return Ease.smooth((float)p.distanceTo(eye),.45f,1.1f);}
    /** The same for the bubbles, which the close shots have big in the frame: none only right at the lens. */
    static float nearBubble(Vec3d p){return Ease.smooth((float)p.distanceTo(eye),.2f,.42f);}
    /**
     * (2.161.0) Where a thing on the one struck's body is drawn: brought toward the eye by up to {@code most} blocks
     * (never more than 40% of the way), so it does not melt into the body behind it (the effect layer fades what is
     * drawn within LAYER_SOFT of the world, and the first take's bubbles were all but gone into them).
     */
    static Vec3d lifted(Vec3d p,double most){
        double d=p.distanceTo(eye);if(d<1e-4)return p;
        return p.add(eye.subtract(p).multiply(Math.min(most,.4*d)/d));
    }
    /** How big a fist's bubble is at {@code p} (its radius, blocks): for its own cutscene's camera as big in the frame whatever its lens and however near (the video's: ABOUT of the frame's half-height), else BUBBLE_SIZE's. */
    static double bubbleSize(Beat b,float t,Vec3d p,int height){
        if(GoldBeatdown.cinematic()!=b)return BUBBLE_SIZE[height];
        double fov=GoldBeatdownCamera.at(b,Math.min(t,b.over())).fov();
        return ABOUT*p.distanceTo(eye)*Math.tan(Math.toRadians(fov/2));
    }
    /** How big the bubbles are in the cutscene's frame (its half-height). */
    static final double ABOUT=.36;
    /**
     * (2.161.3) Half the frame's height at {@code p} (blocks) for its own cutscene's camera (in the close shot of the
     * stand's face as it winds up its last blow it is a fifth of a block); for anyone else's, a gameplay camera's at a few
     * blocks.
     */
    static double frame(Beat b,float t,Vec3d p){
        if(GoldBeatdown.cinematic()!=b)return 2.4;
        double fov=GoldBeatdownCamera.at(b,Math.min(t,b.over())).fov();
        return p.distanceTo(eye)*Math.tan(Math.toRadians(fov/2));
    }
    static float burstAlpha(float t,float at,float life){
        if(t<at-.01f||t>at+life)return 0;
        return Ease.smooth(t,at-.006f,at+.012f)*(float)Math.pow(1-Ease.unit(t,at,at+life),.7);
    }
    /** Where the last blow lands on the one struck: their face. */
    static Vec3d finalAt(Beat b){return point(b,launch(b),-.3,1.5+(FACE_AT-1.5)*over(b,FINAL-1e-4f));}
    /** Where the opening punch landed: on whom it met (the cutscene's one struck as they stood; anyone else where the fist stopped). */
    static Vec3d punchAt(Shown s){
        var b=s.b;
        if(b.scene)return b.victimFrom.add(0,1.25,0).subtract(b.f.multiply(.3));
        return fist(s,CUT);
    }

    // ───────────────────────────── the video's shapes ─────────────────────────────

    /** Two directions across the view at {@code p}: to the left of the frame and up it (StandPunchFx's star's). */
    static Vec3d[] across(EffectMesh m,Vec3d p){
        Vec3d n=m.camera().subtract(p);if(n.lengthSquared()<1e-8)n=UP;n=n.normalize();
        Vec3d u=n.crossProduct(UP);if(u.lengthSquared()<1e-4)u=new Vec3d(1,0,0);u=u.normalize();
        return new Vec3d[]{u,u.crossProduct(n).normalize()};
    }
    /** Where the light falls on a bubble from (radians round it from the left of the frame: its upper left), a little different for each. */
    static double light(int seed){return Math.PI*.25+(Ease.hash(seed+3)-.5)*.5;}
    /** One annulus of a bubble from radius {@code r0} to {@code r1}, its alpha from {@code a0} to {@code a1} times the shade round it. */
    static void band(EffectMesh m,Vec3d p,Vec3d u,Vec3d v,double r0,double r1,float a0,float a1,int rgb,float alpha,double light,double toward,double power){
        int n=32;
        for(int i=0;i<n;i++){
            double c0=2*Math.PI*i/n,c1=2*Math.PI*(i+1)/n;
            float s0=shade(c0,light,toward,power),s1=shade(c1,light,toward,power);
            Vec3d d0=u.multiply(Math.cos(c0)).add(v.multiply(Math.sin(c0))),d1=u.multiply(Math.cos(c1)).add(v.multiply(Math.sin(c1)));
            m.vertex(p.add(d0.multiply(r0)),rgb,alpha*a0*s0);m.vertex(p.add(d1.multiply(r0)),rgb,alpha*a0*s1);
            m.vertex(p.add(d1.multiply(r1)),rgb,alpha*a1*s1);m.vertex(p.add(d0.multiply(r1)),rgb,alpha*a1*s0);
        }
    }
    /** How much of a bubble's band shows at {@code c} round it: brightest toward its light ({@code toward} 1), or away from it ({@code toward} -1). */
    static float shade(double c,double light,double toward,double power){
        double k=Math.cos(c-light)*toward;
        return (float)(toward>0?.55+.45*Math.pow(.5+.5*k,power):Math.pow(Math.max(0,k),power));
    }
    /**
     * A fist's bubble (the video's): a clear ball with a white rim, thick toward its light, a faint white haze over it
     * and dark inside on the side away from the light, at {@code p}, {@code radius} big.
     */
    static void bubble(EffectMesh m,Vec3d p,double radius,float a,int seed){
        if(a<=.004f||radius<=0)return;
        Vec3d q=lifted(p,.4);radius*=q.distanceTo(eye)/Math.max(1e-4,p.distanceTo(eye));p=q;
        var x=across(m,p);Vec3d u=x[0],v=x[1];double l=light(seed);
        // the haze over it, the dark away from the light, the rim
        band(m,p,u,v,0,.86*radius,.07f,.1f,RIM,a,l,1,1);
        band(m,p,u,v,.38*radius,.8*radius,0,.34f,DARK,a,l,-1,1.6);
        band(m,p,u,v,.8*radius,.93*radius,.34f,0,DARK,a,l,-1,1.6);
        band(m,p,u,v,.6*radius,.9*radius,0,.5f,RIM,a,l,1,2);
        band(m,p,u,v,.9*radius,radius,.5f,.95f,RIM,a,l,1,1.4);
        band(m,p,u,v,radius,1.07*radius,.95f,0,RIM,a,l,1,1.4);
    }
    /** A bubble's shine: a small light toward its light and a thin bright arc along its rim there. */
    static void shine(EffectMesh m,Vec3d p,double radius,float a,int seed){
        if(a<=.004f||radius<=0)return;
        Vec3d q=lifted(p,.4);radius*=q.distanceTo(eye)/Math.max(1e-4,p.distanceTo(eye));p=q;
        var x=across(m,p);Vec3d u=x[0],v=x[1];double l=light(seed);
        Vec3d d=u.multiply(Math.cos(l)).add(v.multiply(Math.sin(l)));
        m.softDisc(p.add(d.multiply(.55*radius)),.2*radius,0xffffff,.6f*a);
        for(int i=-5;i<5;i++){
            double c0=l+i*.12,c1=l+(i+1)*.12;float fade=1-Math.abs(i+.5f)/5.5f;
            Vec3d p0=p.add(u.multiply(Math.cos(c0)*.95*radius)).add(v.multiply(Math.sin(c0)*.95*radius));
            Vec3d p1=p.add(u.multiply(Math.cos(c1)*.95*radius)).add(v.multiply(Math.sin(c1)*.95*radius));
            m.line(p0,p1,.035*radius,0xffffff,.55f*a*fade);
        }
    }
    /** A small square bit (blood, or off the stand's arms), turned {@code spin} round the view, {@code size} across. */
    static void bit(EffectMesh m,Vec3d p,double size,double spin,int rgb,float a){
        if(a<=.004f)return;
        Vec3d q=lifted(p,.25);size*=q.distanceTo(eye)/Math.max(1e-4,p.distanceTo(eye));p=q;
        var x=across(m,p);Vec3d u=x[0],v=x[1];
        Vec3d s=u.multiply(Math.cos(spin)).add(v.multiply(Math.sin(spin))).multiply(size*.5),t=u.multiply(-Math.sin(spin)).add(v.multiply(Math.cos(spin))).multiply(size*.5);
        m.quad(p.add(s).add(t),p.subtract(s).add(t),p.subtract(s).subtract(t),p.add(s).subtract(t),rgb,a);
    }
    /** A swirl of air: an arc round {@code c} in the plane of {@code u} and {@code v}, from angle {@code from} through {@code sweep}, widest in its middle, sharp at its ends. */
    static void swirl(EffectMesh m,Vec3d c,Vec3d u,Vec3d v,double radius,double from,double sweep,double width,int rgb,float a){
        if(a<=.004f)return;
        int n=16;
        for(int i=0;i<n;i++){
            double s0=(double)i/n,s1=(double)(i+1)/n,c0=from+sweep*s0,c1=from+sweep*s1;
            double w0=width*Math.sin(Math.PI*s0),w1=width*Math.sin(Math.PI*s1);
            Vec3d d0=u.multiply(Math.cos(c0)).add(v.multiply(Math.sin(c0))),d1=u.multiply(Math.cos(c1)).add(v.multiply(Math.sin(c1)));
            m.quad(c.add(d0.multiply(radius-w0*.5)),c.add(d1.multiply(radius-w1*.5)),c.add(d1.multiply(radius+w1*.5)),c.add(d0.multiply(radius+w0*.5)),rgb,a);
        }
    }

    // ───────────────────────────── the passes ─────────────────────────────

    /** Drawn over the world as they are (the video's white, its dark, its bits): the bubbles, the lines, the rings, the swirls. */
    static void alpha(EffectMesh m){
        for(var s:FRAME){
            var b=s.b;float t=s.t;
            openerBubble(m,s,t);
            if(!b.scene)continue;
            rush(m,s,t);
            heavyInk(m,s,t);
            impactInk(m,s,t);
            lines(m,s,t);
            wryRings(m,s,t);
            swirls(m,s,t);
            lastBubble(m,s,t);
        }
    }
    /** Light added over them: the gathering of the punches, the bubbles' shine, the green light by the stand, its flashes, the trail as they fly, the rings where they come down. */
    static void additive(EffectMesh m){
        for(var s:FRAME){
            var b=s.b;float t=s.t;
            opener(m,s,t);
            if(!b.scene)continue;
            shines(m,s,t);
            rushLight(m,s,t);
            heavyLight(m,s,t);
            glows(m,s,t);
            wryRise(m,s,t);
            last(m,s,t);
            charge(m,s,t);
            strikeLight(m,s,t);
            impact(m,s,t);
            blastAway(m,s,t);
        }
    }

    /** Light gathered into a drawn fist at {@code q}, {@code c} of the way charged. */
    static void gather(EffectMesh m,Vec3d q,Vec3d w,float t,float c,int seed,double size){
        Vec3d r=StandPunchFx.right(w),up=StandPunchFx.up(w,r);
        float pulse=.5f+.5f*(float)Math.sin(t*Math.PI*2*(3+5*c));
        m.softDisc(q,(.22+.06*pulse)*size,GOLD,.3f*c);m.star(q,(.1+.08*c)*size,WHITE,.45f*c);
        for(int k=0;k<10;k++){
            double u=(t*(2.2+1.4*Ease.hash(k*7+seed))+Ease.hash(k*13))%1;
            double a=Ease.hash(k*5+1)*Math.PI*2,e=(Ease.hash(k*11+2)-.5)*2.2;
            Vec3d d=r.multiply(Math.cos(a)*Math.cos(e)).add(up.multiply(Math.sin(e))).add(w.multiply(Math.sin(a)*Math.cos(e)));
            Vec3d at=q.add(d.multiply((.15+.85*(1-u))*size));
            m.needle(at,at.subtract(d.multiply(.18+.1*u)),.03,.45,k%2==0?WHITE:PALE,(float)(c*u*.7));
        }
    }
    /** The opening punch: light gathers into the drawn fist and trails it as it is thrown. */
    static void opener(EffectMesh m,Shown s,float t){
        var b=s.b;if(t>CUT+.5f)return;
        boolean stopped=!Float.isNaN(b.stopped);
        float c=Ease.smooth(t,.06f,.4f)*(1-strike(t))*(stopped?1-Ease.smooth(t,b.stopped,b.stopped+STOPPED):1);
        Vec3d q=fist(s,stopped?Math.min(t,b.stopped):t);
        if(c>0&&q!=null)gather(m,q,b.f,t,c,b.seed,1);
        if(!stopped&&t>LOAD&&t<CUT+.1f&&q!=null){
            float a=Ease.smooth(t,LOAD+.03f,LOAD+.09f)*(1-Ease.smooth(t,CUT,CUT+.1f));
            Vec3d from=fist(s,LOAD);
            if(a>0&&from!=null){
                Vec3d along=q.subtract(from);
                if(along.lengthSquared()>1e-4){
                    Vec3d tail=from.add(along.multiply(.1));
                    m.softTaper(tail,q,.015,.22,GOLD,.45f*a);m.needle(tail,q,.07,.85,WHITE,.4f*a);
                }
            }
        }
        float a=burstAlpha(t,CUT,.22f);
        if(a<=0||stopped||!b.landed())return;
        Vec3d p=punchAt(s);if(p!=null)shine(m,p,.48,a*near(p),b.seed);
    }
    /** Where the opening punch lands: a bubble (a guard it breaks: blue rings and sparks), white lines of air on along it. */
    static void openerBubble(EffectMesh m,Shown s,float t){
        var b=s.b;if(t>CUT+.4f||!Float.isNaN(b.stopped)||!b.landed())return;
        float a=burstAlpha(t,CUT,.26f);if(a<=0)return;
        Vec3d p=punchAt(s);if(p==null)return;a*=near(p);
        float u=Ease.unit(t,CUT,CUT+.26f);
        if(b.met<0){bubble(m,p,.22+.12*Ease.out(u,0,.5f),.7f*a,b.seed);return;}
        if(b.broke){
            FxLib.ringPlane(m,p,b.r,UP,.3+.8*Ease.out(u,0,1),.07,GUARD_BLUE,.85f*a);
            for(int k=0;k<10;k++){
                double ang=Ease.hash(b.seed+k*5)*Math.PI*2;Vec3d d=b.f.multiply(-.4).add(b.r.multiply(Math.cos(ang))).add(UP.multiply(Math.sin(ang))).normalize();
                Vec3d at=p.add(d.multiply(.2+.8*Ease.out(u,0,.6f)));m.needle(at,at.add(d.multiply(.22)),.04,.4,k%2==0?WHITE:GUARD_LIGHT,a);
            }
            return;
        }
        bubble(m,p,.38+.12*Ease.out(u,0,.4f),a,b.seed);
        for(int k=0;k<8;k++){
            double ang=Ease.hash(b.seed+k*5)*Math.PI*2,spread=.2+.5*Ease.hash(b.seed+k*7);
            Vec3d d=b.f.add(b.r.multiply(Math.cos(ang)*spread)).add(UP.multiply(Math.sin(ang)*spread)).normalize();
            Vec3d at=p.add(d.multiply(.3+1.4*Ease.out(u,0,.6f)));
            m.needle(at,at.add(d.multiply(.5)),.03,.4,RIM,.8f*a);
        }
    }
    /** The rush: every fist's bubble where it lands, blood off them, pale gold bits off the stand's arms. */
    static void rush(EffectMesh m,Shown s,float t){
        var b=s.b;
        // (2.161.2) on the clock the bodies are posed on (held still on each heavy fist: GoldBeatdown.posed)
        float real=t;t=posed(t);
        int n=fists(t);if(n<=0||t>WIND+.5f)return;
        for(int k=Math.max(0,n-6);k<n;k++){
            float age=t-fistAt(k);if(age<0)continue;
            int seed=b.seed+k*131,h=fistHeight(fistStance(b,k)),weight=weight(k);
            Vec3d at=spot(b,k);
            // (2.161.2) a heavy fist's bubble is bigger, and stays as long as the hit-stop holds it
            float life=BUBBLE+(weight>0?.06f:0);
            if(age<life){
                float u=age/life,a=Ease.smooth(age,0,.012f)*(float)Math.pow(1-u,.6)*nearBubble(at);
                double size=bubbleSize(b,real,at,h)*(.85+.3*Ease.hash(seed+5))*(.78+.22*Ease.out(u,0,.35f))*(weight==2?1.6:weight==1?1.35:1);
                bubble(m,at,size,a,seed);
            }
            // blood: three dark red bits flung off them, falling (2.161.2: eight off a heavy fist)
            if(age<.42f){
                Vec3d w=way(b,fistAt(k));
                for(int j=0;j<(weight>0?8:3);j++){
                    int q=seed+j*29;double az=(Ease.hash(q)-.5)*2.6,el=(Ease.hash(q+1)-.2)*1.6,speed=1.6+2.2*Ease.hash(q+2);
                    Vec3d d=w.multiply(-.35).add(b.r.multiply(Math.sin(az))).add(UP.multiply(Math.sin(el))).add(w.multiply(Math.cos(az)*.6)).normalize();
                    Vec3d p=at.add(d.multiply(speed*age)).add(0,-3.2*age*age,0);
                    bit(m,p,.035+.04*Ease.hash(q+3),age*(6+8*Ease.hash(q+4)),j==0?BLOOD_LIGHT:BLOOD,(1-age/.42f)*near(p));
                }
            }
            // pale gold bits off the stand's arm, flying on past them along the fist
            if(age<.32f){
                Vec3d w=way(b,fistAt(k));
                for(int j=0;j<2;j++){
                    int q=seed+j*53+7;double side=(Ease.hash(q)-.5)*.8,lift=(Ease.hash(q+1)-.5)*.7;
                    Vec3d d=w.add(b.r.multiply(side)).add(UP.multiply(lift)).normalize();
                    Vec3d p=at.subtract(w.multiply(.5)).add(d.multiply((1.2+1.8*Ease.hash(q+2))*age*3));
                    bit(m,p,.045+.045*Ease.hash(q+3),age*9,j==0?BIT_PALE:(Ease.hash(q+4)<.5?BIT_GOLD:BIT_GREEN),(1-age/.32f)*.95f*near(p));
                }
            }
        }
    }
    /**
     * The white lines of air: along the fists past the one struck through the rush (the video's diagonal lines), falling
     * past them through the close shots and high up (its vertical ones); from their eyes, white and black lines at the
     * lens off the stand.
     */
    static void lines(EffectMesh m,Shown s,float t){
        var b=s.b;float on=barrage(t);if(on<=0)return;
        Vec3d w=way(b,t),r=b.r,up=StandPunchFx.up(w,r);
        Vec3d c=chest(b,victim(b,t,false));
        boolean falling=t>=C_CLOSE&&t<C_EYES||t>=C_OVER&&t<C_WIND;
        boolean eyes=t>=C_EYES&&t<C_WRY;
        for(int k=0;k<18;k++){
            float period=.16f+.1f*(float)Ease.hash(k*7+b.seed),phase=(float)Ease.hash(k*11+b.seed)*period;
            float u=((t+phase)%period)/period;
            double side=(Ease.hash(k*13+b.seed)-.5)*2.2,lift=(Ease.hash(k*17+b.seed)-.5)*2.0,len=.5+.8*Ease.hash(k*19+b.seed);
            Vec3d from,dir;
            if(falling){from=c.add(r.multiply(side)).add(b.f.multiply(-.6-.5*Ease.hash(k*23+b.seed))).add(0,1.6-3.4*u,0);dir=new Vec3d(0,-1,0);}
            else if(eyes){Vec3d sp=standPoint(b,t,.3,b.skin.chest);from=sp.add(r.multiply(side*1.3)).add(UP.multiply(lift*1.1)).add(w.multiply(-.4+3.0*u));dir=w;}
            else{from=c.add(r.multiply(side)).add(up.multiply(lift)).add(w.multiply(-1.4+3.4*u));dir=w;}
            float a=on*(float)Math.sin(Math.PI*u)*.75f*near(from);
            boolean dark=eyes&&k%3==0;
            m.needle(from,from.add(dir.multiply(len)),dark?.07:.028,dark?.5:.6,dark?DARK:RIM,dark?a*.8f:a);
        }
    }
    /** "WRYYY": every fist rings them round with white where it lands, and the bits fly up. */
    static void wryRings(EffectMesh m,Shown s,float t){
        // (2.161.3) on through the shot over them, the fists rained down on them
        var b=s.b;if(t<WRY-.05f||t>WIND+.3f)return;
        int n=fists(t);Vec3d w=way(b,t),r=b.r,across=StandPunchFx.up(w,r);
        for(int k=Math.max(0,n-4);k<n;k++){
            float at=fistAt(k);if(at<WRY)continue;
            float age=t-at,life=.22f;if(age<0||age>=life)continue;
            float u=age/life;Vec3d p=lifted(spot(b,k).add(w.multiply(.12)),.35);
            FxLib.ringPlane(m,p,r,across,.24+.36*Ease.out(u,0,1),.045*(1-.5*u),RIM,.9f*(1-u)*near(p));
        }
        // the bits flying up past them
        if(t<WRY_END+.3f)for(int k=0;k<14;k++){
            float period=.45f+.3f*(float)Ease.hash(k*7+b.seed+5),u=((t+(float)Ease.hash(k*11+b.seed)*period)%period)/period;
            Vec3d c=chest(b,victim(b,t,false));
            Vec3d p=c.add(r.multiply((Ease.hash(k*13+b.seed)-.5)*1.8)).add(b.f.multiply((Ease.hash(k*17+b.seed)-.5)*1.2)).add(w.multiply(-1.6+3.4*u));
            float a=(float)Math.sin(Math.PI*u)*Ease.smooth(t,WRY,WRY+.2f)*(1-Ease.smooth(t,WRY_END-.2f,WRY_END+.3f))*near(p);
            bit(m,p,.05+.05*Ease.hash(k*19+b.seed),t*(3+5*Ease.hash(k*23+b.seed)),k%3==0?BIT_GREEN:k%3==1?BIT_PALE:BIT_GOLD,a);
        }
    }
    /** High up, from the video's 24.8 s: white swirls of air wrap round them, round and round. */
    static void swirls(EffectMesh m,Shown s,float t){
        var b=s.b;float from=vid(24.8f);if(t<from-.1f||t>WIND+.25f)return;
        float on=Ease.smooth(t,from-.1f,from+.15f)*(1-Ease.smooth(t,WIND-.1f,WIND+.25f));
        Vec3d c=chest(b,victim(b,t,false)),w=way(b,t),r=b.r,across=StandPunchFx.up(w,r);
        for(int k=0;k<4;k++){
            float period=.32f+.08f*k,u=((t-from+k*period*.37f)%period)/period;if(u<0)u+=1;
            double tilt=(k-1.5)*.35,spinAt=(k*1.7+t*(9+2*k))%(Math.PI*2);
            Vec3d uu=r.multiply(Math.cos(tilt)).add(w.multiply(Math.sin(tilt))),vv=across;
            swirl(m,c.add(w.multiply(-.1+.15*k)),uu,vv,.55+.18*k+.25*u,spinAt,1.6+.8*u,.09+.05*(1-u),RIM,.5f*on*(float)Math.sin(Math.PI*u)*near(c));
        }
    }
    /** The last blow: it lands in the biggest bubble, rings racing on along it. */
    static void lastBubble(EffectMesh m,Shown s,float t){
        var b=s.b;if(t<FINAL-.01f||t>FINAL+.5f)return;
        Vec3d p=finalAt(b),w=way(b,FINAL),r=b.r,up=StandPunchFx.up(w,r);
        float a=burstAlpha(t,FINAL,.4f),u=Ease.unit(t,FINAL,FINAL+.4f);
        bubble(m,p,.62+.3*Ease.out(u,0,.4f),a*nearBubble(p),b.seed+31);
        for(int k=0;k<4;k++){
            float at=FINAL+.025f*k,v=Ease.unit(t,at,at+.34f);if(t<at||v>=1)continue;
            Vec3d o=p.add(w.multiply(.2+(1.1+1.2*k)*Ease.out(t,at,at+.34f)));
            FxLib.ringPlane(m,o,r,up,.35+(.8+.3*k)*Ease.out(t,at,at+.3f),.07,RIM,.85f*(1-v)*Ease.smooth(t,at,at+.015f)*near(o));
        }
        for(int k=0;k<16;k++){
            double ang=Ease.hash(b.seed+k*5)*Math.PI*2,spread=.15+.45*Ease.hash(b.seed+k*7);
            Vec3d d=w.add(r.multiply(Math.cos(ang)*spread)).add(up.multiply(Math.sin(ang)*spread)).normalize();
            Vec3d at=p.add(d.multiply(.4+3.2*Ease.out(u,0,.6f)));
            m.needle(at,at.add(d.multiply(.9)),.04,.35,RIM,.8f*a*near(at));
        }
    }
    /** The bubbles' shine. */
    static void shines(EffectMesh m,Shown s,float t){
        var b=s.b;float real=t;t=posed(t);
        int n=fists(t);if(n<=0||t>WIND+.5f)return;
        for(int k=Math.max(0,n-3);k<n;k++){
            int weight=weight(k);float life=BUBBLE+(weight>0?.06f:0);
            float age=t-fistAt(k);if(age<0||age>=life)continue;
            int seed=b.seed+k*131,h=fistHeight(fistStance(b,k));Vec3d at=spot(b,k);
            float u=age/life,a=Ease.smooth(age,0,.012f)*(float)Math.pow(1-u,.6)*nearBubble(at);
            shine(m,at,bubbleSize(b,real,at,h)*(.85+.3*Ease.hash(seed+5))*(.78+.22*Ease.out(u,0,.35f))*(weight==2?1.6:weight==1?1.35:1),a,seed);
        }
    }
    // ───────────────────────────── (2.161.2) the heavy fists ─────────────────────────────

    /** (2.161.2) The heavy fists' colours: their bursts' white heart and pale rim, and the ink round them. */
    static final int HEART=0xffffff,PALE_RIM=0xe2fff6,HEAVY_INK=0x0b1420;
    /** (2.161.2) The heavy fists that show at {@code t}: the last few landed, each with how long ago (real seconds) and its weight. */
    static List<float[]> heavies(float t){
        var list=new ArrayList<float[]>();
        int i=lastHeavy(t+.01f);
        for(int j=Math.max(0,i-2);j<=i;j++){float age=t-fistAt(HEAVY[j]);if(age>-.01f&&age<.42f)list.add(new float[]{HEAVY[j],age,WEIGHT[j]});}
        return list;
    }
    /** (2.161.2) How big a heavy fist's burst is at {@code p} (its radius): as big in the frame for the cutscene's camera as the bubbles are, more. */
    static double heavySize(Beat b,float t,Vec3d p,int weight){return (weight==2?1.5:1.15)*bubbleSize(b,t,p,0)/BUBBLE_SIZE[0]*.42;}
    /**
     * (2.161.2) A heavy fist's ink: a dark edge for its burst of light (read against a bright sky), a dark shock ring
     * opening round it across the view and dark lines thrown out of it.
     */
    static void heavyInk(EffectMesh m,Shown s,float t){
        var b=s.b;if(t>WIND+.5f)return;
        for(var h:heavies(t)){
            int k=(int)h[0],weight=(int)h[2];float age=h[1];
            Vec3d p=lifted(spot(b,k),.45);double r=heavySize(b,t,p,weight);
            float a=burstAlpha(t,t-age,.2f)*nearBubble(p);
            if(a>0)burst(m,p,r*(1+.25*Ease.out(age,0,.08f))*1.12,.34,12+2*weight,b.seed+k*37,HEAVY_INK,HEAVY_INK,.8f*a,.8f*a);
            var x=across(m,p);Vec3d u=x[0],v=x[1];
            float ur=Ease.unit(age,0,.26f);
            if(ur<1)FxLib.ringPlane(m,p,u,v,r*(.5+2.4*Ease.out(age,0,.24f)),.055*r*(1-.5*ur)+.01,HEAVY_INK,.55f*(1-ur)*Ease.smooth(age,-.01f,.01f));
            // the lines thrown out of it, across the view
            float ul=Ease.unit(age,0,.2f);
            if(ul<1)for(int j=0;j<10+4*weight;j++){
                double ang=Ease.hash(b.seed+k*53+j*7)*Math.PI*2,len=(.6+.7*Ease.hash(b.seed+k*13+j))*r;
                Vec3d d=u.multiply(Math.cos(ang)).add(v.multiply(Math.sin(ang)));
                Vec3d from=p.add(d.multiply(r*(.55+1.6*Ease.out(age,0,.18f))));
                m.needle(from,from.add(d.multiply(len)),.06*r,.5,HEAVY_INK,.6f*(1-ul)*Ease.smooth(age,-.01f,.01f));
            }
        }
    }
    /** (2.161.2) A heavy fist's light: a white burst on its ink, a flash round it, a white shock ring, white lines thrown out of it. */
    static void heavyLight(EffectMesh m,Shown s,float t){
        var b=s.b;if(t>WIND+.5f)return;
        for(var h:heavies(t)){
            int k=(int)h[0],weight=(int)h[2];float age=h[1];
            Vec3d p=lifted(spot(b,k),.45);double r=heavySize(b,t,p,weight);
            float a=burstAlpha(t,t-age,.2f)*nearBubble(p);
            if(a>0){
                burst(m,p,r*(1+.25*Ease.out(age,0,.08f)),.34,12+2*weight,b.seed+k*37,HEART,PALE_RIM,.75f*a,.8f*a);
                m.star(p,r*.45,HEART,.45f*a);
                // (a soft glow about it, not the screen white: it is there for a frame or two)
                m.softDisc(p,r*(1.05+.45*Ease.out(age,0,.15f)),PALE_RIM,.13f*a);
            }
            var x=across(m,p);Vec3d u=x[0],v=x[1];
            float ur=Ease.unit(age,0,.26f);
            if(ur<1)FxLib.ringPlane(m,p,u,v,r*(.5+2.4*Ease.out(age,0,.24f)),.035*r*(1-.5*ur)+.006,HEART,.8f*(1-ur)*Ease.smooth(age,-.01f,.01f));
            float ul=Ease.unit(age,0,.2f);
            if(ul<1)for(int j=0;j<10+4*weight;j++){
                double ang=Ease.hash(b.seed+k*53+j*7)*Math.PI*2,len=(.6+.7*Ease.hash(b.seed+k*13+j))*r;
                Vec3d d=u.multiply(Math.cos(ang)).add(v.multiply(Math.sin(ang)));
                Vec3d from=p.add(d.multiply(r*(.55+1.6*Ease.out(age,0,.18f))));
                m.needle(from,from.add(d.multiply(len)),.035*r,.6,HEART,.85f*(1-ul)*Ease.smooth(age,-.01f,.01f));
            }
        }
    }
    /** (2.161.2) The gold impact frame of the last blow: deep amber, white gold. */
    static final FxFrame.ImpactLook GOLD_FRAME=new FxFrame.ImpactLook(0x1c1000,0xfff4d6,0xfff2cc,0x140a00,0xb07a10);
    /** The light by the stand: teal behind it as it throws its fists at the lens over their shoulder, green by its side and twice a white flash behind it as a great arm comes round, from their eyes (the video's). */
    static void glows(EffectMesh m,Shown s,float t){
        var b=s.b;if(t<C_BEHIND-.1f||t>C_WRY+.2f)return;
        Vec3d sc=standPoint(b,t,.1,b.skin.chest);
        float behind=Ease.smooth(t,C_BEHIND,C_BEHIND+.1f)*(1-Ease.smooth(t,C_CLOSE-.1f,C_CLOSE));
        if(behind>0)m.softDisc(sc.subtract(b.f.multiply(.35)),1.5,TEAL,.32f*behind);
        float eyes=Ease.smooth(t,C_EYES,C_EYES+.1f)*(1-Ease.smooth(t,C_WRY-.1f,C_WRY));
        if(eyes>0){
            m.softDisc(sc.add(b.r.multiply(.55)).add(0,-.75,0).subtract(b.f.multiply(.2)),.95,LEAF,.36f*eyes);
            for(float at:new float[]{vid(12.33f),vid(14.67f)}){
                float k=FxLib.kick(t,at,.22f);
                if(k>.01f)m.softDisc(sc.subtract(b.f.multiply(.5)),2.2,0xf0fff0,.5f*k*eyes);
            }
        }
    }
    /** The last blow: light gathers into the drawn fist through its wind-up; its bubble's shine; a trail of light after the one struck as they fly; rings over the ground where they come down. */
    static void last(EffectMesh m,Shown s,float t){
        var b=s.b;if(t<WIND)return;
        // (2.161.3: its power gathering in its drawn fist and the blow's light are charge() and strikeLight())
        Vec3d p=finalAt(b);
        float a=burstAlpha(t,FINAL,.4f)*nearBubble(p);
        if(a>0)shine(m,p,.62+.3*Ease.out(Ease.unit(t,FINAL,FINAL+.4f),0,.4f),a,b.seed+31);
        // the one struck trails light as they fly
        float fly=Ease.smooth(t,FINAL+FINAL_STOP-.02f,FINAL+FINAL_STOP+.04f)*(1-Ease.smooth(t,LAND-.1f,LAND+.15f));
        if(fly>0){
            Vec3d now=flight(b,Math.min(t,LAND)).feet().add(0,.9,0),then=flight(b,Math.max(FINAL+FINAL_STOP,Math.min(t,LAND)-.22f)).feet().add(0,.9,0);
            if(now.squaredDistanceTo(then)>1e-4){m.softTaper(then,now,.04,.6,AMBER,.35f*fly);m.softTaper(then,now,.02,.3,GOLD,.45f*fly);m.softDisc(now,.5,GOLD,.25f*fly);}
        }
        // where they come down: rings run out over the ground
        float u=Ease.unit(t,LAND,LAND+.5f);
        if(t>=LAND&&u<1){
            Vec3d o=new Vec3d(b.land.x,b.land.y+.06,b.land.z).subtract(b.f.multiply(SLIDE));
            FxLib.ring(m,o,.4+3.4*Ease.out(t,LAND,LAND+.45f),.36,GOLD,.6f*(1-u));
            FxLib.ring(m,o,.3+2.2*Ease.out(t,LAND+.04f,LAND+.5f),.24,PALE,.45f*(1-u));
        }
    }
    // ───────────────────────────── (2.161.3) the blaze ─────────────────────────────
    //
    // (2.161.3, "러쉬 꽂을때 잔상이 더 많이 그리고 더 잘 보여야하고 전체적으로 이펙트를 강화해줘 사람들이 컷씬을 보면
    // 감탄을 할 정도로 잘 만들어줘") The rush's fists, the body's and its afterimages', each trailing a smear of gold out
    // from where it was drawn back and bursting where it stops (the muda rush's light, GoldRushFx's); energy surging up
    // round the one struck through the "WRYYY"; the last blow's power gathering in the drawn fist (light drawn in from all
    // round, rings closing on it, crackling, sparks wheeling round it, the arm alight, a glow and rays behind the stand),
    // its blow trailing gold with rings of air along it, its landing a great burst (an ink edge, a dome of light, a lance
    // of light on through them, sparks), and the one struck torn away in a ring of air and a spiral after them.

    /** (2.161.3) How big the rush's fists' light is (the muda rush's GoldRushFx.SIZE), and its afterimages' share. */
    static final float RUSH_LIGHT=.55f,PHANTOM_LIGHT=.62f;
    /** (2.161.3) A point of a stance ({ahead, right, up} of the stand's feet: GoldRush.grown) where it is drawn on {@code body} as the stand leans at {@code t} (as {@link #fist}). */
    static Vec3d onStand(Beat b,float t,StandPresence.Body body,float[] g){
        double waist=b.skin.waist,l=Math.toRadians(-lean(b,t)),q=g[2]-waist;
        Vec3d f=StandPunchFx.way(body.yaw()),r=StandPunchFx.right(f);
        return body.at().add(f.multiply(g[0]*Math.cos(l)+q*Math.sin(l))).add(r.multiply(g[1])).add(0,waist+q*Math.cos(l)-g[0]*Math.sin(l),0);
    }
    /** (2.161.3) The rush's fists' light: the body's, and every afterimage's as strongly as it shows. */
    static void rushLight(EffectMesh m,Shown s,float t){
        var b=s.b;var body=s.stand;if(body==null)return;
        float p=posed(t),on=barrage(p);if(on<=0)return;
        if(GoldBeatdown.cinematic()==b&&GoldBeatdownCamera.standHidden(t))return;
        float arms=armSize(b,p);
        fistLight(m,b,body,p,p-BARRAGE_FROM,b.seed,RUSH_LIGHT,on,arms);
        for(int i=0;i<PHANTOMS.length;i++){
            float a=phantomShow(b,i,t);if(a<.02f)continue;
            var pb=phantomBody(body,i);
            // (their bodies are see-through ghosts: the light of their fists is what shows them)
            a=Math.min(1,a*2.4f)*clearOfTheLens(b,t,body,pb,eye);if(a<.03f)continue;
            fistLight(m,b,pb,p,p-BARRAGE_FROM-PHANTOMS[i][0],b.seed+101*(i+1),RUSH_LIGHT*PHANTOM_LIGHT,on*a,arms);
        }
    }
    /**
     * (2.161.3) One body's fists {@code u} seconds into its barrage (the muda rush's way, GoldRushFx.fists): the one
     * striking trails a smear of gold from where it was drawn back, those that landed in the last FIST seconds burst
     * where they stopped, a ring of air round each and a streak shot on ahead.
     */
    static void fistLight(EffectMesh m,Beat b,StandPresence.Body body,float t,float u,int seed,float size,float alpha,float arms){
        float end=WIND-BARRAGE_FROM;if(u<=0||alpha<=0)return;
        double sz=size*arms;
        if(u<=end){
            int k=(int)Math.floor(u/GoldRush.HALF);float s=GoldRush.smooth(u/GoldRush.HALF-k);
            Vec3d from=onStand(b,t,body,GoldRushFx.drawn(b.skin,k,seed,arms)),stop=onStand(b,t,body,GoldRushFx.stretched(b.skin,k,seed,arms)),at=from.lerp(stop,s);
            Vec3d along=at.subtract(from),tail=from.add(along.multiply(.15));
            // (none where its smear comes by the lens: the first take's ran across the frame as a white slash)
            float a=alpha*Ease.smooth(s,.05f,.3f)*near(at)*Ease.smooth((float)toSegment(eye,tail,at),.5f,1.2f);
            if(a>0&&along.lengthSquared()>1e-4){
                m.softTaper(tail,at,.02,.34*sz,AMBER,.5f*a);
                m.softTaper(tail,at,.01,.16*sz,GOLD,.62f*a);
                m.needle(tail,at,.04*sz,.85,WHITE,.38f*a);
                m.softDisc(at,.22*sz,GOLD,.42f*a);
            }
        }
        Vec3d w=way(b,t),r=b.r,up=StandPunchFx.up(w,r);
        for(int j=0;j<3;j++){
            float lands=GoldRushFx.landed(u,j);if(lands<0||lands>end)continue;
            float v=(u-lands)/GoldRushFx.FIST;if(v<0||v>=1)continue;
            int k=Math.round(lands/GoldRush.HALF)-1;
            Vec3d p=onStand(b,t,body,GoldRushFx.stretched(b.skin,k,seed,arms));
            float a=alpha*(float)Math.pow(1-v,.7)*Ease.smooth(u-lands,0,.012f)*near(p);if(a<=0)continue;
            double rad=sz*.62*(.75+.25*Ease.out(v,0,.4f));
            burst(m,p,rad,.36,8,seed+k*7,PALE,GOLD,.82f*a,.72f*a);
            m.softDisc(p,rad*.9,AMBER,.3f*a);m.softDisc(p,rad*.3+.02,WHITE,.5f*a*(1-v));
            FxLib.ringPlane(m,p.add(w.multiply(.08)),r,up,.08+.55*sz*Ease.out(v,0,1),.07*sz,GOLD,.7f*a*(1-v));
            Vec3d q=p.add(w.multiply(.1+.9*sz*Ease.out(v,0,1)));
            m.needle(q,q.add(w.multiply(.45*sz)),.05*sz,.6,k%3==0?WHITE:k%2==0?PALE:GOLD,.7f*a*(1-v));
        }
    }
    /**
     * (2.161.3) "WRYYY": energy surging up round the one struck as it drives them up from under them: streaks of gold
     * racing up a column from the stand through them, rings rising up it and opening, and a soft light up its middle.
     */
    static void wryRise(EffectMesh m,Shown s,float t){
        var b=s.b;if(t<WRY-.1f||t>WRY_END+.45f)return;
        float on=Ease.smooth(t,WRY-.05f,WRY+.25f)*(1-Ease.smooth(t,WRY_END-.15f,WRY_END+.45f));if(on<=0)return;
        Vec3d c=chest(b,victim(b,t,false)),base=standPoint(b,t,0,b.skin.waist);
        Vec3d axis=c.subtract(base);double len=axis.length();if(len<.3)return;
        Vec3d ax=axis.normalize(),r=b.r.subtract(ax.multiply(b.r.dotProduct(ax)));if(r.lengthSquared()<1e-4)r=b.f;r=r.normalize();Vec3d f=ax.crossProduct(r).normalize();
        for(int k=0;k<30;k++){
            float period=.22f+.14f*(float)Ease.hash(b.seed+k*7),u=((t+(float)Ease.hash(b.seed+k*11)*period)%period)/period;
            double ang=Ease.hash(b.seed+k*13)*Math.PI*2,rad=.45+.85*Ease.hash(b.seed+k*17);
            Vec3d at=base.add(r.multiply(Math.cos(ang)*rad)).add(f.multiply(Math.sin(ang)*rad)).add(ax.multiply(-.3+(len+2.4)*u));
            float a=on*(float)Math.sin(Math.PI*u)*.75f*near(at);
            m.needle(at,at.add(ax.multiply(.5+.7*Ease.hash(b.seed+k*19))),.045,.7,k%5==0?WHITE:k%2==0?PALE:GOLD,a);
        }
        for(int k=0;k<3;k++){
            float period=.36f,u=((t-WRY+k*period/3)%period)/period;if(u<0)u+=1;
            Vec3d o=base.add(ax.multiply(-.2+(len+1.8)*Ease.out(u,0,1)));
            FxLib.ringPlane(m,o,r,f,.45+1.0*u,.06,k==0?PALE:GOLD,.55f*on*(1-u)*Ease.smooth(u,0,.1f)*near(o));
        }
        Vec3d top=c.add(ax.multiply(1.4));
        m.softTaper(base,top,.55,.25,AMBER,.16f*on);
        m.softTaper(base,top,.24,.1,PALE,.18f*on);
    }
    /** (2.161.3) The stand's right shoulder where it is drawn at {@code t} in its punch's stances (as {@link #fist}). */
    static Vec3d shoulder(Shown s,float t){
        var body=s.stand;if(body==null)return null;
        float[] w=new float[NAMES.size()];stances(s.b,t,w);
        double a=0,rt=0,up=0,sum=0;
        for(int st:new int[]{GUARD,OVER_WIND,OVER_PUNCH,FINISH_WIND,FINISH,PULL_BACK,PULL_LOAD,THROW_1,THROW_2,THROW_3,GoldExperienceStance.BLOW}){
            if(w[st]<=0)continue;
            float[] f=s.b.skin.shoulders()[st][1];a+=f[0]*w[st];rt+=f[1]*w[st];up+=f[2]*w[st];sum+=w[st];
        }
        if(sum<=.2)return null;
        return onStand(s.b,t,body,new float[]{(float)(a/sum),(float)(rt/sum),(float)(up/sum)});
    }
    /** (2.161.3) A heartbeat quickening as the last blow loads: its phase at {@code t} (radians). */
    static double heart(float t){float u=Math.max(0,t-PULLED);return Math.PI*2*(2.2*u+2.6*u*u);}
    /** (2.161.3) A crackle of light from {@code a} to {@code b}: {@code n} jagged steps, a new shape every {@code flick}. */
    static void bolt(EffectMesh m,Vec3d a,Vec3d b,int n,double width,int rgb,float alpha,int seed){
        Vec3d d=b.subtract(a);double len=d.length();if(len<1e-4||alpha<=0)return;
        Vec3d side=d.crossProduct(UP);if(side.lengthSquared()<1e-6)side=new Vec3d(1,0,0);side=side.normalize();Vec3d up=side.crossProduct(d).normalize();
        Vec3d prev=a;
        for(int i=1;i<=n;i++){
            Vec3d p=a.add(d.multiply(i/(double)n));
            if(i<n)p=p.add(side.multiply((Ease.hash(seed*13+i)-.5)*len*.35)).add(up.multiply((Ease.hash(seed*7+i)-.5)*len*.2));
            m.line(prev,p,width,rgb,alpha);prev=p;
        }
    }
    /**
     * (2.161.3, "팔을 뒤로 뺏다가 힘을 모아서") Its last blow's power gathering in its fist as it is drawn back and loads:
     * light drawn in from all round faster and faster, rings closing on it, crackles of light, sparks wheeling round it,
     * a glow growing on a quickening heartbeat, its arm alight from the shoulder, and behind the stand a glow and slow rays.
     */
    static void charge(EffectMesh m,Shown s,float t){
        var b=s.b;if(t<PULLED-.32f||t>STRIKE+.05f)return;
        Vec3d q=fist(s,Math.min(t,STRIKE));if(q==null)return;
        float c=Ease.smooth(t,PULLED-.32f,STRIKE-.15f)*(1-Ease.smooth(t,STRIKE-.01f,STRIKE+.05f));if(c<=0)return;
        // as big as the frame lets it be, and less white the closer it is: in the close shot of its face (half the frame's
        // height a fifth of a block there) the first take's glow and the light behind the stand washed half the frame
        double z=MathHelper.clamp(frame(b,t,q)/2.2,.1,1);float dim=(float)(.5+.5*z);
        float beat=(float)Math.pow(.5+.5*Math.sin(heart(t)),3),nq=near(q)*dim;
        var x=across(m,q);Vec3d u=x[0],v=x[1],n=u.crossProduct(v).normalize();
        // the glow in the fist
        m.softDisc(q,(.35+.6*c)*(1+.15*beat)*z,AMBER,.3f*c*nq);
        m.softDisc(q,(.18+.32*c)*(1+.2*beat)*z,GOLD,.45f*c*nq);
        m.softDisc(q,(.08+.14*c)*z,WHITE,.42f*c*nq*dim);
        m.star(q,(.18+.45*c)*(1+.3*beat)*z,PALE,.5f*c*nq*dim);
        // light drawn in from all round
        for(int k=0;k<30;k++){
            float per=(float)(.3+.25*Ease.hash(b.seed+k*7))/(1+1.6f*c),uu=((t+(float)Ease.hash(b.seed+k*11)*per)%per)/per;
            double az=Ease.hash(b.seed+k*13)*Math.PI*2,el=(Ease.hash(b.seed+k*17)-.5)*1.4;
            Vec3d d=u.multiply(Math.cos(az)*Math.cos(el)).add(v.multiply(Math.sin(az)*Math.cos(el))).add(n.multiply(Math.sin(el))).normalize();
            double r0=(1.3+1.3*Ease.hash(b.seed+k*19))*(.7+.5*c)*z,rr=r0*(1-uu)*(1-uu)+.1*z;
            Vec3d at=q.add(d.multiply(rr));
            m.needle(at,at.add(d.multiply((.25+.35*(1-uu))*z)),.03*z,.4,k%4==0?WHITE:k%2==0?PALE:GOLD,c*(float)Math.sin(Math.PI*uu)*.75f*near(at)*dim);
        }
        // rings closing on it
        for(int k=0;k<3;k++){
            float per=.42f/(1+c),uu=((t+k*per/3)%per)/per;
            FxLib.ringPlane(m,q,u,v,(1.6-1.45*Ease.out(uu,0,1))*(.6+.6*c)*z,(.05+.03*c)*z,k==1?PALE:GOLD,.5f*c*Ease.smooth(uu,0,.15f)*(1-Ease.smooth(uu,.75f,1))*nq);
        }
        // crackles of light about it (a new shape 24 times a second)
        int flick=(int)Math.floor(t*24);
        for(int k=0;k<6;k++){
            if(Ease.hash(flick*31+k*7+b.seed)<.3)continue;
            double a0=Ease.hash(flick*13+k*5)*Math.PI*2,a1=a0+(.6+1.4*Ease.hash(flick*17+k*3))*(k%2==0?1:-1);
            double r0=(.15+.25*c)*z,r1=(.35+.6*c*Ease.hash(flick*19+k))*z;
            Vec3d p0=q.add(u.multiply(Math.cos(a0)*r0)).add(v.multiply(Math.sin(a0)*r0)),p1=q.add(u.multiply(Math.cos(a1)*r1)).add(v.multiply(Math.sin(a1)*r1));
            bolt(m,p0,p1,5,(.018+.012*c)*z,k%2==0?WHITE:PALE,.85f*c*nq,flick*11+k);
        }
        // sparks wheeling round it
        for(int k=0;k<14;k++){
            double ang=Ease.hash(b.seed+k*23)*Math.PI*2+t*(6+4*c)*(k%2==0?1:-1),rr=(.3+.5*Ease.hash(b.seed+k*29))*(1.1-.4*c)*z;
            Vec3d at=q.add(u.multiply(Math.cos(ang)*rr)).add(v.multiply(Math.sin(ang)*rr));
            m.star(at,(.05+.04*c)*z,k%3==0?WHITE:PALE,.7f*c*near(at)*dim*(.6f+.4f*(float)Math.sin(t*20+k)));
        }
        // its arm alight from the shoulder to the fist
        Vec3d sh=shoulder(s,Math.min(t,STRIKE));
        if(sh!=null){m.softTaper(sh,q,(.12+.1*c)*z,(.2+.25*c)*z,AMBER,.24f*c*near(sh)*dim);m.softTaper(sh,q,.05*z,(.1+.08*c)*z,PALE,.26f*c*near(sh)*dim);}
        // a glow behind the stand and slow rays out of it (kept faint: the stand is the thing)
        Vec3d chest=standPoint(b,t,.1,b.skin.chest),back=chest.add(chest.subtract(eye).normalize().multiply(.8));
        float behind=c*(.75f+.25f*beat)*near(chest)*dim*dim;
        m.softDisc(back,(1.6+.6*c)*z,AMBER,.16f*behind);
        var bx=across(m,back);
        for(int k=0;k<12;k++){
            double ang=k*Math.PI/6+t*.35,len=(2.2+1.2*Ease.hash(b.seed+k*37))*(.6+.4*c)*z;
            Vec3d d=bx[0].multiply(Math.cos(ang)).add(bx[1].multiply(Math.sin(ang)));
            m.needle(back.add(d.multiply(.5*z)),back.add(d.multiply(.5*z+len)),.12*z,.15,k%2==0?GOLD:PALE,.16f*behind);
        }
    }
    /** (2.161.3) The last blow thrown: a smear of gold from where its fist was drawn back to it, white at its heart, and rings of air along its way. */
    static void strikeLight(EffectMesh m,Shown s,float t){
        var b=s.b;if(t<STRIKE||t>FINAL+.14f)return;
        Vec3d q=fist(s,Math.min(t,FINAL)),from=fist(s,STRIKE);if(q==null||from==null)return;
        Vec3d along=q.subtract(from);if(along.lengthSquared()<1e-4)return;
        double z=MathHelper.clamp(frame(b,t,from)/1.6,.15,1);
        float a=Ease.smooth(t,STRIKE,STRIKE+.025f)*(1-Ease.smooth(t,FINAL+.02f,FINAL+.14f))*near(q);
        Vec3d tail=from.add(along.multiply(.05));
        m.softTaper(tail,q,.04*z,.75*z,AMBER,.4f*a);
        m.softTaper(tail,q,.02*z,.42*z,GOLD,.55f*a);
        m.needle(tail,q,.16*z,.9,WHITE,.42f*a);
        Vec3d w=along.normalize(),r=w.crossProduct(UP);if(r.lengthSquared()<1e-4)r=b.r;r=r.normalize();Vec3d up=r.crossProduct(w).normalize();
        for(int k=0;k<3;k++){
            float at=STRIKE+.025f+k*.03f,uu=Ease.unit(t,at,at+.22f);if(t<at||uu>=1)continue;
            Vec3d o=from.lerp(from.add(along),(k+1)/4.0);
            FxLib.ringPlane(m,o,r,up,(.15+.7*Ease.out(uu,0,1))*z,.05*z,k==0?WHITE:PALE,.6f*(1-uu)*Ease.smooth(t,at,at+.015f)*near(o));
        }
    }
    /**
     * (2.161.3) How big the last blow's burst is at {@code p} (its radius): for its own cutscene's camera a little more
     * than the heaviest fist's in the frame (the first take's, more than twice it, was a white star over the whole frame
     * as they flew), else a block.
     */
    static double impactSize(Beat b,float t,Vec3d p){return GoldBeatdown.cinematic()==b?.85*heavySize(b,t,p,2):1;}
    /** (2.161.3) The last blow's ink: a dark edge round its burst and a dark ring opening round it, across the view. */
    static void impactInk(EffectMesh m,Shown s,float t){
        var b=s.b;if(t<FINAL-.01f||t>FINAL+.5f)return;
        Vec3d p=lifted(finalAt(b),.5);float age=t-FINAL,a=burstAlpha(t,FINAL,.36f)*nearBubble(p);if(a<=0)return;
        double R=impactSize(b,t,p);
        burst(m,p,R*(1+.3*Ease.out(age,0,.1f))*1.12,.3,16,b.seed+211,HEAVY_INK,HEAVY_INK,.8f*a,.8f*a);
        var x=across(m,p);float ur=Ease.unit(age,0,.34f);
        if(ur<1)FxLib.ringPlane(m,p,x[0],x[1],R*(.5+2.8*Ease.out(age,0,.3f)),.06*R*(1-.5*ur)+.012,HEAVY_INK,.55f*(1-ur));
    }
    /**
     * (2.161.3) The last blow's landing: a great burst on their face with a white heart, a dome of light opening out of
     * it, a lance of light shot on through them the way they go, and sparks flung out all round.
     */
    static void impact(EffectMesh m,Shown s,float t){
        var b=s.b;if(t<FINAL-.01f||t>FINAL+.7f)return;
        Vec3d at=finalAt(b),p=lifted(at,.5),w=way(b,FINAL),r=b.r,up=StandPunchFx.up(w,r);
        float age=t-FINAL,a=burstAlpha(t,FINAL,.36f)*nearBubble(p);
        double R=impactSize(b,t,p);
        if(a>0){
            burst(m,p,R*(1+.3*Ease.out(age,0,.1f)),.3,16,b.seed+211,PALE,GOLD,.8f*a,.9f*a);
            m.star(p,R*.55,PALE,.45f*a);
            m.softDisc(p,R*1.4,GOLD,.22f*a);m.softDisc(p,R*.4,WHITE,.25f*a*(1-Ease.unit(age,0,.2f)));
        }
        // a dome of light: three rings in three planes opening out of it
        float ud=Ease.unit(age,0,.5f);
        if(ud<1){
            Vec3d[][] planes={{r,up},{r,w},{up,w}};
            for(int k=0;k<3;k++){
                float uk=Ease.unit(age,.02f*k,.5f);if(uk<=0||uk>=1)continue;
                FxLib.ringPlane(m,at,planes[k][0],planes[k][1],.3+3.2*Ease.out(uk,0,1),.07,k==0?WHITE:k==1?PALE:GOLD,.6f*(1-uk)*near(at));
            }
        }
        // a lance of light on through them, the way they go
        float ul=Ease.unit(age,0,.3f);
        if(ul<1){
            Vec3d from=at.subtract(w.multiply(.3)),to=at.add(w.multiply(1.5+5.5*Ease.out(age,0,.12f)));
            float al=(1-ul)*Ease.smooth(age,-.01f,.01f);
            m.softTaper(from,to,.55,.08,AMBER,.35f*al);m.softTaper(from,to,.28,.04,GOLD,.5f*al);m.needle(from,to,.1,.15,WHITE,.45f*al);
        }
        // sparks flung out all round
        float us=Ease.unit(age,0,.55f);
        if(us<1)for(int k=0;k<48;k++){
            double az=Ease.hash(b.seed+k*41)*Math.PI*2,el=(Ease.hash(b.seed+k*43)-.4)*2.4,sp=2.5+5*Ease.hash(b.seed+k*47);
            Vec3d d=r.multiply(Math.cos(az)*Math.cos(el)).add(up.multiply(Math.sin(el))).add(w.multiply(Math.sin(az)*Math.cos(el)+.6)).normalize();
            Vec3d q=at.add(d.multiply(.2+sp*Ease.out(age,0,.55f))).add(0,-1.4*age*age,0);
            m.needle(q,q.add(d.multiply(.25+.35*(1-us))),.035,.3,k%4==0?WHITE:k%3==0?AMBER:k%2==0?PALE:GOLD,.85f*(1-us)*near(q));
        }
    }
    /** (2.161.3, "날려버려야") The one struck torn away: rings of air where they are torn off, a spiral of air round their way after them, and gold sparks off them. */
    static void blastAway(EffectMesh m,Shown s,float t){
        var b=s.b;float from=FINAL+FINAL_STOP;if(t<from-.02f||t>LAND+.3f)return;
        Vec3d start=launch(b).feet().add(0,.9,0);
        Vec3d go=flight(b,from+.06f).feet().add(0,.9,0).subtract(start);if(go.lengthSquared()<1e-4)go=b.f;go=go.normalize();
        Vec3d r=go.crossProduct(UP);if(r.lengthSquared()<1e-4)r=b.r;r=r.normalize();Vec3d up=r.crossProduct(go).normalize();
        for(int k=0;k<2;k++){
            float at=from+.05f*k,u=Ease.unit(t,at,at+.4f);if(t<at||u>=1)continue;
            Vec3d o=start.add(go.multiply(.4+.6*k));
            FxLib.ringPlane(m,o,r,up,.4+(2.4+.8*k)*Ease.out(u,0,1),.09,k==0?WHITE:PALE,.6f*(1-u)*Ease.smooth(t,at,at+.015f)*near(o));
        }
        float fly=Ease.smooth(t,from-.02f,from+.04f)*(1-Ease.smooth(t,LAND-.1f,LAND+.15f));
        if(fly<=0)return;
        Vec3d now=flight(b,Math.min(t,LAND)).feet().add(0,.9,0);
        // a spiral of air round their way after them
        for(int k=0;k<24;k++){
            float back=k*.012f,tt=Math.max(from,Math.min(t,LAND)-back);
            Vec3d c=flight(b,tt).feet().add(0,.9,0),c2=flight(b,Math.max(from,tt-.012f)).feet().add(0,.9,0);
            Vec3d d=c.subtract(c2);if(d.lengthSquared()<1e-6)continue;d=d.normalize();
            Vec3d rr=d.crossProduct(UP);if(rr.lengthSquared()<1e-4)rr=b.r;rr=rr.normalize();Vec3d uu=rr.crossProduct(d).normalize();
            double ang=tt*28+k*.0,rad=.45+.25*k/24.0;
            Vec3d p=c.add(rr.multiply(Math.cos(ang)*rad)).add(uu.multiply(Math.sin(ang)*rad));
            m.softDisc(p,.09,k%3==0?WHITE:PALE,.5f*fly*(1-k/24f)*near(p));
        }
        // gold sparks shed off them
        for(int k=0;k<10;k++){
            float per=.25f,u=((t+k*per/10)%per)/per;
            Vec3d q=now.add(r.multiply((Ease.hash(b.seed+k*53)-.5)*.8)).add(up.multiply((Ease.hash(b.seed+k*59)-.5)*.8)).subtract(go.multiply(u*1.6));
            m.needle(q,q.subtract(go.multiply(.35)),.04,.3,k%2==0?GOLD:PALE,.7f*fly*(1-u)*near(q));
        }
    }

    /** Dust: where the one struck comes down, and under them as the "WRYYY" begins (the effect layer's anime dust). */
    static void dust(Matrix4f matrix,Vec3d camera){
        if(FRAME.isEmpty()||!FxLayer.available()||!KagenoFire.ready())return;
        var world=MinecraftClient.getInstance().world;if(world==null)return;
        List<Vec3d> dust=new ArrayList<>();List<float[]> puffs=new ArrayList<>();
        for(var s:FRAME){
            var b=s.b;float t=s.t;if(!b.scene)continue;
            if(t>LAND-.1f)FxLib.dustRing(new Vec3d(b.land.x,b.land.y,b.land.z).subtract(b.f.multiply(SLIDE)),t,LAND,.4,3.8,20,1.2,dust,puffs,b.seed+71);
            if(t>WRY-.1f&&t<WRY+1.6f){Vec3d h=b.hold.add(b.f.multiply(b.drift-.8));FxLib.dustRing(h,t,WRY,.4,3.0,14,.9,dust,puffs,b.seed+81);}
        }
        if(!dust.isEmpty())KagenoFire.dust(matrix,camera,dust,puffs,(float)(world.getTime()+MinecraftClient.getInstance().getTickDelta()));
    }
    /** Each blow lights the world round it, a little (2.150.0's golden light whitened the frame); the one struck glows as they fly. */
    static void frame(FxFrame f,Vec3d camera){
        for(var s:FRAME){
            var b=s.b;float t=s.t;
            if(t<CUT+.6f&&b.landed()&&b.met>=0){Vec3d p=punchAt(s);if(p!=null)f.light(p,b.broke?0xb8c8ff:0xfff4dc,8,1.4f*FxLib.kick(t,CUT,.16f));}
            if(!b.scene)continue;
            int n=fists(t);
            if(n>0&&t<WIND+.3f)f.light(chest(b,victim(b,t,false)),0xf4f4ff,5,.7f*FxLib.kick(t,fistAt(n-1),.08f)+.15f*barrage(t));
            // (2.161.2) every heavy fist lights them hard
            for(var h:heavies(t))f.light(spot(b,(int)h[0]),0xf6fbff,h[2]==2?9:7,(h[2]==2?2.2f:1.5f)*FxLib.kick(t,t-h[1],.08f));
            // (2.161.3) the barrage lights the world round it in gold, flickering with its fists; the "WRYYY"'s column lights
            // the one struck from under them; the last blow's power glows in its fist on a quickening heartbeat
            float bar=barrage(posed(t));
            if(bar>0)f.light(standPoint(b,t,.6,b.skin.chest),0xffd68a,6,1.1f*bar*(.75f+.25f*(float)Math.sin(t*Math.PI*2/GoldRush.HALF*.5)));
            float wry=Ease.smooth(t,WRY-.05f,WRY+.25f)*(1-Ease.smooth(t,WRY_END-.15f,WRY_END+.45f));
            if(wry>0)f.light(chest(b,victim(b,t,false)),0xffe2a0,8,1.5f*wry);
            float load=Ease.smooth(t,PULLED-.32f,STRIKE-.15f)*(1-Ease.smooth(t,STRIKE-.01f,STRIKE+.05f));
            if(load>0){var q=fist(s,Math.min(t,STRIKE));if(q!=null)f.light(q,0xffcf70,5+5*load,1.8f*load*(.8f+.2f*(float)Math.pow(.5+.5*Math.sin(heart(t)),3)));}
            if(t>=FINAL-.01f&&t<FINAL+.9f)f.light(finalAt(b),0xfff4dc,14,3.0f*FxLib.kick(t,FINAL,.26f));
            // (2.161.2) the last blow's impact frame, in gold: in over two frames as it lands, held three, out over two;
            // for the two of the cutscene, and less for those near
            if(t>=FINAL-.02f&&t<FINAL+.15f){
                float near=GoldBeatdown.cinematic()==b?1:(float)Math.max(0,1-finalAt(b).distanceTo(camera)/24)*.6f;
                float k=Ease.smooth(t,FINAL-.01f,FINAL+.02f)*(1-Ease.smooth(t,FINAL+.085f,FINAL+.125f));
                if(near*k>0)f.impact(near*k,0,GOLD_FRAME);
            }
            float fly=Ease.smooth(t,FINAL+FINAL_STOP-.02f,FINAL+FINAL_STOP+.04f)*(1-Ease.smooth(t,LAND,LAND+.3f));
            if(fly>0)f.light(flight(b,Math.min(t,LAND)).feet().add(0,.9,0),0xffc860,6,1.2f*fly);
            if(t>=LAND-.01f&&t<LAND+1.1f)f.light(b.land.add(0,1,0),0xffe0a0,6,1.3f*FxLib.kick(t,LAND,.16f));
        }
    }
    /** Chunks of the floor thrown up where the one struck comes down. */
    public static void solids(FxSolids solids){
        for(var s:FRAME){
            var b=s.b;float t=s.t;if(!b.scene)continue;
            if(t>=LAND&&t<LAND+1.2f)FxLib.chunks(solids,new Vec3d(b.land.x,b.land.y,b.land.z).subtract(b.f.multiply(SLIDE)),t-LAND,28,b.seed+977,2.2,6.5,.17,.45f);
        }
    }
}
