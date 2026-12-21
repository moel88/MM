package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.engine.Swings;

/**
 * (2.222.0) Stone Free's four punches as its user's client predicts them (client/stand/StoneCombo): the server's very
 * machine (StandSwings.STONE, which StoneFreeAttack runs), its punches known to give way to the stand's skills
 * (Swings.CAST), as Crazy Diamond's are (DiamondSwings): each of them stops a punch in flight on the server
 * (StoneFreeAttack.yieldTo).
 */
public final class StoneSwings extends StandSwings {
    public StoneSwings(){super(STONE);}
    @Override public boolean yieldsTo(int swing,int skill){return swing>=1&&swing<=4&&skill==Swings.CAST;}
}
