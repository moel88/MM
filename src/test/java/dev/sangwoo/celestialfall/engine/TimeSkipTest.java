package dev.sangwoo.celestialfall.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sangwoo.celestialfall.AtomicTimeline;
import dev.sangwoo.celestialfall.isosang.GExplosionRules;
import dev.sangwoo.celestialfall.isosang.IsosangRules;
import dev.sangwoo.celestialfall.stand.KagenoRules;
import dev.sangwoo.celestialfall.stand.RushKinds;
import dev.sangwoo.celestialfall.stand.StarPlatinumRules;
import dev.sangwoo.celestialfall.xchara.XCharaCombo;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

/**
 * The time erased out of what someone is doing as they strike King Crimson's clone (2.238.0, TimeSkip): how much of it,
 * and that every attack in the mod takes part.
 */
class TimeSkipTest {
    @Test void theirLastFifthIsLeft(){
        // the user's own example: a rush of five seconds, struck a second in, goes on from its fourth
        assertEquals(80,TimeSkip.from(100));
        assertEquals(60,TimeSkip.ticks(20,100));
        // Star Platinum's rush meets the clone with its first blow: 17 ticks of its 84 go on
        assertEquals(17,StarPlatinumRules.RUSH_LENGTH-TimeSkip.from(StarPlatinumRules.RUSH_LENGTH));
        assertEquals(TimeSkip.from(StarPlatinumRules.RUSH_LENGTH)-StarPlatinumRules.RUSH_FIRST,TimeSkip.ticks(StarPlatinumRules.RUSH_FIRST,StarPlatinumRules.RUSH_LENGTH));
    }
    @Test void aSingleBlowIsBeingDrawnBackAlready(){
        for(int combo=1;combo<StarPlatinumRules.LENGTH.length;combo++){
            int length=StarPlatinumRules.LENGTH[combo],contact=StarPlatinumRules.CONTACT[combo];
            int to=contact+TimeSkip.ticks(contact,length);
            assertTrue(to>contact,"combo "+combo+" goes on");
            assertTrue(to<length,"combo "+combo+" has something left");
        }
    }
    @Test void whatIsNotBegunOrNearlyOverIsAsItIs(){
        assertEquals(0,TimeSkip.ticks(-1,84));
        for(int age=TimeSkip.from(84);age<100;age++)assertEquals(0,TimeSkip.ticks(age,84));
        // never past its end, a tick left at the least
        for(int length=1;length<600;length++)for(int age=0;age<length;age++){
            int to=age+TimeSkip.ticks(age,length);
            assertTrue(to<length&&to>=age,length+" ticks long, struck at "+age+": "+to);
        }
    }
    @Test void theBlowsOfTheTimeGoneNeverStruck(){
        // each stand's rush: its blows after the jump are the last few of them
        for(int kind:new int[]{RushKinds.STAR,RushKinds.GOLD,RushKinds.DIAMOND,RushKinds.STONE}){
            int length=RushKinds.length(kind),left=0,all=0;
            for(int age=0;age<=length;age++)if(RushKinds.blowAt(kind,age)){all++;if(age>=TimeSkip.from(length))left++;}
            assertTrue(left>=3&&left<=all/4,"kind "+kind+": "+left+" of "+all);
        }
    }
    @Test void aLongSkillGoesOnFromJustShortOfItsLastBlow(){
        // Kageno's: the last blow still lands, and nothing before it
        int[][] last={{KagenoRules.E,KagenoRules.E_FINISH},{KagenoRules.R,KagenoRules.R_RELEASE},{KagenoRules.RUSH,KagenoRules.RUSH_FINISH},{KagenoRules.Y,KagenoRules.Y_LAUNCH},{KagenoRules.H,KagenoRules.H_BEAM}};
        for(var k:last){
            assertTrue(KagenoRules.skips(k[0]));
            int from=TimeSkip.from(KagenoRules.span(k[0],0));
            // (struck in a tick, the skill's next turn is the one after)
            assertTrue(from<k[1],"skill "+k[0]+" goes on from "+from+", its last blow at "+k[1]);
            assertTrue(k[1]-from<=5,"skill "+k[0]+" waits "+(k[1]-from)+" ticks for its last blow");
        }
        for(int age:KagenoRules.eTicks())assertTrue(age<TimeSkip.from(KagenoRules.span(KagenoRules.E,0)));
        // X Chara's three cuts and its knives let go one after another, Lee So-sang's volley, T, Y and H again: theirs too
        for(int combo:new int[]{XCharaCombo.CUTTER,XCharaCombo.CUTTER_DASH,XCharaCombo.SHOT,XCharaCombo.KNIVES})theLastBlowComes("X Chara's "+combo,XCharaCombo.span(combo),XCharaCombo.lastBlow(combo));
        for(int combo:new int[]{IsosangRules.VOLLEY,IsosangRules.LUNGE,IsosangRules.CAGE,IsosangRules.FINALE})theLastBlowComes("Lee So-sang's "+combo,IsosangRules.span(combo),IsosangRules.lastBlow(combo));
        // (H's formation stands in the world and keeps its own time; G strikes as it ends)
        assertEquals(0,IsosangRules.span(IsosangRules.FORMATION));assertEquals(0,IsosangRules.span(IsosangRules.ULTIMATE));
        assertEquals(IsosangRules.G_HOLD,GExplosionRules.HIT_TICK);
        // of a hit and of T their motion alone, of Q and P nothing
        for(int skill:new int[]{KagenoRules.M1,KagenoRules.T})assertTrue(!KagenoRules.skips(skill)&&KagenoRules.span(skill,1)>0);
        for(int skill:new int[]{KagenoRules.Q,KagenoRules.P})assertTrue(!KagenoRules.skips(skill)&&KagenoRules.span(skill,0)==0);
        // the Atomic: the pillar's last seconds, which still burn
        assertTrue(TimeSkip.from(AtomicTimeline.CAST_LOCK_END)<AtomicTimeline.CAST_LOCK_END-80);
    }

