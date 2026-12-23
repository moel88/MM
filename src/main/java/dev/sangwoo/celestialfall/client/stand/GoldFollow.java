package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.GoldExperienceLook;

/**
 * How Gold Experience follows its user, and what of it trails and swings as it goes (2.162.0, user request: "기본
 * 애니메이션이나 모션 같은 걸 엄청 부드럽게"). Once a tick it is drawn on towards its place beside its user by a
 * critically damped spring after its place as it moves on through the tick (it gathers speed as they set off and eases to
 * a stop where they stop, never jerking into motion; at a steady walk it lags as far behind as the first-order follow it
 * replaces, and goes as fast as they do) and turned the same way to where they face; between ticks it is drawn on the cubic through the ticks' places with the ticks' own speeds (Hermite), so its
 * way has no corner at a tick's edge at 60 frames a second. As it goes its dangling legs trail behind it, the shins after
 * the thighs; its arms drift back; the hide behind its hips streams out; the rings at its belt and the pads on its
 * shoulders swing back as it sets off and on past their rest as it stops, settling after a few swings (a pendulum driven by
 * how fast it speeds up); and as its user looks round its head turns to where they look before its body comes round.
 * Every part of it is a function of the ticks' states and the moment between them, the same on every frame.
 */
final class GoldFollow {
    /** A tick (seconds). */
    static final double DT=.05;
    /**
     * The spring drawing it to its place (per second): critically damped, its lag at a steady speed (2 / OMEGA) the
     * first-order follow's as it went a tick at a time (StandPresence.FOLLOW: a share of the way each tick); turning to
     * where its user faces likewise (StandPresence.TURN).
     */
    static final double OMEGA=2/steadyLag(StandPresence.FOLLOW),TURNING=2/steadyLag(StandPresence.TURN);
    /** How far behind a steady target (seconds of its speed) the first-order follow with the time {@code tau} went, a tick at a time. */
    static double steadyLag(double tau){double e=Math.exp(-DT/tau);return DT*e/(1-e);}
    /** The hanging things' pendulum: its frequency (per second), how damped it is, and how far back speeding up swings them (degrees for a block a second squared). */
    static final double SWING=2*Math.PI*1.5,DAMP=.28,PUSH=.45;
    /** How slowly the follow-through of its legs catches up with its speed (seconds). */
    static final double LAG=.22;
    /** At most how far its head looks round ahead of its body (degrees) and how much of the gap it takes. */
    static final float LEAD=55,LEADING=.6f;

    /** Its place and speed (blocks, blocks a second), its facing and how fast it turns (degrees, degrees a second): now and a tick ago. */
    double x,y,z,vx,vy,vz,px,py,pz,pvx,pvy,pvz;
    double yaw,spin,pyaw,pspin;
    /** Its place beside its user a tick ago (the place moves on from there to the next tick's at an even speed, as its user does). */
    double gx0,gy0,gz0;
    /** Where its user faces now and a tick ago (degrees, unwrapped near its own facing). */
    double aim,paim;
    /** The pendulum of the hanging things, forward and to its right (degrees, degrees a second), now and a tick ago. */
    double swingF,swingFv,swingS,swingSv,pswingF,pswingS;
    /** Its speed followed slowly, forward and to its right in its own frame (blocks a second), now and a tick ago. */
    double lagF,lagS,plagF,plagS;
    boolean started;

    /** Put it at its place, still, facing its user's way. */
    void start(double gx,double gy,double gz,double facing){
        x=px=gx0=gx;y=py=gy0=gy;z=pz=gz0=gz;vx=vy=vz=pvx=pvy=pvz=0;yaw=pyaw=aim=paim=facing;spin=pspin=0;
        swingF=swingFv=swingS=swingSv=pswingF=pswingS=0;lagF=lagS=plagF=plagS=0;started=true;
    }

