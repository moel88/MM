package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import dev.sangwoo.celestialfall.stand.KingCrimsonStance;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Function;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.client.stand.CrimsonCounter.*;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.CHOPPED;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.CHOPS;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.COUNTER_CHOP;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.SEES;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.WATCHES;
import static org.junit.jupiter.api.Assertions.*;

/**
 * King Crimson's T as it is drawn (2.242.0, the counter foreseen: the user's "2번으로 가자", "바닥에 엎어져 1초 기절", "둘 다"): the time of
 * the blow goes over two screens; (2.243.0: "뒤로 이동하고 좀 나중에 내려찍자 저거 화면이 가려서 잘 안보임") once that is all gone its arm is seen going up
 * over whoever struck, and its hand comes down on the nape of their neck, on the server's word; they are thrown on their face
 * and are up as they can do something again; and nothing of it jumps at 60 fps but time.
 */
class CrimsonCounterTest {
    private static final float FRAME=1/60f;
    private static Counter counter(){return new Counter(0,0,StandRush.ticks,9);}
    /** One that caught a blow {@code caught} seconds in; time jumped, and its hand came down, so long after that (NaN: not). */
    private static Counter counter(float caught,float jumped,float struck){var c=counter();c.caughtAt=caught;c.jumpAt=caught+jumped;c.struckAt=c.jumpAt+struck;return c;}

    @Test void itsTimesAreTheServers(){
        assertEquals(.6f,WINDOW,1e-6);assertEquals(KingCrimsonRules.COUNTER_JUMP/20f,JUMPS,0);
        assertEquals((KingCrimsonRules.COUNTER_CHOP-KingCrimsonRules.COUNTER_JUMP)/20f,CHOPS,0);
        // its fist is at its brow well within the time it foresees, and waits there past any word's delay
        assertTrue(SEES<WINDOW/3&&WATCHES>WINDOW+.4f);
        // back at its user's shoulder soon after they are free to have it do something else
        assertTrue(BACK_FROM>CrimsonMoves.CLOVEN+.1f&&BACK<CHOPS+KingCrimsonRules.COUNTER_FREE/20f+.3f&&BACK<=CHOPPED);
        // they lie there most of the second they can do nothing, and are up as it is over
        assertTrue(FALL<.28f&&STOPS<FALL*.4f&&RISES>DOWN*.6f&&Math.abs(UP-DOWN)<.06f);
        assertEquals(KingCrimsonRules.COUNTER_FAIL/20f,FAILING,0);
    }
    /** (2.243.0: "저거 화면이 가려서 잘 안보임") The painting is torn open and all gone before its arm is up: it is seen going up over them, waiting there, and coming down. */
    @Test void thePaintingIsGoneLongBeforeItsHandComesDown(){
        assertTrue(CrimsonEraseHud.SHUT-CrimsonEraseHud.TIMES[CrimsonEraseHud.HALF]<=JUMPS-.02f,"closed before time can jump");
        float open=0;while(CrimsonEraseHud.caught(JUMPS+open,open,Float.NaN)!=null)open+=.001f;
        assertTrue(open<CHOPS-.35f,"gone "+open+" s after the jump, its hand down after "+CHOPS);
        assertTrue(open<CrimsonMoves.RAISED-.12f&&CrimsonMoves.RAISED<CHOPS-CrimsonMoves.STRIKES-.1f,"up at "+CrimsonMoves.RAISED);
        // half of the way its fist goes up is seen, and it stands up there for a moment before it falls
        var c=counter(.3f,JUMPS,Float.NaN);float gone=c.jumpAt+open;
        assertTrue(over(into(c,gone))<.7f,"it is up "+over(into(c,gone))+" of the way as the painting goes");
        float up=0;for(float t=gone;t<c.jumpAt+CHOPS;t+=FRAME)if(over(into(c,t))>.9f)up+=FRAME;
        assertTrue(up>.14f,"seen up over them for "+up+" s");
        assertTrue(TIME_FROM>0,"its sound begins with the blow caught");
    }
    /** What is left of the time that is gone gathers in its raised hand until it falls, and not after. */
    @Test void itGathersUntilItFalls(){
        var c=counter(.3f,JUMPS,CHOPS);float last=0;assertEquals(0,gathers(c,c.jumpAt-.01f),0);assertEquals(0,gathers(c,c.jumpAt+.1f),0);
        for(float t=c.jumpAt;t<c.struckAt;t+=FRAME){float g=gathers(c,t);assertTrue(g>=last-1e-6&&g-last<.12f&&g<=1,"at "+t+": "+g);last=g;}
        assertEquals(1,last,1e-3);assertEquals(0,gathers(c,c.struckAt),0);
    }

    // ───────────────────────────── the stand ─────────────────────────────

    @Test void itsHandIsOnTheNapeOfTheirNeckWhoeverTheyAre(){
        float[] fist=CrimsonMoves.knuckles(KingCrimsonStance.CHOP),lands=CrimsonMoves.swung(COUNTER_CHOP,CHOPS+.012f,false,false);
        for(float[] body:new float[][]{{1.8f,.6f},{1.95f,.6f},{1.62f,.6f},{2.9f,.6f},{2.7f,1.4f},{1.4f,.9f}}){
            float[] at=feet(CHOPS,body[0],body[1]);
            assertEquals(-body[1]*BEHIND,at[0]+fist[0],1e-5,"as far behind the middle of them");assertEquals(0,at[1]+fist[1],1e-5,"on their back's middle");
            if(at[2]>.021f)assertEquals(body[0]*NAPE,at[2]+fist[2],1e-5,"on the nape of a neck "+body[0]+" tall");
            else assertTrue(at[2]+fist[2]<body[0]*1.05,"on its back at the least: "+(at[2]+fist[2])+" of "+body[0]);
            double off=Math.hypot(Math.hypot(at[0]+lands[0]+body[1]*BEHIND,at[1]+lands[1]),Math.max(0,at[2]+lands[2]-Math.max(body[0]*NAPE,.02f+fist[2])));
            assertTrue(off<.2,"and that is where it truly comes down: "+off+" off");
            assertTrue(at[0]<-.7,"it stands behind them: "+at[0]);
            for(float u=0;u<CHOPPED;u+=.02f)assertTrue(feet(u,body[0],body[1])[2]>=.02f,"never in the ground");
        }
        // a player's own: it floats a little over the ground, as it does beside its user
        assertTrue(feet(CHOPS,1.8f,.6f)[2]>.3f&&feet(CHOPS,1.8f,.6f)[2]<1);
        // it comes from high over their head: (2.243.0) it has risen with its arm, and is down with its hand
        float[] up=CrimsonMoves.swung(COUNTER_CHOP,CHOPS-CrimsonMoves.STRIKES,false,false);float from=feet(CHOPS-CrimsonMoves.STRIKES,1.8f,.6f)[2]+up[2];
        assertTrue(from>1.8f+.8f,"from over their head: "+from);
        assertEquals(0,over(0),0);assertEquals(1,over(CrimsonMoves.RAISED),1e-6);assertEquals(0,over(CHOPS),0,"down as it lands");
        float last=over(0);for(float u=0;u<CHOPPED;u+=FRAME){float now=over(u);assertTrue(Math.abs(now-last)<.3f,"at "+u);last=now;}
    }
    /** However late the server's word that its hand is down: it waits just over them and is down within a moment of it. */
    @Test void itsHandLandsWithTheServersWord(){
        for(float struck:new float[]{CHOPS-.1f,CHOPS-.05f,CHOPS,CHOPS+.05f,CHOPS+.2f,CHOPS+.5f}){
            var c=counter(.3f,JUMPS,struck);float last=0;boolean landed=false;
            for(float t=c.jumpAt;t<c.struckAt+1;t+=FRAME){
                float u=into(c,t);
                assertTrue(u>=last-1e-5,"back at "+t);
                if(t<c.struckAt)assertTrue(u<CHOPS,"not down before it is said: "+u+" at "+t);
                if(t>c.struckAt+CATCHES)assertTrue(u>=CHOPS+CATCHES-1e-4);
                if(u>=CHOPS&&!landed){landed=true;assertTrue(t-c.struckAt<=CATCHES+FRAME,"down "+(t-c.struckAt)+" s after it was said");}
                last=u;
            }
            assertTrue(landed);
        }
        // as it should be, it is all but there as the word comes: nothing of the way is seen to be made up
        var c=counter(.3f,JUMPS,CHOPS);assertTrue(CHOPS-into(c,c.struckAt-.001f)<.06f);
    }
    @Test void itIsBehindThemAsTimeJumpsAndGoesBackWithoutAJump(){
        var c=counter(.3f,JUMPS,CHOPS);
        assertEquals(1,engage(c,c.jumpAt),0);assertEquals(1,has(c,c.jumpAt),0);assertEquals(1,has(c,c.jumpAt-.001f),0,"its fist at its brow until then");
        float engage=1,has=1;
        for(float t=c.jumpAt;t<c.jumpAt+2;t+=FRAME){
            float e=engage(c,t),h=has(c,t);
            assertTrue(Math.abs(e-engage)<.16f&&Math.abs(h-has)<.2f,"at "+t);assertTrue(e<=engage+1e-6&&h<=has+1e-6);
            engage=e;has=h;
        }
        assertEquals(0,engage,0);assertEquals(0,has,0);
        // let be on its way down (another King Crimson's clone; whoever struck gone): home from there
        var let=counter(.3f,JUMPS,Float.NaN);let.overAt=let.jumpAt+.6f;engage=has=1;float into=0;
        for(float t=let.jumpAt;t<let.jumpAt+2;t+=FRAME){
            float e=engage(let,t),h=has(let,t),u=into(let,t);
            assertTrue(Math.abs(e-engage)<.16f&&Math.abs(h-has)<.2f,"let be, at "+t);assertTrue(u>=into-1e-6&&u<CHOPS);
            engage=e;has=h;into=u;
        }
        assertEquals(0,engage,0);assertEquals(0,has,0);
    }
    @Test void failedItFallsApartWhereItIs(){
        var c=counter();c.overAt=WINDOW;c.failed=true;float has=0,glow=0;
        for(float t=0;t<1.5f;t+=FRAME){float h=has(c,t);assertTrue(Math.abs(h-has)<.23f,"at "+t);has=h;}
        assertEquals(0,has,0);assertEquals(1,has(c,WINDOW),0);assertTrue(has(c,WINDOW+FALLS)==0);
        for(float t=0;t<1.2f;t+=FRAME){float b=burns(c,t);assertTrue(b>=0&&b<=1&&Math.abs(b-glow)<.36f,"its brow burns "+b+" at "+t);glow=b;}
        assertEquals(0,glow,0,"and it burns no more");assertTrue(burns(c,.3f)>.55f);
    }

