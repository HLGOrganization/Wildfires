package first.wildfires.mixin.create;

import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.content.kinetics.crank.HandCrankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = HandCrankBlockEntity.class, remap = false)
public abstract class HandCrankBlockEntityMixin extends GeneratingKineticBlockEntity {
    @Shadow public int inUse;

    protected HandCrankBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public float calculateAddedStressCapacity() {
        int strength = inUse > 0 ? getPersistentData().getInt("WildfiresCrankStrength") : 0;
        lastCapacityProvided = super.calculateAddedStressCapacity() + 0.5f * strength;
        return lastCapacityProvided;
    }

    @Inject(method = "write", at = @At("TAIL"))
    private void wildfires$writeStrength(CompoundTag tag, boolean clientPacket, CallbackInfo ci) {
        if (clientPacket) tag.putInt("WildfiresCrankStrength", getPersistentData().getInt("WildfiresCrankStrength"));
    }

    @Inject(method = "read", at = @At("HEAD"))
    private void wildfires$readStrength(CompoundTag tag, boolean clientPacket, CallbackInfo ci) {
        if (clientPacket) getPersistentData().putInt("WildfiresCrankStrength", tag.getInt("WildfiresCrankStrength"));
    }
}
