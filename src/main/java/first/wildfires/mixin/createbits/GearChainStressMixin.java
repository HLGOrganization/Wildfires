package first.wildfires.mixin.createbits;

import com.simibubi.create.content.kinetics.simpleRelays.SimpleKineticBlockEntity;
import first.wildfires.compat.createbits.GearChainCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "com.kipti.bnb.content.cogwheel_chain.block.CogwheelChainBlockEntity", remap = false)
abstract class GearChainStressMixin extends SimpleKineticBlockEntity {
    protected GearChainStressMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    // The same Create key controls real network impact, source capacity and goggles.
    @Override
    protected Block getStressConfigKey() {
        return GearChainCompat.originalGearBlock(this, super.getStressConfigKey());
    }
}