    /**
     * A tick: turned towards where its user faces (degrees), the same spring on the angle (their facing taken the near way
     * round, and turning on at an even speed through the tick from where it was, as theirs is drawn).
     */
    void turn(double facing){
        pyaw=yaw;pspin=spin;double was=aim;paim=aim;
        aim=was+wrap(facing-was);
        double[] r=spring(yaw,spin,was,aim,TURNING);yaw=r[0];spin=r[1];
    }
    /**
     * The critically damped spring with the rate {@code w} over a tick, from {@code at} going {@code v}, after a target
     * going on at an even speed from {@code from} to {@code to} through it: its place and speed at the tick's end. (Its
     * error from the target less the lag a steady target leaves, 2 v / w, falls off as (e + (e' + w e) t) exp(-w t).)
     */
    static double[] spring(double at,double v,double from,double to,double w){
        double speed=(to-from)/DT,lag=2*speed/w;
        double e0=at-from+lag,d0=v-speed,c=d0+w*e0,k=Math.exp(-w*DT);
        double e=(e0+c*DT)*k,d=(d0-w*c*DT)*k;
        return new double[]{to+e-lag,speed+d};
    }
    /**
     * A tick: drawn towards its place ({@code gx, gy, gz}) and kept {@code gap} off its user's middle ({@code ux, uz},
     * across the ground) as before. Returns false if it had to be put at its place at once (it was {@code jump} or more
     * from it: its user went through a door of light, or came into sight).
     */
    boolean move(double gx,double gy,double gz,double ux,double uz,double gap,double jump){
        px=x;py=y;pz=z;pvx=vx;pvy=vy;pvz=vz;pswingF=swingF;pswingS=swingS;plagF=lagF;plagS=lagS;
        double dx=x-gx,dy=y-gy,dz=z-gz;
        if(dx*dx+dy*dy+dz*dz>jump*jump){start(gx,gy,gz,yaw);return false;}
        // the critically damped spring over the tick, after its place going on from where it was a tick ago
        double[] a=spring(x,vx,gx0,gx,OMEGA),b=spring(y,vy,gy0,gy,OMEGA),c=spring(z,vz,gz0,gz,OMEGA);
        x=a[0];vx=a[1];y=b[0];vy=b[1];z=c[0];vz=c[1];gx0=gx;gy0=gy;gz0=gz;
        // never closer to its user's middle than the gap: pushed out across the ground, its speed in at them taken off
        double ox=x-ux,oz=z-uz,d=Math.hypot(ox,oz);
        if(d<gap){
            if(d<1e-4){ox=gx-ux;oz=gz-uz;d=Math.max(1e-4,Math.hypot(ox,oz));}
            double nx=ox/d,nz=oz/d;x=ux+nx*gap;z=uz+nz*gap;
            double in=vx*nx+vz*nz;if(in<0){vx-=in*nx;vz-=in*nz;}
        }
        // its speed in its own frame, and how much faster it goes than a tick ago
        double r=Math.toRadians(yaw),fx=-Math.sin(r),fz=Math.cos(r);
        double f=vx*fx+vz*fz,s=-vx*fz+vz*fx,f0=pvx*fx+pvz*fz,s0=-pvx*fz+pvz*fx;
        double af=(f-f0)/DT,as=(s-s0)/DT;
        double k=1-Math.exp(-DT/LAG);lagF+=(f-lagF)*k;lagS+=(s-lagS)*k;
        // the hanging things: a damped pendulum swung back as it speeds up (and on past their rest as it stops), in
        // small steps (steady at any rate)
        for(int i=0;i<4;i++){
            double h=DT/4;
            swingFv+=(-SWING*SWING*swingF-2*DAMP*SWING*swingFv+PUSH*SWING*SWING*af)*h;swingF+=swingFv*h;
            swingSv+=(-SWING*SWING*swingS-2*DAMP*SWING*swingSv+PUSH*SWING*SWING*as)*h;swingS+=swingSv*h;
        }
        return true;
    }

