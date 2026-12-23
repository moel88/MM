package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonParser;
import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import dev.sangwoo.celestialfall.stand.KingCrimsonStance;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import static dev.sangwoo.celestialfall.stand.KingCrimsonStance.*;

/**
 * (2.235.0) How King Crimson's body goes through its skills, as {@link CrimsonIdle} has what it does at rest: each one curve
 * through its stances and back to rest ({@link StanceTrack}: the hips lead, the chest, the arm and the fist after them),
 * turning the stance at rest itself, on the skill's own clock in seconds. Its temper: slow and heavy as it waits, over
 * before it is seen as it strikes.
 * <ul>
 * <li>PUNCH (R tapped, {@link CrimsonPunch}): it winds its whole body up behind its fist, holds it there trembling, and
 * drives it straight through whom it meets in a deep lunge; its arm stays through them a moment and is torn out.</li>
 * <li>ERASE (R held, {@link CrimsonErase}, until time jumps): it gathers itself and opens into the emperor's pose.</li>
 * <li>IMPALE (from the jump on): behind them already, its fist wound up, it draws it back a little more and runs them
 * through, and holds them up on its arm; halfway it drives it further in, and at last tears it out.</li>
 * <li>BACKSTAB (2.240.0: the basic attack into the Epitaph's brand on a back, {@link CrimsonBackstab}): it winds its fist up
 * as it flies at them from its user's shoulder, runs them through, its face past their shoulder, and comes down on them
 * until they are on their knees; on from there as IMPALE goes.</li>
 * </ul>
 */
final class CrimsonMoves {
    static final int PUNCH=0,ERASE=1,IMPALE=2,BACKSTAB=3;
    static final String[] NAMES={"punch","erase","impale","backstab"};
    /** PUNCH (seconds): wound up, the blow begins, its fist meets them (the server's), all the way through, it begins to come out, torn out, at rest again (the server's end). */
    static final float WOUND=.24f,GOES=.455f,MEETS=KingCrimsonRules.PUNCH_CONTACT/20f,THRU=.62f,LEAVES=.75f,TORN=.87f,HOME=KingCrimsonRules.PUNCH_LENGTH/20f;
    /** ERASE (seconds): gathered, burst open, and at rest again (seen only if time never jumped). */
    static final float GATHERED=.17f,OPEN=.42f,CLOSED=1.2f;
    /** IMPALE (seconds from the jump) and BACKSTAB (from the press): its fist meets them (the server's), the further thrust, its arm begins to come out (the server's), torn out, at rest again. */
    static final float STABS=KingCrimsonRules.STAB_AFTER/20f,DEEPER=STABS+KingCrimsonRules.DEEPER_AFTER/20f,OUT=STABS+KingCrimsonRules.HELD_TICKS/20f,TORN_OUT=OUT+.12f,REST=OUT+KingCrimsonRules.RECOVERY/20f;
    /** How long each lasts (seconds). */
    static final float[] LENGTHS={HOME,CLOSED,REST,REST};
    /** How fast its fist trembles wound up, and its arm holding them up (a second). */
    static final double TREMBLE=11,STRAIN=7.5;
    /** How far of its arm (blocks, from its knuckles back) is through whom it strikes: the middle of them is that far behind its knuckles. */
    static final float BEYOND=.36f;
    private static final StanceTrack[] TRACKS=new StanceTrack[LENGTHS.length];
    private CrimsonMoves(){}

    private static StanceTrack.Key k(float at,int stance,float share,float lag){return new StanceTrack.Key(at,stance,share,lag);}
    static StanceTrack track(int skill){
        if(TRACKS[skill]==null)TRACKS[skill]=new StanceTrack(KingCrimsonPoses.stances(),IDLE,switch(skill){
            case PUNCH->List.of(k(0,IDLE,1,0),k(WOUND,COIL,.94f,.05f),k(GOES,COIL,1.06f,.012f),k(.525f,THRUST,1,.004f),k(THRU,THROUGH,1.02f,.004f),
                k(LEAVES,THROUGH,1.03f,.006f),k(TORN,RIP,1.05f,.012f),k(1.02f,RIP,.96f,.03f),k(HOME-.08f,IDLE,1,.04f));
            case ERASE->List.of(k(0,IDLE,1,0),k(GATHERED,SUMMON,.42f,.02f),k(OPEN,HERO,1.06f,.03f),k(.62f,HERO,1,.03f),k(CLOSED-.2f,IDLE,1,.08f));
            case BACKSTAB->List.of(k(0,IDLE,1,0),k(.13f,COIL,1,.02f),k(STABS-.1f,COIL,1.08f,.004f),k(STABS-.05f,THRUST,1,.002f),k(STABS+.02f,DIVE,1.03f,.004f),
                k(STABS+.12f,DIVE,1.02f,.012f),k(STABS+.44f,BORNE,1.01f,.012f),k(STABS+.7f,BORNE,1,.03f),
                k(DEEPER-.06f,BORNE,.97f,.02f),k(DEEPER+.06f,BORNE_DEEP,1.06f,.012f),k(DEEPER+.4f,BORNE_DEEP,1,.03f),k(OUT,BORNE_DEEP,.98f,.01f),
                k(TORN_OUT,RIP,1.06f,.012f),k(TORN_OUT+.16f,RIP,.97f,.03f),k(REST-.06f,IDLE,1,.04f));
            default->List.of(k(0,COIL,1,0),k(STABS-.1f,COIL,1.06f,.002f),k(STABS-.05f,THRUST,1,.002f),k(STABS+.02f,HELD,1.03f,.004f),k(STABS+.25f,HELD,1,.02f),
                k(DEEPER-.06f,HELD,.97f,.02f),k(DEEPER+.06f,DEEP,1.06f,.012f),k(DEEPER+.4f,DEEP,1,.03f),k(OUT,DEEP,.98f,.01f),
                k(TORN_OUT,RIP,1.06f,.012f),k(TORN_OUT+.16f,RIP,.97f,.03f),k(REST-.06f,IDLE,1,.04f));
        });
        return TRACKS[skill];
    }

