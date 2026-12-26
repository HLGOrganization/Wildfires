package first.wildfires.mixin.jei;

import dev.fallingcloud.slate.quests.model.Task;
import first.wildfires.jei.QuestRecipeLink;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.List;

@Pseudo
@Mixin(targets = {"dev.fallingcloud.slate.quests.client.ui.QuestSheet",
        "dev.fallingcloud.slate.quests.client.vanilla.QuestPage"}, remap = false)
public abstract class SlateTaskTipMixin {
    @Inject(method = "taskTip", at = @At("RETURN"), cancellable = true, require = 1)
    private static void wildfires$recipeTip(Task task, CallbackInfoReturnable<List<Component>> result) {
        if (("item".equals(task.type) || "craft".equals(task.type)) && task.item != null
                && !task.item.isBlank() && ModList.get().isLoaded("jei")) {
            result.setReturnValue(new QuestRecipeLink.Tip(result.getReturnValue(), task.item));
        }
    }
}
