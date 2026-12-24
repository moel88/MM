package dev.sangwoo.celestialfall.engine;

import dev.sangwoo.celestialfall.isosang.IsosangAttack;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** (2.241.0) What a press is noted as: the last attack someone began says whether what comes from them may be turned aside (Attacks.great). */
class AttacksTest {
    /** A skill as its key; a basic attack as the basic attack it is, also one that comes in with a code of its own; what is no attack not at all. */
    @Test void aBasicAttackWithACodeOfItsOwnIsOne(){
        assertEquals(0,Attacks.noted(0));
        for(int skill:new int[]{SkillKeys.E,SkillKeys.R,SkillKeys.T,SkillKeys.Y,SkillKeys.G,SkillKeys.H})assertEquals(skill,Attacks.noted(skill),SkillKeys.name(skill));
        for(int none:new int[]{SkillKeys.Z,SkillKeys.Q,SkillKeys.F,SkillKeys.P})assertEquals(-1,Attacks.noted(none),SkillKeys.name(none));
        assertEquals(0,Attacks.noted(SkillKeys.BACK));
        // Lee So-sang's swords on her formation: the H that made it is not what flies then
        assertEquals(0,Attacks.noted(IsosangAttack.VOLLEY_CODE));
    }
}
