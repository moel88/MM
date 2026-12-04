package dev.sangwoo.celestialfall.client.stand;

import java.util.UUID;
import net.minecraft.entity.player.PlayerEntity;

/**
 * (2.166.0) What a stand does now and then floating at rest beside a still user (user request: "가만히 있을띠 다양한
 * 애니미이션 넣자 너가 어울리게 넣고 스타플래티나는 표정이나 그런거 골익도 너가 알아서 잘테니까 질문 없이 만들어"): when it does
 * an act, and whether its user lets it. Each stand's acts are its own ({@link StarIdle}, {@link GoldIdle}), on its own
 * look's body alone (user request: "스킨들은 애니메이션 넣지마": a stand drawn in a skin floats as it always has).
 * <p>
 * When: its time is cut into slots (Star Platinum's ten seconds long, Gold Experience's eleven), laid out for each stand
 * by its user's id. In a quarter of them it does nothing; in the rest one of its acts, starting a moment into the slot
 * (half a second to 2.2 seconds in). Its acts go round in a shuffled order, a new shuffle each round, never the same one
 * twice running, so each comes up as often as the others. The time is the world's (every client keeps it, its server
 * setting it again every second), eased so a client put right does not jump: every client sees the same stand do the
 * same act at the same moment.
 * <p>
 * Whether: only while it floats at rest beside its user and has for a second before the act begins: out and settled,
 * no skill of its user's on it, its user not moving (nor it swinging round them as they turn). Should its user move or
 * a skill come on in the middle of an act, it lets go of it within a quarter of a second and does no more of it; the
 * next act is the next one. Every value is a smooth function of the clock: into an act and out of it eased, and letting
 * go of it eased.
 */
public final class StandIdle {
    /** The share of slots in which it does nothing. */
    static final double REST=.25;
    /** Where in its slot an act begins (seconds): FROM in, up to SPREAD later. */
    static final double FROM=.5,SPREAD=1.7;
    /** How long it must have been at rest before an act begins for it to do it (seconds). */
    static final double LEAD=1;
    /** How long it must have been at rest for its act to be let be at all (seconds: a tick or two). */
    static final double QUIET=.1;
    /** How long after it came out it is settled (seconds): at rest by its timeline's SETTLED, and a moment. */
    static final float SETTLED=StandTimeline.SETTLED+.25f;
    /** How far (a tick) it goes toward letting its act be or not: a quarter of a second from the one to the other, eased. */
    static final float RAMP=.2f;
    /** Its user moved this far in a tick (blocks, along the ground; up or down) or it went this fast swinging round them (blocks a second): not at rest. */
    static final double STEP=.02,RISE=.06,SWING=.8;
    /** A client this far off the world's time (ticks) is put right at once; nearer, eased toward it a tenth a tick. */
    static final double SNAP=40,CATCH=.1;
    /**
     * For filming (the capture tools' "staridle=…", "goldidle=…"): every Star Platinum or Gold Experience in sight does
     * these acts one after the other from {@code demoFrom} (seconds on its clock; set DEMO_LEAD after it is first seen
     * settled beside its user), {@link #DEMO_GAP} apart, whatever its slots say. Null but while filmed.
     */
    static volatile int[] demoStar,demoGold;
    static volatile double demoStarFrom=Double.NaN,demoGoldFrom=Double.NaN;
    static final double DEMO_GAP=1.5,DEMO_LEAD=1.2;
    private StandIdle(){}

    /** A client's time for the acts: the world's (ticks), a tick on at each of its ticks, eased toward the world's. */
    static final class Clock {
        double now=Double.NaN,before;
        void tick(long world){
            if(Double.isNaN(now)){now=before=world;return;}
            before=now;
            // a tick on, a tenth of the way to the world's time (never back: a quarter of a tick at least)
            double step=1+(world-(now+1))*CATCH;
            now+=Math.max(.25,Math.min(3,step));
            if(Math.abs(world-now)>SNAP)now=before=world;
        }
        boolean started(){return !Double.isNaN(now);}
        /**
         * The time (seconds) at a client clock {@code clock} (ticks: a frame's is ticks-1+delta) whose last tick was
         * {@code ticks}: from the tick before to this one, as the frames between them are drawn.
         */
        double seconds(double clock,long ticks){return Double.isNaN(now)?0:(before+(clock-(ticks-1))*(now-before))/20;}
    }

    /** An act of a stand (its index among its acts; -1 none), when it begins (seconds on its clock) and how long it lasts. */
    record Plan(int act,double start,double length){
        /** None, ever. */
        static final Plan NONE=new Plan(-1,Double.POSITIVE_INFINITY,0);
        double end(){return start+length;}
        /** Whether it is going on at {@code t}. */
        boolean on(double t){return act>=0&&t>=start&&t<start+length;}
    }

