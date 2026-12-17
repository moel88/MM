package dev.sangwoo.celestialfall.client.stand;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.client.stand.StoneBodyShapes.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Where the thread of Stone Free's Y lies on its user's body (2.202.0, user request: "그냥 Y를 누르면 몸이 실로 변해
 * 구멍을 만들어 적의 평타를 통과 ... Y홀드는 실로 자신의 몸을 꿰매서 30회복 ... 특히 실 퀄리티를 높게 만들어줘"): the
 * threads come loose at four places, no two alike and each on a slant; a hole whole on the torso, with the same edge
 * the shader cuts, the body's threads drawn aside round it without ever crossing or entering it, and threads thrown out
 * of it that never hang across it; seams sewn by one thread laced to and fro, on the body's surface, drawn together as
 * it is drawn tight. All of it finite at any moment.
 */
class StoneBodyShapesTest {
    static final int[] SEEDS={0,1,7,-3,12345,-987654,Integer.MAX_VALUE,Integer.MIN_VALUE};
    static void finite(float[] p,String what){for(float v:p)assertTrue(Float.isFinite(v),what);}

    // ───────────────────────────── the loose places ─────────────────────────────

    @Test void fourPlacesComeLooseOneForEachPass(){
        assertEquals(dev.sangwoo.celestialfall.stand.StoneFreeRules.BODY_PASSES,PLACES);
        var parts=new java.util.HashSet<Integer>();
        for(int k=0;k<PLACES;k++)for(boolean slim:new boolean[]{false,true}){
            var p=place(k,slim);assertEquals(9,p.length);parts.add((int)p[0]);
            assertTrue(p[2]>0&&p[3]>0&&p[6]>0&&Math.abs(p[8])==1,"place "+k);
        }
        assertEquals(PLACES,parts.size(),"each place on a part of its own");
    }
    @Test void looseThreadsLieOnTheirLimbEachOnItsOwnSlant(){
        float[] a=new float[3],b=new float[3];
        for(int k=0;k<PLACES;k++)for(boolean slim:new boolean[]{false,true}){
            var p=place(k,slim);
            // how long the part is the place is on (px from its pivot): an upper arm or a thigh 6, the torso 12
            float least=p[0]==RIGHT_ARM?-2:0,most=p[0]==TORSO?12:6;
            for(int j=0;j<THREADS;j++){
                float turned=0,ran=0;
                for(int i=0;i<=40;i++){
                    float u=i/40f;wound(p,j,1,u,a);finite(a,"place "+k+" thread "+j);
                    assertTrue(a[1]>=least-.7f&&a[1]<=most,"place "+k+" thread "+j+" stays on its part: y "+a[1]);
                    // off the limb's faces, never in it
                    float dx=Math.abs(a[0]-p[1])-p[2],dz=Math.abs(a[2])-p[3];
                    assertTrue(Math.max(dx,dz)>.2f,"place "+k+" thread "+j+" lies off the limb at "+u);
                    if(i>0){turned+=(float)Math.hypot(a[0]-b[0],a[2]-b[2]);ran+=Math.abs(a[1]-b[1]);}
                    System.arraycopy(a,0,b,0,3);
                }
                // a slant that can be seen: at least a pixel along the limb for every five round it
                assertTrue(ran>.2f*turned,"place "+k+" thread "+j+" lies on a slant: "+ran+" along, "+turned+" round");
                assertTrue(turned>1.5f,"place "+k+" thread "+j+" is wound on the limb");
            }
            // no two alike: they leave the limb apart from one another
            var f=new Leave[THREADS];
            for(int j=0;j<THREADS;j++){f[j]=new Leave();leave(p,j,77,1,f[j]);}
            for(int j=0;j<THREADS;j++)for(int i=0;i<j;i++)
                assertTrue(Math.abs(f[i].x-f[j].x)+Math.abs(f[i].y-f[j].y)+Math.abs(f[i].z-f[j].z)>.8f,"place "+k+": threads "+i+" and "+j+" leave it apart");
        }
        // two of the three go the other way along the limb from each other: they cross
        assertTrue(LOOSE_RUN[0]*LOOSE_RUN[1]<0);
    }
    @Test void aLooseThreadsEndStartsWhereItLeavesTheLimbAndFades(){
        float[] out=new float[5],down={0,1,0},none={0,0,0},drag={3,0,-2};
        for(int seed:SEEDS)for(int k=0;k<PLACES;k++)for(int j=0;j<THREADS;j++){
            var p=place(k,false);var f=new Leave();leave(p,j,seed,1,f);
            assertEquals(1,Math.sqrt(f.tx*f.tx+f.ty*f.ty+f.tz*f.tz),1e-3);
            assertEquals(1,Math.hypot(f.nx,f.nz),1e-3);
            assertTrue(f.length>=6.5f&&f.length<12.5f,"a free end a hand or so long: "+f.length);
            tail(f,j,seed,0,1,.37f,down,drag,out);
            assertEquals(f.x,out[0],1e-4);assertEquals(f.y,out[1],1e-4);assertEquals(f.z,out[2],1e-4);assertEquals(1,out[3],1e-6);assertEquals(1,out[4],1e-6);
            float[] still=new float[5];
            for(int i=0;i<=20;i++)for(float time:new float[]{0,.4f,3.3f,19.9f}){
                tail(f,j,seed,i/20f,1,time,down,none,still);finite(still,"tail");
                tail(f,j,seed,i/20f,1,time,down,drag,out);finite(out,"tail");
                // a body that moves leaves its end behind, the further the nearer its end
                float v=i/20f;
                assertEquals(still[0]+drag[0]*v*v,out[0],1e-4);assertEquals(still[2]+drag[2]*v*v,out[2],1e-4);
                // solid all along, and as thick as ever until near its end
                assertEquals(1,out[3],1e-6);assertTrue(out[4]>=0&&out[4]<=1);
                if(v<=END_FROM)assertEquals(1,out[4],1e-6);
            }
            tail(f,j,seed,1,1,1,down,none,out);assertEquals(1,out[3],1e-6);assertEquals(0,out[4],1e-6,"its end is drawn to a point, not faded out");
            // none of it loose: nothing of it left
            leave(p,j,seed,0,f);assertEquals(0,f.length,1e-6);
        }
    }

    // ───────────────────────────── a hole ─────────────────────────────

    @Test void aHolesEdgeIsTheOneTheShaderCuts()throws Exception{
        try(var in=StoneBodyShapesTest.class.getResourceAsStream("/assets/celestialfall/shaders/core/stone_free_body.fsh")){
            String s=new String(in.readAllBytes(),StandardCharsets.UTF_8);
            assertTrue(s.contains("hole.z * (1.0 + 0.07 * sin(2.0 * turn + hole.w) + 0.035 * sin(3.0 * turn + 1.7 * hole.w))"),"the shader's edge is StoneBodyShapes.edge");
            // what it takes as inside without looking is inside the narrowest the edge ever is
            assertTrue(s.contains("far < hole.z * hole.z * 0.7"));
        }
        for(int seed:SEEDS){
            float turn=turn(seed);assertTrue(turn>=0&&turn<6.2833f);
            for(int i=0;i<720;i++){
                float angle=(float)Math.toRadians(i*.5),e=edge(angle,turn);
                assertEquals(1+.07*Math.sin(2*angle+turn)+.035*Math.sin(3*angle+1.7*turn),e,1e-5);
                assertTrue(e*e>.7f&&e<1.106f,"a round hole a little out of true: "+e);
            }
        }
    }
    @Test void aHoleIsAlwaysWholeOnTheTorsoLeftAndRightByTurns(){
        float[] c=new float[2];
        for(int seed:SEEDS){
            float last=0;
            for(int pass=0;pass<8;pass++){
                for(int h=-5;h<=25;h++){
                    centre(pass,seed,h/20f,c);
                    float r=HOLE*1.106f;
                    assertTrue(Math.abs(c[0])+r<4,"within the torso's sides: "+c[0]);
                    assertTrue(c[1]-r>0&&c[1]+r<12,"between the shoulders and the hips: "+c[1]);
                }
                centre(pass,seed,.6f,c);
                if(pass>0)assertTrue(c[0]*last<0,"left and right by turns");
                last=c[0];
            }
            // as high on the torso as the blow came on the body (y runs down)
            float[] low=new float[2],high=new float[2];
            centre(0,seed,.3f,low);centre(0,seed,.8f,high);
            assertTrue(high[1]<low[1]);
            assertTrue(Math.abs(tilt(seed))<=.35f,"the body's threads run near level");
        }
    }
    @Test void theBodysThreadsGoRoundAHoleAsWaterRoundAStone(){
        float[] out=new float[4],other=new float[4];
        float cx=1.2f,cy=6;
        for(float r:new float[]{0,.3f,1,HOLE})for(float tilt:new float[]{0,.3f,-.35f})for(int i=0;i<STRANDS;i++){
            int k=(i>>1)&1;float side=(i&1)==0?-1:1,a=r*STRAND_ROUND;
            float before=Float.NaN;
            for(int n=0;n<STRAND_POINTS;n++){
                float q=-1+2f*n/(STRAND_POINTS-1);
                strand(i,cx,cy,r,tilt,q,out);finite(out,"strand");
                // back in the hole's own space
                float x=out[0]-cx,y=out[1]-cy,c=(float)Math.cos(-tilt),s=(float)Math.sin(-tilt);
                float lx=x*c-y*s,ly=x*s+y*c,far=(float)Math.hypot(lx,ly);
                // never in the hole, nor on its edge (the round it goes round is wider than the hole at its widest)
                if(r>0)assertTrue(far>r*1.106f,"strand "+i+" stays out of the hole at "+q+": "+far+" of "+r);
                // above it or below it all its length, and on from one side of the torso to the other
                assertTrue(ly*side>0,"strand "+i+" keeps its side");
                if(n>0)assertTrue(lx<before,"strand "+i+" runs on across the torso");
                before=lx;
                // the line of a flow round a circle: the same stream all its length, so no two ever cross
                float stream=Math.abs(ly)*(1-a*a/(far*far));
                assertEquals(STRAND_OFF[k],stream,2e-3f,"strand "+i+" is one stream line at "+q);
                // shut, it lies straight across the torso
                if(r==0)assertEquals(side*STRAND_OFF[k],ly,1e-4f);
                assertTrue(out[3]>=0&&out[3]<=1&&out[2]>0);
            }
            // beside the hole it shows (where it is on the torso), and it has faded out before its ends
            strand(i,cx,cy,r,tilt,0,out);
            if(onTorso(out[0],out[1])>.99f)assertEquals(1,out[3],1e-3f);
            strand(i,cx,cy,r,tilt,-1,out);assertEquals(0,out[3],1e-6f);
            strand(i,cx,cy,r,tilt,1,out);assertEquals(0,out[3],1e-6f);
            // open, it is drawn aside: further from the hole's middle line beside it than shut
            if(r>0){
                strand(i,cx,cy,r,0,0,out);strand(i,cx,cy,0,0,0,other);
                assertTrue(Math.abs(out[1]-cy)>Math.abs(other[1]-cy)+.2f*r);
            }
        }
        assertTrue(STRAND_OFF[0]<STRAND_OFF[1]&&STRAND_ROUND>1.106f);
    }
    @Test void threadsThrownOutOfAHoleLeaveItsLowerEdgeAndNeverHangAcrossIt(){
        float[] out=new float[5];
        float cx=-1.1f,cy=6.5f;
        for(int seed:SEEDS){
            float turn=turn(seed);
            for(int i=0;i<THROWN;i++)for(float time:new float[]{0,.11f,.5f,7.7f}){
                thrownAt(i,seed,cx,cy,HOLE,turn,1,0,time,out);finite(out,"thrown");
                float fx=out[0]-cx,fy=out[1]-cy,from=(float)Math.hypot(fx,fy);
                assertTrue(fy>0,"it leaves the lower half of the edge");
                assertEquals(HOLE*edge((float)Math.atan2(fy,fx),turn)+.05f,from,1e-3f,"it starts on the edge");
                assertEquals(0,out[2],1e-6f);assertEquals(0,out[3],1e-6f);assertEquals(1,out[4],1e-6f);
                float off=0;
                for(int n=1;n<THROWN_POINTS;n++){
                    float w=n/(float)(THROWN_POINTS-1);
                    thrownAt(i,seed,cx,cy,HOLE,turn,1,w,time,out);finite(out,"thrown");
                    // on out of the face, and never back over the hole
                    assertTrue(out[2]>off,"it goes on out of the body");off=out[2];
                    assertTrue(Math.hypot(out[0]-cx,out[1]-cy)>from-.3f,"it never hangs across the hole");
                    assertTrue(out[3]>=0&&out[3]<=1&&out[4]>=0&&out[4]<=1);
                }
                assertTrue(off>2.4f&&off<4.6f,"thrown a few pixels out: "+off);
                assertEquals(1,out[3],1e-6f);assertEquals(0,out[4],1e-6f,"its end is drawn to a point, not faded out");
                // not out yet, or back in: nothing of it off the edge
                for(int n=0;n<THROWN_POINTS;n++){
                    thrownAt(i,seed,cx,cy,HOLE,turn,0,n/(float)(THROWN_POINTS-1),time,out);
                    assertEquals(0,out[2],1e-6f);assertEquals(from,(float)Math.hypot(out[0]-cx,out[1]-cy),1e-3f);
                }
            }
        }
        assertEquals(0,thrown(0),0);assertEquals(0,thrown(-1),0);
        assertEquals(1,thrown(THROWN_OUT),1e-6f);assertEquals(1,thrown(THROWN_HELD),1e-6f);
        assertEquals(0,thrown(THROWN_HELD+THROWN_BACK),1e-6f);
        for(float t=0;t<1;t+=.01f)assertTrue(thrown(t)>=0&&thrown(t)<=1);
    }
    @Test void threadOnTheTorsosFaceEndsAtItsEdges(){
        assertEquals(1,onTorso(0,6),1e-6f);assertEquals(1,onTorso(3.3f,1),1e-6f);
        assertEquals(0,onTorso(4,6),1e-6f);assertEquals(0,onTorso(-4,6),1e-6f);
        assertEquals(0,onTorso(0,0),1e-6f);assertEquals(0,onTorso(0,12),1e-6f);
    }

    // ───────────────────────────── the seams ─────────────────────────────

    /** The way across a seam: square to its run and to the way out of the body. */
    static float[] across(float[] seam){
        float ux=seam[4],uy=seam[5],uz=seam[6],len=(float)Math.sqrt(ux*ux+uy*uy+uz*uz);
        float ex=ux/len,ey=uy/len,ez=uz/len,wx=seam[7],wy=seam[8],wz=seam[9];
        return new float[]{wy*ez-wz*ey,wz*ex-wx*ez,wx*ey-wy*ex};
    }
    static float dot(float[] a,float[] b,float[] v){return (a[0]-b[0])*v[0]+(a[1]-b[1])*v[1]+(a[2]-b[2])*v[2];}
    @Test void aSeamIsSewnByOneThreadLacedToAndFro(){
        float[] a=new float[4],b=new float[4],mid=new float[4];
        int all=0;
        for(int k=0;k<SEAMS;k++)for(boolean slim:new boolean[]{false,true}){
            var seam=seam(k,slim);int n=stitches(seam);if(!slim)all+=n;
            assertEquals(11,seam.length);assertTrue(n>=3);
            float[] v=across(seam),w={seam[7],seam[8],seam[9]};
            assertEquals(1,Math.sqrt(v[0]*v[0]+v[1]*v[1]+v[2]*v[2]),1e-3,"seam "+k+" runs square to the way out of the body");
            for(float tight:new float[]{0,.5f,1})for(float lift:new float[]{0,1.5f}){
                float side=0;
                for(int i=0;i<n;i++){
                    // each stitch starts where the last ended: one thread
                    stitch(seam,i,0,tight,lift,a);finite(a,"stitch");
                    if(i>0){assertEquals(b[0],a[0],1e-4f);assertEquals(b[1],a[1],1e-4f);assertEquals(b[2],a[2],1e-4f);}
                    // from one side of the seam to the other, the next back again
                    parting(seam,i/(float)n,mid);
                    float from=dot(a,mid,v);
                    stitch(seam,i,1,tight,lift,b);parting(seam,(i+1)/(float)n,mid);
                    float to=dot(b,mid,v);
                    float half=STITCH_HALF*(1-.42f*tight);
                    assertEquals(half,Math.abs(from),1e-3f);assertEquals(half,Math.abs(to),1e-3f);
                    assertTrue(from*to<0,"stitch "+i+" of seam "+k+" goes over the seam");
                    if(i>0)assertTrue(from*side<0,"the stitches of seam "+k+" come to and fro by turns");
                    side=from;
                    // in the body at its two ends, over the cloth between them, never under it
                    stitch(seam,i,.5f,tight,lift,mid);
                    float[] at=new float[4];parting(seam,(i+.5f)/n,at);
                    assertTrue(dot(mid,at,w)>dot(a,new float[]{seam[1]+seam[4]*i/n,seam[2]+seam[5]*i/n,seam[3]+seam[6]*i/n},w)+.05f,"it rises over the cloth");
                    for(int m=0;m<=STITCH_POINTS;m++){
                        stitch(seam,i,m/(float)STITCH_POINTS,tight,lift,mid);finite(mid,"stitch");
                        float[] line={seam[1],seam[2],seam[3]};
                        assertTrue(dot(mid,line,w)>=.059f,"stitch "+i+" of seam "+k+" never goes under the cloth");
                        assertTrue(mid[3]>=0&&mid[3]<=1);
                    }
                }
                // the thread goes into the body at the seam's two ends
                stitch(seam,0,0,tight,lift,a);assertEquals(0,a[3],1e-6f);
                stitch(seam,n-1,1,tight,lift,a);assertEquals(0,a[3],1e-6f);
                stitch(seam,0,.5f,tight,lift,a);assertEquals(1,a[3],1e-6f);
            }
            // the seam itself: between the stitches' two sides all its length, on the body, gone at its ends
            for(int m=0;m<=PARTING_POINTS;m++){
                float p=m/(float)PARTING_POINTS;parting(seam,p,mid);finite(mid,"parting");
                float[] line={seam[1]+seam[4]*p,seam[2]+seam[5]*p,seam[3]+seam[6]*p};
                assertEquals(bend(p),dot(mid,line,v),1e-4f);assertEquals(.05f,dot(mid,line,w),1e-4f);
                assertTrue(Math.abs(bend(p))<=.4001f);
            }
            parting(seam,0,mid);assertEquals(0,mid[3],1e-6f);parting(seam,1,mid);assertEquals(0,mid[3],1e-6f);parting(seam,.5f,mid);assertEquals(1,mid[3],1e-6f);
        }
        assertEquals(18,all,"eighteen stitches: six and six across the torso, three on an arm, three on a leg");
    }
    @Test void theTorsosSeamsStayOnTheTorsoFrontAndBack(){
        float[] a=new float[4];
        for(int k=0;k<2;k++){
            var seam=seam(k,false);assertEquals(TORSO,(int)seam[0]);
            for(int i=0;i<stitches(seam);i++)for(int m=0;m<=10;m++){
                stitch(seam,i,m/10f,0,0,a);
                assertTrue(Math.abs(a[0])<4&&a[1]>0&&a[1]<12,"on the torso: "+a[0]+", "+a[1]);
                // off the jacket's face, the front's seam before it and the back's behind it
                assertTrue(k==0?a[2]<-FACE-.05f:a[2]>FACE+.05f);
            }
        }
        assertEquals(LEFT_ARM,(int)seam(2,false)[0]);assertEquals(RIGHT_LEG,(int)seam(3,false)[0]);
        // a slim arm's seam lies on the slim arm's side
        assertEquals(seam(2,false)[1]-1,seam(2,true)[1],1e-6f);
    }
    @Test void aSeamsLooseEndComesOutOfTheBodyWhereTheNeedleIs(){
        float[] out=new float[5];
        for(int seed:SEEDS)for(int k=0;k<SEAMS;k++){
            var seam=seam(k,false);
            end(seam,k,seed,1,2,3,5,0,.3f,out);
            assertEquals(1,out[0],1e-5f);assertEquals(2,out[1],1e-5f);assertEquals(3,out[2],1e-5f);assertEquals(0,out[3],1e-6f);
            for(int i=0;i<END_POINTS;i++)for(float length:new float[]{0,.5f,5})for(float time:new float[]{0,.9f,31}){
                end(seam,k,seed,1,2,3,length,i/(float)(END_POINTS-1),time,out);finite(out,"end");
                assertTrue(out[3]>=0&&out[3]<=1&&out[4]>=0&&out[4]<=1);
                if(length==0){assertEquals(1,out[0],1e-5f);assertEquals(2,out[1],1e-5f);assertEquals(3,out[2],1e-5f);}
            }
            end(seam,k,seed,1,2,3,5,1,.3f,out);assertEquals(1,out[3],1e-6f);assertEquals(0,out[4],1e-6f,"its end is drawn to a point, not faded out");
        }
    }
    @Test void itsNumbersAreItsSeedsOwn(){
        for(int seed:SEEDS)for(int i=0;i<90;i++){
            float v=rnd(seed,i);assertTrue(v>=0&&v<1);assertEquals(v,rnd(seed,i),0);
        }
        assertNotEquals(rnd(1,0),rnd(2,0));assertNotEquals(rnd(1,0),rnd(1,1));
        assertEquals(0,smooth(-1),0);assertEquals(1,smooth(2),0);assertEquals(.5f,smooth(.5f),1e-6f);
    }
}
