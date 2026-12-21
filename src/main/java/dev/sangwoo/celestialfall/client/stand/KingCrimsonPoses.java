package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonParser;
import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.stand.KingCrimsonStance;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * King Crimson's stances as the poses file gives them (tools/stand/make_king_crimson.py writes it), and a bone's pose in a
 * frame (2.225.0): going over from one stance to the next its whole turn goes the short way from the one to the other, as
 * Crazy Diamond's do ({@link CrazyDiamondPoses}, whose arithmetic of turns this shares: {@link StarPlatinumPoses}), and its
 * own movement comes on top: so far Gold Experience's own look's ({@link GoldExperienceMotion}, the same skeleton), as Crazy
 * Diamond's figure first had.
 */
final class KingCrimsonPoses {
    static final String FILE="/assets/celestialfall/stands/king_crimson_poses.json";
    private static final float[] REST=new float[6];
    /** Per stance: each bone's turn (degrees, as Blockbench writes it) and offset (units). */
    private static List<Map<String,float[]>> stances;
    private final Map<String,GoldExperienceMotion> motions=new HashMap<>();
    private final double[] qa=new double[4],qb=new double[4],e=new double[3];

    /**
     * The bone's turn x, y, z (degrees, Blockbench's way) and offset x, y, z (units) at {@code seconds} on the clock,
     * the share {@code k} of the way over from the stance {@code from} to the stance {@code to}: standing to be looked at
     * it does not float, curled up it hardly does.
     */
    void pose(String bone,int from,int to,float k,double seconds,float[] out){
        stance(bone,from,to,k,out);
        float calm=1-share(KingCrimsonStance.STAND,from,to,k)-.75f*share(KingCrimsonStance.SUMMON,from,to,k);
        motions.computeIfAbsent(bone,GoldExperienceMotion::of).add(out,seconds,Math.max(0,Math.min(1,calm)));
    }
    private static float share(int stance,int from,int to,float k){return (to==stance?k:0)+(from==stance?1-k:0);}
    /** The stances alone, without the bone's own movement (its own turn in the model is none: the skeleton has no turns). */
    void stance(String bone,int from,int to,float k,float[] out){
        var all=stances();
        float[] a=all.get(Math.floorMod(from,all.size())).getOrDefault(bone,REST),b=all.get(Math.floorMod(to,all.size())).getOrDefault(bone,REST);
        if(from==to||k>=1){System.arraycopy(b,0,out,0,6);return;}
        if(k<=0){System.arraycopy(a,0,out,0,6);return;}
        for(int i=0;i<6;i++)out[i]=a[i]+(b[i]-a[i])*k;
        StarPlatinumPoses.quat(a[0],a[1],a[2],qa);StarPlatinumPoses.quat(b[0],b[1],b[2],qb);
        StarPlatinumPoses.slerp(qa,qb,k);StarPlatinumPoses.euler(qa,e);
        // written as angles on the branch nearest the angles blended directly
        double[] near={out[0],out[1],out[2]},other={e[0]+180,180-e[1],e[2]+180};
        double[] pick=StarPlatinumPoses.distance(e,near)<=StarPlatinumPoses.distance(other,near)?e:other;
        for(int i=0;i<3;i++)out[i]=(float)(near[i]+StarPlatinumPoses.wrap(pick[i]-near[i]));
    }
    static List<Map<String,float[]>> stances(){
        if(stances!=null)return stances;
        var list=new ArrayList<Map<String,float[]>>();
        try(var in=KingCrimsonPoses.class.getResourceAsStream(FILE)){
            var root=JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in,"poses"),StandardCharsets.UTF_8)).getAsJsonObject();
            for(String stance:KingCrimsonStance.NAMES){
                var map=new HashMap<String,float[]>();var bones=root.getAsJsonObject(stance);
                if(bones!=null)for(var entry:bones.entrySet()){
                    var o=entry.getValue().getAsJsonObject();float[] v=new float[6];
                    if(o.has("rot"))for(int i=0;i<3;i++)v[i]=o.getAsJsonArray("rot").get(i).getAsFloat();
                    if(o.has("pos"))for(int i=0;i<3;i++)v[3+i]=o.getAsJsonArray("pos").get(i).getAsFloat();
                    map.put(entry.getKey(),v);
                }
                list.add(map);
            }
        }catch(Exception ex){
            CelestialFall.LOGGER.error("King Crimson's poses could not be read",ex);
            list.clear();for(int i=0;i<KingCrimsonStance.NAMES.size();i++)list.add(Map.of());
        }
        stances=list;return list;
    }
}
