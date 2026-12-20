package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.stand.StandBeatdown.Body;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Stone Free's beatdown's rush seen from right in front of their face (2.213.0, user requests: "불 이펙트는 넣지말고 저것도
 * 크레이지 다이아몬드처럼 1인칭으로 때리게 만들자", "그대신 타격감 더 좋게", "그 전부 1인칭으로 만들지말고 영상처럼
 * 만들어", "너가 본대로 만드는데 너 저렇게 만들 수 있어? 타격감 좋게? 구도도 좋게?"): only the clip's shot of their face,
 * its face filling the tipped frame; a flurry of its fists nearly sixty a second out of every edge of the frame, each
 * landing on their face on the side it comes from, flying onto it quicker and quicker, none bigger on the frame than its
 * share, its blue arm behind it out past the frame's edge; the last the heaviest and biggest, from the left a little low;
 * the camera kicked by each and harder by a heavy one, their head snapped by each; the backdrop the clip's red stripes,
 * lit by the blows.
 */
class StoneFlurryTest {
    static final float FRAME=1/60f;
    static final double ASPECT=16/9.0;
    static StoneBeatdown.Beat scene(float yaw,long start){return StoneBeatdownTest.scene(yaw,start,6);}
    static float clock(float t){return StoneBeatdownTest.clock(t);}
    /** The shot's unturned frame: its eye, its right, its up, the way it looks. */
    record View(Vec3d eye,Vec3d x,Vec3d y,Vec3d z,double tan,double roll){
        static View of(StoneBeatdown.Beat b,float t){
            var s=StoneBeatdown.at(b,t);
            Vec3d z=s.look().subtract(s.eye()).normalize(),x=z.crossProduct(new Vec3d(0,1,0)).normalize(),y=x.crossProduct(z);
            return new View(s.eye(),x,y,z,Math.tan(Math.toRadians(s.fov())/2),Math.toRadians(StoneBeatdown.tilt(b,t)));
        }
        double[] on(Vec3d p){return StoneFlurry.onFrame(p,eye,x,y,z,tan,ASPECT,roll);}
    }

    // ───────────────────────────── the shot ─────────────────────────────

    /**
     * Only the clip's shot of their face is from in front of it (⑤′), not the rush before nor the side shot after; their
     * face in the middle of the frame, near the lens and pressed in on through it; the frame tipped through it, and only
     * through it.
     */
    @Test void onlyTheFaceShotIsFromRightInFrontOfTheirFace(){
        for(long start:new long[]{1000,1290,30307}){
            var b=scene(start==1000?0:start==1290?137:-70,start);
            assertFalse(StoneBeatdown.pov(b,StoneBeatdown.POV_FROM-.01f),"the rush's first shot from in front of their face");
            assertFalse(StoneBeatdown.pov(b,StoneBeatdown.POV_TO),"the side shot from in front of their face");
            assertEquals(StoneBeatdown.RUSH2,StoneBeatdown.POV_FROM,1e-6);assertEquals(StoneBeatdown.SIDE_FROM,StoneBeatdown.POV_TO,1e-6);
            assertEquals(0,StoneBeatdown.tilt(b,StoneBeatdown.POV_FROM-.01f),1e-6);assertEquals(0,StoneBeatdown.tilt(b,StoneBeatdown.POV_TO),1e-6);
            double near=Double.MAX_VALUE,far=0;
            for(float t=StoneBeatdown.POV_FROM;t<StoneBeatdown.POV_TO;t+=FRAME){
                clock(t);
                assertTrue(StoneBeatdown.pov(b,t),"not from in front of their face at "+t);
                assertTrue(Math.abs(StoneBeatdown.tilt(b,t))>=8,"the frame not tipped at "+t);
                var view=View.of(b,t);Body v=StoneBeatdown.victim(b,t,false);float facing=StoneBeatdown.facing(b,t);
                Vec3d face=StoneBeatdown.onBody(v,facing,0,StoneFlurry.FACE,0);
                // on its user's side of them, looking at them
                assertTrue(face.subtract(view.eye()).dotProduct(b.f)>.5,"not in front of their face at "+t);
                double[] on=view.on(face);
                assertTrue(Math.abs(on[0])<.15&&Math.abs(on[1])<.15,"their face off the middle of the frame at "+t+": "+on[0]+", "+on[1]);
                double d=view.eye().distanceTo(face);near=Math.min(near,d);far=Math.max(far,d);
                // their face fills the frame: its half-width (a quarter of a block) a good part of the frame's half-height
                assertTrue(.25/(d*view.tan())>.3,"their face small on the frame at "+t);
            }
            assertTrue(far-near>.1,"it does not press in on their face");
            assertTrue(near>.6,"the lens in their face");
        }
    }

    // ───────────────────────────── its fists ─────────────────────────────

    /** Nearly sixty a second all through it, from just after the cut to just before the cut away, the last right on TO; some heavy, not most. */
    @Test void itsFistsComeNearlySixtyASecondThroughTheShot(){
        for(long start:new long[]{1000,1290,30307}){
            var b=scene(start==1000?0:start==1290?137:-70,start);
            float last=Float.NEGATIVE_INFINITY;
            for(int p=0;p<StoneFlurry.COUNT;p++){
                float at=StoneFlurry.lands(b,p);
                assertTrue(at>last,"fist "+p+" lands before the one before it");
                assertTrue(at>StoneBeatdown.POV_FROM+.02f&&at<StoneBeatdown.POV_TO,"fist "+p+" lands at "+at+", out of the face shot");
                last=at;
            }
            assertEquals(StoneFlurry.TO,StoneFlurry.lands(b,StoneFlurry.BUTTON),1e-6);
            assertTrue(StoneFlurry.TO+StoneFlurry.BUTTON_HOLD>=StoneBeatdown.POV_TO-1e-4f,"the last not held on them until the cut");
            float span=StoneFlurry.lands(b,StoneFlurry.COUNT-1)-StoneFlurry.lands(b,0);
            assertEquals(1/StoneFlurry.STEP,(StoneFlurry.COUNT-1)/span,4,"fists a second");
            for(int p=0;p<StoneFlurry.COUNT;p+=5){
                float at=StoneFlurry.lands(b,p);
                assertEquals(p+1,StoneFlurry.landed(b,at+1e-4f));
                assertEquals(p,StoneFlurry.landed(b,at-1e-4f));
            }
            int heavy=0,lastHeavy=-9;for(int p=0;p<StoneFlurry.COUNT;p++)if(StoneFlurry.heavy(b,p)){heavy++;assertTrue(p-lastHeavy>3,"heavy fists "+lastHeavy+" and "+p+" close together");lastHeavy=p;}
            assertTrue(heavy>=3&&heavy<StoneFlurry.COUNT/4,heavy+" heavy of "+StoneFlurry.COUNT);
            assertTrue(StoneFlurry.heavy(b,StoneFlurry.BUTTON),"the last not a heavy one");
            for(int p=0;p<4;p++)assertFalse(StoneFlurry.heavy(b,p),"one of the first few heavy");
        }
    }
    /** From all round the frame: every eighth of it, each far round from the last; the last from the left, a little low. */
    @Test void theyComeFromAllRoundTheFrame(){
        var b=scene(0,1000);
        int[] sectors=new int[8];double lastA=Double.NaN;
        for(int p=0;p<StoneFlurry.BUTTON;p++){
            double a=StoneFlurry.angle(b,p);
            sectors[(int)Math.floor(MathHelper.wrapDegrees(Math.toDegrees(a))/45+4)&7]++;
            if(!Double.isNaN(lastA)){
                double apart=Math.abs(MathHelper.wrapDegrees(Math.toDegrees(a-lastA)));
                assertTrue(apart>90,"fist "+p+" comes only "+apart+" degrees round from the last");
            }
            lastA=a;
            assertEquals(Math.cos(a)>=0?1:-1,StoneFlurry.side(b,p),"fist "+p+"'s side");
        }
        for(int k=0;k<8;k++)assertTrue(sectors[k]>=2,"only "+sectors[k]+" of "+StoneFlurry.BUTTON+" from eighth "+k);
        double a=StoneFlurry.angle(b,StoneFlurry.BUTTON);
        assertTrue(Math.cos(a)<-.9&&Math.sin(a)<0,"the last not from the left, a little low");
        assertEquals(-1,StoneFlurry.side(b,StoneFlurry.BUTTON));
    }
    /** Each lands on their face (on the side it comes from: from above on their brow, from below on their jaw; never from above onto their jaw); the last on its middle. */
    @Test void eachLandsOnTheirFace(){
        for(long start:new long[]{1000,1290,30307}){
            var b=scene(0,start);
            Body v=StoneBeatdown.victim(b,4.5f,false);float facing=StoneBeatdown.facing(b,4.5f);
            Vec3d face=StoneBeatdown.onBody(v,facing,0,StoneFlurry.FACE,0);
            int jaw=0;
            for(int p=0;p<StoneFlurry.COUNT;p++){
                double[] s=StoneFlurry.spot(b,p);
                assertTrue(Math.abs(s[0])<=StoneFlurry.ACROSS+1e-9,"fist "+p+" beside their face: "+s[0]);
                assertTrue(s[1]>=StoneFlurry.JAW-.02-1e-9&&s[1]<=StoneFlurry.FACE+.2+1e-9,"fist "+p+" off their face: "+s[1]+" up");
                Vec3d hit=StoneFlurry.hit(b,v,facing,p);
                assertTrue(Math.abs(hit.subtract(face).dotProduct(b.r)-s[0])<.06,"fist "+p+" across the wrong way");
                assertTrue(hit.subtract(face).dotProduct(b.f)<-.15,"fist "+p+" not on the front of their face");
                double a=StoneFlurry.angle(b,p);
                if(p<StoneFlurry.BUTTON){
                    if(Math.sin(a)>.5)assertTrue(s[1]>=StoneFlurry.FACE-1e-6,"fist "+p+" from above lands low: "+s[1]);
                    if(Math.sin(a)<-.5&&s[1]>StoneFlurry.FACE+1e-6)fail("fist "+p+" from below lands high: "+s[1]);
                    if(Math.cos(a)>.5&&s[0]<-1e-6||Math.cos(a)<-.5&&s[0]>1e-6)fail("fist "+p+" lands on the other side from where it comes");
                }
                if(s[1]<StoneFlurry.JAW+.06)jaw++;
                float h=StoneFlurry.high(b,p);
                assertTrue(h>=-1&&h<=1);
            }
            assertTrue(jaw>=1,"none on their jaw");
            double[] last=StoneFlurry.spot(b,StoneFlurry.BUTTON);
            assertTrue(Math.abs(last[0])<.05&&Math.abs(last[1]-StoneFlurry.FACE)<.05,"the last not on the middle of their face");
        }
    }
    /** Each flies onto them quicker and quicker (fastest as it lands), drives a little in and holds (a heavy one longer), then is drawn back as it fades: never a jump. */
    @Test void eachFliesSmoothlyFastestAsItLands(){
        var b=scene(0,1000);
        for(int p=0;p<StoneFlurry.COUNT;p++){
            float at=StoneFlurry.lands(b,p),hold=StoneFlurry.hold(b,p),th=StoneFlurry.thrust(p);
            if(StoneFlurry.heavy(b,p))assertTrue(hold>StoneFlurry.HOLD,"heavy fist "+p+" not held longer");
            float step=1/960f,last=Float.NaN,lastSpeed=0,fastestAt=Float.NaN,size=Float.NaN,shows=Float.NaN;
            for(float t=at-th;t<at+hold+StoneFlurry.BACK;t+=step){
                float in=StoneFlurry.reach(b,p,t);
                assertFalse(Float.isNaN(in),"fist "+p+" not seen at "+t);
                if(!Float.isNaN(last)){
                    float speed=(in-last)/step;
                    assertTrue(Math.abs(in-last)<.06f,"fist "+p+" jumps "+(in-last)+" of its flight at "+t);
                    if(t<at){assertTrue(speed>=lastSpeed-1e-3f,"fist "+p+" slows before it lands at "+t);fastestAt=t;}
                    lastSpeed=speed;
                }
                float sz=StoneFlurry.grown(b,p,t)/(p>=StoneFlurry.BUTTON?StoneFlurry.BUTTON_SIZE:1),sh=StoneFlurry.shows(b,p,t);
                if(!Float.isNaN(size)){assertTrue(Math.abs(sz-size)<.05f,"fist "+p+" grows "+(sz-size)+" in a step");assertTrue(Math.abs(sh-shows)<.05f,"fist "+p+" fades "+(sh-shows)+" in a step");}
                size=sz;shows=sh;last=in;
            }
            assertTrue(at-fastestAt<2*step,"fist "+p+" fastest at "+fastestAt+", not as it lands at "+at);
            assertEquals(1,StoneFlurry.reach(b,p,at),1e-3,"fist "+p+" on them as it lands");
            assertTrue(Float.isNaN(StoneFlurry.reach(b,p,at+hold+StoneFlurry.BACK+1e-3f)),"fist "+p+" still seen after it is gone");
        }
        assertTrue(StoneFlurry.grown(b,StoneFlurry.BUTTON,StoneFlurry.TO)>1.3f,"the last no bigger than the rest");
    }
    /**
     * Seen from in front of their face: every fist leaves from in front of the lens near the frame's edge the way round it
     * comes from (on the tipped frame), lands on them, and close to the lens is no bigger on the frame than its share.
     */
    @Test void eachLeavesFromTheFramesEdgeNoBiggerThanItsShare(){
        int seen=0;
        for(long start:new long[]{1000,30307}){
            var b=scene(start==1000?0:-70,start);
            for(float t=StoneBeatdown.POV_FROM;t<StoneBeatdown.POV_TO;t+=FRAME){
                clock(t);
                var view=View.of(b,t);var shot=StoneBeatdown.at(b,t);Body v=StoneBeatdown.victim(b,t,false);float facing=StoneBeatdown.facing(b,t);
                var fists=StoneFlurry.fists(b,t,v,facing,shot.eye(),shot.look(),shot.fov(),ASPECT,view.roll());
                assertFalse(fists.isEmpty()&&t>StoneFlurry.FROM+.02f&&t<StoneFlurry.TO+.05f,"no fist at "+t);
                for(var f:fists){
                    seen++;
                    double[] on=view.on(f.from());
                    double r=Math.hypot(on[0],on[1]),a=Math.atan2(on[1],on[0]);
                    assertTrue(r>.7&&r<1.1,"fist "+f.k()+" leaves from "+r+" out on the frame");
                    double off=Math.abs(MathHelper.wrapDegrees(Math.toDegrees(a-StoneFlurry.angle(b,f.k()))));
                    assertTrue(off<1,"fist "+f.k()+" leaves "+off+" degrees round from where it comes");
                    assertTrue(f.to().distanceTo(StoneFlurry.hit(b,v,facing,f.k()))<1e-9,"fist "+f.k()+" not onto their face");
                    for(float in=Math.max(0,f.in()-.32f);in<=f.in()+1e-6f;in+=.04f){
                        double depth=f.at(in).subtract(view.eye()).dotProduct(view.z());
                        assertTrue(depth>.15,"fist "+f.k()+" behind the lens");
                        float size=StoneFlurry.capped(f,depth,view.tan());
                        double most=f.k()>=StoneFlurry.BUTTON?StoneFlurry.MOST_BUTTON:StoneFlurry.MOST;
                        assertTrue(size*StoneFlurry.ARM/(depth*view.tan())<=most+1e-6,"fist "+f.k()+" over its share of the frame");
                        assertTrue(size<=f.size()+1e-6);
                    }
                }
            }
        }
        assertTrue(seen>300,"too few fists seen: "+seen);
        assertEquals(StoneFlurry.SIZE,StoneFlurry.capped(StoneFlurry.SIZE,3,Math.tan(Math.toRadians(30)),StoneFlurry.MOST),1e-6,"far off its own size");
    }
    /** Each fist's arm comes in from out past where it was shot (on along its line toward the lens), never nearer the lens than ARM_NEAR; out past the frame's edge for most. */
    @Test void eachArmComesInFromPastTheFrameEdgeNeverAtTheLens(){
        int fists=0,off=0;
        for(long start:new long[]{1000,30307}){
            var b=scene(start==1000?0:-70,start);
            for(float t=StoneBeatdown.POV_FROM;t<StoneBeatdown.POV_TO;t+=FRAME*2){
                clock(t);
                var view=View.of(b,t);var shot=StoneBeatdown.at(b,t);Body v=StoneBeatdown.victim(b,t,false);float facing=StoneBeatdown.facing(b,t);
                for(var f:StoneFlurry.fists(b,t,v,facing,shot.eye(),shot.look(),shot.fov(),ASPECT,view.roll())){
                    Vec3d tail=StoneBeatdownFx.armTail(view.eye(),f),from=f.from(),back=from.subtract(f.to());
                    assertTrue(tail.distanceTo(view.eye())>=StoneBeatdownFx.ARM_NEAR-1e-6||tail.equals(from),"arm "+f.k()+" at the lens");
                    Vec3d d=tail.subtract(from);
                    assertTrue(d.dotProduct(back)>=-1e-9&&d.crossProduct(back).length()<1e-6*(1+back.length()),"arm "+f.k()+" off its line");
                    assertTrue(d.length()<=StoneBeatdownFx.ARM_BACK*back.length()+1e-9,"arm "+f.k()+" too long");
                    double[] a=view.on(tail),o=view.on(from);
                    double ar=Math.max(Math.abs(a[0]),Math.abs(a[1])),or=Math.max(Math.abs(o[0]),Math.abs(o[1]));
                    fists++;
                    if(Double.isNaN(ar)||ar>1)off++;
                    else assertTrue(ar>=or-1e-6,"arm "+f.k()+" comes in from inside the frame");
                }
            }
        }
        assertTrue(fists>150,"too few fists seen: "+fists);
        assertTrue(off>fists*.7,"most arms from past the frame's edge: "+off+" of "+fists);
    }
    /** Its blows are the fists landed, latest first. */
    @Test void itsBlowsAreTheFistsLandedLatestFirst(){
        var b=scene(0,1000);
        float t=StoneFlurry.lands(b,20)+.001f;
        var blows=StoneFlurry.blows(b,t,4);
        assertEquals(4,blows.size());
        for(int i=0;i<4;i++){
            assertEquals(20-i,blows.get(i).k());
            assertEquals(StoneFlurry.lands(b,20-i),blows.get(i).at(),1e-6);
            assertEquals(StoneFlurry.heavy(b,20-i),blows.get(i).heavy());
            assertEquals(StoneFlurry.side(b,20-i),blows.get(i).side());
        }
        assertTrue(StoneFlurry.blows(b,StoneFlurry.FROM-.2f,4).isEmpty());
    }

    // ───────────────────────────── how hard they hit ─────────────────────────────

    /**
     * The camera kicked by each fist, a heavy one harder and held through its hit-stop, the last hardest; never far; each
     * kick coming in over a frame or two, not in one (its lens: the kicks summed, not shaken).
     */
    @Test void eachFistKicksTheCameraAHeavyOneHarder(){
        for(long start:new long[]{1000,1290,30307}){
        var b=scene(0,start);
        double lastL=Double.NaN;
        for(float t=StoneBeatdown.POV_FROM+FRAME;t<StoneBeatdown.POV_TO;t+=FRAME/4){
            var j=StoneBeatdown.jolt(b,t);
            assertTrue(Math.abs(j.right())<.2&&Math.abs(j.up())<.2&&j.lens()<12&&j.lens()>=0,"jolt "+j+" at "+t);
            if(!Double.isNaN(lastL))assertTrue(Math.abs(j.lens()-lastL)<1.2,"the lens jumps "+(j.lens()-lastL)+" in a quarter frame at "+t);
            lastL=j.lens();
        }
        // the plain fists keep it shaking all through (too quick to kick it one by one: sixty a second); a heavy one kicks
        // it hard as it lands (from just before it to just after)
        for(float t=StoneFlurry.FROM+.06f;t<StoneFlurry.TO;t+=FRAME)assertTrue(StoneBeatdown.jolt(b,t).lens()>1.5,"it stops shaking at "+t);
        float heavy=0;int heavies=0;
        for(int p=4;p<StoneFlurry.BUTTON;p++)if(StoneFlurry.heavy(b,p)){
            float at=StoneFlurry.lands(b,p),k=(float)(StoneBeatdown.jolt(b,at+.02f).lens()-StoneBeatdown.jolt(b,at-.012f).lens());
            assertTrue(k>1.2f,"heavy fist "+p+" does not kick it: "+k);
            heavy+=k;heavies++;
        }
        assertTrue(heavies>0&&heavy/heavies>2,"the heavy ones do not kick it: "+heavy/heavies);
        float button=(float)StoneBeatdown.jolt(b,StoneFlurry.TO+.02f).lens();
        float heavyLens=0;for(int p=4;p<StoneFlurry.BUTTON;p++)if(StoneFlurry.heavy(b,p))heavyLens=Math.max(heavyLens,(float)StoneBeatdown.jolt(b,StoneFlurry.lands(b,p)+.02f).lens());
        assertTrue(button>=.95f*heavyLens,"the last no harder than a heavy one: "+button+" against "+heavyLens);
        // held through its hit-stop
        float h=(float)StoneBeatdown.jolt(b,StoneFlurry.TO+StoneFlurry.BUTTON_HOLD*.8f).lens();
        assertTrue(h>button*.6f,"the last not held: "+h+" of "+button);
        }
    }
    /** The fists felt: every one landed or about to land whose kick is not yet nothing, latest first; none comes in nor drops out with a jump. */
    @Test void theFistsFeltAreAllThatAreStillFelt(){
        var b=scene(0,1000);
        for(float t=StoneBeatdown.POV_FROM;t<StoneBeatdown.POV_TO;t+=FRAME/3){
            var felt=StoneFlurry.felt(b,t);
            for(int i=1;i<felt.size();i++)assertEquals(felt.get(i-1).k()-1,felt.get(i).k(),"not latest first at "+t);
            for(int p=0;p<StoneFlurry.COUNT;p++){
                final int q=p;boolean in=felt.stream().anyMatch(w->w.k()==q);
                float at=StoneFlurry.lands(b,p),hold=StoneFlurry.hold(b,p);
                float left=Math.max(Math.abs(StoneFlurry.snap(t,at,.09f,hold)),StoneBeatdown.kick(StoneBeatdown.held(t,at,hold),at,.1f));
                if(!in)assertTrue(left<.02f,"fist "+p+" not felt at "+t+" with "+left+" of its kick left");
            }
        }
    }
    /**
     * (2.213.0, "타격감 좋게") Every fist snaps them about (in over a frame or two as it lands, a heavy one harder and held,
     * the last hardest) without bending them ever further one way: their face stays where the shot has it.
     */
    @Test void theirSnapsJerkThemAboutWithoutBendingThemOneWay(){
        for(long start:new long[]{1000,1290,30307}){
            var b=scene(0,start);
            StoneBeatdown.Snap last=null;double sum=0,lo=0,hi=0;int n=0;
            for(float t=StoneBeatdown.POV_FROM;t<StoneBeatdown.POV_TO;t+=FRAME/4){
                var s=StoneBeatdown.povSnap(b,t);
                if(last!=null){
                    assertTrue(Math.abs(s.lean()-last.lean())<11&&Math.abs(s.spin()-last.spin())<11&&Math.abs(s.roll()-last.roll())<7,"they jump at "+t+": "+last+" to "+s);
                    assertTrue(Math.abs(s.fw()-last.fw())<.04&&Math.abs(s.up()-last.up())<.02,"they jump at "+t);
                }
                // (through its middle: not its first fists nor its last, theirs still to come back)
                if(t>=StoneFlurry.FROM+.1f&&t<StoneFlurry.TO-.12f){sum+=s.lean();n++;lo=Math.min(lo,s.lean());hi=Math.max(hi,s.lean());}
                last=s;
            }
            double mean=sum/n;
            // (snapped back, not leaned back ever further: before every fist settled back, it was some twenty degrees)
            assertTrue(Math.abs(mean)<9,"bent "+mean+" degrees back through it on the whole");
            assertTrue(hi-lo>15,"hardly snapped: "+lo+" to "+hi);
            // the plain ones (sixty a second, too quick to tell one from the next) keep them jerking about frame after
            // frame; a heavy one snaps them back as it lands (from just before it to just after, on the whole: the
            // others' snaps go on meanwhile), the last hardest
            double moved=0;int frames=0;
            for(float t=StoneFlurry.FROM+.05f;t<StoneFlurry.TO;t+=FRAME){
                var a=StoneBeatdown.povSnap(b,t-FRAME);var c=StoneBeatdown.povSnap(b,t);
                moved+=Math.abs(c.lean()-a.lean())+Math.abs(c.spin()-a.spin());frames++;
            }
            assertTrue(moved/frames>2,"hardly jerked about: "+moved/frames+" degrees a frame");
            float heavy=0;int heavies=0;
            for(int p=4;p<StoneFlurry.BUTTON;p++)if(StoneFlurry.heavy(b,p)){
                float at=StoneFlurry.lands(b,p);
                heavy+=StoneBeatdown.povSnap(b,at+.015f).lean()-StoneBeatdown.povSnap(b,at-.011f).lean();heavies++;
            }
            heavy/=heavies;
            assertTrue(heavy>6,"a heavy one does not snap them back: "+heavy);
            float button=StoneBeatdown.povSnap(b,StoneFlurry.TO+.015f).lean()-StoneBeatdown.povSnap(b,StoneFlurry.TO-.011f).lean();
            assertTrue(button>=heavy,"the last not the hardest: "+button+" against "+heavy);
        }
    }
    /** Their backdrop lights up with the blows (a heavy one more, the last most), never past full; it is the red stripes through the face shot. */
    @Test void theBackdropIsTheRedStripesLitByTheBlows(){
        var b=scene(0,1000);
        for(float t=StoneBeatdown.POV_FROM;t<StoneBeatdown.POV_TO;t+=FRAME){
            assertTrue(StoneBeatdown.painted(b,t),"not painted at "+t);
            assertEquals(3,StoneBeatdown.painting(b,t),"not the red stripes at "+t);
            float w=StoneStage.swell(b,t);
            assertTrue(w>=0&&w<=1,"its swell "+w+" at "+t);
            assertTrue(Math.abs(w-StoneStage.swell(b,t-FRAME/4))<.35f,"its light jumps at "+t);
        }
        assertEquals(1,StoneBeatdown.painting(b,StoneBeatdown.POV_TO));
        assertFalse(StoneBeatdown.painted(b,StoneBeatdown.POV_FROM-.01f),"the rush's first shot painted");
        assertTrue(StoneStage.swell(b,StoneFlurry.TO+.02f)>.8f,"the last blow");
        int p=4;while(!StoneFlurry.heavy(b,p))p++;
        float heavyAt=StoneFlurry.lands(b,p);
        assertTrue(StoneStage.swell(b,heavyAt+.02f)>.5f,"a heavy blow");
        assertTrue(StoneStage.swell(b,heavyAt+.02f)>StoneStage.swell(b,heavyAt-.006f)+.2f,"a heavy blow does not light it");
    }
}
