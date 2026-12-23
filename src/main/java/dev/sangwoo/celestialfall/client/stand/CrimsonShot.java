package dev.sangwoo.celestialfall.client.stand;

import com.mojang.blaze3d.systems.RenderSystem;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * A body as it is at one moment, taken down whole (2.239.0): every face its own renderers draw of it, its stand's too, about
 * a place in the world ({@link #anchor}), kept on the graphics card. So a moment of the time to come is drawn once by the
 * body's renderers, however long it hangs in the air after ({@link CrimsonFuture}).
 */
final class CrimsonShot {
    /** Its faces of one picture. */
    private static final class Share{int texture;VertexBuffer buffer;}
    private final ArrayList<Share> shares=new ArrayList<>();private int used;
    /** The place it is about, where its feet are, and the way it faces. */
    Vec3d anchor=Vec3d.ZERO,feet=Vec3d.ZERO;float yaw;

    boolean empty(){return used==0;}
    void close(){for(var s:shares)s.buffer.close();shares.clear();used=0;}

    /**
     * Draws it as {@code program} (crimson_future) shows it: as solid as {@code solid}, {@code left} of it there, glowing
     * {@code hot}; if {@code about} is given, only {@code arm}, which strikes with what is there: {@code limb} blocks of it.
     */
    void draw(ShaderProgram program,Matrix4f view,Vec3d camera,Matrix4f projection,float solid,float left,float hot,Vec3d about,float limb,CrimsonTrail.Arm arm){
        if(used==0||left<=0||solid<=0)return;
        var m=new Matrix4f(view).translate((float)(anchor.x-camera.x),(float)(anchor.y-camera.y),(float)(anchor.z-camera.z));
        double r=Math.toRadians(yaw);
        set(program,"Feet",(float)(feet.x-anchor.x),(float)(feet.y-anchor.y),(float)(feet.z-anchor.z));set(program,"Turn",(float)Math.cos(r),(float)Math.sin(r));set(program,"Look",solid,left,hot,1);
        if(about==null)set(program,"Limb",0,0,0,0);
        else{
            Vec3d o=about.add(arm.from()).subtract(anchor);set(program,"Limb",(float)o.x,(float)o.y,(float)o.z,limb);
            set(program,"Arm",(float)arm.back().x,(float)arm.back().y,(float)arm.back().z,arm.thick());set(program,"Widens",arm.widens());
        }
        for(int i=0;i<used;i++){
            var s=shares.get(i);RenderSystem.setShaderTexture(0,s.texture);s.buffer.bind();s.buffer.draw(m,projection,program);
        }
        VertexBuffer.unbind();
    }
    static void set(ShaderProgram program,String name,float... v){
        GlUniform u=program.getUniform(name);if(u==null)return;
        switch(v.length){case 1->u.set(v[0]);case 2->u.set(v[0],v[1]);case 3->u.set(v[0],v[1],v[2]);default->u.set(v[0],v[1],v[2],v[3]);}
    }

    // ───────────────────────────── taking one down ─────────────────────────────

    private static final int NONE=0,SOLID=1,LIGHT=2;
    private static final Map<RenderLayer,Integer> KINDS=new IdentityHashMap<>();
    /** What of a body a layer draws: its faces, light laid over it (its eyes; the flying arms of a rush are only that), or nothing of it (a name, a glint, a beam). */
    private static int kind(RenderLayer layer){
        var known=KINDS.get(layer);if(known!=null)return known;
        if(KINDS.size()>1024)KINDS.clear();
        int is=layer.getVertexFormat()!=VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL||layer.getDrawMode()!=VertexFormat.DrawMode.QUADS?NONE
            :layer.toString().startsWith("RenderType[eyes")||layer.toString().startsWith("RenderLayer[eyes")?LIGHT:SOLID;
        KINDS.put(layer,is);return is;
    }
    static final VertexConsumer NOTHING=new VertexConsumer(){
        @Override public VertexConsumer vertex(double x,double y,double z){return this;}
        @Override public VertexConsumer color(int r,int g,int b,int a){return this;}
        @Override public VertexConsumer texture(float u,float v){return this;}
        @Override public VertexConsumer overlay(int u,int v){return this;}
        @Override public VertexConsumer light(int u,int v){return this;}
        @Override public VertexConsumer normal(float x,float y,float z){return this;}
        @Override public void next(){}
        @Override public void vertex(float x,float y,float z,float r,float g,float b,float a,float u,float v,int overlay,int light,float nx,float ny,float nz){}
        @Override public void fixedColor(int r,int g,int b,int a){}
        @Override public void unfixColor(){}
    };
    /** One in so many corners of a body is followed on its way ({@link Eye#spots}). */
    private static final int EVERY=12;

    /**
     * What a body's renderers draw into to be taken down (CrimsonGhost.draw): its faces, and, whether they are kept or not,
     * where some of its corners are, always the same ones in the same order. So where a fist, a foot or the point of a
     * sword goes from one moment to the next can be followed, whatever the body is.
     */
    static final class Eye implements VertexConsumerProvider,CrimsonGhost.Parts {
        private final Map<RenderLayer,Taker> takers=new IdentityHashMap<>();private final ArrayList<Taker> pool=new ArrayList<>();private int used;
        private int part;private boolean faces;
        /** x, y, z about the anchor of the body's own corners followed, and of its stand's. */
        final FloatArrayList[] spots={new FloatArrayList(),new FloatArrayList()};private final int[] seen=new int[3];
        /** Begins taking one down: {@code faces}: to be drawn, not only followed. */
        Eye open(boolean faces){this.faces=faces;takers.clear();used=0;part=CrimsonGhost.BODY;for(var s:spots)s.clear();java.util.Arrays.fill(seen,0);return this;}
        @Override public void next(int part){this.part=part;takers.clear();}
        @Override public VertexConsumer getBuffer(RenderLayer layer){
            int kind=kind(layer);if(kind==NONE||kind==LIGHT&&part!=CrimsonGhost.ARMS)return NOTHING;
            var t=takers.get(layer);if(t!=null)return t;
            if(used==pool.size())pool.add(new Taker(this));
            t=pool.get(used++);t.layer=layer;t.of=part;t.plain();
            if(faces)t.out.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_TEXTURE_COLOR_NORMAL);
            takers.put(layer,t);return t;
        }
        /** ... and keeps what was drawn as {@code shot}. */
        void keep(CrimsonShot shot,Vec3d anchor,Vec3d feet,float yaw){
            shot.used=0;shot.anchor=anchor;shot.feet=feet;shot.yaw=yaw;
            for(int i=0;i<used;i++){
                var t=pool.get(i);if(!t.out.isBuilding())continue;
                var built=t.out.endNullable();if(built==null)continue;
                t.layer.startDrawing();int texture=RenderSystem.getShaderTexture(0);t.layer.endDrawing();
                if(shot.used==shot.shares.size()){var s=new Share();s.buffer=new VertexBuffer(VertexBuffer.Usage.DYNAMIC);shot.shares.add(s);}
                var s=shot.shares.get(shot.used++);s.texture=texture;s.buffer.bind();s.buffer.upload(built);
            }
            VertexBuffer.unbind();
        }
        /** Lets go of what was drawn and not kept. */
        void drop(){for(int i=0;i<used;i++){var o=pool.get(i).out;if(o.isBuilding()){var b=o.endNullable();if(b!=null)b.release();}}used=0;takers.clear();}
    }
    private static final class Taker implements VertexConsumer {
        private final Eye eye;final BufferBuilder out=new BufferBuilder(1<<16);RenderLayer layer;int of;
        private float x,y,z,u,v,nx,ny,nz;private int r=255,g=255,b=255,a=255;private boolean fixed;private int fr,fg,fb,fa;
        Taker(Eye eye){this.eye=eye;}
        void plain(){r=g=b=a=255;fixed=false;}
        @Override public VertexConsumer vertex(double x,double y,double z){this.x=(float)x;this.y=(float)y;this.z=(float)z;return this;}
        @Override public VertexConsumer color(int r,int g,int b,int a){this.r=r;this.g=g;this.b=b;this.a=a;return this;}
        @Override public VertexConsumer texture(float u,float v){this.u=u;this.v=v;return this;}
        @Override public VertexConsumer overlay(int u,int v){return this;}
        @Override public VertexConsumer light(int u,int v){return this;}
        @Override public VertexConsumer normal(float x,float y,float z){nx=x;ny=y;nz=z;return this;}
        @Override public void next(){take();}
        @Override public void vertex(float x,float y,float z,float r,float g,float b,float a,float u,float v,int overlay,int light,float nx,float ny,float nz){
            this.x=x;this.y=y;this.z=z;this.u=u;this.v=v;this.nx=nx;this.ny=ny;this.nz=nz;
            this.r=(int)(r*255);this.g=(int)(g*255);this.b=(int)(b*255);this.a=(int)(a*255);take();
        }
        @Override public void fixedColor(int r,int g,int b,int a){fixed=true;fr=r;fg=g;fb=b;fa=a;}
        @Override public void unfixColor(){fixed=false;}
        private void take(){
            if(of<CrimsonGhost.ARMS&&eye.seen[of]++%EVERY==0){var s=eye.spots[of];s.add(x);s.add(y);s.add(z);}
            if(!eye.faces)return;
            int cr=fixed?fr:r,cg=fixed?fg:g,cb=fixed?fb:b,ca=fixed?fa:a;
            // how light its own dye has it, and how solid that part is laid (a rush's arms: less)
            int light=Math.max(0,Math.min(255,Math.round(cr*.32f+cg*.5f+cb*.18f)));
            out.vertex(x,y,z).texture(u,v).color(light,0,of==CrimsonGhost.ARMS?190:255,Math.max(0,Math.min(255,ca))).normal(nx,ny,nz).next();
        }
    }
}
