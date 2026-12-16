package first.wildfires.mixin.tfc;

import first.wildfires.storage.GiantCanProcessing;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.dries007.tfc.common.recipes.HeatingRecipe;
import net.minecraft.world.item.ItemStack;
import net.dries007.tfc.common.blockentities.CrucibleBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import net.dries007.tfc.common.blockentities.InventoryBlockEntity;
import net.minecraftforge.items.IItemHandlerModifiable;
import java.lang.reflect.Field;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CrucibleBlockEntity.class, remap = false)
public abstract class GiantCanCrucibleMixin {
    @Unique private static final Field wildfires$internalInventory = wildfires$resolveInventory();

    @Unique
    private static Field wildfires$resolveInventory() {
        try {
            Field field = InventoryBlockEntity.class.getDeclaredField("inventory");
            return field.trySetAccessible() ? field : null;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    // Native TFC generally discards any excess liquid. Handle only our cans after native heating,
    // using the same HeatingRecipe but a transactional path for output capacity and contents.
    @WrapOperation(method = {"setAndUpdateSlots", "updateCaches"},
            at = @At(value = "INVOKE",
                    target = "Lnet/dries007/tfc/common/recipes/HeatingRecipe;getRecipe(Lnet/minecraft/world/item/ItemStack;)Lnet/dries007/tfc/common/recipes/HeatingRecipe;"),
            require = 2)
    private HeatingRecipe wildfires$routeCanRecipe(ItemStack input, Operation<HeatingRecipe> original) {
        return GiantCanProcessing.isCan(input) ? null : original.call(input);
    }

    @Inject(method = "serverTick", at = @At("TAIL"))
    private static void wildfires$meltCan(Level level, BlockPos pos, BlockState state,
            CrucibleBlockEntity crucible, CallbackInfo callback) {
        if (level instanceof ServerLevel server && wildfires$internalInventory != null) {
            try {
                if (wildfires$internalInventory.get(crucible) instanceof IItemHandlerModifiable inventory) {
                    GiantCanProcessing.meltInCrucible(server, pos, inventory);
                }
            } catch (IllegalAccessException ignored) {
                // Fail closed rather than consuming a can without returning its contents.
            }
        }
    }
}
