package first.wildfires.jei;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 物品 → Slate 任务 的跳转表。
 *
 * <p><b>起作用的地方</b>：TFC 的「鼠标悬停物品 → 圆形进度条填满 → 打开群峦手册」
 * （{@code PatchouliClientEventHandler.renderBookTooltipWithoutBook}）。
 * 表里有的物品，进度条填满后打开的是任务；表里没有的物品，一切照旧走手册。
 * 详见 {@code mixin/tfc/TfcGuideBookHoldMixin}。
 *
 * <h2>怎么加一条（最常见）</h2>
 * <pre>{@code
 * register("1ef9292a24084ce1", "tfc:ore/normal_native_copper");
 * }</pre>
 * 只要<b>任务 id</b> 和<b>物品 id</b>。章节自动反查，因为任务 id 在整个任务书里唯一。
 *
 * <h2>一个任务挂多个物品</h2>
 * <pre>{@code
 * register("1ef9292a24084ce1",
 *     "tfc:ore/small_malachite",
 *     "tfc:ore/normal_malachite");
 * }</pre>
 *
 * <h2>任务 id / 章节 id 从哪来</h2>
 * {@code config/slate/quests/chapters/*.json}：章节顶层 {@code "id"} 是章节 id，
 * {@code "quests": [...]} 每项的 {@code "id"} 是任务 id。
 * 例：「铜矿」在 {@code chapter_13.json}（金属矿物）里，任务 id = {@code 1ef9292a24084ce1}。
 *
 * <h2>加一个<b>新章节</b>里的任务</h2>
 * 先在该章节的 {@code register} 调用里写明章节 id，用四参版本：
 * <pre>{@code
 * register("chapter_14", "任务id", "物品id");
 * }</pre>
 */
public final class QuestKeybindTable {

    /** 一条跳转规则：哪个物品跳到哪个章节的哪个任务。 */
    public record Entry(ResourceLocation item, String chapter, String quest) {
    }

    private static final Map<ResourceLocation, Entry> BY_ITEM = new LinkedHashMap<>();

    /** 任务 id → 章节 id。三参 {@link #register} 靠它反查章节。 */
    private static final Map<String, String> CHAPTER_OF = new LinkedHashMap<>();

    static {
        // ────────────────────────────────────────────────────────────────
        //  物品 → 任务 的映射。加新条目照下面的样子写。
        // ────────────────────────────────────────────────────────────────

        // 「铜矿」（chapter_13 金属矿物）：孔雀石 / 黝铜 / 原生铜，四档品质共 12 个物品。
        // 任务本身讲的就是"这三种都是铜矿"，所以都指向同一页。
        registerInChapter("chapter_13", "1ef9292a24084ce1",
            "tfc:ore/small_malachite", "tfc:ore/poor_malachite",
            "tfc:ore/normal_malachite", "tfc:ore/rich_malachite",

            "tfc:ore/small_tetrahedrite", "tfc:ore/poor_tetrahedrite",
            "tfc:ore/normal_tetrahedrite", "tfc:ore/rich_tetrahedrite",

            "tfc:ore/small_native_copper", "tfc:ore/poor_native_copper",
            "tfc:ore/normal_native_copper", "tfc:ore/rich_native_copper"
        );

        // 例：铁矿（换成真实任务 id）
        // registerInChapter("chapter_13", "任务id",
        //     "tfc:ore/small_hematite", "tfc:ore/poor_hematite",
        //     "tfc:ore/normal_hematite", "tfc:ore/rich_hematite",
        //     "tfc:ore/small_limonite", "tfc:ore/normal_limonite",
        //     "tfc:ore/small_magnetite", "tfc:ore/normal_magnetite"
        // );
    }

    // ────────────────────────────────────────────────────────────────────
    //  登记接口
    // ────────────────────────────────────────────────────────────────────

    /**
     * 在已登记过章节的任务上加物品（最常用）。
     * 章节在第一次对该任务调用 {@link #registerInChapter} 时记下。
     *
     * @throws IllegalStateException 该任务还没登记过章节 —— 说明漏了 registerInChapter
     */
    public static void register(String quest, String... itemIds) {
        String chapter = CHAPTER_OF.get(quest);
        if (chapter == null) {
            throw new IllegalStateException(
                "QuestKeybindTable: 任务 " + quest + " 还不知道属于哪个章节，"
                + "请先用 registerInChapter(chapterId, quest, items...) 登记一次");
        }
        addAll(chapter, quest, itemIds);
    }

    /** 直接指定章节（新章节 + 新任务时用这个）。 */
    public static void registerInChapter(String chapter, String quest, String... itemIds) {
        CHAPTER_OF.put(quest, chapter);
        addAll(chapter, quest, itemIds);
    }

    private static void addAll(String chapter, String quest, String... itemIds) {
        for (String itemId : itemIds) {
            ResourceLocation id = ResourceLocation.tryParse(itemId);
            if (id == null) {
                throw new IllegalArgumentException("QuestKeybindTable: 物品 id 写错了 -> " + itemId);
            }
            BY_ITEM.put(id, new Entry(id, chapter, quest));
        }
    }

    // ────────────────────────────────────────────────────────────────────
    //  查询
    // ────────────────────────────────────────────────────────────────────

    /** 查这个物品有没有对应任务页；没有返回 null。 */
    @Nullable
    public static Entry lookup(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        return BY_ITEM.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    /** 表里一共多少条（调试用）。 */
    public static int size() {
        return BY_ITEM.size();
    }

    private QuestKeybindTable() {
    }
}
