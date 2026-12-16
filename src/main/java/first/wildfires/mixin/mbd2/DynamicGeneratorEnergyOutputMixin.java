package first.wildfires.mixin.mbd2;

import com.google.common.collect.Table;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Rotate the first output tried each tick without changing recipe contents or shared proxy tables. */
@Pseudo
@Mixin(targets = "com.lowdragmc.mbd2.api.recipe.MBDRecipe", remap = false)
public abstract class DynamicGeneratorEnergyOutputMixin {
    @Unique
    private static final String WILDFIRES_DYNAMIC_GENERATOR = "mbd2:dynamic_generator";
    @Unique
    private static final String WILDFIRES_FORGE_ENERGY =
            "com.lowdragmc.mbd2.common.capability.recipe.ForgeEnergyRecipeCapability";

    @ModifyExpressionValue(method = "handlerContentsInternal", at = @At(value = "INVOKE",
            target = "Lcom/google/common/collect/Table;get(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"),
            require = 1)
    private Object wildfires$rotateGeneratorOutputs(Object original, @Coerce Object lookupIO,
                                                     @Coerce Object recipeIO, Table<?, ?, ?> proxies,
                                                     @Coerce Object capability) {
        if (!(original instanceof List<?> handlers) || handlers.size() < 2
                || !(recipeIO instanceof Enum<?> io) || !io.name().equals("OUT")
                || !WILDFIRES_FORGE_ENERGY.equals(capability.getClass().getName())
                || !WILDFIRES_DYNAMIC_GENERATOR.equals(((Recipe<?>) (Object) this).getType().toString())) {
            return original;
        }

        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return original;
        // Simulation and actual insertion must see the same order during a tick.
        int first = Math.floorMod(server.getTickCount(), handlers.size());
        if (first == 0) return original;

        List<?> rotated = new ArrayList<>(handlers);
        Collections.rotate(rotated, -first);
        return rotated;
    }
}
