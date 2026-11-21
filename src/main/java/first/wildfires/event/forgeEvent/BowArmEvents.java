package first.wildfires.event.forgeEvent;

import first.wildfires.Wildfires;
import first.wildfires.bow.BowArmItem;
import first.wildfires.bow.BowBendServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Set;
import java.util.WeakHashMap;

/**
 * 弓臂的世界事件。
 *
 * <ul>
 *   <li><b>掉落物泡水</b> → 浸水（第 1 期）</li>
 *   <li><b>掉落物接触油</b> → 浸油</li>
 *   <li><b>弓臂过热</b> → 标记烤焦或烧毁</li>
 * </ul>
 *
 * <h2>为什么要自己维护一个集合</h2>
 *
 * <p>这些事原版<b>都没有对应的物品钩子</b>。所有 {@code Item} 回调都是围绕
 * 「玩家拿着它做了什么」展开的，没有一个是「这个物品作为掉落物泡在水里 / 在火边」时被调用的。
 *
 * <p>所以只能在 tick 事件里扫。用 {@link WeakHashMap} 的键集合记住哪些实体是弓臂：
 * 实体被移除后自动从集合里消失，不用手动清理（手动清理要监听实体移除，容易漏，漏了就是内存泄漏）。
 *
 * <h2>★ 只在服务端做</h2>
 *
 * <p>客户端也会 tick 实体。如果两边都改 NBT，会出现「客户端以为变了、服务端没变」的分裂。
 */
@Mod.EventBusSubscriber(modid = Wildfires.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BowArmEvents {

    /**
     * 正在跟踪的弓臂掉落物。
     *
     * <h2>★ 2026-11-18 性能修复</h2>
     *
     * <p>老大反馈 TPS 掉得很厉害。本鲸查到自己这段有两个真问题：
     *
     * <ol>
     *   <li><b>每 tick、每个玩家</b>都调 {@code getEntitiesOfClass(±48格)} ——
     *       这是个 96×96×96 的立方体，会遍历里面<b>所有已加载区块</b>的实体表。
     *       20 个玩家 × 20 次/秒 = 每秒 400 次大范围扫描。</li>
     *   <li>{@code WeakHashMap} 只加不删：物品被捡走/销毁后，
     *       要等 GC 回收弱引用才从集合里消失。期间每 tick 都在对死实体做判断。</li>
     * </ol>
     *
     * <p>修法：
     * <ul>
     *   <li><b>每 20 tick（1 秒）才扫一次</b> —— 泡水/浸油不需要毫秒级响应</li>
     *   <li><b>扫描半径从 48 降到 16</b> —— 玩家扔东西总是扔在自己脚边</li>
     *   <li><b>每次扫描先清理失效实体</b>（{@code isRemoved} 或不在世界里的）</li>
     *   <li>集合改成普通 HashSet，靠自己的清理维持，行为可控</li>
     * </ul>
     */
    private static final Set<ItemEntity> TRACKED = new java.util.HashSet<>();

    /** 每多少 tick 重新扫一次掉落物（20 = 1 秒）。 */
    private static final int SCAN_INTERVAL = 20;

    /** 扫描半径（格）。扔在地上的弓臂离玩家很近，16 足够。 */
    private static final double SCAN_RADIUS = 16.0D;

    private BowArmEvents() {
    }

    /**
     * 掉落物定期 tick：泡水 / 浸油 / 烤坏判定。
     */
    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (event.level.isClientSide()) {
            return;
        }
        if (!(event.level instanceof ServerLevel serverLevel)) {
            return;
        }

        // ★ 性能：每秒才扫一次，不是每 tick
        if (serverLevel.getGameTime() % SCAN_INTERVAL != 0) {
            return;
        }

        // ① 先清掉已经失效的（被捡走、销毁、换维度）
        TRACKED.removeIf(e -> e == null || e.isRemoved() || e.level() != serverLevel);

        // ② 只扫玩家脚边一个小范围
        for (net.minecraft.world.entity.player.Player player : serverLevel.players()) {
            net.minecraft.world.phys.AABB area = player.getBoundingBox().inflate(SCAN_RADIUS);
            for (ItemEntity itemEntity : serverLevel.getEntitiesOfClass(ItemEntity.class, area)) {
                if (itemEntity.getItem().getItem() instanceof BowArmItem) {
                    TRACKED.add(itemEntity);
                }
            }
        }

        // ③ 处理跟踪中的
        TRACKED.removeIf(itemEntity -> {
            if (itemEntity == null || itemEntity.isRemoved()) {
                return true;
            }
            BowArmItem.tickHeatDamage(itemEntity);
            BowArmItem.tickInWater(itemEntity);
            BowArmItem.tickInOil(itemEntity);
            return false;
        });
    }

    /**
     * 玩家每 tick：手持弓臂靠近热源 → 升温。
     *
     * <h2>★ 2026-11-18 移除「手持自动晒干」</h2>
     *
     * <p>老大原话：「{@code wildfires:bow_arm} 的自动在手里干燥这个设定也去掉，他会一直加」。
     *
     * <p>原因：原来的 {@code tickDrying} 每 tick 都往 NBT 里 {@code putInt} 累加，
     * 只要玩家白天站在露天、包里揣着浸过油的弓臂，这个数字就一直在变 ——
     * 物品 NBT 每 tick 变动会触发客户端同步，表现就是「一直加」。
     *
     * <p>现在晒干只能靠 {@code firmalife:drying_mat}（晒干垫），走配方那条路。
     */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (event.player.level().isClientSide()) {
            return;
        }
        if (!(event.player instanceof ServerPlayer player)) {
            return;
        }
        BowBendServer.onPlayerTick(player);

        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!(stack.getItem() instanceof BowArmItem)) {
                continue;
            }
            // 烤坏判定（手持时也一样，2026-11-17 补）
            BowArmItem.tickHeatDamageHeld(stack);
        }
    }

    /** 玩家登出时清掉压弯会话。 */
    @SubscribeEvent
    public static void onPlayerLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        BowBendServer.onPlayerLeave(event.getEntity().getUUID());
    }
}
