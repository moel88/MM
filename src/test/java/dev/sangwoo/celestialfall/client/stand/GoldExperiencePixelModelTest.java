package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sangwoo.celestialfall.stand.GoldExperienceStance;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;
import net.minecraft.client.render.VertexConsumer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The files of Gold Experience's skin "픽셀" (GoldSkin.PIXEL; its own look from 2.162.0 to 2.227.1, before it was sculpted
 * out of blocks: GoldExperienceModelTest) and its motion: the body built from the skin the user sent (user request: "골익 모델을 바꿔야할듯 이걸로 하되 퀄리티를 엄청 올리자", then "엑스차라나 죠타로 퀄리티 정도로만
 * 만들어" and "그대신 퀄리티를 엄청나게 올려야함": the skin as it is, its outer layer standing out pixel by pixel, ornaments
 * of half-unit blocks), tools/stand/import_gold_experience_pixel.py, on the skeleton the stances turn,
 * tools/stand/make_gold_experience.py. (The box-built figure, the skin "클래식":
 * GoldExperienceClassicModelTest; the model the user sent, the skin "고퀄리티": GoldExperienceHqModelTest.)
 */
class GoldExperiencePixelModelTest {
    private JsonObject json(String path)throws Exception{
        try(var in=getClass().getResourceAsStream(path)){assertNotNull(in,path);return JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();}
    }
    private JsonObject geometry()throws Exception{return json("/assets/celestialfall/geo/entity/gold_experience_pixel.geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();}
    private Map<String,JsonObject> bones()throws Exception{
        var map=new HashMap<String,JsonObject>();for(var b:geometry().getAsJsonArray("bones"))map.put(b.getAsJsonObject().get("name").getAsString(),b.getAsJsonObject());return map;
    }
    private java.awt.image.BufferedImage texture()throws Exception{
        try(var in=getClass().getResourceAsStream("/assets/celestialfall/textures/entity/gold_experience_pixel.png")){assertNotNull(in);return ImageIO.read(in);}
    }
    private static GoldExperienceMesh mesh(){return GoldExperienceMesh.get(GoldSkin.PIXEL);}
    private static Matrix4f[] still(GoldExperienceMesh m){var p=new Matrix4f[m.bones.length];for(int i=0;i<p.length;i++)p[i]=new Matrix4f();return p;}
    private static Matrix3f[] normals(GoldExperienceMesh m){var p=new Matrix3f[m.bones.length];for(int i=0;i<p.length;i++)p[i]=new Matrix3f();return p;}
    private static boolean[] seen(GoldExperienceMesh m){var s=new boolean[m.bones.length];java.util.Arrays.fill(s,true);return s;}

    /**
     * Every corner of every triangle is a vertex of the body, every vertex is on the texture and its normal is one long;
     * every triangle is painted (the middle of it on a texel the skin or a block's colour covers): the skin as it is at the
     * texture's top left, a texel a pixel, and the colours of the raised pixels and the ornaments round it.
     */
    @Test void everyVertexIsOnTheTextureAndEveryTriangleOnItsVertices()throws Exception{
        var m=mesh();var d=geometry().getAsJsonObject("description");var tex=texture();
        assertEquals(tex.getWidth(),d.get("texture_width").getAsInt());assertEquals(tex.getHeight(),d.get("texture_height").getAsInt());
        assertEquals(128,tex.getWidth());assertEquals(128,tex.getHeight());
        assertTrue(m.vertices()>12000,"vertices "+m.vertices());assertTrue(m.tri.length/3>8000,"triangles "+m.tri.length/3);
        assertTrue(m.vertices()<48000&&m.quads()<20000,"(2.165.0) still light to draw: "+m.vertices()+" vertices, "+m.quads()+" quads");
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
        // the trunk, the head, every limb, the pads on its shoulders, the rings at its belt and the hide behind its hips
        // carry the body (the root carries nothing of it)
        for(String b:new String[]{"hips","torso","chest","head","right_arm","left_forearm","right_hand","left_wing","right_wing","left_ring","right_ring",
            "hide_1","hide_1_1","right_leg","left_shin","right_foot"})
            assertTrue(carried[m.bone(b)]>5,b+" carries "+carried[m.bone(b)]);
        assertEquals(0,carried[m.bone("root")]);
    }
    @Test void everyBoneHangsFromTheRigAndTheStancesNameOnlyItsBones()throws Exception{
        var bones=bones();
        for(String name:new String[]{"root","hips","torso","chest","neck","head","right_arm","left_forearm","right_hand","left_leg","right_shin","left_foot",
            "left_wing","right_wing","left_ring","right_ring","hide_1","hide_1_1"})assertTrue(bones.containsKey(name),name);
        assertEquals(24,bones.size());
        for(var b:bones.values())if(b.has("parent"))assertTrue(bones.containsKey(b.get("parent").getAsString()),b.get("name")+"'s parent");
        for(var b:bones.values()){assertFalse(b.has("cubes"),"no boxes: the body is drawn as it is");assertFalse(b.has("rotation"),"no bone turned at rest");}
        // the pads ride on the shoulders, the rings on the belt, the hide's end on its top
        assertEquals("left_arm",bones.get("left_wing").get("parent").getAsString());assertEquals("hips",bones.get("right_ring").get("parent").getAsString());
        assertEquals("hide_1",bones.get("hide_1_1").get("parent").getAsString());
        var poses=json("/assets/celestialfall/stands/gold_experience_pixel_poses.json");
        // (what it does now and then at rest is its own look's alone: "스킨들은 애니메이션 넣지마")
        var expected=new java.util.TreeSet<>(GoldExperienceStance.NAMES);expected.removeAll(GoldExperienceStance.ORIGINAL_ONLY);
        assertEquals(expected,new java.util.TreeSet<>(poses.keySet()));
        for(var stance:poses.entrySet())for(var bone:stance.getValue().getAsJsonObject().keySet())assertTrue(bones.containsKey(bone),stance.getKey()+" turns "+bone);
        assertEquals(Set.of("right_arm","left_arm"),poses.getAsJsonObject("stand").keySet(),"standing, it is as it is built, its arms held a little off its hips");
    }
    /** Its two sides are each other's mirror: the skeleton's joints and every vertex of the body. */
    @Test void itIsBuiltTheSameOnBothSides()throws Exception{
        var bones=bones();int pairs=0;
        for(var e:bones.entrySet())if(e.getKey().contains("right")){
            var left=bones.get(e.getKey().replace("right","left"));assertNotNull(left,e.getKey()+"'s mirror");
            var a=e.getValue().getAsJsonArray("pivot");var b=left.getAsJsonArray("pivot");
            assertEquals(-a.get(0).getAsDouble(),b.get(0).getAsDouble(),1e-3);assertEquals(a.get(1).getAsDouble(),b.get(1).getAsDouble(),1e-3);assertEquals(a.get(2).getAsDouble(),b.get(2).getAsDouble(),1e-3);
            pairs++;
        }
        assertEquals(8,pairs,"arms, forearms, hands, pads, legs, shins, feet and rings");
        // every vertex of its body and its ornaments has its mirror; its outer layer is the skin's as it is, whose helmet
        // has one pixel on its right side (its row 1, column 6) its left lacks (2.163.0: its blocks, a unit thick there and
        // rounded at their edges, sixteen vertices; 2.165.0: and the shade they cast, which splits the head's sides a little
        // differently: all on the head's sides, nowhere else)
        var m=mesh();var at=new HashSet<String>();
        for(int v=0;v<m.vertices();v++)at.add(key(m.pos[v*3],m.pos[v*3+1],m.pos[v*3+2]));
        int missing=0;
        for(int v=0;v<m.vertices();v++)if(!at.contains(key(-m.pos[v*3],m.pos[v*3+1],m.pos[v*3+2]))){
            missing++;
            assertTrue(m.pos[v*3+1]*16>=23.9f&&Math.abs(m.pos[v*3]*16)>=3.9f,"a vertex with no mirror off the head's sides: "+m.pos[v*3]*16+", "+m.pos[v*3+1]*16+", "+m.pos[v*3+2]*16);
        }
        assertTrue(missing<=200,"vertices with no mirror: "+missing);
    }
    private static String key(float x,float y,float z){return Math.round(x*2000)+","+Math.round(y*2000)+","+Math.round(z*2000);}
    @Test void itStandsOnItsSolesAsTallAsStarPlatinum()throws Exception{
        var m=mesh();float low=1e9f,high=-1e9f;
        for(int v=0;v<m.vertices();v++){low=Math.min(low,m.pos[v*3+1]);high=Math.max(high,m.pos[v*3+1]);}
        assertEquals(0,low*16,1e-3);
        assertEquals(GoldSkin.PIXEL.height,high*16,.01,"the height the renderer takes it to be");
        // (2.146.1) drawn as tall as Star Platinum's box-built figure to the top of its head (44.35 units at its own size): 2.0
        // blocks; (2.163.0, "몸 크기 그대로") its helmet a dome three quarters of a unit above that, the body no smaller
        double blocks=(high-.75/16)*GoldSkin.PIXEL.scale,platinum=44.35/16*StarPlatinumRenderer.SCALE;
        assertEquals(platinum,blocks,.02,"its head stands "+blocks+" blocks, Star Platinum "+platinum);
        assertEquals(2.05,GoldSkin.PIXEL.drawnHeight(),.01);
    }
    /**
     * Its colours are the skin's, over all of it as much as each covers: cream gold, orange armour, purple ladybirds,
     * eyes and stones, silver wings and rings.
     */
    @Test void itIsTheSkinsColours()throws Exception{
        var tex=texture();var m=mesh();double gold=0,orange=0,purple=0,silver=0,all=0;
        for(int t=0;t<m.tri.length/3;t++){
            int a=m.tri[t*3],b=m.tri[t*3+1],c=m.tri[t*3+2];
            double ux=m.pos[b*3]-m.pos[a*3],uy=m.pos[b*3+1]-m.pos[a*3+1],uz=m.pos[b*3+2]-m.pos[a*3+2];
            double vx=m.pos[c*3]-m.pos[a*3],vy=m.pos[c*3+1]-m.pos[a*3+1],vz=m.pos[c*3+2]-m.pos[a*3+2];
            double area=Math.sqrt(sq(uy*vz-uz*vy)+sq(uz*vx-ux*vz)+sq(ux*vy-uy*vx))/2;
            float u=(m.uv[a*2]+m.uv[b*2]+m.uv[c*2])/3,w=(m.uv[a*2+1]+m.uv[b*2+1]+m.uv[c*2+1])/3;
            int px=tex.getRGB(Math.min(tex.getWidth()-1,(int)(u*tex.getWidth())),Math.min(tex.getHeight()-1,(int)(w*tex.getHeight())));
            int r=px>>16&255,g=px>>8&255,bl=px&255;all+=area;
            if(r>170&&g>90&&g<150&&bl<90)orange+=area;
            else if(r>170&&g>140&&bl<150&&r-bl>60)gold+=area;
            else if(bl>120&&r<200&&bl-g>40)purple+=area;
            else if(Math.abs(r-g)<20&&Math.abs(g-bl)<25&&g>120)silver+=area;
        }
        assertTrue(gold>all*.22,"gold "+gold/all);assertTrue(orange>all*.08,"orange "+orange/all);
        assertTrue(purple>all*.06,"purple "+purple/all);assertTrue(silver>all*.03,"silver "+silver/all);
    }
    /** Skinned by bones that stand still it is where it is at rest; a bone moved takes what it carries with it, as much as its weight. */
    @Test void itGoesWhereItsBonesTakeIt(){
        var m=mesh();var poses=still(m);var normals=normals(m);var seen=seen(m);
        assertTrue(m.dual,"it is skinned with dual quaternions");
        m.skin(poses,normals,seen);
        for(int v=0;v<m.vertices();v++){assertEquals(m.pos[v*3],m.x(v),1e-5);assertEquals(m.pos[v*3+1],m.y(v),1e-5);assertEquals(m.pos[v*3+2],m.z(v),1e-5);}
        int head=m.bone("head");poses[head].translate(0,1,0);
        m.skin(poses,normals,seen);
        for(int v=0;v<m.vertices();v++){
            float w=0;for(int k=0;k<4;k++)if(m.bone[v*4+k]==head)w+=m.weight[v*4+k];
            assertEquals(m.pos[v*3+1]+w,m.y(v),1e-4,"vertex "+v);
        }
    }
    /**
     * (2.162.0, "틈 없이 매끈하게 휨") Its joints bend round: with the elbow or the knee bent far, every vertex of that limb
     * keeps its distance from the joint (dual quaternions: the blends of turns about one point are turns about it), so
     * nothing folds in at the crook or opens a gap at the point; blended straight, the crook of the arm would sink in.
     */
    @Test void itsJointsBendRoundWithoutFoldingIn(){
        var m=mesh();
        // the elbow and the knee where GeckoLib bakes them (blocks, x mirrored)
        bend(m,new String[]{"left_forearm","left_hand"},-6/16f,18/16f,0,new String[]{"left_arm","left_forearm","left_hand","left_wing"});
        bend(m,new String[]{"right_shin","right_foot"},2/16f,6/16f,0,new String[]{"right_leg","right_shin","right_foot"});
    }
    private static void bend(GoldExperienceMesh m,String[] turned,float jx,float jy,float jz,String[] limb){
        var poses=still(m);var normals=normals(m);var seen=seen(m);
        var turn=new Matrix4f().translate(jx,jy,jz).rotateX((float)Math.toRadians(-110)).translate(-jx,-jy,-jz);
        for(String b:turned)poses[m.bone(b)].set(turn);
        m.skin(poses,normals,seen);
        var parts=Set.of(limb);int checked=0;double moved=0;
        for(int v=0;v<m.vertices();v++){
            boolean in=true;for(int k=0;k<4;k++){int b=m.bone[v*4+k];if(b>=0&&m.weight[v*4+k]>0&&!parts.contains(m.bones[b]))in=false;}
            if(!in)continue;
            double rest=Math.sqrt(sq(m.pos[v*3]-jx)+sq(m.pos[v*3+1]-jy)+sq(m.pos[v*3+2]-jz)),now=Math.sqrt(sq(m.x(v)-jx)+sq(m.y(v)-jy)+sq(m.z(v)-jz));
            assertEquals(rest,now,1e-4,"vertex "+v+" of "+limb[0]+" off its joint");
            moved=Math.max(moved,Math.sqrt(sq(m.x(v)-m.pos[v*3])+sq(m.y(v)-m.pos[v*3+1])+sq(m.z(v)-m.pos[v*3+2])));checked++;
        }
        assertTrue(checked>300,limb[0]+": "+checked);assertTrue(moved>.3,limb[0]+" bent: "+moved);
    }
    private static double sq(double v){return v*v;}
    /** (2.147.0) An afterimage of the rush's arms draws its arms alone (2.162.0: with the pads on its shoulders), each as solid as its look shows it. */
    @Test void anAfterimageOfTheArmsDrawsTheArmsAlone(){
        var m=mesh();m.skin(still(m),normals(m),seen(m));
        var all=new Count();m.draw(all,0,0,1,1,1,1,false,1,1);
        var arms=new Count();m.draw(arms,0,0,1,1,1,1,true,1,1);
        var left=new Count();m.draw(left,0,0,1,1,1,1,true,1,0);
        assertEquals(m.quads()*4,all.vertices,"every quad");
        assertEquals(m.tri.length/3,m.quads()*2,"quads (2.165.0), each two triangles");
        assertTrue(arms.vertices>all.vertices/10&&arms.vertices<all.vertices/2,"the arms: "+arms.vertices+" of "+all.vertices);
        assertTrue(left.vertices>arms.vertices/3&&left.vertices<arms.vertices*2/3,"the left arm: "+left.vertices+" of "+arms.vertices);
        for(float x:left.x)assertTrue(x<.02f,"the left arm is on the left (-x as GeckoLib bakes it): "+x);
    }
    /**
     * (2.165.0, user request: "골익 저거 다른 제작자 표시 없애고 만들어") The skin at the texture's top left is only what
     * its parts use: the places of the 64 x 64 layout no box uses (where the skin carried its maker's mark and palette)
     * are bare.
     */
    @Test void theSkinsUnusedPlacesAreBare()throws Exception{
        var tex=texture();var used=used(new int[][]{{0,0,8,8,8},{32,0,8,8,8},{16,16,8,12,4},{16,32,8,12,4},{40,16,4,12,4},{40,32,4,12,4},
            {32,48,4,12,4},{48,48,4,12,4},{0,16,4,12,4},{0,32,4,12,4},{16,48,4,12,4},{0,48,4,12,4}});
        int bare=0;
        for(int y=0;y<64;y++)for(int x=0;x<64;x++)if(!used[y][x]){assertEquals(0,tex.getRGB(x,y)>>>24,"a texel no part uses: "+x+", "+y);bare++;}
        assertTrue(bare>500,"the unused places: "+bare);
    }
    /** (2.165.0) The share of a body's surface (its quads' area) its shade leaves open (over .95) and in crevices (under .7). */
    static double[] shares(GoldExperienceMesh m){
        double all=0,open=0,dark=0;
        for(int t=0;t<m.tri.length/3;t++){
            int a=m.tri[t*3],b=m.tri[t*3+1],c=m.tri[t*3+2];
            float ux=m.pos[b*3]-m.pos[a*3],uy=m.pos[b*3+1]-m.pos[a*3+1],uz=m.pos[b*3+2]-m.pos[a*3+2];
            float vx=m.pos[c*3]-m.pos[a*3],vy=m.pos[c*3+1]-m.pos[a*3+1],vz=m.pos[c*3+2]-m.pos[a*3+2];
            double area=Math.sqrt(sq(uy*vz-uz*vy)+sq(uz*vx-ux*vz)+sq(ux*vy-uy*vx))/2,k=(m.shade[a]+m.shade[b]+m.shade[c])/3.0;
            all+=area;if(k>.95)open+=area;if(k<.7)dark+=area;
        }
        return new double[]{open/all,dark/all};
    }
    /** The skin's places (64 x 64) boxes use, each (u, v, width, height, depth) laid as the game lays a box. */
    static boolean[][] used(int[][] boxes){
        var out=new boolean[64][64];
        for(int[] b:boxes){
            int u=b[0],v=b[1],w=b[2],h=b[3],d=b[4];
            int[][] faces={{u+d,v,w,d},{u+d+w,v,w,d},{u,v+d,d,h},{u+d,v+d,w,h},{u+d+w,v+d,d,h},{u+2*d+w,v+d,w,h}};
            for(int[] f:faces)for(int y=f[1];y<f[1]+f[3];y++)for(int x=f[0];x<f[0]+f[2];x++)out[y][x]=true;
        }
        return out;
    }
    /**
     * (2.165.0) The light baked into it: every vertex's shade is between the floor and one, most of the body open to the
     * sky, the crevices darker (under the helmet's rim, between the legs, under the ornaments); its two legs apart: down
     * the middle of the thighs before them a groove, darker than the plates to either side.
     */
    @Test void itsCrevicesAreShadedAndItsLegsStandApart(){
        var m=mesh();
        for(float k:m.shade)assertTrue(k>=.25f&&k<=1f,"a shade "+k);
        double[] share=shares(m);
        assertTrue(share[0]>.15,"open to the sky (by area): "+share[0]);
        assertTrue(share[1]>.03&&share[1]<.6,"in crevices (by area): "+share[1]);
        // before the thighs (geo z under -2, y 7 to 10): the groove at the middle sunk under the plates' fronts and shaded
        float groove=0,plates=1,grooveShade=1,plateShade=0;
        for(int v=0;v<m.vertices();v++){
            float x=-m.pos[v*3]*16,y=m.pos[v*3+1]*16,z=m.pos[v*3+2]*16;
            if(y<7||y>10||m.normal[v*3+2]>-.9f)continue;
            if(Math.abs(x)<.6f){groove=Math.max(groove,z);grooveShade=Math.min(grooveShade,m.shade[v]);}
            else if(Math.abs(x)>1.4f&&Math.abs(x)<2.6f){plates=Math.min(plates,z);plateShade=Math.max(plateShade,m.shade[v]);}
        }
        assertTrue(groove-plates>=.4f,"the groove sunk under the plates: "+groove+" against "+plates);
        assertTrue(grooveShade<plateShade-.1f,"the groove darker: "+grooveShade+" against "+plateShade);
    }
    private static final class Count implements VertexConsumer {
        int vertices;final List<Float> x=new ArrayList<>();
        @Override public VertexConsumer vertex(double x,double y,double z){return this;}
        @Override public VertexConsumer color(int r,int g,int b,int a){return this;}
        @Override public VertexConsumer texture(float u,float v){return this;}
        @Override public VertexConsumer overlay(int u,int v){return this;}
        @Override public VertexConsumer light(int u,int v){return this;}
        @Override public VertexConsumer normal(float x,float y,float z){return this;}
        @Override public void next(){}
        @Override public void fixedColor(int r,int g,int b,int a){}
        @Override public void unfixColor(){}
        @Override public void vertex(float x,float y,float z,float r,float g,float b,float a,float u,float v,int overlay,int light,float nx,float ny,float nz){vertices++;this.x.add(x);}
    }
    @Test void everyBoneMovesSmoothlyFrameToFrame()throws Exception{
        int moving=0;
        for(var name:bones().keySet()){
            var m=GoldExperienceMotion.of(name);if(m.kind()!=GoldExperienceMotion.STILL)moving++;
            for(float calm:new float[]{0,1}){
                float[] last=null;
                for(int frame=0;frame<=60*20;frame++){
                    float[] p=new float[6];m.add(p,frame/60.0,calm);
                    if(last!=null)for(int i=0;i<6;i++)assertTrue(Math.abs(p[i]-last[i])<(i<3?1f:.1f),name+" jumps "+(p[i]-last[i])+" in a 60 fps frame");
                    last=p;
                }
            }
        }
        assertEquals(24,moving,"every bone: the trunk, the head, the limbs, the pads, the rings and the hide");
    }
    /**
     * (2.152.0) H's stance: down on its knee it lays its open palm on the ground ahead of it (the user's "스탠드가 땅을
     * 만지고"); its knee and its planted foot are on the ground too, and nothing of it sinks into it.
     */
    @Test void downOnItsKneeItsPalmItsKneeAndItsFootAreOnTheGround()throws Exception{
        var g=json("/assets/celestialfall/stands/gold_experience_pixel_fists.json").getAsJsonObject("ground");
        for(var part:new String[]{"palm","knee","sole"}){double y=g.getAsJsonArray(part).get(1).getAsDouble();assertTrue(y>-.3&&y<.4,part+" at "+y+" units off the ground");}
        assertTrue(g.getAsJsonArray("lowest").get(1).getAsDouble()>-.3,"nothing of it sinks into the ground");
        assertTrue(g.getAsJsonArray("palm").get(2).getAsDouble()<-5,"its palm ahead of it");
        assertTrue(GoldSkin.PIXEL.fists()[GoldExperienceStance.GROUND][1][2]<.1f,"the palm's point "+GoldSkin.PIXEL.fists()[GoldExperienceStance.GROUND][1][2]+" blocks up");
    }
    @Test void aChangeOfStanceTurnsEveryBoneTheShortWayWithoutAJump()throws Exception{
        var poses=new GoldExperiencePoses(GoldSkin.PIXEL);
        // (the overdrive punch's two stances are gone into and out of by GoldPunch alone, from the guard and back: GoldPunchTest)
        for(int from=0;from<GoldExperienceStance.OVER_WIND;from++)for(int to=0;to<GoldExperienceStance.OVER_WIND;to++){
            if(from==to)continue;
            for(var name:bones().keySet()){
                float[] start=new float[6],end=new float[6],last=null;
                poses.stance(name,from,from,1,start);poses.stance(name,to,to,1,end);
                for(int frame=0;frame<=36;frame++){
                    float[] p=new float[6];poses.stance(name,from,to,GoldExperienceStance.crossfade(frame*20f/60),p);
                    // twelve ticks, eased: no joint turns more than 12 degrees in a 60 fps frame (the turn itself: near the
                    // turns with the arm straight up or down two of the angles that write it swing round together, the turn
                    // the same)
                    if(last!=null)assertTrue(GoldRushTest.turn(last,p)<12,name+" turns "+GoldRushTest.turn(last,p)+" degrees in a frame from "+from+" to "+to);
                    last=p;
                }
                double[] a=StarPlatinumPoses.quat(last[0],last[1],last[2],new double[4]),b=StarPlatinumPoses.quat(end[0],end[1],end[2],new double[4]);
                assertEquals(1,Math.abs(a[0]*b[0]+a[1]*b[1]+a[2]*b[2]+a[3]*b[3]),1e-4,name+" ends in the stance");
            }
        }
    }
    /**
     * (2.162.0) Its arms are held in every stance as the box-built figure's are (tools/stand/make_gold_experience.py's
     * HELD): from one stance that blends into the next no arm turns the far way round, its guard's fists held up by its
     * head with the elbows down (written for this body from the same places the guard's elbows had gone behind it and the
     * arms went half a turn round to the punches).
     */
    @Test void itsArmsBlendFromTheGuardToEveryBlowTheShortWay()throws Exception{
        var poses=json("/assets/celestialfall/stands/gold_experience_pixel_poses.json");
        for(var to:new String[]{"rush_l","rush_l_hi","rush_l_lo","rush_r","rush_r_hi","rush_r_lo","over_wind","mend","jab_wind","jab","cross_wind","cross","hook_wind","hook","finish_wind","finish","beat_wind","beat_load","idle"})
            for(var bone:new String[]{"left_arm","right_arm"}){
                double turn=between(poses,"guard",to,bone);
                assertTrue(turn<125,bone+" turns "+turn+" degrees from the guard to "+to);
            }
    }
    private static double between(JsonObject poses,String a,String b,String bone){
        double[] p=quat(poses.getAsJsonObject(a),bone),q=quat(poses.getAsJsonObject(b),bone);
        double dot=Math.min(1,Math.abs(p[0]*q[0]+p[1]*q[1]+p[2]*q[2]+p[3]*q[3]));return Math.toDegrees(2*Math.acos(dot));
    }
    private static double[] quat(JsonObject stance,String bone){
        var e=stance.getAsJsonObject(bone);float x=0,y=0,z=0;
        if(e!=null&&e.has("rot")){var r=e.getAsJsonArray("rot");x=r.get(0).getAsFloat();y=r.get(1).getAsFloat();z=r.get(2).getAsFloat();}
        return StarPlatinumPoses.quat(x,y,z,new double[4]);
    }
}
