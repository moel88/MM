package dev.sangwoo.celestialfall.client.stand;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.math.Vec3d;

/**
 * The way a blow goes (2.239.0), read off the body that strikes it, whatever body and whatever blow: from what
 * {@link CrimsonShot.Eye} saw of it from moment to moment. As it lands, the corner of it furthest out before it is what
 * strikes: a fist, a foot, the point of a sword. Where that corner was in every moment before, from where it was drawn back
 * furthest, and how it swings on past, is the way.
 */
final class CrimsonTrail {
    /** What was seen of a body {@code tick} into the time to come: its corners (its own, its stand's) about {@code anchor}, its feet, the way it faces. */
    record Sample(double tick,Vec3d anchor,Vec3d feet,float yaw,float[][] spots){
        Vec3d at(int part,int i){var s=spots[part];return anchor.add(s[i],s[i+1],s[i+2]);}
    }
    /** The way: places as far apart as asked, the tick what strikes is at each, and which of them is where it lands. */
    record Way(Vec3d[] at,double[] ticks,int lands,Vec3d tip,float yaw){}
    /** How far to the side and how high what strikes may be (blocks, from the feet), how long a way is shown, and how far on past. */
    private static final double ASIDE=1.25,LOW=.1,HIGH=2.7,LONGEST=4.5,PAST=1;
    private CrimsonTrail(){}

    static Vec3d facing(float yaw){double r=Math.toRadians(yaw);return new Vec3d(-Math.sin(r),0,Math.cos(r));}

    /** The way of the blow that lands at {@code contact}, a place every {@code apart} blocks; null: nothing of it was seen. */
    static Way way(List<Sample> samples,double contact,double apart){
        int at=-1;
        for(int i=0;i<samples.size();i++)if(at<0||Math.abs(samples.get(i).tick-contact)<Math.abs(samples.get(at).tick-contact))at=i;
        if(at<0||Math.abs(samples.get(at).tick-contact)>1.5)return null;
        var lands=samples.get(at);Vec3d ahead=facing(lands.yaw);
        int part=-1,spot=-1;double out=-1e9;
        for(int k=0;k<lands.spots.length;k++)for(int i=0;i+2<lands.spots[k].length;i+=3){
            Vec3d o=lands.at(k,i).subtract(lands.feet);
            if(o.y<LOW||o.y>HIGH||Math.abs(o.x*ahead.z-o.z*ahead.x)>ASIDE)continue;
            double f=o.dotProduct(ahead);if(f>out){out=f;part=k;spot=i;}
        }
        if(part<0)return null;
        // back to where it was drawn back furthest, as far as it is the same body seen
        int size=lands.spots[part].length,from=at,to=at;double back=out;
        for(int i=at-1;i>=0;i--){
            var s=samples.get(i);if(s.spots[part].length!=size)break;
            double f=s.at(part,spot).subtract(lands.feet).dotProduct(ahead);
            if(f<back-.01){back=f;from=i;}
        }
        while(to+1<samples.size()&&samples.get(to+1).spots[part].length==size)to++;
        var way=new ArrayList<Vec3d>();var ticks=new ArrayList<Double>();int tip=0;
        for(int i=from;i<=to;i++){if(i==at)tip=way.size();way.add(samples.get(i).at(part,spot));ticks.add(samples.get(i).tick);}
        smooth(way,tip);
        // (a blow that only comes to rest, or is drawn back, after it lands goes no further)
        double past=0;int end=tip;
        for(int i=tip+1;i<way.size();i++){
            var step=way.get(i).subtract(way.get(i-1));past+=step.length();
            if(past>PAST||step.dotProduct(way.get(tip).subtract(way.get(Math.max(0,tip-1))))<=0)break;
            end=i;
        }
        return apart(way.subList(0,end+1),ticks.subList(0,end+1),tip,apart,lands.yaw);
    }
    /** Its corners rounded off a little; where it begins, lands and ends stays. */
    private static void smooth(List<Vec3d> way,int tip){
        var was=List.copyOf(way);
        for(int i=1;i<way.size()-1;i++)if(i!=tip)way.set(i,was.get(i).multiply(.5).add(was.get(i-1).add(was.get(i+1)).multiply(.25)));
    }
    /** The same way as places {@code apart} from each other, counted from where it lands. */
    private static Way apart(List<Vec3d> way,List<Double> ticks,int tip,double apart,float yaw){
        var places=new ArrayList<Vec3d>();var when=new ArrayList<Double>();
        Vec3d lands=way.get(tip);
        // back from where it lands
        double gone=0,next=apart;
        for(int i=tip;i>0&&gone<LONGEST;i--){
            Vec3d a=way.get(i),b=way.get(i-1);double l=a.distanceTo(b);
            for(;next<=gone+l&&next<LONGEST;next+=apart){double k=(next-gone)/l;places.add(0,a.lerp(b,k));when.add(0,ticks.get(i)+(ticks.get(i-1)-ticks.get(i))*k);}
            gone+=l;
        }
        int at=places.size();places.add(lands);when.add(ticks.get(tip));
        gone=0;next=apart;
        for(int i=tip;i+1<way.size();i++){
            Vec3d a=way.get(i),b=way.get(i+1);double l=a.distanceTo(b);
            for(;next<=gone+l;next+=apart){double k=(next-gone)/l;places.add(a.lerp(b,k));when.add(ticks.get(i)+(ticks.get(i+1)-ticks.get(i))*k);}
            gone+=l;
        }
        return new Way(places.toArray(Vec3d[]::new),when.stream().mapToDouble(d->d).toArray(),at,lands,yaw);
    }
}
