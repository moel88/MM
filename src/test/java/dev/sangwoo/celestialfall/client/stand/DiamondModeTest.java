package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonParser;
import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import java.nio.file.Files;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Crazy Diamond's Y, the restoration mode, as it is drawn and heard (2.172.0, user request: "Y스킬을 만들자 모드 전환이고 Y를
 * 누르면 수복 모드로 전환 크레이지 다이아몬드 주변 아우라가 핑크색에서 노란색으로 변하게 … 저 효과음은 모드 전환할때 나오는
 * 효과음"): its switch's sound the user's recording (cut, not changed), heard as it turns; the aura's yellow in the aura's
 * shader; the burst as long as the flare; the piece of its strong punch beating faster and faster over the last of its
 * window, smooth at 60 fps.
 */
class DiamondModeTest {
    static final float FRAME=1/60f;

    @Test void itsSwitchIsTheUsersRecordingCutAsItsToolCutsIt()throws Exception{
        double length=StandTimeStopTest.seconds(DiamondMode.SOUND);
        assertTrue(length>.8&&length<1.2,"the recording from its start to its end (it ends in the middle of the sound): "+length+" s");
        var json=JsonParser.parseString(Files.readString(GoldSoundsTest.ASSETS.resolve("sounds.json"))).getAsJsonObject();
        assertTrue(json.has(DiamondMode.SOUND),"named in sounds.json");
        var tool=Files.readString(java.nio.file.Path.of("tools/stand/cut_diamond_mode.py"));
        assertTrue(tool.contains("NAME = '"+DiamondMode.SOUND+"'"),"the tool that cut it writes it");
    }
    @Test void theAurasYellowIsInItsShaderAndTheBurstIsTheFlaresLength()throws Exception{
        // (2.233.0) its haze's and its diamonds' colours, each going over from pink to yellow
        for(String file:new String[]{"haze_gem.frag","gem.frag"}){
            var frag=Files.readString(GoldSoundsTest.ASSETS.resolve("shaders/aura/"+file));
            var turns=java.util.regex.Pattern.compile("(\\w+)=mix\\(vec3\\(([\\d.]+),([\\d.]+),([\\d.]+)\\),vec3\\(([\\d.]+),([\\d.]+),([\\d.]+)\\),Turned\\)").matcher(frag);
            int seen=0;
            while(turns.find()){
                seen++;
                if(turns.group(1).equals("ice"))continue;
                float g=Float.parseFloat(turns.group(3)),b=Float.parseFloat(turns.group(4)),g2=Float.parseFloat(turns.group(6)),b2=Float.parseFloat(turns.group(7));
                assertTrue(b>g,"pink, its blue over its green: "+turns.group());assertTrue(g2>b2,"yellow, its green over its blue: "+turns.group());
            }
            assertEquals(4,seen,file+": every one of its colours turns");
        }
        assertEquals(DiamondMode.BURST,DiamondModeFx.LIFE,1e-6);
        assertTrue(DiamondMode.TURN<DiamondMode.BURST,"the aura has turned before its burst is over");
        assertTrue(CrazyDiamondRules.MODE_RATE<=2,"no cooldown on Y, only a double press's guard");
    }
    @Test void thePieceBeatsFasterAndFasterOverTheLastOfItsWindowFromNothing(){
        float window=CrazyDiamondRules.WINDOW/20f,from=window-DiamondPunchFx.DUE;
        for(float t=0;t<from;t+=.05f)assertEquals(0,DiamondPunchFx.beat(t),1e-6,"still until the last of its window, at "+t);
        float last=0;int peaks=0;float lastPeak=-1,gap=Float.MAX_VALUE;boolean rising=false;
        for(float t=from;t<=window+.5f;t+=FRAME){
            float b=DiamondPunchFx.beat(t);
            assertTrue(b>=0&&b<=1,"a beat between 0 and 1 at "+t);
            assertTrue(Math.abs(b-last)<.45f,"no jump at 60 fps at "+t+": "+last+" to "+b);
            if(rising&&b<last){
                // a peak: each closer to the last than the one before (faster and faster)
                if(lastPeak>=0){float g=t-lastPeak;assertTrue(g<=gap+FRAME*1.5f,"faster and faster: "+g+" after "+gap);gap=g;}
                lastPeak=t;peaks++;
            }
            rising=b>last;last=b;
        }
        assertTrue(peaks>=5,"it beats a few times over the last "+DiamondPunchFx.DUE+" s: "+peaks);
    }
    @Test void theWaitingPieceWearsAPinkRimThatSwellsWithItsBeat(){
        // faint as it waits, before its beat; at the top of its beats, the faint and all the beat's; never over 1
        float window=CrazyDiamondRules.WINDOW/20f,from=window-DiamondPunchFx.DUE;
        assertEquals(DiamondPunchFx.WAIT_RIM,DiamondPunchFx.waitRim(1,false,0),1e-4f,"faint as it waits");
        assertEquals(0,DiamondPunchFx.waitRim(0,false,0),1e-6,"nothing the moment it lands");
        float top=0,last=DiamondPunchFx.waitRim(from-.1f,false,0);
        for(float t=from-.1f;t<=window;t+=FRAME){
            float w=DiamondPunchFx.waitRim(t,false,0);
            assertTrue(w>=DiamondPunchFx.WAIT_RIM-1e-4f&&w<=1,"between the faint and full at "+t+": "+w);
            assertTrue(Math.abs(w-last)<.35f,"no jump at 60 fps at "+t+": "+last+" to "+w);
            top=Math.max(top,w);last=w;
        }
        assertTrue(top>.9f,"it swells to near full at its beats' tops: "+top);
        // none once called back; giving way to the yellow rim as the restoring light comes over it
        assertEquals(0,DiamondPunchFx.waitRim(window-.2f,true,0),1e-6,"none once called");
        assertEquals(0,DiamondPunchFx.waitRim(1,false,.85f),1e-6,"none under the yellow at its full");
        assertTrue(DiamondPunchFx.waitRim(1,false,.4f)<DiamondPunchFx.WAIT_RIM,"less as the yellow comes");
    }
}
