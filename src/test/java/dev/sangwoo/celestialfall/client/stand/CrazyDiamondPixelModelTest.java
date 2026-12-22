package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sangwoo.celestialfall.stand.CrazyDiamondStance;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The files of Crazy Diamond's skin "픽셀" (DiamondSkin.PIXEL), its own look from 2.168.0 to 2.228.0 (user request: "이름은 크레이지 다이아몬드야 원작 찾아보면서 참고해서 모델링
 * 만들어", with the skin they sent): the skin as it is, its outer layer standing out pixel by pixel as the original's
 * armour, its ornaments of quarter-unit blocks and nothing at all on the head's top (user request: "아니다 다시 픽셀로
 * 만들자 근데 저 대가리 위에 저거 뭐 얹히지 말라고 이상함"), tools/stand/import_crazy_diamond_pixel.py, on the skeleton its
 * stances turn, tools/stand/make_crazy_diamond.py crazy_diamond_pixel. Its own look since 2.229.0: CrazyDiamondModelTest.
 */
class CrazyDiamondPixelModelTest {
    private JsonObject json(String path)throws Exception{
        try(var in=getClass().getResourceAsStream(path)){assertNotNull(in,path);return JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();}
    }
    private JsonObject geometry()throws Exception{return json("/assets/celestialfall/geo/entity/crazy_diamond_pixel.geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();}
    private Map<String,JsonObject> bones()throws Exception{
        var map=new HashMap<String,JsonObject>();for(var b:geometry().getAsJsonArray("bones"))map.put(b.getAsJsonObject().get("name").getAsString(),b.getAsJsonObject());return map;
    }
    private java.awt.image.BufferedImage texture()throws Exception{
        try(var in=getClass().getResourceAsStream("/assets/celestialfall/textures/entity/crazy_diamond_pixel.png")){assertNotNull(in);return ImageIO.read(in);}
    }
    private static GoldExperienceMesh mesh(){return GoldExperienceMesh.get(DiamondSkin.PIXEL);}
    private static Matrix4f[] still(GoldExperienceMesh m){var p=new Matrix4f[m.bones.length];for(int i=0;i<p.length;i++)p[i]=new Matrix4f();return p;}
    private static Matrix3f[] normals(GoldExperienceMesh m){var p=new Matrix3f[m.bones.length];for(int i=0;i<p.length;i++)p[i]=new Matrix3f();return p;}
    private static boolean[] seen(GoldExperienceMesh m){var s=new boolean[m.bones.length];java.util.Arrays.fill(s,true);return s;}
    /** A vertex at rest in the geo.json's frame (units; the right side at -x, the front towards -z). */
    private static float gx(GoldExperienceMesh m,int v){return -m.pos[v*3]*16;}
    private static float gy(GoldExperienceMesh m,int v){return m.pos[v*3+1]*16;}
    private static float gz(GoldExperienceMesh m,int v){return m.pos[v*3+2]*16;}
    private static float weight(GoldExperienceMesh m,int v,String bone){
        int b=m.bone(bone);float w=0;for(int k=0;k<4;k++)if(m.bone[v*4+k]==b)w+=m.weight[v*4+k];return w;
    }

    /**
     * Every corner of every quad is a vertex of the body, every vertex is on the texture and its normal is one long; every
     * triangle is painted (the middle of it on a texel the skin or a block's colour covers); light enough to draw.
     */
    @Test void everyVertexIsOnTheTextureAndEveryTriangleOnItsVertices()throws Exception{
        var m=mesh();var d=geometry().getAsJsonObject("description");var tex=texture();
        assertEquals(tex.getWidth(),d.get("texture_width").getAsInt());assertEquals(tex.getHeight(),d.get("texture_height").getAsInt());
        assertEquals(128,tex.getWidth());assertEquals(128,tex.getHeight());
        assertTrue(m.vertices()>12000,"vertices "+m.vertices());
        assertTrue(m.vertices()<48000&&m.quads()<20000,"light to draw: "+m.vertices()+" vertices, "+m.quads()+" quads");
        for(int i:m.tri)assertTrue(i>=0&&i<m.vertices());
        for(float uv:m.uv)assertTrue(uv>=-1e-4f&&uv<=1+1e-4f,"a vertex off the texture: "+uv);
        for(int v=0;v<m.vertices();v++){float l=m.normal[v*3]*m.normal[v*3]+m.normal[v*3+1]*m.normal[v*3+1]+m.normal[v*3+2]*m.normal[v*3+2];assertEquals(1,l,1e-3,"normal "+v);}
        for(int t=0;t<m.tri.length/3;t++){
            float u=0,w=0;for(int c=0;c<3;c++){u+=m.uv[m.tri[t*3+c]*2]/3;w+=m.uv[m.tri[t*3+c]*2+1]/3;}
            int x=Math.min(tex.getWidth()-1,(int)(u*tex.getWidth())),y=Math.min(tex.getHeight()-1,(int)(w*tex.getHeight()));
            assertTrue((tex.getRGB(x,y)>>>24)>0,"triangle "+t+" on a bare texel ("+x+", "+y+")");
        }
    }
    /** Each vertex goes with one to four of the skeleton's bones, as much with each as its weight, the weights making one. */
    @Test void everyVertexGoesWithBonesOfTheSkeletonWhoseWeightsMakeOne()throws Exception{
        var m=mesh();var bones=bones();
        assertEquals(bones.size(),m.bones.length,"the body's bones are the skeleton's");
        for(String b:m.bones)assertTrue(bones.containsKey(b),b);
        int[] carried=new int[m.bones.length];
        for(int v=0;v<m.vertices();v++){
            float sum=0;int most=-1;float top=0;
            for(int k=0;k<4;k++){int b=m.bone[v*4+k];float w=m.weight[v*4+k];if(b<0){assertEquals(0,w,0);continue;}assertTrue(w>0&&b<m.bones.length);sum+=w;if(w>top){top=w;most=b;}}
            assertEquals(1,sum,1e-4,"vertex "+v+"'s weights");
            carried[most]++;
        }
        for(String b:new String[]{"hips","torso","chest","head","right_arm","left_arm","right_forearm","left_forearm","right_hand","left_hand",
            "right_leg","left_leg","right_shin","left_shin","right_foot","left_foot"})
            assertTrue(carried[m.bone(b)]>5,b+" carries "+carried[m.bone(b)]);
        assertEquals(0,carried[m.bone("root")]);
        assertTrue(m.dual,"skinned with dual quaternions, as Gold Experience's and Star Platinum's bodies");
    }
    /** Gold Experience's skeleton as its body from a skin has it (the same joints at the same places), mirrored side to side; the stances name only its bones. */
    @Test void itsSkeletonIsGoldExperiencesAndItsStancesNameOnlyItsBones()throws Exception{
        var bones=bones();
        assertEquals(18,bones.size());
        for(var b:bones.values())if(b.has("parent"))assertTrue(bones.containsKey(b.get("parent").getAsString()),b.get("name")+"'s parent");
        for(var b:bones.values()){assertFalse(b.has("cubes"),"no boxes: the body is drawn as it is");assertFalse(b.has("rotation"),"no bone turned at rest");}
        int pairs=0;
        for(var e:bones.entrySet())if(e.getKey().contains("right")){
            var left=bones.get(e.getKey().replace("right","left"));assertNotNull(left,e.getKey()+"'s mirror");
            var a=e.getValue().getAsJsonArray("pivot");var b=left.getAsJsonArray("pivot");
            assertEquals(-a.get(0).getAsDouble(),b.get(0).getAsDouble(),1e-3);assertEquals(a.get(1).getAsDouble(),b.get(1).getAsDouble(),1e-3);assertEquals(a.get(2).getAsDouble(),b.get(2).getAsDouble(),1e-3);
            pairs++;
        }
        assertEquals(6,pairs,"arms, forearms, hands, legs, shins and feet");
        var gold=json("/assets/celestialfall/geo/entity/gold_experience_pixel.geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones");
        int same=0;
        for(var g:gold){var o=g.getAsJsonObject();var mine=bones.get(o.get("name").getAsString());if(mine==null)continue;
            for(int i=0;i<3;i++)assertEquals(o.getAsJsonArray("pivot").get(i).getAsDouble(),mine.getAsJsonArray("pivot").get(i).getAsDouble(),1e-3,o.get("name")+"'s joint");
            same++;}
        assertEquals(18,same,"every joint where Gold Experience's body from a skin has it");
        var poses=json("/assets/celestialfall/stands/crazy_diamond_pixel_poses.json");
        assertEquals(new java.util.TreeSet<>(CrazyDiamondStance.NAMES),new java.util.TreeSet<>(poses.keySet()));
        for(var stance:poses.entrySet())for(var bone:stance.getValue().getAsJsonObject().keySet())assertTrue(bones.containsKey(bone),stance.getKey()+" turns "+bone);
        assertEquals(Set.of("right_arm","left_arm"),poses.getAsJsonObject("stand").keySet(),"standing, it is as it is built, its arms held a little off its hips");
    }
    /**
     * It stands on its soles, the top of its head two blocks up (as Star Platinum's and Gold Experience's bodies from skins), and
     * nothing stands on its head: its top is the skin's own, flat (the user's request), nothing of the body higher.
     */
    @Test void itStandsTwoBlocksTallAndNothingStandsOnItsHead(){
        var m=mesh();float low=1e9f,high=-1e9f,left=-1e9f,right=1e9f;
        for(int v=0;v<m.vertices();v++){low=Math.min(low,gy(m,v));high=Math.max(high,gy(m,v));left=Math.max(left,gx(m,v));right=Math.min(right,gx(m,v));}
        assertEquals(0,low,1e-3,"on its soles");
        assertEquals(32,high,1e-3,"the top of the head is the top of it all");
        assertEquals(2.0,high/16*CrazyDiamondRenderer.SCALE,1e-3,"two blocks tall");
        assertEquals(-right,left,.05,"as wide on its right as on its left");
        int onTop=0;
        for(int v=0;v<m.vertices();v++){
            if(Math.abs(gx(m,v))>4.01f||Math.abs(gz(m,v))>4.01f||gy(m,v)<31.99f)continue;
            assertEquals(32,gy(m,v),1e-3,"over the head's top");
            onTop++;
        }
        assertTrue(onTop>=4,"the head's top is drawn: "+onTop);
    }
    /**
     * It wears the original's ornaments where the skin draws them or the original has them: a heart at the chin, the
     * buckle's heart over the belt, a heart on either knee, a stud on either side of the helmet, the cables from the back of
     * its head into its back (each going from the head to the chest), spikes over its shoulder pads and out of its ankles.
     */
    @Test void itWearsItsOrnaments(){
        var m=mesh();
        int chin=0,buckle=0,cables=0,bending=0;int[] knees=new int[2],studs=new int[2],shoulders=new int[2],ankles=new int[2];
        for(int v=0;v<m.vertices();v++){
            float x=gx(m,v),y=gy(m,v),z=gz(m,v);int side=x<0?0:1;
            if(z<-4.6f&&Math.abs(x)<1&&y>23.5f&&y<25.1f&&weight(m,v,"head")>.99f)chin++;
            if(z<-2.9f&&Math.abs(x)<2.2f&&y>11.8f&&y<15.7f)buckle++;
            if(z<-2.6f&&Math.abs(x)>.4f&&Math.abs(x)<3.6f&&y>6.6f&&y<9.5f)knees[side]++;
            if(Math.abs(x)>4.9f&&y>25.8f&&y<28.2f&&Math.abs(z)<1.2f)studs[side]++;
            if(z>4.8f&&y>21f&&y<25.5f){cables++;if(weight(m,v,"head")>.05f&&weight(m,v,"chest")>.05f)bending++;}
            if(y>25.6f&&Math.abs(x)>5.6f&&Math.abs(x)<8.6f)shoulders[side]++;
            if(Math.abs(x)>4.6f&&y>1.5f&&y<4.0f&&z>0)ankles[side]++;
        }
        assertTrue(chin>8,"the chin's heart: "+chin);assertTrue(buckle>40,"the buckle's heart: "+buckle);
        assertTrue(cables>40,"the cables behind the neck: "+cables);assertTrue(bending>8,"the cables going from the head to the chest: "+bending);
        for(int s=0;s<2;s++){
            String which=s==0?"right":"left";
            assertTrue(knees[s]>20,which+" knee's heart: "+knees[s]);assertTrue(studs[s]>8,which+" stud: "+studs[s]);
            assertTrue(shoulders[s]>12,which+" shoulder's spikes: "+shoulders[s]);assertTrue(ankles[s]>4,which+" ankle's spike: "+ankles[s]);
        }
    }
    /** Skinned by bones that stand still it is where it is at rest; a bone moved takes what it carries with it, as much as its weight. */
    @Test void itGoesWhereItsBonesTakeIt(){
        var m=mesh();var poses=still(m);var normals=normals(m);var seen=seen(m);
        m.skin(poses,normals,seen);
        for(int v=0;v<m.vertices();v++){assertEquals(m.pos[v*3],m.x(v),1e-5);assertEquals(m.pos[v*3+1],m.y(v),1e-5);assertEquals(m.pos[v*3+2],m.z(v),1e-5);}
        int head=m.bone("head");poses[head].translate(0,1,0);
        m.skin(poses,normals,seen);
        for(int v=0;v<m.vertices();v++)assertEquals(m.pos[v*3+1]+weight(m,v,"head"),m.y(v),1e-4,"vertex "+v);
    }
    /** The skin at the texture's top left is only what its parts use: the places of the 64 x 64 layout no box uses are bare. */
    @Test void theSkinsUnusedPlacesAreBare()throws Exception{
        var tex=texture();var used=GoldExperiencePixelModelTest.used(new int[][]{{0,0,8,8,8},{32,0,8,8,8},{16,16,8,12,4},{16,32,8,12,4},{40,16,4,12,4},{40,32,4,12,4},
            {32,48,4,12,4},{48,48,4,12,4},{0,16,4,12,4},{0,32,4,12,4},{16,48,4,12,4},{0,48,4,12,4}});
        for(int y=0;y<64;y++)for(int x=0;x<64;x++)if(!used[y][x])assertEquals(0,tex.getRGB(x,y)>>>24,"a texel no part uses: "+x+", "+y);
    }
    /** The light baked into it: every vertex's shade between the floor and one, most of it open to the sky, its crevices darker. */
    @Test void itsCrevicesAreShaded(){
        var m=mesh();
        for(float k:m.shade)assertTrue(k>=.25f&&k<=1f,"a shade "+k);
        double[] share=GoldExperiencePixelModelTest.shares(m);
        assertTrue(share[0]>.15,"open to the sky (by area): "+share[0]);
        assertTrue(share[1]>.03&&share[1]<.6,"in crevices (by area): "+share[1]);
    }
    /** Going over from one stance to another every bone turns the short way, never more than 12 degrees in a 60 fps frame, and ends in the stance. */
    @Test void aChangeOfStanceTurnsEveryBoneTheShortWayWithoutAJump()throws Exception{
        var poses=new CrazyDiamondPoses(DiamondSkin.PIXEL);
        for(int from=0;from<CrazyDiamondStance.NAMES.size();from++)for(int to=0;to<CrazyDiamondStance.NAMES.size();to++){
            if(from==to)continue;
            for(var name:bones().keySet()){
                float[] end=new float[6],last=null;
                poses.stance(name,to,to,1,end);
                for(int frame=0;frame<=36;frame++){
                    float[] p=new float[6];poses.stance(name,from,to,CrazyDiamondStance.crossfade(frame*20f/60),p);
                    if(last!=null)assertTrue(GoldRushTest.turn(last,p)<12,name+" turns "+GoldRushTest.turn(last,p)+" degrees in a frame from "+from+" to "+to);
                    last=p;
                }
                double[] a=StarPlatinumPoses.quat(last[0],last[1],last[2],new double[4]),b=StarPlatinumPoses.quat(end[0],end[1],end[2],new double[4]);
                assertEquals(1,Math.abs(a[0]*b[0]+a[1]*b[1]+a[2]*b[2]+a[3]*b[3]),1e-4,name+" ends in the stance");
            }
        }
    }
    /** Floating at rest it moves on top of its stance smoothly from frame to frame (its breath, its float, its dangling limbs). */
    @Test void itFloatsSmoothlyFrameToFrame()throws Exception{
        var poses=new CrazyDiamondPoses(DiamondSkin.PIXEL);
        for(var name:bones().keySet()){
            float[] last=null;
            for(int frame=0;frame<=60*12;frame++){
                float[] p=new float[6];poses.pose(name,CrazyDiamondStance.IDLE,CrazyDiamondStance.IDLE,1,frame/60.0,p);
                if(last!=null)for(int i=0;i<6;i++)assertTrue(Math.abs(p[i]-last[i])<(i<3?1f:.1f),name+" jumps "+(p[i]-last[i])+" in a 60 fps frame");
                last=p;
            }
        }
    }
}
