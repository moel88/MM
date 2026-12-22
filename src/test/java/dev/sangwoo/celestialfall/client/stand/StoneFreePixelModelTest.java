package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The files of Stone Free's skin "픽셀" (StoneSkin.PIXEL; its own look from 2.189.0 to 2.229.0, StoneFreeModelTest has what
 * it is since): the Blockbench model the user made and sent ("StoneFree_V8.bbmodel", 2.198.0, user request with the file:
 * "모델 이걸로 변경"; before it V4 and V3), put in as it is (tools/stand/import_stone_free.py writes it out as Blockbench exports a Bedrock model). These hold it to the
 * file that was sent: every bone, every cube and every face's place on the texture, and the texture byte for byte. The
 * values here are made straight from that file (tools/stand/fingerprint_stone_free.py, which shares nothing with the
 * importer), never copied from what the importer wrote.
 */
class StoneFreePixelModelTest {
    private static final String[] FACES={"north","east","south","west","up","down"};
    private JsonObject json(String path)throws Exception{
        try(var in=getClass().getResourceAsStream(path)){assertNotNull(in,path);return JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();}
    }
    private JsonObject geometry()throws Exception{return json("/assets/celestialfall/geo/entity/stone_free_pixel.geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();}
    private List<JsonObject> bones()throws Exception{
        var list=new ArrayList<JsonObject>();for(var b:geometry().getAsJsonArray("bones"))list.add(b.getAsJsonObject());return list;
    }
    private byte[] textureBytes()throws Exception{
        try(var in=getClass().getResourceAsStream("/assets/celestialfall/textures/entity/stone_free_pixel.png")){assertNotNull(in);return in.readAllBytes();}
    }
    private static String q(double x){return Long.toString(Math.round(x*1e6));}
    private static String q(JsonArray a,int i){return q(a.get(i).getAsDouble());}
    private static String hex(byte[] bytes)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}

    /**
     * Every bone (its name, its parent, its pivot) and every cube (its corner, its size and each face's rectangle on the
     * texture) in the model's order, to a millionth of a unit: the digest of the same list made straight from the file
     * the user sent (not through the tool that wrote the geo.json).
     */
    @Test void itIsTheModelTheUserSentBoneForBoneAndCubeForCube()throws Exception{
        var lines=new ArrayList<String>();
        for(var b:bones()){
            var p=b.getAsJsonArray("pivot");
            lines.add("B|"+b.get("name").getAsString()+"|"+(b.has("parent")?b.get("parent").getAsString():"")+"|"+q(p,0)+","+q(p,1)+","+q(p,2));
            if(!b.has("cubes"))continue;
            for(var c:b.getAsJsonArray("cubes")){
                var cube=c.getAsJsonObject();var o=cube.getAsJsonArray("origin");var s=cube.getAsJsonArray("size");
                var parts=new ArrayList<String>(List.of(q(o,0),q(o,1),q(o,2),q(s,0),q(s,1),q(s,2)));
                for(String f:FACES){
                    var face=cube.getAsJsonObject("uv").getAsJsonObject(f);var uv=face.getAsJsonArray("uv");var size=face.getAsJsonArray("uv_size");
                    parts.addAll(List.of(q(uv,0),q(uv,1),q(size,0),q(size,1)));
                }
                lines.add("C|"+String.join(",",parts));
            }
        }
        assertEquals(33+393,lines.size(),"33 bones and 393 cubes");
        assertEquals("f3ce29962c51cb8ba2d0eed2696c4d5aaf400b4ab0c02b61595f943dd5e8e25d",hex(String.join("\n",lines).getBytes(StandardCharsets.UTF_8)));
    }

    /** The texture is the one the model carried, byte for byte: 128 x 128 (2.198.0; it was 256 x 256), as the geo.json says. */
    @Test void itsTextureIsTheModelsOwnByteForByte()throws Exception{
        assertEquals("b13d3ae05daca84305a2be806c337486475ca3054a2692325c73ab5e54971de8",hex(textureBytes()));
        var image=ImageIO.read(new java.io.ByteArrayInputStream(textureBytes()));
        var d=geometry().getAsJsonObject("description");
        assertEquals(128,image.getWidth());assertEquals(128,image.getHeight());
        assertEquals(image.getWidth(),d.get("texture_width").getAsInt());assertEquals(image.getHeight(),d.get("texture_height").getAsInt());
    }

    /**
     * Nothing of ours on it: no cube is turned or inflated (the model has none), every face is there, lies inside the
     * texture on painted texels only (no hole in a face), and the up and down faces are written from their far corner
     * with a negative size, the sides from their near corner with a positive one (Blockbench's own export, which GeckoLib
     * reads).
     */
    @Test void everyFaceLiesOnPaintedTexelsAsBlockbenchWritesIt()throws Exception{
        var image=ImageIO.read(new java.io.ByteArrayInputStream(textureBytes()));int faces=0;
        for(var b:bones()){
            assertFalse(b.has("rotation"),b.get("name").getAsString());
            if(!b.has("cubes"))continue;
            for(var c:b.getAsJsonArray("cubes")){
                var cube=c.getAsJsonObject();
                assertFalse(cube.has("rotation"));assertFalse(cube.has("pivot"));assertFalse(cube.has("inflate"));assertFalse(cube.has("mirror"));
                var s=cube.getAsJsonArray("size");for(int i=0;i<3;i++)assertTrue(s.get(i).getAsDouble()>0,"a cube with no thickness");
                assertEquals(6,cube.getAsJsonObject("uv").size());
                for(String f:FACES){
                    var face=cube.getAsJsonObject("uv").getAsJsonObject(f);assertFalse(face.has("uv_rotation"));
                    double u=face.getAsJsonArray("uv").get(0).getAsDouble(),v=face.getAsJsonArray("uv").get(1).getAsDouble();
                    double w=face.getAsJsonArray("uv_size").get(0).getAsDouble(),h=face.getAsJsonArray("uv_size").get(1).getAsDouble();
                    boolean flat=f.equals("up")||f.equals("down");
                    assertTrue(flat?w<0&&h<0:w>0&&h>0,f+" "+w+" "+h);
                    int x0=(int)Math.min(u,u+w),x1=(int)Math.max(u,u+w),y0=(int)Math.min(v,v+h),y1=(int)Math.max(v,v+h);
                    assertTrue(x0>=0&&y0>=0&&x1<=image.getWidth()&&y1<=image.getHeight(),"a face outside the texture");
                    for(int y=y0;y<y1;y++)for(int x=x0;x<x1;x++)assertEquals(255,image.getRGB(x,y)>>>24,"a face on an unpainted texel at "+x+","+y);
                    faces++;
                }
            }
        }
        assertEquals(393*6,faces);
    }

    /**
     * Its build: soles on the ground and the top of its head 31.68 units up (1.98 blocks at a sixteenth of a block a
     * unit), as wide as it is built, the same on its left as on its right; and the bones a pose will turn are all there
     * under one root, each side's the other's mirror: the body's from the pelvis up to the head with its crown and its
     * shades, either arm down to its five fingers, either leg down to its foot.
     */
    @Test void itStandsAsItIsBuiltOnItsOwnSkeleton()throws Exception{
        double[] lo={1e9,1e9,1e9},hi={-1e9,-1e9,-1e9};
        Map<String,JsonObject> named=new HashMap<>();
        for(var b:bones()){
            assertNull(named.put(b.get("name").getAsString(),b),"two bones of one name");
            if(!b.has("cubes"))continue;
            for(var c:b.getAsJsonArray("cubes")){
                var o=c.getAsJsonObject().getAsJsonArray("origin");var s=c.getAsJsonObject().getAsJsonArray("size");
                for(int i=0;i<3;i++){lo[i]=Math.min(lo[i],o.get(i).getAsDouble());hi[i]=Math.max(hi[i],o.get(i).getAsDouble()+s.get(i).getAsDouble());}
            }
        }
        assertEquals(0,lo[1],1e-6);assertEquals(31.68366,hi[1],1e-5);
        assertEquals(7.0,hi[0],1e-5);assertEquals(-7.0,lo[0],1e-5);
        assertEquals(33,named.size());
        for(var b:named.values()){
            String name=b.get("name").getAsString();
            if(name.equals("root")){assertFalse(b.has("parent"));continue;}
            assertTrue(named.containsKey(b.get("parent").getAsString()),name+"'s parent");
            if(!name.startsWith("left_"))continue;
            var other=named.get("right_"+name.substring(5));assertNotNull(other,name+"'s mirror");
            var p=b.getAsJsonArray("pivot");var m=other.getAsJsonArray("pivot");
            assertEquals(-p.get(0).getAsDouble(),m.get(0).getAsDouble(),1e-6);assertEquals(p.get(1).getAsDouble(),m.get(1).getAsDouble(),1e-6);assertEquals(p.get(2).getAsDouble(),m.get(2).getAsDouble(),1e-6);
            assertEquals(b.has("cubes")?b.getAsJsonArray("cubes").size():0,other.has("cubes")?other.getAsJsonArray("cubes").size():0,name+"'s cubes");
        }
        // Bedrock's frame: the right side at -x
        assertTrue(named.get("right_arm").getAsJsonArray("pivot").get(0).getAsDouble()<0);
        for(String name:List.of("body","pelvis","waist","chest","neck","head","crown","shades","right_shoulder","right_forearm","right_hand","right_index","right_middle","right_ring","right_little","right_thumb","right_leg","right_shin","right_foot"))
            assertTrue(named.containsKey(name),name);
        assertEquals("head",named.get("shades").get("parent").getAsString());assertEquals("chest",named.get("left_arm").get("parent").getAsString());assertEquals("body",named.get("left_leg").get("parent").getAsString());
        assertNotNull(getClass().getResourceAsStream("/assets/celestialfall/animations/entity/stone_free.animation.json"));
    }
}
