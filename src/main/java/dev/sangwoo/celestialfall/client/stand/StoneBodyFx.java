package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Book;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import dev.sangwoo.celestialfall.client.vfx.FxToss;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.DiamondRushFx.RING_B_FRONT;
import static dev.sangwoo.celestialfall.client.stand.DiamondRushFx.RING_SOFT_FRONT;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.right;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.up;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.way;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.BLUE;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.ink;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.light;

/**
 * The light of Stone Free's Y on its user's body (2.203.0, user request: "퀄리티가 너무 안 좋아 엄청 올려봐"). The thread itself
 * is the body's own and StoneBodyFeature's; this is the light round it, drawn as the strong punch's is ({@link
 * StonePunchFx}: the textured effects, in the pale blue of its thread, every piece a function of the skill's clocks):
 * <ul>
 * <li>as the body comes undone: a flash and a burst at the chest, a ring of light going down the body where it is coming
 * undone just now, a swirl round the waist, a ring out over the ground, threads of light thrown out all round and
 * sparks that fall and bounce;
 * <li>while it is thread: a few glints drifting up round it;
 * <li>as a basic attack goes through it: a burst and a glint out of the side the blow left by, a ring of air square to
 * the blow there and a soft one where it went in, a smear of light shot on through the hole the way the blow went with
 * streaks past it, and sparks out of the far side;
 * <li>as it winds shut: the ring of light coming back up the body, threads of light drawn in to it, a ring closing over
 * the ground, and a glint as it is whole again;
 * <li>as the body is sewn: a glint on each seam's needle, and the seams alight as the stitches are drawn tight;
 * <li>as it heals: a flash and a burst, rings of light rising round the body from the feet to over the head, a ring out over the
 * ground and motes rising;
 * <li>cut short: a small flash and a few sparks where the thread snaps.
 * </ul>
 * The flash, the glints and the sparks face the eye (and one that is of the body itself is drawn a little toward the eye
 * from there, or the body would hide it); the rings, the swirl and the smear lie where they are in the world.
 * The flashes light the world round them a little. Where a body is not drawn (its user's own view from their eyes) none
 * of it is drawn but the light on the world. Should the textured effects not be drawable, there is no light: the thread
 * is all drawn as it is.
 */
final class StoneBodyFx {
    private StoneBodyFx(){}
    /** Seconds: how long the light of its coming undone plays, of a blow going through it, of its winding shut after it starts to, of its healing, and of its thread snapping. */
    static final float UNDO=.9f,PASS=.5f,WIND=StoneBody.REDO+.45f,HEAL=1,SNAP=.4f;
    static final int STREAKS=14,SPARKS=12,PASS_SPARKS=10,GLINTS=6,DRAWN_IN=12,MOTES=16,RINGS=3,SEW_DRAWN=12,SNAPPED=10;
    /** A block of the model in the world (the game draws a player that much smaller than its model), and how far above the feet the model's own origin is (blocks of the model). */
    static final double SCALE=.9375,ORIGIN=1.501;
    private static final float PX=StoneBodyShapes.PX;

    record Shown(UUID id,Vec3d feet,float yaw,boolean drawn,StoneBody.Body body,float t,StoneBody.Sewing sew,float s,int seed){
        /** Where a point of the body's own space (blocks of the model: StoneBodyFeature's) is in the world. */
        Vec3d at(double x,double y,double z){
            double mx=-SCALE*x,my=-SCALE*(y-ORIGIN),mz=SCALE*z,turn=Math.toRadians(180-yaw),c=Math.cos(turn),n=Math.sin(turn);
            return feet.add(mx*c+mz*n,my,-mx*n+mz*c);
        }
        Vec3d chest(){return at(0,6*PX,0);}
    }
    private static final List<Shown> FRAME=new ArrayList<>();
    private static final Set<UUID> IDS=new HashSet<>();
    /** The eye this frame is seen from. */
    private static Vec3d eye=Vec3d.ZERO;
    /**
     * A flash that is of the body (at its chest, on a needle in its cloth) is drawn a little toward the eye from there:
     * at the place itself the body it is on would hide half of it, or all.
     */
    private static Vec3d near(Vec3d p,double by){
        Vec3d v=eye.subtract(p);double far=v.length();
        return far<by+.4?p:p.add(v.multiply(by/far));
    }

