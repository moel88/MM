package dev.sangwoo.celestialfall.client.stand;

import net.minecraft.util.math.MathHelper;

/**
 * The shape of Stone Free's H on its user's body, the Möbius strip as the anime draws it (2.210.0, the user's picture of
 * Jolyne): two upright figure eights of blue thread on the right of the chest, a big one from the chest down to the
 * waist and a small one over it at the collarbone, the inside of each loop a hole through the body. Each eight is one
 * band, two round loops joined by an X at its crossing; it is twisted half round there (on the pass from its upper
 * right to its lower left), so that it has but one side: a thread along it comes back to its other edge after once round.
 * <p>
 * All in the strip's own space (StoneMobiusFeature): blocks of the model, its user's right ({@code r}), up ({@code h})
 * and forward ({@code f}) from the middle of the chest (CHEST_Y below the neck; the torso is .5 wide, .75 tall and .25
 * deep, its top .2875 above the middle and its bottom .4625 below; the jacket over it is a sixteenth of a pixel out).
 * <p>
 * Along an eight is {@code v} (radians): 0 the top of its upper loop, π/2 its crossing (going from upper right to lower
 * left), π the bottom of its lower loop, 3π/2 its crossing again (from lower right to upper left); once round is 2π. Each
 * quarter of it is as long in {@code v} however long it is: {@link #along} gives how far round it is by its length.
 * <p>
 * (2.210.0, as it was polished: its loops are round, not a lemniscate's drops, so that the hole in each fills it, the
 * band's inner edge lying over the hole's.)
 */
final class StoneEight {
    private StoneEight(){}

    /**
     * One eight: where its crossing is ({@code r}, {@code h}), the radius of its upper and of its lower loop, how far
     * from upright the two passes of its X lean ({@code cross}, radians), how far it leans (radians: its top out to its
     * user's right), how wide its band is and how thick.
     */
    record Shape(float r,float h,float upper,float lower,float cross,float tilt,float band,float thick){
        /** How far from its crossing the middle of its upper or its lower loop is (its radius over the sine of its lean). */
        float centre(boolean up){return (up?upper:lower)/MathHelper.sin(cross);}
        /** How long each quarter of it is round its upper or its lower loop (its arc and the line to the crossing; blocks of the model, at its own size). */
        float quarter(boolean up){float R=up?upper:lower;return R*(MathHelper.HALF_PI+cross)+R*MathHelper.cos(cross)/MathHelper.sin(cross);}
        /** How long once round it is. */
        float lap(){return 2*(quarter(true)+quarter(false));}
    }
    /** The big eight, from the chest down to the waist, and the small one over it at the collarbone (touching its top). */
    static final Shape BIG=new Shape(.11f,-.135f,.1036f,.135f,.96f,.12f,.05f,.016f);
    static final Shape SMALL=new Shape(.14f,.1875f,.0383f,.0405f,.96f,.1f,.026f,.009f);
    static final Shape[] EIGHTS={BIG,SMALL};
    /** How far in front of the torso's middle the middle of its band lies on the front, and behind it on the back (the torso is .125 each way, its jacket .1406). */
    static final float FACE=.15f;
    /** How far the pass over stands off the body at the crossing (the twisted one: it stands up there, clear of the other). */
    static final float OVER=.035f;
    /** How long the half twist takes along it at the crossing (radians of v each way of the middle). */
    static final float TWIST=.42f;
    /** Where the crossings are along it. */
    static final float CROSS=MathHelper.HALF_PI,CROSS2=3*MathHelper.HALF_PI;

