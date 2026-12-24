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
 * <li>HEAVY (2.241.0: E held, {@link CrimsonHeavy}): four blows, each wound up slowly with its whole body, driven in at
 * once and held where it landed a moment, each one's end the next one's beginning; then the last is wound up, further back
 * than any, and waits there trembling.</li>
 * <li>HEAVY_CUT (from the moment that one lands on): the time of the blow itself is gone. It is through already, at the end
 * of the deepest lunge, and comes back from there.</li>
 * <li>COUNTER (2.242.0: T, {@link CrimsonCounter}): its fist goes to its own brow and waits there, the Epitaph over it.</li>
 * <li>COUNTER_CHOP (from the moment time jumps on): behind them already, its fist still at its brow; (2.243.0) as the
 * picture of the time flown clears its arm goes up over them, slowly, and waits there trembling; then its hand comes down
 * on the nape of their neck, all of its body after it, stops there for a moment, and goes on through them all the way down;
 * it stays there, folded over it, and goes back.</li>
 * <li>COMBO and the three after it (2.244.0: the basic attack, {@link CrimsonCombo}): the back of its left fist, its right
 * fist, its left hand edge on and level across them, its right hand edge on and down across them from over its shoulder with
 * all of its body behind it. Each begins where the one before it ended (if there was one: it is laid over wherever that has
 * it), its body turning back and forth from blow to blow, and goes home by itself when no other follows.</li>
 * </ul>
 */