    private static void theLastBlowComes(String what,int span,int last){
        int from=TimeSkip.from(span);
        assertTrue(from<last&&last-from<=3,what+" goes on from "+from+", its last blow at "+last);
    }

    // ───────────────────────── every attack takes part (rules/common/engine.md, "시간 건너뛰기") ─────────────────────────

    private static final Path MAIN=Path.of("src/main/java/dev/sangwoo/celestialfall");
    /** Why a class need not say so, for those that do not. */
    private static final String M1="basic attacks: each has one blow and nothing left to do here once it landed; the client cuts its motion",
        BLOW="one blow and nothing left to do here once it landed; the client cuts its motion (TimeSkips.blow)",
        OPENER="its opening punch has one blow (TimeSkips.blow on the client); its cutscene never begins with the clone",
        CALLED_OFF="called off as it takes the clone; its cutscene, if it has one, never begins with it",
        XCHARA_WORLD="grounds, knives and an X that are in the world by themselves and keep their own time; their user's motion is the knife's (XCharaAttack, KnifeClient)",
        NO_ATTACK="strikes no one";
    /** The server's classes of the characters that run something of their own and are not taken on (TimeSkip.register), with why. */
    private static final Map<String,String> SERVER=Map.ofEntries(
        Map.entry("stand/StarPlatinumAttack","its punches, the strong punch, Star Finger and the beatdown's opening punch: one blow each; the client cuts their motion"),
        Map.entry("stand/StarPlatinumBeatdown","the cutscene alone: it never begins with the clone"),
        Map.entry("stand/StarPlatinumTimeStop","stops time and "+NO_ATTACK),
        Map.entry("stand/GoldExperienceAttack",M1),Map.entry("stand/GoldExperienceOverdrive",BLOW),Map.entry("stand/GoldExperienceLife",BLOW),
        Map.entry("stand/GoldExperienceBeatdown",OPENER),Map.entry("stand/GoldExperienceHeal",NO_ATTACK),
        Map.entry("stand/GoldExperienceTree","the tree stays its own time (user: what is left in the world does); the client cuts the stand's kneeling to set it"),
        Map.entry("stand/CrazyDiamondAttack",M1),Map.entry("stand/CrazyDiamondPunch",BLOW),Map.entry("stand/CrazyDiamondBlood",BLOW),
        Map.entry("stand/CrazyDiamondBeatdown",OPENER),Map.entry("stand/CrazyDiamondMode",NO_ATTACK),
        Map.entry("stand/StoneFreeAttack",M1),Map.entry("stand/StoneFreePunch",BLOW),Map.entry("stand/StoneFreeSever",BLOW),
        Map.entry("stand/StoneFreeBeatdown",OPENER),Map.entry("stand/StoneFreeBody",NO_ATTACK),Map.entry("stand/StoneFreeMobius",NO_ATTACK),
        Map.entry("stand/KingCrimsonAttack",M1),Map.entry("stand/KingCrimsonPunch",BLOW),Map.entry("stand/KingCrimsonErase","its arm goes through the clone as through air and it is over; the client cuts the stand's way home"),
        Map.entry("stand/KingCrimsonCounter","its hand goes through the clone as through air and it is over; the client cuts the stand's way home"),
        Map.entry("stand/KingCrimsonFate","a counter: whoever strikes it is taken into its cutscene, which never begins with the clone"),
        Map.entry("stand/KingCrimsonClone",NO_ATTACK),Map.entry("stand/KingCrimsonWound","what its arm left in whom it struck"),
        Map.entry("stand/StandArrow",NO_ATTACK),Map.entry("stand/StandSummon",NO_ATTACK),Map.entry("stand/StandManager",NO_ATTACK),
        Map.entry("xchara/XCharaWeaken",CALLED_OFF),Map.entry("xchara/XCharaPull",CALLED_OFF),Map.entry("xchara/XCharaClone",CALLED_OFF),
        Map.entry("xchara/XCharaUltimate",CALLED_OFF),
        Map.entry("xchara/XCharaErase",XCHARA_WORLD),Map.entry("xchara/XCharaShot",XCHARA_WORLD),Map.entry("xchara/XCharaXSlash",XCHARA_WORLD),
        Map.entry("xchara/XCharaHeal",NO_ATTACK),Map.entry("xchara/XCharaBlink",NO_ATTACK),Map.entry("xchara/XCharaHack",NO_ATTACK),
        Map.entry("isosang/GArenaServer","tells who sees G's arena (the picture alone); G strikes as it ends, and has nothing left to cut (IsosangRules.span)"),
        Map.entry("samurai/SamuraiUltimate",CALLED_OFF));
    /** The client's classes that draw what a character does and cut nothing of it (TimeSkips), with why. */
    private static final Map<String,String> CLIENT=Map.ofEntries(
        Map.entry("KagenoCastClient","predicts casts that are StandClient's, which says so for them"),
        Map.entry("KagenoSwingClient","predicts hits that are StandClient's, which says so for them"),
        Map.entry("stand/StandBeatdown","the cutscene alone (its opening punch is StandAttack's)"),
        Map.entry("stand/StandTimeStop","stops time and "+NO_ATTACK),Map.entry("stand/StandArrowClient",NO_ATTACK),
        Map.entry("stand/GoldHeal",NO_ATTACK),Map.entry("stand/DiamondMode",NO_ATTACK),
        Map.entry("stand/StoneBody",NO_ATTACK),Map.entry("stand/StoneMobius",NO_ATTACK),
        Map.entry("stand/CrimsonClone",NO_ATTACK),Map.entry("stand/CrimsonWound","what its arm left in whom it struck"),
        Map.entry("stand/CrimsonEpitaph",NO_ATTACK),
        Map.entry("xchara/WeakenClient",CALLED_OFF),Map.entry("xchara/PullClient",CALLED_OFF),Map.entry("xchara/CloneClient",CALLED_OFF),
        Map.entry("xchara/XCharaClient",CALLED_OFF),
        Map.entry("xchara/EraseClient",XCHARA_WORLD),Map.entry("xchara/BladeShot",XCHARA_WORLD),Map.entry("xchara/XSlash",XCHARA_WORLD),
        Map.entry("xchara/HealClient",NO_ATTACK),Map.entry("xchara/BlinkClient",NO_ATTACK),
        Map.entry("xchara/XCharaPredict","predicts casts whose own classes answer for them"),
        Map.entry("isosang/GArenaClient","draws G's arena; G strikes as it ends, and has nothing left to cut (IsosangRules.span)"),
        Map.entry("isosang/IsosangGaugeHud","draws H's gauge"),
        Map.entry("samurai/SamuraiClient",CALLED_OFF));

