package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.stand.CrimsonCombo.Punch;
import dev.sangwoo.celestialfall.client.stand.CrimsonCombo.User;
import dev.sangwoo.celestialfall.engine.SwingPrediction;
import dev.sangwoo.celestialfall.engine.Swings;
import dev.sangwoo.celestialfall.stand.CrimsonSwings;
import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import dev.sangwoo.celestialfall.stand.KingCrimsonStance;
import dev.sangwoo.celestialfall.stand.StarPlatinumRules;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.client.stand.CrimsonCombo.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * King Crimson's basic attack as it is drawn and heard (2.244.0, user request: "평타를 만들자", asked and answered: "손날을 섞은
 * 4타 (추천)", "날려 보냄 (추천)", "스타플래티나와 같게", "모드에 있는 타격음으로 (추천)"): each blow lands on the server's tick
 * with its hand on whom it is for, wherever they stand; whatever follows on whatever, at full speed, late or broken off at any
 * moment, no bone turns and the body goes nowhere in a jump at 60 fps, a blow this client's own player throws included, which
 * is a twentieth of a second old when it is first drawn; its sounds are of its hands alone.
 */
class CrimsonComboTest {
    private static final float FRAME=1/60f;
    /** The start of each blow of a combo kept going by a held key (ticks): the server's steps. */
    private static final int[] FULL={0,0,6,12,25};
    private static Punch punch(int combo,long tick){return heard(combo,tick,0);}

    /** Where its body is in the frame of its user (they at 0, facing 0): {blocks ahead, to their right, up, the way it faces}, as CrimsonPresence.Presence.where has it from its place beside them. */
    static double[] body(GoldRush.Shape s){
        double fx=-StandPresence.BACK,fr=StandPresence.RIGHT,from=Math.atan2(fr,fx),dist=Math.hypot(fx,fr),e=s.engage;
        double way=from+Math.toRadians(MathHelper.wrapDegrees((float)Math.toDegrees(Math.toRadians(s.side)+Math.toRadians(s.yaw)-from)))*e,far=dist+(s.ahead-dist)*e;
        return new double[]{Math.cos(way)*far,Math.sin(way)*far,s.raise*e,MathHelper.wrapDegrees(s.yaw)*e};
    }
    /** What watching a whole course of blows found: the most any bone turned, any hand went and the body went in a frame, and when. */
    private static final class Seen {double turn,moves,turns;String when="";boolean shown;double[] last;}
    /** Runs {@code u}'s blows frame by frame, each this many seconds from when the first began ({@code first}: the first frame drawn); nothing jumps. */
    private static Seen watch(String what,User u,float first,float until){
        var poses=new KingCrimsonPoses();var look=new KingCrimsonLook();var shape=new GoldRush.Shape();var last=new HashMap<String,float[]>();double[] was=null;var seen=new Seen();float out=0;
        for(float t=first;t<=until;t+=FRAME){
            float delta=StoneRushTest.clock(t);look.only(KingCrimsonStance.IDLE);shape.clear();
            boolean on=pose(u,null,delta,look,shape);seen.shown|=on;if(!on)shape.clear();
            float sum=0;for(float w:look.weights)sum+=w;assertEquals(1,sum,1e-4,what+" at "+t);
            for(var b:CrimsonRig.BONES){
                float[] p=new float[6];poses.pose(b.name(),look,6.5,p);var before=last.put(b.name(),p);if(before==null)continue;
                double turn=GoldRushTest.turn(before,p);if(turn>seen.turn){seen.turn=turn;seen.when=b.name()+" at "+t;}
                assertTrue(turn<48,what+": "+b.name()+" turns "+turn+" degrees in a frame at "+t);
                for(int k=3;k<6;k++)assertTrue(Math.abs(p[k]-before[k])<4.6,what+": "+b.name()+" goes "+(p[k]-before[k])+" units in a frame at "+t);
            }
            double[] at=body(shape);
            if(was!=null){
                double went=Math.sqrt(Math.pow(at[0]-was[0],2)+Math.pow(at[1]-was[1],2)+Math.pow(at[2]-was[2],2)),turned=Math.abs(MathHelper.wrapDegrees(at[3]-was[3]));
                seen.moves=Math.max(seen.moves,went);seen.turns=Math.max(seen.turns,turned);
                // (it comes round from its user's shoulder to whom the first is for in a fifth of a second)
                assertTrue(went<(Math.min(out,shape.engage)<.9999f&&shape.engage>=out?.95:.32),what+": its body goes "+went+" blocks in a frame at "+t);
                assertTrue(turned<17,what+": it turns "+turned+" degrees in a frame at "+t);
            }
            was=at;out=shape.engage;
        }
        assertTrue(seen.shown,what);seen.last=was;
        // back at its user's shoulder, at rest
        assertEquals(0,look.fighting(),1e-3,what);assertEquals(0,shape.engage,1e-3,what);
        return seen;
    }
    private static Punch[] combo(int... starts){var p=new Punch[starts.length];for(int i=0;i<starts.length;i++)p[i]=punch(i+1,starts[i]);return p;}
    /** The three it keeps at a time are all it needs (add): those before are over or wholly under. */
    private static User of(float far,Punch... all){return with(far,0,all);}

