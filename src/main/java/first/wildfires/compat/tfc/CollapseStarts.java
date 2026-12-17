package first.wildfires.compat.tfc;

import java.util.LinkedHashMap;
import java.util.Map;
import net.dries007.tfc.client.TFCSounds;
import net.dries007.tfc.common.recipes.CollapseRecipe;
import net.dries007.tfc.config.TFCConfig;
import net.dries007.tfc.util.Support;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

/** One complete native start per level tick. Keep the vanilla column scan atomic. */
public final class CollapseStarts {
    public interface Owner { CollapseStarts wildfires$starts(); }
    private final Map<BlockPos, BlockPos> pending = new LinkedHashMap<>();
    private long lastStart = Long.MIN_VALUE;

    public boolean request(Level level, BlockPos center, BlockPos sound) {
        if (lastStart != level.getGameTime() && pending.isEmpty()) {
            lastStart = level.getGameTime();
            return CollapseRecipe.startCollapse(level, center);
        }
        pending.putIfAbsent(center.immutable(), sound.immutable());
        // tryTriggerCollapse still returns true. Defer only the sound until actual success.
        return false;
    }

    public void tick(Level level) {
        if (pending.isEmpty() || lastStart == level.getGameTime()) return;
        if (!TFCConfig.SERVER.enableBlockCollapsing.get()) {
            pending.clear();
            return;
        }
        var it = pending.entrySet().iterator();
        var entry = it.next();
        BlockPos pos = entry.getKey(), sound = entry.getValue();
        it.remove();
        if (!level.isAreaLoaded(pos, 32)) {
            pending.put(pos, sound);
            return;
        }
        if (!CollapseRecipe.canStartCollapse(level, pos)
                || !Support.findUnsupportedPositions(level, pos, pos).contains(pos)) return;
        lastStart = level.getGameTime();
        if (CollapseRecipe.startCollapse(level, pos)) {
            level.playSound(null, sound, TFCSounds.ROCK_SLIDE_LONG.get(), SoundSource.BLOCKS, 1F, 1F);
        }
    }

    public void save(CompoundTag tag) {
        if (pending.isEmpty()) return;
        long[] data = new long[2 * pending.size()];
        int i = 0;
        for (var entry : pending.entrySet()) {
            data[i++] = entry.getKey().asLong();
            data[i++] = entry.getValue().asLong();
        }
        tag.putLongArray("wildfires:starts", data);
    }

    public void load(CompoundTag tag) {
        pending.clear();
        lastStart = Long.MIN_VALUE;
        long[] data = tag.getLongArray("wildfires:starts");
        for (int i = 0; i + 1 < data.length; i += 2) {
            pending.putIfAbsent(BlockPos.of(data[i]), BlockPos.of(data[i + 1]));
        }
    }
}
