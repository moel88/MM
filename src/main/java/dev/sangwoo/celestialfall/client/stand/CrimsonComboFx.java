package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.EffectMesh;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import dev.sangwoo.celestialfall.client.stand.CrimsonCombo.Punch;
import dev.sangwoo.celestialfall.client.stand.CrimsonCombo.User;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import dev.sangwoo.celestialfall.client.vfx.FxToss;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.CrimsonCombo.HIT;
import static dev.sangwoo.celestialfall.client.stand.CrimsonPunchFx.*;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.right;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.up;

/**
 * The light of King Crimson's basic attack (2.244.0), made of what its R, E and T are made of ({@link CrimsonPunchFx}: its
 * deep crimson, blended under its light, and its sign, the square), small (user: "너무 큰 이펙트가 아니고 퀄리티가 좋게"), each
 * blow by what strikes:
 * <ul>
 * <li>each hand leaves one crescent behind it along the very way it goes, keen on its outer edge, worn away from its tail
 * once it has landed; its fist (2), which goes straight, one straight smear;
 * <li>the back of its hand (1) and its fist (2) land with a burst, a square thrown open round the blow's line, squares and
 * sparks flung on along it, a short blast of air out of the far side of them;
 * <li>the edge of its hand (3, 4) cuts: no burst, but one line across them along the way the hand went, white-hot as it
 * lands, open on the dark for a moment, closed from its ends (T's cut, {@link CrimsonCounterFx}, small), squares thrown out
 * of it to both sides. One line for one hand, and nothing beside it that looks like another;
 * <li>the fourth is raised with a little light and a few squares drawn in to its hand; as it lands a square front is thrown
 * on ahead of it, another runs out over the floor under them with dust, and whom it threw trail its light as they fly;
 * <li>on a guard, the guard's blue, small. With no one there: a small burst where a fist stops, and of an edge only what it
 * leaves behind it.
 * </ul>
 * Whom a blow struck is the server's word: what it does to them begins as that comes, whole. Nothing over the whole screen
 * and no shake (as the other stands' basic attacks). Every one is a function of the blow's own clock. Should the textured
 * effects not be drawable, plain bursts are drawn instead.
 */
final class CrimsonComboFx {
    private CrimsonComboFx(){}
    /** By blow from 1: half of its burst (blocks: E's first is .74; the edges have none), how large its squares, sparks and fronts are of the strong punch's, and how many squares and sparks fly. */
    static final double[] HALVES={0,.6,.66,0,0},SIZES={0,.54,.62,.6,.82};
    static final int[] FLUNG_BY={0,6,7,9,15},SPARKS_BY={0,7,8,8,14};
    /** How long the blast out of the far side of whom a fist struck is (blocks: E's first is 2.4). */
    static final double[] BLASTS={0,1.0,1.25,0,0};
    /** A burst plays this much faster than E's and R's (the next blow is close behind), and how large one in the air is. */
    static final float QUICK=1.3f;static final double AIRS=.56;static final int AIR_FLUNG=3;
    /** How wide each way what a hand leaves behind it is (blocks), and how long that takes to wear away once it has landed (seconds). */
    static final double[] SMEARS={0,.2,.17,.28,.31};static final float[] WEARS={0,.14f,.13f,.19f,.24f};
    /** How much of its width it loses seen edge on: the third goes level, and level is how it is mostly seen. */
    static final double[] SLIM={0,.5,0,.2,CrimsonHeavyFx.EDGE_ON};
    /**
     * What the edge of its hand cuts open (3, 4): how far it runs to each side of where it struck (blocks), half of how wide
     * it stands open (blocks); it is a line this long, then open, begins to close, is closed (seconds after it landed).
     */
    static final double[] LONG={0,0,0,.84,1.0},OPEN={0,0,0,.046,.055};
    static final float LINE=.035f,OPENED=.085f;static final float[] CLOSING={0,0,0,.13f,.17f},CLOSED={0,0,0,.25f,.34f};
    /** Half of what its hairline is drawn on (blocks), and how many places along it are looked up. */
    static final double[] HAIRS={0,0,0,.057,.061};static final int CUT_PLACES=28;
    /** How much nearer the camera than it is what a blow does as it lands is drawn (blocks): over the two bodies it is between, not hidden in them. */
    static final double OVER=.62;
    /** On a guard: how large its ring is of the strong punch's (that one runs out over two blocks to each side), and all the rest of it. */
    static final double GUARD_RING=.36,GUARDED=.6;
    /** All of a blow is gone this long after it landed (seconds). */
    static final float AFTER=1.15f;
    /** The fourth's raised hand: from when on light gathers in it (seconds), and how many squares are drawn in to it. */
    static final float RAISED=.05f;static final int DRAWN=8;

