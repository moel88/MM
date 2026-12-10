package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonParser;
import dev.sangwoo.celestialfall.stand.CrazyDiamondLook;
import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import java.nio.file.Files;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.stand.CrazyDiamondStance.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Crazy Diamond's T as it is drawn (2.173.0): its user's arms (the flick snapped out, fastest as the blood leaves the
 * hand; the other arm taking the bottle out, dipping and tossing it up; the flick over the shards) and the stand
 * (smashing the bottle, jabbing each throw toward whom the blood is on) smooth at 60 fps however they end; the spray's
 * drops ending on whom the splash is for rather than through them; and its sounds coming on its moments.
 */
class DiamondBloodTest {
    static final float FRAME=1/60f;

    /** An arm's turn as the model turns its parts (roll, yaw, pitch: ZYX), from angles in degrees. */
    static Quaternionf arm(float pitch,float yaw,float roll){
        return new Quaternionf().rotationZYX(roll*(float)Math.PI/180,yaw*(float)Math.PI/180,pitch*(float)Math.PI/180);
    }
    static double between(Quaternionf a,Quaternionf b){
        double d=Math.abs(a.x*b.x+a.y*b.y+a.z*b.z+a.w*b.w);
        return Math.toDegrees(2*Math.acos(Math.min(1,d)));
    }
    /** An arm at rest (hanging, its elbow straight) with {@code deg} laid over it {@code w} of the way, as DiamondBlood.apply lays it: {pitch, yaw, roll, elbow}. */
    static float[] laid(float[] deg,float w){return new float[]{deg[0]*w,deg[1]*w,deg[2]*w,deg[3]*w};}
    /** Watches an arm frame by frame: no turn of its upper arm or its elbow over 45 degrees in a 60th of a second. */
    interface ArmAt{float[] at(float t);}
    static void watchArm(ArmAt a,float until,String what){
        float[] last=null;
        for(float t=0;t<=until;t+=FRAME){
            float[] now=a.at(t);
            if(last!=null){
                double turn=between(arm(last[0],last[1],last[2]),arm(now[0],now[1],now[2]));
                assertTrue(turn<45,what+": the arm turns "+turn+" degrees in a frame at "+t);
                assertTrue(Math.abs(now[3]-last[3])<45,what+": the elbow turns "+(now[3]-last[3])+" degrees in a frame at "+t);
            }
            last=now;
        }
        assertArrayEquals(new float[]{0,0,0,0},last,1e-3f,what+": the arm let go at the end");
    }

    @Test void theFlickSnapsOutWithoutAJumpHoweverItEnds(){
        for(float stopped:new float[]{Float.NaN,.04f,.09f,.13f,.165f,.2f,.31f,.5f})
            watchArm(t->laid(DiamondBlood.flick(t,stopped),DiamondBlood.flickWeight(t,stopped)),DiamondBlood.BACK+.3f,"the flick stopped at "+stopped);
    }
    @Test void theFlicksHandIsFastestAsTheBloodLeavesIt(){
        // the hand's way through the snap, every 1/240 s: fastest at the release, at rest as it was wound
        Vec3d feet=Vec3d.ZERO,last=null;float fastestAt=-1;double fastest=0;
        for(float t=DiamondBlood.WOUND;t<=DiamondBlood.FOLLOW;t+=1/240f){
            Vec3d h=DiamondBlood.hand(feet,0,DiamondBlood.flick(t,Float.NaN),true);
            if(last!=null){double v=h.distanceTo(last)*240;if(v>fastest){fastest=v;fastestAt=t;}}
            last=h;
        }
        assertEquals(DiamondBlood.RELEASE,fastestAt,.01,"fastest as it leaves");
        assertTrue(fastest>8,"a snap: "+fastest+" blocks a second");
        // and the blood leaves it in front of its user, about their shoulder's height
        Vec3d at=DiamondBlood.hand(feet,0,DiamondBlood.flick(DiamondBlood.RELEASE,Float.NaN),true),ahead=Vec3d.fromPolar(0,0);
        assertTrue(at.dotProduct(ahead)>.4,"ahead of its user: "+at);
        assertTrue(at.y>1.1&&at.y<1.7,"about the shoulder: "+at.y);
    }
    @Test void theOtherArmTakesTheBottleOutAndTossesItWithoutAJump(){
        for(float stopped:new float[]{Float.NaN,.06f,.15f,.22f,.27f,.33f}){
            var b=new DiamondBlood.Bottle(0,0,0,0,1,7);if(!Float.isNaN(stopped))b.stopped=stopped;
            watchArm(t->laid(DiamondBlood.BOTTLE_ARM.at(b.stopped()?Math.min(t,b.stopped):t),DiamondBlood.bottleWeight(t,b.stopped)),1.2f,"the bottle's arm stopped at "+stopped);
        }
        // the flick over the shards (the main arm), only once it is smashed
        watchArm(t->laid(DiamondBlood.WET_FLICK.at(t),DiamondBlood.wetWeight(t)),DiamondBlood.WET+DiamondBlood.BACK+.5f,"the flick over the shards");
        // the toss: the hand fastest as it lets the bottle go, going up
        Vec3d last=null;float fastestAt=-1;double fastest=0;
        for(float t=DiamondBlood.COCK;t<=DiamondBlood.TOSSED;t+=1/240f){
            Vec3d h=DiamondBlood.hand(Vec3d.ZERO,0,DiamondBlood.BOTTLE_ARM.at(t),false);
            if(last!=null){double v=h.distanceTo(last)*240;if(v>fastest){fastest=v;fastestAt=t;}}
            last=h;
        }
        assertEquals(DiamondBlood.TOSS,fastestAt,.01,"fastest as it lets go");
        Vec3d dip=DiamondBlood.hand(Vec3d.ZERO,0,DiamondBlood.BOTTLE_ARM.at(DiamondBlood.COCK),false),up=DiamondBlood.hand(Vec3d.ZERO,0,DiamondBlood.BOTTLE_ARM.at(DiamondBlood.TOSS),false);
        assertTrue(up.y>dip.y+.3,"tossed up: "+dip.y+" to "+up.y);
    }

