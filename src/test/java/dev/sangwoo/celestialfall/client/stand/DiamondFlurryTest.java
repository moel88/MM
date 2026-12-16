package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.stand.StandBeatdown.Body;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Crazy Diamond's beatdown's rush from its own eyes (2.181.0): a flurry of its fists shot out of the screen at them,
 * nearly sixty a second until its last blow is loaded, from all round the frame; each flying onto them quicker and
 * quicker, landing on them on the side it comes from, holding a moment and drawn back as it fades; none, close to the
 * lens, bigger on the frame than its share; its last blow a bigger fist out of the bottom of the frame onto their face.
 * Its painted backdrops: from its glare until the burst over everything.
 */
class DiamondFlurryTest {
    static final float FRAME=1/60f;
    static DiamondBeatdown.Beat scene(float yaw,long start){return DiamondBeatdownTest.scene(yaw,start);}

    @Test void itsFistsComeNearlySixtyASecondThroughTheRushFromItsOwnEyes(){
        for(long start:new long[]{1000,1290,30307}){
            var b=scene(start==1000?0:start==1290?137:-70,start);
            float last=Float.NEGATIVE_INFINITY;
            for(int p=0;p<DiamondFlurry.COUNT;p++){
                float at=DiamondFlurry.lands(b,p);
                assertTrue(at>last,"fist "+p+" lands before the one before it");
                assertTrue(at>=DiamondBeatdown.POV_FROM&&at<=DiamondBeatdown.POV_TO,"fist "+p+" lands at "+at+", out of its own eyes' shot");
                last=at;
            }
            float span=DiamondFlurry.lands(b,DiamondFlurry.COUNT-1)-DiamondFlurry.lands(b,0);
            assertEquals(1/DiamondFlurry.STEP,(DiamondFlurry.COUNT-1)/span,4,"fists a second");
            assertTrue(DiamondFlurry.lands(b,DiamondFlurry.COUNT-1)<=DiamondBeatdown.LOADED,"the flurry runs on past its last blow loaded");
            assertTrue(DiamondFlurry.lands(b,DiamondFlurry.COUNT-1)>DiamondBeatdown.DRAW,"the flurry stops before it draws back its last blow");
            // a fist landed is counted from the moment it lands, and no sooner
            for(int p=0;p<DiamondFlurry.COUNT;p+=7){
                float at=DiamondFlurry.lands(b,p);
                assertEquals(p+1,DiamondFlurry.landed(b,at+1e-4f));
                assertEquals(p,DiamondFlurry.landed(b,at-1e-4f));
            }
            // some heavy, not most
            int heavy=0;for(int p=0;p<DiamondFlurry.COUNT;p++)if(DiamondFlurry.heavy(b,p))heavy++;
            assertTrue(heavy>=5&&heavy<DiamondFlurry.COUNT/4,heavy+" heavy of "+DiamondFlurry.COUNT);
        }
    }
    /** (2.181.0, the user: "다 각도에서 쏘게 바꿔봐") From all round the frame: every eighth of it, each far round from the last. */
    @Test void theyComeFromAllRoundTheFrame(){
        var b=scene(0,1000);
        int[] sectors=new int[8];double lastA=Double.NaN;
        for(int p=0;p<40;p++){
            double a=DiamondFlurry.angle(b,p);
            sectors[(int)Math.floor(MathHelper.wrapDegrees(Math.toDegrees(a))/45+4)&7]++;
            if(!Double.isNaN(lastA)){
                double apart=Math.abs(MathHelper.wrapDegrees(Math.toDegrees(a-lastA)));
                assertTrue(apart>90,"fist "+p+" comes only "+apart+" degrees round from the last");
            }
            lastA=a;
        }
        for(int k=0;k<8;k++)assertTrue(sectors[k]>=3,"only "+sectors[k]+" of forty from eighth "+k);
    }
    /** Each lands on them (on the side it comes from), not beside them. */
    @Test void eachLandsOnThem(){
        var b=scene(137,1290);
        Body v=DiamondBeatdown.victim(b,5f,false);
        Vec3d feet=DiamondBeatdown.point(b,v,0,0);
        for(int p=0;p<DiamondFlurry.COUNT;p++){
            double[] s=DiamondFlurry.spot(b,p);
            assertTrue(Math.abs(s[0])<=.25&&s[1]>=.9&&s[1]<=1.75,"fist "+p+" lands off them: "+s[0]+" across, "+s[1]+" up");
            Vec3d hit=DiamondFlurry.hit(b,v,p);
            assertTrue(Math.abs(hit.subtract(feet).dotProduct(b.r))<=.26,"fist "+p+" beside them");
            // from above on their upper half, from below on their lower (but for the few at their middle)
            double a=DiamondFlurry.angle(b,p);
            if(Math.sin(a)>.8&&s[1]<1.3-1e-6)fail("fist "+p+" from above lands low");
            if(Math.sin(a)<-.8&&s[1]>1.3+1e-6)fail("fist "+p+" from below lands high");
        }
    }
    /** Each flies onto them quicker and quicker (fastest as it lands), drives a little in and holds, then is drawn back as it fades: never a jump. */
    @Test void eachFliesSmoothlyFastestAsItLands(){
        var b=scene(0,1000);
        for(int p=0;p<DiamondFlurry.COUNT;p++){
            float at=DiamondFlurry.lands(b,p),hold=DiamondFlurry.heavy(b,p)?DiamondFlurry.HEAVY_HOLD:DiamondFlurry.HOLD;
            float step=1/960f,last=Float.NaN,lastSpeed=0,fastest=0,fastestAt=Float.NaN,size=Float.NaN,shows=Float.NaN;
            for(float t=at-DiamondFlurry.THRUST;t<at+hold+DiamondFlurry.BACK;t+=step){
                float in=DiamondFlurry.reach(b,p,t);
                assertFalse(Float.isNaN(in),"fist "+p+" not seen at "+t);
                if(!Float.isNaN(last)){
                    float speed=(in-last)/step;
                    assertTrue(Math.abs(in-last)<.06f,"fist "+p+" jumps "+(in-last)+" of its flight at "+t);
                    if(t<at){assertTrue(speed>=lastSpeed-1e-3f,"fist "+p+" slows before it lands at "+t);fastest=Math.max(fastest,speed);fastestAt=t;}
                    lastSpeed=speed;
                }
                float sz=DiamondFlurry.grown(b,p,t),sh=DiamondFlurry.shows(b,p,t);
                if(!Float.isNaN(size)){assertTrue(Math.abs(sz-size)<.05f,"fist "+p+" grows "+(sz-size)+" in a step");assertTrue(Math.abs(sh-shows)<.05f,"fist "+p+" fades "+(sh-shows)+" in a step");}
                size=sz;shows=sh;last=in;
            }
            assertTrue(at-fastestAt<2*step,"fist "+p+" fastest at "+fastestAt+", not as it lands at "+at);
            assertEquals(1,DiamondFlurry.reach(b,p,at),1e-3,"fist "+p+" on them as it lands");
            assertTrue(Float.isNaN(DiamondFlurry.reach(b,p,at+hold+DiamondFlurry.BACK+1e-3f)),"fist "+p+" still seen after it is gone");
        }
    }
    /**
     * Seen from its own eyes: every fist leaves from in front of the lens, toward the frame's edge the way round it comes
     * from, lands on them, and close to the lens is no bigger on the frame than MOST of it (its forearm's armour, shot out of
     * the screen, was a slab across the frame).
     */
    @Test void noFistIsBiggerOnTheFrameThanItsShare(){
        for(long start:new long[]{1000,30307}){
            var b=scene(start==1000?0:-70,start);
            double aspect=16/9.0;
            for(float t=DiamondBeatdown.POV_FROM;t<DiamondBeatdown.POV_TO;t+=FRAME){
                DiamondBeatdownTest.clock(t);
                var shot=DiamondBeatdown.at(b,t);Body v=DiamondBeatdown.victim(b,t,false);
                Vec3d eye=shot.eye(),z=shot.look().subtract(eye).normalize();double tan=Math.tan(Math.toRadians(shot.fov())/2);
                var fists=DiamondFlurry.fists(b,t,v,eye,shot.look(),shot.fov(),aspect);
                assertFalse(fists.isEmpty()&&t>DiamondFlurry.FROM+.05f&&t<DiamondFlurry.TO-.05f,"no fist at "+t);
                for(var f:fists){
                    assertTrue(f.from().subtract(eye).dotProduct(z)>.2,"fist "+f.k()+" leaves from behind the lens");
                    assertTrue(f.to().distanceTo(DiamondFlurry.hit(b,v,f.k()))<1e-9,"fist "+f.k()+" not onto them");
                    for(float in=Math.max(0,f.in()-.32f);in<=f.in()+1e-6f;in+=.04f){
                        double depth=f.at(in).subtract(eye).dotProduct(z);
                        assertTrue(depth>.15,"fist "+f.k()+" behind the lens");
                        float size=DiamondFlurry.capped(f.size(),depth,tan,f.k()>=DiamondFlurry.LAST?DiamondFlurry.MOST_LAST:DiamondFlurry.MOST);
                        assertTrue(size*DiamondFlurry.ARM/(depth*tan)<=(f.k()>=DiamondFlurry.LAST?DiamondFlurry.MOST_LAST:DiamondFlurry.MOST)+1e-6,"fist "+f.k()+" over its share of the frame");
                    }
                }
            }
        }
        // far off it is its own size
        assertEquals(DiamondFlurry.SIZE,DiamondFlurry.capped(DiamondFlurry.SIZE,3,Math.tan(Math.toRadians(35))),1e-6);
    }
    /**
     * (2.181.0) Its last blow from its own eyes: out of the bottom of the frame as it is loaded, onto their face at FINAL,
     * quicker and quicker (fastest as it lands), held through the hit-stop, bigger than the flurry's; not one of its blows.
     */
    @Test void itsLastBlowComesOutOfTheBottomOfTheFrameOntoTheirFace(){
        var b=scene(30,1000);double aspect=16/9.0;int L=DiamondFlurry.LAST;
        assertEquals(DiamondBeatdown.FINAL,DiamondFlurry.lands(b,L),1e-6);
        assertTrue(Float.isNaN(DiamondFlurry.reach(b,L,DiamondBeatdown.LOADED-.01f)),"seen before it is loaded");
        assertEquals(1,DiamondFlurry.reach(b,L,DiamondBeatdown.FINAL),1e-4);
        float before=0,step=1/960f;
        for(float t=DiamondBeatdown.LOADED+step;t<DiamondBeatdown.FINAL;t+=step){
            float speed=DiamondFlurry.reach(b,L,t)-DiamondFlurry.reach(b,L,t-step);
            assertTrue(speed>=before-1e-5f,"it slows before it lands at "+t);before=speed;
        }
        assertTrue(DiamondFlurry.reach(b,L,DiamondBeatdown.FINAL+DiamondBeatdown.FINAL_STOP*.5f)>=1,"held through its hit-stop");
        DiamondBeatdownTest.clock(DiamondBeatdown.LOADED+.05f);
        float t=DiamondBeatdown.LOADED+.05f;var shot=DiamondBeatdown.at(b,t);Body v=DiamondBeatdown.victim(b,t,false);
        var fists=DiamondFlurry.fists(b,t,v,shot.eye(),shot.look(),shot.fov(),aspect);
        var last=fists.stream().filter(f->f.k()==L).findFirst().orElseThrow();
        Vec3d z=shot.look().subtract(shot.eye()).normalize(),x=z.crossProduct(new Vec3d(0,1,0)).normalize(),y=x.crossProduct(z);
        Vec3d off=last.from().subtract(shot.eye());
        assertTrue(off.dotProduct(y)<0&&Math.abs(off.dotProduct(x))<Math.abs(off.dotProduct(y)),"it leaves from the bottom of the frame");
        assertTrue(last.size()>DiamondFlurry.SIZE,"no bigger than the flurry's");
        Vec3d face=DiamondBeatdown.point(b,v,-.25,1.62);
        assertTrue(last.to().distanceTo(face)<.05,"not onto their face");
        for(var w:DiamondFlurry.blows(b,DiamondBeatdown.FINAL+.01f,6))assertNotEquals(L,w.k(),"one of its blows");
    }
    /**
     * (2.181.0) Each fist's arm comes in from out past where it was shot (on along its line toward the lens: the clip's
     * arms from the frame's edges), never nearer the lens than FLURRY_ARM_NEAR; out past the frame's edge for most.
     */
    @Test void eachArmComesInFromPastTheFrameEdgeNeverAtTheLens(){
        int fists=0,off=0;
        for(long start:new long[]{1000,30307}){
            var b=scene(start==1000?0:-70,start);
            double aspect=16/9.0;
            for(float t=DiamondBeatdown.POV_FROM;t<DiamondBeatdown.POV_TO;t+=FRAME*3){
                DiamondBeatdownTest.clock(t);
                var shot=DiamondBeatdown.at(b,t);Body v=DiamondBeatdown.victim(b,t,false);
                Vec3d eye=shot.eye(),z=shot.look().subtract(eye).normalize(),x=z.crossProduct(new Vec3d(0,1,0)).normalize(),y=x.crossProduct(z);
                double tan=Math.tan(Math.toRadians(shot.fov())/2);
                for(var f:DiamondFlurry.fists(b,t,v,eye,shot.look(),shot.fov(),aspect)){
                    Vec3d tail=DiamondBeatdownFx.armTail(eye,f),from=f.from(),back=from.subtract(f.to());
                    assertTrue(tail.distanceTo(eye)>=DiamondBeatdownFx.FLURRY_ARM_NEAR-1e-6||tail.equals(from),"arm "+f.k()+" at the lens");
                    Vec3d d=tail.subtract(from);
                    assertTrue(d.dotProduct(back)>=-1e-9&&d.crossProduct(back).length()<1e-6*(1+back.length()),"arm "+f.k()+" off its line");
                    assertTrue(d.length()<=DiamondBeatdownFx.FLURRY_ARM_BACK*back.length()+1e-9,"arm "+f.k()+" too long");
                    // further out on the frame than where it was shot (it comes in from the edge)
                    Vec3d a=tail.subtract(eye),o=from.subtract(eye);
                    double ad=a.dotProduct(z),od=o.dotProduct(z);
                    double ar=Math.max(Math.abs(a.dotProduct(x))/(ad*tan*aspect),Math.abs(a.dotProduct(y))/(ad*tan));
                    double or=Math.max(Math.abs(o.dotProduct(x))/(od*tan*aspect),Math.abs(o.dotProduct(y))/(od*tan));
                    fists++;
                    if(ad<=1e-6||ar>1)off++;
                    else assertTrue(ar>=or-1e-6,"arm "+f.k()+" comes in from inside the frame");
                }
            }
        }
        assertTrue(fists>200,"too few fists seen: "+fists);
        assertTrue(off>fists*.7,"most arms from past the frame's edge: "+off+" of "+fists);
    }
    /** Its blows are the fists landed, latest first. */
    @Test void itsBlowsAreTheFistsLandedLatestFirst(){
        var b=scene(0,1000);
        float t=DiamondFlurry.lands(b,30)+.001f;
        var blows=DiamondFlurry.blows(b,t,4);
        assertEquals(4,blows.size());
        for(int i=0;i<4;i++){
            assertEquals(30-i,blows.get(i).k());
            assertEquals(DiamondFlurry.lands(b,30-i),blows.get(i).at(),1e-6);
            assertEquals(DiamondFlurry.heavy(b,30-i),blows.get(i).heavy());
        }
        assertTrue(DiamondFlurry.blows(b,DiamondFlurry.FROM-.2f,4).isEmpty());
    }

