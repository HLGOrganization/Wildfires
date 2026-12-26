package first.wildfires.mixin.jei;

import first.wildfires.jei.QuestRecipeLink;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import java.util.List;

@Pseudo
@Mixin(targets = {"dev.fallingcloud.slate.quests.client.ui.SheetParts$TaskRow",
        "dev.fallingcloud.slate.quests.client.vanilla.PageParts$TaskRow"}, remap = false)
public abstract class SlateTaskRowMixin {
    @Shadow(remap = false) @Final private List<Component> tip;
    @Inject(method = "draw", at = @At(value = "INVOKE",
            target = "Ldev/fallingcloud/slate/core/widget/SlateTooltips;request(Ljava/util/List;Lnet/minecraft/client/gui/components/AbstractWidget;)V",
            remap = false), require = 1)
    private void wildfires$hoverRecipe(CallbackInfo ci) {
        if (tip instanceof QuestRecipeLink.Tip link) QuestRecipeLink.Input.hover(link);
    }
}
