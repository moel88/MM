package dev.sangwoo.celestialfall.client.stand;

/**
 * Where the thread of Stone Free's Y lies on its user's body (2.202.0; StoneBody has what is drawn when, StoneBodyFeature
 * draws it). Everything here is in the body's own parts' spaces, in the model's pixels (a sixteenth of a block): x from
 * the body's right to its left, y down, z from its front (-) to its back (+), from each part's own pivot (the torso's:
 * the middle of the neck; an arm's: its shoulder; a leg's: its hip). All of it plain numbers, each a function of the
 * skill's own clock.
 * <ul>
 * <li>The loose places: four, one for each basic attack that may still go through (place k is used up by pass k). At each,
 * five threads of the body have come off it: wound round the limb a turn or so, then leaving it and waving free.</li>
 * <li>(2.203.0) The body itself as wound thread (the shader's numbers), and the long threads that go round the whole of it.</li>
 * <li>A hole through the torso, front to back, where a basic attack goes through: its ragged edge (the shader that cuts
 * it, stone_free_body.fsh, has the same edge), the threads the body parted into round it, and those thrown out of it
 * the way the blow went.</li>
 * <li>The seams of the sewing: stitches across the torso's front and back, an arm and a leg.</li>
 * </ul>
 */
final class StoneBodyShapes {
    /** A pixel of the model (blocks). */
    static final float PX=1/16f;
    private StoneBodyShapes(){}

    // ───────────────────────────── the loose places ─────────────────────────────

    /** The parts a place or a seam is on. */
    static final int RIGHT_ARM=0,TORSO=1,LEFT_FOREARM=2,RIGHT_LEG=3,LEFT_ARM=4;
    /** How many places come loose (one for each basic attack that goes through: StoneFreeRules.BODY_PASSES), how many threads at each, and how many points each is laid with (wound on the limb, and free). */
    static final int PLACES=4,THREADS=5,WOUND=26,TAIL=16;
    /**
     * From how far along it a thread's free end is drawn thinner, to a point at its very end. It does not fade out there:
     * the stand's aura takes every piece of thread that shows for the body, and a faded end would stand dark in its light.
     */
    static final float END_FROM=.84f;
    /** How much of a loose thread's length is wound round the limb (the rest waves free). */
    static final float WOUND_PART=.6f;
    /** How far the free end waves (px), and how far it is carried behind a body that moves (px a block a tick it moves, and at most). */
    static final float WAVE=1.5f,DRAG=26,DRAG_MOST=5.5f;

