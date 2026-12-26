package first.wildfires.event.forgeEvent;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.level.LevelAccessor;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod.EventBusSubscriber(modid = "wildfires")
public final class OpenWaterFishSpawns {
    private static final Set<String> OTHER_FISH = Set.of(
        "alexsmobs:blobfish", "alexsmobs:catfish", "alexsmobs:flying_fish",
        "alexsmobs:devils_hole_pupfish", "alexsmobs:frilled_shark", "alexsmobs:hammerhead_shark",
        "naturalist:anglerfish", "naturalist:bass", "naturalist:blobfish",
        "naturalist:great_white_shark", "naturalist:ray", "spawn:angler_fish",
        "spawn:bluefish", "spawn:pilot_fish", "spawn:sunfish", "spawn:tuna");

    // Reject before group initialization and spawn accounting. Leave valid positions to Forge.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void check(MobSpawnEvent.PositionCheck event) {
        if (event.getResult() == Event.Result.DENY) return;
        var reason = event.getSpawnType();
        if (reason != MobSpawnType.NATURAL && reason != MobSpawnType.CHUNK_GENERATION) return;
        var mob = event.getEntity();
        if (!(mob instanceof AbstractFish) &&
                !OTHER_FISH.contains(String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(mob.getType())))) return;
        if (!surroundedByWater(event.getLevel(), mob.blockPosition())) event.setResult(Event.Result.DENY);
    }

    // Flood only through water sharing a face with the spawn pool. 27 cells fit in an int.
    static boolean surroundedByWater(LevelAccessor level, BlockPos center) {
        if (!level.hasChunksAt(center.offset(-1, -1, -1), center.offset(1, 1, 1))) return false;
        var spawn = level.getBlockState(center);
        if (!spawn.getFluidState().is(FluidTags.WATER) || !spawn.getCollisionShape(level, center).isEmpty()) return false;
        if (!level.getFluidState(center.above()).is(FluidTags.WATER)
                && !level.getFluidState(center.below()).is(FluidTags.WATER)) return false;
        var pos = new BlockPos.MutableBlockPos();
        int pending = 1 << 13, visited = pending, count = 1;
        while (pending != 0) {
            int i = Integer.numberOfTrailingZeros(pending);
            pending &= pending - 1;
            int x = i % 3, z = (i / 3) % 3, y = i / 9;
            int neighbors = 0;
            if (x > 0) neighbors |= 1 << (i - 1);
            if (x < 2) neighbors |= 1 << (i + 1);
            if (z > 0) neighbors |= 1 << (i - 3);
            if (z < 2) neighbors |= 1 << (i + 3);
            if (y > 0) neighbors |= 1 << (i - 9);
            if (y < 2) neighbors |= 1 << (i + 9);
            neighbors &= ~visited;
            visited |= neighbors;
            while (neighbors != 0) {
                int cell = Integer.numberOfTrailingZeros(neighbors);
                neighbors &= neighbors - 1;
                pos.setWithOffset(center, cell % 3 - 1, cell / 9 - 1, (cell / 3) % 3 - 1);
                if (!level.getFluidState(pos).is(FluidTags.WATER)) continue;
                if (++count >= 12) return true;
                pending |= 1 << cell;
            }
        }
        return false;
    }
}
