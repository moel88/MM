package dev.sangwoo.celestialfall.client.vfx;

/**
 * A thing thrown (2.167.0): a spark, an ember, a chip of light, flying from where it started with the air slowing it
 * ({@code drag}: its speed falls by e every 1/drag seconds) and its weight pulling it down ({@code gravity}, blocks per
 * second squared; below 0 it rises, as an ember does), bouncing off a level floor ({@code bounce}: what is left of its
 * speed up from the floor; {@code friction}: of its speed along it) and, once it no longer leaps, skidding to rest on it.
 * Exact between bounces (the closed form of the motion), found from its age alone: any frame at any rate draws it where it
 * is, nothing is stepped. Pure Java (no game), so it is testable.
 */
public record FxToss(double x,double y,double z,double vx,double vy,double vz,double drag,double gravity,double floor,double bounce,double friction){
    /** Bounces before it lies on the floor and skids. */
    static final int BOUNCES=4;
    /** Below this speed up from the floor (blocks a second) it no longer leaps: it skids. */
    static final double LEAP=.6;
    /** How fast it slows skidding on the floor (as {@code drag}). */
    static final double SKID=7;

    /** Thrown from {@code p} at {@code v}, never touching a floor (a mote, an ember). */
    public static FxToss free(net.minecraft.util.math.Vec3d p,net.minecraft.util.math.Vec3d v,double drag,double gravity){
        return new FxToss(p.x,p.y,p.z,v.x,v.y,v.z,drag,gravity,Double.NEGATIVE_INFINITY,0,1);
    }
    /** Thrown from {@code p} at {@code v} over a floor at {@code floor}. */
    public static FxToss over(net.minecraft.util.math.Vec3d p,net.minecraft.util.math.Vec3d v,double drag,double gravity,double floor,double bounce,double friction){
        return new FxToss(p.x,p.y,p.z,v.x,v.y,v.z,drag,gravity,floor,bounce,friction);
    }

    /** Where it is at {@code t} seconds and how fast it goes: {x, y, z, vx, vy, vz, how many times it has bounced, 1 if it lies on the floor}. */
    public double[] at(double t){
        double k=Math.max(drag,1e-6),g=gravity;
        double px=x,py=y,pz=z,ux=vx,uy=vy,uz=vz,t0=0;int hits=0;
        boolean floorOn=Double.isFinite(floor)&&g>0;
        if(floorOn&&py<=floor){py=floor;if(uy<=LEAP)return skid(px,pz,ux,uz,t,hits);uy=Math.abs(uy);}
        t=Math.max(0,t);
        while(true){
            double left=t-t0;
            double s=floorOn?contact(py,uy,k,g,left):-1;
            if(s<0)return fly(px,py,pz,ux,uy,uz,k,g,left,hits);
            double[] e=fly(px,py,pz,ux,uy,uz,k,g,s,hits);
            px=e[0];py=floor;pz=e[2];ux=e[3]*friction;uz=e[5]*friction;uy=-e[4]*bounce;t0+=s;hits++;
            if(uy<LEAP||hits>=BOUNCES)return skid(px,pz,ux,uz,t-t0,hits);
        }
    }
    /** The closed form: v(s) = g/k + (v0 - g/k) e^-ks, p(s) = p0 + (g/k) s + (v0 - g/k)(1 - e^-ks)/k, with g pulling down. */
    static double[] fly(double px,double py,double pz,double ux,double uy,double uz,double k,double g,double s,int hits){
        double e=Math.exp(-k*s),f=(1-e)/k,gk=g/k;
        return new double[]{px+ux*f,py-gk*s+(uy+gk)*f,pz+uz*f,ux*e,-gk+(uy+gk)*e,uz*e,hits,0};
    }
    /** Lying on the floor, sliding to rest. */
    double[] skid(double px,double pz,double ux,double uz,double s,int hits){
        double e=Math.exp(-SKID*s),f=(1-e)/SKID;
        return new double[]{px+ux*f,floor,pz+uz*f,ux*e,0,uz*e,hits,1};
    }
    /**
     * When it next comes down to the floor (within {@code left} seconds of now), or -1: it rises until its upward speed is
     * spent, then falls ever faster (with g pulling down), so after its height's top its fall is monotonic and the
     * moment is found by halving.
     */
    double contact(double py,double uy,double k,double g,double left){
        if(left<=0)return -1;
        double gk=g/k,top=uy>0?Math.log((uy+gk)/gk)/k:0;
        if(top>=left)return -1;
        if(height(py,uy,k,g,left)>floor)return -1;
        double lo=Math.max(0,top),hi=left;
        if(height(py,uy,k,g,lo)<=floor)return lo;
        for(int i=0;i<48;i++){double mid=(lo+hi)*.5;if(height(py,uy,k,g,mid)>floor)lo=mid;else hi=mid;}
        return hi;
    }
    static double height(double py,double uy,double k,double g,double s){
        double gk=g/k;return py-gk*s+(uy+gk)*(1-Math.exp(-k*s))/k;
    }
}
