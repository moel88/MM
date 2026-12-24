package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.client.stand.CrimsonBackstab.*;
import static dev.sangwoo.celestialfall.client.stand.CrimsonErase.Erase;
import static org.junit.jupiter.api.Assertions.*;

/**
 * King Crimson's blow into the brand on a back as it is drawn (2.240.0, user request: "등을 평타로 치면 매우 큰 데미지와 팔을 몸에 3초동안
 * 넣어 구멍이 뚫리고 무릎읗 꿇게 하게"): its arm through the hole wherever that goes, whom it struck down on their knees on the
 * ground and no jump at 60 fps, and the stand never in the ground.
 */
class CrimsonBackstabTest {
    private static final float FRAME=1/60f,RAD=(float)Math.PI/180,STABS=CrimsonMoves.STABS,OUT=CrimsonMoves.OUT,REST=CrimsonMoves.REST;
    /** One at whose back it flew {@code flew} seconds before its arm went through them there (NaN: not yet), torn out at {@code torn} (NaN: not yet). */
    private static Erase at(float stabbed,float torn){
        var e=new Erase(0,0,0,5);e.back=true;e.jumpAt=0;e.spot=e.from=e.to=Vec3d.ZERO;e.stabbedAt=stabbed;e.tornAt=torn;return e;
    }
    /** How far up from the ground a hand (its middle) and a knee are (pixels of a player's body). */
    private static float hand(MotionPose p,int i){
        float[] r=p.joint[i==0?MotionPose.RIGHT_ARM:MotionPose.LEFT_ARM];
        var end=new Vector3f(0,6,0).rotateX(p.elbow[i]*RAD).add(0,4,0).rotate(new Quaternionf().rotationZYX(r[2]*RAD,r[1]*RAD,r[0]*RAD)).add(i==0?-5:5,2,0);
        return 24-ArrowStabPose.toModel(p,end).y;
    }

    /** How far before them a forearm comes at the most (pixels of a player's body, the way they face; the hand's end, or the elbow, and half as thick as it is). */
    private static float before(MotionPose p,int i){
        float[] r=p.joint[i==0?MotionPose.RIGHT_ARM:MotionPose.LEFT_ARM];float most=-99;
        for(float down:new float[]{0,6}){
            var end=new Vector3f(0,down,0).rotateX(p.elbow[i]*RAD).add(0,4,0).rotate(new Quaternionf().rotationZYX(r[2]*RAD,r[1]*RAD,r[0]*RAD)).add(i==0?-5:5,2,0);
            most=Math.max(most,-ArrowStabPose.toModel(p,end).z);
        }
        return most+2;
    }

