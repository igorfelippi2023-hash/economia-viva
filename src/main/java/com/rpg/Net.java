package com.rpg;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.packet.CustomPayload;

public final class Net {
    public record Hud(int level, int xp, int mana, int maxMana, String role) implements CustomPayload {
        public static final CustomPayload.Id<Hud> ID = new CustomPayload.Id<>(RpgMod.id("hud"));
        public static final PacketCodec<RegistryByteBuf, Hud> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, Hud::level, PacketCodecs.VAR_INT, Hud::xp,
            PacketCodecs.VAR_INT, Hud::mana, PacketCodecs.VAR_INT, Hud::maxMana,
            PacketCodecs.STRING, Hud::role, Hud::new);
        public Id<? extends CustomPayload> getId() { return ID; }
    }
    public record Ability() implements CustomPayload {
        public static final CustomPayload.Id<Ability> ID = new CustomPayload.Id<>(RpgMod.id("ability"));
        public static final PacketCodec<RegistryByteBuf, Ability> CODEC = PacketCodec.unit(new Ability());
        public Id<? extends CustomPayload> getId() { return ID; }
    }
}
