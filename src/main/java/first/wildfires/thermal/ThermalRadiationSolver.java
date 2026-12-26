package first.wildfires.thermal;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** Receiver-driven line-of-sight surface radiation; no persistent radiation grid is created. */
final class ThermalRadiationSolver {

    private static final float MINIMUM_CONTRIBUTION = 0.1F;
    private static final long LOS_CACHE_TICKS = 10L;
    private static final long LOS_CACHE_RETENTION_TICKS = 200L;
    private static final int MAX_NEW_RAYS_PER_TICK = 64;
    private static final Map<ServerLevel, RadiationState> STATES = new WeakHashMap<>();

    private ThermalRadiationSolver() {
    }

    static final float MAX_DISTANCE = 10F;

    static float fuelRadiation(float fuel) {
        return Float.isFinite(fuel) && fuel > 0F ? fuel / 50F : 0F;
    }

    // One block is one metre. A single face reaches half strength at four metres.
    static double viewFactor(double distance, double area, double cosine) {
        if (distance > MAX_DISTANCE || cosine <= 0D) return 0D;
        return Math.min(1D, area * cosine / (1D + distance * distance / 16D));
    }

    static float sample(ServerLevel level, ThermalWorldManager manager, ServerPlayer player,
                        BlockPos targetPosition, float airTemperature) {
        if (!ThermalConfig.radiationEnabled()) {
            return airTemperature;
        }
        Float directRadiation = directSourceRadiationTemperature(level, targetPosition);
        if (directRadiation != null) {
            double effective = airTemperature + directRadiation;
            return Double.isFinite(effective) ? (float) effective : airTemperature;
        }
        Vec3 target = player == null
                ? Vec3.atCenterOf(targetPosition)
                : new Vec3(player.getX(), player.getBoundingBox().getCenter().y, player.getZ());
        double weightedRadiation = 0.0D;

        for (ThermalWorldManager.RadiantPatch patch : manager.radiantPatchesNear(targetPosition)) {
            Float decay = patch.radiationDecayPerBlock();
            if (decay == null || patch.area() <= 0.0F) {
                continue;
            }
            Vec3 source = patch.closestPoint(target);
            Vec3 ray = target.subtract(source);
            double distance = ray.length();
            if (distance <= 0.001D || distance > MAX_DISTANCE) {
                continue;
            }
            Vec3 direction = ray.scale(1.0D / distance);
            double cosine = direction.x * patch.direction().getStepX()
                    + direction.y * patch.direction().getStepY()
                    + direction.z * patch.direction().getStepZ();
            if (cosine <= 0.0D) {
                continue;
            }
            LosKey key = new LosKey(patch.identity(), patch.direction().ordinal(), targetPosition.asLong());
            VisibilityLookup lookup = lookupVisibility(level, key);
            Boolean visible = lookup.cachedVisibility();
            if (lookup.traceRequired()) {
                visible = isVisible(level, player, source, target);
                storeVisibility(level, key, visible);
            }
            if (visible == null || !visible) {
                continue;
            }
            weightedRadiation += patch.radiationTemperature() * viewFactor(distance, patch.area(), cosine);
        }
        double effective = airTemperature + weightedRadiation;
        return Double.isFinite(effective) ? (float) effective : airTemperature;
    }

    @Nullable
    private static Float directSourceRadiationTemperature(ServerLevel level, BlockPos receiverPosition) {
        if (level.isOutsideBuildHeight(receiverPosition) || !level.hasChunkAt(receiverPosition)) {
            return null;
        }
        BlockState state = level.getBlockState(receiverPosition);
        if (!ThermalSourceRegistry.isRegisteredBlock(state)) {
            return null;
        }
        ThermalSourceRegistry.ResolvedThermalSource source =
                ThermalSourceRegistry.resolve(level, receiverPosition, state);
        return selectDirectSourceRadiation(source);
    }

    /** Pure selection contract used by the runtime single-cell lookup and regression tests. */
    @Nullable
    static Float selectDirectSourceRadiation(@Nullable ThermalSourceRegistry.ResolvedThermalSource source) {
        if (source == null || !source.active()) {
            return null;
        }
        Float temperature = source.radiationTemperature();
        return temperature != null && Math.abs(temperature) >= MINIMUM_CONTRIBUTION
                ? temperature : null;
    }

