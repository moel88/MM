package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.meteor.MiningPose;
import dev.sangwoo.celestialfall.combat.CombatState;
import dev.sangwoo.celestialfall.combat.MotionClips;
import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.BACKSTAB;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.STABS;
import static dev.sangwoo.celestialfall.client.stand.CrimsonPunch.smooth;
import static dev.sangwoo.celestialfall.combat.MotionPose.*;

/**
 * (2.240.0, user request: "그리고 미래예지 상태에서 아무 적 뒤로 이동하여 등을 평타로 치면 매우 큰 데미지와 팔을 몸에 3초동안 넣어 구멍이 뚫리고 무릎읗
 * 꿇게 하게 등을 쳐서 구멍을 뚫는순간 미래예지는 끝나게", and right after: "아무적이 아니고 미래예지를 맞은 적에게만") King Crimson's blow into the
 * brand on a back as it is drawn: what is its own of it, over what {@link CrimsonErase} has of the arm through a belly (the
 * clock, the server's word, who holds whom).
 * <ul>
 * <li>Whom it strikes ({@link #pose}): thrown forward onto their toes, the chest out and the head back, as its arm comes out
 * of their chest; their knees give, and they come down on them hard ({@link #DOWN}), slump over its arm and shake; jerked
 * up as it drives it further in, and limp; yanked back as it tears it out, and down onto their hands; and up again.
 * <li>King Crimson ({@link #feet}): where its arm goes through that hole, wherever it is ({@link #hole}): it comes down with
 * them, bearing down on them with its other hand, and stands over them.
 * <li>Its user ({@link #striker}): their own fist goes with its.
 * </ul>
 * Every one is a function of the seconds since its arm went through them, and since it was torn out.
 */
final class CrimsonBackstab {
    private CrimsonBackstab(){}
    /** Seconds since the blow: driven further in (CrimsonMoves.DEEPER), and torn out. */
    static final float DEEP=KingCrimsonRules.DEEPER_AFTER/20f,HELD=KingCrimsonRules.HELD_TICKS/20f;
    /** Seconds since the blow at which their knees are on the ground; since its arm is out of them at which their hands are, and from when to when they come back to what they do themselves. */
    static final float DOWN=.36f,HANDS=.34f,RISES=.58f,UP=.86f;
    /** How long they take to go over into it from whatever they did (seconds). */
    private static final float TAKEN=.045f;
    /** How far of its arm is through them as it strikes, once they are on their knees (CrimsonMoves.BEYOND), and once it has driven it further in (blocks, back from its knuckles). */
    static final float STRIKES=.30f,FURTHER=.10f;
    /** How much it comes up off them and back from them as it tears its arm out, to stand on no one's legs and not in the ground (blocks). */
    private static final float UP_OFF=.13f,BACK_OFF=.42f;
    /** Blocks to a pixel of a player's body as it is drawn (the game draws them 15/16 as large), and how tall such a body is. */
    private static final float PX=.9375f/16;static final float TALL=1.8f;

    // ───────────────────────────── whom it strikes ─────────────────────────────

