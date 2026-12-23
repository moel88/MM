package dev.sangwoo.celestialfall.stand;

import net.minecraft.network.PacketByteBuf;

/**
 * What the hands and the eyes of a player King Crimson's H has caught were at in one tick of their client's (2.240.0,
 * KingCrimsonEpitaph; client.stand.CrimsonDelay tells it as it is done): their body does it EPITAPH_DELAY ticks later, and
 * till then it is what is known of their future (EpitaphForecast).
 *
 * @param tick     their client's tick
 * @param bits     what is held down as it ends ({@link #JUMP}…{@link #LOCK}) and what was pressed in it ({@link #DASH}), or
 *                 that nothing told before it will be done ({@link #VOID}: a screen of theirs took their keys)
 * @param forward  the keys they walk with: 1 forward, -1 back
 * @param side     1 left, -1 right
 * @param yaw      the way their camera looks
 * @param shoulder how far to its right it stands, and {@code distance} how far back (blocks)
 * @param presses  how often the attack key went down in it
 * @param downs    the skill keys that went down in it (a bit for each code of engine.SkillKeys), and {@code ups} those that went up
 * @param body     how their body goes as it ends (which has come there with the same word): what the rest of it is reckoned from
 */
public record EpitaphWill(int tick,int bits,int forward,int side,float yaw,float pitch,float shoulder,float distance,int presses,int downs,int ups,Body body) {
    public static final int JUMP=1,ATTACK=2,USE=4,GUARD=8,RUN=16,DASH=32,LOCK=64,VOID=128;

    /** How a body goes: its motion (blocks a tick), the way it faces, whether it stands on the ground and whether something bars its way, and the pace it has just now (its speed, as Minecraft has it). */
    public record Body(float vx,float vy,float vz,float yaw,boolean ground,boolean barred,float pace){
        static final Body NONE=new Body(0,0,0,0,true,false,.1f);
        private boolean sound(){return fair(vx,5)&&fair(vy,8)&&fair(vz,5)&&Float.isFinite(yaw)&&fair(pace,2);}
        private static boolean fair(float v,float most){return Float.isFinite(v)&&Math.abs(v)<=most;}
    }

    public boolean has(int bit){return (bits&bit)!=0;}
    public boolean down(int code){return (downs>>code&1)!=0;}
    public boolean up(int code){return (ups>>code&1)!=0;}
    /** Whether they mean to go somewhere. */
    public boolean walks(){return forward!=0||side!=0;}
    /** The same with nothing pressed in it: what was held down before anything of it was told. */
    EpitaphWill before(){return new EpitaphWill(tick,bits&~(DASH|VOID),forward,side,yaw,pitch,shoulder,distance,0,0,0,body);}
    /** The same with no key at all: the eyes alone. */
    EpitaphWill still(){return new EpitaphWill(tick,bits&LOCK,0,0,yaw,pitch,shoulder,distance,0,0,0,body);}

    public void write(PacketByteBuf b){
        b.writeVarInt(tick);b.writeByte(bits);b.writeByte(forward);b.writeByte(side);b.writeFloat(yaw);b.writeFloat(pitch);b.writeFloat(shoulder);b.writeFloat(distance);
        b.writeByte(presses);b.writeShort(downs);b.writeShort(ups);
        b.writeFloat(body.vx);b.writeFloat(body.vy);b.writeFloat(body.vz);b.writeFloat(body.yaw);b.writeByte((body.ground?1:0)|(body.barred?2:0));b.writeFloat(body.pace);
    }
    /** As a client told it, or null if it is nothing a client of ours would. */
    public static EpitaphWill read(PacketByteBuf b){
        int tick=b.readVarInt(),bits=b.readUnsignedByte(),forward=b.readByte(),side=b.readByte();float yaw=b.readFloat(),pitch=b.readFloat(),shoulder=b.readFloat(),distance=b.readFloat();
        int presses=b.readUnsignedByte(),downs=b.readUnsignedShort(),ups=b.readUnsignedShort();
        float vx=b.readFloat(),vy=b.readFloat(),vz=b.readFloat(),faces=b.readFloat();int stands=b.readUnsignedByte();
        var body=new Body(vx,vy,vz,faces,(stands&1)!=0,(stands&2)!=0,b.readFloat());
        if(tick<0||Math.abs(forward)>1||Math.abs(side)>1||!Float.isFinite(yaw)||!Float.isFinite(pitch)||!Float.isFinite(shoulder)||!Float.isFinite(distance)||!body.sound())return null;
        return new EpitaphWill(tick,bits,forward,side,(float)EpitaphMind.turn(yaw),Math.max(-90,Math.min(90,pitch)),Math.max(-2,Math.min(2,shoulder)),Math.max(0,Math.min(16,distance)),presses,downs,ups,body);
    }
}
