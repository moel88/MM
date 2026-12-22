package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonParser;
import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.stand.CrazyDiamondStance;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Crazy Diamond's stances as the poses file gives them (tools/stand/make_crazy_diamond.py writes it), and a bone's pose
 * in a frame (2.168.0): going over from one stance to the next its whole turn goes the short way from the one to the
 * other, as Gold Experience's do ({@link GoldExperiencePoses}, whose arithmetic of turns this shares: {@link
 * StarPlatinumPoses}), and its own movement comes on top ({@link CrazyDiamondMotion}, 2.169.0: its idle, breathing deep,
 * floating heavily, its weight shifting, its fists clenching once every two breaths; 2.168.0 borrowed Gold Experience's
 * own look's, {@link GoldExperienceMotion}, the same skeleton). (2.229.0) Each skin has its own model and stances ({@link
 * DiamondSkin}): one of these goes by one skin's.
 */
final class CrazyDiamondPoses {
    private static final float[] REST=new float[6];
    /** Per skin, per stance: each bone's turn (degrees, as Blockbench writes it) and offset (units). */
    private static final Map<DiamondSkin,List<Map<String,float[]>>> STANCES=new java.util.EnumMap<>(DiamondSkin.class);
    private final DiamondSkin skin;
    private final Map<String,CrazyDiamondMotion> motions=new HashMap<>();
    private final double[] qa=new double[4],qb=new double[4],e=new double[3];

    CrazyDiamondPoses(){this(DiamondSkin.ORIGINAL);}
    CrazyDiamondPoses(DiamondSkin skin){this.skin=skin;}

    /**
     * The bone's turn x, y, z (degrees, Blockbench's way) and offset x, y, z (units) at {@code seconds} on the clock,
     * the share {@code k} of the way over from the stance {@code from} to the stance {@code to}: standing to be looked at
     * it does not float, curled up it hardly does.
     */
    void pose(String bone,int from,int to,float k,double seconds,float[] out){
        stance(bone,from,to,k,out);
        float calm=1-share(CrazyDiamondStance.STAND,from,to,k)-.75f*share(CrazyDiamondStance.SUMMON,from,to,k);
        motions.computeIfAbsent(bone,CrazyDiamondMotion::of).add(out,seconds,Math.max(0,Math.min(1,calm)));
    }
    private static float share(int stance,int from,int to,float k){return (to==stance?k:0)+(from==stance?1-k:0);}
    /**
     * (2.170.0) The bone's pose for a stand's look: its stances weighed together (each turn taken the short way to the
     * next, in the order of the stances; the skeleton has no turns of its own), and its own movement on top, stilled as it
     * stands straight, curls up or fights (the guard, the rush's stances: CrazyDiamondLook.fighting).
     */
    void blend(String bone,dev.sangwoo.celestialfall.stand.CrazyDiamondLook look,double seconds,float[] out){
        var all=stances(skin);float[] w=look.weights;
        float acc=0;int held=0;
        for(int i=0;i<w.length&&i<all.size();i++){
            float k=w[i];if(k<=1e-4f)continue;
            float[] a=all.get(i).getOrDefault(bone,REST);held++;
            if(acc==0){System.arraycopy(a,0,out,0,6);StarPlatinumPoses.quat(a[0],a[1],a[2],qa);acc=k;continue;}
            float f=k/(acc+k);
            for(int j=0;j<6;j++)out[j]+=(a[j]-out[j])*f;
            StarPlatinumPoses.quat(a[0],a[1],a[2],qb);StarPlatinumPoses.slerp(qa,qb,f);acc+=k;
        }
        if(held==0)System.arraycopy(all.get(CrazyDiamondStance.IDLE).getOrDefault(bone,REST),0,out,0,6);
        else if(held>1){
            StarPlatinumPoses.euler(qa,e);
            // written as angles on the branch nearest the angles weighed directly
            double[] near={out[0],out[1],out[2]},other={e[0]+180,180-e[1],e[2]+180};
            double[] pick=StarPlatinumPoses.distance(e,near)<=StarPlatinumPoses.distance(other,near)?e:other;
            for(int i=0;i<3;i++)out[i]=(float)(near[i]+StarPlatinumPoses.wrap(pick[i]-near[i]));
        }
        float calm=1-w[CrazyDiamondStance.STAND]-.75f*w[CrazyDiamondStance.SUMMON]-look.fighting();
        motions.computeIfAbsent(bone,CrazyDiamondMotion::of).add(out,seconds,Math.max(0,Math.min(1,calm)));
    }
    /** The stances alone, without the bone's own movement (its own turn in the model is none: the skeleton has no turns). */
    void stance(String bone,int from,int to,float k,float[] out){
        var all=stances(skin);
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
    /** Its own look's stances. */
    static List<Map<String,float[]>> stances(){return stances(DiamondSkin.ORIGINAL);}
    /** A skin's stances. */
    static List<Map<String,float[]>> stances(DiamondSkin skin){
        var known=STANCES.get(skin);if(known!=null)return known;
        var list=new ArrayList<Map<String,float[]>>();
        try(var in=CrazyDiamondPoses.class.getResourceAsStream(skin.poses)){
            var root=JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in,"poses"),StandardCharsets.UTF_8)).getAsJsonObject();
            for(String stance:CrazyDiamondStance.NAMES){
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
            CelestialFall.LOGGER.error("Crazy Diamond's poses ("+skin+") could not be read",ex);
            list.clear();for(int i=0;i<CrazyDiamondStance.NAMES.size();i++)list.add(Map.of());
        }
        STANCES.put(skin,list);return list;
    }
}
