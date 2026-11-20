package first.wildfires.register;

import com.simibubi.create.api.stress.BlockStressValues;
import com.tterrag.registrate.util.entry.BlockEntityEntry;
import com.tterrag.registrate.util.entry.BlockEntry;
import first.wildfires.Wildfires;
import first.wildfires.kinetic.diecasting.DieCastingMachineBlock;
import first.wildfires.kinetic.diecasting.DieCastingMachineBlockEntity;
import first.wildfires.kinetic.diecasting.DieCastingMachineRenderer;
import first.wildfires.kinetic.diecasting.recipe.DieCastingRecipe;
import first.wildfires.kinetic.diecasting.recipe.DieCastingRecipeSerializer;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class DieCastingRegister {
    private static final String MACHINE_ID = "die_casting_machine";
    private static final String RECIPE_ID = "die_casting";

    public static final BlockEntry<DieCastingMachineBlock> BLOCK = Wildfires.Registrate
            .block(MACHINE_ID, DieCastingMachineBlock::new)
            .properties(properties -> properties.mapColor(MapColor.METAL).strength(2).noOcclusion()
                    .sound(SoundType.METAL).requiresCorrectToolForDrops())
            .onRegister(block -> BlockStressValues.IMPACTS.register(block, () -> 4.0))
            .simpleItem()
            .register();

    public static final BlockEntityEntry<DieCastingMachineBlockEntity> BLOCK_ENTITY = Wildfires.Registrate
            .blockEntity(MACHINE_ID, DieCastingMachineBlockEntity::new)
            .validBlock(BLOCK)
            .renderer(() -> DieCastingMachineRenderer::new)
            .register();

    private static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
            DeferredRegister.create(ForgeRegistries.RECIPE_TYPES, Wildfires.MODID);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, Wildfires.MODID);

    public static final RegistryObject<RecipeType<DieCastingRecipe>> RECIPE_TYPE = RECIPE_TYPES.register(
            RECIPE_ID, () -> RecipeType.simple(Wildfires.rl(RECIPE_ID)));
    public static final RegistryObject<RecipeSerializer<DieCastingRecipe>> RECIPE_SERIALIZER =
            RECIPE_SERIALIZERS.register(RECIPE_ID, DieCastingRecipeSerializer::new);

    private DieCastingRegister() {
    }

    public static void register(IEventBus eventBus) {
        RECIPE_TYPES.register(eventBus);
        RECIPE_SERIALIZERS.register(eventBus);
    }
}
