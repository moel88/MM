package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.engine.Swings;

/**
 * (2.160.0) Gold Experience's four punches as its user's client predicts them (client/stand/GoldCombo): the server's
 * very machine (StandSwings.GOLD, which GoldExperienceAttack runs), but its punches known to give way to the stand's
 * skills (Swings.CAST): every one of them (the rush, the overdrive, the healing, the beatdown's glow, the life punch,
 * the tree) stops a punch in flight on the server (GoldExperienceAttack.yieldTo), so a punch the server begins on its
 * own turn before such a skill's press comes there is stopped there at once, and is left here
 * (engine.SwingPrediction.LEFT), not taken up; drawn from the word only if the server took no skill from it after all.
 * <p>
 * Only the prediction asks this: the server's machine keeps StandSwings' answer (no skills in its line), and every
 * other rule is StandSwings' own.
 */
public final class GoldSwings extends StandSwings {
    public GoldSwings(){super(GOLD);}
    @Override public boolean yieldsTo(int swing,int skill){return swing>=1&&swing<=4&&skill==Swings.CAST;}
}
