package dev.sangwoo.celestialfall.client.stand;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Stone Free's Y on its user's own body (2.202.0, user request: "그냥 Y를 누르면 몸이 실로 변해 구멍을 만들어 적의 평타를 통과",
 * "Y홀드는 실로 자신의 몸을 꿰매서 30회복", "전부 퀄리티를 높게 만들어주고 특히 실 퀄리티를 높게"). Drawn over their body as it is posed
 * this frame, all of it thread: the same thin pale blue thread their stand's arm runs out as (StoneYarn, StoneThreads'
 * picture and width), laid where StoneBodyShapes says, when StoneBody's clocks say.
 * <ul>
 * <li>The thread body: at four places thread of the body has come off it, wound loose round the limb and waving free at
 * its end; one place for each basic attack that may still go through, each wound back on the body as it is used up (so
 * what is left is read off the body), all of them as it ends.</li>
 * <li>A hole, where a basic attack goes through the torso (the body itself is cut there: StoneBodyHoles): its inside is
 * thread wound ring on ring, thread lies wound round its edge on both faces, the threads the body parted into are drawn
 * aside round it, and a few are thrown out of it the way the blow went. As it shuts they come back straight across it,
 * crossing, and are the body again.</li>
 * <li>The sewing: stitches go in one after another along seams on the torso's front and back, an arm and a leg, the
 * thread still to be sewn standing out of the body ahead of them; they are drawn tight, and sink in once it has healed
 * (cut short, they come out).</li>
 * </ul>
 */
public final class StoneBodyFeature extends FeatureRenderer<AbstractClientPlayerEntity,PlayerEntityModel<AbstractClientPlayerEntity>> {
    /** What was drawn last frame (the capture tools read these): the pieces of thread, the loose threads, the holes and the stitches. */
    public static int piecesDrawn,looseDrawn,holesDrawn,stitchesDrawn,bodiesDrawn;
    private static long countedAt=Long.MIN_VALUE;
    /** The dark inside of a hole, front to middle (the thread's own colour, darker the deeper). */
    private static final float[] INSIDE_EDGE={.15f,.2f,.31f},INSIDE_DEEP={.04f,.06f,.11f};
    /** A seam's parting: the dark of the body's inside. */
    private static final float[] PARTING={.1f,.1f,.16f};
    /** A row of the thread's picture that is solid all along it (its far picture's middle). */
    private static final float OPAQUE=24f/32;
    /** (2.203.0) How many times as thick as the arm's thread each kind is drawn: seen from where the game is played, not only from near. */
    static final float LOOSE_GAUGE=1.6f,CIRCLE_GAUGE=1.5f,RIM_GAUGE=1.5f,THROWN_GAUGE=1.5f,STITCH_GAUGE=1.9f,PARTING_GAUGE=2.4f,END_GAUGE=1.5f,SEW_CIRCLE_GAUGE=1.6f;
    /** (2.203.0) How much wider than their own round the threads round a body being sewn are thrown as it starts. */
    static final float SEW_CIRCLE_WIDE=.55f;
    private static final float[] STILL={0,0,0};

    public StoneBodyFeature(FeatureRendererContext<AbstractClientPlayerEntity,PlayerEntityModel<AbstractClientPlayerEntity>> context){super(context);}

    private final StoneYarn.Line line=new StoneYarn.Line();
    private final float[] at=new float[5],was=new float[4],centre=new float[2];
    private final StoneBodyShapes.Leave leave=new StoneBodyShapes.Leave();

