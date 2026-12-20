package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonParser;
import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.stand.StoneFreeLook;
import dev.sangwoo.celestialfall.stand.StoneFreeStance;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Stone Free's stances as the poses file gives them (tools/stand/make_stone_free.py writes it), and a bone's pose in a
 * frame (2.197.0, user request: "스톤프리도 다른 스탠드들 처럼 생기를 넣어주자"), as Crazy Diamond's are ({@link
 * CrazyDiamondPoses}, whose arithmetic of turns this shares: {@link StarPlatinumPoses}): the stances its look holds weighed
 * together, each turn taken the short way to the next, and its own movement on top ({@link StoneFreeMotion}: its idle),
 * stilled as it curls up. The bones are the model's own; nothing of the model is changed.
 */
final class StoneFreePoses {
    static final String FILE="/assets/celestialfall/stands/stone_free_poses.json";
    private static final float[] REST=new float[6];
    /** Per stance: each bone's turn (degrees, as Blockbench writes it) and offset (units). */
    private static List<Map<String,float[]>> stances;
    private final Map<String,StoneFreeMotion> motions=new HashMap<>();
    private final double[] qa=new double[4],qb=new double[4],e=new double[3];

    /**
     * The bone's turn x, y, z (degrees, Blockbench's way) and offset x, y, z (units) for a stand's look at {@code seconds}
     * on the clock: its stances weighed together (in the order of the stances; the model's bones have no turns of their
     * own), and its own movement on top, mostly stilled while it is curled up and (2.199.0) wholly while it fights (the
     * guard and its rush's stances: StoneFreeLook.fighting).
     */
    void blend(String bone,StoneFreeLook look,double seconds,float[] out){
        stance(bone,look,out);
        float[] w=look.weights;
        float calm=1-.75f*w[StoneFreeStance.SUMMON]-look.fighting();
        motions.computeIfAbsent(bone,StoneFreeMotion::of).add(out,seconds,Math.max(0,Math.min(1,calm)),Math.max(0,Math.min(1,w[StoneFreeStance.IDLE])));
        // (2.215.0) its beatdown's acting on top (StoneFreeLook.act)
        if(look.acted){int part=parts.computeIfAbsent(bone,StoneFreeLook::part);if(part>=0)for(int i=0;i<6;i++)out[i]+=look.act[part*6+i];}
    }
    private final Map<String,Integer> parts=new HashMap<>();
    /** The stances alone, weighed together, without the bone's own movement. */
    void stance(String bone,StoneFreeLook look,float[] out){
        var all=stances();float[] w=look.weights;
        float acc=0;int held=0;
        for(int i=0;i<w.length&&i<all.size();i++){
            float k=w[i];if(k<=1e-4f)continue;
            float[] a=all.get(i).getOrDefault(bone,REST);held++;
            if(acc==0){System.arraycopy(a,0,out,0,6);StarPlatinumPoses.quat(a[0],a[1],a[2],qa);acc=k;continue;}
            float f=k/(acc+k);
            for(int j=0;j<6;j++)out[j]+=(a[j]-out[j])*f;
            StarPlatinumPoses.quat(a[0],a[1],a[2],qb);StarPlatinumPoses.slerp(qa,qb,f);acc+=k;
        }
        if(held==0)System.arraycopy(all.get(StoneFreeStance.IDLE).getOrDefault(bone,REST),0,out,0,6);
        else if(held>1){
            StarPlatinumPoses.euler(qa,e);
            // written as angles on the branch nearest the angles weighed directly
            double[] near={out[0],out[1],out[2]},other={e[0]+180,180-e[1],e[2]+180};
            double[] pick=StarPlatinumPoses.distance(e,near)<=StarPlatinumPoses.distance(other,near)?e:other;
            for(int i=0;i<3;i++)out[i]=(float)(near[i]+StarPlatinumPoses.wrap(pick[i]-near[i]));
        }
    }
    static List<Map<String,float[]>> stances(){
        if(stances!=null)return stances;
        var list=new ArrayList<Map<String,float[]>>();
        try(var in=StoneFreePoses.class.getResourceAsStream(FILE)){
            var root=JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in,"poses"),StandardCharsets.UTF_8)).getAsJsonObject();
            for(String stance:StoneFreeStance.NAMES){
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
            CelestialFall.LOGGER.error("Stone Free's poses could not be read",ex);
            list.clear();for(int i=0;i<StoneFreeStance.NAMES.size();i++)list.add(Map.of());
        }
        stances=list;return list;
    }
}