    @Test void nothingJumpsHoweverTheBlowsFollow(){
        for(float far:new float[]{.9f,CrimsonPunch.NO_ONE,3.4f}){
            watch("the combo at full speed, "+far,of(far,combo(FULL[1],FULL[2],FULL[3],FULL[4])),0,5);
            watch("the combo a little slower, "+far,of(far,combo(0,9,19,38)),0,6);
            watch("the combo as slow as it holds, "+far,of(far,combo(0,25,50,82)),0,8);
            for(int c=1;c<=4;c++)watch("blow "+c+" alone, "+far,of(far,punch(c,0)),0,3);
            watch("a new one after the fourth, "+far,of(far,punch(4,0),punch(1,47)),0,5);
        }
    }
    /** The local player's own: begun in a client tick, the first frame it is drawn in is up to two ticks after its start (it lands as the server's does). */
    @Test void norDoesOneThatIsAlreadyATwentiethOfASecondOldWhenItIsFirstSeen(){
        for(float first:new float[]{.02f,.05f,.066f,.099f}){
            for(int c=1;c<=4;c++)watch("blow "+c+" first seen "+first+" s in",of(2.1f,punch(c,0)),first,3);
            // the rest begin as the last goes on: their first frame too is that late
            var all=combo(FULL[1],FULL[2],FULL[3],FULL[4]);var u=of(2.1f);
            var look=new KingCrimsonLook();var shape=new GoldRush.Shape();var poses=new KingCrimsonPoses();Map<String,float[]> last=new HashMap<>();double[] was=null;int heard=0;
            for(float t=first;t<4.5f;t+=FRAME){
                while(heard<4&&t>=all[heard].received/20f+first-1e-4){u.punches.addLast(all[heard++]);while(u.punches.size()>3)u.punches.removeFirst();}
                float delta=StoneRushTest.clock(t);look.only(KingCrimsonStance.IDLE);shape.clear();if(!pose(u,null,delta,look,shape))shape.clear();
                for(var b:CrimsonRig.BONES){float[] p=new float[6];poses.pose(b.name(),look,6.5,p);var before=last.put(b.name(),p);if(before!=null)assertTrue(GoldRushTest.turn(before,p)<(first>.09f?60:54),b.name()+" turns "+GoldRushTest.turn(before,p)+" in a frame at "+t+", first seen "+first);}
                double[] at=body(shape);if(was!=null)assertTrue(Math.hypot(at[0]-was[0],at[1]-was[1])<(t<HIT[1]+.02f?.95:.32),"its body goes "+Math.hypot(at[0]-was[0],at[1]-was[1])+" at "+t+", first seen "+first);
                was=at;
            }
        }
    }
    @Test void stoppedAtAnyMomentItLetsGoOfTheBlowWithoutAJump(){
        for(int c=1;c<=4;c++)for(float at:new float[]{0,.05f,.12f,HIT[c]-.05f,HIT[c]-.01f,HIT[c]+.02f,HIT[c]+.1f,HIT[c]+.3f}){
            var p=punch(c,0);p.stopped=at;watch("blow "+c+" stopped at "+at,of(2.1f,p),0,4);
            // and the next one after it
            var q=punch(c,0);q.stopped=at;watch("one after blow "+c+" stopped at "+at,of(2.1f,q,punch(1,(long)(at*20)+25)),0,6);
        }
        // broken off in the middle of a combo
        for(int k=1;k<4;k++){var all=combo(FULL[1],FULL[2],FULL[3],FULL[4]);var some=java.util.Arrays.copyOf(all,k+1);some[k].stopped=.07f;watch("the combo broken off in blow "+(k+1),of(2.1f,some),0,5);}
    }
    /** Another skill begins over a blow it breaks off (CrimsonPresence.acting: what the stand was at is under it until it has the stand wholly): its body goes on from where it was. */
    @Test void anotherSkillGoesOnOutOfTheBlow(){
        var poses=new KingCrimsonPoses();
        int[] skills={CrimsonMoves.PUNCH,CrimsonMoves.ERASE,CrimsonMoves.HEAVY,CrimsonMoves.COUNTER};
        for(int skill:skills)for(int c=1;c<=4;c++)for(float at=.02f;at<HIT[c]+.4f;at+=.09f){
            var p=punch(c,0);p.stopped=at;var u=of(2.1f,p);Map<String,float[]> last=new HashMap<>();
            for(float t=0;t<at+.6f;t+=FRAME){
                float delta=StoneRushTest.clock(t);var look=new KingCrimsonLook();var shape=new GoldRush.Shape();pose(u,null,delta,look,shape);
                if(t>=at)CrimsonPunch.take(look,skill,t-at,CrimsonPunch.smooth((t-at)/CrimsonPunch.TAKE));
                for(var b:CrimsonRig.BONES){
                    float[] q=new float[6];poses.pose(b.name(),look,6.5,q);var before=last.put(b.name(),q);
                    if(before!=null)assertTrue(GoldRushTest.turn(before,q)<48,CrimsonMoves.NAMES[skill]+" out of blow "+c+" at "+at+": "+b.name()+" turns "+GoldRushTest.turn(before,q)+" at "+t);
                }
            }
        }
    }

