package first.wildfires.compat.minecraft;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/** No retained world references, spawn results, biome or height snapshots. */
public final class EcologyReads {
    private EcologyReads() {}

    public static boolean interior(int x, int z, int radius) {
        int a = x & 15, b = z & 15;
        return a >= radius && a < 16 - radius && b >= radius && b < 16 - radius;
    }

    public static boolean ownColumn(int x, int z, int cx, int cz) {
        return x >= -30000000 && x < 30000000 && z >= -30000000 && z < 30000000
                && (x >> 4) == cx && (z >> 4) == cz;
    }

    public static boolean local(ServerLevel level, BlockPos pos) {
        return level.getServer().isSameThread() && !level.isDebug()
                && !level.isOutsideBuildHeight(pos);
    }

    // Level.getHeight returns one above the chunk height. TFE subtracts one itself.
    public static int height(Level level, Heightmap.Types type, int x, int z, LevelChunk chunk) {
        EcologyProbe probe = EcologyProbe.current();
        if (probe != null && !probe.spawning()) probe = null;
        long started = probe == null ? 0L : System.nanoTime();
        boolean used = false;
        try {
            if (probe != null && !probe.enabled(EcologyProbe.HEIGHT)) {
                return level.getHeight(type, x, z);
            }
            if (level.getClass() == ServerLevel.class && level instanceof ServerLevel server && server.getServer().isSameThread() && !level.isDebug()
                    && chunk != null && chunk.getLevel() == level
                    && ownColumn(x, z, chunk.getPos().x, chunk.getPos().z)
                    && server.hasChunk(x >> 4, z >> 4)
                    && server.getChunkSource().getChunkNow(x >> 4, z >> 4) == chunk) {
                used = true;
                return chunk.getHeight(type, x & 15, z & 15) + 1;
            }
            return level.getHeight(type, x, z);
        } finally {
            if (probe != null) probe.record(EcologyProbe.HEIGHT, started, used);
        }
    }
}