final class CrimsonMoves {
    static final int PUNCH=0,ERASE=1,IMPALE=2,BACKSTAB=3,HEAVY=4,HEAVY_CUT=5,COUNTER=6,COUNTER_CHOP=7,COMBO=8;
    static final String[] NAMES={"punch","erase","impale","backstab","heavy","heavy_cut","counter","counter_chop","backhand","fist","edge","hew"};
    /** PUNCH (seconds): wound up, the blow begins, its fist meets them (the server's), all the way through, it begins to come out, torn out, at rest again (the server's end). */
    static final float WOUND=.24f,GOES=.455f,MEETS=KingCrimsonRules.PUNCH_CONTACT/20f,THRU=.62f,LEAVES=.75f,TORN=.87f,HOME=KingCrimsonRules.PUNCH_LENGTH/20f;
    /** ERASE (seconds): gathered, burst open, and at rest again (seen only if time never jumped). */
    static final float GATHERED=.17f,OPEN=.42f,CLOSED=1.2f;
    /** IMPALE (seconds from the jump) and BACKSTAB (from the press): its fist meets them (the server's), the further thrust, its arm begins to come out (the server's), torn out, at rest again. */
    static final float STABS=KingCrimsonRules.STAB_AFTER/20f,DEEPER=STABS+KingCrimsonRules.DEEPER_AFTER/20f,OUT=STABS+KingCrimsonRules.HELD_TICKS/20f,TORN_OUT=OUT+.12f,REST=OUT+KingCrimsonRules.RECOVERY/20f;
    /** HEAVY (seconds): when blow {@code k} lands (the server's), how long before it the blow begins, how long it is held where it landed; the last, wound up, waits this long at the most to be told of. */
    static float lands(int k){return KingCrimsonRules.heavyAt(k)/20f;}
    static final float STRIKES=.095f,HOLDS=.11f,WAITS=.6f;
    /** HEAVY_CUT (seconds from the cut): it begins to come back, it is at rest again (the server's end). */
    static final float STAYS=.26f,RESTS=(KingCrimsonRules.HEAVY_LENGTH-KingCrimsonRules.heavyAt(KingCrimsonRules.HEAVY_CUT))/20f;
    /** COUNTER (seconds from the press): its fist is at its brow; it waits there this long at the most to be told of a blow. COUNTER_CHOP (seconds from the jump): its fist leaves its brow; its arm is up over them; its hand comes down on them (the server's); (2.243.0) it goes on through them, it is all the way down; it is at rest again. */
    static final float SEES=.16f,WATCHES=1.1f,RAISES=.14f,RAISED=.56f,CHOPS=(KingCrimsonRules.COUNTER_CHOP-KingCrimsonRules.COUNTER_JUMP)/20f,CLEAVES=CHOPS+.12f,CLOVEN=CHOPS+.185f,CHOPPED=CHOPS+.62f;
    /** (2.244.0) The basic attack's blows (first, second, third, fourth), seconds on their own clocks with the hit-stop taken out: when each lands (the server's), how long before it the blow begins, how long after it it is at its furthest; it stays there, and is home. */
    static final float[] M1_HITS=new float[4],M1_GOES={.07f,.11f,.095f,.105f},M1_THRU={.035f,.035f,.04f,.045f},M1_STAYS={.4f,.38f,.66f,.86f},M1_HOME={.92f,.9f,1.24f,1.5f};
    static{for(int c=0;c<4;c++)M1_HITS[c]=KingCrimsonRules.M1_CONTACT[c+1]/20f;}
    /** How long each lasts (seconds). */
    static final float[] LENGTHS={HOME,CLOSED,REST,REST,lands(KingCrimsonRules.HEAVY_CUT)+WAITS,RESTS,WATCHES,CHOPPED,M1_HOME[0],M1_HOME[1],M1_HOME[2],M1_HOME[3]};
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
            case HEAVY->heavy();
            case HEAVY_CUT->List.of(k(0,LAST_THROUGH,1.03f,0),k(.08f,LAST_THROUGH,1.07f,.004f),k(STAYS,LAST_THROUGH,1,.02f),k(RESTS-.05f,IDLE,1,.03f));
            case COUNTER->List.of(k(0,IDLE,1,0),k(SEES,BROW,1.03f,.02f),k(.34f,BROW,1,.03f),k(WATCHES-.05f,BROW,1,.03f));
            case COUNTER_CHOP->List.of(k(0,BROW,1,0),k(RAISES,BROW,1,.02f),k(RAISED,CHOP_UP,1,.05f),k(CHOPS-STRIKES,CHOP_UP,1.09f,.012f),
                k(CHOPS+.004f,CHOP,.98f,.002f),k(CLEAVES,CHOP,1.05f,.003f),k(CLOVEN,CLEAVE,1.05f,.003f),k(CHOPS+.32f,CLEAVE,1,.012f),k(CHOPPED-.06f,IDLE,1,.04f));
            case COMBO,COMBO+1,COMBO+2,COMBO+3->combo(skill-COMBO);
            default->List.of(k(0,COIL,1,0),k(STABS-.1f,COIL,1.06f,.002f),k(STABS-.05f,THRUST,1,.002f),k(STABS+.02f,HELD,1.03f,.004f),k(STABS+.25f,HELD,1,.02f),
                k(DEEPER-.06f,HELD,.97f,.02f),k(DEEPER+.06f,DEEP,1.06f,.012f),k(DEEPER+.4f,DEEP,1,.03f),k(OUT,DEEP,.98f,.01f),
                k(TORN_OUT,RIP,1.06f,.012f),k(TORN_OUT+.16f,RIP,.97f,.03f),k(REST-.06f,IDLE,1,.04f));
        });
        return TRACKS[skill];
    }

    /** HEAVY's keys: every blow wound up (its hips first, its fist last), a little further back as it is about to go, driven in, on into whom it met and back a little, and held there. */
    private static List<StanceTrack.Key> heavy(){
        var keys=new java.util.ArrayList<StanceTrack.Key>();keys.add(k(0,IDLE,1,0));
        int[] winds={COIL,HOOK_BACK,CHOP_UP,UPPER_LOW,LAST_BACK},hits={STRAIGHT,HOOK,CHOP,UPPER},halves={THRUST,-1,-1,UPPER_HALF};
        for(int n=0;n<winds.length;n++){
            float a=lands(n);boolean last=n==winds.length-1;
            keys.add(k(last?a-.4f:a-(n==0?.2f:.24f),winds[n],last?.94f:.95f,last?.05f:.035f));
            if(last){keys.add(k(a-.05f,winds[n],1.06f,.02f));keys.add(k(a+WAITS-.05f,winds[n],1.09f,.02f));break;}
            keys.add(k(a-STRIKES,winds[n],1.06f,.012f));
            if(halves[n]>=0)keys.add(k(a-(n==0?.04f:.056f),halves[n],1,.004f));
            keys.add(k(a+.004f,hits[n],.98f,.002f));keys.add(k(a+.045f,hits[n],1.05f,.003f));keys.add(k(a+HOLDS+.02f,hits[n],1,.008f));
        }
        return keys;
    }

    /** (2.244.0) The basic attack's keys: from where the one before it left it (the first: at rest), wound up, further back as it is about to go, driven through whom it meets, on past them and held there, home. */
    private static List<StanceTrack.Key> combo(int c){
        int[] from={IDLE,BACKHAND_OUT,FIST,EDGE_ACROSS},winds={BACKHAND_IN,FIST_BACK,EDGE_BACK,HEW_UP},hits={BACKHAND,FIST,EDGE,HEW},thru={BACKHAND_OUT,FIST,EDGE_ACROSS,HEW_DOWN};
        float a=M1_HITS[c],goes=a-M1_GOES[c],t=a+M1_THRU[c],wound=new float[]{.085f,.07f,.23f,.25f}[c],lag=c<2?.012f:.035f;
        // (a fist goes on into whom it met and back a little; the others swing on past them)
        boolean stops=thru[c]==hits[c];var keys=new java.util.ArrayList<StanceTrack.Key>();
        keys.add(k(0,from[c],1,0));keys.add(k(wound,winds[c],c<2?1:.96f,lag));keys.add(k(goes,winds[c],new float[]{1.04f,1.05f,1.08f,1.08f}[c],.005f));
        if(c==1)keys.add(k(a-.048f,FIST_HALF,1,.003f));else if(c==2)keys.add(k(a-.05f,EDGE_HALF,1,.003f));
        keys.add(k(a+.002f,hits[c],.98f,.001f));keys.add(k(t,thru[c],stops?1.06f:1,.004f));keys.add(k(t+(c<2?.09f:.14f),thru[c],stops?1.01f:1.04f,.012f));
        keys.add(k(M1_STAYS[c],thru[c],.98f,.02f));if(c==3)keys.add(k(M1_STAYS[c]+.24f,HEW_RISE,1,.02f));keys.add(k(M1_HOME[c]-.08f,IDLE,1,.04f));
        return keys;
    }

    static float smooth(float v){v=v<0?0:v>1?1:v;return v*v*(3-2*v);}
    /** (2.244.0) The fourth of the basic attack: how hard its raised hand trembles over them (0 to 1): a moment, still at once as it falls. */
    static float raised(float u){return .7f*smooth((u-.2f)/.14f)*(1-smooth((u-M1_HITS[3]+M1_GOES[3]+.012f)/.03f));}
    /** PUNCH: how hard its fist trembles wound up (0 to 1): harder and harder, still at once as it goes. */
    static float coiled(float u){return smooth((u-.16f)/.26f)*(1-smooth((u-GOES+.02f)/.03f));}
    /** HEAVY: how hard the last blow trembles wound up (0 to 1): harder and harder, all of its body behind it. */
    static float braced(float u){float a=lands(KingCrimsonRules.HEAVY_CUT);return smooth((u-a+.42f)/.36f);}
    /** COUNTER_CHOP (2.243.0): how hard its raised arm trembles over them (0 to 1): harder and harder, still at once as it falls. */
    static float poised(float u){return smooth((u-RAISED+.18f)/.28f)*(1-smooth((u-CHOPS+STRIKES+.012f)/.03f));}
    /** IMPALE and BACKSTAB: how hard its arm strains under whom it has on it (0 to 1): most just after each thrust. */
    static float strained(float u){
        if(u<STABS||u>OUT)return 0;
        float since=u<DEEPER?u-STABS:u-DEEPER;
        return smooth((u-STABS)/.06f)*(1-smooth((u-OUT+.05f)/.05f))*(.35f+.65f*(float)Math.exp(-since/.45f));
    }
    /** What a skill adds to a bone's own movement (KingCrimsonMotion's: degrees x, y, z as Blockbench writes them, and units). */
    static void add(String bone,KingCrimsonLook look,float[] p){
        // (2.244.0) and those still on it under that one, as much as that has not of it
        add(bone,look.skill,look.skillInto,look.skillGo,p);float left=1-look.skillGo;
        for(int i=0;i<look.under.length&&left>1e-4f;i++){if(look.under[i]>=0)add(bone,look.under[i],look.underInto[i],look.underGo[i]*left,p);left*=1-look.underGo[i];}
    }
    private static void add(String bone,int skill,float u,float go,float[] p){
        if(go<=0)return;
        switch(skill){
            case PUNCH->{
                float s=go*coiled(u)*(float)Math.sin(2*Math.PI*TREMBLE*u);
                switch(bone){case "right_arm"->p[0]+=.6f*s;case "right_forearm"->p[0]+=1.4f*s;case "right_hand"->p[2]+=1.8f*s;case "chest"->p[1]+=.35f*s;default->{}}
            }
            case HEAVY->{
                float s=go*braced(u)*(float)Math.sin(2*Math.PI*(TREMBLE+2)*u);
                switch(bone){case "right_arm"->p[0]+=.7f*s;case "right_forearm"->p[0]+=1.6f*s;case "right_hand"->p[2]+=2f*s;case "chest"->p[1]+=.5f*s;case "left_forearm"->p[0]+=.6f*s;default->{}}
            }
            case COUNTER_CHOP->{
                float s=go*poised(u)*(float)Math.sin(2*Math.PI*(TREMBLE+2)*u);
                switch(bone){case "right_arm"->p[0]+=.7f*s;case "right_forearm"->p[0]+=1.5f*s;case "right_hand"->p[2]+=2f*s;case "chest"->p[1]+=.45f*s;case "left_forearm"->p[0]+=.6f*s;default->{}}
            }
            case COMBO+3->{
                float s=go*raised(u)*(float)Math.sin(2*Math.PI*(TREMBLE+2)*u);
                switch(bone){case "right_arm"->p[0]+=.6f*s;case "right_forearm"->p[0]+=1.3f*s;case "right_hand"->p[2]+=1.7f*s;case "chest"->p[1]+=.35f*s;default->{}}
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

    // ───────────────────────────── where its arms are ─────────────────────────────

    /** Where its right fist's knuckles and its right shoulder are in each stance (blocks ahead of its feet, to its right, up from them, at its size 1); (2.241.0) and its left ones. */
    private static float[][] knuckles,shoulders,lefts,leftShoulders;
    static float[] knuckles(int stance){read();return knuckles[stance];}
    static float[] shoulder(int stance){read();return shoulders[stance];}
    private static final StanceTrack.Place[][] PLACES=new StanceTrack.Place[LENGTHS.length][4];
    /** (2.241.0) The same of its left arm, its fist's knuckles in {@code stance}. */
    static float[] left(int stance){read();return lefts[stance];}
    static float[] leftShoulder(int stance){read();return leftShoulders[stance];}
    /** Where they are {@code u} seconds into a skill, as its track takes them through its stances: its right fist's knuckles, or its right shoulder. */
    static float[] along(int skill,float u,boolean shoulder){return along(skill,u,shoulder,false);}
    /** (2.241.0) The same, of its {@code left} arm or its right. */
    static float[] along(int skill,float u,boolean shoulder,boolean left){
        read();int which=(shoulder?1:0)+(left?2:0);
        if(PLACES[skill][which]==null)PLACES[skill][which]=track(skill).place(left?shoulder?leftShoulders:lefts:shoulder?shoulders:knuckles,shoulder?.7f:2);
        return PLACES[skill][which].at(u);
    }
    /** Its joints down to a hand's: each turns what hangs on it about its own place (units, the model's: its left at +x, its front at -z; an arm's are on the side it is of). */
    private static final String[] TRUNK={"root","hips","torso","chest"},ARM={"_arm","_forearm","_hand"};
    private static final double[] TRUNK_AT={0,13,15.6,19},ARM_AT={22,18,14.5};
    /** How far to its side an arm's joints are, and where its knuckles are at rest (units). */
    private static final double ARM_SIDE=6,KNUCKLE_SIDE=5.75,KNUCKLE_AT=11.5;
    /**
     * (2.241.0) Where they truly go {@code u} seconds into a skill, turned there by its joints: a fist swung round from the
     * side, brought down from over its head or up from below goes on a bow, where {@link #along} has it go straight from one
     * stance to the next (blocks, as there).
     */
    static float[] swung(int skill,float u,boolean shoulder,boolean left){
        double side=left?1:-1;String of=left?"left":"right";
        double[] p=shoulder?new double[]{side*ARM_SIDE,ARM_AT[0],0}:new double[]{side*KNUCKLE_SIDE,KNUCKLE_AT,0};
        var track=track(skill);var idle=KingCrimsonPoses.stances().get(IDLE);double[] acted=new double[6],q=new double[4];
        for(int i=shoulder?0:ARM.length-1;i>=0;i--)turn(track,idle,of+ARM[i],u,side*ARM_SIDE,ARM_AT[i],p,acted,q);
        for(int i=TRUNK.length-1;i>=0;i--)turn(track,idle,TRUNK[i],u,0,TRUNK_AT[i],p,acted,q);
        return new float[]{(float)(-p[2]/16),(float)(-p[0]/16),(float)(p[1]/16)};
    }
    private static final float[] STILL=new float[6];
    /** {@code p} (units, before any joint above this one has it) as {@code bone}, whose joint is at {@code x, y}, has it. */
    private static void turn(StanceTrack track,java.util.Map<String,float[]> idle,String bone,float u,double x,double y,double[] p,double[] acted,double[] q){
        var home=idle.getOrDefault(bone,STILL);track.at(bone,u,acted);
        StarPlatinumPoses.quat(home[0],home[1],home[2],q);StanceTrack.turned(q,acted,1);
        double a=p[0]-x,b=p[1]-y,c=p[2],w=q[0],i=q[1],j=q[2],k=q[3];
        double tx=2*(j*c-k*b),ty=2*(k*a-i*c),tz=2*(i*b-j*a);
        p[0]=x+a+w*tx+j*tz-k*ty+home[3]+acted[3];p[1]=y+b+w*ty+k*tx-i*tz+home[4]+acted[4];p[2]=c+w*tz+i*ty-j*tx+home[5]+acted[5];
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
        int n=KingCrimsonStance.NAMES.size();float[][] f=new float[n][3],s=new float[n][3],l=new float[n][3],ls=new float[n][3];
        try(var in=CrimsonMoves.class.getResourceAsStream("/assets/celestialfall/stands/king_crimson_fists.json")){
            var root=JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in,"fists"),StandardCharsets.UTF_8)).getAsJsonObject();
            for(int i=0;i<n;i++){
                var o=root.getAsJsonObject(KingCrimsonStance.NAMES.get(i));if(o==null)continue;
                f[i]=point(o,"right");s[i]=point(o,"right_shoulder");l[i]=point(o,"left");ls[i]=point(o,"left_shoulder");
            }
        }catch(Exception ex){CelestialFall.LOGGER.error("King Crimson's fists could not be read",ex);}
        shoulders=s;lefts=l;leftShoulders=ls;knuckles=f;
    }
    /** (the model's front is towards -z and its right side towards -x) */
    private static float[] point(com.google.gson.JsonObject of,String name){var a=of.getAsJsonArray(name);return new float[]{-a.get(2).getAsFloat()/16,-a.get(0).getAsFloat()/16,a.get(1).getAsFloat()/16};}
}
