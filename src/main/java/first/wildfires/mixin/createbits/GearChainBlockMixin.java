package first.wildfires.mixin.createbits;

import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import first.wildfires.compat.createbits.GearChainCompat;
import first.wildfires.compat.createbits.GearChainMaterial;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

@Pseudo
@Mixin(targets = "com.kipti.bnb.content.cogwheel_chain.block.CogwheelChainBlock", remap = false)
abstract class GearChainBlockMixin extends RotatedPillarKineticBlock {
    protected GearChainBlockMixin(Properties properties) { super(properties); }

    @Inject(method = "getChainState", at = @At("RETURN"), cancellable = true)
    private static void wildfires$wrapAdditionalGear(BlockState source, boolean large, Direction.Axis axis, CallbackInfoReturnable<BlockState> cir) {
        if (cir.getReturnValue() == null) cir.setReturnValue(GearChainCompat.fallbackChainState(source, large, axis));
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        var drops = super.getDrops(state, builder);
        var be = builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        var source = GearChainCompat.sourceDrop(be);
        if (source == Items.AIR || drops.isEmpty()) return drops;
        var result = new ArrayList<>(drops);
        // Native loot supplies the ordinary Create cogwheel for a non-flanged loop.
        for (int i = 0; i < result.size(); i++) {
            var stack = result.get(i);
            if (stack.is(com.simibubi.create.AllBlocks.COGWHEEL.asItem()) || stack.is(com.simibubi.create.AllBlocks.LARGE_COGWHEEL.asItem())) {
                result.set(i, new ItemStack(source, stack.getCount()));
                break;
            }
        }
        return result;
    }

    @Inject(method = "getRequiredItems", at = @At("RETURN"), cancellable = true)
    private void wildfires$requireOriginalGear(BlockState state, BlockEntity be, CallbackInfoReturnable<ItemRequirement> cir) {
        if (be instanceof GearChainMaterial materials && materials.wildfires$originalGear() != null)
            cir.setReturnValue(ItemRequirement.of(materials.wildfires$originalGear(), null));
    }
}
