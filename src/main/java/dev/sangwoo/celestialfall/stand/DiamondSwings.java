package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.engine.Swings;

/**
 * (2.184.0) Crazy Diamond's four punches as its user's client predicts them (client/stand/DiamondCombo): the server's
 * very machine (StandSwings.DIAMOND, which CrazyDiamondAttack runs), its punches known to give way to the stand's skills
 * (Swings.CAST), as Gold Experience's are (GoldSwings): each of them stops a punch in flight on the server
 * (CrazyDiamondAttack.yieldTo).
 */
public final class DiamondSwings extends StandSwings {
    public DiamondSwings(){super(DIAMOND);}
    @Override public boolean yieldsTo(int swing,int skill){return swing>=1&&swing<=4&&skill==Swings.CAST;}
}
