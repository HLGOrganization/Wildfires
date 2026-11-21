package first.wildfires.bow;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 客户端 → 服务端：玩家按 Shift 取消了压弯。
 *
 * <p>服务端收到后直接丢掉这次会话，不给分、也不推进进度。
 * 和「超时作废」的区别只是这次是玩家主动放弃的。
 */
public class CancelPacket {

    public CancelPacket() {
    }

    public static void encode(CancelPacket packet, FriendlyByteBuf buf) {
        // 空包
    }

    public static CancelPacket decode(FriendlyByteBuf buf) {
        return new CancelPacket();
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        ServerPlayer player = context.getSender();
        if (player == null) {
            context.setPacketHandled(true);
            return;
        }
        context.enqueueWork(() -> BowBendServer.onPlayerCancelled(player));
        context.setPacketHandled(true);
    }
}
