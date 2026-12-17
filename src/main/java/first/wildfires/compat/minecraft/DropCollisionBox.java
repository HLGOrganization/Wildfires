package first.wildfires.compat.minecraft;

import net.minecraft.world.phys.AABB;

/** Only created for a plain server drop's noCollision call. The entity broad phase
 * uses inflate(1e-7) in MC 1.20.1. Other boxes fall through to a normal scan. */
public final class DropCollisionBox extends AABB {
    public static final boolean ENABLED = !Boolean.getBoolean("wildfires.disableDropIndex");

    public DropCollisionBox(AABB box) {
        super(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
    }

    @Override
    public AABB inflate(double amount) {
        AABB inflated = super.inflate(amount);
        return amount == 1.0E-7D ? new Search(inflated) : inflated;
    }

    public static final class Search extends AABB {
        private Search(AABB box) {
            super(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
        }
    }
}