    /** Runs a bottle frame by frame from the stand at rest beside its user; no bone, arm or place jumps, and it is at rest again after. */
    private void watchStand(DiamondBlood.Bottle b,float until,String what)throws Exception{
        var names=DiamondRushTest.bones();var poses=new CrazyDiamondPoses();var look=new CrazyDiamondLook();var shape=new GoldRush.Shape();
        float[] scratch=new float[NAMES.size()],p=new float[6];float[][] last=new float[names.size()][];
        float armL=1,armR=1,engage=0,yaw=Float.NaN;boolean shown=false;
        for(float t=0;t<=until;t+=FRAME){
            float delta=DiamondRushTest.clock(t);
            look.only(IDLE);look.armL=look.armR=1;shape.clear();
            boolean on=DiamondBlood.pose(b,delta,look,shape,scratch);shown|=on;
            float sum=0;for(float w:look.weights){assertTrue(w>=-1e-5,what+" at "+t);sum+=w;}
            assertEquals(1,sum,1e-4,"weights at "+t+" ("+what+")");
            for(int k=0;k<names.size();k++){
                poses.blend(names.get(k),look,t,p);
                if(last[k]!=null)assertTrue(DiamondRushTest.turn(last[k],p)<45,names.get(k)+" turns "+DiamondRushTest.turn(last[k],p)+" degrees in a frame at "+t+" ("+what+")");
                if(last[k]!=null)for(int i=3;i<6;i++)assertTrue(Math.abs(p[i]-last[k][i])<1.5f,names.get(k)+" moves "+(p[i]-last[k][i])+" units in a frame at "+t+" ("+what+")");
                last[k]=p.clone();
            }
            assertTrue(Math.abs(look.armL-armL)<.08&&Math.abs(look.armR-armR)<.08,"an arm jumps in size at "+t+" ("+what+")");
            assertTrue(Math.abs(shape.engage-engage)<.25,"it jumps round at "+t+" ("+what+"): "+engage+" to "+shape.engage);
            // where round its user it stands turns only as fast as it is engaged there (no jump in place while it is out)
            if(on&&!Float.isNaN(yaw)&&engage>.05f&&shape.engage>.05f){
                float turned=Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(shape.yaw-yaw));
                assertTrue(turned*Math.min(engage,shape.engage)<12,"it swings round "+turned+" degrees in a frame at "+t+" ("+what+")");
            }
            armL=look.armL;armR=look.armR;engage=on?shape.engage:0;yaw=on?shape.yaw:Float.NaN;
        }
        assertTrue(shown,what);
        assertEquals(0,engage,.02,"back at its user's shoulder ("+what+")");assertEquals(1,armL,.01);
        assertEquals(1,look.weights[IDLE],.02,"at rest again ("+what+")");
    }
    /** A bottle with its six throws pressed SHARD_EVERY apart (each toward whom the blood is on: {@code ways}). */
    static DiamondBlood.Bottle withThrows(float... ways){
        var b=new DiamondBlood.Bottle(0,0,0,10,3,7);
        for(int k=0;k<CrazyDiamondRules.SHARDS;k++){
            if(k>0)b.throwsOf[k]=new DiamondBlood.Throw(k,DiamondBlood.FIRST-DiamondBlood.LEAD+k*DiamondBlood.EVERY);
            b.throwsOf[k].yaw=ways[k%ways.length];
        }
        return b;
    }
    @Test void theStandSmashesTheBottleAndJabsEveryThrowWithoutAJump()throws Exception{
        // whom the blood is on in front, then moved round its user between the throws
        var b=withThrows(10,10,40,-25,80,10);
        float last=DiamondBlood.FIRST-DiamondBlood.LEAD+5*DiamondBlood.EVERY;
        watchStand(b,last+DiamondBlood.JAB_STAY+DiamondBlood.RETURN+.3f,"six throws");
        // the fist thrown fastest as it lands on the bottle
        float lastK=0,fastestAt=-1,fastest=0;
        for(float t=DiamondBlood.STRIKE_FROM;t<=DiamondBlood.BREAK+.001f;t+=1/240f){float k=DiamondBlood.smashStrike(t),v=k-lastK;if(v>fastest){fastest=v;fastestAt=t;}lastK=k;}
        assertEquals(DiamondBlood.BREAK,fastestAt,.006,"fastest as it lands");
        assertEquals(1,DiamondBlood.smashStrike(DiamondBlood.BREAK),1e-5);
        // in the jab, toward whom the blood is on as it was pressed
        float c=DiamondBlood.FIRST-DiamondBlood.LEAD+2*DiamondBlood.EVERY+.2f;DiamondRushTest.clock(c);
        var shape=new GoldRush.Shape();var look=new CrazyDiamondLook().only(IDLE);
        assertTrue(DiamondBlood.pose(b,0,look,shape,new float[NAMES.size()]));
        assertEquals(40,shape.yaw,1e-3,"toward them");assertEquals(1,shape.engage,1e-3);
        assertTrue(look.weights[RUSH_R]>.9f,"its fist jabbed out");
    }
    @Test void stoppedShortOrOverTheStandGoesBackWithoutAJump()throws Exception{
        // stopped before the smash (its user struck): no shards, the stand goes back
        for(float stopped:new float[]{.05f,.2f,.38f,.44f}){
            var b=withThrows(10);b.stopped=stopped;
            watchStand(b,stopped+DiamondBlood.CUT+DiamondBlood.RETURN+.5f,"stopped at "+stopped);
            assertFalse(b.smashed());
        }
        // a throw the server never threw (its press refused), the stand's jab let go short
        var b=withThrows(10,-30);b.throwsOf[2].stopped=.08f;
        watchStand(b,DiamondBlood.FIRST-DiamondBlood.LEAD+2*DiamondBlood.EVERY+1.2f,"a throw stopped short");
        // only some pressed: its last throw and back
        var few=new DiamondBlood.Bottle(0,0,0,10,3,7);few.throwsOf[0].yaw=10;
        few.throwsOf[1]=new DiamondBlood.Throw(1,DiamondBlood.FIRST-DiamondBlood.LEAD+DiamondBlood.EVERY+.4f);few.throwsOf[1].yaw=-60;
        watchStand(few,few.throwsOf[1].at+DiamondBlood.JAB_STAY+DiamondBlood.RETURN+.3f,"two throws");
    }

    // ───────────────────────────── the spray ─────────────────────────────

    /** A splash fixed as DiamondBloodFx.launch fixes it, from {@code from} toward {@code aim}, its body (null: no one) at {@code body}. */
    static DiamondBlood.Splash splash(Vec3d body,int seed){
        var s=new DiamondBlood.Splash(0,0,0,0,seed);
        s.from=new Vec3d(.3,1.4,.5);s.floor=0;
        if(body!=null){s.body=body;s.bodyHalf=.3;s.bodyTall=1.8;s.aimed=5;s.aim=body.add(0,1.2,-.3*.85);}
        else s.aim=new Vec3d(0,1.15,CrazyDiamondRules.BODY_HALF+CrazyDiamondRules.SPLASH_REACH+.4);
        DiamondBloodFx.plan(s);
        return s;
    }
    @Test void theSpraysDropsEndOnWhomItIsForNotThroughThem(){
        int ended=0,lying=0,past=0;
        for(int seed=1;seed<=40;seed++){
            Vec3d body=new Vec3d(0,0,1.55);var s=splash(body,seed);
            for(int k=0;k<DiamondBloodFx.DROPS;k++){
                float meet=DiamondBloodFx.meets(s,k),land=DiamondBloodFx.lands(s,k),lag=DiamondBloodFx.lag(s,k);
                var toss=DiamondBloodFx.drop(s,k);
                // drawn up to its end: never well inside them (one that meets them ends as it comes in; over their head or
                // past their sides it flies on)
                float until=Float.isNaN(meet)?(Float.isNaN(land)?1.6f:land):meet;
                for(float a=lag;a<until-1/120f;a+=1/120f){
                    double[] q=toss.at(Math.max(0,a-lag));
                    boolean in=Math.abs(q[0]-body.x)<.22&&Math.abs(q[2]-body.z)<.22&&q[1]>body.y+.1&&q[1]<body.y+1.7;
                    assertFalse(in,"drop "+k+" of "+seed+" goes through them: at "+q[0]+", "+q[1]+", "+q[2]);
                }
                if(k<DiamondBloodFx.CORE)assertEquals(DiamondBloodFx.CORE_FLIGHT,meet,1e-6,"the core meets them as the blow lands");
                else if(!Float.isNaN(meet))ended++;
                else if(!Float.isNaN(land)){lying++;double[] q=toss.at(land-lag+.001);if(q[2]>body.z+.3)past++;}
            }
        }
        assertTrue(ended>40*2,"some of the spray ends on them: "+ended);
        assertTrue(lying>40*4,"some of it falls on the floor round them: "+lying);
        assertTrue(past>10,"some flies past their sides: "+past);
        // no one in reach: none of it meets anyone, it all falls on the floor in front
        var s=splash(null,9);
        for(int k=DiamondBloodFx.CORE;k<DiamondBloodFx.DROPS;k++){assertTrue(Float.isNaN(DiamondBloodFx.meets(s,k)));assertFalse(Float.isNaN(DiamondBloodFx.lands(s,k)),"drop "+k+" lands");}
    }
    @Test void theSprayLeavesTheHandALittleApartInAWideFan(){
        var s=splash(null,4);double minSide=0,maxSide=0;float minLag=1,maxLag=0;
        for(int k=DiamondBloodFx.CORE;k<DiamondBloodFx.DROPS;k++){
            float lag=DiamondBloodFx.lag(s,k);minLag=Math.min(minLag,lag);maxLag=Math.max(maxLag,lag);
            double[] q=DiamondBloodFx.drop(s,k).at(0);double side=q[3]/Math.max(1e-6,Math.hypot(q[3],q[5]));
            minSide=Math.min(minSide,side);maxSide=Math.max(maxSide,side);
        }
        assertTrue(maxLag-minLag>.015f,"not in one line: "+minLag+" to "+maxLag);
        assertTrue(maxLag<=.035f+1e-6,"all gone by "+maxLag);
        assertTrue(maxSide-minSide>.6,"a wide fan: "+minSide+" to "+maxSide);
    }

    // ───────────────────────────── the sounds ─────────────────────────────

    /** Where in each file its moment is (seconds): the flick's snap, the smash's crack, the bottle's clink out of the coat (make_diamond_t_sounds.py's layers). */
    static final float FLICK_SNAP=.073f,SMASH_CRACK=.022f,OUT_CLINK=.12f;
    @Test void itsSoundsAreTheModsAndComeOnTheirMoments()throws Exception{
        var json=JsonParser.parseString(Files.readString(GoldSoundsTest.ASSETS.resolve("sounds.json"))).getAsJsonObject();
        for(var sheet:new GoldSounds.Cue[][]{DiamondBlood.SPLASH_SOUND,DiamondBlood.BOTTLE_SOUND}){
            float before=-1;
            for(var c:sheet){
                assertTrue(c.at()>=before,"in order: "+c.sound());before=c.at();
                assertTrue(json.has(c.sound()),c.sound()+" in sounds.json");
                byte[] b=Files.readAllBytes(GoldSoundsTest.ASSETS.resolve("sounds/"+c.sound()+".ogg"));
                assertTrue(GoldSoundsTest.seconds(b)>.2f,c.sound()+" plays");
            }
        }
        assertEquals(DiamondBlood.RELEASE,DiamondBlood.SPLASH_SOUND[0].at()+FLICK_SNAP,.02,"the swish as the blood leaves the hand");
        assertEquals(DiamondBlood.BREAK,DiamondBlood.BOTTLE_SOUND[2].at()+SMASH_CRACK,.01,"the smash as the fist lands");
        assertEquals(DiamondBlood.OUT,DiamondBlood.BOTTLE_SOUND[1].at()+OUT_CLINK,.02,"the clink as it comes out of the coat");
        // the shards' own (DiamondBloodFx plays them as they leave and end)
        for(String n:new String[]{"crazy_diamond_shard_throw","crazy_diamond_shard_hit","crazy_diamond_shard_break","crazy_diamond_blood_splat"}){
            assertTrue(json.has(n),n);byte[] b=Files.readAllBytes(GoldSoundsTest.ASSETS.resolve("sounds/"+n+".ogg"));
            assertTrue(GoldSoundsTest.seconds(b)>.3f&&GoldSoundsTest.seconds(b)<1,n+" "+GoldSoundsTest.seconds(b));
        }
    }
}