    /**
     * (User: "나중에 스탠드 하나하나 추가할때마다 이거까지 적용하기엔 까다로우니까") A new stand's or character's skill that leaves this out
     * fails here, and so the build: its server class says {@code TimeSkip.register(X::skip)} or stands in the table with why not.
     */
    @Test void everyAttackOnTheServerTakesPart()throws IOException{
        check(List.of("stand","xchara","isosang","samurai"),t->t.contains("Attacks.register(")||t.contains("ServerTickEvents.END_SERVER_TICK"),t->t.contains("TimeSkip.register("),SERVER);
        // (the Atomic is of none of those packages)
        assertTrue(Files.readString(MAIN.resolve("CelestialFall.java")).contains("TimeSkip.register(AtomicManager::skip)"));
    }
    /** The same of what is drawn of it: its client class says {@code TimeSkips.motion} or {@code TimeSkips.blow} as it begins to draw one. */
    @Test void everyAttackDrawnTakesPart()throws IOException{
        check(List.of("client/stand","client/xchara","client/isosang","client/samurai"),TimeSkipTest::draws,TimeSkipTest::cuts,CLIENT);
        check(List.of("client"),TimeSkipTest::predicts,TimeSkipTest::cuts,CLIENT);
        // (Kageno's casts and hits, the Atomic, bare hands)
        for(var f:List.of("StandClient","AtomicClient","CombatClient"))assertTrue(cuts(Files.readString(MAIN.resolve("client/"+f+".java"))),f);
    }
    private static boolean predicts(String t){return t.contains("new CastPrediction(")||t.contains("SwingClient.register(");}
    private static boolean draws(String t){return predicts(t)||t.contains("registerGlobalReceiver(");}
    private static boolean cuts(String t){return t.contains("TimeSkips.motion(")||t.contains("TimeSkips.blow(");}
    /** Every class of these packages that is one of {@code which} takes part or stands in the table, which names none that is not one or does take part. */
    private static void check(List<String> packages,Predicate<String> which,Predicate<String> takesPart,Map<String,String> table)throws IOException{
        var missing=new ArrayList<String>();
        for(var pack:packages)try(var files=Files.list(MAIN.resolve(pack))){
            for(var f:files.filter(f->f.toString().endsWith(".java")).sorted().toList()){
                String name=(pack+"/"+f.getFileName()).replaceFirst("^client/","").replace(".java",""),text=Files.readString(f);
                if(!which.test(text))continue;
                if(takesPart.test(text))assertTrue(!table.containsKey(name),name+" takes part and stands in the table as one that does not");
                else if(!table.containsKey(name))missing.add(name);
            }
        }
        assertTrue(missing.isEmpty(),"time cannot be erased out of these (see rules/common/engine.md, 시간 건너뛰기): "+missing);
        for(var name:table.keySet()){
            boolean here=Files.exists(MAIN.resolve(name+".java"))||Files.exists(MAIN.resolve("client/"+name+".java"));
            assertTrue(here,name+" stands in the table and is no more");
        }
    }
}
