package dev.sangwoo.celestialfall.client.stand;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.stand.EpitaphKit;
import dev.sangwoo.celestialfall.stand.KingCrimsonEpitaph;
import dev.sangwoo.celestialfall.stand.RushKinds;
import java.io.IOException;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Map;
import java.util.regex.Pattern;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

/**
 * The red phantom of King Crimson's H does what its body will do, in that body's own motions (2.239.0, CrimsonActs): every
 * attack the minds use and (2.240.0) every key of a player's own (EpitaphKit) has its line there, or is named here with why
 * the phantom only goes and turns.
 */
class CrimsonActsTest {
    private static final Path KIT=Path.of("src/main/java/dev/sangwoo/celestialfall/stand/EpitaphKit.java");
    /** Whose skills each class of them has. */
    private static final Map<String,CrimsonActs.Who[]> OF=Map.ofEntries(
        whose("StarPlatinumRush",CrimsonActs.Who.STAR,CrimsonActs.Who.GOLD,CrimsonActs.Who.DIAMOND,CrimsonActs.Who.STONE),
        whose("StarPlatinumAttack",CrimsonActs.Who.STAR),whose("StarPlatinumInhale",CrimsonActs.Who.STAR),
        whose("GoldExperienceOverdrive",CrimsonActs.Who.GOLD),whose("GoldExperienceLife",CrimsonActs.Who.GOLD),whose("GoldExperienceHeal",CrimsonActs.Who.GOLD),
        whose("CrazyDiamondPunch",CrimsonActs.Who.DIAMOND),whose("CrazyDiamondBlood",CrimsonActs.Who.DIAMOND),whose("CrazyDiamondMode",CrimsonActs.Who.DIAMOND),
        whose("StoneFreePunch",CrimsonActs.Who.STONE),whose("StoneFreeSever",CrimsonActs.Who.STONE),whose("StoneFreeBody",CrimsonActs.Who.STONE),
        whose("KingCrimsonPunch",CrimsonActs.Who.CRIMSON),whose("KingCrimsonHeavy",CrimsonActs.Who.CRIMSON),whose("KingCrimsonCounter",CrimsonActs.Who.CRIMSON),whose("KingCrimsonFate",CrimsonActs.Who.CRIMSON),whose("KingCrimsonClone",CrimsonActs.Who.CRIMSON),
        whose("StarPlatinumTimeStop",CrimsonActs.Who.STAR),whose("GoldExperienceBeatdown",CrimsonActs.Who.GOLD),whose("GoldExperienceTree",CrimsonActs.Who.GOLD),
        whose("CrazyDiamondBeatdown",CrimsonActs.Who.DIAMOND),whose("CrazyDiamondBreak",CrimsonActs.Who.DIAMOND),whose("StoneFreeBeatdown",CrimsonActs.Who.STONE),
        whose("SamuraiUltimate",CrimsonActs.Who.HANDS),
        whose("KagenoManager",CrimsonActs.Who.KAGENO),whose("XCharaAttack",CrimsonActs.Who.XCHARA),whose("XCharaUltimate",CrimsonActs.Who.XCHARA),
        whose("IsosangAttack",CrimsonActs.Who.ISOSANG));
    private static Map.Entry<String,CrimsonActs.Who[]> whose(String name,CrimsonActs.Who... who){return Map.entry(name,who);}
    /** The skills whose phantom only goes and turns as its body will ("class key"), and why. */
    private static final Map<String,String> STILL=Map.of(
        "XCharaUltimate E","with the hack on its keys restore, copy, weaken and pull: its hand strikes nothing",
        "XCharaUltimate R","as its E","XCharaUltimate T","as its E","XCharaUltimate Y","as its E",
        "IsosangAttack E","it empowers her next swings: her body does nothing by it",
        "XCharaUltimate G","as its E: the panels strike","KagenoManager G","the Atomic is drawn by itself, and where it falls is everywhere",
        "SamuraiUltimate G","a test character's, a cutscene from its first tick",
        "KingCrimsonFate G","held it glows and walks, and then it waits to be struck: it strikes at no one of itself");