    /** What a frame's thread is drawn with. */
    private static final class Pen implements StoneThreads.Sink {
        /** A piece fainter than this at both its ends is not drawn. */
        static final float SHOWS=.02f;
        VertexConsumer buffer;final Vector3f high=new Vector3f();float pixel,screen,red=1,green=1,blue=1;int light,overlay,pieces;boolean mask;
        @Override public void quad(float[] c,float u0,float u1,float v0,float v1,float a0,float a1){
            // A piece that does not show is not drawn at all. The game's program for this layer drops a fragment by its
            // picture's weight alone, before the corner's own weight is counted, so a piece faded to nothing would still
            // write its depth from edge to edge, and whatever is drawn after it there (the aura's mask of the body)
            // would be kept out by a thread that cannot be seen.
            if(!(a0>SHOWS||a1>SHOWS))return;
            // In the aura's mask the thread is of the body, as solid as the body is there from edge to edge and to the
            // end of each piece that shows at all: the mask is drawn against the scene's depth, where only the nearest
            // thread at a point is left to draw, and where that was faint (a soft edge, a fading end, its near picture
            // just coming in) the body was left out of its own mask: the aura's white light was drawn on the thread.
            if(mask){v0=v1=OPAQUE;a0=a1=1;}
            // (the picture's first row is its lit side: the corners at each end run from that side to the other)
            buffer.vertex(c[0],c[1],c[2],red,green,blue,a0,u0,v0,overlay,light,high.x,high.y,high.z);
            buffer.vertex(c[3],c[4],c[5],red,green,blue,a0,u0,v1,overlay,light,high.x,high.y,high.z);
            buffer.vertex(c[6],c[7],c[8],red,green,blue,a1,u1,v1,overlay,light,high.x,high.y,high.z);
            buffer.vertex(c[9],c[10],c[11],red,green,blue,a1,u1,v0,overlay,light,high.x,high.y,high.z);
            pieces++;
        }
        void tone(float v){red=green=blue=v;}
        void tone(float r,float g,float b){red=r;green=g;blue=b;}
    }
    private final Pen pen=new Pen();

    @Override public void render(MatrixStack matrices,VertexConsumerProvider buffers,int light,AbstractClientPlayerEntity player,float limbAngle,float limbDistance,float tickDelta,float animationProgress,float headYaw,float headPitch){
        if(player.isInvisible())return;
        var body=StoneBody.of(player.getUuid());var sewing=StoneBody.sewing(player.getUuid());
        float t=body==null?-1:body.age(tickDelta),s=sewing==null?-1:sewing.age(tickDelta);
        boolean bodied=body!=null&&body.shows(t),sewn=sewing!=null&&sewing.shown(s)>.003f;
        // (the capture tools' counts are of this frame: a frame in which nothing is drawn counts nothing)
        if(!StandAuraLayer.masking&&StandRush.ticks!=countedAt){countedAt=StandRush.ticks;piecesDrawn=0;looseDrawn=0;holesDrawn=0;stitchesDrawn=0;bodiesDrawn=0;}
        if(!bodied&&!sewn)return;
        var model=getContextModel();
        boolean slim="slim".equals(player.getModel());
        Matrix4f entry=matrices.peek().getPositionMatrix();
        var p=pen;
        // lit from above along all its length (its roundness is drawn on its picture): the world's up, as seen
        entry.transformDirection(p.high.set(0,-1,0));
        if(p.high.lengthSquared()>1e-8f)p.high.normalize();else p.high.set(0,1,0);
        // how wide a pixel is a block from the eye: it is never drawn narrower than it can be seen
        float m11=com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix().m11();
        p.screen=MinecraftClient.getInstance().getWindow().getFramebufferHeight();
        p.pixel=m11>.05f&&m11<60&&p.screen>0?2/(m11*p.screen):0;
        p.light=LightmapTextureManager.pack(Math.max(StoneFreeRenderer.THREAD_LIGHT,LightmapTextureManager.getBlockLightCoordinates(light)),LightmapTextureManager.getSkyLightCoordinates(light));
        p.overlay=OverlayTexture.DEFAULT_UV;p.pieces=0;p.tone(1);p.mask=StandAuraLayer.masking;
        p.buffer=buffers.getBuffer(StoneFreeRenderer.threadLayer());
        int loose=0,holes=0,stitches=0;
        if(bodied){
            body.drawn=StandRush.ticks;
            // the way a moving body leaves its loose ends behind, in the model's own space (px)
            float yaw=MathHelper.lerpAngleDegrees(tickDelta,player.prevBodyYaw,player.bodyYaw);
            var drag=new Vector3f((float)(player.prevX-player.getX()),(float)(player.prevY-player.getY()),(float)(player.prevZ-player.getZ())).mul(StoneBodyShapes.DRAG);
            float far=drag.length();if(far>StoneBodyShapes.DRAG_MOST)drag.mul(StoneBodyShapes.DRAG_MOST/far);
            drag.rotateY((yaw-180)*MathHelper.RADIANS_PER_DEGREE);drag.x=-drag.x;drag.y=-drag.y;
            for(int k=0;k<StoneBodyShapes.PLACES;k++){
                float g=body.loose(k,t);if(g<=.004f)continue;
                loose+=loose(matrices,model,k,slim,body.seed(),g,t,drag);
            }
            // (2.203.0) the long threads round the whole body: flung out as it comes undone, wound in as it ends
            float grown=body.undone(t);
            if(grown>.01f){
                float flung=body.flung(t)+.35f*body.pulse(t);
                float[] dr={drag.x,drag.y,drag.z};
                circling(entry,body.seed(),grown,flung,1,t,dr,CIRCLE_GAUGE,StoneBodyShapes.CIRCLING);
            }
            var home=new Matrix4f(entry).invert();
            for(var h:body.holes()){
                float o=h.shows(t)?h.open(t):0;if(o<=.004f)continue;
                hole(matrices,model,h,o,t,yaw,home);holes++;
            }
        }
        if(sewn)stitches=sew(matrices,model,sewing,s,slim,entry);
        // (the capture tools' counts are of the body's own drawing, not of the aura's mask of it)
        if(!StandAuraLayer.masking){
            piecesDrawn=Math.max(piecesDrawn,p.pieces);looseDrawn=Math.max(looseDrawn,loose);holesDrawn=Math.max(holesDrawn,holes);stitchesDrawn=Math.max(stitchesDrawn,stitches);bodiesDrawn++;
        }
    }

