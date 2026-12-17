package dev.sangwoo.celestialfall.stand;

import java.util.List;

/**
 * Stone Free's stances (2.197.0, user request: "스톤프리도 다른 스탠드들 처럼 생기를 넣어주자"): their names in the poses
 * file (tools/stand/make_stone_free.py writes it), each a set of turns of the model's own bones (the model the user made
 * is not changed: a bone turns whole about its own pivot). Floating at rest (its weight on its right hip and its right
 * hand on it, its left arm hanging loose, its left knee a little bent, its chin up); the pose it opens into as it comes
 * out (its right fist thrown up beside its head, its left arm flung out and down with its fingers spread, its chest out,
 * its left knee lifted); and curled up as it comes out of its user and goes back (its forearms crossed before its chest,
 * its knees drawn up, its head down). The figure "/botand stonefree" stands takes none: it stands as the model is built.
 */
public final class StoneFreeStance {
    public static final List<String> NAMES=List.of("idle","hero","summon");
    public static final int IDLE=0,HERO=1,SUMMON=2;
    private StoneFreeStance(){}
}
