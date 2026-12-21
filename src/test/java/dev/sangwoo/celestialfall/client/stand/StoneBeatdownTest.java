package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.stand.StandBeatdown.Body;
import dev.sangwoo.celestialfall.stand.StoneFreeLook;
import dev.sangwoo.celestialfall.stand.StoneFreeRules;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.stand.StoneFreeStance.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Stone Free's beatdown as it is drawn (G, 2.212.0, user request: "이제 G스킬 비트다운을 만들자 내가 아이디어가 생각이 안
 * 나서 그러는데 이 영상을 참고해서 너가 창작해서 비트다운을 만들어줘"; the storyboard asked and answered: "이대로",
 * "꿰매 붙이기만, 바로 풀림", "크레이지 다이아몬드와 같게", "영상 소리를 쓰는데 자연스럽게"): its stand smooth at 60 fps
 * through its opening punch (met, no one there, stopped short) and its cutscene (to its end, cut short at any moment, its
 * cutscene's word heard late); the one struck knocked back, beaten, thrown up, yanked down and sewn to the wall (or the
 * ground) behind them, never with a jump, sewn snug against it; its threads out of its hand, round them and into what
 * they are sewn to; its camera's shots steady within each and clear of every body; its moments the server's, and the
 * clip's sound over before it is over.
 */
class StoneBeatdownTest {
    static final float FRAME=1/60f;
    static final UUID USER=new UUID(31,32),VICTIM=new UUID(33,34);
    static final float LANDS=StoneBeatdown.LANDS,FINAL=StoneBeatdown.FINAL,FLIGHT=StoneBeatdown.FLIGHT,YANK=StoneBeatdown.YANK,SLAM=StoneBeatdown.SLAM,END=StoneBeatdown.END;

    /** Sets this client's clock to {@code t} seconds on a beatdown heard at its start; returns the frame's part of a tick. */
    static float clock(float t){long whole=(long)Math.floor(t*20+1e-4);StoneBeatdown.ticks=whole;return Math.max(0,t*20-whole);}
    /** An opening punch begun at {@code start}, heard at once, its user facing {@code yaw}, the first one in its way {@code aim} blocks ahead. */
    static StoneBeatdown.Beat punch(float yaw,long start,float aim){StoneBeatdown.ticks=0;return new StoneBeatdown.Beat(USER,start,0,yaw,aim);}
    /**
     * One that struck someone standing three blocks ahead on flat ground: its cutscene as the server tells it (knocked a
     * little further back; sewn to a wall {@code wall} blocks on past where they are held, their back to it, as
     * StoneFreeBeatdown.sewnAt has them; NaN: no wall, on the ground further on).
     */
    static StoneBeatdown.Beat scene(float yaw,long start,double wall){
        var b=punch(yaw,start,2.7f);
        b.scene=true;b.sceneAt=LANDS;b.landedAt=LANDS;b.victim=20;b.victimId=VICTIM;b.met=20;
        b.from=new Vec3d(4,64,-7);b.victimFrom=b.at(b.from,3,0,0);
        b.hold=b.at(b.from,StoneFreeRules.beatHold(3),0,0);
        if(Double.isNaN(wall)){b.pin=b.at(b.hold,StoneFreeRules.BEAT_FLY_GROUND,0,0);b.normal=new Vec3d(0,1,0);}
        else{b.pin=b.at(b.hold,wall-.3-StoneFreeRules.BEAT_FLY_GAP,0,0);b.normal=b.f.multiply(-1).normalize();}
        b.damage=60;
        return b;
    }

    // ───────────────────────────── the stand ─────────────────────────────

