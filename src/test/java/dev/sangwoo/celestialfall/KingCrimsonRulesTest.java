package dev.sangwoo.celestialfall;

import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import dev.sangwoo.celestialfall.stand.StarPlatinumRules;
import dev.sangwoo.celestialfall.stand.StoneFreeRules;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.stand.KingCrimsonRules.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * King Crimson's R in numbers (2.235.0, user request: "R스킬은 홀드와 그냥 R이 있고 쿨타임은 둘이 공유해 그냥 R을 누르면 적에게
 * 강펀치를 날리고 배가 동그라미 모양으로 뚫려 그리고 출혈 R홀드는 시간이 날아가고 적의 뒤로 순식간에 이동해서 적의 배에 손을 넣고 뚫은
 * 상태에서 3초동안 넣고 빼버려 이것도 출혈데미지가 있어 시간이 날아갈때는 적이 자기도 모르게 자동으로 스킬 하나를 쓰거나 2~5칸 랜덤한
 * 방향으로 움직이거나 ... 가드를 올릴 수 있어"): what the user said of it, and the numbers they were told it would have
 * (tapped 12 and a bleed of 10; held 10, 10 and a bleed of 15; a rest of 25 seconds).
 */
class KingCrimsonRulesTest {
    @Test void tappedOrHeldItRestsTwentyFiveSecondsFromItsEnd(){
        assertEquals(25*20,COOLDOWN);assertEquals(1500,ready(1000));
        // held as long as the other stands' keys that are tapped or held
        assertEquals(StoneFreeRules.T_HOLD,R_HOLD);
    }
    @Test void whatItDealsIsWhatWasTold(){
        assertEquals(12,PUNCH_DAMAGE,0);assertEquals(10,PUNCH_BLEED*BLEED_TICKS,1e-6,"the tap's bleed in all");
        assertEquals(10,STAB_DAMAGE,0);assertEquals(10,RIP_DAMAGE,0);assertEquals(15,ERASE_BLEED*BLEED_TICKS,1e-6,"the hold's bleed in all");
        assertEquals(8,PUNCH_GUARDED,0);assertEquals(CrazyDiamondRules.PUNCH_GUARDED,PUNCH_GUARDED,0,"through a guard what Crazy Diamond's lets through");
    }
    /** One bleed, five seconds of it, dealt once a second. */
    @Test void theBleedDealsOnceASecondFiveTimesAndIsOver(){
        int dealt=0;for(long age=-5;age<=BLEED_LENGTH+60;age++)if(bleeds(age)){dealt++;assertEquals(0,age%20);assertTrue(age>=20&&age<=100,"at "+age);}
        assertEquals(5,dealt);assertEquals(100,BLEED_LENGTH);assertFalse(bleeds(0),"nothing as it opens: the blow itself was");
    }
    /** The strong punches' way and their time. */
    @Test void thePunchIsAsLongAndAsFastAsTheOtherStrongPunches(){
        assertEquals(CrazyDiamondRules.PUNCH_CONTACT,PUNCH_CONTACT);assertEquals(CrazyDiamondRules.PUNCH_LENGTH,PUNCH_LENGTH);
        for(double ahead=-1;ahead<6;ahead+=.1)for(double side=-2;side<=2;side+=.25)for(double up:new double[]{-2,-1,0,1,2.5,3.2})
            assertEquals(CrazyDiamondRules.punchLane(ahead,side,up,.3),punchLane(ahead,side,up,.3),"at "+ahead+", "+side+", "+up);
        assertTrue(punchLane(StarPlatinumRules.REACH_BIG,0,0,.3));assertFalse(punchLane(-.5,0,0,.3),"no one behind");
        assertTrue(PUNCH_THROWS>=2&&PUNCH_THROWS<=4,"they hang on its arm just long enough to be seen on it");
        assertTrue(PUNCH_CONTACT+PUNCH_THROWS<PUNCH_LENGTH);
        assertTrue(FLING_GUARDED<1&&FLING_GUARDED>0);
    }
    /** Whom it erases time for: the one its user looks at, some way off their line as well, twelve blocks off at the most. */
    @Test void itTakesTheOneItsUserLooksAt(){
        // eyes 1.62 up, looking level along +x: a body (feet on the ground, .3 to each side) straight ahead
        assertEquals(0,looks(0,1.62,0,1,0,0,6,0,1.8,0,.3),1e-9);
        assertEquals(0,looks(0,1.62,0,1,0,0,ERASE_REACH,0,1.8,0,.3),1e-9,"as far as it reaches");
        assertTrue(Double.isNaN(looks(0,1.62,0,1,0,0,ERASE_REACH+.4,0,1.8,0,.3)),"too far off");
        assertTrue(Double.isNaN(looks(0,1.62,0,1,0,0,-3,0,1.8,0,.3)),"behind them");
        // a little off to a side is still them, well off is not; the further, the more
        assertTrue(looks(0,1.62,0,1,0,0,5,0,1.8,.7,.3)>.5);
        assertTrue(Double.isNaN(looks(0,1.62,0,1,0,0,5,0,1.8,1.2,.3)));
        assertFalse(Double.isNaN(looks(0,1.62,0,1,0,0,11,0,1.8,.95,.3)));assertTrue(Double.isNaN(looks(0,1.62,0,1,0,0,2,0,1.8,.95,.3)));
        // looking over their head or at their feet
        double a=Math.toRadians(40);assertTrue(Double.isNaN(looks(0,1.62,0,Math.cos(a),Math.sin(a),0,5,0,1.8,0,.3)),"over them");
        double b=Math.atan2(-1.62,4);assertFalse(Double.isNaN(looks(0,1.62,0,Math.cos(b),Math.sin(b),0,4,0,1.8,0,.3)),"at their feet");
        // of two it takes the one nearer the line; of two as near it, the nearer one
        assertTrue(chooses(.1,9)<chooses(.8,4));assertTrue(chooses(.2,3)<chooses(.2,9));
    }
    /** Time jumps as the picture over its user's screen has closed, wherever the server is by then; never before the word of it could be out. */
    @Test void timeJumpsWhenThePictureHasCoveredTheScreen(){
        assertEquals(100+ERASE_JUMP,jump(100,-1),"a press the server has no time for");
        assertEquals(97+ERASE_JUMP,jump(100,97),"from the press on its presser's own clock");
        assertEquals(100+ERASE_LEAST,jump(100,60),"one from long ago");
        assertEquals(100+ERASE_JUMP,jump(100,130),"one from ahead of the server's clock");
    }
    /** "적의 배에 손을 넣고 뚫은 상태에서 3초동안 넣고 빼버려", "2~5칸 랜덤한 방향으로 움직이거나" */
    @Test void itsArmIsInThemForTheUsersThreeSeconds(){
        assertEquals(3*20,HELD_TICKS);assertEquals(2,MOVE_LEAST,0);assertEquals(5,MOVE_MOST,0);
        // (2.235.0's film: at 3 it went through them while the picture still swept across its user's screen, and its user never saw it)
        assertTrue(STAB_AFTER>=5&&STAB_AFTER<=7,"through them within a third of a second, as the picture has cleared: "+STAB_AFTER);
        assertTrue(DEEPER_AFTER>15&&DEEPER_AFTER<HELD_TICKS-15,"further in about halfway");
        assertEquals(4,java.util.stream.IntStream.of(SKILL,MOVED,GUARDS,NOTHING).distinct().count());
        // behind them, clear of their body and of the stand between the two
        assertTrue(BEHIND>1.5&&BEHIND<2.5&&BESIDE>.6);
        // up off their feet at once, and there until it is torn out
        assertEquals(0,lifted(0),0);assertEquals(1,lifted(LIFT_TICKS),1e-9);assertEquals(1,lifted(500),0);assertEquals(0,lifted(-3),0);
        double last=0;for(double t=0;t<=LIFT_TICKS;t+=.05){double now=lifted(t);assertTrue(now>=last&&now-last<.05);last=now;}
        assertTrue(LIFT>.3&&LIFT<.6);
    }
    @Test void aGuardDoesNotStopItsArmNorArmourTheBleed()throws Exception{
        String root="src/main/resources/data/";
        String shield=Files.readString(Path.of(root+"minecraft/tags/damage_type/bypasses_shield.json")),armor=Files.readString(Path.of(root+"minecraft/tags/damage_type/bypasses_armor.json")),
            quiet=Files.readString(Path.of(root+"minecraft/tags/damage_type/no_impact.json"));
        for(String type:new String[]{"king_crimson_pierce","king_crimson_bleed"}){
            assertTrue(shield.contains("\"celestialfall:"+type+"\""),type);
            assertTrue(Files.exists(Path.of(root+"celestialfall/damage_type/"+type+".json")),type);
        }
        assertTrue(armor.contains("\"celestialfall:king_crimson_bleed\""));assertFalse(armor.contains("king_crimson_pierce"),"armour takes its share of the arm's");
        assertTrue(quiet.contains("\"celestialfall:king_crimson_bleed\""),"the bleed jolts no one");assertFalse(quiet.contains("king_crimson_pierce"));
        for(String lang:new String[]{"ko_kr","en_us"}){
            String text=Files.readString(Path.of("src/main/resources/assets/celestialfall/lang/"+lang+".json"));
            assertTrue(text.contains("\"death.attack.celestialfall.king_crimson_bleed\""),"one who dies of the bleed, in "+lang);
            assertTrue(text.contains("\"stand.botand.king_crimson\""),"its name in "+lang);
        }
    }
    /** What the rest of the server asks of it: who is on its arm does nothing, nor its user meanwhile; the bleed is no blow; sewn shut, it is over. */
    @Test void theRestOfTheServerAsksIt()throws Exception{
        String root="src/main/java/dev/sangwoo/celestialfall/";
        java.util.function.Function<String,String> read=f->{try{return Files.readString(Path.of(root+f));}catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}};
        String combat=read.apply("combat/CombatManager.java");
        assertTrue(combat.contains("KingCrimsonErase.held("),"one on its arm can do nothing");
        assertTrue(combat.contains("KingCrimsonErase.erasing("),"nor its user anything else meanwhile");
        assertTrue(read.apply("mixin/LivingCombatMixin.java").contains("KingCrimsonWound."),"a tick of the bleed is no blow");
        assertTrue(read.apply("stand/StoneFreeBody.java").contains("KingCrimsonWound.staunch("),"Stone Free sews it shut");
        String stands=read.apply("stand/StandManager.java");
        assertTrue(stands.contains("KingCrimsonPunch.forget("),"another stand's user has none of its rest");
        for(String each:new String[]{"KingCrimsonPunch.initialize()","KingCrimsonErase.initialize()","KingCrimsonWound.initialize()"})assertTrue(stands.contains(each),each);
        // staggered, held or struck down, neither goes on
        String stun=read.apply("combat/HitStun.java");
        for(String each:new String[]{"KingCrimsonPunch.struck(","KingCrimsonErase.struck("}){assertTrue(stun.contains(each),each);assertTrue(combat.contains(each),each);}
        // no other hold takes one that is on its arm; a boss reads the punch as one to be out of the way of
        assertTrue(read.apply("xchara/XCharaPull.java").contains("KingCrimsonErase.held("));
        assertTrue(read.apply("boss/BossThreats.java").contains("KingCrimsonPunch.coming("));
    }

    // ───────────────────────────── Y (2.236.0) ─────────────────────────────

    /** Asked and answered: five seconds if no one strikes the clone, a cooldown of 45 from its end. */
    @Test void theCloneStandsFiveSecondsAndRestsFortyFiveFromItsEnd(){
        assertEquals(5*20,CLONE_LENGTH);assertEquals(45*20,CLONE_COOLDOWN);assertEquals(1000+900,cloneReady(1000));
        assertTrue(CLONE_LEAST>=4&&CLONE_LEAST<=10,"Y pressed twice in a hurry does not end it: "+CLONE_LEAST);
        // back from it, a blow that was on its way to the clone (judged as far back as the engine goes) finds no one
        assertTrue(CLONE_SAFE>=dev.sangwoo.celestialfall.engine.Rewind.MAX&&CLONE_SAFE<=12,"half a second at the most: "+CLONE_SAFE);
    }
    /** (2.240.0) "미래예지를 맞은 적에게만 … 등을 평타로 치면": from behind them, near enough and looked at; nothing else is a blow into a back. */
    @Test void aBasicAttackGoesIntoABackOnlyFromBehindIt(){
        // they stand at the end of each of these ways from its user, looking the way they are gone at (their back to its user)
        for(int yaw=-180;yaw<180;yaw+=15)for(double far:new double[]{.6,1.5,2.8}){
            double r=Math.toRadians(yaw),x=-Math.sin(r)*far,z=Math.cos(r)*far;
            assertTrue(strikesBack(x,0,z,.3,yaw,yaw,0),"right behind them");
            assertFalse(strikesBack(x,0,z,.3,yaw+180,yaw,0),"to their face");assertFalse(strikesBack(x,0,z,.3,yaw+180,yaw,1),"nor on the server");
            assertFalse(strikesBack(x,0,z,.3,yaw+95,yaw,0),"from their side");
            assertTrue(strikesBack(x,0,z,.3,(float)(yaw+BACK_ASIDE-2),yaw,0)&&strikesBack(x,0,z,.3,(float)(yaw-BACK_ASIDE+2),yaw,0),"from behind to a side");
            assertFalse(strikesBack(x,0,z,.3,yaw,(float)(yaw+BACK_LOOK+3),0),"looking away from them");
            assertFalse(strikesBack(x,BACK_HIGH+.1,z,.3,yaw,yaw,0),"over its user's head");
            // the server has them where they were a moment ago: a little more is let through, never their front
            assertTrue(strikesBack(x,BACK_HIGH+.3,z,.3,(float)(yaw+BACK_ASIDE+15),(float)(yaw+BACK_LOOK+10),1));assertTrue(BACK_ASIDE+BACK_ASIDE_MORE<=100);
        }
        double most=BACK_REACH+.3;
        assertTrue(strikesBack(0,0,most-.01,.3,0,0,0)&&!strikesBack(0,0,most+.01,.3,0,0,0),"as far as the bare hands reach");
        assertTrue(strikesBack(0,0,most+.4,.3,0,0,1)&&!strikesBack(0,0,most+.7,.3,0,0,1));
        assertTrue(strikesBack(0,0,0,.3,30,30,0),"right on top of them, the way they look tells");assertFalse(strikesBack(0,0,0,.3,30,-150,0));
    }
    /** Its arm is through them STAB_AFTER ticks after its user's own press, however long the word took, and never before everyone could be told. */
    @Test void aBackIsPiercedAsItsUserSawIt(){
        assertEquals(100+STAB_AFTER,stabs(100,100));assertEquals(97+STAB_AFTER,stabs(100,97),"three ticks late");
        assertEquals(102,stabs(100,80),"however late");assertEquals(100+STAB_AFTER,stabs(100,-1),"no clock of theirs");assertEquals(100+STAB_AFTER,stabs(100,140),"none that is ahead");
        // "매우 큰 데미지": over half of a stand's health with what it bleeds, more than any one blow of its R
        assertTrue(BACK_DAMAGE>PUNCH_DAMAGE&&BACK_DAMAGE+BACK_RIP>=100);assertEquals(60,HELD_TICKS,"three seconds");
        assertTrue(BACK_DOWN<DEEPER_AFTER);
    }
    /** "분신은 가만히 서 있고": one running, jumping or falling as it is left comes to a halt as anyone who lets go of their keys, and stays. */
    @Test void theCloneComesToAHalt(){
        for(double speed:new double[]{0,.12,.28,.6}){
            double[] v={speed,0,0};double gone=0;int still=-1;
            for(int t=0;t<40;t++){gone+=v[0];v=cloneWay(v[0],v[1],v[2],true);if(still<0&&v[0]<.003)still=t;}
            assertTrue(still>=0&&still<=10,"still within half a second from "+speed+": "+still);
            assertTrue(gone<=speed*2.3,"not far from where it was left: "+gone);
        }
        // off the ground it falls as the game's bodies do, and slows less
        double[] v={.2,.42,0};double y=0,most=0;for(int t=0;t<12;t++){y+=v[1];most=Math.max(most,y);v=cloneWay(v[0],v[1],v[2],false);}
        assertTrue(most>1.1&&most<1.3,"a jump's height left to it: "+most);assertTrue(y<most,"and down again");assertTrue(v[0]>.05);
        // on the ground nothing of a fall is kept
        assertEquals(-CLONE_FALL*CLONE_DRAG,cloneWay(0,-1.5,0,true)[1],1e-9);
    }
    /**
     * What the rest of the server asks of it: its user does nothing that reaches anyone and nothing reaches them; what
     * strikes one with harm is heard of before the game asks anything of them, what takes hold of one without names who
     * does; their moves are not their body's.
     */
    @Test void theRestOfTheServerAsksTheClone()throws Exception{
        String root="src/main/java/dev/sangwoo/celestialfall/";
        java.util.function.Function<String,String> read=f->{try{return Files.readString(Path.of(root+f));}catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}};
        String combat=read.apply("combat/CombatManager.java");
        for(String each:new String[]{"KingCrimsonClone.outside(","KingCrimsonClone.struck(","KingCrimsonClone.away("})assertTrue(combat.contains(each),each);
        assertTrue(read.apply("mixin/GuardBreakNetworkMixin.java").contains("KingCrimsonClone.moved("));
        assertTrue(read.apply("mixin/CloneStruckMixin.java").contains("KingCrimsonClone.takes("));
        assertTrue(Files.readString(Path.of("src/main/resources/celestialfall.mixins.json")).contains("\"CloneStruckMixin\""));
        assertTrue(read.apply("mixin/FormationFloatMixin.java").contains("KingCrimsonClone.away("),"a clone left in the air is not thrown out for flying");
        String stands=read.apply("stand/StandManager.java");
        assertTrue(stands.contains("KingCrimsonClone.initialize()")&&stands.contains("KingCrimsonClone.forget("));
        assertTrue(stands.indexOf("KingCrimsonClone.initialize()")>stands.indexOf("StoneFreeBeatdown.initialize()"),"after what strikes it, to answer the tick it is struck");
        assertTrue(read.apply("stand/StandSummon.java").contains("KingCrimsonClone.away("),"Q does nothing meanwhile");
        // the holds that deal no harm first
        for(String f:new String[]{"stand/CrazyDiamondBeatdown","stand/GoldExperienceBeatdown","stand/StoneFreeBeatdown","stand/StarPlatinumAttack","stand/CrazyDiamondBreak","stand/StoneFreeLasso","stand/StoneFreeMobius","stand/StoneFreeSever"})
            assertTrue(java.util.regex.Pattern.compile("untouchable\\((e|o),p\\)").matcher(read.apply(f+".java")).find(),f);
        // ((2.241.0) Star Platinum's pull with these: it asks the clone by itself, for King Crimson's heavy blows knock no wind away)
        for(String f:new String[]{"xchara/XCharaUltimate","xchara/XCharaClone","xchara/XCharaWeaken","xchara/XCharaPull","samurai/SamuraiUltimate","stand/KagenoManager","stand/StarPlatinumInhale"})
            assertTrue(read.apply(f+".java").contains("KingCrimsonClone.struck("),f);
        for(String f:new String[]{"stand/KingCrimsonErase","stand/StarPlatinumTimeStop","AtomicManager"})assertTrue(read.apply(f+".java").contains("KingCrimsonClone.away("),f);
    }
    /**
     * (2.241.0) What takes hold of someone from far off before it harms them asks King Crimson's heavy blows as well as its
     * clone. CombatManager.untouchable(e, by) asks both; whoever asks the clone by itself (KingCrimsonClone.struck) asks the
     * blows by itself too (KingCrimsonHeavy.bats), but for the two ultimates, which are never knocked away, and Star
     * Platinum's pull: a wind, nothing to strike. A harm is asked of as it comes (LivingCombatMixin), whoever's it is.
     */
    @Test void whatTakesHoldFromAfarAsksTheHeavyBlowsToo()throws Exception{
        Path root=Path.of("src/main/java/dev/sangwoo/celestialfall");
        var apart=java.util.Set.of("KingCrimsonClone.java","XCharaUltimate.java","SamuraiUltimate.java","StarPlatinumInhale.java");
        java.util.List<String> silent=new java.util.ArrayList<>(),asking=new java.util.ArrayList<>();
        try(var files=Files.walk(root)){
            for(Path f:(Iterable<Path>)files.filter(x->x.toString().endsWith(".java"))::iterator){
                String text=Files.readString(f),name=f.getFileName().toString();
                if(!apart.contains(name)&&text.contains("KingCrimsonClone.struck("))(text.contains("KingCrimsonHeavy.bats(")?asking:silent).add(name);
            }
        }
        assertTrue(silent.isEmpty(),"asks King Crimson's clone and not its heavy blows (KingCrimsonHeavy.bats): "+silent);
        for(String f:new String[]{"CombatManager.java","KagenoManager.java","XCharaClone.java","XCharaPull.java","XCharaWeaken.java"})assertTrue(asking.contains(f),f);
        assertTrue(Files.readString(root.resolve("mixin/LivingCombatMixin.java")).contains("KingCrimsonHeavy.bats(p,source)"));
        // Kageno: before he breaks off what they do, and what T's slash did not reach its fire does not burn
        String kageno=Files.readString(root.resolve("stand/KagenoManager.java"));
        int asks=kageno.indexOf("if(KingCrimsonHeavy.bats(e,c.player)){if(c.skill==T)c.turned.add(e.getUuid());return;}"),breaks=kageno.indexOf("if(unblock)CombatManager.interrupt(e);");
        assertTrue(asks>0&&asks<breaks,"asked before his blow does anything to them");
        // a skill is told of before it begins (whether it is a great one is asked of it as it takes hold), and not if it does not
        String attacks=Files.readString(root.resolve("engine/Attacks.java"));
        int told=attacks.indexOf("began(p,code);"),begins=attacks.indexOf("boolean did=s.press(p,code,flags,t,pressed,payload);");
        assertTrue(told>0&&told<begins&&attacks.indexOf("else still(p,before);")>begins);
        // Kageno's own client, whose held T runs to whom its slashes struck, does not take one they were knocked away from for struck
        assertTrue(Files.readString(root.resolve("client/KagenoCastClient.java")).contains("CrimsonHeavy.bats(first,mc.player)"));
    }

    // ───────────────────────────── M1: the basic attack (2.244.0) ─────────────────────────────

    @Test void itsBasicAttackIsAsHardAndAsFastAsStarPlatinums(){
        // ("스타플래티나와 같게": 26 in all, the last lands 1.75 seconds in)
        for(int c=1;c<=4;c++){
            assertEquals(StarPlatinumRules.CONTACT[c],M1_CONTACT[c]);assertEquals(StarPlatinumRules.STEP[c],M1_STEP[c]);
            assertEquals(StarPlatinumRules.LENGTH[c],M1_LENGTH[c]);assertEquals(StarPlatinumRules.DAMAGE[c],M1_DAMAGE[c],1e-6f);
        }
        assertEquals(5,M1_CONTACT.length);assertEquals(5,M1_STEP.length);assertEquals(5,M1_LENGTH.length);assertEquals(5,M1_DAMAGE.length);
        float all=0;for(int c=1;c<=4;c++)all+=M1_DAMAGE[c];assertEquals(26f,all,1e-6f);
        assertEquals(35,M1_STEP[1]+M1_STEP[2]+M1_STEP[3]+M1_CONTACT[4],"1.75 seconds");
        assertEquals(StarPlatinumRules.BUFFER,M1_BUFFER);assertEquals(StarPlatinumRules.GRACE,M1_GRACE);assertEquals(StarPlatinumRules.REST,M1_REST);
        // ("날려 보냄") the fourth throws them as the other stands' fourth do
        assertEquals(StoneFreeRules.M1_FLY,M1_FLY,1e-9);assertEquals(StoneFreeRules.M1_FLY_UP,M1_FLY_UP,1e-9);
        for(int c=1;c<=4;c++)for(double f=0;f<=5;f+=.25)for(double side:new double[]{0,.8,1.4})
            assertEquals(StarPlatinumRules.lane(c,f,side,0,.3),m1Lane(c,f,side,0,.3),"blow "+c+" at "+f+","+side);
        assertTrue(m1Lane(4,4,0,0,.3)&&!m1Lane(1,4,0,0,.3));
        // the server's machine and the engine's moves run these numbers
        var rules=dev.sangwoo.celestialfall.stand.StandSwings.CRIMSON;
        assertSame(M1_CONTACT,rules.contact());assertSame(M1_STEP,rules.step());assertSame(M1_LENGTH,rules.length());assertFalse(rules.skills());
        var chain=dev.sangwoo.celestialfall.engine.Moves.CRIMSON;assertEquals(4,chain.size());
        int last=dev.sangwoo.celestialfall.engine.Moves.number(dev.sangwoo.celestialfall.engine.Moves.STONE.move(4));
        for(int c=1;c<=4;c++)assertEquals(last+c,dev.sangwoo.celestialfall.engine.Moves.number(chain.move(c)),"added at the end: the others keep their numbers");
        assertTrue(new dev.sangwoo.celestialfall.stand.CrimsonSwings().yieldsTo(2,dev.sangwoo.celestialfall.engine.Swings.CAST),"its blow gives way to its skills");
    }
    /** The rest of the server knows its basic attack: the attack key, the skills that take over from it, a boss, whoever foresees it. */
    @Test void theRestOfTheServerAsksItsBasicAttack()throws Exception{
        Path root=Path.of("src/main/java/dev/sangwoo/celestialfall");
        String combat=Files.readString(root.resolve("combat/CombatManager.java")),attack=Files.readString(root.resolve("stand/KingCrimsonAttack.java"));
        assertTrue(combat.contains("if(dev.sangwoo.celestialfall.stand.KingCrimsonAttack.punches(player)){"),"the attack key throws it");
        assertTrue(combat.contains("&&!dev.sangwoo.celestialfall.stand.KingCrimsonAttack.punches(p)&&"),"and is no bare-handed punch then");
        // each of its skills that uses its hands or takes its user away breaks one off as it begins, in one place
        int stop=combat.indexOf("public static void stopPunch(ServerPlayerEntity p) {");
        assertTrue(stop>0&&combat.indexOf("KingCrimsonAttack.yieldTo(p);",stop)>stop&&combat.indexOf("KingCrimsonAttack.yieldTo(p);",stop)<combat.indexOf("return;",stop),"even with no bare-handed punch under way");
        for(String f:new String[]{"KingCrimsonPunch","KingCrimsonErase","KingCrimsonHeavy","KingCrimsonCounter","KingCrimsonFate","KingCrimsonClone"})
            assertTrue(Files.readString(root.resolve("stand/"+f+".java")).contains("CombatManager.stopPunch(p);"),f);
        assertTrue(attack.contains("return KingCrimsonPunch.punching(p);"),"none over the strong punch");
        assertTrue(attack.contains("&&!CombatManager.busy(p)&&!CombatManager.cinematic(p)&&!other(p);"),"nor while E, R held, T (or its failing) or Y holds its user");
        assertTrue(attack.contains("||CombatManager.actionLocked(p)||other(p)){stop(p,s,now);continue;}"));
        assertTrue(attack.contains("Stagger.crimson(combo,s.start,now)")&&attack.contains("Moves.CRIMSON.move(combo)"));
        assertTrue(Files.readString(root.resolve("stand/StarPlatinumAttack.java")).contains("KingCrimsonAttack.struck(p);"),"stopped short as its user is struck");
        String stands=Files.readString(root.resolve("stand/StandManager.java"));
        assertTrue(stands.contains("KingCrimsonAttack.initialize();")&&stands.contains("{KingCrimsonAttack.forget(p);"),"forgotten with the stand");
        assertTrue(Files.readString(root.resolve("boss/BossThreats.java")).contains("KingCrimsonAttack.punch(p)"),"a boss sees them coming");
        assertTrue(Files.readString(root.resolve("stand/EpitaphKit.java")).contains("basic(KingCrimsonAttack.ENGINE,stand(StandSwings.CRIMSON));"),"another's H foresees them");
    }
}