    /**
     * A loose place: {its part, the middle of the limb across it (x), half the limb's width and depth, from which y the
     * thread comes off the body to which y it leaves it, the turns it is wound, where round the limb it leaves it (turns:
     * StoneThreads.around's), which way round it is wound}.
     */
    static float[] place(int k,boolean slim){
        return switch(k&3){
            // the right upper arm: leaving it at its outer side
            case 0->new float[]{RIGHT_ARM,slim?-.5f:-1,slim?1.5f:2,2,3.5f,.3f,1.45f,.5f,1};
            // the waist: leaving it at the left side, a little behind
            case 1->new float[]{TORSO,0,4,2,10.9f,8.9f,.72f,.1f,-1};
            // the left forearm: leaving it at its outer side
            case 2->new float[]{LEFT_FOREARM,slim?.5f:1,slim?1.5f:2,2,5.3f,1.5f,1.4f,1,-1};
            // the right thigh: leaving it at its outer side
            default->new float[]{RIGHT_LEG,0,2,2,5.4f,1.6f,1.3f,.47f,1};
        };
    }
    /** Where a loose thread leaves the limb, the way it runs there and the way out from the limb there, and how long its free end is (px). */
    static final class Leave {
        float x,y,z,tx,ty,tz,nx,nz,length;
    }
    /**
     * Thread {@code j} of a place, wound on its limb: where it is {@code u} of the way from where it is still of the body
     * (0) to where it leaves it (1), {@code g} of it having come loose (0 none, 1 all), into {@code out} (x, y, z).
     */
    static void wound(float[] place,int j,float g,float u,float[] out){
        // (no two alike: each goes round the limb on a slant of its own, the second the other way along it so that
        // they cross, the last hardly wound at all, and they leave it at different places round it and along it: thread
        // come loose from a winding, not stripes round a sleeve)
        float turns=place[6]*LOOSE_TURNS[j%THREADS]*g,end=place[7]+.17f*(j-1),way=place[8];
        double turn=end-way*turns*(1-u);
        // it stands off the limb the further the nearer it is to leaving it (over the sleeve: a quarter of a pixel off the limb)
        float off=(.5f+.6f*(float)Math.pow(u,1.5))*(.55f+.45f*g);
        double[] at=AT.get();
        StoneThreads.around(turn,place[2],place[3],off,at);
        out[0]=place[1]+(float)at[0];out[2]=(float)at[1];
        out[1]=place[5]+(place[4]-place[5])*LOOSE_RUN[j%THREADS]*g*(1-u)+LOOSE_AT[j%THREADS];
    }
    /**
     * The threads of a place (2.203.0: five): how much of the place's turns each is wound (none a whole turn: a thread that goes
     * half round a limb while it runs a few pixels along it lies on a slant that can be seen), how much of its run along
     * the limb each takes (less than none: the other way along it), and where along the limb each leaves it (px from the
     * place's own).
     */
    static final float[] LOOSE_TURNS={.38f,.31f,.2f,.24f,.34f},LOOSE_RUN={1.3f,-1.1f,.7f,-.8f,.95f},LOOSE_AT={-.7f,2.6f,.62f,1.7f,-.1f};
    private static final ThreadLocal<double[]> AT=ThreadLocal.withInitial(()->new double[2]);
    /** Where thread {@code j} of a place leaves the limb, {@code g} of it loose. */
    static void leave(float[] place,int j,int seed,float g,Leave f){
        float[] a=new float[3],b=new float[3];
        wound(place,j,g,1,a);wound(place,j,g,.96f,b);
        f.x=a[0];f.y=a[1];f.z=a[2];
        float tx=a[0]-b[0],ty=a[1]-b[1],tz=a[2]-b[2],len=(float)Math.sqrt(tx*tx+ty*ty+tz*tz);
        if(len<1e-6f){tx=0;ty=-1;tz=0;len=1;}
        f.tx=tx/len;f.ty=ty/len;f.tz=tz/len;
        float nx=a[0]-place[1],nz=a[2],n=(float)Math.sqrt(nx*nx+nz*nz);
        if(n<1e-6f){nx=1;nz=0;n=1;}
        f.nx=nx/n;f.nz=nz/n;
        f.length=(9.5f+3.5f*rnd(seed,10+j)+1.4f*j)*g;
    }
    /**
     * The free end of thread {@code j}: where it is {@code v} of the way along it (0 where it leaves the limb, 1 its end)
     * at {@code time} (seconds) into {@code out} (x, y, z; in [3] how solid it is, in [4] how thick: its end a point). It runs on the way it left, curls
     * out from the limb, hangs a little ({@code down}: the way down, in the part's own space) and waves; a body that moves
     * leaves it behind ({@code drag}: px, the part's own space).
     */
    static void tail(Leave f,int j,int seed,float v,float g,float time,float[] down,float[] drag,float[] out){
        float len=f.length,a=len*(v-.28f*v*v),b=len*.55f*v*v;
        float x=f.x+f.tx*a+f.nx*b,y=f.y+f.ty*a,z=f.z+f.tz*a+f.nz*b;
        float droop=len*.3f*v*v;
        x+=down[0]*droop;y+=down[1]*droop;z+=down[2]*droop;
        float w=WAVE*(float)Math.pow(v,1.3)*g;
        float s1=w*(float)Math.sin(2.1f*time+6.2832f*rnd(seed,20+j)+4.2f*v),s2=.8f*w*(float)Math.sin(1.6f*time+6.2832f*rnd(seed,30+j)+3.1f*v);
        x+=f.nx*s1;z+=f.nz*s1;y+=s2;
        float d=v*v;
        out[0]=x+drag[0]*d;out[1]=y+drag[1]*d;out[2]=z+drag[2]*d;
        // (solid all along; its end drawn thinner to a point)
        out[3]=1;out[4]=1-smooth((v-END_FROM)/(1-END_FROM));
    }

