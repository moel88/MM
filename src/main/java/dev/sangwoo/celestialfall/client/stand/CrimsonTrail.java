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
    /**
     * The way: places as far apart as asked, the tick what strikes is at each, and which of them is where it lands;
     * {@code limb}: how far back from there the arm goes (and the blade it holds) that strikes (blocks); {@code feet}: where
     * the feet of the one who strikes are as it lands; {@code seen}, {@code arms}: the moments it was seen at, and the arm in
     * each.
     */
    record Way(Vec3d[] at,double[] ticks,int lands,Vec3d tip,float yaw,float limb,Vec3d feet,double[] seen,Arm[] arms){
        /** The arm about {@code tick}. */
        Arm arm(double tick){
            int at=0;for(int i=1;i<seen.length;i++)if(Math.abs(seen[i]-tick)<Math.abs(seen[at]-tick))at=i;
            return arms[at];
        }
        /** Where what strikes is at {@code tick} (before it is drawn back: where that is). */
        Vec3d at(double tick){
            for(int i=1;i<at.length;i++)if(ticks[i]>=tick){double k=Math.max(0,(tick-ticks[i-1])/Math.max(1e-6,ticks[i]-ticks[i-1]));return at[i-1].lerp(at[i],k);}
            return at[at.length-1];
        }
    }
    /**
     * The arm that strikes, as the line through its middle: where that begins, about what strikes, which way it goes back
     * from there (one block long), how far about it the arm is there, and how much further a block back (blocks).
     */
    record Arm(Vec3d from,Vec3d back,float thick,float widens){}
    /** How much of a stand is the arm it strikes with, at least and (its fingers stretched out) at most; the least and the most a body's own is, with what it holds (blocks). */
    static final float STAND=1.35f,STRETCHED=6,SHORT=.95f,LONG=2.5f;
    /** How thick a stand's arm is about its middle; where the middle is only guessed at, and a body's own, how thick at its end and how much more a block back. */
    static final float FIST=.3f,GUESSED=.36f,HAND=.31f,WIDENS=.24f;
    /** Of the corners this near what strikes and no further beside its way back, those as far back as this are its fist's and those on to there its forearm's (blocks); fewer than so many of either do not tell where its middle goes. */
    private static final double NEAR=1.05,BESIDE=.6,FISTS=.4,FORES=.85;private static final int FEW=3;
    /** How far to the side and how high what strikes may be (blocks, from the feet), how long a way is shown, and how far on past. */
    private static final double ASIDE=1.25,LOW=.1,HIGH=2.7,LONGEST=4.5,PAST=1;
    /** The squares on the ground a blow passes over: how near to its user they begin and how far apart they lie (blocks), and how many there are at most. */
    static final double FIRST=1.3,PACE=1.05;static final int TILES=64;
    private CrimsonTrail(){}

    static Vec3d facing(float yaw){double r=Math.toRadians(yaw);return new Vec3d(-Math.sin(r),0,Math.cos(r));}

    /** One square on the ground a blow will pass over: where it lies, the way out from its user there, and how far along the blow it is (0 where it begins, 1 at its end). */
    record Tile(Vec3d at,Vec3d out,float along){}
    /** Where a blow passes over the ground, as squares: the way out from its user and how far off each is, and how far along the blow. */
    static List<Tile> tiles(Vec3d feet,float yaw,double reach,int wide){
        var out=new ArrayList<Tile>();Vec3d ahead=facing(yaw);
        for(double d=FIRST;d<=reach-.15&&out.size()<TILES;d+=PACE)out.add(new Tile(feet.add(ahead.multiply(d)),ahead,(float)(d/reach)*(wide==0?1:.55f)));
        int n=(int)Math.floor(Math.toRadians(wide)*reach/PACE/1.1);
        for(int i=1;i<=n;i++)for(int k=-1;k<=1;k+=2){
            if(wide==180&&i==n&&k>0||out.size()>=TILES)continue;
            var way=facing(yaw+k*(float)wide*i/n);out.add(new Tile(feet.add(way.multiply(reach)),way,.55f+.45f*i/n));
        }
        return out;
    }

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
        // (a stand's arm is about as long as another's, but its fingers may go blocks beyond it; a body's own reaches from its
        // side to its fist, or to its blade's point)
        Vec3d strikes=lands.at(part,spot),reaches=strikes.subtract(lands.feet);
        float limb=part==CrimsonGhost.STAND?(float)Math.max(STAND,Math.min(STRETCHED,strikes.distanceTo(middle(lands,part))-.15))
            :(float)Math.max(SHORT,Math.min(LONG,Math.hypot(reaches.x,reaches.z)-.1));
        var seen=new double[to-from+1];var arms=new Arm[to-from+1];
        for(int i=from;i<=to;i++){seen[i-from]=samples.get(i).tick;arms[i-from]=arm(samples.get(i),part,spot);}
        return apart(way.subList(0,end+1),ticks.subList(0,end+1),tip,apart,lands.yaw,limb,lands.feet,seen,arms);
    }
    /**
     * The arm of what strikes. A stand's: from the middle of its fist through the middle of its forearm, near enough to its
     * edge that the head beside it is not taken for the arm. Where too little of those was seen (the stretched finger of one,
     * the few corners of a body's own arm) it goes from what strikes toward the middle of the stand, or the chest.
     */
    private static Arm arm(Sample s,int part,int spot){
        Vec3d tip=s.at(part,spot),all=Vec3d.ZERO;var near=new ArrayList<Vec3d>();
        for(int i=0;i+2<s.spots[part].length;i+=3){Vec3d o=s.at(part,i).subtract(tip);if(o.length()<=NEAR){near.add(o);all=all.add(o);}}
        boolean stand=part==CrimsonGhost.STAND,told=all.length()>.05*near.size()&&near.size()>2*FEW;
        if(stand&&told){
            // (its way is known roughly at first, and well enough once its fist and its forearm are told apart by it)
            Vec3d way=all.normalize(),middle=null;
            for(int again=0;again<3;again++){
                Vec3d fist=Vec3d.ZERO,fore=Vec3d.ZERO;int n=0,m=0;
                for(var o:near){
                    double d=o.dotProduct(way);if(d>FORES||o.subtract(way.multiply(d)).length()>BESIDE)continue;
                    if(d<FISTS){fist=fist.add(o);n++;}else{fore=fore.add(o);m++;}
                }
                middle=null;if(n<FEW||m<FEW)break;
                Vec3d to=fore.multiply(1d/m).subtract(fist.multiply(1d/n));if(to.length()<.15)break;
                middle=fist.multiply(1d/n);way=to.normalize();
            }
            if(middle!=null)return new Arm(middle,way,FIST,0);
        }
        Vec3d way=!stand&&told?all:(stand?middle(s,part):s.feet.add(0,1.3,0)).subtract(tip);
        double l=way.length();if(l<.05||way.dotProduct(facing(s.yaw))>0){way=facing(s.yaw).multiply(-1);l=1;}
        return new Arm(Vec3d.ZERO,way.multiply(1/l),stand?GUESSED:HAND,WIDENS);
    }
    /** The middle of what was seen of a body. */
    private static Vec3d middle(Sample s,int part){
        var c=s.spots[part];double x=0,y=0,z=0;int n=c.length/3;
        for(int i=0;i+2<c.length;i+=3){x+=c[i];y+=c[i+1];z+=c[i+2];}
        return s.anchor.add(x/n,y/n,z/n);
    }
    /** Its corners rounded off a little; where it begins, lands and ends stays. */
    private static void smooth(List<Vec3d> way,int tip){
        var was=List.copyOf(way);
        for(int i=1;i<way.size()-1;i++)if(i!=tip)way.set(i,was.get(i).multiply(.5).add(was.get(i-1).add(was.get(i+1)).multiply(.25)));
    }
    /** The same way as places {@code apart} from each other, counted from where it lands. */
    private static Way apart(List<Vec3d> way,List<Double> ticks,int tip,double apart,float yaw,float limb,Vec3d feet,double[] seen,Arm[] arms){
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
        return new Way(places.toArray(Vec3d[]::new),when.stream().mapToDouble(d->d).toArray(),at,lands,yaw,limb,feet,seen,arms);
    }
}
