package dev.sangwoo.celestialfall.client.stand;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** The aura round a stand and its user (2.53.0): flames that flow smoothly at 60 fps for ever, and keep their size in blocks;
 * (2.191.0) each stand's in its own tones; (2.192.0) small; (2.193.0) no edge and vivid tones, not an outline of the
 * body; (2.194.0) a glow, not a flame: a nearly white heart and a soft haze in the stand's colour. */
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
        assertTrue(tallest<=.55,"(2.192.0, user request) not a big aura: what drifts up reads at most about half a block below");
        assertTrue(flare<=1.3,"nor much bigger as it bursts into its pose");
    }
    /** (2.194.0, user request with a picture of the look wanted: "이런 아우라 느낌으로 안되나?", "저런 느낌인데 색깔은
     * 스탠드별로") A glow: a haze in the stand's colour that runs out to nothing with no edge, a nearly white heart
     * against the body that is wide enough to be no line, nothing on a body, its drift inside the box, and each stand's
     * tones vivid (2.193.0: they were dull). */
    @Test void itIsASoftGlowWithANearlyWhiteHeart()throws Exception{
        String f=flames();
        assertFalse(f.contains("rim"),"no dark line round it");
        assertFalse(f.contains("fwidth("),"no edge cut into the light");
        var haze=java.util.regex.Pattern.compile("float haze=\\(1\\.0-exp\\(-([\\d.]+)\\*max\\(vf,[\\d.]+\\*vn\\)\\*lump\\)\\)\\*smoothstep\\(0\\.0,([\\d.]+),max\\(vf,vn\\)\\);").matcher(f);assertTrue(haze.find());
        assertTrue(Double.parseDouble(haze.group(1))>=4,"lifted, so it runs far out: "+haze.group());
        assertTrue(Double.parseDouble(haze.group(2))>0,"and to nothing where the wide glow ends, with no step");
        var lump=java.util.regex.Pattern.compile("float lump=mix\\(([\\d.]+),([\\d.]+),cloud\\);").matcher(f);assertTrue(lump.find());
        assertTrue(Double.parseDouble(lump.group(2))>=2*Double.parseDouble(lump.group(1)),"lumpy: never the body's outline");
        var cover=java.util.regex.Pattern.compile("float cover=min\\(([\\d.]+)\\*haze\\*strength,1\\.0\\);").matcher(f);assertTrue(cover.find());
        assertTrue(Double.parseDouble(cover.group(1))<=1,"one sees through the haze: "+cover.group());
        var hot=java.util.regex.Pattern.compile("vec3 hot=mix\\(lite,vec3\\(1\\.0\\),([\\d.]+)\\);").matcher(f);assertTrue(hot.find());
        double white=Double.parseDouble(hot.group(1));
        assertTrue(white>=.5&&white<1,"the heart is nearly white, and still the stand's: "+white);
        var core=java.util.regex.Pattern.compile("float core=smoothstep\\(([\\d.]+),([\\d.]+),max\\(vn\\*mix\\([\\d.]+,[\\d.]+,c2\\),vh\\)\\);").matcher(f);assertTrue(core.find());
        assertTrue(Double.parseDouble(core.group(2))-Double.parseDouble(core.group(1))>=.25,"the heart fades out over a width: a glow, not a line round the body");
        assertTrue(f.contains("hot*(")&&f.contains("*core)"),"the heart is light added on top");
        assertTrue(f.contains("float keep=(1.0-cov.x)*(1.0-cov.y);")&&f.contains("*keep;"),"nothing is drawn on a body");
        var high=java.util.regex.Pattern.compile("high=([\\d.]+)").matcher(f);double tallest=0;while(high.find())tallest=Math.max(tallest,Double.parseDouble(high.group(1)));
        var lean=java.util.regex.Pattern.compile("lean=([\\d.]+)").matcher(f);double most=0;while(lean.find())most=Math.max(most,Double.parseDouble(lean.group(1)));
        var burst=java.util.regex.Pattern.compile("float burst=1\\.0\\+([\\d.]+)\\*Flare;").matcher(f);assertTrue(burst.find());
        var off=java.util.regex.Pattern.compile("vec2 off=S\\*vec2\\(([\\d.]+)\\*lean\\*\\(c2-0\\.5\\),-high\\*([\\d.]+)\\*burst\\*cloud\\);").matcher(f);assertTrue(off.find());
        double side=Double.parseDouble(off.group(1))*most*.5,up=tallest*Double.parseDouble(off.group(2))*(1+Double.parseDouble(burst.group(1)));
        assertTrue(side>0&&side<=StandAuraLayer.LAP,"the haze drifts "+side+" blocks sideways at the very most, and stays in the box");
        assertTrue(up>0&&up<=StandAuraLayer.LICK&&up<=.18,"and "+up+" blocks up: not a big aura");
        assertTrue(StandAuraLayer.WIDE<=.34f,"(2.195.0, user request on seeing 2.194.0's .7: \"좀 줄여\"; 2.196.0, on seeing .5: \"더 줄이고\") the glow is smaller");
        var tones=java.util.regex.Pattern.compile("main=vec3\\(([\\d.]+),([\\d.]+),([\\d.]+)\\)[,;]lite=vec3\\(([\\d.]+),([\\d.]+),([\\d.]+)\\)").matcher(f);int kinds=0;
        while(tones.find()){
            kinds++;
            for(int t=0;t<2;t++){
                double r=Double.parseDouble(tones.group(1+3*t)),g=Double.parseDouble(tones.group(2+3*t)),b=Double.parseDouble(tones.group(3+3*t));
                double top=Math.max(r,Math.max(g,b)),least=Math.min(r,Math.min(g,b));
                assertTrue(top>=.99,"a full colour, not a greyed one: "+tones.group());
                assertTrue((top-least)/top>=(t==0?.7:.4),"vivid, not pale: "+tones.group());
            }
        }
        assertEquals(4,kinds);
    }
    /**
     * (2.223.0, user request: "응 둘 다 고쳐줘", to whether the white by a stand's chest as its basic attack struck should be
     * made less white) What hides a body hides its aura: the masks share the scene's depth and leave out what is hidden,
     * so a part of a body hidden by something in front and ringed by the rest of it was a hole in them, which the aura's
     * nearly white heart filled (a training dummy's arm across the stand it was struck by went white). The stands and their
     * users are drawn once more whole, against no depth but their own, and the aura is not drawn where they are but hidden.
     */
    @Test void whatHidesABodyHidesItsAura()throws Exception{
        String frag=shader(),f=flames();
        assertTrue(frag.contains("uniform sampler2D MaskF;"),"the shader takes the bodies whole");
        int keep=f.indexOf("float keep=(1.0-cov.x)*(1.0-cov.y);"),hidden=f.indexOf("keep*=1.0-smoothstep(0.02,0.08,texture(MaskF,texCoord).a);");
        assertTrue(keep>0&&hidden>keep,"none anywhere in a body whole: where it is not seen (the part of it something in front hides) as well");
        assertTrue(hidden<f.indexOf("strength=mix(gain.y,gain.x,whose)*keep;"),"before anything is drawn by it: the glow, its puffs and its marks");
        String layer=new String(java.nio.file.Files.readAllBytes(java.nio.file.Path.of("src/main/java/dev/sangwoo/celestialfall/client/stand/StandAuraLayer.java")),java.nio.charset.StandardCharsets.UTF_8);
        int pass=layer.indexOf("GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER,fullFbo);");
        assertTrue(pass>0,"drawn into a framebuffer of their own");
        int clear=layer.indexOf("RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT,",pass),bodies=layer.indexOf("for(var b:bearers)if(b.kind()!=GLOW)body(mc,c,b.body(),1f,delta,masks);",pass);
        assertTrue(clear>pass&&bodies>clear,"cleared first, then the stands and their users, solid however faint their aura (a stand coming out, see-through, "
            +"in front of its user while its aura is faint: a mask as faint as the aura filled the hole only in part, and the user's legs glowed)");
        assertTrue(layer.contains("fullTex=texture(w,h);fullFbo=framebuffer(fullTex,true);"),"against no depth: every part of them drawn, in any order");
        assertFalse(layer.contains("attachDepth(fullFbo"),"not the screen's depth either");
        assertTrue(layer.contains("bind(6,fullTex);")&&layer.contains("i(auraProg,\"MaskF\",6);"),"laid on the screen with the rest");
        assertTrue(layer.contains("if(fullFbo!=0)GlStateManager._glDeleteFramebuffers(fullFbo);if(fullTex!=0)TextureUtil.releaseTextureId(fullTex);"),"and let go of with the rest");
    }
}
