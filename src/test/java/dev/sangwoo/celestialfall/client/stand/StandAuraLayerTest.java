package dev.sangwoo.celestialfall.client.stand;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** The aura round a stand and its user (2.53.0): flames that flow smoothly at 60 fps for ever, and keep their size in blocks;
 * (2.191.0) each stand's in its own tones; (2.192.0) small, and gentle enough to see through. */
class StandAuraLayerTest {
    @Test void theFlamesFlowUpSmoothlyForever(){
        float[] last=StandAuraLayer.flow(0);
        for(int f=1;f<=60*120;f++){
            float[] now=StandAuraLayer.flow(f/60.0);
            for(int k=0;k<now.length;k++){
                assertTrue(now[k]>=0&&now[k]<1,"layer "+k+" at "+now[k]);
                // wrapping from 1 back to 0 is no jump on the tiling noise
                float d=now[k]-last[k];if(d<-.5f)d+=1;
                assertTrue(d>0&&d<.05f,"layer "+k+" moves "+d+" in a frame");
            }
            last=now;
        }
        // ten hours into a session: still the same step every frame
        double t=36000;float[] a=StandAuraLayer.flow(t),b=StandAuraLayer.flow(t+1/60.0);
        for(int k=0;k<a.length;k++){float d=b[k]-a[k];if(d<-.5f)d+=1;assertEquals(StandAuraLayer.FLOW[k]/60,d,1e-4);}
    }
    @Test void itKeepsItsSizeInBlocks(){
        float near=StandAuraLayer.scale(730,1.43f,2.5),far=StandAuraLayer.scale(730,1.43f,5);
        assertEquals(730*.5*1.43/2.5,near,1e-3);
        assertEquals(near/2,far,1e-3,"twice as far, half as big on screen");
        assertTrue(StandAuraLayer.scale(730,1.43f,0)<1e4,"no blow-up at the camera");
    }
    /** (2.191.0) The wide glow the flames rise out of reaches WIDE blocks at any distance between its limits. */
    @Test void theWideGlowKeepsItsReachInBlocks(){
        for(float pixels:new float[]{60,110,200,380}){
            // 13 taps reach 7.5 steps each way, twice over (half as far again), at quarter size
            double reach=StandAuraLayer.wideStep(pixels)*7.5*Math.sqrt(2)*4;
            assertEquals(StandAuraLayer.WIDE*pixels,reach,pixels*.01,"at "+pixels+" pixels a block");
        }
        assertTrue(StandAuraLayer.wideStep(4)*7.5*Math.sqrt(2)*4<12,"a far stand's glow stays a few pixels wide");
        assertEquals(8,StandAuraLayer.wideStep(5000),1e-6,"no wider taps than would show, right at the camera");
        assertTrue(StandAuraLayer.WIDE>StandAuraLayer.REACH,"wider than the close glow of the flames' core");
    }
    private static String shader()throws Exception{
        try(var in=StandAuraLayerTest.class.getResourceAsStream("/assets/celestialfall/shaders/aura/aura.frag")){
            assertNotNull(in);return new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
        }
    }
    /** The part of the shader that draws the flames (not the glitching one's glow, kept as it was). */
    private static String flames()throws Exception{
        String frag=shader();int from=frag.indexOf("vec4 flames(vec2 px){"),to=frag.indexOf("vec4 aura(vec2 px){");
        assertTrue(from>0&&to>from,"the flames are drawn by flames()");
        return frag.substring(from,to);
    }
    /** (2.191.0) Each stand's flames have their own four tones, deep at the tips to bright at the body, and none is white. */
    @Test void eachStandsFlamesHaveTheirOwnTonesAndNoneIsWhite()throws Exception{
        String f=flames();
        var tones=java.util.regex.Pattern.compile("deep=vec3\\(([\\d.]+),([\\d.]+),([\\d.]+)\\)[,;]main=vec3\\(([\\d.]+),([\\d.]+),([\\d.]+)\\)[,;]lite=vec3\\(([\\d.]+),([\\d.]+),([\\d.]+)\\)[,;]mark=vec3\\(([\\d.]+),([\\d.]+),([\\d.]+)\\)").matcher(f);
        int kinds=0;var seen=new java.util.HashSet<String>();
        while(tones.find()){
            kinds++;assertTrue(seen.add(tones.group(4)+","+tones.group(5)+","+tones.group(6)),"its own colour");
            double last=0;
            for(int t=0;t<4;t++){
                double r=Double.parseDouble(tones.group(1+3*t)),g=Double.parseDouble(tones.group(2+3*t)),b=Double.parseDouble(tones.group(3+3*t));
                assertTrue(Math.min(r,Math.min(g,b))<.9,"never white: "+r+", "+g+", "+b);
                double light=.3*r+.59*g+.11*b;
                assertTrue(light>last,"each tone brighter than the one outside it");last=light;
            }
        }
        assertEquals(4,kinds,"Star Platinum's, Gold Experience's, Crazy Diamond's and Stone Free's");
        for(String box:new String[]{"GoldBox","PinkBox","BlueBox","YellowBox"})assertTrue(f.contains("within("+box+",px)"),box);
        assertTrue(f.contains("mix(deep,vec3(")&&f.contains(",Yellow)"),"the restoration mode turns them yellow");
    }
    /** (2.191.0) The flames and the marks in them move with the wrapped flows alone, a whole number of times each: no jump, ever. */
    @Test void theFlamesMoveOnlyWithTheWrappedFlows()throws Exception{
        String f=flames();
        assertFalse(f.contains("GlitchTime"),"no clock that jumps when it wraps");
        var times=java.util.regex.Pattern.compile("Phase\\.[xyz]\\*([\\d.]+)").matcher(f);
        while(times.find()){double k=Double.parseDouble(times.group(1));assertEquals(Math.rint(k),k,1e-9,"a flow taken a whole number of times: "+times.group());}
        var mixed=java.util.regex.Pattern.compile("Phase\\.[xyz]\\*\\(([^()]*(?:\\([^()]*\\))?[^()]*)\\)").matcher(f);
        while(mixed.find())assertTrue(mixed.group(1).matches("1\\.0\\+step\\(0\\.5,h\\d\\)"),"once or twice: "+mixed.group());
        assertTrue(shader().contains("uniform sampler2D Wide;"),"the shader takes the wide glow");
    }
    /** (2.191.0) The box the aura is drawn in has room for the tallest tongues at the height of a flare. */
    @Test void theTallestTonguesFitInTheBox()throws Exception{
        var high=java.util.regex.Pattern.compile("high=([\\d.]+)").matcher(flames());double tallest=0;int n=0;
        while(high.find()){tallest=Math.max(tallest,Double.parseDouble(high.group(1)));n++;}
        assertEquals(4,n);
        var burst=java.util.regex.Pattern.compile("float burst=1\\.0\\+([\\d.]+)\\*Flare;").matcher(flames());assertTrue(burst.find());
        double flare=1+Double.parseDouble(burst.group(1));
        assertTrue(tallest*flare+StandAuraLayer.WIDE<=StandAuraLayer.LICK+StandAuraLayer.WIDE+.2,"tongues of "+tallest*flare+" blocks");
        assertTrue(tallest<=.55,"(2.192.0, user request) not a big aura: about half a block high at rest");
        assertTrue(flare<=1.3,"nor much bigger as it bursts into its pose");
    }
    /** (2.192.0, user request: not big, and pretty) Nothing hard in it: no dark line round the flames, and no layer of them
     * hides what is behind it. */
    @Test void theFlamesAreGentle()throws Exception{
        String f=flames();
        assertFalse(f.contains("rim"),"no dark line round them");
        var far=java.util.regex.Pattern.compile("float aB=far\\*\\(([\\d.]+)\\+([\\d.]+)\\*inb\\);").matcher(f);assertTrue(far.find());
        var near=java.util.regex.Pattern.compile("float aF=near\\*\\(([\\d.]+)\\+([\\d.]+)\\*inf\\);").matcher(f);assertTrue(near.find());
        double a=Double.parseDouble(far.group(1))+Double.parseDouble(far.group(2)),b=Double.parseDouble(near.group(1))+Double.parseDouble(near.group(2));
        assertTrue(a<=.8&&b<=.85,"one sees through both layers: "+a+", "+b);
        assertTrue(Double.parseDouble(far.group(2))>0,"the far layer clearer towards its tips");
    }
}
