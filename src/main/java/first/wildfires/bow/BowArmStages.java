package first.wildfires.bow;

/**
 * 弓臂制作链上各个阶段共用的数据键。
 *
 * <h2>整条链（老大 2026-11-17 定）</h2>
 *
 * <pre>
 *   3 木棍 + 1 胶水  →  未完成弓臂
 *          ↓ 浸水（右键点水 / 丢进水里 / 丢进装满水的大桶）
 *       已浸水的未完成弓臂
 *          ↓ 任意温度手持右键
 *       压弯小游戏 ×3（温度 20 度/秒下降；低温黑区命中会断成 2 根木棍；700 度烤焦）
 *          ↓ 三次都完成
 *       已压弯的弓臂
 *          ↓ 浸油
 *       浸油的弓臂
 *          ↓ 晒干
 *       成品弓
 * </pre>
 *
 * <h2>为什么都用同一个物品 + NBT 阶段</h2>
 *
 * <p>如果每一阶段都注册一个物品（未完成弓臂 / 已浸水弓臂 / 已压弯弓臂 / 浸油弓臂……），
 * 注册表会多出一堆只差一个布尔值的条目，JEI 列表也会被塞满。
 * 用<b>一个物品 + {@code Stage} 字段</b>更干净，而且升级路径天然是线性的。
 *
 * <p>★ 但要注意：Minecraft 的物品堆叠判断（{@code ItemStack.isSameItemSameTags}）
 * 会把 NBT 不同的当成不同栈，所以不同阶段的弓臂不会自动叠在一起 —— 这是我们要的。
 */
public final class BowArmStages {

    /** 未完成弓臂当前走到哪一步。 */
    public enum Stage {
        /** 刚合成出来，仍可直接压弯或晒干。 */
        RAW,
        /** 泡过水，木头软化，可以压弯（小游戏是标准难度）。 */
        SOAKED,
        /** 三次压弯完成。 */
        BENT,
        /** 浸过油。 */
        OILED,
        /** 晒干，可以做成品弓。 */
        DRIED
    }

    // ── NBT 键 ──

    /** 当前阶段，存 {@link Stage} 的 name()。 */
    public static final String KEY_STAGE = "BowStage";

    /**
     * 当前温度（摄氏度）。
     *
     * <p>★ 不复用 TFC 的 {@code HeatCapability}：TFC 的 IHeat 是给「能加热的物品」用的，
     * 它自己有一套升温/降温规则（heat capacity、锻造温度……），
     * 和老大要的「20 度/秒下降、700 度烤焦」并不是一套数。
     * 自己做一套字段，规则完全可控。
     */
    public static final String KEY_TEMPERATURE = "BowTemp";

    /**
     * 压弯进度：已经成功压弯几次（0~3）。
     *
     * <p>每次只会加 1，三次之后就进 {@link Stage#BENT}。
     */
    public static final String KEY_BENDS = "BowBends";


    /**
     * <b>压弯等级 0~9</b>（2026-11-18 老大改的体系）。
     *
     * <p>3 轮小游戏，每轮按命中环给分（红 1 / 黄 2 / 绿 3），<b>三轮相加就是等级</b>。
     * 一次都不压弯 = 0 级。等级决定拉弓时间、力量、耐久，每级 +5%。
     *
     * <p>取代原来那个 0~100 的"品质"字段。

     */
    public static final String KEY_BEND_LEVEL = "BowBendLevel";

    /** 还没被压弯的次数上限。 */
    public static final int REQUIRED_BENDS = 3;

    /** 浸油状态。 */
    public static final String KEY_OILED = "BowOiled";

    public static final String KEY_SOAKED = "BowSoaked";

    /** 防止一次加热越过 700°C 后每刻重复判定。 */
    public static final String KEY_OVERHEAT_LATCHED = "BowOverheatLatched";

    /** 晒干计时（tick）。 */
    public static final String KEY_DRY_TICKS = "BowDryTicks";

    /** 晒干需要的 tick 数（约 1 分钟，白天才计）。 */
    public static final int DRY_TICKS_REQUIRED = 20 * 60;

    // ── 烤制品质（2026-11-17 老大定义） ──

    /**
     * 烤过头了：属性打折，但还能用。
     *
     * <p>老大原话：「overburned 是烤过头了降低一些属性」。
     */
    public static final String KEY_OVERBURNED = "BowOverburned";

    /**
     * 完全烧毁：不能当弓用，但可以当 30 秒 600 度的燃料；再烤会变成 3 个草木灰。
     *
     * <p>老大原话：「burning 这个是烤过头再烤就会变成这个，完全不能用，
     * 但是可以当 30 秒 600 度的燃料，再烤变成 3 个草木灰」。
     */
    public static final String KEY_BURNING = "BowBurning";


    // ── 烤坏的标记读写 ──

    /**
     * 打上「烤过头」标记。
     *
     * <p>2026-11-17 补：这两个标记原来<b>只读不写</b>，
     * 所以 3 号（烧过头的弓臂）和 6 号（烧过头的完成的弓臂）两张图永远显示不出来。
     * 现在由加热事件在温度超过阈值时写入。
     */
    public static void markOverburned(net.minecraft.world.item.ItemStack stack) {
        stack.getOrCreateTag().putBoolean(KEY_OVERBURNED, true);
    }

    /** 打上「烧毁」标记。 */
    public static void markBurning(net.minecraft.world.item.ItemStack stack) {
        stack.getOrCreateTag().putBoolean(KEY_BURNING, true);
    }

    /**
     * 打上「烤过头」标记。
     *
     * <p>2026-11-18 新体系：烤焦<b>不再扣分数</b>，只打标记 ——
     * 属性由 {@link BowStats#multiplier} 在读取时按 -10% 算。
     * 这样同一个弓臂不管检索多少次，结果都一样，不会重复扣。
     */
    public static void applyOverburnPenalty(net.minecraft.world.item.ItemStack stack) {
        stack.getOrCreateTag().putBoolean(KEY_OVERBURNED, true);
    }

    private BowArmStages() {
    }

}