    /** The long threads round the whole body ({@code pose}: the body's own space as seen). */
    private void circling(Matrix4f pose,int seed,float grown,float flung,float speed,float time,float[] drag,float gauge,int count){
        float px=StoneBodyShapes.PX;int n=StoneBodyShapes.CIRCLING_POINTS;
        pen.tone(1);
        for(int j=0;j<count;j++){
            var l=line.clear().gauge(gauge);
            for(int q=0;q<n;q++){
                StoneBodyShapes.circling(j,seed,q/(float)(n-1),grown,flung,speed,time,drag,at);
                l.add(pose,at[0]*px,at[1]*px,at[2]*px,0,at[3],at[4]);
            }
            StoneYarn.lay(l,pen.high,pen.pixel,pen.screen,1,.17f*j,pen);
        }
    }

    /** Where a part's own space is as seen. */
    private static Matrix4f part(MatrixStack matrices,PlayerEntityModel<?> model,int part){
        matrices.push();
        ModelPart limb=switch(part){
            case StoneBodyShapes.RIGHT_ARM->model.rightArm;
            case StoneBodyShapes.LEFT_FOREARM,StoneBodyShapes.LEFT_ARM->model.leftArm;
            case StoneBodyShapes.RIGHT_LEG->model.rightLeg;
            default->model.body;
        };
        limb.rotate(matrices);
        if(part==StoneBodyShapes.LEFT_FOREARM&&limb.hasChild("elbow"))limb.getChild("elbow").rotate(matrices);
        var m=new Matrix4f(matrices.peek().getPositionMatrix());
        matrices.pop();
        return m;
    }

    /** A place's loose threads. Returns how many were drawn. */
    private int loose(MatrixStack matrices,PlayerEntityModel<?> model,int k,boolean slim,int seed,float g,float time,Vector3f dragModel){
        float[] place=StoneBodyShapes.place(k,slim);
        Matrix4f pose=part(matrices,model,(int)place[0]),entry=matrices.peek().getPositionMatrix();
        // the way down and the way it is left behind, in the part's own space
        var back=new Matrix4f(pose).invert();
        var d=back.transformDirection(new Vector3f(pen.high).negate());if(d.lengthSquared()>1e-8f)d.normalize();
        var dr=back.transformDirection(entry.transformDirection(new Vector3f(dragModel)));
        float len=dr.length(),want=dragModel.length();if(len>1e-6f)dr.mul(want/len);
        float[] down={d.x,d.y,d.z},drag={dr.x,dr.y,dr.z};
        float px=StoneBodyShapes.PX;int drawn=0;
        for(int j=0;j<StoneBodyShapes.THREADS;j++){
            var l=line.clear().gauge(LOOSE_GAUGE);
            float solid=Math.min(1,g*4);
            for(int i=0;i<StoneBodyShapes.WOUND;i++){
                float u=i/(float)(StoneBodyShapes.WOUND-1);
                StoneBodyShapes.wound(place,j,g,u,at);
                l.add(pose,at[0]*px,at[1]*px,at[2]*px,0,solid*StoneBodyShapes.smooth(u/.14f));
            }
            StoneBodyShapes.leave(place,j,seed+k*31,g,leave);
            for(int i=1;i<=StoneBodyShapes.TAIL;i++){
                float v=i/(float)StoneBodyShapes.TAIL;
                StoneBodyShapes.tail(leave,j,seed+k*31,v,g,time,down,drag,at);
                l.add(pose,at[0]*px,at[1]*px,at[2]*px,0,solid*at[3],at[4]);
            }
            // (its picture runs from its free end, so that its twist does not slide along it as more of it comes loose)
            pen.tone(1);
            if(StoneYarn.lay(l,pen.high,pen.pixel,pen.screen,1,-l.length(),pen)>0)drawn++;
        }
        return drawn;
    }