    @Test void itsTimesAreTheServers(){
        assertEquals(CrimsonMoves.DEEPER-STABS,DEEP,1e-6);assertEquals(OUT-STABS,HELD,1e-6);assertEquals(3,HELD,1e-6,"the user's three seconds");
        assertTrue(DOWN<.5f&&DOWN*20<KingCrimsonRules.BACK_DOWN,"on their knees at once");assertTrue(HANDS<RISES&&RISES<UP);
        assertEquals(HELD,HOLDS[HOLDS.length-1],1e-6);
        for(float[] t:new float[][]{HOLDS,FALLS})for(int i=1;i<t.length;i++)assertTrue(t[i]>t[i-1],"in order: "+t[i]);
    }
    /** From what they did, over and down, and back to what they do: no joint of theirs jumps but as they are struck. */
    @Test void whomItStrikesGoesDownWithoutAJump(){
        var own=new MotionPose();own.rot(MotionPose.RIGHT_ARM,-40,5,8).rot(MotionPose.LEFT_LEG,25,0,0).rot(MotionPose.HEAD,12,30,0);own.knee[1]=20;
        for(float torn:new float[]{HELD,DEEP-.2f,.25f}){
            MotionPose last=pose(-FRAME,-1,3,own);assertSame(own,last,"their own until it strikes");
            for(float v=0;v<torn+UP+.2f;v+=FRAME){
                float w=v<torn?-1:v-torn;var p=pose(v,w,3+v,own);
                boolean blow=v<.16f||Math.abs(v-DEEP)<.08f||w>=0&&w<HANDS+.03f;
                float t=ArrowStabPoseTest.worst(last,p);
                assertTrue(t<(blow?48:26),"torn out at "+torn+", "+v+": "+t+" degrees ("+ArrowStabPoseTest.which(last,p)+")");
                assertTrue(Math.abs(p.bob-last.bob)<1.3f&&Math.abs(p.lean-last.lean)<1.4f&&Math.abs(p.shift-last.shift)<1,"their hips at "+v+": "+(p.bob-last.bob)+", "+(p.lean-last.lean));
                last=p;
            }
            assertSame(own,pose(torn+UP,UP,9,own),"and their own again");
        }
    }
    /** On both knees for as long as it is through them; held up on the arm, their hands off the ground; and on their hands once it is out. */
    @Test void theyAreOnTheirKnees(){
        var own=new MotionPose();
        for(float v=DOWN;v<HELD;v+=.05f){
            var p=pose(v,-1,v,own);
            // (a knee is halfway down a leg of twelve: the hips come down four pixels as the shins are laid on the ground, ArrowStabPose.legs)
            assertEquals(4,p.bob,.35f,"their hips down at "+v+": "+p.bob);assertTrue(p.knee[0]>70&&p.knee[1]>70,"both knees bent at "+v+": "+p.knee[0]+", "+p.knee[1]);
            assertTrue(p.joint[MotionPose.BODY][0]>4&&p.joint[MotionPose.BODY][0]<36,"held up by it at "+v+": "+p.joint[MotionPose.BODY][0]);
            // from beside them its fist is seen before their arms, which hang at their sides (but as they fold over it, and are jerked up again)
            float at=STABS+v;float[] fist=CrimsonMoves.along(CrimsonMoves.BACKSTAB,at,false),f=feet(at,TALL);
            for(int i=0;i<2;i++)if(v>.6f)assertTrue((f[0]+fist[0])*16/.9375f-before(p,i)>2.5f,"their arm before its fist at "+v+": "+((f[0]+fist[0])*16/.9375f-before(p,i)));
            for(int i=0;i<2;i++)assertTrue(hand(p,i)>.2f,"their hand in the ground at "+v+": "+hand(p,i));
        }
        assertTrue(pose(HELD-.05f,-1,0,own).joint[MotionPose.HEAD][0]>35,"the head hangs in the end");assertTrue(pose(.05f,-1,0,own).joint[MotionPose.HEAD][0]<-15,"flung back at first");
        var fallen=pose(HELD+HANDS,HANDS,0,own);
        for(int i=0;i<2;i++)assertEquals(0,hand(fallen,i),1.6f,"on their hands");
        for(float w=0;w<UP;w+=.02f)for(int i=0;i<2;i++)assertTrue(hand(pose(HELD+w,w,0,own),i)>-.6f,"their hand in the ground "+w+" after: "+hand(pose(HELD+w,w,0,own),i));
        assertTrue(shakes(.1f)>.8f&&shakes(DEEP-.05f)<.6f&&shakes(DEEP+.06f)>.7f&&shakes(HELD)<.2f);
    }
    /** Its arm lies through the hole they have in the back and the chest, a fist and more of it out of them, from the blow to the tear, as they go down; and it stands on the ground, not in it. */
    @Test void itsArmGoesThroughThatHole(){
        var rig=new CrimsonRig();
        for(float height:new float[]{1.8f,1.95f}){
            float[] last=feet(0,height);
            for(float u=0;u<REST;u+=FRAME){
                float[] f=feet(u,height);
                for(int i=0;i<3;i++)assertTrue(Math.abs(f[i]-last[i])<(u>STABS&&u<STABS+.5f||u>OUT&&u<OUT+.3f?.1f:.05f),"its feet jump by "+(f[i]-last[i])+" at "+u);
                last=f;
                if(u>STABS+.02f&&u<OUT){
                    float[] fist=CrimsonMoves.along(CrimsonMoves.BACKSTAB,u,false),arm=CrimsonMoves.along(CrimsonMoves.BACKSTAB,u,true),h=hole(u-STABS,height);
                    double[] way=new double[3],to=new double[3];double long2=0,dot=0;
                    for(int i=0;i<3;i++){way[i]=arm[i]-fist[i];to[i]=h[i]-(f[i]+fist[i]);long2+=way[i]*way[i];dot+=way[i]*to[i];}
                    double k=dot/long2,off=0;for(int i=0;i<3;i++)off+=Math.pow(to[i]-way[i]*k,2);
                    assertTrue(Math.sqrt(off)<.01&&k>0&&k<1,"off the hole by "+Math.sqrt(off)+" at "+u);
                    double beyond=k*Math.sqrt(long2);assertTrue(beyond>STRIKES-.01&&beyond<CrimsonMoves.BEYOND+FURTHER+.01,"out of them by "+beyond+" at "+u);
                }
            }
        }
        // (over one as tall as a player, or taller: CrimsonErase.pose keeps it no lower than over a player)
        for(float u=0;u<REST;u+=.05f){
            var look=new KingCrimsonLook();CrimsonPunch.take(look,CrimsonMoves.BACKSTAB,u,1);
            if(u<STABS+.02f)continue;
            double low=feet(u,TALL)[2]+rig.pose(look,u).lowest()/16;assertTrue(low>-.06,"in the ground by "+low+" at "+u);
        }
        // the hole of one who still stands is where the wound is drawn (CrimsonWound.BACK down from the neck)
        assertEquals((24-CrimsonWound.BACK*16)*.9375f/16,hole(0,1.8f)[2],1e-4);assertTrue(hole(DOWN,1.8f)[2]<hole(0,1.8f)[2]-.2,"it comes down with them");
        assertTrue(way(0,STABS).z>.8&&way(0,STABS).y<0&&way(0,CrimsonMoves.DEEPER+.4f).y<way(0,STABS).y,"straight on, and then down on them");
        assertEquals(1,way(77,1).length(),1e-6);
    }
    /** Its clock: a little slow while the server's word of the blow is awaited, its fist at their back; then through them within a few frames of it, and on from there. */
    @Test void itWaitsAtTheirBackForTheWord(){
        for(float stabbed:new float[]{.16f,.3f,.42f,.6f}){
            var e=at(Float.NaN,Float.NaN);float last=0;
            for(float u=0;u<stabbed;u+=FRAME){float i=CrimsonErase.into(e,u);assertTrue(i>=last&&i<=CrimsonErase.WAITS+1e-6&&i-last<=FRAME+1e-6);last=i;}
            e.stabbedAt=stabbed;
            for(float u=stabbed;u<stabbed+HELD+2;u+=FRAME){float i=CrimsonErase.into(e,u);assertTrue(i>=last-1e-5,"back at "+u);last=i;}
            assertEquals(OUT,last,1e-6,"it waits with its arm in them");
            assertEquals(STABS+CrimsonErase.CATCHES,CrimsonErase.into(e,stabbed+CrimsonErase.CATCHES),1e-5);assertEquals(STABS+1,CrimsonErase.into(e,stabbed+1),1e-5);
            assertEquals(stabbed+DEEP,CrimsonErase.deeper(e),1e-6);assertEquals(CrimsonMoves.DEEPER,CrimsonErase.into(e,CrimsonErase.deeper(e)),1e-5);
            e.tornAt=stabbed+HELD;assertEquals(OUT+.2f,CrimsonErase.into(e,stabbed+HELD+.2f),1e-5);
            // torn out before its time: the rest of it at once, never in one step
            e.tornAt=stabbed+.7f;last=0;for(float u=stabbed;u<stabbed+4;u+=FRAME){float i=CrimsonErase.into(e,u);assertTrue(i>=last-1e-5);last=i;}
            assertTrue(CrimsonErase.into(e,e.tornAt+CrimsonErase.HURRIED)>=OUT-1e-4);
        }
    }
    /** It flies there from its user's shoulder, and back; one the server never began goes back too. */
    @Test void itFliesAtThemAndBack(){
        for(float torn:new float[]{Float.NaN,STABS+HELD,1}){
            var e=at(STABS,torn);assertEquals(0,CrimsonErase.engage(e,0),1e-6);assertEquals(0,CrimsonErase.has(e,0),1e-6);
            float last=0,had=0;
            for(float u=0;u<6;u+=FRAME){
                float g=CrimsonErase.engage(e,u),h=CrimsonErase.has(e,u);assertTrue(Math.abs(g-last)<.13&&Math.abs(h-had)<.3,"a jump at "+u+": "+(g-last)+", "+(h-had));last=g;had=h;
                if(g>0||h>0)assertTrue(CrimsonErase.shows(e,u,u),"its body gone at "+u);
            }
            assertEquals(1,CrimsonErase.engage(e,CrimsonErase.FLIES),1e-6,"there before its blow");assertTrue(CrimsonErase.FLIES<STABS-.05f);
            if(Float.isNaN(torn))assertEquals(1,last,0,"until the word that its arm is out");else assertEquals(0,last,0);
        }
        var e=at(Float.NaN,Float.NaN);e.overAt=.15f;assertEquals(0,CrimsonErase.engage(e,.15f+CrimsonErase.CUT_BACK),1e-6);assertFalse(CrimsonErase.shows(e,1,.16f+CrimsonErase.CUT_BACK));
        assertEquals(KingCrimsonLook.NEVER,e.cut(0),0,"no time is erased for it");
    }
    /** Where its user had them until the server's word goes over to where that has them, in one smooth go. */
    @Test void itGoesOverToWhereTheServerHasThem(){
        var e=at(STABS,Float.NaN);e.spotWas=new Vec3d(1,0,-.5);e.spot=new Vec3d(1.6,0,-.2);e.yawWas=170;e.yaw=-170;e.movedAt=.1f;
        assertEquals(e.spotWas,CrimsonErase.place(e,.1f));assertEquals(e.spot,CrimsonErase.place(e,.1f+CrimsonErase.SETTLES));
        Vec3d last=CrimsonErase.place(e,0);float yaw=CrimsonErase.yaw(e,0);
        for(float u=0;u<1;u+=FRAME){var now=CrimsonErase.place(e,u);float y=CrimsonErase.yaw(e,u);assertTrue(now.distanceTo(last)<.13&&Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(y-yaw))<4,"at "+u);last=now;yaw=y;}
        assertEquals(-170,yaw,1e-4);assertEquals(0,CrimsonErase.place(e,.6f).y,0,"on their knees, not off their feet");
        var hole=CrimsonErase.hole(e,.5f);assertTrue(hole.y>.7&&hole.y<1.2&&hole.distanceTo(e.spot)<1.4);
    }
    /** Its user's camera goes round to the side and back behind them with no jump. */
    @Test void itsUsersCameraGoesRoundSmoothly(){
        for(float base:new float[]{0,170,-95})for(float side:new float[]{100,-100}){
            var e=at(STABS,STABS+HELD);e.viewAt=.08f;e.viewBase=e.lookYaw=base;e.viewBasePitch=22;e.viewPitch=12;e.viewFrom=net.minecraft.util.math.MathHelper.wrapDegrees(base+side);
            float[] last=CrimsonErase.planned(e,0);assertEquals(base,last[0],1e-4);assertEquals(22,last[1],1e-4);
            for(float u=0;u<6;u+=FRAME){float[] now=CrimsonErase.planned(e,u);assertTrue(Math.abs(now[0]-last[0])<5&&Math.abs(now[1]-last[1])<1,"by "+(now[0]-last[0])+" at "+u);last=now;}
            assertEquals(0,net.minecraft.util.math.MathHelper.wrapDegrees(last[0]-base),1e-3,"behind its user again");
            assertEquals(0,net.minecraft.util.math.MathHelper.wrapDegrees(CrimsonErase.planned(e,1.5f)[0]-e.viewFrom),1e-3,"beside them while its arm is in them");
        }
    }
    /** Its user and whom it goes into see it from one place, before them to one side, whichever side its user stands on: its fist comes out of their chest toward it. */
    @Test void bothSeeItFromOnePlace(){
        for(float facing:new float[]{0,130,-77})for(float left:new float[]{.6f,-.6f})for(boolean theirs:new boolean[]{false,true}){
            var e=at(STABS,Float.NaN);e.yaw=facing;Vec3d f=Vec3d.fromPolar(0,facing),l=new Vec3d(f.z,0,-f.x);e.spot=new Vec3d(3,64,-8);e.to=e.spot.add(f.multiply(-1.3)).add(l.multiply(left));
            float yaw=facing+CrimsonErase.side(e)*CrimsonErase.ROUND[theirs&&left>0?1:0];Vec3d at=null;
            for(var feet:new Vec3d[]{e.to,e.spot}){
                double[] w=CrimsonErase.round(e,feet,yaw);Vec3d look=Vec3d.fromPolar(0,yaw),right=new Vec3d(-look.z,0,look.x);
                Vec3d camera=feet.add(right.multiply(w[0])).subtract(look.multiply(w[1]*Math.cos(Math.toRadians(CrimsonErase.ROUND_DOWN))));
                if(at!=null)assertEquals(0,at.distanceTo(camera),2e-3);at=camera;
                assertTrue(camera.subtract(e.spot).dotProduct(f)>.7,"not before them: "+camera.subtract(e.spot).dotProduct(f));
                assertTrue(w[1]>2&&w[1]<4.6,"it stands "+w[1]+" back");
            }
        }
    }
    /** Its user's own fist goes out with its, and comes back. */
    @Test void itsUserStrikesWithIt(){
        var own=new MotionPose();var last=striker(0,own);
        for(float u=0;u<1.1f;u+=FRAME){var p=striker(u,own);float t=ArrowStabPoseTest.worst(last,p);assertTrue(t<40,"by "+t+" degrees at "+u);last=p;}
        assertSame(own,last);assertTrue(striker(STABS,own).joint[MotionPose.RIGHT_ARM][0]<-60,"their arm out as it strikes: "+striker(STABS,own).joint[MotionPose.RIGHT_ARM][0]);
    }
    /** Only its own prediction takes it back, never R's: both are held in the same place. */
    @Test void theBasicAttackAsksForItFirst()throws Exception{
        String root="src/main/java/dev/sangwoo/celestialfall/client/";
        // (2.244.0: its basic attack is its stand's own)
        var combo=Files.readString(Path.of(root+"stand/CrimsonCombo.java"));
        int asks=combo.indexOf("if(CrimsonErase.strike())return;");assertTrue(asks>0&&asks<combo.indexOf("EngineClient.swing(PREDICTED)"),"before its stand's own blow");
        assertTrue(Files.readString(Path.of(root+"stand/CrimsonPunch.java")).contains("CrimsonErase.undo(start,false)"));
        var erase=Files.readString(Path.of(root+"stand/CrimsonErase.java"));assertTrue(erase.contains("undo(start,true)")&&erase.contains("BACK_STRIKE.clear()"));
        // "아무적이 아니고 미래예지를 맞은 적에게만"
        assertTrue(erase.contains("CrimsonEpitaph.own()")&&erase.contains("for(int id:s.ids())"));
    }
}