    /**
     * One key: the torso's pitch and roll, the head's pitch (of the world's, as every part of the rig but the arms) and
     * roll, each arm's pitch and roll and its elbow (from the torso: hanging straight down they are turned back as far as it
     * is bent forward), how far down each knee is, and standing the hips' bob and lean.
     */
    private static float[] k(float torso,float roll,float head,float tilt,float rp,float rr,float re,float lp,float lr,float le,float kr,float kl,float bob,float lean){
        return new float[]{torso,roll,head,tilt,rp,rr,re,lp,lr,le,kr,kl,bob,lean};
    }
    static final float[] HOLDS={0,.05f,.13f,.24f,DOWN,.45f,.62f,1f,DEEP,DEEP+.055f,DEEP+.17f,DEEP+.42f,HELD};
    /** Which of those is their knees meeting the ground: they fall faster and faster into it, and stop dead. */
    private static final int LANDS=4;
    private static final MiningPose.Track HOLD=new MiningPose.Track(HOLDS,new float[][]{
        k(0,0,0,0,      2,3,-6,      1,-3,-6,     0,0,0,0),
        // its fist out of their chest: up on their toes, the chest thrown out, the head and the arms flung back
        k(-9,1,-25,3,   46,42,-32,   40,-48,-26,  0,0,-.2f,-1.4f),
        k(-7,1,-22,4,   40,47,-30,   36,-52,-25,  .05f,.03f,.2f,-1.2f),
        // the knees give: the body sinks, the arms trail up after it
        k(4,2,-4,4,     24,52,-26,   21,-56,-24,  .47f,.38f,1.4f,-.6f),
        // on their knees
        k(16,1,8,2,     6,46,-22,    3,-49,-22,   1,1,0,0),
        // the weight of it folds them over its arm; and up off it again, held up by it: from beside them nothing of theirs is
        // before its fist (their arms hang at their sides, a little back)
        k(30,-2,33,-4,  -13,14,-26,  -9,-15,-24,  1,1,0,0),
        k(15,0,11,-2,   -3,10,-13,   -1,-11,-15,  1,1,0,0),
        k(14,1,20,2,    -4,9,-10,    -2,-10,-13,  1,1,0,0),
        k(15,1,25,3,    -5,8,-9,     -3,-9,-12,   1,1,0,0),
        // driven further in: jerked up off it, and gone limp
        k(9,-1,12,-4,   17,33,-30,   13,-36,-27,  1,1,0,0),
        k(12,0,21,-1,   6,21,-22,    6,-24,-21,   1,1,0,0),
        k(18,2,42,5,    -9,8,-7,     -7,-9,-10,   1,1,0,0),
        k(19,2,46,6,    -10,7,-7,    -8,-8,-9,    1,1,0,0)},LANDS);
    static final float[] FALLS={0,.06f,.15f,HANDS,.42f,.52f,.66f,.8f,.9f};
    private static final MiningPose.Track FALL=new MiningPose.Track(FALLS,new float[][]{
        k(19,2,46,6,    -10,7,-7,    -8,-8,-9,    1,1,0,0),
        // dragged back with it, the head and the arms left ahead
        k(4,0,47,0,     -50,12,-12,  -44,-13,-16, 1,1,0,0),
        k(12,-1,30,-2,  -48,16,-24,  -42,-18,-26, 1,1,0,0),
        // let go: down onto their hands, the elbows giving under them
        k(76,0,58,2,    -84,3,-5,    -82,-4,-7,   1,1,0,0),
        k(80,1,66,4,    -92,6,-22,   -90,-7,-25,  1,1,0,0),
        k(76,0,54,2,    -84,3,-8,    -82,-4,-10,  1,1,0,0),
        // a foot under them, a hand on that knee, and up
        k(44,0,24,0,    -34,5,-16,   -52,-6,-20,  1,.08f,0,0),
        k(17,0,8,0,     -12,4,-12,   -16,-5,-14,  .1f,0,.6f,0),
        k(4,0,2,0,      0,4,-8,      0,-4,-8,     0,0,0,0)},3);

    /**
     * Their body {@code v} seconds after its arm went through them, {@code w} seconds after it came out again (less than 0:
     * it is in them), on a clock of their own ({@code time}, seconds: what trembles), over what they would do themselves
     * ({@code own}).
     */
    static MotionPose pose(float v,float w,float time,MotionPose own){
        if(v<0||w>=UP)return own;
        float in=w<0?v:v-w;var p=build(HOLD.at(in),in,time);
        if(w>=0){
            p=MotionPose.blend(p,build(FALL.at(w),-1,time),smooth(w/.05f));
            p=MotionPose.blend(p,own,smooth((w-RISES)/(UP-RISES)));
        }
        return MotionPose.blend(own,p,smooth(v/TAKEN));
    }
    /** How hard they shake on it {@code v} seconds after it went through them (0 to 1): most just after each thrust, hardly once they are limp. */
    static float shakes(float v){
        if(v<0)return 0;
        return v<DEEP?smooth(v/.08f)*(.45f+.55f*(float)Math.exp(-v/.55f)):.16f+.84f*smooth((v-DEEP)/.05f)*(float)Math.exp(-(v-DEEP)/.22f);
    }
    /** A key's row as a pose, {@code v} seconds after the blow (less than 0: its arm is out of them), shaking. */
    private static MotionPose build(float[] c,float v,float time){
        float s=v<0?.35f:shakes(v),f1=(float)Math.sin(time*37),f2=(float)Math.sin(time*29+1.7f),a=(float)Math.sin(time*2.6f);
        // (breathing, while there is breath)
        float b=v<0?0:smooth((v-.6f)/.4f)*(1-.6f*smooth((v-DEEP)/.4f))*(float)Math.sin(time*5.1f);
        var p=new MotionPose();
        p.rot(BODY,c[0]+1.1f*b+.8f*f2*s,.7f*f1*s,c[1]+.4f*a);
        p.rot(HEAD,c[2]+1.6f*b+2.2f*f1*s,2.4f*a,c[3]+1.8f*f2*s);
        p.rot(RIGHT_ARM,c[4]-1.1f*b+2.4f*f1*s,0,c[5]+1.5f*f2*s).rot(LEFT_ARM,c[7]-1.1f*b+2.2f*f2*s,0,c[8]-1.5f*f1*s);
        p.elbow[0]=c[6]+2.6f*f2*s;p.elbow[1]=c[9]+2.6f*f1*s;
        ArrowStabPose.legs(p,MathHelper.clamp(c[10],0,1),MathHelper.clamp(c[11],0,1),0,c[12],0,c[13]);
        return p;
    }

