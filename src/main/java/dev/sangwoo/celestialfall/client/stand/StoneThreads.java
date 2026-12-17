package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonParser;
import dev.sangwoo.celestialfall.CelestialFall;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * The string the middle of Stone Free's right arm runs out as through its strong punch (2.200.0, user request: "스톤프리가
 * 팔 중간이 실로 변하고 늘려서 주먹이 적을 맞추는거야"; asked how it should look, they took the recommendation: several
 * strands in the arm's own colours). Geometry only, nothing of the game's: {@link StoneFreeRenderer} draws what this lays
 * out, in the arm's own space, with the model's own texture.
 * <p>
 * The bundle hangs along the arm's axis from where the upper arm ends ({@code v} 0) to where the forearm begins ({@code v}
 * 1), {@code length} blocks apart. Each strand leaves the cut end of the upper arm at its own place on the arm's
 * cross-section and enters the forearm's cut end at the same place, so the two ends stay whole as the arm runs out; in
 * between the strands gather into one cord, twisted round each other (the twist grows with the length and is none at
 * either end, so neither end turns as the arm runs out), each weaving a little in and out of it. Wound back in
 * ({@code slack}) the cord hangs loose: it sags the way {@code downX, downZ} points and waves along its length, the wave
 * running down it with {@code spin}. Everything is a continuous function of the length, the slack and the clock, so
 * nothing of it jumps from one frame to the next.
 * <p>
 * Each strand takes its colour from one texel of the model's own texture, picked off the arm's own faces by the
 * generator (tools/stand/make_stone_free.py writes stone_free_threads.json with the stances): were the user to repaint
 * the arm, the generator run again would pick the strands' colours anew. The model and its texture are not changed.
 */
public final class StoneThreads {
    /** A sixteenth of a block: a unit of the model. */
    static final float UNIT=1/16f;
    /** How far across the arm the strands leave its cut ends (half the cross-section's width and depth: the arm is 3 by 3.26 units). */
    static final float ACROSS_X=1.2f*UNIT,ACROSS_Z=1.35f*UNIT;
    /** The cord's radius, half a strand's width, and how far into each cut end the strands are rooted. */
    static final float CORD=.62f*UNIT,HALF=.21f*UNIT,ROOT=.3f*UNIT;
    /** Blocks along the cord the strands take to gather from a cut end into it. */
    static final float GATHER=.13f;
    /** Turns of twist at the cord's middle for each block of its length; how much of it comes undone as it hangs loose. */
    static final float TURNS=.3f,UNTWIST=.45f;
    /** Hanging loose: how far it sags at its middle for each block of its length and at most (blocks), and how far it waves. */
    static final float SAG=.05f,SAG_MOST=.42f,WAVE=.022f,WAVE_MOST=.16f;
    /** The pieces a strand is drawn in: so many and for each block of its length, and no more than. */
    static final int PIECES=8,PIECES_A_BLOCK=10,PIECES_MOST=96;

    private static float[] u,v,angle,spread,inCord,shade,phase;
    private static float knuckles=10*UNIT,upperEnd=4.324f*UNIT,forearmTop=3.7125f*UNIT;
    private StoneThreads(){}

    /** Takes one flat piece of a strand: its four corners (x, y, z each), where on the texture it takes its colour, how light it is, and the way it faces. */
    public interface Sink {
        void quad(float[] corners,float u,float v,float shade,float nx,float ny,float nz);
    }

