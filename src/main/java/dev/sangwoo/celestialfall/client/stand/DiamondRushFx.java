package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.EffectMesh;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import dev.sangwoo.celestialfall.client.vfx.FxMeshes;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Book;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Paint;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import dev.sangwoo.celestialfall.client.vfx.FxToss;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.on;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.right;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.up;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.way;
import static dev.sangwoo.celestialfall.stand.CrazyDiamondStance.GUARD;
import static dev.sangwoo.celestialfall.stand.CrazyDiamondStance.RUSH_L;
import static dev.sangwoo.celestialfall.stand.CrazyDiamondStance.RUSH_R;

/**
 * The light of Crazy Diamond's rush (2.170.0, user request: "E스킬 러쉬부터 만들어줘"), drawn with the textured effects
 * from the start (a new character's skills are, asked and answered: "새 방식") in the pink of its body (asked and
 * answered: "분홍 (몸 색)"): every piece painted light, ink or matte (FxTex, palette DIAMOND) and moving within itself.
 * Not large (user request, 2.167.0: "너무 큰 이펙트가 아니고 퀄리티가 좋게"), nothing over the whole screen.
 * <p>
 * Every fist the rush throws, the body's and its flying arms', trails a smear of light from where it was drawn back to
 * where it stops dead, wearing away from its tail once it lands; where it lands an impact burst plays as it happens (its
 * spikes shooting out, breaking off and flying on as shards, its heart going out), inked for the body's fists, light only
 * for the arms' afterimages, with a glint, a ring of air square to the punch and a streak shot on ahead. In front of the
 * barrage a cone of air blasts on ahead, its light running out along it (seen at its rims), streaks of air shoot on out of
 * it each on its own beat and rings of pressure run out along it every two fists; a soft glow where the fists land. Whom a
 * blow strikes bursts with light where it lands (a little elsewhere on them each time) with a glint and a ring, and light
 * sprays out of their back; sparks fly out of it, slowed by the air, falling, bouncing on the floor and skidding to rest;
 * now and then a little dust is thrown up round their feet (flipbooks on crossed planes fixed in the world, lit by the
 * day). A blow on a guard bursts blue and throws its sparks aside. The barrage lights the world in front of it,
 * flickering with its fists, and each blow lights whom it strikes. Every effect is a function of the rush's clock.
 * <p>
 * Should the textured effects not be drawable (their shader or tables missing), a plain version is drawn flat on the
 * effect layer instead (its fists' and its blows' bursts, its smears and rings), as Gold Experience's rush is.
 */
final class DiamondRushFx {
    private DiamondRushFx(){}
    static final FxTex.Palette PINK=FxTex.Palette.DIAMOND,GUARD_BLUE=FxTex.Palette.GUARD,MIST=FxTex.Palette.MIST;
    /** A fist's burst plays this long after it lands; a blow's light on whom it struck; its sparks fly at most this long (seconds). */
    static final float FIST=.16f,BLOW=.26f,SPARKS=.7f;
    /** How big the body's fists' light is (blocks at its size 1 and its arms' size 1), and its afterimages' (a share of that). */
    static final float SIZE=.5f,PHANTOM=.6f;
    /** The burst flipbook's half, in a fist's size (its spikes reach .81 of it: as far as Gold Experience's flat bursts' do). */
    static final double BURST=.85;
    /** Where each ring shape's front lies (of its half). */
    static final double RING_B_FRONT=.76,RING_SOFT_FRONT=.66;
    /** Sparks out of each blow, and every how many blows a little dust is thrown up round whom it struck. */
    static final int SPARKS_PER_BLOW=3,SPARKS_PER_HEAVY=8;
    /** Flat colours for the plain version: its ink, deep pink, pink, pale pink, white; a guard's blue. */
    static final int INK=0x2c0624,DEEP=0xd2338f,PINKC=0xff79c8,PALE=0xffd4ee,WHITE=0xffffff,GUARD_FLAT=0x6d84ff,GUARD_PALE=0xd8e0ff;