    /** Whether a stand is at rest, and how far it lets its act be. */
    static final class Rest {
        /** The last moment (seconds on its clock) it was not at rest. */
        double noisy=Double.NEGATIVE_INFINITY;
        /** How far it has gone toward letting its act be (0 to 1, at an even pace: eased as it is used): at its last tick and the one before. */
        float go,before;
        private double x,y,z;private boolean known;
        /**
         * A tick at {@code now} (seconds): whether its user moved since the last (or it swung round them going {@code
         * speed}, blocks a second), whether it is {@code settled} at rest beside them, and how far it goes toward letting
         * {@code next} (the act going on, or the next to come) be.
         */
        void tick(PlayerEntity p,double speed,boolean settled,double now,Plan next){tick(p.getX(),p.getY(),p.getZ(),speed,settled,now,next);}
        /** The same, its user's feet at {@code px, py, pz}. */
        void tick(double px,double py,double pz,double speed,boolean settled,double now,Plan next){
            double dx=px-x,dy=py-y,dz=pz-z;
            boolean moved=!known||dx*dx+dz*dz>STEP*STEP||Math.abs(dy)>RISE||speed>SWING;
            x=px;y=py;z=pz;known=true;
            if(moved||!settled)noisy=Math.max(noisy,now);
            before=go;
            go=lets(now,next)?Math.min(1,go+RAMP):Math.max(0,go-RAMP);
        }
        /** Whether, as things are at {@code now}, it lets {@code next} be: at rest now, and since a second before it began. */
        boolean lets(double now,Plan next){return now-noisy>QUIET&&(next==null||next.act<0||noisy<=next.start-LEAD);}
        /** Something not at rest was seen at {@code at} (seconds): a skill on it in a frame. */
        void busy(double at){noisy=Math.max(noisy,at);}
        /** How far its act is let be (0 to 1, eased) {@code frac} of the way from its tick before to its last (a frame's delta). */
        float go(double frac){frac=Math.max(0,Math.min(1,frac));return smooth(before+(go-before)*frac);}
    }

    /**
     * An act at rest as something else takes the place of the stance at rest: a skill coming on, the stand going back
     * into its user ({@code over}: how much of the look's stances are not the one at rest). The act turns the stance at
     * rest itself (StarPlatinumPoses, GoldExperiencePoses), so the stand turns from the pose the act left straight to the
     * other's. While that comes on, the act is held as it was the last frame at rest: let go as the other comes on (its
     * user let it go: StandIdle.Rest), the pose it turns from would itself move, and a pose some half a turn from the
     * other's (an arm folded before the chest, a punch drawn back behind the head) could pass to its far side, the arm
     * flipping round in a frame. Once the other is all the way on there is nothing of the stance at rest left, and the act
     * is gone. Should the other go back before it was all the way on, the act is held still as it goes (let go as it went,
     * the same flip), and goes once it has, over FADE seconds, the stand floating at rest again, as if let go then.
     */
    static final class Hold {
        /** How long an act held goes once what came on is gone again (seconds: as long as letting go of one, RAMP). */
        static final float FADE=.25f;
        /** How long the act last seen at rest is good for, should a frame or more not have been drawn (seconds). */
        static final double STALE=.25;
        static final int REST=0,COMING=1,ON=2,AFTER=3;
        private final float[] weights;private float act,shown;private double at=Double.NEGATIVE_INFINITY,since;
        int state=REST;
        Hold(int stances){weights=new float[stances];}
        /**
         * The act at {@code now} (seconds) as it is this frame ({@code actWeights}, {@code act}: as far as its user lets
         * it) with {@code over} (0 to 1) of the look's stances not the one at rest: returns how strong the act is to be
         * drawn, and leaves in {@code actWeights} its stances.
         */
        float keep(float[] actWeights,float act,float over,double now){
            if(over>1e-4f){
                if(state==REST){
                    // the act last seen at rest, or (none seen just now) as it is
                    if(now-at>STALE){System.arraycopy(actWeights,0,weights,0,weights.length);this.act=act;}
                    state=COMING;
                }else if(state==AFTER){this.act=shown;state=COMING;}
                if(state==COMING&&over>=1-1e-4f)state=ON;
                if(state==ON)return shown=0;
                System.arraycopy(weights,0,actWeights,0,weights.length);
                return shown=this.act;
            }
            if(state==COMING||state==ON){state=AFTER;since=now;this.act=shown;}
            if(state==AFTER){
                float k=this.act*(1-smooth((now-since)/FADE));
                if(k>1e-4f){System.arraycopy(weights,0,actWeights,0,weights.length);return shown=k;}
                // gone: at rest again, the act let go of as its user let it (by now as good as nothing)
                state=REST;
            }
            System.arraycopy(actWeights,0,weights,0,weights.length);this.act=act;at=now;
            return shown=act;
        }
    }