    /** Gathers this frame's thread bodies and sewings (within 96 blocks of the camera); returns whether any show. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        FRAME.clear();eye=camera;
        if(mc.world==null)return false;
        IDS.clear();IDS.addAll(StoneBody.bodies().keySet());IDS.addAll(StoneBody.sewings().keySet());
        for(UUID id:IDS){
            var body=StoneBody.of(id);var sew=StoneBody.sewing(id);
            float t=body==null?-1:body.age(tickDelta),s=sew==null?-1:sew.age(tickDelta);
            if(body!=null&&!(t>=0&&(body.on()||t<body.ended()+WIND||lit(body,t))))body=null;
            if(sew!=null&&!(s>=0&&s<over(sew)+HEAL+.1f))sew=null;
            if(body==null&&sew==null)continue;
            var pl=mc.world.getPlayerByUuid(id);
            if(pl==null||pl.isInvisible()||pl.getPos().squaredDistanceTo(camera)>96*96)continue;
            boolean drawn=body!=null&&body.drawn>=StandRush.ticks-1||sew!=null&&sew.seen>=StandRush.ticks-1;
            float yaw=MathHelper.lerpAngleDegrees(tickDelta,pl.prevBodyYaw,pl.bodyYaw);
            FRAME.add(new Shown(id,pl.getLerpedPos(tickDelta),yaw,drawn,body,t,sew,s,body!=null?body.seed():sew.seed()));
        }
        return !FRAME.isEmpty();
    }
    private static boolean lit(StoneBody.Body body,float t){
        for(var h:body.holes())if(t>=h.at&&t<h.at+PASS)return true;
        return false;
    }
    /** A sewing's clock when it was over: healed, cut short, or its second gone by. */
    private static float over(StoneBody.Sewing sew){
        return !Float.isNaN(sew.healedAt)?sew.healedAt:!Float.isNaN(sew.stopped)?sew.stopped:StoneBody.SEW_LENGTH+.25f;
    }
    private static Vec3d flat(double x,double z){return new Vec3d(x,0,z);}
    /** A way out from a point, its own each time: {@code level} how far it may lean up or down (radians), {@code lift} how much more up than down. */
    private static Vec3d out(int seed,double level,double lift){
        double az=Ease.hash(seed)*Math.PI*2,el=(Ease.hash(seed+2)-.5+lift)*level;
        return new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
    }

    // ───────────────────────────── the textured passes ─────────────────────────────

    /** Everything of this frame's thread bodies and sewings, in either pass (the mesh draws only what is its own). */
    static void tex(FxTex.Mesh m){
        for(var s:FRAME){
            if(!s.drawn)continue;
            if(s.body!=null){
                undo(m,s);alive(m,s);
                for(var h:s.body.holes())pass(m,s,h);
                wind(m,s);
            }
            if(s.sew!=null){gathering(m,s);needles(m,s);healed(m,s);snapped(m,s);}
        }
    }

    /** The ring of light round the body where it is coming undone, or winding shut, just now (the shader's own line: stone_free_body.fsh). */
    private static void line(FxTex.Mesh m,Shown s,float undone,float alpha,int seed){
        if(alpha<=.003f)return;
        float z=MathHelper.clamp((undone*(1+StoneBodyShapes.BODY_SWEEP)-.5f)/StoneBodyShapes.BODY_SWEEP,-.04f,1.04f);
        Vec3d c=s.at(0,24*PX*z,0);
        double R=.6/RING_SOFT_FRONT,r=.5/RING_B_FRONT;
        m.plane(c,flat(R,0),flat(0,R),Shape.RING_SOFT,light(alpha,1.25f).seed(seed));
        m.plane(c,flat(r,0),flat(0,r),Shape.RING_B,light(.6f*alpha,1.1f).worn(.35f,.2f).seed(seed+1));
    }

