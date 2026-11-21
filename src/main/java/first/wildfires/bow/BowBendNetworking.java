package first.wildfires.bow;

import first.wildfires.Wildfires;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * 压弯小游戏的网络包。
 *
 * <h2>压弯交互包</h2>
 *
 * <ol>
 *   <li><b>S2C HUD 状态</b>：同步压弯轮次和浸水状态，客户端据此绘制弧形条。</li>
 *   <li><b>C2S 右键</b>：客户端拦截弓臂的普通右键交互，再交给服务端开始或判定。</li>
 * </ol>
 *
 * <h2>★ 判定不在这个包里做</h2>
 *
 * <p>客户端只报「右键了」，不报分数、不报位置。服务端自己记时间、自己算指针在哪，
 * 这样改客户端也拿不到分。
 *
 * <h2>★ 为什么还要带一个 tick 数</h2>
 *
 * <p>客户端从收到 S2C 包那一刻开始绘制指针，服务端也从那一刻开始计时。
 * 两边各跑各的会有一点偏差（网络延迟），这个偏差就是玩家要承受的一部分 ——
 * 但为了让判定公平，服务端<b>信自己记的時間</b>，不信客户端报的时间。
 * 客户端那份 tick 只用于画指针。
 */
public final class BowBendNetworking {

    private static final String PROTOCOL_VERSION = "2";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        ResourceLocation.fromNamespaceAndPath(Wildfires.MODID, "bow_bend"),
        () -> PROTOCOL_VERSION,
        PROTOCOL_VERSION::equals,
        PROTOCOL_VERSION::equals
    );

    private static int packetId = 0;

    private BowBendNetworking() {
    }

    public static void register() {
        CHANNEL.messageBuilder(StartBendPacket.class, packetId++, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(StartBendPacket::encode)
            .decoder(StartBendPacket::decode)
            .consumerMainThread(StartBendPacket::handle)
            .add();

        CHANNEL.messageBuilder(CancelPacket.class, packetId++, NetworkDirection.PLAY_TO_SERVER)
            .encoder(CancelPacket::encode)
            .decoder(CancelPacket::decode)
            .consumerMainThread(CancelPacket::handle)
            .add();

        CHANNEL.messageBuilder(RightClickBendPacket.class, packetId++, NetworkDirection.PLAY_TO_SERVER)
            .encoder(RightClickBendPacket::encode)
            .decoder(RightClickBendPacket::decode)
            .consumerMainThread(RightClickBendPacket::handle)
            .add();
    }

    /** 服务端 → 这个玩家：开界面。 */
    public static void sendStart(ServerPlayer player, int round, boolean dry, double temperature) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
            new StartBendPacket(round, dry, temperature));
    }

    public static void sendRightClick() {
        CHANNEL.sendToServer(new RightClickBendPacket());
    }

    /** 客户端 → 服务端：我按 Shift 取消了。 */
    public static void sendCancel() {
        CHANNEL.sendToServer(new CancelPacket());
    }
}
