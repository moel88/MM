package dev.sangwoo.celestialfall.client.stand;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The hands and the eyes of a player King Crimson's H has caught, between them and their body (2.240.0, {@link
 * CrimsonDelay}; user request: "적의 공격을 1.5초 지연시키는 방법", "몸 전체가 1.5초 늦게"): what the hands do goes in at one end and
 * comes out for the body at the other as much later as the line is long, every key in its order and as long after the last
 * as it was; and so does the way they look. Nothing here touches the game (CrimsonLineTest runs it): keys are numbers (a
 * mouse button's are below 0), time is this client's ticks and shares of them.
 * <p>
 * A key held down as they are caught stays down for the body until its going up has come through the line; once they are
 * free, {@link #ends} tells what makes the body's keys those of the hands.
 */
final class CrimsonLine {
    /** What was done with a key: up, down, held on (GLFW's own numbers). */
    static final int UP=0,DOWN=1,ON=2;
    /** One thing the hands did: which key (its scan code and what was held with it as the game told of them), what with it, when. */
    record Done(double at,int key,int scan,int action,int mods){}
    /** Where the eyes were at one time: the way the camera looked, how far back and to the right it stood, whether the body faces its way (the shift lock). */
    record Look(double at,float yaw,float pitch,double distance,double shoulder,boolean lock){}

    private final double length;
    private final ArrayDeque<Done> line=new ArrayDeque<>();
    private final ArrayDeque<Look> looks=new ArrayDeque<>();
    /** The keys down in their hands, and those down as their body has them, with their scan codes. */
    private final Map<Integer,Integer> hands=new LinkedHashMap<>(),body=new LinkedHashMap<>();
    private boolean on;

    CrimsonLine(double length){this.length=length;}
    boolean on(){return on;}
    int waiting(){return line.size();}
    boolean down(int key){return hands.containsKey(key);}
    Map<Integer,Integer> hands(){return hands;}
    Map<Integer,Integer> body(){return body;}
    /** What is on its way to the body, in its order. */
    Iterable<Done> line(){return line;}

    /** They are caught: from now on their body has what their hands did as long ago as the line is; until then it goes on as it was. */
    void begins(Look now){
        on=true;line.clear();looks.clear();body.clear();body.putAll(hands);
        if(now!=null)looks.add(now);
    }
    /** Something their hands did (told of every one, caught or not). Returns whether it waits in the line. */
    boolean hand(Done d){
        if(d.action==UP)hands.remove(d.key);else hands.put(d.key,d.scan);
        if(!on)return false;
        line.add(d);return true;
    }
    /** What the body does by {@code now}, in its order; {@code all}: up to that very moment, else only what was done before it. */
    Done next(double now,boolean all){
        var d=line.peekFirst();
        if(d==null||(all?d.at+length>now:d.at+length>=now))return null;
        line.pollFirst();given(d);return d;
    }
    private void given(Done d){if(d.action==UP)body.remove(d.key);else body.put(d.key,d.scan);}
    /** Something else has their keys now (a screen): the body has none of them down, and nothing on its way comes. */
    void lets(){line.clear();hands.clear();body.clear();}
    /** They are free: what is left on its way does not come, and the body's keys are the hands' at once: what must be done for that, in order. */
    List<Done> ends(double now){
        on=false;line.clear();looks.clear();
        var out=new ArrayList<Done>();
        for(var e:body.entrySet())if(!hands.containsKey(e.getKey()))out.add(new Done(now,e.getKey(),e.getValue(),UP,0));
        for(var e:hands.entrySet())if(!body.containsKey(e.getKey()))out.add(new Done(now,e.getKey(),e.getValue(),DOWN,0));
        body.clear();return out;
    }

    /** Where the eyes are now. */
    void looks(Look l){
        if(!on)return;
        var last=looks.peekLast();if(last!=null&&l.at<=last.at)looks.pollLast();
        looks.addLast(l);
    }
    /** Where the eyes were as long before {@code now} as the line is: what the body goes by (null: not known). As they were caught, for as long as the line is. */
    Look look(double now){
        double at=now-length;Look a=null;
        while(!looks.isEmpty()){
            var l=looks.peekFirst();
            if(l.at>at){
                if(a==null)return l;
                looks.addFirst(a);
                double k=(at-a.at)/Math.max(1e-6,l.at-a.at);
                return new Look(at,a.yaw+(float)(turn(l.yaw-a.yaw)*k),a.pitch+(float)((l.pitch-a.pitch)*k),a.distance+(l.distance-a.distance)*k,a.shoulder+(l.shoulder-a.shoulder)*k,a.lock);
            }
            a=looks.pollFirst();
        }
        if(a!=null)looks.addFirst(a);
        return a;
    }
    private static float turn(float degrees){float a=degrees%360;return a>=180?a-360:a<-180?a+360:a;}
}
