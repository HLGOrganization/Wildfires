package first.wildfires.bow;

import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.registries.RegistryObject;

/**
 * 弓臂的模型切换（按阶段 + 烧过头标记换贴图）。
 *
 * <h2>贴图对应（老大 2026-11-17 最终版）</h2>
 *
 * <table border="1">
 *   <tr><th>谓词值</th><th>贴图</th><th>是什么</th><th>触发条件</th></tr>
 *   <tr><td>0</td><td>{@code bow_arm_raw}</td><td>弓臂</td><td>刚合成</td></tr>
 *   <tr><td>1</td><td>{@code bow_arm_soaked}</td><td>浸水的弓臂</td><td>泡过水</td></tr>
 *   <tr><td>2</td><td>{@code bow_arm_dried}</td><td><b>压弯的弓臂</b></td><td>压弯完成（未浸油）</td></tr>
 *   <tr><td>3</td><td>{@code bow_arm_oiled}</td><td>浸油完成的压弯弓臂</td><td>浸过油</td></tr>
 *   <tr><td>4</td><td>{@code bow_arm_finished}</td><td><b>完成的弓臂</b></td><td>浸油 + 晒干</td></tr>
 *   <tr><td>5</td><td>{@code bow_arm_burning}</td><td><b>烧过头的弓臂</b></td><td>还没压弯就烧过头</td></tr>
 *   <tr><td>6</td><td>{@code bow_arm_overburned}</td><td><b>烧过头的压弯的弓臂</b></td><td>压弯之后烧过头</td></tr>
 * </table>
 *
 * <h2>★ 2026-11-17 老大定的核心规则</h2>
 *
 * <p>原话：「<b>我们只要有一次烧过头就变成烧过头的弓臂</b>」。
 *
 * <p>也就是说「烧过头」是个<b>永久印记</b>：
 * <ul>
 *   <li>一旦在某个阶段烧过头，就记下 {@code BowOverburned} 标记，<b>永不清除</b></li>
 *   <li>之后再怎么加工，贴图都显示对应阶段的「烧过头」版本</li>
 *   <li>只有两种烧过头的图：<b>没压弯的</b>（burning）和 <b>压弯过的</b>（overburned）</li>
 * </ul>
 *
 * <p>★ 这个不靠配方实现（配方只能把物品换成另一个物品），
 * 而是靠 NBT 标记 + 这里的谓词函数决定贴图。老大明确要求这样。
 *
 * <h2>★ 为什么"压弯完成"用 dried 这个名字</h2>
 *
 * <p>老大原话：「dried 是压弯的弓臂」。所以 {@code bow_arm_dried.png}
 * 这张图的实际含义是<b>压弯后的弓臂</b>，不是晒干 —— 文件名是历史遗留，以这里为准。
 */
@OnlyIn(Dist.CLIENT)
public final class BowArmModels {

    /** 谓词的名字。 */
    public static final ResourceLocation STAGE_PREDICATE =
        ResourceLocation.fromNamespaceAndPath("wildfires", "stage");

    // ── 谓词值（必须和 bow_arm.json 里的 overrides 数字一致） ──

    public static final float IDX_RAW = 0.0F;
    public static final float IDX_SOAKED = 1.0F;
    /** 压弯的弓臂。 */
    public static final float IDX_DRIED = 2.0F;
    /** 浸油完成的压弯弓臂。 */
    public static final float IDX_OILED = 3.0F;
    /** 完成的弓臂（浸油 + 晒干）。 */
    public static final float IDX_FINISHED = 4.0F;
    /** 烧过头的弓臂（没压弯就烧坏了）。 */
    public static final float IDX_BURNING = 5.0F;
    /** 烧过头的压弯的弓臂。 */
    public static final float IDX_OVERBURNED = 6.0F;

    private BowArmModels() {
    }

    /** 在客户端初始化时调用，注册谓词。 */
    public static void register(RegistryObject<Item> bowArm) {
        ItemProperties.register(bowArm.get(), STAGE_PREDICATE,
            (stack, level, entity, seed) -> stageIndexOf(stack));
    }

    /**
     * 物品栈 → 谓词值。
     *
     * <p>★ 烧过头的判断优先级最高：只在「已经压弯过」和「还没压弯」之间分两种，
     * 不管现在是哪个阶段（浸油、晒干都算）。
     */
    public static float stageIndexOf(net.minecraft.world.item.ItemStack stack) {
        BowArmStages.Stage stage = BowArmItem.getStage(stack);

        if (BowArmItem.isBurning(stack)) {
            return IDX_BURNING;
        }
        if (BowArmItem.isOverburned(stack)) {
            return BowArmItem.isBent(stack) ? IDX_OVERBURNED : IDX_BURNING;
        }

        // ② 正常阶段
        return switch (stage) {
            case RAW -> IDX_RAW;
            case SOAKED -> IDX_SOAKED;
            case BENT -> IDX_DRIED;       // 压弯的弓臂
            case OILED -> IDX_OILED;      // 浸油完成的压弯弓臂
            case DRIED -> IDX_FINISHED;   // 完成的弓臂
        };
    }
}
