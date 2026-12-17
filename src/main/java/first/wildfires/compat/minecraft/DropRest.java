package first.wildfires.compat.minecraft;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Server-only shortcuts. No persisted state or skipped entity ticks. */
public final class DropRest {
    public interface Owner { DropRest wildfires$rest(); }
    public interface Eyes { void wildfires$markEye(TagKey<Fluid> tag); }
    private static final boolean ENABLED = !Boolean.getBoolean("wildfires.disableDropRest");
    private static final boolean PROFILE = Boolean.getBoolean("wildfires.dropProfile");
    private static int ticks, ready, fluids, contacts, scans, clears;

    static final class Gate {
        private int count;
        void reset() { count = 0; }

        boolean advance(boolean eligible, boolean same, int phase) {
            count = !eligible ? 0 : !same ? 1 : Math.min(20, count + 1);
            return count == 20 && phase % 20 != 0;
        }

        // Wake immediately, but spread rebuilds among 20 buckets even in busy sections.
        static boolean rebuild(int phase) {
            return Math.floorMod(phase, 20) == 1;
        }

        static boolean interior(int x, int z) {
            return (x & 15) != 0 && (x & 15) != 15 && (z & 15) != 0 && (z & 15) != 15;
        }

        // Server-side only. Positive timers always take the full path, even for
        // fireproof items. Never invoke modded fireImmune() just to decide rest.
        static boolean inactiveFireTimer(int fireTicks) {
            return fireTicks <= 0;
        }

        static boolean gentle(double x, double y, double z) {
            return Math.abs(x) < 1e-8 && Math.abs(z) < 1e-8 && y >= -0.17 && y <= 0;
        }
    }

    private final Gate gate = new Gate();
    private final DropCell.Stamp stamp = new DropCell.Stamp();
    private Vec3 position, step;
    private ItemEntity stepOwner;
    private AABB bounds;
    private BlockState support, space;
    private boolean active, clear, expandedDry;
    private int lastTick;

    public static boolean canTrack(ItemEntity item) {
        return ENABLED && item.getClass() == ItemEntity.class && !item.isNoGravity()
                && item.level() instanceof ServerLevel server && server.getServer().isSameThread();
    }

    public void observe(ItemEntity item) {
        endTick();
        if (!canTrack(item)) {
            gate.reset();
            stamp.reset();
            return;
        }
        Vec3 v = item.getDeltaMovement();
        int phase = item.tickCount + item.getId();
        boolean still = item.onGround() && !item.noPhysics && !item.isPassenger()
                && Gate.gentle(v.x, v.y, v.z) && Gate.inactiveFireTimer(item.getRemainingFireTicks());
        boolean same = item.tickCount == lastTick + 1 && item.position().equals(position)
                && item.getBoundingBox().equals(bounds);
        lastTick = item.tickCount;
        position = item.position();
        bounds = item.getBoundingBox();
        if (!still || !same || phase % 100 == 0) stamp.reset();
        if (gate.advance(still, same, phase) && !item.isInWaterOrBubble()
                && !item.isInLava()) {
            active = Gate.rebuild(phase) ? prepare((ServerLevel) item.level(), item.blockPosition())
                    : support != null && stamp.valid();
        }
        if (PROFILE) {
            if (active) ready++;
            if (++ticks == 20000) {
                System.out.println("[Wildfires] trackedDropTicks=20000 eligible=" + ready + " dry=" + fluids
                        + " floor=" + contacts + " scans=" + scans + " clear=" + clears);
                ticks = ready = fluids = contacts = scans = clears = 0;
            }
        }
    }

