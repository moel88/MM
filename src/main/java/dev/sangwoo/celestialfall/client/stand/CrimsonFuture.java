package dev.sangwoo.celestialfall.client.stand;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.stand.KingCrimsonEpitaph;
import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

/**
 * What King Crimson's user sees while they look into the future (2.239.0, the user's words: '미래 예지로 상대가 미래에 어떻게
 * 때릴지 붉은색 잔상으로 궤적을 읽을 수 있어'): of everyone the Epitaph took, themselves a second from now.
 * <ul>
 * <li>A red phantom steps out of each and goes ahead of them, doing now what they will do in a second
 * ({@link CrimsonGhost}); along its way it leaves a picture of itself every block, gone as they come through it.</li>
 * <li>Where it strikes, it leaves the blow: itself as it lands, the way its fist or its blade came (a row of small blocks,
 * {@link CrimsonTrail}), and a square where it lands that another closes on: shut, it is there. All of it stays until the
 * blow itself comes, a second later, along that very way. How far a blow reaches beyond its fist, a dotted line says.</li>
 * <li>Something they did not foresee (a blow of their own that landed): it breaks up, and a new future begins.</li>
 * </ul>
 * Only the Epitaph's user sees any of it. It is one picture laid over the world ({@code crimson_future}, {@code
 * crimson_future_lay}): the pictures left on the way first, faint, then the rest, and over them the ways of the blows, seen
 * through their own body too (it is there that most of them land).
 */
public final class CrimsonFuture {
    private CrimsonFuture(){}
    /** Ticks a future that is broken off is kept for (CrimsonEpitaph): it breaks up meanwhile. */
    static final int KEPT=14;
    /** Ticks its phantom takes to have gone ahead of its body by all of the second it is shown. */
    static final float PARTS=9;
    /** Blocks from its body at which the phantom shows, and no longer does; as it strikes it always does. */
    static final double SHOWN=.7,HIDDEN=.42;
    /** Seconds it takes to come, to break up, and a picture it left behind to go. */
    static final float COMES=.22f,BREAKS=.35f,GOES=.28f;
    /** Blocks between the pictures it leaves on its way, how many of one body's are kept, and how long one stays behind where its body has come through (ticks). */
    static final double WAY=1.05;static final int LEFT=4;static final float THROUGH=2;
    /** How solid each is laid. */
    static final float LIVE=.8f,BLOW=.92f,PASSED=.16f;
    /** The row of small blocks: how far apart, how large where it begins and where it lands (half a side), how long it takes to stand (seconds). */
    static final double APART=.2;static final float SMALL=.032f,LARGE=.066f,STANDS=.12f;
    /** The square: half a side of it, how much more the one closing on it has as it appears, how thick, and how long it is seen once it is shut (seconds). */
    static final float SQUARE=.19f,WIDE=.4f,THICK=.02f,SHUT=.16f;
    /** How far along its way (its share) a blow leaves a faint picture of itself as it is struck. */
    private static final double[] SWUNG={.12,.62};
    /** Moments of a blow looked at no further apart than this (ticks), so many in one frame at most. */
    private static final double MOMENTS=.5;private static final int MOST=8;
    static final int LEAD=KingCrimsonRules.EPITAPH_LEAD;

    /** A picture left behind: of the way (faint), or of a blow. It goes once its body is there. */
    private static final class Image {
        final CrimsonShot shot;final double tick;float gone=Float.NaN;
        Image(CrimsonShot shot,double tick){this.shot=shot;this.tick=tick;}
        void goes(float now){if(Float.isNaN(gone))gone=now;}
        float left(float now,float lasts){return Float.isNaN(gone)?1:MathHelper.clamp(1-(now-gone)/lasts,0,1);}
    }
    /** One blow to come: when it began, when it lands (both by the plan's ticks), how far it reaches; what was seen of it, and the way read off that. */
    private static final class Blow {
        final CrimsonEpitaph.Step step;final double contact;final boolean held;long let=Long.MAX_VALUE;
        final ArrayList<CrimsonTrail.Sample> samples=new ArrayList<>();boolean read;int swung;
        Image image;CrimsonTrail.Way way;float readAt=Float.NaN,shutAt=Float.NaN,brokenAt=Float.NaN;
        Blow(CrimsonEpitaph.Step step,boolean held){this.step=step;this.held=held;contact=step.tick()+step.contact();}
        /** The next moment of its swing a picture is taken at (MAX: none more). */
        double swings(){return swung<SWUNG.length&&contact-step.tick()>=3?step.tick()+(contact-step.tick())*SWUNG[swung]:Double.MAX_VALUE;}
        /** The last moment of it looked at: a little past where it lands. */
        double past(){return contact+1.5;}
        /** When it is over as it is struck: as it lands, or once what is held is let go. */
        double over(){return held?let==Long.MAX_VALUE?Double.MAX_VALUE:Math.max(contact,let):contact;}
        boolean strikes(double at){return at>=step.tick()&&at<=(held?over()+3:contact+5);}
    }