    // ───────────────────────────── whoever it strikes, and its user ─────────────────────────────

    @Test void theyAreThrownOnTheirFaceAndLieThere(){
        assertEquals(0,falls(0),0);assertEquals(1,falls(FALL),1e-6);assertEquals(0,falls(UP),0);assertEquals(0,falls(-1),0);assertEquals(0,falls(9),0);
        float last=0;
        for(float v=0;v<=UP;v+=FRAME){
            float f=falls(v);assertTrue(f>=0&&f<=1&&Math.abs(f-last)<.2f,"at "+v+": "+last+" to "+f);
            // (2.243.0) all of it stops for a moment as its hand lands
            if(v<=STOPS)assertTrue(f<=.0501f,"stopped at "+v+": "+f);
            if(v>FALL&&v<RISES)assertTrue(f>.9f,"lying at "+v+": "+f);
            last=f;
        }
        assertEquals(90,flat(.6f,1.8f),1e-4,"flat");assertEquals(90,flat(.6f,1.95f),1e-4);
        assertTrue(flat(1.4f,1.4f)<40&&flat(.9f,1.4f)>SAGS,"a beast only goes down at its front");
    }
    private static void smooth(String what,Function<Float,MotionPose> pose,float from,float to,double turns){
        MotionPose last=null;
        for(float t=from;t<=to;t+=FRAME){
            var p=pose.apply(t);
            if(last!=null){
                for(int i=0;i<6;i++)for(int k=0;k<3;k++)assertTrue(Math.abs(p.joint[i][k]-last.joint[i][k])<turns,what+": joint "+i+" turns "+(p.joint[i][k]-last.joint[i][k])+" at "+t);
                for(int i=0;i<2;i++)assertTrue(Math.abs(p.elbow[i]-last.elbow[i])<turns&&Math.abs(p.knee[i]-last.knee[i])<turns,what+" at "+t);
                assertTrue(Math.abs(p.bob-last.bob)<1.2&&Math.abs(p.lean-last.lean)<1.2,what+" at "+t);
            }
            last=p;
        }
    }
    @Test void nobodysLimbsJump(){
        var idle=new MotionPose();
        // (thrown down, their limbs fly: a third of a turn over a tenth of a second)
        smooth("thrown down",v->fallen(v,idle),0,FALL+.12f,60);smooth("lying",v->fallen(v,idle),FALL+.14f,UP+.2f,28);
        var c=counter(.3f,JUMPS,CHOPS);c.overAt=c.struckAt+.2f;
        smooth("foreseeing",t->user(c,t,t,idle),0,c.jumpAt-FRAME,15);
        // (a strike: the arm that comes down goes two thirds of a half turn in five frames)
        smooth("bringing it down",t->user(c,t,t,idle),c.jumpAt,c.jumpAt+1.4f,45);
        assertEquals(0,user(c,c.jumpAt+1.4f,0,idle).joint[MotionPose.RIGHT_ARM][0],1e-6,"at rest again");
        // (2.243.0) held, they come round to what is behind them, to the side its user is on; struck out of that
        for(float side:new float[]{1,-1}){
            smooth("turning",u->turning(u,side,idle),0,CHOPS,14);
            var round=turning(CHOPS,side,idle);assertTrue(round.joint[MotionPose.HEAD][1]*side<-30&&Math.abs(round.joint[MotionPose.HEAD][1]+round.joint[MotionPose.BODY][1])<80,"their head round to it: "+round.joint[MotionPose.HEAD][1]);
            assertEquals(0,turning(.2f,side,idle).joint[MotionPose.HEAD][1],1e-6,"not before the painting goes");
        }
        var f=counter();f.overAt=WINDOW;f.failed=true;smooth("failed",t->user(f,t,t,idle),0,1.4f,15);
        assertEquals(0,user(f,1.4f,0,idle).joint[MotionPose.HEAD][0],1e-6);
        // lying their arms are by their body, not in the ground or up in the air
        var lies=sprawled(0);for(int arm:new int[]{MotionPose.RIGHT_ARM,MotionPose.LEFT_ARM}){double a=Math.toRadians(lies.joint[arm][0]);assertTrue(Math.abs(Math.sin(a))<.3,"arm "+arm);}
    }
    /** While it foresees both have an arm raised to what comes, and their eyes are free. */
    @Test void itsUserHoldsOneHandOut(){
        var p=seer(0);assertTrue(p.joint[MotionPose.RIGHT_ARM][0]<-20&&p.joint[MotionPose.RIGHT_ARM][0]>-60);assertTrue(p.joint[MotionPose.HEAD][0]>5);
        assertTrue(lifted().joint[MotionPose.RIGHT_ARM][0]<-140&&brought().joint[MotionPose.RIGHT_ARM][0]>-70);
    }

    // ───────────────────────────── its light ─────────────────────────────