    private record Shown(User u,Punch p,float t){
        double scale(){return u.scale;}
        int c(){return p.combo;}
        /** How much of what its hand does there still is, should it have been stopped short on its way. */
        float stays(){return p.cut()?1-Ease.smooth(t,p.stopped,p.stopped+.07f):1;}
        /** Seconds since what it does began: on whom it struck as the word of it came ({@link Punch#told}); with no one in its way as it landed (less than 0: not yet, or nothing). */
        float since(){return p.cut()?-1:p.met()?Float.isNaN(p.told)?-1:t-p.told:p.someone||p.hitAt==null?-1:t-HIT[p.combo];}
        /** The way its stand faced as it landed. */
        Vec3d ahead(){return Vec3d.fromPolar(0,p.faced);}
    }
    private static final List<Shown> FRAME=new ArrayList<>();

    /** Gathers this frame's (within FAR blocks of the camera); returns whether any show. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        FRAME.clear();if(mc.world==null)return false;
        float delta=Math.max(0,Math.min(1,tickDelta));
        for(var e:CrimsonCombo.all().entrySet()){
            var user=mc.world.getPlayerByUuid(e.getKey());
            if(user==null||user.getPos().squaredDistanceTo(camera)>FAR*FAR)continue;
            for(var p:e.getValue().punches){
                float t=p.age(delta);if(t<0||t>HIT[p.combo]+AFTER||p.cut()&&t>p.stopped+.1f)continue;
                // (the word came: what it does to them begins now, a frame's worth in)
                if(p.met()&&Float.isNaN(p.told)&&t>=HIT[p.combo])p.told=Math.max(HIT[p.combo],t-.017f);
                FRAME.add(new Shown(e.getValue(),p,t));
            }
        }
        return !FRAME.isEmpty();
    }

    static void tex(FxTex.Mesh m){for(var s:FRAME){raised(m,s);swept(m,s);landed(m,s);}}

    /** The fourth, raised: a little light gathering in its hand, a few squares drawn in to it, a glint as it comes down. */
    private static void raised(FxTex.Mesh m,Shown s){
        var p=s.p;if(p.combo!=4||!CrimsonCombo.drawn(s.u))return;
        float t=s.t,go=HIT[4]-CrimsonMoves.M1_GOES[3],a=Ease.smooth(t,RAISED,RAISED+.13f)*(1-Ease.smooth(t,go-.015f,go+.03f))*s.stays();if(a<=.004f)return;
        Vec3d at=CrimsonCombo.hand(s.u,p,CrimsonCombo.into(p,t));double sc=s.scale();int seed=p.seed()+409;
        float build=Ease.smooth(t,RAISED,go-.03f),pulse=.5f+.5f*(float)Math.sin(t*47);
        m.sprite(at,(.22+.2*build+.04*pulse)*sc,0,Shape.GLOW,light(.34f*a,1.05f));
        m.sprite(at,(.12+.2*build+.04*pulse)*sc,t*1.3,Shape.FLARE,light(.7f*a,1.35f).seed(seed));
        for(int k=0;k<DRAWN;k++){
            int sd=seed+k*29+101;float life=.17f+.07f*(float)Ease.hash(sd+1),born=RAISED+(go-RAISED-.03f-life)*(k+(float)Ease.hash(sd+2)*.8f)/DRAWN,u=(t-born)/life;if(u<0||u>=1)continue;
            double az=Ease.hash(sd+3)*Math.PI*2+u*1.2,el=(Ease.hash(sd+4)-.4)*2,r=((.62+.5*Ease.hash(sd+5))*(1-u*u)+.05)*sc;
            Vec3d d=new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
            square(m,at.add(d.multiply(r)),(.035+.05*Ease.hash(sd+6))*(1-.5*u)*sc,Ease.hash(sd+7)*6+t*(5+5*Ease.hash(sd+8)),a*Ease.smooth(u,0,.2f)*(1-Ease.smooth(u,.88f,1)),1.15f+.45f*u,0,sd);
        }
        float hard=FxLib.kick(t,go-.055f,.04f)*a;
        if(hard>.01f)m.sprite(at,.46*sc,.4,Shape.FLARE_B,light(.9f*hard,1.75f).seed(seed+7));
    }
    /** What a hand leaves behind it: one crescent along the very way it goes (the fist's: straight), until it is through them; then left where it is, worn away from its tail. */
    private static void swept(FxTex.Mesh m,Shown s){
        var p=s.p;int c=p.combo;float t=s.t,from=CrimsonCombo.begins(c),u=t-HIT[c];if(t<from||u>WEARS[c])return;
        float a=.88f*Ease.smooth(t,from,from+.025f)*s.stays();if(a<=.004f)return;
        var way=CrimsonCombo.swing(s.u,p,t);if(way==null)return;
        float wear=Ease.smooth(u,.015f,WEARS[c]);
        if(c==2)smear(m,way[0],way[way.length-1],a,wear,SMEARS[c]*s.scale(),p.seed()+c*13+3);
        else CrimsonHeavyFx.swing(m,way,a,wear,SMEARS[c]*s.scale(),SLIM[c],p.seed()+c*13+3);
    }
    /** What a blow does as it lands. */
    private static void landed(FxTex.Mesh m,Shown s){
        var p=s.p;int c=p.combo,seed=p.seed()+c*1031+17;float since=s.since();if(since<0||since>=AFTER)return;
        boolean edge=c>=3;Vec3d go=p.go==null?CrimsonCombo.goes(c,p.yaw):p.go,ahead=s.ahead();double sc=s.scale();
        if(!p.met()){if(!edge)air(m,p.hitAt,go,since*QUICK,AIRS*sc,AIR_FLUNG,seed+6);return;}
        for(int k=0;k<p.guarded.length&&k<3;k++)guarded(m,over(m,on(p,p.guardedAt[k],k==0&&p.struck.length==0).subtract(ahead.multiply(.18))),go,since*QUICK,GUARDED,GUARD_RING,seed+k*61+5);
        for(int k=0;k<p.struck.length&&k<4;k++){
            // (those behind the first: the same, smaller)
            double less=k==0?1:.7,size=SIZES[c]*less*sc;int sd=seed+k*97;double tall=tall(p.struck[k]),floor=p.struckAt[k].y-tall*.6+.03;
            Vec3d at=on(p,p.struckAt[k],k==0);
            if(edge)cut(m,s,at,since,less,floor,sd);
            else{
                burst(m,over(m,at),go,since*QUICK,HALVES[c]*less*sc,size,sd);
                blast(m,at.add(go.multiply(IN)),go,since*QUICK,BLASTS[c]*less*sc,sd+14);
                flung(m,at,go,since,k==0?FLUNG_BY[c]:FLUNG_BY[c]/2,size,floor,sd+44);
            }
            sparks(m,at.add(go.multiply(.1)),go,since,k==0?SPARKS_BY[c]:SPARKS_BY[c]/2,size*1.15,floor,sd+74);
            if(c==4){
                thrown(m,at,ahead,since,size,sd+131);
                floor(m,new Vec3d(p.struckAt[k].x,floor,p.struckAt[k].z),since-.02f,.8*less,sd+174);
                carried(m,p.struck[k],p.struckAt[k],since+.1f,sd+211);
            }
        }
    }
    /** Where blow {@code p} is on one who was at {@code chest} (the server's: six tenths up): where its hand is drawn, if they are whom it was put on. */
    private static Vec3d on(Punch p,Vec3d chest,boolean first){return first&&p.hitAt!=null&&p.hitAt.squaredDistanceTo(chest)<1.7?p.hitAt:chest.add(0,(CrimsonCombo.HIGH[p.combo]-.6)*1.8,0);}
    private static double tall(int id){var w=MinecraftClient.getInstance().world;return w!=null&&w.getEntityById(id) instanceof LivingEntity e?e.getHeight():1.8;}
    /** {@code at}, drawn over the two bodies it is between ({@link #OVER}). */
    private static Vec3d over(FxTex.Mesh m,Vec3d at){return CrimsonCounterFx.nearer(m.camera(),new Vec3d[]{at},OVER)[0];}
    /** The fourth: a square front thrown open where it struck and on ahead, the way it throws them. */
    private static void thrown(FxTex.Mesh m,Vec3d at,Vec3d ahead,float since,double size,int seed){
        float u=since/.3f;if(u>=1)return;Vec3d side=right(ahead),upv=up(ahead,side);
        CrimsonPunchFx.frame(m,at.add(ahead.multiply(.15+1.15*Ease.out(u,0,1))),side,upv,(.24+1.0*Ease.out(u,0,.75f))*size,.3+.35*Ease.out(u,0,1),.95f*Ease.smooth(since,0,.012f),Ease.smooth(u,.22f,1),seed);
    }

