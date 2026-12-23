package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.engine.SkillKeys;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * What the minds of King Crimson's H know of every character's basic attack and E, R, T and Y (2.239.0, EpitaphKit): each of
 * the engine's skills is named there, or here with why it need not be. A new character's that is in neither fails here, and
 * so the build: with no line it is still fought with, by the concept its keys follow, but nobody has thought of how.
 */
class EpitaphKitTest {
    private static final Path MAIN=Path.of("src/main/java/dev/sangwoo/celestialfall");
    private static final String G="a key the minds leave alone (the user's choice: \"평타와 일반 스킬\", no G)",H="a key the minds leave alone (no H)";
    private static final Map<String,String> LEFT=Map.ofEntries(
        Map.entry("StarPlatinumTimeStop",H),Map.entry("GoldExperienceBeatdown",G),Map.entry("GoldExperienceTree",H),
        Map.entry("CrazyDiamondBeatdown",G),Map.entry("CrazyDiamondBreak",H),Map.entry("StoneFreeMobius",H),Map.entry("StoneFreeBeatdown",G),
        Map.entry("KingCrimsonEpitaph",H),Map.entry("SamuraiUltimate",G));

    @Test void everySkillIsThoughtOf()throws IOException{
        String kit=Files.readString(MAIN.resolve("stand/EpitaphKit.java"));var missing=new ArrayList<String>();int seen=0;
        try(var files=Files.walk(MAIN)){
            for(var file:(Iterable<Path>)files.filter(f->f.toString().endsWith(".java"))::iterator){
                String text=Files.readString(file),name=file.getFileName().toString().replace(".java","");
                if(!text.contains("Attacks.register(")||name.equals("Attacks"))continue;
                seen++;
                boolean named=kit.contains("("+name+".");
                if(!named&&!LEFT.containsKey(name))missing.add(name);
                if(named&&LEFT.containsKey(name))missing.add(name+" (named, and said to be left alone)");
            }
        }
        assertTrue(seen>=25,"only "+seen+" classes looked at");
        assertTrue(missing.isEmpty(),"skills the minds of King Crimson's H know nothing of (a line in EpitaphKit, or here with why not): "+missing);
    }
    /** A key with no line: used as every character's is (CLAUDE.md: E a rush, R one strong blow, T and Y a blow close up). */
    @Test void aKeyNotNamedIsUsedByItsConcept(){
        for(int code:EpitaphKit.KEYS){
            var a=EpitaphKit.concept(code);
            assertEquals(EpitaphKit.Use.STRIKE,a.use());assertTrue(a.near()==0&&a.far()>2.5&&a.far()<4);
            assertEquals(code==SkillKeys.E,a.most()>0);
        }
        assertArrayEquals(new int[]{SkillKeys.E,SkillKeys.R,SkillKeys.T,SkillKeys.Y},EpitaphKit.KEYS);
    }
    /** What is shown of the ground a blow passes over is what its server strikes. */
    @Test void theGroundOfABlowIsSaid(){
        assertEquals(new EpitaphKit.Ground(dev.sangwoo.celestialfall.isosang.IsosangRules.SPIN_RADIUS,180),EpitaphKit.hers(2));
        for(int swing=1;swing<=dev.sangwoo.celestialfall.isosang.IsosangRules.THRUST;swing++)assertTrue(EpitaphKit.hers(swing).reach()>=3.8);
        // (a stand's punches go no further than its fist)
        var b=new EpitaphKit.Basic(3.35,s->6,p->new StandSwings(StandSwings.STAR));assertEquals(new EpitaphKit.Ground(3.35,0),b.ground().apply(2));
    }
    /** What a stand's own reach is, a body's half width and a little left over for a step aside: a blow thrown from as far as it is used still meets one who stands still. */
    @Test void itIsThrownFromWithinReach(){
        double half=.3;
        assertTrue(StarPlatinumRules.lane(1,3.35,0,0,half)&&StarPlatinumRules.lane(StarPlatinumRules.HEAVY,3.7,0,0,half)&&StarPlatinumRules.lane(StarPlatinumRules.FINGER,4.7,0,0,half));
        assertTrue(StarPlatinumRules.rushLane(3.2,0,0,half)&&StarPlatinumRules.inhaleLane(2.7,0,0,half));
        assertTrue(GoldExperienceRules.overLane(3.7,0,0,half)&&GoldExperienceRules.lifeLane(3.7,0,0,half));
        assertTrue(CrazyDiamondRules.punchLane(3.7,0,0,half)&&CrazyDiamondRules.splashLane(4.9,0,0,half,1.8));
        assertTrue(StoneFreeRules.punchLane(9,0,0,half)&&StoneFreeRules.severLane(10.5,0,0,half));
        assertTrue(KingCrimsonRules.punchLane(3.7,0,0,half));
        assertTrue(KagenoRules.thrustLane(3.1,0,0,half));
    }
}
