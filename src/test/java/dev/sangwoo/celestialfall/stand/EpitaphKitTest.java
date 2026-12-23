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
 * What King Crimson's H knows of every character's basic attack and skills (2.239.0, EpitaphKit; 2.240.0: what is foretold of a
 * player's own keys, G, H and Z too): each of the engine's skills is named there, or here with why it need not be. A new
 * character's that is in neither fails here, and so the build: with no line it is still foretold, by the concept its keys
 * follow, but nobody has thought of when its blow lands and how far it reaches.
 */
class EpitaphKitTest {
    private static final Path MAIN=Path.of("src/main/java/dev/sangwoo/celestialfall");
    /** (none now: every one of them is named) */
    private static final Map<String,String> LEFT=Map.of();

    @Test void everySkillIsThoughtOf()throws IOException{
        String kit=Files.readString(MAIN.resolve("stand/EpitaphKit.java"));var missing=new ArrayList<String>();int seen=0;
        try(var files=Files.walk(MAIN)){
            for(var file:(Iterable<Path>)files.filter(f->f.toString().endsWith(".java"))::iterator){
                String text=Files.readString(file),name=file.getFileName().toString().replace(".java","");
                if(!text.contains("Attacks.register(")||name.equals("Attacks"))continue;
                seen++;
                boolean named=kit.contains("("+name+".")||kit.contains("."+name+".SKILL");
                if(!named&&!LEFT.containsKey(name))missing.add(name);
                if(named&&LEFT.containsKey(name))missing.add(name+" (named, and said to be left alone)");
            }
        }
        assertTrue(seen>=25,"only "+seen+" classes looked at");
        assertTrue(missing.isEmpty(),"skills King Crimson's H knows nothing of (a line in EpitaphKit, or here with why not): "+missing);
    }
    /** A key with no line: used as every character's is (CLAUDE.md: E a rush, R one strong blow, T and Y a blow close up). */
    @Test void aKeyNotNamedIsUsedByItsConcept(){
        for(int code:EpitaphKit.KEYS){
            var a=EpitaphKit.concept(code);
            assertEquals(EpitaphKit.Use.STRIKE,a.use());assertTrue(a.near()==0&&a.far()>2.5&&a.far()<4);
            assertEquals(code==SkillKeys.E,a.most()>0);
        }
        assertArrayEquals(new int[]{SkillKeys.E,SkillKeys.R,SkillKeys.T,SkillKeys.Y},EpitaphKit.KEYS);
        // (in a player's own hands, 2.240.0: G a punch after its glow, in which they neither run nor jump; H all round; Z, Q and P take nothing of their hands)
        var g=EpitaphKit.concept(SkillKeys.G);assertTrue(g.contact()>dev.sangwoo.celestialfall.combat.CutsceneGlow.TICKS&&g.legs(5,false)<1&&g.legs(g.contact(),false)==1);
        assertEquals(180,EpitaphKit.concept(SkillKeys.H).ground.wide());
        for(int code:new int[]{SkillKeys.Z,SkillKeys.Q,SkillKeys.P})assertTrue(EpitaphKit.concept(code).free);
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