    /** Runs a beatdown frame by frame from the stand at rest beside its user; no bone, arm, place or lean jumps, and it is back at rest at the end. */
    private void watch(StoneBeatdown.Beat b,float until,float sceneHeard,String what)throws Exception{
        var names=StoneFreeMotionTest.bones();var poses=new StoneFreePoses();var look=new StoneFreeLook();var shape=new GoldRush.Shape();
        float[] scratch=new float[NAMES.size()],p=new float[6];float[][] last=new float[names.size()][];
        float armL=1,armR=1,engage=0,ahead=Float.NaN,raise=Float.NaN,lean=0,glow=0;boolean shown=false,scene=b.scene;
        if(!Float.isNaN(sceneHeard))b.scene=false;
        Vec3d home=b.from==null?Vec3d.ZERO:b.from;
        float most=Math.max(StoneBeatdown.PUNCH_ARMS,Math.max(StoneBeatdown.RUSH_ARMS,StoneBeatdown.FINAL_ARMS))*(1+StoneRush.STRETCH+DiamondRushHits.HEAVY_DRIVE)+1e-4f;
        for(float t=0;t<=until;t+=FRAME){
            float delta=clock(t);
            if(!Float.isNaN(sceneHeard)&&t>=sceneHeard&&!b.scene){b.scene=scene;b.sceneAt=Math.max(LANDS,t);}
            look.only(IDLE);look.armL=look.armR=1;
            boolean on=StoneBeatdown.pose(b,delta,look,shape,scratch,home);shown|=on;
            if(!on)shape.engage=0;
            float sum=0;for(float w:look.weights){assertTrue(w>=-1e-5,what+" at "+t);sum+=w;}
            assertEquals(1,sum,1e-4,"weights at "+t+" ("+what+")");
            for(int k=0;k<names.size();k++){
                poses.blend(names.get(k),look,t,p);
                if(last[k]!=null)assertTrue(DiamondRushTest.turn(last[k],p)<45,names.get(k)+" turns "+DiamondRushTest.turn(last[k],p)+" degrees in a frame at "+t+" ("+what+")");
                if(last[k]!=null)for(int i=3;i<6;i++)assertTrue(Math.abs(p[i]-last[k][i])<2.2f,names.get(k)+" moves "+(p[i]-last[k][i])+" units in a frame at "+t+" ("+what+")");
                last[k]=p.clone();
            }
            assertTrue(look.armL>=1-1e-4&&look.armL<=most&&look.armR>=1-1e-4&&look.armR<=most,"arms "+look.armL+"/"+look.armR+" at "+t+" ("+what+")");
            assertTrue(Math.abs(look.armL-armL)<.08&&Math.abs(look.armR-armR)<.08,"an arm jumps in size at "+t+" ("+what+"): "+armL+"/"+armR+" to "+look.armL+"/"+look.armR);
            assertTrue(Math.abs(shape.engage-engage)<.25,"it jumps round at "+t+" ("+what+"): "+engage+" to "+shape.engage);
            if(on&&!Float.isNaN(ahead)&&shape.engage>.05f){
                assertTrue(Math.abs(shape.ahead-ahead)<.2,"it jumps "+(shape.ahead-ahead)+" along its way at "+t+" ("+what+")");
                assertTrue(Math.abs(shape.raise-raise)<.06,"it jumps "+(shape.raise-raise)+" up at "+t+" ("+what+")");
            }
            float l=StoneBeatdown.lean(b,t),g=StoneBeatdown.glow(b,t);
            assertTrue(Math.abs(l-lean)<4.5f,"it leans "+(l-lean)+" degrees in a frame at "+t+" ("+what+")");
            // (its aura flares with a blow as it lands, over a frame or two; never drops in one)
            assertTrue(g-glow<.5f&&glow-g<.12f,"its aura jumps "+(g-glow)+" at "+t+" ("+what+")");
            armL=look.armL;armR=look.armR;engage=shape.engage;lean=l;glow=g;
            if(on){ahead=shape.ahead;raise=shape.raise;}else ahead=raise=Float.NaN;
        }
        assertTrue(shown,what);
        assertEquals(0,engage,.02,"back at its user's shoulder ("+what+")");assertEquals(1,armL,.01);assertEquals(1,armR,.01);
        assertEquals(1,look.weights[IDLE],.02,"at rest again ("+what+")");
        assertEquals(0,lean,.01);
    }
    @Test void itsCutsceneToItsEndIsSmoothAt60fps()throws Exception{
        for(long start:new long[]{1000,1037,2211})watch(scene((start%7)*50-170,start,6),END+.6f,Float.NaN,"to its end against a wall, from "+start);
        watch(scene(75,1500,Double.NaN),END+.6f,Float.NaN,"to its end on the ground");
        var b=scene(30,1000,4);b.killed=true;watch(b,END+.6f,Float.NaN,"killed by it");
    }
    @Test void cutShortAtAnyMomentItGoesBackWithoutAJump()throws Exception{
        for(float end:new float[]{.95f,1.35f,1.6f,2.1f,2.9f,3.5f,3.6f,4.6f,5.5f,6.2f,6.45f,6.56f,6.7f,7.4f,7.8f,8.1f,8.8f,8.95f,9.4f,10.2f}){
            var b=scene(-40,1000,5);b.ended=end;b.cut=true;
            watch(b,end+1.2f,Float.NaN,"cut short at "+end);
        }
    }
    @Test void itsOpeningPunchMetOrNotOrStoppedShortIsSmooth()throws Exception{
        watch(punch(0,500,2.7f),StoneBeatdown.GUARDED+1f,Float.NaN,"nothing came of it");
        watch(punch(90,501,Float.NaN),StoneBeatdown.GUARDED+1f,Float.NaN,"no one in its way");
        var broke=punch(10,502,2f);broke.landedAt=LANDS;broke.met=3;broke.broke=true;
        watch(broke,StoneBeatdown.GUARDED+1f,Float.NaN,"a guard broken");
        for(float s:new float[]{.05f,.3f,.55f,.78f,1.1f}){var b=punch(45,503,2.7f);b.stopped=s;watch(b,s+1.2f,Float.NaN,"stopped short at "+s);}
    }
    @Test void itsCutscenesWordHeardLateTakesOverWithoutAJump()throws Exception{
        for(float late:new float[]{.05f,.15f,.3f})watch(scene(0,1000,6),END+.6f,LANDS+late,"its word "+late+" s late");
    }

    /**
     * (2.215.0, the user: "아직 너무 모션이 부자연스러워 그리고 전체적으로 너무너무 이상해", what was off: "사용자·스탠드가 굳어
     * 있음") Its user never jumps from one frame to the next at 60 fps (a blow thrown with its stand the quickest), and is
     * never still through ③, ⑤ and ⑥ (and ⑩ until 2.219.0): in every half second there their torso and their head
     * move; nor is its stand leaning in on them through ③ (its head turning and its float rising and sinking).
     */
    @Test void itsUserAndItsStandActWithoutAJumpAndAreNeverStill()throws Exception{
        dev.sangwoo.celestialfall.combat.MotionPose last=null;
        for(float t=LANDS+.05f;t<END;t+=FRAME){
            var p=StoneBeatdown.user(t);
            if(last!=null){
                for(int i=0;i<6;i++)for(int k=0;k<3;k++){
                    float d=Math.abs(MathHelper.wrapDegrees(p.joint[i][k]-last.joint[i][k]));
                    assertTrue(d<(i==2||i==3?25:12),"its user's joint "+i+"."+k+" turns "+d+" degrees in a frame at "+t);
                }
                for(int i=0;i<2;i++)assertTrue(Math.abs(p.elbow[i]-last.elbow[i])<15&&Math.abs(p.knee[i]-last.knee[i])<8,"an elbow or a knee jumps at "+t);
                assertTrue(Math.abs(p.shift-last.shift)<.2&&Math.abs(p.bob-last.bob)<.2&&Math.abs(p.lean-last.lean)<.2,"their hips jump at "+t);
            }
            last=p;
        }
        float[][] scenes={{StoneBeatdown.NAME,StoneBeatdown.EYES},{StoneBeatdown.RUSH,StoneBeatdown.RUSH2},{StoneBeatdown.SIDE_FROM,StoneBeatdown.DRAW}};
        for(float[] scene:scenes)for(float a=scene[0];a+.5f<=scene[1]+1e-4f;a+=.25f){
            float[] lo={1e9f,1e9f,1e9f,1e9f},hi={-1e9f,-1e9f,-1e9f,-1e9f};
            for(float t=a;t<=a+.5f;t+=FRAME){
                var p=StoneBeatdown.user(t);
                float[] v={p.joint[1][0],p.joint[1][2],p.joint[0][0],p.joint[0][1]};
                for(int i=0;i<4;i++){lo[i]=Math.min(lo[i],v[i]);hi[i]=Math.max(hi[i],v[i]);}
            }
            assertTrue(hi[0]-lo[0]+hi[1]-lo[1]>1.2f,"its user's torso still from "+a+": "+(hi[0]-lo[0])+", "+(hi[1]-lo[1]));
            assertTrue(hi[2]-lo[2]+hi[3]-lo[3]>2f,"its user's head still from "+a+": "+(hi[2]-lo[2])+", "+(hi[3]-lo[3]));
        }
        var names=StoneFreeMotionTest.bones();var poses=new StoneFreePoses();var look=new StoneFreeLook();var shape=new GoldRush.Shape();
        float[] scratch=new float[NAMES.size()],p=new float[6];
        assertTrue(names.contains("head")&&names.contains("root"));
        for(double wall:new double[]{6,Double.NaN}){
            var b=scene(20,1000,wall);
            for(float[] scene:new float[][]{{StoneBeatdown.LEANED,StoneBeatdown.EYES}})for(float a=scene[0];a+.5f<=scene[1]+1e-4f;a+=.25f){
                float[] headLo={1e9f,1e9f},headHi={-1e9f,-1e9f};float upLo=1e9f,upHi=-1e9f;
                for(float t=a;t<=a+.5f;t+=FRAME){
                    float delta=clock(t);
                    look.only(IDLE);look.armL=look.armR=1;
                    assertTrue(StoneBeatdown.pose(b,delta,look,shape,scratch,b.from));
                    poses.blend("head",look,t,p);for(int i=0;i<2;i++){headLo[i]=Math.min(headLo[i],p[i]);headHi[i]=Math.max(headHi[i],p[i]);}
                    poses.blend("root",look,t,p);upLo=Math.min(upLo,p[4]);upHi=Math.max(upHi,p[4]);
                }
                float head=headHi[0]-headLo[0]+headHi[1]-headLo[1];
                assertTrue(head>1.5f,"its stand's head still from "+a+" (wall "+wall+"): "+head);
                assertTrue(upHi-upLo>.25f,"its stand's float still from "+a+" (wall "+wall+"): "+(upHi-upLo));
            }
        }
    }