    static double wrap(double a){a%=360;if(a>180)a-=360;if(a<-180)a+=360;return a;}
    /** The cubic through a tick ago's {@code a} (going {@code va} a second) and now's {@code b} (going {@code vb}), at {@code s} of the tick. */
    static double hermite(double a,double va,double b,double vb,double s){
        double s2=s*s,s3=s2*s;
        return (2*s3-3*s2+1)*a+(s3-2*s2+s)*DT*va+(-2*s3+3*s2)*b+(s3-s2)*DT*vb;
    }
    /** How fast that cubic goes at {@code s} (a second). */
    static double slope(double a,double va,double b,double vb,double s){
        double s2=s*s;
        return ((6*s2-6*s)*a+(3*s2-4*s+1)*DT*va+(-6*s2+6*s)*b+(3*s2-2*s)*DT*vb)/DT;
    }
    double x(float s){return hermite(px,pvx,x,vx,s);}
    double y(float s){return hermite(py,pvy,y,vy,s);}
    double z(float s){return hermite(pz,pvz,z,vz,s);}
    double vx(float s){return slope(px,pvx,x,vx,s);}
    double vz(float s){return slope(pz,pvz,z,vz,s);}
    /** Its facing at {@code s} of the tick (degrees, unwrapped). */
    double yaw(float s){return hermite(pyaw,pspin,yaw,spin,s);}

    /**
     * What trails and swings on it at {@code s} of the tick, into {@code look} (each as much as {@code k}: 1 at rest by
     * its user, less as it goes into a skill or comes out of its user): how fast it goes forward and to its right in its
     * own frame (blocks a second), the same followed slowly, the hanging things' swing (degrees) and how far round from
     * its body its head looks (degrees).
     */
    void trail(float s,float k,GoldExperienceLook look){
        double r=Math.toRadians(yaw(s)),fx=-Math.sin(r),fz=Math.cos(r),vx=vx(s),vz=vz(s);
        look.trailF=(float)((vx*fx+vz*fz)*k);look.trailS=(float)((-vx*fz+vz*fx)*k);
        look.lagF=(float)((plagF+(lagF-plagF)*s)*k);look.lagS=(float)((plagS+(lagS-plagS)*s)*k);
        look.swingF=(float)((pswingF+(swingF-pswingF)*s)*k);look.swingS=(float)((pswingS+(swingS-pswingS)*s)*k);
        double ahead=wrap(paim+wrap(aim-paim)*s-yaw(s));
        look.lead=(float)(Math.max(-LEAD,Math.min(LEAD,ahead*LEADING))*k);
    }