    // ───────────────────────────── the cut ─────────────────────────────

    /** The way a hand that came {@code way} (its tail first) goes at the end of it, and how that way bends there (toward the inside of the bend, 1/blocks); {@code go} straight on if there is no telling. */
    static Vec3d[] strikes(Vec3d[] way,Vec3d go){
        Vec3d[] plain={go,Vec3d.ZERO};if(way==null)return plain;
        int n=way.length-1,a=back(way,n,.28),z=back(way,a,.28);double la=way[n].distanceTo(way[a]),lz=way[a].distanceTo(way[z]);if(la<.1||lz<.1)return plain;
        Vec3d d1=way[n].subtract(way[a]).multiply(1/la),d0=way[a].subtract(way[z]).multiply(1/lz),bend=d1.subtract(d0).multiply(2/(la+lz));
        double most=bend.length();if(most>1.1)bend=bend.multiply(1.1/most);
        Vec3d d=d1.add(bend.multiply(la*.35)).normalize();
        return new Vec3d[]{d,bend.subtract(d.multiply(bend.dotProduct(d)))};
    }
    /** The place at least {@code far} blocks along {@code way} before {@code from} (or its first). */
    private static int back(Vec3d[] way,int from,double far){int i=from;double l=0;while(i>0&&l<far){l+=way[i].distanceTo(way[i-1]);i--;}return i;}
    /** {@code n} places along the cut through {@code at}, from {@code from} to {@code to} (blocks from there). */
    static Vec3d[] line(Vec3d at,Vec3d[] strikes,double from,double to,int n){
        var line=new Vec3d[n];for(int i=0;i<n;i++){double x=from+(to-from)*i/(n-1);line[i]=at.add(strikes[0].multiply(x)).add(strikes[1].multiply(x*x*.5));}
        return line;
    }
    /** Half of how wide the cut of blow {@code c} stands open {@code v} seconds after it landed (of its widest): shut while its hand stands still, open at once, closed again. */
    static float open(int c,float v){return Ease.out(v,LINE,OPENED)*(1-Ease.smooth(v,CLOSING[c],CLOSED[c]));}
    /** The edge of its hand through them: one white-hot line across them the way it went, run through from its tail as it lands; it opens on the dark, a hot line along each side of it, and closes from its ends; squares thrown out of it to both sides. */
    private static void cut(FxTex.Mesh m,Shown s,Vec3d at,float v,double less,double floor,int seed){
        var p=s.p;int c=p.combo;double sc=s.scale()*less,far=LONG[c]*sc;var strikes=strikes(p.swung,p.go==null?CrimsonCombo.goes(c,p.yaw):p.go);Vec3d ahead=s.ahead();
        float k=FxLib.kick(v,0,.055f);
        if(k>.01f){
            Vec3d on=over(m,at);
            m.sprite(on,.7*far,0,Shape.GLOW,light(.36f*k,1.15f));
            m.sprite(on,(c==4?.62:.7)*far,.35+Ease.hash(seed)*.5,Shape.FLARE_B,light(.95f*k,1.7f).seed(seed+2));
        }
        if(v<CLOSED[c]){
            float shut=Ease.smooth(v,CLOSING[c],CLOSED[c]),run=Ease.out(v,-.004f,.022f);
            var way=CrimsonCounterFx.nearer(m.camera(),line(at,strikes,-far*(1-.85*shut),far*(-1+2*run)*(1-.85*shut),CUT_PLACES),OVER);
            var side=CrimsonCounterFx.across(m.camera(),way);float a=Ease.smooth(v,-.004f,.004f),white=1-Ease.smooth(v,OPENED-.02f,OPENED+.03f);
            if(v>LINE-.015f){
                float dark=Ease.smooth(v,LINE-.015f,LINE+.01f)*a;double half=Math.max(.004,OPEN[c]*open(c,v))/CrimsonCounterFx.FILLS*sc;
                CrimsonCounterFx.strip(m,way,side,half,Shape.CUT,matter(dark).seed(seed));
                CrimsonCounterFx.strip(m,way,side,half,Shape.CUT,light(dark,1.15f+.5f*FxLib.kick(v,LINE,.08f)).seed(seed));
            }
            if(white>.01f)CrimsonCounterFx.strip(m,way,side,HAIRS[c]*(1+1.6*Ease.out(v,LINE,OPENED))*sc,Shape.STREAK,light(a*white,1.7f).seed(seed));
        }
        // squares thrown out of it to both sides, on the way the hand went
        Vec3d aside=strikes[0].crossProduct(ahead);aside=aside.lengthSquared()<1e-6?new Vec3d(0,1,0):aside.normalize();
        int n=(int)Math.round(FLUNG_BY[c]*(less<1?.5:1));
        for(int i=0;i<n;i++){
            int sd=seed+i*37+611;float life=.3f+.34f*(float)Ease.hash(sd);if(v>=life)continue;float u=v/life;
            Vec3d from=line(at,strikes,(Ease.hash(sd+1)*2-1)*far*.75,0,2)[0];
            Vec3d d=aside.multiply(((i&1)==0?1:-1)*(.45+.55*Ease.hash(sd+2))).add(strikes[0].multiply(.35+.75*Ease.hash(sd+3))).add(ahead.multiply((Ease.hash(sd+4)-.25)*.8)).add(0,.15,0).normalize();
            double[] q=FxToss.over(from,d.multiply((1.8+3.4*Ease.hash(sd+5))*(c==4?1.25:1)),3,8,floor+.05,.3,.6).at(v);
            square(m,new Vec3d(q[0],q[1],q[2]),(.032+.062*Math.pow(Ease.hash(sd+6),1.4))*(c==4?1.25:1)*sc,Ease.hash(sd+7)*6+turned(v,8+10*Ease.hash(sd+8)),Ease.smooth(v,0,.015f),1.5f-.6f*u,Ease.smooth(u,.4f,1),sd);
        }
    }

