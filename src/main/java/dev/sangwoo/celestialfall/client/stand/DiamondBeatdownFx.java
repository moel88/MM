package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.EffectMesh;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.Beat;
import dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.Rock;
import dev.sangwoo.celestialfall.client.stand.StandBeatdown.Body;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import dev.sangwoo.celestialfall.client.vfx.FxMeshes;
import dev.sangwoo.celestialfall.client.vfx.FxSolids;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Book;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Paint;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import dev.sangwoo.celestialfall.client.vfx.FxToss;
import dev.sangwoo.celestialfall.stand.CrazyDiamondStance;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.on;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.right;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.up;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.way;

/**
 * The light of Crazy Diamond's G, its beatdown (2.176.0: every part of it chosen here, CrazyDiamondRules has the
 * user's words), drawn with the textured effects (a new character's skills are: "새 방식") in the pink of its body and,
 * as it mends the ground, the yellow of its restoring light (its R's and Y's). Every piece is a function of the
 * beatdown's clock (DiamondBeatdown.Beat.age) or of its rock's (DiamondBeatdown.Rock.age), so every client draws it
 * the same from the same word.
 * <ul>
 * <li>Its opening punch: light drawn in to its cocked fist, a smear after it as it is thrown, a burst where it lands (a
 * guard's blue on a guard it breaks), light sprayed out of the back of whom it struck.</li>
 * <li>Its glare: lines of pressure rising round the stand, a ring of it along the ground.</li>
 * <li>Its rush: every fist a smear of light from where it was drawn back to where it stops; each one landing on the one
 * struck bursts on them where it lands (their face, chest or belly, the side it came in on), the heavy ones bigger, with
 * a ring of pressure and speed lines, light sprayed out of their back, sparks bouncing on the ground, dust round their
 * feet; a faint cone of air ahead of it.</li>
 * <li>Its last blow: light gathered in the fist it draws back (a swirl, motes streaking in, rings closing on it, the
 * ground under them glowing), a smear as it comes down, a big burst where it lands with a pink impact frame (the two of
 * the cutscene; less for those near), a ring of shock and speed lines out along the ground, sparks, dust, and the
 * ground broken under them: a crater glowing pink, its pieces thrown up out of it (solids).</li>
 * <li>The mending (yellow): the restoring light in the stand's fist and glints streaming from it to them; every piece
 * thrown up caught where it is by the light and stopped in the air, trembling, rimmed in its yellow (FxSolids.rim), then
 * drawn back down: the big ones into a rock round them to the shoulders, the small ones back into the ground; as the last
 * goes in, a flash, rings along the ground, a column of light, glints rising. Killed by the last blow, every piece goes
 * back into the ground (only the ground is mended).</li>
 * <li>The rock (everyone near sees it: the server's word, ROCK): its pieces where they fused, their seams glowing yellow
 * a moment and cooling; as it crumbles (FREED, or its time) they break off, fall, roll and are gone, dust round it.</li>
 * </ul>
 * Not over the whole screen but the last blow's impact frame. Should the textured effects not be drawable, a plain
 * version of its bursts and its light is drawn flat.
 */
final class DiamondBeatdownFx {
    private DiamondBeatdownFx(){}
    static final FxTex.Palette PINK=FxTex.Palette.DIAMOND,RESTORE=FxTex.Palette.RESTORE,GUARD_BLUE=FxTex.Palette.GUARD;
    /** The rims of the restoring light (the R's), and how faint their near side is. */
    static final int RIM=DiamondPunchFx.RIM;static final float RIM_TINT=DiamondPunchFx.RIM_TINT;
    /** How long the opening punch's burst plays, a rush fist's burst on them, the last blow's (seconds). */
    static final float OPEN_BURST=.42f,BLOW=.26f,FINAL_BURST=.6f;
    /** How big a rush fist's burst on them is (blocks), a heavy one's (of that), and the last blow's burst's half. */
    static final double BLOW_SIZE=.44,HEAVY_SIZE=1.55,FINAL_HALF=1.3;
    /** Where each ring shape's front lies (of its half). */
    static final double RING_B_FRONT=.76,RING_SOFT_FRONT=.66;
    /** The pink of its last blow's impact frame (as Gold Experience's is gold): the cutscene's two, and less for those within 24 blocks. */
    static final FxFrame.ImpactLook DIAMOND_FRAME=new FxFrame.ImpactLook(0x1c0414,0xffe6f4,0xfff0f8,0x12020c,0xb0186e);
    /** How long its rock takes to fall apart once it crumbles (seconds). */
    static final float CRUMBLE=1.3f;
    /** Flat colours for the plain version. */
    static final int INK=0x2c0624,DEEP=0xd2338f,PINKC=0xff79c8,PALE=0xffd4ee,GOLD=0xffd84a,LEMON=0xfff6b0,GUARD_FLAT=0x6d84ff,GUARD_PALE=0xd8e0ff;

    // ───────────────────────────── the broken ground ─────────────────────────────