    // ───────────────────────────── where the hole is, and King Crimson ─────────────────────────────

    /** Where the hole through them is from their feet {@code v} seconds after the blow (at 0: as they stand), one {@code height} tall: {blocks ahead the way they face, to their right, up}. */
    static float[] hole(float v,float height){
        var p=build(HOLD.at(Math.max(0,v)),0,0);if(v<=0)p=new MotionPose();
        var q=ArrowStabPose.toModel(p,new Vector3f(0,CrimsonWound.BACK*16,0));float big=PX*height/TALL;
        return new float[]{-q.z*big,-q.x*big,(24-q.y)*big};
    }
    /**
     * Where its feet are from theirs {@code into} its track (CrimsonMoves.BACKSTAB; its arm goes through them at STABS on
     * it), one {@code height} tall: {blocks ahead the way they face, to their right, up}. The part of its arm that is in them
     * stays in the hole as they go down and it bends over them; until it strikes, where it strikes from; torn out, a step
     * back from where it tore it out.
     */
    static float[] feet(float into,float height){
        float at=MathHelper.clamp(into,STABS+.02f,CrimsonMoves.OUT);
        float[] f=CrimsonMoves.along(BACKSTAB,at,false),s=CrimsonMoves.along(BACKSTAB,at,true),h=hole(Math.min(into,CrimsonMoves.OUT)-STABS,height);
        double far=Math.sqrt((f[0]-s[0])*(f[0]-s[0])+(f[1]-s[1])*(f[1]-s[1])+(f[2]-s[2])*(f[2]-s[2]));
        float beyond=STRIKES+(CrimsonMoves.BEYOND-STRIKES)*smooth((at-STABS-.1f)/.3f)+FURTHER*smooth((at-CrimsonMoves.DEEPER+.05f)/.12f),k=far<1e-6?0:(float)Math.min(1,beyond/far);
        float[] out=new float[3];for(int i=0;i<3;i++)out[i]=h[i]-(f[i]+(s[i]-f[i])*k);
        out[2]+=UP_OFF*smooth((into-CrimsonMoves.OUT)/.1f);out[0]-=BACK_OFF*smooth((into-CrimsonMoves.OUT)/.24f);return out;
    }
    /** The way its arm goes through one facing {@code yaw}, {@code into} its track (a unit in the world; before it strikes, as it strikes; out of them, as it was in them). */
    static Vec3d way(float yaw,float into){
        float at=MathHelper.clamp(into,STABS+.02f,CrimsonMoves.OUT);
        float[] f=CrimsonMoves.along(BACKSTAB,at,false),s=CrimsonMoves.along(BACKSTAB,at,true);
        double r=Math.toRadians(yaw),fx=-Math.sin(r),fz=Math.cos(r),a=f[0]-s[0],b=f[1]-s[1],c=f[2]-s[2];
        return new Vec3d(fx*a-fz*b,c,fz*a+fx*b).normalize();
    }

    // ───────────────────────────── its user ─────────────────────────────

    /** Which of the bare hands' blows its user throws with it (the right cross). */
    private static final int CROSS=2;
    /** Its user {@code u} seconds into its track: their own right fist is driven out with its (their basic attack), and comes back. */
    static MotionPose striker(float u,MotionPose own){
        if(u<0||u>=.95f)return own;
        float meets=CombatState.WINDUP[CROSS],age=u<STABS?meets*u/STABS:meets+(u-STABS)*14;
        return MotionPose.blend(own,MotionClips.attack(CROSS,Math.min(age,CombatState.DURATION[CROSS])),smooth(u/.07f)*(1-smooth((u-.6f)/.35f)));
    }
}
