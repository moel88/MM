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
 * The files of Star Platinum's skin "픽셀" (StarPlatinumSkin.PIXEL) and how it is drawn: the body built from the skin the user
 * sent (2.164.0, user request: "이번에는 스타플래티넘"; asked and answered: "골익 원본과 같게", "셋 다 원작처럼 더하고
 * 흩날리게"), its own look from 2.166.0 to 2.226.2 and a skin of it since the own look was sculpted anew (2.227.0,
 * StarPlatinumModelTest). tools/stand/import_star_platinum_pixel.py, on the skeleton its stances turn,
 * tools/stand/make_star_platinum.py star_platinum_pixel.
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
        // every stance, its acts at rest too (they were its own look's when this was it; no skin plays them)
        for(String stance:StarPlatinumStance.NAMES){
            assertTrue(poses.has(stance),stance);
            for(var b:poses.getAsJsonObject(stance).keySet())assertTrue(bones.containsKey(b),stance+": "+b);
        }
        // its acts at rest turn the stance at rest where it floats, not lifted as its fighting stances are
        var resting=poses.getAsJsonObject("idle").getAsJsonObject("root").getAsJsonArray("pos");
        for(String act:StarPlatinumStance.ORIGINAL_ONLY){
            var at=poses.getAsJsonObject(act).getAsJsonObject("root").getAsJsonArray("pos");
            for(int i=0;i<3;i++)assertEquals(resting.get(i).getAsDouble(),at.get(i).getAsDouble(),1e-6,act+" floats where it rests");
        }
        Set<String> swaying=new HashSet<>();
        for(int i=0;i<m.bones.length;i++){
            String b=m.bones[i];
            if(b.startsWith("hair_")||b.startsWith("scarf_tail")||b.startsWith("cloth_"))if(carried[i]>20)swaying.add(b.replaceAll("_\\d+$",""));
        }
        assertTrue(swaying.contains("scarf_tail"),"the scarf's end sways: "+swaying);
        assertTrue(swaying.contains("cloth_front")&&swaying.contains("cloth_back"),"the loincloth sways: "+swaying);
        assertTrue(swaying.stream().filter(b->b.startsWith("hair_")).count()>=15,"the mane's locks sway: "+swaying);
        // (the fingers move only as the renderer stretches them, as the box-built figure's; the eyelids as the model lowers them)
        for(String b:m.bones)if(!b.endsWith("_finger")&&!b.endsWith("_lid"))assertNotEquals(StarPlatinumMotion.STILL,StarPlatinumMotion.of(b).kind(),"a bone with no motion: "+b);
    }
    /**
     * Its face (user request: "눈이 너무 커"; asked with three drafts in the game and answered: "A: 가로 2 × 세로 1"): the
     * head's front painted four texels a pixel at the texture's (0, 64), the skin's face as it is but its eyes, two of the
     * skin's pixels wide and one high (the white outside, the green inside) where its two-pixel-square eyes were, their
     * middles kept; the head's front drawn from it (2.165.0: but where the tiara's and the hair's raised blocks hide it).
     */
    @Test void itsEyesAreTwoPixelsWideAndOneHighOnAFacePaintedFourTexelsAPixel()throws Exception{
        java.awt.image.BufferedImage tex;
        try(var in=getClass().getResourceAsStream("/assets/celestialfall/textures/entity/star_platinum_pixel.png")){assertNotNull(in);tex=ImageIO.read(in);}
        int fx=0,fy=64,k=4;
        for(int y=0;y<8*k;y++)for(int x=0;x<8*k;x++)assertEquals(255,tex.getRGB(fx+x,fy+y)>>>24,"the face painted at ("+x+", "+y+")");
        // the skin's eye rows, its fifth and sixth (texels 20 to 27 of the face): what is light there and what is green
        Set<String> light=new HashSet<>(),green=new HashSet<>();
        for(int y=5*k;y<7*k;y++)for(int x=0;x<8*k;x++){
            int c=tex.getRGB(fx+x,fy+y),r=c>>16&255,g=c>>8&255,b=c&255;
            if(r>150&&g>150&&b>150)light.add(x+","+y);else if(g>r+30&&g>=b)green.add(x+","+y);
        }
        // each eye a pixel high (rows 22 to 25, the middle of the two) and two wide: its white the outer pixel, its green the inner
        Set<String> whites=new HashSet<>(),greens=new HashSet<>();
        for(int y=22;y<26;y++)for(int i=0;i<4;i++){whites.add((4+i)+","+y);whites.add((24+i)+","+y);greens.add((8+i)+","+y);greens.add((20+i)+","+y);}
        assertEquals(whites,light,"the eyes' whites");
        assertEquals(greens,green,"the eyes' green");
        // the head's front drawn from the face, all of it (its triangles' area on the texture, in texels)
        var m=mesh();int head=m.bone("head");double area=0;int on=0;
        for(int t=0;t<m.tri.length/3;t++){
            float[] u=new float[3],v=new float[3];
            for(int c=0;c<3;c++){u[c]=m.uv[m.tri[t*3+c]*2]*tex.getWidth();v[c]=m.uv[m.tri[t*3+c]*2+1]*tex.getHeight();}
            float cu=(u[0]+u[1]+u[2])/3,cv=(v[0]+v[1]+v[2])/3;
            if(cu<fx||cu>fx+8*k||cv<fy||cv>fy+8*k)continue;
            on++;area+=Math.abs((u[1]-u[0])*(v[2]-v[0])-(u[2]-u[0])*(v[1]-v[0]))/2;
            for(int c=0;c<3;c++){
                int w=m.tri[t*3+c];boolean withHead=false;
                for(int j=0;j<4;j++)if(m.bone[w*4+j]==head&&m.weight[w*4+j]>.99f)withHead=true;
                assertTrue(withHead,"the face goes with the head");
            }
        }
        assertTrue(on>0,"the head's front drawn from the face");
        // (2.165.0) drawn once at most, its top (under the tiara's and the hair's raised blocks, which hide it) left out;
        // the eyes and all below them drawn
        assertTrue(area<=8*k*8*k+1,"the face drawn once: "+area);
        for(String e:whites.stream().map(x->x).collect(java.util.stream.Collectors.toList())){
            int x=Integer.parseInt(e.split(",")[0]),y=Integer.parseInt(e.split(",")[1]);
            assertTrue(onFace(m,tex,fx+x+.5f,fy+y+.5f),"an eye's white drawn at ("+x+", "+y+")");
        }
        for(int y=5*k;y<8*k;y++)for(int x=0;x<8*k;x++)assertTrue(onFace(m,tex,fx+x+.5f,fy+y+.5f),"the face below its eyes' top drawn at ("+x+", "+y+")");
    }
    /** Whether a texel's middle of the texture (u, v in texels) is under one of the body's triangles. */
    private static boolean onFace(GoldExperienceMesh m,java.awt.image.BufferedImage tex,float pu,float pv){
        for(int t=0;t<m.tri.length/3;t++){
            float[] u=new float[3],v=new float[3];
            for(int c=0;c<3;c++){u[c]=m.uv[m.tri[t*3+c]*2]*tex.getWidth();v[c]=m.uv[m.tri[t*3+c]*2+1]*tex.getHeight();}
            float d=(u[1]-u[0])*(v[2]-v[0])-(u[2]-u[0])*(v[1]-v[0]);
            if(Math.abs(d)<1e-6f)continue;
            float l1=((u[1]-pu)*(v[2]-pv)-(u[2]-pu)*(v[1]-pv))/d,l2=((u[2]-pu)*(v[0]-pv)-(u[0]-pu)*(v[2]-pv))/d,l3=1-l1-l2;
            if(l1>=-1e-4f&&l2>=-1e-4f&&l3>=-1e-4f)return true;
        }
        return false;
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
    /**
     * (2.165.0) The light baked into it (the fingers, hidden in the fist until they are stretched out, none) and the skin's
     * places no part uses bare; its legs apart (a groove down the middle before the thighs).
     */
    @Test void itsCrevicesAreShadedItsUnusedSkinBareAndItsLegsApart()throws Exception{
        var m=mesh();int finger=m.bone("right_finger"),right=m.bone("right_lid"),left=m.bone("left_lid");
        for(int v=0;v<m.vertices();v++){
            float k=m.shade[v];assertTrue(k>=.25f&&k<=1f,"a shade "+k);
            if(m.bone[v*4]==finger&&m.weight[v*4]>.99f)assertEquals(1f,k,"a finger's vertex");
            if((m.bone[v*4]==right||m.bone[v*4]==left)&&m.weight[v*4]>.99f)assertEquals(1f,k,"an eyelid's vertex: neither shaded nor shading");
        }
        double[] share=GoldExperiencePixelModelTest.shares(m);
        assertTrue(share[0]>.1&&share[1]>.03&&share[1]<.7,"open "+share[0]+", in crevices "+share[1]+" (by area)");
        assertEquals(m.tri.length/3,m.quads()*2,"quads, each two triangles");
        assertTrue(m.vertices()<56000&&m.quads()<22000,"still light to draw: "+m.vertices()+" vertices, "+m.quads()+" quads");
        var tex=javax.imageio.ImageIO.read(StarPlatinumPixelModelTest.class.getResourceAsStream("/assets/celestialfall/textures/entity/star_platinum_pixel.png"));
        var used=GoldExperiencePixelModelTest.used(new int[][]{{0,0,8,8,8},{32,0,8,8,8},{16,16,8,12,4},{16,32,8,12,4},{40,16,3,12,4},{40,32,3,12,4},
            {32,48,3,12,4},{48,48,3,12,4},{0,16,4,12,4},{0,32,4,12,4},{16,48,4,12,4},{0,48,4,12,4}});
        for(int y=0;y<64;y++)for(int x=0;x<64;x++)if(!used[y][x])assertEquals(0,tex.getRGB(x,y)>>>24,"a texel no part uses: "+x+", "+y);
        float groove=0,plates=1;
        for(int v=0;v<m.vertices();v++){
            float x=-m.pos[v*3]*16,y=m.pos[v*3+1]*16,z=m.pos[v*3+2]*16;
            if(y<1||y>4||m.normal[v*3+2]>-.9f)continue;
            if(Math.abs(x)<.6f)groove=Math.max(groove,z);else if(Math.abs(x)>1.4f&&Math.abs(x)<2.6f)plates=Math.min(plates,z);
        }
        assertTrue(groove-plates>=.2f,"the groove sunk under the plates: "+groove+" against "+plates);
    }
    /**
     * The fingers and (2.166.0) each eyelid are drawn only while their own bone shows; an afterimage of the arms skins and
     * draws only the arms.
     */
    @Test void theFingersShowOnlyWhenTheyAreOutAndTheArmsAloneForAnAfterimage(){
        var m=mesh();m.skin(still(m),normals(m),seen(m));
        int finger=m.bone("right_finger"),right=m.bone("right_lid"),left=m.bone("left_lid");
        var all=new Count();m.draw(all,0,0,1,1,1,1,false,1,1,seen(m));
        var none=seen(m);none[finger]=none[right]=none[left]=false;
        var hidden=new Count();m.draw(hidden,0,0,1,1,1,1,false,1,1,none);
        var arms=new Count();m.draw(arms,0,0,1,1,1,1,true,1,1,seen(m));
        assertTrue(all.n>hidden.n,"the fingers' and the eyelids' triangles");
        var oneLid=none.clone();oneLid[right]=true;
        var lid=new Count();m.draw(lid,0,0,1,1,1,1,false,1,1,oneLid);
        var fingers=none.clone();fingers[finger]=true;
        var out=new Count();m.draw(out,0,0,1,1,1,1,false,1,1,fingers);
        assertTrue(lid.n>hidden.n&&lid.n<all.n,"one eyelid by its own bone: "+(lid.n-hidden.n));
        assertTrue(out.n>lid.n,"the fingers by theirs, more of them than of an eyelid");
        assertEquals(all.n-hidden.n,(lid.n-hidden.n)*2+(out.n-hidden.n),"two eyelids alike and the fingers make up the rest");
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
    /**
     * (2.166.0) Its upper eyelids (user request: "스타플래티나는 표정이나 그런거", on its own look since "픽셀을 원본으로
     * 교체"): a bone of the head over each eye, its pivot at the plate's top edge, the plate wholly its, lying just before
     * the face (no further out than a pixel's tenth) over the whole of its two-pixel eye and no lower than a little under it.
     */
    @Test void anEyelidLiesJustBeforeEachEyeHangingFromItsTop()throws Exception{
        var m=mesh();var bones=bones();
        // the eyes: two pixels wide and one high from 26.5 units down to 25.5 (the face's texels 22 to 26), the right
        // eye from -3 to -1 across (the right side towards -x on the geo frame), the left from 1 to 3
        double[][] eyes={{-3,-1},{1,3}};String[] names={"right_lid","left_lid"};
        for(int e=0;e<2;e++){
            var b=bones.get(names[e]);assertNotNull(b,names[e]);assertEquals("head",b.get("parent").getAsString());
            var pivot=b.getAsJsonArray("pivot");
            int i=m.bone(names[e]);float lo=1e9f,hi=-1e9f,near=1e9f,far=-1e9f,xlo=1e9f,xhi=-1e9f;int n=0;
            for(int v=0;v<m.vertices();v++){
                boolean mine=false;for(int k=0;k<4;k++)if(m.bone[v*4+k]==i&&m.weight[v*4+k]>0){assertEquals(1f,m.weight[v*4+k],1e-6f,"wholly its bone's");mine=true;}
                if(!mine)continue;n++;
                float x=-m.pos[v*3]*16,y=m.pos[v*3+1]*16,z=m.pos[v*3+2]*16;
                lo=Math.min(lo,y);hi=Math.max(hi,y);near=Math.min(near,z);far=Math.max(far,z);xlo=Math.min(xlo,x);xhi=Math.max(xhi,x);
            }
            assertTrue(n>=8,names[e]+": its plate");
            assertEquals(pivot.get(1).getAsDouble(),hi,1e-3,"hanging from its top edge");
            assertTrue(hi>=26.5&&hi<=26.7&&lo<=25.5&&lo>=25.3,names[e]+" from "+hi+" down to "+lo);
            assertTrue(xlo<=eyes[e][0]&&xhi>=eyes[e][1]&&xhi-xlo<=2.3,names[e]+" across "+xlo+" to "+xhi);
            assertTrue(far<=-4+1e-3&&near>=-4.1,names[e]+" lies just before the face: "+near+" to "+far);
        }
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