    /** As the body comes undone into thread. */
    static void undo(FxTex.Mesh m,Shown s){
        float t=s.t;if(t<0||t>=UNDO||s.body.late)return;
        int seed=s.seed;Vec3d chest=s.chest();
        float on=Ease.smooth(t,0,.02f),kick=on*(float)Math.pow(Math.max(0,1-t/.32f),2);
        double turn=Ease.hash(seed+3)*Math.PI*2;
        Vec3d front=near(chest,.5);
        if(kick>.003f){
            m.sprite(front,.95,turn,Shape.FLARE,light(.9f*kick,1.5f).seed(seed+1));
            m.sprite(front,1.3,0,Shape.GLOW,light(.4f*kick,1.1f));
        }
        float life=t/.42f;
        if(life<1){
            m.sprite(front,1.05,turn,Book.BURST,life,ink(.5f*on).seed(seed+2));
            m.sprite(front,1.05,turn,Book.BURST,life,light(.8f*on,1.15f).seed(seed+2));
        }
        // out over the ground
        float ground=t/.55f;
        if(ground<1){
            double R=(.3+1.7*Ease.out(ground,0,1))/RING_B_FRONT;
            m.plane(s.feet.add(0,.04,0),flat(R,0),flat(0,R),Shape.RING_B,light(.6f*on*(1-ground),1.05f).worn(Ease.smooth(ground,.45f,1),.2f).seed(seed+4));
        }
        // down the body, where it is coming undone
        line(m,s,s.body.undone(t),.8f*Ease.window(t,0,StoneBody.UNDO+.08f,.04f,.14f),seed+5);
        // round the waist
        float swirl=Ease.window(t,.02f,.7f,.08f,.3f);
        if(swirl>.003f){
            double R=1.25;
            m.plane(s.at(0,11*PX,0),flat(R,0),flat(0,R),Book.SWIRL,t*2.2f,light(.55f*swirl,1.15f).seed(seed+6));
        }
        // threads of light thrown out all round
        for(int k=0;k<STREAKS;k++){
            float born=.1f*(float)Ease.hash(seed+k*3),u=(t-born)/.4f;if(u<0||u>=1)continue;
            Vec3d d=out(seed+k*5,1.4,.1),from=chest.add(0,(Ease.hash(seed+k*11)-.5)*1.0,0);
            double head=.3+2.0*Ease.out(u,0,1),tail=.3+2.0*Ease.out(Math.max(0,u-.22f),0,1);
            float a=(float)Math.sin(Math.PI*Math.min(1,u*1.1+.1));
            m.stretch(from.add(d.multiply(tail)),from.add(d.multiply(head)),.035,k%2==0?Shape.STREAK:Shape.STREAK_B,light(.75f*a,1.3f).seed(seed+k));
        }
        if(!m.light())return;
        for(int k=0;k<SPARKS;k++){
            int sd=seed+k*17;
            float last=.45f+.35f*(float)Ease.hash(sd+51);if(t>=last)continue;
            Vec3d d=out(sd+53,1.6,.25);double speed=2.2+3.2*Ease.hash(sd+59);
            HeavyPunchFx.spark(m,FxToss.over(chest,d.multiply(speed),3.0,15,s.feet.y+.03,.36,.6),t,last,BLUE,Ease.smooth(t,0,.01f),sd,.035);
        }
    }

    /** While it is thread: a few glints drifting up round it. */
    static void alive(FxTex.Mesh m,Shown s){
        if(!m.light())return;
        float t=s.t,a=s.body.undone(t)*Ease.smooth(t,.3f,.7f);if(a<=.01f)return;
        for(int k=0;k<GLINTS;k++){
            float period=1.3f+.5f*(float)Ease.hash(s.seed+k*7),clock=t+(float)Ease.hash(s.seed+k*11)*period;
            int turn=(int)Math.floor(clock/period);float u=clock/period-turn;
            int sd=s.seed+k*13+turn*31;
            double az=Ease.hash(sd)*Math.PI*2+.8*u,rad=.42+.25*Ease.hash(sd+1),high=.25+1.3*Ease.hash(sd+2)+.3*u;
            Vec3d p=s.feet.add(Math.cos(az)*rad,high,Math.sin(az)*rad);
            m.sprite(p,.085,clock*2,Shape.FLARE,light(.7f*a*(float)Math.sin(Math.PI*u),1.45f).seed(sd));
        }
    }

