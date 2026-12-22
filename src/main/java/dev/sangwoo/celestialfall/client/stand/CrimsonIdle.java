package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
import java.util.List;
import static dev.sangwoo.celestialfall.client.stand.StandIdle.keys;
import static dev.sangwoo.celestialfall.client.stand.StandIdle.smooth;
import static dev.sangwoo.celestialfall.client.stand.StandIdle.within;
import static dev.sangwoo.celestialfall.stand.KingCrimsonStance.*;

/**
 * (2.232.0) What King Crimson does now and then floating at rest (user request: "이제 킹크림슨에게 생기를 넣자"), as Star
 * Platinum and Gold Experience do ({@link StarIdle}, {@link GoldIdle}); {@link StandIdle} says when, these are what. They
 * are its own powers and its own temper (mine to choose):
 * <ul>
 * <li>EPITAPH: it sees what is to come. It bows its head and puts its fist to its brow; a red phantom of itself steps out
 * of it, draws back its fist and drives it ahead; and a moment later it does the same itself, into its phantom.</li>
 * <li>ERASE: the time between is gone. It glides to one side with its arm raised, and is at the other with its arm
 * already swung down: only red phantoms of the way between are left, and go one after another.</li>
 * <li>EMPEROR: it gathers itself and opens into the emperor's pose, its arms flung low and wide, its chest out, looking
 * down on whoever stands before it.</li>
 * <li>GRIP: it holds its fist up before its face and looks at it, clenching it harder and harder till it trembles.</li>
 * <li>LOOM: it leans in close, and its head tips slowly to one side.</li>
 * </ul>
 * Each is one curve through its stances and back ({@link StanceTrack}), turning the stance at rest itself; every value is
 * a smooth function of the clock. It never shuts its eyes, and nothing is laid over them.
 */
final class CrimsonIdle {
    /** Its slots (seconds: StandIdle). */
    static final double SLOT=10;
    static final int EPITAPH=0,ERASE=1,EMPEROR=2,GRASP=3,LEAN=4;
    /** How long each act lasts (seconds). */
    static final float[] LENGTHS={5.2f,4.8f,5f,4.7f,5f};
    static final String[] NAMES={"epitaph","erase","emperor","grip","loom"};
    /** EPITAPH: when its phantom parts from it, how far ahead of it that goes (seconds), and when it strikes itself. */
    static final float PARTS=.9f,AHEAD=.8f,STRIKES=2.46f;
    /** ERASE: the time erased (from, to: seconds in). */
    static final float GONE_FROM=1.6f,GONE_TO=1.73f;
    /** ERASE: when in the time erased each phantom of the way is (seconds in). */
    static final float[] LEFT={1.6f,1.65f,1.68f};
    /** GRIP: its fist's trembling (a second). */
    static final double TREMBLE=9.5;
    private static final StanceTrack[] TRACKS=new StanceTrack[LENGTHS.length];
    private CrimsonIdle(){}

    private static StanceTrack.Key k(float at,int stance,float share,float lag){return new StanceTrack.Key(at,stance,share,lag);}
    static StanceTrack track(int act){
        if(TRACKS[act]==null)TRACKS[act]=new StanceTrack(KingCrimsonPoses.stances(),IDLE,switch(act){
            case EPITAPH->List.of(k(0,IDLE,1,0),k(.75f,BROW,.95f,.1f),k(1.55f,BROW,1.04f,.04f),k(1.92f,LOWER,1,.02f),k(2.15f,DRAW,1,.04f),k(2.3f,DRAW,1.05f,.02f),
                k(2.385f,DRIVE,1,.004f),k(STRIKES,PIERCE,1.04f,.012f),k(2.68f,PIERCE,1,.02f),k(3.25f,PIERCE,.96f,.05f),k(4.6f,IDLE,1,.16f));
            case ERASE->List.of(k(0,IDLE,1,0),k(.95f,RAISE,.95f,.12f),k(GONE_FROM,RAISE,1.04f,.05f),k(GONE_TO,CUT,1.03f,.01f),
                k(1.95f,CUT,1,.03f),k(2.9f,CUT,.95f,.06f),k(4.3f,IDLE,1,.16f));
            case EMPEROR->List.of(k(0,IDLE,1,0),k(.5f,SUMMON,.2f,.04f),k(.98f,HERO,1.05f,.07f),k(1.5f,HERO,1,.08f),k(3.3f,HERO,1.03f,.08f),k(4.5f,IDLE,1,.16f));
            case GRASP->List.of(k(0,IDLE,1,0),k(.95f,GRIP,.95f,.12f),k(2.7f,GRIP,1.05f,.05f),k(2.95f,GRIP,.97f,.03f),k(4.1f,IDLE,1,.18f));
            default->List.of(k(0,IDLE,1,0),k(1.2f,LOOM,.93f,.12f),k(3.3f,LOOM,1.03f,.08f),k(4.5f,IDLE,1,.16f));
        });
        return TRACKS[act];
    }

