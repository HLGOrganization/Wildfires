package first.wildfires.mixin.jade;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.dries007.tfc.common.blockentities.CropBlockEntity;
import net.dries007.tfc.common.blocks.crop.CropBlock;
import net.dries007.tfc.common.blocks.crop.DoubleCropBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;

@Mixin(targets = "snownee.jade.addon.vanilla.CropProgressProvider", remap = false)
public abstract class ActualCropGrowthMixin {
    // Only the vanilla CropBlock branch. Leave other Jade progress sources untouched.
    @WrapOperation(method = "appendTooltip", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lsnownee/jade/addon/vanilla/CropProgressProvider;addMaturityTooltip(Lsnownee/jade/api/ITooltip;F)V"),
            require = 1)
    private void wildfires$actualGrowth(ITooltip tooltip, float ageFraction, Operation<Void> original,
                                        @Local(argsOnly = true) BlockAccessor accessor) {
        if (!(accessor.getBlock() instanceof CropBlock)) {
            original.call(tooltip, ageFraction);
            return;
        }
        var state = accessor.getBlockState();
        var entity = accessor.getBlockEntity();
        if (state.hasProperty(DoubleCropBlock.PART)
                && state.getValue(DoubleCropBlock.PART) == DoubleCropBlock.Part.TOP) {
            var below = accessor.getPosition().below();
            var level = accessor.getLevel();
            if (!level.hasChunkAt(below)) return;
            var baseState = level.getBlockState(below);
            if (!baseState.is(state.getBlock()) || !baseState.hasProperty(DoubleCropBlock.PART)
                    || baseState.getValue(DoubleCropBlock.PART) != DoubleCropBlock.Part.BOTTOM) return;
            entity = level.getBlockEntity(below);
        }
        // Missing data during sync is not evidence of maturity.
        if (!(entity instanceof CropBlockEntity crop) || crop.isRemoved()) return;
        float growth = crop.getGrowth();
        if (!Float.isFinite(growth)) return;
        float fraction = growth >= 1F ? 1F : Math.min(99, Math.round(Math.max(0F, growth) * 100F)) / 100F;
        original.call(tooltip, fraction);
    }
}
