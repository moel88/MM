package dev.sangwoo.celestialfall.client.stand;

import java.util.function.Consumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

/**
 * A stand out beside a body that is not in the world (2.239.0): the double of someone that King Crimson's Epitaph shows a
 * second ahead (CrimsonGhost). It is that stand as it is anywhere, its place, its look and its skills worked out by its own
 * class ({@link StandPresence}, {@link GoldPresence}, {@link DiamondPresence}, {@link StonePresence}, {@link
 * CrimsonPresence}: their {@code doubled}), but apart from those everyone sees: it has no aura, sounds nothing, and whoever
 * asked for it draws it.
 */
interface StandDouble {
    /** Its user's body went on by a tick. */
    void follow(PlayerEntity user);
    /** Its bodies as they are this frame, each put where it is: its own, then its rush's flying arms. */
    void place(PlayerEntity user,float delta,Consumer<Entity> bodies);
    /** (What a stand out beside {@code p} is, whoever's it is; null: none is.) */
    static StandDouble of(PlayerEntity p){
        return StandPresence.out(p)?StandPresence.doubled(p):GoldPresence.out(p)?GoldPresence.doubled(p):DiamondPresence.out(p)?DiamondPresence.doubled(p)
            :StonePresence.out(p)?StonePresence.doubled(p):CrimsonPresence.out(p)?CrimsonPresence.doubled(p):null;
    }
}
