package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.engine.Swings;

/**
 * (2.244.0) King Crimson's four as its user's client predicts them (client/stand/CrimsonCombo): the server's very machine
 * (StandSwings.CRIMSON, which KingCrimsonAttack runs), its blows known to give way to the stand's skills (Swings.CAST), as
 * Stone Free's are (StoneSwings): each of them stops one in flight on the server (CombatManager.stopPunch:
 * KingCrimsonAttack.yieldTo).
 */
public final class CrimsonSwings extends StandSwings {
    public CrimsonSwings(){super(CRIMSON);}
    @Override public boolean yieldsTo(int swing,int skill){return swing>=1&&swing<=4&&skill==Swings.CAST;}
}