    @Test void everyAttackOfTheMindsIsDone()throws IOException{
        var line=Pattern.compile("art\\((\\w+)\\.\\w+,SkillKeys\\.([ERTY])([,)][^;]*;)").matcher(Files.readString(KIT));
        var missing=new ArrayList<String>();int seen=0;
        while(line.find()){
            String name=line.group(1),key=line.group(2),rest=line.group(3);
            if(rest.startsWith(")"))continue;                   // (left alone by the minds)
            seen++;
            int code="ERTY".indexOf(key)+1;assertEquals(new int[]{SkillKeys.E,SkillKeys.R,SkillKeys.T,SkillKeys.Y}[code-1],code);
            var whose=OF.get(name);
            if(whose==null){missing.add(name+" (whose is it?)");continue;}
            for(var who:whose){
                boolean still=STILL.containsKey(name+" "+key)&&!CrimsonActs.named(who,code);
                if(!still&&!CrimsonActs.named(who,code))missing.add(who+" "+key+" ("+name+")");
                // what is held for as long as it strikes is let go of as they will
                if(!still)assertEquals(rest.contains(".held("),CrimsonActs.held(who,code),who+" "+key+" is held");
            }
        }
        assertTrue(seen>=24,"only "+seen+" skills seen in the kit");
        assertTrue(missing.isEmpty(),"skills the phantom does not do (a line in CrimsonActs, or here with why not): "+missing);
        assertEquals(4,RushKinds.STONE+1,"a rush of another stand's: CrimsonActs has the four's");
        assertEquals(EpitaphKit.Use.values().length,3);
    }
    /** (2.240.0) So has every key of a player's own that does something with their hands. */
    @Test void everyKeyOfTheirsIsDone()throws Exception{
        var line=Pattern.compile("hand\\((?:[\\w.]+\\.)?(\\w+)\\.(?:SKILLS?|KNIFE|CASTS|LINE),SkillKeys\\.(\\w),([^;]*);").matcher(Files.readString(KIT));
        var missing=new ArrayList<String>();int seen=0;
        while(line.find()){
            String name=line.group(1),key=line.group(2),row=line.group(3);seen++;
            // (what takes nothing of their hands: a mode turned on, their body come undone; a second way of it held does)
            if(row.startsWith("self(0).free()")&&!row.contains("flags(SkillKeys.HOLD)"))continue;
            if(STILL.containsKey(name+" "+key))continue;
            var whose=OF.get(name);if(whose==null){missing.add(name+" (whose is it?)");continue;}
            int code=(int)SkillKeys.class.getField(key).get(null);
            for(var who:whose)if(!CrimsonActs.named(who,code))missing.add(who+" "+key+" ("+name+")");
        }
        assertTrue(seen>=40,"only "+seen+" keys seen in the kit");assertTrue(missing.isEmpty(),"keys the phantom does not do: "+missing);
        assertTrue(CrimsonActs.named(CrimsonActs.Who.KAGENO,SkillKeys.T+CrimsonActs.HELD));
    }
    @Test void everythingIsKeptWhereItIsSaid()throws Exception{
        assertTrue(CrimsonActs.ALL.size()>=15);
        for(var kept:CrimsonActs.ALL){
            var f=Class.forName(CrimsonActs.class.getPackageName()+"."+kept.of(),false,getClass().getClassLoader()).getDeclaredField(kept.name());
            assertTrue(Modifier.isStatic(f.getModifiers())&&Map.class.isAssignableFrom(f.getType()),kept+" is a map of whom it draws");
            assertTrue(f.getGenericType().getTypeName().startsWith("java.util.Map<java.util.UUID,"),kept+" is by their id: "+f.getGenericType());
        }
    }
    @Test void eachSkillIsDrawnForAsLongAsItLasts(){
        for(var who:CrimsonActs.Who.values())for(int code:new int[]{SkillKeys.E,SkillKeys.R,SkillKeys.T,SkillKeys.Y,SkillKeys.G,SkillKeys.H}){
            int length=CrimsonActs.lengths(who).applyAsInt(code);assertTrue(length>=0&&length<120,who+" "+code+": "+length);
        }
    }
    @Test void onlyTheLastOfItIsRemembered(){
        var acts=new ArrayDeque<CrimsonActs.Act>();
        for(int i=0;i<9;i++)acts.addLast(act(KingCrimsonEpitaph.BASIC,i*5));
        CrimsonActs.forget(acts,41);assertEquals(5,acts.size());assertEquals(20,acts.peekFirst().at);
        CrimsonActs.forget(acts,40+CrimsonActs.KEPT);assertEquals(1,acts.size(),"the punches before are what the last goes on from, for so long");
        CrimsonActs.forget(acts,41+CrimsonActs.KEPT);assertTrue(acts.isEmpty());
        // a rush counts from when it was let go
        var rush=act(KingCrimsonEpitaph.PRESS,0);rush.let=50;acts.addLast(rush);
        CrimsonActs.forget(acts,50+CrimsonActs.KEPT);assertEquals(1,acts.size());CrimsonActs.forget(acts,51+CrimsonActs.KEPT);assertTrue(acts.isEmpty());
    }
    /** A cutscene skill, a formation: remembered for as long as they are at it. */
    @Test void theLongOnesAreRememberedLonger(){
        for(int code:new int[]{SkillKeys.G,SkillKeys.H}){
            var acts=new ArrayDeque<CrimsonActs.Act>();acts.addLast(new CrimsonActs.Act(0,KingCrimsonEpitaph.PRESS,code,0,0,0,Vec3d.ZERO));
            CrimsonActs.forget(acts,CrimsonActs.LONG);assertEquals(1,acts.size());CrimsonActs.forget(acts,CrimsonActs.LONG+1);assertTrue(acts.isEmpty());
        }
    }
    private static CrimsonActs.Act act(int act,long at){return new CrimsonActs.Act(at,act,SkillKeys.E,1,0,0,Vec3d.ZERO);}
}
