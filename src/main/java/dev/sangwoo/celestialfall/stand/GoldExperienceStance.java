package dev.sangwoo.celestialfall.stand;

import java.util.List;

/** Gold Experience's stances (2.145.0): their names in the poses file and how the figure goes over from one to another. */
public final class GoldExperienceStance {
    /**
     * Floating at rest; the pose of the picture the user sent (floating with its legs crossed, its left hand on its hip
     * and its right hand hanging at its thigh); and standing straight as the model is built, for looking at it.
     */
    public static final List<String> NAMES=List.of("idle","hero","stand","summon","guard","rush_l","rush_l_hi","rush_l_lo","rush_r","rush_r_hi","rush_r_lo","over_wind","over_punch","mend","ground",
        "jab_wind","jab","cross_wind","cross","hook_wind","hook","finish_wind","finish","beat_wind","beat_load",
        "beat_blow","beat_throw_1","beat_throw_2","beat_throw_3","idle_hips","idle_palm");
    /** SUMMON (2.146.0): curled up behind its crossed forearms, as it comes out of its user and goes back into them. */
    public static final int IDLE=0,HERO=1,STAND=2,SUMMON=3;
    /**
     * (2.147.0) The muda rush: the guard it holds before its first fist and after its last, and a fist thrown out
     * straight, left or right, at the middle, high or low (client/stand/GoldRush goes from one to the next).
     */
    public static final int GUARD=4,RUSH_L=5,RUSH_L_HI=6,RUSH_L_LO=7,RUSH_R=8,RUSH_R_HI=9,RUSH_R_LO=10;
    /** (2.148.0) The overdrive punch: wound up, and thrown (client/stand/GoldPunch goes guard, wound up, thrown, guard). */
    public static final int OVER_WIND=11,OVER_PUNCH=12;
    /** (2.149.0) Y tapped, the healing of another: its open hand laid on them (client/stand/GoldHeal goes guard, this, guard). */
    public static final int MEND=13;
    /**
     * (2.152.0) H, the tree of life: down on its left knee, its open right palm laid flat on the ground ahead of it
     * (client/stand/GoldTree goes idle, this, idle: the user's "스탠드가 땅을 만지고 나무가 자라나게").
     */
    public static final int GROUND=14;
    /**
     * (2.154.0) The basic attack: each of its four punches loaded and thrown, 1 a left jab, 2 a right cross, 3 a left
     * hook, 4 a right with the whole body behind it (client/stand/GoldCombo goes guard, loaded, thrown, guard).
     */
    public static final int JAB_WIND=15,JAB=16,CROSS_WIND=17,CROSS=18,HOOK_WIND=19,HOOK=20,FINISH_WIND=21,FINISH=22;
    /**
     * (2.161.3) G, the seven pages' last blow ("팔을 뒤로 뺏다가 힘을 모아서 강펀치를 꽂아서 날려버려야"): its right arm drawn
     * back, the elbow behind its shoulder and the fist cocked by the back of its head on its right, clear of its face;
     * then wound further, loading (client/stand/GoldBeatdown goes the guard, these two, the strike, BLOW).
     */
    public static final int PULL_BACK=23,PULL_LOAD=24;
    /**
     * (2.161.3) Its last blow landed, BLOW: the fourth punch's straight right with the left fist pulled back in to its
     * ribs (FINISH's, held up at its chin with its chest wheeled round, stood out at its side: from the eyes of the one
     * struck both arms flung out, a T). THROWS: the strike on its way there from PULL_LOAD, a quarter, half and three
     * quarters of the way, the fist on the straight line from where it is cocked to where it lands, never out wide round
     * its side (tools/stand/make_gold_experience.py's beat_throws: blended straight from the one to the other the arm
     * turned as a whole and the fist swung round, a haymaker, not a straight).
     */
    public static final int BLOW=25,THROW_1=26,THROW_2=27,THROW_3=28;
    public static final int[] THROWS={THROW_1,THROW_2,THROW_3};
    /**
     * (2.166.0) What it does now and then floating at rest beside a still user (client/stand/GoldIdle, user request:
     * "가만히 있을띠 다양한 애니미이션 넣자 ... 골익도 너가 알아서"): its fists on its hips, elbows out wide, its chest out and its
     * head up, proud; and its right hand held out open before it, looking down into the palm where a little golden flower
     * grows (GoldIdleFx). Its own look's alone (user request: "스킨들은 애니메이션 넣지마"): a skin's poses file has none of
     * them ({@link #ORIGINAL_ONLY}).
     */
    public static final int IDLE_HIPS=29,IDLE_PALM=30;
    public static final List<String> ORIGINAL_ONLY=List.of("idle_hips","idle_palm");
    /** How long the figure takes to go over from one stance to another (ticks). */
    public static final float CROSSFADE=12;
    private GoldExperienceStance(){}
    /** How far (0 to 1) a change made {@code ticks} ago has gone: eased in and out, so no joint starts or stops with a jolt. */
    public static float crossfade(float ticks){float k=Math.max(0,Math.min(1,ticks/CROSSFADE));return k*k*(3-2*k);}
}
