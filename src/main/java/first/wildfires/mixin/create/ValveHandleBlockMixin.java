package first.wildfires.mixin.create;

import com.simibubi.create.content.kinetics.crank.ValveHandleBlock;
import com.simibubi.create.content.kinetics.crank.HandCrankBlockEntity;
import com.simibubi.create.content.kinetics.crank.ValveHandleBlockEntity;
import net.minecraft.world.InteractionResult;
import first.wildfires.compat.moreattributes.SkillLevels;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ValveHandleBlock.class, remap = false)
public abstract class ValveHandleBlockMixin {
    @Inject(method = "lambda$clicked$0", at = @At("HEAD"), require = 1)
    private static void wildfires$valveStrength(Player player, HandCrankBlockEntity crank,
            CallbackInfoReturnable<InteractionResult> ci) {
        if (player.level().isClientSide) return;
        // Match activate's rejection conditions so a failed click cannot replace the operator.
        if (!(crank instanceof ValveHandleBlockEntity valve) || valve.inUse > 0
                || valve.cooldown > 0 || valve.getTheoreticalSpeed() != 0) return;
        valve.getPersistentData().putInt("WildfiresCrankStrength", SkillLevels.strength(player));
    }
}