    static synchronized void invalidate(ServerLevel level) {
        RadiationState state = STATES.get(level);
        if (state != null) {
            state.cache.clear();
        }
    }

    static synchronized void clear(ServerLevel level) {
        STATES.remove(level);
    }

    static synchronized RadiationDiagnostics diagnostics(ServerLevel level) {
        RadiationState state = STATES.get(level);
        if (state == null) {
            return new RadiationDiagnostics(0, 0L, 0L, 0L, 0L);
        }
        state.beginTick(level.getGameTime());
        return new RadiationDiagnostics(state.raysThisTick, state.totalRays, state.cacheHits,
                state.staleCacheUses, state.deferredRays);
    }

    private static boolean isVisible(ServerLevel level, ServerPlayer player, Vec3 source, Vec3 target) {
        if (!traversedChunksLoaded(level, source, target)) {
            return false;
        }
        HitResult result = level.clip(new ClipContext(source, target, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        return result.getType() == HitResult.Type.MISS
                || result.getLocation().distanceToSqr(target) < 0.04D;
    }

    /** Checks the ray corridor without asking ServerLevel for an unloaded chunk. */
    private static boolean traversedChunksLoaded(ServerLevel level, Vec3 source, Vec3 target) {
        double horizontalDistance = Math.max(Math.abs(target.x - source.x), Math.abs(target.z - source.z));
        int steps = Math.max(1, (int) Math.ceil(horizontalDistance / 8.0D));
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int step = 0; step <= steps; step++) {
            double progress = step / (double) steps;
            cursor.set((int) Math.floor(source.x + (target.x - source.x) * progress),
                    (int) Math.floor(source.y + (target.y - source.y) * progress),
                    (int) Math.floor(source.z + (target.z - source.z) * progress));
            if (level.isOutsideBuildHeight(cursor) || !level.hasChunkAt(cursor)) {
                return false;
            }
        }
        return true;
    }

    private static synchronized VisibilityLookup lookupVisibility(ServerLevel level, LosKey key) {
        RadiationState state = STATES.computeIfAbsent(level, ignored -> new RadiationState());
        state.beginTick(level.getGameTime());
        LosEntry entry = state.cache.get(key);
        long age = entry == null ? Long.MAX_VALUE : level.getGameTime() - entry.tick();
        if (entry != null && age > LOS_CACHE_RETENTION_TICKS) {
            state.cache.remove(key);
            entry = null;
        }
        if (entry != null && age <= LOS_CACHE_TICKS) {
            state.cacheHits++;
            return new VisibilityLookup(entry.visible(), false);
        }
        if (state.raysThisTick < MAX_NEW_RAYS_PER_TICK) {
            state.raysThisTick++;
            state.totalRays++;
            return new VisibilityLookup(entry == null ? null : entry.visible(), true);
        }
        if (entry != null) {
            state.staleCacheUses++;
            return new VisibilityLookup(entry.visible(), false);
        }
        state.deferredRays++;
        return new VisibilityLookup(null, false);
    }

    private static synchronized void storeVisibility(ServerLevel level, LosKey key, boolean visible) {
        STATES.computeIfAbsent(level, ignored -> new RadiationState()).cache
                .put(key, new LosEntry(visible, level.getGameTime()));
    }

    record RadiationDiagnostics(int raysThisTick, long totalRays, long cacheHits,
                                long staleCacheUses, long deferredRays) {
    }

    private record LosKey(long patchIdentity, int direction, long targetPosition) {
    }

    private record LosEntry(boolean visible, long tick) {
    }

    private record VisibilityLookup(Boolean cachedVisibility, boolean traceRequired) {
    }

    private static final class RadiationState {
        private final Map<LosKey, LosEntry> cache = new HashMap<>();
        private long budgetTick = Long.MIN_VALUE;
        private long lastPruneTick = Long.MIN_VALUE;
        private int raysThisTick;
        private long totalRays;
        private long cacheHits;
        private long staleCacheUses;
        private long deferredRays;

        private void beginTick(long tick) {
            if (budgetTick != tick) {
                budgetTick = tick;
                raysThisTick = 0;
            }
            if (lastPruneTick == Long.MIN_VALUE || tick - lastPruneTick >= LOS_CACHE_RETENTION_TICKS) {
                cache.entrySet().removeIf(entry -> tick - entry.getValue().tick() > LOS_CACHE_RETENTION_TICKS);
                lastPruneTick = tick;
            }
        }
    }
}