    record Shown(StandRush.Rush rush,float t,StandPresence.Body body,float yaw,List<DiamondRushHits.Landing> landings){
        int seed(){return rush.seed();}
        /** How much the barrage is on (0 to 1): in once it has come round, out as it ends. */
        float on(){return DiamondRush.on(rush,t);}
        /** How far it has come round to throw its fists (0 to 1; it stays 1 after the barrage, so its last bursts play out). */
        float started(){return Ease.smooth(t,DiamondRush.RISE*.6f,DiamondRush.RISE);}
        float arms(){return DiamondRush.armSize(rush,t);}
        /** (2.170.1) Whether its fist {@code k} landed on someone (its burst is then on them, DiamondRushHits). */
        boolean landedOn(int k){for(var l:landings)if(l.k()==k)return true;return false;}
    }
    private static final List<Shown> FRAME=new ArrayList<>();
    private static float delta;

    /** Gathers this frame's Crazy Diamond rushes (within 96 blocks of the camera); returns whether any show. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        FRAME.clear();delta=tickDelta;
        if(mc.world==null)return false;
        for(var e:StandRush.all().entrySet()){
            var r=e.getValue();if(!r.diamond())continue;
            var user=mc.world.getPlayerByUuid(e.getKey());
            if(user==null||user.getPos().squaredDistanceTo(camera)>96*96)continue;
            float t=r.age(tickDelta);
            // while it is on, and a while after (its last bursts, its sparks and its dust)
            if(t>r.ends()+1.2f)continue;
            FRAME.add(new Shown(r,t,DiamondPresence.body(e.getKey()),r.yaw(tickDelta),DiamondRushHits.landings(r,t,1.05f)));
        }
        return !FRAME.isEmpty();
    }
    static boolean showing(){return !FRAME.isEmpty();}

    // ───────────────────────────── where things are ─────────────────────────────

    /** Where its fists stop at full stretch, between left and right (blocks ahead, to its right and up from its feet at its size 1). */
    static float[] middle(DiamondSkin skin,float arms){
        float s=arms*(1+DiamondRush.STRETCH);float[] a=DiamondRush.grown(skin,RUSH_L,0,s),b=DiamondRush.grown(skin,RUSH_R,1,s);
        return new float[]{(a[0]+b[0])*.5f,(a[1]+b[1])*.5f,(a[2]+b[2])*.5f};
    }
    /** The barrage's front, where the stand stands now: where its fists land. */
    static Vec3d front(DiamondSkin skin,StandPresence.Body b,float arms){return on(middle(skin,arms),b);}
    /** Fist {@code k} (from 0: left and right in turn): where it was drawn back from and where it stops at full stretch, on body {@code b}. */
    static Vec3d[] fist(DiamondSkin skin,StandPresence.Body b,int k,int seed,float arms){
        float[] from=DiamondRush.grown(skin,k==0?GUARD:DiamondRush.fist(k-1,seed),k&1,arms);
        float[] stop=DiamondRush.grown(skin,DiamondRush.fist(k,seed),k&1,arms*(1+DiamondRush.STRETCH));
        return new Vec3d[]{on(from,b),on(stop,b)};
    }

    /**
     * (2.172.0) The palette and flat colours of the rush being drawn: pink, or (a rush begun in the restoration mode,
     * whose blows heal) the restoring light's yellow with no ink round its bursts. Set as each one is drawn ({@link #use}).
     */
    static FxTex.Palette CUR=PINK;static boolean HEALING;
    static void use(Shown s){HEALING=s.rush.heals();CUR=HEALING?FxTex.Palette.RESTORE:PINK;}
    static int ink(){return HEALING?0x2a1f00:INK;}
    static int deep(){return HEALING?0xd9a400:DEEP;}
    static int pinkC(){return HEALING?0xffe04a:PINKC;}
    static int pale(){return HEALING?0xfff6b0:PALE;}
    static Paint light(float alpha,float heat){return Paint.light(CUR,alpha,heat);}
    static Paint ink(float alpha){return Paint.ink(CUR,HEALING?alpha*.25f:alpha);}

