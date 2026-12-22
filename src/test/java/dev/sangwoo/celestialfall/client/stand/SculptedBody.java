package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.IntPredicate;
import javax.imageio.ImageIO;
import net.minecraft.client.render.VertexConsumer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import static org.junit.jupiter.api.Assertions.*;

/**
 * A stand's body sculpted out of blocks (tools/stand/sculpt.py) as its files say it is, and what holds for every one of
 * them: blocks and texels a quarter of a unit across, square to the body's axes; the light painted, not baked in; its limbs
 * ending in plain blocks. Their model tests (King Crimson's, Star Platinum's, Gold Experience's, Crazy Diamond's,
 * Stone Free's) ask it.
 */
final class SculptedBody {
    /**
     * How far a rectangle reaches past its blocks at the most, over its neighbours' or under what rises beside it, and how
     * far an upright face lies inside them at the most (a folded limb's faces each a little deeper than the last bone's, so
     * that no two lie in one plane and flicker: tools/stand/sculpt.py's LAP, UNDER, PULL and SINK; units), and a little.
     */
    static final float LAP=.041f,SINK=.0295f;
    /** How far a face's corners may lie apart along the way it looks (blocks): where two bones share a corner it lies between how deep the one has it and the other. */
    static final float FLAT=2e-4f;
    /**
     * A painted texel of the body at rest: its middle (units, the geo.json's frame), the way it faces (axis 0 x, 1 y, 2 z,
     * and its sign), its colour, the quad it is drawn by.
     */
    record Texel(float x,float y,float z,int axis,int sign,int rgb,int quad){}

    final String name;
    final GoldExperienceMesh m;
    final BufferedImage texture;
    final JsonObject geometry;
    final Map<String,JsonObject> bones=new HashMap<>();
    private List<Texel> texels;
    /** How many texels its quads draw, the clear ones with them. */
    private int drawn;