    /** One body's future as it is shown. */
    private static final class Track {
        final CrimsonEpitaph.Future future;CrimsonGhost ghost;private boolean failed;
        /** Where in the plan's ticks the phantom is, up to where its steps have been looked through, and now. */
        double head=Double.NaN,moment;private long looked=Long.MIN_VALUE;private float stuck;
        /** What it is now, and how much of it is there. */
        CrimsonShot shown;private CrimsonShot spare=new CrimsonShot();float there;private boolean out;
        final ArrayList<Image> images=new ArrayList<>();final ArrayList<Blow> blows=new ArrayList<>();private Vec3d left;
        private float was=Float.NaN,brokenAt=Float.NaN;private Vec3d shift=Vec3d.ZERO;
        Track(CrimsonEpitaph.Future future){this.future=future;}

        void frame(MinecraftClient mc,float delta,float now){
            float passed=Float.isNaN(was)?0:MathHelper.clamp(now-was,0,.1f);was=now;
            boolean goes=future.whole();moment=future.clock()+delta;
            if(!goes&&Float.isNaN(brokenAt)){brokenAt=now;for(var i:images)i.goes(now);for(var b:blows){if(b.image!=null)b.image.goes(now);b.brokenAt=now;}}
            var e=mc.world.getEntityById(future.entity);var source=e instanceof LivingEntity l&&l.getUuid().equals(future.body)&&l.isAlive()?l:null;
            boolean seen=false;
            if(goes&&source!=null&&!failed)try{seen=advance(mc,source,delta,now,passed);}
            catch(Exception|LinkageError x){failed=true;CelestialFall.LOGGER.error("What will be of {} is not shown any more",source.getName().getString(),x);}
            there=MathHelper.clamp(there+(seen?passed/COMES:-passed/(goes?COMES:BREAKS)),0,1);
            for(var i:images)if(moment>i.tick+THROUGH)i.goes(now);
            images.removeIf(i->{if(i.left(now,GOES)>0)return false;i.shot.close();return true;});
            for(var b:blows){
                if(b.image!=null){if(moment>=b.contact)b.image.goes(now);if(b.image.left(now,BREAKS)<=0){b.image.shot.close();b.image=null;}}
                if(moment>=b.over()&&Float.isNaN(b.shutAt))b.shutAt=now;
            }
            blows.removeIf(b->b.image==null&&(!Float.isNaN(b.brokenAt)&&now-b.brokenAt>BREAKS||!Float.isNaN(b.shutAt)&&now-b.shutAt>SHUT&&moment>b.past()+2));
        }
        boolean over(){return there<=0&&images.isEmpty()&&blows.isEmpty();}
        void close(){
            for(var i:images)i.shot.close();for(var b:blows)if(b.image!=null)b.image.shot.close();images.clear();blows.clear();
            if(shown!=null&&shown!=spare)shown.close();spare.close();shown=null;if(ghost!=null)ghost.gone();ghost=null;
        }

