package sokol;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record ActionPayload(int action) implements CustomPayload {
    public static final Id<ActionPayload> ID = new Id<>(Identifier.of("sokol", "action"));
    public static final PacketCodec<RegistryByteBuf, ActionPayload> CODEC =
            PacketCodec.tuple(PacketCodecs.VAR_INT, ActionPayload::action, ActionPayload::new);
    public Id<? extends CustomPayload> getId() { return ID; }
}