    // ───────────────────────────── the body itself, wound thread ─────────────────────────────

    /**
     * (2.203.0) The winding the body itself is drawn as (the shader's own numbers, stone_free_body.fsh; kept the same by
     * a check): skin pixels along a limb from one turn of its gap to the next, how much of that the gap takes once
     * undone and how much more as a blow goes through, the strands of thread between two turns, how fast the winding
     * runs along the body (turns a second), and how much later the feet come undone than the neck (of the whole).
     */
    static final float BODY_BAND=4.4f,BODY_GAP=.36f,BODY_GAP_PULSE=.2f,BODY_STRANDS=4,BODY_DRIFT=.16f,BODY_SWEEP=.9f;
    /** How far a place {@code height} down the body (0 the neck, 1 the feet) has come undone, the whole body {@code undone} (the shader's own). */
    static float undoneAt(float undone,float height){return smooth(undone*(1+BODY_SWEEP)-BODY_SWEEP*height);}

    // ───────────────────────────── the threads round the whole body ─────────────────────────────

    /** (2.203.0) The long threads that go round the whole body, clear of it, while it is thread (and round a body being sewn): how many, and the points each is laid with. */
    static final int CIRCLING=3,CIRCLING_POINTS=44;
    /**
     * Each of them: from which height to which it runs (px down from the neck), half its round across the body and from
     * front to back (px: clear of the arms and of the chest), how many turns it makes, and which way round. The first
     * round the chest and the arms, the second crossing it down to the hips, the third round the legs.
     */
    static final float[][] CIRCLE={{1.5f,8.5f,10.8f,7f,1.2f,1},{13.5f,6.5f,11.1f,7.3f,1.1f,-1},{14.5f,22.5f,6.7f,4.9f,1.3f,1}};
    /** How much wider they are flung as the body comes undone (of their round), and how fast they go round it (radians a second). */
    static final float CIRCLE_FLUNG=.75f,CIRCLE_SPEED=1.15f;
    /**
     * Thread {@code j} of those round the body: where it is {@code u} along it (0 to 1) at {@code time} seconds, into
     * {@code out} (x, y, z in the body's own space, px; in [3] how solid, in [4] how thick: both its ends a point).
     * {@code grown}: how much of it there is (0 none: it grows from its middle both ways, and is wound in the same way);
     * {@code flung}: how far it is thrown out from the body (0 its own round, 1 as wide as it is flung; less than none:
     * drawn in on the body); {@code speed}: how fast it goes round (of its own speed). A body that moves leaves it
     * behind, its ends the most ({@code drag}: px, the body's own space).
     */
    static void circling(int j,int seed,float u,float grown,float flung,float speed,float time,float[] drag,float[] out){
        float[] c=CIRCLE[j%CIRCLING];
        float g=clamp(grown),w=.5f+(u-.5f)*g;
        double a=6.2832*rnd(seed,80+j)+c[5]*(6.2832*c[4]*w+CIRCLE_SPEED*speed*time);
        float wide=(1+CIRCLE_FLUNG*flung)*(.6f+.4f*g)*(1+.06f*(float)Math.sin(1.7f*time+2.1f*j+5*w))*(.9f+.1f*(float)Math.sin(Math.PI*w));
        float d=.3f+.9f*Math.abs(w-.5f);
        out[0]=(float)Math.cos(a)*c[2]*wide+drag[0]*d;
        out[1]=c[0]+(c[1]-c[0])*w+.55f*(float)Math.sin(2.3f*time+1.9f*j+6*w)+drag[1]*d;
        out[2]=(float)Math.sin(a)*c[3]*wide+drag[2]*d;
        out[3]=1;out[4]=smooth(u/.2f)*smooth((1-u)/.2f)*Math.min(1,g*3);
    }

    // ───────────────────────────── a hole ─────────────────────────────