    /** Its look at rest at {@code t} seconds on its clock: {@code plan} (StandIdle) done as far as it is let be ({@code go}). */
    static void at(KingCrimsonLook look,double t,StandIdle.Plan plan,float go){
        look.act=-1;look.into=look.go=0;
        if(plan!=null&&plan.on(t)){look.act=plan.act();look.into=(float)(t-plan.start());look.go=go;}
    }
    /** How much of it the act takes up {@code u} seconds in (0 to 1): its habit at rest gives way to it. */
    static float busy(int act,float u){return within(u,.5f,LENGTHS[act],.6f);}

    /**
     * (2.234.0) How much brighter its aura burns (0 to 1) {@code u} seconds into an act: as it strikes where its phantom did,
     * as the time erased is gone, as it opens into the emperor's pose, and as its fist trembles the hardest.
     */
    static float flare(int act,float u){
        return switch(act){
            case EPITAPH->.8f*pulse(u,STRIKES-.06f,STRIKES,.7f);
            case ERASE->pulse(u,GONE_FROM-.02f,GONE_FROM+.05f,.9f);
            case EMPEROR->.7f*pulse(u,.62f,.92f,1f);
            case GRASP->.45f*tremble(u);
            default->0;
        };
    }
    /**
     * (2.234.0) The seconds since an act {@code u} seconds in erased time itself (below zero: before it), which breaks the
     * clock in its aura to pieces (crimson.glsl's Cut): only the time erasure does.
     */
    static float cut(int act,float u){return act==ERASE?u-GONE_FROM:StandAuraLayer.NEVER;}
    /** Up from {@code from} to {@code top}, and gone {@code fall} seconds after. */
    private static float pulse(float u,float from,float top,float fall){return smooth((u-from)/(top-from))*(1-smooth((u-top)/fall));}

    /** What an act adds to a bone's own movement (KingCrimsonMotion's: degrees x, y, z as Blockbench writes them, and units). */
    static void add(String bone,KingCrimsonLook look,double seconds,float[] p){
        float u=look.into,go=look.go;
        switch(look.act){
            // its fist trembles harder and harder, and is still at once when it lets go
            case GRASP->{
                float s=go*tremble(u)*(float)Math.sin(2*Math.PI*TREMBLE*u);
                switch(bone){case "right_arm"->p[0]+=.5f*s;case "right_forearm"->p[0]+=1.3f*s;case "right_hand"->p[2]+=1.6f*s;case "chest"->p[1]+=.25f*s;default->{}}
            }
            case LEAN->{if(bone.equals("head"))p[2]+=go*lolled(u);}
            default->{}
        }
    }
    /** GRIP: how hard its fist trembles (0 to 1). */
    static float tremble(float u){return smooth((u-1.1f)/1.4f)*(1-smooth((u-2.68f)/.2f));}
    /** LOOM: how far its head is tipped (degrees, to its right). */
    static float lolled(float u){return keys(u,1.05f,0,2.15f,24,3.2f,24,4.1f,0);}

    /** A phantom of it: where in its act it is (seconds in) and how strong (0 to 1). */
    record Phantom(float into,float alpha){}
    /** The phantoms of the act going on in {@code look} (none most of the time). */
    static void phantoms(KingCrimsonLook look,List<Phantom> out){
        float u=look.into,go=look.go;
        switch(look.act){
            case EPITAPH->{float a=go*foreseen(u);if(a>.01f)out.add(new Phantom(u+ahead(u),a));}
            case ERASE->{for(int i=0;i<LEFT.length;i++){float a=go*left(u,i);if(a>.01f)out.add(new Phantom(LEFT[i],a));}}
            default->{}
        }
    }
    /** EPITAPH: how far ahead of it its phantom is (seconds), held in the blow till it strikes itself, there with it: from then on it is where that is. */
    static float ahead(float u){return AHEAD*smooth((u-PARTS)/.7f)*(1-smooth((u-2f)/(STRIKES-2)));}
    /** EPITAPH: how strong its phantom is: parting from it, held, and gone into it once it has struck where that did. */
    static float foreseen(float u){return smooth((u-PARTS-.05f)/.25f)*(1-smooth((u-STRIKES-.02f)/.34f));}
    /** ERASE: how strong the {@code i}th phantom is: there once it has passed, and going one after another from where it was. */
    static float left(float u,int i){return smooth((u-LEFT[i])/.03f)*(1-smooth((u-1.86f-.17f*i)/.42f));}
}
