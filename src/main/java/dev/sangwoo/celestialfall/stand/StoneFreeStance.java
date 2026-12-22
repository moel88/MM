package dev.sangwoo.celestialfall.stand;

import java.util.List;

/**
 * Stone Free's stances (2.197.0, user request: "스톤프리도 다른 스탠드들 처럼 생기를 넣어주자"): their names in the poses
 * file (tools/stand/make_stone_free.py writes it), each a set of turns of the model's own bones (no body is changed: the
 * model the user made, its skin 픽셀, turns bone by whole bone, and the one sculpted out of blocks, its own look since
 * 2.230.0, has its joints in the same places). Floating at rest (its weight on its right hip and its right
 * hand on it, its left arm hanging loose, its left knee a little bent, its chin up); the pose it opens into as it comes
 * out (its right fist thrown up beside its head, its left arm flung out and down with its fingers spread, its chest out,
 * its left knee lifted); and curled up as it comes out of its user and goes back (its forearms crossed before its chest,
 * its knees drawn up, its head down). The figure "/botand stonefree" stands takes none: it stands as the model is built.
 * <p>
 * (2.199.0, user request: "러쉬부터 만들자") Its rush's: the guard its fists fly from and go back to (turned a little
 * side on, leaning in, both fists up before its chest), and a straight thrown with its left or its right arm at the
 * middle, high or low (its hips, waist and chest turned into it, the other fist drawn back to its ribs).
 * <p>
 * (2.200.0, user request: "R스킬 강펀치 ... 팔 중간이 실로 변하고 늘려서 주먹이 적을 맞추는거야") Its strong punch's: wound
 * up (turned to its right, its right fist drawn far back beside its ribs, its left hand held out ahead of it, sunk on its
 * knees), and thrown (its whole body turned the other way into its right arm, which is straight out ahead of it and
 * level, its left fist back at its ribs). Where its right arm points and how far it runs out on string is not a
 * stance's: the look says (StoneFreeLook), and the renderer turns and runs out the arm.
 * <p>
 * (2.205.0, user request: "T스킬 실을 날려서 적을 맞추면 묶고 팔이나 다리를 절단") Its severing thread's (the stances are
 * mine to choose): the thread thrown (turned into its right arm, which is straight out ahead of it and level with its
 * hand open and its fingers spread, its left arm flung back and out, its legs trailing), and the thread wrenched tight
 * as it cuts (leaning back and turned to its right, its right fist dragged back past its shoulder with the elbow high
 * behind it, its left hand out ahead and low where the thread ran, its left knee up, its head still on whom the thread
 * holds). The thread itself is not a stance's: it is drawn from the fingers of that hand (client StoneSeverRender).
 * <p>
 * (2.209.0, its H, the lasso; the stances are mine to choose) The loop thrown (turned into its right arm, which is
 * whipped out ahead of it and a little up with its hand open, its left arm flung back), the swing (risen, its right arm
 * straight up over its head with the fist closed on the thread, its left arm out for balance, leaning back from whom
 * it swings, its legs braced apart) and the slam (its right arm brought down hard before it, its body bent over it, its
 * knees drawn up). The thread and the loop are not a stance's: they are drawn from its right hand (client
 * StoneLassoRender).
 * <p>
 * (2.210.0, "모션도 별로고": its whole body in each) The throw wound up first (its right arm drawn back past its head, its
 * left held out ahead), whipped out into a lunge; the swing a hammer thrower's (both arms out at whom it swings, its fists
 * together on the thread, leaning back and sat into it, deeper and lower the faster it goes: {@code lasso_spin}); heaved
 * up over its head (both arms, arched back, risen on its toes: {@code lasso_heave}) and slammed down before it (both
 * arms, bent over, lunged down into it).
 * <p>
 * (2.222.0, user request: "평타 만들자 이제"; asked and answered: "실 없이 주먹만") Its basic attack's four punches, each
 * its load (coiled away from the blow) and its strike (the stances are mine to choose): the jab a short coil, its left
 * fist drawn back to its chin, snapped straight out at a face; the straight coiled the other way, its right fist at its
 * ribs and its left held out ahead, turned right through into its right arm; the hook dipped to its left with its left
 * elbow up and out, swung round hard to its right, its left arm bent at a right angle and level; the fourth wound up
 * high and back on one leg, its right fist past its ear, and driven down through with its whole body, lunged far forward.
 */
public final class StoneFreeStance {
    public static final List<String> NAMES=List.of("idle","hero","summon","guard","rush_l","rush_l_hi","rush_l_lo","rush_r","rush_r_hi","rush_r_lo","punch_wind","punch","sever_cast","sever_pull","lasso_throw","lasso_swing","lasso_slam","lasso_wind","lasso_spin","lasso_heave","beat_lean","beat_lean_l",
        "jab_wind","jab","cross_wind","cross","hook_wind","hook","finish_wind","finish");
    public static final int IDLE=0,HERO=1,SUMMON=2,GUARD=3,RUSH_L=4,RUSH_L_HI=5,RUSH_L_LO=6,RUSH_R=7,RUSH_R_HI=8,RUSH_R_LO=9,PUNCH_WIND=10,PUNCH=11,SEVER_CAST=12,SEVER_PULL=13,LASSO_THROW=14,LASSO_SWING=15,LASSO_SLAM=16,LASSO_WIND=17,LASSO_SPIN=18,LASSO_HEAVE=19,
        /** (2.212.0) Its beatdown's ③ (its naming; from 2.220.0 its user's "やれやれだわ"): leaning in on its user, its left arm over their right shoulder (tools/stand/make_stone_free.py). */
        BEAT_LEAN=20,
        /** (2.216.0) The same at its user's left (the clip's own): its right arm over their left shoulder (beat_lean mirrored). */
        BEAT_LEAN_L=21,
        /** (2.222.0) Its basic attack's four punches, each loaded and thrown (client StoneCombo): a left jab, a right straight, a left hook and a right finisher. */
        JAB_WIND=22,JAB=23,CROSS_WIND=24,CROSS=25,HOOK_WIND=26,HOOK=27,FINISH_WIND=28,FINISH=29;
    private StoneFreeStance(){}
}