    // ───────────────────────────── where its hands go ─────────────────────────────

    /** Its striking hand in the frame of its user (blocks ahead, to their right, up from their feet), {@code t} seconds into {@code now} after {@code before}. */
    private static double[] hand(Punch now,Punch before,float gap,float t,float far,double up,double tall){
        float[] at=stands(now,t,before,t+gap,far,up,tall),k=CrimsonMoves.swung(CrimsonMoves.COMBO+now.combo-1,into(now,t),false,LEFT[now.combo]);
        return new double[]{at[0]+k[0],at[1]+k[1],StandPresence.UP+at[2]+k[2]};
    }
    @Test void eachLandsOnTheServersTickWithItsHandOnThem(){
        assertArrayEquals(new boolean[]{false,true,false,true,false},LEFT,"one hand after the other");
        for(int c=1;c<=4;c++){
            assertEquals(KingCrimsonRules.M1_CONTACT[c]/20f,HIT[c],1e-6,"on the server's tick");
            assertEquals(HIT[c],warp(c,HIT[c]+FREEZE[c]*.5f),1e-6,"it stops as it lands");
            for(float far=.7f;far<=StarPlatinumRules.REACH_BIG+.4;far+=.37f)for(double up:new double[]{-.3,0,.4})for(boolean first:new boolean[]{true,false}){
                var before=first||c==1?null:punch(c-1,0);var now=punch(c,first||c==1?0:KingCrimsonRules.M1_STEP[c-1]);float gap=before==null?0:KingCrimsonRules.M1_STEP[c-1]/20f;
                // it is in them for a moment after it lands: at its nearest to the middle of them no more than a fist off
                double least=9,high=0,when=0,ahead=0,aside=9;
                for(float t=HIT[c]-.02f;t<=HIT[c]+FREEZE[c]+.05f;t+=.004f){double[] h=hand(now,before,gap,t,far,up,1.8);double off=Math.hypot(h[0]-far,h[1]);aside=Math.min(aside,Math.abs(h[1]));ahead=Math.max(ahead,h[0]);if(off<least){least=off;high=h[2];when=t;}}
                assertTrue(aside<.2,"blow "+c+" goes through its user's line: "+aside+" off it");
                // (someone right before its user it strikes on through; one at the very end of its reach its hand only just comes to)
                if(far<2.2){assertTrue(ahead>far-.2,"blow "+c+" on one "+far+" off: "+ahead);continue;}
                if(far>3.1){if(far<=(c==4?StarPlatinumRules.REACH_BIG:StarPlatinumRules.REACH)+.3)assertTrue(ahead>far-.85,"blow "+c+" on one "+far+" off: "+ahead);continue;}
                assertTrue(least<.2,"blow "+c+" on one "+far+" off goes by "+least+" from the middle of them");
                assertTrue(when>=HIT[c]-FRAME,"and no sooner than the server lands it but for a frame: "+when+" of "+HIT[c]);
                float raise=stands(now,HIT[c],before,HIT[c]+gap,far,up,1.8)[2];
                // the back of its hand across the face, its fist into the chest, its edge through the neck, and from the collar bone down across their middle
                if(raise>CrimsonPunch.DOWN+1e-4&&raise<CrimsonPunch.HIGH-1e-4)assertEquals(up+1.8*HIGH[c],high,c==4?.5:.16,"blow "+c+" at its height, "+far+" off");
                double[] in=hand(now,before,gap,HIT[c],far,up,1.8);assertTrue(Math.hypot(in[0]-far,in[1])<.42,"on them as it lands: "+Math.hypot(in[0]-far,in[1])+", blow "+c+", "+far+" off");
            }
        }
        assertTrue(HIGH[1]>HIGH[3]&&HIGH[3]>HIGH[2],"the face, the neck, the chest");
    }
    /**
     * (2.244.1, user: "근데 다른 스탠드들은 플레이어 바로 앞에 나와서 때리는데 킹크림슨만 옆에서 때리네") It is right before its user from
     * the first blow to the last, on their line to whom it strikes, facing straight down it, as near and as far as every
     * other stand; and hardly goes sideways from blow to blow.
     */
    @Test void itStandsRightBeforeItsUser(){
        assertEquals(StandPunch.AHEAD,CrimsonPunch.NEAR,1e-6);assertEquals(StandRush.NEAR,CrimsonPunch.NEAR,0);
        assertTrue(FAR<=StandPunch.AHEAD+StandPunch.LUNGE_MAX[4]+StandPunch.DRIVE[4]&&CrimsonPunch.FAR<=StandRush.FAR+.31f,"about as far out as theirs");
        for(float far=.7f;far<=4.6f;far+=.4f)for(int c=1;c<=4;c++)for(boolean first:new boolean[]{true,false})for(float t=0;t<=1.5f;t+=FRAME){
            float[] at=spot(c,t,first,Float.NaN,far,0,1.8);
            assertTrue(Math.abs(at[1])<.15,"blow "+c+" on one "+far+" off: to a side by "+at[1]);
            assertTrue(at[0]>=CrimsonPunch.NEAR-1e-4&&at[0]<=FAR+DRIVE[c]+1e-4,"before its user by "+at[0]+", blow "+c+", "+far+" off, at "+t);
        }
        // its place as it is drawn, whichever way they are from its user: straight on to them
        for(float way:new float[]{0,-50,33})for(int c=1;c<=4;c++){
            var p=punch(c,0);var look=new KingCrimsonLook();var shape=new GoldRush.Shape();assertTrue(pose(with(2.4f,way,p),null,StoneRushTest.clock(HIT[c]),look,shape));
            assertEquals(1,shape.engage,1e-3);assertEquals(way,shape.yaw,1e-3,"it faces them");assertEquals(0,shape.side,7,"and stands before its user");assertEquals(0,shape.inward,0);
        }
        // wound up it is a step back from where it strikes from
        for(int c=1;c<=4;c++)for(float far:new float[]{1,2.4f,3.4f}){
            float in=spot(c,HIT[c]-.0001f,true,Float.NaN,far,0,1.8)[0]-DRIVE[c]*StandPunch.kick(HIT[c]-.0001f,HIT[c],.07f),wound=spot(c,HIT[c]-LUNGE-.03f,true,Float.NaN,far,0,1.8)[0];
            assertTrue(in-wound>=LEAST[c]-1e-3&&in-wound<=STEPS[c]+1e-3,"a step of "+(in-wound)+", blow "+c+", "+far+" off");
        }
    }
    /** The way each hand comes through them, for its light: straight on for the fist, across for the two that sweep, down for the last; its last place is its hand's. */
    @Test void theWayItsHandGoesIsWhereItIsSeen(){
        for(int c=1;c<=4;c++){
            var p=punch(c,0);var u=of(2.1f,p);u.at=Vec3d.ZERO;u.facing=0;
            // (no place to go by before it goes)
            StoneRushTest.clock(0);assertNull(swing(u,p,HIT[c]-CrimsonMoves.M1_GOES[c-1]-.02f));
            float t=HIT[c];float delta=StoneRushTest.clock(t);var look=new KingCrimsonLook();var shape=new GoldRush.Shape();assertTrue(pose(u,null,delta,look,shape));
            u.facing=shape.yaw;var way=swing(u,p,t);assertNotNull(way);assertEquals(PLACES,way.length);
            var hand=CrimsonCombo.hand(u,p,into(p,t));assertEquals(0,hand.distanceTo(way[PLACES-1]),.02,"blow "+c+": its head is its hand");
            assertNull(p.swung,"still on its way through them");
            double longest=0;for(int i=1;i<PLACES;i++)longest=Math.max(longest,way[i].distanceTo(way[i-1]));assertTrue(longest<.35,"a smooth way, blow "+c+": "+longest);
            var went=way[PLACES-1].subtract(way[PLACES-4]).normalize();assertTrue(went.dotProduct(goes(c,shape.yaw))>.6,"blow "+c+" goes the way its light is told: "+went+" "+goes(c,shape.yaw));
            swing(u,p,through(c)+FREEZE[c]+.01f);assertNotNull(p.swung,"kept once it is through them");
        }
        assertTrue(goes(4,0).y<-.5);assertEquals(0,goes(2,0).y,0);assertTrue(goes(1,0).x>.5&&goes(3,0).x<-.5,"facing south its left is east: the first to its left, the third to its right");
    }
    @Test void itsLightNeverJumps(){
        for(int c=1;c<=4;c++)for(float stopped:new float[]{Float.NaN,.1f,HIT[c]+.02f}){
            var p=punch(c,0);p.stopped=stopped;float was=0;
            for(float t=0;t<2;t+=FRAME){float g=gathers(p,t);assertTrue(g>=0&&g<=1.0001f&&Math.abs(g-was)<.62,"blow "+c+" at "+t+": "+was+" to "+g);was=g;}
            assertEquals(0,was,.01);
        }
        assertTrue(gathers(punch(4,0),HIT[4]-.05f)>.7f,"in the hand it has raised for the fourth");assertEquals(0,gathers(punch(1,0),HIT[1]-.05f),0);
    }

