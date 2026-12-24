package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonParser;
import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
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
 * frame (2.225.0). (2.232.0, user request: "이제 킹크림슨에게 생기를 넣자") Its look's stances are weighed together, each turn
 * taken the short way to the next; the stance at rest among them is first turned by what it does at rest ({@link
 * CrimsonIdle}); and the bone's own movement ({@link KingCrimsonMotion}: before that Gold Experience's, whose skeleton it
 * has) turns the whole of it in its parent's frame, as it does the stance at rest: however far an act has turned an arm,
 * the breath moves it as smoothly. (The arithmetic of turns is {@link StarPlatinumPoses}'.) (2.235.0) A skill turns the
 * stance at rest the same way, after what it did at rest is let go of ({@link CrimsonMoves}); (2.244.0) one that comes as
 * another still has it turns it from wherever that has it to where it has it itself.
 */
final class KingCrimsonPoses {
    static final String FILE="/assets/celestialfall/stands/king_crimson_poses.json";
    private static final float[] REST=new float[6];
    /** Per stance: each bone's turn (degrees, as Blockbench writes it) and offset (units). */
    private static List<Map<String,float[]>> stances;
    private final Map<String,KingCrimsonMotion> motions=new HashMap<>();
    private final double[] q=new double[4],other=new double[4],home=new double[4],moved=new double[4],acted=new double[6],e=new double[3],over=new double[4],was=new double[4];
    private final float[] own=new float[6];

    /** (2.244.0) The stance at rest {@code a} turned for {@code bone} by {@code go} of skill {@code skill}, {@code into} seconds in: into {@code to} ({@link #acted}: the skill's own turn and offset). */
    private void turned(String bone,float[] a,int skill,float into,float go,double[] to){
        CrimsonMoves.track(skill).at(bone,Math.max(0,into),acted);StarPlatinumPoses.quat(a[0],a[1],a[2],to);StanceTrack.turned(to,acted,go);
    }
    /** The bone's turn x, y, z (degrees, Blockbench's way) and offset x, y, z (units) in {@code look}, at {@code seconds} on the clock. */
    void pose(String bone,KingCrimsonLook look,double seconds,float[] out){
        var all=stances();float[] idle=all.get(KingCrimsonStance.IDLE).getOrDefault(bone,REST);
        float held=0,x=0,y=0,z=0;
        for(int i=0;i<look.weights.length;i++){
            float w=look.weights[i];if(w<=1e-4f)continue;
            float[] a=all.get(i).getOrDefault(bone,REST);
            StarPlatinumPoses.quat(a[0],a[1],a[2],other);float ax=a[3],ay=a[4],az=a[5];
            if(i==KingCrimsonStance.IDLE&&look.act>=0&&look.go>1e-4f){
                CrimsonIdle.track(look.act).at(bone,look.into,acted);
                StanceTrack.turned(other,acted,look.go);ax+=acted[3]*look.go;ay+=acted[4]*look.go;az+=acted[5]*look.go;
            }
            if(i==KingCrimsonStance.IDLE&&look.skill>=0){
                boolean on=false;double way=1;
                for(int n=look.under.length;n>=0;n--){
                    int skill=n==0?look.skill:look.under[n-1];float into=n==0?look.skillInto:look.underInto[n-1],go=n==0?look.skillGo:look.underGo[n-1];if(skill<0||go<=1e-4f)continue;
                    if(!on){CrimsonMoves.track(skill).at(bone,into,acted);StanceTrack.turned(other,acted,go);ax+=acted[3]*go;ay+=acted[4]*go;az+=acted[5]*go;}
                    else{
                        // over another: from where that has it to where this one does, the way round that was the short one as it came
                        turned(bone,a,skill,0,1,over);way=was[0]*over[0]+was[1]*over[1]+was[2]*over[2]+was[3]*over[3]<0?-1:1;
                        turned(bone,a,skill,into,1,over);StarPlatinumPoses.slerp(other,over,go,way);
                        ax+=(a[3]+acted[3]-ax)*go;ay+=(a[4]+acted[4]-ay)*go;az+=(a[5]+acted[5]-az)*go;
                    }
                    if(n>0){
                        // where it was as the next one came
                        float from=look.underFrom[n-1],had=look.underHad[n-1];
                        if(!on)turned(bone,a,skill,from,had,was);else{turned(bone,a,skill,from,1,over);StarPlatinumPoses.slerp(was,over,had,way);}
                    }
                    on=true;
                }
            }
            if(held==0){System.arraycopy(other,0,q,0,4);x=ax;y=ay;z=az;held=w;continue;}
            float k=w/(held+w);StarPlatinumPoses.slerp(q,other,k);x+=(ax-x)*k;y+=(ay-y)*k;z+=(az-z)*k;held+=w;
        }
        if(held==0)StarPlatinumPoses.quat(0,0,0,q);
        // its own movement: curled up it hardly moves, standing to be looked at it only breathes, (2.235.0) fighting it hardly
        // stirs but for the blow; its habit is its rest's alone
        java.util.Arrays.fill(own,0);
        float calm=Math.max(0,1-look.weights[KingCrimsonStance.STAND]-.75f*look.weights[KingCrimsonStance.SUMMON]-.85f*look.fighting());
        float rest=look.weights[KingCrimsonStance.IDLE]*(look.act<0?1:1-look.go*CrimsonIdle.busy(look.act,look.into))*(1-look.fighting());
        motions.computeIfAbsent(bone,KingCrimsonMotion::of).add(own,seconds,calm,rest);
        if(look.act>=0)CrimsonIdle.add(bone,look,seconds,own);
        if(look.skill>=0)CrimsonMoves.add(bone,look,own);
        // (2.235.0) and what trails on it as it follows its user
        GoldFollow.add(bone,look,own);
        // as it turns the stance at rest, in the bone's parent's frame
        StarPlatinumPoses.quat(idle[0],idle[1],idle[2],home);
        StarPlatinumPoses.quat(idle[0]+own[0],idle[1]+own[1],idle[2]+own[2],moved);
        home[1]=-home[1];home[2]=-home[2];home[3]=-home[3];
        mul(moved,home,other);mul(other,q,moved);
        StarPlatinumPoses.euler(moved,e);
        out[0]=(float)e[0];out[1]=(float)e[1];out[2]=(float)e[2];out[3]=x+own[3];out[4]=y+own[4];out[5]=z+own[5];
    }
    /** {@code out} = {@code a} after {@code b}. */
    private static void mul(double[] a,double[] b,double[] out){
        double w=a[0]*b[0]-a[1]*b[1]-a[2]*b[2]-a[3]*b[3],x=a[0]*b[1]+a[1]*b[0]+a[2]*b[3]-a[3]*b[2],
            y=a[0]*b[2]-a[1]*b[3]+a[2]*b[0]+a[3]*b[1],z=a[0]*b[3]+a[1]*b[2]-a[2]*b[1]+a[3]*b[0];
        out[0]=w;out[1]=x;out[2]=y;out[3]=z;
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