    /**
     * The pieces of the ground its last blow breaks: the rock's first (ROCK_PIECES, big: each goes back into its place in
     * the rock round them), then chips (small: back into the ground). The rock's places: three rings round the one struck
     * (degrees round them: 0 away from its user, 90 to its user's right; height over the ground; how far out; how big),
     * leaving their right arm's side (270: they face its user) open high up, where it sticks out of it.
     */
    static final double[][] SLOTS={
        {0,.2,.5,.92},{60,.2,.5,.92},{120,.2,.5,.92},{180,.2,.5,.92},{240,.2,.5,.92},{300,.2,.5,.92},
        {30,.62,.48,.8},{90,.62,.48,.8},{150,.62,.48,.8},{210,.62,.48,.8},{270,.62,.48,.8},{330,.62,.48,.8},
        {20,.98,.43,.64},{95,.98,.43,.64},{165,.98,.43,.64},{205,.98,.43,.64},{335,.98,.43,.64}};
    static final int ROCK_PIECES=SLOTS.length,CHIPS=8,PIECES=ROCK_PIECES+CHIPS;
    /** How quickly the restoring light stops the pieces in the air (seconds: their flight slows to a halt), how far it lifts them. */
    static final float HANG=.09f;static final double LIFT=.25;
    /** How far a piece in the rock may be tipped (degrees, each way: half of it): little, so the rock reads as one, not a heap of cubes. */
    static final double TILT=24;
    /** A piece now: where its middle is, how big, its turn (degrees), and how strongly the restoring light's rim is round it. */
    record Piece(Vec3d at,double size,float yaw,float pitch,float roll,float rim){}
    static double hash(int seed){return Ease.hash(seed);}
    static Vec3d dir(Vec3d f,Vec3d r,double deg){double a=Math.toRadians(deg);return f.multiply(Math.cos(a)).add(r.multiply(Math.sin(a)));}
    /** Piece {@code k}'s place in the rock: its middle, its size and its turn. */
    static Piece slot(Vec3d c,Vec3d f,Vec3d r,int seed,int k){
        double[] s=SLOTS[k];int sd=seed+k*977;
        double deg=s[0]+(hash(sd)-.5)*16,up=s[1]+(hash(sd+1)-.5)*.08,out=s[2]+(hash(sd+2)-.5)*.08,size=s[3]+(hash(sd+3)-.5)*.12;
        Vec3d d=dir(f,r,deg),at=c.add(d.multiply(out)).add(0,up,0);
        // its faces square to the way out from them (a little off), so that the rock reads as one rounded mass, not a heap of cubes
        float yaw=(float)Math.toDegrees(Math.atan2(-d.z,d.x))+(float)((hash(sd+4)-.5)*SQUARE);
        return new Piece(at,size,yaw,(float)((hash(sd+5)-.5)*TILT),(float)((hash(sd+6)-.5)*TILT),0);
    }
    /** How far a piece in the rock may be turned off square to the way out (degrees, each way: half of it). */
    static final double SQUARE=26;
    /** How big piece {@code k} is. */
    static double size(int seed,int k){return k<ROCK_PIECES?slot(Vec3d.ZERO,new Vec3d(0,0,1),new Vec3d(-1,0,0),seed,k).size():.18+.12*hash(seed+k*977+7);}
    /** Where piece {@code k} starts in the crater, and how it is thrown out of it (blocks, blocks a second). */
    static Vec3d[] thrown(Vec3d c,Vec3d f,Vec3d r,int seed,int k){
        int sd=seed+k*613;
        if(k<ROCK_PIECES){
            double deg=SLOTS[k][0]+(hash(sd)-.5)*30;Vec3d d=dir(f,r,deg);
            return new Vec3d[]{c.add(d.multiply(.2+.3*hash(sd+1))).add(0,-.1,0),d.multiply(1.3+1.6*hash(sd+2)).add(0,5.4+2.0*hash(sd+3),0)};
        }
        double deg=hash(sd)*360;Vec3d d=dir(f,r,deg);
        return new Vec3d[]{c.add(d.multiply(.3+.6*hash(sd+1))).add(0,-.05,0),d.multiply(2.6+1.8*hash(sd+2)).add(0,4.2+1.8*hash(sd+3),0)};
    }
    /** When piece {@code k} sets off back (seconds on the beatdown's clock) and how long it takes. */
    static float goesBack(int seed,int k){return DiamondBeatdown.FUSE+.14f*(float)hash(seed+k*29);}
    static float takesBack(int seed,int k){return .32f+.1f*(float)hash(seed+k*31);}
    /** When piece {@code k} is home (in the rock, or back in the ground). */
    static float home(int seed,int k){return goesBack(seed,k)+takesBack(seed,k);}
    /**
     * How long piece {@code k} has flown by {@code t} (seconds): from the last blow on; once the restoring light comes
     * (MEND) its flight slows to a halt over HANG (smoothly: as fast as ever as it comes, none at the end).
     */
    static double flown(float t,boolean mends){
        float from=DiamondBeatdown.FINAL,mend=DiamondBeatdown.MEND;
        if(t<from)return 0;
        if(!mends||t<mend)return t-from;
        return (mend-from)+HANG*(1-Math.exp(-(t-mend)/HANG));
    }
    /** The turn of piece {@code k} after flying {@code tau} seconds (tumbling as it flies). */
    static float[] tumble(int seed,int k,double tau){
        int sd=seed+k*389;
        return new float[]{(float)(hash(sd)*360+(hash(sd+1)-.5)*900*tau),(float)(hash(sd+2)*360+(hash(sd+3)-.5)*1100*tau),(float)(hash(sd+4)*360+(hash(sd+5)-.5)*800*tau)};
    }
    /**
     * Piece {@code k} at {@code t} on the beatdown's clock, the rock's foot at {@code c} on the ground: thrown up out of
     * the crater by the last blow and falling; caught by the restoring light (MEND), stopped in the air, trembling and
     * lifting, rimmed in its yellow; drawn back from goesBack (faster and faster, a little arc): into its place in the rock
     * ({@code rock}: alive) or down into the ground where it came from (gone into it). Not mended (cut short before the
     * light came: {@code cutAt}), it falls and rests and shrinks away a moment after. Null when not there.
     */
    static Piece piece(Vec3d c,Vec3d f,Vec3d r,int seed,int k,float t,boolean rock,float cutAt){
        float FINAL=DiamondBeatdown.FINAL,MEND=DiamondBeatdown.MEND,FUSE=DiamondBeatdown.FUSE;
        if(t<FINAL)return null;
        boolean mends=Float.isNaN(cutAt)||cutAt>=MEND;
        double size=size(seed,k);
        Vec3d[] th=thrown(c,f,r,seed,k);
        double ground=c.y+size*.5;
        double tau=flown(t,mends);
        Vec3d at=FxSolids.flight(th[0],th[1],ground,tau);
        float[] turn=tumble(seed,k,tau);
        if(!mends){
            // resting, it shrinks down into the ground
            float gone=Ease.smooth(t,cutAt+.6f,cutAt+1.2f);if(gone>=1)return null;
            return new Piece(at.add(0,-size*.5*gone,0),size*(1-gone),turn[0],turn[1],turn[2],0);
        }
        float lit=Ease.smooth(t,MEND,MEND+.08f);
        // caught: lifted a little and trembling
        float lifted=Ease.smooth(t,MEND,FUSE);
        Vec3d held=at.add(0,LIFT*lifted,0);
        float go=goesBack(seed,k),take=takesBack(seed,k);
        if(t<go){
            float tr=lit*(1-Ease.smooth(t,go-.04f,go));int sd=seed+k*53;
            held=held.add(.035*tr*Math.sin(t*57+sd),.03*tr*Math.sin(t*49+sd*.7),.035*tr*Math.sin(t*63+sd*1.3));
            float jit=tr*(float)Math.sin(t*61+sd)*9;
            return new Piece(held,size,turn[0]+jit+30*lifted,turn[1]+jit*.6f,turn[2]-jit*.4f,lit);
        }
        // drawn back: from where it hung as it set off
        double tauGo=flown(go,true);
        Vec3d from=FxSolids.flight(th[0],th[1],ground,tauGo).add(0,LIFT*Ease.smooth(go,MEND,FUSE),0);
        float[] t0=tumble(seed,k,tauGo);t0[0]+=30*Ease.smooth(go,MEND,FUSE);
        float u=Ease.unit(t,go,go+take),e=(float)Math.pow(u,1.5),s=Ease.smooth(u,0,1);
        boolean toRock=rock&&k<ROCK_PIECES;
        Piece end=toRock?slot(c,f,r,seed,k):new Piece(th[0].add(0,-.35,0),size,0,0,0,0);
        Vec3d p=from.lerp(end.at(),e).add(0,Math.sin(Math.PI*u)*(toRock?.45:.3),0);
        float yaw=t0[0]+(float)net.minecraft.util.math.MathHelper.wrapDegrees(end.yaw()-t0[0])*s;
        float pitch=t0[1]+(float)net.minecraft.util.math.MathHelper.wrapDegrees(end.pitch()-t0[1])*s;
        float roll=t0[2]+(float)net.minecraft.util.math.MathHelper.wrapDegrees(end.roll()-t0[2])*s;
        if(toRock){
            // home: its seam glowing a moment longer and cooling (as the rock's own word draws it: rim(since))
            float rim=u>=1?rim(t-DiamondBeatdown.FUSED):lit;
            return new Piece(p,end.size(),yaw,pitch,roll,rim);
        }
        // back into the ground: shrinking into it as it goes in, gone once home
        if(u>=1)return null;
        double shrink=1-Ease.smooth(u,.55f,1);
        return new Piece(p,size*shrink,yaw,pitch,roll,lit*(float)shrink);
    }
    /** How strongly a fused rock's seams glow {@code since} seconds after it closed (yellow, cooling). */
    static float rim(float since){return 1-Ease.smooth(since,.1f,.8f);}
    /**
     * Piece {@code k} of a rock {@code since} seconds after it closed, the rock's foot at {@code c}: in its place; as it
     * crumbles ({@code freed} seconds after it closed: NaN not yet) breaking off out of it, falling, bouncing and rolling,
     * shrinking away. Null once gone.
     */
    static Piece rockPiece(Vec3d c,Vec3d f,Vec3d r,int seed,int k,float since,float freed){
        var s=slot(c,f,r,seed,k);
        if(Float.isNaN(freed)||since<freed)return new Piece(s.at(),s.size(),s.yaw(),s.pitch(),s.roll(),rim(since));
        float age=since-freed;if(age>=CRUMBLE)return null;
        int sd=seed+k*211;double deg=SLOTS[k][0]+(hash(sd)-.5)*40;
        Vec3d v=dir(f,r,deg).multiply(1.0+1.5*hash(sd+1)).add(0,1.6+1.8*hash(sd+2)*(SLOTS[k][1]>.5?1:.5),0);
        // (the ground under it no higher than it sits: the low ones sit half in the ground already)
        Vec3d at=FxSolids.flight(s.at(),v,Math.min(c.y+s.size()*.5,s.at().y),age);
        double size=s.size()*(1-Ease.smooth(age,.75f,CRUMBLE));
        return new Piece(at,size,s.yaw()+(float)((hash(sd+3)-.5)*500*age),s.pitch()+(float)((hash(sd+4)-.5)*400*age),s.roll()+(float)((hash(sd+5)-.5)*300*age),0);
    }

    // ───────────────────────────── this frame's ─────────────────────────────

    /** A beatdown this frame: it, how far in (seconds), its stand's body where it was drawn (null if not), the one struck (null when out of sight). */
    record Shown(Beat b,float t,StandPresence.Body body,LivingEntity victim){
        int seed(){return b.seed;}
        boolean scene(){return b.scene;}
        /** Whether a rock closes round them: alive, not cut short before it does. */
        boolean rock(){return b.scene&&!b.killed&&!(b.cut&&!Float.isNaN(b.ended)&&b.ended<DiamondBeatdown.FUSED);}
        /** When it was cut short (NaN: not). */
        float cutAt(){return b.cut&&!Float.isNaN(b.ended)?b.ended:Float.NaN;}
        int rockSeed(){return DiamondBeatdown.rockSeed(b.victim,b.fusedTick());}
    }
    /** A rock this frame: it and how long since it closed. */
    record Held(Rock r,float since){
        float freed(){return r.freed();}
        Vec3d f(){return way(r.yaw);}
    }
    private static final List<Shown> FRAME=new ArrayList<>();
    private static final List<Held> HELD=new ArrayList<>();
    private static float delta;

    /** Gathers this frame's beatdowns and rocks (within 96 blocks of the camera); returns whether any show. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        FRAME.clear();HELD.clear();delta=tickDelta;
        if(mc.world==null)return false;
        for(var b:DiamondBeatdown.all()){
            float t=b.age(tickDelta);
            if(t<0||t>b.over()+4f)continue;
            var user=mc.world.getPlayerByUuid(b.user);
            Vec3d near=b.scene?b.hold:user==null?null:user.getPos();
            if(near==null||near.squaredDistanceTo(camera)>96*96)continue;
            LivingEntity v=b.scene&&mc.world.getEntityById(b.victim) instanceof LivingEntity l?l:null;
            FRAME.add(new Shown(b,t,DiamondPresence.body(b.user),v));
        }
        for(var r:DiamondBeatdown.rocks()){
            float since=r.age(tickDelta);
            if(since<0||since>r.freed()+CRUMBLE+.2f||r.at.squaredDistanceTo(camera)>96*96)continue;
            HELD.add(new Held(r,since));
        }
        return !FRAME.isEmpty()||!HELD.isEmpty();
    }
    /** Whether the rock's own word has come for {@code s}'s (the rock is drawn from it from then). */
    static boolean told(Shown s){
        long fused=s.b.fusedTick();
        for(var h:HELD)if(h.r.victim==s.b.victim&&h.r.fused==fused)return true;
        for(var r:DiamondBeatdown.rocks())if(r.victim==s.b.victim&&r.fused==fused)return true;
        return false;
    }
    /** When a rock drawn from its beatdown alone (its word never came) crumbles (seconds since it closed). */
    static float untoldFreed(Shown s){return s.b.over()+.5f-DiamondBeatdown.FUSED;}

    static Paint light(FxTex.Palette pal,float alpha,float heat){return Paint.light(pal,alpha,heat);}
    static Paint ink(FxTex.Palette pal,float alpha){return Paint.ink(pal,alpha);}
    /** 0 within a block of the camera, 1 from 2.6 blocks: what is at the lens is not laid over the screen. */
    static float near(FxTex.Mesh m,Vec3d p){return Ease.smooth((float)p.distanceTo(m.camera()),1f,2.6f);}
    /** (2.178.0) Faded only right at the lens (within 0.45 blocks of it, gone at 0.2). */
    static float lens(FxTex.Mesh m,Vec3d p){return Ease.smooth((float)p.distanceTo(m.camera()),.2f,.45f);}

    // ───────────────────────────── where things are ─────────────────────────────

