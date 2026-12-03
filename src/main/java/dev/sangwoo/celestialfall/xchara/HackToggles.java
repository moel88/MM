package dev.sangwoo.celestialfall.xchara;

import java.util.ArrayDeque;

/**
 * (2.160.0) X Chara's hack (Q, XCharaHack) as its user's client predicts it, apart from the client so it can be checked.
 * A press turns it here at once ({@link #pressed}): the hack as drawn here is the server's (the tracked bit) turned once
 * more for every press on its way. As the bit turns (the server turned it: its answer comes first, the tracked bit at
 * its tick's end), the oldest press on its way is the one it took ({@link #observe}); one the server did not take is
 * dropped ({@link #refused}), the hack drawn as the bit has it again. A turn of the bit with none on its way (the server
 * turned it by itself: its user dead, put away, a press this client left to it) is simply the server's.
 */
public final class HackToggles {
    /** The presses on their way that turned it here, oldest first: their tick here. */
    private final ArrayDeque<Long> pending=new ArrayDeque<>();
    private boolean bit,known;
    /** The tick here of the last press that turned it here (for the server's rate, XCharaRules.HACK_RATE). */
    public long last=Long.MIN_VALUE/2;

    /** The hack as drawn here, the server's tracked bit being {@code bit}. */
    public boolean on(boolean bit){return bit^(pending.size()%2==1);}
    /** A press at {@code here} turned it here. */
    public void pressed(long here){pending.addLast(here);last=here;while(pending.size()>8)pending.removeFirst();}
    /**
     * The server's bit as seen now: if it turned since last seen, the oldest press on its way is the one it took (its
     * tick here returned, to bind it), or none was ({@link Long#MIN_VALUE}: the server's own turn).
     */
    public long observe(boolean bit){
        if(!known){known=true;this.bit=bit;return Long.MIN_VALUE;}
        if(bit==this.bit)return Long.MIN_VALUE;
        this.bit=bit;
        Long here=pending.pollFirst();
        return here==null?Long.MIN_VALUE:here;
    }
    /** The server did not take the press at {@code here} (or never turned the bit for it): it is dropped here. Whether it was on its way. */
    public boolean refused(long here){return pending.removeFirstOccurrence(here);}
    /** Whether a press is on its way. */
    public boolean waiting(){return !pending.isEmpty();}
    public void clear(){pending.clear();known=false;last=Long.MIN_VALUE/2;}
}
