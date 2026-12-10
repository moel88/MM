package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.combat.MotionClips;
import dev.sangwoo.celestialfall.combat.MotionPose;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Crazy Diamond's T by its user's whole body (2.174.1, user requests: "던지는 모션이 슴슴하다", then "피뿌리는것도 모션이
 * 슴슴해"). 2.174.0's splash and throws moved the main arm alone, the body standing straight on straight legs, and from
 * the game's camera the stand hid that arm; now the whole body flings, from the ground up:
 * <ul>
 * <li>{@link #splash}: a backhand fling of the blood. The torso winds to the left as the right hand comes across to the
 * left shoulder, the knees giving and the weight on the left foot; then the hips and the shoulders unwind to the right as
 * the right foot steps out ahead, the elbow leading and the forearm whipping out, and the hand stops dead as the blood
 * leaves it (the server's SPLASH_LEAVES): the blood flies on, the body leans on over the front foot, the other arm flung
 * back behind; the right foot steps back and they stand.</li>
 * <li>{@link #throwing}: an overhand throw. The hand goes into the coat (the body hunched a little over it, the other hand
 * holding the coat open), draws the shard out and up as the weight goes back and the front foot lifts; cocked, the
 * torso turned well to the right and leaning back, the shard behind the head, the other arm pointing at the target and
 * the front foot stepping out; the foot planted, the hips go first, then the shoulders, then the arm comes over the top
 * of the shoulder and whips through: fastest as the shard leaves the hand (the server's THROW_LEAD, where the server lets
 * it go: CrazyDiamondRules.thrownFrom), the other arm pulled in hard; the arm follows through down across the body, the
 * torso bent over the front knee and the back foot dragged up; then the front foot steps back, the back one after,
 * and they stand.</li>
 * </ul>
 * Each is keyed channels (the torso's turn, the head's nod and tilt over its look, the hips, each foot where it stands
 * on the ground, each hand where it is in the torso's space and which way its elbow points) on monotone cubics, the
 * main arm's speed through its release as the key says (the splash's struck, the throw's carried through); each key's
 * arms are solved to its hands (two segments, MiningPose's way) and go between the keys by their joints, and the legs
 * are solved to their feet (MotionClips.plant) at every moment, so a foot set down stays where it is as the weight
 * moves over it. Every value is a smooth function of the
 * clock (60 fps); both end standing at rest as they began, so the weight laid over the body (DiamondBlood.arms) comes
 * and goes between nearly the same poses. Written as a right-handed user's, mirrored for a left-handed one.
 */
final class DiamondFling {
    private DiamondFling(){}
    private static final float RAD=(float)Math.PI/180;
    /** Channels: the torso (pitch, yaw, roll), the head over its look (pitch, yaw, roll), the hips (bob, shift, lean), each foot (x, z, lift, toe yaw), each hand (x, y, z) and its elbow's way. */
    static final int BODY=0,HEAD=3,HIPS=6,RFOOT=9,LFOOT=13,MAIN=17,MAIN_POLE=20,OFF=23,OFF_POLE=26,N=29;
    /** The main hand's speed through a key: as the others (monotone), from rest and struck (fastest arriving, left at rest), or carried through (fastest there and on). */
    static final int SMOOTH=0,STRUCK=1,CARRIED=2;
    /** The arm's upper segment to the elbow's hinge, and the forearm to the fingers (model px), each hand a pixel off its pivot. */
    static final float ELBOW=4,FIST=6;
    static final Vector3f RIGHT_SHOULDER=new Vector3f(-5,2,0),LEFT_SHOULDER=new Vector3f(5,2,0);

    /** One key: when, its channels, how the main hand goes through it. */
    static final class Key {
        final float t;final float[] v;int mode=SMOOTH;float through=1;
        Key(float t,float[] v){this.t=t;this.v=v;}
        /** This key's channels at a later {@code t} (to change what moves there). */
        Key at(float t){return new Key(t,v.clone());}
        Key body(float pitch,float yaw,float roll){v[BODY]=pitch;v[BODY+1]=yaw;v[BODY+2]=roll;return this;}
        Key head(float pitch,float yaw,float roll){v[HEAD]=pitch;v[HEAD+1]=yaw;v[HEAD+2]=roll;return this;}
        Key hips(float bob,float shift,float lean){v[HIPS]=bob;v[HIPS+1]=shift;v[HIPS+2]=lean;return this;}
        Key rfoot(float x,float z,float lift,float yaw){v[RFOOT]=x;v[RFOOT+1]=z;v[RFOOT+2]=lift;v[RFOOT+3]=yaw;return this;}
        Key lfoot(float x,float z,float lift,float yaw){v[LFOOT]=x;v[LFOOT+1]=z;v[LFOOT+2]=lift;v[LFOOT+3]=yaw;return this;}
        Key main(float x,float y,float z){v[MAIN]=x;v[MAIN+1]=y;v[MAIN+2]=z;return this;}
        Key mainPole(float x,float y,float z){v[MAIN_POLE]=x;v[MAIN_POLE+1]=y;v[MAIN_POLE+2]=z;return this;}
        Key off(float x,float y,float z){v[OFF]=x;v[OFF+1]=y;v[OFF+2]=z;return this;}
        Key offPole(float x,float y,float z){v[OFF_POLE]=x;v[OFF_POLE+1]=y;v[OFF_POLE+2]=z;return this;}
        /** The main hand arrives struck: fastest, and leaves at rest. */
        Key struck(){mode=STRUCK;return this;}
        /** The main hand goes through carried at {@code k} times the mean speed it came in at (and on into the next key). */
        Key carried(float k){mode=CARRIED;through=k;return this;}
    }
    /** Standing at rest (the rig's standing pose as it is authored, MotionClips.atRest): the arms down a little off the body, the elbows just off straight. */
    static Key rest(float t){
        return new Key(t,new float[N]).body(-.6f,0,0).head(0,0,0).hips(0,0,0).rfoot(-1.9f,0,0,0).lfoot(1.9f,0,0,0)
            .main(-6.6f,11.9f,-.63f).mainPole(0,0,1).off(6.6f,11.9f,-.63f).offPole(0,0,1);
    }

    /**
     * The arms as each key solves them, between the keys: each arm's turn on the torso (a quaternion's x, y, z and w, the
     * shorter way round from the key before) and its elbow's bend. Between the keys the arms go by their joints, not by
     * their hands: a hand's straight way between two keys ran it nearer the shoulder and out again (the elbow folding and
     * straightening between them), and where it went past the arm's reach the elbow snapped straight in a frame.
     */
    static final int ARM_MAIN=N,ARM_OFF=N+5,NA=N+10;
    /** Keyed channels on monotone cubics (a channel at rest at its ends and where it turns back), the main arm as its keys say. */
    static final class Curve {
        final float[] times;final float[][] keys,in,out;
        Curve(Key... k){
            int n=k.length;times=new float[n];keys=new float[n][];in=new float[n][NA];out=new float[n][NA];
            Quaternionf[] last=new Quaternionf[2];
            for(int i=0;i<n;i++){
                times[i]=k[i].t;float[] v=java.util.Arrays.copyOf(k[i].v,NA);
                for(int a=0;a<2;a++){
                    float[] r=a==0?reach(RIGHT_SHOULDER,vec(v,MAIN),vec(v,MAIN_POLE),-1):reach(LEFT_SHOULDER,vec(v,OFF),vec(v,OFF_POLE),1);
                    Quaternionf q=turn(r);
                    if(last[a]!=null&&q.x*last[a].x+q.y*last[a].y+q.z*last[a].z+q.w*last[a].w<0)q.set(-q.x,-q.y,-q.z,-q.w);
                    last[a]=q;int c=a==0?ARM_MAIN:ARM_OFF;
                    v[c]=q.x;v[c+1]=q.y;v[c+2]=q.z;v[c+3]=q.w;v[c+4]=r[3];
                }
                keys[i]=v;
            }
            for(int c=0;c<NA;c++)for(int i=1;i+1<n;i++){
                float h1=times[i]-times[i-1],h2=times[i+1]-times[i];
                float s1=(keys[i][c]-keys[i-1][c])/h1,s2=(keys[i+1][c]-keys[i][c])/h2;
                float m=s1*s2<=0?0:3*(h1+h2)/((2*h2+h1)/s1+(h2+2*h1)/s2);
                in[i][c]=out[i][c]=m;
            }
            for(int i=1;i<n;i++)for(int c=ARM_MAIN;c<ARM_MAIN+5;c++){
                float h=times[i]-times[i-1],s=(keys[i][c]-keys[i-1][c])/h;
                if(k[i].mode==STRUCK){out[i-1][c]=0;in[i][c]=2*s;out[i][c]=0;}
                else if(k[i].mode==CARRIED&&i+1<n){
                    // fastest through it and carried on: the next leg's speed out of it no more than its cubic keeps
                    // without overshooting (three times its mean), none if it turns back
                    float s2=(keys[i+1][c]-keys[i][c])/(times[i+1]-times[i]),m=k[i].through*s;
                    in[i][c]=m;out[i][c]=m*s2<=0?0:Math.signum(m)*Math.min(Math.abs(m),3*Math.abs(s2));
                }
            }
        }
        float[] at(float t){
            int n=times.length;
            if(t<=times[0])return keys[0].clone();
            if(t>=times[n-1])return keys[n-1].clone();
            int i=1;while(t>times[i])i++;
            float h=times[i]-times[i-1],u=(t-times[i-1])/h,u2=u*u,u3=u2*u;
            float h00=2*u3-3*u2+1,h10=u3-2*u2+u,h01=-2*u3+3*u2,h11=u3-u2;
            float[] v=new float[NA];
            for(int c=0;c<NA;c++)v[c]=h00*keys[i-1][c]+h10*h*out[i-1][c]+h01*keys[i][c]+h11*h*in[i][c];
            return v;
        }
        float end(){return times[times.length-1];}
    }

    // ───────────────────────────── the splash (seconds from the press) ─────────────────────────────

    /** The blood leaves the hand (the server's SPLASH_LEAVES). */
    static final float SPLASH_RELEASE=DiamondBlood.RELEASE;
    static final Curve SPLASH;
    static{
        Key a=rest(0);
        // wound: the torso turned left, the right hand across at the left shoulder (the elbow ahead, down and out), the
        // knees giving, the weight on the left foot, the right heel up to step; the other hand back by the left hip
        Key wound=a.at(DiamondBlood.WOUND).body(7,-30,4).head(3,0,0).hips(1.0f,.6f,.3f)
            .main(1.6f,3.6f,-4.2f).mainPole(-.45f,.55f,-.7f).off(5.8f,9.4f,2.4f).offPole(.4f,.3f,1)
            .rfoot(-1.9f,.2f,.7f,0).lfoot(1.9f,0,0,-4);
        // unwinding: the hips first, the right foot stepping out ahead, the elbow leading across the chest
        Key unwinding=wound.at(.165f).body(6,-18,2).head(3,0,-1).hips(1.1f,.2f,-.4f)
            .main(-1.4f,3.0f,-7.4f).mainPole(-.6f,.6f,-.5f).off(6.6f,8.9f,3.0f).offPole(.35f,.4f,1)
            .rfoot(-2.4f,-1.6f,1.0f,6).lfoot(1.9f,.1f,0,-4);
        // the snap: the arm out ahead and to the right at the chest, the hand stopped dead as the blood leaves it; the
        // right foot down ahead, the weight on it, the other arm flung back
        Key snap=unwinding.at(SPLASH_RELEASE).body(9,10,-4).head(5,0,-3).hips(1.25f,-.7f,-1.4f)
            .main(-6.0f,.4f,-9.8f).mainPole(-.4f,.9f,.2f).off(8.6f,7.6f,4.6f).offPole(.3f,.5f,1)
            .rfoot(-2.6f,-2.8f,0,12).lfoot(1.9f,.2f,0,-6).struck();
        // leaning on over the front foot, the hand recoiling a hair, the back heel coming up
        Key follow=snap.at(.28f).body(12,13,-5).head(6,0,-3).hips(1.4f,-.9f,-1.7f)
            .main(-5.9f,1.1f,-9.5f).off(8.8f,8.0f,4.8f).lfoot(1.9f,.4f,.25f,-6);
        Key hold=follow.at(DiamondBlood.FOLLOW).body(10,12,-4).hips(1.3f,-.8f,-1.5f).main(-5.8f,1.9f,-9.1f).off(8.4f,8.4f,4.2f).lfoot(1.9f,.3f,0,-6);
        // the right foot stepping back as the arm comes down
        Key back=hold.at(.48f).body(4,5,-1).head(2,0,0).hips(.6f,-.2f,-.4f)
            .main(-5.6f,9.0f,-4.5f).mainPole(-.3f,.3f,.9f).off(7.2f,10.6f,1.6f).offPole(.3f,.2f,1)
            .rfoot(-2.2f,-1.2f,1.4f,6).lfoot(1.9f,0,0,-2);
        SPLASH=new Curve(a,wound,unwinding,snap,follow,hold,back,rest(.6f));
    }
    /** The splash's whole body {@code t} seconds in (held as it was once stopped short at {@code stopped}). */
    static MotionPose splash(float t,float stopped,boolean right){
        return pose(SPLASH.at(Float.isNaN(stopped)?t:Math.min(t,stopped)),right);
    }
    /** How much the splash holds the body {@code t} seconds in: in at once, out once it stands at rest again (sooner once stopped short). */
    static float splashWeight(float t,float stopped){
        float w=smooth(t/.05f)*(1-smooth((t-.62f)/(DiamondBlood.BACK-.62f)));
        if(!Float.isNaN(stopped))w*=1-smooth((t-stopped)/DiamondBlood.CUT);
        return w;
    }

    // ───────────────────────────── a throw (seconds from its press) ─────────────────────────────

    /** It leaves the hand (the server's THROW_LEAD); when they are cocked, the front foot set down, and when they stand at rest again. */
    static final float THROW_RELEASE=DiamondBlood.LEAD,COCKED=DiamondBlood.T_COCK,PLANTED=DiamondBlood.T_PLANT,THROW_END=DiamondBlood.T_END;
    static final Curve THROW;
    static{
        Key a=rest(0);
        // into the coat: the hand at the left breast, a little hunched and turned over it, the other hand holding the coat open
        Key in=a.at(DiamondBlood.T_IN).body(6,-14,3).head(5,0,0).hips(.5f,.25f,.15f)
            .main(1.4f,5.2f,-2.0f).mainPole(-.75f,.6f,-.3f).off(5.4f,6.0f,-2.6f).offPole(.9f,.4f,.2f);
        // the shard drawn out and up to the right shoulder, the weight going back, the front foot lifting
        Key out=in.at(DiamondBlood.T_OUT).body(2,4,0).head(2,0,0).hips(.8f,-.2f,.45f)
            .main(-4.2f,.8f,-5.6f).mainPole(-.7f,.7f,.1f).off(6.5f,4.0f,-6.5f).offPole(.5f,.8f,.3f)
            .rfoot(-1.9f,.3f,0,8).lfoot(1.9f,-1.5f,1.4f,4);
        // cocked: turned well to the right and leaning back, the shard behind the head (the elbow out level with the
        // shoulder), the other arm pointing at the target, crouched on the back leg, the front foot stepping out
        Key cocked=out.at(COCKED).body(-7,34,-8).head(0,0,5).hips(1.5f,-.75f,1.1f)
            .main(-6.6f,-5.0f,3.2f).mainPole(-1,-.15f,-.35f).off(10.4f,1.4f,-7.4f).offPole(.15f,1,.3f)
            .rfoot(-2.0f,.8f,0,24).lfoot(2.2f,-5.0f,1.0f,10);
        // the front foot down: the hips start through while the shoulders and the hand still go back (the stretch)
        Key planted=cocked.at(PLANTED).body(-6,31,-7).head(0,0,4).hips(2.0f,-.4f,.2f)
            .main(-6.9f,-4.0f,4.3f).off(9.8f,2.6f,-6.6f).lfoot(2.2f,-5.0f,0,10);
        // the shoulders round, the elbow leading, the hand coming over the top of the shoulder by the ear
        Key over=planted.at(.318f).body(1,14,-1).head(2,0,0).hips(1.6f,.2f,-.6f)
            .main(-6.4f,-6.4f,1.2f).mainPole(-.9f,-.05f,-.45f).off(8.5f,6.0f,-2.5f).offPole(.4f,.5f,.8f)
            .rfoot(-2.0f,.8f,.15f,14);
        // the release: the arm whipped out ahead and up, fastest here and carried on; the torso over the front leg,
        // the other arm pulled in to the hip, the back heel coming up
        Key release=over.at(THROW_RELEASE).body(9,-4,8).head(4,0,-4).hips(1.4f,.7f,-1.7f)
            .main(-5.6f,-3.6f,-7.9f).mainPole(-.5f,.8f,.3f).off(7.0f,9.2f,1.5f).offPole(.3f,.2f,1)
            .rfoot(-2.0f,.6f,.45f,2).carried(1.25f);
        // followed through down across the body to the left thigh, bent over the front knee, the back foot dragged up
        Key follow=release.at(DiamondBlood.T_FOLLOW).body(20,-24,8).head(8,0,-2).hips(1.9f,.9f,-2.4f)
            .main(2.0f,9.4f,-5.6f).mainPole(-.6f,.2f,-.8f).off(6.6f,9.6f,3.0f).offPole(.3f,.1f,1)
            .rfoot(-1.6f,-1.0f,1.3f,-4);
        Key settle=follow.at(.52f).body(16,-25,6).head(6,0,-1).hips(1.6f,.7f,-2.0f)
            .main(1.4f,8.6f,-6.0f).mainPole(-.6f,.3f,-.7f).off(6.4f,9.8f,2.4f).rfoot(-1.8f,-1.6f,0,-4);
        // the front foot stepping back, then the back one
        Key stepFront=settle.at(.62f).body(8,-14,3).head(3,0,0).hips(.8f,.4f,-1.0f)
            .main(-3.0f,10.0f,-4.0f).mainPole(-.4f,.2f,.8f).off(6.4f,11.0f,1.0f).offPole(.25f,.1f,1)
            .lfoot(2.1f,-3.5f,1.6f,6);
        Key frontDown=stepFront.at(.69f).body(3,-6,1).head(1,0,0).hips(.4f,.1f,-.4f).lfoot(1.9f,0,0,0).rfoot(-1.8f,-1.4f,.4f,-2);
        Key stepBack=frontDown.at(.78f).body(.5f,-2,0).hips(.15f,0,-.1f).main(-6.2f,11.6f,-1.4f).off(6.6f,11.8f,-.4f).rfoot(-1.9f,-.4f,.8f,0);
        THROW=new Curve(a,in,out,cocked,planted,over,release,follow,settle,stepFront,frontDown,stepBack,rest(THROW_END));
    }
    /** A throw's whole body {@code c} seconds after its press (held as it was once stopped short at {@code stopped}). */
    static MotionPose throwing(float c,float stopped,boolean right){
        return pose(THROW.at(Float.isNaN(stopped)?c:Math.min(c,stopped)),right);
    }
    /** How much a throw holds the body {@code c} seconds after its press: in at once, out once they stand at rest again (sooner once stopped short). */
    static float throwWeight(float c,float stopped){
        float w=smooth(c/.06f)*(1-smooth((c-(THROW_END-.04f))/(DiamondBlood.T_BACK-THROW_END+.04f)));
        if(!Float.isNaN(stopped))w*=1-smooth((c-stopped)/DiamondBlood.CUT);
        return w;
    }
    /** How much a throw holds the other arm: a little after the rest (the first throw's comes from the bottle's tuck, which lets go meanwhile). */
    static float throwOffWeight(float c,float stopped){return throwWeight(c,stopped)*smooth((c-.04f)/.1f);}

    // ───────────────────────────── the body ─────────────────────────────

    /** Channels to a pose: the arms as their keys solved them (ARM_MAIN, ARM_OFF), the legs to their feet; mirrored for a left-handed user. */
    static MotionPose pose(float[] v,boolean right){
        MotionPose p=new MotionPose();
        p.rot(MotionPose.BODY,v[BODY],v[BODY+1],v[BODY+2]).rot(MotionPose.HEAD,v[HEAD],v[HEAD+1],v[HEAD+2]);
        p.bob=v[HIPS];p.shift=v[HIPS+1];p.lean=v[HIPS+2];
        MotionClips.plant(p,0,v[RFOOT],v[RFOOT+1],v[RFOOT+2],v[RFOOT+3]);
        MotionClips.plant(p,1,v[LFOOT],v[LFOOT+1],v[LFOOT+2],v[LFOOT+3]);
        for(int a=0;a<2;a++){
            int c=a==0?ARM_MAIN:ARM_OFF;
            float[] e=euler(new Quaternionf(v[c],v[c+1],v[c+2],v[c+3]).normalize());
            p.rot(a==0?MotionPose.RIGHT_ARM:MotionPose.LEFT_ARM,e[0],e[1],e[2]);p.elbow[a]=v[c+4];
        }
        return right?p:mirror(p);
    }
    static Vector3f vec(float[] v,int i){return new Vector3f(v[i],v[i+1],v[i+2]);}
    /** The pose mirrored left for right (a left-handed user's). */
    static MotionPose mirror(MotionPose p){
        MotionPose q=new MotionPose();
        for(int[] pair:new int[][]{{MotionPose.HEAD,MotionPose.HEAD},{MotionPose.BODY,MotionPose.BODY},{MotionPose.RIGHT_ARM,MotionPose.LEFT_ARM},
            {MotionPose.LEFT_ARM,MotionPose.RIGHT_ARM},{MotionPose.RIGHT_LEG,MotionPose.LEFT_LEG},{MotionPose.LEFT_LEG,MotionPose.RIGHT_LEG}}){
            float[] j=p.joint[pair[1]];q.rot(pair[0],j[0],-j[1],-j[2]);
        }
        q.elbow[0]=p.elbow[1];q.elbow[1]=p.elbow[0];q.knee[0]=p.knee[1];q.knee[1]=p.knee[0];
        q.bob=p.bob;q.shift=-p.shift;q.lean=p.lean;
        return q;
    }
    /**
     * The arm's angles (pitch, yaw, roll as the torso's child, degrees) and elbow (degrees) that put its fingers on
     * {@code target} from {@code shoulder} (torso px), the elbow toward {@code pole}; {@code side} -1 for the right arm,
     * 1 for the left (its hand a pixel off its pivot). Out of reach it points straight at it. (MiningPose.reach, to the
     * fingers, its twist from the elbow's hinge as ArrowStabPose.reach's.)
     */
    static float[] reach(Vector3f shoulder,Vector3f target,Vector3f pole,float side){
        Vector3f d=new Vector3f(target).sub(shoulder);float dist=d.length();
        float c=(dist*dist-side*side-ELBOW*ELBOW-FIST*FIST)/(2*ELBOW*FIST);
        float bend=-(float)Math.acos(Math.max(-1,Math.min(1,c)));
        Vector3f fist=new Vector3f(side,ELBOW+FIST*(float)Math.cos(bend),FIST*(float)Math.sin(bend)).normalize();
        Vector3f aim=new Vector3f(d).normalize();
        // the side the elbow sits on, square to the fist's line, from its hinge (the elbow turns about the arm's x): it
        // holds as the arm straightens out (where the bent elbow's own place runs out, the arm's twist about itself swung
        // round in a frame as the throw's arm whipped out straight: ArrowStabPose.reach's way)
        Vector3f hinge=new Vector3f(1,0,0).sub(new Vector3f(fist).mul(fist.x)).normalize();
        Vector3f elbowLocal=new Vector3f(hinge).cross(fist).normalize();
        Vector3f elbowWanted=perpendicular(new Vector3f(pole),aim,new Vector3f(0,1,0));
        Matrix3f local=new Matrix3f().setColumn(0,fist).setColumn(1,elbowLocal).setColumn(2,new Vector3f(fist).cross(elbowLocal));
        Matrix3f wanted=new Matrix3f().setColumn(0,aim).setColumn(1,elbowWanted).setColumn(2,new Vector3f(aim).cross(elbowWanted));
        Quaternionf q=new Quaternionf().setFromNormalized(wanted.mul(local.transpose())).normalize();
        float[] e=euler(q);
        return new float[]{e[0],e[1],e[2],bend/RAD};
    }
    private static Vector3f perpendicular(Vector3f v,Vector3f axis,Vector3f fallback){
        Vector3f p=new Vector3f(v).sub(new Vector3f(axis).mul(v.dot(axis)));
        if(p.lengthSquared()<1e-8f)p=new Vector3f(fallback).sub(new Vector3f(axis).mul(fallback.dot(axis)));
        return p.normalize();
    }
    /** A turn as a model part takes it: {pitch, yaw, roll} in degrees (Rz·Ry·Rx, as MotionRig decomposes it). */
    static float[] euler(Quaternionf q){
        float pitch=(float)Math.atan2(2*(q.w*q.x+q.y*q.z),1-2*(q.x*q.x+q.y*q.y));
        float yaw=(float)Math.asin(Math.max(-1,Math.min(1,2*(q.w*q.y-q.z*q.x))));
        float roll=(float)Math.atan2(2*(q.w*q.z+q.x*q.y),1-2*(q.y*q.y+q.z*q.z));
        return new float[]{pitch/RAD,yaw/RAD,roll/RAD};
    }
    static Quaternionf turn(float[] deg){return new Quaternionf().rotationZYX(deg[2]*RAD,deg[1]*RAD,deg[0]*RAD);}

    /** The torso's turn in a pose, and where its own origin (the neck, the body part's pivot) is in model px: as MotionRig lays it. */
    static Quaternionf torso(MotionPose p){return turn(p.joint[MotionPose.BODY]);}
    static Vector3f neck(MotionPose p){
        Vector3f hip=torso(p).transform(new Vector3f(0,12,0));
        return new Vector3f(p.shift-hip.x,12+p.bob-hip.y,p.lean-hip.z);
    }
    /** Where an arm's elbow ({@code fingers} false) or fingers are in a pose, in model px (as MotionRig lays the arm on the torso). */
    static Vector3f arm(MotionPose p,boolean rightArm,boolean fingers){
        Quaternionf t=torso(p);
        Vector3f socket=t.transform(new Vector3f(rightArm?-5:5,2,0)).add(neck(p));
        int a=rightArm?MotionPose.RIGHT_ARM:MotionPose.LEFT_ARM;
        Quaternionf q=new Quaternionf(t).mul(turn(p.joint[a]));
        float m=rightArm?1:-1;
        Vector3f at=q.transform(new Vector3f(-m,4,0)).add(socket);
        if(fingers)at.add(new Quaternionf(q).rotateX(p.elbow[rightArm?0:1]*RAD).transform(new Vector3f(0,6,0)));
        return at;
    }
    /** Where a leg's knee ({@code foot} false) or foot is in a pose, in model px. */
    static Vector3f leg(MotionPose p,boolean rightLeg,boolean foot){
        int l=rightLeg?MotionPose.RIGHT_LEG:MotionPose.LEFT_LEG;
        Vector3f hip=new Vector3f((rightLeg?-1.9f:1.9f)+p.shift,12+p.bob,p.lean);
        Quaternionf q=turn(p.joint[l]);
        Vector3f at=q.transform(new Vector3f(0,6,0)).add(hip);
        if(foot)at.add(new Quaternionf(q).rotateX(p.knee[rightLeg?0:1]*RAD).transform(new Vector3f(0,6,0)));
        return at;
    }
    /** A point of the model (px) in the world, on a body at {@code feet} facing {@code yaw} (the player model's size, 0.9375, as DiamondBlood.joint has it). */
    static Vec3d world(Vector3f m,Vec3d feet,float yaw){
        double s=.9375/16,ahead=-m.z*s,toRight=-m.x*s,up=(1.501*16-m.y)*s;
        Vec3d f=Vec3d.fromPolar(0,yaw),r=new Vec3d(-f.z,0,f.x);
        return feet.add(f.multiply(ahead)).add(r.multiply(toRight)).add(0,up,0);
    }
    /** Where the main hand's fingers are in the world for this pose (the main arm is the right one of a right-handed user's pose, the left one of a left-handed's). */
    static Vec3d hand(MotionPose p,boolean right,Vec3d feet,float yaw){return world(arm(p,right,true),feet,yaw);}
    /** Which way its forearm points (elbow to fingers, a unit vector). */
    static Vec3d forearm(MotionPose p,boolean right,Vec3d feet,float yaw){
        Vec3d d=world(arm(p,right,true),feet,yaw).subtract(world(arm(p,right,false),feet,yaw));
        return d.lengthSquared()<1e-8?Vec3d.fromPolar(0,yaw):d.normalize();
    }
    static float smooth(float v){v=v<0?0:v>1?1:v;return v*v*(3-2*v);}
}