    // ───────────────────────────── its light ─────────────────────────────

    /** The edge of its hand leaves one line across whom it goes through, along the very way the hand went: through where it struck, bent as the hand's way is and no more. */
    @Test void theCutLiesAlongTheWayTheHandWent(){
        // a hand come round a shoulder 1.3 blocks off, a quarter of a turn
        var way=new Vec3d[PLACES];for(int i=0;i<PLACES;i++){double a=Math.PI/2*i/(PLACES-1);way[i]=new Vec3d(1.3*Math.sin(a),0,1.3*Math.cos(a));}
        var s=CrimsonComboFx.strikes(way,new Vec3d(0,1,0));Vec3d end=way[PLACES-1],goes=end.subtract(way[PLACES-2]).normalize();
        assertTrue(s[0].dotProduct(goes)>.99,"on the way it went: "+s[0]);assertEquals(0,s[0].dotProduct(s[1]),1e-6);assertEquals(1/1.3,s[1].length(),.12,"bent as that is");
        assertTrue(s[1].dotProduct(end.multiply(-1))>0,"toward the inside of the bend");
        var cut=CrimsonComboFx.line(end,s,-.6,.6,25);assertEquals(0,cut[12].distanceTo(end),1e-9,"through where it struck");
        for(var p:cut)assertEquals(1.3,p.length(),.06,"it lies on the hand's way: "+p);
        // straight on, and with no way known
        for(int i=0;i<PLACES;i++)way[i]=new Vec3d(i*.1,0,0);
        s=CrimsonComboFx.strikes(way,new Vec3d(0,0,1));assertEquals(1,s[0].x,1e-9);assertEquals(0,s[1].length(),1e-9);
        assertEquals(new Vec3d(0,0,1),CrimsonComboFx.strikes(null,new Vec3d(0,0,1))[0]);
        // shut while the hand stands still, open at once, shut again before the next blow lands on them
        for(int c=3;c<=4;c++){
            assertEquals(0,CrimsonComboFx.open(c,0),0);assertEquals(1,CrimsonComboFx.open(c,CrimsonComboFx.OPENED),1e-4);assertEquals(0,CrimsonComboFx.open(c,CrimsonComboFx.CLOSED[c]),1e-6);
            float was=0;for(float t=0;t<.5f;t+=FRAME){float o=CrimsonComboFx.open(c,t);assertTrue(Math.abs(o-was)<.75,"in no one frame");was=o;}
        }
    }
    /** Drawn wherever the other stands' light is; small, on whom it strikes alone: nothing over the screen, no shake (as every stand's basic attack). */
    @Test void itsLightIsDrawnAndNothingIsOverTheScreen()throws Exception{
        String all=read("client/stand/StandRushFx.java");
        for(String part:new String[]{"gold|=CrimsonComboFx.prepare(mc,tickDelta,camera);","CrimsonComboFx.alpha(m);","CrimsonComboFx.additive(m);","CrimsonComboFx.tex(m);","CrimsonComboFx.frame(f,camera);"})assertTrue(all.contains(part),part);
        String fx=read("client/stand/CrimsonComboFx.java"),combo=read("client/stand/CrimsonCombo.java");
        for(String no:new String[]{".impact(",".chroma(","KagenoCamera","CrimsonEraseHud"})assertFalse(fx.contains(no)||combo.contains(no),no);
        for(int c=1;c<=4;c++)assertTrue(CrimsonComboFx.HALVES[c]<CrimsonHeavyFx.HALVES[0]&&CrimsonComboFx.SIZES[c]<=CrimsonHeavyFx.SIZES[3]&&CrimsonComboFx.SMEARS[c]<.35,"smaller than its E's, blow "+c);
        for(int c=3;c<=4;c++)assertEquals(0,CrimsonComboFx.HALVES[c],"an edge cuts: no burst");
    }
    /** Its double in the future the Epitaph shows strikes with its stand, not with its user's hands. */
    @Test void itsDoubleStrikesWithItsStand()throws Exception{
        String acts=read("client/stand/CrimsonActs.java");
        assertTrue(acts.contains("new CrimsonCombo.User();for(var a:acts)if(a.basic())")&&acts.contains("case CRIMSON->CRIMSON;"));
        assertFalse(acts.contains("g.who==Who.CRIMSON)&&g.body")||read("client/stand/CrimsonGhost.java").contains("who==CrimsonActs.Who.CRIMSON)"),"no longer the bare hands");
    }

