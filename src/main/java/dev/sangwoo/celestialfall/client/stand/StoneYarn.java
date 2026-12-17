package dev.sangwoo.celestialfall.client.stand;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Stone Free's thread laid along any line (2.202.0, for its user's thread body and sewing: StoneBodyFeature). The same
 * thread as its right arm runs out as (StoneThreads, 2.201.0: as thick, the same picture, never drawn narrower than it
 * can be seen, its twist drawn on it where it is seen from near), but along a line given point by point: each point
 * where it is as seen (the eye at the origin: the game's view), how far it is wound on the body there (1: drawn as wide
 * as it is; 0: never narrower than it can be seen), how solid it is there and, of a free end, how thick.
 */
final class StoneYarn {
    /** The most points a line has. */
    static final int MOST=160;
    private StoneYarn(){}

    /** A line of thread, point by point. */
    static final class Line {
        int n;
        final float[] x=new float[MOST],y=new float[MOST],z=new float[MOST],out=new float[MOST],alpha=new float[MOST],along=new float[MOST],thin=new float[MOST];
        /** How many times as thick as the arm's thread it is drawn (2.203.0: the body's own threads are seen from further off than a fist's cord). */
        float gauge=1;
        private final Vector3f p=new Vector3f();
        Line clear(){n=0;gauge=1;return this;}
        Line gauge(float g){gauge=g;return this;}
        /** Its next point: at ({@code px}, {@code py}, {@code pz}) in the space {@code pose} turns into the view. */
        void add(Matrix4f pose,float px,float py,float pz,float wound,float solid){
            if(n>=MOST)return;
            pose.transformPosition(p.set(px,py,pz));
            add(p.x,p.y,p.z,wound,solid);
        }
        /**
         * Its next point, of a free end: {@code thick} how thick it is drawn there (1 as everywhere; 0 its very end, a
         * point). A thread that ends in the air is drawn thinner to a point and stays solid: one that faded out would
         * stand dark in the stand's aura, which takes every piece of it that shows for the body (StoneBodyFeature.Pen).
         */
        void add(Matrix4f pose,float px,float py,float pz,float wound,float solid,float thick){
            if(n>=MOST)return;
            add(pose,px,py,pz,wound,solid);
            thin[n-1]=thick<0?0:thick>1?1:thick;
        }
        /** Its next point, as seen. */
        void add(float vx,float vy,float vz,float wound,float solid){
            if(n>=MOST)return;
            x[n]=vx;y[n]=vy;z[n]=vz;out[n]=wound;alpha[n]=solid<0?0:solid>1?1:solid;thin[n]=1;
            if(n==0)along[0]=0;
            else{float dx=vx-x[n-1],dy=vy-y[n-1],dz=vz-z[n-1];along[n]=along[n-1]+(float)Math.sqrt(dx*dx+dy*dy+dz*dz);}
            n++;
        }
        /** How long it is (blocks, as laid). */
        float length(){return n<1?0:along[n-1];}
    }

    private static final ThreadLocal<float[][]> SEEN=ThreadLocal.withInitial(()->new float[5][MOST]);

    /**
     * Lays the line out as ribbons facing the eye (StoneThreads' way: its far picture always, its near one over it where
     * it is wide enough on the screen). {@code high}: the world's up as seen (its lit side); {@code pixel}: how wide a
     * pixel is a block from the eye (0: it is drawn as wide as it is, as near), {@code screen} the screen's height in
     * pixels; {@code turned}: how far along its picture it starts (blocks of thread). Returns how many pieces it gave.
     */
    static int lay(Line line,Vector3f high,float pixel,float screen,float alpha,float turned,StoneThreads.Sink sink){
        int n=line.n;if(n<2||alpha<=.003f)return 0;
        float[][] seen=SEEN.get();
        float[] sx=seen[0],sy=seen[1],sz=seen[2],shows=seen[3],lit=seen[4];
        float[] vx=line.x,vy=line.y,vz=line.z;
        Vector3f p=new Vector3f(),t=new Vector3f(),side=new Vector3f(),last=new Vector3f();
        for(int i=0;i<n;i++){
            int a=Math.max(0,i-1),b=Math.min(n-1,i+1);
            t.set(vx[b]-vx[a],vy[b]-vy[a],vz[b]-vz[a]);
            p.set(vx[i],vy[i],vz[i]);
            float far=p.length();
            // across the thread, square to the eye's line to it
            t.cross(p,side);
            float len=side.length();
            if(len<1e-9f*Math.max(1e-6f,far)){if(i>0)side.set(last);else side.set(high);}
            else side.div(len);
            // (its two edges keep their sides from piece to piece, so that none is twisted; which is the lit one is each piece's own)
            if(i>0?side.dot(last)<0:side.dot(high)<0)side.negate();
            last.set(side);
            lit[i]=side.dot(high)>=0?1:0;
            float h=StoneThreads.half(far,line.out[i],pixel,screen)*line.gauge;
            // (a free end: thinner to its point, and until its very end never narrower than it can be seen)
            float thick=line.thin[i];
            if(thick<1)h=thick<=0?0:Math.max(h*thick,Math.min(h,pixel*screen*StoneThreads.LEAST*.5f*far));
            sx[i]=side.x*h;sy[i]=side.y*h;sz[i]=side.z*h;shows[i]=StoneThreads.near(h,far,pixel);
        }
        int given=0;float[] c=new float[12];
        for(int i=0;i+1<n;i++){
            float a0=alpha*line.alpha[i],a1=alpha*line.alpha[i+1];
            if(a0<=.003f&&a1<=.003f)continue;
            float u0=(turned+line.along[i])/StoneThreads.TWIST,u1=(turned+line.along[i+1])/StoneThreads.TWIST;
            corners(c,vx,vy,vz,sx,sy,sz,i,0);
            sink.quad(c,u0,u1,StoneThreads.FAR_V0,StoneThreads.FAR_V1,a0,a1);given++;
            if(shows[i]>.003f||shows[i+1]>.003f){
                corners(c,vx,vy,vz,sx,sy,sz,i,StoneThreads.LIFT);
                // (the picture's first row is its lit side)
                boolean up=lit[i]+lit[i+1]>=1;
                sink.quad(c,u0,u1,up?StoneThreads.NEAR_V0:StoneThreads.NEAR_V1,up?StoneThreads.NEAR_V1:StoneThreads.NEAR_V0,a0*shows[i],a1*shows[i+1]);given++;
            }
        }
        return given;
    }
    private static void corners(float[] c,float[] vx,float[] vy,float[] vz,float[] sx,float[] sy,float[] sz,int i,float lift){
        int j=i+1;float k=1-lift;
        c[0]=(vx[i]+sx[i])*k;c[1]=(vy[i]+sy[i])*k;c[2]=(vz[i]+sz[i])*k;
        c[3]=(vx[i]-sx[i])*k;c[4]=(vy[i]-sy[i])*k;c[5]=(vz[i]-sz[i])*k;
        c[6]=(vx[j]-sx[j])*k;c[7]=(vy[j]-sy[j])*k;c[8]=(vz[j]-sz[j])*k;
        c[9]=(vx[j]+sx[j])*k;c[10]=(vy[j]+sy[j])*k;c[11]=(vz[j]+sz[j])*k;
    }
}
