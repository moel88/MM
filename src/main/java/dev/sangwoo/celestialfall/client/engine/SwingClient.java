package dev.sangwoo.celestialfall.client.engine;

import dev.sangwoo.celestialfall.engine.SwingPrediction;
import dev.sangwoo.celestialfall.engine.Swings;
import java.util.ArrayList;
import java.util.List;

/**
 * The characters' basic attacks as this client predicts its own player's (2.158.0, engine.Swings): one {@link Kind}
 * for each character's combo, its machine (the server's very one) run on this client's clock, and the character's own
 * client drawing what it begins. The attack key goes through EngineClient.swing (the press begun here at once, then
 * sent in the engine's input with its number and this client's time); the machine's own turns each tick
 * (EngineClient.tick); the server's word with every answer (EngineClient.server) and with the character's news of each
 * swing (the character's client: {@link Kind#began} and the rest).
 */
public final class SwingClient {
    private SwingClient(){}
    /** What a character's client does for its prediction. */
    public interface Hooks {
        /** Whether the local player's attack key is this character's basic attack now. */
        boolean mine();
        /** Whether the local player may swing now, as far as this client knows (free of a guard, a dash, a blow, a skill of theirs). */
        boolean able();
        /** Sets what the machine needs from outside before a turn (the rush's fists back in the guard, whether the player is free). */
        void prepare(Swings.Machine machine);
        /** Draws a swing the prediction began here now ({@code start}: this client's world tick). */
        void draw(int swing,long start);
        /** Stops a swing drawn here that the server never came to. */
        void stop(int swing,long start);
    }
    /** A character's basic attack as predicted: its machine, the prediction, and its client. */
    public static final class Kind {
        public final String name;public final Swings.Machine machine;public final SwingPrediction prediction;public final Hooks hooks;
        public Kind(String name,Swings.Machine machine,Hooks hooks){
            this.name=name;this.machine=machine;this.hooks=hooks;
            prediction=new SwingPrediction(machine,hooks::stop);
        }
        /** The world tick the machine last took its own turn at (once a tick). */
        private long ticked=Long.MIN_VALUE;
        /**
         * A press here at {@code now}: what it did (a swing begun here is drawn at once). The machine's own turn at
         * {@code now} comes first if it has not been taken yet (a press kept that comes due then begins its swing before
         * the press, as the server takes a press: engine.Swings.Combo.pressed). A character's key may be read before the
         * engine's turn in a client tick, or after the world's clock has gone on in it (2.158.0's multiplayer check: Gold
         * Experience's punches, read at the tick's end, missed a press the server kept for the swing after the kept one).
         */
        int press(long now){
            tick(now);
            hooks.prepare(machine);
            int did=hooks.able()?prediction.press(now):Swings.NOTHING;
            if(did==Swings.STARTED)hooks.draw(machine.swing(),machine.start());
            return did;
        }
        /** The machine's own turn at {@code now}, once a tick (a kept press begins its swing here: drawn), held to the server's word. */
        void tick(long now){
            if(now==ticked)return;
            ticked=now;
            hooks.prepare(machine);
            int begun=prediction.tick(now);
            if(begun>0)hooks.draw(begun,machine.start());
        }
        /** The server began {@code swing} at {@code start} (its clock; the attack ready again at {@code ready} as of then): the start here of the swing drawn here that it is, or SwingPrediction.UPCOMING / NONE. */
        public long began(int swing,long start,long ready,long now){return prediction.began(swing,start,ready,now);}
        public void clear(){prediction.clear();machine.take(0,-1000,false,0);ticked=Long.MIN_VALUE;}
    }
    private static final List<Kind> KINDS=new ArrayList<>();
    /** Registers a character's prediction (as its client starts). */
    public static Kind register(Kind k){KINDS.add(k);return k;}
    /** The local player's basic attack's prediction now (null: bare hands, or none). */
    public static Kind active(){for(var k:KINDS)if(k.hooks.mine())return k;return null;}
    static List<Kind> kinds(){return KINDS;}
}
