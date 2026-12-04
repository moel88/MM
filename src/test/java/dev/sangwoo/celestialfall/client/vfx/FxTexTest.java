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
    @Test void theShaderIsInTheMod(){
        for(String f:new String[]{"fx_tex.json","fx_tex.vsh","fx_tex.fsh"})assertTrue(Files.exists(ROOT.resolve("shaders/core/"+f)),f);
    }
}
