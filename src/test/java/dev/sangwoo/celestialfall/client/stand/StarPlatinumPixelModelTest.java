package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sangwoo.celestialfall.stand.StarPlatinumLook;
import dev.sangwoo.celestialfall.stand.StarPlatinumStance;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;
import net.minecraft.client.render.VertexConsumer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The files of Star Platinum's skin "픽셀" (2.164.0, StarPlatinumSkin.PIXEL) and how it is drawn: the body built from the
 * skin the user sent (user request: "이번에는 스타플래티넘"; asked and answered: "스킨으로만 추가", "골익 원본과 같게", "셋 다
 * 원작처럼 더하고 흩날리게"), tools/stand/import_star_platinum.py, on the skeleton its stances turn,
 * tools/stand/make_star_platinum_pixel.py.
 */
class StarPlatinumPixelModelTest {
    private JsonObject json(String path)throws Exception{
        try(var in=getClass().getResourceAsStream(path)){assertNotNull(in,path);return JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();}
    }
    private JsonObject geometry()throws Exception{return json("/assets/celestialfall/geo/entity/star_platinum_pixel.geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();}
    private Map<String,JsonObject> bones()throws Exception{
        var map=new HashMap<String,JsonObject>();for(var b:geometry().getAsJsonArray("bones"))map.put(b.getAsJsonObject().get("name").getAsString(),b.getAsJsonObject());return map;
    }
    private static GoldExperienceMesh mesh(){return GoldExperienceMesh.get(StarPlatinumSkin.PIXEL);}
    private static Matrix4f[] still(GoldExperienceMesh m){var p=new Matrix4f[m.bones.length];for(int i=0;i<p.length;i++)p[i]=new Matrix4f();return p;}
    private static Matrix3f[] normals(GoldExperienceMesh m){var p=new Matrix3f[m.bones.length];for(int i=0;i<p.length;i++)p[i]=new Matrix3f();return p;}
    private static boolean[] seen(GoldExperienceMesh m){var s=new boolean[m.bones.length];java.util.Arrays.fill(s,true);return s;}

    /** Every corner of every triangle is a vertex of the body, on the texture, its normal one long; every triangle painted. */
    @Test void everyVertexIsOnTheTextureAndEveryTriangleOnItsVertices()throws Exception{
        var m=mesh();var d=geometry().getAsJsonObject("description");java.awt.image.BufferedImage tex;
        try(var in=getClass().getResourceAsStream("/assets/celestialfall/textures/entity/star_platinum_pixel.png")){assertNotNull(in);tex=ImageIO.read(in);}
        assertEquals(tex.getWidth(),d.get("texture_width").getAsInt());assertEquals(tex.getHeight(),d.get("texture_height").getAsInt());
        for(int i:m.tri)assertTrue(i>=0&&i<m.vertices());
        for(float uv:m.uv)assertTrue(uv>=-1e-4f&&uv<=1+1e-4f,"a vertex off the texture: "+uv);
        for(int v=0;v<m.vertices();v++){float l=m.normal[v*3]*m.normal[v*3]+m.normal[v*3+1]*m.normal[v*3+1]+m.normal[v*3+2]*m.normal[v*3+2];assertEquals(1,l,1e-3,"normal "+v);}
        for(int t=0;t<m.tri.length/3;t++){
            float u=0,w=0;for(int c=0;c<3;c++){u+=m.uv[m.tri[t*3+c]*2]/3;w+=m.uv[m.tri[t*3+c]*2+1]/3;}
            int x=Math.min(tex.getWidth()-1,(int)(u*tex.getWidth())),y=Math.min(tex.getHeight()-1,(int)(w*tex.getHeight()));
            assertTrue((tex.getRGB(x,y)>>>24)>0,"triangle "+t+" on a bare texel ("+x+", "+y+")");
        }
    }
    /**
     * Each vertex goes with the skeleton's bones, its weights making one; every bone the stances turn is the skeleton's;
     * the mane, the scarf's end and the loincloth carry the body that sways on them (StarPlatinumMotion goes by their
     * names, as the original's).
     */
    @Test void itsBonesAreTheSkeletonsAndTheStancesAndItsSwayingPartsCarryIt()throws Exception{
        var m=mesh();var bones=bones();
        assertEquals(bones.size(),m.bones.length,"the body's bones are the skeleton's");
        float[] carried=new float[m.bones.length];
        for(int v=0;v<m.vertices();v++){
            float sum=0;for(int k=0;k<4;k++){int b=m.bone[v*4+k];float w=m.weight[v*4+k];if(b>=0){sum+=w;carried[b]+=w;}}
            assertEquals(1,sum,1e-3,"vertex "+v);
        }
        var stances=StarPlatinumPoses.class;assertNotNull(stances);
        var poses=json("/assets/celestialfall/stands/star_platinum_pixel_poses.json");
        for(String stance:StarPlatinumStance.NAMES){
            assertTrue(poses.has(stance),stance);
            for(var b:poses.getAsJsonObject(stance).keySet())assertTrue(bones.containsKey(b),stance+": "+b);
        }
        Set<String> swaying=new HashSet<>();
        for(int i=0;i<m.bones.length;i++){
            String b=m.bones[i];
            if(b.startsWith("hair_")||b.startsWith("scarf_tail")||b.startsWith("cloth_"))if(carried[i]>20)swaying.add(b.replaceAll("_\\d+$",""));
        }
        assertTrue(swaying.contains("scarf_tail"),"the scarf's end sways: "+swaying);
        assertTrue(swaying.contains("cloth_front")&&swaying.contains("cloth_back"),"the loincloth sways: "+swaying);
        assertTrue(swaying.stream().filter(b->b.startsWith("hair_")).count()>=15,"the mane's locks sway: "+swaying);
        // (the fingers move only as the renderer stretches them, as the original's)
        for(String b:m.bones)if(!b.endsWith("_finger"))assertNotEquals(StarPlatinumMotion.STILL,StarPlatinumMotion.of(b).kind(),"a bone with no motion: "+b);
    }
    /** Its head's top (the skin's, under the mane) is as tall as the original's under its hair: 2.0 blocks at its size. */
    @Test void itsHeadIsAsTallAsTheOriginalsAndItsManeRisesOverIt(){
        var m=mesh();int head=m.bone("head");
        float top=0,mane=0,low=Float.MAX_VALUE;
        for(int v=0;v<m.vertices();v++){
            float y=m.pos[v*3+1];low=Math.min(low,y);
            boolean hair=false,onHead=false;
            for(int k=0;k<4;k++){int b=m.bone[v*4+k];if(b<0||m.weight[v*4+k]<=0)continue;if(m.bones[b].startsWith("hair_"))hair=true;if(b==head)onHead=true;}
            if(hair)mane=Math.max(mane,y);else if(onHead)top=Math.max(top,y);
        }
        assertEquals(0,low,1e-3,"its soles at its feet");
        // 32.5 units of the skin's head (16 to a block), drawn at its size
        assertEquals(2.0,top*StarPlatinumSkin.PIXEL.scale,.05,"its head's top, blocks");
        assertTrue(mane*StarPlatinumSkin.PIXEL.scale>top*StarPlatinumSkin.PIXEL.scale+.25,"the mane rises over its head");
    }
    /**
     * A vertex that goes with one bone alone is moved by that bone's matrix itself: the Star Finger's fingers, stretched
     * along their length to where they strike, keep their width (a dual quaternion's one size would swell them).
     */
    @Test void aFingerStretchedAlongItsLengthKeepsItsWidth(){
        var m=mesh();int finger=m.bone("right_finger");assertTrue(finger>=0);
        var poses=still(m);var normals=normals(m);var seen=seen(m);
        // the finger stretched ten times along y about its root
        float rx=-5.5f/16,ry=12f/16,rz=-.725f/16;
        poses[finger]=new Matrix4f().translate(rx,ry,rz).scale(1,10,1).translate(-rx,-ry,-rz);
        normals[finger]=new Matrix3f().scale(1,.1f,1);
        m.skin(poses,normals,seen);
        float minX=Float.MAX_VALUE,maxX=-Float.MAX_VALUE,minY=Float.MAX_VALUE,maxY=-Float.MAX_VALUE,minZ=Float.MAX_VALUE,maxZ=-Float.MAX_VALUE;int n=0;
        for(int v=0;v<m.vertices();v++){
            boolean only=true,with=false;
            for(int k=0;k<4;k++){int b=m.bone[v*4+k];if(b<0||m.weight[v*4+k]<=0)continue;if(b==finger)with=true;else only=false;}
            if(!with||!only)continue;n++;
            minX=Math.min(minX,m.x(v));maxX=Math.max(maxX,m.x(v));minY=Math.min(minY,m.y(v));maxY=Math.max(maxY,m.y(v));minZ=Math.min(minZ,m.z(v));maxZ=Math.max(maxZ,m.z(v));
        }
        assertTrue(n>0,"the fingers' vertices go with their bone alone");
        // two fingers side by side, three quarters of a unit thick and a unit and three quarters across (with the gap)
        assertEquals(.75/16,maxX-minX,.003,"their thickness, unchanged");
        assertEquals(1.75/16,maxZ-minZ,.003,"the two fingers across, unchanged");
        assertEquals(30/16.,maxY-minY,.01,"their length, ten times three units");
    }
    /** The fingers are drawn only while their bone shows; an afterimage of the arms skins and draws only the arms. */
    @Test void theFingersShowOnlyWhenTheyAreOutAndTheArmsAloneForAnAfterimage(){
        var m=mesh();m.skin(still(m),normals(m),seen(m));
        var all=new Count();m.draw(all,0,0,1,1,1,1,false,1,1,true);
        var hidden=new Count();m.draw(hidden,0,0,1,1,1,1,false,1,1,false);
        var arms=new Count();m.draw(arms,0,0,1,1,1,1,true,1,1,true);
        assertTrue(all.n>hidden.n,"the fingers' triangles");
        assertTrue(arms.n>0&&arms.n<hidden.n/3,"the arms alone: "+arms.n+" of "+hidden.n);
        // the arms' vertices skinned alone are where the whole body's skinning puts them
        var poses=still(m);int arm=m.bone("right_arm");poses[arm]=new Matrix4f().rotateX(.6f);
        m.skin(poses,normals(m),seen(m));
        float[] whole=new float[m.vertices()*3];for(int v=0;v<m.vertices();v++){whole[v*3]=m.x(v);whole[v*3+1]=m.y(v);whole[v*3+2]=m.z(v);}
        m.skin(still(m),normals(m),seen(m));m.skin(poses,normals(m),seen(m),true);
        int checked=0;
        for(int t=0;t<m.tri.length/3;t++)if(m.part[t]==GoldExperienceMesh.RIGHT_ARM)for(int c=0;c<3;c++){
            int v=m.tri[t*3+c];checked++;
            assertEquals(whole[v*3],m.x(v),1e-5);assertEquals(whole[v*3+1],m.y(v),1e-5);assertEquals(whole[v*3+2],m.z(v),1e-5);
        }
        assertTrue(checked>0);
    }
    /** Every stance blends from any other without a bone leaping in a frame at 60 frames a second (the skin's poses). */
    @Test void itsStancesCrossfadeWithoutALeap(){
        var poses=new StarPlatinumPoses(StarPlatinumSkin.PIXEL);var look=new StarPlatinumLook();
        var names=mesh().bones;float[] p=new float[6];
        int[] stances={StarPlatinumStance.IDLE,StarPlatinumStance.HERO,StarPlatinumStance.SUMMON};
        for(int a:stances)for(int b:stances){
            if(a==b)continue;
            float[][] last=null;
            for(int f=0;f<=36;f++){
                float k=StarPlatinumStance.crossfade(f/60f*20);
                look.only(a);look.weights[a]=1-k;look.weights[b]=k;
                float[][] now=new float[names.length][];
                for(int i=0;i<names.length;i++){poses.pose(names[i],look,1.0,p);now[i]=p.clone();}
                if(last!=null)for(int i=0;i<names.length;i++)for(int c=0;c<3;c++)
                    assertTrue(Math.abs(StarPlatinumPoses.wrap(now[i][c]-last[i][c]))<14,a+" to "+b+" frame "+f+": "+names[i]+" turns "+(now[i][c]-last[i][c]));
                last=now;
            }
        }
    }
    private static final class Count implements VertexConsumer {
        int n;
        @Override public VertexConsumer vertex(double x,double y,double z){return this;}
        @Override public VertexConsumer color(int r,int g,int b,int a){return this;}
        @Override public VertexConsumer texture(float u,float v){return this;}
        @Override public VertexConsumer overlay(int u,int v){return this;}
        @Override public VertexConsumer light(int u,int v){return this;}
        @Override public VertexConsumer normal(float x,float y,float z){return this;}
        @Override public void next(){}
        @Override public void fixedColor(int r,int g,int b,int a){}
        @Override public void unfixColor(){}
        @Override public void vertex(float x,float y,float z,float red,float green,float blue,float alpha,float u,float v,int overlay,int light,float nx,float ny,float nz){n++;}
    }
}
