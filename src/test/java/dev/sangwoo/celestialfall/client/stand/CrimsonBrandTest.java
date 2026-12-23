package dev.sangwoo.celestialfall.client.stand;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The brand on whom King Crimson's Epitaph took (2.240.0, CrimsonBrand): its seal is whole, its frame a fuse that burns once round in H's ten seconds, and it is never white. */
class CrimsonBrandTest {
    private static final int N=CrimsonBrand.N;
    @Test void theSealIsWhole(){
        assertEquals(N,CrimsonBrand.SEAL.length);
        for(var row:CrimsonBrand.SEAL){assertEquals(N/2,row.length());assertTrue(row.matches("[#t*.]+"),row);}
        int eyes=0,teeth=0,frame=0;
        for(int y=0;y<N;y++)for(int x=0;x<N;x++){
            char c=CrimsonBrand.WHAT[y*N+x];if(c=='*')eyes++;if(c=='t')teeth++;if(c=='F')frame++;
            assertEquals(c,CrimsonBrand.WHAT[y*N+N-1-x],"one half is the other's mirror");
        }
        assertEquals(4*CrimsonBrand.FRAME*(N-CrimsonBrand.FRAME),frame,"a square frame all the way round");
        assertTrue(eyes>30&&teeth>30);
        // it scowls: its brows come down from their outer ends to between its eyes
        int inner=0,outer=0;while(CrimsonBrand.SEAL[2+inner].charAt(0)!='#')inner++;while(CrimsonBrand.SEAL[2+outer].charAt(8)!='#')outer++;
        assertTrue(inner>outer);
        // and lies on their body without going over its sides (8 pixels wide)
        assertTrue(N*CrimsonBrand.CELL<8/16f);
    }
    @Test void itsFrameIsAFuse(){
        // from the middle of its top round to the right as it is seen, and there again
        float before=0;int[][] round=new int[4*(N-1)][];int n=0;
        for(int x=N/2;x<N-1;x++)round[n++]=new int[]{x,0};
        for(int y=0;y<N-1;y++)round[n++]=new int[]{N-1,y};
        for(int x=N-1;x>0;x--)round[n++]=new int[]{x,N-1};
        for(int y=N-1;y>0;y--)round[n++]=new int[]{0,y};
        for(int x=0;x<N/2;x++)round[n++]=new int[]{x,0};
        assertEquals(round.length,n);
        for(var c:round){float a=CrimsonBrand.along(c[0],c[1]);assertTrue(a>=before-1e-5&&a-before<.02f,"no gap at "+c[0]+" "+c[1]+": "+before+" to "+a);before=a;}
        assertTrue(before>.985f);
        // it begins as they are branded, is out as H ends, and where it burns is where the frame lies
        assertEquals(0,CrimsonBrand.burnt(0));assertEquals(CrimsonEpitaph.LENGTH-CrimsonBrand.LIT,CrimsonBrand.burnt(CrimsonEpitaph.LENGTH),1e-5);
        for(float a=0;a<1;a+=.01f){
            float[] p=CrimsonBrand.head(a);float x=p[0]/CrimsonBrand.CELL+N*.5f,y=p[1]/CrimsonBrand.CELL+N*.5f;
            assertEquals('F',CrimsonBrand.WHAT[(int)Math.min(N-1,y)*N+(int)Math.min(N-1,x)]);
            assertEquals(a,CrimsonBrand.along((int)Math.min(N-1,x),(int)Math.min(N-1,y)),.03f);
        }
    }
    @Test void theCharLiesUnderAllOfIt(){
        int p=CrimsonBrand.PATCH,r=CrimsonBrand.RAGGED;var on=new int[p*p];
        for(var b:CrimsonBrand.BOXES)for(int y=0;y<b[3];y++)for(int x=0;x<b[2];x++)on[(b[1]+r+y)*p+b[0]+r+x]++;
        for(int i=0;i<p*p;i++)assertEquals(CrimsonBrand.CHARRED[i]?1:0,on[i],"each cell in one box");
        for(int y=0;y<N;y++)for(int x=0;x<N;x++)assertTrue(CrimsonBrand.CHARRED[(y+r)*p+x+r]);
        // (a body is 32 cells wide: nothing beyond its sides)
        for(int y=0;y<p;y++)for(int x=0;x<p;x++)if(CrimsonBrand.CHARRED[y*p+x])assertTrue(x-r>=-2&&x-r<N+2);
        assertTrue(CrimsonBrand.BOXES.size()<150,"few boxes: "+CrimsonBrand.BOXES.size());
    }
    @Test void itIsCrimsonNeverWhite(){
        var c=new float[3];float before=-1;
        for(float h=0;h<=1.4f;h+=.01f){
            CrimsonBrand.glow(h,c,0);float sum=c[0]+c[1]+c[2];
            assertTrue(sum>=before-1e-5,"hotter is brighter");before=sum;
            assertTrue(c[2]<=.42f+1e-5&&c[0]>=c[1]&&c[0]>=c[2],"red leads it");
        }
    }
    @Test void anArmBreaksItInsideItsFrame(){
        // the hole of an arm through the back lies in the seal's middle, all of it within the frame
        assertTrue(CrimsonWound.RADIUS<(N/2-CrimsonBrand.FRAME)*CrimsonBrand.CELL,"a hole of "+CrimsonWound.RADIUS);
        assertTrue(CrimsonBrand.CRUMBLES<1);
    }
}