    /** A hole through the torso and its thread. */
    private void hole(MatrixStack matrices,PlayerEntityModel<?> model,StoneBody.Hole h,float open,float time,float bodyYaw,Matrix4f home){
        Matrix4f pose=part(matrices,model,StoneBodyShapes.TORSO);
        float px=StoneBodyShapes.PX,turn=StoneBodyShapes.turn(h.seed),tilt=StoneBodyShapes.tilt(h.seed);
        StoneBodyShapes.centre(h.pass,h.seed,h.height(),centre);
        float cx=centre[0],cy=centre[1],r=StoneBodyShapes.HOLE*open,face=StoneBodyShapes.FACE;
        // (where its middle is in the body's own space: its light is drawn there, StoneBodyFx)
        var mid=home.transformPosition(pose.transformPosition(new Vector3f(cx*px,cy*px,0)));
        h.rx=mid.x;h.ry=mid.y;h.rz=mid.z;h.seen=StandRush.ticks;
        int round=StoneBodyShapes.ROUND;
        float shown=Math.min(1,open*2.5f);
        // its inside: a dark ground all round it (nothing of the body's own inside is seen), then a few turns of thread
        // down it, dim in its shade
        var p=pen;
        float u=.5f,v=OPAQUE;
        var a=new Vector3f();var b=new Vector3f();var c=new Vector3f();var d=new Vector3f();
        boolean cut=StoneBodyHoles.cut();
        for(int i=0;i<round;i++){
            float a0=6.2832f*i/round,a1=6.2832f*(i+1)/round;
            float r0=r*StoneBodyShapes.edge(a0,turn)+.03f,r1=r*StoneBodyShapes.edge(a1,turn)+.03f;
            float x0=cx+(float)Math.cos(a0)*r0,y0=cy+(float)Math.sin(a0)*r0,x1=cx+(float)Math.cos(a1)*r1,y1=cy+(float)Math.sin(a1)*r1;
            for(int half=0;half<2;half++){
                float z0=half==0?-face:0,z1=half==0?0:face;
                pose.transformPosition(a.set(x0*px,y0*px,z0*px));pose.transformPosition(b.set(x1*px,y1*px,z0*px));
                pose.transformPosition(c.set(x1*px,y1*px,z1*px));pose.transformPosition(d.set(x0*px,y0*px,z1*px));
                float[] e0=half==0?INSIDE_EDGE:INSIDE_DEEP,e1=half==0?INSIDE_DEEP:INSIDE_EDGE;
                vertex(p,a,e0,shown,u,v);vertex(p,b,e0,shown,u,v);vertex(p,c,e1,shown,u,v);vertex(p,d,e1,shown,u,v);
            }
            if(!cut){
                // (the body could not be cut here: the hole is laid on both its faces instead)
                for(int side=-1;side<=1;side+=2){
                    float z=side*(face+.04f);
                    pose.transformPosition(a.set(cx*px,cy*px,z*px));pose.transformPosition(b.set(x0*px,y0*px,z*px));pose.transformPosition(c.set(x1*px,y1*px,z*px));
                    vertex(p,a,INSIDE_DEEP,shown,u,v);vertex(p,b,INSIDE_EDGE,shown,u,v);vertex(p,c,INSIDE_EDGE,shown,u,v);vertex(p,a,INSIDE_DEEP,shown,u,v);
                }
            }
        }
        int rings=StoneBodyShapes.RINGS;
        for(int j=0;j<rings;j++){
            float z=face*(-.72f+1.44f*j/(rings-1));
            var l=line.clear();
            for(int i=0;i<=round;i++){
                float ang=6.2832f*i/round+.37f*j,rr=Math.max(0,r*StoneBodyShapes.edge(ang,turn)-.2f);
                l.add(pose,(cx+(float)Math.cos(ang)*rr)*px,(cy+(float)Math.sin(ang)*rr)*px,(z+.3f*(float)Math.sin(ang+1.3f*j))*px,1,1);
            }
            // (dimmer the deeper in the body it lies)
            p.tone(.34f+.3f*Math.abs(z)/face);
            StoneYarn.lay(l,p.high,p.pixel,p.screen,shown,.11f*j,p);
        }
        // round its edge on both faces, and the threads the body parted into, drawn aside round it
        float parted=StoneBodyShapes.smooth(open/.3f);
        for(int side=-1;side<=1;side+=2){
            p.tone(1);
            var l=line.clear().gauge(RIM_GAUGE);
            for(int i=0;i<=round+2;i++){
                float ang=6.2832f*i/round+(side>0?.6f:0);
                float rr=r*StoneBodyShapes.edge(ang,turn)+.2f*Math.min(1,open*1.6f);
                float x=cx+(float)Math.cos(ang)*rr,y=cy+(float)Math.sin(ang)*rr;
                // (wound once round and a little over: its two ends lie side by side, sinking into the body)
                float end=StoneBodyShapes.smooth(i/3f)*StoneBodyShapes.smooth((round+2-i)/3f);
                l.add(pose,x*px,y*px,side*(face+.14f+.012f*i)*px,1,end*StoneBodyShapes.onTorso(x,y));
            }
            StoneYarn.lay(l,p.high,p.pixel,p.screen,shown,side>0?.13f:0,p);
            if(parted>.004f)for(int i=0;i<StoneBodyShapes.STRANDS;i++){
                l=line.clear();int n=StoneBodyShapes.STRAND_POINTS;
                for(int q=0;q<n;q++){
                    StoneBodyShapes.strand(i,cx,cy,r,side>0?-tilt:tilt,2f*q/(n-1)-1,at);
                    l.add(pose,at[0]*px,at[1]*px,side*(face+at[2])*px,1,at[3]);
                }
                p.tone(i<2?1:.9f);
                StoneYarn.lay(l,p.high,p.pixel,p.screen,parted,.13f*i+(side>0?.07f:0),p);
            }
        }
        p.tone(1);
        // thrown out of it, the way the blow went: out of the face it left the body by
        float out=StoneBodyShapes.thrown(time-h.at);
        if(out>.004f){
            // (the way the blow went across the ground against the way the body faces: with it, out of the front)
            float with=MathHelper.cos((h.yaw()-bodyYaw)*MathHelper.RADIANS_PER_DEGREE);
            float side=with>=0?-1:1;
            for(int i=0;i<StoneBodyShapes.THROWN;i++){
                var l=line.clear().gauge(THROWN_GAUGE);int n=StoneBodyShapes.THROWN_POINTS;
                for(int q=0;q<n;q++){
                    StoneBodyShapes.thrownAt(i,h.seed,cx,cy,r,turn,out,q/(float)(n-1),time,at);
                    l.add(pose,at[0]*px,at[1]*px,side*(face+at[2])*px,0,at[3],at[4]);
                }
                StoneYarn.lay(l,p.high,p.pixel,p.screen,Math.min(1,out*1.6f),.19f*i,p);
            }
        }
    }
    private static void vertex(Pen p,Vector3f at,float[] tone,float alpha,float u,float v){
        p.buffer.vertex(at.x,at.y,at.z,tone[0],tone[1],tone[2],alpha,u,v,p.overlay,p.light,p.high.x,p.high.y,p.high.z);
    }

