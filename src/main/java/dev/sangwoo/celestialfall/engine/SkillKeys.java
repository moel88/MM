package dev.sangwoo.celestialfall.engine;

/**
 * (2.159.0) The skill keys as the engine's input names them (EngineNet.SKILL: the code in its first byte): the server
 * finds whose skill a key is now (Attacks.skill), so the code is the key, not the skill. The flags in its second byte
 * are the skill's own: {@link #TAP} and {@link #HOLD} for a key whose skill differs as it is tapped or held.
 */
public final class SkillKeys {
    private SkillKeys(){}
    public static final int E=1,R=2,T=3,Y=4,G=5,H=6,Z=7,Q=8,F=9,P=10;
    /**
     * (2.240.0) No key of its own: a basic attack that is a skill where it lands (King Crimson's into the back of one its
     * Epitaph has caught, KingCrimsonErase.strike).
     */
    public static final int BACK=11;
    public static final int TAP=0,HOLD=1;
    /** The key's letter, for the logs and the debug view. */
    public static String name(int code){
        return switch(code){case E->"E";case R->"R";case T->"T";case Y->"Y";case G->"G";case H->"H";case Z->"Z";case Q->"Q";case F->"F";case P->"P";case BACK->"BACK";default->"?"+code;};
    }
}