    // ───────────────────────────── the textured passes ─────────────────────────────

    /** Everything of this frame's rushes, in either pass (the mesh draws only what is its own). */
    static void tex(FxTex.Mesh m){
        for(var s:FRAME){use(s);
            if(s.body!=null){
                float start=s.started(),on=s.on();
                fists(m,s,s.body,s.t,s.seed(),1,start,true);
                for(int i=0;i<DiamondRush.PHANTOMS.length;i++){
                    float a=DiamondRush.phantomAlpha(s.rush,i,s.t);if(a<.02f)continue;
                    fists(m,s,DiamondRush.phantomBody(s.body,i),s.t-DiamondRush.phantomLag(i),DiamondRush.phantomSeed(s.rush,i),PHANTOM,a*1.6f,false);
                }
                if(on>0)front(m,s,on);
            }
            for(var h:hits(s,BLOW))struck(m,h);
            sparks(m,s);
            // (2.172.0) no dust thrown up by a rush whose blows heal: there is no blow to throw it
            if(!m.light()&&!HEALING)dust(m,s);
        }
    }
    /**
     * A body's fists ({@code u} seconds into its barrage, {@code size} and {@code alpha} of the body's): the one striking
     * now and the two before it. Each trails a smear of light from where it was drawn back to the fist, worn away from
     * its tail once it lands; each that has landed bursts where it stopped (inked for the body, light only for an
     * afterimage), the body's with a glint, a ring of air square to the punch and a streak shot on ahead.
     */
    static void fists(FxTex.Mesh m,Shown s,StandPresence.Body b,float u,int seed,float size,float alpha,boolean body){
        if(u<=0||alpha<=0)return;
        float end=s.rush.ends(),arms=s.arms(),sz=SIZE*size*arms*b.scale(),half=DiamondRush.HALF;
        int now=(int)Math.floor(u/half);
        Vec3d w=way(b.yaw()),r=right(w),upv=up(w,r);
        for(int k=Math.max(0,now-2);k<=now;k++){
            // (2.170.1) it lands as it stops dead, a little before its time is up (DiamondRushHits: snapping out to it)
            float begins=k*half,impact=DiamondRushHits.impact(k,seed),lands=begins+impact*half;if(begins>=end)break;
            Vec3d[] f=fist(s.rush.diamondSkin,b,k,seed,arms);Vec3d from=f[0],stop=f[1],along=stop.subtract(from);
            if(along.lengthSquared()<1e-4)continue;
            // a fist cut off by the rush's end never lands: it stops where it was and wears away
            float struck=Math.min(u,Math.min(lands,end)),strike=(struck-begins)/half;
            float landed=lands<=end?u-lands:u-end;
            float a=alpha*Ease.smooth(strike/impact,.05f,.3f),wear=Ease.smooth(landed,-.01f,.07f);
            if(a>0&&wear<1){
                Vec3d head=from.lerp(stop,DiamondRushHits.out(strike,impact)),tail=from.add(along.multiply(.12));
                if(head.subtract(tail).lengthSquared()>1e-4){
                    double h=(body?.24:.2)*sz;int sd=seed+k*7;
                    if(body)m.stretch(tail,head,h,Shape.SMEAR,ink(.42f*a).worn(wear,.25f).seed(sd));
                    m.stretch(tail,head,h,Shape.SMEAR,light((body?.75f:.55f)*a,body?1.15f:1.05f).worn(wear,.25f).seed(sd));
                }
            }
            if(lands>end||landed<0||landed>=FIST)continue;
            float life=landed/FIST,la=alpha*Ease.smooth(landed,0,.012f);
            double turn=Ease.hash(seed+k*7)*Math.PI*2;int sd=seed+k*13;
            if(!body){
                m.sprite(stop,BURST*sz,turn,Book.BURST,life,light(.6f*la,1.05f).seed(sd));
                continue;
            }
            // (2.170.1) one that landed on someone bursts on them (struck, as it lands: DiamondRushHits); one in the air here
            boolean on=s.landedOn(k);
            if(!on){
                m.sprite(stop,BURST*sz,turn,Book.BURST,life,ink(.7f*la).seed(sd));
                m.sprite(stop,BURST*sz,turn,Book.BURST,life,light(.9f*la,1.15f).seed(sd));
            }
            float kick=la*(1-life)*(1-life);
            if(!on){
                m.sprite(stop,.42*sz,turn*.3,Shape.FLARE,light(.85f*kick,1.55f).seed(sd+1));
                double R=(.06+.55*sz*Ease.out(life,0,1))/RING_B_FRONT;
                m.plane(stop.add(w.multiply(.08)),r.multiply(R),upv.multiply(R),Shape.RING_B,light(.55f*la*(1-life),1.05f).worn(Ease.smooth(life,.4f,1),.2f).seed(sd+2));
            }
            Vec3d q=stop.add(w.multiply(.1+.9*sz*Ease.out(life,0,1)));
            m.stretch(q,q.add(w.multiply(.45*sz)),.04*sz,k%3==0?Shape.STREAK_B:Shape.STREAK,light(.6f*la*(1-life),1.2f).seed(sd+3));
        }
    }
    /**
     * The front of the barrage: a cone of air blasting on ahead, its light running out along it (faint seen down its
     * axis, as from behind its user), streaks of air shooting on out of it each on its own beat (the lines of a rush), a
     * ring of pressure running out along it every two fists, and a soft glow where the fists land.
     */
    static void front(FxTex.Mesh m,Shown s,float on){
        var b=s.body;float sc=b.scale(),t=s.t,arms=s.arms();int seed=s.seed();
        Vec3d w=way(b.yaw()),r=right(w),upv=up(w,r),c=front(s.rush.diamondSkin,b,arms);
        float flicker=.78f+.22f*(float)Math.sin(t*Math.PI/DiamondRush.HALF)*(float)Math.sin(t*23.7+1.3);
        FxMeshes.cone(m,c.subtract(w.multiply(.15*sc)),w,2.2*sc,.16*sc,.72*sc,t*7f,.32f*on*flicker,Paint.flow(CUR,1,1.0f).seed(seed+91),12,24);
        // the glow (kept off the stand's own body: the effect layer draws over bodies)
        m.sprite(c.add(w.multiply(.25*sc)),.45*sc,0,Shape.GLOW,light(.2f*on*flicker,1.0f));
        for(int k=0;k<14;k++){
            float period=.16f+.09f*(float)Ease.hash(k*7+seed),phase=(float)Ease.hash(k*11+seed)*period;
            float u=((t+phase)%period)/period;
            double side=(Ease.hash(k*13+seed)-.5)*1.5*sc,lift=(Ease.hash(k*17+seed)-.45)*1.1*sc,len=(.35+.5*Ease.hash(k*19+seed))*sc;
            Vec3d start=c.add(r.multiply(side)).add(upv.multiply(lift)).add(w.multiply((-.2+2.4*u)*sc));
            float a=on*(float)Math.sin(Math.PI*u)*.65f;
            m.stretch(start,start.add(w.multiply(len)),.03*sc,k%5==0?Shape.STREAK_B:Shape.STREAK,light(a,k%4==0?1.4f:1.1f).seed(seed+k*3));
        }
        for(int k=0;k<2;k++){
            float period=DiamondRush.HALF*2,u=((t+k*period*.5f)%period)/period;
            Vec3d o=c.add(w.multiply((.2+1.9*Ease.out(u,0,1))*sc));double R=(.3+.55*u)*sc/RING_SOFT_FRONT;
            m.plane(o,r.multiply(R),upv.multiply(R),Shape.RING_SOFT,light(.45f*on*(1-u)*Ease.smooth(u,0,.08f),1.0f).seed(seed+k*5+7));
        }
    }