    /** As a basic attack goes through it. */
    static void pass(FxTex.Mesh m,Shown s,StoneBody.Hole h){
        float since=s.t-h.at;if(since<0||since>=PASS)return;
        Vec3d c=hole(s,h),w=way(h.yaw()),r=right(w),upv=up(w,r);
        // (another blow of the same basic attack: smaller, and no sparks)
        double sc=h.again?.6:1;
        float life=since/PASS,la=Ease.smooth(since,0,.012f),kick=la*(1-life)*(1-life);
        int sd=h.seed+29;double turn=Ease.hash(sd)*Math.PI*2;
        Vec3d exit=c.add(w.multiply(.3));
        m.sprite(exit,.55*sc,turn,Book.BURST,life,ink(.55f*la).seed(sd));
        m.sprite(exit,.55*sc,turn,Book.BURST,life,light(.85f*la,1.15f).seed(sd));
        m.sprite(exit,.5*sc,turn*.3,Shape.FLARE,light(.9f*kick,1.55f).seed(sd+1));
        // (and on the side it came in by, so whoever struck sees it go through too)
        Vec3d entry=c.subtract(w.multiply(.3));
        m.sprite(entry,.4*sc,turn+1.3,Book.BURST,life,light(.6f*la,1.15f).seed(sd+6));
        m.sprite(entry,.4*sc,turn*.3+.8,Shape.FLARE,light(.8f*kick,1.55f).seed(sd+7));
        // a ring of air square to the blow on the side it left by, and a soft one where it went in
        double R=(.1+.75*sc*Ease.out(life,0,1))/RING_B_FRONT;
        m.plane(c.add(w.multiply(.12+.45*Ease.out(life,0,1))),r.multiply(R),upv.multiply(R),Shape.RING_B,light(.6f*la*(1-life),1.05f).worn(Ease.smooth(life,.4f,1),.2f).seed(sd+2));
        double R2=(.25+.6*sc*Ease.out(life,0,1))/RING_SOFT_FRONT;
        m.plane(c.subtract(w.multiply(.2)),r.multiply(R2),upv.multiply(R2),Shape.RING_SOFT,light(.4f*la*(1-life),1.1f).seed(sd+3));
        // the blow gone on through the hole: a smear of light out of its far side, streaks past it
        float wear=Ease.smooth(since,.1f,.42f);
        if(wear<1){
            Vec3d head=c.add(w.multiply(.4+2.2*sc*Ease.out(since,0,.2f))),tail=c.subtract(w.multiply(.35));
            m.stretch(tail,head,.17*sc,Shape.SMEAR,ink(.35f*la).worn(wear,.25f).seed(sd+4));
            m.stretch(tail,head,.17*sc,Shape.SMEAR,light(.7f*la,1.2f).worn(wear,.25f).seed(sd+4));
            for(int k=0;k<4;k++){
                double ang=k*Math.PI*.5+Ease.hash(sd+k*13)*.6,rad=(.2+.1*Ease.hash(sd+k*17))*sc;
                Vec3d off=r.multiply(Math.cos(ang)*rad).add(upv.multiply(Math.sin(ang)*rad));
                m.stretch(tail.add(off),head.add(off),.026*sc,k%2==0?Shape.STREAK:Shape.STREAK_B,light(.5f*la,1.25f).worn(wear,.2f).seed(sd+k*5));
            }
        }
        if(!m.light()||h.again)return;
        for(int k=0;k<PASS_SPARKS;k++){
            int q=sd+k*17;
            float last=.3f+.2f*(float)Ease.hash(q+51);if(since>=last)continue;
            double az=(Ease.hash(q+53)-.5)*2.2,el=(Ease.hash(q+57)-.35)*1.5,speed=2.6+3.4*Ease.hash(q+59);
            Vec3d d=w.multiply(Math.cos(el)*Math.cos(az)).add(r.multiply(Math.cos(el)*Math.sin(az))).add(upv.multiply(Math.sin(el))).normalize();
            HeavyPunchFx.spark(m,FxToss.over(exit,d.multiply(speed),3.0,17,s.feet.y+.03,.36,.6),since,last,BLUE,Ease.smooth(since,0,.01f),q,.035);
        }
    }
    /** Where a hole's middle is in the world: where it was drawn, or (not drawn just now) where it lies on a body standing straight. */
    private static Vec3d hole(Shown s,StoneBody.Hole h){
        if(h.seen>=StandRush.ticks-1&&!Float.isNaN(h.rx))return s.at(h.rx,h.ry,h.rz);
        float[] c=new float[2];StoneBodyShapes.centre(h.pass,h.seed,h.height(),c);
        return s.at(c[0]*PX,c[1]*PX,0);
    }

