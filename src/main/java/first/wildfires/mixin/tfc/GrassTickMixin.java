package first.wildfires.mixin.tfc;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import first.wildfires.compat.minecraft.EcologyReads;
import first.wildfires.compat.minecraft.EcologyProbe;
import com.llamalad7.mixinextras.sugar.ref.LocalLongRef;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.blocks.soil.ConnectedGrassBlock;
import net.dries007.tfc.util.Helpers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.lighting.LightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Only enabled for verified TFC 3.2.30 bytecode. Leave the original randomTick
// loop, light threshold, random draws, writes, and rock regrowth untouched.
@Mixin(value = ConnectedGrassBlock.class, remap = false)
public abstract class GrassTickMixin {
    @Inject(method = "m_213898_", at = @At("HEAD"), require = 0)
    private void wildfires$grassStart(CallbackInfo ci, @Share("ecoGrass") LocalLongRef clock) {
        if (EcologyProbe.current() != null) clock.set(System.nanoTime());
    }

    @Inject(method = "m_213898_", at = @At("RETURN"), require = 0)
    private void wildfires$grassEnd(CallbackInfo ci, @Share("ecoGrass") LocalLongRef clock) {
        EcologyProbe p = EcologyProbe.current();
        if (p != null && clock.get() != 0L) p.record(EcologyProbe.GRASS, clock.get(), false);
    }

    @WrapOperation(method = "m_213898_", require = 0, allow = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isAreaLoaded(Lnet/minecraft/core/BlockPos;I)Z"))
    private boolean wildfires$loaded(ServerLevel level, BlockPos pos, int radius, Operation<Boolean> original) {
        EcologyProbe probe = EcologyProbe.current();
        long started = probe == null ? 0L : System.nanoTime();
        boolean used = false;
        try {
            if (probe != null && !probe.enabled(EcologyProbe.AREA)) {
                return original.call(level, pos, radius);
            }
            if (level.getClass() == ServerLevel.class && radius == 3 && EcologyReads.local(level, pos)
                    && EcologyReads.interior(pos.getX(), pos.getZ(), radius)) {
                used = true;
                return level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
            }
            return original.call(level, pos, radius);
        } finally {
            if (probe != null) probe.record(EcologyProbe.AREA, started, used);
        }
    }

    @WrapOperation(method = "m_213898_", require = 0, allow = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;m_8055_(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState wildfires$soil(ServerLevel level, BlockPos pos, Operation<BlockState> original, @Local(argsOnly = true) BlockPos origin,
            @Share("wildfiresSoil") LocalRef<LevelChunk> ref) {
        EcologyProbe probe = EcologyProbe.current();
        long started = probe == null ? 0L : System.nanoTime();
        boolean used = false;
        try {
            if (probe != null && !probe.enabled(EcologyProbe.SOIL)) {
                return original.call(level, pos);
            }
            if (level.getClass() == ServerLevel.class && EcologyReads.local(level, pos)
                    && EcologyReads.ownColumn(pos.getX(), pos.getZ(), origin.getX() >> 4, origin.getZ() >> 4)) {
                int x = pos.getX() >> 4, z = pos.getZ() >> 4;
                LevelChunk chunk = ref.get();
                if (chunk == null) {
                    chunk = level.getChunkSource().getChunkNow(x, z);
                    if (chunk != null) ref.set(chunk);
                }
                if (chunk != null && chunk.getPos().x == x && chunk.getPos().z == z) {
                    used = true;
                    return chunk.getBlockState(pos);
                }
            }
            return original.call(level, pos);
        } finally {
            if (probe != null) probe.record(EcologyProbe.SOIL, started, used);
        }
    }

    // Writes can run arbitrary neighbor callbacks. Drop the reference first.
    @Inject(method = "m_213898_", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;m_46597_(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private void wildfires$beforeWrite(CallbackInfo ci, @Share("wildfiresSoil") LocalRef<LevelChunk> ref) {
        ref.set(null);
    }

    // The propagation check follows the candidate read. Restrict reuse to the
    // exact base class. Subclasses may supply their own canPropagate/canBeGrass.
    @WrapOperation(method = "m_213898_", require = 0, allow = 1,
            at = @At(value = "INVOKE", target = "Lnet/dries007/tfc/common/blocks/soil/ConnectedGrassBlock;canPropagate(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z"))
    private boolean wildfires$spread(ConnectedGrassBlock block, BlockState grass, LevelReader reader, BlockPos pos,
            Operation<Boolean> original, @Share("wildfiresSoil") LocalRef<LevelChunk> ref) {
        EcologyProbe probe = EcologyProbe.current();
        long started = probe == null ? 0L : System.nanoTime();
        boolean used = false;
        try {
            if (probe != null && !probe.enabled(EcologyProbe.SPREAD)) {
                return original.call(block, grass, reader, pos);
            }
            LevelChunk chunk = ref.get();
            if (block.getClass() != ConnectedGrassBlock.class || reader.getClass() != ServerLevel.class
                    || chunk == null || !EcologyReads.ownColumn(pos.getX(), pos.getZ(), chunk.getPos().x, chunk.getPos().z)
                    || pos.getY() + 1 >= reader.getMaxBuildHeight() || reader.isOutsideBuildHeight(pos)) {
                return original.call(block, grass, reader, pos);
            }
            BlockPos above = new BlockPos(pos.getX(), pos.getY() + 1, pos.getZ());
            BlockState top = chunk.getBlockState(above);
            // Allow modded opacity/shape callbacks to change the world before the
            // final fluid read. Only fold the common, inert vanilla air case.
            if (top != net.minecraft.world.level.block.Blocks.AIR.defaultBlockState() || !top.getFluidState().isEmpty()) {
                return original.call(block, grass, reader, pos);
            }
            used = true;
            return Helpers.isBlock(top, TFCTags.Blocks.SNOW)
                    || LightEngine.getLightBlockInto(reader, grass, pos, top, above, Direction.UP,
                            top.getLightBlock(reader, above)) < reader.getMaxLightLevel();
        } finally {
            if (probe != null) probe.record(EcologyProbe.SPREAD, started, used);
        }
    }
}