    SculptedBody(String name,GoldExperienceMesh mesh){
        this.name=name;m=mesh;
        geometry=json("geo/entity/"+name+".geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
        for(var b:geometry.getAsJsonArray("bones"))bones.put(b.getAsJsonObject().get("name").getAsString(),b.getAsJsonObject());
        try(var in=getClass().getResourceAsStream("/assets/celestialfall/textures/entity/"+name+".png")){assertNotNull(in,name);texture=ImageIO.read(in);}
        catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
    }
    static JsonObject json(String path){
        try(var in=SculptedBody.class.getResourceAsStream("/assets/celestialfall/"+path)){
            assertNotNull(in,path);return JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();
        }catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
    }
    /** Where its fists, shoulders and lowest point are in one of its stances. */
    JsonObject fists(String stance){return json("stands/"+name+"_fists.json").getAsJsonObject(stance);}
    JsonObject poses(){return json("stands/"+name+"_poses.json");}

    Matrix4f[] still(){var p=new Matrix4f[m.bones.length];for(int i=0;i<p.length;i++)p[i]=new Matrix4f();return p;}
    Matrix3f[] normals(){var p=new Matrix3f[m.bones.length];for(int i=0;i<p.length;i++)p[i]=new Matrix3f();return p;}
    boolean[] seen(){var s=new boolean[m.bones.length];java.util.Arrays.fill(s,true);return s;}
    /** A vertex at rest in the geo.json's frame (units; the right side at -x, the front towards -z). */
    float gx(int v){return -m.pos[v*3]*16;}
    float gy(int v){return m.pos[v*3+1]*16;}
    float gz(int v){return m.pos[v*3+2]*16;}
    float weight(int v,String bone){
        int b=m.bone(bone);float w=0;for(int k=0;k<4;k++)if(m.bone[v*4+k]==b)w+=m.weight[v*4+k];return w;
    }
    /** The bone that carries most of a quad. */
    String carrier(int q){
        int v=m.quad[q*4],b=-1;float top=0;for(int k=0;k<4;k++)if(m.bone[v*4+k]>=0&&m.weight[v*4+k]>top){top=m.weight[v*4+k];b=m.bone[v*4+k];}
        return m.bones[b];
    }
    /** The axis a quad is square to (0 x, 1 y, 2 z): the one its corners all lie at one place along. */
    int axis(int q){
        int found=-1;
        for(int i=0;i<3;i++){
            float lo=9,hi=-9;for(int c=0;c<4;c++){float p=m.pos[m.quad[q*4+c]*3+i];lo=Math.min(lo,p);hi=Math.max(hi,p);}
            if(hi-lo<FLAT){assertEquals(-1,found,"quad "+q+" has an area");found=i;}
        }
        assertTrue(found>=0,"quad "+q+" is square to the body's axes");
        return found;
    }
    /** Whether a level quad looks up: only what does is lit so. What looks down is lit as it looks, or as the step's face over it (undersidesAreNoDarkLines). */
    boolean up(int q){return m.normal[m.quad[q*4]*3+1]>.9f;}
    List<Texel> texels(){
        if(texels!=null)return texels;
        int tw=texture.getWidth(),th=texture.getHeight();var out=new ArrayList<Texel>();
        for(int q=0;q<m.quads();q++){
            float[] lo={9,9},hi={-9,-9};float[][] at=new float[4][];
            for(int c=0;c<4;c++){int v=m.quad[q*4+c];for(int i=0;i<2;i++){lo[i]=Math.min(lo[i],m.uv[v*2+i]);hi[i]=Math.max(hi[i],m.uv[v*2+i]);}}
            // its corners by where they lie on the picture: at (left, top), right of it, below it
            for(int c=0;c<4;c++){
                int v=m.quad[q*4+c];boolean right=m.uv[v*2]>(lo[0]+hi[0])/2,below=m.uv[v*2+1]>(lo[1]+hi[1])/2;
                at[(right?1:0)+(below?2:0)]=new float[]{gx(v),gy(v),gz(v)};
            }
            int axis=axis(q);float n=m.normal[m.quad[q*4]*3+axis];int sign=axis==1?(up(q)?1:-1):axis==0?(n>0?-1:1):(n>0?1:-1);
            for(int y=Math.round(lo[1]*th);y<Math.round(hi[1]*th);y++)for(int x=Math.round(lo[0]*tw);x<Math.round(hi[0]*tw);x++){
                drawn++;
                int argb=texture.getRGB(x,y);if(argb>>>24==0)continue;
                float s=((x+.5f)/tw-lo[0])/(hi[0]-lo[0]),t=((y+.5f)/th-lo[1])/(hi[1]-lo[1]);
                float[] p=new float[3];for(int i=0;i<3;i++)p[i]=at[0][i]+s*(at[1][i]-at[0][i])+t*(at[2][i]-at[0][i]);
                out.add(new Texel(p[0],p[1],p[2],axis,sign,argb&0xffffff,q));
            }
        }
        return texels=out;
    }
    /** What these bones carry as it is seen from straight ahead: the foremost texel in each block's place (across, up). */
    Map<Long,Texel> front(String... bones){
        var of=Set.of(bones);var map=new HashMap<Long,Texel>();
        for(var t:texels())if(t.axis==2&&t.sign<0&&of.contains(carrier(t.quad)))map.merge(cell(t.x,t.y),t,(a,c)->a.z<=c.z?a:c);
        return map;
    }
    static long cell(float x,float y){return cell((int)Math.floor(x*4),(int)Math.floor(y*4));}
    static long cell(int x,int y){return x*1000L+y;}
    static int sum(int c){return (c>>16&255)+(c>>8&255)+(c&255);}
    /** How far the body reaches out from its middle (axis 0) or out before it (axis 2) between two heights: what these bones carry most of. */
    float reach(float low,float high,int axis,String... bones){
        var of=Set.of(bones);float far=0;
        for(var t:texels())if(t.axis==axis&&t.y>low&&t.y<high&&of.contains(carrier(t.quad)))far=Math.max(far,axis==0?Math.abs(t.x):-t.z);
        return far;
    }

    /**
     * Every vertex is on the texture and its normal is one long; a texel is painted or clear, nothing between (the game's
     * cutout layer); most of what it draws is painted; light enough to draw.
     */
    void isPaintedAndLightToDraw(int vertices,int quads,int least){
        var d=geometry.getAsJsonObject("description");
        assertEquals(texture.getWidth(),d.get("texture_width").getAsInt());assertEquals(texture.getHeight(),d.get("texture_height").getAsInt());
        assertTrue(m.vertices()>15000,"vertices "+m.vertices());
        assertTrue(m.vertices()<vertices&&m.quads()<quads,"light to draw: "+m.vertices()+" vertices, "+m.quads()+" quads");
        for(int i:m.quad)assertTrue(i>=0&&i<m.vertices());
        for(float uv:m.uv)assertTrue(uv>=-1e-4f&&uv<=1+1e-4f,"a vertex off the texture: "+uv);
        for(int v=0;v<m.vertices();v++){float l=m.normal[v*3]*m.normal[v*3]+m.normal[v*3+1]*m.normal[v*3+1]+m.normal[v*3+2]*m.normal[v*3+2];assertEquals(1,l,1e-2,"normal "+v);}
        for(int y=0;y<texture.getHeight();y++)for(int x=0;x<texture.getWidth();x++){int a=texture.getRGB(x,y)>>>24;assertTrue(a==0||a==255,"a texel half clear at "+x+", "+y);}
        int painted=texels().size();
        assertTrue(painted>least,"painted texels: "+painted);
        assertTrue(painted>.5*drawn,"most of what is drawn is painted: "+painted+" of "+drawn);
    }
    /**
     * Each vertex goes with one to four of the skeleton's bones, as much with each as its weight, the weights making one;
     * every bone but the root (and those named here) carries some of the body.
     */
    void goesWithItsSkeleton(Set<String> bare){
        assertEquals(bones.size(),m.bones.length,"the body's bones are the skeleton's");
        for(String b:m.bones)assertTrue(bones.containsKey(b),b);
        for(var b:bones.values()){
            if(b.has("parent"))assertTrue(bones.containsKey(b.get("parent").getAsString()),b.get("name")+"'s parent");
            assertFalse(b.has("cubes"),"no boxes: the body is drawn as it is");assertFalse(b.has("rotation"),"no bone turned at rest");
        }
        int[] carried=new int[m.bones.length];
        for(int v=0;v<m.vertices();v++){
            float sum=0;int most=-1;float top=0;
            for(int k=0;k<4;k++){int b=m.bone[v*4+k];float w=m.weight[v*4+k];if(b<0){assertEquals(0,w,0);continue;}assertTrue(w>0&&b<m.bones.length);sum+=w;if(w>top){top=w;most=b;}}
            assertEquals(1,sum,1e-4,"vertex "+v+"'s weights");
            carried[most]++;
        }
        for(String b:m.bones)if(!b.equals("root")&&!bare.contains(b))assertTrue(carried[m.bone(b)]>3,b+" carries "+carried[m.bone(b)]);
        assertEquals(0,carried[m.bone("root")]);
        assertTrue(m.dual,"skinned with dual quaternions, as the other stands' bodies built from skins");
    }
    /**
     * Everything of it is blocks (user request: "마크 네모의 틀을 벗어나면 안돼"): at rest every face is square to the body's
     * axes, nothing rounded or slanted, on one grid a quarter of a unit across, and a texel is a block across. (but: quads
     * that lie on no grid, an eyelid's.)
     */
    void isBlocksOnOneGrid(IntPredicate but){
        for(int q=0;q<m.quads();q++){
            int axis=axis(q);if(but.test(q))continue;
            float[] size=new float[3];float ulo=1e9f,uhi=-1e9f,vlo=1e9f,vhi=-1e9f;
            for(int i=0;i<3;i++){
                float lo=99,hi=-99;
                for(int c=0;c<4;c++){
                    float p=m.pos[m.quad[q*4+c]*3+i]*16;lo=Math.min(lo,p);hi=Math.max(hi,p);
                    assertEquals(Math.round(p*4)/4f,p,i!=axis?LAP:axis==1?1e-3f:SINK,"quad "+q+" off the grid");
                }
                size[i]=hi-lo;
            }
            for(int c=0;c<4;c++){int v=m.quad[q*4+c];ulo=Math.min(ulo,m.uv[v*2]*texture.getWidth());uhi=Math.max(uhi,m.uv[v*2]*texture.getWidth());vlo=Math.min(vlo,m.uv[v*2+1]*texture.getHeight());vhi=Math.max(vhi,m.uv[v*2+1]*texture.getHeight());}
            float across=axis==0?size[2]:size[0],along=axis==1?size[2]:size[1];
            assertEquals(across*4,uhi-ulo,.01f,"quad "+q+": a texel a block across");assertEquals(along*4,vhi-vlo,.01f,"quad "+q+": and a block along");
        }
    }
    /** Every quad's corners go round it the way that turns it outwards, as its normal says it looks: only outer sides are drawn (its render layers cull, as a block's do). */
    void facesTurnOutwards(){
        for(int q=0;q<m.quads();q++){
            int axis=axis(q),a=m.quad[q*4],b=m.quad[q*4+1],c=m.quad[q*4+2],i=(axis+1)%3,j=(axis+2)%3;
            float across=(m.pos[b*3+i]-m.pos[a*3+i])*(m.pos[c*3+j]-m.pos[a*3+j])-(m.pos[b*3+j]-m.pos[a*3+j])*(m.pos[c*3+i]-m.pos[a*3+i]);
            float n=m.normal[a*3+axis];boolean outwards=axis==1?up(q):n>0;
            assertEquals(outwards,across>0,"quad "+q+" turned in on itself");
        }
    }
    /**
     * No dark lines across it where it leans and its user sees it from behind, as in a rush (2.229.0, tools/stand/sculpt.py's
     * undersides): the underside of a round form's shallow step has the colour and the light of the upright face over its
     * edge. (least: how many such steps' texels there are at the least)
     */
    void undersidesAreNoDarkLines(int least){
        var upright=new HashMap<String,Integer>();
        for(var t:texels())if(t.axis!=1)upright.put(t.axis+" "+t.sign+" "+cell(t.x,t.y)+" "+Math.round(t.z*8),t.rgb);
        int steps=0,same=0;
        for(var t:texels()){
            if(t.axis!=1||t.sign>0)continue;
            int v=m.quad[t.quad*4];float nx=-m.normal[v*3],ny=m.normal[v*3+1],nz=m.normal[v*3+2];
            if(ny<-.5f)continue;            // lit as it looks: down
            // lit as the upright face over its edge: that one is a block or two on, the way it is lit as, just over it
            int axis=Math.abs(nx)>.5f?0:2,sign=(axis==0?nx:nz)>0?1:-1;boolean as=false;
            for(int k=0;k<2&&!as;k++){
                float to=sign*(.125f+.25f*k),x=t.x+(axis==0?to:0),z=t.z+(axis==2?to:0);
                // (an upright face lies a hair inside its blocks' edge: looked for on either side of it)
                for(float in:new float[]{.02f,-.02f}){
                    Integer c=upright.get(axis+" "+sign+" "+cell(axis==0?x-sign*in:x,t.y+.125f)+" "+Math.round((axis==2?z:t.z)*8));
                    if(c!=null&&c==t.rgb){as=true;break;}
                }
            }
            steps++;if(as)same++;
        }
        assertTrue(steps>least,steps+" texels of steps' undersides");
        // (a few go on a block under what rises beside them, where nobody sees them)
        assertTrue(same>.97f*steps,same+" of "+steps+" in the colour of the face over their edge");
    }
    /**
     * No dot shows through it where something rises from it, a muscle out of a muscle or an arm out of its shoulder pad
     * (2.229.0, tools/stand/sculpt.py's UNDER): what rises lies a hair inside its blocks (SINK), and the surface at its foot
     * goes on under it past that. (corners: how many texels lie at such a foot at the least; apart: how many may stop short
     * at the most, where two limbs that move apart touch at rest)
     */
    void nothingShowsAtTheFootOfWhatRises(int corners,int apart){
        var at=new HashMap<String,Integer>();
        for(var t:texels()){int[] c=place(t);at.put(t.axis+" "+t.sign+" "+c[0]+" "+c[1]+" "+c[2],t.quad);}
        int feet=0,shorts=0;var where=new java.util.TreeMap<String,Integer>();
        for(var t:texels())for(int r=0;r<3;r++)if(r!=t.axis)for(int looks=-1;looks<2;looks+=2){
            // what rises at that end of its block and looks over it: a block of it stands on the surface there
            int[] c=place(t),up=c.clone();int line=looks>0?c[r]:c[r]+1;up[r]=line;up[t.axis]=t.sign>0?c[t.axis]:c[t.axis]-1;
            Integer riser=at.get(r+" "+looks+" "+up[0]+" "+up[1]+" "+up[2]);if(riser==null)continue;
            feet++;
            float lo=99,hi=-99,face=0;
            for(int k=0;k<4;k++){float x=g(m.quad[t.quad*4+k],r);lo=Math.min(lo,x);hi=Math.max(hi,x);face+=g(m.quad[riser*4+k],r)/4;}
            float on=looks>0?line/4f-lo:hi-line/4f,inside=(line/4f-face)*looks;
            if(on>=inside-1e-4f)continue;
            c[r]-=looks;if(at.containsKey(t.axis+" "+t.sign+" "+c[0]+" "+c[1]+" "+c[2]))continue;        // (it goes on as another rectangle)
            shorts++;where.merge(carrier(t.quad)+" under "+carrier(riser),1,Integer::sum);
        }
        assertTrue(feet>corners,feet+" texels at a foot");
        assertTrue(shorts<apart,shorts+" of "+feet+" stop short: "+where);
    }
    /**
     * No edge of it carries the colour of what only lies beside it at rest and moves on its own, a hose's behind its
     * shoulder pad: once they had moved apart that hair's breadth showed as a line of dots (2.229.0). (most: how many texels
     * past an edge may, where the two are as good as one: a lock of hair on its head) Nor does it go on past an edge that is
     * clear there itself (2.230.0): what lies beyond is another form's, and stood in the air as a hairline (behind Stone
     * Free's head, beside Gold Experience's legs and King Crimson's brow). And where nothing of it goes on past an edge, nor
     * rises over it, that hair's breadth is of the edge's own colour (2.230.0): the cell's beside it, a stud's or a dark
     * outline's, showed as a short line along the edge (under Stone Free's studs, across the outlines on Crazy Diamond's
     * thighs).
     */
    void noEdgeCarriesAnotherLimbsColour(int most){
        var at=new HashMap<String,Texel>();
        for(var t:texels()){int[] c=place(t);at.put(t.axis+" "+t.sign+" "+c[0]+" "+c[1]+" "+c[2],t);}
        int tw=texture.getWidth(),th=texture.getHeight(),edges=0,bad=0,air=0,lines=0;var where=new java.util.TreeMap<String,Integer>();
        var first=new HashMap<Integer,Texel>();for(var t:texels())first.putIfAbsent(t.quad,t);
        for(int q=0;q<m.quads();q++){
            var any=first.get(q);if(any==null)continue;
            float[] lo={9,9},hi={-9,-9};float[][] corner=new float[4][];
            for(int c=0;c<4;c++){int v=m.quad[q*4+c];for(int i=0;i<2;i++){lo[i]=Math.min(lo[i],m.uv[v*2+i]);hi[i]=Math.max(hi[i],m.uv[v*2+i]);}}
            for(int c=0;c<4;c++){int v=m.quad[q*4+c];corner[(m.uv[v*2]>(lo[0]+hi[0])/2?1:0)+(m.uv[v*2+1]>(lo[1]+hi[1])/2?2:0)]=new float[]{gx(v),gy(v),gz(v)};}
            int x0=Math.round(lo[0]*tw),x1=Math.round(hi[0]*tw),y0=Math.round(lo[1]*th),y1=Math.round(hi[1]*th);
            // (the sides it reaches past: where it is cut into strips the next strip's are its neighbour's own)
            // (a hair, or farther under a block that rises beside it)
            float[] past={x0-lo[0]*tw,hi[0]*tw-x1,y0-lo[1]*th,hi[1]*th-y1};
            for(int y=y0-1;y<=y1;y++)for(int x=x0-1;x<=x1;x++){
                boolean side=x<x0||x>=x1,end=y<y0||y>=y1;if(side==end||x<0||y<0||x>=tw||y>=th)continue;      // (the texels round it, without the corners)
                int c=texture.getRGB(x,y);if(c>>>24==0)continue;edges++;
                int in=texture.getRGB(Math.max(x0,Math.min(x1-1,x)),Math.max(y0,Math.min(y1-1,y)));if(in==c)continue;
                float reach=past[side?x<x0?0:1:y<y0?2:3];if(in>>>24==0&&reach>1e-3f)air++;
                float s=((x+.5f)/tw-lo[0])/(hi[0]-lo[0]),u=((y+.5f)/th-lo[1])/(hi[1]-lo[1]);float[] w=new float[3];
                for(int i=0;i<3;i++)w[i]=corner[0][i]+s*(corner[1][i]-corner[0][i])+u*(corner[2][i]-corner[0][i]);
                int[] b=place(new Texel(w[0],w[1],w[2],any.axis,any.sign,0,q));
                var there=at.get(any.axis+" "+any.sign+" "+b[0]+" "+b[1]+" "+b[2]);
                if(there==null&&in>>>24!=0&&reach>1e-3f&&reach<.08f)lines++;
                if(there==null||there.rgb!=(c&0xffffff))continue;
                var mine=new java.util.HashSet<>(bonesOf(q));mine.retainAll(bonesOf(there.quad));if(!mine.isEmpty())continue;
                bad++;where.merge(carrier(q)+" with "+carrier(there.quad)+"'s",1,Integer::sum);
            }
        }
        assertTrue(edges>10000,"texels past its edges: "+edges);
        assertTrue(bad<=most,bad+" of "+edges+" texels past an edge have another limb's colour: "+where);
        assertEquals(0,air,"texels painted past an edge that is clear there: hairlines in the air");
        assertEquals(0,lines,"texels past an edge where nothing goes on, not of the edge's own colour: short lines along it");
    }
    /** The bones a quad goes with by a quarter at the least (its first corner). */
    private Set<String> bonesOf(int q){
        int v=m.quad[q*4];var out=new java.util.HashSet<String>();
        for(int k=0;k<4;k++)if(m.bone[v*4+k]>=0&&m.weight[v*4+k]>.25f)out.add(m.bones[m.bone[v*4+k]]);
        return out;
    }
    private float g(int v,int axis){return axis==0?gx(v):axis==1?gy(v):gz(v);}
    /** Where a texel is, in blocks: the plane it lies in along its axis, the block along the others. */
    private static int[] place(Texel t){
        float[] p={t.x,t.y,t.z};int[] c=new int[3];for(int i=0;i<3;i++)c[i]=i==t.axis?Math.round(p[i]*4):(int)Math.floor(p[i]*4);return c;
    }
    /**
     * What shines of it in the dark is its eyes alone (GoldExperienceMesh.quadShines), and no line of its skin shines round
     * them: what of a shining face reaches past the eye's own cells is clear there, or of its eye's colours. (own: whether a
     * colour is an eye's)
     */
    void onlyItsEyesShine(IntPredicate own){
        int tw=texture.getWidth(),th=texture.getHeight(),shining=0;
        for(int q=0;q<m.quads();q++){
            assertEquals(carrier(q).equals("eyes"),m.quadShines[q],"quad "+q);if(!m.quadShines[q])continue;
            shining++;float[] lo={9,9},hi={-9,-9};
            for(int c=0;c<4;c++)for(int i=0;i<2;i++){float u=m.uv[m.quad[q*4+c]*2+i];lo[i]=Math.min(lo[i],u);hi[i]=Math.max(hi[i],u);}
            for(int y=(int)Math.floor(lo[1]*th+1e-3);y<hi[1]*th-1e-3;y++)for(int x=(int)Math.floor(lo[0]*tw+1e-3);x<hi[0]*tw-1e-3;x++){
                int c=texture.getRGB(x,y);assertTrue(c>>>24==0||own.test(c&0xffffff),"its skin shines round its eyes: "+Integer.toHexString(c));
            }
        }
        assertTrue(shining>0,"its eyes");
    }
    /** Its left is its right's mirror, block for block and texel for texel (but: the quads that are not of its two halves; least: how many are at the least). */
    void leftIsRightsMirror(int least,IntPredicate but){
        var count=new HashMap<String,Integer>();int halves=0;
        for(int q=0;q<m.quads();q++){
            if(but.test(q))continue;
            halves++;
            for(int c=0;c<4;c++){
                int v=m.quad[q*4+c];
                count.merge(Math.round(gx(v)*1000)+" "+Math.round(gy(v)*1000)+" "+Math.round(gz(v)*1000)+" "+Math.round(m.uv[v*2]*1e5f)+" "+Math.round(m.uv[v*2+1]*1e5f),1,Integer::sum);
            }
        }
        assertTrue(halves>=least,"quads of its two halves: "+halves+" of "+m.quads());
        for(var e:count.entrySet()){
            int cut=e.getKey().indexOf(' ');String mirror=-Integer.parseInt(e.getKey().substring(0,cut))+e.getKey().substring(cut);
            assertEquals(e.getValue(),count.get(mirror),"the mirror of "+e.getKey());
        }
    }
    /**
     * What is sculpted whole and not as one half and its mirror (Gold Experience's head since 2.231.0) is alike on both its
     * sides all the same, block for block and texel for texel, but for what is meant not to be (which: its quads; but: the
     * texels that are not alike; least: how many are at the least).
     */
    void bothSidesAreAlike(IntPredicate which,java.util.function.Predicate<Texel> but,int least){
        var at=new HashMap<String,Texel>();
        for(var t:texels())if(which.test(t.quad)){int[] c=place(t);at.put(t.axis+" "+t.sign+" "+c[0]+" "+c[1]+" "+c[2],t);}
        int alike=0;
        for(var t:texels()){
            if(!which.test(t.quad)||but.test(t))continue;
            int[] c=place(t);var other=at.get(t.axis+" "+(t.axis==0?-t.sign:t.sign)+" "+(t.axis==0?-c[0]:-1-c[0])+" "+c[1]+" "+c[2]);
            String where="the other side of "+t.x+", "+t.y+", "+t.z;
            assertNotNull(other,where);assertEquals(Integer.toHexString(t.rgb),Integer.toHexString(other.rgb),where);alike++;
        }
        assertTrue(alike>=least,alike+" texels alike");
    }
    /**
     * The light on it is painted, in a few flat tones, not baked into its vertices; and the game lights its upright faces
     * alike whichever way they look (its two lamps, DiffuseLighting's for a level, the shader's sum of them): a round form made
     * of steps is not striped. (2.229.0) They are however a limb is turned, an arm raised over its head too, and what looks
     * down is in shade, not black.
     */
    void lightIsPaintedAndStepsAreNotStriped(int most){
        for(float k:m.shade)assertEquals(1,k,0,"no light baked in");
        var colours=new java.util.HashSet<Integer>();for(var t:texels())colours.add(t.rgb);
        assertTrue(colours.size()>=35&&colours.size()<=most,"a short palette: "+colours.size());
        assertTrue(m.painted,"lit as a body whose light is painted");
        var a=new Vector3f(.2f,1,-.7f).normalize();var b=new Vector3f(-.2f,1,.7f).normalize();
        var poses=still();var normals=normals();var seen=seen();var up=new Vector3f(0,1,0);
        for(int raised=0;raised<4;raised++)for(int turn=0;turn<8;turn++){
            for(int i=0;i<poses.length;i++){poses[i].rotationY((float)(turn*Math.PI/4)).rotateX((float)(raised*Math.PI/2));poses[i].get3x3(normals[i]);}
            m.skin(poses,normals,seen,false,up);
            for(int v=0;v<m.vertices();v++){
                var n=m.lit(v);float light=Math.min(1,.4f+.6f*(Math.max(0,n.dot(a))+Math.max(0,n.dot(b))));String what="vertex "+v+" raised "+raised*90+", turned "+turn*45;
                float down=normals[0].transform(new Vector3f(m.normal[v*3],m.normal[v*3+1],m.normal[v*3+2])).y;
                if(down>-.5f)assertEquals(1,light,1e-3,what+": as bright as it gets");
                else assertTrue(light>.74f&&light<.84f,what+": in shade, not black: "+light);
            }
        }
        // its arms alone (a rush's afterimages) are lit as they are with the rest of it
        var all=new Vector3f[m.vertices()];for(int v=0;v<all.length;v++)all[v]=m.lit(v);
        for(int i=0;i<poses.length;i++)normals[i].identity();
        m.skin(poses,normals,seen,false,up);
        for(int i=0;i<poses.length;i++)poses[i].get3x3(normals[i]);
        m.skin(poses,normals,seen,true,up);
        int arms=0;
        for(int q=0;q<m.quads();q++)if(m.quadPart[q]==GoldExperienceMesh.LEFT_ARM||m.quadPart[q]==GoldExperienceMesh.RIGHT_ARM)for(int c=0;c<4;c++){
            int v=m.quad[q*4+c];assertTrue(all[v].distance(m.lit(v))<1e-5f,"vertex "+v+" of its arms: "+all[v]+", alone "+m.lit(v));arms++;
        }
        assertTrue(arms>1000,arms+" corners of its arms");
    }
    /** Skinned by bones that stand still it is where it is at rest; a bone moved takes what it carries with it, as much as its weight. */
    void goesWhereItsBonesTakeIt(){
        var poses=still();var normals=normals();var seen=seen();
        m.skin(poses,normals,seen);
        for(int v=0;v<m.vertices();v++){assertEquals(m.pos[v*3],m.x(v),1e-5);assertEquals(m.pos[v*3+1],m.y(v),1e-5);assertEquals(m.pos[v*3+2],m.z(v),1e-5);}
        int head=m.bone("head");poses[head].translate(0,1,0);
        m.skin(poses,normals,seen);
        for(int v=0;v<m.vertices();v++)assertEquals(m.pos[v*3+1]+weight(v,"head"),m.y(v),1e-4,"vertex "+v);
    }
    /**
     * No fingers and no shoes (user request: "마크 스킨으로 신발 손가락 넣으니까 존나 짜치는데 빼는 대신에 자연스럽게
     * 마감해줘"): an arm and a leg each end in one plain block about as broad as the limb, as a skin's do. Seen from ahead and
     * from its side the block is whole at every height, with no gap in it and no step from height to height, its end is flat,
     * and a leg's reaches no further ahead than behind (no toe).
     * @param middle how far out the limb's middle is; end where it ends, high where the plain block does (units)
     * @param broad,deep the block's size across and from front to back (blocks); corners how many blocks its end lacks at its corners
     */
    void endsInAPlainBlock(boolean leg,float middle,float end,float high,int broad,int deep,int corners){
        for(int side=-1;side<=1;side+=2){
            String which=(side<0?"right ":"left ")+(leg?"leg":"arm");
            var ahead=new TreeMap<Integer,TreeSet<Integer>>();var aside=new TreeMap<Integer,TreeSet<Integer>>();
            int flat=0;float front=0,back=0;
            for(var t:texels()){
                if(t.y>high||Math.abs(t.x-side*middle)>2.4f||!carrier(t.quad).equals((side<0?"right":"left")+(leg?"_shin":"_hand")))continue;
                assertTrue(t.y>end-1e-3,which+" goes on under its end: "+t.y);
                front=Math.min(front,t.z);back=Math.max(back,t.z);
                if(t.axis==1){if(t.y<end+.01f)flat++;continue;}
                int row=(int)Math.floor(t.y*4);
                if(t.axis==2)ahead.computeIfAbsent(row,k->new TreeSet<>()).add((int)Math.floor(t.x*4));
                else aside.computeIfAbsent(row,k->new TreeSet<>()).add((int)Math.floor(t.z*4));
            }
            assertEquals(Math.round((high-end)*4),ahead.size(),which+"'s end from its foot up");
            for(var view:List.of(ahead,aside))for(var row:view.entrySet()){
                var across=row.getValue();int wide=across.last()-across.first()+1,least=view==ahead?broad:deep;
                assertEquals(wide,across.size(),which+" has no gap at "+row.getKey()/4f+" units up: "+across);
                assertTrue(wide>=least&&wide<=least+2,which+" is as broad as the limb at "+row.getKey()/4f+" units up: "+wide+" blocks");
            }
            assertEquals(broad*deep-corners,flat,which+"'s end is one flat face, its corners off");
            float reach=Math.max(2.01f,(deep+2)/8f+.01f);
            assertTrue(front>-reach&&back<reach,which+"'s end goes from "+front+" to "+back+": nothing sticks out of it");
        }
    }
    /** Its hands are its arms' (a rush's afterimage of an arm draws them), and coming out of its user it holds its two fists before it, side by side, not in each other (least: how near the middles of their ends may come, by the way they are turned). */
    void handsAreItsArmsAndItsFistsMeetBeforeIt(double least,double most){
        for(String side:new String[]{"right","left"})for(String b:new String[]{"_arm","_forearm","_hand"})
            assertEquals(side.equals("left")?GoldExperienceMesh.LEFT_ARM:GoldExperienceMesh.RIGHT_ARM,GoldExperienceMesh.arm(side+b),side+b);
        var summon=fists("summon");double apart=0;
        for(int i=0;i<3;i++)apart+=Math.pow(summon.getAsJsonArray("left").get(i).getAsDouble()-summon.getAsJsonArray("right").get(i).getAsDouble(),2);
        apart=Math.sqrt(apart);
        assertTrue(apart>least&&apart<most,"its fists "+apart+" units apart");
        for(String side:new String[]{"right","left"})assertTrue(summon.getAsJsonArray(side).get(2).getAsDouble()<-6,side+" fist before its belly");
    }

    /** What a drawing of the body sends: the light on each of its vertices, in order. */
    static final class Drawn implements VertexConsumer {
        final List<Integer> lights=new ArrayList<>();
        int vertices(){return lights.size();}
        @Override public VertexConsumer vertex(double x,double y,double z){return this;}
        @Override public VertexConsumer color(int r,int g,int b,int a){return this;}
        @Override public VertexConsumer texture(float u,float v){return this;}
        @Override public VertexConsumer overlay(int u,int v){return this;}
        @Override public VertexConsumer light(int u,int v){return this;}
        @Override public VertexConsumer normal(float x,float y,float z){return this;}
        @Override public void next(){}
        @Override public void fixedColor(int r,int g,int b,int a){}
        @Override public void unfixColor(){}
        @Override public void vertex(float x,float y,float z,float r,float g,float b,float a,float u,float v,int overlay,int light,float nx,float ny,float nz){lights.add(light);}
    }
}