    // ───────────────────────────── the one struck ─────────────────────────────

    /**
     * Knocked back off the opening blow, beaten through the rush, thrown up off the last blow, yanked down into what they
     * are sewn to and sewn there, never with a jump: their feet never more than a step a frame (the yank's last frames
     * the most: faster and faster), never turned through more than a blow's snap in a frame.
     */
    @Test void theyAreKnockedThrownYankedAndSewnWithoutAJump(){
        for(double wall:new double[]{3,5.5,7.9,Double.NaN})for(long start:new long[]{1000,1011,77777}){
            var b=scene(start%360,start,wall);
            Body last=null;double fastest=0;
            for(float t=LANDS-.04f;t<END;t+=FRAME){
                clock(t);Body v=StoneBeatdown.victim(b,t);
                if(last!=null){
                    double moved=v.feet().distanceTo(last.feet());
                    // (the yank's last frames the fastest; thrown off the last blow, quick off its fist)
                    boolean yanked=t>YANK&&t<=SLAM+FRAME,thrown=t>FLIGHT&&t<FLIGHT+.2f;
                    assertTrue(moved<(yanked?.9:thrown?.45:.3),"their feet jump "+moved+" at "+t+" (wall "+wall+")");
                    if(yanked)fastest=Math.max(fastest,moved);
                    float dl=Math.abs(MathHelper.wrapDegrees(v.lean()-last.lean()));
                    // (a blow snaps them back over a frame or two)
                    assertTrue(dl<32&&Math.abs(v.roll()-last.roll())<25&&Math.abs(v.spin()-last.spin())<25,"they jerk too far in a frame at "+t+": "+dl);
                    float df=Math.abs(MathHelper.wrapDegrees(StoneBeatdown.facing(b,t)-StoneBeatdown.facing(b,t-FRAME)));
                    assertTrue(df<15,"they swing round "+df+" degrees in a frame at "+t);
                }
                // never through the ground before they are sewn to it (it is flat here): their feet's end, nor their head's
                if(t<SLAM){
                    float facing=StoneBeatdown.facing(b,t);
                    double low=Math.min(StoneBeatdown.onBody(v,facing,0,0,0).y,StoneBeatdown.onBody(v,facing,0,1.8,0).y);
                    assertTrue(low>b.from.y-.05,"through the ground at "+t+": "+(low-b.from.y));
                }
                last=v;
            }
            assertTrue(fastest>.2,"yanked down hard: "+fastest+" a frame at the most");
            assertEquals(0,b.victimFrom.distanceTo(StoneBeatdown.victim(b,LANDS).feet()),1e-6,"where they stood as it lands");
            // thrown up and along the blow, at the top before the threads have them
            Body top=StoneBeatdown.victim(b,StoneBeatdown.SPIRAL,false);
            assertTrue(top.feet().y>b.hold.y+StoneBeatdown.RISE_LEAST-.2,"thrown up: "+(top.feet().y-b.hold.y));
            assertTrue(top.feet().subtract(b.hold).dotProduct(b.f)>.3,"along the blow");
            // sewn: against the wall, their middle snug to its face (their back on it); on the ground, flat on their back
            for(float t=SLAM+.15f;t<END;t+=.1f){
                Body v=StoneBeatdown.victim(b,t,false);
                if(b.wall()){
                    double off=v.feet().subtract(StoneBeatdown.wallAt(b)).dotProduct(b.normal);
                    assertEquals(StoneBeatdown.SNUG,off,StoneBeatdown.PRESSED+1e-6,"off the wall at "+t);
                    assertTrue(v.lean()>2&&v.lean()<9,"upright against it: "+v.lean());
                    // their back's at the wall's face, not in front of it and not through it
                    Vec3d back=StoneBeatdown.onBody(v,StoneBeatdown.facing(b,t),0,1.1,-.13);
                    double behind=back.subtract(StoneBeatdown.wallAt(b)).dotProduct(b.normal);
                    assertTrue(behind>-.08&&behind<.12,"their back "+behind+" off its face at "+t);
                    assertEquals(0,MathHelper.wrapDegrees(StoneBeatdown.facing(b,t)-b.sewnYaw()),1e-3,"facing out of it");
                }else{
                    assertEquals(90,v.lean(),1e-6,"flat on their back");
                    Vec3d chest=StoneBeatdown.onBody(v,StoneBeatdown.facing(b,t),0,1.1,0);
                    assertTrue(chest.y-b.pin.y>.1&&chest.y-b.pin.y<.45,"lying on the ground: "+(chest.y-b.pin.y));
                }
            }
        }
    }

