package first.wildfires.register;

import first.wildfires.Wildfires;
import first.wildfires.bow.BowArmItem;
import first.wildfires.bow.BowStats;
import first.wildfires.bow.WoodenCogBowItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/**
 * 弓相关物品的注册。
 *
 * <h2>2026-11-17 从 woodencog 整体迁到野火核心</h2>
 *
 * <p>注册弓臂和成品弓。配方直接使用整合包已有的弓弦材料。
 *
 * <h2>★ 为什么单独开一个类，不塞进 {@link ItemRegister}</h2>
 *
 * <p>弓这套东西有 18 个配套类（小游戏、网络包、配方、事件），塞进 400 多行的
 * {@code ItemRegister} 里会很难找。分开一个类，注册表还是一样，只是文件更有条理。
 */
public final class BowRegister {

    private static final DeferredRegister<Item> Register =
        DeferredRegister.create(Registries.ITEM, Wildfires.MODID);

    /**
     * 弓臂。全程一个物品，用 NBT 阶段区分（未处理 / 浸水 / 压弯 / 浸油 / 晒干）。
     *
     * <p>贴图按阶段切换，见 {@link first.wildfires.bow.BowArmModels}。
     */
    public static final RegistryObject<Item> BOW_ARM = Register.register(
        "bow_arm",
        () -> new BowArmItem(new Item.Properties().stacksTo(1))
    );

    /** 成品弓。品质从弓臂带过来。 */
    public static final RegistryObject<Item> BOW = Register.register(
        "bow",
        // The default crafting-grid repair discards the arm and string data.
        () -> new WoodenCogBowItem(new Item.Properties().durability(BowStats.BASE_DURABILITY).setNoRepair())
    );

    private BowRegister() {
    }

    public static void register(IEventBus eventBus) {
        Register.register(eventBus);
    }
}