    /**
     * Where eight {@code e} is at {@code v}, grown to {@code size} of itself about its crossing: into {@code out} its
     * place ({@code r}, {@code h}) and the way it goes there ({@code dr}, {@code dh}: of unit length).
     * <p>
     * Its four quarters: from the top of the upper loop round its right side (clockwise) and down the line to the
     * crossing; on down the line to the lower loop and round its left side (anticlockwise) to its bottom; round its right
     * side and up the line to the crossing; on up the line to the upper loop and round its left side to the top.
     */
    static void at(Shape e,float v,float size,float[] out){
        float w=v-MathHelper.TAU*(float)Math.floor(v/MathHelper.TAU);
        int q=Math.min(3,(int)(w/MathHelper.HALF_PI));
        float u=w/MathHelper.HALF_PI-q;
        boolean up=q==0||q==3;
        float R=(up?e.upper:e.lower)*size,sb=MathHelper.sin(e.cross),cb=MathHelper.cos(e.cross);
        float c=R/sb,L=R*cb/sb,arc=R*(MathHelper.HALF_PI+e.cross),d=u*(arc+L);
        float x,y,tx,ty;
        switch(q){
            case 0->{
                if(d<arc){float a=MathHelper.HALF_PI-d/R;x=R*MathHelper.cos(a);y=c+R*MathHelper.sin(a);tx=MathHelper.sin(a);ty=-MathHelper.cos(a);}
                else{float l=d-arc;x=L*sb-l*sb;y=L*cb-l*cb;tx=-sb;ty=-cb;}
            }
            case 1->{
                if(d<L){x=-d*sb;y=-d*cb;tx=-sb;ty=-cb;}
                else{float a=MathHelper.PI-e.cross+(d-L)/R;x=R*MathHelper.cos(a);y=-c+R*MathHelper.sin(a);tx=-MathHelper.sin(a);ty=MathHelper.cos(a);}
            }
            case 2->{
                if(d<arc){float a=3*MathHelper.HALF_PI+d/R;x=R*MathHelper.cos(a);y=-c+R*MathHelper.sin(a);tx=-MathHelper.sin(a);ty=MathHelper.cos(a);}
                else{float l=d-arc;x=L*sb-l*sb;y=-L*cb+l*cb;tx=-sb;ty=cb;}
            }
            default->{
                if(d<L){x=-d*sb;y=d*cb;tx=-sb;ty=cb;}
                else{float a=MathHelper.PI+e.cross-(d-L)/R;x=R*MathHelper.cos(a);y=c+R*MathHelper.sin(a);tx=MathHelper.sin(a);ty=-MathHelper.cos(a);}
            }
        }
        float ct=MathHelper.cos(e.tilt),st=MathHelper.sin(e.tilt);
        out[0]=e.r+x*ct+y*st;
        out[1]=e.h+y*ct-x*st;
        out[2]=tx*ct+ty*st;
        out[3]=ty*ct-tx*st;
    }
    /** How far round eight {@code e} {@code v} is by its length (laps: 0 at its top, 1 once round; on past a lap as v is). */
    static float along(Shape e,float v){
        float laps=(float)Math.floor(v/MathHelper.TAU),w=v-laps*MathHelper.TAU;
        int q=Math.min(3,(int)(w/MathHelper.HALF_PI));
        float u=w/MathHelper.HALF_PI-q,U=e.quarter(true),D=e.quarter(false);
        float before=switch(q){case 0->0;case 1->U;case 2->U+D;default->U+2*D;};
        float len=q==0||q==3?U:D;
        return laps+(before+u*len)/(2*(U+D));
    }
    /** Where along eight {@code e} (its {@code v}) a point {@code s} round it by its length is ({@link #along}'s other way). */
    static float v(Shape e,float s){
        float laps=(float)Math.floor(s),U=e.quarter(true),D=e.quarter(false);
        float f=(s-laps)*2*(U+D);
        int q;float u;
        if(f<U){q=0;u=f/U;}
        else if(f<U+D){q=1;u=(f-U)/D;}
        else if(f<U+2*D){q=2;u=(f-U-D)/D;}
        else{q=3;u=Math.min(1,(f-U-2*D)/U);}
        return laps*MathHelper.TAU+(q+u)*MathHelper.HALF_PI;
    }
    /** How far its band is twisted at {@code v} (radians about the way it goes): half round at each pass from upper right to lower left. */
    static float twist(float v){
        float laps=(float)Math.floor((v-CROSS+TWIST)/MathHelper.TAU);
        float x=(v-CROSS-laps*MathHelper.TAU+TWIST)/(2*TWIST);
        return MathHelper.PI*(laps+step(x));
    }
    /** How far out of its face it stands at {@code v} (blocks of the model, outward): the pass from upper right, over the other at the crossing. */
    static float over(float v){
        float a=wrap(v-CROSS);
        return OVER*(float)Math.exp(-(a*a)/(.38f*.38f));
    }
    /** How far along it {@code v} is from {@code from} the shorter way (radians, 0 to π). */
    static float apart(float v,float from){return Math.abs(wrap(v-from));}
    /** {@code d} brought to -π..π. */
    static float wrap(float d){
        d%=MathHelper.TAU;
        if(d>MathHelper.PI)d-=MathHelper.TAU;else if(d<-MathHelper.PI)d+=MathHelper.TAU;
        return d;
    }

    /** The holes: the inside of each loop of each eight (big upper, big lower, small upper, small lower). */
    static final int HOLES=4;
    /** How far in under its band a hole's edge lies (of the band's half width): the band's inner edge over it. */
    static final float HOLE_IN=.85f;
    /**
     * Hole {@code n} at {@code size} of the eight: into {@code out} its middle ({@code r}, {@code h}: its loop's) and its
     * radius (blocks of the model), round, the band's inner edge lying over its edge.
     */
    static void hole(int n,float size,float[] out){
        var e=n<2?BIG:SMALL;boolean up=n%2==0;
        float y=(up?1:-1)*e.centre(up)*size;
        float ct=MathHelper.cos(e.tilt),st=MathHelper.sin(e.tilt);
        out[0]=e.r+y*st;out[1]=e.h+y*ct;
        out[2]=Math.max(0,((up?e.upper:e.lower)-HOLE_IN*e.band*.5f)*size);
    }

    private static float step(float x){x=x<0?0:x>1?1:x;return x*x*(3-2*x);}
}
