package first.wildfires.mixin.legendarysurvivaloverhaul;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.dries007.tfc.common.blocks.devices.FirepitBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.CampfireBlock;
import org.spongepowered.asm.mixin.Unique;
import first.wildfires.api.customEvent.PlayerWetnessEvent;
import first.wildfires.utils.WildfiresUtil;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import sfiomn.legendarysurvivaloverhaul.common.capabilities.wetness.WetnessCapability;

@Mixin(value = WetnessCapability.class,remap = false)
public class WetnessCapabilityMixin {

    @ModifyExpressionValue(method = "tickUpdate", at = @At(value = "FIELD",
            target = "Lsfiomn/legendarysurvivaloverhaul/config/Config$Baked;wetnessDecrease:I"),
            remap = false, require = 1)
    private int wildfires$drying(int change, @Local(argsOnly = true) Player player, @Local(argsOnly = true) Level level) {
        return wildfires$dryingRate(change, player, level);
    }

    @Unique
    private static int wildfires$dryingRate(int change, Player player, Level level) {
        if (change >= 0) return change;
        int multiplier = level.isRaining() ? 1 : 2;
        BlockPos center = player.blockPosition();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                int horizontal = x * x + z * z;
                if (horizontal > 9 || !level.hasChunkAt(pos.setWithOffset(center, x, 0, z))) continue;
                for (int y = -3; y <= 3; y++) {
                    if (horizontal + y * y > 9) continue;
                    var state = level.getBlockState(pos.setWithOffset(center, x, y, z));
                    if ((state.getBlock() instanceof FirepitBlock && state.getValue(FirepitBlock.LIT))
                            || (state.getBlock() instanceof CampfireBlock && state.getValue(CampfireBlock.LIT))) {
                        return change * (multiplier + 1);
                    }
                }
            }
        }
        return change * multiplier;
    }

    @ModifyArg(
            method = "tickUpdate",
            at = @At(
                    value = "INVOKE",
                    target = "Lsfiomn/legendarysurvivaloverhaul/common/capabilities/wetness/WetnessCapability;addWetness(I)V",
                    ordinal = 1
            )
    )
    private int addWetnessOfRain(int wetness, @Local(argsOnly = true) Player player, @Local(argsOnly = true) Level level) {
        // Ten displayed points give full rain protection. Keep drying even when rain gear cancels the event.
        if (player.getAttributeValue(first.wildfires.register.AttributeRegister.Rainproof.get()) >= 10.0) {
            return wildfires$dryingRate(sfiomn.legendarysurvivaloverhaul.config.Config.Baked.wetnessDecrease, player, level);
        }
        PlayerWetnessEvent.RainIncrease event = new PlayerWetnessEvent.RainIncrease(player, level, wetness);
        WildfiresUtil.post(event);
        if (!event.isCanceled()) {
            return event.getWetness();
        }
        return 0;
    }

    @ModifyArg(
            method = "tickUpdate",
            at = @At(
                    value = "INVOKE",
                    target = "Lsfiomn/legendarysurvivaloverhaul/common/capabilities/wetness/WetnessCapability;addWetness(I)V",
                    ordinal = 4
            )
    )
    private int addWetnessOfFluid1(int wetness, @Local(argsOnly = true) Player player, @Local(argsOnly = true) Level level) {
        PlayerWetnessEvent.FluidIncrease event = new PlayerWetnessEvent.FluidIncrease(player, level, wetness);
        WildfiresUtil.post(event);
        if (!event.isCanceled()) {
            return event.getWetness();
        }
        return 0;
    }
    @ModifyArg(
            method = "tickUpdate",
            at = @At(
                    value = "INVOKE",
                    target = "Lsfiomn/legendarysurvivaloverhaul/common/capabilities/wetness/WetnessCapability;addWetness(I)V",
                    ordinal = 7
            )
    )
    private int addWetnessOfFluid2(int wetness, @Local(argsOnly = true) Player player, @Local(argsOnly = true) Level level) {
        PlayerWetnessEvent.FluidIncrease event = new PlayerWetnessEvent.FluidIncrease(player, level, wetness);
        WildfiresUtil.post(event);
        if (!event.isCanceled()) {
            return event.getWetness();
        }
        return 0;
    }

}