    /**
     * (2.217.0, the user's notes on the clip's G: "상대가 얼굴부터 철창으로 끌려가야 해", "상체가 먼저 도착하고 무릎과 발은
     * 뒤로", "골반과 다리는 더 나아갔다가") On its cutscene's camera they are yanked from where they hang into the fence,
     * facing its user, their head and chest first, never with a jump; their face stopped on it (never through it); their
     * hips going on after it; hanging there, never through the ground.
     */
    @Test void onItsCameraTheyAreYankedFaceFirstIntoTheFence(){
        for(double wall:new double[]{3,5.5,7.9,Double.NaN})for(long start:new long[]{1000,1011,77777}){
            var b=scene(start%360,start,wall);float facing=b.yaw+180;
            assertTrue(StoneBeatdown.gate(b,YANK).feet().distanceTo(StoneBeatdown.victim(b,YANK-1e-4f,false).feet())<.05,"from where they hang");
            Body last=null;
            for(float t=YANK;t<END;t+=FRAME){
                Body v=StoneBeatdown.gate(b,t);
                // (cut to the hall at WIDE: they may be anywhere in the new shot)
                if(last!=null&&!(t-FRAME<StoneBeatdown.WIDE&&t>=StoneBeatdown.WIDE)){
                    double moved=v.feet().distanceTo(last.feet());
                    assertTrue(moved<(t<=SLAM+FRAME?.9:.3),"they jump "+moved+" at "+t+" (wall "+wall+")");
                    assertTrue(Math.abs(v.lean()-last.lean())<20,"they jerk "+(v.lean()-last.lean())+" degrees at "+t);
                }
                Vec3d face=StoneBeatdown.onBody(v,facing,0,StoneBeatdown.EYES_UP,StoneBeatdown.FACE_FRONT);
                assertTrue(along(b,face)>.03,"their face through the fence at "+t+": "+along(b,face));
                double low=Math.min(StoneBeatdown.onBody(v,facing,0,0,0).y,StoneBeatdown.onBody(v,facing,0,1.8,0).y);
                assertTrue(low>b.from.y-.05,"through the ground at "+t+": "+(low-b.from.y));
                if(t>=SLAM&&t<SLAM+.4f)assertEquals(StoneBeatdown.GATE_ALONG,along(b,face),.05,"their face held on the fence at "+t);
                last=v;
            }
            // head and chest first: their head nearer the fence than their hips as they come
            Body in=StoneBeatdown.gate(b,SLAM-.03f);
            assertTrue(along(b,StoneBeatdown.onBody(in,facing,0,1.6,0))<along(b,StoneBeatdown.onBody(in,facing,0,.8,0))-.2,"their head first");
            // their hips going on after their face is stopped
            Body hit=StoneBeatdown.gate(b,SLAM),on=StoneBeatdown.gate(b,SLAM+.06f);
            assertTrue(along(b,StoneBeatdown.onBody(on,facing,0,.9,0))<along(b,StoneBeatdown.onBody(hit,facing,0,.9,0))-.05,"their hips going on");
        }
    }

    // ───────────────────────────── its threads ─────────────────────────────

    /**
     * Its threads: each out of its hand to them, its coil wound round them from where it meets them, drawn tight as they
     * hang and sprung off them once they are slammed in, never with a jump off where they are; then sewn to what they are
     * sewn to, every stitch's ends in it and none of it through it.
     */
    @Test void itsThreadsGoOutOfItsHandRoundThemAndIntoWhatTheyAreSewnTo(){
        for(double wall:new double[]{4,7,Double.NaN}){
            var b=scene(wall==4?20:-130,1000,wall);
            for(int i=0;i<StoneBeatdownRender.THREADS;i++){
                float from=StoneBeatdownRender.from(b,i);
                Vec3d[] last=new Vec3d[9];Vec3d lastBody=null;
                for(float t=StoneBeatdownRender.leaves(i);t<SLAM+.4f;t+=FRAME){
                    Body v=StoneBeatdown.victim(b,t);float facing=StoneBeatdown.facing(b,t);
                    Vec3d hand=StoneBeatdownRender.hand(b,t),to=StoneBeatdownRender.coil(b,i,0,t,v,facing,from);
                    assertEquals(0,StoneBeatdownRender.cord(b,i,0,t,hand,to).distanceTo(hand),1e-9,"out of its hand");
                    if(StoneBeatdownRender.flown(i,t)>=1)assertTrue(StoneBeatdownRender.cord(b,i,1,t,hand,to).distanceTo(to)<.2,"its thread on its coil at "+t);
                    Vec3d body=StoneBeatdown.onBody(v,facing,0,v.pivot(),0);
                    double moved=lastBody==null?0:body.distanceTo(lastBody);
                    for(int k=0;k<=8;k++){
                        Vec3d c=StoneBeatdownRender.coil(b,i,k/8f,t,v,facing,from);
                        // round them: within reach of their middle
                        assertTrue(c.distanceTo(body)<1.8,"coil "+i+" "+c.distanceTo(body)+" off them at "+t);
                        if(last[k]!=null)assertTrue(c.distanceTo(last[k])<moved+.25,"coil "+i+" jumps "+c.distanceTo(last[k])+" at "+t);
                        last[k]=c;
                    }
                    lastBody=body;
                }
            }
            // sewn: every stitch's ends just into what they are sewn to, none of it behind its face
            Vec3d o=StoneBeatdownRender.surface(b),n=StoneBeatdownRender.out(b);
            for(float t=StoneBeatdownRender.sewnFrom(0);t<END;t+=.05f){
                Body v=StoneBeatdown.victim(b,t);float facing=StoneBeatdown.facing(b,t);
                for(int j=0;j<StoneBeatdownRender.STITCHES;j++){
                    for(int k=0;k<=10;k++){
                        Vec3d q=StoneBeatdownRender.stitch(b,j,k/10f,v,facing);
                        double d=q.subtract(o).dotProduct(n);
                        if(k==0||k==10)assertEquals(-.01,d,1e-5,"stitch "+j+"'s end into it");
                        else assertTrue(d>=.01-1e-6,"stitch "+j+" through it at "+k/10f+": "+d);
                        // and on them: near their body
                        assertTrue(q.distanceTo(StoneBeatdown.onBody(v,facing,0,v.pivot(),0))<1.6,"stitch "+j+" off them");
                    }
                }
            }
            for(int j=1;j<StoneBeatdownRender.STITCHES;j++)assertTrue(StoneBeatdownRender.sewnFrom(j)>StoneBeatdownRender.sewnFrom(j-1),"one after another");
            assertTrue(StoneBeatdownRender.sewnFrom(StoneBeatdownRender.STITCHES-1)+.085f<END,"all sewn before it is over");
        }
    }

    // ───────────────────────────── its camera ─────────────────────────────