    /** {@code f} (blocks ahead, right, up from the feet at its size 1) leaned {@code lean} degrees forward about its waist, as the renderer leans it. */
    static float[] leaned(float[] f,float lean){
        if(Math.abs(lean)<.01f)return f;
        double l=Math.toRadians(lean),w=CrazyDiamondRenderer.WAIST,h=f[2]-w;
        return new float[]{(float)(f[0]*Math.cos(l)+h*Math.sin(l)),f[1],(float)(w+h*Math.cos(l)-f[0]*Math.sin(l))};
    }
    /** Its right fist (the punch's, the last blow's) at {@code t}: its stances there (the guard, wound up, thrown), at its arms' size, leaned. Null if none of them is on. */
    static float[] fist(Beat b,float t){
        float[] w=new float[CrazyDiamondStance.NAMES.size()];DiamondBeatdown.stances(b,t,w);
        float size=DiamondBeatdown.armSize(b,t),sum=0;float[] out=new float[3];
        for(int s:new int[]{DiamondBeatdown.GUARD,DiamondBeatdown.DORA_WIND,DiamondBeatdown.DORA,DiamondBeatdown.HERO}){
            if(w[s]<=0)continue;
            float[] f=DiamondRush.grown(s,1,size);
            for(int i=0;i<3;i++)out[i]+=f[i]*w[s];sum+=w[s];
        }
        if(sum<1e-3f)return null;
        for(int i=0;i<3;i++)out[i]/=sum;
        return leaned(out,DiamondBeatdown.lean(b,t));
    }
    /** Its right fist at {@code t} where the stand is drawn now. */
    static Vec3d fistOn(Shown s,float t){
        if(s.body==null)return null;
        float[] f=fist(s.b,t);return f==null?null:on(f,s.body);
    }
    /** Its right fist at {@code t} where the cutscene puts the stand then (not as drawn: the last blow's place stays where it landed). */
    static Vec3d fistAt(Beat b,float t,double scale){
        float[] f=fist(b,t);if(f==null)return null;
        return on(f,new StandPresence.Body(DiamondBeatdown.standFeet(b,t),b.yaw,(float)scale,null));
    }
    /** Where its last blow lands. */
    static Vec3d finalAt(Shown s){return fistAt(s.b,DiamondBeatdown.FINAL,s.body==null?1:s.body.scale());}
    /** The rock's foot (where the last blow drove them, on the ground). */
    static Vec3d foot(Beat b){return b.rock;}
    /** Where on the one struck the rush's fist {@code k} lands: their face, chest or belly as it strikes, on the side it comes in on, as they are drawn now. */
    static Vec3d hitOn(Beat b,Body v,int k){
        int h=DiamondRushHits.height(DiamondBeatdown.fistStance(b,k));
        double up=h==1?1.5:h==0?1.18:.86;
        return DiamondBeatdown.point(b,v,-.3,up).add(b.r.multiply(DiamondRushHits.side(k)*.13));
    }

    // ───────────────────────────── the textured passes ─────────────────────────────

