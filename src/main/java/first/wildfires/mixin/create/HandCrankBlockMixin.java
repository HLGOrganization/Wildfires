package first.wildfires.mixin.create;

import com.simibubi.create.content.kinetics.crank.HandCrankBlock;
import com.simibubi.create.content.kinetics.crank.HandCrankBlockEntity;
import first.wildfires.compat.moreattributes.SkillLevels;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = HandCrankBlock.class, remap = false)
public abstract class HandCrankBlockMixin {
    @Inject(method = "lambda$use$0", at = @At("HEAD"), require = 1)
    private static void wildfires$crankStrength(Player player, HandCrankBlockEntity crank,
            CallbackInfo ci) {
        if (player.level().isClientSide) return;
        int strength = SkillLevels.strength(player);
        var data = crank.getPersistentData();
        if (data.getInt("WildfiresCrankStrength") == strength) return;
        data.putInt("WildfiresCrankStrength", strength);
        // Create skips recalculation when another player continues in the same direction.
        if (crank.inUse > 0 && crank.backwards == player.isShiftKeyDown()) {
            crank.updateGeneratedRotation();
            crank.sendData();
        }
    }
}
