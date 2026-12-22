package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import dev.sangwoo.celestialfall.stand.StoneFreeLook;
import dev.sangwoo.celestialfall.stand.StoneFreeRules;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.stand.StoneFreeStance.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Stone Free's punches as they are drawn and heard (2.222.0, its basic attack: "평타 만들자 이제", asked and answered: "실
 * 없이 주먹만", "날려 보냄 (추천)", "크레이지 다이아몬드와 같게 (추천)", "주먹 소리만 (추천)"): thrown at full speed, one by one
 * or stopped short at any moment, the stand moves smoothly at 60 fps (no bone turns or moves a jump in a frame) and is
 * back at its user's shoulder after; each punch loads, holds and lands on the server's tick, fastest as it lands, its fist
 * then out in front where whoever it is for stands; afterimages show only through the strikes; each whoosh is loudest as
 * its fist lands and none shouts. Its fists are its own (no thread): a left jab, a right cross, a left hook across the
 * front and a right finisher.
 */
class StoneComboTest {
    static final float FRAME=1/60f;
    static final UUID USER=UUID.randomUUID();
    /** Runs the punches heard frame by frame from the stand held in stance {@code base}; no bone, arm or place jumps. */
    private void watch(String what,float until,int base,StoneCombo.Punch... punches)throws Exception{
        StoneCombo.put(USER,punches);
        var names=StoneFreeMotionTest.bones();var poses=new StoneFreePoses();var look=new StoneFreeLook();var shape=new GoldRush.Shape();
        float[] scratch=new float[NAMES.size()],q=new float[6];float[][] last=new float[names.size()][];
        float engage=0,ahead=Float.NaN;boolean shown=false;
        for(float t=0;t<=until;t+=FRAME){
            float delta=StoneRushTest.clock(t);
            look.only(base);look.armL=look.armR=1;shape.clear();
            boolean on=StoneCombo.pose(USER,delta,0,look,shape,scratch);shown|=on;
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
            if(on&&!Float.isNaN(ahead))assertTrue(Math.abs(shape.ahead-ahead)<.3,"it jumps on or back "+(shape.ahead-ahead)+" blocks at "+t+" ("+what+")");
            engage=shape.engage;ahead=on?shape.ahead:Float.NaN;
        }
        assertTrue(shown,what);
        assertEquals(0,engage,.02,"back at its user's shoulder ("+what+")");
        assertEquals(1,look.weights[base],.02,"at rest again ("+what+")");
    }
    private void watch(String what,float until,StoneCombo.Punch... punches)throws Exception{watch(what,until,IDLE,punches);}
    static StoneCombo.Punch punch(int combo,long tick,float aim){return StoneCombo.heard(combo,tick,0,aim);}