    /** Its shots: each steady within itself (its eye, what it looks at and its lens a little at a time), its eye never in a body. */
    @Test void itsShotsAreSteadyWithinEachAndClearOfTheBodies(){
        for(double wall:new double[]{3.5,6,Double.NaN})for(float yaw:new float[]{0,135,-60}){
            var b=scene(yaw,1000,wall);
            StoneBeatdown.Shot last=null;int cut=-1;
            for(float t=LANDS;t<END;t+=FRAME){
                var s=StoneBeatdown.at(b,t);
                int c=0;while(c+1<StoneBeatdown.CUTS.length&&t>=StoneBeatdown.CUTS[c+1])c++;
                if(last!=null&&c==cut){
                    assertTrue(s.eye().distanceTo(last.eye())<.3,"the eye jumps "+s.eye().distanceTo(last.eye())+" at "+t+" (shot "+c+")");
                    Vec3d a=s.look().subtract(s.eye()).normalize(),z=last.look().subtract(last.eye()).normalize();
                    double turned=Math.toDegrees(Math.acos(MathHelper.clamp(a.dotProduct(z),-1,1)));
                    assertTrue(turned<6,"it swings "+turned+" degrees in a frame at "+t+" (shot "+c+")");
                    assertTrue(Math.abs(s.fov()-last.fov())<1.5,"its lens jumps at "+t);
                }
                // clear of them, of its user and of the stand, as its camera draws them ((2.214.0) the stand at its user's
                // shoulder in ⑥, not at all in ⑦ ⑧; (2.217.0) its user and its stand in the cell, the one struck yanked into
                // its fence from the yank on)
                Body v=drawn(b,t);float facing=drawnFacing(b,t);
                for(double up:new double[]{.3,.9,1.5})assertTrue(s.eye().distanceTo(StoneBeatdown.onBody(v,facing,0,up,0))>.45,"in them at "+t+" (shot "+c+")");
                Vec3d user=StoneBeatdown.framedUser(b,t,b.from);
                assertTrue(Math.hypot(s.eye().x-user.x,s.eye().z-user.z)>.4||s.eye().y>user.y+2.1,"in its user at "+t+" (shot "+c+")");
                Vec3d stand=StoneBeatdown.framedFeet(b,t,1,b.from);
                if(stand!=null)assertTrue(s.eye().distanceTo(stand.add(0,1.1,0))>.45,"in the stand at "+t+" (shot "+c+")");
                else assertTrue(t>=StoneBeatdown.FLY&&t<StoneBeatdown.WIDE,"the stand left out at "+t);
                // (2.214.0) ⑦ ⑧ from in front of them all the way: they in the middle of the frame, facing it
                if(t>=StoneBeatdown.FLY&&t<YANK){
                    // (their middle: the shot looks up them from their hips to their chest, tilting up after them)
                    Vec3d at=StoneBeatdown.onBody(v,facing,0,StoneBeatdown.MIDDLE,0).subtract(s.eye()).normalize(),look=s.look().subtract(s.eye()).normalize();
                    double off=Math.toDegrees(Math.acos(MathHelper.clamp(at.dotProduct(look),-1,1)));
                    assertTrue(off<s.fov()*.4,"they are "+off+" degrees off the middle at "+t);
                    assertTrue(look.dotProduct(b.f)>.9,"not from in front of them at "+t);
                }
                last=s;cut=c;
            }
        }
    }

