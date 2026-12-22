package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.client.stand.StoneThreads.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The thread the middle of Stone Free's arm becomes (2.200.0, user request: "팔 중간이 실로 변하고 늘려서 주먹이 적을
 * 맞추는거야"; 2.201.0, user request: "실을 한 줄로 만들어 그리고 실 퀄리티를 엄청 올리고 원작 스톤프리 실처럼 만들어",
 * and of what was asked they took every recommendation: the arm's end comes undone like wound thread, turning in a
 * spiral, into one thread; thin as sewing thread; pale sky blue with white): one thread, wound on the arm's own cubes at
 * its two ends and never moving there, coming away in a spiral to one line along the arm's axis; taut, rippling as it
 * flies, quivering as the blow lands, hanging in soft curves when loose; without a break however long; drawn facing the
 * eye with a picture of its own, never too narrow to see. Nothing of the model or its texture is read or changed for it.
 * (2.230.0) All of it so on either of its skins' arms ({@link StoneThreads.Arm}).
 */
class StoneThreadsTest {
    static final float[] LENGTHS={.02f,.1f,.3f,.7f,1,3,7,10};
    @Test void itIsOneThinThreadWithAPictureOfItsOwn()throws Exception{for(var skin:StoneSkin.values())thin(skin);}
    @Test void itIsWoundOnTheArmsCubesAtItsEndsAndNeverMovesThere(){for(var skin:StoneSkin.values())wound(arm(skin));}
    @Test void itComesAwayInASpiralToOneLineAlongTheArm(){for(var skin:StoneSkin.values())comesAway(arm(skin));}
    @Test void itRunsWithoutABreakHoweverLongAndWhateverItDoes(){for(var skin:StoneSkin.values())runs(arm(skin));}
    @Test void tautItIsStraightLooseItHangsAndItQuiversAsTheBlowLands(){for(var skin:StoneSkin.values())hangs(arm(skin));}
    @Test void itIsDrawnFacingTheEyeNeverTooNarrowToSee(){for(var skin:StoneSkin.values())faces(arm(skin));}
    /** What its skill counts on is the same in either skin: its knuckles as far down its arm from its shoulder, its arm cut at its elbow. */
    @Test void eitherSkinsArmIsAsLong(){
        assertEquals(arm(StoneSkin.PIXEL).knuckles(),knuckles(),1e-6);assertEquals(10/16f,knuckles(),1e-6);
        assertEquals(arm(StoneSkin.PIXEL).upperEnd(),arm(StoneSkin.ORIGINAL).upperEnd(),.51f/16);
    }
    private static void thin(StoneSkin skin)throws Exception{
        Arm arm=arm(skin);
        try(var in=StoneThreadsTest.class.getResourceAsStream(skin.threads);
            var png=StoneThreadsTest.class.getResourceAsStream("/assets/celestialfall/textures/entity/stone_free_thread.png")){
            var o=JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();
            // no strands, and nothing of the model's texture: where the arm is cut and what the thread is wound round
            assertFalse(o.has("texels"),"one thread, not strands in the texture's colours");
            var is=o.getAsJsonObject("arm");
            assertEquals(is.get("knuckles").getAsFloat()/16,arm.knuckles(),1e-6);
            assertEquals(is.get("upper_end").getAsFloat()/16,arm.upperEnd(),1e-6);assertEquals(is.get("forearm_top").getAsFloat()/16,arm.forearmTop(),1e-6);
            assertTrue(arm.forearmTop()>0&&arm.forearmTop()<=arm.upperEnd()&&arm.upperEnd()<arm.knuckles(),"the cut is at its elbow, its hand whole below it");
            var wound=o.getAsJsonObject("wound");
            assertEquals(wound.get("units").getAsFloat()/16,arm.wound(),1e-6);
            for(float[] box:new float[][]{arm.upper(),arm.forearm()}){
                assertTrue(box[2]>1f/16&&box[2]<2.2f/16&&box[3]>1f/16&&box[3]<2.2f/16,"the arm's own cubes there: "+java.util.Arrays.toString(box));
                assertTrue(Math.abs(box[0])<.5f/16&&Math.abs(box[1])<.5f/16,"about the arm's axis");
            }
            // (the model is mirrored across its x as it is drawn)
            assertEquals(-wound.getAsJsonArray("upper").get(0).getAsFloat()/16,arm.upper()[0],1e-6);
            // thin as sewing thread beside the arm, its turns side by side on it
            assertTrue(RADIUS*2<arm.upper()[2]*2/6,"far thinner than the arm");
            assertTrue(PITCH>=RADIUS*2&&PITCH<RADIUS*2.6f,"wound turn beside turn");assertTrue(arm.turns()>1.5f&&arm.turns()<4,"a few turns: "+arm.turns());
            // its picture: pale sky blue and white, solid along its middle, nothing at its edges, the same at both ends of its width
            var image=ImageIO.read(png);
            assertEquals(64,image.getWidth());assertEquals(32,image.getHeight());
            for(float[] rows:new float[][]{{NEAR_V0,NEAR_V1},{FAR_V0,FAR_V1}}){
                int first=Math.round(rows[0]*32-.5f),last=Math.round(rows[1]*32-.5f),middle=(first+last)/2;
                double r=0,g=0,b=0;
                for(int x=0;x<64;x++){
                    int argb=image.getRGB(x,middle);
                    assertTrue(argb>>>24>250,"solid along its middle");
                    r+=(argb>>16&255)/64.;g+=(argb>>8&255)/64.;b+=(argb&255)/64.;
                }
                assertTrue(b>225&&g>195&&r>140&&b>r+15,"pale sky blue with white: "+r+", "+g+", "+b);
                for(int x=0;x<64;x++){
                    assertTrue(image.getRGB(x,first)>>>24<200,"soft at its edge");assertTrue(image.getRGB(x,last)>>>24<200);
                }
            }
            for(int x=0;x<64;x++)for(int y:new int[]{17,18,29,30})assertEquals(0,image.getRGB(x,y)>>>24,"nothing between its two rows");
            // its twist is drawn on the near rows only: far, it is a plain line
            int changes=0;for(int x=0;x<64;x++)if(image.getRGB(x,7)!=image.getRGB((x+1)%64,7))changes++;
            assertTrue(changes>8,"its twist");
            for(int x=0;x<64;x++)assertEquals(image.getRGB(0,24),image.getRGB(x,24),"plain from far");
        }
    }
    private static void wound(Arm arm){
        float[] p=new float[2],q=new float[2];
        for(float length:LENGTHS){
            float coil=coil(arm,length);
            assertTrue(coil>=0&&coil<=arm.wound()+1e-6);
            for(int end=0;end<2;end++)for(int i=0;i<=40;i++){
                float a=end==0?-coil*i/40:length+coil*i/40;
                float[] box=end==0?arm.upper():arm.forearm();
                at(arm,a,length,0,0,0,0,0,-1,0,p);
                assertEquals(1,out(a,length),1e-6,"on the arm");
                // off its faces all the way round: never inside the cubes, never floating far off them
                float dx=Math.abs(p[0]-box[0])-box[2],dz=Math.abs(p[1]-box[1])-box[3];
                double off=dx>0&&dz>0?Math.hypot(dx,dz):Math.max(dx,dz);
                assertEquals(CLEAR,off,1e-4,"lying on the arm's faces at "+a+" of "+length);
                assertTrue(CLEAR>=RADIUS,"its whole thickness outside the arm");
                // and there whatever it does between: loose, rippling, quivering, at any moment
                for(float slack:new float[]{0,.4f,1})for(float clock:new float[]{0,.37f,1.1f})for(int swing=-1;swing<=1;swing++){
                    at(arm,a,length,slack,clock,1,1,.7f,-.7f,swing,q);
                    assertEquals(p[0],q[0],1e-6,"its end does not move");assertEquals(p[1],q[1],1e-6);
                }
            }
        }
        // the coils grow with the first of the thread, from nothing
        assertEquals(0,coil(arm,0),1e-9);assertEquals(arm.wound(),coil(arm,COILED),1e-6);assertEquals(arm.wound(),coil(arm,10),1e-6);
        float last=0;for(float l=0;l<=COILED;l+=.002f){float c=coil(arm,l);assertTrue(c>=last-1e-6&&c-last<arm.wound()*.02f,"no step in the coil at "+l);last=c;}
        // as it runs out it turns about the arm: the coils are seen to unwind
        at(arm,-coil(arm,3)*.5f,3,0,0,0,0,0,-1,0,p);at(arm,-coil(arm,3)*.5f,3.4f,0,0,0,0,0,-1,0,q);
        assertTrue(Math.hypot(p[0]-q[0],p[1]-q[1])>arm.upper()[2]*.5,"turned as more of it ran out");
    }
    private static void comesAway(Arm arm){
        float[] p=new float[2];
        // far from both ends: on the axis, a single straight line
        for(float length:new float[]{1,3,7,10})for(float s=.2f;s<=.8f;s+=.05f){
            float a=length*s;if(within(a,length)<GATHER)continue;
            at(arm,a,length,0,.3f,0,0,0,-1,0,p);
            assertEquals(0,p[0],1e-6,"on the arm's axis at "+a+" of "+length);assertEquals(0,p[1],1e-6);assertEquals(0,out(a,length),1e-6);
        }
        // coming away: ever nearer the axis, turning all the while, its turns opening
        float length=5,last=1;
        for(float a=0;a<=GATHER;a+=.004f){
            float o=out(a,length);
            assertTrue(o<=last+1e-6&&last-o<.05f,"closing in a little at a time at "+a);last=o;
        }
        assertEquals(0,last,.01);
        float turns=turned(GATHER,length)-turned(0,length);
        assertTrue(turns>1.5f&&turns<4,"a spiral of a few turns: "+turns);
        assertTrue(turning(0,length)>turning(.05f,length)&&turning(.05f,length)>turning(.2f,length),"its turns open as it leaves the arm");
        assertEquals(1/PITCH,turning(-.01f,length),1e-4);assertEquals(1/PITCH,turning(0,length),1e-4,"from the coil's own turns, without a step");
        // the same at the forearm, the other way round
        assertEquals(turning(.05f,length),turning(length-.05f,length),1e-3);
        assertEquals(turned(length,length)-turned(length-GATHER,length),turns,1e-4);
        // turned() is what turning() adds up to
        for(float l:new float[]{.2f,1,6}){
            double sum=0;float step=.0005f;
            for(float a=-coil(arm,l);a<l+coil(arm,l);a+=step)sum+=turning(a+step*.5f,l)*step;
            assertEquals(turned(l+coil(arm,l),l)-turned(-coil(arm,l),l),sum,.03,"turns along "+l);
        }
        // with little of it out the two spirals are one spring between the arm's two ends
        at(arm,.05f,.1f,0,0,0,0,0,-1,0,p);assertTrue(Math.hypot(p[0],p[1])>arm.upper()[2]*.5,"still out round the arm half way along a short one");
    }
    private static void runs(Arm arm){
        var line=new Line();
        for(float length:LENGTHS)for(float slack:new float[]{0,.5f,1})for(float quiver:new float[]{0,1})for(int swing=-1;swing<=1;swing++){
            line(arm,length,slack,.4f,quiver,1-slack,1,0,swing,line);
            assertTrue(line.n>=2&&line.n<=MOST,"pieces: "+line.n);
            float coil=coil(arm,length);
            assertEquals(coil,line.y[0],1e-6,"from the top of its coil on the upper arm");assertEquals(-length-coil,line.y[line.n-1],1e-5,"to the end of its coil on the forearm");
            for(int i=1;i<line.n;i++){
                assertTrue(Float.isFinite(line.x[i])&&Float.isFinite(line.z[i]));
                assertTrue(line.y[i]<line.y[i-1],"down the arm all the way");
                double piece=Math.sqrt(sq(line.x[i]-line.x[i-1])+sq(line.y[i]-line.y[i-1])+sq(line.z[i]-line.z[i-1]));
                assertTrue(piece<=PIECE*1.5+1e-4,"a piece "+piece+" long at "+i+" of "+length);
                assertEquals(line.along[i-1]+piece,line.along[i],1e-4,"measured along itself");
                // round the arm no piece is more than a small part of a turn (a kink would show)
                if(line.out[i]>.5f&&line.out[i-1]>.5f)assertTrue(Math.hypot(line.x[i]-line.x[i-1],line.z[i]-line.z[i-1])<.035,"a kink round the arm at "+i+" of "+length);
            }
        }
        // as it grows nothing of it jumps: on its coil, an eighth of the way and half way along it goes no faster than the
        // thread itself unwinds (a turn for each PITCH run out at the most, and the whole of it turning a little)
        float[] p=new float[2],last=new float[2];
        float step=.001f,most=(step/PITCH+SPIN*step)*(4*(arm.forearm()[2]+arm.forearm()[3])+7*CLEAR)+step;
        for(float part:new float[]{-.5f,.125f,.5f}){
            boolean first=true;
            for(float length=step;length<=10;length+=step){
                float a=part<0?-coil(arm,length)*.5f:length*part;
                at(arm,a,length,0,0,0,0,0,-1,0,p);
                if(!first)assertTrue(Math.hypot(p[0]-last[0],p[1]-last[1])<=most,"it jumps at "+part+" as it grows to "+length+": "+Math.hypot(p[0]-last[0],p[1]-last[1]));
                // and once it is long, hardly at all: its coil turns slowly, its middle is still
                if(!first&&length>3)assertTrue(Math.hypot(p[0]-last[0],p[1]-last[1])<(part<0?.002:1e-5),"it moves at "+part+" as it grows to "+length);
                first=false;last[0]=p[0];last[1]=p[1];
            }
        }
        for(float a:new float[]{.01f,.05f,.2f})for(float length=.5f;length<10;length+=step)
            assertTrue(Math.abs(turned(a,length+step)-turned(a,length))<1e-4,"the spiral off the upper arm stays as it is as more runs out");
        // and as time passes, loose and quivering
        for(float slack:new float[]{0,1}){
            at(arm,3,6,slack,0,1,1,0,-1,0,last);
            for(float t=1/240f;t<=1;t+=1/240f){
                at(arm,3,6,slack,t,1,1,0,-1,0,p);
                assertTrue(Math.hypot(p[0]-last[0],p[1]-last[1])<.06,"it jumps in time at "+t);
                last[0]=p[0];last[1]=p[1];
            }
        }
    }
    private static double sq(double v){return v*v;}
    private static void hangs(Arm arm){
        float[] taut=new float[2],loose=new float[2],later=new float[2],p=new float[2];
        // taut and still: on the axis, nothing of it moving with time
        at(arm,3,6,0,0,0,0,0,-1,0,taut);at(arm,3,6,0,.7f,0,0,0,-1,0,later);
        assertEquals(0,taut[0],1e-6);assertEquals(0,taut[1],1e-6);assertEquals(0,later[0],1e-6);assertEquals(0,later[1],1e-6);
        // loose: it hangs the way that is down for it, in curves that move
        at(arm,3,6,1,0,0,0,1,0,0,loose);at(arm,3,6,1,.2f,0,0,1,0,0,later);
        assertTrue(loose[0]>.12&&loose[0]<=SAG_MOST+WAVE_MOST*1.4f,"it sags: "+loose[0]);
        assertTrue(Math.hypot(later[0]-loose[0],later[1]-loose[1])>.005,"and its curves run along it");
        at(arm,5,10,1,0,0,0,1,0,0,p);assertTrue(Math.hypot(p[0],p[1])<=SAG_MOST+WAVE_MOST*1.9f,"however long, no further than that");
        // flying out: small ripples, far smaller than the sag
        float most=0;for(float t=0;t<1;t+=.01f){at(arm,3,6,0,t,0,1,0,-1,0,p);most=Math.max(most,(float)Math.hypot(p[0],p[1]));}
        assertTrue(most>.01&&most<=RIPPLE_MOST*1.5f,"ripples: "+most);
        // the blow lands: it quivers about its line, between the two ends of its swing, and is still again as the quiver dies
        float low=9,high=-9;
        for(float t=0;t<1;t+=.002f){at(arm,3,6,0,t,1,0,0,-1,0,p);low=Math.min(low,p[1]);high=Math.max(high,p[1]);}
        assertTrue(high>.02&&low<-.02,"it swings both ways: "+low+" to "+high);
        float[] up=new float[2],down=new float[2];
        at(arm,3,6,0,0,1,0,0,-1,1,up);at(arm,3,6,0,0,1,0,0,-1,-1,down);
        assertEquals(-up[1],down[1],1e-6,"the two ends of its swing");assertTrue(Math.abs(up[1])>=Math.max(high,-low)*.6f&&Math.abs(up[1])<=QUIVER_MOST);
        at(arm,3,6,0,.3f,.5f,0,0,-1,0,p);at(arm,3,6,0,.3f,1,0,0,-1,0,later);assertEquals(later[1]*.5f,p[1],1e-6,"dying away with its strength");
        at(arm,3,6,0,.3f,0,0,0,-1,0,p);assertEquals(0,p[1],1e-9);
        // a thread, not a wobbling rope: its quiver is small beside its length
        assertTrue(QUIVER_MOST<.1f&&RIPPLE_MOST<.1f);
    }
    private static void faces(Arm arm){
        // the arm level, pointing away to the right of an eye six blocks off: its axis along x, as seen
        var pose=new Matrix4f().translate(-2,-.3f,-6).rotateZ((float)Math.toRadians(90));
        float pixel=2/(1.732f*1080),screen=1080;
        List<float[]> far=new ArrayList<>(),near=new ArrayList<>();
        int given=lay(arm,pose,.1f,2,-.05f,4,0,0,0,0,0,-1,pixel,screen,(c,u0,u1,v0,v1,a0,a1)->{
            for(float v:c)assertTrue(Float.isFinite(v));
            assertTrue(u1>u0,"along its picture");assertTrue(a0>=0&&a0<=1&&a1>=0&&a1<=1);
            if(v0==FAR_V0){assertEquals(FAR_V1,v1);assertEquals(1,a0,1e-6);far.add(c.clone());}
            else{assertEquals(NEAR_V0,v0);assertEquals(NEAR_V1,v1);near.add(c.clone());}
        });
        assertEquals(far.size()+near.size(),given);
        assertTrue(far.size()>60&&far.size()<MOST,"pieces: "+far.size());
        float least=9,most=0;double x0=9,x1=-9;int[] straight={0};
        for(var c:far){
            // each piece faces the eye: flat across the line from the eye to it
            float ax=c[3]-c[0],ay=c[4]-c[1],az=c[5]-c[2],bx=c[9]-c[0],by=c[10]-c[1],bz=c[11]-c[2];
            float nx=ay*bz-az*by,ny=az*bx-ax*bz,nz=ax*by-ay*bx,nl=(float)Math.sqrt(nx*nx+ny*ny+nz*nz);
            float mx=(c[0]+c[6])/2,my=(c[1]+c[7])/2,mz=(c[2]+c[8])/2,ml=(float)Math.sqrt(mx*mx+my*my+mz*mz);
            float wide=(float)Math.sqrt(ax*ax+ay*ay+az*az);
            // (the arm's own down is the eye's right here: the thread runs from x -4 to 0, one line between its two spirals;
            // round the arm a piece that runs at the eye is seen end on, as wide as it is all the same)
            if(mx>-4+GATHER&&mx<-GATHER){
                // (as far as the way it runs allows: turned about its own length to face the eye)
                float along=(float)Math.sqrt(bx*bx+by*by+bz*bz),at=Math.abs(bx*mx+by*my+bz*mz)/(along*ml);
                assertEquals(Math.sqrt(1-at*at),Math.abs(nx*mx+ny*my+nz*mz)/(nl*ml),.01,"the line faces the eye");straight[0]++;
            }
            assertTrue(Math.abs(ax*mx+ay*my+az*mz)/(wide*ml)<.05f,"its width across the eye's line to it");
            least=Math.min(least,wide);most=Math.max(most,wide);
            x0=Math.min(x0,Math.min(c[0],c[6]));x1=Math.max(x1,Math.max(c[0],c[6]));
        }
        assertTrue(straight[0]>=30,"the line between: "+straight[0]+" pieces");
        // where it is one line it is as wide as the least that shows; wound on the arm, as wide as it is
        assertEquals(RADIUS*2,least,RADIUS*.3,"as wide as it is on the arm");
        float pixels=most/(pixel*6.3f);
        assertTrue(pixels>=LEAST*screen*.85f&&pixels<=LEAST*screen*1.3f,"a few pixels wide six blocks off: "+pixels);
        assertTrue(LEAST*1080>=3&&LEAST*1080<=5,"no narrower than can be seen, no wider than a thread");
        // from the top of its coil on the upper arm to the end of its coil on the forearm (the arm's own down is the eye's right here)
        assertEquals(4+arm.wound()*2,x1-x0,.05,"its whole length");
        // near enough, its twist shows; far off it is a plain line
        assertEquals(1,near(RADIUS,1,pixel),1e-6);assertEquals(0,near(half(30,0,pixel,screen),30,pixel),1e-6);
        assertEquals(1,near(RADIUS,5,0),1e-6,"with no screen to go by: as it is");assertEquals(RADIUS,half(5,0,0,screen),1e-9);
        assertTrue(near.isEmpty(),"six blocks off it is a plain line");
        // seen from close by: its twist over the plain line, a little nearer the eye, fading in with its width on the screen
        var close=new Matrix4f().translate(-.5f,-.2f,-1.2f).rotateZ((float)Math.toRadians(90));
        int[] count={0,0};float[] solid={0};
        lay(arm,close,.1f,2,-.05f,1,0,0,0,0,0,-1,pixel,screen,(c,u0,u1,v0,v1,a0,a1)->{
            if(v0==FAR_V0){count[0]++;return;}
            count[1]++;solid[0]=Math.max(solid[0],a0);
            assertTrue(a0>0||a1>0);
        });
        assertTrue(count[1]>count[0]/2&&count[1]<=count[0],"its twist shows on most of it: "+count[1]+" of "+count[0]);
        assertEquals(1,solid[0],1e-6);
        // quivering, it is drawn at the two ends of its swing as well, faint
        int[] faint={0};
        int more=lay(arm,pose,.1f,2,-.05f,4,0,0,1,0,0,-1,pixel,screen,(c,u0,u1,v0,v1,a0,a1)->{if(v0==FAR_V0&&a0<.99f){assertEquals(BLUR,a0,1e-6);faint[0]++;}});
        assertTrue(faint[0]>=far.size()*2-4&&more>given,"three of it as it quivers");
        // the arm whole: nothing of it
        assertEquals(0,lay(arm,pose,0,0,0,0,0,0,0,0,0,-1,pixel,screen,(c,u0,u1,v0,v1,a0,a1)->fail("no thread in an arm that is whole")));
    }
    @Test void theLineRoundABoxLiesOffItsFacesAllTheWayRound(){
        double hx=.09,hz=.11,off=.02,whole=4*(hx+hz)+Math.PI*2*off;
        double[] p=new double[2],last=new double[2];
        around(0,hx,hz,off,last);
        assertEquals(hx+off,last[0],1e-12);assertEquals(0,last[1],1e-12,"from the middle of its +x face");
        double turned=0;
        for(int i=1;i<=1440;i++){
            around(i/1440.,hx,hz,off,p);
            double dx=Math.abs(p[0])-hx,dz=Math.abs(p[1])-hz;
            assertEquals(off,dx>0&&dz>0?Math.hypot(dx,dz):Math.max(dx,dz),1e-9,"off its faces at "+i/1440.+" of the way round");
            // by its length: every step as long, and round the one way (towards +z first)
            assertEquals(whole/1440,Math.hypot(p[0]-last[0],p[1]-last[1]),whole/1440*.02,"a step at "+i);
            turned+=last[0]*p[1]-last[1]*p[0];
            last[0]=p[0];last[1]=p[1];
        }
        assertTrue(turned>0,"round the one way");
        assertEquals(hx+off,last[0],1e-9);assertEquals(0,last[1],1e-9,"and back where it began");
        around(2.25,hx,hz,off,p);around(.25,hx,hz,off,last);assertEquals(last[0],p[0],1e-9);assertEquals(last[1],p[1],1e-9);
        around(-.75,hx,hz,off,p);assertEquals(last[0],p[0],1e-9);assertEquals(last[1],p[1],1e-9);
    }
}
