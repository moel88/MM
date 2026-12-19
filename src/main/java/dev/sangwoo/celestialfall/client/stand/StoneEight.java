package dev.sangwoo.celestialfall.client.stand;

import net.minecraft.util.math.MathHelper;

/**
 * The shape of Stone Free's H on its user's body, the Möbius strip as the anime draws it (2.210.0, the user's picture of
 * Jolyne): two upright figure eights of thick blue thread on the right of the chest, a big one from the chest down to
 * the waist and a small one over it at the collarbone, the inside of each loop a hole through the body. Each eight is
 * one band that crosses itself once in its middle and is twisted half round there (on the pass from its upper right to
 * its lower left), so that it has but one side: a thread along it comes back to its other edge after once round.
 * <p>
 * All in the strip's own space (StoneMobiusFeature): blocks of the model, its user's right ({@code r}), up ({@code h})
 * and forward ({@code f}) from the middle of the chest (CHEST_Y below the neck; the torso is .5 wide, .75 tall and .25
 * deep, its top .2875 above the middle and its bottom .4625 below).
 * <p>
 * Along an eight is {@code v} (radians): 0 the top of its upper loop, π/2 its crossing (going from upper right to lower
 * left), π the bottom of its lower loop, 3π/2 its crossing again (from lower right to upper left); once round is 2π.
 */
final class StoneEight {
    private StoneEight(){}

    /**
     * One eight: where its crossing is ({@code r}, {@code h}), how tall its upper and its lower loop are, how wide each
     * loop is for its height, how far it leans (radians: its top out to its user's right) and how wide its band is.
     */
    record Shape(float r,float h,float upper,float lower,float aspect,float tilt,float band){
        /** The scale of its upper or its lower loop across and up (the lemniscate's own: a loop .7071 of it wide, 1 of it tall). */
        float across(boolean up){return (up?upper:lower)*aspect/LOBE;}
    }
    /** How wide a loop of the lemniscate is for its height (2 × .3536). */
    static final float LOBE=.70711f;
    /** The big eight, from the chest down to the waist, and the small one over it at the collarbone (touching its top). */
    static final Shape BIG=new Shape(.11f,-.1325f,.23f,.30f,.96f,.12f,.07f);
    static final Shape SMALL=new Shape(.14f,.1875f,.085f,.09f,.96f,.1f,.03f);
    static final Shape[] EIGHTS={BIG,SMALL};
    /** How far in front of the torso's middle its front face lies, and behind it its back one (the torso is .125 each way). */
    static final float FACE=.137f;
    /** How far the pass over stands off the other at the crossing (the twisted one in front). */
    static final float OVER=.012f;
    /** How long the half twist takes along it at the crossing (radians of v each way of the middle). */
    static final float TWIST=.42f;
    /** Where the crossings are along it. */
    static final float CROSS=MathHelper.HALF_PI,CROSS2=3*MathHelper.HALF_PI;

    /**
     * Where eight {@code e} is at {@code v}, grown to {@code size} of itself about its crossing: into {@code out} its
     * place ({@code r}, {@code h}) and the way it goes there ({@code dr}, {@code dh}: of unit length).
     */
    static void at(Shape e,float v,float size,float[] out){
        float s=MathHelper.sin(v),c=MathHelper.cos(v),den=1+s*s;
        float x0=s*c/den,y0=c/den;
        // (how they change along it)
        float dx0=((c*c-s*s)*den-s*c*2*s*c)/(den*den),dy0=(-s*den-c*2*s*c)/(den*den);
        boolean up=y0>=0||Math.abs(y0)<1e-6f&&dy0>0;
        float sy=(up?e.upper:e.lower)*size,sx=e.across(up)*size;
        float x=x0*sx,y=y0*sy,dx=dx0*sx,dy=dy0*sy;
        float ct=MathHelper.cos(e.tilt),st=MathHelper.sin(e.tilt);
        out[0]=e.r+x*ct+y*st;
        out[1]=e.h+y*ct-x*st;
        float tr=dx*ct+dy*st,th=dy*ct-dx*st,l=(float)Math.sqrt(tr*tr+th*th);
        if(l<1e-7f){tr=0;th=-1;l=1;}
        out[2]=tr/l;out[3]=th/l;
    }
    /** How far its band is twisted at {@code v} (radians about the way it goes): half round at each pass from upper right to lower left. */
    static float twist(float v){
        float laps=(float)Math.floor((v-CROSS+TWIST)/MathHelper.TAU);
        float x=(v-CROSS-laps*MathHelper.TAU+TWIST)/(2*TWIST);
        return MathHelper.PI*(laps+step(x));
    }
    /** How far out of its face it stands at {@code v} (blocks of the model, outward): the pass from upper right over the other at the crossing. */
    static float over(float v){
        float a=wrap(v-CROSS),b=wrap(v-CROSS2);
        return OVER*((float)Math.exp(-(a*a)/(.35f*.35f))-(float)Math.exp(-(b*b)/(.35f*.35f)));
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
    /** How far up its loop the middle of a loop's hole is (of its height), and how much of the loop's half width the hole is. */
    static final float HOLE_UP=.55f,HOLE_WIDE=.48f;
    /**
     * Hole {@code n} at {@code size} of the eight: into {@code out} its middle ({@code r}, {@code h}) and its radius
     * (blocks of the model), the band's inner edge round it.
     */
    static void hole(int n,float size,float[] out){
        var e=n<2?BIG:SMALL;boolean up=n%2==0;
        float height=(up?e.upper:e.lower)*size,y=(up?1:-1)*HOLE_UP*height;
        float ct=MathHelper.cos(e.tilt),st=MathHelper.sin(e.tilt);
        out[0]=e.r+y*st;out[1]=e.h+y*ct;
        out[2]=Math.max(0,HOLE_WIDE*e.aspect*height-e.band*.53f*size);
    }
    /** The hole's own uneven edge (as the body's shader cuts it, stone_free_body.fsh): its radius at {@code turn} round it, for its {@code seed}. */
    static float edge(float radius,float turn,float seed){
        return radius*(1+.07f*MathHelper.sin(2*turn+seed)+.035f*MathHelper.sin(3*turn+1.7f*seed));
    }

    private static float step(float x){x=x<0?0:x>1?1:x;return x*x*(3-2*x);}
}
