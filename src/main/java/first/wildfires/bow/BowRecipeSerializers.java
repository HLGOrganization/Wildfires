package first.wildfires.bow;

import first.wildfires.Wildfires;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * 弓的自定义配方序列化器。
 *
 * <p>2026-11-17 加。只有一条配方需要特殊处理：
 * 「已晒干的弓臂 + 弓弦 → 成品弓」，因为它要把弓臂上的品质 NBT 搬到成品上，
 * 普通的 {@code crafting_shapeless} 做不到。
 */
public final class BowRecipeSerializers {

    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
        DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, Wildfires.MODID);

    public static final RegistryObject<RecipeSerializer<BowCraftingRecipe>> BOW_CRAFTING =
        SERIALIZERS.register("bow_crafting", BowCraftingRecipe.Serializer::new);

    private BowRecipeSerializers() {
    }

    public static void register(IEventBus bus) {
        SERIALIZERS.register(bus);
    }
}
