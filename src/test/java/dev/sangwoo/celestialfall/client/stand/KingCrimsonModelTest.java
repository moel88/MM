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
 * The files of King Crimson's body: sculpted out of blocks from nothing (2.226.0, user request: "눈도 지금 마음에 안 들고
 * 모델링을 전체적으로 갈아엎고 새로 만들어서 매우 퀄리티가 좋게 유튜버들이 와 모델링에 신경 좀 썼네 소리 나올정도로
 * 만들어줘", after "마크 네모의 틀을 벗어나면 안돼"): every block and every texel a quarter of a unit across, the light painted
 * into the texture, tools/stand/sculpt_king_crimson.py, on the skeleton its stances turn, tools/stand/make_king_crimson.py.
 */
class KingCrimsonModelTest {
    private JsonObject json(String path)throws Exception{
        try(var in=getClass().getResourceAsStream(path)){assertNotNull(in,path);return JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();}
    }
    private JsonObject geometry()throws Exception{return json("/assets/celestialfall/geo/entity/king_crimson.geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();}
    private Map<String,JsonObject> bones()throws Exception{
        var map=new HashMap<String,JsonObject>();for(var b:geometry().getAsJsonArray("bones"))map.put(b.getAsJsonObject().get("name").getAsString(),b.getAsJsonObject());return map;
    }
    private static java.awt.image.BufferedImage texture()throws Exception{
        try(var in=KingCrimsonModelTest.class.getResourceAsStream("/assets/celestialfall/textures/entity/king_crimson.png")){assertNotNull(in);return ImageIO.read(in);}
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

    /** How far a rectangle reaches past its blocks over its neighbours', and how far an upright face lies inside them (tools/stand/sculpt.py: LAP, PULL; units), and a little. */
    private static final float LAP=.011f,PULL=.006f;
    /**
     * A painted texel of the body at rest: its middle (units, the geo.json's frame), the way it faces (axis 0 x, 1 y, 2 z,
     * and its sign), its colour, the quad it is drawn by.
     */
    private record Texel(float x,float y,float z,int axis,int sign,int rgb,int quad){}
    private static java.util.List<Texel> texels;
    private static int drawn;
    private static java.util.List<Texel> texels()throws Exception{
        if(texels!=null)return texels;
        var m=mesh();var tex=texture();int tw=tex.getWidth(),th=tex.getHeight();var out=new java.util.ArrayList<Texel>();
        for(int q=0;q<m.quads();q++){
            float[] lo={9,9},hi={-9,-9};float[][] at=new float[4][];
            for(int c=0;c<4;c++){int v=m.quad[q*4+c];for(int i=0;i<2;i++){lo[i]=Math.min(lo[i],m.uv[v*2+i]);hi[i]=Math.max(hi[i],m.uv[v*2+i]);}}
            // its corners by where they lie on the picture: at (left, top), right of it, below it
            for(int c=0;c<4;c++){
                int v=m.quad[q*4+c];boolean right=m.uv[v*2]>(lo[0]+hi[0])/2,below=m.uv[v*2+1]>(lo[1]+hi[1])/2;
                at[(right?1:0)+(below?2:0)]=new float[]{gx(m,v),gy(m,v),gz(m,v)};
            }
            int axis=axis(m,q);float n=m.normal[m.quad[q*4]*3+axis];int sign=axis==1?(n>.5f?1:-1):axis==0?(n>0?-1:1):(n>0?1:-1);
            for(int y=Math.round(lo[1]*th);y<Math.round(hi[1]*th);y++)for(int x=Math.round(lo[0]*tw);x<Math.round(hi[0]*tw);x++){
                drawn++;
                int argb=tex.getRGB(x,y);if(argb>>>24==0)continue;
                float s=((x+.5f)/tw-lo[0])/(hi[0]-lo[0]),t=((y+.5f)/th-lo[1])/(hi[1]-lo[1]);
                float[] p=new float[3];for(int i=0;i<3;i++)p[i]=at[0][i]+s*(at[1][i]-at[0][i])+t*(at[2][i]-at[0][i]);
                out.add(new Texel(p[0],p[1],p[2],axis,sign,argb&0xffffff,q));
            }
        }
        return texels=out;
    }
    /** The axis a quad is square to (0 x, 1 y, 2 z): the one its corners all lie at one place along. */
    private static int axis(GoldExperienceMesh m,int q){
        int found=-1;
        for(int i=0;i<3;i++){
            float lo=9,hi=-9;for(int c=0;c<4;c++){float p=m.pos[m.quad[q*4+c]*3+i];lo=Math.min(lo,p);hi=Math.max(hi,p);}
            if(hi-lo<1e-5f){assertEquals(-1,found,"quad "+q+" has an area");found=i;}
        }
        assertTrue(found>=0,"quad "+q+" is square to the body's axes");
        return found;
    }
    private static String carrier(GoldExperienceMesh m,int q){
        int v=m.quad[q*4],b=-1;float top=0;for(int k=0;k<4;k++)if(m.bone[v*4+k]>=0&&m.weight[v*4+k]>top){top=m.weight[v*4+k];b=m.bone[v*4+k];}
        return m.bones[b];
    }
    /** The head as it is seen from straight ahead: the foremost texel in each block's place (across, up). */
    private static Map<Long,Texel> front()throws Exception{
        var m=mesh();var map=new HashMap<Long,Texel>();
        for(var t:texels()){
            if(t.axis!=2||t.sign>0)continue;
            String b=carrier(m,t.quad);if(!b.equals("head")&&!b.equals("eyes"))continue;
            map.merge(cell(t.x,t.y),t,(a,c)->a.z<=c.z?a:c);
        }
        return map;
    }
    private static long cell(float x,float y){return cell((int)Math.floor(x*4),(int)Math.floor(y*4));}
    private static long cell(int x,int y){return x*1000L+y;}
    private static int sum(int c){return (c>>16&255)+(c>>8&255)+(c&255);}
    private static boolean green(int c){int r=c>>16&255,g=c>>8&255,b=c&255;return g>r+25&&g>b+25;}
    private static boolean crimson(int c){int r=c>>16&255,g=c>>8&255,b=c&255;return r>g+90&&r>b+60&&g<110;}

    /**
     * Every vertex is on the texture and its normal is one long; a texel is painted or clear, nothing between (the game's
     * cutout layer); most of what it draws is painted; light enough to draw.
     */
    @Test void everyVertexIsOnTheTextureAndMostOfWhatItDrawsIsPainted()throws Exception{
        var m=mesh();var d=geometry().getAsJsonObject("description");var tex=texture();
        assertEquals(tex.getWidth(),d.get("texture_width").getAsInt());assertEquals(tex.getHeight(),d.get("texture_height").getAsInt());
        assertTrue(m.vertices()>20000,"vertices "+m.vertices());
        assertTrue(m.vertices()<48000&&m.quads()<20000,"light to draw: "+m.vertices()+" vertices, "+m.quads()+" quads");
        for(int i:m.quad)assertTrue(i>=0&&i<m.vertices());
        for(float uv:m.uv)assertTrue(uv>=-1e-4f&&uv<=1+1e-4f,"a vertex off the texture: "+uv);
        for(int v=0;v<m.vertices();v++){float l=m.normal[v*3]*m.normal[v*3]+m.normal[v*3+1]*m.normal[v*3+1]+m.normal[v*3+2]*m.normal[v*3+2];assertEquals(1,l,1e-2,"normal "+v);}
        for(int y=0;y<tex.getHeight();y++)for(int x=0;x<tex.getWidth();x++){int a=tex.getRGB(x,y)>>>24;assertTrue(a==0||a==255,"a texel half clear at "+x+", "+y);}
        int painted=texels().size();
        assertTrue(painted>50000,"painted texels: "+painted);
        assertTrue(painted>.5*drawn,"most of what is drawn is painted: "+painted+" of "+drawn);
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
        for(String b:m.bones)if(!b.equals("root"))assertTrue(carried[m.bone(b)]>5,b+" carries "+carried[m.bone(b)]);
        assertEquals(0,carried[m.bone("root")]);
        assertTrue(m.dual,"skinned with dual quaternions, as the other stands' bodies built from skins");
    }
    /**
     * Gold Experience's own look's skeleton (the same joints at the same places), mirrored side to side, with the eyes on the
     * head and two joints to each hand's fingers besides; the stances name only its bones.
     */
    @Test void itsSkeletonIsGoldExperiencesAndItsStancesNameOnlyItsBones()throws Exception{
        var bones=bones();
        for(var b:bones.values())if(b.has("parent"))assertTrue(bones.containsKey(b.get("parent").getAsString()),b.get("name")+"'s parent");
        for(var b:bones.values()){assertFalse(b.has("cubes"),"no boxes: the body is drawn as it is");assertFalse(b.has("rotation"),"no bone turned at rest");}
        int pairs=0;
        for(var e:bones.entrySet())if(e.getKey().contains("right")){
            var left=bones.get(e.getKey().replace("right","left"));assertNotNull(left,e.getKey()+"'s mirror");
            var a=e.getValue().getAsJsonArray("pivot");var b=left.getAsJsonArray("pivot");
            assertEquals(-a.get(0).getAsDouble(),b.get(0).getAsDouble(),1e-3);assertEquals(a.get(1).getAsDouble(),b.get(1).getAsDouble(),1e-3);assertEquals(a.get(2).getAsDouble(),b.get(2).getAsDouble(),1e-3);
            pairs++;
        }
        assertEquals(8,pairs,"arms, forearms, hands, fingers, their tips, legs, shins and feet");
        var gold=json("/assets/celestialfall/geo/entity/gold_experience.geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones");
        var own=new java.util.TreeSet<>(bones.keySet());
        for(var g:gold){var o=g.getAsJsonObject();var mine=bones.get(o.get("name").getAsString());if(mine==null)continue;
            for(int i=0;i<3;i++)assertEquals(o.getAsJsonArray("pivot").get(i).getAsDouble(),mine.getAsJsonArray("pivot").get(i).getAsDouble(),1e-3,o.get("name")+"'s joint");
            own.remove(o.get("name").getAsString());}
        assertEquals(Set.of("eyes","left_fingers","left_tips","right_fingers","right_tips"),own,"every other joint where Gold Experience's own look has it");
        assertEquals("head",bones.get("eyes").get("parent").getAsString());assertEquals(bones.get("head").getAsJsonArray("pivot"),bones.get("eyes").getAsJsonArray("pivot"));
        var poses=json("/assets/celestialfall/stands/king_crimson_poses.json");
        assertEquals(new java.util.TreeSet<>(KingCrimsonStance.NAMES),new java.util.TreeSet<>(poses.keySet()));
        for(var stance:poses.entrySet())for(var bone:stance.getValue().getAsJsonObject().keySet())assertTrue(bones.containsKey(bone),stance.getKey()+" turns "+bone);
        assertEquals(Set.of("right_arm","left_arm","right_forearm","left_forearm","right_hand","left_hand"),poses.getAsJsonObject("stand").keySet(),"standing, it is as it is built, its arms a little off its hips and the backs of its hands ahead");
    }
    /**
     * It stands on its soles, the top of its head two blocks up (as the other stands), and nothing stands on its head: its
     * top is flat (the user's rule for Crazy Diamond, "저 대가리 위에 저거 뭐 얹히지 말라고"), nothing of the body higher.
     */
    @Test void itStandsTwoBlocksTallAndNothingStandsOnItsHead(){
        var m=mesh();float low=1e9f,high=-1e9f;
        for(int v=0;v<m.vertices();v++){low=Math.min(low,gy(m,v));high=Math.max(high,gy(m,v));}
        assertEquals(0,low,1e-3,"on its soles");
        assertEquals(32,high,1e-3,"the top of the head is the top of it all");
        assertEquals(2.0,high/16*KingCrimsonRenderer.SCALE,1e-3,"two blocks tall");
        for(int v=0;v<m.vertices();v++)if(gy(m,v)>31){
            assertTrue(Math.abs(gx(m,v))<4.1f&&Math.abs(gz(m,v))<4.5f,"over the shoulders there is only the head");
            assertTrue(weight(m,v,"head")>.99f,"and it is the head's");
        }
    }
    /**
     * Everything of it is blocks (user request: "마크 네모의 틀을 벗어나면 안돼"): at rest every face is square to the body's
     * axes, nothing rounded or slanted, on one grid a quarter of a unit across, and a texel is a block across.
     */
    @Test void everythingIsBlocksOnOneGrid()throws Exception{
        var m=mesh();var tex=texture();
        for(int q=0;q<m.quads();q++){
            int axis=axis(m,q);
            float[] size=new float[3];float ulo=1e9f,uhi=-1e9f,vlo=1e9f,vhi=-1e9f;
            for(int i=0;i<3;i++){
                float lo=99,hi=-99;
                for(int c=0;c<4;c++){
                    float p=m.pos[m.quad[q*4+c]*3+i]*16;lo=Math.min(lo,p);hi=Math.max(hi,p);
                    assertEquals(Math.round(p*4)/4f,p,i!=axis?LAP:axis==1?1e-3f:PULL,"quad "+q+" off the grid");
                }
                size[i]=hi-lo;
            }
            for(int c=0;c<4;c++){int v=m.quad[q*4+c];ulo=Math.min(ulo,m.uv[v*2]*tex.getWidth());uhi=Math.max(uhi,m.uv[v*2]*tex.getWidth());vlo=Math.min(vlo,m.uv[v*2+1]*tex.getHeight());vhi=Math.max(vhi,m.uv[v*2+1]*tex.getHeight());}
            float across=axis==0?size[2]:size[0],along=axis==1?size[2]:size[1];
            assertEquals(across*4,uhi-ulo,.01f,"quad "+q+": a texel a block across");assertEquals(along*4,vhi-vlo,.01f,"quad "+q+": and a block along");
        }
    }
    /**
     * Every quad's corners go round it the way that turns it outwards, as its normal looks: only outer sides are drawn
     * (KingCrimsonModel's render layer, as a block's are).
     */
    @Test void itsFacesTurnOutwards(){
        var m=mesh();
        for(int q=0;q<m.quads();q++){
            int axis=axis(m,q),a=m.quad[q*4],b=m.quad[q*4+1],c=m.quad[q*4+2],i=(axis+1)%3,j=(axis+2)%3;
            float across=(m.pos[b*3+i]-m.pos[a*3+i])*(m.pos[c*3+j]-m.pos[a*3+j])-(m.pos[b*3+j]-m.pos[a*3+j])*(m.pos[c*3+i]-m.pos[a*3+i]);
            float n=m.normal[a*3+axis];boolean outwards=axis==1?n>.5f:n>0;
            assertEquals(outwards,across>0,"quad "+q+" turned in on itself");
        }
    }
    /** Its left is its right's mirror, block for block and texel for texel. */
    @Test void itsLeftIsItsRightsMirror(){
        var m=mesh();var count=new HashMap<String,Integer>();
        for(int v=0;v<m.vertices();v++)count.merge(Math.round(gx(m,v)*1000)+" "+Math.round(gy(m,v)*1000)+" "+Math.round(gz(m,v)*1000)+" "+Math.round(m.uv[v*2]*1e5f)+" "+Math.round(m.uv[v*2+1]*1e5f),1,Integer::sum);
        for(var e:count.entrySet()){
            int cut=e.getKey().indexOf(' ');String mirror=-Integer.parseInt(e.getKey().substring(0,cut))+e.getKey().substring(cut);
            assertEquals(e.getValue(),count.get(mirror),"the mirror of "+e.getKey());
        }
    }
    /**
     * Its eyes are the original's (user requests: "원작 킹크림슨은 눈이 ㅈㄴ 살벌하니까", "원본 킹크림슨은 동그란데", "눈이 너무
     * 크다"): round and small (at most about a sixth of the head across), green round one small black pupil, each the other's
     * mirror, nothing of the head standing out over them, under a black brow line that comes down towards the nose; Epitaph's
     * two small ones over them.
     */
    @Test void itsEyesAreRoundAndSmallAndGlareUnderItsBrow()throws Exception{
        var m=mesh();var front=front();
        for(int side=0;side<2;side++){
            int own=0,epitaph=0,pupils=0,x0=99,x1=-99,y0=999,y1=-999,px=0,py=0;double z=0;
            for(var t:texels()){
                if(!m.quadShines[t.quad]||(t.x<0)!=(side==0))continue;
                int cx=(int)Math.floor(t.x*4),cy=(int)Math.floor(t.y*4);
                // (its surface goes on a block under the brow beside it, unseen; were it covered itself, it would lack blocks below)
                if(!t.equals(front.get(cell(cx,cy))))continue;
                if(t.y>29){epitaph++;assertTrue(green(t.rgb),"Epitaph's eyes are green");continue;}
                own++;x0=Math.min(x0,cx);x1=Math.max(x1,cx);y0=Math.min(y0,cy);y1=Math.max(y1,cy);
                if(own==1)z=t.z;else assertEquals(z,t.z,1e-4,"flat: no block of it stands out of the rest");
                if(sum(t.rgb)<60){pupils++;px=cx;py=cy;}else assertTrue(green(t.rgb),"green round its pupil: "+Integer.toHexString(t.rgb));
            }
            int w=x1-x0+1,h=y1-y0+1;
            assertEquals(5,w,"five blocks across");assertEquals(5,h,"and five high: round, not a slit");
            assertEquals(21,own,"its corners are not of it, and nothing stands out over it");
            assertFalse(m.quadShines[front.get(cell(x0,y0)).quad]||m.quadShines[front.get(cell(x1,y1)).quad]);
            assertEquals(1,pupils,"one small pupil");assertEquals(x0+2,px,"in its middle");assertEquals(y0+2,py,"in its middle");
            assertEquals(2,epitaph,"Epitaph's eye");
            int lo=99,hi=-99;for(var t:texels())if(carrier(m,t.quad).equals("head")&&t.y*4>y0&&t.y*4<y1+1){lo=Math.min(lo,(int)Math.floor(t.x*4));hi=Math.max(hi,(int)Math.floor(t.x*4));}
            assertTrue(w*6<=hi-lo+2,"small: "+w+" of the head's "+(hi-lo+1));
            // the black line over it, row by row: nearer the middle of the face the lower it is
            double last=99;
            for(int cy=y1+2;cy>=y1-2;cy--){
                double mean=0;int ink=0;
                for(int k=1;k<9;k++){var t=front.get(cell(side==0?-1-k:k,cy));if(t!=null&&!m.quadShines[t.quad]&&sum(t.rgb)<90){mean+=k;ink++;}}
                assertTrue(ink>0,"the brow's line at "+cy);
                assertTrue(mean/ink<last,"it comes down towards the nose: "+mean/ink+" after "+last);last=mean/ink;
            }
        }
        for(var e:front.entrySet()){
            var t=e.getValue();var other=front.get(cell(-1-(int)Math.floor(t.x*4),(int)Math.floor(t.y*4)));
            assertNotNull(other);assertEquals(t.rgb,other.rgb,"the face each half the other's mirror at "+t.x+", "+t.y);
        }
    }
    /** Its eyes (its own and Epitaph's) shine by themselves: as bright in the dark as by day, and nothing else of it does; no other stand's do. */
    @Test void onlyItsEyesShineInTheDark()throws Exception{
        var m=mesh();int shining=0;for(boolean s:m.quadShines)if(s)shining++;
        assertTrue(shining>=4&&shining<m.quads()/20,"the eyes: "+shining);
        m.skin(still(m),normals(m),seen(m));
        var dark=new Lights();m.draw(dark,0,0,1,1,1,1,false,1,1);
        assertEquals(m.quads()*4,dark.seen.size());
        for(int q=0;q<m.quads();q++)for(int c=0;c<4;c++)assertEquals(m.quadShines[q]?0xF000F0:0,dark.seen.get(q*4+c),"quad "+q);
        for(boolean s:GoldExperienceMesh.get(GoldSkin.ORIGINAL).quadShines)assertFalse(s,"Gold Experience has none");
        // and no line of its skin shines round them: what of a shining face reaches past the eye is clear
        var tex=texture();int tw=tex.getWidth(),th=tex.getHeight();
        for(int q=0;q<m.quads();q++)if(m.quadShines[q]){
            float[] lo={9,9},hi={-9,-9};
            for(int c=0;c<4;c++)for(int i=0;i<2;i++){float u=m.uv[m.quad[q*4+c]*2+i];lo[i]=Math.min(lo[i],u);hi[i]=Math.max(hi[i],u);}
            for(int y=(int)Math.floor(lo[1]*th);y<hi[1]*th;y++)for(int x=(int)Math.floor(lo[0]*tw);x<hi[0]*tw;x++){
                int c=tex.getRGB(x,y);assertTrue(c>>>24==0||green(c)||sum(c)<60,"its skin shines round its eyes: "+Integer.toHexString(c));
            }
        }
    }
    private static final class Lights implements net.minecraft.client.render.VertexConsumer {
        final java.util.List<Integer> seen=new java.util.ArrayList<>();
        @Override public net.minecraft.client.render.VertexConsumer vertex(double x,double y,double z){return this;}
        @Override public net.minecraft.client.render.VertexConsumer color(int r,int g,int b,int a){return this;}
        @Override public net.minecraft.client.render.VertexConsumer texture(float u,float v){return this;}
        @Override public net.minecraft.client.render.VertexConsumer overlay(int u,int v){return this;}
        @Override public net.minecraft.client.render.VertexConsumer light(int u,int v){return this;}
        @Override public net.minecraft.client.render.VertexConsumer normal(float x,float y,float z){return this;}
        @Override public void next(){}
        @Override public void fixedColor(int r,int g,int b,int a){}
        @Override public void unfixColor(){}
        @Override public void vertex(float x,float y,float z,float r,float g,float b,float a,float u,float v,int overlay,int light,float nx,float ny,float nz){seen.add(light);}
    }
    /**
     * It wears the original's armour: Epitaph's pink face in a frame standing out over its brow, wide shoulder pads with a dark
     * hole before and behind, a belly of white plates before and behind, green scales down the small of its back, a belt whose
     * wings stand out past its waist, a cut stone on either knee, a pointed guard with a black triangle on either elbow and
     * wrist, four green stones on the knuckles of either hand, green stones on its ankles and green soles.
     */
    @Test void itWearsItsArmour()throws Exception{
        int pink=0,plates=0,behind=0,scales=0;int[] pads=new int[2],holes=new int[2],wings=new int[2],knees=new int[2],elbows=new int[2],wrists=new int[2],stones=new int[2],ankles=new int[2],soles=new int[2];
        var knuckles=new java.util.TreeMap<Integer,Integer>();
        for(var t:texels()){
            int s=t.x<0?0:1,r=t.rgb>>16&255,g=t.rgb>>8&255,b=t.rgb&255;float x=Math.abs(t.x);boolean white=Math.min(r,Math.min(g,b))>140,ink=sum(t.rgb)<90;
            if(t.y>28&&t.z<-3.9f&&x<1.6f&&r>b+25&&b>g+15&&r>140)pink++;
            if(x>8&&t.y>20&&white)pads[s]++;
            if(x>4&&x<6.2f&&t.y>20.7f&&t.y<22.8f&&Math.abs(t.z)>1.9f&&Math.abs(t.z)<2.6f&&t.axis==2&&crimson(t.rgb|0x500000)&&sum(t.rgb)<230)holes[s]++;
            if(t.y>14&&t.y<18.6f&&x<2.9f&&white){if(t.z<-1.6f)plates++;if(t.z>1.6f)behind++;}
            if(t.y>13.9f&&t.y<18.1f&&x<.6f&&t.z>2.2f&&green(t.rgb))scales++;
            if(x>4.3f&&x<5.1f&&t.y>13.9f&&t.y<15.9f&&!white&&!crimson(t.rgb)&&Math.abs(t.z)<2.9f)wings[s]++;
            if(t.y>4.4f&&t.y<8.6f&&t.z<-1.9f&&x<3.7f)knees[s]++;
            if(x>7.9f&&t.y>16.9f&&t.y<19.8f&&ink)elbows[s]++;
            if(x>7.4f&&t.y>13.4f&&t.y<16.3f&&ink)wrists[s]++;
            if(x>6.4f&&t.y>11.9f&&t.y<13.4f&&green(t.rgb)){stones[s]++;if(t.axis==0&&s==0)knuckles.merge(Math.round((t.z+1.625f)/1f),1,Integer::sum);}
            if(t.y>1.4f&&t.y<3.8f&&green(t.rgb))ankles[s]++;
            if(t.y<.5f&&green(t.rgb))soles[s]++;
        }
        assertTrue(pink>90,"Epitaph's face: "+pink);assertTrue(plates>200,"the belly's plates: "+plates);assertTrue(behind>200,"and behind: "+behind);assertTrue(scales>60,"scales: "+scales);
        assertEquals(4,knuckles.size(),"a stone on each of the four knuckles: "+knuckles);
        for(int s=0;s<2;s++){
            String which=s==0?"right ":"left ";
            assertTrue(pads[s]>600,which+"shoulder pad: "+pads[s]);assertTrue(holes[s]>60,which+"pad's holes: "+holes[s]);assertTrue(wings[s]>60,which+"wing of the belt: "+wings[s]);
            assertTrue(knees[s]>150,which+"knee: "+knees[s]);assertTrue(elbows[s]>=20,which+"elbow's black triangle: "+elbows[s]);assertTrue(wrists[s]>=20,which+"wrist's: "+wrists[s]);
            assertTrue(stones[s]>60,which+"hand's stones: "+stones[s]);assertTrue(ankles[s]>40,which+"ankle's stones: "+ankles[s]);assertTrue(soles[s]>300,which+"sole: "+soles[s]);
        }
    }
    /** The original's diamonds: its crimson lies between the lines of a raised white lattice, on its head, chest, arms and legs, before and behind. */
    @Test void aWhiteLatticeCrossesItsCrimson()throws Exception{
        var m=mesh();
        for(int sign=-1;sign<=1;sign+=2){
            // as it is seen from straight ahead (and from behind): the outermost texel in each block's place
            var seen=new HashMap<Long,Texel>();final int way=sign;
            for(var t:texels())if(t.axis==2&&t.sign==sign)seen.merge(cell(t.x,t.y),t,(a,b)->a.z*way>=b.z*way?a:b);
            var red=new HashMap<String,Integer>();var white=new HashMap<String,Integer>();
            for(var t:seen.values()){
                if(crimson(t.rgb))red.merge(carrier(m,t.quad),1,Integer::sum);else if(sum(t.rgb)>660)white.merge(carrier(m,t.quad),1,Integer::sum);
            }
            for(String bone:new String[]{"head","chest","right_arm","left_arm","right_forearm","left_forearm","right_leg","left_leg","right_shin","left_shin"}){
                if(sign<0&&bone.endsWith("shin"))continue;             // (its knee's guard and its ankle's cuff cover it before)
                int r=red.getOrDefault(bone,0),w=white.getOrDefault(bone,0);String what=bone+(sign<0?" before: ":" behind: ")+r+" crimson, "+w+" white";
                assertTrue(r>25&&w>15,what);assertTrue(r<8*w&&w<8*r,"crossed all over: "+what);
            }
        }
    }
    /**
     * The light on it is painted, in a few flat tones, not baked into its vertices; and the game lights its upright faces
     * alike whichever way they look (its two lamps, DiffuseLighting's for a level, the shader's sum of them): a round form made
     * of steps is not striped.
     */
    @Test void itsLightIsPaintedAndItsStepsAreNotStriped()throws Exception{
        var m=mesh();
        for(float k:m.shade)assertEquals(1,k,0,"no light baked in");
        var colours=new java.util.HashSet<Integer>();for(var t:texels())colours.add(t.rgb);
        assertTrue(colours.size()>=35&&colours.size()<=110,"a short palette: "+colours.size());
        var a=new org.joml.Vector3f(.2f,1,-.7f).normalize();var b=new org.joml.Vector3f(-.2f,1,.7f).normalize();
        for(int v=0;v<m.vertices();v++){
            float ny=m.normal[v*3+1];if(ny<.3f)continue;            // (what looks down is in shade)
            for(int turn=0;turn<8;turn++){
                var n=new org.joml.Vector3f(m.normal[v*3],ny,m.normal[v*3+2]).rotateY((float)(turn*Math.PI/4));
                assertEquals(1,Math.min(1,.4f+.6f*(Math.max(0,n.dot(a))+Math.max(0,n.dot(b)))),1e-3,"vertex "+v+" as bright as it gets, turned "+turn*45);
            }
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
    /** Its hands and their fingers are its arms' (a rush's afterimage of an arm draws them), and coming out of its user it clenches them. */
    @Test void itsFingersAreItsArmsAndCanMakeAFist()throws Exception{
        for(String side:new String[]{"right","left"})for(String b:new String[]{"_arm","_forearm","_hand","_fingers","_tips"})
            assertEquals(side.equals("left")?GoldExperienceMesh.LEFT_ARM:GoldExperienceMesh.RIGHT_ARM,GoldExperienceMesh.arm(side+b),side+b);
        var summon=json("/assets/celestialfall/stands/king_crimson_poses.json").getAsJsonObject("summon");
        for(String side:new String[]{"right","left"}){
            double closed=0;for(String b:new String[]{"_fingers","_tips"})closed+=Math.abs(summon.getAsJsonObject(side+b).getAsJsonArray("rot").get(2).getAsDouble());
            assertTrue(closed>140&&closed<180,side+" fist closed "+closed+" degrees");
        }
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
            assertTrue(Math.abs(f.get(0).getAsDouble())>5.5||f.get(2).getAsDouble()<-3.5&&Math.abs(f.get(0).getAsDouble())>5,side+" hand by its side, beside its hips or ahead of them: "+f);
        }
        assertTrue(idle.getAsJsonArray("right").get(2).getAsDouble()<idle.getAsJsonArray("left").get(2).getAsDouble()-2,"its right hand the further ahead");
        var poses=json("/assets/celestialfall/stands/king_crimson_poses.json").getAsJsonObject("idle");
        double pitch=0;for(var b:new String[]{"hips","torso","chest","neck","head"})pitch+=poses.getAsJsonObject(b).getAsJsonArray("rot").get(0).getAsDouble();
        assertTrue(pitch>4&&pitch<14,"its head tipped down to glare: "+pitch);
    }
}