    /** The square on the ground closes in as the time for it runs out: whoever sees it sees how long it has yet. */
    @Test void theSquareClosesInAsItsTimeRunsOut(){
        assertEquals(CrimsonCounterFx.WIDE,CrimsonCounterFx.half(CrimsonCounterFx.OPENS),1e-6);assertEquals(CrimsonCounterFx.NARROW,CrimsonCounterFx.half(WINDOW),1e-6);
        double last=0;float was=0;
        for(float t=0;t<=WINDOW+.1f;t+=FRAME){
            double h=CrimsonCounterFx.half(t);
            if(was>=CrimsonCounterFx.OPENS)assertTrue(h<=last&&last-h<.04,"evenly: "+last+" to "+h+" at "+t);
            last=h;was=t;
        }
        assertEquals(0,CrimsonCounterFx.turned(WINDOW),1e-9,"it lies as the blocks lie");
        // never so small that their feet are out of it
        assertTrue(CrimsonCounterFx.NARROW>.45);
    }
    @Test void itBurnsOnTheirBrow(){
        Vec3d at=CrimsonCounterFx.brow(Vec3d.ZERO,0,0);assertEquals(1.71,at.y,.03);assertTrue(at.z>.25&&at.z<.4&&Math.abs(at.x)<1e-6,"before their brow: "+at);
        Vec3d bowed=CrimsonCounterFx.brow(Vec3d.ZERO,0,30);assertTrue(bowed.y<at.y&&bowed.z>at.z,"it goes down with their head");
        // it is there at once: a third of a second is all it takes H's
        assertTrue(CrimsonBrow.OUT/COMES<.15f);
    }

    // ───────────────────────────── where it is wired in ─────────────────────────────