    // ───────────────────────────── heard, asked for, broken off ─────────────────────────────

    /** The air each hand cuts is loudest as it lands, and there is no shout: made of the mod's own recordings of swishes and punches alone. */
    @Test void eachWhooshIsLoudestAsItsHandLandsAndNoneShouts()throws Exception{
        String tool=Files.readString(Path.of("tools/stand/make_crimson_m1_sounds.py")),json=Files.readString(Path.of("src/main/resources/assets/celestialfall/sounds.json"));
        var from=java.util.regex.Pattern.compile("decode\\(f?'([\\w{}]+)'\\)").matcher(tool);int seen=0;
        while(from.find()){seen++;assertTrue(from.group(1).startsWith("gold_punch_")||from.group(1).startsWith("crimson_punch_"),"made of "+from.group(1));}
        assertTrue(seen>=3);
        for(int c=1;c<=4;c++){
            var cues=cues(c);assertEquals(1,cues.length,"blow "+c+" plays its swing alone");assertEquals("crimson_punch_swing_"+c,cues[0].sound());
            assertEquals(HIT[c],cues[0].at()+SWING_PEAK[c],1e-6);assertTrue(cues[0].at()>=0);assertEquals("crimson_punch_hit_"+c,blow(c));
            for(var name:new String[]{cues[0].sound(),blow(c)}){
                assertTrue(Files.exists(Path.of("src/main/resources/assets/celestialfall/sounds/"+name+".ogg")),name);assertTrue(json.contains("\"celestialfall:"+name+"\""),name+" in sounds.json");
            }
        }
        // (its loudest moment is as late in it as Gold Experience's, which it is made of, played slower)
        for(int c=1;c<=2;c++)assertEquals(GoldCombo.SWING_PEAK[c]/.84f,SWING_PEAK[c],.02f,"swing "+c);
    }
    /**
     * Away in the time its user erased its blows are on their own screen alone: nothing the server says of the clone that
     * stands for them changes one, and once they are back the attack is as the server has it, what was thrown there forgotten.
     */
    @Test void awayItsBlowsAreNotTheServers(){
        var undone=new ArrayList<String>();var m=new CrimsonSwings();m.able=true;
        var p=new SwingPrediction(m,(swing,start)->undone.add(swing+"@"+start));
        p.apart(true);assertTrue(p.apart());long now=100;
        assertEquals(Swings.STARTED,p.press(now));assertEquals(1,m.combo);
        // the server's word of the clone, on nothing at all, for as long as there is
        for(;now<100+KingCrimsonRules.M1_STEP[1]+3;now++){p.answer(-1,true,new Swings.Told(0,0,false,0),now);p.tick(now);}
        assertTrue(undone.isEmpty(),"not taken back: "+undone);assertEquals(Swings.STARTED,p.press(now));assertEquals(2,m.combo,"it goes on to the second");
        p.stopped(now+40,now);assertTrue(m.flying(now),"the clone struck stops nothing of theirs");
        // back: on no swing, ready as the server says
        p.answer(-1,true,new Swings.Told(0,0,false,now+30),now);p.apart(false);
        assertFalse(p.apart());assertEquals(0,m.combo);assertEquals(Swings.NOTHING,p.press(now+5),"resting, as there");assertEquals(Swings.STARTED,p.press(now+31));assertEquals(1,m.combo,"a combo begun afresh");
    }

