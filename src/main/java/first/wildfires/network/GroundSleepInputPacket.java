package first.wildfires.network;

import first.wildfires.camping.GroundSleep;
import first.wildfires.network.base.ICustomPacketPayload;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record GroundSleepInputPacket(Action action) implements ICustomPacketPayload {
    public enum Action { BEGIN, CONFIRM, CANCEL }

    public GroundSleepInputPacket(FriendlyByteBuf buffer) {
        this(buffer.readEnum(Action.class));
    }

    public static void send(Action action) {
        new GroundSleepInputPacket(action).sendToServer();
    }

    @Override
    public void encode(FriendlyByteBuf buffer) {
        buffer.writeEnum(action);
    }

    @Override
    public void handle(Supplier<NetworkEvent.Context> context) {
        ServerPlayer player = context.get().getSender();
        if (player != null) {
            switch (action) {
                case BEGIN -> GroundSleep.beginHold(player);
                case CONFIRM -> GroundSleep.confirmHold(player);
                case CANCEL -> GroundSleep.cancelHold(player);
            }
        }
    }
}
