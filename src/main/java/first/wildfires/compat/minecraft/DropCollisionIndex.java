package first.wildfires.compat.minecraft;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;

/** One index per entity section. Ordinary item mutations don't invalidate the other
 * candidates. Geometry is never cached. Only queried on the server thread. */
public final class DropCollisionIndex<T> {
    private static final int MIN_DROPS = 16;
    private final Class<?> ordinary;
    private int drops;
    private List<T> others;

    public DropCollisionIndex(Class<?> ordinary) {
        this.ordinary = ordinary;
    }

    public void added(T entity) {
        if (entity.getClass() == ordinary) drops++;
        else others = null;
    }

    public void removed(T entity) {
        if (entity.getClass() == ordinary) {
            if (--drops < MIN_DROPS) others = null;
        } else others = null;
    }

    public boolean empty() { return drops == 0; }

    public Iterator<T> candidates(Collection<T> storage) {
        if (drops < MIN_DROPS) return storage.iterator();
        if (others == null || others.size() + drops != storage.size()) {
            List<T> fresh = new ArrayList<>();
            for (T entity : storage) {
                if (entity.getClass() != ordinary) fresh.add(entity);
            }
            if (fresh.size() + drops != storage.size()) return storage.iterator();
            others = fresh;
        }
        return others.iterator();
    }
}
