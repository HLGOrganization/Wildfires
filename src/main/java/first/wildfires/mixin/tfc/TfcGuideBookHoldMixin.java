package first.wildfires.mixin.tfc;

import com.mojang.logging.LogUtils;
import first.wildfires.jei.QuestKeybindTable;
import net.dries007.tfc.compat.patchouli.PatchouliClientEventHandler;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 把 TFC 的「鼠标悬停物品 → 圆形进度条填满 → 打开群峦手册」改成「→ 打开 Slate 任务」。
 *
 * <p><b>真正的入口在这里，不在 JEI。</b>2026-11-03 查了好几轮才定位到：
 * 玩家说的"长按 3 秒出圆形进度"是 TFC 自己的
 * {@code PatchouliClientEventHandler.renderBookTooltipWithoutBook}：
 * <pre>
 *   lexiconLookupTime += ClientTicker.delta;                 // 每帧累加
 *   drawArc(lexiconLookupTime / 20.0f * 360.0f);             // 画那个圆
 *   if (lexiconLookupTime &gt;= 20.0f) {                        // 满 20 tick
 *       PacketDistributor.SERVER.noArg()
 *           .send(new OpenFieldGuidePacket(pair.getFirst().getId(), page * 2));
 *   }
 * </pre>
 * 开关是 {@code TFCConfig.CLIENT.showGuideBookLinksAlways}（整合包 tfc-client.toml 里 = true）。
 *
 * <p><b>为什么拦 send 而不是取消整个方法</b>：圆形进度条就在这个方法里画。整段取消会让玩家
 * 看见进度条填满却什么也不发生。只替换"最后发出去的那个包"，进度条照常画、照常填满，
 * 填满那一刻打开的是任务——这正是期望的观感。
 *
 * <p><b>物品栈怎么拿到</b>：{@code send} 的第二参数是 {@code OpenFieldGuidePacket}，
 * 里面只有手册 entry id、没有原始物品。所以在方法 HEAD 处先把 {@code event.getItemStack()}
 * 存进静态字段，等同一帧内走到 send 时再查表。
 * TFC 这个方法每帧最多发一次包，所以一个静态字段就够，不需要 ThreadLocal。
 */
@Mixin(value = PatchouliClientEventHandler.class, remap = false)
public class TfcGuideBookHoldMixin {

    private static final Logger WILDFIRES_LOGGER = LogUtils.getLogger();

    /**
     * 本帧正在悬停的物品栈；由 HEAD 注入写入，同一帧内走到 send 时读取。
     *
     * <p>TFC 的 {@code renderBookTooltipWithoutBook} 每次只处理一个悬停物品，
     * 且每帧最多发一次 {@code OpenFieldGuidePacket}，所以一个静态字段就够。
     * 初值用 {@link ItemStack#EMPTY}，查表时会被当作"没命中"从而回落手册。
     */
    @Unique
    private static ItemStack wildfires$hoveredStack = ItemStack.EMPTY;

    @Inject(method = "renderBookTooltipWithoutBook", at = @At("HEAD"))
    private static void wildfires$captureHoveredStack(
        net.minecraftforge.client.event.RenderTooltipEvent.Pre event,
        CallbackInfo ci
    ) {
        ItemStack stack = event.getItemStack();
        // getItemStack() 理论上不会返回 null，但这里不为一个空指针把整条 tooltip 搞崩。
        wildfires$hoveredStack = stack == null ? ItemStack.EMPTY : stack;
    }

    /**
     * 拦 {@code PacketHandler.send(PacketTarget, Object)}，实现
     * <b>「表里有就用我们的任务，没有就打开原来的群峦手册」</b>。
     *
     * <pre>
     *   不是手册包            → 原样转发
     *   OpenFieldGuidePacket  → 查 QuestKeybindTable
     *        命中            → 打开 Slate 任务，不发手册包     ← 优先我们的
     *        没命中          → 原样发手册包（老行为不变）        ← 回落到手册
     *        Slate 抛异常    → 记日志 + 原样发手册包             ← 兜底
     * </pre>
     *
     * <p>所以：<b>映射表是"覆盖"而不是"接管"</b>——没登记的物品，玩家看到的现象和原版完全一样。
     */
    @Redirect(
        method = "renderBookTooltipWithoutBook",
        at = @At(
            value = "INVOKE",
            target = "Lnet/dries007/tfc/network/PacketHandler;send(Lnet/minecraftforge/network/PacketDistributor$PacketTarget;Ljava/lang/Object;)V"
        )
    )
    private static void wildfires$redirectGuidePacket(
        net.minecraftforge.network.PacketDistributor.PacketTarget target,
        Object payload
    ) {
        // ① 不是 TFC 的手册跳转包：不归我们管，原样转发。
        if (!(payload instanceof net.dries007.tfc.network.OpenFieldGuidePacket)) {
            net.dries007.tfc.network.PacketHandler.send(target, payload);
            return;
        }

        // ② 查表：没命中就保持老行为（打开群峦手册）。
        QuestKeybindTable.Entry entry = QuestKeybindTable.lookup(wildfires$hoveredStack);
        if (entry == null) {
            net.dries007.tfc.network.PacketHandler.send(target, payload);
            return;
        }

        // ③ 命中：优先我们的 —— 打开任务，手册包不发。
        try {
            dev.fallingcloud.slate.quests.client.QuestsClient.open(entry.chapter(), entry.quest());
        } catch (Throwable t) {
            // Slate 缺失 / 版本对不上：别让这个功能整个失效，回落成手册跳转。
            WILDFIRES_LOGGER.warn(
                "[wildfires] 悬停跳任务失败（chapter={} quest={}），回落到手册：{}",
                entry.chapter(), entry.quest(), t.toString()
            );
            net.dries007.tfc.network.PacketHandler.send(target, payload);
        }
    }
}
