package dev.sangwoo.celestialfall.client.vfx;

import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The textured effects' pieces (2.167.0): the atlas's table lists every shape and palette FxTex knows, in its order;
 * every shape lies whole inside the atlas, apart from the others, with an empty band round it (nothing bleeds into a
 * neighbour as it is drawn smaller); every shape has light in it and its wearing order where its light is; the bursts,
 * the smears and the puffs carry their ink; the ramp has a row for every palette, dark at its low end and the hot
 * palettes white at their top; the noise tiles. The textures are made by tools/fx/make_fx_textures.py.
 */
class FxTexTest {
    static final Path ROOT=Path.of("src/main/resources/assets/celestialfall");
    static BufferedImage image(String name)throws Exception{return ImageIO.read(ROOT.resolve("textures/effect/"+name+".png").toFile());}

    @Test void theTableListsEveryShapeAndPaletteInOrder(){
        assertTrue(FxTex.table(),"the table matches the shapes and palettes FxTex knows");
        for(var s:FxTex.Shape.values())assertTrue(s.known(),s+" in the table");
    }
    @Test void everyShapeLiesWholeInTheAtlasApartFromTheOthers()throws Exception{
        var atlas=image("fx_atlas");
        JsonObjectReader table=JsonObjectReader.read();
        assertEquals(table.size,atlas.getWidth());assertEquals(table.size,atlas.getHeight());
        int n=FxTex.Shape.values().length;int[][] r=new int[n][];
        for(int i=0;i<n;i++){
            var s=FxTex.Shape.values()[i];r[i]=table.rect(s.key());
            assertTrue(r[i][0]>=0&&r[i][1]>=0&&r[i][0]+r[i][2]<=table.size&&r[i][1]+r[i][3]<=table.size,s+" inside the atlas");
            assertEquals(r[i][3]/(float)r[i][2],s.aspect(),1e-6,s+"'s proportions");
        }
        for(int i=0;i<n;i++)for(int j=i+1;j<n;j++){
            boolean apart=r[i][0]+r[i][2]<=r[j][0]||r[j][0]+r[j][2]<=r[i][0]||r[i][1]+r[i][3]<=r[j][1]||r[j][1]+r[j][3]<=r[i][1];
            assertTrue(apart,FxTex.Shape.values()[i]+" and "+FxTex.Shape.values()[j]+" do not overlap");
        }
        // an empty band four pixels wide round every shape, in all of its channels
        for(int i=0;i<n;i++){
            int x0=r[i][0],y0=r[i][1],w=r[i][2],h=r[i][3];
            for(int x=x0;x<x0+w;x++)for(int y=y0;y<y0+h;y++){
                boolean band=x<x0+4||x>=x0+w-4||y<y0+4||y>=y0+h-4;if(!band)continue;
                assertEquals(0,atlas.getRGB(x,y)&0xffffff,FxTex.Shape.values()[i]+": empty at its edge ("+x+","+y+")");
            }
        }
    }
    @Test void everyShapeHasItsLightItsWearAndWhereItNeedsItsInk()throws Exception{
        var atlas=image("fx_atlas");JsonObjectReader table=JsonObjectReader.read();
        for(var s:FxTex.Shape.values()){
            int[] r=table.rect(s.key());long lit=0,ordered=0,inked=0,hot=0;
            for(int x=r[0];x<r[0]+r[2];x++)for(int y=r[1];y<r[1]+r[3];y++){
                int c=atlas.getRGB(x,y),R=c>>16&255,G=c>>8&255,B=c&255;
                if(R>12){lit++;if(G>0)ordered++;}
                if(B>128)inked++;
                if(R>200)hot++;
            }
            assertTrue(lit>r[2]*r[3]/200,s+" has light in it");
            assertTrue(ordered>lit*.97,s+": where it has light it has the order it wears away in ("+ordered+" of "+lit+")");
            String k=s.key();
            if(k.startsWith("burst")||k.startsWith("smear")||k.startsWith("puff"))assertTrue(inked>lit*.9,s+" has its ink round it");
            if(k.startsWith("glow")||k.startsWith("flare")||k.startsWith("burst")||k.startsWith("bolt")||k.equals("spark"))assertTrue(hot>0,s+" has a hot heart");
        }
    }
    @Test void theRampHasARowForEveryPaletteDarkBelowAndTheHotOnesWhiteAtTheTop()throws Exception{
        var ramp=image("fx_ramp");
        assertEquals(256,ramp.getWidth());
        assertTrue(FxTex.Palette.values().length*4<=ramp.getHeight(),"a row for every palette");
        for(var p:FxTex.Palette.values()){
            int y=p.ordinal()*4+2;
            int low=ramp.getRGB(0,y),high=ramp.getRGB(255,y);
            assertTrue(luma(low)<80,p+" is dark at its low end");
            if(p!=FxTex.Palette.INK&&p!=FxTex.Palette.DUST&&p!=FxTex.Palette.MIST)assertTrue(luma(high)>235,p+" is white at its top");
            if(p==FxTex.Palette.MIST)assertTrue(luma(high)>235&&luma(ramp.getRGB(150,y))>150,"mist is pale (dust is light, not stone)");
            // every row of a palette's four is the same (sampled between two of them, both are its own)
            for(int k=0;k<4;k++)for(int x=0;x<256;x+=17)assertEquals(ramp.getRGB(x,y),ramp.getRGB(x,p.ordinal()*4+k),p+" row "+k);
        }
    }
    @Test void theNoiseTiles()throws Exception{
        var noise=image("fx_noise");
        assertEquals(256,noise.getWidth());assertEquals(256,noise.getHeight());
        // its edges meet: the step across the seam is no larger than a step inside it
        for(int ch=0;ch<4;ch++){
            int shift=24-ch*8;double seam=0,inside=0;
            for(int y=0;y<256;y++){
                seam+=Math.abs((noise.getRGB(255,y)>>>shift&255)-(noise.getRGB(0,y)>>>shift&255));
                inside+=Math.abs((noise.getRGB(128,y)>>>shift&255)-(noise.getRGB(127,y)>>>shift&255));
            }
            assertTrue(seam<inside*2.5+256,"channel "+ch+" tiles across its seam ("+seam+" against "+inside+")");
        }
    }
    @Test void aSeedFromAWholeNumberIsWithinItsRangeAndAlwaysTheSame(){
        var p=FxTex.Paint.light(FxTex.Palette.STAR,1,1);
        for(int k=-1000;k<1000;k+=7){
            float s=p.seed(k).seed();
            assertTrue(s>=-1&&s<=1,"seed "+s);
            assertEquals(s,p.seed(k).seed());
        }
        assertNotEquals(p.seed(3).seed(),p.seed(4).seed());
    }
    static double luma(int c){return .2126*(c>>16&255)+.7152*(c>>8&255)+.0722*(c&255);}