    static float smooth(float v){v=v<0?0:v>1?1:v;return v*v*(3-2*v);}
    /** PUNCH: how hard its fist trembles wound up (0 to 1): harder and harder, still at once as it goes. */
    static float coiled(float u){return smooth((u-.16f)/.26f)*(1-smooth((u-GOES+.02f)/.03f));}
    /** IMPALE and BACKSTAB: how hard its arm strains under whom it has on it (0 to 1): most just after each thrust. */
    static float strained(float u){
        if(u<STABS||u>OUT)return 0;
        float since=u<DEEPER?u-STABS:u-DEEPER;
        return smooth((u-STABS)/.06f)*(1-smooth((u-OUT+.05f)/.05f))*(.35f+.65f*(float)Math.exp(-since/.45f));
    }
    /** What a skill adds to a bone's own movement (KingCrimsonMotion's: degrees x, y, z as Blockbench writes them, and units). */
    static void add(String bone,KingCrimsonLook look,float[] p){
        float u=look.skillInto,go=look.skillGo;if(go<=0)return;
        switch(look.skill){
            case PUNCH->{
                float s=go*coiled(u)*(float)Math.sin(2*Math.PI*TREMBLE*u);
                switch(bone){case "right_arm"->p[0]+=.6f*s;case "right_forearm"->p[0]+=1.4f*s;case "right_hand"->p[2]+=1.8f*s;case "chest"->p[1]+=.35f*s;default->{}}
            }
            case IMPALE,BACKSTAB->{
                // it holds them up (or bears down on them): its arm quivers with their weight, its chest heaving slowly under it
                float k=go*strained(u),s=k*(float)Math.sin(2*Math.PI*STRAIN*u),b=go*held(u)*(float)Math.sin(2*Math.PI*(u-STABS)/1.7);
                switch(bone){
                    case "right_arm"->{p[0]+=.55f*s-.5f*b;p[1]+=.3f*s;}
                    case "right_forearm"->p[0]+=.5f*s;
                    case "right_hand"->p[2]+=1.1f*s;
                    case "chest"->p[0]+=.8f*b+.25f*s;
                    case "head"->p[0]-=.7f*b;
                    case "left_forearm"->p[0]-=1.2f*b;
                    default->{}
                }
            }
            default->{}
        }
    }
    /** IMPALE and BACKSTAB: how much it is holding them (0 to 1). */
    static float held(float u){return smooth((u-STABS)/.3f)*(1-smooth((u-OUT+.2f)/.2f));}

    // ───────────────────────────── where its right arm is ─────────────────────────────

    /** Where its right fist's knuckles and its right shoulder are in each stance (blocks ahead of its feet, to its right, up from them, at its size 1). */
    private static float[][] knuckles,shoulders;
    static float[] knuckles(int stance){read();return knuckles[stance];}
    static float[] shoulder(int stance){read();return shoulders[stance];}
    private static final StanceTrack.Place[][] PLACES=new StanceTrack.Place[LENGTHS.length][2];
    /** Where they are {@code u} seconds into a skill, as its track takes them through its stances: its right fist's knuckles, or its right shoulder. */
    static float[] along(int skill,float u,boolean shoulder){
        read();int which=shoulder?1:0;
        if(PLACES[skill][which]==null)PLACES[skill][which]=track(skill).place(shoulder?shoulders:knuckles,shoulder?.7f:2);
        return PLACES[skill][which].at(u);
    }
    /**
     * Where along its right arm the middle of whom it goes through is in {@code stance} (blocks ahead of its feet, to its
     * right, up from them): BEYOND back from its knuckles.
     */
    static float[] through(int stance){return through(stance,BEYOND);}
    /** The same, its arm further through them or less far: {@code beyond} back from its knuckles (blocks). */
    static float[] through(int stance,float beyond){
        float[] f=knuckles(stance),s=shoulder(stance);double far=Math.sqrt((f[0]-s[0])*(f[0]-s[0])+(f[1]-s[1])*(f[1]-s[1])+(f[2]-s[2])*(f[2]-s[2]));
        float k=far<1e-6?0:(float)Math.min(1,beyond/far);float[] out=new float[3];
        for(int i=0;i<3;i++)out[i]=f[i]+(s[i]-f[i])*k;
        return out;
    }
    private static void read(){
        if(knuckles!=null)return;
        int n=KingCrimsonStance.NAMES.size();float[][] f=new float[n][3],s=new float[n][3];
        try(var in=CrimsonMoves.class.getResourceAsStream("/assets/celestialfall/stands/king_crimson_fists.json")){
            var root=JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in,"fists"),StandardCharsets.UTF_8)).getAsJsonObject();
            for(int i=0;i<n;i++){
                var o=root.getAsJsonObject(KingCrimsonStance.NAMES.get(i));if(o==null)continue;
                // (the model's front is towards -z and its right side towards -x)
                var a=o.getAsJsonArray("right");f[i]=new float[]{-a.get(2).getAsFloat()/16,-a.get(0).getAsFloat()/16,a.get(1).getAsFloat()/16};
                var b=o.getAsJsonArray("right_shoulder");s[i]=new float[]{-b.get(2).getAsFloat()/16,-b.get(0).getAsFloat()/16,b.get(1).getAsFloat()/16};
            }
        }catch(Exception ex){CelestialFall.LOGGER.error("King Crimson's fists could not be read",ex);}
        shoulders=s;knuckles=f;
    }
}