        /** On to where it is this frame, looking at every moment of a blow on the way. Whether the phantom is to be seen. */
        private boolean advance(MinecraftClient mc,LivingEntity source,float delta,float now,float passed){
            var last=future.last();if(last==null)return false;
            float u=StandRush.ticks-future.since+delta;double to=Math.min(moment+LEAD*CrimsonPunch.smooth(u/PARTS),last.tick());
            if(ghost==null){
                head=to;looked=(long)Math.floor(to);ghost=new CrimsonGhost(future,source,looked);
                // (their body is drawn a little behind where the server has it: the phantom steps out of what is seen)
                shift=source.getLerpedPos(delta).subtract(ghost.feet((float)(to-looked)));if(shift.lengthSquared()>9)shift=Vec3d.ZERO;
            }
            ghost.source=source;
            stuck=to<=head+1e-4?stuck+passed:0;to=Math.max(to,head);
            for(long t=looked+1;t<=(long)Math.floor(to);t++)begins(future.at(t));
            looked=Math.max(looked,(long)Math.floor(to));
            // (after a hitch what went by meanwhile is not gone through moment by moment)
            boolean late=to-head>5;double p=head;
            for(int n=0;!late&&n<MOST;n++){
                double next=to;
                for(var b:blows){
                    if(b.read)continue;double begins=b.step.tick();
                    if(begins>p&&begins<next)next=begins;
                    if(b.contact>p&&b.contact<next&&p>=begins)next=b.contact;
                    if(b.swings()>p&&b.swings()<next&&p>=begins)next=b.swings();
                    if(p>=begins&&p<b.past()&&next-p>MOMENTS)next=Math.min(next,p+MOMENTS);
                }
                if(next>=to-1e-6)break;
                p=next;look(mc,p,now,delta,false);
            }
            head=to;boolean strikes=false;for(var b:blows)strikes|=b.strikes(to);
            double off=source.getLerpedPos(delta).distanceTo(place(delta,(float)(to-Math.floor(to))));
            out=strikes||off>(out?HIDDEN:SHOWN);
            boolean seen=out&&stuck<.12f;
            look(mc,to,now,delta,seen||there>0);
            if(shown!=null&&seen&&there>.6f&&!strikes&&(left==null||left.distanceTo(shown.feet)>=WAY)){
                left=shown.feet;images.add(new Image(shown,to));spare=new CrimsonShot();
                int kept=0;for(int i=images.size()-1;i>=0;i--)if(Float.isNaN(images.get(i).gone)&&++kept>LEFT)images.get(i).goes(now);
            }
            return seen;
        }
        /** Where the phantom stands {@code share} into its tick, still stepping out of its body as it begins. */
        private Vec3d place(float delta,float share){return ghost.feet(share).add(parting(delta));}
        private Vec3d parting(float delta){return shift.multiply(1-CrimsonPunch.smooth((StandRush.ticks-future.since+delta)/PARTS));}
        /** A step it comes to: what it begins, or lets go. */
        private void begins(CrimsonEpitaph.Step s){
            if(s==null||s.act()==KingCrimsonEpitaph.NOTHING)return;
            if(s.act()==KingCrimsonEpitaph.LET){for(var b:blows)if(b.held&&b.let==Long.MAX_VALUE&&b.step.code()==s.code())b.let=s.tick();return;}
            if(s.reach()>0)blows.add(new Blow(s,s.act()==KingCrimsonEpitaph.PRESS&&CrimsonActs.held(ghost.who,s.code())));
        }
        /** Looks at it as it is {@code p} into the plan: for the way of its blow, for the picture of the blow, or to be drawn now ({@code draws}). */
        private void look(MinecraftClient mc,double p,float now,float delta,boolean draws){
            long tick=(long)Math.floor(p);ghost.to(tick);float share=(float)(p-tick);
            Blow of=null;for(var b:blows)if(!b.read&&p>=b.step.tick())of=b;
            boolean lands=of!=null&&of.image==null&&Float.isNaN(of.readAt)&&p>=of.contact-1e-6&&p<of.contact+1&&moment<of.contact;
            boolean swings=of!=null&&p>=of.swings()-1e-6&&p<of.contact&&there>.3f;
            if(!draws&&!lands&&!swings&&of==null)return;
            var feet=ghost.feet(share);var at=feet.add(parting(delta));float yaw=MathHelper.lerpAngleDegrees(share,ghost.prevYaw(),ghost.yaw());
            var eye=EYE.open(draws||lands||swings);
            try{
                ghost.draw(mc,feet,share,eye,eye);
                if(of!=null&&(of.samples.isEmpty()||p-of.samples.get(of.samples.size()-1).tick()>.2))
                    of.samples.add(new CrimsonTrail.Sample(p,at,at,yaw,new float[][]{eye.spots[0].toFloatArray(),eye.spots[1].toFloatArray()}));
                if(lands||swings){
                    var shot=new CrimsonShot();eye.keep(shot,at,at,yaw);
                    if(lands)of.image=new Image(shot,of.contact);else{images.add(new Image(shot,p));while(p>=of.swings()-1e-6)of.swung++;}
                    if(draws)shown=shot;
                }else if(draws){if(shown!=null&&shown!=spare&&!keeps(shown))shown.close();shown=spare;eye.keep(shown,at,at,yaw);}
            }finally{eye.drop();}
            for(var b:blows)if(!b.read&&(p>=b.past()||b!=of&&of!=null&&b.step.tick()<of.step.tick())){
                b.read=true;b.way=CrimsonTrail.way(b.samples,b.contact,APART);b.samples.clear();if(b.way!=null)b.readAt=now;
            }
        }
        private boolean keeps(CrimsonShot shot){
            for(var i:images)if(i.shot==shot)return true;for(var b:blows)if(b.image!=null&&b.image.shot==shot)return true;return false;
        }
    }
    private static final Map<UUID,Track> TRACKS=new HashMap<>();
    /** Those broken off, or that another has taken the place of, breaking up. */
    private static final ArrayList<Track> GOING=new ArrayList<>();
    private static final CrimsonShot.Eye EYE=new CrimsonShot.Eye();
    private static ShaderProgram body,lay;private static SimpleFramebuffer picture,world;private static boolean broken;
    private static VertexBuffer marks;private static final BufferBuilder MARKS=new BufferBuilder(1<<15);
    /** For the checks: what the last frame drew (phantoms, pictures left, blows to come, blocks of their ways). */
    private static int phantoms,left,blowsShown,blocks;

