package dev.nullmod;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Sent from the U-key menu to the (integrated) server. */
public record NullActionPayload(int action) implements CustomPayload {
    public static final int GET_TOTEM = 0;
    public static final int MEMBER_1 = 1;
    public static final int MEMBER_10 = 2;
    public static final int GENERAL = 3;
    public static final int COMMANDER = 4;
    public static final int CLEAR = 5;

    public static final CustomPayload.Id<NullActionPayload> ID =
            new CustomPayload.Id<>(Identifier.of(NullMod.MOD_ID, "action"));

    public static final PacketCodec<RegistryByteBuf, NullActionPayload> CODEC =
            PacketCodec.tuple(PacketCodecs.VAR_INT, NullActionPayload::action, NullActionPayload::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
