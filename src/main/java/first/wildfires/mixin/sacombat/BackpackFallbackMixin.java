package first.wildfires.mixin.sacombat;

import first.wildfires.compat.sacombat.BackpackResolverFallback;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.world.entity.player.Player;
import net.minecraftforge.items.SlotItemHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/** The inventory panel only shows equipped bags. Keep held-bag support for standalone handlers. */
@Pseudo
@Mixin(targets = "com.ogaba.sa_survival.item.backpack.DynamicBackpackItemHandler", remap = false)
public abstract class BackpackFallbackMixin {
    @Shadow(remap = false) @Final private Player player;
    @Unique private boolean wildfires$attached;

    @Unique
    private boolean wildfires$isPanel() {
        if (wildfires$attached) return true;
        if (player == null || player.inventoryMenu == null) return true;
        for (var slot : player.inventoryMenu.slots) {
            if (slot instanceof SlotItemHandler itemSlot && (Object) itemSlot.getItemHandler() == this) {
                wildfires$attached = true;
                return true;
            }
        }
        return false;
    }

    @Inject(method = "getBackpackStack()Lnet/minecraft/world/item/ItemStack;",
            at = @At("RETURN"), cancellable = true, remap = false, require = 1)
    private void wildfires$fallbackToHeldBackpack(CallbackInfoReturnable<ItemStack> cir) {
        if (!cir.getReturnValue().isEmpty() || wildfires$isPanel()) return;
        ItemStack fallback = BackpackResolverFallback.resolveWildfiresHeld(this);
        if (!fallback.isEmpty()) cir.setReturnValue(fallback);
    }

    @Inject(method = "hasBackpack()Z", at = @At("RETURN"), cancellable = true, remap = false, require = 1)
    private void wildfires$hasBackpackIncludesHeld(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() && !wildfires$isPanel()
                && !BackpackResolverFallback.resolveWildfiresHeld(this).isEmpty()) cir.setReturnValue(true);
    }
}
