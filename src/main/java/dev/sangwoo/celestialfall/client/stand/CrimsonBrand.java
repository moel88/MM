package dev.sangwoo.celestialfall.client.stand;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.sangwoo.celestialfall.client.boss.BossClient;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The brand King Crimson's Epitaph burns into whom it took (2.240.0; the user's answer to how they should know of it: "몸에
 * 낙인이 찍힘"): a square seal with the Epitaph's scowling face in it, on their chest and on their back, for everyone to see.
 * It is stamped as the squares of the Epitaph's wave have closed on them (CrimsonWaveFx), hot, and cools to a glow in the
 * charred cloth. The ten seconds burn away along its frame as along a fuse, from the middle of its top round to the right;
 * it flares as something they did a while ago comes out of their body; and it crumbles as they are let go. On the back it
 * lies where an arm goes through them ({@link CrimsonWound#BACK}): it breaks about that hole. While its user's basic attack
 * would go into it there (CrimsonErase.aimed), it burns hotter and squares close on it, on their screen alone.
 * <p>
 * All of it is cells a quarter of a skin's pixel wide, as King Crimson's own blocks are, lying on the body as it is drawn
 * this frame (a player's, a boss's over its clothes, a training dummy's); from far off some of them are drawn as one, their
 * colours mixed, not to shimmer. Every cell is a function of the Epitaph's own clock.
 */
public final class CrimsonBrand extends FeatureRenderer<AbstractClientPlayerEntity,PlayerEntityModel<AbstractClientPlayerEntity>> {
    /**
     * The seal's right half, from its middle outwards, rows down: # what glows, t its teeth, * its eyes (the hottest), . what
     * is only charred. (The outermost two cells all round are its frame, the fuse.)
     */
    static final String[] SEAL={
        "##############",
        "##############",
        "............##",
        "............##",
        "......####..##",
        "....######..##",
        "..#######...##",
        "#######.....##",
        "#####..***..##",
        "###..*****..##",
        "##..*****...##",
        "....***.....##",
        "#...........##",
        "##..........##",
        "............##",
        "########....##",
        "#########...##",
        "t.tt.tt.##..##",
        "t.tt.tt.##..##",
        "t.tt.tt.##..##",
        "########.##.##",
        "t.tt.tt..##.##",
        "t.tt.t...##.##",
        "#######..#..##",
        "............##",
        "............##",
        "##############",
        "##############"};
    /** Cells across and down, and how many of them the frame is thick; a cell's side (blocks). */
    static final int N=28,FRAME=2;static final float CELL=.25f/16;
    /** How far out from the body's middle it lies (blocks): on a player's outer layer, over a breastplate, over a boss's clothes, on a training dummy. */
    private static final float SKIN=2.29f/16,PLATE=3.08f/16,CLOTHES=3.3f/16,DUMMY=2.05f/16;
    /** Seconds: the square closes on them in this long before it is stamped; it has cooled in this long; crumbled in this long; one that flares does so this long. */
    static final float CLOSES=.24f,COOLS=.75f,CRUMBLES=.62f,FLARES=.34f;
    /** When the frame begins to burn (seconds after H), about when the first of them are stamped. */
    static final float LIT=.35f;
    /** In reach of its user's fist: how long one square closing on it takes, and one beat of its light (seconds). */
    static final float CALLS=.8f;
    /** How long one cell takes to fly off as it crumbles (seconds). */
    private static final float FLIES=.32f;
    private static final Identifier WHITE=new Identifier("textures/misc/white.png");

    // ───────────────────────────── the seal, cell by cell ─────────────────────────────

    /** What is at each cell as seen (left to right, rows down): F its frame, or SEAL's; where along the fuse a cell of the frame lies (0 to 1); when it crumbles (0 to 1); how deep in a line it lies (1: lines all round it). */
    static final char[] WHAT=new char[N*N];static final float[] ALONG=new float[N*N],ORDER=new float[N*N],DEEP=new float[N*N];
    /** The charred patch it lies in: ragged round the frame by at most so many cells (never over the sides of the body), and the same as as few boxes as may be ({x, y, wide, high} in cells from the seal's corner). */
    static final int RAGGED=5,PATCH=N+2*RAGGED;static final boolean[] CHARRED=new boolean[PATCH*PATCH];static final List<int[]> BOXES;
    static{
        for(int y=0;y<N;y++)for(int x=0;x<N;x++){
            int i=y*N+x;char c=SEAL[y].charAt(x<N/2?N/2-1-x:x-N/2);
            boolean frame=x<FRAME||y<FRAME||x>=N-FRAME||y>=N-FRAME;WHAT[i]=frame?'F':c;ALONG[i]=along(x,y);
            ORDER[i]=(float)Math.min(1,.72*Math.hypot(x+.5-N/2d,y+.5-N/2d)/(N*.7071)+.28*Ease.hash(i*7+3));
        }
        for(int i=0;i<N*N;i++){
            int x=i%N,y=i/N,n=0;for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){int u=x+d[0],v=y+d[1];if(u<0||v<0||u>=N||v>=N||WHAT[v*N+u]!='.')n++;}
            DEEP[i]=n/4f;
        }
        // (a body is 32 of its cells wide: two of them are left at each side of the frame)
        for(int y=0;y<PATCH;y++)for(int x=0;x<PATCH;x++){
            int ox=Math.max(RAGGED-x,x-(PATCH-1-RAGGED)),oy=Math.max(RAGGED-y,y-(PATCH-1-RAGGED)),far=Math.max(ox,oy);
            double rough=.55*Ease.hash((y/2)*61+(x/2)*17+5)+.45*Ease.hash(y*131+x*29+11);
            CHARRED[y*PATCH+x]=far<=0||ox<=2&&rough>new double[]{0,.26,.47,.64,.76,.84}[far];
        }
        BOXES=boxes(CHARRED,PATCH);
    }
    /** Where along the frame a cell lies: 0 the middle of its top, on round to the right as it is seen, 1 there again. */
    static float along(int x,int y){
        float a=(x+.5f)/N*2-1,b=(y+.5f)/N*2-1;
        if(-b>=Math.abs(a))return a>=0?a/8:1+a/8;
        if(a>=Math.abs(b))return .125f+(1+b)/8;
        if(b>=Math.abs(a))return .375f+(1-a)/8;
        return .625f+(1-b)/8;
    }
    /** A patch of cells as boxes: each run of a row, carried on down as long as the next rows have the same. */
    static List<int[]> boxes(boolean[] on,int n){
        var out=new ArrayList<int[]>();var left=on.clone();
        for(int y=0;y<n;y++)for(int x=0;x<n;x++){
            if(!left[y*n+x])continue;
            int w=1,h=1;while(x+w<n&&left[y*n+x+w])w++;
            grow:while(y+h<n){for(int k=0;k<w;k++)if(!left[(y+h)*n+x+k])break grow;h++;}
            for(int v=0;v<h;v++)for(int k=0;k<w;k++)left[(y+v)*n+x+k]=false;
            out.add(new int[]{x-RAGGED,y-RAGGED,w,h});
        }
        return out;
    }
    /** Its light by how hot it is (0 to 1), added to the char: all but dead, a dull red, his crimson, hot. Never white. */
    private static final float[][] GLOWS={{0,0,0},{.17f,.018f,.045f},{.43f,.035f,.10f},{.84f,.085f,.19f},{1f,.25f,.27f},{1f,.60f,.42f}};
    static void glow(float heat,float[] to,int at){
        float v=Math.max(0,Math.min(1,heat))*(GLOWS.length-1);int k=Math.min(GLOWS.length-2,(int)v);v-=k;
        for(int c=0;c<3;c++)to[at+c]=GLOWS[k][c]+(GLOWS[k+1][c]-GLOWS[k][c])*v;
    }

    // ───────────────────────────── who has one ─────────────────────────────

    /** One on a body. */
    static final class Mark {
        final CrimsonEpitaph.Sight by;final UUID body;final int entity,seed;
        /** Its Epitaph's clock as it is stamped, and as they were let go (NaN: they are not). */
        final float at;float over=Float.NaN;
        /** This client's tick something late last came out of them. */
        long flared=Long.MIN_VALUE/2;
        /** How much it is shown to be in reach of its user's fist, here as they are the local player, this tick and the one before (0 to 1). */
        float hot,hotWas;
        float hot(float delta){return hotWas+(hot-hotWas)*Math.max(0,Math.min(1,delta));}
        /** Its middle on the chest and on the back as last drawn, the ways out, across (to the right as it is seen) and down it there; the tick that was. */
        final Vec3d[] middle=new Vec3d[2],out=new Vec3d[2],across=new Vec3d[2],down=new Vec3d[2];long seen=Long.MIN_VALUE/2;
        Mark(CrimsonEpitaph.Sight by,UUID body,int entity,float at){this.by=by;this.body=body;this.entity=entity;this.at=at;seed=by.seed()+entity*37;}
        /** Seconds since it was stamped (less than 0: not yet), and since they were let go (less than 0: they are not). */
        float since(float delta){return by.age(delta)-at;}
        float over(float delta){
            if(Float.isNaN(over)){if(by.on())return -1;over=by.overAt;}
            return Math.max(0,by.age(delta)-over);
        }
        /** An arm has gone through it (KingCrimsonWound, from behind): it breaks about that hole. */
        boolean pierced(){var w=CrimsonWound.of(entity);return w!=null&&w.back&&!w.ended();}
    }
    private static final Map<UUID,Mark> MARKS=new HashMap<>();
    static void clear(){MARKS.clear();FRAMES.clear();}
    /** Once a tick, after the Epitaphs': whom they hold has one, whom they no longer do is let go of. */
    static void tick(MinecraftClient mc){
        for(var s:CrimsonEpitaph.all()){
            if(!s.on())continue;var ids=s.ids();var bodies=s.bodies();
            for(int i=0;i<bodies.length;i++){
                var old=MARKS.get(bodies[i]);if(old!=null&&Float.isNaN(old.over)&&(old.by==s||old.by.on()&&old.by.has(bodies[i])))continue;
                float age=s.age(0),at=-9;
                // (one first heard of long after H, as one who joins hears of it, has been stamped long ago)
                if(age<1){
                    var e=mc.world.getEntityById(ids[i]);var user=mc.world.getEntityById(s.entity);
                    at=Math.max(age,e==null||user==null?0:CrimsonWaveFx.reaches(e.getPos().subtract(user.getPos()).horizontalLength()))+CLOSES;
                }
                MARKS.put(bodies[i],new Mark(s,bodies[i],ids[i],at));
            }
        }
        var aimed=MARKS.isEmpty()?null:CrimsonErase.aimed(mc,dev.sangwoo.celestialfall.client.BotandCamera.STATE.yaw);
        for(var it=MARKS.values().iterator();it.hasNext();){
            var m=it.next();
            m.hotWas=m.hot;m.hot=Math.max(0,Math.min(1,m.hot+(aimed!=null&&aimed.getId()==m.entity&&m.since(0)>0?.25f:-.25f)));
            if(Float.isNaN(m.over)&&(!m.by.on()||!m.by.has(m.body)))m.over=m.by.on()?m.by.age(0):m.by.overAt;
            if(!Float.isNaN(m.over)&&m.over(0)>CRUMBLES+.1f){it.remove();continue;}
            var f=CrimsonEpitaph.future(m.body);var step=f==null||!f.whole()?null:f.at(f.clock());
            if(step!=null&&step.act()!=0&&step.act()!=dev.sangwoo.celestialfall.stand.KingCrimsonEpitaph.LET)m.flared=StandRush.ticks;
        }
    }
    /** Something this client's own player did a while ago comes out of their body now (CrimsonDelay). */
    static void flare(UUID body){var m=MARKS.get(body);if(m!=null)m.flared=StandRush.ticks;}
    static Mark of(UUID body){return MARKS.get(body);}

    // ───────────────────────────── on the body ─────────────────────────────

    public CrimsonBrand(FeatureRendererContext<AbstractClientPlayerEntity,PlayerEntityModel<AbstractClientPlayerEntity>> context){super(context);}

    @Override public void render(MatrixStack matrices,VertexConsumerProvider buffers,int light,AbstractClientPlayerEntity player,float limbAngle,float limbDistance,float tickDelta,float animationProgress,float headYaw,float headPitch){
        if(MARKS.isEmpty()||StandAuraLayer.masking||player.isInvisible())return;
        var m=MARKS.get(player.getUuid());if(m==null||!getContextModel().body.visible)return;
        matrices.push();getContextModel().body.rotate(matrices);matrices.translate(0,CrimsonWound.BACK,0);
        float face=BossClient.info(player.getUuid())!=null?CLOTHES:player.getEquippedStack(EquipmentSlot.CHEST).isEmpty()?SKIN:PLATE;
        draw(m,player,matrices.peek().getPositionMatrix(),face,light,LivingEntityRenderer.getOverlay(player,0),buffers,tickDelta);
        matrices.pop();
    }
    /** The training dummies' layer: the same on their body (GeckoLib's model). */
    public static final class Dummy<T extends Entity&software.bernie.geckolib.core.animatable.GeoAnimatable> extends software.bernie.geckolib.renderer.layer.GeoRenderLayer<T> {
        private final Matrix4f torso=new Matrix4f();private boolean found;
        public Dummy(software.bernie.geckolib.renderer.GeoRenderer<T> renderer){super(renderer);}
        @Override public void renderForBone(MatrixStack matrices,T entity,software.bernie.geckolib.cache.object.GeoBone bone,RenderLayer type,VertexConsumerProvider buffers,VertexConsumer buffer,float delta,int light,int overlay){
            if("body".equals(bone.getName())){torso.set(matrices.peek().getPositionMatrix());found=true;}
        }
        @Override public void render(MatrixStack matrices,T entity,software.bernie.geckolib.cache.object.BakedGeoModel baked,RenderLayer type,VertexConsumerProvider buffers,VertexConsumer buffer,float delta,int light,int overlay){
            boolean was=found;found=false;if(!was||MARKS.isEmpty()||StandAuraLayer.masking||entity.isInvisible())return;
            var m=MARKS.get(entity.getUuid());if(m==null)return;
            // (its model is not turned over as a player's is: down and across are turned here)
            draw(m,entity,new Matrix4f(torso).translate(0,CrimsonWound.NECK-CrimsonWound.BACK,0).scale(-1,-1,1),DUMMY,light,overlay,buffers,delta);
        }
    }

    /** Where a side of it is drawn: a corner of the body's own measure in the frame's, and the way its x, y and z go. */
    private static final class Place {
        float ox,oy,oz,xx,xy,xz,yx,yy,yz,zx,zy,zz;
        /** {@code side}: -1 the chest, 1 the back; x as it is seen there. */
        void set(Matrix4f m,int side){
            ox=m.m30();oy=m.m31();oz=m.m32();float k=-side;
            xx=m.m00()*k;xy=m.m01()*k;xz=m.m02()*k;yx=m.m10();yy=m.m11();yz=m.m12();zx=m.m20()*side;zy=m.m21()*side;zz=m.m22()*side;
        }
        void put(VertexConsumer to,float x,float y,float z,float r,float g,float b,int overlay,int light){
            float n=(float)Math.sqrt(zx*zx+zy*zy+zz*zz);if(n<1e-6f)n=1;
            to.vertex(ox+xx*x+yx*y+zx*z,oy+xy*x+yy*y+zy*z,oz+xz*x+yz*y+zz*z,r,g,b,1,.5f,.5f,overlay,light,zx/n,zy/n,zz/n);
        }
        /** A flat box of it facing out, {@code z} from the body's middle. */
        void box(VertexConsumer to,float x0,float y0,float x1,float y1,float z,float r,float g,float b,int overlay,int light){
            put(to,x1,y0,z,r,g,b,overlay,light);put(to,x0,y0,z,r,g,b,overlay,light);put(to,x0,y1,z,r,g,b,overlay,light);put(to,x1,y1,z,r,g,b,overlay,light);
        }
    }
    private static final Place PLACE=new Place();
    private static final float[] RGB=new float[N*N*3],MIX=new float[3];

    /** {@code place}: x across the body, y down it, z out of its back, from the seal's middle inside the body (blocks). */
    private static void draw(Mark m,Entity e,Matrix4f place,float face,int light,int overlay,VertexConsumerProvider buffers,float delta){
        note(m,e,place,face);
        float u=m.since(delta),over=m.over(delta);if(u<0||over>CRUMBLES)return;
        boolean ends=over>=0,pierced=ends&&m.pierced();
        lights(m,u,over,delta);
        // (how much of the screen's height a cell of it is: from far off two or four each way are drawn as one)
        var mc=MinecraftClient.getInstance();double away=Math.max(.1,mc.gameRenderer.getCamera().getPos().distanceTo(e.getPos()));
        double dots=mc.getWindow().getFramebufferHeight()/(2*Math.tan(Math.toRadians(35))*away)*CELL;int step=ends||dots>=1.1?1:dots>=.5?2:4;
        var char0=buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(WHITE));
        for(int side=-1;side<=1;side+=2){
            PLACE.set(place,side);
            if(ends||u<.3f)for(int i=0;i<PATCH*PATCH;i++){
                if(!CHARRED[i])continue;int x=i%PATCH-RAGGED,y=i/PATCH-RAGGED;
                int out=Math.max(Math.max(-x,x-N+1),Math.max(-y,y-N+1));
                float there=out<=0?Ease.smooth(u,0,.03f):Ease.smooth(u,.04f*out,.04f*out+.07f);
                if(ends){int in=Math.max(0,Math.min(N-1,y))*N+Math.max(0,Math.min(N-1,x));if(hole(pierced,x,y))continue;there*=1-Ease.smooth(over,.1f+.3f*ORDER[in],.26f+.36f*ORDER[in]);}
                if(there>.02f)charred(char0,x+.5f-there*.5f,y+.5f-there*.5f,there,there,face,overlay,light);
            }
            else for(var b:BOXES)charred(char0,b[0],b[1],b[2],b[3],face,overlay,light);
        }
        var glow=buffers.getBuffer(RenderLayer.getEyes(WHITE));
        for(int side=-1;side<=1;side+=2){
            PLACE.set(place,side);halo(glow,m,u,over,face,delta);
            for(int y=0;y<N;y+=step)for(int x=0;x<N;x+=step){
                float r=0,g=0,b=0;
                for(int v=0;v<step;v++)for(int k=0;k<step;k++){int i=((y+v)*N+x+k)*3;r+=RGB[i];g+=RGB[i+1];b+=RGB[i+2];}
                float per=1f/(step*step);r*=per;g*=per;b*=per;if(r+g+b<.012f)continue;
                float cx=(x+step*.5f-N*.5f)*CELL,cy=(y+step*.5f-N*.5f)*CELL,z=face+.012f/16,h=step*CELL*.5f;
                if(ends){
                    if(hole(pierced,x,y))continue;
                    int i=y*N+x;float o=ORDER[i]*(CRUMBLES-FLIES)*(pierced?.35f:1),k=(over-o)/FLIES;if(k>=1)continue;
                    if(k>0){
                        // it comes off: out of the body, aside and down (about a hole: thrown out from it), smaller
                        float a=(float)Ease.hash(i*3+m.seed%997),c=(float)Ease.hash(i*5+1),d=(float)Ease.hash(i*11+2),go=1-(1-k)*(1-k);
                        float far=Math.max(1e-4f,(float)Math.hypot(cx,cy)),fling=pierced?(1.6f+4.4f*c)/16:(.3f+.9f*c)/16;
                        cx+=(cx/far*fling+(a-.5f)*2.2f/16)*go;cy+=(cy/far*fling-(.2f+1.1f*d)/16)*go+4.2f/16*k*k;z+=(.5f+2.4f*a+(pierced?2.5f*d:0))/16*go;h*=1-k*k;
                    }
                }
                PLACE.box(glow,cx-h,cy-h,cx+h,cy+h,z,r,g,b,OverlayTexture.DEFAULT_UV,LightmapTextureManager.MAX_LIGHT_COORDINATE);
            }
            if(!ends)embers(glow,m,u,face,delta);
        }
    }
    /** Whether a cell lies where the arm went through. */
    private static boolean hole(boolean pierced,int x,int y){return pierced&&Math.hypot(x+.5-N/2d,y+.5-N/2d)*CELL<CrimsonWound.RADIUS*1.06;}
    private static void charred(VertexConsumer to,float x,float y,float w,float h,float face,int overlay,int light){
        // (two shades of it, by where a box lies: burnt cloth is not one flat black)
        float k=(float)Ease.hash((int)(x*7+y*13)+41),r=.085f+.045f*k,g=.030f+.012f*k,b=.036f+.016f*k;
        PLACE.box(to,(x-N*.5f)*CELL,(y-N*.5f)*CELL,(x+w-N*.5f)*CELL,(y+h-N*.5f)*CELL,face,r,g,b,overlay,light);
    }
    /** How hot each cell is now, as light. */
    private static void lights(Mark m,float u,float over,float delta){
        float age=u+m.at,fresh=1-Ease.smooth(u,.04f,COOLS),breath=.5f+.5f*(float)Math.sin(age*2.6f),flared=(StandRush.ticks-m.flared+delta)/20f;
        float flare=flared<0||flared>FLARES?0:Ease.smooth(flared,0,.03f)*(1-Ease.smooth(flared,.06f,FLARES));
        float hot=m.hot(delta)*(.42f+.2f*(float)Math.sin(age*Math.PI*2/CALLS));
        // the last two seconds of it: it gutters
        float gutters=over>=0?0:1-Ease.smooth(CrimsonEpitaph.LENGTH-age,.2f,2.2f),let=over<0?0:Ease.smooth(over,0,.07f);
        for(int i=0;i<N*N;i++){
            int x=i%N,y=i/N;char w=WHAT[i];float h,seed=(float)Ease.hash(i+17);
            float flick=(float)(Math.sin(x*.55+age*3.4)*Math.sin(y*.48-age*2.7+x*.2));
            if(w=='.'){h=seed<.075f?.05f+.17f*Math.max(0,(float)Math.sin(age*(1.1+2.2*Ease.hash(i+5))+seed*83)):0;h+=.13f*fresh*fresh;}
            else if(w=='F'){float dt=burnt(age)-ALONG[i]*(CrimsonEpitaph.LENGTH-LIT);h=dt>=0?.10f+.90f*(float)Math.exp(-dt/.24):.60f+.05f*breath+.05f*flick+.38f*(float)Math.exp(dt/.13);h+=.07f*(DEEP[i]-.5f);}
            else h=(w=='*'?.90f:w=='t'?.55f:.63f)+.06f*breath+.07f*flick+.12f*(DEEP[i]-.6f);
            if(w!='.'){
                h+=(1-h)*Math.max(hot,Math.max(fresh*.95f,let))+flare*.32f;
                h*=1-gutters*(.18f+.34f*Math.max(0,(float)Math.sin(age*15+seed*2.6)*(float)Math.sin(age*6.1+1)));
            }
            glow(h,RGB,i*3);
        }
    }
    /** How much of the fuse has burnt as its Epitaph is {@code age} seconds in (seconds of it). */
    static float burnt(float age){return Math.max(0,Math.min(CrimsonEpitaph.LENGTH-LIT,age-LIT));}
    /** The light it sheds on the cloth round it: on the frame, and out from it to nothing. */
    private static void halo(VertexConsumer to,Mark m,float u,float over,float face,float delta){
        float age=u+m.at,g=.19f+.035f*(float)Math.sin(age*2.6f)+.5f*(1-Ease.smooth(u,0,.5f));
        g*=over<0?1:1-Ease.smooth(over,.05f,CRUMBLES*.7f);if(g<=.005f)return;
        float r=g,gr=g*.085f,b=g*.19f,in=N*CELL*.5f,out=in+5.5f*CELL,z=face+.05f/16;int o=OverlayTexture.DEFAULT_UV,l=LightmapTextureManager.MAX_LIGHT_COORDINATE;
        PLACE.box(to,-in,-in,in,in,face+.006f/16,r*.3f,gr*.3f,b*.3f,o,l);
        float[][] ring={{-in,-in,-out,-out},{in,-in,out,-out},{in,in,out,out},{-in,in,-out,out}};
        for(int k=0;k<4;k++){
            float[] p=ring[k],q=ring[(k+1)%4];
            // (as seen: the inner edge from corner to corner and the outer one, going round to the right)
            PLACE.put(to,q[0],q[1],z,r,gr,b,o,l);PLACE.put(to,q[2],q[3],z,0,0,0,o,l);PLACE.put(to,p[2],p[3],z,0,0,0,o,l);PLACE.put(to,p[0],p[1],z,r,gr,b,o,l);
        }
    }
    /** Where the fuse burns now a few sparks rise from it. */
    private static void embers(VertexConsumer to,Mark m,float u,float face,float delta){
        float age=u+m.at;if(u<.1f||age>=CrimsonEpitaph.LENGTH)return;
        for(int k=0;k<4;k++){
            float life=.46f,t=age+k*life/4,n=(float)Math.floor(t/life),v=t/life-n;int sd=(int)n*31+k*7+(m.seed&1023);
            float[] p=head(burnt(age-v*life)/(CrimsonEpitaph.LENGTH-LIT));
            float a=(float)Ease.hash(sd),b=(float)Ease.hash(sd+1),x=p[0]+((a-.5f)*2.4f/16)*v,y=p[1]-(.6f+2.2f*b)/16*Ease.out(v,0,1),z=face+(.3f+1.9f*a)/16*Ease.out(v,0,1),h=(.13f+.12f*b)/16*(1-v*v);
            glow(.95f-.45f*v,MIX,0);float on=Ease.smooth(v,0,.08f);
            PLACE.box(to,x-h,y-h,x+h,y+h,z,MIX[0]*on,MIX[1]*on,MIX[2]*on,OverlayTexture.DEFAULT_UV,LightmapTextureManager.MAX_LIGHT_COORDINATE);
        }
    }
    /** The middle of the frame's line {@code along} it (blocks from the seal's middle, as it is seen: to the right, down). */
    static float[] head(float along){
        float r=(N*.5f-FRAME*.5f)*CELL,p=(along-(float)Math.floor(along))*8;
        if(p<1)return new float[]{p*r,-r};if(p<3)return new float[]{r,(p-2)*r};if(p<5)return new float[]{(4-p)*r,r};if(p<7)return new float[]{-r,(6-p)*r};
        return new float[]{(p-8)*r,-r};
    }

    // ───────────────────────────── in the world ─────────────────────────────

    /** As the body is drawn: where in the world the seal is on its chest and on its back. */
    private static void note(Mark m,Entity e,Matrix4f place,float face){
        var mc=MinecraftClient.getInstance();var back=RenderSystem.getInverseViewRotationMatrix();var cam=mc.gameRenderer.getCamera().getPos();
        for(int k=0;k<2;k++){
            int side=k==0?-1:1;var p=back.transform(place.transformPosition(new Vector3f(0,0,side*face)));var at=new Vec3d(cam.x+p.x,cam.y+p.y,cam.z+p.z);
            // (a body drawn elsewhere than in the world, in a menu, tells nothing)
            if(at.squaredDistanceTo(e.getLerpedPos(mc.getTickDelta()))>25)return;
            m.middle[k]=at;m.out[k]=way(back,place,0,0,side);m.across[k]=way(back,place,-side,0,0);m.down[k]=way(back,place,0,1,0);
        }
        m.seen=StandRush.ticks;
    }
    private static Vec3d way(org.joml.Matrix3f back,Matrix4f place,float x,float y,float z){
        var v=place.transformDirection(new Vector3f(x,y,z));if(v.lengthSquared()>1e-12f)v.normalize();back.transform(v);return new Vec3d(v.x,v.y,v.z);
    }

    private static final List<Mark> FRAMES=new ArrayList<>();private static float delta;
    /** Gathers those the effect layer shows something of this frame (drawn just now); returns whether any do. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        FRAMES.clear();delta=tickDelta;if(MARKS.isEmpty()||mc.world==null)return false;
        for(var m:MARKS.values())if(StandRush.ticks-m.seen<=1&&m.middle[1]!=null&&m.since(delta)>-CLOSES&&m.over(delta)<CRUMBLES&&m.middle[0].squaredDistanceTo(camera)<48*48)FRAMES.add(m);
        return !FRAMES.isEmpty();
    }
    /** The square closing on them and slamming shut, the flash and the squares off it, and the light the seal has about it from then on. */
    static void tex(FxTex.Mesh mesh){
        for(var m:FRAMES){
            float u=m.since(delta),over=m.over(delta);var world=MinecraftClient.getInstance().world;var e=world==null?null:world.getEntityById(m.entity);
            double seal=N*CELL*.5*.9375,floor=e==null?m.middle[0].y-1.2:e.getY()+.03;
            for(int k=0;k<2;k++){
                Vec3d c=m.middle[k],out=m.out[k],side=m.across[k],up=m.down[k].multiply(-1);int seed=m.seed+k*131;
                if(u<.05f)for(int n=0;n<3;n++){
                    // (it falls on them: slow at first, faster and faster, still an instant as it strikes)
                    float v=(u+CLOSES-n*.028f)/CLOSES;if(v<=0)continue;float s=Math.min(1,v)*Math.min(1,v);
                    float a=Ease.smooth(v,0,.35f)*(1-.3f*n)*(1-Ease.smooth(u,0,.05f));
                    CrimsonPunchFx.frame(mesh,c.add(out.multiply(.05+.62*(1-s))),side,up,seal+(1.0-seal)*(1-s),(1-s)*(k==0?.5:-.5),a,0,seed+n*7);
                }
                if(u>=0&&u<1){
                    float hit=FxLib.kick(u,0,.07f);
                    mesh.sprite(c.add(out.multiply(.16)),.52,0,Shape.GLOW,CrimsonPunchFx.light(.55f*hit,1.15f));
                    mesh.sprite(c.add(out.multiply(.2)),.62,.4+k,Shape.FLARE,CrimsonPunchFx.light(.85f*hit,1.5f).seed(seed));
                    // and is thrown open again round it, wearing away
                    float v=u/.3f;if(v<1)CrimsonPunchFx.frame(mesh,c.add(out.multiply(.05+.12*v)),side,up,seal*(1.05+1.15*Ease.out(v,0,1)),0,.9f*(1-.4f*v),Ease.smooth(v,.2f,1),seed+41);
                    CrimsonPunchFx.flung(mesh,c.add(out.multiply(-CrimsonPunchFx.IN)),out,u,7,.5,floor,seed+61);
                }
                if(u<0)continue;
                float flared=(StandRush.ticks-m.flared+delta)/20f,flare=flared<0||flared>FLARES?0:Ease.smooth(flared,0,.03f)*(1-Ease.smooth(flared,.06f,FLARES));
                float on=over<0?1:1-Ease.smooth(over,.1f,CRUMBLES*.8f);
                mesh.sprite(c.add(out.multiply(.14)),.34+.05*flare,0,Shape.GLOW,CrimsonPunchFx.light((.13f+.2f*flare+.12f*Ease.window(over,0,.3f,.05f,.2f))*on*Ease.smooth(u,0,.05f),1));
                float hot=k==1&&over<0?m.hot(delta):0;
                if(hot>.01f){
                    // (its user's alone) here: squares close on it, one after another, and a glow stands in it
                    float age=u+m.at;
                    for(int n=0;n<2;n++){
                        float v=age/CALLS+n*.5f;v-=(float)Math.floor(v);
                        CrimsonPunchFx.frame(mesh,c.add(out.multiply(.05+.22*(1-v)*(1-v))),side,up,seal*(1.12+.95*(1-v)*(1-v)),0,.8f*hot*Ease.window(v,0,1,.5f,.2f),0,seed+301+n*7);
                    }
                    mesh.sprite(c.add(out.multiply(.16)),.46,0,Shape.GLOW,CrimsonPunchFx.light(.24f*hot,1.05f));
                }
                if(over>=0&&over<CRUMBLES&&!m.pierced())CrimsonPunchFx.flung(mesh,c.add(out.multiply(-CrimsonPunchFx.IN)),out,over,4,.38,floor,seed+91);
            }
        }
    }

    /** For the checks: {@code e}'s as "how long since it was stamped, how much of its fuse is left (0 to 1), how long since they were let go", or "none". */
    public static String describe(Entity e,float delta){
        var m=e==null?null:MARKS.get(e.getUuid());
        return m==null?"none":String.format(java.util.Locale.ROOT,"%.2f,%.3f,%.2f",m.since(delta),1-burnt(m.by.age(delta))/(CrimsonEpitaph.LENGTH-LIT),m.over(delta));
    }
}
