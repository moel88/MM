package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.stand.StandBeatdown.Body;
import dev.sangwoo.celestialfall.client.stand.StoneBeatdown.Beat;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The threads of Stone Free's G (2.212.0; StoneBeatdown has what it is and its clock), all the stand's own thread
 * (StoneYarn: the same as its arm runs out as). Drawn once a frame after every Stone Free is put where it stands
 * (StandPresence), so that its threads leave the hand the stand has this frame.
 * <ul>
 * <li>⑧ thrown after them up to the top of their flight: three threads out of the stand's right hand, each on its own
 * arc, catching them at the chest, the waist and the knees; each then whirled round them, wide at first and closing in
 * on them (a whirl drawn tighter and tighter), until they are bound from the chest to the knees, the three taut to the
 * hand, trembling as they are drawn tighter;</li>
 * <li>⑨ yanked down: the threads taut, ringing as they are wrenched; slammed in, the coils spring off them, the threads
 * whip home, and they are sewn to what they hit: three seams across their chest, their waist and their knees into it
 * on both sides, and a cross stitch over each wrist and each ankle, sewn one after another;</li>
 * <li>let go: every stitch gone as they are (quicker if it was cut short; killed, kept a moment).</li>
 * </ul>
 * Where its threads are is a function of the beatdown's clock and where it draws them ({@link #cord}, {@link #coil},
 * {@link #stitch}: StoneBeatdownFx puts its light on the same places).
 */
final class StoneBeatdownRender {
    private StoneBeatdownRender(){}

    /** How many times as thick as the arm's thread its threads are drawn: the three thrown, their coils, the seams, the cross stitches. */
    static final float CORD=3.6f,COILS=2.8f,SEAMS=2.6f,CROSS=2.2f;
    /** How many points a thrown thread, a coil's turn, a seam and a stitch are laid with. */
    static final int ALONG=22,ROUND=22,SEAM=18,STITCH=9;
    /** How many threads it throws after them. */
    static final int THREADS=3;
    /** How many turns each coil makes round them, and how long it takes to whirl them (seconds). */
    static final float TURNS=2.2f,WIND=.42f;
    /** How wide a coil is a moment after it is laid, of how wide it closes to (the whirl), and how long it takes to close (seconds). */
    static final float WHIRL=1.2f,CLOSE=.24f;
    /** Each coil's band (their own height: its top, where its thread meets it, and its foot): the chest and arms, the waist, the knees. */
    static final double[][] BANDS={{1.34,1.02},{1.02,.72},{.72,.36}};
    /** (2.217.0) Their bands as they are yanked into the fence on its cutscene's camera (their shoulders, their waist twice: bundles), and how long they take to draw in (seconds). */
    static final double[][] BUNDLES={{1.4,1.26},{1.0,.88},{.95,.84}};static final float BUNDLE=.05f;

    // ───────────────────────────── when ─────────────────────────────

    /** When thread {@code i} leaves the stand's hand, and when it reaches them (seconds on the beatdown's clock). */
    static float leaves(int i){return StoneBeatdown.CAST-.1f+i*.035f;}
    static float reaches(int i){return StoneBeatdown.SPIRAL+.14f+i*.06f;}
    /** How far thread {@code i} has flown to them (0 at the hand, 1 there): fast off the hand, slowing as it comes. */
    static float flown(int i,float t){
        float u=MathHelper.clamp((t-leaves(i))/(reaches(i)-leaves(i)),0,1);
        return 1-(1-u)*(1-u);
    }
    /** How much of coil {@code i} is wound round them (0 to 1). */
    static float wound(int i,float t){return MathHelper.clamp((t-reaches(i))/WIND,0,1);}
    /** How tight the coils are drawn as they hang there (0 to 1): from when all are wound to the yank. */
    static float tight(float t){return Ease.smooth(t,StoneBeatdown.SPIRAL+.55f,StoneBeatdown.YANK);}
    /** How far the coils have let their arms out (to the torso alone) as they are slammed in, with their arms. */
    static float spread(float t){return Ease.smooth(t,StoneBeatdown.YANK+.1f,StoneBeatdown.SLAM+.06f);}
    /** How far coil {@code i} has sprung off them once they are slammed in (0 to 1). */
    static float sprung(float t){return MathHelper.clamp((t-StoneBeatdown.SLAM)/.16f,0,1);}
    /** How far the thrown threads have whipped home off them (0 to 1). */
    static float home(float t){return StoneBeatdown.smooth((t-StoneBeatdown.SLAM)/.3f);}
    /**
     * The stitches, one after another: the seams across their chest, waist and knees, then the cross over the right
     * wrist and the left (two threads each), then over the right ankle and the left. When stitch {@code j} begins, and
     * how far along it is sewn (0 to 1).
     */
    static final int STITCHES=11;
    static float sewnFrom(int j){return StoneBeatdown.SLAM+.02f+j*.032f;}
    static float sewn(int j,float t){return StoneBeatdown.smooth((t-sewnFrom(j))/.085f);}

    // ───────────────────────────── where ─────────────────────────────

    /** Their body as drawn this frame (where it shows them, or as they really are once it is over: null if it does not show them). */
    static Body body(MinecraftClient mc,Beat b,float delta){
        Entity e=mc.world==null?null:mc.world.getEntityById(b.victim);
        if(e!=null&&b.victimId!=null&&b.victimId.equals(e.getUuid()))return StoneBeatdown.shown(e,delta);
        float t=b.age(delta);
        return t<b.over()?StoneBeatdown.victim(b,t):null;
    }
    /** The way their body faces as drawn this frame (StoneBeatdown.turn: theirs eased back as they are let go). */
    static float facing(MinecraftClient mc,Beat b,Body v,float delta){
        float face=StoneBeatdown.facing(b,Math.min(b.age(delta),StoneBeatdown.END));
        Entity e=mc.world==null?null:mc.world.getEntityById(b.victim);
        if(!(e instanceof LivingEntity l)||v.hold()>=1)return face;
        float yaw=MathHelper.lerpAngleDegrees(delta,l.prevBodyYaw,l.bodyYaw);
        return yaw-MathHelper.wrapDegrees(yaw-face)*v.hold();
    }
    /** Where the stand's right hand is this frame (where it was drawn, or, not drawn, about where it is). */
    static Vec3d hand(Beat b,float t){
        if(b.hand!=null&&StoneBeatdown.frames-b.handFrame<=1)return b.hand;
        return StoneBeatdown.standFeet(b,t,1).add(b.r.multiply(.35)).add(0,1.35,0);
    }
    /**
     * A way in the world in their own body's terms as {@link StoneBeatdown#onBody} draws it (its right, up and front):
     * {@code onBody}'s turns undone, the way they face, their spin, their lean and their roll.
     */
    static double[] local(Body v,float facing,Vec3d d){
        double a=Math.toRadians(180-facing),c=Math.cos(a),s=Math.sin(a);
        double x3=c*d.x-s*d.z,z3=s*d.x+c*d.z,y2=d.y;
        a=Math.toRadians(v.spin());c=Math.cos(a);s=Math.sin(a);
        double x1=c*x3-s*z3,z2=s*x3+c*z3;
        a=Math.toRadians(v.lean());c=Math.cos(a);s=Math.sin(a);
        double y1=c*y2+s*z2,z=-s*y2+c*z2;
        a=Math.toRadians(v.roll());c=Math.cos(a);s=Math.sin(a);
        double x=c*x1+s*y1,y=-s*x1+c*y1;
        return new double[]{x,y,-z};
    }
    /**
     * Where round them coil {@code i} begins (radians, of a coil's own: its right {@code cos}, its front {@code sin}): on
     * the side the stand's hand was as its thread caught them (found from where the beatdown has them both then, so that
     * it stays where it caught them as they turn).
     */
    static float from(Beat b,int i){
        float at=reaches(i);
        Body v=StoneBeatdown.victim(b,at,false);float facing=StoneBeatdown.facing(b,at);
        Vec3d hand=StoneBeatdown.standFeet(b,at,1).add(b.r.multiply(.35)).add(0,1.35,0);
        double y=BANDS[i][0];
        double[] q=local(v,facing,hand.subtract(StoneBeatdown.onBody(v,facing,0,y,0)));
        return (float)Math.atan2(q[2]/deep(y),q[0]/across(y,0));
    }
    /** A coil's half widths at height {@code y} of them (to their right, to their front): round their arms down their sides; round their legs; round their torso alone once their arms are out. */
    static double across(double y,float spread){
        double arms=.53+(.31-.53)*spread,legs=.33;
        return legs+(arms-legs)*StoneBeatdown.smooth((float)((y-.62)/.2));
    }
    static double deep(double y){return .2+.02*StoneBeatdown.smooth((float)((y-.62)/.2));}
    /**
     * Where coil {@code i} runs {@code s} of its length (0 its top, where its thread meets it) at {@code t}: round their
     * body as it is drawn, from the side toward the stand's hand ({@code from}, in their own terms) round and down its band;
     * each part of it wide as it is laid and closing in on them, all of it drawn tighter as they hang; sprung off them
     * once they are slammed in.
     */
    static Vec3d coil(Beat b,int i,float s,float t,Body v,float facing,float from){return coil(b,i,s,t,v,facing,from,false);}
    /**
     * (2.217.0) As {@link #coil}; {@code held}: on its cutscene's camera at the fence (StoneBeatdown.gate), the coils kept
     * wound tight round them, their arms in them (they hang there by them: never sprung off).
     */
    static Vec3d coil(Beat b,int i,float s,float t,Body v,float facing,float from,boolean held){
        // ((2.217.0, the user's notes on the clip's G: "어깨와 허리를 감은 실 다발") held: drawn in to bundles round their
        // shoulders and their waist as they are yanked (before, wound evenly from their knees to their chest: a spring)
        float in=held?StoneBeatdown.smooth((t-StoneBeatdown.YANK)/BUNDLE):0;
        double top=BANDS[i][0]+(BUNDLES[i][0]-BANDS[i][0])*in,foot=BANDS[i][1]+(BUNDLES[i][1]-BANDS[i][1])*in;
        double y=top+(foot-top)*s+.014*Math.sin(s*47+b.seed()*.7+i);
        float laid=reaches(i)+s*WIND;
        double whirl=1+WHIRL*(1-StoneBeatdown.smooth((t-laid)/CLOSE));
        float spring=held?0:StoneBeatdown.smooth(sprung(t));
        double k=whirl*(1-.12*tight(t))*(1+.035*Math.sin(s*37+b.seed()+i*3))*(1+1.4*spring*(.7+.3*Math.sin(s*17+i)));
        double phi=from+2*Math.PI*TURNS*s*(((b.seed()>>4)&1)==0?1:-1);
        double rt=Math.cos(phi)*across(y,held?0:spread(t))*k,fw=Math.sin(phi)*deep(y)*k;
        return StoneBeatdown.onBody(v,facing,rt,y-.35*spring*spring,fw);
    }
    /** How the three threads bow out as they fly to them (around their way: up, and to either side), and how far (of how far they go). */
    static final double[] BOW={-.95,.1,1.05};static final double BOWED=.22;
    /**
     * Where thread {@code i} runs {@code s} of its length (0 the stand's hand, 1 where it meets its coil, {@code to}) at
     * {@code t}: flying out on its arc as far as it has got; then drawn taut, a little slack at first, ringing as it is
     * caught and as it is wrenched to yank them down.
     */
    static Vec3d cord(Beat b,int i,float s,float t,Vec3d hand,Vec3d to){
        Vec3d d=to.subtract(hand);double far=d.length();
        if(far<1e-4)return hand;
        Vec3d dir=d.multiply(1/far);
        Vec3d side=dir.crossProduct(new Vec3d(0,1,0));side=side.lengthSquared()<1e-6?b.r:side.normalize();
        Vec3d up=side.crossProduct(dir);
        float fl=flown(i,t);
        // bowed out on its own side as it flies; straightened as it is caught
        float taut=StoneBeatdown.smooth((t-reaches(i))/.25f);
        double a=BOW[i];
        Vec3d bow=up.multiply(Math.cos(a)).add(side.multiply(Math.sin(a))).multiply(BOWED*far*(1-taut));
        // slack a little once caught, drawn straight as they hang
        double sag=.05*far*taut*(1-tight(t));
        Vec3d mid=hand.add(to).multiply(.5).add(bow).add(0,-sag,0);
        Vec3d p=StoneLassoRender.bezier(hand,mid,to,s*fl);
        // ((2.217.0, the user's notes on the clip's E: "S자 곡선으로") snaking as it flies: an S across its way, every other
        // one the other way about, straightened as it is caught
        double snake=S_CURVE*far*(1-taut)*(i%2==0?1:-1);
        if(snake!=0)p=p.add(side.multiply(snake*Math.sin(2*Math.PI*s*fl)));
        // ringing as it is caught, and as it is wrenched (the yank)
        float caught=t-reaches(i),yank=t-StoneBeatdown.YANK;
        double ring=0;
        if(caught>0)ring+=.09*Math.exp(-caught/.12)*Math.sin(2*Math.PI*11*caught+s*4);
        if(yank>0)ring+=.12*Math.exp(-yank/.1)*Math.sin(2*Math.PI*13*yank+s*5+i);
        if(ring!=0)p=p.add(side.multiply(ring*Math.sin(Math.PI*s)*.6)).add(up.multiply(ring*Math.sin(Math.PI*s)));
        return p;
    }
    /** (2.217.0) How far a thread snakes across its way as it flies (of how far it reaches). */
    static final double S_CURVE=.12;
    /** The face they are sewn to: a point on it, and the way out of it. */
    static Vec3d surface(Beat b){return b.wall()?StoneBeatdown.wallAt(b):b.pin;}
    static Vec3d out(Beat b){return b.wall()?b.normal:new Vec3d(0,1,0);}
    /** The middles of the cross stitches (their right, up off their feet, their front) and the front of the limb under them: the wrists, the ankles. */
    static final double[][] WALL_CROSS={{.86,1.43,-.06,.1},{-.86,1.43,-.06,.1},{.15,.15,.1,.26},{-.15,.15,.1,.26}};
    static final double[][] GROUND_CROSS={{.88,1.5,0,.16},{-.88,1.5,0,.16},{.16,.15,.12,.27},{-.16,.15,.12,.27}};
    /** The seams' heights on them, how wide they are there (half), and how far out their front is there. */
    static final double[][] SEAMS_ON={{1.1,.27,.16},{.8,.27,.16},{.42,.34,.19}};
    /** How far out to their sides a seam goes into what they are sewn to. */
    static final double SEAM_OUT=.66;
    /** How far across a cross stitch reaches each way (half its diagonal's run). */
    static final double CROSS_HALF=.11;
    /**
     * Where stitch {@code j} runs {@code s} of its way (it is sewn from 0 to 1) on their body {@code v}: a seam from out
     * at one side of them, into what they are sewn to, over their front to out at the other side; a cross stitch from one
     * corner over the limb to the other. Where it would pass behind the face they are sewn to it is on it, and its ends
     * are in it.
     */
    static Vec3d stitch(Beat b,int j,float s,Body v,float facing){
        Vec3d o=surface(b),n=out(b);
        Vec3d pivot=StoneBeatdown.onBody(v,facing,0,v.pivot(),0);
        double behind=-(pivot.subtract(o).dotProduct(n));
        double rt,y,fw;
        if(j<3){
            double[] q=SEAMS_ON[j];
            // (one way across, the next back)
            double x=(j%2==0?-1:1)*(-SEAM_OUT+2*SEAM_OUT*s),ax=Math.abs(x);
            y=q[0];rt=x;
            if(ax<=q[1])fw=q[2]+.02*(1-(x/q[1])*(x/q[1]));
            else fw=q[2]+(behind-q[2])*StoneBeatdown.smooth((float)((ax-q[1])/(SEAM_OUT-q[1])));
        }else{
            int c=(j-3)/2;boolean second=((j-3)&1)==1;
            double[] q=(b.wall()?WALL_CROSS:GROUND_CROSS)[c];
            double dx=(2*s-1)*CROSS_HALF,dy=(second?-1:1)*(2*s-1)*CROSS_HALF;
            rt=q[0]+dx;y=q[1]+dy;
            double bow=Math.pow(Math.sin(Math.PI*s),.6);
            fw=behind+(q[3]+.03-behind)*bow;
        }
        Vec3d p=StoneBeatdown.onBody(v,facing,rt,y,fw);
        double d=p.subtract(o).dotProduct(n);
        if(s<=0||s>=1)return p.subtract(n.multiply(d+.01));
        return d<.01?p.subtract(n.multiply(d-.01)):p;
    }

    // ───────────────────────────── drawing ─────────────────────────────

    private static final class Pen implements StoneThreads.Sink {
        VertexConsumer buffer;final Vector3f high=new Vector3f();float pixel,screen;int light,overlay;
        @Override public void quad(float[] c,float u0,float u1,float v0,float v1,float a0,float a1){
            if(!(a0>.02f||a1>.02f))return;
            buffer.vertex(c[0],c[1],c[2],1,1,1,a0,u0,v0,overlay,light,high.x,high.y,high.z);
            buffer.vertex(c[3],c[4],c[5],1,1,1,a0,u0,v1,overlay,light,high.x,high.y,high.z);
            buffer.vertex(c[6],c[7],c[8],1,1,1,a1,u1,v1,overlay,light,high.x,high.y,high.z);
            buffer.vertex(c[9],c[10],c[11],1,1,1,a1,u1,v0,overlay,light,high.x,high.y,high.z);
        }
    }
    private static final Pen PEN=new Pen();
    private static final StoneYarn.Line LINE=new StoneYarn.Line();

    static void render(MinecraftClient mc,WorldRenderContext ctx,boolean hidden){
        if(hidden||mc.world==null||ctx.consumers()==null)return;
        boolean any=false;
        for(var b:StoneBeatdown.all())if(b.scene()&&b.victim>=0){any=true;break;}
        if(!any)return;
        float delta=ctx.tickDelta();var cam=ctx.camera().getPos();
        var pose=ctx.matrixStack().peek().getPositionMatrix();
        var pen=PEN;
        pose.transformDirection(pen.high.set(0,1,0));
        if(pen.high.lengthSquared()>1e-8f)pen.high.normalize();else pen.high.set(0,1,0);
        float m11=com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix().m11();
        pen.screen=mc.getWindow().getFramebufferHeight();
        pen.pixel=m11>.05f&&m11<60&&pen.screen>0?2/(m11*pen.screen):0;
        pen.overlay=OverlayTexture.DEFAULT_UV;
        for(var b:StoneBeatdown.all())if(b.scene()&&b.victim>=0)beat(mc,ctx,b,delta,cam,pose);
    }

    private static int light(MinecraftClient mc,Vec3d at){
        int l=WorldRenderer.getLightmapCoordinates(mc.world,BlockPos.ofFloored(at));
        return LightmapTextureManager.pack(Math.max(StoneFreeRenderer.THREAD_LIGHT,LightmapTextureManager.getBlockLightCoordinates(l)),LightmapTextureManager.getSkyLightCoordinates(l));
    }
    private static void add(Matrix4f pose,Vec3d p,Vec3d cam,float wound,float solid,float thick){
        LINE.add(pose,(float)(p.x-cam.x),(float)(p.y-cam.y),(float)(p.z-cam.z),wound,solid,thick);
    }
    private static void lay(MinecraftClient mc,WorldRenderContext ctx,Vec3d lit,float gauge,float alpha,float turned){
        if(LINE.n<2||alpha<=.003f)return;
        PEN.light=light(mc,lit);
        PEN.buffer=ctx.consumers().getBuffer(StoneFreeRenderer.threadLayer());
        LINE.gauge(gauge);
        StoneYarn.lay(LINE,PEN.high,PEN.pixel,PEN.screen,alpha,turned,PEN);
    }
    /** How strongly its threads show once it is over (they go as they are let go: quicker cut short; killed, kept a moment). */
    static float gone(Beat b,float t){
        float over=b.over();if(t<over)return 1;
        float hold=b.killed&&!b.cut?1f:0,lasts=b.cut?StoneBeatdown.CUT_RELEASE:StoneBeatdown.RELEASE;
        return 1-StoneBeatdown.smooth((t-over-hold)/lasts);
    }

    private static void beat(MinecraftClient mc,WorldRenderContext ctx,Beat b,float delta,Vec3d cam,Matrix4f pose){
        float t=b.age(delta);
        if(t<leaves(0)||b.pin==null)return;
        // cut short before it threw them
        if(b.ended()&&b.cut&&Math.min(b.over(),t)<leaves(0))return;
        float alpha=gone(b,t);if(alpha<=.003f)return;
        Body v=body(mc,b,delta);if(v==null)return;
        if(v.feet().squaredDistanceTo(cam)>128*128)return;
        float facing=facing(mc,b,v,delta);
        Vec3d hand=hand(b,t),chest=StoneBeatdown.onBody(v,facing,0,1.1,0);
        int seed=b.seed();
        // (2.217.0) on its cutscene's camera yanked into the fence (StoneBeatdown.gate): held there by them, the threads
        // taut from the stand's hand through the fence to their coils till it is over, none sewn
        boolean held=StoneBeatdown.gateOn(b,t);
        // the threads thrown after them, and their coils
        if(t<StoneBeatdown.SLAM+.45f||held){
            float spring=held?0:sprung(t),back=held?0:home(t);
            for(int i=0;i<THREADS;i++){
                if(t<leaves(i))continue;
                float from=from(b,i),w=wound(i,t);
                Vec3d to=coil(b,i,0,t,v,facing,from,held);
                // the thread: out to them as far as it has flown; caught, taut to its coil; whipped home off them
                LINE.clear();
                Vec3d end=to.lerp(hand,back*back);
                float fl=flown(i,t);
                for(int k=0;k<=ALONG;k++){
                    float s=k/(float)ALONG;
                    Vec3d q=back>0?StoneLassoRender.bezier(hand,hand.add(end).multiply(.5).add(0,-.25*back*hand.distanceTo(end),0),end,s):cord(b,i,s,t,hand,to);
                    float thick=fl<1?Math.min(1,(1-s)/.06f):back>0?Math.min(1,(1-s)/.12f):1;
                    add(pose,q,cam,0,1,thick);
                }
                lay(mc,ctx,hand.lerp(to,.5),CORD,alpha*(1-back*back),seed*.3f+i*1.7f);
                if(w<=0||spring>=1)continue;
                // its coil: whirled round them from where it caught them, closing in
                LINE.clear();
                int n=Math.max(2,(int)(TURNS*ROUND*w));
                for(int k=0;k<=n;k++){
                    float s=w*k/n;
                    add(pose,coil(b,i,s,t,v,facing,from,held),cam,1,1,w<1?Math.min(1,(w-s)/.05f):1);
                }
                lay(mc,ctx,chest,COILS,alpha*(1-spring)*(1-spring),seed*.71f+i*2.3f);
            }
        }
        // sewn to it
        if(t>=sewnFrom(0)&&!held){
            for(int j=0;j<STITCHES;j++){
                float g=sewn(j,t);if(g<=0)continue;
                int n=j<3?SEAM:STITCH;
                LINE.clear();
                for(int k=0;k<=n;k++){
                    float s=g*k/n;
                    add(pose,stitch(b,j,s,v,facing),cam,1,1,g<1?Math.min(1,(g-s)/.08f):1);
                }
                lay(mc,ctx,chest,j<3?SEAMS:CROSS,alpha,seed*.53f+j*1.3f);
            }
        }
    }
}
