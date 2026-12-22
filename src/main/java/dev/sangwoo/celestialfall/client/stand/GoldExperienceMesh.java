package dev.sangwoo.celestialfall.client.stand;

import java.io.DataInputStream;
import java.io.BufferedInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * A Gold Experience body made of triangles (or, 2.165.0, of quads, each vertex's light baked in), each vertex carried by up to four of the GeckoLib model's bones: its own look
 * (GoldSkin.ORIGINAL: since 2.228.0 sculpted out of blocks, tools/stand/sculpt_gold_experience.py), its skin "픽셀" (its own
 * look from 2.162.0, built from the skin the user sent: tools/stand/import_gold_experience_pixel.py) and its skin
 * "고퀄리티" (2.156.0, GoldSkin.HQ; its own body from 2.155.0 to 2.155.1: the model the user sent,
 * tools/stand/import_gold_experience_hq.py). GeckoLib draws only boxes; its model here is the skeleton, which the stances
 * turn as they always have, and every frame each vertex goes where its bones take it, as much with each as its weight.
 * The model the user sent is blended linearly (linear blend skinning, as its own skin moves it); the others
 * with dual quaternions (2.162.0, the user's choice: "틈 없이 매끈하게 휨"): each bone's turn and place blended as one
 * screw, a joint bends round its pivot keeping its thickness, where blending the bones' matrices would fold its inside
 * in. The file holds every vertex where it is in the rest pose, in the model's frame as GeckoLib bakes it (blocks, the
 * right side at +x, the front at -z), so a bone's matrix as GeckoLib draws its cubes takes it straight to the screen.
 */
final class GoldExperienceMesh {
    /**
     * What a triangle belongs to: the body, or an arm (all a rush's afterimage of an arm shows, GoldRush), or (2.164.0)
     * a finger that shows only while its bone does (Star Platinum's Star Finger, drawn with its arm's afterimage never;
     * 2.166.0, its eyelids the same way, each by its own bone).
     */
    static final int BODY=0,LEFT_ARM=1,RIGHT_ARM=2,FINGER=3;
    final String[] bones;
    /** Per vertex: where it is at rest (x, y, z), its normal, its place on the texture (u, v). */
    final float[] pos,normal,uv;
    /** Per vertex, four each: the bones it goes with (-1 for none) and how much. */
    final int[] bone;
    final float[] weight;
    /**
     * Three vertices a triangle, and what each belongs to (a body of quads, GEM2: each quad as its two triangles, the
     * parts as their quads').
     */
    final int[] tri;
    final byte[] part;
    /**
     * (2.165.0) What is drawn: four vertices a quad, and what each belongs to (a body of triangles, GEM1: each triangle as
     * a quad, its last corner twice).
     */
    final int[] quad;
    final byte[] quadPart;
    /** (2.166.0) Per quad of a part that shows only while its bone does (FINGER): that bone (-1 for the others). */
    final int[] quadBone;
    /** (2.181.0) Whether each quad is its arm's upper arm's (to the shoulder, its pad), drawn without from its own eyes. */
    final boolean[] quadUpper;
    /** (2.226.0) Whether each quad shines by itself, as bright in the dark as by day: those a bone named "eyes" carries (King Crimson's and Epitaph's; 2.230.0, Stone Free's goggles; 2.230.1, Gold Experience's own). */
    final boolean[] quadShines;
    /**
     * (2.230.0) Per quad: which end of an arm parted at its elbow it closes ({@link #UPPER_END} its upper arm's, {@link
     * #LOWER_TOP} its forearm's; 0: neither), drawn only where the arm is parted (Stone Free's: its strong punch runs its
     * right forearm out on a thread, {@link #part}; the fists its beatdown shoots at their face are forearms alone). Those
     * bones named "…_upper_cut" and "…_lower_cut" carry.
     */
    final byte[] quadCut;
    static final byte UPPER_END=1,LOWER_TOP=2;
    /**
     * (2.165.0) Per vertex: the light baked into it (tools/stand/skin_ao.py: ambient occlusion, 1 where the sky is all
     * open), which its colour is multiplied by as it is drawn; 1 for a body that has none (GEM1).
     */
    final float[] shade;
    /** Per part, the vertices its quads use. */
    private final int[][] uses=new int[4][];
    private final Map<String,Integer> index=new HashMap<>();
    private float[] px,py,pz,nx,ny,nz;
    /** Skinned with dual quaternions (2.162.0) rather than blended linearly. */
    boolean dual;
    /**
     * (2.229.0) Whether its light is painted into its texture (a body sculpted out of blocks, tools/stand/sculpt.py): the
     * game then lights each of its faces as if it looked {@link #OWN} of the way it looks and {@link #TILT} up. Its two
     * lamps light every face alike that does not look down, so that a round form made of steps is not striped by which way
     * its steps look, and what looks down is in shade, not black. Up is the world's however a limb is turned: with the tilt
     * in the body's normals at rest (2.226.0 to 2.228.0) it turned with the limb, and an arm raised over the head was dark
     * all round, its pale armour grey.
     */
    boolean painted;
    static final float OWN=.5f,TILT=.9f;
    /** Each bone's turn (x, y, z, w), the dual part (x, y, z, w) and its size, for dual quaternion skinning. */
    private float[] bq,bd,bs;
    private final org.joml.Quaternionf turn=new org.joml.Quaternionf();private final org.joml.Vector3f size=new org.joml.Vector3f();
    private static final java.util.EnumMap<GoldSkin,GoldExperienceMesh> LOADED=new java.util.EnumMap<>(GoldSkin.class);

    /** A skin's body (made of triangles: GoldSkin.mesh). */
    static GoldExperienceMesh get(GoldSkin skin){
        var known=LOADED.get(skin);if(known!=null)return known;
        var m=load(Objects.requireNonNull(skin.mesh,"a box-built body"),skin.dual);m.painted=skin.sculpted;LOADED.put(skin,m);return m;
    }
    /** (2.164.0) Star Platinum's skin's body (made of triangles: StarPlatinumSkin.mesh), skinned the same way. */
    static GoldExperienceMesh get(StarPlatinumSkin skin){
        var known=STAR.get(skin);if(known!=null)return known;
        var m=load(Objects.requireNonNull(skin.mesh,"a box-built body"),skin.dual);m.painted=skin.sculpted;STAR.put(skin,m);return m;
    }
    private static final java.util.EnumMap<StarPlatinumSkin,GoldExperienceMesh> STAR=new java.util.EnumMap<>(StarPlatinumSkin.class);
    /** (2.229.0) Crazy Diamond's skin's body (DiamondSkin.mesh), skinned with dual quaternions. */
    static GoldExperienceMesh get(DiamondSkin skin){
        var known=DIAMOND.get(skin);if(known!=null)return known;
        var m=load(skin.mesh,true);m.painted=skin.sculpted;DIAMOND.put(skin,m);return m;
    }
    private static final java.util.EnumMap<DiamondSkin,GoldExperienceMesh> DIAMOND=new java.util.EnumMap<>(DiamondSkin.class);
    /** (2.230.0) Stone Free's skin's body (StoneSkin.mesh), skinned with dual quaternions. */
    static GoldExperienceMesh get(StoneSkin skin){
        var known=STONE.get(skin);if(known!=null)return known;
        var m=load(Objects.requireNonNull(skin.mesh,"a model of cubes"),true);m.painted=skin.sculpted;STONE.put(skin,m);return m;
    }
    private static final java.util.EnumMap<StoneSkin,GoldExperienceMesh> STONE=new java.util.EnumMap<>(StoneSkin.class);
    /** A body from its file under the mod's assets ({@code path}: "stands/….bin"). */
    static GoldExperienceMesh load(String path,boolean dual){
        try(var in=GoldExperienceMesh.class.getResourceAsStream("/assets/celestialfall/"+path)){
            var m=read(Objects.requireNonNull(in,"the body "+path));m.dual=dual;return m;
        }catch(Exception ex){throw new IllegalStateException("A stand's body ("+path+") could not be read",ex);}
    }

    static GoldExperienceMesh read(InputStream raw)throws java.io.IOException{
        var in=new DataInputStream(new BufferedInputStream(raw));
        byte[] magic=new byte[4];in.readFully(magic);
        if(magic[0]!='G'||magic[1]!='E'||magic[2]!='M'||(magic[3]!='1'&&magic[3]!='2'))throw new java.io.IOException("not a Gold Experience body");
        // GEM1: triangles (the model the user sent, 2.155.0); GEM2 (2.165.0): each vertex's light, and quads
        boolean quads=magic[3]=='2';
        String[] bones=new String[in.readInt()];
        for(int i=0;i<bones.length;i++)bones[i]=in.readUTF();
        int n=in.readInt();
        float[] pos=new float[n*3],normal=new float[n*3],uv=new float[n*2],weight=new float[n*4],shade=new float[n];int[] bone=new int[n*4];
        for(int i=0;i<n;i++){
            for(int k=0;k<3;k++)pos[i*3+k]=in.readFloat();
            for(int k=0;k<3;k++)normal[i*3+k]=in.readFloat();
            uv[i*2]=in.readFloat();uv[i*2+1]=in.readFloat();
            for(int k=0;k<4;k++){int b=in.readUnsignedByte();bone[i*4+k]=b==255?-1:b;}
            for(int k=0;k<4;k++)weight[i*4+k]=in.readFloat();
            shade[i]=quads?in.readUnsignedByte()/255f:1f;
        }
        int count=in.readInt();
        int[] quad=new int[count*4];
        for(int q=0;q<count;q++){
            if(quads)for(int c=0;c<4;c++)quad[q*4+c]=in.readInt();
            else{int a=in.readInt(),b=in.readInt(),c=in.readInt();quad[q*4]=a;quad[q*4+1]=b;quad[q*4+2]=c;quad[q*4+3]=c;}
        }
        return new GoldExperienceMesh(bones,pos,normal,uv,bone,weight,quad,shade,quads);
    }

    GoldExperienceMesh(String[] bones,float[] pos,float[] normal,float[] uv,int[] bone,float[] weight,int[] quad,float[] shade,boolean quads){
        this.bones=bones;this.pos=pos;this.normal=normal;this.uv=uv;this.bone=bone;this.weight=weight;this.quad=quad;this.shade=shade;
        for(int i=0;i<bones.length;i++)index.put(bones[i],i);
        int[] side=new int[bones.length];
        for(int i=0;i<bones.length;i++)side[i]=arm(bones[i]);
        boolean[] upper=new boolean[bones.length];
        for(int i=0;i<bones.length;i++)upper[i]=upper(bones[i]);
        int count=quad.length/4;
        quadPart=new byte[count];quadBone=new int[count];quadUpper=new boolean[count];quadShines=new boolean[count];quadCut=new byte[count];int eyes=bone("eyes");
        for(int q=0;q<count;q++){
            // the side that carries most of its corners; a finger's (or an eyelid's) if any of them goes with one, shown
            // by the bone that carries most of it
            float[] share=new float[4];float most=0;int shownBy=-1;
            for(int c=0;c<(quads?4:3);c++){int v=quad[q*4+c];for(int k=0;k<4;k++){int b=bone[v*4+k];if(b>=0){share[side[b]]+=weight[v*4+k];if(side[b]==FINGER&&weight[v*4+k]>most){most=weight[v*4+k];shownBy=b;}}}}
            quadPart[q]=(byte)(share[FINGER]>0?FINGER:share[LEFT_ARM]>share[BODY]&&share[LEFT_ARM]>=share[RIGHT_ARM]?LEFT_ARM:share[RIGHT_ARM]>share[BODY]?RIGHT_ARM:BODY);
            quadBone[q]=quadPart[q]==FINGER?shownBy:-1;
            // (2.181.0) its upper arm's (to the shoulder, its pad), more than its forearm's and hand's
            float up=0,down=0;
            for(int c=0;c<(quads?4:3);c++){int v=quad[q*4+c];for(int k=0;k<4;k++){int b=bone[v*4+k];if(b>=0&&side[b]!=BODY&&side[b]!=FINGER){if(upper[b])up+=weight[v*4+k];else down+=weight[v*4+k];}}}
            quadUpper[q]=up>down;
            quadShines[q]=eyes>=0&&bone[quad[q*4]*4]==eyes;
            // (2.230.0) what closes a parted arm
            String by=bones[Math.max(0,bone[quad[q*4]*4])];
            quadCut[q]=by.endsWith("_upper_cut")?UPPER_END:by.endsWith("_lower_cut")?LOWER_TOP:0;
        }
        // the triangles (each quad's two), and their parts
        int per=quads?2:1;
        tri=new int[count*per*3];part=new byte[count*per];
        for(int q=0;q<count;q++){
            int a=quad[q*4],b=quad[q*4+1],c=quad[q*4+2],d=quad[q*4+3];
            tri[q*per*3]=a;tri[q*per*3+1]=b;tri[q*per*3+2]=c;part[q*per]=quadPart[q];
            if(quads){tri[q*per*3+3]=a;tri[q*per*3+4]=c;tri[q*per*3+5]=d;part[q*per+1]=quadPart[q];}
        }
        // the vertices each part's quads use (an afterimage of an arm skins only its arm's)
        for(int k=0;k<4;k++){
            var used=new java.util.BitSet();
            for(int q=0;q<count;q++)if(quadPart[q]==k)for(int c=0;c<4;c++)used.set(quad[q*4+c]);
            uses[k]=used.stream().toArray();
        }
        int verts=pos.length/3;px=new float[verts];py=new float[verts];pz=new float[verts];nx=new float[verts];ny=new float[verts];nz=new float[verts];
        bq=new float[bones.length*4];bd=new float[bones.length*4];bs=new float[bones.length];
        sides(LEFT_ARM,"left_");sides(RIGHT_ARM,"right_");
    }

    /**
     * (2.230.0) Per arm that has a cut (none of the others' has): every vertex its upper arm and its forearm carry between
     * them, where in {@link #weight} the share is of the one on the vertex's own side of the cut, and of the other; in
     * {@link #shared} how much each is with the arm whole; and how far it is parted now.
     */
    private final int[][] sides=new int[3][0];
    private final float[][] shared=new float[3][0];
    private final float[] parted=new float[3];
    private void sides(int arm,String side){
        float[] cut=centre(bone(side+"upper_cut"));int upper=bone(side+"arm"),lower=bone(side+"forearm");
        if(cut==null||upper<0||lower<0)return;
        var out=new java.util.ArrayList<int[]>();var known=new java.util.BitSet();
        for(int q=0;q<quadPart.length;q++){
            if(quadPart[q]!=arm||quadCut[q]!=0)continue;
            float y=0;for(int c=0;c<4;c++)y+=pos[quad[q*4+c]*3+1]/4;
            boolean over=y>cut[1];
            for(int c=0;c<4;c++){
                int v=quad[q*4+c],a=-1,b=-1;if(known.get(v))continue;known.set(v);
                for(int k=0;k<4;k++){if(bone[v*4+k]==upper)a=v*4+k;if(bone[v*4+k]==lower)b=v*4+k;}
                if(a>=0&&b>=0)out.add(over?new int[]{a,b}:new int[]{b,a});
            }
        }
        sides[arm]=new int[out.size()*2];shared[arm]=new float[out.size()*2];
        for(int i=0;i<sides[arm].length;i++){sides[arm][i]=out.get(i/2)[i%2];shared[arm][i]=weight[sides[arm][i]];}
    }
    /**
     * (2.230.0) How far one of its arms (LEFT_ARM or RIGHT_ARM) is parted at its elbow, {@code k}: 0, one arm that bends
     * there; 1, two pieces, what is over the cut turned by the upper arm alone and what is under it by the forearm (its hand
     * by itself, as ever), so that neither is drawn out into the gap between them. Set for every body drawn (this is every
     * one's of its skin), before it is skinned.
     */
    void part(int arm,float k){
        k=k<0?0:k>1?1:k;
        if(k==parted[arm])return;
        parted[arm]=k;
        int[] at=sides[arm];float[] of=shared[arm];
        for(int i=0;i<at.length;i+=2){weight[at[i]]=of[i]+of[i+1]*k;weight[at[i+1]]=of[i+1]*(1-k);}
    }

    /** (2.181.0) Whether a bone of an arm is its upper arm (the shoulder, its pad, the wing), not its forearm or hand. */
    static boolean upper(String bone){
        boolean left=bone.startsWith("left_"),right=bone.startsWith("right_");
        if(!left&&!right)return false;
        String rest=bone.substring(left?5:6);
        return rest.equals("arm")||rest.equals("wing")||rest.equals("upper_cut");
    }
    /** The arm a bone is part of, from the shoulder (its pad, 2.162.0: the wing) down to the fingertips, or the body. */
    static int arm(String bone){
        boolean left=bone.startsWith("left_"),right=bone.startsWith("right_");
        if(!left&&!right)return BODY;
        if(bone.endsWith("_finger")||bone.endsWith("_lid"))return FINGER;
        String rest=bone.substring(left?5:6);
        boolean arm=rest.equals("arm")||rest.equals("forearm")||rest.equals("hand")||rest.equals("fingers")||rest.equals("wing")||rest.endsWith("_cut")
            ||rest.startsWith("index_")||rest.startsWith("middle_")||rest.startsWith("ring_")||rest.startsWith("pinky_");
        return !arm?BODY:left?LEFT_ARM:RIGHT_ARM;
    }

    /** A bone's place in the file's list, or -1. */
    /** (2.166.0) The middle of what bone {@code b} alone carries, where it is at rest (the model's frame, blocks); null if it carries nothing alone. */
    float[] centre(int b){
        if(centres==null)centres=new float[bones.length][];
        if(b<0||b>=bones.length)return null;
        if(centres[b]!=null)return centres[b].length==0?null:centres[b];
        double x=0,y=0,z=0;int n=0;
        for(int v=0;v<pos.length/3;v++){
            float w=0;for(int k=0;k<4;k++)if(bone[v*4+k]==b)w+=weight[v*4+k];
            if(w<.99f)continue;
            x+=pos[v*3];y+=pos[v*3+1];z+=pos[v*3+2];n++;
        }
        centres[b]=n==0?new float[0]:new float[]{(float)(x/n),(float)(y/n),(float)(z/n)};
        return n==0?null:centres[b];
    }
    private float[][] centres;
    int bone(String name){Integer i=index.get(name);return i==null?-1:i;}
    int vertices(){return pos.length/3;}

    /**
     * Moves every vertex by its bones' matrices (each the place of that bone as GeckoLib draws its cubes: model to
     * screen) and its normal by their normal matrices; a bone not drawn this frame leaves the vertex where its other
     * bones take it.
     */
    void skin(Matrix4f[] poses,Matrix3f[] normals,boolean[] seen){skin(poses,normals,seen,false);}
    /**
     * The same, only the vertices the arms' triangles use if {@code armsOnly} (2.164.0: an afterimage of an arm draws
     * nothing else, and skinning the whole body for each of ten afterimages a frame costs ten bodies).
     */
    void skin(Matrix4f[] poses,Matrix3f[] normals,boolean[] seen,boolean armsOnly){
        if(armsOnly){skin(poses,normals,seen,uses[LEFT_ARM]);skin(poses,normals,seen,uses[RIGHT_ARM]);}
        else skin(poses,normals,seen,null);
    }
    /** (2.229.0) The same, a body whose light is painted lit by {@code up}: which way the world's up is in the matrices' frame ({@link #up}). */
    void skin(Matrix4f[] poses,Matrix3f[] normals,boolean[] seen,boolean armsOnly,org.joml.Vector3f up){
        skin(poses,normals,seen,armsOnly);
        if(!painted)return;
        if(armsOnly){tilt(uses[LEFT_ARM],up);tilt(uses[RIGHT_ARM],up);}else tilt(null,up);
    }
    /** Which way the world's up is as these matrices have it: asked before a stand's own turns are put on them. */
    static void up(net.minecraft.client.util.math.MatrixStack matrices,org.joml.Vector3f out){
        matrices.peek().getNormalMatrix().transform(out.set(0,1,0));
        if(out.lengthSquared()>1e-12f)out.normalize();else out.set(0,1,0);
    }
    private void tilt(int[] list,org.joml.Vector3f up){
        int n=list==null?vertices():list.length;float x=TILT*up.x,y=TILT*up.y,z=TILT*up.z;
        for(int i=0;i<n;i++){int v=list==null?i:list[i];nx[v]=OWN*nx[v]+x;ny[v]=OWN*ny[v]+y;nz[v]=OWN*nz[v]+z;}
    }
    /** Skins the vertices listed (all if null). */
    private void skin(Matrix4f[] poses,Matrix3f[] normals,boolean[] seen,int[] list){
        if(dual){skinDual(poses,normals,seen,list);return;}
        int n=list==null?vertices():list.length;
        for(int i=0;i<n;i++){
            int v=list==null?i:list[i];
            float x=pos[v*3],y=pos[v*3+1],z=pos[v*3+2],a=normal[v*3],b=normal[v*3+1],c=normal[v*3+2];
            float ox=0,oy=0,oz=0,oa=0,ob=0,oc=0,sum=0;
            for(int k=0;k<4;k++){
                int bi=bone[v*4+k];float w=weight[v*4+k];
                if(bi<0||w<=0||!seen[bi])continue;
                Matrix4f m=poses[bi];Matrix3f q=normals[bi];
                ox+=w*(m.m00()*x+m.m10()*y+m.m20()*z+m.m30());
                oy+=w*(m.m01()*x+m.m11()*y+m.m21()*z+m.m31());
                oz+=w*(m.m02()*x+m.m12()*y+m.m22()*z+m.m32());
                oa+=w*(q.m00()*a+q.m10()*b+q.m20()*c);
                ob+=w*(q.m01()*a+q.m11()*b+q.m21()*c);
                oc+=w*(q.m02()*a+q.m12()*b+q.m22()*c);
                sum+=w;
            }
            if(sum>0&&sum<.9999f){float s=1/sum;ox*=s;oy*=s;oz*=s;}
            float len=(float)Math.sqrt(oa*oa+ob*ob+oc*oc);if(len>1e-6f){oa/=len;ob/=len;oc/=len;}
            px[v]=ox;py[v]=oy;pz[v]=oz;nx[v]=oa;ny[v]=ob;nz[v]=oc;
        }
    }
    /**
     * (2.162.0) Dual quaternion skinning: each bone's matrix (its turn, its place and its size, the same size every way)
     * as a unit dual quaternion; a vertex's bones' blended by their weights (each turned to the same side of the first),
     * normalised, and the vertex sized, turned and moved by the blend. Its normal is turned the same way. A bone not drawn
     * this frame leaves the vertex where its other bones take it.
     */
    void skinDual(Matrix4f[] poses,boolean[] seen){skinDual(poses,null,seen,null);}
    /**
     * The same for the vertices listed (all if null). (2.164.0) A vertex that goes with one bone alone is moved by that
     * bone's matrix itself (and its normal by its normal matrix, when they are given): it is the same where the bone's
     * size is the same every way, and right where it is not (Star Platinum's fingers, stretched along their length to
     * where they strike, which a dual quaternion's one size cannot follow).
     */
    void skinDual(Matrix4f[] poses,Matrix3f[] normals,boolean[] seen,int[] list){
        int nb=bones.length;
        for(int i=0;i<nb;i++){
            if(!seen[i])continue;
            Matrix4f m=poses[i];m.getNormalizedRotation(turn);m.getScale(size);
            float qx=turn.x,qy=turn.y,qz=turn.z,qw=turn.w,tx=m.m30(),ty=m.m31(),tz=m.m32();
            bq[i*4]=qx;bq[i*4+1]=qy;bq[i*4+2]=qz;bq[i*4+3]=qw;
            // the dual part: half the move (as a quaternion with no turn) times the turn
            bd[i*4]=.5f*(tx*qw+ty*qz-tz*qy);bd[i*4+1]=.5f*(-tx*qz+ty*qw+tz*qx);bd[i*4+2]=.5f*(tx*qy-ty*qx+tz*qw);bd[i*4+3]=-.5f*(tx*qx+ty*qy+tz*qz);
            bs[i]=(size.x+size.y+size.z)/3;
        }
        int n=list==null?vertices():list.length;
        for(int i=0;i<n;i++){
            int v=list==null?i:list[i];
            float rx=0,ry=0,rz=0,rw=0,dx=0,dy=0,dz=0,dw=0,s=0,sum=0;int first=-1,count=0;
            for(int k=0;k<4;k++){
                int bi=bone[v*4+k];float w=weight[v*4+k];
                if(bi<0||w<=0||!seen[bi])continue;
                if(first<0)first=bi;
                count++;
                // the same turn has two quaternions: blend each on the side of the first bone's
                float dot=bq[bi*4]*bq[first*4]+bq[bi*4+1]*bq[first*4+1]+bq[bi*4+2]*bq[first*4+2]+bq[bi*4+3]*bq[first*4+3];
                float ws=dot<0?-w:w;
                rx+=ws*bq[bi*4];ry+=ws*bq[bi*4+1];rz+=ws*bq[bi*4+2];rw+=ws*bq[bi*4+3];
                dx+=ws*bd[bi*4];dy+=ws*bd[bi*4+1];dz+=ws*bd[bi*4+2];dw+=ws*bd[bi*4+3];
                s+=w*bs[bi];sum+=w;
            }
            if(first<0){px[v]=pos[v*3];py[v]=pos[v*3+1];pz[v]=pos[v*3+2];nx[v]=normal[v*3];ny[v]=normal[v*3+1];nz[v]=normal[v*3+2];continue;}
            if(count==1&&normals!=null){
                // one bone: its matrix itself
                Matrix4f m=poses[first];Matrix3f q=normals[first];
                float x=pos[v*3],y=pos[v*3+1],z=pos[v*3+2],a=normal[v*3],b=normal[v*3+1],c=normal[v*3+2];
                px[v]=m.m00()*x+m.m10()*y+m.m20()*z+m.m30();py[v]=m.m01()*x+m.m11()*y+m.m21()*z+m.m31();pz[v]=m.m02()*x+m.m12()*y+m.m22()*z+m.m32();
                float oa=q.m00()*a+q.m10()*b+q.m20()*c,ob=q.m01()*a+q.m11()*b+q.m21()*c,oc=q.m02()*a+q.m12()*b+q.m22()*c;
                float len=(float)Math.sqrt(oa*oa+ob*ob+oc*oc);if(len>1e-6f){oa/=len;ob/=len;oc/=len;}
                nx[v]=oa;ny[v]=ob;nz[v]=oc;continue;
            }
            float len=(float)Math.sqrt(rx*rx+ry*ry+rz*rz+rw*rw);
            rx/=len;ry/=len;rz/=len;rw/=len;dx/=len;dy/=len;dz/=len;dw/=len;s/=sum;
            // the move: twice the dual part times the turn's conjugate
            float tx=2*(-dw*rx+dx*rw-dy*rz+dz*ry),ty=2*(-dw*ry+dx*rz+dy*rw-dz*rx),tz=2*(-dw*rz-dx*ry+dy*rx+dz*rw);
            float x=pos[v*3]*s,y=pos[v*3+1]*s,z=pos[v*3+2]*s;
            // v + 2 q x (q x v + w v)
            float cx=ry*z-rz*y+rw*x,cy=rz*x-rx*z+rw*y,cz=rx*y-ry*x+rw*z;
            px[v]=x+2*(ry*cz-rz*cy)+tx;py[v]=y+2*(rz*cx-rx*cz)+ty;pz[v]=z+2*(rx*cy-ry*cx)+tz;
            float a=normal[v*3],b=normal[v*3+1],c=normal[v*3+2];
            float ex=ry*c-rz*b+rw*a,ey=rz*a-rx*c+rw*b,ez=rx*b-ry*a+rw*c;
            nx[v]=a+2*(ry*ez-rz*ey);ny[v]=b+2*(rz*ex-rx*ez);nz[v]=c+2*(rx*ey-ry*ex);
        }
    }
    float x(int v){return px[v];}
    float y(int v){return py[v];}
    float z(int v){return pz[v];}
    /** The normal the game lights a vertex by, as it was last skinned. */
    org.joml.Vector3f lit(int v){return new org.joml.Vector3f(nx[v],ny[v],nz[v]);}

    /**
     * Draws the body as it was last skinned, quad by quad (a triangle as a quad, its last corner twice), in the colour
     * given, each vertex's by its baked light; only the arms if {@code armsOnly}, each as solid as {@code showL} and
     * {@code showR}.
     */
    void draw(VertexConsumer out,int light,int overlay,float red,float green,float blue,float alpha,boolean armsOnly,float showL,float showR){draw(out,light,overlay,red,green,blue,alpha,armsOnly,showL,showR,null);}
    /**
     * The same, a finger's (or an eyelid's) quads only while its bone shows ({@code shows}, per bone: null all of them;
     * 2.164.0; never with an arm's afterimage).
     */
    void draw(VertexConsumer out,int light,int overlay,float red,float green,float blue,float alpha,boolean armsOnly,float showL,float showR,boolean[] shows){draw(out,light,overlay,red,green,blue,alpha,armsOnly,false,showL,showR,shows);}
    /** The same, (2.181.0) only the arms' forearms and hands if {@code forearms} (with {@code armsOnly}: from its own eyes, its upper arms and their pads are round the lens). */
    void draw(VertexConsumer out,int light,int overlay,float red,float green,float blue,float alpha,boolean armsOnly,boolean forearms,float showL,float showR,boolean[] shows){draw(out,light,overlay,red,green,blue,alpha,armsOnly,forearms,false,WHOLE,showL,showR,shows);}
    /** (2.230.0) Its right arm whole, not parted at its elbow (what {@link #draw} takes for {@code fore}). */
    static final float WHOLE=-1;
    /**
     * The same, (2.230.0) a body whose arms can be parted ({@link #quadCut}): without its arms if {@code armless} (its
     * beatdown's rush draws them after it, a blur); its right arm parted if {@code fore} is not less than nothing, the ends
     * of its two pieces closed and its forearm (its hand with it) as solid as {@code fore}. Forearms alone are closed too.
     */
    void draw(VertexConsumer out,int light,int overlay,float red,float green,float blue,float alpha,boolean armsOnly,boolean forearms,boolean armless,float fore,float showL,float showR,boolean[] shows){
        int count=quadPart.length;
        for(int q=0;q<count;q++){
            int p=quadPart[q];
            if(p==FINGER?armsOnly||shows!=null&&(quadBone[q]<0||!shows[quadBone[q]]):armsOnly?p==BODY:armless&&p!=BODY)continue;
            if(armsOnly&&forearms&&quadUpper[q])continue;
            if(quadCut[q]!=0&&!(armsOnly?forearms:p==RIGHT_ARM&&fore>=0))continue;
            float a=alpha*(!armsOnly?1:p==LEFT_ARM?showL:showR);
            if(fore>=0&&p==RIGHT_ARM&&!quadUpper[q])a*=fore;
            if(a<=.004f)continue;
            int l=quadShines[q]?LightmapTextureManager.MAX_LIGHT_COORDINATE:light;
            for(int c=0;c<4;c++){
                int v=quad[q*4+c];float k=shade[v];
                out.vertex(px[v],py[v],pz[v],red*k,green*k,blue*k,a,uv[v*2],uv[v*2+1],overlay,l,nx[v],ny[v],nz[v]);
            }
        }
    }
    /** (2.232.0) How far inside the block it bounds a phantom's point says it is (blocks), and how many of what it says it in go to a block. */
    static final float INSIDE=.0075f,FINE=2048;
    /**
     * (2.232.0) The whole body as a phantom ({@link StandPhantoms}): each corner in the phantom's colour, its alpha {@code
     * there} (how much of it there is), and in place of its overlay and light where on the body it is at rest and whether it
     * shines (the shader stand_phantom).
     */
    void drawPhantom(VertexConsumer out,float red,float green,float blue,float there){
        int count=quadPart.length;
        for(int q=0;q<count;q++){
            if(quadPart[q]==FINGER||quadCut[q]!=0)continue;
            for(int c=0;c<4;c++){
                int v=quad[q*4+c];
                out.vertex(px[v],py[v],pz[v],red,green,blue,there,uv[v*2],uv[v*2+1],at(v,0)&0xffff|at(v,1)<<16,at(v,2)&0xffff|(quadShines[q]?1:0)<<16,nx[v],ny[v],nz[v]);
            }
        }
    }
    /** Where a corner is at rest along {@code axis}, just inside its face, in FINEs of a block. */
    int at(int v,int axis){return Math.round((pos[v*3+axis]-normal[v*3+axis]*INSIDE)*FINE);}
    /**
     * (2.170.0) The same drawn as added light (an afterimage that glows, Crazy Diamond's rush's arms): its colour already
     * scaled by how strongly it shows, each arm's scaled again by how far it shows ({@code showL}, {@code showR}), its
     * alpha whole (added light has none).
     */
    void drawAdded(VertexConsumer out,int light,int overlay,float red,float green,float blue,boolean armsOnly,float showL,float showR){drawAdded(out,light,overlay,red,green,blue,armsOnly,false,showL,showR);}
    /** The same, (2.181.0) only the arms' forearms and hands if {@code forearms}. */
    void drawAdded(VertexConsumer out,int light,int overlay,float red,float green,float blue,boolean armsOnly,boolean forearms,float showL,float showR){
        int count=quadPart.length;
        for(int q=0;q<count;q++){
            int p=quadPart[q];
            if(p==FINGER||quadCut[q]!=0||armsOnly&&p==BODY)continue;
            if(armsOnly&&forearms&&quadUpper[q])continue;
            float s=!armsOnly?1:p==LEFT_ARM?showL:showR;if(s<=.004f)continue;
            for(int c=0;c<4;c++){
                int v=quad[q*4+c];float k=shade[v]*s;
                out.vertex(px[v],py[v],pz[v],red*k,green*k,blue*k,1,uv[v*2],uv[v*2+1],overlay,light,nx[v],ny[v],nz[v]);
            }
        }
    }
    /** How many quads it draws (a triangle counts as one). */
    int quads(){return quadPart.length;}
}
