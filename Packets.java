package com.example.orbital.net;

import com.example.orbital.OrbitalMod;
import com.example.orbital.Weapon;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.math.Vec3d;

import java.util.UUID;

public final class Packets {

    /** S2C: начался удар. from — глаза стрелка (для луча наведения). */
    public record StrikeStart(int strikeId, UUID owner, Vec3d target, Vec3d from, Weapon weapon) implements CustomPayload {
        public static final Id<StrikeStart> ID = new Id<>(OrbitalMod.id("strike_start"));
        public static final PacketCodec<RegistryByteBuf, StrikeStart> CODEC =
                PacketCodec.of(StrikeStart::write, StrikeStart::read);

        private void write(RegistryByteBuf buf) {
            buf.writeVarInt(strikeId);
            buf.writeUuid(owner);
            writeVec(buf, target);
            writeVec(buf, from);
            buf.writeEnumConstant(weapon);
        }

        private static StrikeStart read(RegistryByteBuf buf) {
            return new StrikeStart(buf.readVarInt(), buf.readUuid(), readVec(buf), readVec(buf),
                    buf.readEnumConstant(Weapon.class));
        }

        @Override
        public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** C2S: катсцена у клиента закончилась или пропущена. */
    public record CutsceneEnd(int strikeId) implements CustomPayload {
        public static final Id<CutsceneEnd> ID = new Id<>(OrbitalMod.id("cutscene_end"));
        public static final PacketCodec<RegistryByteBuf, CutsceneEnd> CODEC =
                PacketCodec.of((value, buf) -> buf.writeVarInt(value.strikeId),
                        buf -> new CutsceneEnd(buf.readVarInt()));

        @Override
        public Id<? extends CustomPayload> getId() { return ID; }
    }

    private static void writeVec(RegistryByteBuf buf, Vec3d v) {
        buf.writeDouble(v.x);
        buf.writeDouble(v.y);
        buf.writeDouble(v.z);
    }

    private static Vec3d readVec(RegistryByteBuf buf) {
        return new Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(StrikeStart.ID, StrikeStart.CODEC);
        PayloadTypeRegistry.playC2S().register(CutsceneEnd.ID, CutsceneEnd.CODEC);
    }

    private Packets() {}
}