    /** Everything of this frame's beatdowns and rocks, in either pass (the mesh draws only what is its own). */
    static void tex(FxTex.Mesh m){
        for(var s:FRAME){
            float t=s.t;
            if(t<DiamondBeatdown.LANDS+OPEN_BURST+.4f){charge(m,s);strike(m,s);opened(m,s);}
            if(!s.scene())continue;
            glare(m,s);
            // (2.177.0) not the stand's own (its fists' trails, its last blow's charge) while its beatdown's camera is where its
            // eyes are (it is not drawn: its arms come in from the edges)
            boolean unseen=DiamondBeatdown.standHidden(s.b.user);
            if(t>=DiamondBeatdown.BARRAGE_FROM&&t<DiamondBeatdown.WIND+1f){if(!unseen)rush(m,s);blows(m,s);}
            // (2.178.0) the cutscene's own fists' light trails in its third and fourth shots
            if(unseen&&DiamondBeatdown.barraged(s.b,t))trails(m,s);
            if(!unseen&&t>=DiamondBeatdown.DRAW&&t<DiamondBeatdown.FINAL+.05f)load(m,s);
            if(t>=DiamondBeatdown.FINAL-.2f&&t<DiamondBeatdown.FINAL+1.2f)last(m,s);
            if(!m.light())dust(m,s);
            if(t>=DiamondBeatdown.MEND-.05f&&t<DiamondBeatdown.FUSED+.9f)mend(m,s);
            if(s.rock()&&t>=DiamondBeatdown.ROCK_SHOT-.05f&&t<DiamondBeatdown.END+.1f)handLight(m,s);
        }
        for(var h:HELD)crumbleDust(m,h);
    }
    /** The opening punch's charge: light drawn in to its cocked fist as it winds up, gone as it lands (or stops short). */
    static void charge(FxTex.Mesh m,Shown s){
        float t=s.t,LANDS=DiamondBeatdown.LANDS;if(t>=LANDS+.01f||s.body==null)return;
        float a=Ease.smooth(t,.05f,DiamondBeatdown.WOUND);
        if(!Float.isNaN(s.b.stopped))a*=1-Ease.smooth(t,s.b.stopped,s.b.stopped+.06f);
        if(a<=.002f)return;
        Vec3d p=fistOn(s,t);if(p==null)return;
        double sc=s.body.scale();int seed=s.seed();
        float build=Ease.smooth(t,.05f,LANDS-.06f),pulse=.5f+.5f*(float)Math.sin(t*46);
        m.sprite(p,(.42+.3*build+.04*pulse)*sc,-t*1.4,Book.SWIRL,(t-.05f)*2.4f,light(PINK,.72f*a,1.1f+.35f*build).seed(seed+61));
        m.sprite(p,(.3+.2*build+.05*pulse)*sc,0,Shape.GLOW,light(PINK,.34f*a,1.05f));
        m.sprite(p,(.22+.26*build+.05*pulse)*sc,t*1.4,Shape.FLARE,light(PINK,.8f*a,1.45f).seed(seed));
        motes(m,p,t,.06f,LANDS,a,sc,seed,PINK,1.4);
    }
    /** Motes of light drawn in to {@code p} from {@code from} to {@code to} (seconds), each a streak that runs faster as it nears. */
    static void motes(FxTex.Mesh m,Vec3d p,float t,float from,float to,float a,double sc,int seed,FxTex.Palette pal,double reach){
        for(int k=0;k<12;k++){
            float born=from+(to-from-.22f)*(float)hash(seed+k*3),u=(t-born)/.22f;if(u<0||u>=1)continue;
            double az=hash(seed+k*5)*Math.PI*2+u*1.4,el=(hash(seed+k*7)-.5)*2.2,r=(reach*(1-u)*(1-u)*(.5+.5*hash(seed+k*11))+.1)*sc;
            Vec3d d=new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
            Vec3d head=p.add(d.multiply(r)),tail=p.add(d.multiply(r+(.14+.4*u)*sc));
            float al=a*(float)Math.sin(Math.PI*Math.min(1,u*1.15+.15));
            m.stretch(tail,head,(.04+.02*u)*sc,Shape.SPARK,light(pal,al,1.35f).seed(seed+k));
        }
    }
    /** The opening punch thrown: a smear of light after the fist (inked round its edge), worn away from its tail as it lands. */
    static void strike(FxTex.Mesh m,Shown s){
        float t=s.t,LOAD=DiamondBeatdown.LOAD,LANDS=DiamondBeatdown.LANDS;
        if(s.body==null||t<LOAD+.02f||t>LANDS+.2f)return;
        float a=Ease.smooth(t,LOAD+.02f,LOAD+.06f);
        if(!Float.isNaN(s.b.stopped)&&s.b.stopped<LANDS)a*=1-Ease.smooth(t,s.b.stopped,s.b.stopped+.06f);
        if(a<=0)return;
        float wear=Ease.smooth(t,LANDS-.005f,LANDS+.17f);if(wear>=1)return;
        Vec3d start=fistOn(s,LOAD),end=fistOn(s,Math.min(t,LANDS));if(start==null||end==null)return;
        Vec3d along=end.subtract(start);if(along.lengthSquared()<1e-4)return;
        Vec3d dir=along.normalize(),tail=start.add(along.multiply(.06)),head=end.add(dir.multiply(.12));
        double sc=s.body.scale();int seed=s.seed();
        m.stretch(tail,head,.3*sc,Shape.SMEAR,ink(PINK,.45f*a).worn(wear,.25f).seed(seed+3));
        m.stretch(tail,head,.3*sc,Shape.SMEAR,light(PINK,.82f*a,1.2f).worn(wear,.25f).seed(seed+3));
    }
    /**
     * Where the opening punch lands: a burst playing out (inked), a glint, a ring square to the punch (a guard's blue on
     * one it breaks; small, in the air, on no one); on whom it struck, light sprayed out of their back.
     */
    static void opened(FxTex.Mesh m,Shown s){
        var b=s.b;float LANDS=DiamondBeatdown.LANDS,at=b.scene?LANDS:b.landedAt;
        if(Float.isNaN(at)||!Float.isNaN(b.stopped)&&b.stopped<LANDS)return;
        float age=s.t-at;if(age<-.01f||age>=OPEN_BURST)return;
        Vec3d p;
        if(b.scene)p=DiamondBeatdown.point(b,DiamondBeatdown.victim(b,LANDS,false),-.32,1.25);
        else p=fistOn(s,LANDS);
        if(p==null)return;
        float life=Math.max(0,age)/OPEN_BURST,la=Ease.smooth(age,-.006f,.012f);
        boolean guard=!b.scene&&b.broke,none=!b.scene&&b.met<0;
        var pal=guard?GUARD_BLUE:PINK;double half=none?.55:.9;int seed=s.seed()+5;
        Vec3d w=b.f,side=b.r,upv=up(w,side);
        double turn=hash(seed)*Math.PI*2;
        float shown=b.scene?near(m,p):1;la*=shown;
        m.sprite(p,half,turn,Book.BURST,life,ink(pal,.72f*la).seed(seed+7));
        m.sprite(p,half,turn,Book.BURST,life,light(pal,.92f*la,1.15f).seed(seed+7));
        float kick=la*(1-life)*(1-life);
        m.sprite(p,half*.6,turn*.3,Shape.FLARE,light(pal,kick,1.6f).seed(seed+1));
        double R=(.1+.85*Ease.out(life,0,1))/RING_B_FRONT;
        m.plane(p.add(w.multiply(.1)),side.multiply(R),upv.multiply(R),Shape.RING_B,light(pal,.6f*la*(1-life),1.05f).worn(Ease.smooth(life,.4f,1),.2f).seed(seed+3));
        if(!b.scene)return;
        // light sprayed out of their back along the blow
        float sp=la*(1-Ease.smooth(life,.3f,1));
        for(int k=0;k<10;k++){
            double ang=hash(seed+k*5)*Math.PI*2,spread=.12+.35*hash(seed+k*7);
            Vec3d d=w.add(side.multiply(Math.cos(ang)*spread)).add(upv.multiply(Math.sin(ang)*spread)).normalize();
            double len=(.5+.9*hash(seed+k*11))*Ease.out(life,0,.6f);
            Vec3d q=p.add(w.multiply(.55)).add(d.multiply(.15+len*.5));
            m.stretch(q,q.add(d.multiply(len*.6+.05)),.05,Shape.STREAK,light(PINK,sp,k%4==0?1.5f:1.15f).worn(Ease.smooth(life,.4f,1),.2f).seed(seed+k*3));
        }
    }
    /** Its glare: lines of pressure rising round the stand in its pose, a ring of it out along the ground. */
    static void glare(FxTex.Mesh m,Shown s){
        float t=s.t,from=DiamondBeatdown.GLARE-.1f,to=DiamondBeatdown.BARRAGE_FROM;
        if(t<from||t>to+.2f||s.body==null)return;
        float a=Ease.smooth(t,from,from+.25f)*(1-Ease.smooth(t,to-.1f,to+.15f));if(a<=.003f)return;
        double sc=s.body.scale();int seed=s.seed()+401;Vec3d c=s.body.at().add(0,1.1*sc,0);
        for(int k=0;k<10;k++){
            float per=.42f+.2f*(float)hash(seed+k*3),run=(t-from)/per+(float)hash(seed+k*5),cyc=run-(float)Math.floor(run);int n=(int)Math.floor(run);
            double az=(k+hash(seed+k*7+n*11)*.6)*Math.PI*2/10,rad=(.55+.35*hash(seed+k*13+n*17))*sc;
            Vec3d o=c.add(Math.cos(az)*rad,(-1+2.2*cyc)*sc,Math.sin(az)*rad);
            m.stretch(o,o.add(0,(.4+.4*hash(seed+k*19+n*23))*sc,0),.025*sc,Shape.STREAK_B,light(PINK,.55f*a*(float)Math.sin(Math.PI*cyc),1.3f).seed(seed+k*29));
        }
        m.sprite(c.add(0,.4*sc,0),.9*sc,0,Shape.GLOW,light(PINK,.18f*a,1.0f));
        // a ring of it along the ground as the glare comes on
        float age=t-DiamondBeatdown.GLARE;
        if(age>=0&&age<.7f){
            float life=age/.7f;double R=(.4+2.6*Ease.out(life,0,1))/RING_SOFT_FRONT;
            Vec3d g=new Vec3d(s.body.at().x,s.b.from.y+.05,s.body.at().z);
            m.plane(g,new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_SOFT,light(PINK,.4f*a*(1-life),1.0f).seed(seed+31));
        }
    }
    /** The rush: its fists' smears (the body's, inked), a faint cone of air ahead of it. Their bursts are on whom they land ({@link #blows}). */
    static void rush(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t,u=t-DiamondBeatdown.BARRAGE_FROM,end=DiamondBeatdown.DRAW-DiamondBeatdown.BARRAGE_FROM;
        if(s.body==null||u<0)return;
        float arms=DiamondBeatdown.armSize(b,t),half=DiamondRush.HALF;double sc=s.body.scale(),sz=DiamondRushFx.SIZE*arms*sc;
        int now=(int)Math.floor(u/half),seed=b.seed;
        for(int k=Math.max(0,now-2);k<=now;k++){
            float begins=k*half,impact=DiamondRushHits.impact(k,seed),lands=begins+impact*half;if(begins>=end)break;
            float[] from=DiamondRush.grown(k==0?DiamondBeatdown.GUARD:DiamondBeatdown.fistStance(b,k-1),k&1,arms);
            float[] stop=DiamondRush.grown(DiamondBeatdown.fistStance(b,k),k&1,arms*(1+DiamondRush.STRETCH));
            Vec3d f0=on(from,s.body),f1=on(stop,s.body),along=f1.subtract(f0);
            if(along.lengthSquared()<1e-4)continue;
            float struck=Math.min(u,Math.min(lands,end)),strike=(struck-begins)/half;
            float landed=lands<=end?u-lands:u-end;
            float a=Ease.smooth(strike/impact,.05f,.3f),wear=Ease.smooth(landed,-.01f,.07f);
            if(a<=0||wear>=1)continue;
            Vec3d head=f0.lerp(f1,DiamondRushHits.out(strike,impact)),tail=f0.add(along.multiply(.12));
            if(head.subtract(tail).lengthSquared()<1e-4)continue;
            int sd=seed+k*7;
            // (2.178.0) none right at the lens (the lunge's eye is just behind the one struck's face)
            a*=lens(m,head);if(a<=.003f)continue;
            m.stretch(tail,head,.24*sz,Shape.SMEAR,ink(PINK,.42f*a).worn(wear,.25f).seed(sd));
            m.stretch(tail,head,.24*sz,Shape.SMEAR,light(PINK,.75f*a,1.15f).worn(wear,.25f).seed(sd));
        }
        float on=DiamondBeatdown.barrage(t);
        if(on>0){
            Vec3d w=b.f,c=DiamondRushFx.front(s.body,arms);
            float flicker=.78f+.22f*(float)Math.sin(t*Math.PI/half);
            FxMeshes.cone(m,c.subtract(w.multiply(.15*sc)),w,1.8*sc,.16*sc,.62*sc,t*7f,.18f*on*flicker*lens(m,c.add(w.multiply(.9*sc))),Paint.flow(PINK,1,1.0f).seed(seed+91),12,24);
        }
    }
    /**
     * A rush fist landed on them, on them now: where, how long ago (seconds), which, how hard; (2.178.0) whether it is one
     * of the cutscene's own rush's (DiamondBarrage: its camera's third and fourth shots), and the way it went.
     */
    record Hit(Vec3d at,float age,int k,boolean heavy,int seed,boolean own,Vec3d way){}
    /** The rush's fists that landed on them within {@code within} seconds of now (as this client sees them: the cutscene's own on its camera). */
    static List<Hit> hits(Shown s,float within){
        var out=new ArrayList<Hit>();var b=s.b;float t=s.t;
        if(DiamondBeatdown.standHidden(b.user)&&DiamondBeatdown.barraged(b,t)){
            Body v=DiamondBeatdown.victim(b,t);
            for(var w:DiamondBarrage.blows(b,t,40)){
                if(w.k()>=DiamondBarrage.COUNT)continue;
                float age=t-w.at();if(age>=within)break;if(age<0)continue;
                out.add(new Hit(DiamondBarrage.hit(b,v,w.k()),age,w.k(),w.heavy(),w.seed(),true,w.way()));
            }
            return out;
        }
        int n=DiamondBeatdown.fists(b,t);if(n<=0)return out;
        Body v=DiamondBeatdown.victim(b,t);
        for(int k=n-1;k>=0;k--){
            float at=DiamondBeatdown.fistAt(b,k),age=t-at;if(age>=within)break;if(age<0)continue;
            out.add(new Hit(hitOn(b,v,k),age,k,DiamondRushHits.heavy(k,b.seed),b.seed+k*131,false,b.f));
        }
        return out;
    }
    /** Each fist's burst on them as it lands (a heavy one's bigger, with a ring of pressure and speed lines), light sprayed out of their back, sparks. */
    static void blows(FxTex.Mesh m,Shown s){
        Vec3d go=s.b.f,side=s.b.r,upv=up(go,side);
        for(var h:hits(s,DiamondRushFx.SPARKS)){
            if(h.own){own(m,s,h);continue;}
            float life=h.age/BLOW,a=Ease.smooth(h.age,0,.015f)*(float)Math.pow(1-Math.min(1,life),.8)*near(m,h.at);
            double size=BLOW_SIZE*(.85+.3*hash(h.seed+5))*(h.heavy?HEAVY_SIZE:1),half=size/.81*1.05;
            double turn=hash(h.seed)*Math.PI*2;
            if(life<1&&a>0){
                float kick=a*(1-life)*(1-life);
                m.sprite(h.at,half,turn,Book.BURST,life,ink(PINK,.6f*a).seed(h.seed));
                m.sprite(h.at,half,turn,Book.BURST,life,light(PINK,.88f*a,1.15f).seed(h.seed));
                m.sprite(h.at,size*.75,turn*.3,Shape.FLARE,light(PINK,kick,1.55f).seed(h.seed+1));
                double R=(.18+.75*Ease.out(life,0,1))/RING_B_FRONT;
                m.plane(h.at.subtract(go.multiply(.1)),side.multiply(R),upv.multiply(R),Shape.RING_B,light(PINK,.55f*a*(1-life),1.05f).worn(Ease.smooth(life,.3f,1),.2f).seed(h.seed+2));
                if(h.heavy){
                    double P=(.3+1.1*Ease.out(life,0,.8f))/RING_SOFT_FRONT;
                    m.plane(h.at.add(go.multiply(.35)),side.multiply(P),upv.multiply(P),Shape.RING_SOFT,light(PINK,.5f*a*(1-life),1.1f).seed(h.seed+9));
                    m.sprite(h.at,size*1.15,turn*.7+.8,Shape.FLARE,light(PINK,.7f*kick,1.7f).seed(h.seed+10));
                    m.sprite(h.at,size*(1.6+1.1*Ease.out(life,0,.5f)),turn,Shape.RING_LINES,light(PINK,.7f*a*(1-life),1.25f).worn(Ease.smooth(life,.25f,.8f),.2f).seed(h.seed+12));
                }
                // light sprayed out of their back, along the blow
                float sp=a*(1-Ease.smooth(life,.3f,1));int rays=h.heavy?12:7;double far=h.heavy?1.5:1;
                if(sp>0)for(int k=0;k<rays;k++){
                    double ang=hash(h.seed+k*5+3)*Math.PI*2,spread=.15+.4*hash(h.seed+k*7);
                    Vec3d d=go.add(side.multiply(Math.cos(ang)*spread)).add(upv.multiply(Math.sin(ang)*spread)).normalize();
                    double len=(.4+.8*hash(h.seed+k*11))*far*Ease.out(life,0,.6f);
                    Vec3d q=h.at.add(go.multiply(.5)).add(d.multiply(.15+len*.5));
                    m.stretch(q,q.add(d.multiply(len*.6+.05)),.045,Shape.STREAK,light(PINK,sp,k%4==0?1.5f:1.15f).worn(Ease.smooth(life,.4f,1),.2f).seed(h.seed+k*3));
                }
            }
            // sparks out of it, bouncing on the ground (more for a heavy fist)
            if(!m.light())continue;
            double ground=s.b.rock==null?h.at.y-1.1:Math.min(h.at.y-.3,DiamondBeatdown.base(s.b,s.t).y+.03);
            for(int k=0;k<(h.heavy?8:3);k++){
                int sd=h.seed+k*17;float sl=.35f+.25f*(float)hash(sd+51);if(h.age>=sl)continue;
                double az=(hash(sd+53)-.5)*2.8,el=(hash(sd+57)-.3)*1.5,speed=2.2+3.2*hash(sd+59);
                Vec3d d=go.multiply(Math.cos(el)*Math.cos(az)).add(side.multiply(Math.cos(el)*Math.sin(az))).add(upv.multiply(Math.sin(el))).normalize();
                HeavyPunchFx.spark(m,FxToss.over(h.at.add(go.multiply(.3)),d.multiply(speed),3.0,17,ground,.36,.6),h.age,sl,PINK,Ease.smooth(h.age,0,.01f),sd,.035);
            }
        }
    }
    /** (2.178.0) How long one of the cutscene's own fists' burst lasts (a heavy one's), and how big it is (blocks: small, as many land so close together). */
    static final float OWN_LIFE=.16f,OWN_HEAVY_LIFE=.26f;
    static final double OWN_SIZE=.2,OWN_HEAVY_SIZE=.42;
    /**
     * (2.178.0) The light of the cutscene's own fists in its third and fourth shots (DiamondBarrage). The third shot's are
     * the clip's: no arm, each fist a blast of yellow light in from out of the frame on the stand's side onto their face
     * (white at its heart, brown at its edges, a glow where it lands), gone soon after; the fourth's a pink smear behind
     * each arm as it snaps in, gone as it lands.
     */
    static void trails(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t;boolean side=t<DiamondBeatdown.FRONT;
        var pal=side?FxTex.Palette.RESTORE:PINK;
        for(var arm:DiamondBarrage.seen(b,t,MinecraftClient.getInstance().getTickDelta())){
            if(arm.k()>=DiamondBarrage.COUNT)continue;
            float since=t-DiamondBarrage.lands(b,arm.k());
            // coming in, and a moment after it lands
            float after=side?BLAST_AFTER:TRAIL_AFTER;
            float a=since<0?Ease.smooth(arm.in(),side?.05f:.15f,side?.45f:.6f):1-Ease.smooth(since,0,after);
            if(a<=.003f)continue;
            Vec3d line=arm.fist().subtract(arm.shoulder());double len=line.length();if(len<1e-4)continue;
            Vec3d d=line.multiply(1/len);
            int seed=b.seed+arm.k()*97;
            if(side){
                boolean heavy=DiamondBarrage.heavy(b,arm.k());double k=heavy?1.3:1;
                Vec3d head=arm.fist().add(d.multiply(.04)),tail=arm.shoulder().subtract(d.multiply(.1));
                // drawn out of the frame from where it comes, shortening behind it as it goes
                if(since>0)tail=tail.lerp(head,.55*Ease.smooth(since,0,after));
                a*=lens(m,head);if(a<=.003f)continue;
                m.stretch(tail,head,BLAST*1.12*k,Shape.SMEAR,ink(pal,.28f*a).seed(seed+3));
                m.stretch(tail,head,BLAST*k,Shape.SMEAR,light(pal,.8f*a,1.3f).seed(seed));
                m.stretch(tail.lerp(head,.2),head,BLAST*.62*k,Shape.SMEAR_B,light(pal,.6f*a,1.7f).seed(seed+2));
                m.stretch(tail.lerp(head,.45),head,BLAST*.24*k,Shape.STREAK,light(pal,.85f*a,2.1f).seed(seed+1));
                float land=since<0?Ease.smooth(arm.in(),.6f,1):1-Ease.smooth(since,0,after);
                if(land>.003f)m.sprite(head.subtract(d.multiply(.05)),BLAST*.85*k,hash(seed+4)*Math.PI*2,Shape.GLOW,light(pal,.75f*land*a,1.9f).seed(seed+4));
                continue;
            }
            double long_=.5*len*(since<0?1:1-.6*Ease.smooth(since,0,TRAIL_AFTER));
            Vec3d head=arm.fist().subtract(d.multiply(.06)),tail=head.subtract(d.multiply(long_));
            a*=lens(m,tail);if(a<=.003f)continue;
            double w=.28;
            m.stretch(tail,head,w,Shape.SMEAR,light(pal,.5f*a,1.2f).seed(seed));
            m.stretch(tail.lerp(head,.4),head,w*.45,Shape.STREAK,light(pal,.8f*a,1.6f).seed(seed+1));
        }
    }
    /** How long a fist's trail lasts after it lands in the fourth shot, and a fist's blast in the third (seconds). */
    static final float TRAIL_AFTER=.06f,BLAST_AFTER=.11f;
    /** How wide (half, blocks) the third shot's blasts of light are. */
    static final double BLAST=.3;
    /**
     * (2.178.0) One of the cutscene's own fists landing on them (DiamondBarrage), as its camera sees it close: a small burst
     * just out of them toward the lens (inked), a white star snapping out and gone, a ring square to the fist's way, light
     * thrown out past them along it; a heavy one's bigger, with a ring of speed lines and crackles of pink lightning out of
     * it. Only what is right at the lens fades.
     */
    static void own(FxTex.Mesh m,Shown s,Hit h){
        float life=h.age/(h.heavy?OWN_HEAVY_LIFE:OWN_LIFE);
        Vec3d cam=m.camera(),to=cam.subtract(h.at);double dist=to.length();if(dist<1e-4)return;
        Vec3d at=h.at.add(to.multiply(Math.min(.14,dist*.2)/dist));
        float shown=Ease.smooth((float)dist,.3f,.7f);
        float a=Ease.smooth(h.age,0,.012f)*(float)Math.pow(1-Math.min(1,life),.7)*shown;
        Vec3d go=h.way,sd=go.crossProduct(new Vec3d(0,1,0));if(sd.lengthSquared()<1e-6)sd=s.b.r;sd=sd.normalize();Vec3d upv=sd.crossProduct(go).normalize();
        double size=(h.heavy?OWN_HEAVY_SIZE:OWN_SIZE)*(.85+.3*hash(h.seed+5)),half=size/.81*1.05,turn=hash(h.seed)*Math.PI*2;
        if(life<1&&a>0){
            float kick=a*(1-life)*(1-life);
            m.sprite(at,half,turn,Book.BURST,life,ink(PINK,.55f*a).seed(h.seed));
            m.sprite(at,half,turn,Book.BURST,life,light(PINK,.9f*a,1.2f).seed(h.seed));
            m.sprite(at,size*.9,turn*.3,Shape.FLARE,light(PINK,kick,1.7f).seed(h.seed+1));
            double R=(.08+.42*Ease.out(life,0,1))*(h.heavy?1.5:1)/RING_B_FRONT;
            m.plane(h.at.subtract(go.multiply(.08)),sd.multiply(R),upv.multiply(R),Shape.RING_B,light(PINK,.5f*a*(1-life),1.1f).worn(Ease.smooth(life,.3f,1),.2f).seed(h.seed+2));
            if(h.heavy){
                m.sprite(at,size*(1.4+.9*Ease.out(life,0,.5f)),turn,Shape.RING_LINES,light(PINK,.65f*a*(1-life),1.3f).worn(Ease.smooth(life,.25f,.8f),.2f).seed(h.seed+12));
                m.sprite(at,size*1.2,turn*.7+.8,Shape.FLARE,light(PINK,.75f*kick,1.8f).seed(h.seed+10));
            }
            // light thrown out past them along its way
            float sp=a*(1-Ease.smooth(life,.3f,1));int rays=h.heavy?9:4;
            if(sp>0)for(int k=0;k<rays;k++){
                double ang=hash(h.seed+k*5+3)*Math.PI*2,spread=.2+.5*hash(h.seed+k*7);
                Vec3d d=go.add(sd.multiply(Math.cos(ang)*spread)).add(upv.multiply(Math.sin(ang)*spread)).normalize();
                double len=(.3+.6*hash(h.seed+k*11))*(h.heavy?1.4:1)*Ease.out(life,0,.6f);
                Vec3d q=h.at.add(go.multiply(.3)).add(d.multiply(.1+len*.5));
                m.stretch(q,q.add(d.multiply(len*.6+.05)),.035,Shape.STREAK,light(PINK,sp,k%3==0?1.6f:1.2f).worn(Ease.smooth(life,.4f,1),.2f).seed(h.seed+k*3));
            }
        }
        // a heavy one's crackles of pink lightning out of it (a new shape every 1/30 s), gone in a moment
        if(h.heavy&&h.age<.12f){
            float c=(1-h.age/.12f)*shown;int flick=(int)Math.floor(h.age*30);
            for(int k=0;k<4;k++){
                double az=hash(h.seed*7+k*13+flick*31)*Math.PI*2;
                Vec3d d=sd.multiply(Math.cos(az)).add(upv.multiply(Math.sin(az))).add(go.multiply(-.2)).normalize();
                crackle(m,at,d,.35+.35*hash(h.seed+k*17+flick),h.seed*3+k*11+flick*7,.85f*c);
            }
        }
    }
    /** A crackle of pink lightning from {@code p} out along {@code d}, {@code len} blocks: a jagged line of light, white at its heart. */
    static void crackle(FxTex.Mesh m,Vec3d p,Vec3d d,double len,int seed,float a){
        if(a<=.01f)return;
        Vec3d sd=d.crossProduct(new Vec3d(0,1,0));if(sd.lengthSquared()<1e-6)sd=new Vec3d(1,0,0);sd=sd.normalize();Vec3d upv=sd.crossProduct(d).normalize();
        Vec3d prev=p;int n=5;
        for(int i=1;i<=n;i++){
            double u=i/(double)n;
            Vec3d q=p.add(d.multiply(len*u));
            if(i<n)q=q.add(sd.multiply((hash(seed+i*7)-.5)*len*.32)).add(upv.multiply((hash(seed+i*11)-.5)*len*.32));
            m.stretch(prev,q,.03,Shape.STREAK,light(PINK,a,1.75f).seed(seed+i));
            prev=q;
        }
    }
    /** Loading its last blow: light gathered in its drawn-back fist (a swirl, motes, rings closing on it), stronger and stronger. */
    static void load(FxTex.Mesh m,Shown s){
        float t=s.t,WIND=DiamondBeatdown.DRAW,FINAL=DiamondBeatdown.FINAL;
        float a=Ease.smooth(t,WIND+.05f,WIND+.3f)*(1-Ease.smooth(t,FINAL-.01f,FINAL+.03f));if(a<=.002f)return;
        Vec3d p=fistOn(s,t);if(p==null)return;
        double sc=s.body.scale();int seed=s.seed()+501;
        float build=Ease.smooth(t,WIND,FINAL-DiamondBeatdown.STRIKE),pulse=.5f+.5f*(float)Math.sin(t*(30+40*build));
        m.sprite(p,(.5+.45*build+.05*pulse)*sc,-t*1.8,Book.SWIRL,(t-WIND)*2.6f,light(PINK,.78f*a,1.15f+.45f*build).seed(seed+61));
        m.sprite(p,(.4+.3*build+.06*pulse)*sc,0,Shape.GLOW,light(PINK,.4f*a,1.05f));
        m.sprite(p,(.28+.34*build+.06*pulse)*sc,t*1.6,Shape.FLARE,light(PINK,.9f*a,1.55f).seed(seed));
        motes(m,p,t,WIND,FINAL,a,sc,seed,PINK,2.2);
        Vec3d w=s.b.f,side=s.b.r,upv=up(w,side);
        for(int k=0;k<3;k++){
            float at=WIND+.08f+.13f*k,end=at+.22f;if(t<at||t>=end)continue;
            float u=Ease.in(t,at,end);double R=(.12+.7*(1-u))*sc/RING_B_FRONT;
            m.plane(p,side.multiply(R),upv.multiply(R),Shape.RING_B,light(PINK,a*.5f*Ease.smooth(t,at,at+.05f)*(.35f+.65f*u),.95f).seed(seed+k*7));
        }
    }
    /** Its last blow: a smear after the fist as it comes down, a big burst where it lands, rings of shock and speed lines out along the ground, sparks thrown out of the crater. */
    static void last(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t,FINAL=DiamondBeatdown.FINAL,from=FINAL-DiamondBeatdown.STRIKE;
        double sc=s.body==null?1:s.body.scale();int seed=s.seed()+601;
        Vec3d end=finalAt(s);if(end==null)return;
        // the smear: from where it was drawn back to where it lands, worn away from its tail once it has (2.177.0: not while
        // the stand is not drawn on its cutscene's camera: its arms come in from the edges there)
        if(t>=from&&t<FINAL+.2f&&!DiamondBeatdown.standHidden(b.user)){
            Vec3d start=fistAt(b,from,sc),head=fistAt(b,Math.min(t,FINAL),sc);
            if(start!=null&&head!=null&&head.subtract(start).lengthSquared()>1e-4){
                float a=Ease.smooth(t,from,from+.03f),wear=Ease.smooth(t,FINAL-.005f,FINAL+.18f);
                Vec3d along=head.subtract(start),dir=along.normalize(),tail=start.add(along.multiply(.06)),tip=head.add(dir.multiply(.15));
                m.stretch(tail,tip,.42*sc,Shape.SMEAR,ink(PINK,.5f*a).worn(wear,.25f).seed(seed+3));
                m.stretch(tail,tip,.42*sc,Shape.SMEAR,light(PINK,.9f*a,1.3f).worn(wear,.25f).seed(seed+3));
            }
        }
        float age=t-FINAL;if(age<-.01f||age>=FINAL_BURST+.6f)return;
        float a0=Math.max(0,age),life=Math.min(1,a0/FINAL_BURST),la=Ease.smooth(age,-.006f,.012f),kick=la*(1-life)*(1-life);
        Vec3d blow=end.subtract(fistAt(b,from,sc)==null?end.add(0,.5,0):fistAt(b,from,sc));
        Vec3d go=blow.lengthSquared()<1e-6?new Vec3d(0,-1,0):blow.normalize(),side=right(b.f),upv=up(go,side);
        float shown=near(m,end);
        if(life<1){
            double turn=hash(seed)*Math.PI*2;float la2=la*shown;
            m.sprite(end,FINAL_HALF,turn,Book.BURST,life,ink(PINK,.75f*la2).seed(seed+7));
            m.sprite(end,FINAL_HALF,turn,Book.BURST,life,light(PINK,.95f*la2,1.2f).seed(seed+7));
            m.sprite(end,1.1,turn*.3,Shape.FLARE,light(PINK,kick*shown,1.75f).seed(seed+1));
            m.sprite(end,.62,turn*1.3+.7,Shape.FLARE_B,light(PINK,kick*shown,1.9f).seed(seed+2));
            m.sprite(end,1.6,0,Shape.GLOW,light(PINK,.4f*la2*(1-life),1.05f));
            double R=(.15+1.2*Ease.out(life,0,1))/RING_B_FRONT;
            m.plane(end.add(go.multiply(.1)),side.multiply(R),upv.multiply(R),Shape.RING_B,light(PINK,.6f*la2*(1-life),1.05f).worn(Ease.smooth(life,.4f,1),.2f).seed(seed+4));
        }
        // out along the ground from the crater: a ring of shock, a ring of speed lines, a soft ring of pressure
        Vec3d g=foot(b).add(0,.05,0);
        float lr=Math.min(1,a0/.5f);
        if(lr<1){
            double R=(.4+4.2*Ease.out(lr,0,1))/RING_B_FRONT;
            m.plane(g,new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_B,light(PINK,.65f*la*(1-lr),.95f).worn(Ease.smooth(lr,.35f,1),.2f).seed(seed+6));
            double L=1.2+2.6*Ease.out(lr,0,1);
            m.plane(g.add(0,.02,0),new Vec3d(L,0,0),new Vec3d(0,0,L),Shape.RING_LINES,light(PINK,.55f*la*(1-lr),1.1f).seed(seed+8));
        }
        float ls=Math.min(1,a0/.8f);
        if(ls<1){double P=(.6+3.4*Ease.out(ls,0,1))/RING_SOFT_FRONT;m.plane(g.add(0,.03,0),new Vec3d(P,0,0),new Vec3d(0,0,P),Shape.RING_SOFT,light(PINK,.4f*la*(1-ls),1.0f).seed(seed+10));}
        // sparks thrown up out of the crater, bouncing round it
        if(m.light())for(int k=0;k<22;k++){
            int sd=seed+k*17;float sl=.5f+.4f*(float)hash(sd+51);if(a0>=sl)continue;
            double az=hash(sd+53)*Math.PI*2,el=.35+hash(sd+57)*.9,speed=3+4*hash(sd+59);
            Vec3d d=new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
            HeavyPunchFx.spark(m,FxToss.over(g.add(0,.2,0),d.multiply(speed),2.6,17,g.y,.36,.6),a0,sl,PINK,la,sd,.045);
        }
    }
    /** Dust: round their feet for each heavy fist of the rush, a ring of it out of the crater as the last blow lands, a little as the rock closes (matte, lit by the day). */
    static void dust(FxTex.Mesh m,Shown s){
        var world=MinecraftClient.getInstance().world;if(world==null||!s.scene())return;
        var b=s.b;float t=s.t;
        List<Vec3d> at=new ArrayList<>();List<float[]> cells=new ArrayList<>();
        if(t>=DiamondBeatdown.BARRAGE_FROM&&t<DiamondBeatdown.WIND+1f)
            for(var h:hits(s,1f))if(h.heavy)FxLib.dustRing(new Vec3d(h.at.x,DiamondBeatdown.base(b,t).y,h.at.z),t,t-h.age,.2,.8,4,.32,at,cells,h.seed+71);
        if(t>=DiamondBeatdown.FINAL&&t<DiamondBeatdown.FINAL+1.4f)FxLib.dustRing(foot(b),t,DiamondBeatdown.FINAL,.4,2.4,10,.55,at,cells,b.seed+773);
        if(s.rock()&&t>=DiamondBeatdown.FUSED&&t<DiamondBeatdown.FUSED+1.2f)FxLib.dustRing(foot(b),t,DiamondBeatdown.FUSED,.6,1.4,6,.34,at,cells,b.seed+779);
        puffs(m,at,cells,world);
    }
    /**
     * Its dust puffs: the earth's (the warm greys of DUST, not the heavy punch's lilac mist: it is the broken ground's),
     * lit by the day, faded within a few blocks of the camera (its low shots are at the ground: a puff there would cover
     * the screen).
     */
    static void puffs(FxTex.Mesh m,List<Vec3d> at,List<float[]> cells,net.minecraft.client.world.ClientWorld world){
        if(at.isEmpty())return;
        float day=(float)(.3+.7*Math.max(0,Math.min(1,(world.getSkyBrightness(delta)-.2)/.8)));
        int tint=HeavyPunchFx.grey(day);
        for(int i=0;i<at.size();i++){
            float[] c=cells.get(i);float u=c[3];
            double size=c[0]/(.3+.35*Ease.out(u,0,.5f)),half=size*.82;
            Vec3d p=at.get(i).add(0,half*.3-.15,0);
            float alpha=.7f*Ease.smooth(u,0,.05f)*(1-Ease.smooth(u,.6f,1))*Ease.smooth((float)p.distanceTo(m.camera()),1.6f,3.4f);
            puff(m,p,half,alpha,Math.min(1,u*1.2f),(int)c[4],tint);
        }
    }
    /** A puff of earth's dust {@code half} blocks across each way, {@code u} through its life, on three upright planes turned by its seed (as fire and smoke are drawn). */
    static void puff(FxTex.Mesh m,Vec3d c,double half,float alpha,float u,int seed,int tint){
        if(alpha<=.002f||half<=0)return;
        double yaw=Ease.hash(seed)*Math.PI;Vec3d v=new Vec3d(0,half,0);
        Book book=Math.floorMod(seed,2)==0?Book.SMOKE_A:Book.SMOKE_B;
        Paint paint=Paint.matte(FxTex.Palette.DUST,alpha).tint(tint).heat(1).seed(seed);
        for(int i=0;i<3;i++){double a=yaw+i*Math.PI/3;m.plane(c,new Vec3d(Math.cos(a)*half,0,Math.sin(a)*half),v,book,u,paint);}
    }
    /**
     * The mending, in the restoring light's yellow: in the stand's fist held out over them, glints streaming from it down
     * to them, glints on every piece it catches, a glow over them; as the last piece goes home a flash, rings along the
     * ground, a column of light, glints rising.
     */
    static void mend(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t,MEND=DiamondBeatdown.MEND,FUSED=DiamondBeatdown.FUSED;
        if(!Float.isNaN(s.cutAt())&&s.cutAt()<MEND)return;
        float lit=Ease.smooth(t,MEND-.02f,MEND+.1f)*(1-Ease.smooth(t,FUSED,FUSED+.35f));
        int seed=s.seed()+701;
        Body v=DiamondBeatdown.victim(b,Math.min(t,b.over()));
        Vec3d chest=DiamondBeatdown.chest(b,v);
        Vec3d fist=fistOn(s,t);
        if(lit>.003f&&fist!=null){
            double sc=s.body.scale();float tw=.72f+.28f*(float)Math.sin(t*29+seed);
            m.sprite(fist,.38*sc,0,Shape.GLOW,light(RESTORE,.32f*lit,1.05f));
            m.sprite(fist,.26*sc,t*1.9,Shape.FLARE_B,light(RESTORE,.75f*lit*tw,1.55f).seed(seed+5));
            // glints streaming from the fist down to them
            for(int k=0;k<8;k++){
                float u=(float)(((t-MEND)*1.7+k/8.0)%1.0);if(u<0)u+=1;
                Vec3d q=fist.lerp(chest,u).add(0,Math.sin(Math.PI*u)*.25,0);
                m.sprite(q,.1+.05*Math.sin(Math.PI*u),t*3+k,Shape.FLARE_B,light(RESTORE,.85f*lit*(float)Math.sin(Math.PI*u)*near(m,q),1.6f).seed(seed+k*7));
            }
        }
        if(lit>.003f){
            m.sprite(chest,.75,0,Shape.GLOW,light(RESTORE,.3f*lit*near(m,chest),1.05f));
            // glints on every piece it has caught
            Vec3d c=foot(b);int rs=s.rockSeed();
            for(int k=0;k<PIECES;k++){
                var p=piece(c,b.f,b.r,rs,k,t,s.rock(),s.cutAt());if(p==null||p.rim()<=.003f)continue;
                float tw=.55f+.45f*(float)Math.sin(t*(21+3*k)+k*2.3);
                double halo=p.size()+.45*Math.min(p.size(),RIM_CHIP);
                m.sprite(p.at(),halo,0,Shape.GLOW,light(RESTORE,.22f*p.rim()*near(m,p.at()),1.05f));
                m.sprite(p.at(),Math.min(p.size()*1.1,.7),t*2+k,Shape.FLARE_B,light(RESTORE,.6f*p.rim()*tw*near(m,p.at()),1.6f).seed(seed+k*13));
            }
        }
        // the last piece home: a flash, rings, a column of light, glints rising (smaller if only the ground is mended)
        float age=t-FUSED;if(age<-.02f||age>=.7f)return;
        float a0=Math.max(0,age),life=a0/.7f,la=Ease.smooth(age,-.015f,.01f),kick=la*(1-life)*(1-life);
        double big=s.rock()?1:.6;
        Vec3d at=foot(b).add(0,s.rock()?.75:.2,0),g=foot(b).add(0,.06,0);
        float shown=near(m,at);
        m.sprite(at,1.15*big,hash(seed)*6,Shape.FLARE,light(RESTORE,kick*shown,1.75f).seed(seed+21));
        m.sprite(at,.62*big,hash(seed+1)*6+.4,Shape.FLARE_B,light(RESTORE,kick*shown,1.9f).seed(seed+22));
        m.sprite(at,1.5*big,0,Shape.GLOW,light(RESTORE,.42f*la*(1-life)*shown,1.1f));
        // (2.178.0) not on its cutscene's own camera once it is close on their hand (the rings sweep across it as a white arc)
        float rings=DiamondBeatdown.cinematic()==b?1-Ease.smooth(t,DiamondBeatdown.ROCK_SHOT-.03f,DiamondBeatdown.ROCK_SHOT):1;
        la*=rings;
        double R=(.4+2.5*big*Ease.out(life,0,.7f))/RING_B_FRONT;
        m.plane(g,new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_B,light(RESTORE,.6f*la*(1-life),.8f).worn(Ease.smooth(life,.35f,1),.2f).seed(seed+23));
        float ll=Math.min(1,life*2.4f);double RL=(.9+1.4*Ease.out(ll,0,1))*big;
        m.plane(g.add(0,.02,0),new Vec3d(RL,0,0),new Vec3d(0,0,RL),Shape.RING_LINES,light(RESTORE,.5f*la*(1-ll),.85f).seed(seed+24));
        float cl=Math.min(1,a0/.35f);
        if(cl<1)m.stretch(g,g.add(0,(.5+2.4*Ease.out(cl,0,1))*big,0),.26*(1-cl*.6)*big,Shape.STREAK,light(RESTORE,.85f*la*(1-cl)*(1-cl),1.3f).seed(seed+25));
        for(int k=0;k<16;k++){
            float born=.015f*k,u=(age-born)/(.45f+.2f*(float)hash(seed+k*3));if(u<0||u>=1)continue;
            double az=hash(seed+k*5)*Math.PI*2,r=.3+.8*hash(seed+k*7);
            Vec3d q=g.add(Math.cos(az)*r,.1+1.9*Ease.out(u,0,1),Math.sin(az)*r);
            m.sprite(q,.1+.05*(1-u),u*3+k,Shape.FLARE_B,light(RESTORE,(1-u)*(1-u)*la*near(m,q),1.6f).seed(seed+k*11));
        }
    }
    /**
     * (2.178.0) The restoring light on their hand clawing out of the rock as the last shot opens on it (the clip's: white
     * behind its fingers a moment, then gone): a glow under the palm, their fingers dark against it, fading at once to a
     * faint warmth; glints twinkling about the fingertips through the shot.
     */
    static void handLight(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t,from=DiamondBeatdown.ROCK_SHOT,age=t-from;
        float in=Ease.smooth(age,-.05f,0),out=1-Ease.smooth(t,DiamondBeatdown.END-.35f,DiamondBeatdown.END+.1f);
        float flash=in*(float)Math.exp(-Math.max(0,age)/.09f),warm=in*out*.16f;
        if(flash+warm<=.003f)return;
        Vec3d hand=DiamondBeatdown.hand(b),palm=DiamondBeatdown.palm(b),arm=DiamondBeatdown.arm(b);
        Vec3d across=palm.crossProduct(arm).normalize();
        int seed=s.seed()+907;
        // under the palm (behind it from over it): their fingers dark against it
        Vec3d under=hand.subtract(palm.multiply(.2));
        m.sprite(under,.36+.1*flash,0,Shape.GLOW,light(RESTORE,(.85f*flash+warm)*lens(m,under),1.35f));
        if(flash>.01f)m.sprite(under,.26,hash(seed)*6,Shape.FLARE_B,light(RESTORE,.7f*flash*lens(m,under),1.7f).seed(seed));
        // glints about the fingertips, each now and then
        for(int k=0;k<6;k++){
            double fan=Math.toRadians(-44+17.6*k);
            Vec3d tip=hand.add(arm.multiply(.1*Math.cos(fan))).add(across.multiply(.2*Math.sin(fan))).add(palm.multiply(.03+.05*hash(seed+k)));
            float tw=(float)Math.max(0,Math.sin(t*(7+2.3*k)+k*1.9));
            float a=(.55f*flash+.9f*out*in)*tw*tw*lens(m,tip);if(a<=.003f)continue;
            m.sprite(tip,.045+.03*tw,t*2.2+k,Shape.FLARE_B,light(RESTORE,a,1.65f).seed(seed+k*13));
        }
    }
    /** As a rock crumbles: dust out round its foot (matte). */
    static void crumbleDust(FxTex.Mesh m,Held h){
        if(m.light())return;
        var world=MinecraftClient.getInstance().world;if(world==null)return;
        float freed=h.freed(),age=h.since-freed;if(age<0||age>=1.4f)return;
        List<Vec3d> at=new ArrayList<>();List<float[]> cells=new ArrayList<>();
        FxLib.dustRing(h.r.at,h.since,freed,.5,1.8,8,.46,at,cells,h.r.seed()+809);
        puffs(m,at,cells,world);
    }

