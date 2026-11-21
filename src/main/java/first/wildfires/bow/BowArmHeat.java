package first.wildfires.bow;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * 弓臂的温度规则。
 *
 * <h2>老大 2026-11-17 定的数值</h2>
 *
 * <table border="1">
 *   <tr><th>项</th><th>值</th><th>含义</th></tr>
 *   <tr><td>压弯门槛</td><td><b>无</b></td><td>任意温度都能开始，温度只影响小游戏区域</td></tr>
 *   <tr><td>烤焦温度</td><td><b>700 °C</b></td><td>第一次过热烤焦，冷却后再过热会烧毁</td></tr>
 *   <tr><td>小游戏冷却</td><td><b>20 °C/秒</b></td><td>压弯过程中持续降温</td></tr>
 *   <tr><td>黑区消失</td><td><b>200 °C</b></td><td>黑区从 80% 线性收窄到 0</td></tr>
 *   <tr><td>正常区域</td><td><b>400 °C</b></td><td>绿区恢复到干燥/浸水的正常宽度</td></tr>
 * </table>
 *
 * <h2>★ 温度只改变风险，不再阻止开始</h2>
 *
 * <p>0 °C 仍可开始，但小游戏会出现 80% 的黑色断裂区；黑区在 200 °C 消失，
 * 绿区从 200 °C 开始恢复，400 °C 达到正常宽度。温度降到 0 °C 后保持在 0，
 * 不会因此自动退出小游戏。
 */
public final class BowArmHeat {

    /** 过热锁存状态重新允许下一次过热判定的温度。 */
    public static final double OVERHEAT_RESET_TEMPERATURE = 400.0D;

    /** 触发过热判定的温度。 */
    public static final double BURN_TEMPERATURE = 700.0D;

    /** 小游戏里的降温速度（度/秒）。 */
    public static final double COOLING_PER_SECOND = 20.0D;

    /** 每 tick（1/20 秒）降多少度。 */
    public static final double COOLING_PER_TICK = COOLING_PER_SECOND / 20.0D;

    /** 可读的温度提示。 */
    public static Component describe(double temperature) {
        if (temperature >= BURN_TEMPERATURE) {
            return Component.translatable("wildfires.bow_arm.heat.burning")
                .withStyle(ChatFormatting.RED);
        }
        return Component.translatable(temperature >= BowBendGame.NORMAL_ZONE_TEMPERATURE
            ? "wildfires.bow_arm.heat.bendable" : "wildfires.bow_arm.heat.tooCold")
            .withStyle(temperature >= BowBendGame.NORMAL_ZONE_TEMPERATURE
                ? ChatFormatting.GOLD : ChatFormatting.GRAY);
    }

    private BowArmHeat() {
    }
}