    /** How wide a hole is open (its radius, px: a fist is four across), and how far the torso's front and back (the jacket's) are from its middle. */
    static final float HOLE=2.75f,FACE=2.25f;
    /**
     * The threads the body parts into round a hole, on each of its two faces (two above it and two below, drawn aside
     * round it as water goes round a stone), how many points each is laid with, how far each lies from the hole's middle
     * line where the hole is shut (px), how much wider than the hole the round they go round is, and how far along the
     * torso they are seen each way (px); the rings of thread down its inside; the points round it.
     */
    static final int STRANDS=4,STRAND_POINTS=33,RINGS=4,ROUND=28;
    static final float[] STRAND_OFF={.32f,1.3f};
    static final float STRAND_ROUND=1.2f,STRAND_REACH=5.6f;
    /** The threads thrown out of a hole the way the blow went: how many, the points of each, and how long they take out and back (seconds). */
    static final int THROWN=9,THROWN_POINTS=14;static final float THROWN_OUT=.07f,THROWN_HELD=.2f,THROWN_BACK=.45f;

    /** A hole's own number, its uneven edge is made from (radians). */
    static float turn(int seed){return 6.2832f*rnd(seed,0);}
    /** How far out its edge is {@code angle} round it (of its radius): the shader's own (stone_free_body.fsh). A round hole, pulled a little out of true: thread drawn aside, not a torn edge. */
    static float edge(float angle,float turn){return 1+.07f*(float)Math.sin(2*angle+turn)+.035f*(float)Math.sin(3*angle+1.7f*turn);}
    /** Which way the threads of the body run across a hole (radians from straight across the torso): each hole's own, never far from level. */
    static float tilt(int seed){return (rnd(seed,3)-.5f)*.7f;}
    /**
     * Where a hole's middle is on the torso (x, y: px): on its left and its right by turns, as high on it as the blow
     * came on the body ({@code height}: 0 the feet, 1 the top of the head), and always whole on the torso.
     */
    static void centre(int pass,int seed,float height,float[] out){
        float side=((pass+(seed&1))&1)==0?-1:1;
        out[0]=side*(.65f+(rnd(seed,1)-.5f)*.5f);
        float h=clamp((height-.2f)/.66f);
        out[1]=Math.max(3.2f,Math.min(8.8f,9.1f-6*h+(rnd(seed,2)-.5f)*1.2f));
    }
    /**
     * Thread {@code i} of those the body parts into round a hole (0 and 2 above it, 1 and 3 below; 0 and 1 the nearer):
     * where it is {@code q} along it (-1 to 1, 0 beside the hole's middle) with the hole open {@code r} wide (px) and the
     * body's threads running {@code tilt} from level there, into {@code out} (x, y on the torso; in [2] how far off the
     * face it lies; in [3] how solid it is). Shut, it lies straight across the torso; open, it is drawn aside round the
     * hole: the line water takes round a stone (the stream line of a flow round a circle), so the threads never cross,
     * lie close together beside the hole and straighten out away from it.
     */
    static void strand(int i,float cx,float cy,float r,float tilt,float q,float[] out){
        int k=(i>>1)&1;float side=(i&1)==0?-1:1;
        float d=STRAND_OFF[k],a=r*STRAND_ROUND;
        double first=Math.atan2(d,STRAND_REACH),angle=first+(Math.PI-2*first)*(q*.5+.5);
        double s=Math.sin(angle),far=(d+Math.sqrt(d*d+4*a*a*s*s))/(2*s);
        float x=(float)(far*Math.cos(angle)),y=side*(float)(far*s);
        float c=(float)Math.cos(tilt),n=(float)Math.sin(tilt);
        out[0]=cx+x*c-y*n;out[1]=cy+x*n+y*c;
        out[2]=.1f+.07f*k;
        out[3]=(1-smooth((Math.abs(x)-2.6f)/2.8f))*onTorso(out[0],out[1]);
    }
    /**
     * Thread {@code i} of those thrown out of a hole: where it is {@code w} along it (0 at the hole's edge, 1 its end),
     * {@code out_} of the way out (0 to 1) at {@code time} seconds, into {@code out} (x, y on the torso, how far out of
     * the face, how solid and, in [4], how thick: its end a point). It leaves the lower half of the edge the way the blow went, spreads a little, and its end
     * falls and waves.
     */
    static void thrownAt(int i,int seed,float cx,float cy,float r,float turn,float out_,float w,float time,float[] out){
        // (2.203.0: a crown of them all round its edge. Those out of its upper half are thrown up and aside and hardly
        // fall: a thread that falls never hangs across the hole)
        float angle=6.2832f*(i+.5f+.5f*(rnd(seed,60+i)-.5f))/THROWN;
        float from=r*edge(angle,turn)+.05f,length=(4.2f+3.4f*rnd(seed,70+i))*out_;
        float ex=(float)Math.cos(angle),ey=(float)Math.sin(angle);
        float aside=length*(.1f*w+.3f*w*w)*(ey<0?1.5f:1),fall=length*.42f*w*w*Math.max(.1f,ey);
        float wave=.45f*w*w*out_*(float)Math.sin(8*time+2.1f*i+3.3f*w);
        out[0]=cx+ex*(from+aside)-ey*wave;out[1]=cy+ey*(from+aside)+ex*wave+fall;
        out[2]=length*(w-.22f*w*w);
        out[3]=smooth(w/.1f);out[4]=1-smooth((w-.72f)/.28f);
    }
    /** How much of a thread lying on the torso's face shows at (x, y): none past the torso's edges. */
    static float onTorso(float x,float y){
        return (1-smooth((Math.abs(x)-3.4f)/.55f))*smooth((y-.1f)/.5f)*(1-smooth((y-11.4f)/.5f));
    }
    /** How far out of a hole its thrown threads are {@code since} seconds after it opened (0 to 1). */
    static float thrown(float since){
        if(since<=0)return 0;
        return smooth(since/THROWN_OUT)*(1-smooth((since-THROWN_HELD)/THROWN_BACK));
    }

