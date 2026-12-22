package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** (2.232.0) What a phantom of a stand's body is drawn from (StandPhantoms, GoldExperienceMesh.drawPhantom, the shaders stand_phantom and stand_phantom_lay). */
class StandPhantomsTest {
    private record Corner(float x,float y,float z,float a,int overlay,int light){}
    private static final class Corners implements net.minecraft.client.render.VertexConsumer {
        final ArrayList<Corner> seen=new ArrayList<>();
        @Override public net.minecraft.client.render.VertexConsumer vertex(double x,double y,double z){return this;}
        @Override public net.minecraft.client.render.VertexConsumer color(int r,int g,int b,int a){return this;}
        @Override public net.minecraft.client.render.VertexConsumer texture(float u,float v){return this;}
        @Override public net.minecraft.client.render.VertexConsumer overlay(int u,int v){return this;}
        @Override public net.minecraft.client.render.VertexConsumer light(int u,int v){return this;}
        @Override public net.minecraft.client.render.VertexConsumer normal(float x,float y,float z){return this;}
        @Override public void next(){}
        @Override public void fixedColor(int r,int g,int b,int a){}
        @Override public void unfixColor(){}
        @Override public void vertex(float x,float y,float z,float r,float g,float b,float a,float u,float v,int overlay,int light,float nx,float ny,float nz){seen.add(new Corner(x,y,z,a,overlay,light));}
    }
    /** Each corner says where on the body it is at rest, just inside the block it bounds (the shader reads 128 to a unit), and which are its eyes'. */
    @Test void everyCornerSaysWhereOnTheBodyItIs(){
        var m=KingCrimsonRenderer.mesh();int n=m.bones.length;
        var p=new org.joml.Matrix4f[n];var q=new org.joml.Matrix3f[n];var seen=new boolean[n];
        for(int i=0;i<n;i++){p[i]=new org.joml.Matrix4f();q[i]=new org.joml.Matrix3f();seen[i]=true;}
        m.skin(p,q,seen);
        var out=new Corners();m.drawPhantom(out,.8f,.03f,.157f,.5f);
        assertEquals(m.quads()*4,out.seen.size(),"the whole body");
        for(int c=0;c<out.seen.size();c++){
            var o=out.seen.get(c);int v=m.quad[c];
            // as the game puts them in the buffer (two shorts each) and the shader reads them (signed)
            float x=(short)(o.overlay&0xffff)/128f,y=(short)(o.overlay>>16&0xffff)/128f,z=(short)(o.light&0xffff)/128f;
            float[] at={x-o.x*16,y-o.y*16,z-o.z*16};
            for(int i=0;i<3;i++)assertEquals(-m.normal[v*3+i]*GoldExperienceMesh.INSIDE*16,at[i],.01,"corner "+c);
            assertEquals(m.quadShines[c/4]?1:0,o.light>>16&0xffff);assertEquals(.5f,o.a);
        }
    }
    /** How far a depth is, from the game's near plane to its far one. */
    @Test void theLensSaysHowFarADepthIs(){
        float near=.05f,far=768;float[] l=StandPhantoms.lens(near,far);
        var view=new org.joml.Matrix4f().setPerspective(1.2f,1.7f,near,far);
        for(float d:new float[]{near,.3f,2,7.5f,40,far}){
            var v=view.transform(new org.joml.Vector4f(0,0,-d,1));double depth=v.z/(double)v.w*.5+.5;
            assertEquals(d,l[1]/(depth*2-1+l[0]),d*.01,"at "+d);
        }
    }
    /** They are laid only where on the screen they can be, and on all of it when one is beside the camera. */
    @Test void theyAreLaidWhereTheyAre(){
        var view=new org.joml.Matrix4f().setPerspective(1.2f,1.7f,.05f,768);
        float[] box={-.5f,-1,-4.4f,.4f,1,-3.6f},at=StandPhantoms.frame(box,view,.02f,.03f);
        for(float x:new float[]{-.5f,.1f,.4f})for(float y:new float[]{-1,0,1})for(float z:new float[]{-4.4f,-3.6f}){
            var p=view.transform(new org.joml.Vector4f(x,y,z,1));
            assertTrue(p.x/p.w-.0199f>=at[0]&&p.x/p.w+.0199f<=at[2]&&p.y/p.w-.0299f>=at[1]&&p.y/p.w+.0299f<=at[3],"all of it, and round it");
        }
        assertTrue(at[2]-at[0]<.4&&at[3]-at[1]<1,"and no more: "+java.util.Arrays.toString(at));
        assertArrayEquals(new float[]{-1,-1,1,1},StandPhantoms.frame(new float[]{-1,-1,-2,1,1,.5f},view,0,0),0);
        assertEquals(-1,StandPhantoms.frame(new float[]{-9,-1,-4,0,1,-3},view,0,0)[0],0,"no further than the screen");
    }
    /** The shaders' files are there, and what they ask the game for is declared to it. */
    @Test void theShadersDeclareWhatTheyUse()throws Exception{
        var given=Set.of("ModelViewMat","ProjMat","FogStart","FogEnd","FogColor","ColorModulator","Lens","Glow");
        for(String name:new String[]{"stand_phantom","stand_phantom_lay"}){
            var spec=JsonParser.parseString(read(name+".json")).getAsJsonObject();var declared=new HashSet<String>();
            for(var u:spec.getAsJsonArray("uniforms"))declared.add(u.getAsJsonObject().get("name").getAsString());
            for(var s:spec.getAsJsonArray("samplers"))declared.add(s.getAsJsonObject().get("name").getAsString());
            assertEquals("celestialfall:"+name,spec.get("vertex").getAsString());assertEquals("celestialfall:"+name,spec.get("fragment").getAsString());
            for(String file:new String[]{name+".vsh",name+".fsh"}){
                var uses=Pattern.compile("uniform\\s+\\w+\\s+(\\w+)\\s*;").matcher(read(file));
                while(uses.find()){assertTrue(declared.contains(uses.group(1)),file+" uses "+uses.group(1));assertTrue(uses.group(1).startsWith("Sampler")||given.contains(uses.group(1)));}
            }
        }
        // the phantoms' own picture is painted over, not mixed: the game's blending off
        var blend=JsonParser.parseString(read("stand_phantom.json")).getAsJsonObject().getAsJsonObject("blend");
        assertEquals("one",blend.get("srcrgb").getAsString());assertEquals("zero",blend.get("dstrgb").getAsString());
    }
    private static String read(String file)throws Exception{
        try(var in=StandPhantomsTest.class.getResourceAsStream("/assets/celestialfall/shaders/core/"+file)){assertNotNull(in,file);return new String(in.readAllBytes(),StandardCharsets.UTF_8);}
    }
}
