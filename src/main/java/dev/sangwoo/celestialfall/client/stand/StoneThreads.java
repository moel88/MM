package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonParser;
import dev.sangwoo.celestialfall.CelestialFall;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Objects;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The thread the middle of Stone Free's right arm runs out as through its strong punch (2.200.0, user request:
 * "스톤프리가 팔 중간이 실로 변하고 늘려서 주먹이 적을 맞추는거야"). (2.201.0, user request: "실을 한 줄로 만들어 그리고 실
 * 퀄리티를 엄청 올리고 원작 스톤프리 실처럼 만들어"; asked how, they took every recommendation: the arm's end comes
 * undone like wound thread, turning in a spiral, and runs on as one thread; thin as sewing thread; pale sky blue with
 * white.) Geometry only, nothing of the game's: {@link StoneFreeRenderer} draws what this lays out, with the thread's own
 * picture (tools/stand/make_stone_thread.py). The model and its texture are not changed. (2.230.0) Where the arm parts and
 * what it is wound round there are each of its skins' own ({@link Arm}).
 * <p>
 * One thread, from the end of the upper arm to the top of the forearm, {@code length} blocks apart along the arm's axis.
 * At each of the two it is wound on the arm: a few turns lying side by side round the arm's own cubes there (a coil that
 * grows from nothing as the first of the thread runs out, so nothing appears at once), from which it comes away turning,
 * its turns opening and closing in on the arm's axis (a cone of some three turns), and runs along the axis as one
 * straight line to the cone and the coil at the other end. With little of it run out the two cones are one spring
 * between the two ends. The whole of it turns about the axis as it runs out or is wound in ({@link #SPIN}), so the coils
 * are seen to unwind.
 * <p>
 * Along the axis the line is taut. Flying out, small ripples run down it to the fist ({@code ripple}); as the blow lands
 * it quivers as a plucked string does, dying away ({@code quiver}: {@link #lay} draws it once where it is and twice more,
 * faint, at the two ends of its swing, as a string seen quivering is seen); wound back in, it hangs loose ({@code
 * slack}): it sags the way {@code downX, downZ} points and soft curves run up it. Everything is a continuous function of
 * the length and the clock, and neither end moves for any of it.
 * <p>
 * Drawn as a ribbon that faces the eye (a round thread from wherever it is seen), never narrower on the screen than
 * {@link #LEAST} of the screen's height (ten blocks away a thread this thin would be less than a pixel, and flicker);
 * near, with its twist and its dark edges; far, where it is a pixel or two wide, as a plain pale line.
 */
public final class StoneThreads {
    /** A sixteenth of a block: a unit of the model. */
    static final float UNIT=1/16f;
    /** The thread's radius: thin as sewing thread beside an arm three units wide. */
    static final float RADIUS=.19f*UNIT;
    /** Wound on the arm: from one turn to the next (they lie side by side), and how far off the arm's faces its middle lies. */
    static final float PITCH=2.1f*RADIUS,CLEAR=1.35f*RADIUS;
    /** Blocks of thread run out by which its coils are whole (they grow with it from nothing). */
    static final float COILED=.3f;
    /** Coming away from a coil: blocks along the arm over which it closes in on the axis, and over which its turns open (they thin out as e^(-a/OPEN)). */
    static final float GATHER=.32f,OPEN=.07f;
    /** Turns the whole of it turns about the arm for each block run out. */
    static final float SPIN=.3f;
    /** Hanging loose: how far it sags at its middle for each block of its length and at most (blocks), and how far its curves swing. */
    static final float SAG=.05f,SAG_MOST=.42f,WAVE=.03f,WAVE_MOST=.2f;
    /** Flying out: how far its ripples swing for each block of its length and at most. */
    static final float RIPPLE=.012f,RIPPLE_MOST=.06f;
    /** As the blow lands: how far it quivers for each block of its length and at most, and how fast (swings a second: its three tones). */
    static final float QUIVER=.011f,QUIVER_MOST=.075f;
    static final float[] TONES={11,17,23};
    /** How faint it is drawn at each end of its quiver's swing. */
    static final float BLUR=.3f;
    /** The pieces it is drawn in: no longer than (blocks), no more of a turn than, and no more than so many. */
    static final float PIECE=.1f,PIECE_TURN=1/32f;
    static final int MOST=640;
    /** Its picture: blocks of thread one width of the picture covers; the picture's rows (of its height) seen near and seen far. */
    static final float TWIST=.28f;
    static final float NEAR_V0=.5f/32,NEAR_V1=15.5f/32,FAR_V0=20.5f/32,FAR_V1=27.5f/32;
    /** The least it is wide on the screen (of the screen's height), and the pixels wide from which it is drawn as near and by which wholly so. */
    static final float LEAST=.0038f,NEAR_FROM=5,NEAR_WHOLE=9;
    /** How much nearer the eye its near picture is drawn than its far one (of its distance: the one lies on the other). */
    static final float LIFT=.004f;

    /**
     * (2.230.0) A skin's right arm as the thread needs it (blocks at the arm's size 1): from its shoulder's joint down to its
     * knuckles, to where its upper arm ends and to where its forearm begins; how far up each of those two ends it is wound
     * once its coils are whole; and what it is wound round there: where the middle is across the arm from the axis (x, z)
     * and half the width and depth.
     */
    record Arm(float knuckles,float upperEnd,float forearmTop,float wound,float[] upper,float[] forearm){
        /** How many turns it is wound at each end. */
        float turns(){return wound/PITCH;}
    }
    private static final EnumMap<StoneSkin,Arm> ARMS=new EnumMap<>(StoneSkin.class);
    private StoneThreads(){}

    /** Takes one flat piece of the thread: its four corners (x, y, z each, as {@link #lay}'s matrix has them), where on the picture each end lies, and how solid each end is. */
    public interface Sink {
        void quad(float[] corners,float u0,float u1,float v0,float v1,float alpha0,float alpha1);
    }

    /** A skin's right arm, from the file its tool writes (tools/stand/sculpt_stone_free.py, make_stone_free.py). */
    static Arm arm(StoneSkin skin){
        var known=ARMS.get(skin);if(known!=null)return known;
        Arm arm;
        try(var in=StoneThreads.class.getResourceAsStream(skin.threads)){
            var root=JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in,"threads"),StandardCharsets.UTF_8)).getAsJsonObject();
            var a=root.getAsJsonObject("arm");var w=root.getAsJsonObject("wound");
            arm=new Arm(a.get("knuckles").getAsFloat()*UNIT,a.get("upper_end").getAsFloat()*UNIT,a.get("forearm_top").getAsFloat()*UNIT,w.get("units").getAsFloat()*UNIT,box(w.getAsJsonArray("upper")),box(w.getAsJsonArray("forearm")));
        }catch(Exception e){
            CelestialFall.LOGGER.error("Stone Free's thread ("+skin+") could not be read",e);
            arm=new Arm(10*UNIT,4*UNIT,4*UNIT,.9f*UNIT,new float[]{0,0,1.5f*UNIT,1.5f*UNIT},new float[]{0,0,1.5f*UNIT,1.5f*UNIT});
        }
        ARMS.put(skin,arm);return arm;
    }
    /** A box of the model's as the game draws it: GeckoLib draws a Bedrock model mirrored across its x. */
    private static float[] box(com.google.gson.JsonArray from){
        return new float[]{-from.get(0).getAsFloat()*UNIT,from.get(1).getAsFloat()*UNIT,from.get(2).getAsFloat()*UNIT,from.get(3).getAsFloat()*UNIT};
    }
    /** From its shoulder's joint down the arm to its knuckles (blocks at the arm's size 1): as far in either skin (its fist lands where its skill says). */
    public static float knuckles(){return arm(StoneSkin.ORIGINAL).knuckles();}

    static float smooth(float x){x=x<0?0:x>1?1:x;return x*x*(3-2*x);}
    /** How far up each end of the arm it is wound with {@code length} blocks of it run out. */
    static float coil(Arm arm,float length){return arm.wound()*smooth(length/COILED);}
    /** How far along the arm's axis from the nearer of its two ends (blocks; 0 on the coils, and smooth where the two are as near). */
    static float within(float a,float length){
        final float k=.03f;
        double m=-k*Math.log(Math.exp(-a/k)+Math.exp(-(length-a)/k));
        return m<0?0:(float)m;
    }
    /** How far out from the axis it lies {@code a} blocks along (1 wound on the arm, 0 on the axis). */
    static float out(float a,float length){return 1-smooth(within(a,length)/GATHER);}
    /** Turns it has made about the axis {@code a} blocks along from the upper arm's end (wound on the arm above it, a turn each PITCH; the turns opening as it comes away, closing again to the forearm). */
    static float turned(float a,float length){
        float half=length*.5f;
        if(a<0)return a/PITCH;
        if(a<=half)return away(a);
        if(a<=length)return 2*away(half)-away(length-a);
        return 2*away(half)+(a-length)/PITCH;
    }
    private static float away(float a){return OPEN/PITCH*(1-(float)Math.exp(-a/OPEN));}
    /** Turns a block it makes {@code a} blocks along. */
    static float turning(float a,float length){
        if(a<0||a>length)return 1/PITCH;
        return (float)Math.exp(-Math.min(a,length-a)/OPEN)/PITCH;
    }

    /**
     * The line lying {@code off} off the faces of a box {@code halfX} by {@code halfZ} (its halves) all the way round it
     * (straight along its faces, a quarter of a circle round each corner): where it is {@code turn} of the way round
     * (turns: by its length, from the middle of the face on its +x side towards +z), into {@code out} from the box's
     * middle.
     */
    static void around(double turn,double halfX,double halfZ,double off,double[] out){
        double arc=Math.PI*.5*off,whole=4*(halfX+halfZ)+4*arc;
        double at=(turn-Math.floor(turn))*whole;
        // four quarters alike: half a face, a corner, half the next face (each turned a quarter round from the last)
        double a=halfZ,b=halfX,x,z;int quarter=0;
        while(true){
            double part=a+arc+b;
            if(at<=part||quarter==3)break;
            at-=part;quarter++;double t=a;a=b;b=t;
        }
        if(at<=a){x=b+off;z=at;}
        else if(at<=a+arc){double w=(at-a)/off;x=b+Math.cos(w)*off;z=a+Math.sin(w)*off;}
        else{x=b-(at-a-arc);z=a+off;}
        // (in a quarter of its own: x out from the face it starts on, z along it)
        switch(quarter){
            case 0->{out[0]=x;out[1]=z;}
            case 1->{out[0]=-z;out[1]=x;}
            case 2->{out[0]=-x;out[1]=-z;}
            default->{out[0]=z;out[1]=-x;}
        }
    }
    /**
     * Where the thread's middle is {@code a} blocks down the arm's axis from the upper arm's end (from {@code -coil} on
     * the upper arm to {@code length+coil} on the forearm), {@code length} blocks of it run out of {@code arm}: into {@code
     * out}, blocks across the arm (its x and z) from its axis. {@code swing}: 0 as it is this moment; 1 and -1 at the two ends
     * of its quiver's swing.
     */
    static void at(Arm arm,float a,float length,float slack,float spin,float quiver,float ripple,float downX,float downZ,int swing,float[] out){
        float[] upper=arm.upper(),forearm=arm.forearm();
        float rho=out(a,length);
        float s=length<=1e-6f?0:a/length;s=s<0?0:s>1?1:s;
        // wound round the arm itself: the upper arm above, the forearm below
        float cx=upper[0]+(forearm[0]-upper[0])*s,cz=upper[1]+(forearm[1]-upper[1])*s;
        float hx=upper[2]+(forearm[2]-upper[2])*s,hz=upper[3]+(forearm[3]-upper[3])*s;
        double turn=SPIN*length+turned(a,length),angle=Math.PI*2*turn;
        // on the arm it lies CLEAR off its faces all the way round, corners and all; round as it closes in on the axis
        double[] on=ON.get();around(turn,hx,hz,CLEAR,on);
        double square=rho*rho,round=(hx+hz)*.5+CLEAR;
        float x=(float)(cx+on[0]*square+Math.cos(angle)*round*(1-square))*rho,z=(float)(cz+on[1]*square+Math.sin(angle)*round*(1-square))*rho;
        float free=1-rho;
        if(free>0){
            float bow=(float)Math.sin(Math.PI*s)*free;
            if(slack>0){
                // hanging loose: it sags, and soft curves run up it to the arm
                float sag=Math.min(SAG_MOST,SAG*length)*slack*bow,wave=Math.min(WAVE_MOST,WAVE*length)*slack*bow;
                float w=a*2.6f+spin*9;
                x+=downX*sag+((float)Math.sin(w)+.35f*(float)Math.sin(w*2.3f+.7f))*wave;
                z+=downZ*sag+((float)Math.cos(w*.83f+1.3f)+.35f*(float)Math.cos(w*1.9f+2.1f))*wave;
            }
            if(ripple>0){
                // flying out: ripples run down it to the fist
                float amp=Math.min(RIPPLE_MOST,RIPPLE*length)*ripple*bow,w=a*5.2f-spin*60;
                x+=(float)Math.sin(w)*amp;z+=(float)Math.cos(w*1.13f+.4f)*amp;
            }
            if(quiver>0){
                // the blow landed: a plucked string's three tones, up and down and a little across
                float amp=Math.min(QUIVER_MOST,QUIVER*length)*quiver*free;
                double one=Math.sin(Math.PI*s),two=Math.sin(Math.PI*2*s),three=Math.sin(Math.PI*3*s);
                float up,across;
                if(swing==0){
                    double t=Math.PI*2*spin;
                    up=(float)(one*Math.cos(t*TONES[0])+.5*two*Math.cos(t*TONES[1]+1)+.28*three*Math.cos(t*TONES[2]+2));
                    across=(float)(.4*one*Math.cos(t*13+2));
                }else{
                    up=swing*(float)(.9*one+.3*Math.abs(two));across=0;
                }
                x+=(downX*up-downZ*across)*amp;z+=(downZ*up+downX*across)*amp;
            }
        }
        out[0]=x;out[1]=z;
    }

    /** The thread's middle line, laid out in pieces: how many points, where each is (blocks from the axis at the upper arm's end: y down the arm is negative), how far along the thread it is, and how far out from the axis (1 wound on the arm). */
    static final class Line {
        int n;
        final float[] x=new float[MOST],y=new float[MOST],z=new float[MOST],along=new float[MOST],out=new float[MOST];
    }
    /** Lays the middle line out into {@code line}: finer where it turns, no piece longer than PIECE. */
    static void line(Arm arm,float length,float slack,float spin,float quiver,float ripple,float downX,float downZ,int swing,Line line){
        line.n=0;
        if(length<=0)return;
        float coil=coil(arm,length),end=length+coil,a=-coil;float[] p=new float[2];
        float along=0;
        while(true){
            at(arm,a,length,slack,spin,quiver,ripple,downX,downZ,swing,p);
            int i=line.n++;
            line.x[i]=p[0];line.y[i]=-a;line.z[i]=p[1];line.out[i]=out(a,length);
            if(i>0){
                float dx=p[0]-line.x[i-1],dy=line.y[i]-line.y[i-1],dz=p[1]-line.z[i-1];
                along+=(float)Math.sqrt(dx*dx+dy*dy+dz*dz);
            }
            line.along[i]=along;
            if(a>=end)break;
            float step=Math.min(PIECE,PIECE_TURN/turning(a,length));
            // (where it closes in on the axis it bends: shorter pieces there)
            float in=within(a,length);if(in<GATHER)step=Math.min(step,GATHER/12);
            float next=a+step;
            // its ends, and where it leaves the arm's two ends, are points of it
            if(a<0&&next>0)next=0;else if(a<length&&next>length)next=length;
            if(next>end||line.n>=MOST-1)next=end;
            a=next;
        }
    }

    /**
     * Lays the thread run out of {@code arm} out as ribbons facing the eye, in the space {@code pose} turns the arm's own
     * into (the eye at its origin: the game's view). The arm's axis is at ({@code axisX}, {@code axisZ}), the upper arm's end at {@code top}
     * (the arm's own y, blocks). {@code pixel}: how wide a pixel is a block from the eye (blocks; 0: it is drawn as wide as
     * it is, as near), and {@code screen} the screen's height in pixels. Returns how many pieces it gave.
     */
    static int lay(Arm arm,Matrix4f pose,float axisX,float top,float axisZ,float length,float slack,float spin,float quiver,float ripple,float downX,float downZ,float pixel,float screen,Sink sink){
        if(length<=0)return 0;
        Line line=LINE.get();
        // the way the arm's axis and the world's up lie as seen: which side of the thread is its lit one
        Vector3f axis=pose.transformDirection(new Vector3f(0,-1,0)),high=pose.transformDirection(new Vector3f(downX,0,downZ)).negate();
        if(axis.lengthSquared()>1e-12f)axis.normalize();
        if(high.lengthSquared()>1e-12f)high.normalize();else high.set(0,1,0);
        int given=0;
        line(arm,length,slack,spin,quiver,ripple,downX,downZ,0,line);
        given+=ribbons(pose,axisX,top,axisZ,line,axis,high,pixel,screen,1,true,sink);
        if(quiver>.02f){
            float faint=BLUR*Math.min(1,quiver*1.5f);
            for(int swing=-1;swing<=1;swing+=2){
                line(arm,length,slack,spin,quiver,ripple,downX,downZ,swing,line);
                given+=ribbons(pose,axisX,top,axisZ,line,axis,high,pixel,screen,faint,false,sink);
            }
        }
        return given;
    }
    private static final ThreadLocal<Line> LINE=ThreadLocal.withInitial(Line::new);
    private static final ThreadLocal<double[]> ON=ThreadLocal.withInitial(()->new double[2]);
    private static final ThreadLocal<float[][]> SEEN=ThreadLocal.withInitial(()->new float[8][MOST]);

    /** How wide half the thread is drawn {@code far} blocks from the eye, {@code out} from the axis (wound on the arm it is as wide as it is: its turns lie side by side). */
    static float half(float far,float out,float pixel,float screen){
        float least=pixel*screen*LEAST*.5f*far;
        return RADIUS+Math.max(0,least-RADIUS)*(1-out);
    }
    /** How much of its near picture shows where half of it is drawn {@code half} wide, {@code far} blocks from the eye. */
    static float near(float half,float far,float pixel){
        if(pixel<=0||far<=0)return 1;
        return smooth((2*half/(pixel*far)-NEAR_FROM)/(NEAR_WHOLE-NEAR_FROM));
    }
    private static int ribbons(Matrix4f pose,float axisX,float top,float axisZ,Line line,Vector3f axis,Vector3f high,float pixel,float screen,float alpha,boolean near,Sink sink){
        int n=line.n;if(n<2)return 0;
        float[][] seen=SEEN.get();
        float[] vx=seen[0],vy=seen[1],vz=seen[2],sx=seen[3],sy=seen[4],sz=seen[5],shows=seen[6],lit=seen[7];
        Vector3f p=new Vector3f(),t=new Vector3f(),side=new Vector3f(),ref=new Vector3f(),last=new Vector3f();
        for(int i=0;i<n;i++){
            pose.transformPosition(p.set(axisX+line.x[i],top+line.y[i],axisZ+line.z[i]));
            vx[i]=p.x;vy[i]=p.y;vz[i]=p.z;
        }
        for(int i=0;i<n;i++){
            int a=Math.max(0,i-1),b=Math.min(n-1,i+1);
            t.set(vx[b]-vx[a],vy[b]-vy[a],vz[b]-vz[a]);
            p.set(vx[i],vy[i],vz[i]);
            float far=p.length();
            // across the thread, square to the eye's line to it
            t.cross(p,side);
            float len=side.length();
            if(len<1e-9f*Math.max(1e-6f,far)){if(i>0)side.set(last);else side.set(high);}
            else side.div(len);
            // its lit side: up, where it runs along the arm; along the arm, where it is wound round it
            float o=line.out[i];
            ref.set(high).mul(1-o).add(axis.x*o,axis.y*o,axis.z*o);
            // (its two edges keep their sides from piece to piece, so that none is twisted; which of them is the lit one is each piece's own)
            if(i>0?side.dot(last)<0:side.dot(ref)<0)side.negate();
            last.set(side);
            lit[i]=side.dot(ref)>=0?1:0;
            float h=half(far,o,pixel,screen);
            sx[i]=side.x*h;sy[i]=side.y*h;sz[i]=side.z*h;shows[i]=near?near(h,far,pixel):0;
        }
        int given=0;float[] c=new float[12];
        for(int i=0;i+1<n;i++){
            float u0=line.along[i]/TWIST,u1=line.along[i+1]/TWIST;
            corners(c,vx,vy,vz,sx,sy,sz,i,0);
            sink.quad(c,u0,u1,FAR_V0,FAR_V1,alpha,alpha);given++;
            if(shows[i]>.003f||shows[i+1]>.003f){
                corners(c,vx,vy,vz,sx,sy,sz,i,LIFT);
                // (the picture's first row is its lit side)
                boolean up=lit[i]+lit[i+1]>=1;
                sink.quad(c,u0,u1,up?NEAR_V0:NEAR_V1,up?NEAR_V1:NEAR_V0,alpha*shows[i],alpha*shows[i+1]);given++;
            }
        }
        return given;
    }
    private static void corners(float[] c,float[] vx,float[] vy,float[] vz,float[] sx,float[] sy,float[] sz,int i,float lift){
        int j=i+1;float k=1-lift;
        c[0]=(vx[i]+sx[i])*k;c[1]=(vy[i]+sy[i])*k;c[2]=(vz[i]+sz[i])*k;
        c[3]=(vx[i]-sx[i])*k;c[4]=(vy[i]-sy[i])*k;c[5]=(vz[i]-sz[i])*k;
        c[6]=(vx[j]-sx[j])*k;c[7]=(vy[j]-sy[j])*k;c[8]=(vz[j]-sz[j])*k;
        c[9]=(vx[j]+sx[j])*k;c[10]=(vy[j]+sy[j])*k;c[11]=(vz[j]+sz[j])*k;
    }
}
