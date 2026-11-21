package first.wildfires.bow;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * 客户端这边压弯小游戏的状态。
 *
 * <h2>2026-11-17 老大重新设计的交互</h2>
 *
 * <pre>
 *   手持弓臂 + 按住 Shift  →  准星上方出现悬浮条，指针来回跑
 *   按住时不松              →  条一直在（不会因为"按着 Shift 进来的"就立刻退出）
 *   松开 Shift             →  条消失
 *   右键弓臂               →  开始或判定，且不会触发方块交互
 * </pre>
 *
 * <h2>★ 为什么 Shift 只控制显示</h2>
 *
 * <p>Shift 只控制弧形条是否显示，不参与判定，也不会把右键变成取消键。
 * 会话在完成三轮、命中黑区、超时或玩家不再持有弓臂时结束。
 *
 * <h2>服务和客户端的分工</h2>
 *
 * <ul>
 *   <li><b>服务端</b>：知道「这个玩家正在压弯第几轮」，收到右键包时按自己的时钟算分。</li>
 *   <li><b>客户端</b>：知道「第几轮、是不是干木、开始温度和开始 tick」，用来画指针与温度区域。</li>
 * </ul>
 *
 * <p>★ 两边各自用 {@code level.getGameTime()} 计时，不靠网络传时间戳 ——
 * 传时间戳要被网络延迟影响，而两个客户端和服务端本来就在同一个逻辑帧上。
 */
@OnlyIn(Dist.CLIENT)
public final class BowBendClient {

    /** 一次进行中的压弯（客户端副本）。 */
    public record Session(int round, boolean dry, long startGameTime, double startTemperature) {
    }

    private static Session session;

    private BowBendClient() {
    }

    /** 服务端说可以开始了。 */
    public static void start(int round, boolean dry, double temperature) {
        Minecraft mc = Minecraft.getInstance();
        long now = mc.level == null ? 0L : mc.level.getGameTime();
        session = new Session(round, dry, now, temperature);
    }

    /** 结束（判定完、取消、或服务端说没了）。 */
    public static void clear() {
        session = null;
    }

    public static boolean isActive() {
        return session != null;
    }

    public static Session current() {
        return session;
    }

    /**
     * 这一轮已经过了多少 tick。
     *
     * <p>★ 用 {@code level.getGameTime()} 而不是自己累加 ——
     * 客户端和服务端读的是同一个逻辑时钟，不会越跑越偏。
     */
    public static int elapsedTicks() {
        if (session == null) {
            return 0;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return 0;
        }
        return (int) (mc.level.getGameTime() - session.startGameTime());
    }

    /** 本地估算的当前温度，与服务端相同按每 tick 一度下降。 */
    public static double temperatureAt(float partialTick) {
        if (session == null) {
            return 0.0D;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return session.startTemperature();
        }
        double elapsed = Math.max(0L, mc.level.getGameTime() - session.startGameTime())
            + Math.max(0.0F, Math.min(1.0F, partialTick));
        return Math.max(0.0D, session.startTemperature() - elapsed * BowArmHeat.COOLING_PER_TICK);
    }
}
