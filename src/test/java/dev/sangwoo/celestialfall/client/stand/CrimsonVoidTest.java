package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.client.stand.CrimsonVoid.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * (2.236.0) The time King Crimson erased as its user sees it (the user's answer: "원작처럼 우주"): each block goes and comes back at
 * one moment, reckoned here for the pieces that fly and in the shader for the ground they leave; and the one who struck the
 * clone has the user's clip from its half. (2.237.0, user request: "우주로 변할때 더 멋있게 변하게 바꿔줘") All of it goes by the sound of
 * the user's clip: what is near is torn loose before its snap, all else bursts in panes with it, and it is whole again with
 * the blow of the sound of it coming back.
 */
class CrimsonVoidTest {
    private static final Path SHADER=Path.of("src/main/resources/assets/celestialfall/shaders/core/crimson_void.fsh"),JSON=Path.of("src/main/resources/assets/celestialfall/shaders/core/crimson_void.json");

    @Test void theShaderReckonsAsThisDoes()throws Exception{
        String s=Files.readString(SHADER).replaceAll("\\s+"," "),j=Files.readString(JSON).replaceAll("\\s+"," ");
        // the hash of a block's place: the same odd numbers and shifts
        assertTrue(s.contains("uint h = uint(c.x) * 374761393u + uint(c.y) * 668265263u + uint(c.z) * 1274126177u;"));
        assertTrue(s.contains("h = (h ^ (h >> 13)) * 1274126177u;")&&s.contains("h ^= h >> 16;")&&s.contains("float(h & 65535u) / 65535.0"));
        assertTrue(s.contains("return Breaks.x * pow(min(far / Breaks.y, 1.0), Breaks.z) + Breaks.w * h;"));
        assertTrue(s.contains("return Lands.x * (1.0 - exp(-far / Lands.y)) + Lands.z * h;"));
        assertTrue(s.contains("length((mid - from - vec3(0.0, 0.9, 0.0)) * vec3(1.0, 0.8, 1.0))"));
        assertTrue(s.contains("float landsPane(float h) { return Beat.z - 0.02 - 0.15 * h; }"));assertEquals(WHOLE-.02-.15*.3,landsPane(.3f),1e-6);
        assertArrayEquals(new double[]{TEARS,REACH,RUSHES,UNEVEN},values(j,"Breaks"),1e-6);
        assertArrayEquals(new double[]{SNAP,DROP,WHOLE},values(j,"Beat"),1e-6);
        assertArrayEquals(new double[]{COMES,COMES_WIDE,COMES_UNEVEN,GROWS},values(j,"Lands"),1e-6);
        assertArrayEquals(new double[]{NEAR,NEAR_FADE},values(j,"Near"),1e-6);
        assertArrayEquals(new double[]{PIECES},values(j,"Pieces"),1e-6);
        assertArrayEquals(new double[]{0},values(j,"Plain"),0);assertArrayEquals(new double[]{0},values(j,"Shot"),0);
        // the squares the sky breaks along: as many to a side, the same ones whole
        assertTrue(s.contains("const float SIDE = "+SIDE+".0;")&&s.contains("const float WHOLE = "+String.format(java.util.Locale.ROOT,"%.2f",UNSPLIT)+";"));
        assertTrue(s.contains("ivec3 id = ivec3(ivec2(cell) * 2, int(cube.z) + 640);")&&s.contains("if (hash(id) > WHOLE)")&&s.contains("id += ivec3(ivec2(sub), 8);"));
        // the screen's own pass has the same beats, and the pane's embers and hash are the blocks'
        String rush=Files.readString(SHADER.resolveSibling("crimson_rush.json")).replaceAll("\\s+"," "),glass=Files.readString(SHADER.resolveSibling("crimson_pane.fsh")).replaceAll("\\s+"," ");
        assertArrayEquals(new double[]{SNAP,DROP,WHOLE},values(rush,"Beat"),1e-6);
        assertTrue(glass.contains("uint h = uint(c.x) * 374761393u + uint(c.y) * 668265263u + uint(c.z) * 1274126177u;"));
    }
    /** (2.237.0, user request: "Y 시전자 효과음 이걸 싱크 맞춰서 잘 넣고") The sounds as the tool cut them: the picture's beats are theirs. */
    @Test void itGoesByTheSoundCutFromTheUsersClip()throws Exception{
        String tool=Files.readString(Path.of("tools/stand/cut_crimson_sounds.py"));
        double[] at=numbers(tool,"CUT, SNAP, DROP, LOUDEST = ",4),back=numbers(tool,"RISES, JOIN, RINGS, RUNG = ",4);
        // the snap and the second blow as far into the first sound as into the clip from its cut into space; the blow of the second sound
        assertEquals(at[1]-at[0],SNAP,1e-6);assertEquals(at[2]-at[0],DROP,1e-6);assertEquals(back[0],WHOLE,1e-6);
        double lasts=numbers(tool,"LASTS, DIES = ",2)[0];
        assertTrue(lasts>=KingCrimsonRules.CLONE_LENGTH/20.0,"it lasts as long as the time erased");
        String sounds=Files.readString(Path.of("src/main/resources/assets/celestialfall/sounds.json"));
        for(String n:new String[]{CrimsonClone.GOING,CrimsonClone.COMING}){
            assertTrue(sounds.contains("\""+n+"\""),n);assertTrue(Files.size(Path.of("src/main/resources/assets/celestialfall/sounds/"+n+".ogg"))>8000,n);
        }
    }
    private static double[] numbers(String py,String name,int n){
        int i=py.indexOf(name);assertTrue(i>=0,name);var v=py.substring(i+name.length(),py.indexOf('\n',i)).split("#")[0].split(",");assertEquals(n,v.length,name);
        var out=new double[n];for(int k=0;k<n;k++)out[k]=Double.parseDouble(v[k].trim());return out;
    }
    private static double[] values(String json,String name){
        var m=Pattern.compile("\"name\": \""+name+"\"[^}]*?\"values\": \\[([^\\]]*)\\]").matcher(json);assertTrue(m.find(),name);
        var v=m.group(1).trim().split("\\s*,\\s*");var out=new double[v.length];for(int i=0;i<v.length;i++)out[i]=Double.parseDouble(v[i]);return out;
    }
    @Test void aBlocksChanceIsSpreadEvenlyWhereverItIs(){
        double sum=0;int n=0,low=0;
        for(int x=-40;x<40;x+=3)for(int y=-60;y<120;y+=17)for(int z=-3000;z<3000;z+=371){float h=hash(x,y,z);assertTrue(h>=0&&h<=1);sum+=h;n++;if(h<.25f)low++;}
        assertEquals(.5,sum/n,.03);assertEquals(.25,low/(double)n,.04);
    }
    @Test void theWorldBurstsWithTheSnapAndIsWholeAgainAsItsTimeIsUp(){
        float last=0,back=0;
        for(double far=0;far<PIECES;far+=.25){
            assertTrue(breaks(far,.4f)>=last,"the wave goes out");last=breaks(far,.4f);
            assertTrue(lands(far,.4f)>=back,"and comes back out from where they are");back=lands(far,.4f);
            assertTrue(breaks(far,1)<SNAP,"all that is near is torn loose before the snap");
            assertTrue(lands(far,1)<=WHOLE,"and is there again by the blow of the sound of it coming back");
        }
        for(float h=0;h<=1;h+=.1f)assertTrue(landsPane(h)<WHOLE&&landsPane(h)>.2f,"the panes are in their places as that falls");
        // what is round them is there again as they are (its time up: it begins to come back LEAD before)
        assertTrue(WHOLE<=CrimsonClone.LEAD,"it is whole as it is over");assertTrue(WHOLE+.1f<CrimsonClone.BACK,"and this client still shows it then");
        assertTrue(CrimsonClone.LEAD*20<KingCrimsonRules.CLONE_LENGTH/4f);assertTrue(DROP<KingCrimsonRules.CLONE_LENGTH/20f-CrimsonClone.LEAD);
        assertEquals(0,breaks(0,0),0);assertTrue(breaks(1.5,0)<.16f,"at their feet it goes at once");
    }
    @Test void whatIsTornLooseGoesOnWithoutAJump(){
        // each block, hanging there or flung away: lifted off from where it was, thrown with the snap, never from one place to another between two frames
        float[] a=new float[5],b=new float[5];
        for(boolean hangs:new boolean[]{true,false})for(float c=0;c<=1;c+=.25f)for(float when=.05f;when<SNAP;when+=.16f){
            torn(hangs,when,.3f+c*.5f,1-c,c,.6f,.8f,when,a);
            assertEquals(0,Math.abs(a[0])+Math.abs(a[1])+Math.abs(a[2]),1e-4,"it starts from its place");assertEquals(1,a[3],1e-4);assertEquals(0,a[4],1e-4);
            for(float t=when;t<4;t+=1/60f){
                torn(hangs,when,.3f+c*.5f,1-c,c,.6f,.8f,t+1/60f,b);
                double far=Math.sqrt((a[0]-b[0])*(a[0]-b[0])+(a[1]-b[1])*(a[1]-b[1])+(a[2]-b[2])*(a[2]-b[2]));
                assertTrue(far<1.35,"within a frame "+far);assertTrue(Math.abs(a[3]-b[3])<.12f);a=b.clone();
            }
            assertTrue(hangs?a[3]>.4f:a[3]<.001f,"those that hang are there, the others gone");
        }
    }
    @Test void theSkyBreaksInPanesThatFillItAndFlyOff(){
        double area=0;int whole=0;
        for(var p:PANES){area+=4*p.half*p.half;if(p.unsplit)whole++;assertEquals(1,p.way.length(),1e-4);assertEquals(1,p.axis.length(),1e-4);}
        // all six sides of the cube, no more and no less, some in whole squares and most in quarters
        assertEquals(24,area,1e-3);assertTrue(whole>6*SIDE*SIDE*.2&&whole<6*SIDE*SIDE*.5);
        var look=new org.joml.Vector3f(.3f,-.2f,.93f).normalize();float[] a=new float[5],b=new float[5];int hang=0;
        for(var p:PANES){
            burst(p,look,0,a);
            assertEquals(p.mid.x*OFF,a[0],1e-4);assertEquals(p.mid.y*OFF,a[1],1e-4);assertEquals(p.mid.z*OFF,a[2],1e-4);assertEquals(1,a[3],0);assertEquals(0,a[4],0,"in its place as it breaks");
            for(float t=0;t<4;t+=1/60f){
                burst(p,look,t+1/60f,b);
                assertTrue(Math.hypot(Math.hypot(a[0]-b[0],a[1]-b[1]),a[2]-b[2])<3.2,"without a jump");assertTrue(Math.abs(a[3]-b[3])<.07f);a=b.clone();
                // none comes through the camera
                if(a[3]>.05f)assertTrue(Math.sqrt(a[0]*a[0]+a[1]*a[1]+a[2]*a[2])>2.6,"beside it");
            }
            if(a[3]>0)hang++;
        }
        assertTrue(hang>PANES.size()*.08&&hang<PANES.size()*.24,"a few stay hanging out there: "+hang+" of "+PANES.size());
    }
    @Test void aFewSquaresStayRoundTheirFeet(){
        // the block they stand on is whole, one a few blocks off is gone, one high over them or deep under too
        assertEquals(1,by(.2,-.5,0,0,0,0,NEAR,NEAR_FADE),1e-6);
        assertEquals(0,by(NEAR+.1,-.5,0,0,0,0,NEAR,NEAR_FADE),1e-6);
        assertTrue(by(1,-3.5,0,0,0,0,NEAR,NEAR_FADE)<.05,"not the ground three blocks down");
        assertTrue(by(1,1.5,0,0,0,0,NEAR,NEAR_FADE)>.95,"but a wall beside them");
        assertEquals(away(new Vec3d(3,.9,4),Vec3d.ZERO),5,1e-6);
    }
    @Test void whoStruckTheCloneHasTheClipFromItsHalf(){
        float half=CrimsonEraseHud.TIMES[CrimsonEraseHud.HALF];
        assertNull(CrimsonEraseHud.struck(-.01f));assertEquals(half,CrimsonEraseHud.struck(0).clip(),1e-6);
        assertEquals(half+.1f,CrimsonEraseHud.struck(.1f).clip(),1e-6,"at the clip's own rate");
        assertEquals(CrimsonEraseHud.SHUT,CrimsonEraseHud.struck(CrimsonClone.COVERED).clip(),1e-6,"closed as the clone behind it goes and its user is there");
        assertTrue(CrimsonClone.COVERED>.1f&&CrimsonClone.COVERED<.25f);
        assertNotNull(CrimsonEraseHud.struck(CrimsonEraseHud.STRUCK-.02f));assertNull(CrimsonEraseHud.struck(CrimsonEraseHud.STRUCK));
        // the recording's burst is heard as it is torn open
        assertEquals(CrimsonEraseHud.TIMES[CrimsonEraseHud.CLOSED+1]-half,CrimsonClone.HEARD+CrimsonErase.TIME_BURST,1e-6);assertTrue(CrimsonClone.HEARD>=0);
    }
    @Test void itsUserGoesSeeThroughAndIsSolidAgainWithoutAJump(){
        assertTrue(CrimsonBodies.SEEN>.25f&&CrimsonBodies.SEEN<.6f);
        assertTrue(CrimsonBodies.SOLID<CrimsonClone.BACK);
    }
    @Test void aFewOfThemselvesAreLeftBehindAsTheyGo(){
        // (user: "사전자는 피한다는 느낌으로 움직일때 잔상이 조금 생기게 하고") at a run two or three at once, on a dash more, never a row of them
        double run=CrimsonRush.RUN*20*CrimsonBodies.LASTS/CrimsonBodies.SPACED;assertTrue(run>1.5&&run<4,run+"");
        assertTrue(CrimsonBodies.SPACED_DASH<CrimsonBodies.SPACED&&CrimsonBodies.LEFT<=6);
        // none of it over their own body, whole a step away; gone by crumbling, without a jump
        assertEquals(0,CrimsonBodies.clear(.4),0);assertEquals(1,CrimsonBodies.clear(1.05),1e-6);
        assertEquals(1,CrimsonBodies.left(0),0);assertEquals(0,CrimsonBodies.left(CrimsonBodies.LASTS),1e-6);
        float last=1;for(float t=0;t<CrimsonBodies.LASTS;t+=1/60f){float now=CrimsonBodies.left(t);assertTrue(now<=last&&last-now<.09f);last=now;}
    }
    @Test void anAfterimageHidesNeitherThemNorTheScreen(){
        // the camera behind them, running from it: one between it and them is thin; one beside or beyond them is as it is
        var eye=new Vec3d(0,66,-6);var now=new Vec3d(0,64,0);
        assertEquals(CrimsonBodies.BEFORE,CrimsonBodies.aside(eye,new Vec3d(0,64,-1.5),now),1e-3);
        assertEquals(1,CrimsonBodies.aside(eye,new Vec3d(-2.5,64,-.5),now),1e-3);assertEquals(1,CrimsonBodies.aside(eye,new Vec3d(0,64,1.5),now),0);
        // out of their own eyes: one just left, or dashed back through, is not there against the camera; it comes without a jump as they get away from it
        var eyes=now.add(0,1.62,0);
        assertEquals(0,CrimsonBodies.off(eyes,now.add(CrimsonBodies.NEAR,0,0)),0);assertEquals(1,CrimsonBodies.off(eyes,now.add(0,0,-CrimsonBodies.FAR)),1e-6);
        float last=0;for(double d=0;d<3;d+=.02){float at=CrimsonBodies.off(eyes,now.add(d*.6,0,d*.8));assertTrue(at>=last&&at-last<.04f);last=at;}
        // the camera behind them (4 to 6 blocks): all of it
        assertEquals(1,CrimsonBodies.off(eye,new Vec3d(-1.05,64,0)),0);
    }
    @Test void theListSaysNothingOfItWhileTheTimeIsErased(){
        var id=java.util.UUID.nameUUIDFromBytes("rests".getBytes());
        assertEquals(0,CrimsonClone.rests(id,true));assertEquals(CrimsonClone.ready(id),CrimsonClone.rests(id,false));
    }
    @Test void theCameraIsThrownByTheSoundAndComesToRest(){
        // drawn in up to the snap, thrown wide with it, at rest in the space, drawn in and let go as it comes back; over a frame or two, never at once
        float end=KingCrimsonRules.CLONE_LENGTH/20f-CrimsonClone.LEAD,last=CrimsonRush.kick(0,0,-1);assertEquals(0,last,0);
        float least=0,most=0;
        for(float t=0;t<end+CrimsonClone.BACK;t+=1/240f){
            float back=t-end,k=CrimsonRush.kick(t,Math.min(t,end),back<0?-1:back);
            assertTrue(Math.abs(k-last)<3.2f,"a step of "+(k-last)+" at "+t);last=k;least=Math.min(least,k);most=Math.max(most,k);
            float j=CrimsonRush.jolt(t,Math.min(t,end),back<0?-1:back);assertTrue(j>=0&&j<=CrimsonRush.JOLT_SNAP);
        }
        assertEquals(0,last,.05,"at rest");assertTrue(least<=CrimsonRush.DRAWN*.95&&most>8&&most<=CrimsonRush.THROWN);
        assertTrue(Math.abs(CrimsonRush.kick(end-.1f,end-.1f,-1))<.05,"the space itself is seen as ever");
        assertEquals(0,CrimsonRush.jolt(end+CrimsonClone.BACK,end,CrimsonClone.BACK),.01);
        // pressed again before the snap: nothing is thrown
        for(float back=0;back<CrimsonClone.BACK;back+=1/60f){float k=CrimsonRush.kick(.3f+back,.3f,back);assertTrue(k<=0&&k>=CrimsonRush.DRAWN);if(back>.31f)assertEquals(0,k,1e-6);}
    }
    @Test void theStringsAtTheEdgesKeepOffTheMiddle(){
        float[] at=new float[4];
        for(float a=0;a<1;a+=.03f)for(float b=0;b<=1;b+=.25f)for(float u=0;u<=1;u+=.1f)for(float[] m:new float[][]{{0,1},{1,0},{-1,.4f},{0,-1},{1.4f,1.4f},{0,0}}){
            CrimsonRush.string(a,b,u,m[0],m[1],16/9f,at);
            // (where whoever they dodge is, and they themselves)
            assertTrue(Math.hypot(at[0]/(16/9f),at[1])>.16,at[0]+" "+at[1]);assertEquals(1,Math.hypot(at[2],at[3]),1e-3);
        }
        // to the right: everything goes by to the left
        CrimsonRush.string(.3f,.5f,.5f,1,0,16/9f,at);assertTrue(at[2]<-.99);
    }
    @Test void theSpaceIsPaintedByItsTool()throws Exception{
        var sheet=javax.imageio.ImageIO.read(Path.of("src/main/resources/assets/celestialfall/textures/effect/crimson_space.png").toFile());
        assertEquals(960,sheet.getWidth());assertEquals(640,sheet.getHeight());assertTrue(sheet.getColorModel().hasAlpha());
        assertTrue(Files.readString(SHADER).contains("const float N = "+sheet.getWidth()/3+".0;"));
        // torn clouds with black between them, and stars in it
        int clouds=0,stars=0,n=0;for(int x=0;x<960;x+=3)for(int y=0;y<640;y+=3){int c=sheet.getRGB(x,y);n++;if((c>>16&255)>70)clouds++;if((c>>>24)<120)stars++;}
        assertTrue(clouds>n*.12&&clouds<n*.55,"clouds over "+clouds/(double)n);assertTrue(stars>n*.002&&stars<n*.08,"stars "+stars/(double)n);
        // their colours in the shader are the tool's
        String tool=Files.readString(Path.of("tools/stand/make_crimson_space.py")),shader=Files.readString(SHADER);
        var m=Pattern.compile("\\((\\d+), (\\d+), (\\d+)\\)").matcher(tool.substring(tool.indexOf("RAMPS = ["),tool.indexOf("BAYER =")));int k=0;
        var r=Pattern.compile("vec3\\(([0-9.]+), ([0-9.]+), ([0-9.]+)\\)").matcher(shader.substring(shader.indexOf("const vec3 RAMP[24]")));
        while(m.find()){assertTrue(r.find());k++;for(int i=1;i<=3;i++)assertEquals(Integer.parseInt(m.group(i))/255.0,Double.parseDouble(r.group(i)),.0006);}
        assertEquals(24,k);
    }
    @Test void theCloneIsNotDrawnRoundTheCameraStandingInIt(){
        // the first person, as the key is pressed: the eyes are the clone's own (the inside of its face would fill the screen)
        var at=new Vec3d(10,64,-7);var eyes=at.add(0,1.62,0);
        assertEquals(0,CrimsonBodies.there(eyes,at),0);
        // it is built up as they walk off, and whole a step and a half on, whichever way
        float last=0;for(double d=0;d<2;d+=.02){float now=CrimsonBodies.there(eyes.add(d*.6,0,d*.8),at);assertTrue(now>=last&&now-last<.06f,"without a jump");last=now;}
        assertEquals(1,CrimsonBodies.there(eyes.add(0,0,-1.5),at),0);
        // over it (they jump out of it) and with the camera behind them it is whole
        assertEquals(1,CrimsonBodies.there(at.add(0,3.5,0),at),0);assertEquals(1,CrimsonBodies.there(at.add(0,2.4,-4),at),0);
    }
}
