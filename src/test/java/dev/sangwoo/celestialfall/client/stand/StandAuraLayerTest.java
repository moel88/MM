package dev.sangwoo.celestialfall.client.stand;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The auras round the stands and their users (2.53.0). Since 2.233.0 every stand has its own (user request: "스탠드별로
 * 아우라를 특색있고 예쁘게 리워크 하자", "아우라를 스탠드별로 특색있고 고퀄리티로 만들어야해"): a haze of its own light round both
 * bodies, and things of its own going round them in it. Smooth at 60 fps for ever, small, never on a body and never over a
 * face. (2.234.0) And King Crimson's, round its figure.
 */
class StandAuraLayerTest {
    static final Path SHADERS=Path.of("src/main/resources/assets/celestialfall/shaders/aura");
    /** The five stands' own looks (the boss's torn glow is its own thing). */
    static final StandAuraLayer.Look[] OURS={StandAuraLayer.Look.STAR,StandAuraLayer.Look.LIFE,StandAuraLayer.Look.GEM,StandAuraLayer.Look.THREAD,StandAuraLayer.Look.CRIMSON};

    /** A shader as the game puts it together (StandAuraLayer.source). */
    static String shader(String file)throws Exception{
        var out=new StringBuilder();
        for(String line:Files.readString(SHADERS.resolve(file)).split("\n",-1))out.append(line.startsWith("//#include ")?shader(line.substring(11).trim()):line).append('\n');
        return out.toString();
    }
    /** It without its comments. */
    static String code(String file)throws Exception{return shader(file).replaceAll("//[^\n]*","");}
    static Matcher find(String regex,String in){var m=Pattern.compile(regex).matcher(in);assertTrue(m.find(),"not there: "+regex);return m;}
    static double number(String regex,String in){return Double.parseDouble(find(regex,in).group(1));}

    // ───────────────────────────── the clock ─────────────────────────────

    @Test void theClockGoesRoundSmoothlyForever(){
        for(double from:new double[]{0,StandAuraLayer.PERIOD-3,36000}){
            float last=StandAuraLayer.clock(from);
            for(int f=1;f<=60*6;f++){
                float now=StandAuraLayer.clock(from+f/60.0);
                assertTrue(now>=0&&now<1,"at "+now);
                double d=now-last;if(d<-.5)d+=1;
                assertEquals(1/60.0/StandAuraLayer.PERIOD,d,2e-6,"the same step every frame");
                // what goes round the most often of all in it moves a little each frame, over the end of the clock as well
                double fast=((now*440.0)%1)-((last*440.0)%1);if(fast<-.5)fast+=1;
                assertTrue(fast>.02&&fast<.045,"a step of "+fast);
                last=now;
            }
        }
    }
    /** Whatever moves in the shaders goes round a whole number of times while the clock goes round once: no jump, ever. */
    @Test void everythingGoesRoundAWholeNumberOfTimes()throws Exception{
        int seen=0;
        for(var look:OURS)for(String file:new String[]{look.haze(),look.key+".vert",look.key+".frag"}){
            String code=code(file);
            // the clock is read nowhere else
            String rest=code.replace("uniform float Clock;","").replace("float turn(float k){return fract(Clock*k);}","")
                .replace("float turn(float k,float o){return fract(Clock*k+o);}","").replace("float round_(float k,float o){return mod(floor(Clock*k+o),k);}","");
            assertFalse(rest.contains("Clock"),file+" reads the clock by itself");
            for(int at=code.indexOf("turn(");at>=0;at=code.indexOf("turn(",at+1)){
                if(code.startsWith("float turn(",at-6)||Character.isLetterOrDigit(code.charAt(at-1))||code.charAt(at-1)=='_')continue;
                String rate=argument(code,at+5);
                String whole=rate;
                for(int f=whole.indexOf("floor(");f>=0;f=whole.indexOf("floor("))whole=whole.substring(0,f)+"1"+whole.substring(close(whole,f+5)+1);
                whole=whole.replace("Role>0.5?","").replaceAll("float\\((i|n)\\)","1").replaceAll("pace\\(k\\)","1").replaceAll("\\brate\\b","1");
                assertTrue(whole.matches("[-+*:\\d. ]+"),file+": turn("+rate+")");
                var n=Pattern.compile("\\d+\\.?\\d*").matcher(whole);
                while(n.find())assertEquals(Math.rint(Double.parseDouble(n.group())),Double.parseDouble(n.group()),1e-9,file+": turn("+rate+")");
                // and is taken a whole number of times
                int b=at-1;while(b>=0&&code.charAt(b)==' ')b--;
                if(code.charAt(b)=='*'){
                    var by=Pattern.compile("([\\w.]+)\\*$").matcher(code.substring(Math.max(0,b-12),b+1));assertTrue(by.find());
                    assertTrue(by.group(1).equals("TAU")||by.group(1).equals("dir"),file+": "+by.group()+"turn("+rate+")");
                }
                seen++;
            }
            var rates=Pattern.compile("\\brate=([^,;]+)[,;]").matcher(code);
            while(rates.find())assertTrue(rates.group(1).startsWith("floor(")||rates.group(1).matches("\\d+\\.0"),file+": "+rates.group());
        }
        assertTrue(seen>=40,"so many things move: "+seen);
        assertTrue(code("star.vert").contains("float pace(int k){return k==0?64.0:-46.0;}"),"the comets' rounds");
        assertTrue(code("life.vert").contains("float dir=((i%2==0)?1.0:-1.0)*(1.0-2.0*Role);")&&code("gem.vert").contains("float dir=(i%2==0)?1.0:-1.0;"),"one way or the other");
    }
    /** The first argument of a call whose arguments start at {@code from}. */
    private static String argument(String code,int from){
        int deep=0;
        for(int k=from;k<code.length();k++){char c=code.charAt(k);if(c=='(')deep++;else if(c==')'){if(deep--==0)return code.substring(from,k);}else if(c==','&&deep==0)return code.substring(from,k);}
        throw new AssertionError();
    }
    /** Where the bracket opened at {@code open} is closed. */
    private static int close(String code,int open){
        int deep=0;
        for(int k=open;k<code.length();k++){if(code.charAt(k)=='(')deep++;else if(code.charAt(k)==')'&&--deep==0)return k;}
        throw new AssertionError();
    }

    // ───────────────────────────── its size ─────────────────────────────

    @Test void itKeepsItsSizeInBlocks(){
        float near=StandAuraLayer.scale(730,1.43f,2.5),far=StandAuraLayer.scale(730,1.43f,5);
        assertEquals(730*.5*1.43/2.5,near,1e-3);
        assertEquals(near/2,far,1e-3,"twice as far, half as big on screen");
        assertTrue(StandAuraLayer.scale(730,1.43f,0)<1e4,"no blow-up at the camera");
    }
    /** (2.191.0) The wide glow the haze is made of reaches WIDE blocks at any distance between its limits. */
    @Test void theWideGlowKeepsItsReachInBlocks(){
        for(float pixels:new float[]{60,110,200,380}){
            // 13 taps reach 7.5 steps each way, twice over (half as far again), at quarter size
            double reach=StandAuraLayer.wideStep(pixels)*7.5*Math.sqrt(2)*4;
            assertEquals(StandAuraLayer.WIDE*pixels,reach,pixels*.01,"at "+pixels+" pixels a block");
        }
        assertTrue(StandAuraLayer.wideStep(4)*7.5*Math.sqrt(2)*4<12,"a far stand's glow stays a few pixels wide");
        assertEquals(8,StandAuraLayer.wideStep(5000),1e-6,"no wider taps than would show, right at the camera");
        assertTrue(StandAuraLayer.WIDE>StandAuraLayer.REACH,"wider than the close glow the light along the outline is made of");
    }
    /**
     * How far each haze goes at the very most, and that there is room for it in the box it is drawn in. Not a big aura
     * (2.192.0, user request: "아우라를 크게 만들지는 말고 예쁘게 만들어줘"; 2.195.0: "좀 줄여"; 2.196.0: "더 줄이고"): at rest its light
     * ends a third of a block from the body, thinnest there; what rises goes up a little further.
     */
    @Test void itIsSmallAndFitsInItsBox()throws Exception{
        double side=StandAuraLayer.WIDE+.2+StandAuraLayer.LAP,up=side+StandAuraLayer.LICK;
        for(String[] f:new String[][]{{"haze_star.frag","0.35"},{"haze_thread.frag","0.35"},{"haze_crimson.frag","0.35"}}){
            String c=code(f[0]);
            double lift=number("float lift=([\\d.]+)\\*smoothstep",c),flare=1+number("float lift=[\\d.]+\\*smoothstep\\([^)]*\\)\\*\\(1\\.0\\+([\\d.]+)\\*Flare\\)",c);
            var r=find("float reach=mix\\(([\\d.]+),([\\d.]+),.*\\*\\(1\\.0\\+([\\d.]+)\\*Flare\\);",c);
            double least=Double.parseDouble(r.group(1)),most=Double.parseDouble(r.group(2)),wide=1+Double.parseDouble(r.group(3));
            assertTrue(c.contains("float d=min(a.x,b.x+"+f[1]+"*lift)"),f[0]+": what is a little below a point lights it");
            assertTrue(most<=.35&&least<=most/3,f[0]+": from "+least+" to "+most+" blocks: never the body's outline drawn again");
            assertTrue(most*wide+.1<side,f[0]+" fits beside");assertTrue(most*wide+lift*flare*.65<up,f[0]+" and above");
            assertTrue(most+lift*.65<=.46,f[0]+": at rest no higher over the head than "+(most+lift*.65)+" blocks");
        }
        String g=code("haze_gem.frag");var r=find("float reach=mix\\(([\\d.]+),([\\d.]+),own\\)\\*\\(1\\.0\\+([\\d.]+)\\*Flare\\);",g);
        assertTrue(Double.parseDouble(r.group(2))<=.35,"the facets");
        assertTrue(Double.parseDouble(r.group(2))*(1+Double.parseDouble(r.group(3)))<side);
        String l=code("haze_life.frag");
        double up1=number("float up=\\(([\\d.]+)\\+",l),up2=number("float up=\\([\\d.]+\\+([\\d.]+)\\*shaft\\)\\*float\\(k\\)",l),share=number("b\\.x\\+up\\*([\\d.]+)\\)",l);
        var end=find("exp\\(-d/mix\\(([\\d.]+),([\\d.]+),shaft\\)\\*\\(1\\.0-([\\d.]+)\\*Flare\\)\\)\\*\\(1\\.0-smoothstep\\([\\d.]+,([\\d.]+),d\\)\\)",l);
        assertTrue(Double.parseDouble(end.group(2))<=.11,"the light of life thins out within a tenth of a block or so for each third of it");
        double last=Double.parseDouble(end.group(4));
        assertTrue(last<side,"beside");assertTrue(last+(up1+up2)*3*1.4*(1-share)<up,"its shafts, standing up over the head at the height of a flare");
    }
    /**
     * What reaches out of the box a haze is drawn in (Star Platinum's finger stretched to its whole length) has its light go
     * out before the box's edge: it ended there in a straight line up the screen. At rest none of the five's comes so far.
     */
    @Test void whatReachesOutOfItsBoxGoesOutThere()throws Exception{
        String shared=code("haze.glsl"),layer=layer();
        double fade=number("float within\\(\\)\\{vec2 p=gl_FragCoord\\.xy,e=min\\(p-Room\\.xy,Room\\.zw-p\\)/max\\(Scale,1\\.0\\);return smoothstep\\(0\\.0,([\\d.]+),min\\(e\\.x,e\\.y\\)\\);\\}",shared);
        assertTrue(fade>=.15,"over a stretch the eye takes for the light's own end: "+fade);
        // (the edges themselves, beyond the screen's too; none where the box is all of the screen, one of its corners being beside the camera)
        assertTrue(layer.contains("p.f(\"Room\",g.box.room(w,h));")&&layer.contains("return all?new float[]{-far,-far,far,far}:new float[]{x0,y0,x1,y1};")&&layer.contains("if(v.w<.05f){x0=0;y0=0;x1=w;y1=h;all=true;return;}"));
        double side=StandAuraLayer.WIDE+.2+StandAuraLayer.LAP-fade,up=side+StandAuraLayer.LICK;
        for(String n:new String[]{"haze_star.frag","haze_thread.frag","haze_crimson.frag"}){
            String c=code(n);double lift=number("float lift=([\\d.]+)\\*smoothstep",c),most=number("float reach=mix\\([\\d.]+,([\\d.]+),",c);
            assertTrue(most<side&&most+lift*.65<up,n);
        }
        assertTrue(number("float reach=mix\\([\\d.]+,([\\d.]+),own\\)",code("haze_gem.frag"))<side);
        String l=code("haze_life.frag");double rise=(number("float up=\\(([\\d.]+)\\+",l)+number("float up=\\([\\d.]+\\+([\\d.]+)\\*shaft\\)\\*float\\(k\\)",l))*3*(1-number("b\\.x\\+up\\*([\\d.]+)\\)",l)),last=number("smoothstep\\([\\d.]+,([\\d.]+),d\\)\\)",l);
        assertTrue(last<side&&last+rise<up,"its shafts end "+(last+rise)+" blocks over the head, the box begins to dim them at "+up);
    }
    /**
     * How far a point is from a body is told by two blurs of it, the close one and the wide; from the one to the other bit by
     * bit. At a step between them a whole facet of Crazy Diamond's light jumped as its middle went over it.
     */
    @Test void fromTheCloseBlurToTheWideItGoesOverSmoothly()throws Exception{
        String shared=code("haze.glsl");
        assertFalse(shared.contains("step(n"),"no step");
        assertTrue(shared.contains("d=mix(d,min(d,max(vec2(away(n.x,REACH),away(n.y,REACH)),vec2(0.0))),smoothstep(vec2(0.02),vec2(0.07),n));"));
        // and its lights as a diamond breaks and is whole again come within a few frames, not in one
        String gem=code("gem.vert");double quick=number("float quick=([\\d.]+)\\*",gem);
        assertTrue(quick>=.045&&quick<=.1,"three to six frames at 60: "+quick);
        assertTrue(gem.contains("float flash=mended*exp(-max(u-WHOLE,0.0)*9.0/slot),snap=breaking*exp(-max(u-BREAK,0.0)*16.0/slot);"));
    }
    /** The number of corners the game draws of each stand's things is what its shader makes of them. */
    @Test void asManyCornersAreDrawnAsTheShadersMake()throws Exception{
        for(var look:OURS){
            var named=new HashMap<String,Integer>();
            var consts=Pattern.compile("const int ([^;]+);").matcher(code(look.key+".vert"));
            while(consts.find())for(String one:split(consts.group(1))){String[] v=one.split("=",2);named.put(v[0].trim(),new Sum(v[1],named).value());}
            assertEquals(named.get("VERTICES"),look.vertices,look.key);
            assertEquals(0,look.vertices%6,"two triangles a piece");
        }
        assertEquals(0,StandAuraLayer.Look.GLITCH.vertices,"nothing goes round the boss");assertNull(StandAuraLayer.Look.GLITCH.key);
        assertEquals("torn.frag",StandAuraLayer.Look.GLITCH.haze());
    }
    private static List<String> split(String s){
        var out=new ArrayList<String>();int deep=0,from=0;
        for(int k=0;k<s.length();k++){char c=s.charAt(k);if(c=='(')deep++;else if(c==')')deep--;else if(c==','&&deep==0){out.add(s.substring(from,k));from=k+1;}}
        out.add(s.substring(from));return out;
    }
    /** A sum of whole numbers and names, with products and brackets. */
    private static final class Sum {
        final String s;final Map<String,Integer> named;int at;
        Sum(String s,Map<String,Integer> named){this.s=s.replace(" ","");this.named=named;}
        int value(){int v=sum();assertEquals(s.length(),at,s);return v;}
        private int sum(){int v=product();while(at<s.length()&&(s.charAt(at)=='+'||s.charAt(at)=='-'))v+=s.charAt(at++)=='+'?product():-product();return v;}
        private int product(){int v=one();while(at<s.length()&&s.charAt(at)=='*'){at++;v*=one();}return v;}
        private int one(){
            if(s.charAt(at)=='('){at++;int v=sum();at++;return v;}
            int from=at;while(at<s.length()&&Character.isLetterOrDigit(s.charAt(at)))at++;
            String n=s.substring(from,at);return n.matches("\\d+")?Integer.parseInt(n):named.get(n);
        }
    }

    // ───────────────────────────── each stand's own ─────────────────────────────

    /** Five hazes made five ways, in five colours, and five things of their own: none the others' in another colour. */
    @Test void everyStandHasItsOwn()throws Exception{
        var hazes=new HashSet<String>();var things=new HashSet<String>();
        for(var look:OURS){
            // (without what they share: the uniforms and the ways to tell how far a body is)
            String own=Files.readString(SHADERS.resolve(look.haze())).replaceAll("//[^\n]*","").replaceAll("vec3\\([\\d., ]+\\)","");
            assertTrue(hazes.add(own.replaceAll("[\\d.]+","")),look+"'s haze is made its own way, not only of other numbers");
            assertTrue(things.add(code(look.key+".vert").replaceAll("[\\d.]+",""))&&things.add(code(look.key+".frag").replaceAll("[\\d.]+","")),look+"'s things");
        }
        assertTrue(Files.readString(SHADERS.resolve("haze_star.frag")).contains("dust of stars"),"a nebula, stars twinkling in it");
        assertTrue(code("star.vert").contains("const int COMETS=2,"),"two comets");
        assertTrue(code("life.vert").contains("const int VINES=2,")&&code("life.vert").contains("FLOWERS=4"),"vines, leaves, flowers");
        assertTrue(code("haze_gem.frag").contains("cross(B-A,C-A)"),"flat facets");
        assertTrue(code("gem.vert").contains("bool broken=u>=BREAK&&u<WHOLE;"),"diamonds that break and are mended");
        assertTrue(code("thread.vert").contains("STRANDS=2,")&&code("thread.vert").contains("vec2 wings(float t)"),"threads of two strands, and the butterfly drawn with one");
        assertTrue(code("haze_crimson.frag").contains("float two=step(hash(floor(s/(2.0*CELL))+vec2(5.1,2.7)),0.26),size=CELL*(1.0+two);"),"light built of squares");
        assertTrue(code("crimson.vert").contains("const int HOURS=12,")&&code("crimson.vert").contains("float now=hand()"),"the dial of a clock, and its hand");
    }
    /** (2.191.0, 2.193.0: "색이 칙칙해") Their colours are full ones, none is white, and each stand's is its own. */
    @Test void theirColoursAreFullAndTheirOwnAndNoneIsWhite()throws Exception{
        var hues=new HashMap<String,Double>();var light=new HashMap<String,Double>();
        // (the nebula goes from blue violet to rose violet, from place to place: the middle of the two)
        for(String[] one:new String[][]{{"haze_star.frag","full=mix\\(vec3\\(([\\d.]+),([\\d.]+),([\\d.]+)\\),vec3\\(([\\d.]+),([\\d.]+),([\\d.]+)\\),hue\\)","violet"},{"haze_life.frag","gold=vec3\\(([\\d.]+),([\\d.]+),([\\d.]+)\\)","gold"},
                {"haze_gem.frag","full=mix\\(vec3\\(([\\d.]+),([\\d.]+),([\\d.]+)\\)","pink"},{"haze_thread.frag","azure=vec3\\(([\\d.]+),([\\d.]+),([\\d.]+)\\)","blue"},
                {"haze_crimson.frag","scarlet=vec3\\(([\\d.]+),([\\d.]+),([\\d.]+)\\)","crimson"}}){
            var m=find(one[1],code(one[0]));double r=Double.parseDouble(m.group(1)),g=Double.parseDouble(m.group(2)),b=Double.parseDouble(m.group(3));
            if(m.groupCount()==6){r=(r+Double.parseDouble(m.group(4)))/2;g=(g+Double.parseDouble(m.group(5)))/2;b=(b+Double.parseDouble(m.group(6)))/2;}
            double top=Math.max(r,Math.max(g,b)),least=Math.min(r,Math.min(g,b));
            assertTrue(top>=.99&&(top-least)/top>=.65,one[2]+": full and vivid, not dull and not pale: "+m.group());
            hues.put(one[2],hue(r,g,b));light.put(one[2],.2126*r+.7152*g+.0722*b);
            var all=Pattern.compile("vec3\\(([\\d.]+),([\\d.]+),([\\d.]+)\\)").matcher(Files.readString(SHADERS.resolve(one[0])));
            while(all.find())assertTrue(Math.min(Double.parseDouble(all.group(1)),Math.min(Double.parseDouble(all.group(2)),Double.parseDouble(all.group(3))))<=.90,"white is no tone of a haze: "+all.group());
        }
        for(var a:hues.entrySet())for(var b:hues.entrySet())if(!a.getKey().equals(b.getKey())){
            double d=Math.abs(a.getValue()-b.getValue());d=Math.min(d,360-d);
            // (crimson lies nearest to Crazy Diamond's pink, but is half as light)
            double darker=Math.min(light.get(a.getKey()),light.get(b.getKey()))/Math.max(light.get(a.getKey()),light.get(b.getKey()));
            assertTrue(d>=35||d>=28&&darker<.55,a.getKey()+" and "+b.getKey()+" are "+d+" degrees apart");
        }
    }
    private static double hue(double r,double g,double b){
        double top=Math.max(r,Math.max(g,b)),least=Math.min(r,Math.min(g,b)),d=top-least;
        double h=top==r?(g-b)/d:top==g?2+(b-r)/d:4+(r-g)/d;return (h*60+360)%360;
    }
    /** Crazy Diamond's restoration mode turns all of it yellow, the haze and the diamonds; no other stand's turns. */
    @Test void onlyCrazyDiamondsTurns()throws Exception{
        for(var look:OURS)for(String file:new String[]{look.haze(),look.key+".frag"})
            assertEquals(look==StandAuraLayer.Look.GEM,Files.readString(SHADERS.resolve(file)).replaceAll("//[^\n]*","").contains(",Turned)"),file);
    }

    // ───────────────────────────── never on a body, never over a face ─────────────────────────────

    /**
     * (User request: no white edge on the bodies. 2.223.0, user request: "응 둘 다 고쳐줘", to whether the white by a stand's
     * chest as its basic attack struck should be made less white) The haze is laid nowhere on a stand or a user: not on what is
     * seen of them, nor where one is hidden by something before it or seen through another. The masks share the scene's depth
     * and leave out what is hidden, so a part of a body hidden and ringed by the rest of it is a hole in them, which the light
     * filled; the bodies are drawn once more whole, against no depth, and it keeps out of those too.
     */
    @Test void theHazeIsNowhereOnABody()throws Exception{
        String shared=code("haze.glsl");
        assertTrue(shared.contains("return (1.0-a)*(1.0-b)*(1.0-smoothstep(0.02,0.08,texture(MaskF,texCoord).a))*within();"),"out of the two and of all the bodies whole");
        for(var look:OURS){
            String c=code(look.haze());int main=c.indexOf("void main(){");
            assertTrue(c.indexOf("float keep=outside();if(keep<=0.004)discard;",main)<main+20,look.haze()+" asks that first");
            String end=c.substring(c.indexOf("float cover=",main));
            for(String line:end.split("\n")){
                String t=line.trim();
                if(t.startsWith("float cover=")||t.startsWith("vec3 rgb=")||t.startsWith("float star=")){
                    if(t.startsWith("float cover=")||t.startsWith("float star="))assertTrue(t.contains("strong*keep;"),look.haze()+": "+t);
                    else assertTrue(t.endsWith("strong*keep;"),look.haze()+": "+t);
                }
            }
        }
        String layer=layer();
        int pass=layer.indexOf("target(fullFbo,w,h);RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT,");
        assertTrue(pass>0,"drawn into a framebuffer of their own, cleared first");
        int bodies=layer.indexOf("for(var b:bearers)if(b.kind()!=GLOW)body(mc,c,b.body(),1f,delta,masks);",pass);
        assertTrue(bodies>pass&&bodies<pass+200,"then the stands and their users, solid however faint their aura (a stand coming out, see-through, "
            +"in front of its user while its aura is faint: a mask as faint as the aura filled the hole only in part, and the user's legs glowed)");
        assertTrue(layer.contains("fullTex=texture(w,h,GL11.GL_RGBA8);fullFbo=framebuffer(fullTex,true);"),"against no depth: every part of them drawn, in any order");
        assertFalse(layer.contains("attachDepth(fullFbo"),"not the screen's depth either");
        assertTrue(layer.contains("bind(6,fullTex);")&&layer.contains("p.i(\"MaskF\",6);"),"laid on the screen with the rest");
        assertTrue(layer.contains("if(fullFbo!=0)GlStateManager._glDeleteFramebuffers(fullFbo);if(fullTex!=0)TextureUtil.releaseTextureId(fullTex);"),"and let go of with the rest");
    }
    /**
     * What a graphics card may leave undone is not asked of it: a power of what may be below zero, or a step from the greater
     * to the smaller (the software these are filmed with does both, and some cards answer with nothing at all).
     */
    @Test void nothingInTheShadersIsLeftUndefined()throws Exception{
        var never=java.util.Set.of("glow","gas","left","u"); // 0 to 1, each clamped where it is made
        for(var look:OURS)for(String file:List.of(look.haze(),look.key+".vert",look.key+".frag")){
            String c=code(file);
            for(int i=c.indexOf("pow(");i>=0;i=c.indexOf("pow(",i+1)){
                int depth=0,k=i+4;for(;depth>0||c.charAt(k)!=',';k++){if(c.charAt(k)=='(')depth++;else if(c.charAt(k)==')')depth--;}
                String base=c.substring(i+4,k);
                assertTrue(base.startsWith("max(")||never.contains(base),file+": a power of "+base);
            }
            var step=java.util.regex.Pattern.compile("smoothstep\\((-?[\\d.]+),(-?[\\d.]+),").matcher(c);
            while(step.find())assertTrue(Double.parseDouble(step.group(1))<Double.parseDouble(step.group(2)),file+": "+step.group());
            // (2.234.0: and what is left of a whole number below zero is anything at all: King Crimson's dial lacked the five
            // hours nearest to a camera behind it) only of what counts from zero up
            var left=java.util.regex.Pattern.compile("([\\w)/*]+)%").matcher(c);
            while(left.find())assertTrue(left.group(1).matches("gl_VertexID|n|i|j|c|m|h|part|i\\*3|c/6|cell|cell/16|n/2\\)|n/BITS\\)|1\\)|c-12\\*BLOCKS\\)/6"),file+": what is left of "+left.group(1));
            assertFalse(c.replace("(part-1)%4","").matches("(?s).*-\\s*[\\w.]+\\)+%.*"),file+": what is left of a difference");
        }
        assertTrue(code("star.frag").contains("left=max(1.0-s,0.0);")&&code("life.frag").contains("float u=clamp(at.x,0.0,1.0)"));
        // (a facet's own number is its place in the pattern's; by where it has drifted to, it changed every other second, and its size and colour with it)
        assertTrue(code("haze_gem.frag").contains("float own=hash(who+19.7);"));
    }
    /**
     * A light fading out over the plain sky draws no lines where the screen's colour goes down a step (a thin line round Crazy
     * Diamond's soft light was seen so): laid with a grain finer than a step (haze.glsl's lay), what a few pixels together
     * show is nearer to the light as it is.
     */
    @Test void itFadesOutOverTheSkyWithoutLines()throws Exception{
        for(var look:OURS)assertTrue(code(look.haze()).trim().endsWith("lay(rgb,cover);\n}"),look.haze()+" is laid with the grain");
        assertTrue(code("haze.glsl").contains("grain=fract(52.9829189*fract(dot(gl_FragCoord.xy,vec2(0.06711056,0.00583715))));"));
        assertTrue(code("haze.glsl").contains("fragColor=vec4(rgb,a)*max(0.0,1.0+(3.0*grain-1.5)/255.0/max(a,1.0/255.0));"));
        double plain=0,grained=0;double light=1.0,sky=178/255.0;
        for(int x=8;x<592;x++){
            double was=0,is=0;
            for(int dx=-3;dx<=3;dx++)for(int y=0;y<7;y++){
                double px=x+dx+.5,py=y+.5,a=.03*Math.exp(-px/110),true_=255*(light*a+sky*(1-.7*a));
                double g=px*.06711056+py*.00583715;g=52.9829189*(g-Math.floor(g));g-=Math.floor(g);
                double k=Math.max(0,1+(3*g-1.5)/255/Math.max(a,1/255.0));
                was+=(Math.round(255*(light*a+sky*(1-.7*a)))-true_)/49;is+=(Math.round(255*(light*a*k+sky*(1-.7*a*k)))-true_)/49;
            }
            plain=Math.max(plain,Math.abs(was));grained=Math.max(grained,Math.abs(is));
        }
        assertTrue(plain>.4,"the steps alone stand out by half a level: "+plain);assertTrue(grained<.27,"the grain breaks them: "+grained);
    }
    private static String layer()throws Exception{return Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/client/stand/StandAuraLayer.java"),StandardCharsets.UTF_8);}
    /** A stand's and its user's masks are their own, all of them emptied each time, and the nearer pair is laid over the further. */
    @Test void eachStandIsDrawnOnItsOwnTheFurthestFirst()throws Exception{
        String layer=layer();
        assertTrue(layer.contains("wrapped.sort((a,b)->Double.compare(b.away,a.away));"));
        int mask=layer.indexOf("private static void mask(");String m=layer.substring(mask,layer.indexOf("\n    }",mask));
        assertTrue(m.contains("RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT")&&!m.contains("only("),"a limb out of the last one's box is not left in it");
        int each=layer.indexOf("for(var g:wrapped){\n                // the masks");assertTrue(each>0);
        int haze=layer.indexOf("haze(g,main.fbo",each),things=layer.indexOf("things(g,main.fbo",each);
        assertTrue(haze>each&&things>haze,"its haze, then what goes round the bodies in it, before the next");
    }

    // what goes round the bodies: their places, as the shaders work them out (things.glsl)
    private static double smooth(double a,double b,double x){double t=Math.max(0,Math.min(1,(x-a)/(b-a)));return t*t*(3-2*t);}
    private static double mix(double a,double b,double t){return a+(b-a)*t;}
    private static double shape(double h){return mix(mix(mix(.52,.66,smooth(0,.38,h)),1,smooth(.45,.70,h)),.52,smooth(.80,.96,h));}
    private static double[] beside(double[] size,double round,double h,double off){
        double a=round*2*Math.PI,r=shape(Math.max(0,Math.min(1,h)));
        return new double[]{Math.cos(a)*(size[1]*r+off),h*size[0],Math.sin(a)*(size[2]*mix(1,r,.5)+off)};
    }
    private static double[] size(StandAuraLayer.Look look,int role){return role==0?new double[]{look.height,look.wide,look.deep}:new double[]{1.85,.50,.28};}
    /** Where a face is: up from {@code chin} of a body's height, as wide as a head. */
    private static final double HEAD=.27;
    private static void clear(String what,double[] p,double chin){
        assertFalse(p[2]>0&&Math.abs(p[0])<HEAD&&p[1]>chin,what+" passes before the face: "+p[0]+", "+p[1]+", "+p[2]);
    }
    /** The chin of a stand and of a user, from the feet (blocks: the stands' heads are at 24 of their models' units, and they hang a little higher still; a player's at 24 of its own, drawn .9375 as big). */
    private static double chin(int role){return role==1?1.40:1.50;}

    /** None of them ever passes before a stand's or its user's face, wherever the camera is: as high as a head they go behind it or beside it. */
    @Test void nothingPassesBeforeAFace()throws Exception{
        String t=code("things.glsl");
        // (the places below are the shaders')
        assertTrue(t.contains("return mix(mix(mix(0.52,0.66,smoothstep(0.0,0.38,h)),1.0,smoothstep(0.45,0.70,h)),0.52,smoothstep(0.80,0.96,h));"));
        assertTrue(t.contains("return vec3(cos(a)*(Size.y*r+off),h*Size.x,sin(a)*(Size.z*mix(1.0,r,0.5)+off));"));
        assertTrue(t.contains("float aside(float round,float h){return h<0.60?round:0.42+0.66*fract(round);}"));
        String star=code("star.vert"),life=code("life.vert"),gem=code("gem.vert"),thread=code("thread.vert");
        // the stars beside a body, the motes, the butterfly
        assertTrue(star.contains("p=beside(aside(own,h),h,0.09+0.15*hash("));
        for(double h=.60;h<=1.1;h+=.02)for(double u=0;u<=1;u+=.02)for(int role=0;role<2;role++){
            double[] s=size(StandAuraLayer.Look.STAR,role);clear("a star",beside(s,.42+.66*u,h,.09),chin(role));
        }
        assertTrue(life.contains("vec3 p=beside(hash(float(n)+220.0,g)>0.44?0.42+0.66*own:"));
        assertTrue(life.contains("float h=mix(0.02,0.75,hash(float(n)+220.0,g))+0.34*u;"));
        // (a mote that starts lower than .44 of the way may be before the body: how high it ends)
        assertTrue((mix(.02,.75,.44)+.34)*StandAuraLayer.Look.LIFE.height<=chin(0),"a mote before the body is out before the chin");
        assertTrue(thread.contains("vec3 mid=beside(0.44+0.46*own+0.16*fly+0.02*sin(TAU*turn(80.0)),"),"the butterfly flies beside the body or behind it");
        // the comets
        var ring=find("p=k==0\\?pitch\\(roll\\(p,(-?[\\d.]+)\\),(-?[\\d.]+)\\):pitch\\(roll\\(p,(-?[\\d.]+)\\),(-?[\\d.]+)\\);\\s*p=yaw\\(p,([\\d.]+)\\*sin\\(",star);
        var high=find("return p\\+vec3\\(0\\.0,Size\\.x\\*\\(k==0\\?([\\d.]+):([\\d.]+)\\),0\\.0\\);",star);
        var wide=find("vec3 p=vec3\\(cos\\(a\\*TAU\\)\\*\\(Size\\.y\\+([\\d.]+)\\),0\\.0,sin\\(a\\*TAU\\)\\*\\(Size\\.z?y?\\+([\\d.]+)\\)\\);",star);
        for(int k=0;k<2;k++)for(int role=0;role<2-k;role++)for(double a=0;a<1;a+=.005)for(double w=-1;w<=1;w+=.1){
            double[] s=size(StandAuraLayer.Look.STAR,role);
            double[] p={Math.cos(a*2*Math.PI)*(s[1]+Double.parseDouble(wide.group(1))),0,Math.sin(a*2*Math.PI)*(s[1]+Double.parseDouble(wide.group(2)))};
            double roll=Double.parseDouble(ring.group(1+2*k)),pitch=Double.parseDouble(ring.group(2+2*k)),yaw=w*Double.parseDouble(ring.group(5));
            p=new double[]{Math.cos(roll)*p[0]-Math.sin(roll)*p[1],Math.sin(roll)*p[0]+Math.cos(roll)*p[1],p[2]};
            p=new double[]{p[0],Math.cos(pitch)*p[1]-Math.sin(pitch)*p[2],Math.sin(pitch)*p[1]+Math.cos(pitch)*p[2]};
            p=new double[]{Math.cos(yaw)*p[0]+Math.sin(yaw)*p[2],p[1],-Math.sin(yaw)*p[0]+Math.cos(yaw)*p[2]};
            p[1]+=s[0]*Double.parseDouble(high.group(1+k));
            // (with the head's star round it)
            clear("a comet",new double[]{p[0],p[1]+.2,p[2]},chin(role));
        }
        // the vines, their leaves and flowers: up to the shoulders, nothing over a head from any side
        assertTrue(life.contains("float r=0.75+dir*(0.17-1.50*(1.0-s));")&&life.contains("vec3 p=beside(r,mix(0.0,0.64,s),0.070+0.030*sin(")&&life.contains("p.y-=0.075*sin(TAU*r);"));
        for(int role=0;role<2;role++)for(int dir=-1;dir<=1;dir+=2)for(double s=0;s<=1;s+=.002){
            double r=.75+dir*(.17-1.50*(1-s));double[] z=size(StandAuraLayer.Look.LIFE,role),p=beside(z,r,mix(0,.64,s),.05);
            p[1]-=.075*Math.sin(2*Math.PI*r);
            assertTrue(p[1]<chin(role),"a vine ends at the shoulders: "+p[1]);
            clear("a vine",new double[]{p[0],p[1]+.12,p[2]},chin(role));
        }
        // (its last flower, a tenth of a block from its middle to its edge, on a shoulder: beside the head, not over it)
        assertTrue(life.contains("float s=(float(m)+0.95)/(float(FLOWERS)+0.05)"));
        for(int role=0;role<2;role++)for(int dir=-1;dir<=1;dir+=2){
            double s=3.95/4.05,r=.75+dir*(.17-1.50*(1-s)),x=beside(size(StandAuraLayer.Look.LIFE,role),r,.64*s,.04)[0];
            assertTrue(Math.abs(x)-.1>.25,"beside the head, a quarter of a block to its side: "+x);
        }
        // the diamonds: as high as the head they go to and fro behind it
        assertTrue(gem.contains("float h=mix(0.08,0.96,(float(i)+0.5+0.5*(o-0.5))/many);")&&gem.contains("if(h>0.58)r=0.75+0.30*sin("));
        for(int role=0;role<2;role++)for(double h=0;h<=1;h+=.01)for(double w=-1;w<=1;w+=.05){
            double r=h>.58?.75+.30*w:.25;double[] p=beside(size(StandAuraLayer.Look.GEM,role),r,h,.13);
            clear("a diamond",new double[]{p[0],p[1]+.045+.125,p[2]},chin(role));
        }
        // the threads
        assertTrue(thread.contains("float rounds=mix(1.2,1.75,hash(float(i)+5.0));")&&thread.contains("float r=0.75+0.07*sin(TAU*(turn(5.0+2.0*float(i))+o))-dir*rounds*pow(max(1.0-s,0.0),1.45);")
            &&thread.contains("float h=mix(-0.01,1.07,s)+0.030*sin(")&&thread.contains("p.y-=0.09*sin(TAU*r+0.8*(o-0.5));"));
        for(int role=0;role<2;role++)for(double rounds:new double[]{1.2,1.4,1.6,1.75})for(int dir=-1;dir<=1;dir+=2)for(double sway=-1;sway<=1;sway+=.5)for(double s=0;s<=1;s+=.002){
            double r=.75+.07*sway-dir*rounds*Math.pow(1-s,1.45);double[] p=beside(size(StandAuraLayer.Look.THREAD,role),r,mix(-.01,1.07,s),.05);
            p[1]-=.09*Math.sin(2*Math.PI*r);
            clear("a thread",new double[]{p[0],p[1]+.03,p[2]},chin(role));
        }
        // King Crimson's dial: about the waist, wherever it sways to, in a flare too; and the blocks coming away
        String crimson=code("crimson.vert");
        var tilt=find("return pitch\\(roll\\(p,([\\d.]+)\\+([\\d.]+)\\*sin\\(TAU\\*turn\\(11\\.0\\)\\)\\),([\\d.]+)\\+([\\d.]+)\\*sin\\(TAU\\*turn\\(17\\.0,0\\.3\\)\\)\\);",crimson);
        double waist=number("vec3 out_\\(vec3 p\\)\\{vec3 m=vec3\\(0\\.0,Size\\.x\\*([\\d.]+),0\\.0\\);",crimson),flare=1+number("return m\\+p\\*mix\\(0\\.35,1\\.0,Here\\)\\*\\(1\\.0\\+([\\d.]+)\\*Flare\\);",crimson);
        double out=number("const float R=([\\d.]+),",crimson),band=number("BAND=([\\d.]+);",crimson);
        for(int role=0;role<2;role++)for(double w=-1;w<=1;w+=.25)for(double a=0;a<1;a+=.01){
            double[] s=size(StandAuraLayer.Look.CRIMSON,role);double far=s[1]+out,roll=Double.parseDouble(tilt.group(1))+w*Double.parseDouble(tilt.group(2)),pitch=Double.parseDouble(tilt.group(3))+w*Double.parseDouble(tilt.group(4));
            double x=Math.cos(a*2*Math.PI)*far,z=Math.sin(a*2*Math.PI)*far,y=Math.cos(pitch)*Math.sin(roll)*x-Math.sin(pitch)*z;
            double top=s[0]*waist+(y+band+.035)*flare,foot=s[0]*waist+(y-band-.035)*flare;
            assertTrue(top<chin(role)-.1,"the dial is well below the chin: "+top);assertTrue(foot>.25,"and clear of the ground: "+foot);
        }
        assertTrue(out<=1/3.0,"no further than a third of a block from the shoulders: "+out);
        assertTrue(crimson.contains("float low=mix(0.02,0.78,b),rise=0.24*(0.6+0.8*c),h=low+rise*u;")&&crimson.contains("vec3 p=beside(aside(a,low+rise),h,0.02+0.24*u*(0.4+c));"),"a block keeps to its own side of the head all its way up");
        for(double b=0;b<=1;b+=.05)for(double c=0;c<=1;c+=.1)for(double u=0;u<=1;u+=.05)for(double a=0;a<1;a+=.02)for(int role=0;role<2;role++){
            double from=mix(.02,.78,b),rise=.24*(.6+.8*c),h=from+rise*u,round=from+rise<.60?a:.42+.66*a;
            clear("a block",beside(size(StandAuraLayer.Look.CRIMSON,role),round,h,.02+.24*u*(.4+c)),chin(role));
        }
    }

    // ───────────────────────────── King Crimson's clock (2.234.0) ─────────────────────────────

    /** Its clock as crimson.glsl and crimson.vert have it. */
    private static final class Dial {
        static final double LAPS=24,LAP=10,SKIPPED=4,WHIRL=.50;
        final double clock,seed;double cut=StandAuraLayer.NEVER;
        Dial(double seconds,double seed){clock=((seconds%StandAuraLayer.PERIOD)+StandAuraLayer.PERIOD)%StandAuraLayer.PERIOD/StandAuraLayer.PERIOD;this.seed=seed;}
        /** (its stand erased time itself so many seconds ago) */
        Dial(double seconds,double seed,double cut){this(seconds,seed);this.cut=cut;}
        double turn(){double x=clock*LAPS+seed;return x-Math.floor(x);}
        double lap(int ago){return (Math.floor(clock*LAPS+seed)%LAPS-ago+LAPS)%LAPS;}
        double gone(int ago){return 1+(lap(ago)*5)%7;}
        double since(int ago){return (turn()+ago-gone(ago)/(12-SKIPPED))*LAP;}
        double hand(){return turn()*(12-SKIPPED)+(since(0)<0?0:SKIPPED);}
        double shock(){double a=since(0),b=since(1);return Math.max(Math.max(smooth(-.10,.05,a)*Math.exp(-1.7*Math.max(a,0)),Math.exp(-1.7*Math.max(b,0))),smooth(-.10,.05,cut)*Math.exp(-1.7*Math.max(cut,0)));}
        static double mod(double x,double y){return x-y*Math.floor(x/y);}
        double stood(double ago){double x=clock*LAPS+seed-ago/LAP,u=(x-Math.floor(x))*(12-SKIPPED),g=1+mod(mod(Math.floor(x),LAPS)*5,7);return u+(u<g?0:SKIPPED);}
        double whirled(){double x=Math.max(0,Math.min(1,cut/WHIRL+1));return x*x;}
        double ahead(double hour){return mod(hour-stood(cut+WHIRL),12);}
        static double whirl(double far){return WHIRL*(Math.sqrt(far/12)-1);}
        boolean all(){return cut>-WHIRL&&cut<3;}
        static double ease(double x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}
        /** How much of an hour is there (0 to 1). */
        double there(double hour){
            double gone=0,back=1;
            for(int k=0;k<2;k++){
                double t=since(k),h=hour-gone(k);
                if(h>.4&&h<SKIPPED-.4){if(t<.8){gone=ease((t+.88-.09*h)/.55);back=1;}else{gone=0;back=Math.min(back,ease((t-1.30-.17*h)/.50));}}
                if(gone>0||back<1)break;
            }
            if(all()){double far=ahead(hour);if(cut<.95)gone=Math.max(gone,ease((cut-whirl(far))/.30));else back=Math.min(back,ease((cut-1.05-.07*far)/.45));}
            return (1-gone)*back;
        }
        double passed(double hour){
            double b=0;
            for(int k=0;k<2;k++){
                double h=hour-gone(k),t=(turn()+k-(hour-(h>SKIPPED?SKIPPED:0))/(12-SKIPPED))*LAP;
                if(h>0&&h<SKIPPED)t=since(k);
                if(h<.4||h>SKIPPED-.4)b=Math.max(b,smooth(0,.07,t)*Math.exp(-Math.max(t,0)));
            }
            if(all()){double t=cut-whirl(ahead(hour));b=Math.max(b,smooth(0,.07,t)*Math.exp(-2*Math.max(t,0)));}
            return b;
        }
        /** How much of the haze is gone so high beside the body (blocks from its middle). */
        double erased(double y){return Math.max(goneBy(since(0),y),goneBy(cut,y));}
        static double goneBy(double t,double y){
            double front=y-(-1.5+4.1*smooth(0,.90,t));
            return t>0&&t<1.5?(1-smooth(0,.06,front))*smooth(-.80,-.10,front):0;
        }
    }
    /** That Dial is what the shaders say. */
    @Test void itsClockIsAsTheShadersHaveIt()throws Exception{
        String g=code("crimson.glsl"),v=code("crimson.vert"),h=code("haze_crimson.frag");
        for(String line:new String[]{"const float LAPS=24.0,LAP=10.0,SKIPPED=4.0;","float lap(float ago){return mod(round_(24.0,Seed)-ago+LAPS,LAPS);}","float gone(float ago){return 1.0+mod(lap(ago)*5.0,7.0);}",
                "float since(float ago){return (turn(24.0,Seed)+ago-gone(ago)/(12.0-SKIPPED))*LAP;}","float hand(){return turn(24.0,Seed)*(12.0-SKIPPED)+(since(0.0)<0.0?0.0:SKIPPED);}",
                "return max(max(smoothstep(-0.10,0.05,a)*exp(-1.7*max(a,0.0)),exp(-1.7*max(b,0.0))),smoothstep(-0.10,0.05,Cut)*exp(-1.7*max(Cut,0.0)));",
                "float u=turn(24.0,Seed-ago/LAP)*(12.0-SKIPPED),g=1.0+mod(round_(24.0,Seed-ago/LAP)*5.0,7.0);","return u+(u<g?0.0:SKIPPED);","const float WHIRL=0.50;",
                "float whirled(){float x=clamp(Cut/WHIRL+1.0,0.0,1.0);return x*x;}","float ahead(float hour){return mod(hour-stood(Cut+WHIRL),12.0);}","float whirl(float far){return WHIRL*(sqrt(far/12.0)-1.0);}"})assertTrue(g.contains(line),line);
        for(String line:new String[]{"if(h>0.4&&h<SKIPPED-0.4)e=t<0.8?vec2(ease((t+0.88-0.09*h)/0.55),1.0):vec2(0.0,min(e.y,ease((t-1.30-0.17*h)/0.50)));","if(e.x>0.0||e.y<1.0)break;",
                "float h=hour-gone(float(k)),t=(turn(24.0,Seed)+float(k)-(hour-(h>SKIPPED?SKIPPED:0.0))/(12.0-SKIPPED))*LAP;","if(h>0.0&&h<SKIPPED)t=since(float(k));",
                "if(h<0.4||h>SKIPPED-0.4)b=max(b,smoothstep(0.0,0.07,t)*exp(-max(t,0.0)));",
                "e=Cut<0.95?vec2(max(e.x,ease((Cut-whirl(far))/0.30)),e.y):vec2(e.x,min(e.y,ease((Cut-1.05-0.07*far)/0.45)));","float now=hand()+12.0*whirled(),",
                "if(Cut>-WHIRL&&Cut<3.0){float t=Cut-whirl(ahead(hour));b=max(b,smoothstep(0.0,0.07,t)*exp(-2.0*max(t,0.0)));}"})assertTrue(v.contains(line),line);
        for(String line:new String[]{"float front=y-(-1.5+4.1*smoothstep(0.0,0.90,t));","return (t>0.0&&t<1.5)?(1.0-smoothstep(0.0,0.06,front))*smoothstep(-0.80,-0.10,front):0.0;","float erased=max(gone_by(since(0.0),q.y),gone_by(Cut,q.y));"})assertTrue(h.contains(line),line);
        assertEquals(StandAuraLayer.PERIOD,Dial.LAPS*Dial.LAP,1e-9,"a round of the hand is ten seconds");
    }
    /**
     * Some hours are erased in every round of the hand, never XII; the hand goes on evenly but for that one leap over them
     * and stands in none of them; they are gone when it leaps, and there again before it is round.
     */
    @Test void timeIsErasedInEveryRoundOfTheHand(){
        for(double seed:new double[]{0,.137,.5,.99}){
            double last=new Dial(0,seed).hand();int leaps=0;var where=new HashSet<Double>();
            for(int f=1;f<=60*StandAuraLayer.PERIOD;f++){
                var d=new Dial(f/60.0,seed);double now=d.hand(),step=now-last;if(step<-6)step+=12;
                if(step>1){leaps++;where.add(d.gone(0));assertEquals(Dial.SKIPPED,step,.02,"it leaps over four hours");}
                else assertEquals(.8/60,step,1e-6,"else it goes evenly");
                assertTrue(d.gone(0)>=1&&d.gone(0)+Dial.SKIPPED<=11,"XII is always there");
                double in=now-d.gone(0);assertFalse(in>1e-6&&in<Dial.SKIPPED-.02,"it stands in the time erased");
                double t=d.since(0);
                if(t>=0&&t<1.2)for(int h=1;h<4;h++)assertTrue(d.there(d.gone(0)+h)<.03,"gone as it leaps over them: "+d.there(d.gone(0)+h));
                last=now;
            }
            assertEquals(24,leaps,1);assertEquals(7,where.size(),"now here, now there");
            // most of the time the whole of the dial is there to see
            int whole=0,all=0;
            for(double s=0;s<StandAuraLayer.PERIOD;s+=.05){var d=new Dial(s,seed);boolean every=true;for(int h=0;h<12;h++)every&=d.there(h)>.5;all++;if(every)whole++;}
            assertTrue(whole>all*.72&&whole<all*.9,"whole for "+(double)whole/all+" of the time");
        }
    }
    /** All of it comes and goes over several frames, at the end of a round and of the clock as well. */
    @Test void whatIsErasedGoesAndComesBackSmoothly(){
        for(double seed:new double[]{0,.137,.62}){
            for(double hour=0;hour<12;hour+=1/6.0){
                var d=new Dial(-1/60.0,seed);double there=d.there(hour),passed=d.passed(hour);
                for(int f=0;f<=60*(StandAuraLayer.PERIOD+3);f++){
                    d=new Dial(f/60.0,seed);double a=d.there(hour),b=d.passed(hour);
                    assertTrue(Math.abs(a-there)<.06,"hour "+hour+" by "+(a-there)+" in a frame at "+f/60.0);
                    // (its light comes in four frames as the hand passes it, and dies down slowly)
                    assertTrue(b-passed<.36&&passed-b<.03,"its light by "+(b-passed)+" at "+f/60.0+", hour "+hour);
                    there=a;passed=b;
                }
            }
            for(double y=-1.4;y<=1.7;y+=.1){
                double e=new Dial(-1/60.0,seed).erased(y),k=new Dial(-1/60.0,seed).shock();
                for(int f=0;f<=60*(StandAuraLayer.PERIOD+3);f++){
                    var d=new Dial(f/60.0,seed);double now=d.erased(y),s=d.shock();
                    // (the front of it runs up the body in half a second: a place is emptied in a frame or so, and fills again over several)
                    assertTrue(e-now<.26,"the haze comes back by "+(e-now)+" in a frame at "+f/60.0+", "+y);
                    assertTrue(Math.abs(s-k)<.2,"the shock by "+(s-k));
                    e=now;k=s;
                }
                assertEquals(0,new Dial(0,seed).erased(9),1e-9);
            }
        }
    }
    /**
     * As King Crimson erases time itself (its act at rest) the hand whirls once round the whole dial, every hour crumbles as it
     * is passed, nothing of the dial is left as time is gone, and all of it stands there again before the act is over; over
     * several frames each, whenever it is and wherever the hand was (the end of its round, and of the clock, as well).
     */
    @Test void asItErasesTimeItselfTheWholeClockBreaks()throws Exception{
        double last=CrimsonIdle.LENGTHS[CrimsonIdle.ERASE]-CrimsonIdle.GONE_FROM;
        assertTrue(CrimsonIdle.GONE_FROM>Dial.WHIRL+.05,"the whirl begins within the act");assertTrue(last>2.6,"and all of it is there again well before its end");
        // (no moment at which the hand would stand on an hour to the last digit: there the hour is the first to go or the last)
        for(double seed:new double[]{.0011,.137,.62})for(double at=.0173;at<30;at+=.3719)for(double from:new double[]{at,StandAuraLayer.PERIOD-2+at*.1}){
            double whirled=0,shock=new Dial(from-.6,seed,-.6).shock();var there=new double[72];var passed=new double[72];var gone=new double[32];
            for(int k=0;k<72;k++){var d=new Dial(from-.6,seed,-.6);there[k]=d.there(k/6.0);passed[k]=d.passed(k/6.0);}
            for(int f=1;f<=60*3.8;f++){
                double cut=-.6+f/60.0;var d=new Dial(from+cut,seed,cut);var plain=new Dial(from+cut,seed);
                double w=d.whirled();assertTrue(w>=whirled&&(w-whirled)*12<.85,"the hand goes round once, "+(w-whirled)*12+" hours in a frame");whirled=w;
                assertTrue(Math.abs(d.shock()-shock)<.2);shock=d.shock();
                for(int k=0;k<72;k++){
                    double a=d.there(k/6.0),b=d.passed(k/6.0);
                    assertTrue(Math.abs(a-there[k])<.09,"hour "+k/6.0+" by "+(a-there[k])+" in a frame, "+cut);assertTrue(b-passed[k]<.36&&passed[k]-b<.05,"its light by "+(b-passed[k])+", "+cut);
                    if(cut>=.30&&cut<=1.05)assertTrue(a<1e-6,"nothing of the dial is left: "+a);
                    if(cut<=-Dial.WHIRL||cut>=2.4)assertEquals(plain.there(k/6.0),a,1e-6,"as if it had never been, at "+cut);
                    there[k]=a;passed[k]=b;
                }
                for(int k=0;k<32;k++){double now=d.erased(-1.4+k*.1);assertTrue(gone[k]-now<.26,"the light comes back by "+(gone[k]-now));gone[k]=now;}
            }
            assertEquals(1,whirled,1e-9);
        }
        // the figure tells its aura when: the moment its body is on the other side of what it erased; no other act does, nor a figure at rest
        var look=new dev.sangwoo.celestialfall.stand.KingCrimsonLook();assertEquals(StandAuraLayer.NEVER,CrimsonFigure.cut(look));
        for(int act=0;act<CrimsonIdle.LENGTHS.length;act++){
            look.act=act;look.into=CrimsonIdle.GONE_FROM+.25f;
            assertEquals(act==CrimsonIdle.ERASE?.25f:StandAuraLayer.NEVER,CrimsonFigure.cut(look),1e-5,CrimsonIdle.NAMES[act]);
        }
        assertTrue(StandAuraLayer.NEVER<-60);
        String layer=layer();
        assertTrue(layer.contains("p.f(\"Cut\",b.cut());")&&layer.contains("p.f(\"Cut\",g.one().cut());"),"both its light and its dial are told");
    }
    /**
     * (2.234.0, user request: "나 자러갈거니까 킹크림슨 아우라 까지 만들어놔 질문은 하지 말고") King Crimson's figure
     * is wrapped in it (a user's stand has its own: CrimsonPresence), wherever what it does at rest has its body glide, and no other stand's figure in anything.
     */
    @Test void itsFigureIsWrappedInItAndNoOthersIs()throws Exception{
        var stands=Path.of("src/main/java/dev/sangwoo/celestialfall/client/stand");int figures=0;
        try(var files=Files.list(stands)){for(var f:(Iterable<Path>)files::iterator){
            String s=Files.readString(f);
            if(s.contains("Bearer.figure(")){figures++;assertEquals("KingCrimsonRenderer.java",f.getFileName().toString());}
        }}
        assertEquals(1,figures);
        String renderer=Files.readString(stands.resolve("KingCrimsonRenderer.java")),presence=Files.readString(stands.resolve("StandPresence.java"));
        assertTrue(presence.contains("KingCrimsonRenderer.bearers(bearers);"));
        assertTrue(renderer.contains("WorldRenderEvents.START.register(c->SHOWN.clear());"),"those drawn this frame alone");
        assertTrue(renderer.contains("if(!StandAuraLayer.masking)SHOWN.add(new Shown(e,look.alpha,CrimsonFigure.flare(e,delta,look),CrimsonFigure.cut(look),off));"),"not once more as it is drawn into the masks");
        assertTrue(renderer.contains("!s.body().isInvisible()&&!StandTimeStop.stopped(s.body())"));
        // wherever a body is asked for, it is where it has glided to
        String layer=layer();int from=layer.indexOf("Vec3d at(float delta){return body.getLerpedPos(delta).add(off);}");assertTrue(from>0);
        assertFalse(layer.substring(0,from).contains("body().getLerpedPos(")||layer.substring(from+70).contains("body().getLerpedPos("),"every place of a body is its own at()");
    }

    /**
     * And whichever way the two are looked at: what would lie before either's face on the screen (the stand's thread by its
     * user's cheek, a mote on an eye) is not drawn there, both faces known to everything that goes round either.
     */
    @Test void nothingLiesBeforeEitherFaceOnTheScreen()throws Exception{
        String t=code("things.glsl");
        assertTrue(t.contains("float clear(vec3 v){return smoothstep(0.5,1.3,length(v))*(1.0-before(v,FaceA))*(1.0-before(v,FaceB));}"));
        var m=find("return face\\.w\\*smoothstep\\(face\\.z-([\\d.]+),face\\.z-([\\d.]+),v\\.z\\)\\*\\(1\\.0-smoothstep\\(([\\d.]+),([\\d.]+),length\\(d\\)\\*max\\(-face\\.z,0\\.0\\)\\)\\);",t);
        double behind=Double.parseDouble(m.group(1)),in=Double.parseDouble(m.group(3)),out=Double.parseDouble(m.group(4));
        // (a head is half a block across: .25 to its side, .35 to its corner)
        assertTrue(in>=.33&&in<=.36,"all of the face: "+in);assertTrue(out<=.5,"no further than a quarter of a block round it: "+out);
        assertTrue(behind<=.4,"what goes behind the head is hidden by the head alone: "+behind);
        // each of the five's things ask it, and no other way of fading at the camera is left
        for(String n:new String[]{"star","life","gem","thread","crimson"}){
            String v=code(n+".vert");int drawn=v.split("what=[0-9]",-1).length-1,asked=v.split("clear\\(",-1).length-1;
            assertTrue(asked>=2||n.equals("gem")&&asked==1,n+" asks "+asked);assertTrue(drawn>0);
        }
        // a face shows from before it and from its side; not from behind
        assertEquals(1,StandAuraLayer.faces(1),1e-6);assertEquals(1,StandAuraLayer.faces(.05f),1e-4);
        assertEquals(0,StandAuraLayer.faces(-.35f),1e-6);assertEquals(0,StandAuraLayer.faces(-1),1e-6);
        float last=0;for(float k=-1;k<=1;k+=.01f){float f=StandAuraLayer.faces(k);assertTrue(f>=last&&f-last<.05f,"it comes and goes smoothly");last=f;}
        // the middle of a stand's face: over its chin, half its head higher
        assertEquals(1.50+.25,StandAuraLayer.STAND_FACE,.03);
    }

    // ───────────────────────────── it lies still as the camera goes round, and what is before it hides it ─────────────────────────────

    /** The way to a stand from the camera, all it has turned: it never jumps as the camera goes round and round. */
    @Test void itsPatternGoesByAsTheCameraGoesRound(){
        for(int dir=-1;dir<=1;dir+=2){
            float[] last={0,0};double before=0;
            for(int f=1;f<=2000;f++){
                double way=dir*f*.05;float now=(float)Math.atan2(Math.sin(way),Math.cos(way));
                double all=StandAuraLayer.turned(last,now);
                assertEquals(dir*.05,all-before,2e-4,"the same step on, over the end of an angle too");before=all;
            }
            assertEquals(dir*100,before,.05,"sixteen times round");
        }
        assertTrue(StandAuraLayer.LIES>.2&&StandAuraLayer.LIES<.8,"it lies about as far out as the haze does");
    }
    /** What stands before the two of them by more than BEFORE hides their haze; the ground at their feet does not cut it. */
    @Test void whatStandsBeforeThemHidesTheirHaze(){
        var projection=new Matrix4f().perspective((float)Math.toRadians(70),16/9f,.05f,512);
        float last=-1;
        for(double away=.05;away<200;away*=1.3){float d=StandAuraLayer.depth(projection,away);assertTrue(d>=0&&d<=1&&d>last,"deeper as it is further: "+d+" at "+away);last=d;}
        assertTrue(StandAuraLayer.BEFORE>.6&&StandAuraLayer.BEFORE<1.5,"a body's own arms and the ground at its feet are nearer than that");
    }
    @Test void everyStandAndItsUserHaveTheirOwnNumber(){
        var seen=new HashSet<Float>();
        for(int k=0;k<200;k++){float s=StandAuraLayer.seed(new java.util.UUID(k*7919L,k));assertTrue(s>=0&&s<1);seen.add(s);}
        assertTrue(seen.size()>150,"no two move together: "+seen.size());
        var id=java.util.UUID.fromString("00000000-0000-0000-0000-00000000002a");assertEquals(StandAuraLayer.seed(id),StandAuraLayer.seed(id),0);
    }

    // ───────────────────────────── what stayed as it was ─────────────────────────────

    /** X Chara the boss's torn glow (2.137.0, asked for as it is) and the sky blue of a cutscene's skill (2.65.0). */
    @Test void theBossesGlowAndTheSkyBlueAreAsTheyWere()throws Exception{
        String torn=code("torn.frag");
        assertTrue(torn.contains("mix(vec3(0.34,0.13,0.78),vec3(0.58,0.32,1.0),heat)"),"its violet");
        assertTrue(torn.contains("floor(GlitchTime*14.0)"),"torn 14 times a second");
        assertTrue(torn.contains("vec3(1.0,0.25,0.84),0.7")&&torn.contains("vec3(0.2,0.92,1.0),0.6"),"split pink and cyan");
        String sky=code("sky.frag");
        assertTrue(sky.contains("vec3 sky=vec3(0.45,0.84,1.0),pale=vec3(0.84,0.97,1.0);")&&sky.contains("return vec4(col,0.26*out1+0.2*out2);"));
        float[] last=StandAuraLayer.flow(0);
        for(int f=1;f<=60*60;f++){
            float[] now=StandAuraLayer.flow(f/60.0);
            for(int k=0;k<now.length;k++){
                assertTrue(now[k]>=0&&now[k]<1,"layer "+k+" at "+now[k]);
                // wrapping from 1 back to 0 is no jump on the tiling noise
                float d=now[k]-last[k];if(d<-.5f)d+=1;
                assertTrue(d>0&&d<.05f,"layer "+k+" moves "+d+" in a frame");
            }
            last=now;
        }
    }
}
