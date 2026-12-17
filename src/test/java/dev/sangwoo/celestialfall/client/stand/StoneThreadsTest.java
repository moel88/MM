package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.client.stand.StoneThreads.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The string the middle of Stone Free's arm becomes (2.200.0, user request: "팔 중간이 실로 변하고 늘려서 주먹이 적을
 * 맞추는거야"; asked and answered: several strands in the arm's own colours): each strand a texel of the model's own
 * texture where its right arm is painted (nothing of the model or its texture is changed), spread across the arm where it
 * leaves the upper arm and where it enters the forearm, gathered into one twisted cord between, hanging loose and waving
 * when it is slack, never moving at its ends, drawn in enough pieces to look round however long it is.
 */
class StoneThreadsTest {
    @Test void itsStrandsAreTexelsOfTheArmsOwnTexture()throws Exception{
        assertEquals(14,strands(),"several strands");
        try(var in=StoneThreadsTest.class.getResourceAsStream("/assets/celestialfall/stands/stone_free_threads.json");
            var png=StoneThreadsTest.class.getResourceAsStream("/assets/celestialfall/textures/entity/stone_free.png")){
            var o=JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();
            var image=ImageIO.read(png);
            assertEquals(image.getWidth(),o.get("width").getAsInt());assertEquals(image.getHeight(),o.get("height").getAsInt());
            var texels=o.getAsJsonArray("texels");assertEquals(strands(),texels.size());
            var colours=new java.util.HashSet<String>();
            for(var e:texels){
                var t=e.getAsJsonArray();
                // the middle of a texel of the texture as the user's model has it, and that texel's colour, solid
                double x=t.get(0).getAsDouble(),y=t.get(1).getAsDouble();
                assertEquals(.5,x-Math.floor(x),1e-9);assertEquals(.5,y-Math.floor(y),1e-9);
                int argb=image.getRGB((int)x,(int)y);
                assertEquals(255,argb>>>24,"a painted texel");
                assertEquals(t.get(2).getAsString(),String.format("%06x",argb&0xffffff),"the texture's own colour at "+x+", "+y);
                colours.add(t.get(2).getAsString());
            }
            assertTrue(colours.size()>=3,"more than one of its colours: "+colours);
            // where the arm is cut: the cord between the end of its upper arm and the top of its forearm, down from its shoulder
            var arm=o.getAsJsonObject("arm");
            assertEquals(arm.get("knuckles").getAsFloat()/16,knuckles(),1e-6);
            assertEquals(arm.get("upper_end").getAsFloat()/16,upperEnd(),1e-6);assertEquals(arm.get("forearm_top").getAsFloat()/16,forearmTop(),1e-6);
            assertTrue(forearmTop()>0&&forearmTop()<=upperEnd()&&upperEnd()<knuckles(),"the cut is at its elbow, its hand whole below it");
        }
    }
    @Test void itIsSpreadAcrossTheArmAtItsEndsAndGatheredIntoOneCordBetween(){
        float[] p=new float[2],q=new float[2];
        for(float length:new float[]{.3f,1,5,10})for(int i=0;i<strands();i++){
            for(float s:new float[]{0,1}){
                at(i,s,length,0,0,0,0,p);
                assertTrue(Math.abs(p[0])<=ACROSS_X+1e-5&&Math.abs(p[1])<=ACROSS_Z+1e-5,"inside the arm at its end: "+p[0]+", "+p[1]);
                // and there whatever the cord does between: loose, waving, at any moment
                for(float slack:new float[]{.4f,1})for(float spin:new float[]{0,.37f,1.1f}){
                    at(i,s,length,slack,spin,.7f,-.7f,q);
                    assertEquals(p[0],q[0],1e-5,"its end does not move");assertEquals(p[1],q[1],1e-5);
                }
            }
            if(length>=1){
                at(i,.5f,length,0,0,0,0,p);
                assertTrue(Math.hypot(p[0],p[1])<=CORD*1.31f,"gathered into the cord half way along "+length+": "+Math.hypot(p[0],p[1]));
            }
        }
        // the cord is far thinner than the arm, and its strands do not all lie on one line of it
        assertTrue(CORD<ACROSS_X*.6f);
        double least=1,most=0;for(int i=0;i<strands();i++){at(i,.5f,5,0,0,0,0,p);double r=Math.hypot(p[0],p[1]);least=Math.min(least,r);most=Math.max(most,r);}
        assertTrue(most>least+CORD*.2,"strands through the cord's thickness");
    }
    @Test void itRunsWithoutABreakHoweverLongAndHoweverLoose(){
        float[] p=new float[2],q=new float[2];
        for(float length:new float[]{.05f,.3f,1,3,7,10})for(float slack:new float[]{0,.5f,1})for(int i=0;i<strands();i++){
            int n=pieces(length);
            at(i,0,length,slack,.4f,1,0,p);
            for(int k=1;k<=n;k++){
                at(i,k/(float)n,length,slack,.4f,1,0,q);
                assertTrue(Float.isFinite(q[0])&&Float.isFinite(q[1]));
                // no piece of a strand lies more across the arm than along it (a kink would show)
                assertTrue(Math.hypot(q[0]-p[0],q[1]-p[1])<=Math.max(.02,length/n*1.2),"a kink in strand "+i+" of "+length+" at "+k+"/"+n+": "+Math.hypot(q[0]-p[0],q[1]-p[1]));
                p[0]=q[0];p[1]=q[1];
            }
        }
        // from frame to frame as it grows: no strand jumps
        float[] last=new float[2];
        for(int i=0;i<strands();i++){
            at(i,.5f,0,0,0,0,0,last);
            for(float length=.02f;length<=10;length+=.02f){
                at(i,.5f,length,0,0,0,0,p);
                assertTrue(Math.hypot(p[0]-last[0],p[1]-last[1])<.03,"strand "+i+" jumps as the cord grows to "+length);
                last[0]=p[0];last[1]=p[1];
            }
        }
    }
    @Test void looseItHangsDownAndAWaveRunsAlongIt(){
        float[] taut=new float[2],loose=new float[2],later=new float[2];
        double sagged=0,moved=0;
        for(int i=0;i<strands();i++){
            at(i,.5f,6,0,0,1,0,taut);at(i,.5f,6,1,0,1,0,loose);at(i,.5f,6,1,.2f,1,0,later);
            sagged+=loose[0]-taut[0];moved+=Math.hypot(later[0]-loose[0],later[1]-loose[1]);
        }
        sagged/=strands();
        assertTrue(sagged>.15&&sagged<=SAG_MOST+WAVE_MOST+.05,"it hangs the way that is down for it: "+sagged);
        assertTrue(moved/strands()>.01,"and moves as time passes");
        // taut it is still: nothing of it moves with time
        at(0,.5f,6,0,0,1,0,taut);at(0,.5f,6,0,.7f,1,0,later);assertEquals(taut[0],later[0],1e-6);assertEquals(taut[1],later[1],1e-6);
        // however long, it never hangs further than SAG_MOST
        at(3,.5f,10,1,0,1,0,loose);at(3,.5f,10,0,0,1,0,taut);assertTrue(loose[0]-taut[0]<=SAG_MOST+WAVE_MOST+CORD*2);
    }
    @Test void itIsLaidOutAsCrossedRibbonsFromTheUpperArmToTheForearm(){
        assertEquals(PIECES,pieces(0));assertEquals(PIECES_MOST,pieces(10),"ten blocks of it in "+PIECES_MOST+" pieces");
        assertTrue(pieces(2)>pieces(1)&&pieces(10)>=pieces(5));
        List<float[]> quads=new ArrayList<>();float[] uv=new float[2];
        lay(.1f,2,-.05f,4,0,0,0,0,(c,u,v,shade,nx,ny,nz)->{
            quads.add(c.clone());uv[0]=u;uv[1]=v;
            assertTrue(u>0&&u<1&&v>0&&v<1,"inside the texture");assertTrue(shade>.6f&&shade<=1.2f,"shaded a little, each its own: "+shade);
            assertEquals(1,Math.abs(nx)+Math.abs(ny)+Math.abs(nz),1e-6);
        });
        assertEquals(strands()*pieces(4)*2,quads.size(),"each strand two ribbons crossed");
        float top=-9,bottom=9;
        for(var c:quads)for(int k=0;k<4;k++){
            assertTrue(Float.isFinite(c[k*3])&&Float.isFinite(c[k*3+1])&&Float.isFinite(c[k*3+2]));
            top=Math.max(top,c[k*3+1]);bottom=Math.min(bottom,c[k*3+1]);
            assertTrue(Math.abs(c[k*3]-.1f)<=ACROSS_X+HALF+1e-4&&Math.abs(c[k*3+2]+.05f)<=ACROSS_Z+HALF+1e-4,"about the arm's axis, no wider than the arm");
        }
        assertEquals(2,top,1e-5);assertEquals(-2,bottom,1e-5,"from where it leaves the upper arm to where it enters the forearm");
        // each ribbon is thin: a thread, not a band
        assertTrue(HALF*2<CORD);
        // the arm whole: nothing of it
        lay(0,0,0,0,0,0,0,0,(c,u,v,shade,nx,ny,nz)->fail("no cord in an arm that is whole"));
    }
}
