package dev.sangwoo.celestialfall.client.stand;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;

/**
 * The pale red a body turns while it foresees, King Crimson's T (2.243.1, the user: "근데 반격기인지 상대입장에서는 잘 안
 * 보인다 몸이 순간적으로 연한붉은색으로 변하게 바꾸자"): its user's and King Crimson's own, all of it, so that whoever faces
 * them sees at once that they are not to be struck now ({@link CrimsonCounter#flush} has when).
 * <p>
 * It is put on them as the game puts the red of being hurt on a body: through its overlay texture, whose colour is mixed
 * into the body's own, so that what they wear still shows in it. The game reads two of that texture's sixteen rows
 * (OverlayTexture.getV: hurt or not); {@link #ROWS} of the rest are painted with this red ({@link #paint}), from its shade
 * to its light: each face of a block has one of them, by how it is turned to the light above and to whoever looks. What
 * shines of itself (King Crimson's eyes) and the Epitaph on the brow ({@link #AS_IT_IS}) keep their own colours. What they
 * wear is as red as they are ({@link #worn}); what they hold is not their body, and is not.
 */
final class CrimsonFlush implements VertexConsumerProvider {
    /** The rows it has, its shade first. */
    static final int[] ROWS={0,1,2,4,5,6,7,8};
    /** The overlay of what is to stay as it is on a body so flushed: a row neither it nor the game has, whose first column leaves a colour alone. */
    static final int AS_IT_IS=OverlayTexture.packUv(0,9);
    /** Its red: in its shade, turned to whoever looks, in the light. */
    static final float[][] TONES={{.78f,.12f,.17f},{1,.28f,.31f},{1,.50f,.50f}};
    /** How much of a body's own colour gives way to it at its strongest: held ({@link CrimsonCounter#FLUSHED}), what they wear shows through it. */
    static final float MOST=.84f;
    /** What it goes half the way to at its strongest: it flares, paler, as it comes and as a blow is caught. */
    static final float[] PALEST={1,.72f,.70f};
    /**
     * On King Crimson less of it is over its own colours, held and at its strongest, and what is light in those is reddened
     * instead while it is held (their green and blue are left with so much): the lines that make its glare stay dark, its
     * brows, its teeth, the sockets of its eyes.
     */
    static final float STANDS=.42f,STANDS_MOST=.6f,REDDENS=.64f;

    private final VertexConsumerProvider own;private final int column;private final float reddens,upY,upZ;
    /** {@code strength} 0 to 1; {@code stand}: on King Crimson; {@code pitch}: how far down whoever looks at it looks (degrees). */
    CrimsonFlush(VertexConsumerProvider own,float strength,boolean stand,float pitch){
        this.own=own;column=column(strength,stand);reddens=stand?reddens(strength):1;double p=Math.toRadians(pitch);upY=(float)Math.cos(p);upZ=(float)Math.sin(p);
    }
    @Override public VertexConsumer getBuffer(RenderLayer layer){return red(own.getBuffer(worn(layer)));}
    /** What puts it on the corners it is given, and gives them on. */
    VertexConsumer red(VertexConsumer to){return new Corners(to,column,reddens,upY,upZ);}

    /** The layers given for others so far ({@link #worn}). */
    private static final Map<RenderLayer,RenderLayer> WORN=new ConcurrentHashMap<>();
    /** An armour's layer, by what it says of itself; its picture. */
    private static final Pattern ARMOURS=Pattern.compile("^RenderType\\[armor_cutout_no_cull:.*?Optional\\[([^\\]]+)]\\(blur=");
    /**
     * The layer it is drawn by. The game draws what is worn (armour, its trims, wings) by a layer whose shader knows no
     * overlay: a body in iron would only have shone white. The game has another like it in all else that knows it.
     */
    static RenderLayer worn(RenderLayer layer){
        return WORN.computeIfAbsent(layer,l->{var of=picture(l.toString());return of==null?l:RenderLayer.getEntityCutoutNoCullZOffset(of);});
    }
    /** The picture on an armour's layer, by what the layer says of itself (null: it is no armour's). */
    static Identifier picture(String layer){var m=ARMOURS.matcher(layer);return m.find()?Identifier.tryParse(m.group(1)):null;}

