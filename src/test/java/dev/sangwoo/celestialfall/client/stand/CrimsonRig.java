package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonParser;
import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** (2.232.0) King Crimson's skeleton placed as the game places it (GeckoLib, KingCrimsonModel.show), for the tests: where each part of it is in a look, at a time. */
final class CrimsonRig {
    record Bone(String name,String parent,float x,float y,float z){}
    static final List<Bone> BONES=read();
    final KingCrimsonPoses poses=new KingCrimsonPoses();
    /** Each bone's place in the frame posed (blocks, the game's own frame: the geo.json's with x the other way). */
    final Map<String,Matrix4f> at=new HashMap<>();
    private static List<Bone> read(){
        try(var in=CrimsonRig.class.getResourceAsStream("/assets/celestialfall/geo/entity/king_crimson.geo.json")){
            var list=new ArrayList<Bone>();
            for(var e:JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in),StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")){
                var o=e.getAsJsonObject();var p=o.getAsJsonArray("pivot");
                list.add(new Bone(o.get("name").getAsString(),o.has("parent")?o.get("parent").getAsString():null,p.get(0).getAsFloat(),p.get(1).getAsFloat(),p.get(2).getAsFloat()));
            }
            return list;
        }catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
    }
    CrimsonRig pose(KingCrimsonLook look,double seconds){
        float[] p=new float[6];
        for(var b:BONES){
            poses.pose(b.name,look,seconds,p);
            var m=b.parent==null?new Matrix4f():new Matrix4f(at.get(b.parent));
            float x=-b.x/16,y=b.y/16,z=b.z/16;
            at.put(b.name,m.translate(-p[3]/16,p[4]/16,p[5]/16).translate(x,y,z).rotateZ((float)Math.toRadians(p[2])).rotateY(-(float)Math.toRadians(p[1])).rotateX(-(float)Math.toRadians(p[0])).translate(-x,-y,-z));
        }
        return this;
    }
    /** Where a point of the body at rest (units, the geo.json's frame: its right at -x, its front at -z) is as {@code bone} carries it. */
    Vector3f point(String bone,double x,double y,double z){return out(at.get(bone).transformPosition(new Vector3f((float)(-x/16),(float)(y/16),(float)(z/16))));}
    /** Where a place (units) is on the body at rest, seen from {@code bone}. */
    Vector3f within(String bone,Vector3f place){return out(new Matrix4f(at.get(bone)).invert().transformPosition(new Vector3f(-place.x/16,place.y/16,place.z/16)));}
    private static Vector3f out(Vector3f v){return v.set(-v.x*16,v.y*16,v.z*16);}
    Quaternionf turn(String bone){return at.get(bone).getNormalizedRotation(new Quaternionf());}
    /** The angle between two turns (degrees). */
    static double between(Quaternionf a,Quaternionf b){return Math.toDegrees(2*Math.acos(Math.min(1,Math.abs(a.x*b.x+a.y*b.y+a.z*b.z+a.w*b.w))));}
    /** The lowest point of the whole body in the frame posed (units). */
    float lowest(){
        var m=KingCrimsonRenderer.mesh();int n=m.bones.length;var p=new Matrix4f[n];var q=new Matrix3f[n];var seen=new boolean[n];
        for(int i=0;i<n;i++){p[i]=at.get(m.bones[i]);q[i]=p[i].normal(new Matrix3f());seen[i]=true;}
        m.skin(p,q,seen,false,new Vector3f(0,1,0));
        float low=99;for(int v=0;v<m.vertices();v++)low=Math.min(low,m.y(v));return low*16;
    }
    /** The points of a fist (its block: corners, middles of its edges and faces, its middle), as {@code side}'s hand carries them. */
    List<Vector3f> fist(String side){
        var list=new ArrayList<Vector3f>();int s=side.equals("right")?-1:1;
        for(int i=0;i<27;i++)list.add(point(side+"_hand",s*5.75+(i%3-1)*1.5,12.5+(i/3%3-1),(i/9-1)*1.75));
        return list;
    }
    /** How deep the deepest of {@code points} is inside its head's block (units; 0 none). */
    double inHead(List<Vector3f> points){
        double deep=0;for(var p:points){var q=within("head",p);deep=Math.max(deep,Math.min(Math.min(4-Math.abs(q.x),4-Math.abs(q.z)),Math.min(q.y-24,32-q.y)));}
        return deep;
    }
}
