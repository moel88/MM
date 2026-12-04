package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sangwoo.celestialfall.stand.StarPlatinumStance;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Star Platinum's box-built figure's files (tools/stand/make_star_platinum_classic.py: its own look from 2.50.0 to
 * 2.165.0, its skin "클래식" since 2.166.0) and the motion on top of every body's stances (2.50.0, StarPlatinumMotion,
 * written in this figure's units).
 */
class StarPlatinumClassicModelTest {
    private JsonObject json(String path)throws Exception{
        try(var in=getClass().getResourceAsStream(path)){assertNotNull(in,path);return JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();}
    }
    private JsonObject geometry()throws Exception{return json("/assets/celestialfall/geo/entity/star_platinum_classic.geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();}
    private Map<String,JsonObject> bones()throws Exception{
        var map=new HashMap<String,JsonObject>();for(var b:geometry().getAsJsonArray("bones"))map.put(b.getAsJsonObject().get("name").getAsString(),b.getAsJsonObject());return map;
    }

    @Test void everyFaceIsPaintedInsideTheTexture()throws Exception{
        var g=geometry();var d=g.getAsJsonObject("description");
        java.awt.image.BufferedImage tex;
        try(var in=getClass().getResourceAsStream("/assets/celestialfall/textures/entity/star_platinum_classic.png")){assertNotNull(in);tex=ImageIO.read(in);}
        assertEquals(tex.getWidth(),d.get("texture_width").getAsInt());assertEquals(tex.getHeight(),d.get("texture_height").getAsInt());
        int faces=0;
        for(var b:g.getAsJsonArray("bones"))if(b.getAsJsonObject().has("cubes"))for(var c:b.getAsJsonObject().getAsJsonArray("cubes"))
            for(var f:c.getAsJsonObject().getAsJsonObject("uv").entrySet()){
                var uv=f.getValue().getAsJsonObject().getAsJsonArray("uv");var size=f.getValue().getAsJsonObject().getAsJsonArray("uv_size");
                int x=uv.get(0).getAsInt(),y=uv.get(1).getAsInt(),w=size.get(0).getAsInt(),h=size.get(1).getAsInt();
                assertTrue(x>=0&&y>=0&&w>0&&h>0&&x+w<=tex.getWidth()&&y+h<=tex.getHeight(),"a face's texture runs off the atlas");
                faces++;
            }
        assertTrue(faces>1000,"faces "+faces);
    }
    /**
     * The Star Finger's fingers (2.60.0): the game stretches their bone along -y about its pivot (StarPlatinumRenderer),
     * so they must lie wholly below it, as long as the renderer takes them to be, and the stances name where they leave
     * the fist and which way they point.
     */
    @Test void theStarFingersFingersRunDownFromTheirPivotToBeStretched()throws Exception{
        var finger=bones().get("right_finger");assertNotNull(finger,"the right hand's fingers");
        assertEquals("right_hand",finger.get("parent").getAsString());
        double pivot=finger.getAsJsonArray("pivot").get(1).getAsDouble();
        var cubes=finger.getAsJsonArray("cubes");assertEquals(2,cubes.size(),"the first two fingers");
        for(var c:cubes){
            var o=c.getAsJsonObject().getAsJsonArray("origin");var z=c.getAsJsonObject().getAsJsonArray("size");
            assertEquals(pivot,o.get(1).getAsDouble()+z.get(1).getAsDouble(),1e-3,"they start at the pivot");
            assertEquals(StarPlatinumRenderer.FINGER_LEN,z.get(1).getAsDouble(),1e-3,"as long as the renderer takes them to be");
            assertFalse(c.getAsJsonObject().getAsJsonObject("uv").has("up"),"no face across them inside the fist");
        }
        var fists=json("/assets/celestialfall/stands/star_platinum_classic_fists.json");
        for(String stance:new String[]{"wind_finger","star_finger"}){
            var way=fists.getAsJsonObject(stance).getAsJsonArray("right_finger_way");
            assertTrue(-way.get(2).getAsDouble()>.85,stance+": the fingers point ahead, "+way);
        }
    }
    @Test void everyBoneHangsFromTheRigAndTheStancesNameOnlyItsBones()throws Exception{
        var bones=bones();
        for(String name:new String[]{"root","hips","chest","head","right_arm","left_arm","right_forearm","left_hand","right_leg","left_foot","scarf_tail_2","cloth_front_2"})
            assertTrue(bones.containsKey(name),name);
        for(var b:bones.values())if(b.has("parent"))assertTrue(bones.containsKey(b.get("parent").getAsString()),b.get("name")+"'s parent");
        var poses=json("/assets/celestialfall/stands/star_platinum_classic_poses.json");
        assertEquals(new java.util.TreeSet<>(StarPlatinumStance.NAMES),new java.util.TreeSet<>(poses.keySet()));
        for(var stance:poses.entrySet())for(var bone:stance.getValue().getAsJsonObject().keySet())assertTrue(bones.containsKey(bone),stance.getKey()+" turns "+bone);
    }
    @Test void itStandsOnItsSoles()throws Exception{
        // the feet hang from bones that do not turn at rest: their cubes' lowest faces are the model's floor
        double low=1e9;
        for(var b:geometry().getAsJsonArray("bones"))if(!b.getAsJsonObject().has("rotation")&&b.getAsJsonObject().has("cubes"))
            for(var c:b.getAsJsonObject().getAsJsonArray("cubes"))low=Math.min(low,c.getAsJsonObject().getAsJsonArray("origin").get(1).getAsDouble());
        assertEquals(0,low,1e-6);
    }
    @Test void everyBoneMovesSmoothlyFrameToFrame()throws Exception{
        int moving=0;
        // at rest; in the art's wind; following a running user; in the gust of coming out (2.51.0)
        var looks=new dev.sangwoo.celestialfall.stand.StarPlatinumLook[4];float[] limits={1.5f,2f,2f,3f};
        for(int i=0;i<4;i++)looks[i]=new dev.sangwoo.celestialfall.stand.StarPlatinumLook().only(i==1||i==3?StarPlatinumStance.HERO:StarPlatinumStance.IDLE);
        looks[2].speed=6;looks[2].lean=13;looks[3].gust=1;
        for(var name:bones().keySet()){
            var m=StarPlatinumMotion.of(name);if(m.kind()!=StarPlatinumMotion.STILL)moving++;
            if(name.startsWith("hair_")||name.startsWith("cloth_")||name.startsWith("scarf_t")||name.endsWith("_leg")||name.endsWith("_foot")||name.equals("root"))assertNotEquals(StarPlatinumMotion.STILL,m.kind(),name);
            for(int l=0;l<looks.length;l++){
                float[] last=null;
                for(int frame=0;frame<=60*20;frame++){
                    float[] p=new float[6];m.add(p,frame/60.0,looks[l]);
                    // a hair tip may whip fast in a gust, but no bone jumps between two frames
                    if(last!=null)for(int i=0;i<6;i++)assertTrue(Math.abs(p[i]-last[i])<(i<3?limits[l]:.1f),name+" jumps "+(p[i]-last[i])+" in a 60 fps frame (look "+l+")");
                    last=p;
                }
            }
        }
        assertTrue(moving>100,"moving bones "+moving);
        // a change of stance eases in and out over CROSSFADE ticks: never more than half a tick's worth of a linear blend a frame
        float last=StarPlatinumStance.crossfade(0);assertEquals(0,last);
        for(int frame=1;frame<=60;frame++){float k=StarPlatinumStance.crossfade(frame*20f/60);assertTrue(k-last>=0&&k-last<1.5f/StarPlatinumStance.CROSSFADE/3+1e-6);last=k;}
        assertEquals(1,last,1e-6);
    }
    @Test void atRestTheHairStreamsAndTheBodyFloatsSlowly(){
        // the user asked for hair that moves a lot and a slow rise and sink (2.51.0)
        var look=new dev.sangwoo.celestialfall.stand.StarPlatinumLook().only(StarPlatinumStance.IDLE);
        var tip=StarPlatinumMotion.of("hair_07_3");var root=StarPlatinumMotion.of("root");
        float lo=1e9f,hi=-1e9f,yLo=1e9f,yHi=-1e9f;int turns=0;float lastY=0,lastDy=0;
        for(int frame=0;frame<=60*12;frame++){
            float[] p=new float[6];tip.add(p,frame/60.0,look);lo=Math.min(lo,p[0]);hi=Math.max(hi,p[0]);
            float[] r=new float[6];root.add(r,frame/60.0,look);yLo=Math.min(yLo,r[4]);yHi=Math.max(yHi,r[4]);
            float dy=r[4]-lastY;if(frame>1&&Math.signum(dy)!=Math.signum(lastDy)&&dy!=0)turns++;lastDy=dy;lastY=r[4];
        }
        assertTrue(hi-lo>30,"a hair tip sways "+(hi-lo)+" degrees");
        // about 0.12 of a block up and down (units of 0.05 blocks at its size), turning back about every 1.8 seconds
        assertEquals(2*StarPlatinumMotion.BOB,yHi-yLo,.15);
        assertTrue(turns>=5&&turns<=8,"turns "+turns);
    }
}
