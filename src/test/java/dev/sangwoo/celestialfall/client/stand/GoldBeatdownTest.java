package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonParser;
import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.stand.GoldExperienceLook;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.client.stand.GoldBeatdown.*;
import static dev.sangwoo.celestialfall.stand.GoldExperienceRules.*;
import static dev.sangwoo.celestialfall.stand.GoldExperienceStance.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Gold Experience's beatdown as it is drawn (2.150.0): its opening punch, whether a cutscene comes of it or not; the
 * cutscene's stand, the one struck, its shots, its bars and its two bodies, all smooth at 60 fps but where it is meant
 * to cut; the moments of the video it is cut to.
 */
class GoldBeatdownTest {
    static final float FRAME=1/60f;
    static final UUID USER=new UUID(1,2),VICTIM=new UUID(3,4);
    static float clock(float t){long whole=(long)Math.floor(t*20+1e-4);GoldBeatdown.ticks=whole;StandRush.ticks=whole;return Math.max(0,t*20-whole);}
    /** The bones of a skin's skeleton (2.156.0: each skin its own, GoldSkin). */
    private static List<String> bones(GoldSkin skin)throws Exception{
        try(var in=GoldBeatdownTest.class.getResourceAsStream(skin.geo())){
            var list=new ArrayList<String>();
            for(var b:JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones"))
                list.add(b.getAsJsonObject().get("name").getAsString());
            return list;
        }
    }
    /** The opening punch as this client hears of it as it begins: its user at the origin facing south, someone {@code aim} blocks ahead (NaN: no one). */
    static Beat punch(float aim){clock(0);return new Beat(USER,0,0,0,aim);}
    /** A cutscene come of it: the one struck {@code ahead} blocks in front, room to hold them {@code lift} up and drive them {@code high} up, sent {@code fly} blocks on. */
    static Beat scene(double ahead,double lift,double high,double fly){
        var b=punch((float)(ahead-.3));
        b.scene=true;b.sceneAt=CUT;b.landedAt=CUT;b.victim=7;b.met=7;b.victimId=VICTIM;b.from=Vec3d.ZERO;b.victimFrom=new Vec3d(0,0,ahead);
        b.hold=new Vec3d(0,0,beatHold(ahead));b.drift=BEAT_DRIFT;b.lift=lift;b.high=high;b.land=b.hold.add(0,0,BEAT_DRIFT+fly);b.damage=45;
        return b;
    }
    static Beat scene(){return scene(2.6,BEAT_LIFT,BEAT_HIGH,BEAT_FLY);}

    /** Runs a beatdown frame by frame from the stand at rest beside its user: no bone, arm or place jumps, and it is at rest again after. */
    private void watch(Beat b,float until,String what)throws Exception{
        // (2.156.0) in every skin, each with its own skeleton, stances and fists
        for(var skin:GoldSkin.values()){b.skin=skin;watch(skin,b,until,what);}
        b.skin=GoldSkin.ORIGINAL;
    }
    private void watch(GoldSkin skin,Beat b,float until,String what)throws Exception{
        what=skin+": "+what;
        var names=bones(skin);var poses=new GoldExperiencePoses(skin);var look=new GoldExperienceLook();var shape=new GoldRush.Shape();
        float[] scratch=new float[NAMES.size()],q=new float[6];float[][] last=new float[names.size()][];
        float armL=1,armR=1,engage=0,ahead=0,raise=0,lean=0;boolean shown=false,was=false;
        for(float t=0;t<=until;t+=FRAME){
            float delta=clock(t);
            look.only(IDLE);look.armL=look.armR=1;shape.lean=0;
            boolean on=GoldBeatdown.pose(b,delta,look,shape,scratch);shown|=on;
            if(!on)shape.engage=0;
            float sum=0;for(float w:look.weights){assertTrue(w>=-1e-5,what+" at "+t);sum+=w;}
            assertEquals(1,sum,1e-4,"weights at "+t+" ("+what+")");
            for(int i=0;i<names.size();i++){
                poses.blend(names.get(i),look.weights,t,q);
                if(last[i]!=null)assertTrue(GoldRushTest.turn(last[i],q)<45,names.get(i)+" turns "+GoldRushTest.turn(last[i],q)+" degrees in a frame at "+t+" ("+what+")");
                last[i]=q.clone();
            }
            assertTrue(Math.abs(look.armR-armR)<.08&&Math.abs(look.armL-armL)<.08,"an arm jumps in size at "+t+" ("+what+")");
            assertTrue(Math.abs(shape.engage-engage)<.25,"it jumps round at "+t+" ("+what+")");
            if(on&&was){
                // (the last blow's dash is its fastest: some 0.45 blocks in two frames)
                assertTrue(Math.abs(shape.ahead-ahead)<.35,"it jumps "+(shape.ahead-ahead)+" blocks along the way at "+t+" ("+what+")");
                assertTrue(Math.abs(shape.raise-raise)<.2,"it jumps "+(shape.raise-raise)+" blocks up at "+t+" ("+what+")");
                // (2.161.1: its swing up over them as the "WRYYY" ends, 116 degrees in 0.6 s, the fastest)
                assertTrue(Math.abs(shape.lean-lean)<6,"it leans "+(shape.lean-lean)+" degrees in a frame at "+t+" ("+what+")");
            }
            armL=look.armL;armR=look.armR;engage=shape.engage;ahead=shape.ahead;raise=shape.raise;lean=shape.lean;was=on;
        }
        assertTrue(shown,what);
        assertEquals(0,engage,.02,"back at its user's shoulder ("+what+")");assertEquals(1,armR,.01);assertEquals(1,armL,.01);
        assertEquals(1,look.weights[IDLE],.02,"at rest again ("+what+")");
    }
    @Test void itsOpeningPunchIsWoundFarBackAndLandsOnTheServersTick()throws Exception{
        assertEquals(BEAT_CUT/20f,CUT,1e-6);
        var b=punch(Float.NaN);float[] w=new float[NAMES.size()];
        stances(b,0,w);assertEquals(1,w[GUARD],1e-5,"from its guard");
        w=new float[NAMES.size()];stances(b,LOAD,w);assertEquals(1,w[OVER_WIND],1e-5,"wound up, loaded");
        w=new float[NAMES.size()];stances(b,CUT,w);assertEquals(1,w[OVER_PUNCH],1e-5,"thrown as the server's blow lands");
        // fastest as it lands
        assertTrue(strike(CUT-.01f)-strike(CUT-.03f)>strike(LOAD+.05f)-strike(LOAD+.03f),"faster and faster");
        // nothing coming of it: held out, back in its guard, back to its user's shoulder
        float until=GUARDED+LINGER+RETURN+.3f;
        watch(punch(Float.NaN),until,"no one in its way");
        var met=punch(1.4f);met.landedAt=CUT;met.met=7;met.broke=true;
        watch(met,until,"a guard broken");
        for(float at:new float[]{0,.2f,.5f,.7f}){var s=punch(1.5f);s.stopped=at;watch(s,until,"stopped at "+at);}
    }
    @Test void itsStandMovesWithoutAJumpThroughTheWholeCutsceneAt60fps()throws Exception{
        float until=END+RETURN+.6f;
        watch(scene(),until,"the cutscene");
        watch(scene(1.2,BEAT_LIFT,BEAT_HIGH,3),until,"close, sent a little way");
        watch(scene(4.1,.5,.5,BEAT_FLY),until,"under a low roof");
        watch(scene(2.6,0,0,0),until,"no room at all");
        // heard of late, its stances take over from the punch held out
        var late=scene();late.sceneAt=CUT+.3f;watch(late,until,"heard of 0.3 s late");
        // cut short at any moment
        for(float at:new float[]{CUT+.05f,3,rec(14.9f),rec(22),FINAL-.3f,FINAL+.05f}){
            var b=scene();b.ended=at;b.cut=true;
            watch(b,at+RETURN+1f,"cut short at "+at);
        }
    }
    @Test void itRushesFromThePunchUntilItDrawsBackGoesUnderThemAtTheWryyyAndThrowsTheLastOnItsBeat(){
        var b=scene();float[] w=new float[NAMES.size()];
        // the rush all the way: no guard, no punch's stance in it
        for(float t:new float[]{RUSH+.5f,5,rec(12),rec(17),rec(25),WIND-.2f}){
            w=new float[NAMES.size()];stances(b,t,w);
            float rush=0;for(int i:GoldRush.LEFT)rush+=w[i];for(int i:GoldRush.RIGHT)rush+=w[i];
            assertTrue(rush>.6f,"rushing at "+t+": "+rush);
        }
        assertEquals(1,barrage(rec(10)),1e-5);assertEquals(0,barrage(WIND+.2f),1e-5);
        // its fists: one every HALF from just after its user's eyes (2.161.0: the video's first shot), the last before it draws back
        assertTrue(fistAt(0)>RUSH&&fistAt(0)<RUSH+.2f,"the first fist just after the eyes");
        assertTrue(fistAt(FISTS-1)<=WIND+1e-4&&fistAt(FISTS-1)>WIND-.1f,"the last as it draws back");
        assertEquals(FISTS,fists(WIND+.01f));assertEquals(0,fists(CUT));assertEquals(0,fists(RUSH));
        // the client's first fist is on the server's first blow, near enough (as 2.150.0's)
        assertEquals(BEAT_RUSH_FIRST/20f,fistAt(0),.06);
        // drawn far back and loaded, the last thrown on the video's last blow
        // (2.161.3: from over them its arm drawn far back behind its head, loaded, then the fourth punch's straight right
        // at their face; the overdrive punch's where it is not over them)
        float o=over(b,FINAL);
        w=new float[NAMES.size()];stances(b,PULLED,w);assertEquals(o,w[PULL_BACK],1e-4,"drawn far back");assertEquals(1-o,w[OVER_WIND],1e-4);
        w=new float[NAMES.size()];stances(b,STRIKE,w);assertEquals(o,w[PULL_LOAD],1e-4,"wound up and loaded for the last");assertEquals(1-o,w[OVER_WIND],1e-4);
        w=new float[NAMES.size()];stances(b,FINAL,w);assertEquals(1-o,w[OVER_PUNCH],1e-4,"thrown on the last muda");assertEquals(o,w[BLOW],1e-4);
        assertTrue(o>.99,"over them in this scene");
        var noRoom=scene();noRoom.above=1.5;
        w=new float[NAMES.size()];stances(noRoom,FINAL,w);assertEquals(1,w[OVER_PUNCH],1e-4,"no room over them: the overdrive punch");
        assertEquals(BEAT_FINAL/20f,FINAL,1e-6);assertEquals(rec(28.95f),FINAL,1e-4,"the video's 29.58 s");
        assertEquals(rec(14.65f),WRY,1e-4,"the video's 15.28 s");
        // in front of them, face to face; then under them, leaning back; (2.161.1) then over them, pitched down at them
        assertEquals(0,lean(b,rec(10)),1e-4);
        assertTrue(lean(b,rec(17))>LEAN-1,"leaning back under them: "+lean(b,rec(17)));
        Vec3d before=standFeet(b,rec(10)),under=standFeet(b,rec(18.5f));
        var v0=victim(b,rec(10),false);var v1=victim(b,rec(18.5f),false);
        assertTrue(Math.abs(before.y-v0.feet().y)<.5,"face to face: "+(before.y-v0.feet().y));
        assertTrue(v1.feet().y-under.y>1.0,"under them: "+(v1.feet().y-under.y));
        assertEquals(-DOWN,lean(b,vid(23)),1e-3,"pitched down over them after the WRYYY");
        for(float t:new float[]{vid(21),vid(24),vid(27.5f)}){
            var v=victim(b,t,false);
            assertTrue(standPoint(b,t,.25,b.skin.chest).y-chest(b,v).y>.8,"its chest over theirs at "+t+": "+(standPoint(b,t,.25,b.skin.chest).y-chest(b,v).y));
            assertTrue(way(b,t).y<-.9,"its fists going down at them at "+t);
        }
        // winding up its last blow it is risen off them as the shot cuts to their eyes (whole in the frame from their
        // eyes), still as it winds up, then in at them fast as the anime's (28.86 to 29.02 s) and on slowly
        float cut=GoldBeatdownCamera.C_WIND;
        assertTrue(risen(cut)>.6&&risen(cut-.2f)<.05,"rising off them as the shot cuts: "+risen(cut));
        assertTrue(standFeet(b,UP_TO+.02f).y-standFeet(b,vid(27.5f)).y>.4&&standFeet(b,UP_TO+.02f).distanceTo(standFeet(b,vid(27.5f)))>1.2,"risen off them: "+standFeet(b,UP_TO+.02f).distanceTo(standFeet(b,vid(27.5f))));
        // (2.161.3) coming on at the lens steadily as it winds up (the anime's and the video's: growing in the frame)
        Vec3d face=head(b,victim(b,IN_FROM,false));
        assertTrue(standFeet(b,UP_TO+.02f).distanceTo(face)-standFeet(b,IN_FROM).distanceTo(face)>.3,"coming on as it winds up: "+(standFeet(b,UP_TO+.02f).distanceTo(face)-standFeet(b,IN_FROM).distanceTo(face)));
        assertTrue(standFeet(b,IN_TO).distanceTo(standFeet(b,IN_FROM))>1,"in at them fast: "+standFeet(b,IN_TO).distanceTo(standFeet(b,IN_FROM)));
        assertTrue(standFeet(b,IN_TO).y-standFeet(b,FINAL-.17f).y<.25,"then on slowly");
        // its fist at full stretch lands on them, in front of them and under them (2.156.0: in every skin)
        for(var skin:GoldSkin.values()){
            b.skin=skin;
            for(float t:new float[]{rec(5),rec(10),rec(17),rec(22),rec(27)}){
                double[] reach=reach(skin,lean(b,t),ARMS*(1+GoldRush.STRETCH),RUSH_L,0);
                Vec3d fist=standFeet(b,t).add(b.f.multiply(reach[0])).add(0,reach[1],0);
                assertTrue(fist.distanceTo(target(b,t))<.05,skin+": its fist on them at "+t+": "+fist.distanceTo(target(b,t)));
            }
        }
        b.skin=GoldSkin.ORIGINAL;
        // no room to get under them: it does not lean, and never goes under the ground
        var low=scene(2.6,.5,.5,5);
        assertEquals(0,lean(low,rec(18)),1e-3);
        for(float t=CUT;t<END;t+=.05f)assertTrue(standFeet(low,t).y>=low.from.y+.049,"under the ground at "+t);
        // (2.161.1) no room over them (a roof a block over them): it stays where it was, under them
        var roofed=scene();roofed.above=1;
        assertEquals(LEAN,lean(roofed,vid(23)),1e-3);assertEquals(0,over(roofed,vid(23)),1e-6);
    }
    @Test void itsLastBlowIsDrawnBackCockedByItsHeadLoadsAndIsDrivenInStraightFasterAndFaster(){
        // (2.161.3, "팔을 뒤로 뺏다가 힘을 모아서 강펀치를 꽂아서 날려버려야하는건데 너가 만든건 얼굴을 문지르다가 강펀치를
        // 꽂아": its fist had been cocked by its cheek, in front of its face, and went in across it)
        for(var skin:GoldSkin.values()){
            float[] wind=skin.fists()[PULL_BACK][1],load=skin.fists()[PULL_LOAD][1],sh=skin.shoulders()[PULL_LOAD][1],guard=skin.fists()[GUARD][1];
            // its right fist drawn back, cocked by the back of its head: as far back as its shoulder (wound round behind its
            // head), out to its right of it and up by its head (blocks ahead, right, up)
            assertTrue(load[0]<sh[0]+.1,skin+": drawn back as far as its shoulder: "+(load[0]-sh[0]));
            assertTrue(load[1]>sh[1]+.2,skin+": out to the right of its shoulder: "+(load[1]-sh[1]));
            assertTrue(load[2]>sh[2]+.15,skin+": up by its head: "+(load[2]-sh[2]));
            assertTrue(wind[0]<guard[0]-.5&&load[0]<=wind[0]+.02,skin+": further back from its guard, further still as it loads: "+guard[0]+" "+wind[0]+" "+load[0]);
            // and thrown at full stretch ahead of it
            float[] blow=skin.fists()[BLOW][1];
            assertTrue(blow[0]>load[0]+1.2,skin+": thrown out ahead");
            // (2.161.3) driven in straight: on its way its fist keeps to the straight line from where it is cocked to where
            // it lands (from the eyes of the one struck it stays by the side of the head and comes straight on: blended
            // straight from the one to the other the arm turned as a whole and the fist swung round, and bent up over the top
            // it read as a hand raised), on forward and in, never out wide; and its left fist comes back in to its ribs,
            // never out past its shoulder (the fourth punch's, held up at its chin with its chest wheeled round, stood out at
            // its side: both arms out, a T)
            float[] before=load;
            for(int st:new int[]{THROW_1,THROW_2,THROW_3,BLOW}){
                float[] f=skin.fists()[st][1];
                assertTrue(f[0]>before[0]+.3,skin+": on forward in "+NAMES.get(st)+": "+before[0]+" to "+f[0]);
                assertTrue(f[1]<=before[1]+.02,skin+": on in, never out wide in "+NAMES.get(st)+": "+before[1]+" to "+f[1]);
                // (its knuckles: the grip is on the line, and the knuckles turn about it as the fist turns back on its wrist)
                assertTrue(offLine(load,blow,f)<.08,skin+": on the straight line in "+NAMES.get(st)+": "+offLine(load,blow,f));
                before=f;
            }
            for(int st:new int[]{PULL_LOAD,THROW_1,THROW_2,THROW_3,BLOW}){
                float[] l=skin.fists()[st][0],ls=skin.shoulders()[st][0];
                assertTrue(l[1]>ls[1]-.12,skin+": its left fist no further out than its shoulder in "+NAMES.get(st)+": "+(l[1]-ls[1]));
            }
            assertTrue(skin.fists()[BLOW][0][0]<skin.fists()[PULL_LOAD][0][0]-.35,skin+": its left fist drawn back in as the right goes out");
        }
        var b=scene();
        // drawn back in a third of a second as the rush ends, loaded until STRIKE, thrown in STRIKE_TIME: faster and faster
        assertEquals(.42f,PULLED-WIND,1e-4);assertEquals(.12f,STRIKE_TIME,1e-6);assertEquals(FINAL,STRIKE+STRIKE_TIME,1e-5);
        float[] w=new float[NAMES.size()];
        // (2.161.3) by way of the THROWS: how far along the strike it is, from the stances' weights, never back
        float last=0,step=0;
        for(int i=1;i<=12;i++){
            float t=STRIKE+STRIKE_TIME*i/12;w=new float[NAMES.size()];stances(b,t,w);
            float along=w[BLOW];for(int k=0;k<THROWS.length;k++)along+=w[THROWS[k]]*THROWN[k];
            float sum=w[PULL_LOAD]+w[BLOW];for(int th:THROWS)sum+=w[th];
            assertEquals(1,sum,1e-4,"all of it the strike's at "+t);
            int on=0;for(int st:new int[]{PULL_LOAD,THROW_1,THROW_2,THROW_3,BLOW})if(w[st]>1e-6)on++;
            assertTrue(on<=2,"between two neighbours at "+t);
            float d=along-last;assertTrue(d>=step-1e-4,"faster and faster at "+t);step=d;last=along;
        }
        assertEquals(1,last,1e-4);assertEquals(1,w[BLOW],1e-4);
    }
    /** How far a point is off the straight line through two (blocks). */
    static float offLine(float[] a,float[] b,float[] p){
        double[] d={b[0]-a[0],b[1]-a[1],b[2]-a[2]},q={p[0]-a[0],p[1]-a[1],p[2]-a[2]};
        double len=Math.sqrt(d[0]*d[0]+d[1]*d[1]+d[2]*d[2]),along=(q[0]*d[0]+q[1]*d[1]+q[2]*d[2])/(len*len),off=0;
        for(int i=0;i<3;i++){double o=q[i]-d[i]*along;off+=o*o;}
        return (float)Math.sqrt(off);
    }
    @Test void theWryyysEyeKeepsOffTheBodyOfTheOneStruckHangingOverItInEitherSkin(){
        // (2.161.3: the high-quality skin's face is drawn higher, and with the eye laid out by it the first take had the eye
        // in their legs): in either skin the eye is laid out by the original skin's face, well off their body
        for(var skin:GoldSkin.values()){
            var b=scene();b.skin=skin;
            for(float t=GoldBeatdownCamera.C_WRY;t<vid(20);t+=FRAME){
                Vec3d eye=GoldBeatdownCamera.at(b,t).eye();
                var held=victim(b,t,false);
                double d=GoldBeatdown.toSegment(eye,point(b,held,0,.1),point(b,held,0,1.75));
                assertTrue(d>.45,skin+": "+d+" blocks off their body at "+t);
            }
        }
    }
    @Test void eighteenAfterimagesShowThroughTheRushForItsOwnCameraOffTheLens(){
        // (2.161.3, "러쉬 꽂을때 잔상이 더 많이 그리고 더 잘 보여야")
        assertEquals(18,PHANTOMS.length);
        // see-through ghosts, not slabs of gold (the first take's were near solid)
        for(var p:PHANTOMS){assertTrue(p[0]>=0&&p[0]<GoldRush.HALF,"within a fist's time");assertTrue(p[2]<=.2,"none over its shoulders");assertTrue(p[4]>=.38&&p[4]<=.65,"see-through, showing");}
        // through every shot of the rush that shows the stand, most from their eyes; none in the close shots of them
        for(float v:new float[]{2.5f,6f,12f,17f,24f})assertTrue(ownPhantoms(vid(v))>.55f,"showing at "+v+": "+ownPhantoms(vid(v)));
        assertEquals(0,ownPhantoms(vid(9)),1e-4,"none in the close shots");
        assertTrue(ownPhantoms(vid(12))>=ownPhantoms(vid(6)),"most from their eyes");
        var b=scene();assertTrue(phantomShow(b,0,vid(12))>.4f,"for the others in sight too");
        // kept off the lens: none whose fists come at it, none half a block on the camera's side of the stand with the
        // camera close, all beside the stand and behind it (and for a camera far off)
        float t=vid(6);var stand=new StandPresence.Body(GoldBeatdown.standFeet(b,t),b.yaw,1);
        Vec3d chest=stand.at().add(0,1.3,0),f=GoldBeatdown.way(b,t),r=b.r;
        var beside=new StandPresence.Body(stand.at().add(r.multiply(.6)),b.yaw,1);
        assertEquals(0,clearOfTheLens(b,t,stand,beside,chest.add(r.multiply(.6)).add(f.multiply(1.2))),1e-4,"its fists come at the lens");
        assertEquals(1,clearOfTheLens(b,t,stand,beside,chest.add(f.multiply(1.5)).add(r.multiply(-1.6))),1e-3,"beside the stand, off the lens");
        assertEquals(0,clearOfTheLens(b,t,stand,beside,chest.add(r.multiply(2.4))),1e-4,"on the camera's side of the stand");
        assertEquals(1,clearOfTheLens(b,t,stand,beside,chest.add(r.multiply(-2.4))),1e-3,"behind the stand");
        assertEquals(1,clearOfTheLens(b,t,stand,beside,chest.add(r.multiply(9))),1e-3,"a camera far off sees them all");
    }
    @Test void theOneStruckIsShownWithoutAJumpDrivenUpAtTheWryyyAndSentFlying(){
        for(double ahead:new double[]{1.2,2.6,4.1})for(double high:new double[]{0,1.5,BEAT_HIGH})for(double fly:new double[]{0,6,BEAT_FLY}){
            var b=scene(ahead,Math.min(BEAT_LIFT,high),high,fly);String what=ahead+" ahead, "+high+" high, sent "+fly;
            StandBeatdown.Body last=null;
            for(int f=0;f<=(int)(END/FRAME);f++){
                float t=f*FRAME;var v=t<FINAL?victim(b,t):flight(b,t);
                if(last!=null){
                    double d=v.feet().distanceTo(last.feet());
                    assertTrue(d<.75,"moves "+d+" blocks in a frame at "+t+" ("+what+")");
                    float turn=Math.max(Math.abs(v.lean()-last.lean()),Math.max(Math.abs(v.roll()-last.roll()),Math.abs(v.spin()-last.spin())));
                    assertTrue(turn<40,"turns "+turn+" degrees in a frame at "+t+" ("+what+")");
                    assertTrue(Math.abs(v.hold()-last.hold())<.2f,"turned round in a jump at "+t);
                }
                last=v;
            }
            assertEquals(450,flight(b,LAND+.25f).lean(),1e-3,"on their back once down ("+what+")");
            var up=flight(b,END);
            assertEquals(360,up.lean(),1e-3,"up again by the end");
            assertTrue(up.feet().distanceTo(b.land)<.05,"where they end ("+what+")");
        }
        var b=scene();
        assertTrue(victim(b,rec(3)).feet().y>BEAT_LIFT-.3,"held up in the air through the rush");
        assertTrue(victim(b,rec(12),false).feet().y<BEAT_LIFT+.2);
        assertEquals(BEAT_HIGH,victim(b,vid(20.1f),false).feet().y,.15,"driven up by the WRYYY");
        assertTrue(victim(b,rec(17),false).feet().y>victim(b,rec(15.5f),false).feet().y+.8,"rising through it");
        assertEquals(-PRONE,victim(b,vid(19.5f),false).lean(),4,"tipped over face down above the stand");
        // (2.161.1) then on their back under it, sinking a little under its fists from over them
        assertEquals(SUPINE,victim(b,vid(23),false).lean(),4,"on their back under it");
        assertTrue(victim(b,vid(28),false).feet().y<victim(b,vid(21.5f),false).feet().y-.5,"driven down a little");
        assertTrue(victim(b,rec(14),false).feet().z-b.hold.z>BEAT_DRIFT*.8,"driven on along the way");
        var mid=flight(b,(FINAL+LAND)/2);
        assertTrue(mid.feet().z>launch(b).feet().z+6,"far on by the middle of the flight");
    }
    @Test void theCameraMovesWithinEachShotAndCutsWhereTheVideoCuts(){
        for(var b:new Beat[]{scene(),scene(1.2,BEAT_LIFT,3,4),scene(4.1,.5,.5,BEAT_FLY)}){
            StandBeatdownCamera.Shot last=null;int lastShot=-1;double fastEye=0,fastLook=0;java.util.Set<Integer> seen=new java.util.HashSet<>();
            for(int f=(int)(CUT/FRAME)+1;f<=(int)(END/FRAME);f++){
                float t=f*FRAME;var s=GoldBeatdownCamera.at(b,t);int shot=GoldBeatdownCamera.shot(t);seen.add(shot>=1000?shot/1000:shot);
                // (its user's eyes are close, as the video's: the eye a little over half a block in front of their face)
                assertTrue(s.look().distanceTo(s.eye())>(t<GoldBeatdownCamera.C_FACE?.55:.7),"the eye too near what it looks at at "+t+": "+s.look().distanceTo(s.eye()));
                assertTrue(s.eye().y>b.from.y+.15,"the eye in the ground at "+t);
                if(last!=null&&shot==lastShot){
                    double eye=s.eye().distanceTo(last.eye());
                    Vec3d a=s.look().subtract(s.eye()).normalize(),c=last.look().subtract(last.eye()).normalize();
                    double turn=Math.toDegrees(Math.acos(Math.min(1,a.dotProduct(c))));
                    assertTrue(eye<.35,"the eye moves "+eye+" blocks in a frame at "+t+" (shot "+shot+")");
                    assertTrue(turn<8,"the camera swings "+turn+" degrees in a frame at "+t+" (shot "+shot+")");
                    assertTrue(Math.abs(s.fov()-last.fov())<4,"the lens jumps at "+t);
                    fastEye=Math.max(fastEye,eye);fastLook=Math.max(fastLook,turn);
                }
                // the eye keeps clear of the two bodies it shows
                var v=t<FINAL?victim(b,t):flight(b,t);
                if(!s.inside())assertTrue(s.eye().distanceTo(chest(b,v))>.55,"the eye in the one struck at "+t+" (shot "+shot+"): "+s.eye().distanceTo(chest(b,v)));
                // (close on the one struck the eye is where the stand is, and the stand is not drawn: standHidden)
                if(t<FINAL+.5f&&!GoldBeatdownCamera.standHidden(t))assertTrue(s.eye().distanceTo(standPoint(b,t,.1,1.2))>.6,"the eye in the stand at "+t+" (shot "+shot+"): "+s.eye().distanceTo(standPoint(b,t,.1,1.2)));
                last=s;lastShot=shot;
            }
            for(int i=0;i<GoldBeatdownCamera.CUTS.length;i++)assertTrue(seen.contains(i),"shot "+i+" shown");
            if(b.high==BEAT_HIGH)System.out.printf(java.util.Locale.ROOT,"gold beatdown's camera within its shots: fastest eye %.3f blocks, look %.2f degrees a frame%n",fastEye,fastLook);
        }
        for(int i=1;i<GoldBeatdownCamera.CUTS.length;i++)assertTrue(GoldBeatdownCamera.CUTS[i]>GoldBeatdownCamera.CUTS[i-1],"the cuts in order");
        // the anime's cuts (2.150.0's, measured on it, the eyes left out: 0.633 s earlier than in it): the WRYYY at 15.28,
        // from over them at 20.2, the last blow's at 28.28; the user's video cuts where it does (from behind them at 4.2 s,
        // a fifth of a second after the anime's)
        assertEquals(rec(15.28f-.633f),GoldBeatdownCamera.C_WRY,.02);
        assertEquals(rec(20.2f-.633f),GoldBeatdownCamera.C_OVER,.05);assertEquals(rec(28.28f-.633f),GoldBeatdownCamera.C_WIND,.02);
        assertEquals(vid(4.2f),GoldBeatdownCamera.C_BEHIND,.02);assertEquals(vid(7.4f),GoldBeatdownCamera.C_CLOSE,.02);
        // its user's eyes from the blow landing (the video's first shot), then a few frames of black
        assertEquals(CUT,GoldBeatdownCamera.CUTS[0],1e-6);assertEquals(vid(.617f),GoldBeatdownCamera.C_BLACK,1e-5);
        assertFalse(GoldBeatdownCamera.black(GoldBeatdownCamera.C_BLACK-.01f));assertTrue(GoldBeatdownCamera.black(GoldBeatdownCamera.C_BLACK+.01f));
        assertFalse(GoldBeatdownCamera.black(GoldBeatdownCamera.C_FACE+.01f));
        // from their eyes they are not drawn
        var b=scene();
        assertTrue(GoldBeatdownCamera.at(b,rec(12)).inside());assertFalse(GoldBeatdownCamera.at(b,rec(17)).inside());
    }
    @Test void itOpensOnItsUsersEyesAndShowsTheOneStruckCloseWithoutTheStand(){
        // (2.161.0) the video's first shot: straight in front of its user's face, looking back at their eyes, close
        var b=scene();Vec3d eyes=b.from.add(0,GoldBeatdownCamera.USER_EYES,0);
        for(float t=CUT+.01f;t<GoldBeatdownCamera.C_BLACK;t+=.05f){
            var s=GoldBeatdownCamera.at(b,t);Vec3d to=s.eye().subtract(eyes);
            assertTrue(to.dotProduct(b.f)>.5&&Math.abs(to.dotProduct(b.r))<.05&&Math.abs(to.y)<.05,"in front of their face at "+t+": "+to);
            assertTrue(s.look().distanceTo(eyes)<.05,"looking at their eyes at "+t);
            assertTrue(s.fov()<35,"close at "+t);assertTrue(s.inside(),"the one struck behind the eye not drawn");
        }
        // nothing lands while the camera is on them: the rush begins as it cuts away
        assertEquals(0,fists(GoldBeatdownCamera.C_PINK));
        assertTrue(fistAt(0)>GoldBeatdownCamera.C_PINK&&fistAt(0)<GoldBeatdownCamera.C_PINK+.1f,"the first fist as it cuts to muda muda");
        // (2.161.1) no cut with any fist (2.161.0 cut with every one of them): one shot through "muda muda", one close on them
        for(int k=1;k<FISTS-1;k++){
            float t=fistAt(k);
            if(t>GoldBeatdownCamera.C_PINK&&t<GoldBeatdownCamera.C_BEHIND||t>GoldBeatdownCamera.C_CLOSE&&t<GoldBeatdownCamera.C_EYES)
                assertEquals(GoldBeatdownCamera.shot(t-.01f),GoldBeatdownCamera.shot(t+.01f),"a cut with fist "+k);
        }
        // the stand is not drawn behind the eye, nor where the eye is close on them (only what its fists do shows);
        // close on them, upright and tipped over in turn
        assertTrue(GoldBeatdownCamera.standHidden(CUT+.1f));assertTrue(GoldBeatdownCamera.standHidden(GoldBeatdownCamera.C_BLACK+.01f));
        assertTrue(GoldBeatdownCamera.standHidden(GoldBeatdownCamera.C_FACE+.01f));assertFalse(GoldBeatdownCamera.standHidden(CUT-.01f));
        assertFalse(GoldBeatdownCamera.standHidden(GoldBeatdownCamera.C_PINK+.01f));
        assertFalse(GoldBeatdownCamera.standHidden(GoldBeatdownCamera.C_CLOSE-.01f));assertTrue(GoldBeatdownCamera.standHidden(rec(8)));
        assertFalse(GoldBeatdownCamera.standHidden(GoldBeatdownCamera.C_EYES+.01f));
        // close on them: from their chest up to their face (2.161.1, the anime's one shot up them; 2.161.2, the user's
        // video's: their chest in the middle first, their face on the right at the end, tipped all through)
        float early=GoldBeatdownCamera.C_CLOSE+.2f,late=GoldBeatdownCamera.C_EYES-.2f;
        var lower=GoldBeatdownCamera.at(b,early);var upper=GoldBeatdownCamera.at(b,late);
        double[] chestFirst=GoldBeatdownCamera.project(lower,chest(b,victim(b,early,false))),faceLast=GoldBeatdownCamera.project(upper,GoldBeatdownCamera.upright(victim(b,late,false)));
        double[] chestLast=GoldBeatdownCamera.project(upper,chest(b,victim(b,late,false)));
        assertTrue(Math.abs(chestFirst[0])<.3&&Math.abs(chestFirst[1])<.3,"on their chest first: "+chestFirst[0]+","+chestFirst[1]);
        // (2.161.2: the video's: their face big in the middle by the end, their chest down out of the frame)
        assertTrue(Math.abs(faceLast[0])<.3&&Math.abs(faceLast[1])<.3,"their face in the middle by the end: "+faceLast[0]+","+faceLast[1]);
        assertTrue(chestLast[1]<-1,"their chest out of the frame by the end: "+chestLast[1]);
        assertTrue(Math.abs(wrap(upper.roll()-lower.roll()))<8,"tipped the same all through: "+lower.roll()+" to "+upper.roll());
        // the WRYYY's from below them
        assertTrue(Math.abs(wrap(GoldBeatdownCamera.at(b,vid(16.2f)).roll()))<10,"the WRYYY's level");
        assertTrue(GoldBeatdownCamera.at(b,vid(16.2f)).eye().y<chest(b,victim(b,vid(16.2f),false)).y-.8,"under them, looking up");
        // (2.161.1) over them: level, the stand in the top half of the frame and the one struck in the bottom half (the
        // anime's: Gold Experience's head at the top, its fists rained down on Cioccolata at the bottom; 2.161.2, from
        // their side as the anime's and the video's)
        for(float t:new float[]{vid(21),vid(23),vid(25),vid(28)}){
            var over=GoldBeatdownCamera.at(b,t);
            assertTrue(Math.abs(wrap(over.roll()))<1,"level over them at "+t+": "+over.roll());
            double[] stand=GoldBeatdownCamera.project(over,standPoint(b,t,.42,b.skin.face)),them=GoldBeatdownCamera.project(over,head(b,victim(b,t,false)));
            assertTrue(stand[1]>them[1]+.4,"the stand over them in the frame at "+t);
            assertTrue(Math.abs(them[0])<1.2&&them[1]>-1&&them[1]<.2,"they are in the bottom of the frame at "+t);
            // (both in the frame until the eye comes down to them, as the anime's does, its head out of the top)
            if(t<vid(26))assertTrue(Math.abs(stand[0])<1.2&&stand[1]<1&&stand[1]>.2,"its head at the top of the frame at "+t);
        }
        // (2.161.2) every shot tipped as the user's video's is, none far over, and each held as it is through the shot
        // (no rolling within it: what made 2.161.0 dizzy was the frame turning)
        for(var skin:GoldSkin.values()){
            b.skin=skin;float lastRoll=Float.NaN;int lastShot=-1;
            for(float t=GoldBeatdownCamera.C_PINK;t<END;t+=FRAME){
                float roll=GoldBeatdownCamera.at(b,t).roll();int shot=GoldBeatdownCamera.shot(t);
                assertTrue(Math.abs(wrap(roll))<36,skin+": rolled over at "+t+": "+roll);
                // (the last blow's in at them turns it from its whole to its face: within a degree and a half a frame)
                if(shot==lastShot)assertTrue(Math.abs(wrap(roll-lastRoll))<1.5f,skin+": the frame rolls "+(roll-lastRoll)+" degrees in a frame at "+t);
                lastRoll=roll;lastShot=shot;
            }
        }
        b.skin=GoldSkin.ORIGINAL;
        // where the video has them: from behind them the back of their head on the left; from their eyes its face up on the left
        var behind=GoldBeatdownCamera.at(b,vid(5));var at=GoldBeatdownCamera.project(behind,head(b,victim(b,vid(5),false)));
        assertTrue(at[0]<-.3&&at[1]<.2,"the back of their head on the left: "+at[0]+","+at[1]);
        var theirs=GoldBeatdownCamera.at(b,vid(12));at=GoldBeatdownCamera.project(theirs,standPoint(b,vid(12),.42,b.skin.face));
        assertEquals(-.29,at[0],.05);assertEquals(.42,at[1],.05);
        // the last blow from their eyes: the stand whole and small as it winds up, its face filling the frame as it dives
        float high=IN_FROM-.05f;var wound=GoldBeatdownCamera.at(b,high);
        assertTrue(wound.inside(),"from their eyes");
        double tall=GoldBeatdownCamera.project(wound,standPoint(b,high,0,b.skin.crown))[1]-GoldBeatdownCamera.project(wound,standPoint(b,high,0,.1))[1];
        assertTrue(Math.abs(tall)<1.4,"whole in the frame as it winds up: "+tall);
        // (2.161.3) and growing in the frame as it comes on
        double earlier=GoldBeatdownCamera.project(GoldBeatdownCamera.at(b,UP_TO+.05f),standPoint(b,UP_TO+.05f,0,b.skin.crown))[1]-GoldBeatdownCamera.project(GoldBeatdownCamera.at(b,UP_TO+.05f),standPoint(b,UP_TO+.05f,0,.1))[1];
        assertTrue(Math.abs(tall)>Math.abs(earlier)*1.15,"growing as it comes on: "+earlier+" then "+tall);
        float near=GoldBeatdownCamera.C_FIST-.05f;var landing=GoldBeatdownCamera.at(b,near);
        double close=GoldBeatdownCamera.project(landing,standPoint(b,near,.42,b.skin.face))[1]-GoldBeatdownCamera.project(landing,standPoint(b,near,.25,b.skin.chest))[1];
        assertTrue(Math.abs(close)>Math.abs(tall)*.6,"coming in on its face: "+close+" (whole "+tall+")");
        // (2.161.1) as the anime's: whole and still as it winds up, its face filling the frame in a moment at 28.86 to
        // 29.04 s, on slowly; in every skin the eye never looks straight up (the frame would turn over) and its head is
        // up in the frame
        for(var skin:GoldSkin.values()){
            b.skin=skin;
            double whole=0,faced=0;
            for(float t=GoldBeatdownCamera.C_WIND+.05f;t<FINAL;t+=1/60f){
                var s=GoldBeatdownCamera.at(b,t);Vec3d d=s.look().subtract(s.eye()).normalize();
                assertTrue(Math.toDegrees(Math.asin(d.y))<78,skin+": looking straight up at "+t);
                double[] crown=GoldBeatdownCamera.project(s,standPoint(b,t,0,skin.crown)),face=GoldBeatdownCamera.project(s,standPoint(b,t,.42,skin.face)),
                    top=GoldBeatdownCamera.project(s,standPoint(b,t,.42,skin.face+.17)),chin=GoldBeatdownCamera.project(s,standPoint(b,t,.42,skin.face-.15));
                // (until its fist comes into the lens: then it is too near for its head to be in the frame)
                if(t<GoldBeatdownCamera.C_FIST)assertTrue(crown[1]>face[1],skin+": its head down in the frame at "+t);
                double head=(top[1]-chin[1])/2;
                if(t>UP_TO+.05f&&t<IN_FROM)whole=Math.max(whole,head);
                if(t>IN_TO+.05f&&t<FINAL-.2f)faced=faced==0?head:Math.min(faced,head);
            }
            assertTrue(whole<.16,skin+": whole as it winds up: its head "+whole+" of the frame");
            assertTrue(faced>.3,skin+": its face filling the frame: its head "+faced+" of the frame");
        }
        b.skin=GoldSkin.ORIGINAL;
    }
    @Test void theLastBlowAndTheFallJoltTheCameraComingInOverTwoFramesAndTheRushDoesNot(){
        // (2.161.1) the rush's fists do not shake it (2.161.0's every one of them did)
        var rush=scene();
        for(float t=RUSH;t<WIND;t+=FRAME)assertSame(StandBeatdownCamera.Jolt.NONE,GoldBeatdownCamera.jolt(rush,t),"shaken by the rush at "+t);
    }
    @Test void everyBlowJoltsTheCameraComingInOverTwoFrames(){
        var b=scene();StandBeatdownCamera.Jolt last=StandBeatdownCamera.Jolt.NONE;double most=0;
        for(int f=(int)(CUT/FRAME)-2;f<=(int)(END/FRAME);f++){
            float t=f*FRAME;var j=GoldBeatdownCamera.jolt(b,t);
            double d=Math.hypot(j.right()-last.right(),j.up()-last.up());
            assertTrue(d<.16,"the camera is shaken "+d+" blocks in a frame at "+t);
            assertTrue(Math.abs(j.lens()-last.lens())<9,"the lens punches in "+(j.lens()-last.lens())+" degrees in a frame at "+t);
            most=Math.max(most,Math.hypot(j.right(),j.up()));last=j;
        }
        assertTrue(most>.08,"the last blow shakes it hard: "+most);
        assertSame(StandBeatdownCamera.Jolt.NONE,GoldBeatdownCamera.jolt(b,CUT-.2f));
    }
    @Test void theVideosLinesAndItsBlackComeOnItsCutsAndThereAreNoBars(){
        // (2.161.0) the lines down its user's eyes' sides through the eyes, then a few frames of black; the lines running
        // in from the edges from a moment before the last blow's fist is in the lens, through their flight, gone as they
        // come down; no black bars (the video has none: CinematicHud draws none for it)
        assertEquals(0,GoldBeatdownHud.focus(GoldBeatdownCamera.C_FIST-.2f),1e-6);assertEquals(1,GoldBeatdownHud.focus(FINAL+.5f),1e-4);
        assertEquals(0,GoldBeatdownHud.focus(LAND),1e-4);
        float last=0;
        for(int f=0;f<=(int)((END+.5f)/FRAME);f++){
            float t=f*FRAME,in=GoldBeatdownHud.focus(t);
            // (in over 0.04 s as the frame cuts to it, out over 0.3 s)
            assertTrue(in-last<.95f&&last-in<.1f,"the lines jump at "+t);last=in;
        }
        assertTrue(GoldBeatdownCamera.black(vid(.65f)));assertFalse(GoldBeatdownCamera.black(vid(.5f)));assertFalse(GoldBeatdownCamera.black(vid(.72f)));
    }
    @Test void itsUserShoutsArchesBackAtTheWryyyAndThrowsTheLastAndTheOneStruckMovesWithoutAJump(){
        var b=scene();MotionPose lastUser=null,lastStruck=null;
        for(int f=(int)(CUT/FRAME);f<=(int)(END/FRAME);f++){
            float t=f*FRAME;var u=GoldBeatdownPose.user(t);var s=GoldBeatdownPose.struck(b,t);
            if(lastUser!=null)for(int i=0;i<6;i++)for(int j=0;j<3;j++){
                assertTrue(Math.abs(wrap(u.joint[i][j]-lastUser.joint[i][j]))<30,"its user's joint "+i+" turns "+(u.joint[i][j]-lastUser.joint[i][j])+" at "+t);
                assertTrue(Math.abs(wrap(s.joint[i][j]-lastStruck.joint[i][j]))<40,"the one struck's joint "+i+" turns "+(s.joint[i][j]-lastStruck.joint[i][j])+" at "+t);
            }
            lastUser=u;lastStruck=s;
        }
        // leaning in through the rush, arched back at the WRYYY, the head thrown back
        assertTrue(GoldBeatdownPose.user(rec(5)).joint[MotionPose.BODY][0]>GoldBeatdownPose.user(rec(17)).joint[MotionPose.BODY][0]+20,"arched back at the WRYYY");
        assertTrue(GoldBeatdownPose.user(rec(17)).joint[MotionPose.HEAD][0]<GoldBeatdownPose.user(rec(5)).joint[MotionPose.HEAD][0]-10,"the head thrown back");
    }
    /** (2.161.2) Where {@code p} is in shot {@code s}'s frame (half heights from its middle, as GoldBeatdownCamera.framed lays it out), near enough to {@code x},{@code y}. */
    static void framedAt(StandBeatdownCamera.Shot s,Vec3d p,double x,double y,String what){
        double[] at=GoldBeatdownCamera.project(s,p);
        assertNotNull(at,what+": behind the eye");
        assertTrue(Math.abs(at[0]-x)<.06&&Math.abs(at[1]-y)<.06,what+": at "+at[0]+","+at[1]+", not "+x+","+y);
    }
    static float along(float t,float a,float b){return GoldBeatdownCamera.u(t,a,b);}
    @Test void everyShotHasItsBodiesWhereTheVideosFrameHasThem(){
        // (2.161.2, "카메라 구도가 다르고 ... 카메라 구도고 신경써서 만들어": each shot laid out as the user's video's frame,
        // measured on it: the heads, faces and chests where they are in it; in every skin, the lens never clamped)
        for(var skin:GoldSkin.values())for(var b:new Beat[]{scene(),scene(1.2,BEAT_LIFT,3,4)}){
            b.skin=skin;String who=skin+" "+b.victimFrom.z+" ahead";
            double FACE=skin.face,CHEST=skin.chest;
            // their face, startled: up and left, their body down to the right
            float t=(GoldBeatdownCamera.C_FACE+GoldBeatdownCamera.C_PINK)/2;var v=victim(b,t,false);var s=GoldBeatdownCamera.at(b,t);
            framedAt(s,head(b,v),0,.18,who+": their face");framedAt(s,chest(b,v),.42,-.72,who+": their body");
            // muda muda from low on the stand's left: they up on the left, the stand's chest down on the right
            for(float x:new float[]{.2f,.5f,.8f}){
                t=GoldBeatdownCamera.C_PINK+(GoldBeatdownCamera.C_BEHIND-GoldBeatdownCamera.C_PINK)*x;float k=along(t,GoldBeatdownCamera.C_PINK,GoldBeatdownCamera.C_BEHIND);
                v=victim(b,t,false);s=GoldBeatdownCamera.at(b,t);
                framedAt(s,GoldBeatdownCamera.upright(v),-.5+.04*k,.36,who+": their head in muda muda at "+t);
                framedAt(s,standPoint(b,t,.25,CHEST),.88,-.72+.04*k,who+": its chest in muda muda at "+t);
                // (from as high as their chest: their feet below the frame)
                double[] feet=GoldBeatdownCamera.project(s,v.feet());
                assertTrue(feet==null||feet[1]<-1,who+": their feet in the frame at "+t+": "+(feet==null?"":feet[1]));
                // tipped as the video's
                assertTrue(s.roll()<-8&&s.roll()>-36,who+": tipped at "+t+": "+s.roll());
            }
            // over their shoulder: the back of their head low on the left, its face high on the right
            t=(GoldBeatdownCamera.C_BEHIND+GoldBeatdownCamera.C_CLOSE)/2;float k=along(t,GoldBeatdownCamera.C_BEHIND,GoldBeatdownCamera.C_CLOSE);
            v=victim(b,t,false);s=GoldBeatdownCamera.at(b,t);
            framedAt(s,GoldBeatdownCamera.upright(v),-.75+.05*k,-.45,who+": the back of their head");framedAt(s,standPoint(b,t,.42,FACE),.15-.03*k,.4,who+": its face over their shoulder");
            // (on a lens neither long, their back then filling the frame, nor wide)
            assertTrue(s.fov()>25&&s.fov()<50,who+": its lens: "+s.fov());
            // the stand from their eyes: its face high on the left, its hips low
            t=(GoldBeatdownCamera.C_EYES+GoldBeatdownCamera.C_WRY)/2;k=along(t,GoldBeatdownCamera.C_EYES,GoldBeatdownCamera.C_WRY);s=GoldBeatdownCamera.at(b,t);
            framedAt(s,standPoint(b,t,.42,FACE),-.3+.03*k,.42,who+": its face from their eyes");framedAt(s,standPoint(b,t,.15,skin.waist-.15),-.38+.03*k,-.62,who+": its hips from their eyes");
            // the WRYYY from under them: they high on the left and its face low, then its face low on the left under them
            for(float at:new float[]{WRY+.8f,vid(19.5f)}){
                float down=along(at,vid(16.9f),vid(18.6f));s=GoldBeatdownCamera.at(b,at);
                framedAt(s,chest(b,victim(b,at,false)),-.3+.42*down,.55+.1*down,who+": them over it at "+at);
                framedAt(s,standPoint(b,at,.42,FACE),.05-.5*down,-.9+.4*down,who+": its face under them at "+at);
            }
            // over them, from their side (the anime's and the video's: "옆면을 비추면서"): level, the eye at their side, the
            // two across the frame one over the other, its head at the top, theirs at the bottom on the left
            for(float at:new float[]{vid(21.6f),vid(23),vid(26),vid(28)}){
                s=GoldBeatdownCamera.at(b,at);var lying=victim(b,at,false);
                assertEquals(0,s.roll(),1e-4,who+": level over them at "+at);
                Vec3d d=s.look().subtract(s.eye()).normalize();
                assertTrue(Math.abs(d.dotProduct(b.r))>.97&&Math.abs(d.y)<.05,who+": from their side over them at "+at+": "+d);
                double[] theirs=GoldBeatdownCamera.project(s,head(b,lying)),its=GoldBeatdownCamera.project(s,standPoint(b,at,.42,FACE)),
                    crown=GoldBeatdownCamera.project(s,standPoint(b,at,0,skin.crown)),feet=GoldBeatdownCamera.project(s,standPoint(b,at,0,.1));
                assertTrue(theirs[0]<-.15&&theirs[1]<0&&theirs[1]>-1,who+": their head at the bottom on the left at "+at+": "+theirs[0]+","+theirs[1]);
                assertTrue(its[1]>theirs[1]+.5&&its[1]<1,who+": its face over theirs at "+at+": "+its[1]);
                // (its crown in the frame at first: the anime's and the video's)
                if(at<vid(23))assertTrue(crown[1]<.8,who+": its head in the frame at "+at+": "+crown[1]);
                // (lying across the frame: its crown on the left, its feet off on the right, both up in it)
                assertTrue(crown[0]<feet[0]-1&&Math.abs(crown[1]-feet[1])<.9,who+": it lies across the frame at "+at);
            }
            // the last blow from their eyes: whole and slanting as it winds up (its crown up the middle, its feet down on the
            // right), its face in the frame on the left as it is in at them, on the right as its fist comes into the lens
            t=GoldBeatdownCamera.C_WIND+1e-3f;s=GoldBeatdownCamera.at(b,t);float wide=IN_FROM-.05f,close=IN_TO+.06f;
            framedAt(s,standPoint(b,wide,.2,skin.crown),.02,.6,who+": its crown as it winds up");framedAt(s,standPoint(b,wide,0,.12),.42,-.56,who+": its feet as it winds up");
            s=GoldBeatdownCamera.at(b,close);
            double[] f=GoldBeatdownCamera.project(s,standPoint(b,close,.42,FACE));
            assertTrue(f[0]<-.2&&f[0]>-.8&&Math.abs(f[1])<.5,who+": its face on the left in at them: "+f[0]+","+f[1]);
            // (2.161.3) its fist into the lens from its own way: its face on the right of the frame and its fist on the left,
            // the fist coming on straight where it is in the frame, growing, never across its face (2.161.2's eye on the line
            // from its face through theirs had it go in at the middle of the frame, across its face: rubbing it)
            t=GoldBeatdownCamera.C_FIST+.01f;s=GoldBeatdownCamera.at(b,t);
            double[] face=GoldBeatdownCamera.project(s,standPoint(b,GoldBeatdownCamera.C_FIST,.42,FACE)),fist=GoldBeatdownCamera.project(s,fistOf(b,t));
            assertTrue(face[0]>.2&&face[0]<.8&&fist[0]<-.15&&fist[0]>-.6,who+": its face on the right and its fist on the left as it comes in: "+face[0]+" "+fist[0]);
            assertEquals(0,s.roll(),1e-3,who+": upright");
            for(float u=GoldBeatdownCamera.C_FIST;u<FINAL;u+=1/60f){
                double[] q=GoldBeatdownCamera.project(GoldBeatdownCamera.at(b,u),fistOf(b,u));
                assertTrue(q!=null&&Math.abs(q[0]-fist[0])<.3&&q[0]<0,who+": its fist on straight where it is in the frame at "+u+": "+(q==null?"behind":q[0]));
            }
        }
    }
    @Test void theHeavyFistsComeEveryFewWithTheFirstIntoEveryShotHardest(){
        // (2.161.2, "타격감을 엄청 강조해주고") one of every three to six fists lands hard, and the first into every shot of
        // the rush hardest; none in the first few (its arms swinging in from its guard)
        assertTrue(HEAVY.length>40,"heavy fists all through: "+HEAVY.length);
        for(int i=0;i<HEAVY.length;i++){
            assertTrue(HEAVY[i]>=5&&HEAVY[i]<FISTS,"a heavy fist "+HEAVY[i]);
            assertTrue(WEIGHT[i]==1||WEIGHT[i]==2);
            if(i>0){int gap=HEAVY[i]-HEAVY[i-1];assertTrue(gap>=2&&gap<=6,"heavy fists "+gap+" apart at "+HEAVY[i]);if(WEIGHT[i]==1)assertTrue(gap>=3);}
        }
        float[] cuts={GoldBeatdownCamera.C_PINK,GoldBeatdownCamera.C_BEHIND,GoldBeatdownCamera.C_CLOSE,GoldBeatdownCamera.C_EYES,GoldBeatdownCamera.C_WRY,GoldBeatdownCamera.C_OVER};
        for(float cut:cuts){
            int first=-1;for(int k=0;k<FISTS;k++)if(fistAt(k)>=cut+.01f){first=k;break;}
            // (the very first shot's opens on the first few fists, swinging in from its guard: its first heavy just after)
            int k=first;while(k<5)k++;
            boolean hard=false;for(int j=k;j<=k+1;j++)hard|=weight(j)==2;
            assertTrue(hard,"the first fist into the shot at "+cut+" the hardest");
        }
        int hardest=0;for(int w:WEIGHT)if(w==2)hardest++;
        assertEquals(cuts.length,hardest,"the first into each shot of the rush, no more");
    }
    @Test void theTwoBodiesHoldStillAMomentOnAHeavyFistAndCatchUpNeverAheadNorBack(){
        // the bodies' clock: held on each heavy fist as it lands (but where the stand swings under them or up over them),
        // caught up a little faster after, never ahead of the beatdown's own nor going back
        float last=-1,fastest=0;
        for(float t=0;t<END;t+=FRAME/4){
            float p=posed(t);
            assertTrue(p<=t+1e-6,"ahead of the beatdown's clock at "+t);
            assertTrue(p>=last-1e-6,"going back at "+t);
            if(last>=0)fastest=Math.max(fastest,(p-last)/(FRAME/4));
            last=p;
        }
        assertTrue(fastest<1+HITSTOP/CATCHUP+.05,"catching up too fast: "+fastest);
        int held=0;
        for(int n=0;n<STOPPING.length;n++){
            int k=STOPPING[n];float at=fistAt(k)+STOP_AT;
            // (held for all its hold, or once caught up to it after the last when it comes close after it: at the moment it lands)
            assertEquals(at,posed(at+HITSTOP*.9f),1e-5,"held on fist "+k+" as it lands");
            if(n==0||fistAt(k)-fistAt(STOPPING[n-1])>HITSTOP+CATCHUP)assertEquals(at,posed(at+.002f),1e-5,"held all its hold on fist "+k);
            float after=at+HITSTOP+CATCHUP+.01f;
            if(n+1==STOPPING.length||fistAt(STOPPING[n+1])>after)assertEquals(after,posed(after),1e-5,"caught up after fist "+k);
            assertFalse(fistAt(k)>WRY-.2f&&fistAt(k)<WRY+.7f,"held as it goes under them");
            assertFalse(fistAt(k)>OVER_FROM-.3f&&fistAt(k)<OVER_TO+.1f,"held as it swings up over them");
            held++;
        }
        assertTrue(held>=HEAVY.length-4,"every heavy fist but those as it swings: "+held+" of "+HEAVY.length);
        assertEquals(CUT+.3f,posed(CUT+.3f),1e-6,"no hold before the rush");assertEquals(FINAL+.2f,posed(FINAL+.2f),1e-6,"nor after it");
        // flung harder: on the whole the one struck is snapped further by a heavy fist than by the rest
        var b=scene();double heavy=0,rest=0;int nh=0,nr=0;
        for(int k=5;fistAt(k)<WRY-.3f;k++){
            float at=fistAt(k)+.03f;var on=victim(b,at,true);var off=victim(b,at,false);
            double snap=on.feet().distanceTo(off.feet())*20+Math.abs(on.lean()-off.lean())+Math.abs(on.spin()-off.spin());
            if(weight(k)>0){heavy+=snap;nh++;}else{rest+=snap;nr++;}
        }
        assertTrue(heavy/nh>1.3*rest/nr,"a heavy fist snaps them further: "+heavy/nh+" against "+rest/nr);
    }
    @Test void theHeavyFistsShakeTheCameraOnlyMovingItComingInOverAFrameOrTwo(){
        var b=scene();double[] last=GoldBeatdownCamera.STILL;double most=0,lens=0;
        for(float t=CUT;t<END;t+=FRAME){
            double[] q=GoldBeatdownCamera.tremor(b,t,1.6f);
            assertEquals(3,q.length);
            if(t<BARRAGE_FROM||t>WIND+.45f)assertSame(GoldBeatdownCamera.STILL,q,"still outside the rush at "+t);
            double d=Math.hypot(q[0]-last[0],q[1]-last[1]);
            assertTrue(d<.25,"the eye kicked "+d+" blocks in a frame at "+t);
            assertTrue(Math.abs(q[2]-last[2])<4.5,"the lens punched in "+(q[2]-last[2])+" degrees in a frame at "+t);
            assertTrue(q[2]>=0);
            most=Math.max(most,Math.hypot(q[0],q[1]));lens=Math.max(lens,q[2]);last=q;
        }
        assertTrue(most>.08&&most<.25,"a heavy fist kicks it hard, never far: "+most);
        assertTrue(lens>2.5&&lens<6,"the lens punches in: "+lens);
        // a heavy fist kicks it harder than the fists between
        int k=HEAVY[3];
        double on=0,between=0;
        for(float t=fistAt(k);t<fistAt(k)+.05f;t+=.005f){double[] q=GoldBeatdownCamera.tremor(b,t,1);on=Math.max(on,Math.hypot(q[0],q[1]));}
        int quiet=-1;for(int j=k+1;j<FISTS;j++)if(weight(j)==0&&weight(j-1)==0&&weight(j-2)==0){quiet=j;break;}
        for(float t=fistAt(quiet);t<fistAt(quiet)+.05f;t+=.005f){double[] q=GoldBeatdownCamera.tremor(b,t,1);between=Math.max(between,Math.hypot(q[0],q[1]));}
        assertTrue(on>between*2,"a heavy fist kicks it harder: "+on+" against "+between);
    }
    @Test void theOneStruckAndTheScreenFlashWhiteOnTheHeavyFistsAndTheLastBlow(){
        assertEquals(0,flash(CUT-.2f),1e-6);
        assertTrue(flash(CUT+.015f)>.7,"white as the opening punch lands");
        assertTrue(flash(FINAL+.015f)>.95,"white on the last blow");
        for(int i=0;i<HEAVY.length;i++){
            float at=fistAt(HEAVY[i]);
            assertTrue(flash(at+.015f)>(WEIGHT[i]==2?.9:.7),"white on heavy fist "+HEAVY[i]);
            if(i>0&&at-fistAt(HEAVY[i-1])>.25f)assertTrue(flash(at-.02f)<.2,"gone again before heavy fist "+HEAVY[i]);
        }
        // the screen: white on the first into every shot and the last blow, never more than 0.6 of it
        float most=0;for(float t=CUT;t<END;t+=FRAME/2)most=Math.max(most,GoldBeatdownHud.white(t));
        assertTrue(most<=.6f+1e-6&&most>.45f,"the screen flashes white: "+most);
        assertTrue(GoldBeatdownHud.white(FINAL+.015f)>.45f);
        for(int i=0;i<HEAVY.length;i++)if(WEIGHT[i]==1)assertTrue(GoldBeatdownHud.white(fistAt(HEAVY[i])+.015f)<.05f,"not on an ordinary heavy fist "+HEAVY[i]);
        assertTrue(GoldBeatdownHud.heavyLines(fistAt(HEAVY[2])+.02f)>.4f,"lines in from the edges on a heavy fist");
        assertEquals(0,GoldBeatdownHud.heavyLines(CUT+.2f),1e-6);
    }
    @Test void itsUserIsNotInTheCutscenesFramesFromTheirStartledFaceToTheirFlight(){
        // (2.161.2: the video's frames have no Giorno in them after its eyes; the eye low beside the stand would look
        // through them) drawn behind its eyes and over their flight
        assertFalse(GoldBeatdownCamera.userHidden(CUT+.1f));assertFalse(GoldBeatdownCamera.userHidden(GoldBeatdownCamera.C_FACE-.01f));
        for(float t=GoldBeatdownCamera.C_FACE;t<GoldBeatdownCamera.C_AFTER;t+=.1f)assertTrue(GoldBeatdownCamera.userHidden(t),"hidden at "+t);
        assertFalse(GoldBeatdownCamera.userHidden(GoldBeatdownCamera.C_AFTER+.01f));
    }
    static float wrap(float d){d%=360;if(d>180)d-=360;if(d<-180)d+=360;return d;}
}