    /**
     * A fist that landed on someone, on them: where on them it landed, how big, how far through it is (seconds and 0 to
     * 1), the way it went, whether a guard took it, where their feet are, which of the rush's fists it is and whether it
     * landed hard.
     */
    record Hit(Vec3d at,double size,float age,float u,Vec3d way,boolean guarded,double feet,int seed,int number,boolean heavy){
        float alpha(){return Ease.smooth(age,0,.015f)*(float)Math.pow(1-Math.min(1,u),.8);}
    }
    /** How big a heavy fist's burst on whom it lands is (of an ordinary one's). */
    static final double HEAVY_SIZE=1.55;
    /**
     * (2.170.1) The fists of this rush that landed on someone within {@code within} seconds of now, on each one they
     * landed on (DiamondRushHits: as each fist is drawn landing, not as the server's blows are heard, which came out of
     * step with them in 2.170.0): where the fist stopped if it is on them, or else on their near side at its height,
     * where they are drawn knocked about.
     */
    static List<Hit> hits(Shown s,float within){
        var out=new ArrayList<Hit>();var world=MinecraftClient.getInstance().world;if(world==null)return out;
        Vec3d go=Vec3d.fromPolar(0,s.yaw());
        for(var l:s.landings){
            float age=s.t-l.at();if(age<0||age>=within)continue;
            Vec3d stop=s.body==null?null:fist(s.rush.diamondSkin,s.body,l.k(),s.seed(),s.arms())[1];
            for(int i=0;i<l.ids().length;i++){
                int seed=l.k()*131+l.ids()[i]*7+s.seed();
                if(!(world.getEntityById(l.ids()[i]) instanceof LivingEntity e))continue;
                Vec3d at=onBody(e,stop,go,delta);
                float u=age/BLOW;
                out.add(new Hit(at,.42*(.85+.3*Ease.hash(seed+5))*(l.heavy()?HEAVY_SIZE:1),age,u,go,l.guarded()[i],e.getLerpedPos(delta).y,seed,l.k(),l.heavy()));
            }
        }
        return out;
    }
    /**
     * Where a fist that stopped at {@code stop} (null: at their chest) lands on {@code e}: on their near side at its
     * height (between their hips and their head), as far to one side as it is (within their width), on their body as it
     * is drawn knocked about (DiamondRushHits.offset).
     */
    static Vec3d onBody(LivingEntity e,Vec3d stop,Vec3d go,float delta){
        Vec3d feet=e.getLerpedPos(delta);var knock=DiamondRushHits.offset(e,delta);if(knock!=null)feet=feet.add(knock);
        double hw=e.getWidth()*.5,h=e.getHeight();
        double y=stop==null?feet.y+h*.62:net.minecraft.util.math.MathHelper.clamp(stop.y,feet.y+h*.35,feet.y+h*.92);
        Vec3d c=new Vec3d(feet.x,y,feet.z),side=right(go);
        double lat=stop==null?0:net.minecraft.util.math.MathHelper.clamp(stop.subtract(c).dotProduct(side),-hw*.8,hw*.8);
        return c.subtract(go.multiply(hw*.85)).add(side.multiply(lat));
    }
    /** A blow's light on whom it struck: a burst played as it happens, a glint, a ring, and light sprayed out of their back (a guard: blue, its sparks thrown aside). */
    static void struck(FxTex.Mesh m,Hit h){
        float a=h.alpha();if(a<=0||h.u()>=1)return;
        Vec3d go=h.way(),side=right(go),upv=up(go,side);
        double turn=Ease.hash(h.seed())*Math.PI*2,half=h.size()/.81*1.05;
        float life=h.u(),kick=a*(1-life)*(1-life);
        if(h.guarded()){
            m.sprite(h.at(),half*.8,turn,Book.BURST,life,Paint.ink(GUARD_BLUE,.6f*a).seed(h.seed()));
            m.sprite(h.at(),half*.8,turn,Book.BURST,life,Paint.light(GUARD_BLUE,.8f*a,1.1f).seed(h.seed()));
            double R=(.2+.6*Ease.out(life,0,1))/RING_B_FRONT;
            m.plane(h.at(),side.multiply(R),upv.multiply(R),Shape.RING_B,Paint.light(GUARD_BLUE,.65f*a*(1-life),1.05f).seed(h.seed()+2));
            for(int k=0;k<6;k++){
                double ang=(Ease.hash(h.seed()+k*5)-.5)*2.6;
                Vec3d d=side.multiply(Math.sin(ang)*(k%2==0?1:-1)).add(upv.multiply(Math.cos(ang)*.6)).subtract(go.multiply(.3)).normalize();
                Vec3d q=h.at().add(d.multiply(.15+.6*Ease.out(life,0,1)));
                m.stretch(q,q.add(d.multiply(.22)),.04,Shape.SPARK,Paint.light(GUARD_BLUE,.85f*a*(1-life),1.5f).seed(h.seed()+k));
            }
            return;
        }
        m.sprite(h.at(),half,turn,Book.BURST,life,ink(.6f*a).seed(h.seed()));
        m.sprite(h.at(),half,turn,Book.BURST,life,light(.88f*a,1.15f).seed(h.seed()));
        m.sprite(h.at(),h.size()*.75,turn*.3,Shape.FLARE,light(kick,1.55f).seed(h.seed()+1));
        m.sprite(h.at(),h.size()*1.5,0,Shape.GLOW,light(.3f*a,1.0f));
        double R=(.18+.75*Ease.out(life,0,1))/RING_B_FRONT;
        m.plane(h.at().add(go.multiply(.1)),side.multiply(R),upv.multiply(R),Shape.RING_B,light(.55f*a*(1-life),1.05f).worn(Ease.smooth(life,.3f,1),.2f).seed(h.seed()+2));
        if(h.heavy()){
            // (2.170.1) a heavy fist: a ring of pressure thrown out round them along it, a second flare, a hard glint
            double P=(.3+1.1*Ease.out(life,0,.8f))/RING_SOFT_FRONT;
            m.plane(h.at().add(go.multiply(.35)),side.multiply(P),upv.multiply(P),Shape.RING_SOFT,light(.5f*a*(1-life),1.1f).seed(h.seed()+9));
            m.sprite(h.at(),h.size()*1.15,turn*.7+.8,Shape.FLARE,light(.7f*kick,1.7f).seed(h.seed()+10));
            m.sprite(h.at(),h.size()*.5,turn*1.3,Shape.FLARE_B,light(kick,1.8f).seed(h.seed()+11));
            // speed lines thrown out round it as it lands, wearing away
            m.sprite(h.at(),h.size()*(1.6+1.1*Ease.out(life,0,.5f)),turn,Shape.RING_LINES,light(.7f*a*(1-life),1.25f).worn(Ease.smooth(life,.25f,.8f),.2f).seed(h.seed()+12));
        }
        // light sprayed out of their back, along the blow (more of it, and longer, for a heavy fist)
        float sp=a*(1-Ease.smooth(life,.3f,1));int rays=h.heavy()?12:7;double far=h.heavy()?1.5:1;
        if(sp>0)for(int k=0;k<rays;k++){
            double ang=Ease.hash(h.seed()+k*5+3)*Math.PI*2,spread=.15+.4*Ease.hash(h.seed()+k*7);
            Vec3d d=go.add(side.multiply(Math.cos(ang)*spread)).add(upv.multiply(Math.sin(ang)*spread)).normalize();
            double len=(.4+.8*Ease.hash(h.seed()+k*11))*far*Ease.out(life,0,.6f);
            Vec3d q=h.at().add(go.multiply(.5)).add(d.multiply(.15+len*.5));
            m.stretch(q,q.add(d.multiply(len*.6+.05)),.045,Shape.STREAK,light(sp,k%4==0?1.5f:1.15f).worn(Ease.smooth(life,.4f,1),.2f).seed(h.seed()+k*3));
        }
    }
    /** Sparks out of each blow on whom it struck (none off a guard): thrown on along the blow and aside, slowed by the air, falling, bouncing on their floor and skidding to rest. */
    static void sparks(FxTex.Mesh m,Shown s){
        if(!m.light())return;
        for(var h:hits(s,SPARKS)){
            if(h.guarded())continue;
            Vec3d go=h.way(),side=right(go),upv=up(go,side);
            for(int k=0;k<(h.heavy()?SPARKS_PER_HEAVY:SPARKS_PER_BLOW);k++){
                int sd=h.seed()+k*17;
                float life=.35f+.25f*(float)Ease.hash(sd+51);if(h.age()>=life)continue;
                double az=(Ease.hash(sd+53)-.5)*2.8,el=(Ease.hash(sd+57)-.3)*1.5,speed=2.2+3.2*Ease.hash(sd+59);
                Vec3d d=go.multiply(Math.cos(el)*Math.cos(az)).add(side.multiply(Math.cos(el)*Math.sin(az))).add(upv.multiply(Math.sin(el))).normalize();
                HeavyPunchFx.spark(m,FxToss.over(h.at().add(go.multiply(.3)),d.multiply(speed),3.0,17,h.feet()+.03,.36,.6),h.age(),life,CUR,Ease.smooth(h.age(),0,.01f),sd,.035);
            }
        }
    }
    /** A little dust thrown up round the feet of whom a heavy fist lands on (2.170.1; till then every sixth blow: as the heavy punch's, flipbooks on three crossed upright planes fixed in the world, lit by the day). */
    static void dust(FxTex.Mesh m,Shown s){
        var world=MinecraftClient.getInstance().world;if(world==null)return;
        List<Vec3d> at=new ArrayList<>();List<float[]> cells=new ArrayList<>();
        for(var h:hits(s,1f)){
            if(!h.heavy()||h.guarded())continue;
            FxLib.dustRing(new Vec3d(h.at().x,h.feet(),h.at().z),s.t,s.t-h.age(),.2,.8,4,.32,at,cells,h.seed()+71);
        }
        if(at.isEmpty())return;
        float day=(float)(.3+.7*Math.max(0,Math.min(1,(world.getSkyBrightness(delta)-.2)/.8)));
        int tint=HeavyPunchFx.grey(day);
        for(int i=0;i<at.size();i++){
            float[] c=cells.get(i);float u=c[3];
            double size=c[0]/(.3+.35*Ease.out(u,0,.5f)),half=size*.82;
            float alpha=.7f*Ease.smooth(u,0,.05f)*(1-Ease.smooth(u,.6f,1));
            HeavyPunchFx.puff(m,at.get(i).add(0,half*.3-.15,0),half,alpha,Math.min(1,u*1.2f),(int)c[4],tint,1);
        }
    }