    private static String read(String f)throws Exception{return Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/"+f));}
    @Test void itIsWiredInWhereEveryBasicAttackIs()throws Exception{
        assertTrue(read("client/CelestialFallClient.java").contains("stand.CrimsonCombo.initialize();"));
        String keys=read("mixin/client/MinecraftClientMixin.java");
        assertTrue(keys.contains("||dev.sangwoo.celestialfall.client.stand.CrimsonCombo.punch()")&&keys.indexOf("CrimsonCombo.punch()")<keys.indexOf("CombatClient.punch())cir"),"before the bare hands");
        assertTrue(keys.contains("||dev.sangwoo.celestialfall.client.stand.CrimsonCombo.punching()"),"the key breaks no blocks");
        String hud=read("client/CooldownHud.java");assertTrue(hud.contains("CrimsonCombo.ready(p.getUuid())")&&hud.contains("if(!\"king_crimson\".equals(stand))dev.sangwoo.celestialfall.client.stand.CrimsonCombo.forget("));
        // a blow into a branded back comes before a blow like any other
        String combo=read("client/stand/CrimsonCombo.java");int asks=combo.indexOf("if(CrimsonErase.strike())return;");assertTrue(asks>0&&asks<combo.indexOf("EngineClient.swing(PREDICTED)",asks-1));
        // every skill of its breaks a blow off as it begins, away in the time erased too
        for(String f:new String[]{"CrimsonPunch","CrimsonErase","CrimsonHeavy","CrimsonCounter"}){String s=read("client/stand/"+f+".java");assertTrue(s.contains("CrimsonCombo.yields();"),f);assertFalse(s.contains("EngineClient.breakOff()"),f);}
        for(String f:new String[]{"CrimsonPunch","CrimsonHeavy"})assertTrue(read("client/stand/"+f+".java").contains("BotandCamera.prepareInteraction();CrimsonCombo.yieldTo(now);"),f);
        String away=read("client/stand/CrimsonClone.java");assertTrue(away.contains("if(CrimsonCombo.punch())return;")&&away.contains("CrimsonCombo.apartOver();"));
        // drawn by the one that draws the stand, over what it was at
        String stand=read("client/stand/CrimsonPresence.java");assertTrue(stand.contains("CrimsonCombo.of(owner)}")&&stand.contains("CrimsonCombo.drawn(f,delta,at,yaw,look.scale)")&&stand.contains("CrimsonCombo.glow(u,delta)"));
    }
}
