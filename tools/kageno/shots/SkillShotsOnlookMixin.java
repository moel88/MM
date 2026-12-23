package dev.sangwoo.botandshots.mixin;

import dev.sangwoo.botandshots.SkillShots;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Visual QA (2.238.0): "onlook=1" shows King Crimson's clone going as one who only looks on has it, though this client's
 * player struck it (whether they did is all that differs: the painting over the screen, its sound, the clone standing on
 * behind it).
 */
@Mixin(targets="dev.sangwoo.celestialfall.client.stand.CrimsonClone$Gone",remap=false)
public abstract class SkillShotsOnlookMixin {
    @ModifyVariable(method="<init>",at=@At("HEAD"),argsOnly=true)
    private static boolean shots$onlook(boolean struck){return struck&&!SkillShots.onlook();}
}
