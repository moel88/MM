package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.RotationAxis;

/**
 * (2.161.0, the remake: "이 영상처럼") What Gold Experience's beatdown draws over its cutscene's screen, the video's: the
 * lines down the sides of its user's eyes (green, white and black, flickering as drawn ones do: a new set every third
 * of a tenth of a second), the few frames of black after them, and the lines running in from the edges as the last
 * blow's fist comes into the lens and on through their flight (2.161.0: no black bars, the video has none). (2.161.2)
 * And a moment of those lines on every heavy fist of the rush, the screen flashing white on the first into each shot
 * and on the last blow.
 */
public final class GoldBeatdownHud {
    private GoldBeatdownHud(){}
    static final int GREEN=0x58ff3a,WHITE=0xffffff,BLACK=0x000000;
    /** How often the drawn lines change (a second's worth). */
    static final float FLICKER=20;

    /** Over beatdown {@code b}'s cutscene at {@code t} on its clock, the screen {@code w} by {@code h}. */
    static void render(DrawContext c,int w,int h,float t,int seed){
        if(t>=GoldBeatdown.CUT&&t<GoldBeatdownCamera.C_BLACK)eyes(c,w,h,t,seed);
        if(GoldBeatdownCamera.black(t))c.fill(0,0,w,h,0xff000000);
        float in=focus(t);
        if(in>0)focus(c,w,h,t,in,seed,44);
        // (2.161.2) every heavy fist: lines running in from the edges a moment; the first into a shot and the last blow
        // flash the screen white a frame or two
        float lines=heavyLines(t);
        if(lines>0&&in<.5f)focus(c,w,h,t,lines,seed+7,heavyCount(t));
        float white=white(t);
        if(white>0)c.fill(0,0,w,h,argb(WHITE,white));
    }
    /** (2.161.2) How much of a heavy fist's lines there are at {@code t}: in at once as it lands, gone over a sixth of a second. */
    static float heavyLines(float t){
        int i=GoldBeatdown.lastHeavy(t+.01f);if(i<0||t>GoldBeatdown.WIND+.3f)return 0;
        float at=GoldBeatdown.fistAt(GoldBeatdown.HEAVY[i]);
        return (GoldBeatdown.WEIGHT[i]==2?.95f:.6f)*FxLib.kick(t,at,.07f);
    }
    /** (2.161.2) How many of them: more on the first fist into a shot. */
    static int heavyCount(float t){int i=GoldBeatdown.lastHeavy(t+.01f);return i>=0&&GoldBeatdown.WEIGHT[i]==2?40:26;}
    /** (2.161.2) How white the screen flashes at {@code t}: the first fist into a shot, the last blow. */
    static float white(float t){
        float w=.5f*FxLib.kick(t,GoldBeatdown.FINAL,.05f);
        int i=GoldBeatdown.lastHeavy(t+.01f);
        if(i>=0&&GoldBeatdown.WEIGHT[i]==2)w+=.24f*FxLib.kick(t,GoldBeatdown.fistAt(GoldBeatdown.HEAVY[i]),.04f);
        return Math.min(.6f,w);
    }

    /** The lines down the sides of the eyes: a band of green at each edge, white and black lines just in from it. */
    static void eyes(DrawContext c,int w,int h,float t,int seed){
        int frame=(int)Math.floor(t*FLICKER);
        for(int side=0;side<2;side++){
            // the green at the edge, fading in toward the middle
            int band=Math.max(2,Math.round(w*.022f));
            for(int i=0;i<band;i++){
                float a=.95f*(1-(float)i/band);int x=side==0?i:w-1-i;
                c.fill(x,0,x+1,h,argb(GREEN,a));
            }
            for(int k=0;k<7;k++){
                int s=seed*31+frame*977+side*131+k*53;
                float at=(float)(.026+.07*Ease.hash(s)),thick=(float)(.002+.006*Ease.hash(s+1));
                int x=Math.round(w*at),tw=Math.max(1,Math.round(w*thick));if(side==1)x=w-x-tw;
                int col=k%3==0?BLACK:k%3==1?WHITE:(Ease.hash(s+2)<.5?WHITE:GREEN);
                // drawn as strokes are: full height, or one tapering off short of an end
                float top=(float)(Ease.hash(s+3)<.5?0:.08+.3*Ease.hash(s+4)),bottom=(float)(Ease.hash(s+5)<.5?1:.6+.32*Ease.hash(s+6));
                taper(c,x,tw,Math.round(h*top),Math.round(h*bottom),col,.9f);
            }
        }
    }
    /** A vertical stroke from {@code y0} to {@code y1}, {@code tw} wide, its ends drawn thinner. */
    static void taper(DrawContext c,int x,int tw,int y0,int y1,int rgb,float a){
        int len=y1-y0;if(len<=0)return;
        int end=Math.max(1,len/6);
        c.fill(x,y0+end,x+tw,y1-end,argb(rgb,a));
        int thin=Math.max(1,tw/2),off=(tw-thin)/2;
        c.fill(x+off,y0,x+off+thin,y0+end,argb(rgb,a));c.fill(x+off,y1-end,x+off+thin,y1,argb(rgb,a));
    }
    /** How much of the lines into the last blow there are at {@code t}: from a moment before its fist comes into the lens (the video's 29.4 s) through their flight, gone as they come down. */
    static float focus(float t){
        float from=GoldBeatdownCamera.C_FIST-.1f,to=GoldBeatdown.LAND-.05f;
        return Ease.smooth(t,from,from+.04f)*(1-Ease.smooth(t,to-.3f,to));
    }
    /** Lines running in from the edges of the screen toward its middle (not reaching it), white, a new set every few frames. */
    static void focus(DrawContext c,int w,int h,float t,float in,int seed,int count){
        int frame=(int)Math.floor(t*FLICKER);
        var m=c.getMatrices();float cx=w*.5f,cy=h*.5f,reach=(float)Math.hypot(cx,cy);
        for(int k=0;k<count;k++){
            int s=seed*17+frame*613+k*41;
            float ang=(float)(Ease.hash(s)*Math.PI*2),inner=reach*(float)(.42+.3*Ease.hash(s+1)),thick=(float)(1+2.5*Ease.hash(s+2));
            m.push();m.translate(cx,cy,0);m.multiply(RotationAxis.POSITIVE_Z.rotation(ang));
            int len=Math.round(reach*1.05f-inner);
            c.fill(Math.round(inner),-Math.round(thick*.5f),Math.round(inner)+len,Math.max(1,Math.round(thick*.5f)),argb(WHITE,.85f*in));
            m.pop();
        }
    }
    static int argb(int rgb,float a){return Math.round(Math.max(0,Math.min(1,a))*255)<<24|(rgb&0xffffff);}
}
