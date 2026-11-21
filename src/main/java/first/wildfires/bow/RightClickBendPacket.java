package first.wildfires.bow;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 客户端拦截弓臂右键后，请服务端开始或判定压弯。 */
public final class RightClickBendPacket {

    public static void encode(RightClickBendPacket packet, FriendlyByteBuf buf) {
        // 空包：服务端只信当前主手弓臂，不信客户端传来的物品。
    }

    public static RightClickBendPacket decode(FriendlyByteBuf buf) {
        return new RightClickBendPacket();
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        ServerPlayer player = context.getSender();
        if (player != null) {
            context.enqueueWork(() -> BowBendServer.onPlayerRightClick(player));
        }
        context.setPacketHandled(true);
    }
}
