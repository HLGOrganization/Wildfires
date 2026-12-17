package first.wildfires.mixin.minecraft;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import first.wildfires.compat.minecraft.EcologyReads;
import first.wildfires.compat.minecraft.EcologyProbe;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Forge 47.4.10 and 47.4.23 read the candidate state then immediately read its fluid at
// the same position. Only share that first pair, never the result of a spawn check.
@Mixin(value = NaturalSpawner.class, priority = 900)
public abstract class SpawnReadMixin {
    // Only count attempts nested inside the natural spawnForChunk call.
    @Inject(method = "m_47029_", remap = false, at = @At("HEAD"), require = 0)
    private static void wildfires$spawnStart(CallbackInfo ci) {
        EcologyProbe p = EcologyProbe.current();
        if (p != null) p.enterSpawn();
    }

    @Inject(method = "m_47029_", remap = false, at = @At("RETURN"), require = 0)
    private static void wildfires$spawnEnd(CallbackInfo ci) {
        EcologyProbe p = EcologyProbe.current();
        if (p != null) p.leaveSpawn();
    }

    @Inject(method = "m_47038_", remap = false, require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;m_45924_(DDDDZ)Lnet/minecraft/world/entity/player/Player;"))
    private static void wildfires$position(CallbackInfo ci) {
        EcologyProbe p = EcologyProbe.current();
        if (p != null) p.position();
    }

    @Inject(method = "m_47038_", remap = false, require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/NaturalSpawner;m_220421_(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/MobCategory;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/chunk/ChunkGenerator;Lnet/minecraft/world/level/biome/MobSpawnSettings$SpawnerData;Lnet/minecraft/core/BlockPos$MutableBlockPos;D)Z"))
    private static void wildfires$checkCandidate(CallbackInfo ci) {
        EcologyProbe p = EcologyProbe.current();
        if (p != null) p.candidate();
    }

    // Observe the root mob after addFreshEntityWithPassengers. Preserve the exact
    // callback argument even when a Forge event rejected or removed the entity.
    @ModifyArg(method = "m_47038_", remap = false, index = 0, require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/NaturalSpawner$AfterSpawnCallback;m_47100_(Lnet/minecraft/world/entity/Mob;Lnet/minecraft/world/level/chunk/ChunkAccess;)V"))
    private static Mob wildfires$observeAdded(Mob mob) {
        EcologyProbe p = EcologyProbe.current();
        if (p != null) p.afterSpawn(mob.isAddedToWorld() && !mob.isRemoved());
        return mob;
    }

    @ModifyExpressionValue(method = "canSpawnAtBody", remap = false, require = 0,
            at = @At(value = "INVOKE", ordinal = 0, remap = true,
                    target = "Lnet/minecraft/world/level/LevelReader;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private static BlockState wildfires$candidate(BlockState state, @Share("wildfiresCandidate") LocalRef<BlockState> ref) {
        ref.set(state);
        return state;
    }

    @WrapOperation(method = "canSpawnAtBody", remap = false, require = 0,
            at = @At(value = "INVOKE", ordinal = 0, remap = true,
                    target = "Lnet/minecraft/world/level/LevelReader;getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;"))
    private static FluidState wildfires$candidateFluid(LevelReader reader, BlockPos pos, Operation<FluidState> original,
            @Share("wildfiresCandidate") LocalRef<BlockState> ref) {
        EcologyProbe probe = EcologyProbe.current();
        if (probe != null && !probe.spawning()) probe = null;
        long started = probe == null ? 0L : System.nanoTime();
        boolean used = false;
        try {
            if (probe != null && !probe.enabled(EcologyProbe.FLUID)) {
                return original.call(reader, pos);
            }
            BlockState state = ref.get();
            if (state != null && reader.getClass() == ServerLevel.class && EcologyReads.local((ServerLevel)reader, pos)) {
                used = true;
                return state.getFluidState();
            }
            return original.call(reader, pos);
        } finally {
            if (probe != null) probe.record(EcologyProbe.FLUID, started, used);
        }
    }
}
