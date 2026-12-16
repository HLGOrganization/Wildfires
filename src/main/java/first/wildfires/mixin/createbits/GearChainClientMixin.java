package first.wildfires.mixin.createbits;

import first.wildfires.compat.createbits.GearChainCompat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Group;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "com.kipti.bnb.content.cogwheel_chain.item.CogwheelChainPlacementInteraction", remap = false)
abstract class GearChainClientMixin {
    @Group(name = "wildfires$bnbHeldChain", min = 2, max = 2)
    @Redirect(method = "onRightClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;m_150930_(Lnet/minecraft/world/item/Item;)Z"), require = 0)
    private static boolean wildfires$heldChainSrg(ItemStack stack, Item original) {
        return GearChainCompat.isChain(stack);
    }

    @Group(name = "wildfires$bnbHeldChain", min = 2, max = 2)
    @Redirect(method = "onRightClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z"), require = 0)
    private static boolean wildfires$heldChainDev(ItemStack stack, Item original) {
        return GearChainCompat.isChain(stack);
    }
}