    /** As it winds shut. */
    static void wind(FxTex.Mesh m,Shown s){
        float ended=s.body.ended();if(Float.isNaN(ended))return;
        float e=s.t-ended;if(e<0||e>=WIND)return;
        int seed=s.seed+41;Vec3d chest=s.chest();
        float redo=StoneBody.REDO;
        line(m,s,s.body.undone(s.t),.8f*Ease.window(e,0,redo+.05f,.04f,.12f),seed);
        // closing over the ground
        float ground=e/redo;
        if(ground<1){
            double R=(1.7-1.4*Ease.out(ground,0,1))/RING_B_FRONT;
            m.plane(s.feet.add(0,.04,0),flat(R,0),flat(0,R),Shape.RING_B,light(.5f*Ease.window(e,0,redo,.06f,.15f),1.05f).worn(.3f,.2f).seed(seed+2));
        }
        // threads of light drawn in to it
        for(int k=0;k<DRAWN_IN;k++){
            float born=.25f*(float)Ease.hash(seed+k*3),u=(e-born)/.32f;if(u<0||u>=1)continue;
            Vec3d d=out(seed+k*5,1.4,.1),to=chest.add(0,(Ease.hash(seed+k*11)-.5)*1.0,0);
            double head=.3+1.7*(1-u)*(1-u),tail=head+.3+.25*(1-u);
            m.stretch(to.add(d.multiply(tail)),to.add(d.multiply(head)),.03,k%2==0?Shape.STREAK:Shape.STREAK_B,light(.7f*(float)Math.sin(Math.PI*u),1.3f).seed(seed+k));
        }
        // whole again
        float glint=Ease.window(e,redo-.1f,redo+.32f,.08f,.24f);
        if(glint>.003f){
            Vec3d front=near(chest,.5);
            m.sprite(front,.6,e*2,Shape.FLARE,light(.85f*glint,1.5f).seed(seed+43));
            m.sprite(front,.95,0,Shape.GLOW,light(.3f*glint,1.1f));
        }
    }

    /** While it sews: light turning in to the body and drawn in to it, and as the stitches are drawn tight a ring closing on its waist. */
    static void gathering(FxTex.Mesh m,Shown s){
        var sew=s.sew;float q=s.s;
        if(q<0||!Float.isNaN(sew.stopped))return;
        float on=Ease.window(q,.05f,StoneBody.SEW_LENGTH+.05f,.2f,.12f);if(on<=.003f)return;
        int seed=s.seed+90;Vec3d chest=s.chest(),waist=s.at(0,11*PX,0);
        double R=1.3;
        m.plane(waist,flat(R,0),flat(0,R),Book.SWIRL,q*2.4f,light(.5f*on,1.15f).seed(seed));
        for(int k=0;k<SEW_DRAWN;k++){
            float born=.05f+.72f*(float)Ease.hash(seed+k*3),u=(q-born)/.3f;if(u<0||u>=1)continue;
            Vec3d d=out(seed+k*5,1.4,.1),to=chest.add(0,(Ease.hash(seed+k*11)-.5)*1.0,0);
            double head=.3+1.5*(1-u)*(1-u),tail=head+.3+.25*(1-u);
            m.stretch(to.add(d.multiply(tail)),to.add(d.multiply(head)),.03,k%2==0?Shape.STREAK:Shape.STREAK_B,light(.7f*(float)Math.sin(Math.PI*u),1.3f).seed(seed+k));
        }
        float tight=sew.tight(q);
        if(tight>.003f&&tight<1){
            double r=(1.5-1.05*Ease.out(tight,0,1))/RING_B_FRONT;
            m.plane(waist,flat(r,0),flat(0,r),Shape.RING_B,light(.7f*(float)Math.sin(Math.PI*Math.min(1,tight*1.05)),1.1f).worn(.25f,.2f).seed(seed+40));
        }
    }

