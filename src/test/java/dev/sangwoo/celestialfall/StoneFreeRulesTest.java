package dev.sangwoo.celestialfall;

import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import dev.sangwoo.celestialfall.stand.GoldExperienceRules;
import dev.sangwoo.celestialfall.stand.RushKinds;
import dev.sangwoo.celestialfall.stand.StarPlatinumRules;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.stand.StoneFreeRules.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Stone Free's rush (E, 2.199.0, user request: "러쉬부터 만들자", with a recording of a rush's blows): as long as the
 * recording's steady part, its blows spread evenly through it, a little weaker a second than the other stands' rushes
 * (it is the longest), everything else theirs; the server's one rush knows it as its fourth kind.
 */
class StoneFreeRulesTest {
    @Test void itsBlowsRunEvenlyThroughTheRecordingsSteadyPart(){
        assertEquals(StarPlatinumRules.RUSH_FIRST,RUSH_FIRST,"its first blow as soon as it has come round");
        int blows=0;long last=-1;
        for(long age=0;age<=RUSH_LENGTH+10;age++){
            if(!rushBlow(age)){assertEquals(blows,rushBlows(age));continue;}
            assertEquals(rushBlowAt(blows),age,"blow "+blows);
            if(last>=0)assertTrue(age-last==2||age-last==3,"two or three ticks apart: "+(age-last));
            blows++;last=age;
            assertEquals(blows,rushBlows(age));
        }
        assertEquals(RUSH_HITS,blows);assertEquals(37,RUSH_HITS);assertEquals(RUSH_LAST,last);assertEquals(RUSH_LAST+3,RUSH_LENGTH);
        // the recording's steady part is 4.8 s long: the rush is as long (96 ticks), its blows every 2.5 ticks
        assertEquals(96,RUSH_LENGTH);assertEquals(4.8,RUSH_LENGTH/20.0,1e-9);assertEquals(25,RUSH_STEP);
        assertEquals(2.5,(RUSH_LAST-RUSH_FIRST)/(double)(RUSH_HITS-1),1e-9);
        // the longest of the stands' rushes, its blows the furthest apart
        assertTrue(RUSH_LENGTH>StarPlatinumRules.RUSH_LENGTH&&RUSH_LENGTH>GoldExperienceRules.RUSH_LENGTH&&RUSH_LENGTH>CrazyDiamondRules.RUSH_LENGTH);
        assertTrue(RUSH_STEP>GoldExperienceRules.RUSH_STEP&&RUSH_STEP>CrazyDiamondRules.RUSH_STEP&&RUSH_STEP>StarPlatinumRules.RUSH_EVERY*10);
    }
    @Test void itDealsAboutWhatTheOthersDoInAllAndLessASecond(){
        assertEquals(RUSH_HITS*RUSH_DAMAGE,RUSH_TOTAL,1e-6);assertEquals(1,RUSH_DAMAGE,1e-6);assertEquals(37,RUSH_TOTAL,1e-6);
        // in all between Gold Experience's and Star Platinum's (30 and 40), no blow harder than theirs
        assertTrue(RUSH_TOTAL>GoldExperienceRules.RUSH_TOTAL&&RUSH_TOTAL<StarPlatinumRules.RUSH_TOTAL,"in all: "+RUSH_TOTAL);
        assertTrue(RUSH_DAMAGE<=StarPlatinumRules.RUSH_DAMAGE);
        // a second, the least of the four: it lasts the longest
        double mine=RUSH_TOTAL/(RUSH_LENGTH/20.0);
        for(double theirs:new double[]{StarPlatinumRules.RUSH_TOTAL/(StarPlatinumRules.RUSH_LENGTH/20.0),GoldExperienceRules.RUSH_TOTAL/(GoldExperienceRules.RUSH_LENGTH/20.0),CrazyDiamondRules.RUSH_TOTAL/(CrazyDiamondRules.RUSH_LENGTH/20.0)})
            assertTrue(mine<theirs&&mine>theirs*.75,"a second: "+mine+" to "+theirs);
        assertEquals(500+RUSH_COOLDOWN,rushReady(500),"its cooldown from its end");
        assertEquals(StarPlatinumRules.RUSH_COOLDOWN,RUSH_COOLDOWN,"Star Platinum's ten seconds");
        assertEquals(CrazyDiamondRules.RUSH_HOLD,RUSH_HOLD,"held between blows as Crazy Diamond's hold");
    }
    @Test void itsSoundIsTheRecordingWholeItsTailRingingOutAfterTheRush()throws Exception{
        // the sound starts a tick in (StandRush.LEAD); its steady part runs as long as the rush, its tail rings out after it
        double sound=StarPlatinumRulesTest.seconds("stone_free_rush"),from=dev.sangwoo.celestialfall.client.stand.StandRush.LEAD/20.0;
        assertEquals(5.579,sound,.01,"the recording whole: "+sound+" s");
        assertTrue(sound+from>=RUSH_LENGTH/20.0,"it lasts the rush");
        assertTrue(sound+from<=RUSH_LENGTH/20.0+.9,"and rings out a little after it: "+sound+" s");
        // it is listed so the game can play it
        try(var in=StoneFreeRulesTest.class.getResourceAsStream("/assets/celestialfall/sounds.json")){
            var all=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            var one=all.getAsJsonObject("stone_free_rush").getAsJsonArray("sounds").get(0).getAsJsonObject();
            assertEquals("celestialfall:stone_free_rush",one.get("name").getAsString());assertFalse(one.get("stream").getAsBoolean());
        }
    }
    /**
     * (2.200.0, user request: "이번에는 R스킬 강펀치 얘는 다른 강펀치와 다르게 사거리가 길어 스톤프리가 팔 중간이 실로 변하고
     * 늘려서 주먹이 적을 맞추는거야"; asked and answered: "5 수평 6 누르자마자 틀기 나머지는 추천대로") Its strong punch reaches
     * ten blocks where every other strong punch reaches 4.2; its damage, what goes through a guard, its cooldown and when
     * it lands are Crazy Diamond's strong punch's; whom it strikes flies off as the others throw them.
     */
    @Test void itsStrongPunchReachesTenBlocksAndIsOtherwiseCrazyDiamonds(){
        assertEquals(10,PUNCH_REACH,1e-9,"ten blocks");
        assertTrue(PUNCH_REACH>2*StarPlatinumRules.REACH_BIG,"far longer than the other strong punches' "+StarPlatinumRules.REACH_BIG);
        assertEquals(CrazyDiamondRules.PUNCH_DAMAGE,PUNCH_DAMAGE,1e-6);assertEquals(12,PUNCH_DAMAGE,1e-6);
        assertEquals(CrazyDiamondRules.PUNCH_GUARDED,PUNCH_GUARDED,1e-6);assertEquals(8,PUNCH_GUARDED,1e-6);
        assertEquals(CrazyDiamondRules.PUNCH_COOLDOWN,PUNCH_COOLDOWN);assertEquals(20*20,PUNCH_COOLDOWN,"twenty seconds");
        assertEquals(CrazyDiamondRules.PUNCH_CONTACT,PUNCH_CONTACT);assertEquals(12,PUNCH_CONTACT,"0.6 seconds from the press");
        assertEquals(CrazyDiamondRules.FLING,FLING,1e-9);assertEquals(CrazyDiamondRules.FLING_UP,FLING_UP,1e-9);
        assertTrue(PUNCH_LENGTH>PUNCH_CONTACT+10,"the string is wound back in after the blow");
        assertEquals(900+PUNCH_COOLDOWN,punchReady(900),"its cooldown from its end");
    }
    /** Its way is the strong punches' (as wide, as low and as high, and level: "5 수평"), only longer. */
    @Test void itsLaneIsTheStrongPunchesOnlyLonger(){
        for(double forward=-1;forward<=12;forward+=.25)for(double side=-2;side<=2;side+=.25)for(double height=-2;height<=3.5;height+=.5){
            boolean others=CrazyDiamondRules.punchLane(forward,side,height,.3),its=punchLane(forward,side,height,.3);
            // whoever the others reach it reaches, and past them straight on to ten blocks
            if(others)assertTrue(its,forward+" "+side+" "+height);
            if(its&&!others)assertTrue(forward>StarPlatinumRules.REACH_BIG,"only further off: "+forward);
            if(forward>PUNCH_REACH+.3+1e-9)assertFalse(its,"no further than ten blocks: "+forward);
        }
        assertTrue(punchLane(9.9,0,0,.3)&&punchLane(10.2,0,0,.3)&&!punchLane(10.4,0,0,.3));
        // level: no higher or lower far off than close by (it is not aimed with the user's look)
        assertEquals(punchLane(2,0,2.5,.3),punchLane(9,0,2.5,.3));assertFalse(punchLane(9,0,3.2,.3));assertFalse(punchLane(9,0,-1.6,.3));
    }
    /** Its sound is the recording the user sent with the request, from its start, listed so the game can play it. */
    @Test void itsPunchSoundIsTheRecordingFromItsStart()throws Exception{
        double sound=StarPlatinumRulesTest.seconds("stone_free_punch");
        assertEquals(1.265,sound,.01,"the recording to the end of its sound: "+sound+" s");
        try(var in=StoneFreeRulesTest.class.getResourceAsStream("/assets/celestialfall/sounds.json")){
            var all=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            var one=all.getAsJsonObject("stone_free_punch").getAsJsonArray("sounds").get(0).getAsJsonObject();
            assertEquals("celestialfall:stone_free_punch",one.get("name").getAsString());assertFalse(one.get("stream").getAsBoolean());
        }
    }
    @Test void theServersOneRushKnowsItAsItsFourthKind(){
        assertEquals(3,RushKinds.STONE);assertEquals("stone_free",RushKinds.stand(RushKinds.STONE));
        assertEquals(RUSH_LENGTH,RushKinds.length(RushKinds.STONE));assertEquals(RUSH_TOTAL,RushKinds.total(RushKinds.STONE),1e-6);
        assertEquals(RUSH_DAMAGE,RushKinds.damage(RushKinds.STONE),1e-6);assertEquals(RUSH_HOLD,RushKinds.hold(RushKinds.STONE));
        assertEquals(rushReady(900),RushKinds.readyAfter(RushKinds.STONE,900));
        for(long age=0;age<=RUSH_LENGTH+5;age++)assertEquals(rushBlow(age),RushKinds.blowAt(RushKinds.STONE,age),"at "+age);
        // and the others as before
        assertEquals("star_platinum",RushKinds.stand(RushKinds.STAR));assertEquals("gold_experience",RushKinds.stand(RushKinds.GOLD));assertEquals("crazy_diamond",RushKinds.stand(RushKinds.DIAMOND));
        assertEquals(CrazyDiamondRules.RUSH_LENGTH,RushKinds.length(RushKinds.DIAMOND));assertEquals(StarPlatinumRules.RUSH_LENGTH,RushKinds.length(RushKinds.STAR));
    }

