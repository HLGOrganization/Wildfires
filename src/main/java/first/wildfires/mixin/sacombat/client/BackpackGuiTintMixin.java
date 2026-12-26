package first.wildfires.mixin.sacombat.client;

import first.wildfires.compat.sacombat.LeatherBackpackGuiTint;
import net.minecraft.world.item.ItemStack;
import com.ogaba.sa_survival.item.backpack.BackpackResolver;
import com.ogaba.sa_survival.item.backpack.BackpackItem;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Gives the Wildfires leather backpacks the same panel colour as the mod's own leather backpack.
 *
 * <p>{@code BackpackInventoryPanelOverlay#getBackpackGuiTint} walks a long {@code ItemStack#is}
 * chain over the items Survivors Arsenal ships and returns {@code -1} for anything else, where
 * {@code -1} means "leave the panel art untinted". The Wildfires packs are not in that chain, so
 * without this they would draw the plain grey panel while every stock backpack draws a coloured
 * one.
 *
 * <p>Injecting at the head and cancelling keeps the upstream chain untouched for its own items -
 * this only ever supplies a value for the five Wildfires packs and defers in every other case.
 *
 * <p>The class is client-only and optional, so {@code require = 0} keeps a Survivors Arsenal update
 * from turning a missing method into a crash.
 */
@Pseudo
@Mixin(targets = "com.ogaba.sa_survival.client.BackpackInventoryPanelOverlay", remap = false)
public abstract class BackpackGuiTintMixin {

    @Inject(method = "getBackpackGuiTint(Lnet/minecraft/world/item/ItemStack;)I",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void wildfires$leatherBackpackTint(ItemStack stack,
                                                      CallbackInfoReturnable<Integer> cir) {
        int tint = LeatherBackpackGuiTint.tintFor(stack);
        if (tint != -1) {
            cir.setReturnValue(tint);
        }
    }

    @Unique private static java.lang.ref.WeakReference<ItemStack> wildfires$shown;

    @Inject(method = "createRenderSnapshot", at = @At("HEAD"), remap = false)
    private static void wildfires$refreshPanel(InventoryScreen screen, Player player,
                                               CallbackInfoReturnable<?> cir) {
        BackpackResolver.invalidate(player);
        wildfires$shown = new java.lang.ref.WeakReference<>(BackpackResolver.resolveEquipped(player).stack());
    }

    @Inject(method = "onMouseClick", at = @At("HEAD"), cancellable = true, remap = false)
    private static void wildfires$rejectStalePanel(
            net.minecraftforge.client.event.ScreenEvent.MouseButtonPressed.Pre event, CallbackInfo ci) {
        if (!(event.getScreen() instanceof InventoryScreen screen) || wildfires$shown == null
                || screen.getRecipeBookComponent().isVisible()) return;
        double x = event.getMouseX() - screen.getGuiLeft();
        double y = event.getMouseY() - screen.getGuiTop();
        if (x < -134 || x >= -3 || y < 0 || y >= 101) return;
        Player player = net.minecraft.client.Minecraft.getInstance().player;
        if (player == null) return;
        BackpackResolver.invalidate(player);
        if (wildfires$shown.get() != BackpackResolver.resolveEquipped(player).stack()) {
            event.setCanceled(true);
            ci.cancel();
        }
    }

    @ModifyArg(method = "drawBackpackTitles", at = @At(value = "INVOKE",
            target = "Lcom/ogaba/sa_survival/client/BackpackInventoryPanelOverlay;drawPanelLabel(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIII)V"),
            index = 2, remap = false)
    private static String wildfires$bagTitle(String title, @Local(argsOnly = true) ItemStack bag) {
        if (!(bag.getItem() instanceof BackpackItem item)) return title;
        var font = net.minecraft.client.Minecraft.getInstance().font;
        String suffix = " [" + item.getSlotCount(bag) + "]";
        return font.plainSubstrByWidth(bag.getHoverName().getString(), 105 - font.width(suffix)) + suffix;
    }
}