    public static void initialize(){
        CoreShaderRegistrationCallback.EVENT.register(c->{
            c.register(CelestialFall.id("crimson_future"),VertexFormats.POSITION_TEXTURE_COLOR_NORMAL,s->body=s);
            c.register(CelestialFall.id("crimson_future_lay"),VertexFormats.POSITION_TEXTURE,s->lay=s);
        });
        WorldRenderEvents.AFTER_ENTITIES.register(CrimsonFuture::render);
    }
    /** Another future takes this one's place. */
    static void gone(CrimsonEpitaph.Future f){var t=TRACKS.get(f.body);if(t!=null&&t.future==f){TRACKS.remove(f.body);if(f.whole())f.broken=StandRush.ticks;GOING.add(t);}}
    static void clear(){for(var t:TRACKS.values())t.close();for(var t:GOING)t.close();TRACKS.clear();GOING.clear();}
    static void tick(MinecraftClient mc){
        if(TRACKS.isEmpty()&&GOING.isEmpty())return;
        var known=CrimsonEpitaph.futures();
        for(var it=TRACKS.values().iterator();it.hasNext();){var t=it.next();if(!known.contains(t.future)){if(t.future.whole())t.future.broken=StandRush.ticks;GOING.add(t);it.remove();}}
    }
    private static boolean able(){return !broken&&body!=null&&lay!=null&&StandAuraLayer.available();}

    private static void render(WorldRenderContext c){
        phantoms=left=blowsShown=blocks=0;
        if(TRACKS.isEmpty()&&GOING.isEmpty()&&CrimsonEpitaph.futures().isEmpty())return;
        var mc=MinecraftClient.getInstance();if(mc.player==null||mc.world==null||!MapClient.enabled())return;
        float delta=c.tickDelta(),now=(StandRush.ticks+delta)/20f;var me=mc.player.getUuid();
        for(var f:CrimsonEpitaph.futures()){
            if(!f.user.equals(me)||!f.whole())continue;
            var t=TRACKS.get(f.body);if(t!=null&&t.future==f)continue;
            if(t!=null)GOING.add(t);TRACKS.put(f.body,new Track(f));
        }
        var all=new ArrayList<Track>(TRACKS.values());all.addAll(GOING);
        for(var t:all)t.frame(mc,delta,now);
        GOING.removeIf(t->{if(!t.over())return false;t.close();return true;});
        boolean any=false;for(var t:all)any|=!t.over();if(!any)return;
        if(able())drawn(mc,c,all,now);else plain(mc,c,all,delta);
    }

    // ───────────────────────────── laid over the world ─────────────────────────────

