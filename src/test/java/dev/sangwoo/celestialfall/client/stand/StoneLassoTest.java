package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.stand.StoneFreeLook;
import dev.sangwoo.celestialfall.stand.StoneFreeLasso;
import dev.sangwoo.celestialfall.stand.StoneFreeRules;
import java.util.function.Consumer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.client.stand.StoneLasso.*;
import static dev.sangwoo.celestialfall.stand.StoneFreeStance.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Stone Free's H, the lasso, as it is drawn (2.209.0; asked: "H를 꾹 누르면 실을 카우보이처럼 공중에 돌리다가 앞에 적이
 * 있을때 놓으면 적이 묶이고 묶인 적을 크게 원을 그리며 2바퀴 정도 돌리고 광역으로 내려찍게", then "그냥 H 톡 누르면 바로
 * 실이 나가게"; answered: "10칸·30·주변 15·45초", "머리 위 수평 원", "닿으면 맞고 밀려남", "가드하면 안 묶임"): the stand
 * and whom it swings smooth at 60 fps however the cast goes (caught told at once or a round trip late, bounced off a
 * guard, catching no one, let go of in the swing, stopped short at any moment, never told); the stand throwing from its
 * user's front right, then at the swing's middle turning with whom it swings, its arm over its head, brought down at the
 * slam; whom it caught swung on the server's own curve, in its time, and let go of.
 */