    /** As the body is sewn: a glint on each seam's needle, and the seams alight as the stitches are drawn tight. */
    static void needles(FxTex.Mesh m,Shown s){
        var sew=s.sew;float q=s.s;
        if(!m.light()||q<0||sew.seen<StandRush.ticks-1)return;
        float shown=sew.shown(q);if(shown<=.003f)return;
        float going=shown*(1-Ease.smooth(q,StoneBody.STITCHED,StoneBody.STITCHED+.1f))*Ease.smooth(q,0,.05f);
        float glow=sew.tight(q)*shown;
        for(int k=0;k<StoneBodyShapes.SEAMS;k++){
            if(going>.003f){
                Vec3d p=near(s.at(sew.heads[k*3],sew.heads[k*3+1],sew.heads[k*3+2]),.16);
                float flicker=.78f+.22f*(float)Math.sin(q*55+k*2.1);
                m.sprite(p,.33*flicker,q*5+k,Shape.FLARE,light(going,1.65f).seed(s.seed+k));
                m.sprite(p,.4,0,Shape.GLOW,light(.45f*going,1.15f));
            }
            if(glow>.003f){
                Vec3d a=near(s.at(sew.ends[k*6],sew.ends[k*6+1],sew.ends[k*6+2]),.1),b=near(s.at(sew.ends[k*6+3],sew.ends[k*6+4],sew.ends[k*6+5]),.1);
                m.stretch(a,b,.11,Shape.STREAK,light(.85f*glow,1.35f).seed(s.seed+k+9));
            }
        }
    }

    /** As it heals. */
    static void healed(FxTex.Mesh m,Shown s){
        var sew=s.sew;if(Float.isNaN(sew.healedAt))return;
        float q=s.s-sew.healedAt;if(q<0||q>=HEAL)return;
        int seed=s.seed+50;Vec3d chest=s.chest();
        float on=Ease.smooth(q,0,.02f),kick=on*(float)Math.pow(Math.max(0,1-q/.35f),2),stay=Ease.window(q,0,HEAL,.05f,.5f);
        Vec3d front=near(chest,.5);
        double turn=Ease.hash(seed)*Math.PI*2;
        m.sprite(front,1.25,turn,Shape.FLARE,light(.95f*kick,1.55f).seed(seed));
        m.sprite(front,1.5,0,Shape.GLOW,light(.55f*kick+.22f*stay,1.1f));
        float pop=q/.4f;
        if(pop<1)m.sprite(front,.9,turn,Book.BURST,pop,light(.75f*on,1.15f).seed(seed+9));
        // (no column of light up the body: stretched, its bright middle stood on the head as a slit)
        // rings of light rising round the body, from the feet to over the head
        for(int j=0;j<RINGS;j++){
            float u=(q-.07f*j)/.62f;if(u<0||u>=1)continue;
            double R=(.58+.14*Math.sin(Math.PI*u))/RING_SOFT_FRONT;
            m.plane(s.at(0,(24-32*u)*PX,0),flat(R,0),flat(0,R),Shape.RING_SOFT,light(.9f*(float)Math.sin(Math.PI*u),1.25f).seed(seed+1+j));
        }
        // out over the ground
        float ground=q/.6f;
        if(ground<1){
            double R=(.3+1.4*Ease.out(ground,0,1))/RING_B_FRONT;
            m.plane(s.feet.add(0,.04,0),flat(R,0),flat(0,R),Shape.RING_B,light(.55f*on*(1-ground),1.05f).worn(Ease.smooth(ground,.45f,1),.2f).seed(seed+5));
        }
        if(!m.light())return;
        // motes rising round it
        for(int k=0;k<MOTES;k++){
            float born=.3f*(float)Ease.hash(seed+k*3),u=(q-born)/.6f;if(u<0||u>=1)continue;
            double az=Ease.hash(seed+k*5)*Math.PI*2+1.6*u,rad=.35+.3*Ease.hash(seed+k*7),high=.1+1.5*Ease.hash(seed+k*11)+.7*u;
            Vec3d p=s.feet.add(Math.cos(az)*rad,high,Math.sin(az)*rad);
            m.stretch(p,p.add(0,.14+.1*u,0),.028,Shape.SPARK,light(.85f*(float)Math.sin(Math.PI*u),1.35f).seed(seed+k));
        }
    }

