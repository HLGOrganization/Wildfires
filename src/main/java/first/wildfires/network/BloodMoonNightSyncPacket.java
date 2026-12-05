package first.wildfires.network;

import first.wildfires.celestial.BloodMoonNight;
import first.wildfires.network.base.ICustomPacketPayload;
import first.wildfires.register.NetworkPacketRegister;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

public record BloodMoonNightSyncPacket(long forcedStart, boolean extended) implements ICustomPacketPayload {
    public BloodMoonNightSyncPacket(FriendlyByteBuf buffer) {
        this(buffer.readLong(), buffer.readBoolean());
    }

    @Override
    public void encode(FriendlyByteBuf buffer) {
        buffer.writeLong(forcedStart);
        buffer.writeBoolean(extended);
    }

    @Override
    public void handle(Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> BloodMoonNight.acceptClientState(forcedStart, extended));
    }

    public void sendTo(ServerPlayer player) {
        NetworkPacketRegister.Instance.send(PacketDistributor.PLAYER.with(() -> player), this);
    }

    public void sendToAll() {
        NetworkPacketRegister.Instance.send(PacketDistributor.ALL.noArg(), this);
    }
}
