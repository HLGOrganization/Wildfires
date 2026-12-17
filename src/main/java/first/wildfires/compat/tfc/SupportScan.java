package first.wildfires.compat.tfc;

import java.util.BitSet;
import java.util.HashSet;
import java.util.Set;
import java.lang.ref.WeakReference;
import net.dries007.tfc.util.Support;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunkSection;

public final class SupportScan {
    private static final boolean PROFILE = Boolean.getBoolean("wildfires.support.profile");
    private static final ThreadLocal<long[]> COUNTS = ThreadLocal.withInitial(() -> new long[5]);
    private static WeakReference<Level> cachedLevel = new WeakReference<>(null);
    private static BlockPos cachedPos;
    private static long cachedTick;
    private static SupportScan cached;

    public boolean incomplete() { return skipped != 0; }
    public boolean supported;
    public final Set<BlockPos> unsupported = new HashSet<>();
    private int reads;
    private int skipped;

    public static void invalidate(BlockPos pos, net.minecraft.world.level.block.state.BlockState before,
            net.minecraft.world.level.block.state.BlockState after) {
        if (cached == null) return;
        var range = Support.getSupportCheckRange();
        if (Math.abs(pos.getX() - cachedPos.getX()) <= 4 + range.horizontal()
                && Math.abs(pos.getZ() - cachedPos.getZ()) <= 4 + range.horizontal()
                && Math.abs(pos.getY() - cachedPos.getY()) <= 2 + Math.max(range.down(), range.up())) {
            if (Support.get(before) != Support.get(after)) cached = null;
        }
    }

    // Only called by the client tooltip. Never memoize server decisions.
    public static SupportScan tooltip(Level level, BlockPos pos) {
        if (cached != null && cachedLevel.get() == level && cachedTick == level.getGameTime()
                && cachedPos.equals(pos)) {
            if (PROFILE) COUNTS.get()[3]++;
            return cached;
        }
        SupportScan result = new SupportScan(level, pos.offset(-4,-2,-4), 9,5,9, pos);
        cachedLevel = new WeakReference<>(level);
        cachedPos = pos.immutable();
        cachedTick = level.getGameTime();
        cached = result;
        return result;
    }

    public SupportScan(Level level, BlockPos lo, int nx, int ny, int nz, BlockPos point) {
        long start = PROFILE ? System.nanoTime() : 0;
        BitSet missing = null;
        if (point == null || nx > 1) {
            missing = new BitSet(nx * ny * nz);
            missing.set(0, nx * ny * nz);
        }
        scan(level, lo, nx, ny, nz, missing, point);
        if (missing != null) {
            for (int i = missing.nextSetBit(0); i >= 0; i = missing.nextSetBit(i + 1)) {
                unsupported.add(lo.offset(i % nx, (i / nx) % ny, i / (nx * ny)));
            }
        }
        if (PROFILE) {
            long[] stats = COUNTS.get();
            stats[0]++;
            stats[1] += System.nanoTime() - start;
            stats[2] += reads;
            stats[4] += skipped;
            if (stats[0] == 100) {
                com.mojang.logging.LogUtils.getLogger().info("Support scans side={} queries={} totalUs={} reads={} hits={} absentChunks={}",
                        level.isClientSide, stats[0], stats[1] / 1000, stats[2], stats[3], stats[4]);
                java.util.Arrays.fill(stats, 0);
            }
        }
    }

    private void scan(Level level, BlockPos lo, int nx, int ny, int nz, BitSet missing, BlockPos point) {
        var range = Support.getSupportCheckRange();
        int h = range.horizontal();
        int x0 = lo.getX() - h, x1 = lo.getX() + nx - 1 + h;
        int z0 = lo.getZ() - h, z1 = lo.getZ() + nz - 1 + h;
        int y0 = Math.max(level.getMinBuildHeight(), lo.getY() - range.down());
        int y1 = Math.min(level.getMaxBuildHeight() - 1, lo.getY() + ny - 1 + range.up());
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int cx = x0 >> 4; cx <= (x1 >> 4); cx++) {
            for (int cz = z0 >> 4; cz <= (z1 >> 4); cz++) {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    skipped++;
                    // Unknown columns are protected. Jade hides incomplete results.
                    {
                        int left = (cx << 4) - h, right = (cx << 4) + 15 + h;
                        int front = (cz << 4) - h, back = (cz << 4) + 15 + h;
                        if (point != null && point.getX() >= left && point.getX() <= right
                                && point.getZ() >= front && point.getZ() <= back) supported = true;
                        if (missing != null) {
                            int a = Math.max(0, left - lo.getX()), b = Math.min(nx, right - lo.getX() + 1);
                            for (int z = Math.max(0, front - lo.getZ()); z <= Math.min(nz - 1, back - lo.getZ()); z++) {
                                for (int y = 0; y < ny; y++) {
                                    int row = (z * ny + y) * nx;
                                    if (a < b) missing.clear(row + a, row + b);
                                }
                            }
                        }
                    }
                    continue;
                }
                for (int sy = y0 >> 4; sy <= (y1 >> 4); sy++) {
                    LevelChunkSection section = chunk.getSection(level.getSectionIndex(sy << 4));
                    if (section.hasOnlyAir() || !section.maybeHas(state -> Support.get(state) != null)) continue;
                    for (int y = Math.max(y0, sy << 4); y <= Math.min(y1, (sy << 4) + 15); y++) {
                        for (int z = Math.max(z0, cz << 4); z <= Math.min(z1, (cz << 4) + 15); z++) {
                            for (int x = Math.max(x0, cx << 4); x <= Math.min(x1, (cx << 4) + 15); x++) {
                                if (PROFILE) reads++;
                                Support s = Support.get(section.getBlockState(x & 15, y & 15, z & 15));
                                if (s == null) continue;
                                // Point and area use opposite vertical offsets in TFC 3.2.30.
                                if (point != null && !supported && s.canSupport(cursor.set(x,y,z), point)) supported = true;
                                if (missing != null && !missing.isEmpty()) {
                                    cover(missing, nx, ny, nz, x - lo.getX(), y - lo.getY(),
                                            z - lo.getZ(), s.getSupportHorizontal(), s.getSupportDown(), s.getSupportUp());
                                }
                                if ((point == null || supported) && (missing == null || missing.isEmpty())) return;
                            }
                        }
                    }
                }
            }
        }
    }

    private static void cover(BitSet missing, int nx, int ny, int nz,
            int x, int y, int z, int h, int down, int up) {
        int start = Math.max(0, x - h), end = Math.min(nx, x + h + 1);
        if (start >= end) return;
        for (int k = Math.max(0, z - h); k <= Math.min(nz - 1, z + h); k++) {
            for (int j = Math.max(0, y - down); j <= Math.min(ny - 1, y + up); j++) {
                int row = (k * ny + j) * nx;
                missing.clear(row + start, row + end);
            }
        }
    }
}
