package sokol;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record EnergyPayload(int energy) implements CustomPayload {
    public static final Id<EnergyPayload> ID = new Id<>(Identifier.of("sokol", "energy"));
    public static final PacketCodec<RegistryByteBuf, EnergyPayload> CODEC =
            PacketCodec.tuple(PacketCodecs.VAR_INT, EnergyPayload::energy, EnergyPayload::new);
    public Id<? extends CustomPayload> getId() { return ID; }
}