    // ───────────────────────────── its painted backdrop ─────────────────────────────

    /**
     * (2.181.0, with the clip: "그냥 컷씬 전체를 이거랑 똑같이") Painted from its lunge (the clip's second shot) until the
     * burst over everything is whole, not before nor after; none without a cutscene, none past its end when cut short.
     * (2.185.0, the user: "처음 노려볼때는 실제 배경으로 해") Its glare is in the world itself.
     */
    @Test void itsBackdropIsPaintedFromItsLungeUntilTheBurst(){
        var b=scene(0,1000);
        float from=DiamondBeatdown.LUNGE,to=DiamondBeatdown.HAND_FROM;
        assertEquals(DiamondBeatdown.FINAL+.2f,to,1e-6);
        for(float t=DiamondBeatdown.SURGE;t<from;t+=FRAME)assertFalse(DiamondBeatdown.painted(b,t),"its glare painted at "+t);
        assertFalse(DiamondBeatdown.painted(b,from-.01f));
        assertTrue(DiamondBeatdown.painted(b,from));
        assertTrue(DiamondBeatdown.painted(b,DiamondBeatdown.POV_FROM+1));
        assertTrue(DiamondBeatdown.painted(b,DiamondBeatdown.FINAL));
        assertFalse(DiamondBeatdown.painted(b,to));
        assertFalse(DiamondBeatdown.painted(b,DiamondBeatdown.CLOSED));
        b.ended=3f;b.cut=true;
        assertTrue(DiamondBeatdown.painted(b,2.9f));
        assertFalse(DiamondBeatdown.painted(b,3.1f));
        var none=DiamondBeatdownTest.punch(0,1000,2.7f);
        assertFalse(DiamondBeatdown.painted(none,2f));
    }
    /** Its backdrops' light swells with the blows (the great one and the last most), never past full, quiet as it glares. */
    @Test void itsBackdropSwellsWithTheBlows(){
        var b=scene(0,1000);
        float last=Float.NaN;
        for(float t=DiamondBeatdown.SURGE;t<DiamondBeatdown.HAND_FROM;t+=FRAME){
            float w=DiamondStage.swell(b,t);
            assertTrue(w>=0&&w<=1,"its swell "+w+" at "+t);
            // (not across a cut: the backdrop is another)
            boolean cut=false;for(float c:DiamondBeatdown.CUTS)if(t-FRAME<c&&t>=c)cut=true;
            if(!Float.isNaN(last)&&!cut)assertTrue(last-w<.2f,"its swell drops "+(last-w)+" in a frame at "+t);
            last=w;
        }
        assertTrue(DiamondStage.swell(b,DiamondBeatdown.FIRST+.02f)>.8f,"the great blow");
        assertTrue(DiamondStage.swell(b,DiamondBeatdown.FINAL+.02f)>.8f,"the last blow");
        assertTrue(DiamondStage.swell(b,DiamondBeatdown.SURGE+.05f)<.05f,"quiet as it surges in");
        assertEquals(.62f,DiamondStage.centre(DiamondBeatdown.SURGE+.1f)[1],1e-6);
        assertEquals(.5f,DiamondStage.centre(DiamondBeatdown.POV_FROM+.1f)[1],1e-6);
        // the clip's shots, each its own backdrop
        assertEquals(1,DiamondStage.mode(DiamondBeatdown.SURGE+.1f));
        assertEquals(2,DiamondStage.mode(DiamondBeatdown.LUNGE+.1f));
        assertEquals(3,DiamondStage.mode(DiamondBeatdown.FACE2+.1f));
        assertEquals(4,DiamondStage.mode(DiamondBeatdown.POV_FROM+.1f));
        assertEquals(0,DiamondStage.light(DiamondBeatdown.POV_FROM+.1f),1e-6);
        assertTrue(DiamondStage.light(DiamondBeatdown.FINAL-.2f)>.9f,"the yellow light filled in by its last blow");
    }
    /**
     * (2.185.0) From its own eyes the rock is only behind them, not the whole frame: in the middle of the screen when it is
     * straight ahead, narrower than the frame, bigger the nearer it is; broken more and more as its fists land, whole
     * before the rush and wholly broken by its last blow.
     */
    @Test void fromItsOwnEyesTheRockIsOnlyBehindThem(){
        var look=new Vec3d(0,0,1);
        float[] ahead=DiamondStage.rock(new Vec3d(0,0,1.7),look,67);
        assertEquals(0,ahead[0],1e-6);assertEquals(0,ahead[1],1e-6);
        double aspect=16/9.;
        assertTrue(ahead[2]<aspect*.75,"the rock "+ahead[2]+" wide, of the frame's "+aspect);
        assertTrue(ahead[3]>.3&&ahead[3]<1.2,"the rock "+ahead[3]+" high");
        float[] near=DiamondStage.rock(new Vec3d(0,0,1.2),look,67);
        assertTrue(near[2]>ahead[2]&&near[3]>ahead[3],"bigger nearer");
        float[] up=DiamondStage.rock(new Vec3d(.3,.2,1.7),look,67);
        assertTrue(up[1]>0,"higher on the screen when higher");
        assertTrue(up[0]<0,"to the left on the screen when east of a look south");
        var b=scene(0,1000);
        assertEquals(0,DiamondStage.broken(b,DiamondBeatdown.FACE4),1e-6);
        float last=-1;
        for(float t=DiamondBeatdown.POV_FROM;t<DiamondBeatdown.FINAL;t+=FRAME){
            float k=DiamondStage.broken(b,t);
            assertTrue(k>=last&&k>=0&&k<=1,"broken "+k+" at "+t);last=k;
        }
        assertEquals(1,DiamondStage.broken(b,DiamondBeatdown.FINAL-.01f),1e-6);
    }
    /** Its ability's yellow light wraps the rock toward its last blow, from the clip's 5.0 s (the user: "노란빛 이펙트가 바위에 둘러지는거야"). */
    @Test void itsAbilitysLightWrapsTheRockTowardItsLastBlow(){
        for(float t=DiamondBeatdown.POV_FROM;t<5.8f;t+=FRAME)assertEquals(0,DiamondStage.light(t),1e-6,"none yet at "+t);
        float last=0;
        for(float t=5.8f;t<DiamondBeatdown.FINAL;t+=FRAME){
            float k=DiamondStage.light(t);
            assertTrue(k>=last&&k<=1,"wrapping at "+t);last=k;
        }
        assertEquals(1,DiamondStage.light(DiamondBeatdown.FINAL-.01f),1e-6,"wrapped round it as its last blow comes");
    }
    /** The rock breaks under each of its blows (the user: "러시를 날릴때 바위도 격하게 부숴지면 좋을 거 같아"): the latest fist and heavy one, fresh all through the rush. */
    @Test void theRockKnowsEachBlowItBreaksUnder(){
        var b=scene(0,1000);
        for(float t:new float[]{0,DiamondBeatdown.POV_FROM-.01f,DiamondBeatdown.FINAL+.5f}){
            float[] h=DiamondStage.hits(b,t);
            if(!DiamondBeatdown.pov(b,t))assertArrayEquals(new float[]{99,99,0,0},h,"no blows outside its own eyes at "+t);
        }
        float first=DiamondFlurry.lands(b,0);int heavies=0;float lastHeavy=-1;
        for(float t=first+FRAME;t<DiamondFlurry.lands(b,DiamondFlurry.COUNT-1);t+=FRAME){
            if(!DiamondBeatdown.pov(b,t))continue;
            float[] h=DiamondStage.hits(b,t);
            assertTrue(h[0]>=0&&h[0]<.1f,"a fist only just landed at "+t+": "+h[0]);
            assertEquals(DiamondFlurry.landed(b,t)-1,h[2],0,"the latest fist at "+t);
            if(h[1]<99){
                assertTrue(h[1]>=h[0],"its heavy one no later than its latest fist at "+t);
                assertTrue(h[3]>=0&&h[3]<DiamondFlurry.COUNT,"a heavy fist of the rush at "+t);
                if(h[3]!=lastHeavy){heavies++;lastHeavy=h[3];}
            }
        }
        assertTrue(heavies>=5,"heavy blows break it again and again: "+heavies);
    }
}