    // A 3x3x3 volume spans at most two vertical sections. Never load a chunk for this.
    private boolean prepare(ServerLevel level, BlockPos p) {
        int x = p.getX(), y = p.getY(), z = p.getZ();
        if (bounds.minY != y || bounds.maxY + 0.3 >= y + 1
                || bounds.minX < x || bounds.maxX > x + 1 || bounds.minZ < z || bounds.maxZ > z + 1
                || y <= level.getMinBuildHeight() || y + 1 >= level.getMaxBuildHeight()) return false;
        LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        if (chunk == null) return false;
        DropCell low = (DropCell)chunk.getSection(level.getSectionIndex(y - 1)).getStates();
        DropCell high = (DropCell)chunk.getSection(level.getSectionIndex(y + 1)).getStates();
        if (stamp.matches(low, high)) return support != null;
        stamp.capture(low, high);
        support = null;
        clear = expandedDry = false;
        if (PROFILE) scans++;
        BlockState air = liveState(chunk, x, y, z);
        if (!air.isAir() || !air.getFluidState().isEmpty() || air.hasBlockEntity()
                || air.getBlock().hasDynamicShape() || !air.getCollisionShape(level, p).isEmpty()) return false;
        BlockPos below = p.below();
        BlockState base = liveState(chunk, x, y - 1, z);
        if (base.hasBlockEntity() || base.getBlock().hasDynamicShape()
                || !base.getFluidState().isEmpty() || !base.isCollisionShapeFullBlock(level, below)) return false;
        space = air;
        support = base;
        // The deflated vanilla query is inside one column. Check for shapes extending
        // into it from neighboring cells; chunk edges keep the original query.
        if (!Gate.interior(x, z)) return true;
        clear = expandedDry = true;
        for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            if (dx == 0 && dz == 0 && dy <= 0) continue;
            BlockState state = liveState(chunk, x + dx, y + dy, z + dz);
            if (state.hasBlockEntity() || state.getBlock().hasDynamicShape()
                    || state.hasLargeCollisionShape()) clear = false;
            if (dy <= 0 && !state.getFluidState().isEmpty()) expandedDry = false;
        }
        return true;
    }

    // Reading the section directly also covers palette writes that leave the
    // chunk's empty-section counters stale.
    private static BlockState liveState(LevelChunk chunk, int x, int y, int z) {
        return chunk.getSection(chunk.getSectionIndex(y)).getBlockState(x & 15, y & 15, z & 15);
    }

    // Resolve the live palettes at consumption time, not just at tick entry.
    private boolean unchanged(ItemEntity item, boolean contact) {
        if (!(item.level() instanceof ServerLevel level)) return false;
        BlockPos p = item.blockPosition();
        int x = p.getX(), y = p.getY(), z = p.getZ();
        if (y <= level.getMinBuildHeight() || y + 1 >= level.getMaxBuildHeight()) return false;
        LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        return chunk != null && stamp.matches(
                (DropCell)chunk.getSection(level.getSectionIndex(y - 1)).getStates(),
                (DropCell)chunk.getSection(level.getSectionIndex(y + 1)).getStates())
                && liveState(chunk, x, y, z) == space
                && (!contact || liveState(chunk, x, y - 1, z) == support);
    }

    private boolean current(ItemEntity item, boolean contact) {
        if (!active) return false;
        // An earlier callback in the same tick may have ignited or moved this drop.
        if (item.tickCount != lastTick || !Gate.inactiveFireTimer(item.getRemainingFireTicks())
                || item.noPhysics || item.isNoGravity() || !item.onGround() || item.isPassenger()
                || !position.equals(item.position()) || !bounds.equals(item.getBoundingBox()) || !unchanged(item, contact)) {
            endTick();
            stamp.reset();
            gate.reset();
            return false;
        }
        return true;
    }

    public boolean clear(ItemEntity item, AABB query) {
        if (!clear || !current(item, false) || query.minX < bounds.minX || query.maxX > bounds.maxX
                || query.minY < bounds.minY || query.maxY > bounds.maxY
                || query.minZ < bounds.minZ || query.maxZ > bounds.maxZ) return false;
        if (PROFILE) clears++;
        return true;
    }

    // Require the largest verified scan volume (0.3) to be dry for either radius.
    public boolean dry(ItemEntity item) {
        // Validate ignition and displacement even when a wet neighbor forces fallback.
        if (!current(item, false) || !expandedDry) return false;
        if (PROFILE) fluids++;
        return true;
    }

    public void beginStep(ItemEntity item, Vec3 delta) {
        endStep();
        if (active && delta.y < -1e-7 && Gate.gentle(delta.x, delta.y, delta.z)) {
            step = delta;
            stepOwner = item;
        }
    }

    public boolean blocked(Vec3 delta) {
        if (step == null || step != delta) return false;
        ItemEntity item = stepOwner;
        endStep();
        if (!current(item, true)) return false;
        if (PROFILE) contacts++;
        return true;
    }

    public void endStep() { step = null; stepOwner = null; }
    public void endTick() { active = false; endStep(); }
}