    // ───────────────────────────── the solids ─────────────────────────────

    /** The ground's block under {@code c} (its top), and the one under that (null: the same). */
    static BlockState[] blocks(FxSolids s,Vec3d c){
        var top=s.ground(new Vec3d(c.x,c.y-.5,c.z));if(top==null)return null;
        var under=s.ground(new Vec3d(c.x,c.y-1.5,c.z));
        return new BlockState[]{top,under==null?top:under};
    }
    /** The pieces of the ground broken under them, caught by the restoring light and drawn back (into the rock round them, or the ground); every rock whole, crumbling. */
    static void solids(FxSolids s){
        for(var sh:FRAME){
            var b=sh.b;if(!b.scene||sh.t<DiamondBeatdown.FINAL)continue;
            Vec3d c=foot(b);var bl=blocks(s,c);if(bl==null)continue;
            int rs=sh.rockSeed();boolean rock=sh.rock(),told=rock&&told(sh);
            for(int k=0;k<PIECES;k++){
                Piece p;
                if(rock&&k<ROCK_PIECES&&sh.t>=home(rs,k)){
                    // home in the rock: drawn from the rock's own word once it has come (the same places), till then from here
                    if(told)continue;
                    float since=sh.t-DiamondBeatdown.FUSED;
                    p=rockPiece(c,b.f,b.r,rs,k,since,sh.t>b.over()+.5f?untoldFreed(sh):Float.NaN);
                }else p=piece(c,b.f,b.r,rs,k,sh.t,rock,sh.cutAt());
                draw(s,bl,k,p);
            }
        }
        for(var h:HELD){
            var r=h.r;Vec3d c=r.at,f=h.f(),rt=right(f);var bl=blocks(s,c);if(bl==null)continue;
            for(int k=0;k<ROCK_PIECES;k++)draw(s,bl,k,rockPiece(c,f,rt,r.seed(),k,h.since,h.freed()));
        }
    }
    static void draw(FxSolids s,BlockState[] bl,int k,Piece p){
        if(p==null||p.size()<=.01)return;
        // the rock of the ground's top block, a piece in four of the one under it (the ground's insides, mended in with it)
        var state=k<ROCK_PIECES&&k%4==3?bl[1]:bl[0];
        s.chunk(state,p.at(),p.size(),p.yaw(),p.pitch(),p.roll());
        if(p.rim()>.004f)s.rim(p.at(),p.size(),p.yaw(),p.pitch(),p.roll(),RIM,.85f*p.rim(),RIM_TINT,rimSpread(p.size()));
    }
    /** How far a piece's yellow rim stands out of it, of a chip's (Crazy Diamond's R): a big piece's as far as a chip's, a thin outline, not a swollen glow (the first real-game look). */
    static float rimSpread(double size){return (float)Math.min(1,RIM_CHIP/size);}
    /** The size of the chip whose rim's reach every piece's has (blocks). */
    static final double RIM_CHIP=.42;

