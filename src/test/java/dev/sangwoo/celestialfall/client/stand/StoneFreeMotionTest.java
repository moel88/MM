package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sangwoo.celestialfall.stand.CrazyDiamondLook;
import dev.sangwoo.celestialfall.stand.StoneFreeLook;
import dev.sangwoo.celestialfall.stand.StoneFreeStance;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Stone Free given life as the other stands are (2.197.0, user request: "스톤프리도 다른 스탠드들 처럼 생기를 넣어주자"):
 * its stances (tools/stand/make_stone_free.py: at rest with its hand on its hip, the pose it opens into, curled up), its
 * idle on top of them ({@link StoneFreeMotion}: breathing, floating, its hips swaying, its loose hand's fingers rippling
 * once every two breaths) and what trails on it as it follows its user ({@link GoldFollow}). All of it turns the bones of
 * the model the user made, which is its skin "픽셀" since 2.230.0 (its files are held to what was sent by {@link
 * StoneFreePixelModelTest}); its own look has the same joints, those for its fingers and feet aside (StoneFreeModelTest),
 * so the same stances and the same idle turn it.
 */
class StoneFreeMotionTest {
    /** The bones of the model the user made, in its order. */
    static List<String> bones()throws Exception{
        try(var in=StoneFreeMotionTest.class.getResourceAsStream("/assets/celestialfall/geo/entity/stone_free_pixel.geo.json")){
            var list=new ArrayList<String>();
            for(var b:JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones"))
                list.add(b.getAsJsonObject().get("name").getAsString());
            return list;
        }
    }
    private static JsonObject file(String name)throws Exception{
        try(var in=StoneFreeMotionTest.class.getResourceAsStream("/assets/celestialfall/stands/"+name)){
            assertNotNull(in,name);return JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
    private static JsonObject points(String stance)throws Exception{return file("stone_free_points.json").getAsJsonObject(stance);}
    private static double at(JsonObject o,String point,int axis){return o.getAsJsonArray(point).get(axis).getAsDouble();}
    private static float[] pose(StoneFreePoses poses,String bone,int stance,double seconds){
        float[] p=new float[6];poses.blend(bone,new StoneFreeLook().only(stance),seconds,p);return p;
    }
    /** What a bone's own movement adds at {@code t} seconds, floating at ease, with {@code idle} of its stance at rest. */
    private static float[] moved(String bone,double t,float idle){
        float[] p=new float[6];StoneFreeMotion.of(bone).add(p,t,1,idle);return p;
    }

    /** The stances are the three the timeline weighs, and they turn only bones the model has: nothing is added to it. */
    @Test void itsStancesTurnOnlyTheModelsOwnBones()throws Exception{
        var names=new HashSet<>(bones());assertEquals(33,names.size());
        var poses=file("stone_free_poses.json");
        assertEquals(new HashSet<>(StoneFreeStance.NAMES),poses.keySet());
        // (2.199.0) and its rush's: its guard and its six fists; (2.200.0) and its strong punch's: wound up and thrown;
        // (2.205.0) and its severing thread's: its hand thrown out with the thread, and snatched back as the limb comes off;
        // (2.208.0) and its net's: both arms flung out wide as it is thrown, both fists hauled back as it is drawn tight;
        // (2.212.0) and its beatdown's: leaning in beside its user, its left arm over their shoulder; (2.222.0) and its
        // basic attack's: its four punches each loaded and thrown
        assertEquals(List.of("idle","hero","summon","guard","rush_l","rush_l_hi","rush_l_lo","rush_r","rush_r_hi","rush_r_lo","punch_wind","punch","sever_cast","sever_pull","lasso_throw","lasso_swing","lasso_slam","lasso_wind","lasso_spin","lasso_heave","beat_lean","beat_lean_l",
            "jab_wind","jab","cross_wind","cross","hook_wind","hook","finish_wind","finish"),StoneFreeStance.NAMES);
        for(String stance:StoneFreeStance.NAMES){
            var turned=poses.getAsJsonObject(stance);assertTrue(turned.size()>20,stance+" poses the whole body");
            for(String bone:turned.keySet()){
                assertTrue(names.contains(bone),stance+" turns "+bone+", which the model has not");
                var o=turned.getAsJsonObject(bone);
                assertTrue(bone.equals("root")||!o.has("pos"),"only the whole body is moved (its float): "+bone);
            }
            assertNotNull(points(stance),stance+"'s points");
        }
        assertEquals(StoneFreeStance.NAMES.size(),StoneFreePoses.stances().size());
        for(var s:StoneFreePoses.stances())assertFalse(s.isEmpty(),"the game read the stance");
    }
    /**
     * At rest its right hand is on its hip (at its side, at the height of its waist, neither before nor behind it) and
     * its left hangs loose, out at its side and well below its shoulder; in the pose it strikes its right fist is thrown
     * up above its head and its left arm is flung out wide; curled up its hands are together before its chest, its head
     * is down before it and its feet are drawn up.
     */
    @Test void itsStancesAreAHandOnItsHipAFistThrownUpAndACurl()throws Exception{
        var idle=points("idle");var hero=points("hero");var curl=points("summon");
        double floats=file("stone_free_poses.json").getAsJsonObject("idle").getAsJsonObject("root").getAsJsonArray("pos").get(1).getAsDouble();
        // its hip joints are 12.45 units up and its waist 14.4, its body half as wide as 3.6 there
        double hand=at(idle,"right_hand",1)-floats;
        assertTrue(hand>13&&hand<17.5,"its right hand at its hip: "+hand+" units up its body");
        assertTrue(at(idle,"right_hand",0)<-3.5&&at(idle,"right_hand",0)>-7,"at its right side: "+at(idle,"right_hand",0));
        assertTrue(Math.abs(at(idle,"right_hand",2))<2.5,"neither before nor behind it: "+at(idle,"right_hand",2));
        assertTrue(at(idle,"left_hand",0)>5&&at(idle,"left_hand",1)<at(idle,"left_shoulder",1)-6,"its left hand hanging at its side");
        assertTrue(at(hero,"right_hand",1)>at(hero,"head",1)+1.5,"its right fist above its head: "+at(hero,"right_hand",1));
        assertTrue(at(hero,"left_hand",0)>at(hero,"left_shoulder",0)+4&&at(hero,"left_hand",1)<at(hero,"left_shoulder",1)-2,"its left arm flung out and down");
        assertTrue(at(hero,"left_foot",1)>at(hero,"right_foot",1)+2,"its left knee lifted");
        for(var side:new String[]{"left","right"}){
            assertTrue(Math.abs(at(curl,side+"_hand",0))<4.5&&at(curl,side+"_hand",2)<at(curl,"chest",2)-3,side+" hand before its chest");
            assertTrue(at(curl,side+"_foot",1)>at(idle,side+"_foot",1)+2,side+" foot drawn up");
        }
        assertTrue(at(curl,"head",2)<at(idle,"head",2)-5&&at(curl,"head",1)<at(idle,"head",1)-2,"its head down before it");
    }
    /** However it bobs, nothing of it comes down to the ground: its lowest point at rest and in its pose is higher than the float sinks, with room for its legs swinging. */
    @Test void itFloatsClearOfTheGround()throws Exception{
        for(var stance:new String[]{"idle","hero"}){
            double lowest=points(stance).get("lowest").getAsDouble();
            assertTrue(lowest-StoneFreeMotion.BOB>.3,stance+": its lowest point "+lowest+" units up, its float sinking "+StoneFreeMotion.BOB);
        }
        assertTrue(points("summon").get("lowest").getAsDouble()>StoneFreeMotion.BOB);
        // lighter than Crazy Diamond's, the heavyweight
        assertTrue(StoneFreeMotion.BOB<CrazyDiamondMotion.BOB&&StoneFreeMotion.BREATH<CrazyDiamondMotion.BREATH);
    }
    /**
     * Once every two breaths its loose hand comes up by the top of the first breath in and its fingers ripple, each a
     * little after the one before it from the first to the little one, and once more, lighter; the hand is up all the
     * while and down again before the two breaths end. All of it eased: nothing starts or stops with a jolt.
     */
    @Test void itsFingersRippleOneAfterAnotherOnceEveryTwoBreaths(){
        double breath=StoneFreeMotion.BREATH,turn=StoneFreeMotion.PLUCK,top=breath/2;
        assertEquals(2*breath,turn,0);assertEquals(1,StoneFreeMotion.inhale(top),1e-6,"half a breath on is the top of the breath in");
        double[] peak=new double[4],when=new double[4],second=new double[4];
        for(int i=0;i<=(int)(turn*600);i++){
            double t=i/600.0;
            for(int f=0;f<4;f++){
                double c=StoneFreeMotion.pluck(t,f);
                if(c>peak[f]){peak[f]=c;when[f]=t;}
                if(t>when[f]+.7&&peak[f]>.99)second[f]=Math.max(second[f],c);
                if(c>.01)assertEquals(1,StoneFreeMotion.lift(t),1e-4,"its hand is up while finger "+f+" curls at "+t);
            }
        }
        for(int f=0;f<4;f++){
            assertEquals(1,peak[f],1e-3,"finger "+f+" curls all the way");
            assertEquals(.6,second[f],.01,"and once more, lighter");
            assertTrue(when[f]>top&&when[f]<top+1,"from the top of the breath in: "+when[f]);
            if(f>0)assertEquals(StoneFreeMotion.STAGGER,when[f]-when[f-1],.01,"each a little after the one before it");
        }
        for(double t:new double[]{0,.5,turn-.5,turn-.01,turn,turn+.5}){
            assertEquals(0,StoneFreeMotion.lift(t),1e-6,"its hand down at "+t);
            for(int f=0;f<4;f++)assertEquals(0,StoneFreeMotion.pluck(t,f),1e-6,"no ripple at "+t);
        }
        for(int i=0;i<4000;i++){
            double t=i*.0137;
            assertTrue(Math.abs(StoneFreeMotion.lift(t+1/60.0)-StoneFreeMotion.lift(t))<.04,"its hand eases up and down at "+t);
            for(int f=0;f<4;f++)assertTrue(Math.abs(StoneFreeMotion.pluck(t+1/60.0,f)-StoneFreeMotion.pluck(t,f))<.09,"finger "+f+" eases in and out at "+t);
        }
    }
    /**
     * The ripple is its loose left hand's: that hand comes up (its forearm bending), its fingers curl, its head glances
     * down toward it; the hand on its hip stays there. In the pose it strikes and curled up, no hand comes up and no
     * finger ripples; curled up it hardly moves at all.
     */
    @Test void theRippleIsItsLooseHandsAndOnlyAtRest(){
        double top=StoneFreeMotion.BREATH/2,up=top+.3;
        assertEquals(1,StoneFreeMotion.lift(up),1e-4);assertTrue(StoneFreeMotion.pluck(up,0)>.95);
        // what holding its stance at rest adds to its movement at the same moment
        float[] with=moved("left_forearm",up,1),without=moved("left_forearm",up,0);
        assertTrue(with[0]<without[0]-25,"its left forearm bends up: "+(with[0]-without[0]));
        assertTrue(moved("left_index",up,1)[0]>moved("left_index",up,0)[0]+10,"its first finger curls");
        assertTrue(moved("left_thumb",up,1)[0]!=moved("left_thumb",up,0)[0],"its thumb with them");
        assertTrue(moved("head",up,1)[0]>moved("head",up,0)[0]+3&&moved("head",up,1)[1]<moved("head",up,0)[1]-3,"its head glances down toward its hand");
        for(String bone:new String[]{"right_arm","right_forearm","right_hand","right_index","right_little","right_thumb","right_leg","left_leg","root","body","chest"})
            assertArrayEquals(moved(bone,up,0),moved(bone,up,1),1e-5f,bone+" is no part of the ripple");
        // through its stances: at rest the fingers curl, in its pose and curled up they do not
        var poses=new StoneFreePoses();double calm=StoneFreeMotion.PLUCK-.3;
        assertTrue(pose(poses,"left_index",StoneFreeStance.IDLE,up)[0]>pose(poses,"left_index",StoneFreeStance.IDLE,calm)[0]+10);
        for(int stance:new int[]{StoneFreeStance.HERO,StoneFreeStance.SUMMON}){
            assertEquals(pose(poses,"left_index",stance,calm)[0],pose(poses,"left_index",stance,up)[0],4.5,"its fingers only breathe in "+StoneFreeStance.NAMES.get(stance));
            assertEquals(pose(poses,"left_forearm",stance,calm)[0],pose(poses,"left_forearm",stance,up)[0],3,"its hand stays in "+StoneFreeStance.NAMES.get(stance));
        }
        // curled up it floats a quarter as far as at ease
        float low=1e9f,high=-1e9f,lowC=1e9f,highC=-1e9f;
        for(int i=0;i<=480;i++){
            float y=pose(poses,"root",StoneFreeStance.IDLE,i/60.0)[4],c=pose(poses,"root",StoneFreeStance.SUMMON,i/60.0)[4];
            low=Math.min(low,y);high=Math.max(high,y);lowC=Math.min(lowC,c);highC=Math.max(highC,c);
        }
        assertEquals(2*StoneFreeMotion.BOB,high-low,.01,"it rises and sinks with its breath");
        assertEquals(.5*StoneFreeMotion.BOB,highC-lowC,.01,"hardly at all curled up");
    }
    /**
     * Every bone moves smoothly at 60 frames a second through two whole turns of its idle, its hand coming up and its
     * fingers rippling too: under a degree and a half and a tenth of a unit a frame, its fingers (which curl 24 degrees
     * in three tenths of a second) under two and a half.
     */
    @Test void itsIdleIsSmoothFrameToFrame()throws Exception{
        var poses=new StoneFreePoses();
        for(var bone:bones()){
            boolean finger=StoneFreeMotion.of(bone).kind()==StoneFreeMotion.FINGER;
            float[] last=null;
            for(int frame=0;frame<=(int)(StoneFreeMotion.PLUCK*2*60);frame++){
                float[] p=pose(poses,bone,StoneFreeStance.IDLE,frame/60.0);
                if(last!=null){
                    double turn=GoldRushTest.turn(last,p);
                    assertTrue(turn<(finger?2.5:1.5),bone+" turns "+turn+" degrees in a frame at "+frame);
                    for(int i=3;i<6;i++)assertTrue(Math.abs(p[i]-last[i])<.1f,bone+" moves "+(p[i]-last[i])+" in a frame at "+frame);
                }
                last=p;
            }
        }
    }
    /** The parts of it that have no movement of their own (its pelvis, its shoulder pads, its crown, its shades) keep their stance: they go with the bones they are on. */
    @Test void whatIsFixedOnItStaysFixed(){
        var poses=new StoneFreePoses();
        for(String bone:new String[]{"pelvis","right_shoulder","left_shoulder","crown","shades"}){
            assertEquals(StoneFreeMotion.STILL,StoneFreeMotion.of(bone).kind(),bone);
            assertArrayEquals(pose(poses,bone,StoneFreeStance.IDLE,0),pose(poses,bone,StoneFreeStance.IDLE,2.3),0,bone);
        }
        assertEquals(StoneFreeMotion.FINGER,StoneFreeMotion.of("left_little").kind());assertEquals(3,StoneFreeMotion.of("left_little").finger());
        assertEquals(StoneFreeMotion.ARM,StoneFreeMotion.of("right_arm").kind());assertEquals(StoneFreeMotion.FOREARM,StoneFreeMotion.of("left_forearm").kind());
        assertTrue(StoneFreeMotion.of("right_arm").side()>0&&StoneFreeMotion.of("left_arm").side()<0);
    }
    /**
     * It follows its user as the other stands do: its head looking round first and its hanging legs trailing by the same
     * amounts as Crazy Diamond's; its loose arm drifting back with its hand after it, the arm whose hand is on its hip
     * less; and at rest nothing is added.
     */
    @Test void itFollowsItsUserAsTheOtherStandsDo(){
        var cd=new CrazyDiamondLook();var sf=new StoneFreeLook();
        cd.trailF=sf.trailF=2.4f;cd.trailS=sf.trailS=-1.1f;cd.lagF=sf.lagF=1.3f;cd.lagS=sf.lagS=.4f;cd.swingF=sf.swingF=6;cd.swingS=sf.swingS=-3;cd.lead=sf.lead=12;
        for(String bone:new String[]{"head","neck","chest","left_leg","right_leg","left_shin","right_shin","left_foot","right_foot"}){
            float[] a=new float[6],b=new float[6];
            GoldFollow.add(bone,cd,a);GoldFollow.add(bone,sf,b);
            assertArrayEquals(a,b,1e-5f,bone);
        }
        float[] loose=new float[6],hip=new float[6],fore=new float[6],hand=new float[6],other=new float[6];
        GoldFollow.add("left_arm",sf,loose);GoldFollow.add("right_arm",sf,hip);GoldFollow.add("left_forearm",sf,fore);GoldFollow.add("left_hand",sf,hand);GoldFollow.add("right_forearm",sf,other);
        assertTrue(loose[0]>2*hip[0]&&hip[0]>1,"its loose arm drifts back "+loose[0]+" degrees, the one on its hip "+hip[0]);
        assertTrue(fore[0]>1&&hand[0]!=0,"its forearm and hand after it");
        var slowing=new StoneFreeLook();slowing.lagF=1.3f;float[] after=new float[6];GoldFollow.add("left_hand",slowing,after);
        assertTrue(after[0]>1,"its hand still trailing as the rest catches up: "+after[0]);
        assertArrayEquals(new float[6],other,0,"the hand on its hip stays there");
        // however fast its user goes, never far
        sf.trailF=40;sf.trailS=40;sf.lagF=40;sf.swingF=-40;
        for(String bone:new String[]{"left_arm","right_arm","left_forearm","left_hand"}){
            float[] p=new float[6];GoldFollow.add(bone,sf,p);
            for(int i=0;i<3;i++)assertTrue(Math.abs(p[i])<=16,bone+" "+p[i]);
            for(int i=3;i<6;i++)assertEquals(0,p[i],0);
        }
        float[] p=new float[6];
        for(String bone:new String[]{"head","left_arm","left_leg"}){GoldFollow.add(bone,new StoneFreeLook(),p);assertArrayEquals(new float[6],p,0,bone+" at rest");}
        // the follow it is fed by: the same one the others have, giving its look what trails
        var f=new GoldFollow();f.start(0,0,0,0);
        for(int t=0;t<40;t++)f.move(0,0,(t+1)*4.317/20,5,(t+1)*4.317/20,StandPresence.GAP,StandPresence.JUMP);
        var look=new StoneFreeLook();f.trail(1,1,look);
        assertEquals(4.317,look.trailF,.1,"its speed forward");
        f.trail(1,0,look);assertEquals(0,look.trailF,0);assertEquals(0,look.lead,0);
    }
}