    @Test void thrownAtFullSpeedTheFourPunchesMoveWithoutAJumpAt60fps()throws Exception{
        int[] at={0,0,7,14,27};
        watch("the combo at full speed",4f,punch(1,at[1],Float.NaN),punch(2,at[2],Float.NaN),punch(3,at[3],Float.NaN),punch(4,at[4],Float.NaN));
        watch("the combo at someone",4f,punch(1,at[1],2.2f),punch(2,at[2],2.2f),punch(3,at[3],2.6f),punch(4,at[4],2.4f));
        watch("the combo slower",5f,punch(1,0,1.8f),punch(2,15,1.8f),punch(3,30,2f),punch(4,55,2f));
        for(int c=1;c<=4;c++)watch("punch "+c+" alone",3f,punch(c,0,2f));
        for(int base:new int[]{HERO,SUMMON,GUARD})watch("the combo from "+NAMES.get(base),4f,base,punch(1,at[1],Float.NaN),punch(2,at[2],Float.NaN),punch(3,at[3],Float.NaN),punch(4,at[4],Float.NaN));
    }
    @Test void stoppedShortAtAnyMomentItTurnsBackToItsGuardWithoutAJump()throws Exception{
        for(int c=1;c<=4;c++)for(float at:new float[]{0,.05f,.12f,StoneCombo.HIT[c]-.02f,StoneCombo.HIT[c]+.03f,StoneCombo.HIT[c]+.2f}){
            var p=punch(c,0,Float.NaN);p.stopped=at;
            watch("punch "+c+" stopped at "+at,3f,p);
            float[] w=new float[NAMES.size()];StoneCombo.stances(p,at+StoneCombo.BACK,w,1);
            assertEquals(1,w[GUARD],1e-4,"in its guard "+StoneCombo.BACK+" s after it was stopped at "+at);
        }
        var first=punch(2,0,Float.NaN);first.stopped=.12f;
        watch("a punch after one stopped short",3f,first,punch(1,4,Float.NaN));
    }
    @Test void eachLoadsHoldsAndLandsOnTheServersTickFastestAsItLands(){
        for(int c=1;c<=4;c++){
            assertEquals(StoneFreeRules.M1_CONTACT[c]/20f,StoneCombo.HIT[c],1e-6,"punch "+c+" lands on the server's tick");
            float[] w=new float[NAMES.size()];StoneCombo.stances(c,0,w,1);assertEquals(1,w[GUARD],1e-5,"from its guard");
            w=new float[NAMES.size()];StoneCombo.stances(c,StoneCombo.strikeFrom(c),w,1);assertEquals(1,w[StoneCombo.WINDS[c]],1e-5,"loaded and held");
            w=new float[NAMES.size()];StoneCombo.stances(c,StoneCombo.HIT[c],w,1);assertEquals(1,w[StoneCombo.STRIKES[c]],1e-5,"at full stretch as it lands");
            assertEquals(StoneCombo.HIT[c],StoneCombo.warp(c,StoneCombo.HIT[c]+StoneCombo.FREEZE[c]*.5f),1e-6);
            assertTrue(StoneCombo.KEYS[c][StoneCombo.KEYS[c].length-1].at()+StoneCombo.FREEZE[c]<=StoneFreeRules.M1_LENGTH[c]/20f+1e-4,"punch "+c+" back in its guard before it is over");
            float prev=0,speed=0;
            for(float t=StoneCombo.strikeFrom(c)+FRAME;t<=StoneCombo.HIT[c]+1e-4;t+=FRAME){
                w=new float[NAMES.size()];StoneCombo.stances(c,t,w,1);float s=w[StoneCombo.STRIKES[c]];
                assertTrue(s-prev>=speed-1e-4,"punch "+c+" gathers speed at "+t);speed=s-prev;prev=s;
            }
        }
        assertTrue(StoneCombo.strikeFrom(3)>StoneCombo.strikeFrom(1)&&StoneCombo.strikeFrom(4)>StoneCombo.strikeFrom(3));
        // its punches go as Crazy Diamond's do (the answer "크레이지 다이아몬드와 같게"): the same moments on the screen
        for(int c=1;c<=4;c++){
            assertEquals(DiamondCombo.HIT[c],StoneCombo.HIT[c],1e-6);assertEquals(DiamondCombo.FREEZE[c],StoneCombo.FREEZE[c],1e-6);
            assertEquals(DiamondCombo.strikeFrom(c),StoneCombo.strikeFrom(c),1e-6);
            assertEquals(CrazyDiamondRules.M1_LENGTH[c],StoneFreeRules.M1_LENGTH[c]);
        }
    }
    @Test void itsFistLandsWhereWhoeverItIsForStands(){
        for(int c=1;c<=4;c++){
            float fist=StoneCombo.fist(punch(c,0,Float.NaN),StoneCombo.HIT[c])[0];
            for(float aim=1;aim<=4;aim+=.25f){
                var p=punch(c,0,aim);float lunge=StoneCombo.lunge(p);
                assertTrue(lunge>=StoneCombo.LUNGE_MIN[c]-1e-6&&lunge<=StoneCombo.LUNGE_MAX[c]+1e-6,"punch "+c+" dashes "+lunge);
                if(lunge>StoneCombo.LUNGE_MIN[c]+1e-6&&lunge<StoneCombo.LUNGE_MAX[c]-1e-6)
                    assertEquals(aim+StoneCombo.BITE,StoneCombo.AHEAD+lunge+fist,1e-4,"punch "+c+" meets a target "+aim+" off");
            }
            assertEquals(StoneCombo.LUNGE_MIN[c],StoneCombo.lunge(punch(c,0,Float.NaN)),1e-6);
        }
        // the jab and the hook are the left fist's, the cross and the fourth the right's; the hook comes round across the front
        assertFalse(StoneCombo.RIGHT[1]);assertTrue(StoneCombo.RIGHT[2]);assertFalse(StoneCombo.RIGHT[3]);assertTrue(StoneCombo.RIGHT[4]);
        var fists=StoneRush.fists();
        float[] hook=fists[HOOK][0],wound=fists[HOOK_WIND][0];
        assertTrue(wound[1]<-.35f&&hook[1]>0&&wound[0]<hook[0]-.6f,"the hook comes round from out wide on its left ("+wound[1]+", "+wound[0]+" ahead) across the front ("+hook[1]+", "+hook[0]+" ahead)");
        assertTrue(fists[JAB][0][0]>hook[0]&&fists[CROSS][1][0]>hook[0]);
        // each loaded fist is drawn back behind where it lands; the fourth's furthest
        assertTrue(fists[JAB_WIND][0][0]<fists[JAB][0][0]-.4f&&fists[CROSS_WIND][1][0]<fists[CROSS][1][0]-.8f&&fists[FINISH_WIND][1][0]<fists[FINISH][1][0]-1.5f);
        for(int s:new int[]{JAB,CROSS,HOOK,FINISH}){float up=(float)(fists[s][s==JAB||s==HOOK?0:1][2]+StoneCombo.RAISE+StandPresence.UP);assertTrue(up>1.2f&&up<1.8f,NAMES.get(s)+" "+up+" blocks up");}
    }
    @Test void theFirstPunchsAfterimagesWaitTillTheStandIsOutInFront(){
        // the first of a combo: none while the stand still comes round from its user's shoulder (they would lie across
        // its user, and their added light turned its user white in the first film)
        StoneCombo.put(USER,punch(1,0,Float.NaN));
        float delta=StoneRushTest.clock(StoneCombo.strikeFrom(1)+.02f);
        for(float back:StoneCombo.GHOST_BACK)assertEquals(0,StoneCombo.settled(USER,delta,back),1e-6,"coming round, "+back+" s behind");
        delta=StoneRushTest.clock(StoneCombo.HIT[1]);
        assertTrue(StoneCombo.settled(USER,delta,StoneCombo.GHOST_BACK[0])>.99f,"out in front as it lands");
        assertTrue(StoneCombo.settled(USER,delta,StoneCombo.GHOST_BACK[2])>.5f,"even the last afterimage mostly shows as it lands");
        // the punches after it strike from where the last one left the stand: all of theirs
        StoneCombo.put(USER,punch(1,0,Float.NaN),punch(2,7,Float.NaN));
        delta=StoneRushTest.clock(7/20f+StoneCombo.strikeFrom(2)+.02f);
        for(float back:StoneCombo.GHOST_BACK)assertEquals(1,StoneCombo.settled(USER,delta,back),1e-6,"the second, "+back+" s behind");
    }
    @Test void itsAfterimagesLeaveNoDepthToCutTheAuraOfWhoeverIsBehindThem()throws Exception{
        // (the second film) a see-through body that left its depth on the screen cut its shape out of the aura's mask of
        // its user (or the stand) behind it, and the aura's nearly white heart filled the hole: its user went white
        var look=new StoneFreeLook();look.afterimage=true;
        assertTrue(new StoneFreeLook().set(look).afterimage,"copied with the rest of a look");
        assertFalse(new StoneFreeLook().mix(look,look,.5f).afterimage,"a look mixed of two is no afterimage");
        assertFalse(new StoneFreeLook().afterimage,"the stand itself is none");
        String renderer=Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/client/stand/StoneFreeRenderer.java"));
        // ((2.223.0) in the layer every stand's afterimages are drawn in: StandAfterimageTest)
        int layer=renderer.indexOf("if(look!=null&&look.afterimage)return StandAfterimage.of(texture,sculpted);");
        assertTrue(layer>0,"drawn see-through without writing depth");
        assertTrue(layer<renderer.indexOf("if(look!=null&&look.alpha<.999f)return sculpted?RenderLayer.getEntityTranslucentCull(texture):RenderLayer.getEntityTranslucent(texture);"),"before the see-through layer that writes depth");
        String presence=Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/client/stand/StonePresence.java"));
        int pose=presence.indexOf("StoneCombo.GHOST_BACK[i],gl,s.ghostShape"),set=presence.indexOf("gl.afterimage=true;",pose);
        assertTrue(pose>0&&set>pose&&set<presence.indexOf("dispatcher.render(ghostPuppet",pose),"each strike's afterimage is one");
    }
    @Test void afterimagesShowOnlyThroughTheStrikes(){
        for(int c=1;c<=4;c++){
            var p=punch(c,0,Float.NaN);
            assertEquals(0,StoneCombo.ghost(p,StoneCombo.strikeFrom(c)-.05f),1e-6,"not while it loads");
            assertTrue(StoneCombo.ghost(p,StoneCombo.HIT[c])>.99f,"through the strike");
            assertEquals(0,StoneCombo.ghost(p,StoneCombo.HIT[c]+StoneCombo.FREEZE[c]+.12f),1e-6,"gone soon after");
            p.stopped=StoneCombo.HIT[c]-.05f;assertEquals(0,StoneCombo.ghost(p,StoneCombo.HIT[c]),1e-6,"none for one stopped before it landed");
        }
        for(int c=1;c<4;c++)assertEquals(0,StoneCombo.charge(punch(c,0,Float.NaN),StoneCombo.strikeFrom(c)),1e-6);
        assertTrue(StoneCombo.charge(punch(4,0,Float.NaN),StoneCombo.strikeFrom(4))>.5f);
        // its afterimages are its rush's blue
        assertEquals(StoneRush.BLUE,1f,1e-6);assertTrue(StoneRush.RED<StoneRush.GREEN&&StoneRush.GREEN<StoneRush.BLUE);
    }
    @Test void eachWhooshIsLoudestAsItsFistLandsAndNoneShouts()throws Exception{
        String tool=Files.readString(Path.of("tools/stand/make_stone_m1_sounds.py"));
        for(var shout:new String[]{"decode('stone_free_punch')","decode('stone_free_rush')","decode('stone_beatdown"})assertFalse(tool.contains(shout),"nothing of its other skills' recordings: "+shout);
        for(int c=1;c<=4;c++){
            var cues=StoneCombo.cues(c);
            assertEquals("stone_punch_swing_"+c,cues[0].sound());
            // Gold Experience's swish played 5% slower: its loudest moment that much later
            assertEquals(GoldCombo.SWING_PEAK[c]/.95f,StoneCombo.SWING_PEAK[c],.002f,"swing "+c+"'s loudest moment");
            assertEquals(StoneCombo.HIT[c],cues[0].at()+StoneCombo.SWING_PEAK[c],1e-6,"swing "+c+" loudest as its fist lands");
            assertTrue(cues[0].at()>=0);
            assertEquals(1,cues.length,"punch "+c+" plays its whoosh alone");
            assertEquals("stone_punch_hit_"+c,StoneCombo.blow(c));
            for(var name:new String[]{"stone_punch_swing_"+c,"stone_punch_hit_"+c})
                assertTrue(Files.exists(Path.of("src/main/resources/assets/celestialfall/sounds/"+name+".ogg")),name);
        }
        String json=Files.readString(Path.of("src/main/resources/assets/celestialfall/sounds.json"));
        for(int c=1;c<=4;c++)for(var name:new String[]{"stone_punch_swing_"+c,"stone_punch_hit_"+c})assertTrue(json.contains("\"celestialfall:"+name+"\""),name+" in sounds.json");
    }
}