    /**
     * (2.214.0) The clip's shots: through the rush the stand stands at its user's right front, turned in to the one it
     * pounds (its fists' way at them); ⑥ on its camera it stands at its user's left shoulder; (2.219.0) ⑨ its last, its
     * user drawn in the cell until it is over (before, ⑩, the two faces).
     */
    @Test void itsShotsAreTheClips(){
        for(double wall:new double[]{3.5,6,Double.NaN})for(float yaw:new float[]{0,135,-60}){
            var b=scene(yaw,1000,wall);
            float t=(StoneBeatdown.FISTS_FROM+StoneBeatdown.DRAW)/2;
            Vec3d feet=StoneBeatdown.standFeet(b,t,1);
            assertTrue(feet.subtract(b.from).dotProduct(b.r)>StoneBeatdown.RUSH_SIDE-.05,"the stand at its user's right through the rush");
            Vec3d way=Vec3d.fromPolar(0,StoneBeatdown.standYaw(b,t)),to=b.hold.subtract(feet);to=new Vec3d(to.x,0,to.z).normalize();
            assertTrue(way.dotProduct(to)>.995,"turned in to them through the rush: "+Math.toDegrees(Math.acos(Math.min(1,way.dotProduct(to)))));
            Vec3d side=StoneBeatdown.framedFeet(b,(StoneBeatdown.SIDE_FROM+StoneBeatdown.DRAW)/2,1,b.from);
            // ((2.217.0) close behind their left shoulder, its chin over their head)
            assertTrue(side.subtract(b.from).dotProduct(b.r)<-.1&&side.subtract(b.from).dotProduct(b.f)<-.5,"⑥ at its user's left shoulder");
            // (2.219.0, the user: "마지막에 대사치는 장면은 없애자") ⑨ its last shot: its user drawn in the cell, on the near
            // side of the fence, facing them, to its end
            var st=StoneBeatdown.posed(b,END-.01f);assertNotNull(st,"its user drawn in the cell");
            assertEquals(b.from.y,st.feet().y,1e-9,"its user on the ground");
            assertTrue(along(b,st.feet())<-.3,"its user on the near side of the fence: "+along(b,st.feet()));
            assertEquals(0,MathHelper.wrapDegrees(st.yaw()-StoneBeatdown.yawTo(st.feet(),StoneBeatdown.set(b,StoneBeatdown.GATE_ALONG,0,0))),1,"facing them");
            assertTrue(along(b,StoneBeatdown.at(b,END-.01f).eye())>1,"⑨ from the hall to its end");
            // (2.215.0) where they are as soon as it is over (the camera cut straight back), not before
            assertEquals(0,StoneBeatdown.framedUser(b,END,b.from).distanceTo(b.from),1e-9);
            assertTrue(StoneBeatdown.framedUser(b,END-.01f,b.from).distanceTo(b.from)>.5,"drawn in the cell until it is over");
        }
    }
    /**
     * (2.216.0, the user: "6번이 원본과 너무 달라 원본은 측면에서 때리고 너가 만든건 주먹 효과도 너무 별로야 타격감도 그리고
     * 전체적으로 아직 너무 이상해 너가 저 원본 영상을 보고 제대로 분석하고 처음부터 다시 만들어") Its shots frame them as the
     * clip's (side on, a skin's head is only its hair: a face is seen three-quarters on): ② their face from before it on the
     * side its fist comes in from, in the middle of the frame, going with it as they are knocked back, its user out of the
     * frame; ③ its user left of the middle; ⑤ its user's face at the right edge of the frame, seen from before it (never
     * the back of their head), its stand left of the middle, the one struck at the left edge; ⑥ from out to its user's left
     * and before them, their face left of the middle, the stand's head right of theirs and over it, its fists' way across
     * the frame to the left (side on, not at the lens); ⑨ still, wide, them in the frame.
     */
    @Test void itsShotsFrameTheClipsAsItShowsThem(){
        for(double wall:new double[]{3.5,6,Double.NaN})for(float yaw:new float[]{0,135,-60}){
            var b=scene(yaw,1000,wall);
            String w=" (wall "+wall+", yaw "+yaw+")";
            Vec3d eyes=b.from.add(0,StoneBeatdown.EYES_UP,0);
            for(float t=LANDS;t<StoneBeatdown.NAME;t+=FRAME){
                var s=StoneBeatdown.at(b,t);
                Vec3d head=StoneBeatdown.head(b,StoneBeatdown.victim(b,t,false),t),to=s.eye().subtract(head);
                assertTrue(to.dotProduct(b.r)>.5,"② from its user's right of them (their left), its fist's side, at "+t+w);
                assertTrue(to.dotProduct(b.f)<-.3,"② from before their face at "+t+w);
                double[] h=screen(s,head);
                assertTrue(h[0]>.3&&h[0]<.75&&h[1]>.25&&h[1]<.75,"② their face in the middle: "+h[0]+","+h[1]+" at "+t+w);
                assertTrue(depth(s,eyes)<0||Math.abs(screen(s,eyes)[0]-.5)>.5,"② its user out of the frame at "+t+w);
            }
            float t=(StoneBeatdown.NAME+StoneBeatdown.EYES)/2;
            double[] u=screen(StoneBeatdown.at(b,t),eyes);
            assertTrue(u[0]>.2&&u[0]<.55&&u[1]>.2&&u[1]<.7,"③ its user left of the middle: "+u[0]+","+u[1]+w);
            for(t=StoneBeatdown.RUSH+StoneBeatdown.A_OPEN+.02f;t<StoneBeatdown.RUSH2;t+=.05f){
                var s=StoneBeatdown.at(b,t);var st=StoneBeatdown.posed(b,t);
                Vec3d mine=st.feet().add(0,StoneBeatdown.EYES_UP,0),stand=StoneBeatdown.framedFeet(b,t,1,b.from);
                Vec3d face=StoneBeatdown.fencedFace(b,t);
                double[] f=screen(s,mine),it=screen(s,stand.add(0,1.88,0)),them=screen(s,face);
                assertTrue(f[0]>.7&&f[0]<.98&&f[1]>.15&&f[1]<.8,"⑤ its user's face at the right edge: "+f[0]+","+f[1]+" at "+t+w);
                assertTrue(it[0]>them[0]+.1&&it[0]<f[0]-.05,"⑤ its stand's head between them: "+it[0]+" at "+t+w);
                assertTrue(them[0]>.1&&them[0]<.42&&them[1]>.05&&them[1]<.6,"⑤ the one struck's face left of the middle, up: "+them[0]+","+them[1]+" at "+t+w);
                // (2.217.0) its user and its stand in the cell, the camera behind them, the one struck beyond the fence
                assertTrue(along(b,mine)<-.3&&along(b,stand)<-.3&&along(b,s.eye())<-.5,"⑤ on the near side of the fence at "+t+w);
                assertTrue(along(b,face)>.05,"⑤ the one struck's face beyond the fence: "+along(b,face)+" at "+t+w);
                // its user's face three-quarters on to the lens (their eye, nose and jaw seen; side on, a skin's head is only its hair)
                Vec3d look=Vec3d.fromPolar(0,st.yaw()+st.headYaw()),to=s.eye().subtract(mine);to=new Vec3d(to.x,0,to.z).normalize();
                double off=Math.toDegrees(Math.acos(MathHelper.clamp(look.dotProduct(to),-1,1)));
                assertTrue(off<72,"⑤ its user's face "+off+" degrees off the lens at "+t+w);
            }
            for(t=StoneBeatdown.SIDE_FROM;t<StoneBeatdown.DRAW;t+=.05f){
                var s=StoneBeatdown.at(b,t);
                Vec3d out=s.eye().subtract(b.from);
                assertTrue(out.dotProduct(b.r)<-.5&&out.dotProduct(b.f)>.5,"⑥ from out to its user's left, before them at "+t+w);
                double[] f=screen(s,eyes),it=screen(s,StoneBeatdown.framedFeet(b,t,1,b.from).add(0,1.7,0)),on=screen(s,eyes.add(b.f.multiply(.8)));
                assertTrue(f[0]>.2&&f[0]<.5&&f[1]>.25&&f[1]<.65,"⑥ its user's face left of the middle: "+f[0]+","+f[1]+" at "+t+w);
                assertTrue(it[0]>f[0]+.1&&it[1]<f[1],"⑥ its stand right of them and over them: "+it[0]+","+it[1]+" at "+t+w);
                assertTrue(on[0]<f[0]-.08,"⑥ its fists' way across the frame to the left: "+(on[0]-f[0])+" at "+t+w);
            }
            // (2.217.0) ⑨ from the hall low behind them, still, looking up: them in the frame on their way into the fence and
            // on it, the fence right of the middle
            Vec3d first=null;
            for(t=StoneBeatdown.WIDE;t<END;t+=FRAME){
                var s=StoneBeatdown.at(b,t);if(first==null)first=s.eye();
                assertTrue(s.eye().distanceTo(first)<.5,"⑨ still at "+t+w);
                assertTrue(along(b,s.eye())>1&&s.look().y>s.eye().y,"⑨ from the hall, looking up at "+t+w);
                Body v=StoneBeatdown.gate(b,t);
                double[] m=screen(s,StoneBeatdown.onBody(v,b.yaw+180,0,StoneBeatdown.MIDDLE,0)),h=screen(s,StoneBeatdown.onBody(v,b.yaw+180,0,StoneBeatdown.HEAD_MID,0));
                assertTrue(m[0]>.1&&m[0]<.9&&m[1]>.05&&m[1]<.95&&h[1]>.03,"⑨ them in the frame: "+m[0]+","+m[1]+" at "+t+w);
                double[] g=screen(s,StoneBeatdown.set(b,0,1.5,0));
                assertTrue(g[0]>.4&&g[0]<.8,"⑨ the fence right of the middle: "+g[0]+" at "+t+w);
            }
        }
    }
    /**
     * (2.218.0, the user: "타격감이 너무 적고", "옆에서 때리는 장면도 타격감이 엄청 부족하고", "타격감을 엄청 신경써서 살려줘")
     * Through the fence (⑤) and beside its user (⑥) every fist of the rush pushes the camera for a moment (before, 2.217.0,
     * none did): a plain one a little, a heavy one harder, its lens closing in, held through its hit-stop; each coming in
     * over a frame or two and gone before long (no shaking about: never far, still before the first fist and once the
     * rush is over).
     */
    @Test void theRushsFistsPushItsCameraThroughTheFenceAndBesideItsUser(){
        for(long start:new long[]{1000,1290,30307}){
            var b=scene(0,start,3.5);
            assertEquals(0,StoneBeatdown.jolt(b,StoneBeatdown.FISTS_FROM-.05f).right(),1e-9,"pushed before the first fist");
            var last=StoneBeatdown.jolt(b,StoneBeatdown.RUSH+.01f);
            for(float t=StoneBeatdown.RUSH+.01f;t<StoneBeatdown.DRAW;t+=FRAME/4){
                if(StoneBeatdown.pov(b,t)){last=null;continue;}
                var j=StoneBeatdown.jolt(b,t);
                assertTrue(Math.abs(j.right())<.09&&Math.abs(j.up())<.09&&j.lens()<3&&Math.abs(j.roll())<2.5f,"pushed too far "+j+" at "+t);
                if(last!=null){
                    assertTrue(Math.abs(j.right()-last.right())<.03&&Math.abs(j.up()-last.up())<.03,"pushed in a quarter frame at "+t+": "+last+" to "+j);
                    assertTrue(Math.abs(j.lens()-last.lens())<.8&&Math.abs(j.roll()-last.roll())<.8f,"its lens or roll jumps at "+t+": "+last+" to "+j);
                }
                last=j;
            }
            float plain=0,heavy=0;int plains=0,heavies=0;
            for(int k=1;k<StoneBeatdown.FISTS;k++){
                float at=StoneBeatdown.fistAt(b,k);
                if(StoneBeatdown.pov(b,at+.02f)||!(StoneBeatdown.fenced(b,at+.02f)||StoneBeatdown.sideShot(b,at+.02f)))continue;
                var j=StoneBeatdown.jolt(b,at+.02f);double push=Math.hypot(j.right(),j.up());
                if(DiamondRushHits.heavy(k,b.seed)){heavy+=push;heavies++;assertTrue(j.lens()>.8,"heavy fist "+k+" closes no lens: "+j);
                    assertTrue(StoneBeatdown.jolt(b,at+.02f+StoneBeatdown.HEAVY_HOLD*.7f).lens()>.6*j.lens(),"heavy fist "+k+" not held");}
                else{plain+=push;plains++;assertTrue(push>.004,"plain fist "+k+" pushes nothing: "+j);}
            }
            assertTrue(plains>4&&heavies>0,"fists "+plains+"/"+heavies);
            assertTrue(heavy/heavies>1.8*plain/plains,"a heavy fist no harder: "+heavy/heavies+" against "+plain/plains);
            var after=StoneBeatdown.jolt(b,StoneBeatdown.DRAW+.25f);
            assertEquals(0,Math.hypot(after.right(),after.up()),1e-3,"pushed after the rush");
        }
    }
    /** (2.217.0) The one struck as its camera draws them at {@code t} (from the yank on, yanked into the fence: StoneBeatdown.gate), without the fists' jolts, and the way they face. */
    static Body drawn(StoneBeatdown.Beat b,float t){return t>=YANK?StoneBeatdown.gate(b,t):StoneBeatdown.victim(b,t,false);}
    static float drawnFacing(StoneBeatdown.Beat b,float t){return t>=YANK?b.yaw+180:StoneBeatdown.facing(b,t);}
    /** How far along {@code p} is from the cell's fence (toward the hall, where the one struck is). */
    static double along(StoneBeatdown.Beat b,Vec3d p){return p.subtract(StoneBeatdown.cage(b)).dotProduct(b.f);}
    /** How far before the lens of {@code shot} {@code p} is (blocks; less than 0: behind it). */
    static double depth(StoneBeatdown.Shot shot,Vec3d p){return p.subtract(shot.eye()).dotProduct(shot.look().subtract(shot.eye()).normalize());}
    /** Where {@code p} is in the frame of {@code shot} (0 to 1 across from the left, down from the top; 16:9). */
    static double[] screen(StoneBeatdown.Shot shot,Vec3d p){
        Vec3d d=shot.look().subtract(shot.eye()).normalize(),right=d.crossProduct(new Vec3d(0,1,0)).normalize(),up=right.crossProduct(d);
        Vec3d v=p.subtract(shot.eye());double z=v.dotProduct(d),th=Math.tan(Math.toRadians(shot.fov())/2);
        return new double[]{.5+.5*v.dotProduct(right)/z/(th*16/9),.5-.5*v.dotProduct(up)/z/th};
    }

