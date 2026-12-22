package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.CrazyDiamondLook;
import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import dev.sangwoo.celestialfall.stand.GoldExperienceRules;
import dev.sangwoo.celestialfall.stand.StarPlatinumRules;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.stand.CrazyDiamondStance.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Crazy Diamond's punches as they are drawn and heard (2.184.0, its basic attack): thrown at full speed, one by one or
 * stopped short at any moment, the stand moves smoothly at 60 fps and is back at its user's shoulder after; each punch
 * loads, holds and lands on the server's tick, fastest as it lands, its fist then out in front where whoever it is for
 * stands; afterimages show only through the strikes; each whoosh is loudest as its fist lands and none shouts
 * ("주먹 소리만('도라!' 외침 없음)"). Its strength is between Star Platinum's and Gold Experience's (the approved plan).
 */
class DiamondComboTest {
    static final float FRAME=1/60f;
    static final UUID USER=UUID.randomUUID();
    /** Runs the punches heard frame by frame from the stand held in stance {@code base}; no bone, arm or place jumps. */
    private void watch(String what,float until,int base,DiamondCombo.Punch... punches)throws Exception{
        DiamondCombo.put(USER,punches);
        var names=DiamondRushTest.bones();var poses=new CrazyDiamondPoses();var look=new CrazyDiamondLook();var shape=new GoldRush.Shape();
        float[] scratch=new float[NAMES.size()],q=new float[6];float[][] last=new float[names.size()][];
        float engage=0,ahead=Float.NaN;boolean shown=false;
        for(float t=0;t<=until;t+=FRAME){
            float delta=DiamondRushTest.clock(t);
            look.only(base);look.armL=look.armR=1;shape.clear();
            boolean on=DiamondCombo.pose(USER,delta,0,look,shape,scratch);shown|=on;
            if(!on)shape.engage=0;
            float sum=0;for(float w:look.weights){assertTrue(w>=-1e-5,what+" at "+t);sum+=w;}
            assertEquals(1,sum,1e-4,"weights at "+t+" ("+what+")");
            for(int b=0;b<names.size();b++){
                poses.blend(names.get(b),look,t,q);
                if(last[b]!=null)assertTrue(DiamondRushTest.turn(last[b],q)<45,names.get(b)+" turns "+DiamondRushTest.turn(last[b],q)+" degrees in a frame at "+t+" ("+what+")");
                last[b]=q.clone();
            }
            assertTrue(Math.abs(shape.engage-engage)<.25,"it jumps round at "+t+" ("+what+")");
            if(on&&!Float.isNaN(ahead))assertTrue(Math.abs(shape.ahead-ahead)<.3,"it jumps on or back "+(shape.ahead-ahead)+" blocks at "+t+" ("+what+")");
            engage=shape.engage;ahead=on?shape.ahead:Float.NaN;
        }
        assertTrue(shown,what);
        assertEquals(0,engage,.02,"back at its user's shoulder ("+what+")");
        assertEquals(1,look.weights[base],.02,"at rest again ("+what+")");
    }
    private void watch(String what,float until,DiamondCombo.Punch... punches)throws Exception{watch(what,until,IDLE,punches);}
    static DiamondCombo.Punch punch(int combo,long tick,float aim){return DiamondCombo.heard(combo,tick,0,aim);}