    // ───────────────────────────── the plain version (no textured effects) ─────────────────────────────

    private static final int DARK=0x2c0410,RED=0xe03048,PALE=0xffb0a4;
    private interface Plain {void at(Vec3d at,double size,float since,boolean guarded,int seed);}
    private static void plain(Plain to){
        for(var s:FRAME){
            float since=s.since()*QUICK;if(since<0||since>=BURST||s.p.hitAt==null)continue;
            to.at(s.p.hitAt,s.p.met()?.34+.2*(s.c()==4?1:0):.24,since,s.p.met()&&s.p.struck.length==0,s.p.seed());
        }
    }
    private static float shown(float since){return Ease.smooth(since,0,.012f)*(float)Math.pow(1-since/BURST,.7);}
    static void alpha(EffectMesh m){
        if(FxTex.ready())return;
        plain((at,size,since,guarded,seed)->{float a=.62f*shown(since);StandPunchFx.burst(m,at,size*1.14,.36,9,seed,DARK,DARK,a,a);});
    }
    static void additive(EffectMesh m){
        if(FxTex.ready())return;
        plain((at,size,since,guarded,seed)->{float a=shown(since);StandPunchFx.burst(m,at,size,.36,9,seed,guarded?StoneRushFx.GUARD_PALE:PALE,guarded?StoneRushFx.GUARD_FLAT:RED,.85f*a,.75f*a);});
    }

    // ───────────────────────────── the light it casts ─────────────────────────────

    /** The effect layer: its raised hand and its blows light the world round them. */
    static void frame(FxFrame f,Vec3d camera){
        for(var s:FRAME){
            var p=s.p;int c=p.combo;
            if(c==4&&s.t<HIT[4]&&CrimsonCombo.drawn(s.u)){float a=CrimsonCombo.gathers(p,s.t);if(a>.01f)f.light(CrimsonCombo.hand(s.u,p,CrimsonCombo.into(p,s.t)),0xff4a5e,3.4f,.85f*a);}
            float since=s.since();if(since<0||since>=.4f||p.hitAt==null||!p.met()&&c>=3)continue;
            boolean big=c==4,met=p.met();
            f.light(p.hitAt.subtract(s.ahead().multiply(.35)),met&&p.struck.length==0?0x9cc4ff:0xff3e50,met?big?6.2f:4.2f:3,(met?big?1.6f:1f:.45f)*FxLib.kick(since,0,big?.13f:.09f));
        }
    }
    /** For the checks: how many of these show this frame. */
    static int showing(){return FRAME.size();}
}