    /** The sewing's seams. Returns how many stitches were drawn. */
    private int sew(MatrixStack matrices,PlayerEntityModel<?> model,StoneBody.Sewing sewing,float time,boolean slim,Matrix4f entry){
        float stitched=sewing.stitched(time),tight=sewing.tight(time),shown=sewing.shown(time);
        // (2.203.0) thread goes round the body as it is sewn, fast: thrown wide as it starts, drawn in on the body as the
        // stitches go in and are drawn tight; cut short, it flies off the body as it goes
        boolean snapped=!Float.isNaN(sewing.stopped);
        float around=StoneBodyShapes.smooth(time/.22f)*shown;
        float wide=snapped?1.3f*(1-shown):SEW_CIRCLE_WIDE*(1-StoneBodyShapes.smooth(time/StoneBody.STITCHED))-.42f*tight;
        if(around>.01f)circling(entry,sewing.seed(),around,wide,2.6f,time,STILL,SEW_CIRCLE_GAUGE,StoneBodyShapes.CIRCLING);
        var home=new Matrix4f(entry).invert();var spot=new Vector3f();
        sewing.seen=StandRush.ticks;
        // cut short they come out of the body, lifting off it; healed, they sink into it
        boolean cut=!Float.isNaN(sewing.stopped);
        float lift=cut?1.6f*(1-shown):0,sink=cut?1:shown;
        float px=StoneBodyShapes.PX;int drawn=0;var p=pen;
        for(int k=0;k<StoneBodyShapes.SEAMS;k++){
            float[] seam=StoneBodyShapes.seam(k,slim);int n=StoneBodyShapes.stitches(seam);
            Matrix4f pose=part(matrices,model,(int)seam[0]);
            float done=stitched*n;
            // the seam itself: a fine dark parting on the body, there as the sewing starts and closed as it is drawn tight
            float parted=StoneBodyShapes.smooth(time/.1f)*(1-tight)*shown;
            // (where the seam's two ends are in the body's own space: its light is drawn along it, StoneBodyFx)
            for(int e=0;e<2;e++){
                StoneBodyShapes.parting(seam,e,at);
                home.transformPosition(pose.transformPosition(spot.set(at[0]*px,at[1]*px,at[2]*px)));
                sewing.ends[k*6+e*3]=spot.x;sewing.ends[k*6+e*3+1]=spot.y;sewing.ends[k*6+e*3+2]=spot.z;
            }
            if(parted>.01f){
                var l=line.clear().gauge(PARTING_GAUGE);int m=StoneBodyShapes.PARTING_POINTS;
                for(int q=0;q<m;q++){
                    StoneBodyShapes.parting(seam,q/(float)(m-1),at);
                    l.add(pose,at[0]*px,at[1]*px,at[2]*px,1,at[3]);
                }
                p.tone(PARTING[0],PARTING[1],PARTING[2]);
                StoneYarn.lay(l,p.high,p.pixel,p.screen,.85f*parted,0,p);
            }
            p.tone(1);
            // its stitches: one thread, laced to and fro across it as far as it has come
            float hx=Float.NaN,hy=0,hz=0;
            var l=line.clear().gauge(STITCH_GAUGE);int m=StoneBodyShapes.STITCH_POINTS;
            for(int i=0;i<n;i++){
                float pr=MathHelper.clamp(done-i,0,1);if(pr<=.004f)break;
                for(int q=i==0?0:1;q<m;q++){
                    float w=pr*q/(m-1);
                    StoneBodyShapes.stitch(seam,i,w,tight,lift,at);
                    // (the stitch still going in is whole up to where it has come; healed, it fades into the body)
                    l.add(pose,at[0]*px,at[1]*px,at[2]*px,1,(pr<1&&q==m-1?1:at[3])*shown);
                    hx=at[0];hy=at[1];hz=at[2];
                }
                drawn++;
            }
            if(l.n>1)StoneYarn.lay(l,p.high,p.pixel,p.screen,sink<1?StoneBodyShapes.smooth(sink*1.4f):1,.31f*k,p);
            // the thread still to be sewn in, standing out of the body ahead of the stitches: shorter as they use it up,
            // drawn in as they are pulled tight (gone as it has healed, or as it is cut short)
            float left=Math.max(0,n-done),length=(2.6f+1.1f*left)*(1-tight)*(cut?shown:1);
            if(Float.isNaN(hx)){StoneBodyShapes.stitch(seam,0,0,0,0,at);hx=at[0];hy=at[1];hz=at[2];length*=StoneBodyShapes.smooth(time/.08f);}
            // (where its needle is in the body's own space)
            home.transformPosition(pose.transformPosition(spot.set(hx*px,hy*px,hz*px)));
            sewing.heads[k*3]=spot.x;sewing.heads[k*3+1]=spot.y;sewing.heads[k*3+2]=spot.z;
            if(length>.15f){
                l=line.clear().gauge(END_GAUGE);m=StoneBodyShapes.END_POINTS;
                for(int q=0;q<m;q++){
                    StoneBodyShapes.end(seam,k,sewing.seed(),hx,hy,hz,length,q/(float)(m-1),time,at);
                    l.add(pose,at[0]*px,at[1]*px,at[2]*px,0,at[3],at[4]);
                }
                StoneYarn.lay(l,p.high,p.pixel,p.screen,Math.min(1,length/1.2f),.23f*k,p);
            }
        }
        return drawn;
    }
}
