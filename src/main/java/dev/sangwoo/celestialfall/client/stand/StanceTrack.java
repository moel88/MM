package dev.sangwoo.celestialfall.client.stand;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * (2.232.0) A movement that leaves a stance, goes through others at set times and comes back to it, as one curve: for what
 * King Crimson does at rest ({@link CrimsonIdle}). A bone's place at each key is written as its turn from the stance it
 * left (the short way round, an axis times an angle) and its offset, and the curve through them (Hermite, its slopes
 * Fritsch and Carlson's) has no corner, passes no key by more than the key says, and comes to rest where the movement
 * turns back or a key is held. So a blow gathers speed and stops, and nothing stops where it only passes through. Each
 * key's far end comes later than its hips do ({@code lag}): the hips lead, the chest, the arm, the forearm and the hand
 * follow one after another, as a body moves.
 */
final class StanceTrack {
    /**
     * By when (seconds) the hips are in {@code stance}, {@code share} of the way into it (1 all the way; a little less or
     * more to settle into it or go past it), and how much later than they a bone a whole step further out is ({@code
     * lag}, seconds: {@link #order}).
     */
    record Key(float at,int stance,float share,float lag){}
    /** A bone's path: when it is where, its turn from home there (axis times angle, radians) and its offset (units), and the slopes there. */
    private record Path(float[] at,double[][] to,double[][] slope){}
    private final int home;private final List<Key> keys;private final List<Map<String,float[]>> stances;
    private final Map<String,Path> paths=new HashMap<>();
    private static final float[] REST=new float[6];

    StanceTrack(List<Map<String,float[]>> stances,int home,List<Key> keys){
        this.stances=stances;this.home=home;this.keys=keys;
        for(var key:keys)for(var bone:stances.get(key.stance).keySet())if(!paths.containsKey(bone))paths.put(bone,path(bone));
    }
    /** How many steps out from its hips a bone is: how late it follows. Its head goes with its chest, to keep its eyes where they look. */
    static float order(String bone){
        if(bone.endsWith("_forearm"))return 1.5f;
        if(bone.endsWith("_hand"))return 2;
        if(bone.endsWith("_arm"))return 1;
        if(bone.endsWith("_leg"))return .6f;
        if(bone.endsWith("_shin"))return 1.2f;
        return switch(bone){case "torso"->.35f;case "chest","neck","head"->.7f;default->0;};
    }
    /** When the last of it is back home (seconds). */
    float end(){var last=keys.get(keys.size()-1);return last.at+2*last.lag;}

    /** Where {@code bone} is {@code u} seconds in: its turn from home (axis times angle, radians) and its offset from home's (units). */
    void at(String bone,float u,double[] out){
        var p=paths.get(bone);
        // (a bone none of its stances turns stays as it is)
        if(p==null){java.util.Arrays.fill(out,0,6,0);return;}
        at(p,u,out);
    }
    private static void at(Path p,float u,double[] out){
        int n=p.at.length;
        if(u<=p.at[0]){System.arraycopy(p.to[0],0,out,0,6);return;}
        if(u>=p.at[n-1]){System.arraycopy(p.to[n-1],0,out,0,6);return;}
        int k=0;while(u>=p.at[k+1])k++;
        double h=p.at[k+1]-p.at[k],s=(u-p.at[k])/h,s2=s*s,s3=s2*s;
        double a=2*s3-3*s2+1,b=(s3-2*s2+s)*h,c=-2*s3+3*s2,d=(s3-s2)*h;
        for(int i=0;i<6;i++)out[i]=a*p.to[k][i]+b*p.slope[k][i]+c*p.to[k+1][i]+d*p.slope[k+1][i];
    }
    private Path path(String bone){
        int n=keys.size();float order=order(bone);
        float[] at=new float[n];double[][] to=new double[n][];
        var from=stances.get(home).getOrDefault(bone,REST);double[] q=new double[4],t=new double[4];
        StarPlatinumPoses.quat(from[0],from[1],from[2],q);
        double[] last=new double[6];
        for(int i=0;i<n;i++){at[i]=keys.get(i).at+order*keys.get(i).lag;if(i>0&&at[i]<=at[i-1])throw new IllegalArgumentException(bone+" is at key "+i+" before the one before it");}
        // ((2.244.0) one that begins elsewhere and comes home is written back from its end: home is no turn at all there)
        boolean back=keys.get(0).stance!=home&&keys.get(n-1).stance==home;
        for(int j=0;j<n;j++){
            int i=back?n-1-j:j;var key=keys.get(i);
            var v=stances.get(key.stance).getOrDefault(bone,REST);
            StarPlatinumPoses.quat(v[0],v[1],v[2],t);
            double[] r=turn(q,t);
            // (the same turn the other way round, should that be nearer where it was: so it never goes the long way between two keys)
            double angle=Math.sqrt(r[0]*r[0]+r[1]*r[1]+r[2]*r[2]);
            if(angle>1e-6){double other=1-2*Math.PI/angle,near=0,far=0;for(int c=0;c<3;c++){near+=sq(r[c]-last[c]);far+=sq(r[c]*other-last[c]);}if(far<near)for(int c=0;c<3;c++)r[c]*=other;}
            double[] p=new double[6];
            for(int c=0;c<3;c++){last[c]=r[c];p[c]=r[c]*key.share;p[3+c]=(v[3+c]-from[3+c])*key.share;}
            to[i]=p;
        }
        return new Path(at,to,slopes(at,to));
    }
    /** Fritsch and Carlson's slopes: still where it turns back or stays, the harmonic mean of the ways in and out elsewhere. */
    private static double[][] slopes(float[] at,double[][] to){
        int n=at.length;double[][] slope=new double[n][6];
        for(int i=1;i<n-1;i++)for(int c=0;c<6;c++){
            double h0=at[i]-at[i-1],h1=at[i+1]-at[i],d0=(to[i][c]-to[i-1][c])/h0,d1=(to[i+1][c]-to[i][c])/h1;
            if(d0*d1<=0)continue;
            double w0=2*h1+h0,w1=h1+2*h0;slope[i][c]=(w0+w1)/(w0/d0+w1/d1);
        }
        return slope;
    }
    /**
     * (2.235.0) Where a place on it goes as it moves, from where that place is in each of its stances ({@code places}: three
     * numbers a stance): the same curve through the same keys, for a place {@code order} steps out from its hips.
     */
    Place place(float[][] places,float order){
        int n=keys.size();float[] at=new float[n];double[][] to=new double[n][6];
        for(int i=0;i<n;i++){
            var key=keys.get(i);at[i]=key.at+order*key.lag;
            for(int c=0;c<3;c++)to[i][c]=places[home][c]+(places[key.stance][c]-places[home][c])*key.share;
        }
        return new Place(new Path(at,to,slopes(at,to)));
    }
    /** A place on it as it moves ({@link #place}). */
    static final class Place {
        private final Path path;private Place(Path path){this.path=path;}
        /** Where it is {@code u} seconds in. */
        float[] at(float u){double[] out=new double[6];StanceTrack.at(path,u,out);return new float[]{(float)out[0],(float)out[1],(float)out[2]};}
    }
    private static double sq(double v){return v*v;}
    /** The turn from {@code q} to {@code t} in q's own frame, the short way: its axis times its angle (radians). */
    static double[] turn(double[] q,double[] t){
        double w=q[0]*t[0]+q[1]*t[1]+q[2]*t[2]+q[3]*t[3],
            x=q[0]*t[1]-q[1]*t[0]-q[2]*t[3]+q[3]*t[2],
            y=q[0]*t[2]+q[1]*t[3]-q[2]*t[0]-q[3]*t[1],
            z=q[0]*t[3]-q[1]*t[2]+q[2]*t[1]-q[3]*t[0];
        if(w<0){w=-w;x=-x;y=-y;z=-z;}
        double s=Math.sqrt(x*x+y*y+z*z);if(s<1e-12)return new double[3];
        double k=2*Math.atan2(s,w)/s;return new double[]{x*k,y*k,z*k};
    }
    /** Turns {@code q} on by {@code k} of the turn {@code r} (axis times angle, radians) in its own frame. */
    static void turned(double[] q,double[] r,double k){
        double x=r[0]*k,y=r[1]*k,z=r[2]*k,angle=Math.sqrt(x*x+y*y+z*z);if(angle<1e-12)return;
        double c=Math.cos(angle/2),s=Math.sin(angle/2)/angle;x*=s;y*=s;z*=s;
        double w0=q[0]*c-q[1]*x-q[2]*y-q[3]*z,x0=q[0]*x+q[1]*c+q[2]*z-q[3]*y,y0=q[0]*y-q[1]*z+q[2]*c+q[3]*x,z0=q[0]*z+q[1]*y-q[2]*x+q[3]*c;
        q[0]=w0;q[1]=x0;q[2]=y0;q[3]=z0;
    }
}