    // ───────────────────────────── the plain version (no textured effects) ─────────────────────────────

    /** Dark ink under the light (only when the textured effects cannot be drawn): its bursts. */
    static void alpha(EffectMesh m){
        if(FxTex.ready())return;
        for(var s:FRAME)for(var p:plain(s)){float a=(float)p[4];if(a>0)StandPunchFx.burst(m,new Vec3d(p[0],p[1],p[2]),p[3]*1.14,.36,10,s.seed(),INK,INK,.6f*a,.6f*a);}
    }
    /** The light (only when the textured effects cannot be drawn): its bursts, and the restoring light. */
    static void additive(EffectMesh m){
        if(FxTex.ready())return;
        for(var s:FRAME){
            for(var p:plain(s)){float a=(float)p[4];if(a>0){Vec3d at=new Vec3d(p[0],p[1],p[2]);StandPunchFx.burst(m,at,p[3],.36,10,s.seed(),PALE,PINKC,.85f*a,.75f*a);m.softDisc(at,p[3]*.8,DEEP,.3f*a);}}
            if(!s.scene())continue;
            float t=s.t,lit=Ease.smooth(t,DiamondBeatdown.MEND,DiamondBeatdown.MEND+.1f)*(1-Ease.smooth(t,DiamondBeatdown.FUSED,DiamondBeatdown.FUSED+.4f));
            if(lit>.01f)m.softDisc(foot(s.b).add(0,.7,0),.9,GOLD,.5f*lit);
            float age=t-DiamondBeatdown.FUSED;
            if(age>=0&&age<.6f){float k=1-age/.6f;FxLib.ringPlane(m,foot(s.b).add(0,.08,0),new Vec3d(1,0,0),new Vec3d(0,0,1),.4+2.4*Ease.out(age/.6f,0,.7f),.09,GOLD,.75f*k);m.softDisc(foot(s.b).add(0,.6,0),.7,LEMON,.6f*k*k);}
        }
    }
    /** The plain bursts of {@code s} now: {x, y, z, radius, alpha} each (its opening punch, its heavy fists, its last blow). */
    static List<double[]> plain(Shown s){
        var out=new ArrayList<double[]>();var b=s.b;float t=s.t,LANDS=DiamondBeatdown.LANDS;
        float landed=b.scene?LANDS:b.landedAt;
        if(!Float.isNaN(landed)&&(Float.isNaN(b.stopped)||b.stopped>=LANDS)&&t>=landed&&t<landed+.3f){
            Vec3d p=b.scene?DiamondBeatdown.point(b,DiamondBeatdown.victim(b,LANDS,false),-.32,1.25):fistOn(s,LANDS);
            if(p!=null)out.add(new double[]{p.x,p.y,p.z,.6,Math.pow(1-(t-landed)/.3,.7)});
        }
        if(!b.scene)return out;
        for(var h:hits(s,.12f))if(h.heavy)out.add(new double[]{h.at.x,h.at.y,h.at.z,.5,Math.pow(1-h.age/.12,.7)});
        float age=t-DiamondBeatdown.FINAL;
        if(age>=0&&age<.4f){Vec3d p=finalAt(s);if(p!=null)out.add(new double[]{p.x,p.y,p.z,1.1,Math.pow(1-age/.4,.7)});}
        return out;
    }