    @Test void thrownAtFullSpeedTheFourPunchesMoveWithoutAJumpAt60fps()throws Exception{
        int[] at={0,0,7,14,27};
        watch("the combo at full speed",4f,punch(1,at[1],Float.NaN),punch(2,at[2],Float.NaN),punch(3,at[3],Float.NaN),punch(4,at[4],Float.NaN));
        watch("the combo at someone",4f,punch(1,at[1],2.2f),punch(2,at[2],2.2f),punch(3,at[3],2.6f),punch(4,at[4],2.4f));
        watch("the combo slower",5f,punch(1,0,1.8f),punch(2,15,1.8f),punch(3,30,2f),punch(4,55,2f));
        for(int c=1;c<=4;c++)watch("punch "+c+" alone",3f,punch(c,0,2f));
        for(int base:new int[]{HERO,SUMMON,GUARD})watch("the combo from "+NAMES.get(base),4f,base,punch(1,at[1],Float.NaN),punch(2,at[2],Float.NaN),punch(3,at[3],Float.NaN),punch(4,at[4],Float.NaN));
    }
    @Test void stoppedShortAtAnyMomentItTurnsBackToItsGuardWithoutAJump()throws Exception{
        for(int c=1;c<=4;c++)for(float at:new float[]{0,.05f,.12f,DiamondCombo.HIT[c]-.02f,DiamondCombo.HIT[c]+.03f,DiamondCombo.HIT[c]+.2f}){
            var p=punch(c,0,Float.NaN);p.stopped=at;
            watch("punch "+c+" stopped at "+at,3f,p);
            float[] w=new float[NAMES.size()];DiamondCombo.stances(p,at+DiamondCombo.BACK,w,1);
            assertEquals(1,w[GUARD],1e-4,"in its guard "+DiamondCombo.BACK+" s after it was stopped at "+at);
        }
        var first=punch(2,0,Float.NaN);first.stopped=.12f;
        watch("a punch after one stopped short",3f,first,punch(1,4,Float.NaN));
    }
    @Test void eachLoadsHoldsAndLandsOnTheServersTickFastestAsItLands(){
        for(int c=1;c<=4;c++){
            assertEquals(CrazyDiamondRules.M1_CONTACT[c]/20f,DiamondCombo.HIT[c],1e-6,"punch "+c+" lands on the server's tick");
            float[] w=new float[NAMES.size()];DiamondCombo.stances(c,0,w,1);assertEquals(1,w[GUARD],1e-5,"from its guard");
            w=new float[NAMES.size()];DiamondCombo.stances(c,DiamondCombo.strikeFrom(c),w,1);assertEquals(1,w[DiamondCombo.WINDS[c]],1e-5,"loaded and held");
            w=new float[NAMES.size()];DiamondCombo.stances(c,DiamondCombo.HIT[c],w,1);assertEquals(1,w[DiamondCombo.STRIKES[c]],1e-5,"at full stretch as it lands");
            assertEquals(DiamondCombo.HIT[c],DiamondCombo.warp(c,DiamondCombo.HIT[c]+DiamondCombo.FREEZE[c]*.5f),1e-6);
            assertTrue(DiamondCombo.KEYS[c][DiamondCombo.KEYS[c].length-1].at()+DiamondCombo.FREEZE[c]<=CrazyDiamondRules.M1_LENGTH[c]/20f+1e-4,"punch "+c+" back in its guard before it is over");
            float prev=0,speed=0;
            for(float t=DiamondCombo.strikeFrom(c)+FRAME;t<=DiamondCombo.HIT[c]+1e-4;t+=FRAME){
                w=new float[NAMES.size()];DiamondCombo.stances(c,t,w,1);float s=w[DiamondCombo.STRIKES[c]];
                assertTrue(s-prev>=speed-1e-4,"punch "+c+" gathers speed at "+t);speed=s-prev;prev=s;
            }
        }
        assertTrue(DiamondCombo.strikeFrom(3)>DiamondCombo.strikeFrom(1)&&DiamondCombo.strikeFrom(4)>DiamondCombo.strikeFrom(3));
    }
    @Test void itsStrengthIsBetweenStarPlatinumsAndGoldExperiences(){
        float diamond=0,gold=0,star=0;
        for(int c=1;c<=4;c++){diamond+=CrazyDiamondRules.M1_DAMAGE[c];gold+=GoldExperienceRules.M1_DAMAGE[c];star+=StarPlatinumRules.DAMAGE[c];}
        assertTrue(diamond>gold,"stronger than Gold Experience's: "+diamond+" against "+gold);
        assertTrue(diamond<star,"weaker than Star Platinum's: "+diamond+" against "+star);
        // each punch between theirs, the fourth the heaviest
        for(int c=1;c<=4;c++)assertTrue(CrazyDiamondRules.M1_DAMAGE[c]>=GoldExperienceRules.M1_DAMAGE[c]&&CrazyDiamondRules.M1_DAMAGE[c]<=StarPlatinumRules.DAMAGE[c],"punch "+c);
        for(int c=1;c<4;c++)assertTrue(CrazyDiamondRules.M1_DAMAGE[4]>CrazyDiamondRules.M1_DAMAGE[c]);
    }
    @Test void itsFistLandsWhereWhoeverItIsForStands(){
        for(var skin:DiamondSkin.values()){
            for(int c=1;c<=4;c++){
                var still=punch(c,0,Float.NaN);still.skin=skin;float fist=DiamondCombo.fist(still,DiamondCombo.HIT[c])[0];
                for(float aim=1;aim<=4;aim+=.25f){
                    var p=punch(c,0,aim);p.skin=skin;float lunge=DiamondCombo.lunge(p);
                    assertTrue(lunge>=DiamondCombo.LUNGE_MIN[c]-1e-6&&lunge<=DiamondCombo.LUNGE_MAX[c]+1e-6,"punch "+c+" dashes "+lunge);
                    if(lunge>DiamondCombo.LUNGE_MIN[c]+1e-6&&lunge<DiamondCombo.LUNGE_MAX[c]-1e-6)
                        assertEquals(aim+DiamondCombo.BITE,DiamondCombo.AHEAD+lunge+fist,1e-4,"punch "+c+" meets a target "+aim+" off");
                }
                assertEquals(DiamondCombo.LUNGE_MIN[c],DiamondCombo.lunge(punch(c,0,Float.NaN)),1e-6);
            }
            // the jab and the hook are the left fist's, the cross and the fourth the right's; the hook crosses the front
            assertFalse(DiamondCombo.RIGHT[1]);assertTrue(DiamondCombo.RIGHT[2]);assertFalse(DiamondCombo.RIGHT[3]);assertTrue(DiamondCombo.RIGHT[4]);
            var fists=skin.fists();
            float[] hook=fists[HOOK][0],wound=fists[HOOK_WIND][0];
            assertTrue(wound[1]<-.35f&&hook[1]>.2f&&wound[0]<hook[0]-.8f,"the hook comes round from out wide on its left ("+wound[1]+", "+wound[0]+" ahead) across to its right ("+hook[1]+", "+hook[0]+" ahead)");
            assertTrue(fists[JAB][0][0]>hook[0]&&fists[CROSS][1][0]>hook[0]);
            for(int s:new int[]{JAB,CROSS,HOOK,FINISH}){float up=(float)(fists[s][s==JAB||s==HOOK?0:1][2]+DiamondCombo.RAISE+StandPresence.UP);assertTrue(up>1.2f&&up<1.8f,NAMES.get(s)+" "+up+" blocks up");}
        }
    }
    @Test void afterimagesShowOnlyThroughTheStrikes(){
        for(int c=1;c<=4;c++){
            var p=punch(c,0,Float.NaN);
            assertEquals(0,DiamondCombo.ghost(p,DiamondCombo.strikeFrom(c)-.05f),1e-6,"not while it loads");
            assertTrue(DiamondCombo.ghost(p,DiamondCombo.HIT[c])>.99f,"through the strike");
            assertEquals(0,DiamondCombo.ghost(p,DiamondCombo.HIT[c]+DiamondCombo.FREEZE[c]+.12f),1e-6,"gone soon after");
            p.stopped=DiamondCombo.HIT[c]-.05f;assertEquals(0,DiamondCombo.ghost(p,DiamondCombo.HIT[c]),1e-6,"none for one stopped before it landed");
        }
        for(int c=1;c<4;c++)assertEquals(0,DiamondCombo.charge(punch(c,0,Float.NaN),DiamondCombo.strikeFrom(c)),1e-6);
        assertTrue(DiamondCombo.charge(punch(4,0,Float.NaN),DiamondCombo.strikeFrom(4))>.5f);
    }
    @Test void eachWhooshIsLoudestAsItsFistLandsAndNoneShouts()throws Exception{
        String tool=Files.readString(Path.of("tools/stand/make_diamond_m1_sounds.py"));
        assertFalse(tool.contains("decode('crazy_diamond_punch')"),"nothing of its R's sound, which has its shout in it");
        for(int c=1;c<=4;c++){
            var cues=DiamondCombo.cues(c);
            assertEquals("diamond_punch_swing_"+c,cues[0].sound());
            // Gold Experience's swish played 10% slower: its loudest moment that much later
            assertEquals(GoldCombo.SWING_PEAK[c]/.9f,DiamondCombo.SWING_PEAK[c],.002f,"swing "+c+"'s loudest moment");
            assertEquals(DiamondCombo.HIT[c],cues[0].at()+DiamondCombo.SWING_PEAK[c],1e-6,"swing "+c+" loudest as its fist lands");
            assertTrue(cues[0].at()>=0);
            assertEquals(1,cues.length,"punch "+c+" plays its whoosh alone");
            assertEquals("diamond_punch_hit_"+c,DiamondCombo.blow(c));
            for(var name:new String[]{"diamond_punch_swing_"+c,"diamond_punch_hit_"+c})
                assertTrue(Files.exists(Path.of("src/main/resources/assets/celestialfall/sounds/"+name+".ogg")),name);
        }
        String json=Files.readString(Path.of("src/main/resources/assets/celestialfall/sounds.json"));
        for(int c=1;c<=4;c++)for(var name:new String[]{"diamond_punch_swing_"+c,"diamond_punch_hit_"+c})assertTrue(json.contains("\"celestialfall:"+name+"\""),name+" in sounds.json");
    }
}