    private static void drawn(MinecraftClient mc,WorldRenderContext c,List<Track> all,float now){
        var main=mc.getFramebuffer();int w=main.textureWidth,h=main.textureHeight;if(w<=0||h<=0)return;
        // (whatever of the bodies is still waiting is drawn first: what will be is laid over what is)
        if(c.consumers() instanceof VertexConsumerProvider.Immediate i)i.draw();
        float[] clear=new float[4];GL11.glGetFloatv(GL11.GL_COLOR_CLEAR_VALUE,clear);
        boolean depthTest=GL11.glIsEnabled(GL11.GL_DEPTH_TEST),blend=GL11.glIsEnabled(GL11.GL_BLEND),cull=GL11.glIsEnabled(GL11.GL_CULL_FACE),depthMask=GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int depthFunc=GL11.glGetInteger(GL11.GL_DEPTH_FUNC),srcRgb=GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB),dstRgb=GL11.glGetInteger(GL14.GL_BLEND_DST_RGB),srcA=GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA),dstA=GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        int bound=GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        try{
            picture=sized(picture,w,h);world=sized(world,w,h);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,main.fbo);GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER,world.fbo);
            GL30.glBlitFramebuffer(0,0,w,h,0,0,w,h,GL11.GL_COLOR_BUFFER_BIT|GL11.GL_DEPTH_BUFFER_BIT,GL11.GL_NEAREST);
            var view=c.matrixStack().peek().getPositionMatrix();var camera=c.camera().getPos();var projection=c.projectionMatrix();
            RenderSystem.setShaderColor(1,1,1,1);
            boolean faint=false;for(var t:all)faint|=!t.images.isEmpty();
            if(faint){
                begin();
                for(var t:all)for(var i:t.images){i.shot.draw(body,view,camera,projection,PASSED,i.left(now,GOES),0);left++;}
                lay(mc,c,w,h);
            }
            begin();
            for(var t:all){
                if(t.shown!=null&&t.there>0){t.shown.draw(body,view,camera,projection,LIVE,t.there,0);phantoms++;}
                for(var b:t.blows)if(b.image!=null){float k=b.image.left(now,BREAKS);b.image.shot.draw(body,view,camera,projection,BLOW,k,k<1?.35f:0);blowsShown++;}
            }
            lay(mc,c,w,h);
            boolean ways=false;for(var t:all)for(var b:t.blows)ways|=b.way!=null;
            if(ways){begin();marks(all,view,camera,projection,now);lay(mc,c,w,h);}
        }catch(Exception|LinkageError e){
            broken=true;CelestialFall.LOGGER.error("What will be is shown plainly from now on, after a graphics error",e);
        }finally{
            if(MARKS.isBuilding()){var b=MARKS.endNullable();if(b!=null)b.release();}
            RenderSystem.clearColor(clear[0],clear[1],clear[2],clear[3]);
            if(bound==main.fbo)main.beginWrite(true);else GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER,bound);
            for(int i=1;i<=3;i++)RenderSystem.setShaderTexture(i,0);
            if(depthTest)RenderSystem.enableDepthTest();else RenderSystem.disableDepthTest();
            RenderSystem.depthFunc(depthFunc);RenderSystem.depthMask(depthMask);
            if(blend)RenderSystem.enableBlend();else RenderSystem.disableBlend();
            RenderSystem.blendFuncSeparate(srcRgb,dstRgb,srcA,dstA);
            if(cull)RenderSystem.enableCull();else RenderSystem.disableCull();
        }
    }
    private static SimpleFramebuffer sized(SimpleFramebuffer f,int w,int h){
        if(f==null)return new SimpleFramebuffer(w,h,true,MinecraftClient.IS_SYSTEM_MAC);
        if(f.textureWidth!=w||f.textureHeight!=h)f.resize(w,h,MinecraftClient.IS_SYSTEM_MAC);
        return f;
    }
    private static void begin(){
        picture.setClearColor(0,0,0,0);picture.clear(MinecraftClient.IS_SYSTEM_MAC);picture.beginWrite(true);
        RenderSystem.enableDepthTest();RenderSystem.depthFunc(GL11.GL_LEQUAL);RenderSystem.depthMask(true);RenderSystem.colorMask(true,true,true,true);RenderSystem.disableCull();RenderSystem.disableBlend();
    }
    private static void lay(MinecraftClient mc,WorldRenderContext c,int w,int h){
        mc.getFramebuffer().beginWrite(true);
        float[] lens=StandPhantoms.lens(.05f,mc.gameRenderer.getFarPlaneDistance());
        CrimsonShot.set(lay,"Lens",lens[0],lens[1],2f/(h*Math.max(.05f,Math.abs(c.projectionMatrix().m11()))));
        RenderSystem.setShader(()->lay);RenderSystem.setShaderTexture(0,picture.getColorAttachment());RenderSystem.setShaderTexture(1,picture.getDepthAttachment());RenderSystem.setShaderTexture(2,world.getDepthAttachment());RenderSystem.setShaderTexture(3,world.getColorAttachment());
        RenderSystem.disableDepthTest();RenderSystem.depthMask(false);RenderSystem.disableCull();RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
        var b=Tessellator.getInstance().getBuffer();b.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_TEXTURE);
        b.vertex(-1,-1,0).texture(0,0).next();b.vertex(1,-1,0).texture(1,0).next();b.vertex(1,1,0).texture(1,1).next();b.vertex(-1,1,0).texture(0,1).next();
        BufferRenderer.drawWithGlobalProgram(b.end());
    }

    // ───────────────────────────── the way of a blow, and where it lands ─────────────────────────────

    private static void marks(List<Track> all,Matrix4f view,Vec3d camera,Matrix4f projection,float now){
        MARKS.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_TEXTURE_COLOR_NORMAL);
        for(var t:all)for(var b:t.blows)if(b.way!=null)mark(t,b,camera,now);
        var built=MARKS.endNullable();if(built==null)return;
        if(marks==null)marks=new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
        marks.bind();marks.upload(built);
        CrimsonShot.set(body,"Look",1,1,0,0);CrimsonShot.set(body,"Feet",0,0,0);CrimsonShot.set(body,"Turn",1,0);
        marks.draw(view,projection,body);VertexBuffer.unbind();
    }
    private static void mark(Track t,Blow b,Vec3d camera,float now){
        var way=b.way;int n=way.at().length;float since=now-b.readAt,gone=Float.isNaN(b.brokenAt)?1:MathHelper.clamp(1-(now-b.brokenAt)/.2f,0,1);if(gone<=0)return;
        for(int i=0;i<n;i++){
            // one after the other from where it is drawn back, the largest where it lands; each goes as the blow comes through it
            float k=Math.min(1,(float)i/Math.max(1,way.lands())),stands=CrimsonPunch.smooth((since-STANDS*i/n)/.07f),here=(float)(t.moment-way.ticks()[i])/2;
            float size=MathHelper.lerp(k*k,SMALL,LARGE)*(i>way.lands()?.7f:1)*stands*gone*MathHelper.clamp(1-here,0,1);if(size<=.003f)continue;
            var at=way.at()[i].subtract(camera);boolean hot=here>0||gone<1;
            block(at,size,size,size,X,Y,Z,hot?255:150+(int)(70*k),hot?230:30);blocks++;
        }
        // where it lands: a square, and one closing on it that is shut as it does
        Vec3d ahead=CrimsonTrail.facing(way.yaw()),side=new Vec3d(ahead.z,0,-ahead.x),at=way.tip().subtract(camera);
        boolean shut=!Float.isNaN(b.shutAt);float flash=shut?(now-b.shutAt)/SHUT:0,comes=CrimsonPunch.smooth(since/.1f)*gone;if(flash>=1)return;
        float half=SQUARE*(1+.5f*flash)*comes,thick=THICK*(1-flash)*(shut?1.6f:1);
        square(at,half,thick,side,ahead,shut?255:210,shut?255:60);
        float left=(float)MathHelper.clamp((b.contact-t.moment)/LEAD,0,1);
        if(!shut&&left>0)square(at,SQUARE+WIDE*left*comes,THICK*.7f,side,ahead,190,120);
        // how far it reaches beyond what is seen of it
        double tip=way.tip().subtract(b.step.at()).dotProduct(ahead),reach=b.step.reach();
        if(reach-tip>1.3&&!shut)for(double d=tip+.55;d<=reach;d+=.5){
            float stands=CrimsonPunch.smooth((since-(float)((d-tip)/reach)*.2f)/.06f)*gone;if(stands<=0)continue;
            var p=at.add(ahead.multiply(d-tip));block(p,.03f*stands,.03f*stands,.03f*stands,X,Y,Z,200,60);
        }
    }
    private static final Vec3d X=new Vec3d(1,0,0),Y=new Vec3d(0,1,0),Z=new Vec3d(0,0,1);
    /** A square's four sides, upright, across {@code ahead}. */
    private static void square(Vec3d at,float half,float thick,Vec3d side,Vec3d ahead,int light,int hot){
        if(half<=.005f||thick<=.001f)return;
        for(int s=-1;s<=1;s+=2){
            block(at.add(0,s*half,0),half+thick,thick,thick,side,Y,ahead,light,hot);
            block(at.add(side.multiply(s*half)),thick,half-thick,thick,side,Y,ahead,light,hot);
        }
    }
    /** A block about {@code at} (about the camera), so far to each side along each of three ways. */
    private static void block(Vec3d at,float x,float y,float z,Vec3d ax,Vec3d ay,Vec3d az,int light,int hot){
        var a=new Vector3f((float)ax.x*x,(float)ax.y*x,(float)ax.z*x);var b=new Vector3f((float)ay.x*y,(float)ay.y*y,(float)ay.z*y);var c=new Vector3f((float)az.x*z,(float)az.y*z,(float)az.z*z);
        for(int s=-1;s<=1;s+=2){face(at,a,b,c,s,light,hot);face(at,b,c,a,s,light,hot);face(at,c,a,b,s,light,hot);}
    }
    private static void face(Vec3d at,Vector3f out,Vector3f u,Vector3f v,int s,int light,int hot){
        float l=Math.max(1e-6f,out.length()),nx=s*out.x/l,ny=s*out.y/l,nz=s*out.z/l;
        for(int i=0;i<4;i++){
            int p=i==1||i==2?1:-1,q=i>1?1:-1;
            MARKS.vertex(at.x+s*out.x+p*u.x+q*v.x,at.y+s*out.y+p*u.y+q*v.y,at.z+s*out.z+p*u.z+q*v.z).texture(0,0).color(light,hot,255,255).normal(nx,ny,nz).next();
        }
    }

    // ───────────────────────────── without the picture (a shader pack, or a graphics error) ─────────────────────────────

    /** The phantoms alone, drawn as their bodies are, in crimson. */
    private static void plain(MinecraftClient mc,WorldRenderContext c,List<Track> all,float delta){
        if(c.consumers()==null)return;var camera=c.camera().getPos();var view=c.matrixStack().peek().getPositionMatrix();var turn=c.matrixStack().peek().getNormalMatrix();
        for(var t:all){
            if(t.ghost==null||t.there<.5f||t.failed)continue;
            float share=(float)(t.head-Math.floor(t.head));
            try{t.ghost.draw(mc,camera.subtract(t.parting(delta)),share,layer->new Red(c.consumers().getBuffer(layer),view,turn),p->{});phantoms++;}
            catch(Exception|LinkageError e){t.failed=true;CelestialFall.LOGGER.error("What will be is not shown any more",e);}
        }
    }
    private static final class Red implements VertexConsumer {
        private final VertexConsumer to;private final Matrix4f view;private final org.joml.Matrix3f turn;private final Vector3f at=new Vector3f();
        Red(VertexConsumer to,Matrix4f view,org.joml.Matrix3f turn){this.to=to;this.view=view;this.turn=turn;}
        @Override public VertexConsumer vertex(double x,double y,double z){view.transformPosition((float)x,(float)y,(float)z,at);to.vertex(at.x,at.y,at.z);return this;}
        @Override public VertexConsumer color(int r,int g,int b,int a){to.color(230,25,60,a);return this;}
        @Override public VertexConsumer texture(float u,float v){to.texture(u,v);return this;}
        @Override public VertexConsumer overlay(int u,int v){to.overlay(u,v);return this;}
        @Override public VertexConsumer light(int u,int v){to.light(u,v);return this;}
        @Override public VertexConsumer normal(float x,float y,float z){turn.transform(x,y,z,at);to.normal(at.x,at.y,at.z);return this;}
        @Override public void next(){to.next();}
        @Override public void fixedColor(int r,int g,int b,int a){}
        @Override public void unfixColor(){}
    }

    public static void release(){
        if(!RenderSystem.isOnRenderThread()){RenderSystem.recordRenderCall(CrimsonFuture::release);return;}
        if(picture!=null)picture.delete();if(world!=null)world.delete();picture=world=null;broken=false;
    }
    /** For the checks: what the last frame drew. */
    public static String describe(){return phantoms+" phantoms, "+left+" left on the way, "+blowsShown+" blows, "+blocks+" blocks"+(broken?" (broken)":"");}
}