    private static String read(String f)throws Exception{return Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/"+f));}
    // ───────────────────────────── the camera of whoever struck ─────────────────────────────

    /** On the screen (16:9, 70 degrees high) of a camera at {@code cam} looking {@code yaw} and {@code pitch}: how far right and up a point is (its edges 1), how far off (blocks). */
    private static double[] seen(Vec3d cam,float yaw,float pitch,Vec3d at){
        Vec3d l=Vec3d.fromPolar(pitch,yaw),f=Vec3d.fromPolar(0,yaw),r=new Vec3d(-f.z,0,f.x),u=r.crossProduct(l),d=at.subtract(cam);
        double far=d.dotProduct(l),half=far*Math.tan(Math.toRadians(35));return new double[]{d.dotProduct(r)/(half*16/9),d.dotProduct(u)/half,far};
    }
    /**
     * Filmed from straight behind them, whoever struck saw the backs of King Crimson and its user and nothing of themselves.
     * From the first of the places beside them they are not hidden by either, King Crimson and what comes down on them is
     * seen, and so is where they are thrown on their face; a stand of their own is beyond all of it.
     */
    @Test void whoeverStruckSeesItFromBesideThem(){
        for(double[] place:new double[][]{{KingCrimsonRules.BEHIND,KingCrimsonRules.BESIDE},{1.6,.85},{2.4,.6}})for(int left:new int[]{1,-1})for(float yaw:new float[]{0,70,-160})for(boolean stand:new boolean[]{false,true}){
            var c=counter(.2f,JUMPS,CHOPS);c.yaw=yaw;c.spot=new Vec3d(40,3,-7);
            Vec3d f=Vec3d.fromPolar(0,yaw),r=new Vec3d(-f.z,0,f.x),up=new Vec3d(0,1,0);c.to=c.spot.subtract(f.multiply(place[0])).subtract(r.multiply(left*place[1]));
            float side=sideOf(c,stand),way=yaw+ASIDE[0]*side;assertEquals(stand?1:left,side,0);
            String how=place[0]+" behind, "+(left>0?"left":"right")+", a stand out: "+stand+": ";
            double[] at=aside(yaw,way);var s=new dev.sangwoo.celestialfall.combat.OrbitCameraState();s.yaw=way;s.pitch=ASIDE_DOWN;var o=s.offset(at[1],at[0]);
            Vec3d cam=c.spot.add(0,1.62-ASIDE_LOW,0).add(o.x(),o.y(),o.z());
            float[] k=feet(CHOPS,1.8f,.6f);Vec3d its=c.spot.add(f.multiply(k[0])).add(r.multiply(k[1]));
            double[] them=seen(cam,way,ASIDE_DOWN,c.spot.add(up.multiply(1.4))),king=seen(cam,way,ASIDE_DOWN,its.add(up.multiply(1.6))),head=seen(cam,way,ASIDE_DOWN,its.add(up.multiply(2.45))),
                user=seen(cam,way,ASIDE_DOWN,c.to.add(up.multiply(1.4))),down=seen(cam,way,ASIDE_DOWN,c.spot.add(f.multiply(1.75)).add(up.multiply(.2))),neck=seen(cam,way,ASIDE_DOWN,nape(c));
            for(double[] each:new double[][]{them,king,head,user,down,neck})assertTrue(Math.abs(each[0])<.8&&Math.abs(each[1])<.85,how+"on the screen: "+each[0]+", "+each[1]);
            assertTrue(cam.subtract(c.spot).dotProduct(f)>1.2,"it is before them");
            // (a body a quarter of a block to either side of its middle)
            double wide=.25/(them[2]*Math.tan(Math.toRadians(35))*16/9);
            assertTrue(Math.abs(them[0]-king[0])>1.1*wide&&them[2]<king[2],how+"it stands behind them, not hidden: "+(them[0]-king[0])/wide);
            assertTrue(Math.abs(them[0]-user[0])>2*wide,how+"nor are they by its user");
            assertTrue(Math.signum(down[0]-them[0])==Math.signum(them[0]-king[0]),how+"thrown away from it across the screen");
            if(stand){
                Vec3d theirs=c.spot.add(r.multiply(StandPresence.RIGHT)).subtract(f.multiply(StandPresence.BACK));double[] own=seen(cam,way,ASIDE_DOWN,theirs.add(up.multiply(1.5)));
                assertTrue(own[2]>them[2]+.4&&own[2]>king[2]+.2,how+"their own stand is beyond them and it: "+own[2]+" to "+them[2]+", "+king[2]);
            }
        }
    }
    /** It is there at once as time jumps, under the painting; stays while they are struck and lie there; and is behind them again, no jump in it, as they are up. */
    @Test void thatCameraIsBehindThemAgainAsTheyAreUp(){
        var c=counter(.2f,JUMPS,CHOPS);assertEquals(0,beside(c,c.jumpAt+.1f),0,"no camera of the local player's: none is turned");
        c.asideTurn=116;assertEquals(0,beside(c,c.jumpAt-1e-3f),0);assertEquals(1,beside(c,c.jumpAt),0);assertEquals(1,beside(c,c.struckAt+FALL+.2f),0,"they are seen lying there");
        assertTrue(c.jumpAt-c.caughtAt+1e-4>CrimsonEraseHud.SHUT-CrimsonEraseHud.TIMES[CrimsonEraseHud.HALF],"the painting is closed as it goes there");
        float last=1;for(float t=c.jumpAt;t<c.struckAt+UP+1;t+=FRAME){float now=beside(c,t);assertTrue(now<=last+1e-6&&last-now<.05f,"by "+(last-now)+" at "+(t-c.struckAt));last=now;}
        assertEquals(0,beside(c,c.struckAt+UP+.01f),1e-3,"theirs again as they can do something again");
        // its hand let be on its way down: it goes back at once
        var let=counter(.2f,JUMPS,Float.NaN);let.asideTurn=-116;let.overAt=let.jumpAt+.1f;assertEquals(1,beside(let,let.overAt),1e-5);assertEquals(0,beside(let,let.overAt+ASIDE_BACK+.01f),1e-5);
    }

    // ───────────────────────────── (2.243.0) its hand cleaves: "손으로 가르는 느낌을 더 살려주고 이 이펙트를 올려줘" ─────────────────────────────

    /** Its stand drawn where it stands behind one whose feet are at {@code spot}, facing south (+z), {@code t} seconds on its clock. */
    private static void stands(Counter c,float t){
        float[] f=feet(into(c,t),c.height,c.width);drawn(c,0,c.spot.add(-f[1],f[2],f[0]),0,1);
    }
    /** {ahead of whoever it strikes, to their right, up from their feet}. */
    private static double[] from(Counter c,Vec3d p){return new double[]{p.z-c.spot.z,-(p.x-c.spot.x),p.y-c.spot.y};}
    /** The way of the edge on its hand: from behind and over them, through their neck, never the ground; and it is never more than its own length from the knuckles. */
    @Test void theEdgeOnItsHandGoesThroughTheirNeck(){
        var c=counter(.3f,JUMPS,CHOPS);c.spot=new Vec3d(3,64,-2);
        StandRush.ticks=0;float t=c.struckAt+CATCHES+.004f;stands(c,t);
        var way=swing(c,t);assertNotNull(way);assertSame(c.swing,way);assertEquals(3,way.length);
        double[] a=from(c,way[1][0]),b=from(c,way[1][way[1].length-1]);
        assertTrue(a[0]<-1.6&&a[2]>c.height+1,"it comes from behind and over them: "+a[0]+", "+a[2]);
        assertTrue(b[0]>.1&&b[0]<.9&&b[2]>.6*c.height*.6&&b[2]<c.height,"and is out before them: "+b[0]+", "+b[2]);
        double least=9;for(int i=0;i<way[1].length;i++){
            assertEquals(EDGE,way[1][i].distanceTo(way[0][i]),1e-3);assertEquals(CUTS,way[2][i].distanceTo(way[0][i]),1e-3);assertEquals(EDGE-CUTS,way[2][i].distanceTo(way[1][i]),1e-3,"on the edge");
            // (their neck: over the middle of them)
            for(int k=0;k<=8;k++){double[] p=from(c,way[0][i].lerp(way[1][i],k/8.));least=Math.min(least,Math.hypot(Math.hypot(p[0],p[1]),p[2]-c.height*NAPE));}
        }
        assertTrue(least<.16,"it passes "+least+" from their neck");
    }
    /** The cut is one line that only grows: the way of the edge, down through the middle of their head and their neck, then on through them to the ground, there at once. */
    @Test void theCutGoesOnDownToTheGroundInOneLine(){
        var c=counter(.3f,JUMPS,CHOPS);c.spot=new Vec3d(3,64,-2);
        StandRush.ticks=0;stands(c,c.struckAt+CATCHES+.004f);var way=swing(c,c.struckAt+CATCHES+.004f)[2];
        Vec3d foot=new Vec3d(3,64,-2+CUT_AHEAD);var all=down(way,foot,0);
        int on=all.length-9;assertTrue(on>way.length*3/4&&on<=way.length,"all of its way but where it has come to rest: "+on);
        for(int i=0;i<on;i++)assertEquals(way[i],all[i]);assertEquals(0,all[all.length-1].distanceTo(foot),1e-6);
        // no corner in it, and no way back up
        for(int i=on-2;i<all.length-2;i++){
            Vec3d d=all[i+1].subtract(all[i]).normalize(),e=all[i+2].subtract(all[i+1]).normalize();
            assertTrue(d.dotProduct(e)>.9,"a corner at "+i+": "+d.dotProduct(e));assertTrue(all[i+2].y<all[i+1].y,"down at "+i);
        }
        // evenly cut into parts, from any place to any other
        var part=part(all,.4,1,28);assertEquals(28,part.length);assertEquals(0,part[27].distanceTo(foot),1e-6);double each=part[1].distanceTo(part[0]);
        for(int i=1;i<28;i++)assertEquals(each,part[i].distanceTo(part[i-1]),each*.2);
        assertEquals(length(all)*.6,length(part),length(all)*.02);
        // through them: from the crown of their head on it is nowhere outside their body, but by their feet
        for(Vec3d p:part(all,0,1,240)){double[] at=from(c,p);if(at[2]<c.height&&at[2]>.3)assertTrue(Math.abs(at[0])<c.width/2+.02&&Math.abs(at[1])<.2,"at "+at[2]+" up it is "+at[0]+" ahead, "+at[1]+" aside");}
    }
    /** All of it stops on the line, hair thin; then it stands open at once, and is closed again before they begin to get up; it never jumps at 60 fps. */
    @Test void theCutIsALineUntilAllOfItGoesOnAgain(){
        for(float v=-.1f;v<=STOPS;v+=.004f)assertEquals(CrimsonCounterFx.LINE,CrimsonCounterFx.open(v),1e-9);
        assertEquals(CrimsonCounterFx.OPEN,CrimsonCounterFx.open(CrimsonCounterFx.OPENED),1e-3);assertTrue(CrimsonCounterFx.OPEN>CrimsonCounterFx.LINE*3.5&&CrimsonCounterFx.OPEN<.14,"a cut, not a gap");
        assertEquals(0,CrimsonCounterFx.open(CrimsonCounterFx.CLOSED),1e-9);assertTrue(CrimsonCounterFx.CLOSED<RISES);
        double most=0;for(float v=0;v<.6f;v+=FRAME)most=Math.max(most,Math.abs(CrimsonCounterFx.open(v+FRAME)-CrimsonCounterFx.open(v)));
        assertTrue(most<CrimsonCounterFx.OPEN*.72,"by "+most+" in a frame");
        // all of the way its hand came while all of it stops; open, from over their head on, widest at their neck; shut, drawn in to there from both ends
        double middle=CrimsonCounterFx.middle();float open=CrimsonCounterFx.OPENED+.02f;
        assertEquals(0,CrimsonCounterFx.tail(STOPS-.02f),0);assertEquals(1,CrimsonCounterFx.head(STOPS),0);
        assertEquals(CrimsonCounterFx.TAIL,CrimsonCounterFx.tail(open),1e-6);assertEquals(1,CrimsonCounterFx.head(open),0);
        double before=1;for(float v=0;v<=CrimsonCounterFx.CLOSED;v+=FRAME){double long_=CrimsonCounterFx.head(v)-CrimsonCounterFx.tail(v);assertTrue(long_>0&&long_<=before+1e-9&&before-long_<.4,"at "+v+": "+before+" to "+long_);before=long_;}
        assertTrue(CrimsonCounterFx.tail(CrimsonCounterFx.CLOSED)<middle&&CrimsonCounterFx.head(CrimsonCounterFx.CLOSED)>middle&&before<.1,"it ends where it was widest: "+before);
        var c=counter(.3f,JUMPS,CHOPS);c.spot=new Vec3d(3,64,-2);StandRush.ticks=0;stands(c,c.struckAt+CATCHES+.004f);
        Vec3d on=part(down(swing(c,c.struckAt+CATCHES+.004f)[2],new Vec3d(3,64,-2+CUT_AHEAD),0),middle,1,2)[0];
        assertEquals(c.height*NAPE,on.y-64,.12,"and that is their neck");
    }
    /** (2.243.0: "손으로 가르는 느낌을 더 살려주고") Its hand does not stay on their neck: all of it stops there for a moment, then it goes on through them, down and ahead along the cut, all but to the ground, and never into it. */
    @Test void itsHandGoesOnThroughThem(){
        for(float[] body:new float[][]{{1.8f,.6f},{1.95f,.6f},{1.62f,.6f}}){
            double[] neck=null,last=null;double most=0;
            for(float u=CHOPS+.012f;u<BACK_FROM;u+=FRAME/2){
                float[] at=feet(u,body[0],body[1]),f=CrimsonMoves.swung(COUNTER_CHOP,u,false,false);double[] now={at[0]+f[0],at[1]+f[1],at[2]+f[2]};
                if(neck==null)neck=now;
                if(u<CrimsonMoves.CLEAVES)assertTrue(Math.abs(now[2]-neck[2])<.16&&Math.abs(now[0]-neck[0])<.12,"still at "+u+": "+now[0]+", "+now[2]);
                assertTrue(now[2]>.2,"over the ground at "+u+": "+now[2]);
                if(last!=null)most=Math.max(most,Math.hypot(now[0]-last[0],now[2]-last[2])*2);
                last=now;
            }
            assertTrue(last[0]>.1&&last[0]<.5&&last[2]<.7,"down before them: "+last[0]+", "+last[2]);
            assertTrue(neck[2]-last[2]>.75,"all the way down: "+neck[2]+" to "+last[2]);
            assertTrue(most>.2&&most<.75,"fast, and no jump: "+most+" blocks in a frame");
        }
        assertEquals(0,through(CHOPS),0);assertEquals(0,through(CHOPS+STOPS),0,"not while all of it stops");assertEquals(1,through(CrimsonMoves.CLOVEN),1e-6);assertTrue(CrimsonMoves.CLOVEN-CHOPS<FALL,"through before they are down");
    }
    /** (2.243.0) The impact frame is there as its hand lands, all the while all of it stops, and until the figures in it have slipped; everyone by it is black in it as long as it is whole, and no one else's skill has such a frame. */
    @Test void everyoneByItIsBlackWhileAllOfItStops()throws Exception{
        for(float v=.008f;v<=STOPS+.04f;v+=.004f)assertEquals(1,CrimsonCounterFx.flash(v),1e-6,"at "+v);
        assertEquals(0,CrimsonCounterFx.flash(-.02f),0);assertEquals(0,CrimsonCounterFx.flash(STOPS+.08f),0);
        assertTrue(CrimsonCounterFx.slips(STOPS+.04f)>.9,"they have slipped in it");
        assertEquals(1,CrimsonCounterFx.near(CrimsonCounterFx.BLACK),0);assertEquals(0,CrimsonCounterFx.near(CrimsonCounterFx.SEEN),0);
        // what is darker than its look asks is black in it: a body all of whose colour is gone is, one in the night is not
        assertTrue(CrimsonCounterFx.CLEAVES.dark()>.02f&&CrimsonCounterFx.CLEAVES.dark()<.06f);
        assertEquals(1,CrimsonCounterFx.left(0),0);assertEquals(0,CrimsonCounterFx.left(.5f),0);assertEquals(0,CrimsonCounterFx.left(1),0);
        int day=net.minecraft.client.render.LightmapTextureManager.pack(3,15);
        assertEquals(day,CrimsonCounterFx.dimmed(0,day));assertEquals(0,CrimsonCounterFx.dimmed(1,day));
        // one line and nothing beside it while all of it stops: neither the pieces of time in the air nor the light of its edge
        assertEquals(0,CrimsonCounterFx.alone(-.01f),0);assertEquals(1,CrimsonCounterFx.alone(.05f),0);assertEquals(1,CrimsonCounterFx.alone(STOPS+.03f),0);assertEquals(0,CrimsonCounterFx.alone(STOPS+.08f),0);
        for(var other:new dev.sangwoo.celestialfall.client.vfx.FxFrame.ImpactLook[]{dev.sangwoo.celestialfall.client.vfx.FxFrame.VIOLET,CrimsonPunchFx.LOOK})assertEquals(0,other.dark(),0);
        String shader=Files.readString(Path.of("src/main/resources/assets/celestialfall/shaders/fx/composite.frag"));
        assertTrue(shader.contains("uniform float ImpactDark;")&&shader.contains(":1.0-smoothstep(.26,.34,lit)")&&shader.contains(":texCoord;"),"the others' frames are as they were");
        String bodies=read("mixin/client/XCharaSpaceMixin.java");assertTrue(bodies.contains("CrimsonCounter.light(")&&bodies.contains("CrimsonCounter.body("));
        assertTrue(read("client/stand/StandAuraLayer.java").contains("CrimsonCounter.auras(bearers"),"no aura about them");
        assertTrue(read("mixin/client/PlayerEntityRendererMixin.java").contains("CrimsonCounter.nameless("),"no name over them");
    }
    /** (2.243.0) What a body is black with: every corner's colour gone, however it is written, but what shines of itself; no glint. */
    @Test void aBodyIsBlackCornerByCorner(){
        var got=new java.util.ArrayList<String>();
        var to=new net.minecraft.client.render.VertexConsumer(){
            @Override public net.minecraft.client.render.VertexConsumer vertex(double x,double y,double z){got.add("at");return this;}
            @Override public net.minecraft.client.render.VertexConsumer color(int r,int g,int b,int a){got.add(r+" "+g+" "+b+" "+a);return this;}
            @Override public net.minecraft.client.render.VertexConsumer texture(float u,float v){return this;}
            @Override public net.minecraft.client.render.VertexConsumer overlay(int u,int v){return this;}
            @Override public net.minecraft.client.render.VertexConsumer light(int u,int v){return this;}
            @Override public net.minecraft.client.render.VertexConsumer normal(float x,float y,float z){return this;}
            @Override public void next(){got.add("next");}
            @Override public void fixedColor(int r,int g,int b,int a){}
            @Override public void unfixColor(){}
        };
        var black=new CrimsonCounterFx.Corners(to,0);
        black.vertex(0,0,0).color(200,100,50,255).texture(0,0).overlay(0,0).light(0,0).normal(0,1,0).next();
        assertEquals(List.of("at","0 0 0 255","next"),got);got.clear();
        black.vertex(0,0,0,1,1,1,1,0,0,0,0,0,1,0);assertEquals(List.of("at","0 0 0 255","next"),got);got.clear();
        // its eyes
        black.vertex(0,0,0,1,1,1,1,0,0,0,net.minecraft.client.render.LightmapTextureManager.MAX_LIGHT_COORDINATE,0,1,0);assertEquals(List.of("at","255 255 255 255","next"),got);got.clear();
        new CrimsonCounterFx.Corners(null,0).vertex(0,0,0).color(1,2,3,4).next();assertTrue(got.isEmpty(),"a glint is not drawn");
        // half as black, half as much of it
        new CrimsonCounterFx.Corners(to,.5f).vertex(0,0,0).color(200,100,50,255).next();assertEquals(List.of("at","100 50 25 255","next"),got);
    }
    /**
     * (2.243.1, the user: "근데 반격기인지 상대입장에서는 잘 안 보인다 몸이 순간적으로 연한붉은색으로 변하게 바꾸자") Its user's body and
     * King Crimson's are pale red for just as long as a blow would be caught, so that whoever faces them can tell: at once as
     * it begins, their own again as soon as it fails, and before time jumps.
     */
    @Test void itsBodiesArePaleRedForAsLongAsTheyForesee(){
        var c=counter();assertEquals(0,flush(c,0),0);assertTrue(FLUSHES<=4*FRAME,"in within a few frames");
        assertEquals(1,flush(c,FLUSHES),1e-3,"strongest as it comes");
        for(float t=FLUSHES;t<WINDOW+.3f;t+=FRAME)assertTrue(flush(c,t)>=FLUSHED-1e-3,"until the server's word is here, at "+t);
        c.failed=true;c.overAt=WINDOW;
        assertTrue(flush(c,WINDOW-.001f)>=FLUSHED-1e-3);assertEquals(0,flush(c,WINDOW+PALES),1e-6);assertTrue(PALES<FAILING/5,"it is seen to have failed while there is time to strike");
        var caught=counter(.3f,JUMPS,CHOPS);float most=0;for(float t=.3f;t<.4f;t+=FRAME/2)most=Math.max(most,flush(caught,t));
        assertTrue(most>FLUSHED+.05f,"once more as the blow is caught: "+most);
        for(float t=.3f+JUMPS-.01f;t<3;t+=FRAME)assertEquals(0,flush(caught,t),1e-4,"its own by the time it is seen behind them, at "+t);
        for(var each:new Counter[]{c,caught})for(float t=0;t<2;t+=FRAME)assertTrue(Math.abs(flush(each,t+FRAME)-flush(each,t))<.45f,"at "+t);
    }
    /** (2.243.1) What is worn is as red as the body in it: its layer is known by what it says of itself, whose picture is then drawn by the game's layer that knows the overlay. */
    @Test void whatIsWornIsAsRedAsTheBodyInIt()throws Exception{
        // (the game's layers cannot be made in a test: they are told here in the game's own words)
        assertTrue(words("RenderPhase$Texture").contains("\u0001[\u0001(blur=\u0001, mipmap=\u0001)]"));
        assertTrue(words("RenderLayer$MultiPhase").contains("RenderType[\u0001:\u0001]")&&words("RenderLayer").contains("armor_cutout_no_cull"));
        String says="RenderType[%s:CompositeState[[texture[Optional[%s](blur=false, mipmap=false)], shader[Optional[net.minecraft.A$$Lambda/0x1@2]], no_transparency], outlineProperty=affects_outline]]";
        for(String of:List.of("minecraft:textures/models/armor/iron_layer_1.png","minecraft:textures/atlas/armor_trims.png","minecraft:textures/entity/elytra.png"))
            assertEquals(new net.minecraft.util.Identifier(of),CrimsonFlush.picture(says.formatted("armor_cutout_no_cull",of)));
        for(String other:List.of("entity_solid","entity_translucent","entity_cutout_no_cull_z_offset","item_entity_translucent_cull"))
            assertNull(CrimsonFlush.picture(says.formatted(other,"minecraft:textures/models/armor/iron_layer_1.png")),other);
        assertNull(CrimsonFlush.picture("RenderType[armor_entity_glint:CompositeState[[texture[Optional[minecraft:textures/misc/enchanted_glint_entity.png](blur=true, mipmap=false)]], outlineProperty=none]]"));
    }
    /** What stands in one of the game's classes that draw. */
    private static String words(String of)throws Exception{
        try(var in=net.minecraft.client.render.VertexConsumer.class.getResourceAsStream("/net/minecraft/client/render/"+of+".class")){return new String(in.readAllBytes(),java.nio.charset.StandardCharsets.ISO_8859_1);}
    }
    /** (2.243.1) Its red is pale and red in the shade as in the light, in rows of the overlay the game has nothing in; what shines of itself, and what is to stay as it is, does. */
    @Test void thePaleRedIsPutOnAsTheGamePutsThatOfBeingHurt()throws Exception{
        var rows=new java.util.HashSet<Integer>(List.of(net.minecraft.client.render.OverlayTexture.getV(true),net.minecraft.client.render.OverlayTexture.getV(false),CrimsonFlush.AS_IT_IS>>16));
        assertEquals(3,rows.size());float last=0;
        for(int i=0;i<CrimsonFlush.ROWS.length;i++){
            assertTrue(CrimsonFlush.ROWS[i]>=0&&CrimsonFlush.ROWS[i]<16&&rows.add(CrimsonFlush.ROWS[i]),"a row of its own");
            var c=CrimsonFlush.tone(i);assertTrue(c[0]>=.77f&&c[0]-c[1]>.4f&&c[0]-c[2]>.4f&&Math.abs(c[1]-c[2])<.08f,"red");
            float light=c[0]+c[1]+c[2];assertTrue(light>last,"from its shade to its light");last=light;
            if(i>=CrimsonFlush.ROWS.length/2)assertTrue(c[0]>.99f&&c[1]>.3f&&c[2]>.3f,"and pale wherever it is not in its shade");
            assertEquals(255,CrimsonFlush.texel(i,0)>>>24,"none of it leaves a body's colour alone");
            assertEquals(255*(1-CrimsonFlush.MOST),CrimsonFlush.texel(i,15)>>>24,1);
            assertEquals(Math.round(255*c[0]),CrimsonFlush.texel(i,8)&255,"red is the lowest byte of a picture's colour");
            // held, what they wear shows through it; as it comes it flares, paler, and never to white
            int held=CrimsonFlush.texel(i,CrimsonFlush.column(FLUSHED,false)),most=CrimsonFlush.texel(i,15);
            assertTrue((held>>>24)>60&&(held>>>24)<85&&(held>>8&255)==Math.round(255*c[1]),"held");
            assertTrue((most>>8&255)>(held>>8&255)+20&&(most>>8&255)<165&&(most&255)>=(held&255),"at its strongest");
        }
        // a face turned up is in the light, one turned down in its shade, one turned to whoever looks between them
        int up=order(CrimsonFlush.row(1,0,1,0)),facing=order(CrimsonFlush.row(0,1,1,0)),under=order(CrimsonFlush.row(-1,0,1,0));
        assertTrue(up>facing&&facing>under&&up==CrimsonFlush.ROWS.length-1&&under<=1,under+" "+facing+" "+up);
        // it shines a little of itself, and never as what shines in full does
        int full=net.minecraft.client.render.LightmapTextureManager.MAX_LIGHT_COORDINATE,night=net.minecraft.client.render.LightmapTextureManager.pack(0,4);
        assertNotEquals(full,CrimsonFlush.light(1,full));assertEquals(net.minecraft.client.render.LightmapTextureManager.pack(14,4),CrimsonFlush.light(1,night));
        var got=new java.util.ArrayList<String>();
        var to=new net.minecraft.client.render.VertexConsumer(){
            @Override public net.minecraft.client.render.VertexConsumer vertex(double x,double y,double z){return this;}
            @Override public net.minecraft.client.render.VertexConsumer color(int r,int g,int b,int a){got.add(r+" "+g+" "+b);return this;}
            @Override public net.minecraft.client.render.VertexConsumer texture(float u,float v){return this;}
            @Override public net.minecraft.client.render.VertexConsumer overlay(int u,int v){got.add(u+"/"+v);return this;}
            @Override public net.minecraft.client.render.VertexConsumer light(int u,int v){return this;}
            @Override public net.minecraft.client.render.VertexConsumer normal(float x,float y,float z){return this;}
            @Override public void next(){}
            @Override public void fixedColor(int r,int g,int b,int a){}
            @Override public void unfixColor(){}
        };
        var flushed=new CrimsonFlush(null,FLUSHED,false,0).red(to);int column=CrimsonFlush.column(FLUSHED,false),none=net.minecraft.client.render.OverlayTexture.DEFAULT_UV,hurt=net.minecraft.client.render.OverlayTexture.packUv(0,net.minecraft.client.render.OverlayTexture.getV(true));
        flushed.vertex(0,0,0,1,1,1,1,0,0,none,night,0,1,0);assertEquals(List.of("255 255 255",column+"/"+CrimsonFlush.row(1,0,1,0)),got);got.clear();
        flushed.vertex(0,0,0,1,1,1,1,0,0,hurt,night,0,1,0);assertEquals(column+"/"+CrimsonFlush.row(1,0,1,0),got.get(1),"over the red of being hurt");got.clear();
        flushed.vertex(0,0,0,1,1,1,1,0,0,none,full,0,1,0);assertEquals("0/10",got.get(1),"its eyes");got.clear();
        flushed.vertex(0,0,0,1,1,1,1,0,0,CrimsonFlush.AS_IT_IS,night,0,1,0);assertEquals("0/9",got.get(1),"the Epitaph on the brow");got.clear();
        flushed.vertex(0,0,0).overlay(none).next();flushed.vertex(0,0,0).overlay(CrimsonFlush.AS_IT_IS).next();
        assertEquals(List.of(column+"/"+CrimsonFlush.row(0,1,1,0),"0/9"),got);got.clear();
        // on King Crimson the dark lines of its glare stay dark once it has flared: less of it over them, and what is light in its own colours reddened
        assertEquals(0,CrimsonFlush.column(0,true));for(float s=0;s<1;s+=.02f){int step=CrimsonFlush.column(s+.02f,true)-CrimsonFlush.column(s,true);assertTrue(step>=0&&step<=1,"more of it the stronger it is");}
        assertEquals(CrimsonFlush.STANDS_MOST,1-(CrimsonFlush.texel(3,CrimsonFlush.column(1,true))>>>24)/255f,.035f,"nor does it lose them as it flares");
        assertEquals(1,CrimsonFlush.reddens(0),1e-6);assertEquals(CrimsonFlush.REDDENS,CrimsonFlush.reddens(FLUSHED),1e-6);assertEquals(1,CrimsonFlush.reddens(1),1e-6);
        int its=CrimsonFlush.column(FLUSHED,true),front=order(CrimsonFlush.row(0,1,1,0));var tone=CrimsonFlush.tone(front);
        assertEquals(CrimsonFlush.STANDS,1-(CrimsonFlush.texel(front,its)>>>24)/255f,.035f);assertTrue(CrimsonFlush.STANDS*tone[0]<.5f,"a black line is under half as bright as what is light");
        for(int k=1;k<3;k++){float white=CrimsonFlush.STANDS*tone[k]+(1-CrimsonFlush.STANDS)*.93f*CrimsonFlush.REDDENS;assertTrue(white>.42f&&white<.58f,"its white is as pale a red as its user's: "+white);}
        new CrimsonFlush(null,FLUSHED,true,0).red(to).vertex(0,0,0,1,1,1,1,0,0,none,night,0,0,1);assertEquals(List.of("255 163 163",its+"/"+CrimsonFlush.row(0,1,1,0)),got);got.clear();
        new CrimsonFlush(null,FLUSHED,true,0).red(to).vertex(0,0,0,1,1,1,1,0,0,none,full,0,0,1);assertEquals(List.of("255 255 255","0/10"),got,"its eyes");
        assertTrue(read("client/stand/CrimsonPresence.java").contains("s.puppet.flush=CrimsonCounter.flush(s.owner,delta)"),"King Crimson as well");
        assertTrue(read("client/stand/CrimsonBrow.java").contains("counter!=null?CrimsonFlush.AS_IT_IS:"));
        assertTrue(Files.readString(Path.of("src/main/resources/celestialfall.client.mixins.json")).contains("OverlayTextureMixin"));
    }
    private static int order(int row){for(int i=0;i<CrimsonFlush.ROWS.length;i++)if(CrimsonFlush.ROWS[i]==row)return i;return -1;}
    /** (2.243.0) The number of what it did is out as all goes on through them, not over the line while all of it stops; and as long as any. */
    @Test void theNumberIsOutAsAllGoesOn()throws Exception{
        String text=read("client/kageno/HitFeedback.java");assertTrue(text.contains("CrimsonCounter.late(e,delta)")&&text.contains("if(late<0)continue;"));
        assertEquals(0,late((net.minecraft.entity.Entity)null,0),0,"any other's is as it was");
        // (the word of the harm may come before the word that its hand is down)
        var c=counter(.3f,JUMPS,Float.NaN);assertEquals(0,late(c,c.jumpAt+.3f),0);assertEquals(-1,late(c,c.jumpAt+CHOPS),0);
        c=counter(.3f,JUMPS,CHOPS);assertEquals(-1,late(c,c.struckAt),0);assertEquals(-1,late(c,c.struckAt+LANDS+STOPS-.01f),0);assertEquals(LANDS+STOPS,late(c,c.struckAt+LANDS+STOPS+.01f),1e-6);
    }
    /** (2.243.0) What the edge has gone through is one crescent: from its hand to its point, keen outside, wherever it is seen from; nowhere does it turn over or fall apart into two lines. */
    @Test void whatTheEdgeWentThroughIsOneCrescent(){
        var c=counter(.3f,JUMPS,CHOPS);c.spot=new Vec3d(3,64,-2);StandRush.ticks=0;float t=c.struckAt+CATCHES+.004f;stands(c,t);var way=swing(c,t);
        Vec3d neck=c.spot.add(0,1.5,0);
        for(double az:new double[]{80,-84,60,120,-120,-60})for(double up:new double[]{.05,.35}){
            double r=Math.toRadians(az);Vec3d camera=neck.add(Math.sin(r)*4.9,up*4.9,-Math.cos(r)*4.9);int n=way[0].length;
            var in=way[0].clone();var out=way[1].clone();CrimsonCounterFx.seen(camera,in,out,CrimsonCounterFx.LEAST);
            for(int i=0;i<n;i++){
                double wide=out[i].distanceTo(in[i]);assertTrue(wide>CrimsonCounterFx.LEAST-1e-6&&wide<EDGE+CrimsonCounterFx.LEAST,"at "+i+" from "+az+": "+wide);
                assertTrue(out[i].distanceTo(way[1][i])<CrimsonCounterFx.LEAST*.6&&in[i].distanceTo(way[0][i])<CrimsonCounterFx.LEAST*.6,"its two sides are where they were, at "+i+" from "+az);
            }
        }
    }
    /** (2.243.0) The line is drawn before whoever it goes through while all of it stops, right where it is seen; never past the camera. */
    @Test void theLineIsSeenAcrossThem(){
        Vec3d camera=new Vec3d(5,66,-2);var way=new Vec3d[]{new Vec3d(3,66,-2),new Vec3d(3,65,-2),new Vec3d(4.9,66,-2)};
        var near=CrimsonCounterFx.nearer(camera,way,CrimsonCounterFx.OVER);assertTrue(CrimsonCounterFx.OVER>.4,"before their body and its arm");
        for(int i=0;i<way.length;i++){
            assertEquals(0,near[i].subtract(camera).normalize().distanceTo(way[i].subtract(camera).normalize()),1e-6);
            assertEquals(Math.min(CrimsonCounterFx.OVER,way[i].distanceTo(camera)/2),near[i].distanceTo(way[i]),1e-6);
        }
        assertSame(way,CrimsonCounterFx.nearer(camera,way,0));
    }
    /** (2.243.0) Its aura goes into its hand as its arm goes up, none of it is about its figure as it lands, and it is all back before they are up; never by a jump. */
    @Test void itsAuraIsQuietWhileItCleaves(){
        var c=counter(.3f,JUMPS,CHOPS);float jump=c.jumpAt;
        assertEquals(0,quiet(c,jump-.01f),0);assertEquals(QUIET,quiet(c,jump+CrimsonMoves.RAISED+.05f),1e-3);assertEquals(1,quiet(c,c.struckAt+LANDS),1e-3);assertEquals(0,quiet(c,c.struckAt+UP),1e-6);
        for(float t=jump-.05f;t<c.struckAt+1.2f;t+=FRAME){float a=quiet(c,t),b=quiet(c,t+FRAME);assertTrue(a>=0&&a<=1&&Math.abs(a-b)<.3f,"at "+(t-jump)+": "+a+" to "+b);}
    }
    /** The world slips along the cut as it opens, not before; it is one again as it closes; at 60 fps it takes a frame or two to go. */
    @Test void theWorldSlipsAlongTheCut()throws Exception{
        for(float v=-.1f;v<=STOPS;v+=.004f)assertEquals(0,CrimsonCounterFx.slips(v),0);
        float most=0,step=0;for(float v=0;v<.6f;v+=FRAME){float s=CrimsonCounterFx.slips(v);most=Math.max(most,s);step=Math.max(step,Math.abs(CrimsonCounterFx.slips(v+FRAME)-s));assertTrue(s>=0);}
        assertTrue(most>1&&most<1.2,"a little too far at first: "+most);assertTrue(step<.9,"by "+step+" in a frame");
        assertEquals(0,CrimsonCounterFx.slips(CrimsonCounterFx.CLOSED),0);assertTrue(CrimsonCounterFx.slips(CrimsonCounterFx.CLOSED-.02f)<.04);
        // what the shader does with it is what is said of it here
        String shader=Files.readString(Path.of("src/main/resources/assets/celestialfall/shaders/core/fx_distort.fsh")),layer=read("client/vfx/FxLayer.java");
        assertTrue(shader.contains("tint.r<.5")&&shader.contains("*2.4*tint.a*Amount")&&layer.contains("amount.set(height*.022f)"));
        assertEquals(.022f*2.4f,dev.sangwoo.celestialfall.client.vfx.FxDistort.SLIP,1e-7);
    }
    /** (filmed: its raised hand was behind the health bar) From the places its user's camera has first, all of it is on the screen, clear of what is in its corners: its hand high over them, and they as they lie. */
    @Test void itsRaisedHandIsClearOfTheScreensCorners(){
        float high=CrimsonMoves.RAISED+.06f;float[] at=feet(high,1.8f,.6f),f=CrimsonMoves.swung(COUNTER_CHOP,high,false,false);
        for(int side:new int[]{1,-1})for(boolean stand:new boolean[]{false,true}){
            var e=new CrimsonErase.Erase(0,0,0,5);e.yaw=70;e.spot=new Vec3d(40,3,-7);Vec3d a=Vec3d.fromPolar(0,e.yaw),r=new Vec3d(-a.z,0,a.x),up=new Vec3d(0,1,0);
            e.to=e.spot.subtract(a.multiply(KingCrimsonRules.BEHIND)).subtract(r.multiply(side*KingCrimsonRules.BESIDE));
            int first=CrimsonErase.first(0,e,stand);float[] w=CrimsonErase.way(VIEWS[first],e);double near=first==1&&stand?VIEW_PAST:VIEW_NEAR;
            var s=new dev.sangwoo.celestialfall.combat.OrbitCameraState();s.yaw=w[0];s.pitch=10;var o=s.offset(near,w[1]);Vec3d camera=e.to.add(o.x(),o.y()+1.62,o.z());
            String how="its user to their "+(side>0?"left":"right")+", a stand of theirs out: "+stand;
            Vec3d hand=e.spot.add(a.multiply(at[0]+f[0])).add(r.multiply(at[1]+f[1])).add(up.multiply(at[2]+f[2]));
            double[] h=on(camera,w[0],10,hand),head=on(camera,w[0],10,e.spot.add(a.multiply(1.6)).add(0,.3,0)),neck=on(camera,w[0],10,e.spot.add(0,1.44,0)),end=on(camera,w[0],10,e.spot.add(a.multiply(CLEFT_TO)));
            // (its health bar is in the upper left, the list of players in the upper right)
            assertTrue(h[0]>.38&&h[0]<.74&&h[1]>.2,"its hand at "+h[0]+", "+h[1]+": "+how);
            assertTrue(neck[0]>.3&&neck[0]<.7&&neck[1]>.35&&neck[1]<.7,"their neck at "+neck[0]+", "+neck[1]+": "+how);
            assertTrue(head[0]>.12&&head[0]<.88&&head[1]<.85,"they lie at "+head[0]+", "+head[1]+": "+how);
            assertTrue(end[0]>0&&end[0]<1.02,"the ground it cleaves ends at "+end[0]+": "+how);
        }
    }
    /** Where {@code p} is on the screen of a camera looking {@code yaw} and {@code pitch} down (0 to 1 from its left, from its top; 70 degrees high, 16:9). */
    private static double[] on(Vec3d camera,float yaw,float pitch,Vec3d p){
        Vec3d l=Vec3d.fromPolar(pitch,yaw),flat=Vec3d.fromPolar(0,yaw),r=new Vec3d(-flat.z,0,flat.x),u=r.crossProduct(l),d=p.subtract(camera);double far=d.dotProduct(l)*Math.tan(Math.toRadians(35))*2;
        return new double[]{.5+d.dotProduct(r)/(far*16/9),.5-d.dotProduct(u)/far};
    }
    /** The ground is cloven after the cut has reached it, from under them on; its blocks are up as the front has gone by, and all of it is level again soon after they are up. */
    @Test void theGroundIsClovenFromUnderThemOn(){
        assertTrue(CrimsonCounterFx.reaches(0)>=CUT_DOWN,"the cut is on the ground first");
        for(double u=0;u<1;u+=.1)assertTrue(CrimsonCounterFx.reaches(u+.1)>CrimsonCounterFx.reaches(u));
        assertTrue(CrimsonCounterFx.reaches(1)+LANDS<FALL,"it has run out before they are down on it");
        assertEquals(1,CrimsonCounterFx.shut(CrimsonCounterFx.CLEFT_AT),1e-6);assertEquals(0,CrimsonCounterFx.shut(.5f),1e-6);assertEquals(1,CrimsonCounterFx.shut(CrimsonCounterFx.CLEFT_SHUT),1e-6);
        assertEquals(0,CrimsonCounterFx.heaved(0),0);assertEquals(1,CrimsonCounterFx.heaved(1),1e-6);
        float over=0;for(float u=0;u<.4f;u+=FRAME){float h=CrimsonCounterFx.heaved(u);over=Math.max(over,h);}assertTrue(over>1.1f&&over<1.4f,"thrown up a little too far at first: "+over);
        assertTrue(CrimsonCounterFx.CLEFT_SHUT+LANDS<UP+.4f);assertTrue(CLEFT_FROM<0&&CLEFT_TO>1.8+1.5,"on past their head as they lie");
    }
    /** Seen edge on, from right behind it, what its hand has swept is a line still; seen square on it is as wide as it is. */
    @Test void whatItSweepsIsSeenFromAnySide(){
        int n=9;Vec3d[] in=new Vec3d[n],out=new Vec3d[n];
        for(int i=0;i<n;i++){double a=Math.toRadians(120-i*15);in[i]=new Vec3d(0,Math.sin(a),Math.cos(a));out[i]=in[i].multiply(1.7);}
        for(Vec3d camera:new Vec3d[]{new Vec3d(0,1,-6),new Vec3d(5,1,0),new Vec3d(-4,2,-4),new Vec3d(.02,1,-6)}){
            var a=in.clone();var b=out.clone();CrimsonCounterFx.seen(camera,a,b,.3);
            for(int i=0;i<n;i++){
                Vec3d d=out[Math.min(n-1,i+1)].subtract(out[Math.max(0,i-1)]),x=d.crossProduct(camera.subtract(in[i].lerp(out[i],.5))).normalize();
                assertTrue(Math.abs(b[i].subtract(a[i]).dotProduct(x))>=.3-1e-6,"from "+camera+" at "+i);
                if(camera.x==5){assertEquals(in[i],a[i]);assertEquals(out[i],b[i]);}
            }
        }
        // across a line: unit vectors, square to it, toward the outside of its bend, turned the same way all along
        for(Vec3d camera:new Vec3d[]{new Vec3d(5,1,0),new Vec3d(-4,2,-4)}){
            var x=CrimsonCounterFx.across(camera,out);
            for(int i=1;i<n-1;i++){assertEquals(1,x[i].length(),1e-6);assertTrue(x[i].dotProduct(out[i])>0,"outward from "+camera+" at "+i);assertTrue(x[i].dotProduct(x[i-1])>.5);}
        }
    }

    @Test void itIsWiredInWhereEverySkillOfAStandIs()throws Exception{
        String keys=read("mixin/client/KeyboardMixin.java");assertTrue(keys.contains("CrimsonCounter.key(window,key,action,modifiers)"));
        assertTrue(read("client/CelestialFallClient.java").contains("CrimsonCounter.initialize()"));
        assertTrue(read("client/StandClient.java").contains("CrimsonCounter.drive(mc)"));
        String fx=read("client/stand/StandRushFx.java");
        for(String each:new String[]{"prepare(mc","alpha(m)","additive(m)","tex(m)","frame(f,camera)","solids(s)","distort(d,camera)"})assertTrue(fx.contains("CrimsonCounterFx."+each),each);
        assertTrue(read("client/KagenoRenderer.java").contains("StandRushFx.distort(d,camera)"),"the world is parted by it");
        for(String each:new String[]{"mixin/client/StoneLassoBodyMixin.java","client/TrainingDummyRenderer.java"})assertTrue(read(each).contains("CrimsonCounter.turn("),each);
        for(String each:new String[]{"client/CombatClient.java","client/TrainingDummyModel.java"})assertTrue(read(each).contains("CrimsonCounter.limbs("),each);
        assertEquals(2,read("mixin/client/BeatdownRenderMixin.java").split("CrimsonCounter\\.offset\\(",-1).length-1);
        assertTrue(read("client/kageno/HitFeedback.java").contains("CrimsonCounter.offset("));assertTrue(read("client/kageno/KagenoCamera.java").contains("CrimsonCounter.shake("));
        assertTrue(read("client/stand/StandPunchFx.java").contains("CrimsonCounter.down(e)"),"no stars over one lying on their face");
    }
    /** Its user, and whoever it has, are locked as R held locks them: whoever asks the one asks the other. */
    @Test void itLocksAsTheTimeErasedDoes()throws Exception{
        String erase=read("client/stand/CrimsonErase.java");
        for(String each:new String[]{"||CrimsonCounter.localOn()||CrimsonCounter.localFailing();}","&&Float.isNaN(e.tornAt)||CrimsonCounter.localOn();}","holds!=null||CrimsonCounter.localHeld();}","localRooted()||localHeld()||CrimsonCounter.localDown();}"})assertTrue(erase.contains(each),each);
        // both screens show the time going, and only those: heard of as the blow was caught
        assertTrue(read("client/stand/CrimsonCounter.java").contains("c.pictured=fresh&&(theirs||own(mc,id));"));
        assertTrue(read("client/stand/CrimsonEraseHud.java").contains("CrimsonCounter.picture(delta)"));
    }
}
