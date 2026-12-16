package first.wildfires.mixin.createbits;

import com.simibubi.create.content.equipment.blueprint.BlueprintOverlayRenderer;
import first.wildfires.compat.createbits.GearChainCompat;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.kipti.bnb.content.cogwheel_chain.item.CogwheelChainPlacementEffect", remap = false)
abstract class GearChainPreviewMixin {
    @Inject(method = "isChain(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private static void wildfires$previewSupportedChain(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(GearChainCompat.isChain(stack));
    }

    @Redirect(method = "tick(Lnet/minecraft/client/player/LocalPlayer;)V", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/kinetics/chainConveyor/ChainConveyorBlockEntity;getChainsFromInventory(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;IZ)Z"))
    private static boolean wildfires$previewExactChainCount(Player player, ItemStack original, int amount, boolean simulate) {
        ItemStack selected = GearChainCompat.heldChain(player);
        return amount == 0 || GearChainCompat.processInventory(player, selected, amount, true);
    }

    @Redirect(method = "tick(Lnet/minecraft/client/player/LocalPlayer;)V", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/equipment/blueprint/BlueprintOverlayRenderer;displayChainRequirements(Lnet/minecraft/world/item/Item;IZ)V"))
    private static void wildfires$previewExactChainIcon(Item original, int amount, boolean available, LocalPlayer player) {
        ItemStack selected = GearChainCompat.heldChain(player);
        BlueprintOverlayRenderer.displayChainRequirements(selected.isEmpty() ? original : selected.getItem(), amount, available);
    }
}