    // ───────────────────────────── the plain version (no textured effects) ─────────────────────────────

    /** Dark ink under the light (only when the textured effects cannot be drawn): its fists' bursts and its blows'. */
    static void alpha(EffectMesh m){
        if(FRAME.isEmpty()||FxTex.ready())return;
        for(var s:FRAME){use(s);
            plainFists(m,s,true);
            for(var h:hits(s,BLOW)){float a=h.alpha()*(HEALING?.25f:1);if(a>0)StandPunchFx.burst(m,h.at(),h.size()*1.14,.36,9,h.seed(),ink(),ink(),.6f*a,.6f*a);}
        }
    }
    /** The light (only when the textured effects cannot be drawn): its fists' smears and bursts, and its blows' bursts and rings. */
    static void additive(EffectMesh m){
        if(FRAME.isEmpty()||FxTex.ready())return;
        for(var s:FRAME){use(s);
            plainFists(m,s,false);
            for(var h:hits(s,BLOW)){
                float a=h.alpha();if(a<=0)continue;
                Vec3d go=h.way(),side=right(go),upv=up(go,side);
                StandPunchFx.burst(m,h.at(),h.size(),.36,9,h.seed(),h.guarded()?GUARD_PALE:pale(),h.guarded()?GUARD_FLAT:pinkC(),.85f*a,.75f*a);
                m.softDisc(h.at(),h.size()*1.6,deep(),.26f*a);
                FxLib.ringPlane(m,h.at().add(go.multiply(.1)),side,upv,.18+.75*Ease.out(h.u(),0,1),.07,h.guarded()?GUARD_FLAT:pinkC(),.6f*a*(1-h.u()));
            }
        }
    }
    static void plainFists(EffectMesh m,Shown s,boolean ink){
        var b=s.body;if(b==null)return;
        float u=s.t,end=s.rush.ends(),arms=s.arms(),sz=SIZE*arms*b.scale(),half=DiamondRush.HALF,alpha=s.started();
        int now=(int)Math.floor(u/half),seed=s.seed();
        for(int k=Math.max(0,now-2);k<=now;k++){
            float begins=k*half,impact=DiamondRushHits.impact(k,seed),lands=begins+impact*half;if(begins>=end)break;
            Vec3d[] f=fist(s.rush.diamondSkin,b,k,seed,arms);
            if(!ink&&u<lands&&u<=end){
                float strike=(u-begins)/half,a=alpha*s.on()*Ease.smooth(strike/impact,.05f,.3f);
                Vec3d at=f[0].lerp(f[1],DiamondRushHits.out(strike,impact)),tail=f[0].add(f[1].subtract(f[0]).multiply(.15));
                if(a>0&&at.subtract(tail).lengthSquared()>1e-4){m.softTaper(tail,at,.02,.34*sz,deep(),.5f*a);m.needle(tail,at,.06*sz,.85,WHITE,.4f*a);}
            }
            float landed=u-lands;if(lands>end||landed<0||landed>=.1f||s.landedOn(k))continue;
            float v=landed/.1f,a=alpha*(float)Math.pow(1-v,.7);double rad=sz*.62*(.75+.25*Ease.out(v,0,.4f));
            if(ink)StandPunchFx.burst(m,f[1],rad*1.14,.36,8,seed+k*7,ink(),ink(),.6f*a*(HEALING?.25f:1),.6f*a*(HEALING?.25f:1));
            else{StandPunchFx.burst(m,f[1],rad,.36,8,seed+k*7,pale(),pinkC(),.82f*a,.72f*a);m.softDisc(f[1],rad*.3+.02,WHITE,.5f*a*(1-v));}
        }
    }

    // ───────────────────────────── the light it casts ─────────────────────────────

    /** The effect layer: the barrage lights the world in front of it, flickering with its fists, and each blow lights whom it strikes. */
    static void frame(FxFrame f,Vec3d camera){
        for(var s:FRAME){use(s);
            float on=s.on();
            if(s.body!=null&&on>0){
                float flicker=.75f+.25f*(float)Math.sin(s.t*Math.PI/DiamondRush.HALF);
                f.light(front(s.rush.diamondSkin,s.body,s.arms()),HEALING?0xffe27a:0xff9ad6,6,1.35f*on*flicker);
            }
            for(var h:hits(s,BLOW))f.light(h.at(),h.guarded()?0xb8c8ff:HEALING?0xfff0a0:0xffb6e2,h.heavy()?7:5,(h.heavy()?2.2f:1.4f)*h.alpha());
        }
    }
}