    private static void load(){
        if(u!=null)return;
        float[] us=new float[0],vs=new float[0];
        try(var in=StoneThreads.class.getResourceAsStream("/assets/celestialfall/stands/stone_free_threads.json")){
            var root=JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in,"threads"),StandardCharsets.UTF_8)).getAsJsonObject();
            float w=root.get("width").getAsFloat(),h=root.get("height").getAsFloat();
            var texels=root.getAsJsonArray("texels");
            us=new float[texels.size()];vs=new float[texels.size()];
            for(int i=0;i<us.length;i++){var t=texels.get(i).getAsJsonArray();us[i]=t.get(0).getAsFloat()/w;vs[i]=t.get(1).getAsFloat()/h;}
            var arm=root.getAsJsonObject("arm");
            knuckles=arm.get("knuckles").getAsFloat()*UNIT;upperEnd=arm.get("upper_end").getAsFloat()*UNIT;forearmTop=arm.get("forearm_top").getAsFloat()*UNIT;
        }catch(Exception e){
            CelestialFall.LOGGER.error("Stone Free's strands could not be read",e);
        }
        int n=us.length;
        angle=new float[n];spread=new float[n];inCord=new float[n];shade=new float[n];phase=new float[n];
        for(int i=0;i<n;i++){
            // round the cross-section in turn, every other one nearer its middle, so the cut ends are filled
            angle[i]=(float)(Math.PI*2*(i+.37*hash(i*3+1))/n);
            spread[i]=i%2==0?.92f:.5f+.2f*hash(i*5+2);
            inCord[i]=.4f+.6f*hash(i*7+3);
            shade[i]=.84f+.16f*hash(i*11+4);
            phase[i]=(float)(Math.PI*2*hash(i*13+5));
        }
        u=us;v=vs;
    }
    /** A number from 0 to 1 that is always the same for the same {@code n}. */
    static float hash(int n){n=(n<<13)^n;n=n*(n*n*15731+789221)+1376312589;return ((n&0x7fffffff)%10007)/10006f;}

    /** How many strands the cord has (0 if its file could not be read: none is drawn). */
    public static int strands(){load();return u.length;}
    /** From its shoulder's joint down the arm (blocks at the arm's size 1): to its knuckles, to where the upper arm's cubes end, and to where the forearm's begin. */
    public static float knuckles(){load();return knuckles;}
    public static float upperEnd(){load();return upperEnd;}
    public static float forearmTop(){load();return forearmTop;}
    /** How many pieces a strand of a cord {@code length} blocks long is drawn in. */
    static int pieces(float length){return Math.max(PIECES,Math.min(PIECES_MOST,PIECES+Math.round(PIECES_A_BLOCK*length)));}

    /**
     * Where strand {@code i} is {@code s} of the way along a cord {@code length} blocks long (0 at the upper arm, 1 at
     * the forearm): into {@code out}, blocks across the arm (its x and z) from its axis.
     */
    static void at(int i,float s,float length,float slack,float spin,float downX,float downZ,float[] out){
        load();
        s=s<0?0:s>1?1:s;
        float along=s*length,left=(1-s)*length;
        // how much of it is still spread as at a cut end (1 at either end, none once gathered)
        float open=(float)Math.min(1,Math.exp(-along/GATHER)+Math.exp(-left/GATHER));
        float bow=(float)Math.sin(Math.PI*s);
        float twist=(float)(Math.PI*2*TURNS*length*(1-UNTWIST*slack))*bow;
        // in the cord: round its middle, weaving in and out a little, looser as it hangs loose
        float weave=1+.3f*(float)Math.sin(along*7.5f+phase[i]);
        float r=CORD*inCord[i]*weave*(1+.9f*slack);
        float a=angle[i]+twist;
        float cx=(float)Math.cos(a)*r,cz=(float)Math.sin(a)*r;
        float ex=(float)Math.cos(angle[i])*ACROSS_X*spread[i],ez=(float)Math.sin(angle[i])*ACROSS_Z*spread[i];
        float x=ex*open+cx*(1-open),z=ez*open+cz*(1-open);
        // hanging loose: the whole cord sags and a wave runs down it
        if(slack>0){
            float sag=Math.min(SAG_MOST,SAG*length)*slack*bow;
            float wave=Math.min(WAVE_MOST,WAVE*length)*slack*bow;
            float w=along*2.6f-spin*9;
            x+=downX*sag+(float)Math.sin(w)*wave;
            z+=downZ*sag+(float)Math.cos(w*.83f+1.3f)*wave;
        }
        out[0]=x;out[1]=z;
    }

    /**
     * Lays the cord out: from {@code top} down the arm's axis to {@code top-length} (the arm's own y, blocks), the axis at
     * ({@code axisX}, {@code axisZ}). Each strand is drawn as two flat ribbons crossed, so it shows from every side.
     */
    public static void lay(float axisX,float top,float axisZ,float length,float slack,float spin,float downX,float downZ,Sink sink){
        load();
        if(length<=0||u.length==0)return;
        int n=pieces(length);float[] p=new float[2],q=new float[2],c=new float[12];
        for(int i=0;i<u.length;i++){
            at(i,0,length,slack,spin,downX,downZ,p);
            for(int k=1;k<=n;k++){
                float s0=(k-1)/(float)n,s1=k/(float)n;
                at(i,s1,length,slack,spin,downX,downZ,q);
                float x0=axisX+p[0],z0=axisZ+p[1],y0=top-s0*length,x1=axisX+q[0],z1=axisZ+q[1],y1=top-s1*length;
                // across the arm's x, facing along its z
                c[0]=x0-HALF;c[1]=y0;c[2]=z0;c[3]=x0+HALF;c[4]=y0;c[5]=z0;c[6]=x1+HALF;c[7]=y1;c[8]=z1;c[9]=x1-HALF;c[10]=y1;c[11]=z1;
                sink.quad(c,u[i],v[i],shade[i],0,0,1);
                // across its z, facing along its x
                c[0]=x0;c[1]=y0;c[2]=z0-HALF;c[3]=x0;c[4]=y0;c[5]=z0+HALF;c[6]=x1;c[7]=y1;c[8]=z1+HALF;c[9]=x1;c[10]=y1;c[11]=z1-HALF;
                sink.quad(c,u[i],v[i],shade[i]*.93f,1,0,0);
                p[0]=q[0];p[1]=q[1];
            }
        }
    }
}