    /**
     * Adds to a bone's pose (turn x, y, z in degrees as Blockbench writes them) what trails and swings on it in
     * {@code look} (GoldExperienceModel, after its stance and its own movement): for something hanging down a turn of +x
     * takes its end back and one of +z takes it to its right.
     */
    static void add(String bone,GoldExperienceLook look,float[] p){
        float f=look.trailF,s=look.trailS,lf=look.lagF,ls=look.lagS,wf=look.swingF,ws=look.swingS;
        if(f==0&&s==0&&lf==0&&ls==0&&wf==0&&ws==0&&look.lead==0)return;
        switch(bone){
            // its head comes round to where its user looks first, the neck and the chest after it
            case "head"->{p[1]+=.62f*look.lead;p[0]+=clamp(-.6f*wf,-4,4);}
            case "neck"->p[1]+=.26f*look.lead;
            case "chest"->p[1]+=.08f*look.lead;
            // the dangling legs trail behind it, the shins after the thighs, the feet last
            case "left_leg","right_leg"->{p[0]+=clamp(4.2f*f,-22,28);p[2]+=clamp(-2.6f*s,-14,14);}
            case "left_shin","right_shin"->p[0]+=clamp(3.2f*lf-.25f*wf,-12,26);
            case "left_foot","right_foot"->p[0]+=clamp(2.2f*lf,-8,16);
            // its arms drift back a little
            case "left_arm","right_arm"->{p[0]+=clamp(2.4f*f,-10,14);p[2]+=clamp(-1.4f*s,-8,8);}
            case "left_forearm","right_forearm"->p[0]+=clamp(1.2f*lf,-8,8);
            // the hide behind its hips streams out behind it as the wind of its going catches it, and swings
            case "hide_1"->{p[0]+=clamp(6f*lf+.8f*wf,-20,40);p[2]+=clamp(-2.5f*ls-.6f*ws,-16,16);}
            case "hide_1_1"->{p[0]+=clamp(4f*lf+1.1f*wf,-20,34);p[2]+=clamp(-2f*ls-.8f*ws,-16,16);}
            // the rings at its belt swing on their hooks
            case "left_ring","right_ring"->{p[0]+=clamp(5f*lf+1.3f*wf,-30,40);p[2]+=clamp(-3f*ls-1.1f*ws,-25,25);}
            // the pads' feathers bend back in the wind it makes, and flutter
            case "left_wing","right_wing"->{float side=bone.startsWith("left")?1:-1;p[0]-=clamp(2.2f*f+.35f*wf,-10,14);p[2]+=side*clamp(.3f*Math.abs(wf),0,6);}
            default->{}
        }
    }
    /** (2.170.0) What trails and swings on Crazy Diamond at {@code s} of the tick, into its look (as {@link #trail(float,float,GoldExperienceLook)}). */
    void trail(float s,float k,dev.sangwoo.celestialfall.stand.CrazyDiamondLook look){
        double r=Math.toRadians(yaw(s)),fx=-Math.sin(r),fz=Math.cos(r),vx=vx(s),vz=vz(s);
        look.trailF=(float)((vx*fx+vz*fz)*k);look.trailS=(float)((-vx*fz+vz*fx)*k);
        look.lagF=(float)((plagF+(lagF-plagF)*s)*k);look.lagS=(float)((plagS+(lagS-plagS)*s)*k);
        look.swingF=(float)((pswingF+(swingF-pswingF)*s)*k);look.swingS=(float)((pswingS+(swingS-pswingS)*s)*k);
        double ahead=wrap(paim+wrap(aim-paim)*s-yaw(s));
        look.lead=(float)(Math.max(-LEAD,Math.min(LEAD,ahead*LEADING))*k);
    }
    /**
     * (2.170.0) Adds to a bone of Crazy Diamond's (CrazyDiamondModel, after its stance and its own movement) what trails on
     * it in its look: its head looking round first, its dangling legs trailing behind it, its arms drifting back. Its
     * skeleton is Gold Experience's own look's less what hangs from that one (it has nothing of its own that swings: its
     * pipes go with its head and chest).
     */
    static void add(String bone,dev.sangwoo.celestialfall.stand.CrazyDiamondLook look,float[] p){
        float f=look.trailF,s=look.trailS,lf=look.lagF,wf=look.swingF;
        if(f==0&&s==0&&lf==0&&wf==0&&look.lead==0)return;
        switch(bone){
            case "head"->{p[1]+=.62f*look.lead;p[0]+=clamp(-.6f*wf,-4,4);}
            case "neck"->p[1]+=.26f*look.lead;
            case "chest"->p[1]+=.08f*look.lead;
            case "left_leg","right_leg"->{p[0]+=clamp(4.2f*f,-22,28);p[2]+=clamp(-2.6f*s,-14,14);}
            case "left_shin","right_shin"->p[0]+=clamp(3.2f*lf-.25f*wf,-12,26);
            case "left_foot","right_foot"->p[0]+=clamp(2.2f*lf,-8,16);
            case "left_arm","right_arm"->{p[0]+=clamp(2.4f*f,-10,14);p[2]+=clamp(-1.4f*s,-8,8);}
            case "left_forearm","right_forearm"->p[0]+=clamp(1.2f*lf,-8,8);
            default->{}
        }
    }
    /** (2.197.0) What trails on Stone Free at {@code s} of the tick, into its look (as {@link #trail(float,float,GoldExperienceLook)}). */
    void trail(float s,float k,dev.sangwoo.celestialfall.stand.StoneFreeLook look){
        double r=Math.toRadians(yaw(s)),fx=-Math.sin(r),fz=Math.cos(r),vx=vx(s),vz=vz(s);
        look.trailF=(float)((vx*fx+vz*fz)*k);look.trailS=(float)((-vx*fz+vz*fx)*k);
        look.lagF=(float)((plagF+(lagF-plagF)*s)*k);look.lagS=(float)((plagS+(lagS-plagS)*s)*k);
        look.swingF=(float)((pswingF+(swingF-pswingF)*s)*k);look.swingS=(float)((pswingS+(swingS-pswingS)*s)*k);
        double ahead=wrap(paim+wrap(aim-paim)*s-yaw(s));
        look.lead=(float)(Math.max(-LEAD,Math.min(LEAD,ahead*LEADING))*k);
    }
    /**
     * (2.197.0, user request: "스톤프리도 다른 스탠드들 처럼 생기를 넣어주자") Adds to a bone of Stone Free's
     * (StoneFreeModel, after its stance and its own movement) what trails on it in its look, as Crazy Diamond's: its head
     * looking round first, its hanging legs trailing behind it, its arms drifting back (the one whose hand is on its hip
     * less than the loose one, whose hand and fingers follow last). The bones are the model's own, named as the user
     * named them; nothing else hangs from it.
     */
    static void add(String bone,dev.sangwoo.celestialfall.stand.StoneFreeLook look,float[] p){
        float f=look.trailF,s=look.trailS,lf=look.lagF,wf=look.swingF;
        if(f==0&&s==0&&lf==0&&wf==0&&look.lead==0)return;
        switch(bone){
            case "head"->{p[1]+=.62f*look.lead;p[0]+=clamp(-.6f*wf,-4,4);}
            case "neck"->p[1]+=.26f*look.lead;
            case "chest"->p[1]+=.08f*look.lead;
            case "left_leg","right_leg"->{p[0]+=clamp(4.2f*f,-22,28);p[2]+=clamp(-2.6f*s,-14,14);}
            case "left_shin","right_shin"->p[0]+=clamp(3.2f*lf-.25f*wf,-12,26);
            case "left_foot","right_foot"->p[0]+=clamp(2.2f*lf,-8,16);
            case "left_arm"->{p[0]+=clamp(2.8f*f,-10,16);p[2]+=clamp(-1.4f*s,-8,8);}
            case "right_arm"->{p[0]+=clamp(1.2f*f,-5,7);p[2]+=clamp(-.7f*s,-4,4);}
            case "left_forearm"->p[0]+=clamp(1.6f*lf,-8,10);
            case "left_hand"->p[0]+=clamp(1.2f*lf-.3f*wf,-8,10);
            default->{}
        }
    }
    /** (2.235.0) What trails on King Crimson at {@code s} of the tick, into its look (as {@link #trail(float,float,GoldExperienceLook)}). */
    void trail(float s,float k,dev.sangwoo.celestialfall.stand.KingCrimsonLook look){
        double r=Math.toRadians(yaw(s)),fx=-Math.sin(r),fz=Math.cos(r),vx=vx(s),vz=vz(s);
        look.trailF=(float)((vx*fx+vz*fz)*k);look.trailS=(float)((-vx*fz+vz*fx)*k);
        look.lagF=(float)((plagF+(lagF-plagF)*s)*k);look.lagS=(float)((plagS+(lagS-plagS)*s)*k);
        look.swingF=(float)((pswingF+(swingF-pswingF)*s)*k);look.swingS=(float)((pswingS+(swingS-pswingS)*s)*k);
        double ahead=wrap(paim+wrap(aim-paim)*s-yaw(s));
        look.lead=(float)(Math.max(-LEAD,Math.min(LEAD,ahead*LEADING))*k);
    }
    /**
     * (2.235.0) Adds to a bone of King Crimson's (KingCrimsonPoses, with its own movement) what trails on it in its look:
     * its head looking round first, its hanging legs trailing behind it and its arms drifting back, as Crazy Diamond's do
     * (its skeleton is that one's, without its feet).
     */
    static void add(String bone,dev.sangwoo.celestialfall.stand.KingCrimsonLook look,float[] p){
        float f=look.trailF,s=look.trailS,lf=look.lagF,wf=look.swingF;
        if(f==0&&s==0&&lf==0&&wf==0&&look.lead==0)return;
        switch(bone){
            case "head"->{p[1]+=.62f*look.lead;p[0]+=clamp(-.6f*wf,-4,4);}
            case "neck"->p[1]+=.26f*look.lead;
            case "chest"->p[1]+=.08f*look.lead;
            case "left_leg","right_leg"->{p[0]+=clamp(4.2f*f,-22,28);p[2]+=clamp(-2.6f*s,-14,14);}
            case "left_shin","right_shin"->p[0]+=clamp(3.2f*lf-.25f*wf,-12,26);
            case "left_arm","right_arm"->{p[0]+=clamp(2.4f*f,-10,14);p[2]+=clamp(-1.4f*s,-8,8);}
            case "left_forearm","right_forearm"->p[0]+=clamp(1.2f*lf,-8,8);
            default->{}
        }
    }
    static float clamp(float v,float lo,float hi){return v<lo?lo:v>hi?hi:v;}
}
