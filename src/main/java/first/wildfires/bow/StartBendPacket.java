package first.wildfires.bow;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 服务端通知客户端开始本轮压弯，或结束小游戏。
 *
 * <p>带过去的三个数：
 * <ul>
 *   <li>{@code round} —— 第几次压弯（1~3），决定指针速度；0 关闭 HUD</li>
 *   <li>{@code dry} —— 是不是没浸水的干木（决定绿区宽度）</li>
     *   <li>{@code temperature} —— 本轮开始时的温度，用来同步弧形区域</li>
 * </ul>
 */
public class StartBendPacket {

    public static final int END_ROUND = 0;

    private final int round;
    private final boolean dry;
    private final double temperature;

    public StartBendPacket(int round, boolean dry, double temperature) {
        this.round = round;
        this.dry = dry;
        this.temperature = temperature;
    }

    public static void encode(StartBendPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.round);
        buf.writeBoolean(packet.dry);
        buf.writeDouble(packet.temperature);
    }

    public static StartBendPacket decode(FriendlyByteBuf buf) {
        return new StartBendPacket(buf.readVarInt(), buf.readBoolean(), buf.readDouble());
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(this::updateHud);
        context.setPacketHandled(true);
    }

    @OnlyIn(Dist.CLIENT)
    private void updateHud() {
        if (round == END_ROUND) {
            BowBendClient.clear();
        } else {
            BowBendClient.start(round, dry, temperature);
        }
    }
}