    // ───────────────────────────── Y: the thread body and the sewing (2.202.0) ─────────────────────────────
    // (user request: "그냥 Y를 누르면 몸이 실로 변해 구멍을 만들어 적의 평타를 통과 할 수 있어 최대 4회 통과 할 수 있고
    // 지속시간은 20초 20초가 지난 시점에서 쿨타임이 돌거나 20초 안에 4회 통과를 하면 쿨타임이 돌게 … Y홀드는 실로 자신의
    // 몸을 꿰매서 30회복"; asked and answered: "추천대로")

    @Test void theThreadBodyLastsTwentySecondsOrFourPasses(){
        assertEquals(20*20,BODY_LENGTH);assertEquals(4,BODY_PASSES);
        // on from its first tick to its last, with fewer than four gone through
        assertTrue(bodyOn(0,0));assertTrue(bodyOn(BODY_LENGTH-1,0));assertTrue(bodyOn(BODY_LENGTH-1,BODY_PASSES-1));
        assertFalse(bodyOn(BODY_LENGTH,0),"its twenty seconds are up");
        assertFalse(bodyOn(1,BODY_PASSES),"its fourth has gone through");
        assertFalse(bodyOn(-1,0));assertFalse(bodyOn(5,-1));
        for(int used=0;used<=BODY_PASSES;used++){
            assertEquals(BODY_PASSES-used,bodyLeft(10,used));
            assertEquals(0,bodyLeft(BODY_LENGTH,used),"none left once it is over");
        }
    }
    @Test void itRestsThirtySecondsFromWhenItEnds(){
        assertEquals(30*20,BODY_COOLDOWN);
        // from its end, whichever way it ended: its time up, its fourth through, or put away early
        assertEquals(BODY_LENGTH+BODY_COOLDOWN,bodyReady(BODY_LENGTH));
        assertEquals(137+BODY_COOLDOWN,bodyReady(137));
    }
    @Test void oneBasicAttackIsOnePassHoweverManyBlowsItIs(){
        // a striker's blows of the same basic attack say the same, and another of its combo, or one begun on another tick, does not
        assertEquals(swing(1000,2),swing(1000,2));
        assertNotEquals(swing(1000,2),swing(1000,3));
        assertNotEquals(swing(1000,2),swing(1001,2));
        for(long start=0;start<200;start++)for(int combo=0;combo<8;combo++)for(int other=0;other<8;other++)
            if(combo!=other)assertNotEquals(swing(start,combo),swing(start,other));
        // its other blows go through with its first for longer than any basic attack's blows are apart, and for less than the wait before the next
        assertTrue(BODY_SWING>=20&&BODY_SWING<=60,"two seconds at most: "+BODY_SWING);
    }
    @Test void yIsTappedOrHeldAsGoldExperiencesIs(){
        assertEquals(GoldExperienceRules.HEAL_HOLD,Y_HOLD);assertEquals(8,Y_HOLD,"0.4 seconds");
    }
    @Test void theSewingHealsThirtyInASecondAndRestsFortyFiveSeconds(){
        assertEquals(30f,SEW_HEAL);assertEquals(20,SEW_LENGTH,"a second");assertEquals(45*20,SEW_COOLDOWN);
        assertEquals(StarPlatinumRules.RUSH_SLOW,SEW_SLOW,"the slow walk of the rushes");
        assertEquals(SEW_LENGTH+SEW_COOLDOWN,sewReady(SEW_LENGTH));assertEquals(5+SEW_COOLDOWN,sewReady(5),"from when it was cut short");
        // apart from the thread body's rest
        assertNotEquals(BODY_COOLDOWN,SEW_COOLDOWN);
    }
    /** Every basic attack asks the thread body before it lands: each character's, the bare hand's, the dummy's and a mob's own blow. */
    @Test void everyBasicAttackAsksTheThreadBodyFirst()throws Exception{
        String root="src/main/java/dev/sangwoo/celestialfall/";
        for(String file:new String[]{"combat/CombatManager.java","training/TrainingDummyEntity.java","stand/StarPlatinumAttack.java","stand/GoldExperienceAttack.java",
            "stand/CrazyDiamondAttack.java","stand/StoneFreeAttack.java","stand/KingCrimsonAttack.java","stand/KagenoManager.java","isosang/IsosangAttack.java","xchara/XCharaAttack.java","mixin/LivingCombatMixin.java"}){
            String source=java.nio.file.Files.readString(java.nio.file.Path.of(root+file));
            assertTrue(source.contains("StoneFreeBody.passes("),file+" lets its basic attack through a body come undone into thread");
        }
        // a boss strikes with its character's own basic attack, so it asks there too (BossBrain has no blow of its own)
        String boss=java.nio.file.Files.readString(java.nio.file.Path.of(root+"boss/BossBrain.java"));
        assertFalse(boss.contains("damageWithoutKnockback("),"a boss's blow of its own would have to ask StoneFreeBody.passes too");
        // only Lee So-sang's basic attacks ask: her skills' blows land
        assertTrue(dev.sangwoo.celestialfall.isosang.IsosangRules.basic(1));assertTrue(dev.sangwoo.celestialfall.isosang.IsosangRules.basic(4));
        assertTrue(dev.sangwoo.celestialfall.isosang.IsosangRules.basic(dev.sangwoo.celestialfall.isosang.IsosangRules.THROWS));
        assertTrue(dev.sangwoo.celestialfall.isosang.IsosangRules.basic(dev.sangwoo.celestialfall.isosang.IsosangRules.THRUST));
        assertTrue(dev.sangwoo.celestialfall.isosang.IsosangRules.basic(dev.sangwoo.celestialfall.isosang.IsosangRules.VOLLEY));
        assertFalse(dev.sangwoo.celestialfall.isosang.IsosangRules.basic(dev.sangwoo.celestialfall.isosang.IsosangRules.SWEEP));
        assertFalse(dev.sangwoo.celestialfall.isosang.IsosangRules.basic(dev.sangwoo.celestialfall.isosang.IsosangRules.CAGE));
        assertFalse(dev.sangwoo.celestialfall.isosang.IsosangRules.basic(dev.sangwoo.celestialfall.isosang.IsosangRules.FINALE));
        assertFalse(dev.sangwoo.celestialfall.isosang.IsosangRules.basic(0));
    }
    /**
     * Its T, the severing thread (2.205.0, user request: "이번에 T스킬 실을 날려서 적을 맞추면 묶고 팔이나 다리를 절단후 출혈
     * 데미지 5초 절단당한 상대는 다리가 절단당했으면 이속이 30%느려지고 팔이 절단 당했으면 공격력이 30% 감소해 절단당한
     * 부위는 10초뒤에 돌아와"; asked and answered: "3번은 가드하면 무조거 팔만 짤리게 나머지는 추천대로"): the user's own
     * numbers, and the ones recommended and taken.
     */
    @Test void theSeveringThreadsNumbersAreTheOnesAskedAndAnswered(){
        // the user's: a bleed of five seconds, 30% slower, 30% less dealt, the part back ten seconds on
        assertEquals(100,BLEED_LENGTH);assertEquals(5,BLEED_LENGTH/20.0,1e-9);
        assertEquals(.3,SEVER_SLOW,1e-9);assertEquals(.7f,SEVER_DEALT,1e-6);assertEquals(.3f,1-SEVER_DEALT,1e-6);
        assertEquals(200,SEVER_LASTS);assertEquals(10,SEVER_LASTS/20.0,1e-9);
        // recommended and taken: twelve blocks, bound a second, 8 at the cut, 2 a second for the five seconds, thirty seconds' rest
        assertEquals(12,SEVER_REACH,1e-9);assertEquals(20,SEVER_BIND);assertEquals(8f,SEVER_DAMAGE);
        assertEquals(2f,BLEED_DAMAGE);assertEquals(20,BLEED_EVERY);assertEquals(5,BLEED_TICKS);assertEquals(10f,BLEED_TOTAL);
        assertEquals(600,SEVER_COOLDOWN);assertEquals(30,SEVER_COOLDOWN/20.0,1e-9);
        // tapped an arm, held a leg (held as long as its Y is)
        assertEquals(Y_HOLD,T_HOLD);assertEquals(0,ARM);assertEquals(1,LEG);
        // its beat: the thread there, a second's hold, the cut, reeled in; sooner home when it met no one
        assertEquals(SEVER_CONTACT+SEVER_BIND,SEVER_CUT);assertEquals(SEVER_CUT+SEVER_REEL,SEVER_LENGTH);assertEquals(SEVER_CONTACT+SEVER_REEL,SEVER_MISSED);
        assertTrue(SEVER_MISSED<SEVER_LENGTH);assertTrue(SEVER_LEASH>SEVER_REACH,"one caught at its full reach is not too far off at once");
        // its rest runs from its end, however it ended
        assertEquals(SEVER_LENGTH+SEVER_COOLDOWN,severReady(SEVER_LENGTH));assertEquals(SEVER_MISSED+SEVER_COOLDOWN,severReady(SEVER_MISSED));
    }
    /** The user's answer to the third question: "가드하면 무조건 팔만 잘리게". */
    @Test void oneWithTheirGuardUpLosesAnArmWhicheverWasAsked(){
        assertEquals(ARM,severPart(false,false),"tapped: an arm");
        assertEquals(LEG,severPart(true,false),"held: a leg");
        assertEquals(ARM,severPart(false,true),"tapped at a guard: an arm");
        assertEquals(ARM,severPart(true,true),"held at a guard: an arm all the same");
    }
    @Test void theBleedTicksOnceASecondFiveTimesAndIsOver(){
        int ticks=0;float harm=0;long last=0;
        for(long age=-5;age<=SEVER_LASTS+40;age++){
            if(bleeds(age)){
                assertEquals(BLEED_EVERY,age-last,"a second after the one before (the first a second after the cut)");
                ticks++;harm+=BLEED_DAMAGE;last=age;
            }
            assertEquals(BLEED_TICKS-ticks,bleedsLeft(age),"still to come after "+age);
        }
        assertEquals(BLEED_TICKS,ticks);assertEquals(BLEED_TOTAL,harm,1e-6);assertEquals(BLEED_LENGTH,last,"its last five seconds after the cut");
        assertFalse(bleeds(0),"the cut itself is not a tick of the bleed");
        assertTrue(BLEED_LENGTH<SEVER_LASTS,"it has stopped bleeding before the part is back");
    }
    @Test void thePartIsOffTenSecondsAndThenBack(){
        assertFalse(severed(-1));
        for(long age=0;age<SEVER_LASTS;age++)assertTrue(severed(age),"off at "+age);
        assertFalse(severed(SEVER_LASTS),"back ten seconds on");assertFalse(severed(SEVER_LASTS+100));
        // an arm off: seven tenths of whatever they deal; no arm off: all of it
        assertEquals(7f,severedHarm(10,true),1e-5);assertEquals(10f,severedHarm(10,false),1e-6);assertEquals(0f,severedHarm(0,true));
    }
    @Test void theThreadsWayIsLevelAsWideAsTheFistsAndTwelveBlocksLong(){
        double w=.3;
        assertTrue(severLane(6,0,1,w));assertTrue(severLane(SEVER_REACH,0,1,w));assertTrue(severLane(SEVER_REACH+w,0,1,w),"a body whose edge is within reach");
        assertFalse(severLane(SEVER_REACH+w+.01,0,1,w));assertFalse(severLane(-1,0,1,w),"no one behind");
        assertTrue(severLane(6,StarPlatinumRules.HALF_WIDTH+w,1,w));assertFalse(severLane(6,StarPlatinumRules.HALF_WIDTH+w+.01,1,w));
        assertFalse(severLane(6,0,StarPlatinumRules.HIGH+.01,w));assertFalse(severLane(6,0,StarPlatinumRules.LOW-.01,w));
        // as its R's, but for its length (its R reaches less far)
        for(double f=0;f<=PUNCH_REACH;f+=.25)for(double side=-1.5;side<=1.5;side+=.25)for(double h=-1;h<=3;h+=.5)
            assertEquals(punchLane(f,side,h,w),severLane(f,side,h,w),"at "+f+", "+side+", "+h);
        assertTrue(SEVER_REACH>PUNCH_REACH);
    }
    /** Where the rest of the server asks the thread: what a severed arm deals, what a bleed is not, what stops it, what snaps it, what it keeps out of. */
    @Test void theRestOfTheServerAsksTheSeveringThread()throws Exception{
        String root="src/main/java/dev/sangwoo/celestialfall/";
        java.util.function.Function<String,String> read=f->{try{return java.nio.file.Files.readString(java.nio.file.Path.of(root+f));}catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}};
        String living=read.apply("mixin/LivingCombatMixin.java");
        assertTrue(living.contains("StoneFreeSever.scale("),"everything one whose arm is off deals is scaled as it comes to whom they strike");
        assertTrue(living.contains("StoneFreeSever.dripping()"),"a tick of the bleed is no blow: no hit count, nothing cut short");
        assertTrue(read.apply("xchara/XCharaWeaken.java").contains("StoneFreeSever.factor("),"the skills that work out their harm beforehand ask too");
        assertTrue(read.apply("stand/StoneFreeBody.java").contains("StoneFreeSever.staunch("),"sewing stops a bleed at once");
        assertTrue(read.apply("stand/StoneFreeBody.java").contains("StoneFreeSever.severing("),"no thread body or sewing through a cast");
        assertTrue(read.apply("stand/StoneFreePunch.java").contains("StoneFreeSever.severing("),"no strong punch through a cast");
        assertTrue(read.apply("stand/StarPlatinumRush.java").contains("StoneFreeSever.severing("),"no rush through a cast");
        assertTrue(read.apply("combat/HitStun.java").contains("StoneFreeSever.struck("),"staggered, its thread snaps");
        assertTrue(read.apply("combat/CombatManager.java").contains("StoneFreeSever.struck("),"struck or held, its thread snaps");
        assertTrue(read.apply("stand/StandManager.java").contains("StoneFreeSever.forget("),"another stand's user has no thread");
        // neither harm is stopped by a guard; the bleed not by armour either
        String shield=java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/data/minecraft/tags/damage_type/bypasses_shield.json"));
        String armor=java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/data/minecraft/tags/damage_type/bypasses_armor.json"));
        assertTrue(shield.contains("celestialfall:stone_free_sever")&&shield.contains("celestialfall:stone_free_bleed"));
        assertTrue(armor.contains("celestialfall:stone_free_bleed"));assertFalse(armor.contains("celestialfall:stone_free_sever"),"armour takes its share of the cut");
    }
    // ───────────────────────────── H: the lasso (2.209.0) ─────────────────────────────

    /**
     * The numbers asked and answered ("10칸·30·주변 15·45초 (추천)"): the first one in its way as far as ten blocks; swung
     * twice round and slammed down for 30, everyone else round them 15. (Its rest of 45 seconds is gone with H: 2.210.0,
     * the OP command throws it, with no rest.)
     */
    @Test void theLassoIsTheNumbersTheUserTook(){
        assertEquals(10,LASSO_REACH,1e-9);assertEquals(30,LASSO_DAMAGE,1e-6);assertEquals(15,LASSO_AREA_DAMAGE,1e-6);
        assertEquals(2,LASSO_LAPS,1e-9,"swung round twice");
        assertEquals(LASSO_CONTACT+LASSO_SWING,LASSO_IMPACT);assertEquals(LASSO_IMPACT+LASSO_LOOSE,LASSO_LENGTH);
        assertTrue(LASSO_CONTACT<=8,"a tap throws it at once: "+LASSO_CONTACT);
        assertTrue(LASSO_SWING>=30&&LASSO_SWING<=40,"two laps and the slam in under two seconds: "+LASSO_SWING);
    }
    /** Its way is T's thread's, ten blocks long. */
    @Test void itCatchesTheFirstInItsWay(){
        assertTrue(lassoLane(9.9,0,0,.3));assertTrue(lassoLane(10.2,0,0,.3),"to their near side");assertFalse(lassoLane(10.5,0,0,.3));
        assertFalse(lassoLane(4,2,0,.3),"off to a side");assertFalse(lassoLane(-1,0,0,.3),"behind");
        assertEquals(severLane(5,1,0,.3),lassoLane(5,1,0,.3));
    }
    /**
     * The swing: from where they stood, yanked up into a level circle round its middle at its user's right, chest high,
     * twice round faster and faster, and over its middle down to the ground before its user. Never a jump from one tick to
     * the next (nor from one frame to the next), always going.
     */
    @Test void itSwingsThemTwiceAndSlamsThemDown(){
        double[] from={6,.2,0};
        double[] at=lassoLocal(from[0],from[1],from[2],0);
        assertArrayEquals(from,at,1e-9,"where they stood as it caught them");
        // level and round its middle once yanked in
        for(double u=LASSO_YANK;u<LASSO_SWING*.7;u+=.5){
            double[] l=lassoLocal(from[0],from[1],from[2],u);
            assertEquals(LASSO_HEIGHT,l[2],1e-6,"chest high at "+u);
            assertEquals(LASSO_RADIUS,Math.hypot(l[0],l[1]-LASSO_HUB),1e-6,"round its middle at "+u);
        }
        // over its middle, and down on the ground before its user
        double top=-1;
        for(double u=LASSO_SWING*.7;u<=LASSO_SWING;u+=.1)top=Math.max(top,lassoLocal(from[0],from[1],from[2],u)[2]);
        assertTrue(top>LASSO_HEIGHT+LASSO_RADIUS*.9,"over its middle: "+top);
        double[] end=lassoLocal(from[0],from[1],from[2],LASSO_SWING);
        assertEquals(0,end[2],1e-6,"on the ground");
        assertTrue(end[0]>3.5&&Math.abs(end[1]-LASSO_HUB)<1e-6,"before its user: "+end[0]+","+end[1]);
        assertArrayEquals(end,lassoLocal(from[0],from[1],from[2],LASSO_SWING+5),1e-9,"and there after");
        // round twice (and the little more from where they stood to before its user)
        double turned=lassoAngle(lassoFirst(from[0],from[1]),LASSO_SWING)-lassoFirst(from[0],from[1]);
        assertEquals(2*Math.PI*2,turned,.6,"twice round");
        assertEquals(1,lassoLap(lassoFirst(6,.2),LASSO_SWING*.75));
        // smooth: no tick (nor a sixtieth of a second) far from the one before, faster and faster through the laps
        double most=0,prev=-1;
        for(double u=0;u<=LASSO_SWING;u+=1/3.0){
            double[] a=lassoLocal(from[0],from[1],from[2],u),b=lassoLocal(from[0],from[1],from[2],u+1/3.0);
            double step=Math.sqrt(Math.pow(a[0]-b[0],2)+Math.pow(a[1]-b[1],2)+Math.pow(a[2]-b[2],2));
            most=Math.max(most,step);
            if(u>=LASSO_YANK&&u<LASSO_SWING*.7){assertTrue(step>=prev-1e-6,"faster and faster at "+u);prev=step;}
        }
        assertTrue(most<1.2,"no jump in a frame: "+most);
        for(double u=0;u<LASSO_YANK;u+=.25){
            double[] a=lassoLocal(from[0],from[1],from[2],u),b=lassoLocal(from[0],from[1],from[2],u+.25);
            assertTrue(Math.abs(a[2]-b[2])<.5,"yanked up smoothly at "+u);
        }
    }
    /** From the world's side: the same swing wherever its user stands and faces, the slam before them. */
    @Test void theSwingIsTheSameInTheWorld(){
        for(float yaw:new float[]{0,90,-135,170}){
            double a=Math.toRadians(yaw),fx=-Math.sin(a),fz=Math.cos(a),rx=-fz,rz=fx;
            double cx=10,cy=64,cz=-5,x=cx+fx*5+rx*.5,z=cz+fz*5+rz*.5;
            for(double u:new double[]{0,3,LASSO_YANK,20,LASSO_SWING}){
                double[] w=lassoAt(cx,cy,cz,yaw,x,64,z,u),l=lassoLocal(5,.5,0,u);
                assertEquals(cx+fx*l[0]+rx*l[1],w[0],1e-9);assertEquals(cy+l[2],w[1],1e-9);assertEquals(cz+fz*l[0]+rz*l[1],w[2],1e-9);
            }
            double[] end=lassoAt(cx,cy,cz,yaw,x,64,z,LASSO_SWING);
            double ahead=(end[0]-cx)*fx+(end[2]-cz)*fz;
            assertTrue(ahead>3.5,"slammed down before its user facing "+yaw+": "+ahead);
        }
    }
    /**
     * A player it swings swings themself (their own client), seen late by the server, or, a slow client running the ticks it
     * is behind on in a burst, a few ticks early (2.209.0's check with two clients: one caught six blocks off was three ticks
     * ahead as it was yanked, and let go of, and one caught 9.5 off two ticks ahead): kept either way; one knocked off it is not.
     */
    @Test void aPlayerAFewTicksEarlyOrLateIsStillInIt(){
        for(float yaw:new float[]{0,90,-135}){
            double a=Math.toRadians(yaw),fx=-Math.sin(a),fz=Math.cos(a),rx=-fz,rz=fx;
            for(double off:new double[]{5,6,9.5}){
                double x=fx*off,z=fz*off;
                for(long u=0;u<=LASSO_SWING;u++){
                    for(long seen=Math.max(0,u-LASSO_LAG);seen<=Math.min(LASSO_SWING,u+LASSO_AHEAD);seen++){
                        double[] at=lassoAt(0,64,0,yaw,x,64,z,seen);
                        assertTrue(lassoKept(0,64,0,yaw,x,64,z,u,at[0],at[1],at[2]),"where it had them "+(seen-u)+" ticks off, "+u+" ticks in (from "+off+", facing "+yaw+")");
                    }
                }
                // as the two clients' check: three ticks early, three ticks into the yank; looking only back, as it did, it was off all of it
                double[] early=lassoAt(0,64,0,yaw,x,64,z,6);double back=Double.MAX_VALUE;
                for(long k=0;k<=3;k++){double[] b=lassoAt(0,64,0,yaw,x,64,z,k);back=Math.min(back,Math.sqrt(sq(early[0]-b[0])+sq(early[1]-b[1])+sq(early[2]-b[2])));}
                if(off>5)assertTrue(back>LASSO_OFF,"let go of as it was, from "+off+": "+back);
                assertTrue(lassoKept(0,64,0,yaw,x,64,z,3,early[0],early[1],early[2]),"kept now, from "+off);
            }
            // knocked off: well clear of anywhere it has or will have them
            double[] mid=lassoAt(0,64,0,yaw,fx*5,64,fz*5,15);
            assertFalse(lassoKept(0,64,0,yaw,fx*5,64,fz*5,15,mid[0],mid[1]+6,mid[2]),"thrown up out of it");
            assertFalse(lassoKept(0,64,0,yaw,fx*5,64,fz*5,15,-fx*12,64,-fz*12),"pulled away behind its user");
        }
    }
    private static double sq(double v){return v*v;}
    /** ("닿으면 맞고 밀려남") whom the swung body touches on its way, anywhere along a tick's way; not one standing clear of it, or under it. */
    @Test void theSwungBodyTouchesWhoeverIsInItsWay(){
        assertTrue(lassoTouches(0,1,0,2,1,0,.6,1.8,1,0,.5,.6,1.8),"in the middle of its way");
        assertTrue(lassoTouches(0,1,0,2,1,0,.6,1.8,2,0,.8,.6,1.8),"at its end, side by side");
        assertFalse(lassoTouches(0,1,0,2,1,0,.6,1.8,1,0,1.2,.6,1.8),"clear of it");
        assertFalse(lassoTouches(0,3,0,2,3,0,.6,1.8,1,0,0,.6,1.8),"under it");
        assertTrue(lassoArea(3.9,0,0,.3));assertFalse(lassoArea(4.5,0,0,.3));assertFalse(lassoArea(1,3,0,.3));
    }

    /** The rest of the server asks the lasso: struck or held its user's is stopped; none of the stand's other skills through it; its harm a guard takes its own way. */
    @Test void theRestOfTheServerAsksTheLasso()throws Exception{
        String root="src/main/java/dev/sangwoo/celestialfall/";
        java.util.function.Function<String,String> read=f->{try{return java.nio.file.Files.readString(java.nio.file.Path.of(root+f));}catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}};
        assertTrue(read.apply("combat/HitStun.java").contains("StoneFreeLasso.struck("),"staggered, its lasso is stopped short");
        String combat=read.apply("combat/CombatManager.java");
        assertTrue(combat.contains("StoneFreeLasso.struck("),"struck or held, its lasso is stopped short");
        assertTrue(combat.contains("StoneFreeLasso.holding("),"its user can do nothing else while it holds them");
        assertTrue(read.apply("stand/StandManager.java").contains("StoneFreeLasso.forget("),"another stand's user has no lasso");
        assertTrue(read.apply("stand/StandManager.java").contains("StoneFreeLasso.initialize("));
        for(String f:new String[]{"stand/StoneFreeBody.java","stand/StoneFreePunch.java","stand/StarPlatinumRush.java","stand/StoneFreeSever.java"})
            assertTrue(read.apply(f).contains("StoneFreeLasso.lassoing("),"none of its other skills through it: "+f);
        String lasso=read.apply("stand/StoneFreeLasso.java");
        assertTrue(lasso.contains("StoneFreeSever.severing(p)")&&lasso.contains("StoneFreePunch.punching(p)")&&lasso.contains("StoneFreeBody.sewing(p)")&&lasso.contains("StarPlatinumRush.rushing(p)"),"nor it through them");
        assertTrue(lasso.contains("p.isOnGround()"),"thrown only from the ground");
        // ("가드하면 안 묶임") a guard up bounces it off
        assertTrue(lasso.contains("if(StoneFreeSever.guarding(e)){"),"a guard bounces it off");
        // the slam's over before its blows: one that turns its user back finds nothing more to stop
        assertTrue(lasso.indexOf("s.phase=0;s.end=now+LASSO_LOOSE")<lasso.indexOf("CombatManager.damageWithoutKnockback(e,blow,LASSO_DAMAGE)"));
        String shield=java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/data/minecraft/tags/damage_type/bypasses_shield.json"));
        assertFalse(shield.contains("celestialfall:stone_free_lasso"),"a guard takes its blows its own way");
        assertFalse(shield.contains("stone_free_net"),"the net is gone");
        assertTrue(java.nio.file.Files.exists(java.nio.file.Path.of("src/main/resources/data/celestialfall/damage_type/stone_free_lasso.json")));
        assertFalse(java.nio.file.Files.exists(java.nio.file.Path.of("src/main/resources/data/celestialfall/damage_type/stone_free_net.json")));
    }

    /**
     * Stone Free's H, the Möbius strip (2.210.0, "받아내고 되돌림"; 2.211.0, "쿨타임은 1분 30초로 늘리고 지속시간을 10초 늘려
     * 10초동안은 데미지 1.5배 상승 초당 피 회복 2", "10초, 띠 있는 동안만", "둘레 4칸 안의 모두", "피해 30 + 맞은 데미지"): the
     * numbers the user took.
     */
    @Test void theMobiusStripIsTheNumbersTheUserTook(){
        assertEquals(200,MOBIUS_LENGTH,"10 seconds");
        assertEquals(1800,MOBIUS_COOLDOWN,"a minute and a half");
        assertEquals(1.5,MOBIUS_DEALT,1e-6);
        assertEquals(2,MOBIUS_REGEN,1e-6,"a second");
        assertEquals(30,MOBIUS_BLAST,1e-6);
        assertEquals(4,MOBIUS_REACH,1e-9);
        assertTrue(mobiusOn(0)&&mobiusOn(199));
        assertFalse(mobiusOn(200)||mobiusOn(-1));
        // 30 and the blow's harm, all of it
        assertEquals(30,mobiusBack(0),1e-6,"a blow of no harm lets it go as well");
        assertEquals(53,mobiusBack(23),1e-6);
        assertEquals(530,mobiusBack(500),1e-6,"no most");
        assertEquals(30,mobiusBack(-5),1e-6);
        assertEquals(30,mobiusBack(Float.NaN),1e-6);
        assertEquals(15,mobiusDealt(10),1e-6);
        // healed a twentieth of it each tick: 20 over all of it, however its ticks are given (one by one, or two at once
        // as its first is caught up)
        assertEquals(20,mobiusHeal(MOBIUS_LENGTH),1e-4);
        assertEquals(.1f,mobiusHeal(1),1e-6);
        assertEquals(.2f,mobiusHeal(2),1e-6);
        assertEquals(0,mobiusHeal(0),0);
        assertEquals(0,mobiusHeal(-3),0);
        float sum=mobiusHeal(2);for(int t=2;t<MOBIUS_LENGTH;t++)sum+=mobiusHeal(1);
        assertEquals(20,sum,1e-3);
        assertTrue(mobiusReach(4,0,0,0));
        assertFalse(mobiusReach(4.2,0,0,0));
        assertTrue(mobiusReach(4.2,0,0,.3),"their width counts");
        assertFalse(mobiusReach(1,-2,0,0));
        assertFalse(mobiusReach(1,3,0,0));
        assertEquals(2800,mobiusReady(1000),"its rest runs after it");
    }
    @Test void theRestOfTheServerAsksTheMobiusStrip()throws Exception{
        String root="src/main/java/dev/sangwoo/celestialfall/";
        java.util.function.Function<String,String> read=f->{try{return java.nio.file.Files.readString(java.nio.file.Path.of(root+f));}catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}};
        String living=read.apply("mixin/LivingCombatMixin.java");
        assertTrue(living.contains("StoneFreeMobius.slides(p,source,amount)"),"a blow slides along it, taken in");
        assertTrue(living.contains("StoneFreeMobius.wearing("),"no knockback takes it");
        assertTrue(read.apply("combat/CombatManager.java").contains("StoneFreeMobius.wearing(e)"),"no stagger, incapacitation, slow or hold takes it");
        assertTrue(read.apply("engine/Launch.java").contains("StoneFreeMobius.wearing(target)"),"nothing launches it");
        assertTrue(read.apply("stand/StandManager.java").contains("StoneFreeMobius.forget("),"another stand's user has no rest of it");
        String mobius=read.apply("stand/StoneFreeMobius.java");
        assertTrue(mobius.contains("code==dev.sangwoo.celestialfall.engine.SkillKeys.H&&StandManager.stoneFree(p)"),"it is H");
        // (2.211.0, "한 번이라도 맞는 순간 뫼비우스의 띠가 방출되서 ... 즉시 끝나고 쿨타임이 흐르게") the first blow lets it go, at that tick's end
        assertTrue(mobius.contains("s.taken+=take;s.slid++;s.letGo=true;"));
        assertTrue(mobius.indexOf("else if(s.letGo)undo(p,s,now,LET_GO);")>0&&mobius.indexOf("else if(s.letGo)undo(p,s,now,LET_GO);")<mobius.indexOf("else if(!mobiusOn(now-s.start))undo(p,s,now,TIME);"),"before its time is asked");
        assertTrue(mobius.contains("float back=why==LET_GO?mobiusBack(s.taken):0;"),"only a blow's letting it go gives back");
        assertTrue(mobius.contains("s.on=false;s.letGo=false;s.ready=NoCooldownState.enabled(p)?now:mobiusReady(now);"),"its rest from then");
        assertTrue(mobius.indexOf("s.on=false;s.letGo=false;")<mobius.indexOf("hit.add(o);did.add(strike(p,o,blow,back,feet));"),"off before it gives back: that is not dealt at 1.5");
        // ("10초동안은 데미지 1.5배 상승 초당 피 회복 2") what its user deals, as it comes and worked out beforehand; healed each tick
        assertTrue(living.contains("StoneFreeMobius.scale((LivingEntity)(Object)this,source,amount)"),"what they deal, as the blow comes");
        assertTrue(read.apply("xchara/XCharaWeaken.java").contains("StoneFreeMobius.factor(dealer)"),"and for what works out its harm beforehand");
        assertTrue(read.apply("client/kageno/HitFeedback.java").contains("StoneMobius.dealt(mc.player)"),"and the damage numbers its user sees");
        assertTrue(mobius.contains("source.isOf(MOBIUS)"),"not its own giving back");
        // (the first multiplayer check healed 19.9 over its 10 s, its first tick lost as H came in after its turn of the
        // tick: each tick gives all it owes since its start)
        assertTrue(mobius.contains("int due=(int)Math.min(now-s.start+1,MOBIUS_LENGTH),more=due-s.healed;"));
        assertTrue(mobius.contains("if(more>0){s.healed=due;if(p.isAlive()&&p.getHealth()<p.getMaxHealth())p.heal(mobiusHeal(more));}"));
        assertTrue(mobius.contains("s.letGo=false;s.healed=0;"));
        // ("저 스킬은 명령어로만 남겨놓고", "/botand lasso, OP만") the lasso is its command's alone, for operators
        assertTrue(read.apply("stand/StoneFreeLasso.java").contains("literal(\"lasso\").requires(source->source.hasPermissionLevel(2))"));
        assertTrue(read.apply("CelestialFall.java").contains("StoneFreeLasso.command()"));
        assertFalse(read.apply("stand/StoneFreeLasso.java").contains("SkillKeys.H"),"H is not the lasso's");
    }
    /**
     * Its basic attack (2.222.0, user request: "평타 만들자 이제"; asked and answered: "실 없이 주먹만", "날려 보냄 (추천)",
     * "크레이지 다이아몬드와 같게 (추천)", "주먹 소리만 (추천)"): the four punches, every number Crazy Diamond's, its own.
     */
    @Test void itsPunchesAreCrazyDiamondsNumbers(){
        assertArrayEquals(CrazyDiamondRules.M1_CONTACT,M1_CONTACT);assertArrayEquals(CrazyDiamondRules.M1_STEP,M1_STEP);
        assertArrayEquals(CrazyDiamondRules.M1_LENGTH,M1_LENGTH);assertArrayEquals(CrazyDiamondRules.M1_DAMAGE,M1_DAMAGE,1e-6f);
        assertNotSame(CrazyDiamondRules.M1_CONTACT,M1_CONTACT,"its own, written out: a change to one stand's is not the other's");
        assertArrayEquals(new int[]{0,4,4,10,10},M1_CONTACT);assertArrayEquals(new int[]{0,7,7,13,0},M1_STEP);assertArrayEquals(new int[]{0,10,10,18,24},M1_LENGTH);
        float all=0;for(int c=1;c<=4;c++)all+=M1_DAMAGE[c];assertEquals(23.5f,all,1e-6f);
        assertEquals(CrazyDiamondRules.M1_BUFFER,M1_BUFFER);assertEquals(CrazyDiamondRules.M1_GRACE,M1_GRACE);assertEquals(CrazyDiamondRules.M1_REST,M1_REST);
        // ("날려 보냄") the fourth throws them as the other stands' fourth punches do, some nine blocks
        assertEquals(CrazyDiamondRules.M1_FLY,M1_FLY,1e-9);assertEquals(CrazyDiamondRules.M1_FLY_UP,M1_FLY_UP,1e-9);
        for(int c=1;c<=4;c++)for(long start:new long[]{0,100})for(long now:new long[]{start+M1_CONTACT[c],start+M1_CONTACT[c]+3})
            assertEquals(CrazyDiamondRules.m1Stagger(c,start,now,2,6),m1Stagger(c,start,now,2,6),"punch "+c+"'s stagger");
        // its way is every stand's: the fourth's the longer
        for(int c=1;c<=4;c++)for(double f=0;f<=5;f+=.25)for(double side:new double[]{0,.8,1.4})
            assertEquals(CrazyDiamondRules.m1Lane(c,f,side,0,.3),m1Lane(c,f,side,0,.3),"punch "+c+" at "+f+","+side);
        assertTrue(m1Lane(4,4,0,0,.3)&&!m1Lane(1,4,0,0,.3));
        // the server's machine and the engine's moves run these numbers
        var rules=dev.sangwoo.celestialfall.stand.StandSwings.STONE;
        assertSame(M1_CONTACT,rules.contact());assertSame(M1_STEP,rules.step());assertSame(M1_LENGTH,rules.length());assertFalse(rules.skills());
        var chain=dev.sangwoo.celestialfall.engine.Moves.STONE;assertEquals(4,chain.size());
        for(int c=1;c<=4;c++){
            var m=chain.move(c);assertTrue(dev.sangwoo.celestialfall.engine.Moves.number(m)>=0,"punch "+c+" has a number");
            assertTrue(dev.sangwoo.celestialfall.engine.Moves.number(m)>dev.sangwoo.celestialfall.engine.Moves.number(dev.sangwoo.celestialfall.engine.Moves.STAR_BEATDOWN),"added at the end: the others keep their numbers");
        }
        assertTrue(new dev.sangwoo.celestialfall.stand.StoneSwings().yieldsTo(2,dev.sangwoo.celestialfall.engine.Swings.CAST),"its punch gives way to the stand's skills");
    }
    /** (2.222.0) The rest of the server knows its punches: the attack key, the skills that take over from them, the rush, a boss. */
    @Test void theRestOfTheServerAsksItsPunches()throws Exception{
        String root="src/main/java/dev/sangwoo/celestialfall/";
        java.util.function.Function<String,String> read=f->{try{return java.nio.file.Files.readString(java.nio.file.Path.of(root+f));}catch(java.io.IOException e){throw new RuntimeException(e);}};
        String combat=read.apply("combat/CombatManager.java"),attack=read.apply("stand/StoneFreeAttack.java");
        assertTrue(combat.contains("if(dev.sangwoo.celestialfall.stand.StoneFreeAttack.punches(player)){"),"the attack key throws them");
        assertTrue(combat.contains("&&!dev.sangwoo.celestialfall.stand.StoneFreeAttack.punches(p)&&"),"and is no bare-handed punch then");
        assertTrue(read.apply("stand/StandManager.java").contains("StoneFreeAttack.initialize();"));
        assertTrue(read.apply("stand/StandManager.java").contains("{StoneFreeAttack.forget(p);"),"forgotten with the stand");
        assertTrue(read.apply("stand/StarPlatinumAttack.java").contains("StoneFreeAttack.struck(p);"),"stopped short as its user is struck");
        // R, T and G's opening punch take over from a punch in flight; the rush waits for the stand to turn back to its guard
        for(String f:new String[]{"stand/StoneFreePunch.java","stand/StoneFreeSever.java","stand/StoneFreeBeatdown.java"})assertTrue(read.apply(f).contains("StoneFreeAttack.yieldTo(p);"),f);
        String rush=read.apply("stand/StarPlatinumRush.java");
        assertTrue(rush.contains("else if(kind==STONE)StoneFreeAttack.yieldTo(p);")&&rush.contains("kind==STONE?StoneFreeAttack.guardAt(p)"));
        // no punch over its other skills that use its hands, and one in flight stops as one begins (the command's lasso as well)
        assertTrue(attack.contains("return StoneFreePunch.punching(p)||StoneFreeSever.severing(p)||StoneFreeLasso.lassoing(p)||StoneFreeBeatdown.opening(p)||StoneFreeBeatdown.involved(p);"));
        assertTrue(attack.contains("||CombatManager.actionLocked(p)||other(p)){stop(p,s,now);continue;}"));
        // ("러시·강펀치·평타 도중에는 안 되는 것") no sewing during a punch
        assertTrue(read.apply("stand/StoneFreeBody.java").contains("||StoneFreeAttack.punching(p)||"));
        assertTrue(attack.contains("Stagger.stone(combo,s.start,now)")&&attack.contains("Moves.STONE.move(combo)"));
        assertTrue(read.apply("boss/BossThreats.java").contains("StoneFreeAttack.punch(p)"),"a boss sees them coming");
    }
}