    /** The column of the overlay's for so much of it (0 to 1). */
    static int column(float strength,boolean stand){
        float s=Math.max(0,Math.min(1,strength)),held=CrimsonCounter.FLUSHED;
        if(stand)s=(s<=held?s/held*STANDS:STANDS+(s-held)/(1-held)*(STANDS_MOST-STANDS))/MOST;
        return Math.round(s*15);
    }
    /** How much of the green and blue of King Crimson's own colours is left with so much of it (all as it flares: it is paler then). */
    static float reddens(float strength){
        float s=Math.max(0,Math.min(1,strength)),held=CrimsonCounter.FLUSHED;return 1-(1-REDDENS)*(s<=held?s/held:(1-s)/(1-held));
    }
    /** Its colour in the {@code i}th of its rows. */
    static float[] tone(int i){
        float v=i/(float)(ROWS.length-1)*2;int a=v<1?0:1;float k=v-a;var from=TONES[a];var to=TONES[a+1];
        return new float[]{from[0]+(to[0]-from[0])*k,from[1]+(to[1]-from[1])*k,from[2]+(to[2]-from[2])*k};
    }
    /** What the overlay texture has at a column of the {@code i}th of its rows (alpha, blue, green, red; the alpha is how much of a body's own colour is left). */
    static int texel(int i,int column){
        var c=tone(i);float held=column(CrimsonCounter.FLUSHED,false),pale=.5f*Math.max(0,(column-held)/(15-held));
        int out=Math.round(255*(1-MOST*column/15f))<<24;for(int k=0;k<3;k++)out|=Math.round(255*(c[k]+(PALEST[k]-c[k])*pale))<<8*k;
        return out;
    }
    /** (OverlayTextureMixin) Paints its rows into the game's overlay texture. */
    static void paint(NativeImage image){for(int i=0;i<ROWS.length;i++)for(int u=0;u<16;u++)image.setColor(u,ROWS[i],texel(i,u));}
    /** Which of its rows a face has whose way out is (y, z) as whoever looks sees it (y up on their screen, z towards them), the world's up being (upY, upZ) there. */
    static int row(float y,float z,float upY,float upZ){
        float lit=.38f+.56f*(y*upY+z*upZ)+.26f*Math.max(0,z);
        return ROWS[Math.max(0,Math.min(ROWS.length-1,Math.round(lit*(ROWS.length-1))))];
    }
    /** The light it is drawn in, {@code own} being what it would be: it shines a little of itself (never as wholly as what does so in full: {@link Corners} knows that by it). */
    static int light(float strength,int own){
        int block=LightmapTextureManager.getBlockLightCoordinates(own),sky=LightmapTextureManager.getSkyLightCoordinates(own);
        return LightmapTextureManager.pack(Math.min(14,Math.max(block,Math.round(14*Math.min(1,strength)))),sky);
    }

    /** Corners with it on them in place of the game's own overlay. */
    private static final class Corners implements VertexConsumer {
        private final VertexConsumer to;private final int column;private final float reddens,upY,upZ;
        Corners(VertexConsumer to,int column,float reddens,float upY,float upZ){this.to=to;this.column=column;this.reddens=reddens;this.upY=upY;this.upZ=upZ;}
        /** Whether this is an overlay of the game's own (a row of its two). */
        private static boolean its(int v){return v==OverlayTexture.getV(true)||v==OverlayTexture.getV(false);}
        @Override public VertexConsumer vertex(double x,double y,double z){to.vertex(x,y,z);return this;}
        @Override public VertexConsumer color(int r,int g,int b,int a){to.color(r,g,b,a);return this;}
        @Override public VertexConsumer texture(float u,float v){to.texture(u,v);return this;}
        // (which way it faces is told last here: as turned to whoever looks)
        @Override public VertexConsumer overlay(int u,int v){if(its(v))to.overlay(column,row(0,1,upY,upZ));else to.overlay(u,v);return this;}
        @Override public VertexConsumer light(int u,int v){to.light(u,v);return this;}
        @Override public VertexConsumer normal(float x,float y,float z){to.normal(x,y,z);return this;}
        @Override public void next(){to.next();}
        @Override public void fixedColor(int r,int g,int b,int a){to.fixedColor(r,g,b,a);}
        @Override public void unfixColor(){to.unfixColor();}
        @Override public void vertex(float x,float y,float z,float r,float g,float b,float a,float u,float v,int overlay,int light,float nx,float ny,float nz){
            if(light!=LightmapTextureManager.MAX_LIGHT_COORDINATE&&its(overlay>>16&0xffff)){overlay=OverlayTexture.packUv(column,row(ny,nz,upY,upZ));g*=reddens;b*=reddens;}
            to.vertex(x,y,z,r,g,b,a,u,v,overlay,light,nx,ny,nz);
        }
    }
}
