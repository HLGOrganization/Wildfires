package first.wildfires.compat.minecraft;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Run with java first.wildfires.compat.minecraft.DropCollisionIndexTest. */
public final class DropCollisionIndexTest {
    static class Drop {}
    static class CustomDrop extends Drop {}
    static class Obstacle { boolean collidable; }

    public static void main(String[] args) {
        var index = new DropCollisionIndex<Object>(Drop.class);
        List<Object> section = new ArrayList<>();
        Random random = new Random(1217);
        for (int step = 0; step < 10000; step++) {
            if (section.isEmpty() || (section.size() < 300 && random.nextBoolean())) {
                Object entity = switch (random.nextInt(10)) {
                    case 0 -> new CustomDrop();
                    case 1 -> new Obstacle();
                    default -> new Drop();
                };
                section.add(entity);
                index.added(entity);
            } else {
                index.removed(section.remove(random.nextInt(section.size())));
            }
            List<Object> expected = new ArrayList<>();
            for (Object value : section) if (value.getClass() != Drop.class) expected.add(value);
            if (section.size() - expected.size() < 16) expected = section;
            for (int pass = 0; pass < 2; pass++) {
                Iterator<Object> actual = index.candidates(section);
                for (Object entity : expected) if (!actual.hasNext() || actual.next() != entity) throw new AssertionError(step);
                if (actual.hasNext()) throw new AssertionError(step);
            }
        }
        while (!section.isEmpty()) index.removed(section.remove(section.size() - 1));
        if (!index.empty()) throw new AssertionError("unload");
        for (int i = 0; i < 1000; i++) section.add(new Drop());
        var moving = new Obstacle();
        section.add(moving);
        section.add(new CustomDrop());
        for (Object entity : section) index.added(entity);
        int tested = 0, hits = 0;
        for (int query = 0; query < 1000; query++) {
            moving.collidable = (query & 1) == 0;
            var items = index.candidates(section);
            while (items.hasNext()) {
                tested++;
                if (items.next() instanceof Obstacle obstacle && obstacle.collidable) hits++;
            }
        }
        if (tested != 2000 || hits != 500) throw new AssertionError("stale geometry or missed subclass");
        System.out.println("10000 mutations OK; dense candidate checks 1002000 -> " + tested + ", hits " + hits);
    }
}