    // ───────────────────────────── the light it casts ─────────────────────────────

    /**
     * The effect layer: the world lit round its fist as it gathers, at each blow (the rush flickering on whom it strikes),
     * hard at its last blow (and its impact frame: the cutscene's two, less for those near); the crater, hot pink, cooling,
     * yellow as the restoring light comes over it and closing as the ground is mended; the restoring light round the stand's
     * fist and the pieces, and burst out of it as the rock closes.
     */
    static void frame(FxFrame f,Vec3d camera){
        for(var s:FRAME){
            var b=s.b;float t=s.t,LANDS=DiamondBeatdown.LANDS,FINAL=DiamondBeatdown.FINAL;
            if(s.body!=null&&t<LANDS){
                float c=Ease.smooth(t,.05f,DiamondBeatdown.WOUND)*(Float.isNaN(b.stopped)?1:1-Ease.smooth(t,b.stopped,b.stopped+.06f));
                Vec3d p=c>.01f?fistOn(s,t):null;if(p!=null)f.light(p,0xff8ad0,3.2,1.3f*c);
            }
            float landed=b.scene?LANDS:b.landedAt;
            if(!Float.isNaN(landed)&&t>=landed&&t<landed+.4f&&(Float.isNaN(b.stopped)||b.stopped>=LANDS)){
                Vec3d p=b.scene?DiamondBeatdown.point(b,DiamondBeatdown.victim(b,LANDS,false),-.32,1.25):fistOn(s,LANDS);
                if(p!=null)f.light(p,!b.scene&&b.broke?0xb8c8ff:0xffa0dc,7,2.4f*FxLib.kick(t,landed,.12f));
            }
            if(!b.scene)continue;
            // (2.178.0) not on the cutscene's own camera while its background is painted (its two drawn in full light, the
            // painting's own flashes its light: DiamondStage.fistsLight): lit by a blow every .084 s (the fourth shot's forty a
            // second), its stand in the lunge and its arms in the fourth shot were washed out a pale pink-white
            boolean painting=DiamondBeatdown.onCamera()==b&&DiamondBeatdown.painted(b,t);
            if(!painting)for(var h:hits(s,BLOW))f.light(h.at,0xffb6e2,h.heavy?7:5,(h.heavy?2.2f:1.4f)*Ease.smooth(h.age,0,.015f)*(1-h.age/BLOW));
            float load=Ease.smooth(t,DiamondBeatdown.DRAW+.05f,DiamondBeatdown.DRAW+.3f)*(1-Ease.smooth(t,FINAL-.01f,FINAL+.03f));
            // (not on the cutscene's camera from where its own eyes are: its fist is right at the lens, not drawn)
            if(load>.01f&&!DiamondBeatdown.standHidden(b.user)){Vec3d p=fistOn(s,t);if(p!=null)f.light(p,0xff8ad0,4+4*load,1.8f*load);}
            Vec3d end=t>=FINAL-.02f&&t<FINAL+1f?finalAt(s):null;
            if(end!=null)f.light(end,0xffd6ef,12,3.0f*FxLib.kick(t,FINAL,.22f));
            // the last blow's impact frame, in pink: in over two frames as it lands, held three, out over two (2.177.0: not on
            // the cutscene's own camera, whose painted blast is the clip's yellow light growing out of the middle: DiamondStage)
            if(end!=null&&t<FINAL+.15f&&DiamondBeatdown.onCamera()!=b){
                float near=DiamondBeatdown.cinematic()==b?1:(float)Math.max(0,1-end.distanceTo(camera)/24)*.6f;
                float k=Ease.smooth(t,FINAL-.01f,FINAL+.02f)*(1-Ease.smooth(t,FINAL+.085f,FINAL+.125f));
                if(near*k>0)f.impact(near*k,0,DIAMOND_FRAME);
            }
            // the crater: torn open hot, cooling; yellow and hot again as the restoring light comes; closing as the ground is mended
            if(t>=FINAL){
                float MEND=DiamondBeatdown.MEND,FUSED=DiamondBeatdown.FUSED;
                boolean mends=Float.isNaN(s.cutAt())||s.cutAt()>=MEND;
                float heat=Ease.smooth(t,FINAL,FINAL+.03f)*(1-.7f*Ease.smooth(t,FINAL+.05f,MEND));
                if(mends)heat=Math.max(heat,.55f*Ease.smooth(t,MEND,MEND+.15f));
                float alpha=Ease.smooth(t,FINAL,FINAL+.04f)*(mends?1-Ease.smooth(t,FUSED,FUSED+.35f):1-Ease.smooth(t,s.cutAt()+.6f,s.cutAt()+1.6f));
                float tone=mends?Ease.smooth(t,MEND-.02f,MEND+.1f):0;
                if(alpha>.01f)f.decal(foot(b).add(0,.02,0),b.f,1.45,1.2,heat,alpha,b.seed*.37f%97,tone);
                float lit=mends?Ease.smooth(t,MEND,MEND+.1f)*(1-Ease.smooth(t,FUSED,FUSED+.3f)):0;
                if(lit>.01f){
                    f.light(foot(b).add(0,.8,0),0xffd24a,4,1.2f*lit);
                    Vec3d p=fistOn(s,t);if(p!=null)f.light(p,0xffd84a,2.6,.9f*lit);
                }
                if(t>=FUSED-.02f&&t<FUSED+.8f)f.light(foot(b).add(0,.8,0),0xffe070,s.rock()?6.5:4,2.6f*FxLib.kick(t,FUSED,.14f));
            }
        }
    }
}