class StoneLassoTest {
    static final float FRAME=1/60f;
    static Cast cast(){return new Cast(0,0,0,30,Vec3d.ZERO,9);}
    /** Caught at {@code at} (seconds): whom it caught stood {@code ahead} before its user and {@code right} to their right as it caught them (the server's word). */
    static void caught(Cast c,float at,double ahead,double right){
        Vec3d f=forward(c.yaw),r=new Vec3d(-f.z,0,f.x);
        c.caughtAt=at;c.target=7;c.from=c.center.add(f.multiply(ahead)).add(r.multiply(right));
    }
    static void caught(Cast c,float at){caught(c,at,6,.2);}
    /** Where the stand is put round its user from {@code shape} (as StonePresence.where puts it, fully engaged; its feet, from its user's). */
    static Vec3d placed(GoldRush.Shape shape){
        double r=Math.toRadians(shape.yaw),fx=-Math.sin(r),fz=Math.cos(r),s=Math.toRadians(shape.side),d=shape.ahead;
        return new Vec3d(fx*Math.cos(s)*d-fz*Math.sin(s)*d,shape.raise,fz*Math.cos(s)*d+fx*Math.sin(s)*d);
    }
    /**
     * Runs a cast frame by frame from the stand at rest beside its user, the server's word coming as it would ({@code told}
     * is given the clock each frame before it is drawn); no bone, place, turn or swung body jumps; it ends at rest.
     */
    private void watch(Cast c,Consumer<Float> told,String what)throws Exception{
        var names=StoneFreeMotionTest.bones();var poses=new StoneFreePoses();var look=new StoneFreeLook();var shape=new GoldRush.Shape();
        float[] scratch=new float[NAMES.size()],q=new float[6];float[][] last=new float[names.size()][];
        float engage=0,bound=0,glow=0,yaw=Float.NaN;Vec3d body=null,swung=null;boolean shown=false;
        for(float t=0;t<=8f;t+=FRAME){
            float delta=StoneRushTest.clock(t);
            if(told!=null)told.accept(t);
            look.only(IDLE);look.armL=look.armR=1;
            boolean on=pose(c,delta,look,shape,scratch);shown|=on;
            if(!on)shape.engage=0;
            float sum=0;for(float w:look.weights){assertTrue(w>=-1e-5,what+" at "+t);sum+=w;}
            assertEquals(1,sum,1e-4,"weights at "+t+" ("+what+")");
            for(int b=0;b<names.size();b++){
                poses.blend(names.get(b),look,t,q);
                if(last[b]!=null)assertTrue(DiamondRushTest.turn(last[b],q)<45,names.get(b)+" turns "+DiamondRushTest.turn(last[b],q)+" degrees in a frame at "+t+" ("+what+")");
                if(last[b]!=null)for(int i=3;i<6;i++)assertTrue(Math.abs(q[i]-last[b][i])<2.2f,names.get(b)+" moves "+(q[i]-last[b][i])+" units in a frame at "+t+" ("+what+")");
                last[b]=q.clone();
            }
            assertTrue(Math.abs(shape.engage-engage)<.25,"it jumps round at "+t+" ("+what+")");
            float age=c.age(delta);assertEquals(t,age,2e-3,"the cast's clock");
            // where it stands and the way it faces: never a jump (it turns with whom it swings, fast at the last)
            if(on&&shape.engage>.05f){
                Vec3d at=placed(shape);
                if(body!=null)assertTrue(at.distanceTo(body)<.3,"it jumps from where it stood at "+t+" ("+what+"): "+body+" to "+at);
                if(!Float.isNaN(yaw))assertTrue(Math.abs(MathHelper.wrapDegrees(shape.yaw-yaw))<13,"it turns "+MathHelper.wrapDegrees(shape.yaw-yaw)+" degrees in a frame at "+t+" ("+what+")");
                body=at;yaw=shape.yaw;
            }else{body=null;yaw=Float.NaN;}
            float g=glow(c,age);assertTrue(g>=-1e-5&&g<=1+1e-4,what+" at "+t+": "+g);
            // (the slam's flash comes in over two frames)
            assertTrue(Math.abs(g-glow)<.6,"its aura jumps at "+t+" ("+what+"): "+glow+" to "+g);glow=g;
            // whom it caught: held, swung round without a jump, let go of
            float bo=c.caught()?bound(c,age):0;
            assertTrue(bo>=-1e-5&&bo<=1+1e-4,what+" at "+t+": "+bo);
            assertTrue(Math.abs(bo-bound)<.35,"the hold jumps at "+t+" ("+what+"): "+bound+" to "+bo);bound=bo;
            if(swinging(c,age)){
                Vec3d s=swung(c,age);
                if(swung!=null)assertTrue(s.distanceTo(swung)<1,"whom it swings jump "+s.distanceTo(swung)+" blocks in a frame at "+t+" ("+what+")");
                swung=s;
            }else swung=null;
            engage=shape.engage;
        }
        assertTrue(shown,what);
        assertEquals(0,engage,.02,"back at its user's shoulder ("+what+")");
        assertEquals(0,bound,1e-6,"no one is held any more ("+what+")");
        assertFalse(shows(c,8f),what);
    }
    @Test void itMovesWithoutAJumpAt60fpsHoweverItGoes()throws Exception{
        // the server's word comes as things happen: at once, or a round trip late on a cast drawn here ahead of it
        for(float lag:new float[]{0,.05f,.12f,.25f}){
            // caught, swung through two who stand in its way (one guarding), slammed down on three
            var c=cast();
            watch(c,t->{
                if(t>=CONTACT+lag&&!c.caught())caught(c,t);
                if(c.caught()&&t>=c.caughtAt+.7f+lag&&c.hit(11)==null)c.swept.add(new Hit(11,t,StoneFreeLasso.STRUCK));
                if(c.caught()&&t>=c.caughtAt+1.3f+lag&&c.hit(12)==null)c.swept.add(new Hit(12,t,StoneFreeLasso.GUARDED));
                if(c.caught()&&t>=c.impact()+lag&&!c.slammed()){c.slammedAt=t;c.did=StoneFreeLasso.STRUCK;for(int id:new int[]{11,13,14})c.slam.add(new Hit(id,t,StoneFreeLasso.STRUCK));}
            },"caught, swung and slammed, told "+lag+" late");
            assertEquals(Math.max(c.slammedAt,c.impact())+LOOSE,c.end(),1e-5,"over as its loop is home after the slam (once told of it)");
            // caught from far to its user's left: swung all the same
            var left=cast();
            watch(left,t->{
                if(t>=CONTACT+lag&&!left.caught())caught(left,t,1.2,-1.1);
                if(left.caught()&&t>=left.impact()+lag&&!left.slammed())left.slammedAt=t;
            },"caught at its user's left, told "+lag+" late");
            // bounced off a guard, and catching no one: its loop comes home empty
            var b=cast();
            watch(b,t->{if(t>=CONTACT+lag&&!b.bounced()){b.bouncedAt=t;b.target=7;}},"bounced off a guard, told "+lag+" late");
            assertEquals(b.bouncedAt+MISSED,b.end(),1e-5);
            var m=cast();
            watch(m,t->{if(t>=CONTACT+lag&&!m.missed())m.missedAt=t;},"catching no one, told "+lag+" late");
            assertEquals(m.missedAt+MISSED,m.end(),1e-5);
            // let go of in the swing (their evasive, a wall): at once after the catch, halfway round, as it comes over its head
            for(float u:new float[]{3,14,26,31,35}){
                var f=cast();
                watch(f,t->{
                    if(t>=CONTACT&&!f.caught())caught(f,CONTACT);
                    if(t>=CONTACT+u/20f+lag&&!f.freed()){f.freedAt=t;f.why=StoneFreeLasso.ESCAPED;}
                },"let go of "+u+" ticks into the swing, told "+lag+" late");
                assertEquals(f.freedAt+LOOSE,f.end(),1e-5);assertFalse(swinging(f,f.freedAt+.01f),"no longer on its swing");
            }
            // caught but the slam never told (its word lost): it comes to its end all the same
            var lost=cast();
            watch(lost,t->{if(t>=CONTACT+lag&&!lost.caught())caught(lost,t);},"caught, the slam never told, told "+lag+" late");
        }
        // stopped short at any moment: as it is thrown, as it flies, as it waits for the word, in the yank, in the swing, at its last
        for(float at:new float[]{.02f,.1f,.25f,CONTACT-.01f,CONTACT+.1f,CONTACT+.2f,CONTACT+.25f,1f,1.6f,CONTACT+SWING-.3f,CONTACT+SWING-.05f}){
            var c=cast();
            watch(c,t->{
                if(t>=CONTACT&&t<at&&!c.caught())caught(c,CONTACT);
                if(t>=at&&!c.stopped()){c.stoppedAt=at;c.why=StoneFreeLasso.HIT;}
            },"stopped at "+at);
            assertEquals(at+GONE,c.end(),1e-5,"a lasso stopped short is gone at once");assertFalse(c.slammed());
        }
        // the server saying nothing at all (its word lost): the cast still comes to its end
        watch(cast(),null,"never told");
    }
    @Test void itsBeatIsTheServers(){
        assertEquals(StoneFreeRules.LASSO_CONTACT/20f,CONTACT,1e-6);assertEquals(StoneFreeRules.LASSO_YANK/20f,YANK,1e-6);
        assertEquals(StoneFreeRules.LASSO_SWING/20f,SWING,1e-6);assertEquals(StoneFreeRules.LASSO_LOOSE/20f,LOOSE,1e-6);
        assertEquals(StoneFreeRules.LASSO_MISSED/20f,MISSED,1e-6);
        // (2.210.0: wound up a moment first, "모션도 별로고", and still off the hand within its first three ticks)
        assertTrue(THROW<CONTACT*.4f,"off the hand at once, a tap (\"그냥 H 톡 누르면 바로 실이 나가게\")");
        // caught on time: slammed down at the server's impact, over at its length
        var c=cast();caught(c,CONTACT);
        assertEquals(StoneFreeRules.LASSO_IMPACT/20f,c.impact(),1e-5);
        c.slammedAt=c.impact();assertEquals(StoneFreeRules.LASSO_LENGTH/20f,c.end(),1e-5);
        assertEquals(c.impact(),c.letGo(),1e-6,"let go of as it slams them down");
        // the loop: off the hand, quick, slowing as it gets there, by the server's contact
        assertEquals(0,flown(THROW),1e-6);assertEquals(0,flown(0),1e-6);assertEquals(1,flown(CONTACT),1e-6);
        float was=0;for(float t=THROW;t<=CONTACT;t+=FRAME){float f=flown(t);assertTrue(f>=was-1e-6);was=f;}
        assertTrue(flown(THROW+(CONTACT-THROW)*.5f)>.7f,"most of the way out by half its time");
        // to the first one in its way, at their chest, or as far as it reaches
        var a=cast();a.aim=4;
        Vec3d p=aimPoint(a),f=forward(a.yaw);
        assertEquals(4.35,p.x*f.x+p.z*f.z,1e-6);assertEquals(CHEST,p.y,1e-6);assertEquals(0,p.x*-f.z+p.z*f.x,1e-9,"straight ahead");
        assertEquals(StoneFreeRules.LASSO_REACH,aimPoint(cast()).multiply(1,0,1).length(),1e-6,"as far as it reaches, catching no one");
        // with no word it does not hang on for ever
        assertEquals(CONTACT+MISSED+WAIT,cast().end(),1e-6);assertTrue(WAIT>=.5f,"a word late by a round trip still comes to a lasso that is there");
        var n=cast();caught(n,CONTACT);assertEquals(n.impact()+LOOSE+WAIT,n.end(),1e-6);
        // its user is held from the press until the slam, or until the loop got there empty (the server's phase)
        assertEquals(c.impact(),holdEnd(c),1e-6);
        var m=cast();m.missedAt=CONTACT;assertEquals(CONTACT,holdEnd(m),1e-6);
        var b=cast();b.bouncedAt=CONTACT+.05f;assertEquals(CONTACT+.05f,holdEnd(b),1e-6);
        assertEquals(CONTACT+WAIT,holdEnd(cast()),1e-6);
        var fr=cast();caught(fr,CONTACT);fr.freedAt=1.1f;assertEquals(1.1f,holdEnd(fr),1e-6,"let go of as whom it swung is");
        var s=cast();s.stoppedAt=.2f;assertEquals(.2f,holdEnd(s),1e-6);
    }
    /** Whom it caught: from where they stood, yanked up, round twice on the server's own curve, in its time, and down before its user. */
    @Test void whomItCatchesAreSwungOnTheServersCurve(){
        var c=cast();caught(c,CONTACT+.05f);
        assertFalse(swinging(c,c.caughtAt-.01f));assertTrue(swinging(c,c.caughtAt+.01f));
        assertTrue(swinging(c,c.impact()+.05f),"until the server has them where they land");assertFalse(swinging(c,c.impact()+.11f));
        for(float t=c.caughtAt;t<=c.impact();t+=FRAME){
            Vec3d s=swung(c,t);double[] at=StoneFreeRules.lassoAt(0,0,0,c.yaw,c.from.x,c.from.y,c.from.z,(t-c.caughtAt)*20);
            assertEquals(at[0],s.x,1e-9);assertEquals(at[1],s.y,1e-9);assertEquals(at[2],s.z,1e-9);
        }
        assertEquals(0,swung(c,c.caughtAt).distanceTo(c.from),1e-9,"from where they stood");
        // down on the ground before its user, at the swing's middle's right
        Vec3d l=landing(c),f=forward(c.yaw);
        assertEquals(0,swung(c,c.impact()).distanceTo(l),1e-9);
        assertEquals(0,l.y,1e-9,"on the ground");
        assertTrue(l.x*f.x+l.z*f.z>3.5,"before its user: "+(l.x*f.x+l.z*f.z));
        assertEquals(StoneFreeRules.LASSO_HUB,l.x*-f.z+l.z*f.x,1e-6);
        // the stand's swing round them: the hub at its user's right, on the ground
        Vec3d h=hub(c);assertEquals(StoneFreeRules.LASSO_HUB,h.x*-f.z+h.z*f.x,1e-9);assertEquals(0,h.x*f.x+h.z*f.z,1e-9);
        // round and round faster and faster, its angle the server's
        assertEquals(StoneFreeRules.lassoFirst(6,.2),first(c),1e-9);
        assertEquals(0,speed(c,c.caughtAt),1e-6);assertEquals(1,speed(c,c.impact()),1e-6);
        float last=0;for(float t=c.caughtAt;t<=c.impact();t+=FRAME){float v=speed(c,t);assertTrue(v>=last-1e-6);last=v;}
        // held from the catch until a moment after the slam
        assertEquals(0,bound(c,c.caughtAt),1e-6);assertEquals(1,bound(c,c.caughtAt+.1f),1e-6);assertEquals(1,bound(c,c.impact()),1e-6);
        assertTrue(bound(c,c.impact()+.3f)<1e-5,"sprung off them after the slam");
        // let go of in the swing: off them from then
        var fr=cast();caught(fr,CONTACT);fr.freedAt=1.4f;
        assertEquals(1.4f,fr.letGo(),1e-6);assertTrue(bound(fr,1.4f+.3f)<1e-5);assertFalse(swinging(fr,1.41f));
        // stopped after a word of the slam came: let go of as it slams them all the same
        var st=cast();caught(st,CONTACT);st.slammedAt=st.impact()+.05f;assertEquals(st.impact(),st.letGo(),1e-6);
    }
    @Test void itThrowsFromItsUsersFrontRightThenSwingsFromTheMiddleTurningWithThem(){
        var look=new StoneFreeLook();var shape=new GoldRush.Shape();float[] scratch=new float[NAMES.size()];
        var c=cast();caught(c,CONTACT);c.slammedAt=c.impact();
        // as it throws: at its user's front right, facing the way they face
        StoneRushTest.clock(.25f);look.only(IDLE);assertTrue(pose(c,StoneRushTest.clock(.25f),look,shape,scratch));
        assertEquals(OUT,shape.ahead,1e-5);assertEquals(SIDE,shape.side,1e-4);assertEquals(c.yaw,shape.yaw,1e-5);
        // as it swings: at the swing's middle, facing whom it swings
        Vec3d hub=hub(c);
        for(float t=c.caughtAt+.2f;t<=c.impact();t+=FRAME){
            float delta=StoneRushTest.clock(t);look.only(IDLE);pose(c,delta,look,shape,scratch);
            Vec3d at=placed(shape);
            assertEquals(hub.x,at.x,1e-4,"at the swing's middle at "+t);assertEquals(hub.z,at.z,1e-4,"at the swing's middle at "+t);
            double a=angle(c,t),ahead=2*Math.PI*StoneFreeRules.LASSO_LAPS,x=a-(ahead-(LAND-ahead));
            if(x>0)a=Math.min(ahead,a-x*x/(4*(LAND-ahead)));
            assertEquals(0,MathHelper.wrapDegrees(shape.yaw-(float)(c.yaw+Math.toDegrees(a))),1e-3,"facing whom it swings (then where they land) at "+t);
            assertEquals(HIGH,shape.raise,1e-5);
        }
        // (2.210.0) the stances, its whole body in each: wound up and its arm whipped out ahead; a hammer thrower's haul,
        // sat back deeper the faster they go; heaved up over its head; brought down; back to its guard
        float[] w=new float[NAMES.size()];
        float most=0;
        for(float t=0;t<=4;t+=FRAME){
            java.util.Arrays.fill(w,0);stances(c,t,w);
            float sum=0;for(int i=0;i<w.length;i++){assertTrue(w[i]>=-1e-5,NAMES.get(i)+" at "+t);sum+=w[i];}
            assertEquals(1,sum,1e-4,"at "+t);
            for(int i=0;i<w.length;i++)if(!cast(i))assertEquals(0,w[i],1e-6,NAMES.get(i)+" is none of the cast's");
            most=Math.max(most,w[LASSO_HEAVE]);
        }
        java.util.Arrays.fill(w,0);stances(c,0,w);assertEquals(1,w[GUARD],1e-5,"from its guard");
        java.util.Arrays.fill(w,0);stances(c,.06f,w);assertTrue(w[LASSO_WIND]>.5f,"wound up first: "+w[LASSO_WIND]);
        java.util.Arrays.fill(w,0);stances(c,.2f,w);assertTrue(w[LASSO_THROW]>.99f,"its arm whipped out as it throws: "+w[LASSO_THROW]);
        java.util.Arrays.fill(w,0);stances(c,c.caughtAt+.25f,w);assertTrue(w[LASSO_SWING]>.99f,"hauling as it has just caught them: "+w[LASSO_SWING]);
        java.util.Arrays.fill(w,0);stances(c,c.impact()-1f,w);assertTrue(w[LASSO_SWING]+w[LASSO_SPIN]>.99f,"all through the swing");
        java.util.Arrays.fill(w,0);stances(c,c.impact()-.6f,w);assertTrue(w[LASSO_SPIN]>w[LASSO_SWING],"sat back deeper the faster they go");
        assertTrue(most>.9f,"heaved up over its head: "+most);
        java.util.Arrays.fill(w,0);stances(c,c.impact(),w);assertTrue(w[LASSO_SLAM]>.99f,"brought down as it slams them: "+w[LASSO_SLAM]);
        java.util.Arrays.fill(w,0);stances(c,c.impact()+.61f,w);assertEquals(1,w[GUARD],1e-4,"back in its guard");
        assertTrue(c.impact()+.61f<c.end()+LINGER,"back in its guard before it goes back beside its user");
        // its fists: its right out ahead as it throws; both together before it as it hauls; over its head; down before it
        float[][][] fists=StoneRush.fists();
        assertTrue(fists[LASSO_THROW][1][0]>fists[GUARD][1][0]+.2f,"out ahead: "+fists[LASSO_THROW][1][0]);
        for(int i:new int[]{LASSO_SWING,LASSO_SPIN}){
            assertTrue(fists[i][1][0]>.05f&&fists[i][0][0]>.05f,"both before it: "+NAMES.get(i));
            assertTrue(dist(fists[i][0],fists[i][1])<.6f,"close together: "+NAMES.get(i)+" "+dist(fists[i][0],fists[i][1]));
        }
        assertTrue(fists[LASSO_HEAVE][1][2]>fists[GUARD][1][2]+.5f,"over its head: "+fists[LASSO_HEAVE][1][2]);
        assertTrue(fists[LASSO_SLAM][1][2]<fists[GUARD][1][2]&&fists[LASSO_SLAM][1][0]>fists[GUARD][1][0],"down before it");
        // catching no one: never swung, back in its guard as its loop comes home
        var m=cast();m.missedAt=CONTACT;
        for(float t=0;t<=3;t+=FRAME){java.util.Arrays.fill(w,0);stances(m,t,w);assertEquals(0,w[LASSO_SWING]+w[LASSO_SPIN]+w[LASSO_HEAVE]+w[LASSO_SLAM],1e-6);}
        java.util.Arrays.fill(w,0);stances(m,CONTACT+.61f,w);assertEquals(1,w[GUARD],1e-4);
        // let go of in the swing: back in its guard a moment after, never brought down
        var f=cast();caught(f,CONTACT);f.freedAt=1.2f;
        java.util.Arrays.fill(w,0);stances(f,1.2f+.41f,w);assertEquals(1,w[GUARD],1e-4);
        for(float t=1.2f;t<=4;t+=FRAME){java.util.Arrays.fill(w,0);stances(f,t,w);assertEquals(0,w[LASSO_SLAM],1e-6,"no slam at "+t);}
        // its aura: as it throws, through the swing, brightest at the slam
        assertEquals(0,glow(c,0),1e-6);assertTrue(glow(c,.13f)>.5f);assertTrue(glow(c,c.impact()-.05f)>.6f);
        assertTrue(glow(c,c.impact()+.02f)>.9f);assertTrue(glow(c,c.impact()+1.5f)<.01f);
        assertTrue(glow(c,c.caughtAt+.3f)<glow(c,c.impact()-.2f),"brighter the faster it goes");
    }
    static boolean cast(int stance){
        return stance==GUARD||stance==LASSO_WIND||stance==LASSO_THROW||stance==LASSO_SWING||stance==LASSO_SPIN||stance==LASSO_HEAVE||stance==LASSO_SLAM;
    }
    static float dist(float[] a,float[] b){float x=a[0]-b[0],y=a[1]-b[1],z=a[2]-b[2];return (float)Math.sqrt(x*x+y*y+z*z);}
    /** (2.210.0) Whom it catches: arms pinned, legs kicking, never a jump; let go of in their own time. */
    @Test void whomItCatchesKickInItWithoutAJump(){
        var c=cast();caught(c,CONTACT);c.slammedAt=c.impact();
        MotionPose last=null;var still=new MotionPose();
        for(float t=0;t<=c.impact()+LIE+RISE+.3f;t+=FRAME){
            var p=limbs(c,still,t,t+3);
            for(float[] j:p.joint)for(float x:j)assertTrue(Float.isFinite(x)&&Math.abs(x)<120,"a joint at "+x+" degrees at "+t);
            if(last!=null)for(int i=0;i<6;i++)for(int k=0;k<3;k++)assertTrue(Math.abs(p.joint[i][k]-last.joint[i][k])<20,"a joint jumps at "+t+": "+i+"/"+k);
            last=p;
        }
        // their arms pinned (as the thread pins them on the arm) as it swings them
        float t=c.caughtAt+.6f;
        var p=limbs(c,still,t,4);var arms=StoneSever.tied(StoneFreeRules.ARM,4,1);
        assertArrayEquals(arms.joint[MotionPose.RIGHT_ARM],p.joint[MotionPose.RIGHT_ARM],1e-4f);
        assertArrayEquals(arms.joint[MotionPose.LEFT_ARM],p.joint[MotionPose.LEFT_ARM],1e-4f);
        // and, long after they have got up, as they were
        var after=limbs(c,still,c.impact()+LIE+RISE+.4f,9);
        for(int i=0;i<6;i++)assertArrayEquals(still.joint[i],after.joint[i],1e-6f);
    }
    /** (2.210.0) Whom it swings flung out flat the faster they go, over its user's head and down on their back, then up: never a jump. */
    @Test void whomItSwingsAreFlungOutFlatAndSlammedDownOnTheirBacks(){
        var c=cast();caught(c,CONTACT);c.slammedAt=c.impact();
        var tr=new Turn();float height=1.95f;
        assertFalse(turned(c,height,c.caughtAt-.01f,tr),"not before it catches them");
        org.joml.Quaternionf was=null;float flattest=0;
        for(float t=c.caughtAt;t<=c.impact()+LIE+RISE+.1f;t+=FRAME){
            boolean on=turned(c,height,t,tr);
            var q=on?new org.joml.Quaternionf(tr.q):new org.joml.Quaternionf();
            if(was!=null){
                float step=(float)Math.toDegrees(2*Math.acos(Math.min(1,Math.abs(was.dot(q)))));
                assertTrue(step<32,"they turn "+step+" degrees in a frame at "+t);
            }
            was=q;
            if(t<c.impact()-.4f)flattest=Math.max(flattest,tipped(q));
            assertTrue(!on||(tr.drop>=-.25f&&tr.drop<=height*HELD),"lowered "+tr.drop+" at "+t);
        }
        assertTrue(flattest>.9f,"flung out flat at its fastest: "+flattest);
        assertTrue(turned(c,height,c.impact()+.35f,tr)&&tipped(tr.q)>.97f,"flat on the ground: "+tipped(tr.q));
        assertEquals(height*HELD-FLAT,tr.drop,.05,"lying on it");
        assertFalse(turned(c,height,c.impact()+LIE+RISE+.01f,tr),"up again");
        // let go of in the swing: falling back upright, never slammed down
        var f=cast();caught(f,CONTACT);f.freedAt=1.2f;
        assertTrue(turned(f,height,1.21f,tr));
        assertFalse(turned(f,height,1.2f+.36f,tr),"upright again");
    }
}