    // ───────────────────────────── the seams ─────────────────────────────

    /** The seams, and the points a stitch and a seam's loose end are laid with. */
    static final int SEAMS=4,STITCH_POINTS=7,END_POINTS=12,PARTING_POINTS=13;
    /**
     * A seam: {its part, where it starts (x, y, z), the way and how far it runs (x, y, z: px), the way out of the body
     * there (x, y, z), how many stitches}.
     */
    static float[] seam(int k,boolean slim){
        float arm=(slim?2:3)+.25f;
        return switch(k&3){
            // up across the torso's front, from the left hip to the right of the chest
            case 0->new float[]{TORSO,2.5f,10,-FACE,-4.8f,-7.1f,0,0,0,-1,6};
            // and across its back
            case 1->new float[]{TORSO,-2.5f,10,FACE,4.8f,-7,0,0,0,1,6};
            // up the left upper arm's outer side
            case 2->new float[]{LEFT_ARM,arm,3.3f,.5f,0,-3.7f,-.9f,1,0,0,3};
            // up the right thigh's outer side
            default->new float[]{RIGHT_LEG,-2.25f,5.3f,-.5f,0,-4,.9f,-1,0,0,3};
        };
    }
    /** How many stitches a seam has. */
    static int stitches(float[] seam){return Math.round(seam[10]);}
    /**
     * Stitch {@code i} of a seam: where it is {@code q} of the way along it (0 to 1), drawn {@code tight} (0 loose, 1
     * tight) and lying {@code lift} px higher off the body (as it comes out, cut short), into {@code out} (x, y, z and
     * how solid). One thread is laced to and fro across the seam, as a wound is sewn: each stitch goes over the seam on
     * the slant from one side to the other, into the body where it meets the next (which comes back the other way), so
     * the stitches of a seam are one zigzag; drawn tight, it draws the seam's two sides together.
     */
    static void stitch(float[] seam,int i,float q,float tight,float lift,float[] out){
        int n=stitches(seam);
        float ux=seam[4],uy=seam[5],uz=seam[6],len=(float)Math.sqrt(ux*ux+uy*uy+uz*uz);
        float ex=ux/len,ey=uy/len,ez=uz/len,wx=seam[7],wy=seam[8],wz=seam[9];
        // across the seam: square to its run and to the way out of the body
        float vx=wy*ez-wz*ey,vy=wz*ex-wx*ez,vz=wx*ey-wy*ex;
        float from=(i&1)==0?-1:1,p=(i+q)/n,half=STITCH_HALF*(1-.42f*tight);
        float across=bend(p)+half*from*(1-2*q);
        // (over the cloth between its two ends, in the body at them)
        float up=.06f+(.4f*(1-.7f*tight)+lift)*(float)Math.sin(Math.PI*q);
        out[0]=seam[1]+ux*p+vx*across+wx*up;out[1]=seam[2]+uy*p+vy*across+wy*up;out[2]=seam[3]+uz*p+vz*across+wz*up;
        out[3]=(i==0?smooth(q/.14f):1)*(i==n-1?1-smooth((q-.86f)/.14f):1);
    }
    /** How far a stitch reaches each side of its seam, loose (px). */
    static final float STITCH_HALF=1.5f;
    /** How far aside of its straight run a seam lies {@code p} of the way along it (px): no seam is ruled. */
    static float bend(float p){return .4f*(float)Math.sin(6.2832f*p);}
    /**
     * The seam itself, the parting the stitches close: where it is {@code p} of the way along it (0 to 1), into
     * {@code out} (x, y, z and how solid). A fine dark line on the body, gone as the stitches are drawn tight.
     */
    static void parting(float[] seam,float p,float[] out){
        float ux=seam[4],uy=seam[5],uz=seam[6],len=(float)Math.sqrt(ux*ux+uy*uy+uz*uz);
        float ex=ux/len,ey=uy/len,ez=uz/len,wx=seam[7],wy=seam[8],wz=seam[9];
        float vx=wy*ez-wz*ey,vy=wz*ex-wx*ez,vz=wx*ey-wy*ex,across=bend(p),up=.05f;
        out[0]=seam[1]+ux*p+vx*across+wx*up;out[1]=seam[2]+uy*p+vy*across+wy*up;out[2]=seam[3]+uz*p+vz*across+wz*up;
        out[3]=smooth(p/.12f)*(1-smooth((p-.88f)/.12f));
    }
    /**
     * A seam's loose end, the thread still to be sewn in: where it is {@code v} along it (0 where it comes out of the
     * body, at ({@code hx}, {@code hy}, {@code hz}); 1 its end), {@code length} px long, at {@code time} seconds, into
     * {@code out} (x, y, z, how solid and, in [4], how thick: its end a point). It stands out of the body, leans the way the seam runs, and waves.
     */
    static void end(float[] seam,int k,int seed,float hx,float hy,float hz,float length,float v,float time,float[] out){
        float ux=seam[4],uy=seam[5],uz=seam[6],len=(float)Math.sqrt(ux*ux+uy*uy+uz*uz);
        float ex=ux/len,ey=uy/len,ez=uz/len,wx=seam[7],wy=seam[8],wz=seam[9];
        float vx=wy*ez-wz*ey,vy=wz*ex-wx*ez,vz=wx*ey-wy*ex;
        float a=length*.85f*(v-.2f*v*v),b=length*.45f*v*v;
        float w=.7f*(float)Math.pow(v,1.3)*Math.min(1,length/3),s1=w*(float)Math.sin(5.2f*time+6.2832f*rnd(seed,40+k)+3.6f*v),s2=w*(float)Math.sin(4.1f*time+6.2832f*rnd(seed,50+k)+2.9f*v);
        out[0]=hx+wx*a+ex*b+vx*s1+ex*s2;out[1]=hy+wy*a+ey*b+vy*s1+ey*s2;out[2]=hz+wz*a+ez*b+vz*s1+ez*s2;
        out[3]=smooth(v/.1f);out[4]=1-smooth((v-END_FROM)/(1-END_FROM));
    }

    static float smooth(float v){v=v<0?0:v>1?1:v;return v*v*(3-2*v);}
    static float clamp(float v){return v<0?0:v>1?1:v;}
    /** A number from 0 to 1 of a seed and which of its numbers. */
    static float rnd(int seed,int i){
        int h=seed*0x9E3779B1+i*0x85EBCA6B;
        h^=h>>>15;h*=0x2C1B3C6D;h^=h>>>12;h*=0x297A2D39;h^=h>>>15;
        return (h>>>8)/(float)(1<<24);
    }
}
