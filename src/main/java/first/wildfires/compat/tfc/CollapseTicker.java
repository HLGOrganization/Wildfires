package first.wildfires.compat.tfc;

import first.wildfires.mixin.tfc.CollapseAccess;
import net.dries007.tfc.util.tracker.Collapse;
import net.minecraft.core.BlockPos;

import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Per-level merge window and bounded propagation rounds. */
public final class CollapseTicker {
    public static final int MAX_QUEUED_POSITIONS_PER_TICK = 32;
    private CollapseTicker() {
    }

    /** One empty set of deferrals, keyed by the queue list itself so TFC's own {@code clear()} can find it. */
    public static Map<List<BlockPos>, Deferred> newDeferrals() {
        return new IdentityHashMap<>();
    }

    // The list remains complete for TFC's NBT stream. Only tick's iterator sees a slice.
    public static final class Deferred extends java.util.LinkedList<BlockPos> {
        private int remaining;
        private int slice;
        private double radius;
        private CollapseAccess owner;

        public java.util.Iterator<BlockPos> batch() {
            return subList(0, slice).iterator();
        }
    }

    public static void defer(Collapse collapse, Map<List<BlockPos>, Deferred> active) {
        CollapseAccess access = (CollapseAccess) collapse;
        List<BlockPos> positions = access.wildfires$getNextPositions();
        Deferred q;
        if (positions instanceof Deferred existing) {
            q = existing;
        } else {
            if (positions.size() <= MAX_QUEUED_POSITIONS_PER_TICK) return;
            q = new Deferred();
            q.addAll(positions);
            access.wildfires$setNextPositions(q);
        }
        if (q.remaining == 0) q.remaining = q.size();
        q.slice = Math.min(q.remaining, MAX_QUEUED_POSITIONS_PER_TICK);
        q.radius = access.wildfires$getRadiusSquared();
        q.owner = access;
        active.put(q, q);
    }

    public static boolean placeTail(List<BlockPos> positions, Map<List<BlockPos>, Deferred> active) {
        Deferred q = active.get(positions);
        if (q == null) return false;
        for (int i = 0; i < q.slice; i++) q.removeFirst();
        q.remaining -= q.slice;
        return true;
    }

    public static void finish(Map<List<BlockPos>, Deferred> active) {
        for (Deferred q : active.values()) {
            // TFC appends successes behind the untouched prefix. At the round boundary
            // every entry left is a success, even if the final slice had none.
            boolean decay = q.remaining == 0 && !q.isEmpty();
            q.owner.wildfires$setRadiusSquared(decay ? q.radius * 0.8D : q.radius);
            q.owner = null;
        }
        active.clear();
    }

    public static int remaining(List<BlockPos> positions) {
        return positions instanceof Deferred q ? q.remaining : 0;
    }

    public static List<BlockPos> restore(List<BlockPos> positions, int remaining) {
        if (remaining <= 0 || remaining >= positions.size()) return positions;
        Deferred q = new Deferred();
        q.addAll(positions);
        q.remaining = remaining;
        return q;
    }

    // Only identical spheres share propagation rules. Keep independent vertical layers separate.
    private record Sphere(BlockPos center, double radiusSquared) {}
    private static final class Group {
        final Collapse first;
        Set<BlockPos> seen;
        Group(Collapse first) { this.first = first; }
    }

    public static final class Window {
        private final Map<Sphere, Group> groups = new HashMap<>();
        public void clear() { groups.clear(); }

        public boolean merge(Collapse incoming) {
            CollapseAccess source = (CollapseAccess) incoming;
            Sphere key = new Sphere(source.wildfires$getCenterPos().immutable(), source.wildfires$getRadiusSquared());
            Group group = groups.computeIfAbsent(key, ignored -> new Group(incoming));
            if (group.first == incoming) return false;
            List<BlockPos> target = ((CollapseAccess) group.first).wildfires$getNextPositions();
            if (group.seen == null) group.seen = new HashSet<>(target);
            for (BlockPos pos : source.wildfires$getNextPositions()) {
                if (group.seen.add(pos)) target.add(pos);
            }
            return true;
        }
    }
}
