package first.wildfires.mixin.tfc;

import net.dries007.tfc.common.container.ItemStackContainer;
import net.dries007.tfc.common.container.MoldLikeAlloyContainer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Group;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = MoldLikeAlloyContainer.class, remap = false)
abstract class MoldLikeAlloyTargetMixin extends ItemStackContainer {
    protected MoldLikeAlloyTargetMixin(MenuType<?> type, int id, Inventory inventory, ItemStack stack,
                                       InteractionHand hand, int hotbarIndex) {
        super(type, id, inventory, stack, hand, hotbarIndex);
    }

    // The capability belongs to this particular stack, not an equal-looking replacement
    // in the same slot. Hot-item drops may remove the live stack before the menu is ticked.
    @Unique
    private boolean wildfires$detachedCastingTarget() {
        return !player.level().isClientSide && (stack.isEmpty() || getTargetStack() != stack);
    }

    @Group(name = "wildfires$castingBroadcast", min = 1, max = 1)
    @Inject(method = {"broadcastChanges", "m_38946_"}, at = @At("HEAD"), cancellable = true, require = 0)
    private void wildfires$blockDetachedPour(CallbackInfo ci) {
        if (wildfires$detachedCastingTarget()) ci.cancel();
    }

    @Group(name = "wildfires$castingValidity", min = 1, max = 1)
    @Inject(method = {"stillValid", "m_6875_"}, at = @At("HEAD"), cancellable = true, require = 0)
    private void wildfires$invalidateDetachedTarget(Player viewer, CallbackInfoReturnable<Boolean> cir) {
        if (wildfires$detachedCastingTarget()) cir.setReturnValue(false);
    }
}
