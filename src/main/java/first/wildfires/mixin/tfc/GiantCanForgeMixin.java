package first.wildfires.mixin.tfc;

import first.wildfires.storage.GiantCanProcessing;
import net.dries007.tfc.common.blockentities.CharcoalForgeBlockEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CharcoalForgeBlockEntity.class, remap = false)
public abstract class GiantCanForgeMixin {
    @Inject(method = "handleInputMelting", at = @At("HEAD"), cancellable = true)
    private void wildfires$meltFilledCan(ItemStack input, int slot, CallbackInfo ci) {
        if (!GiantCanProcessing.hasContents(input)) return;
        ci.cancel();
        CharcoalForgeBlockEntity forge = (CharcoalForgeBlockEntity) (Object) this;
        if (forge.getLevel() instanceof ServerLevel server) {
            var inventory = ((InventoryBlockEntityAccessor<ItemStackHandler>) this).getInventory();
            GiantCanProcessing.meltInForge(server, forge.getBlockPos(), inventory, slot, input);
        }
    }
}
