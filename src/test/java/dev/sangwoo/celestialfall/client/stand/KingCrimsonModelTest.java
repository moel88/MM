package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sangwoo.celestialfall.stand.KingCrimsonStance;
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
 * The files of King Crimson's body (2.225.0, user request: "킹크림슨으로 가자 원작을 참고해서 모델링을 만들어줘 이거 기반으로
 * 만들면 되는데 저 스킨은 눈이 너무 착하거든 원작 킹크림슨은 눈이 ㅈㄴ 살벌하니까 그거 반영해서 만들어줘", then "마크 네모의
 * 틀을 벗어나면 안돼", with the skin they sent): the skin as it is, its outer layer standing out pixel by pixel as the
 * original's armour, its face painted four times finer with the original's round eyes, its ornaments of quarter-unit
 * blocks and nothing on the head's top, tools/stand/import_king_crimson.py, on the skeleton its stances turn,
 * tools/stand/make_king_crimson.py.
 */
class KingCrimsonModelTest {
    private JsonObject json(String path)throws Exception{
        try(var in=getClass().getResourceAsStream(path)){assertNotNull(in,path);return JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();}
    }
    private JsonObject geometry()throws Exception{return json("/assets/celestialfall/geo/entity/king_crimson.geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();}
    private Map<String,JsonObject> bones()throws Exception{
        var map=new HashMap<String,JsonObject>();for(var b:geometry().getAsJsonArray("bones"))map.put(b.getAsJsonObject().get("name").getAsString(),b.getAsJsonObject());return map;
    }
    private java.awt.image.BufferedImage texture()throws Exception{
        try(var in=getClass().getResourceAsStream("/assets/celestialfall/textures/entity/king_crimson.png")){assertNotNull(in);return ImageIO.read(in);}
    }
    private static GoldExperienceMesh mesh(){return KingCrimsonRenderer.mesh();}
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
    private static JsonObject fists(String stance)throws Exception{
        try(var in=KingCrimsonModelTest.class.getResourceAsStream("/assets/celestialfall/stands/king_crimson_fists.json")){
            assertNotNull(in);return JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject(stance);
        }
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
        assertTrue(m.dual,"skinned with dual quaternions, as the other stands' bodies built from skins");
    }
    /** Gold Experience's own look's skeleton (the same joints at the same places), mirrored side to side; the stances name only its bones. */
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
        var gold=json("/assets/celestialfall/geo/entity/gold_experience.geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones");
        int same=0;
        for(var g:gold){var o=g.getAsJsonObject();var mine=bones.get(o.get("name").getAsString());if(mine==null)continue;
            for(int i=0;i<3;i++)assertEquals(o.getAsJsonArray("pivot").get(i).getAsDouble(),mine.getAsJsonArray("pivot").get(i).getAsDouble(),1e-3,o.get("name")+"'s joint");
            same++;}
        assertEquals(18,same,"every joint where Gold Experience's own look has it");
        var poses=json("/assets/celestialfall/stands/king_crimson_poses.json");
        assertEquals(new java.util.TreeSet<>(KingCrimsonStance.NAMES),new java.util.TreeSet<>(poses.keySet()));
        for(var stance:poses.entrySet())for(var bone:stance.getValue().getAsJsonObject().keySet())assertTrue(bones.containsKey(bone),stance.getKey()+" turns "+bone);
        assertEquals(Set.of("right_arm","left_arm"),poses.getAsJsonObject("stand").keySet(),"standing, it is as it is built, its arms held a little off its hips");
    }
    /**
     * It stands on its soles, the top of its head two blocks up (as the other stands), as wide on its right as on its
     * left, and nothing stands on its head: its top is flat, the skin's crown laid on it (the user's rule for Crazy
     * Diamond, "저 대가리 위에 저거 뭐 얹히지 말라고"), nothing of the body higher.
     */
    @Test void itStandsTwoBlocksTallAndNothingStandsOnItsHead(){
        var m=mesh();float low=1e9f,high=-1e9f,left=-1e9f,right=1e9f;
        for(int v=0;v<m.vertices();v++){low=Math.min(low,gy(m,v));high=Math.max(high,gy(m,v));left=Math.max(left,gx(m,v));right=Math.min(right,gx(m,v));}
        assertEquals(0,low,1e-3,"on its soles");
        assertEquals(32,high,1e-3,"the top of the head is the top of it all");
        assertEquals(2.0,high/16*KingCrimsonRenderer.SCALE,1e-3,"two blocks tall");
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
     * Everything of it is blocks (user request: "마크 네모의 틀을 벗어나면 안돼"): at rest every face is square to the body's
     * axes, nothing rounded or slanted, and its ornaments' blocks are no finer than a quarter of a skin pixel.
     */
    @Test void everythingIsBlocks(){
        var m=mesh();
        for(int v=0;v<m.vertices();v++){
            int axes=0;for(int i=0;i<3;i++)if(Math.abs(m.normal[v*3+i])>.9999f)axes++;
            assertEquals(1,axes,"vertex "+v+"'s face is square to the axes");
        }
        // across a face its corners lie on the quarter unit's grid (only the ornaments' depths and the cuts where it bends lie between)
        int on=0;
        for(int v=0;v<m.vertices();v++){
            int k=0;float[] c={gx(m,v),gy(m,v),gz(m,v)};
            for(int i=0;i<3;i++)if(Math.abs(m.normal[v*3+i])<.5f&&Math.abs(Math.round(c[i]*4)/4f-c[i])<1e-3)k++;
            if(k==2)on++;
        }
        assertTrue(on>.9*m.vertices(),"corners on the grid across their faces: "+on+" of "+m.vertices());
    }
    /**
     * Its face is painted four times finer than the skin (the skin's own, its eyes made the original's: "살벌하게", round
     * as the original's are, 2.225.1: "원본 킹크림슨은 동그란데", and small, 2.225.2: "눈이 너무 크다"): the front of its
     * head is drawn from the face, a texel a quarter of a unit; its eyes are round and small, green in a black ring with a
     * small black pupil, each the other's mirror, and nothing of the head stands out over them.
     */
    @Test void itsFaceGlaresWithTheOriginalsRoundEyes()throws Exception{
        var m=mesh();var tex=texture();
        int front=0;
        for(int t=0;t<m.tri.length/3;t++){
            int a=m.tri[t*3];
            if(m.normal[a*3+2]>-.999f||Math.abs(gz(m,a)+4)>1e-3||gy(m,a)<24-1e-3||weight(m,a,"head")<.99f)continue;
            float u=0,w=0;for(int c=0;c<3;c++){u+=m.uv[m.tri[t*3+c]*2]/3;w+=m.uv[m.tri[t*3+c]*2+1]/3;}
            assertTrue(u<32/128f&&w>64/128f&&w<96/128f,"the head's front drawn from the face ("+u*128+", "+w*128+")");
            // the face's texel x from the head's right side (x -4), its y down from the top (32)
            for(int c=0;c<3;c++){
                int v=m.tri[t*3+c];
                assertEquals(m.uv[v*2]*128/4-4,gx(m,v),1e-3,"the face's x");assertEquals(32-(m.uv[v*2+1]*128-64)/4,gy(m,v),1e-3,"the face's y");
            }
            front++;
        }
        assertTrue(front>=2,"the head's front: "+front);
        final int ring=0x16131c,pupil=0x000000;
        for(int y=64;y<96;y++)for(int x=0;x<32;x++)assertEquals(255,tex.getRGB(x,y)>>>24,"the face is all painted");
        for(int side=0;side<2;side++){
            int greens=0,pupils=0,x0=99,x1=-1,y0=999,y1=-1;
            for(int y=64;y<96;y++)for(int x=side*16;x<side*16+16;x++){
                int c=tex.getRGB(x,y)&0xffffff;
                assertEquals(c,tex.getRGB(31-x,y)&0xffffff,"the eyes each other's mirror at "+x+", "+y);
                if(green(c))greens++;
                if(c==pupil)pupils++;
                if(!green(c)&&c!=pupil&&c!=ring)continue;
                x0=Math.min(x0,x);x1=Math.max(x1,x);y0=Math.min(y0,y);y1=Math.max(y1,y);
                // the ring closes round the eye: beside its green or its pupil only the green, the pupil or the ring
                if(c!=ring)for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
                    int n=tex.getRGB(x+d[0],y+d[1])&0xffffff;
                    assertTrue(green(n)||n==pupil||n==ring,"the eye's ring open beside "+x+", "+y);
                }
            }
            assertTrue(greens>=6,"a green eye: "+greens);
            assertTrue(pupils>=1&&pupils*6<=greens,"a small pupil: "+pupils+" in "+greens+" of green");
            int w=x1-x0+1,h=y1-y0+1;
            assertTrue(w>=5&&Math.abs(w-h)<=1,"a round eye, not a slit: "+w+" x "+h);
            assertTrue(w<=6,"a small eye, as the original's (at most about a fifth of the face across): "+w);
            // nothing of the head stands out over it: Epitaph's frame comes down beside it, the nose beside it
            float ex0=x0/4f-4,ex1=(x1+1)/4f-4,ey0=32-(y1+1-64)/4f,ey1=32-(y0-64)/4f;
            for(int t=0;t<m.tri.length/3;t++){
                int a=m.tri[t*3];
                if(m.normal[a*3+2]>-.999f||gz(m,a)>-4.01f||weight(m,a,"head")<.99f)continue;
                float lx=99,hx=-99,ly=99,hy=-99;
                for(int c=0;c<3;c++){int v=m.tri[t*3+c];lx=Math.min(lx,gx(m,v));hx=Math.max(hx,gx(m,v));ly=Math.min(ly,gy(m,v));hy=Math.max(hy,gy(m,v));}
                assertFalse(lx<ex1-1e-3&&hx>ex0+1e-3&&ly<ey1-1e-3&&hy>ey0+1e-3,"something stands out over the eye: "+lx+".."+hx+", "+ly+".."+hy);
            }
        }
    }
    private static boolean green(int c){int r=c>>16&255,g=c>>8&255,b=c&255;return g>r+40&&g>b+40;}
    /**
     * It wears the original's armour where the skin draws it or the original has it: Epitaph's frame standing out over
     * its brow, a ribbed belly of plates before and behind, a diamond guard on either knee, a green stone on the outside
     * of either ankle, green nails along the outside of either hand, and its shoulder pads standing out at the sides.
     */
    @Test void itWearsItsArmour(){
        var m=mesh();
        int epitaph=0,rim=0,belly=0,back=0;int[] knees=new int[2],ankles=new int[2],nails=new int[2],pads=new int[2];
        for(int v=0;v<m.vertices();v++){
            float x=gx(m,v),y=gy(m,v),z=gz(m,v);int side=x<0?0:1;
            if(z<-4.9f&&y>28.9f&&weight(m,v,"head")>.99f){epitaph++;if(z<-5.1f)rim++;}
            if(z<-2.6f&&Math.abs(x)<4.2f&&y>13.9f&&y<18.6f)belly++;
            if(z>2.6f&&Math.abs(x)<4.2f&&y>13.9f&&y<18.6f)back++;
            if(z<-2.9f&&Math.abs(x)>.2f&&Math.abs(x)<3.9f&&y>4.5f&&y<9f)knees[side]++;
            if(Math.abs(x)>4.7f&&y>1f&&y<4.5f&&Math.abs(z)<2.5f)ankles[side]++;
            if(Math.abs(x)>8.2f&&y>12f&&y<13.1f)nails[side]++;
            if(Math.abs(x)>8.9f&&y>20f)pads[side]++;
        }
        assertTrue(epitaph>100,"Epitaph over the brow: "+epitaph);assertTrue(rim>40,"its frame's rim the furthest out: "+rim);
        assertTrue(belly>240,"the belly's plates: "+belly);assertTrue(back>240,"and behind: "+back);
        for(int s=0;s<2;s++){
            String which=s==0?"right":"left";
            assertTrue(knees[s]>45,which+" knee's guard: "+knees[s]);assertTrue(ankles[s]>75,which+" ankle's stone: "+ankles[s]);
            assertTrue(nails[s]>40,which+" hand's nails: "+nails[s]);assertTrue(pads[s]>60,which+" shoulder's pad: "+pads[s]);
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
        var tex=texture();var used=GoldExperienceModelTest.used(new int[][]{{0,0,8,8,8},{32,0,8,8,8},{16,16,8,12,4},{16,32,8,12,4},{40,16,4,12,4},{40,32,4,12,4},
            {32,48,4,12,4},{48,48,4,12,4},{0,16,4,12,4},{0,32,4,12,4},{16,48,4,12,4},{0,48,4,12,4}});
        for(int y=0;y<64;y++)for(int x=0;x<64;x++)if(!used[y][x])assertEquals(0,tex.getRGB(x,y)>>>24,"a texel no part uses: "+x+", "+y);
    }
    /** The light baked into it: every vertex's shade between the floor and one, most of it open to the sky, its crevices darker. */
    @Test void itsCrevicesAreShaded(){
        var m=mesh();
        for(float k:m.shade)assertTrue(k>=.25f&&k<=1f,"a shade "+k);
        double[] share=GoldExperienceModelTest.shares(m);
        assertTrue(share[0]>.15,"open to the sky (by area): "+share[0]);
        assertTrue(share[1]>.03&&share[1]<.6,"in crevices (by area): "+share[1]);
    }
    /** Going over from one stance to another every bone turns the short way, never more than 12 degrees in a 60 fps frame, and ends in the stance. */
    @Test void aChangeOfStanceTurnsEveryBoneTheShortWayWithoutAJump()throws Exception{
        var poses=new KingCrimsonPoses();
        for(int from=0;from<KingCrimsonStance.NAMES.size();from++)for(int to=0;to<KingCrimsonStance.NAMES.size();to++){
            if(from==to)continue;
            for(var name:bones().keySet()){
                float[] end=new float[6],last=null;
                poses.stance(name,to,to,1,end);
                for(int frame=0;frame<=36;frame++){
                    float[] p=new float[6];poses.stance(name,from,to,KingCrimsonStance.crossfade(frame*20f/60),p);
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
        var poses=new KingCrimsonPoses();
        for(var name:bones().keySet()){
            float[] last=null;
            for(int frame=0;frame<=60*12;frame++){
                float[] p=new float[6];poses.pose(name,KingCrimsonStance.IDLE,KingCrimsonStance.IDLE,1,frame/60.0,p);
                if(last!=null)for(int i=0;i<6;i++)assertTrue(Math.abs(p[i]-last[i])<(i<3?1f:.1f),name+" jumps "+(p[i]-last[i])+" in a 60 fps frame");
                last=p;
            }
        }
    }
    /**
     * Floating at rest it glares and looms (my own, the user asked for the model only): its head below level, its right
     * hand ahead of its left and lower, each by its own side below its shoulder; however it bobs, nothing of it comes down
     * to the ground (its lowest point in the stance higher than its float sinks, with room for its legs swinging).
     */
    @Test void atRestItLoomsClearOfTheGround()throws Exception{
        var idle=fists("idle");
        double lowest=idle.get("lowest").getAsDouble();
        assertTrue(lowest-GoldExperienceMotion.BOB>.3,"its lowest point "+lowest+" units up, its float sinking "+GoldExperienceMotion.BOB);
        for(var side:new String[]{"left","right"}){
            var f=idle.getAsJsonArray(side);var s=idle.getAsJsonArray(side+"_shoulder");
            assertTrue(f.get(1).getAsDouble()<s.get(1).getAsDouble()-6,side+" hand hanging below its shoulder");
            assertTrue(Math.abs(f.get(0).getAsDouble())>5.5,side+" hand by its side, clear of its hips: "+f.get(0));
        }
        assertTrue(idle.getAsJsonArray("right").get(2).getAsDouble()<idle.getAsJsonArray("left").get(2).getAsDouble()-2,"its right hand the further ahead");
        var poses=json("/assets/celestialfall/stands/king_crimson_poses.json").getAsJsonObject("idle");
        double pitch=0;for(var b:new String[]{"hips","torso","chest","neck","head"})pitch+=poses.getAsJsonObject(b).getAsJsonArray("rot").get(0).getAsDouble();
        assertTrue(pitch>4&&pitch<14,"its head tipped down to glare: "+pitch);
    }
}
