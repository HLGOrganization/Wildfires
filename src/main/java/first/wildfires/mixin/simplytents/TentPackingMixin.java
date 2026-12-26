package first.wildfires.mixin.simplytents;

import com.llamalad7.mixinextras.sugar.Local;
import first.wildfires.compat.simplytents.TentPacking;
import java.util.List;
import java.util.function.Function;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.sappyeddie.simplytents.tent.block.MyGeoBlock", remap = false)
public abstract class TentPackingMixin {
    // 2.0.9.2: inspect the exact queried entities before the first save/discard pair.
    @Inject(method = "m_6227_", at = @At(value = "INVOKE",
            target = "Ljava/util/List;iterator()Ljava/util/Iterator;", ordinal = 0),
            cancellable = true, require = 1, remap = false)
    private void wildfires$preflight(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir,
            @Local(index = 15) List<Entity> entities, @Local(index = 13) ListTag packed) {
        if (!level.isClientSide && !TentPacking.allowed(player, entities, level.getBlockEntity(pos), packed)) cir.setReturnValue(InteractionResult.FAIL);
    }

    @Redirect(method = "m_6227_", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;m_7731_(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z",
            ordinal = 0), require = 1, remap = false)
    private boolean wildfires$clearPackedBlock(Level level, BlockPos pos, BlockState state, int flags) {
        return TentPacking.clear(level, pos, state, flags);
    }

    @Redirect(method = "m_6227_", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;m_146870_()V"), require = 1, remap = false)
    private void wildfires$discardSaved(Entity entity, @Local(index = 13) ListTag packed,
            @Local(index = 19) CompoundTag stored) {
        if (!packed.isEmpty() && packed.get(packed.size() - 1) == stored) entity.discard();
    }

    @Redirect(method = "m_6402_", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;m_41783_()Lnet/minecraft/nbt/CompoundTag;"),
            require = 1, remap = false)
    private CompoundTag wildfires$placementData(ItemStack stack) {
        return TentPacking.forPlacement(stack);
    }

    @Redirect(method = "m_6402_", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/EntityType;m_20645_(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/world/level/Level;Ljava/util/function/Function;)Lnet/minecraft/world/entity/Entity;"),
            require = 1, remap = false)
    private Entity wildfires$restore(CompoundTag data, Level level, Function<Entity, Entity> transform,
            @Local(index = 7) BlockPos core, @Local(index = 4) LivingEntity placer,
            @Local(index = 17) CompoundTag stored, @Local(index = 25) double rx, @Local(index = 27) double rz) {
        Entity entity = null;
        try {
            entity = EntityType.loadEntityRecursive(data, level, transform);
        } catch (RuntimeException failure) {
            com.mojang.logging.LogUtils.getLogger().warn("Tent entity load failed", failure);
        }
        TentPacking.restore(entity, level, core, placer, stored, rx, rz);
        return null; // Skip the unchecked second addFreshEntity in Simply Tents.
    }
}