    /** The atlas's table as the generator wrote it. */
    record JsonObjectReader(int size,com.google.gson.JsonObject shapes){
        static JsonObjectReader read()throws Exception{
            try(var in=FxTexTest.class.getResourceAsStream(FxTex.TABLE)){
                var root=JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in),StandardCharsets.UTF_8)).getAsJsonObject();
                return new JsonObjectReader(root.get("size").getAsInt(),root.getAsJsonObject("shapes"));
            }
        }
        int[] rect(String key){var o=shapes.getAsJsonObject(key);return new int[]{o.get("x").getAsInt(),o.get("y").getAsInt(),o.get("w").getAsInt(),o.get("h").getAsInt()};}
    }
    // ───────────────────────────── the flipbooks ─────────────────────────────

    @Test void theFlipbooksTableListsEveryBookAsTheShaderReadsIt(){
        assertTrue(FxTex.flipTable(),"every flipbook lies as the shader reads it");
        for(var b:FxTex.Book.values())assertTrue(b.known(),b+" in the table");
        assertTrue(FxTex.Book.SWIRL.loop(),"the swirl loops");
        assertFalse(FxTex.Book.BURST.loop());
    }
    @Test void everyFrameStaysInsideItsFrameAndTheFlipbooksDoNotOverlap()throws Exception{
        var img=image("fx_flip");
        assertEquals(4096,img.getWidth());assertEquals(4096,img.getHeight());
        var root=flipRoot();
        int[] rowsUsed=new int[4096/256];
        for(var b:FxTex.Book.values()){
            var o=root.getAsJsonObject(b.key());
            int y=o.get("y").getAsInt(),w=o.get("w").getAsInt(),cols=o.get("cols").getAsInt(),frames=o.get("frames").getAsInt();
            int rows=(frames+cols-1)/cols;
            for(int r=y/256;r<(y+rows*w)/256;r++){assertEquals(0,rowsUsed[r],b+" shares a row");rowsUsed[r]=1;}
            for(int i=0;i<frames;i++){
                int fx=(i%cols)*w,fy=y+(i/cols)*w;
                // nothing within three pixels of the frame's edge (its shards, its puffs never cut by it)
                for(int k=0;k<w;k++)for(int e=0;e<3;e++){
                    assertEquals(0,img.getRGB(fx+k,fy+e)&0xffffff,b+" frame "+i+" top");
                    assertEquals(0,img.getRGB(fx+k,fy+w-1-e)&0xffffff,b+" frame "+i+" bottom");
                    assertEquals(0,img.getRGB(fx+e,fy+k)&0xffffff,b+" frame "+i+" left");
                    assertEquals(0,img.getRGB(fx+w-1-e,fy+k)&0xffffff,b+" frame "+i+" right");
                }
            }
        }
    }
    @Test void thePuffsGrowAndWearAwayAndTheBurstFlashesOutAndGoes()throws Exception{
        var img=image("fx_flip");var root=flipRoot();
        for(var b:new FxTex.Book[]{FxTex.Book.SMOKE_A,FxTex.Book.SMOKE_B}){
            long first=cover(img,root,b,0,2),most=0,last=cover(img,root,b,b.frames()-1,2);
            for(int i=0;i<b.frames();i++)most=Math.max(most,cover(img,root,b,i,2));
            assertTrue(most>first*4,b+" grows: "+first+" to "+most);
            assertTrue(last<most*.35,b+" wears away: "+last+" of "+most);
            // its tones: its body is lit in three tones inside its dark line
            assertTrue(tones(img,root,b,b.frames()/2)>=3,b+" has three tones");
        }
        var u=FxTex.Book.BURST;
        long hot=0;for(int i=0;i<4;i++)hot=Math.max(hot,cover(img,root,u,i,0));
        assertTrue(hot>0,"the burst has light at its start");
        assertTrue(cover(img,root,u,u.frames()-1,0)<hot*.2,"the burst is all but gone at its end");
    }
    @Test void aFlipbooksFramesFollowItsLifeSmoothly(){
        assertTrue(FxTex.flipTable());
        for(var b:FxTex.Book.values()){
            float last=-1;
            for(int k=0;k<=600;k++){
                float life=b.loop()?k/600f*.999f:k/600f;
                float[] f=b.at(life);
                assertTrue(f[0]>=0&&f[0]<b.frames()&&f[1]>=0&&f[1]<b.frames(),b+" frames in range at "+life);
                assertTrue(f[2]>=0&&f[2]<=1,b+" blend in range");
                if(!b.loop()){
                    float pos=f[0]+f[2];
                    assertTrue(pos>=last-1e-4f,b+" never goes back: "+pos+" after "+last);
                    assertTrue(pos-last<1.2f||last<0,b+" never skips a frame between two close lives");
                    last=pos;
                }
            }
            if(!b.loop()){
                assertEquals(0,b.at(0)[0]+b.at(0)[2],1e-6,b+" starts at its first frame");
                float[] end=b.at(1);assertEquals(b.frames()-1,end[0]+end[2],1e-4,b+" ends at its last frame");
            }else{
                // round: its last frame blends into its first
                float[] f=b.at((b.frames()-.5f)/b.frames());
                assertEquals(b.frames()-1,(int)f[0]);assertEquals(0,(int)f[1]);
            }
        }
    }
    static com.google.gson.JsonObject flipRoot()throws Exception{
        try(var in=FxTexTest.class.getResourceAsStream(FxTex.FLIP_TABLE)){
            return JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in),StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("flipbooks");
        }
    }
    /** Pixels of frame {@code i} with that channel above a little (0 R, 2 B). */
    static long cover(BufferedImage img,com.google.gson.JsonObject root,FxTex.Book b,int i,int channel){
        var o=root.getAsJsonObject(b.key());int y=o.get("y").getAsInt(),w=o.get("w").getAsInt(),cols=o.get("cols").getAsInt();
        int fx=(i%cols)*w,fy=y+(i/cols)*w;long n=0;int shift=16-channel*8;
        for(int x=fx;x<fx+w;x++)for(int yy=fy;yy<fy+w;yy++)if((img.getRGB(x,yy)>>shift&255)>40)n++;
        return n;
    }
    /** How many tones a puff's frame is lit in (its tone's values with many pixels each, apart from its line). */
    static int tones(BufferedImage img,com.google.gson.JsonObject root,FxTex.Book b,int i){
        var o=root.getAsJsonObject(b.key());int y=o.get("y").getAsInt(),w=o.get("w").getAsInt(),cols=o.get("cols").getAsInt();
        int fx=(i%cols)*w,fy=y+(i/cols)*w;int[] bins=new int[8];long body=0;
        for(int x=fx;x<fx+w;x++)for(int yy=fy;yy<fy+w;yy++){int c=img.getRGB(x,yy),r=c>>16&255,bl=c&255;if(bl>250&&r>40){bins[Math.min(7,r*8/256)]++;body++;}}
        int n=0;for(int k:bins)if(k>body*.06)n++;
        return n;
    }

    @Test void theShaderIsInTheMod(){
        for(String f:new String[]{"fx_tex.json","fx_tex.vsh","fx_tex.fsh"})assertTrue(Files.exists(ROOT.resolve("shaders/core/"+f)),f);
    }
}