    // ───────────────────────────── its moments ─────────────────────────────

    /** Its moments are the server's, its fists all land through the rush, and the clip's sound is over before it is. */
    @Test void itsMomentsAreTheServersAndItsSoundFitsIt()throws Exception{
        assertEquals(StoneFreeRules.BEAT_CUT,Math.round(LANDS*20));
        assertEquals(StoneFreeRules.BEAT_RUSH_FIRST,Math.round(StoneBeatdown.FIRST*20));
        assertEquals(StoneFreeRules.BEAT_FINAL,Math.round(FINAL*20));
        assertEquals(StoneFreeRules.BEAT_SEWN,Math.round(StoneBeatdown.SEWN*20));
        assertEquals(StoneFreeRules.BEAT_END,Math.round(END*20));
        assertEquals(StoneFreeRules.BEAT_SOUND,Math.round(StoneBeatdown.SOUND*20));
        assertEquals(StoneFreeRules.BEAT_MUSIC,Math.round(StoneBeatdown.MUSIC*20));
        assertEquals(LANDS,StoneBeatdown.MUSIC,1e-6f,"(2.221.0) its music begins as the opening punch lands");
        assertEquals(StoneFreeRules.BEAT_RUSH_HITS,StoneBeatdown.FISTS);
        // the cuts in order, the sewing within its slam's, its stand gone back as it ends
        for(int i=1;i<StoneBeatdown.CUTS.length;i++)assertTrue(StoneBeatdown.CUTS[i]>StoneBeatdown.CUTS[i-1],"cut "+i);
        assertTrue(StoneBeatdown.SEWN>=SLAM&&StoneBeatdown.SEWN<SLAM+.1f,"the server sews them as they are slammed in");
        assertTrue(FINAL>StoneBeatdown.DRAW&&FLIGHT<StoneBeatdown.SPIRAL&&YANK<SLAM);
        // the rush's fists all land in the rush (between its first and its draw), and the server's blows too
        var b=scene(0,1000,6);
        for(int k=0;k<StoneBeatdown.FISTS;k++){
            float at=StoneBeatdown.fistAt(b,k);
            assertTrue(at>=StoneBeatdown.FISTS_FROM&&at<StoneBeatdown.DRAW,"fist "+k+" at "+at);
        }
        assertTrue((StoneFreeRules.BEAT_RUSH_LAST)/20f<StoneBeatdown.DRAW,"the server's last blow before it draws back");
        // the clip's sound, begun at the cut to ③, over before the cutscene is
        byte[] ogg=Files.readAllBytes(Path.of("src/main/resources/assets/celestialfall/sounds/stone_free_beatdown.ogg"));
        float length=GoldSoundsTest.seconds(ogg);
        assertTrue(StoneBeatdown.SOUND+length<=END+1e-3,"its sound runs "+(StoneBeatdown.SOUND+length-END)+" s past its end");
        assertTrue(StoneBeatdown.SOUND+length>END-.3f,"its sound to its end: "+(END-StoneBeatdown.SOUND-length)+" s short");
        // (2.221.0) its music, the OST, begun as the opening punch lands, over before the cutscene is too
        float music=GoldSoundsTest.seconds(Files.readAllBytes(Path.of("src/main/resources/assets/celestialfall/sounds/stone_free_beatdown_music.ogg")));
        assertTrue(StoneBeatdown.MUSIC+music<=END+1e-3,"its music runs "+(StoneBeatdown.MUSIC+music-END)+" s past its end");
        assertTrue(StoneBeatdown.MUSIC+music>END-.3f,"its music to its end: "+(END-StoneBeatdown.MUSIC-music)+" s short");
        String json=Files.readString(Path.of("src/main/resources/assets/celestialfall/sounds.json"));
        assertTrue(json.contains("\"stone_free_beatdown\"")&&json.contains("\"celestialfall:stone_free_beatdown\""),"in sounds.json");
        assertTrue(json.contains("\"stone_free_beatdown_music\"")&&json.contains("\"celestialfall:stone_free_beatdown_music\""),"its music in sounds.json");
        // (2.221.0) both streamed: heard late, each is begun where it would be by then (SceneSounds reads past its stream's start)
        var sounds=com.google.gson.JsonParser.parseString(json).getAsJsonObject();
        for(var cue:StoneBeatdown.SCENE_SOUNDS){
            var entry=sounds.getAsJsonObject(cue.sound()).getAsJsonArray("sounds").get(0).getAsJsonObject();
            assertTrue(entry.has("stream")&&entry.get("stream").getAsBoolean(),cue.sound()+" is streamed");
        }
        // the cutscene plays the two, the music first
        assertEquals(2,StoneBeatdown.SCENE_SOUNDS.length);
        assertEquals("stone_free_beatdown_music",StoneBeatdown.SCENE_SOUNDS[0].sound());
        assertEquals(StoneBeatdown.MUSIC,StoneBeatdown.SCENE_SOUNDS[0].at(),1e-6f);
        assertEquals("stone_free_beatdown",StoneBeatdown.SCENE_SOUNDS[1].sound());
        assertEquals(StoneBeatdown.SOUND,StoneBeatdown.SCENE_SOUNDS[1].at(),1e-6f);
        // (2.221.0) the clip less its music, and the OST, cut and laid together (the tool makes no tone or noise of its own)
        String tool=Files.readString(Path.of("tools/stand/cut_stone_beatdown.py"));
        assertFalse(tool.contains("np.random")||tool.contains("chirp("),"no tone or noise is made");
        // (a sine only as a fade's shape: a quarter of one over the fade's length, in or out)
        for(String wave:new String[]{"np.sin(","np.cos("})
            for(int at=tool.indexOf(wave);at>=0;at=tool.indexOf(wave,at+1))
                assertTrue(tool.startsWith(wave+"np.linspace(0, np.pi / 2,",at),"a wave that is not a fade at "+at);
    }
    /**
     * (2.224.0, the user: "여는 G스킬 오라 소리 저걸로 바꿔", their recording ora_heavy.ogg) The opening punch shouts the
     * user's "오라", not R's recording any more, from where R's began: two ticks before the blow, the shout loud from its
     * 0.03 s, so on the blow. It is the recording cut and nothing more (tools/stand/cut_stone_sounds.py), one channel at
     * 48 kHz, played whole (not streamed).
     */
    @Test void itsOpeningPunchShoutsTheUsersOra()throws Exception{
        assertEquals("stone_free_beatdown_ora",StoneBeatdown.OPENER_SHOUT);
        assertEquals(1,StoneBeatdown.OPENER_SOUND.length);
        var shout=StoneBeatdown.OPENER_SOUND[0];
        assertEquals(StoneBeatdown.OPENER_SHOUT,shout.sound());assertNotEquals("stone_free_punch",shout.sound(),"no longer R's");
        assertEquals(1,shout.volume(),1e-6f);
        assertEquals(StoneFreeRules.BEAT_OPENER_SOUND/20f,shout.at(),1e-6f);
        assertEquals(StoneFreeRules.BEAT_CUT-2,StoneFreeRules.BEAT_OPENER_SOUND,"where R's began");
        // loud from its 0.03 s (cut_stone_sounds.py): on the blow, within two frames of a tick
        assertEquals(LANDS,shout.at()+.031f,.1f,"its shout on the blow");
        Path ogg=Path.of("src/main/resources/assets/celestialfall/sounds/"+StoneBeatdown.OPENER_SHOUT+".ogg");
        byte[] b=Files.readAllBytes(ogg);
        assertEquals(1.426f,GoldSoundsTest.seconds(b),.01f,"the recording to the end of its ring");
        int id=-1;
        for(int i=0;i+16<b.length&&id<0;i++)if(b[i]==1&&b[i+1]=='v'&&b[i+2]=='o'&&b[i+3]=='r'&&b[i+4]=='b'&&b[i+5]=='i'&&b[i+6]=='s')id=i;
        assertTrue(id>=0);assertEquals(1,b[id+11],"one channel");
        assertEquals(48000,(b[id+12]&255)|(b[id+13]&255)<<8|(b[id+14]&255)<<16|(b[id+15]&255)<<24,"at 48 kHz");
        var entry=com.google.gson.JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/celestialfall/sounds.json"))).getAsJsonObject()
            .getAsJsonObject(StoneBeatdown.OPENER_SHOUT).getAsJsonArray("sounds").get(0).getAsJsonObject();
        assertEquals("celestialfall:"+StoneBeatdown.OPENER_SHOUT,entry.get("name").getAsString());
        assertFalse(entry.get("stream").getAsBoolean(),"played whole: it is short and heard from its start");
        String tool=Files.readString(Path.of("tools/stand/cut_stone_sounds.py"));
        for(String made:new String[]{"np.random","chirp(","np.sin(","np.cos("})assertFalse(tool.contains(made),"no sound is made: "+made);
    }
}
