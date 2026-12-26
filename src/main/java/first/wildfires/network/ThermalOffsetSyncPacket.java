package first.wildfires.network;

import first.wildfires.network.base.ICustomPacketPayload;
import first.wildfires.thermal.ClientThermalState;
import first.wildfires.thermal.CropAir;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Synchronizes local air, radiation, and combined thermal values to one client. */
public record ThermalOffsetSyncPacket(float airTemperature, float radiationOffset,
                                      float effectiveTemperature, CropAir crops) implements ICustomPacketPayload {
    public ThermalOffsetSyncPacket(float air, float radiation, float effective) {
        this(air, radiation, effective, CropAir.EMPTY);
    }

    public ThermalOffsetSyncPacket(FriendlyByteBuf buffer) {
        this(buffer.readFloat(), buffer.readFloat(), buffer.readFloat(), CropAir.decode(buffer));
    }

    @Override
    public void encode(FriendlyByteBuf buffer) {
        buffer.writeFloat(airTemperature);
        buffer.writeFloat(radiationOffset);
        buffer.writeFloat(effectiveTemperature);
        crops.encode(buffer);
    }

    @Override
    public void handle(Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            ClientThermalState.setTargets(airTemperature, radiationOffset, effectiveTemperature);
            CropAir.receive(crops);
        });
    }
}
