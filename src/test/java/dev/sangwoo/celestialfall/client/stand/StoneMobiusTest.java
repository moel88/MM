package dev.sangwoo.celestialfall.client.stand;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.math.MathHelper;
import org.junit.jupiter.api.Test;

/**
 * Stone Free's H, the Möbius strip (2.210.0; its numbers are StoneFreeRulesTest's): the shape of its two figure eights
 * (closed, even along their length, the holes inside their loops), its ribbon across (meeting itself half turned) and
 * the light going round in it.
 */
class StoneMobiusTest {
    @Test void eightsAreClosedAndEvenAlong(){
        float[] a=new float[4],b=new float[4];
        for(var e:StoneEight.EIGHTS){
            StoneEight.at(e,0,1,a);StoneEight.at(e,MathHelper.TAU,1,b);
            assertEquals(a[0],b[0],1e-5);assertEquals(a[1],b[1],1e-5);
            float lap=e.lap(),step=1e-3f;
            for(int i=0;i<1000;i++){
                float s=i*step;
                StoneEight.at(e,StoneEight.v(e,s),1,a);StoneEight.at(e,StoneEight.v(e,s+step),1,b);
                float d=(float)Math.hypot(b[0]-a[0],b[1]-a[1]);
                assertEquals(lap*step,d,lap*step*.05,"as far along it as its length at "+s);
                assertEquals(1,Math.hypot(a[2],a[3]),1e-4,"its way, of unit length");
                assertTrue((a[2]*(b[0]-a[0])+a[3]*(b[1]-a[1]))/d>.99,"its way the way it goes at "+s);
            }
        }
    }

    @Test void alongAndBack(){
        for(var e:StoneEight.EIGHTS)for(float v=-7;v<14;v+=.137f)assertEquals(v,StoneEight.v(e,StoneEight.along(e,v)),2e-3,"v "+v);
        float[] a=new float[4],b=new float[4];
        for(var e:StoneEight.EIGHTS){
            // it goes through its crossing twice, the two passes across each other
            StoneEight.at(e,StoneEight.CROSS,1,a);StoneEight.at(e,StoneEight.CROSS2,1,b);
            assertEquals(e.r(),a[0],1e-5);assertEquals(e.h(),a[1],1e-5);
            assertEquals(a[0],b[0],1e-5);assertEquals(a[1],b[1],1e-5);
            assertTrue(Math.abs(a[2]*b[3]-a[3]*b[2])>.8f);
            // half turned once round, standing out over the other pass only at the first crossing
            assertEquals(MathHelper.PI,StoneEight.twist(StoneEight.CROSS+MathHelper.PI)-StoneEight.twist(StoneEight.CROSS-MathHelper.PI),1e-4);
            assertTrue(StoneEight.over(StoneEight.CROSS)>.03f&&StoneEight.over(StoneEight.CROSS2)<1e-3f);
        }
    }

    @Test void holesFillTheirLoops(){
        float[] h=new float[3],p=new float[4];
        for(int n=0;n<StoneEight.HOLES;n++){
            StoneEight.hole(n,1,h);
            var e=n<2?StoneEight.BIG:StoneEight.SMALL;
            float R=n%2==0?e.upper():e.lower();
            // nothing of the eight crosses into its loop's hole: its loop runs round it, the band's inner edge over its edge
            for(int i=0;i<500;i++){
                StoneEight.at(e,StoneEight.v(e,i/500f),1,p);
                assertTrue(Math.hypot(p[0]-h[0],p[1]-h[1])>=R-1e-4,"into hole "+n+" at "+i/500f);
            }
            assertTrue(h[2]>R-e.band()*.5f&&h[2]<R-e.band()*.4f,"its edge under the band: "+h[2]);
        }
    }

    @Test void ribbonMeetsItselfHalfTurned(){
        for(int around:new int[]{StoneMobiusFeature.AROUND,StoneMobiusFeature.AROUND_SMALL}){
            assertEquals(0,around%4,"a point on each edge and each face's middle");
            float[] q=StoneMobiusFeature.section(around),round=new float[around+1];
            for(int i=0;i<4;i++)assertEquals(q[i],q[4*around+i],1e-6,"round to the first again");
            for(int j=0;j<=around;j++){
                // on its squared oval
                assertEquals(1,Math.pow(Math.abs(q[4*j]),StoneMobiusFeature.SQUARE)+Math.pow(Math.abs(q[4*j+1]),StoneMobiusFeature.SQUARE),1e-4);
                // its normal out of it
                assertTrue(q[4*j]*q[4*j+2]+q[4*j+1]*q[4*j+3]>0);
            }
            // half round it is its other edge: what lies at one edge comes to the other once round
            for(int j=0;j<=around/2;j++){
                assertEquals(-q[4*j],q[4*(j+around/2)],1e-5);assertEquals(-q[4*j+1],q[4*(j+around/2)+1],1e-5);
            }
            StoneMobiusFeature.rounds(q,around,.025f,.008f,round);
            assertEquals(0,round[0]);assertEquals(1,round[around]);
            for(int j=1;j<=around;j++)assertTrue(round[j]>round[j-1]);
            for(int j=0;j<=around/2;j++)assertEquals(round[j]+.5f,round[j+around/2],1e-4,"half round at "+j);
        }
        assertEquals(0,StoneMobiusFeature.FIBERS%2,"its threads meet themselves");
        assertEquals(0,StoneMobiusFeature.FIBERS_SMALL%2);
        assertTrue(StoneMobiusFeature.FIBERS<64&&StoneMobiusFeature.FIBERS_SMALL<64,"they fit their bits");
    }

    @Test void packetsGoRound(){
        for(var e:StoneEight.EIGHTS){
            int n=e==StoneEight.BIG?StoneMobius.PACKETS:StoneMobius.PACKETS_SMALL;
            float round=.37f;
            // a bright head evenly round it for each
            for(int k=0;k<n;k++)assertEquals(1,StoneMobius.packet(e,round+k/(float)n,round),.02f);
            // its tail behind it, fading; dark ahead of it
            float tail=StoneMobius.packet(e,round-.04f/n,round),far=StoneMobius.packet(e,round-.3f/n,round);
            assertTrue(tail>.6f&&far<tail&&far>.15f,"its tail: "+tail+", "+far);
            assertTrue(StoneMobius.packet(e,round+.1f/n,round)<.06f,"dark ahead of it");
            // the same once round (it meets itself), and on round as it goes (no jump from frame to frame)
            for(int i=0;i<100;i++){float s=i/100f;assertEquals(StoneMobius.packet(e,s,round),StoneMobius.packet(e,s+1,round),1e-4);}
            float last=StoneMobius.packet(e,.5f,0);
            for(int i=1;i<=10000;i++){
                float now=StoneMobius.packet(e,.5f,i*2e-4f);
                assertTrue(Math.abs(now-last)<.05f,"a jump at "+i*2e-4f);
                assertTrue(now>=0&&now<=1.2f);
                last=now;
            }
        }
    }
}
