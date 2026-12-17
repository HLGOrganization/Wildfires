package first.wildfires.compat.minecraft;

import first.wildfires.Wildfires;
import java.nio.file.Files;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

/** Temporary, opt-in, one measurement per JVM. Never advances a game RNG.
 * Only one implementation runs for each operation. Times include fallback
 * work but exclude aggregate logging and the common injected call boundary.
 */
@Mod.EventBusSubscriber(modid = Wildfires.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class EcologyProbe {
    public static final int SOIL = 0, SPREAD = 1, AREA = 2, HEIGHT = 3, FLUID = 4, GRASS = 5, SPAWN = 6;
    private static final String[] NAMES = {"soil","spread","area","height","fluid","grass","spawn"};
    static final int WARM = 1200, WINDOW = 10, ROUND = 16 * WINDOW, TOTAL = 12 * ROUND;
    private static boolean checked, enabled;
    private static final EcologyProbe[] groups = new EcologyProbe[16];
    private static int ticks;
    private static volatile EcologyProbe active;
    private static Thread owner;
    private final int mode;
    private final long[] calls = new long[7], hits = new long[7], nanos = new long[7], slow = new long[7];
    private long positions, candidates, callbacks, added, spawnStart;
    private int elapsed, spawnDepth;

    private EcologyProbe(int mode) {
        this.mode = mode;
    }

    // Rotate the 16 combinations each round to break periodic alignment.
    static int modeAt(int tick) {
        int round = tick / ROUND;
        return ((tick / WINDOW) * (5 + 2 * (round % 4)) + round * 7) & 15;
    }

    static boolean use(int mode, int op) {
        return switch (op) {
            case SOIL -> (mode & 3) >= 1;
            case SPREAD -> (mode & 3) >= 2;
            case AREA -> (mode & 3) == 3;
            case HEIGHT -> (mode & 4) != 0;
            case FLUID -> (mode & 8) != 0;
            default -> true;
        };
    }

    public static EcologyProbe current() {
        EcologyProbe p = active;
        return p != null && owner == Thread.currentThread() ? p : null;
    }

    public boolean spawning() { return spawnDepth > 0; }
    public boolean enabled(int op) { return use(mode, op); }

    public void record(int op, long start, boolean hit) {
        long ns = System.nanoTime() - start;
        calls[op]++;
        if (hit) hits[op]++;
        nanos[op] += ns;
        if (ns > 50000L) slow[op]++;
    }

    public void enterSpawn() {
        if (spawnDepth++ == 0) spawnStart = System.nanoTime();
    }

    public void leaveSpawn() {
        if (spawnDepth > 0 && --spawnDepth == 0) record(SPAWN, spawnStart, false);
    }

    public void position() { if (spawnDepth > 0) positions++; }
    public void candidate() { if (spawnDepth > 0) candidates++; }
    public void afterSpawn(boolean inWorld) {
        if (spawnDepth > 0) {
            callbacks++;
            if (inWorld) added++;
        }
    }

    @SubscribeEvent
    public static void levelTick(TickEvent.LevelTickEvent event) {
        if (!(event.level instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || !level.getServer().isSameThread()) return;
        if (!checked) {
            checked = true;
            enabled = Files.isRegularFile(FMLPaths.CONFIGDIR.get().resolve("wildfires-eco-probe.enabled"));
        }
        if (!enabled) return;
        if (event.phase == TickEvent.Phase.START) {
            active = null;
            owner = null;
            if (ticks >= WARM + TOTAL || level.players().isEmpty()) return;
            if (ticks == 0) System.out.println("[WF-ECO] warming 1200 ticks, then 1920 measured ticks");
            int sample = ticks++ - WARM;
            if (sample < 0) return;
            int mode = modeAt(sample);
            var group = groups[mode];
            if (group == null) groups[mode] = group = new EcologyProbe(mode);
            group.spawnDepth = 0;
            group.elapsed++;
            owner = Thread.currentThread();
            active = group;
        } else if (active != null) {
            active = null;
            owner = null;
            int measured = ticks - WARM;
            if (measured % (ROUND * 4) == 0) {
                for (var group : groups) if (group != null) group.report(measured);
                if (measured == TOTAL) {
                    enabled = false;
                    System.out.println("[WF-ECO] done; normal optimized paths restored");
                }
            }
        }
    }

    private void report(int measured) {
        StringBuilder line = new StringBuilder("[WF-ECO] at=").append(measured).append(" mode=").append(mode)
                .append(" ticks=").append(elapsed).append(" positions=").append(positions)
                .append(" candidates=").append(candidates).append(" callbacks=").append(callbacks)
                .append(" added=").append(added);
        // Cumulative values by mode, in calls/hits/nanoseconds/over-50us order.
        for (int i = 0; i < NAMES.length; i++) {
            line.append(' ').append(NAMES[i]).append('=').append(calls[i]).append('/')
                    .append(hits[i]).append('/').append(nanos[i]).append('/').append(slow[i]);
        }
        System.out.println(line);
    }
}
