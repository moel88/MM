package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.client.stand.CrimsonEraseHud.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * (2.235.0) The user's own clip of time going, over the screen of King Crimson's user ("이건 시간 날아갈때 화면 이펙트야 이걸 누끼나 그런거
 * 따서 인게임에 넣어"): all of its pictures, as they last in it; closed over the screen before time can jump, however long the
 * word of that takes; opened as it comes; gone by the time King Crimson's arm is through whom it was for, or soon after.
 */
class CrimsonEraseHudTest {
    private static final float FRAME=1/60f,JUMP=KingCrimsonRules.ERASE_JUMP/20f;
    private static final Path SHEET_FILE=Path.of("src/main/resources/assets/celestialfall/textures/effect/king_crimson_erase.png");

    @Test void itsPicturesAreTheToolsAsTheyLastInTheClip()throws Exception{
        var tool=Files.readString(Path.of("tools/stand/make_crimson_erase.py"));
        var m=Pattern.compile("^PTS=\\(([0-9,]+)\\)",Pattern.MULTILINE).matcher(tool);assertTrue(m.find());
        var pts=new ArrayList<Integer>();for(String s:m.group(1).split(","))pts.add(Integer.parseInt(s));
        assertEquals(pts.size(),TIMES.length);
        for(int i=0;i<TIMES.length;i++)assertEquals((pts.get(i)-pts.get(0))/120f,TIMES[i],1e-6);
        assertTrue(tool.contains("END=100"));assertEquals((100-pts.get(0))/120f,OVER,1e-6);
        assertTrue(tool.contains("W,H,COLS="+W+","+H+","+COLS));
        var sheet=ImageIO.read(SHEET_FILE.toFile());
        assertEquals(COLS*W,sheet.getWidth());assertEquals(-Math.floorDiv(-TIMES.length,COLS)*H,sheet.getHeight());
        // its black is cut away: the first and the last pictures leave most of the screen to the game, the closed one none of it
        double closed=cover(sheet,CLOSED),first=cover(sheet,0),last=cover(sheet,TIMES.length-1);
        assertTrue(closed>.995,"the closed one covers "+closed);assertTrue(first<.6&&last<.6,"the first "+first+", the last "+last);
    }
    /** How much of its place on the sheet a picture covers (0 to 1). */
    private static double cover(java.awt.image.BufferedImage sheet,int k){
        double sum=0;int n=0,x0=k%COLS*W,y0=k/COLS*H;
        for(int y=0;y<H;y+=3)for(int x=0;x<W;x+=3){sum+=(sheet.getRGB(x0+x,y0+y)>>>24)/255.0;n++;}
        return sum/n;
    }
    @Test void itHasClosedBeforeTimeCanJumpAndWaitsForTheWordOfIt(){
        assertEquals(CrimsonEraseHud.CLOSES,CrimsonMoves.OPEN,.001,"closed as its stand has opened into its pose");assertTrue(CLOSES<JUMP,"closed before time can jump");
        assertNull(at(-.01f,Float.NaN,Float.NaN,false));assertNotNull(at(0,Float.NaN,Float.NaN,false),"from the press on");
        assertEquals(SHUT,at(CLOSES,Float.NaN,Float.NaN,false).clip(),1e-5);
        // the word late by as much as it likes: closed all that while, still drawing nearer
        float zoom=0;
        for(float t=CLOSES;t<2;t+=FRAME){var s=at(t,Float.NaN,Float.NaN,false);assertEquals(SHUT,s.clip(),1e-6,"at "+t);assertEquals(1,s.alpha(),0);assertTrue(s.zoom()>=zoom);zoom=s.zoom();}
        // and from the word on it opens at the clip's own speed, and is over
        float t0=.61f;
        for(float u=0;u<OVER-SHUT;u+=FRAME)assertEquals(SHUT+u,at(t0+u,u,Float.NaN,false).clip(),1e-4,"at "+u+" after the jump");
        assertNull(at(t0+OVER-SHUT+WEARS+.001f,OVER-SHUT+WEARS+.001f,Float.NaN,false));
        // open again as its arm goes through them, but for the last streaks: its user sees it (2.235.0's film: it was hidden behind the second sweep)
        assertTrue(CrimsonMoves.STABS+SHUT>=TIMES[TIMES.length-1],"its last picture begins "+(TIMES[TIMES.length-1]-SHUT)+" s after the jump");
        assertTrue(OVER-SHUT+WEARS<CrimsonMoves.STABS+.12f,"gone "+(OVER-SHUT+WEARS)+" s after the jump");
    }
    @Test void nothingOfItJumpsHoweverItGoes(){
        float[][] ways={{JUMP,Float.NaN,0},{.8f,Float.NaN,0},{Float.NaN,.5f,0},{Float.NaN,.2f,1},{Float.NaN,.55f,1}};
        for(float[] w:ways){
            CrimsonEraseHud.Shown last=null;
            for(float t=0;t<2.5f;t+=FRAME){
                float since=Float.isNaN(w[0])||t<w[0]?Float.NaN:t-w[0],over=Float.isNaN(w[1])||t<w[1]?Float.NaN:w[1];
                var s=at(t,since,over,w[2]>0&&!Float.isNaN(over));
                if(s!=null){
                    assertTrue(s.alpha()>0&&s.alpha()<=1&&s.zoom()>=1&&s.clip()>=0&&s.clip()<=OVER+WEARS);
                    if(last!=null){assertTrue(s.clip()-last.clip()<FRAME*1.3f+1e-4f&&s.clip()>=last.clip()-1e-5f,"from "+last.clip()+" to "+s.clip()+" at "+t);assertTrue(Math.abs(s.zoom()-last.zoom())<.02,"at "+t);assertTrue(last.alpha()-s.alpha()<.2,"at "+t);}
                }
                last=s;
            }
            assertNull(last,"over in the end");
        }
    }
    /** (2.242.0) A blow caught in T, over two screens: half closed already as it begins, closed however late the word of the jump comes, open from then on. */
    @Test void aBlowCaughtClosesAndOpensIt(){
        float jumps=KingCrimsonRules.COUNTER_JUMP/20f;
        assertNull(caught(-.01f,Float.NaN,Float.NaN));assertEquals(TIMES[HALF],caught(0,Float.NaN,Float.NaN).clip(),1e-6);
        for(float t=jumps-.02f;t<2;t+=FRAME)assertEquals(SHUT,caught(t,Float.NaN,Float.NaN).clip(),1e-5,"closed, waiting, at "+t);
        float[][] ways={{jumps,Float.NaN},{.5f,Float.NaN},{Float.NaN,.1f},{Float.NaN,.6f}};
        for(float[] w:ways){
            CrimsonEraseHud.Shown last=null;
            for(float t=0;t<2.5f;t+=FRAME){
                float since=Float.isNaN(w[0])||t<w[0]?Float.NaN:t-w[0],over=Float.isNaN(w[1])||t<w[1]?Float.NaN:w[1];
                var s=caught(t,since,over);
                if(s!=null&&last!=null){assertTrue(s.clip()-last.clip()<FRAME*1.3f+1e-4f&&s.clip()>=last.clip()-1e-5f,"from "+last.clip()+" to "+s.clip()+" at "+t);assertTrue(Math.abs(s.zoom()-last.zoom())<.02,"at "+t);}
                last=s;
            }
            assertNull(last,"over in the end");
        }
    }
    @Test void everyFrameLiesBetweenTwoOfItsPictures(){
        assertArrayEquals(new float[]{0,1,0},between(0),1e-6f);assertArrayEquals(new float[]{TIMES.length-1,TIMES.length-1,0},between(OVER),0);
        float[] last=between(0);
        for(float c=0;c<OVER;c+=.002f){
            float[] b=between(c);assertTrue(b[2]>=0&&b[2]<=1);assertTrue(b[1]-b[0]<=1&&b[0]>=last[0]);
            assertTrue(b[0]+b[2]>=last[0]+last[2]-1e-5&&b[0]+b[2]-last[0]-last[2]<.12,"at "+c);last=b;
        }
        for(int k=0;k<TIMES.length;k++)assertEquals(k,between(TIMES[k]+1e-5f)[0],0);
        // the last streaks wear away, from none of them to all
        assertEquals(0,worn(TIMES[TIMES.length-1]),0);assertEquals(WORN,worn(OVER+WEARS),1e-3);
    }
    /** No one else's screen shows any of it, least of all whom the time was erased for; and it is under the HUD, not in a cutscene. */
    @Test void itIsItsUsersAlone()throws Exception{
        var code=Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/client/stand/CrimsonEraseHud.java"));
        assertTrue(code.contains("CrimsonErase.of(p.getUuid());if(e==null||!e.pictured)return null;"));
        var erase=Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/client/stand/CrimsonErase.java"));
        // (2.240.0: and never with the blow into a back, which erases no time)
        assertTrue(erase.contains("e.pictured=!w.back&&CrimsonPunch.own(mc,id)"));assertTrue(erase.contains("mine&&!e.timed"),"nor hears it");
        var hud=Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/mixin/client/InGameHudMixin.java"));
        assertTrue(hud.contains("CrimsonEraseHud.render("));
    }
}