    /** Cut short: the thread snaps. */
    static void snapped(FxTex.Mesh m,Shown s){
        var sew=s.sew;if(Float.isNaN(sew.stopped))return;
        float q=s.s-sew.stopped;if(q<0||q>=SNAP)return;
        int seed=s.seed+70;Vec3d chest=s.chest();
        float on=Ease.smooth(q,0,.015f),life=q/SNAP,kick=on*(1-life)*(1-life);
        Vec3d front=near(chest,.5);double turn=Ease.hash(seed)*Math.PI*2;
        m.sprite(front,.85,turn,Shape.FLARE,light(.9f*kick,1.5f).seed(seed));
        m.sprite(front,.75,turn,Book.BURST,life,light(.7f*on,1.15f).seed(seed+1));
        for(int k=0;k<SNAPPED;k++){
            Vec3d d=out(seed+k*5,1.4,.1);float u=life;
            double head=.25+1.7*Ease.out(u,0,1),tail=.25+1.7*Ease.out(Math.max(0,u-.25f),0,1);
            m.stretch(chest.add(d.multiply(tail)),chest.add(d.multiply(head)),.034,k%2==0?Shape.STREAK:Shape.STREAK_B,light(.75f*on*(1-life),1.3f).seed(seed+k));
        }
        if(!m.light())return;
        for(int k=0;k<7;k++){
            int sd=seed+k*17;
            float last=.25f+.15f*(float)Ease.hash(sd+51);if(q>=last)continue;
            HeavyPunchFx.spark(m,FxToss.over(chest,out(sd+53,1.6,.25).multiply(1.8+2.4*Ease.hash(sd+59)),3.0,15,s.feet.y+.03,.36,.6),q,last,BLUE,Ease.smooth(q,0,.01f),sd,.03);
        }
    }

    // ───────────────────────────── the light it casts ─────────────────────────────

    /** The effect layer: its flashes light the world round them a little (its user's own view from their eyes too). */
    static void frame(FxFrame f,Vec3d camera){
        for(var s:FRAME){
            Vec3d chest=s.chest();
            if(s.body!=null){
                float t=s.t;
                if(t<.5f&&!s.body.late)f.light(chest,0x8fd8ff,6,1.8f*Ease.smooth(t,0,.02f)*(float)Math.pow(1-t/.5f,.8));
                for(var h:s.body.holes()){
                    float since=t-h.at;if(since<0||since>=.4f||h.again)continue;
                    f.light(hole(s,h),0xb4e6ff,6,2f*Ease.smooth(since,0,.015f)*(float)Math.pow(1-since/.4f,.8));
                }
                float ended=s.body.ended();
                if(!Float.isNaN(ended)){
                    float glint=Ease.window(t-ended,StoneBody.REDO-.1f,StoneBody.REDO+.32f,.08f,.24f);
                    if(glint>.01f)f.light(chest,0x8fd8ff,4,.9f*glint);
                }
            }
            if(s.sew!=null){
                var sew=s.sew;float q=s.s,shown=sew.shown(q);
                if(shown>.01f&&Float.isNaN(sew.healedAt))f.light(chest,0x8fd8ff,3.5,.5f*shown*Ease.smooth(q,0,.1f));
                if(!Float.isNaN(sew.healedAt)){
                    float h=q-sew.healedAt;
                    if(h>=0&&h<.6f)f.light(chest,0xb4e6ff,6,2f*Ease.smooth(h,0,.02f)*(float)Math.pow(1-h/.6f,.8));
                }
                if(!Float.isNaN(sew.stopped)){
                    float c=q-sew.stopped;
                    if(c>=0&&c<.25f)f.light(chest,0xb4e6ff,4,.9f*(1-c/.25f));
                }
            }
        }
    }
}