    // ───────────────────────────── when ─────────────────────────────

    /** A stand's own seed for its acts: its user's id, and which stand ({@code stand}: each its own). */
    static long seed(UUID owner,int stand){return mix(owner.getMostSignificantBits()^Long.rotateLeft(owner.getLeastSignificantBits(),17)^stand*0x632BE59BD9B4E019L);}
    static long mix(long a){a^=a>>>33;a*=0xff51afd7ed558ccdL;a^=a>>>33;a*=0xc4ceb9fe1a85ec53L;a^=a>>>33;return a;}
    /** A number from 0 to 1 for slot or round {@code j} of a stand's, the {@code k}th of it. */
    static double unit(long seed,long j,int k){return (mix(seed*31+j*0x9E3779B97F4A7C15L+k*0xBF58476D1CE4E5B9L)>>>11)*0x1.0p-53;}
    /** Where its slots are laid (seconds: how far before 0 its slot 0 begins). */
    static double phase(long seed,double slot){return unit(seed,-1,0)*slot;}
    /** The slot {@code t} seconds falls in. */
    static long slotOf(long seed,double t,double slot){return (long)Math.floor((t+phase(seed,slot))/slot);}
    /** The act in a stand's slot {@code j} (slots {@code slot} seconds long; {@code lengths} its acts' lengths): none, or which and when. */
    static Plan slot(long seed,long j,double slot,float[] lengths){
        double begin=j*slot-phase(seed,slot);
        if(unit(seed,j,1)<REST)return new Plan(-1,begin,0);
        int n=lengths.length,act=order(seed,Math.floorDiv(j,n),n)[(int)Math.floorMod(j,n)];
        return new Plan(act,begin+FROM+SPREAD*unit(seed,j,3),lengths[act]);
    }
    /** The order its acts go round in, round {@code c}: shuffled, the first never the last of the round before. */
    static int[] order(long seed,long c,int n){
        int[] o=shuffled(seed,c,n);
        if(n>2){int last=shuffled(seed,c-1,n)[n-1];if(o[0]==last){int t=o[0];o[0]=o[1];o[1]=t;}}
        return o;
    }
    private static int[] shuffled(long seed,long c,int n){
        int[] o=new int[n];for(int i=0;i<n;i++)o[i]=i;
        for(int i=n-1;i>0;i--){int k=(int)(unit(seed,c,100+i)*(i+1));int t=o[i];o[i]=o[k];o[k]=t;}
        return o;
    }
    /** The act going on at {@code t}, or else the next to come (its slot's, or the next slot's: none if that rests). */
    static Plan around(long seed,double t,double slot,float[] lengths){
        long j=slotOf(seed,t,slot);var here=slot(seed,j,slot,lengths);
        if(here.act>=0&&t<here.end())return here;
        return slot(seed,j+1,slot,lengths);
    }
    /** For filming: the acts {@code acts} one after the other from {@code from}, DEMO_GAP apart: the one going on at {@code t}, or the next. */
    static Plan demo(int[] acts,double from,double t,float[] lengths){
        double at=from;
        for(int a:acts){var p=new Plan(a,at,lengths[a]);if(t<p.end())return p;at=p.end()+DEMO_GAP;}
        return Plan.NONE;
    }

    // ───────────────────────────── how ─────────────────────────────

    static float clamp(double v){return (float)Math.max(0,Math.min(1,v));}
    /** Eased in and out (0 to 1). */
    static float smooth(double v){float k=clamp(v);return k*k*(3-2*k);}
    /** In over its first {@code in} seconds and out over its last {@code out} of {@code length}, eased at both ends (0 to 1). */
    static float within(float u,float in,float length,float out){return smooth(u/in)*(1-smooth((u-(length-out))/out));}
    /**
     * A value through keys at {@code u}: {@code tv} is time, value, time, value…; before the first it is the first's, after
     * the last the last's, between two it goes eased from the one to the next.
     */
    static float keys(float u,float... tv){
        if(u<=tv[0])return tv[1];
        for(int i=0;i+3<tv.length;i+=2)if(u<tv[i+2])return tv[i+1]+(tv[i+3]-tv[i+1])*smooth((u-tv[i])/(tv[i+2]-tv[i]));
        return tv[tv.length-1];
    }
}
