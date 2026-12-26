package first.wildfires.compat.simplytents;

import java.lang.reflect.Method;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fml.ModList;

public final class TentPacking {
    private TentPacking() {}
    // Leave headroom for interior blocks and packet framing. This is an estimated NBT cost.
    private static final long ENTITY_BUDGET = 1024 * 1024;
    private static final ThreadLocal<Target> REMOVING = new ThreadLocal<>();
    private record Target(Level level, BlockPos pos) {}

    public static boolean allowed(Player player, List<Entity> entities, BlockEntity anchor, ListTag packed) {
        if (anchor == null) return stop(player, "帐篷核心缺失，已取消收起");
        var pending = anchor.getPersistentData().getList(PENDING, 10);
        if (pending.sizeInBytes() > ENTITY_BUDGET) return stop(player, "待恢复实体数据过大，已取消收起");
        try {
            Method blacklist = null;
            if (ModList.get().isLoaded("simplytentsblacklist")) {
                // Use the predicate merged by the installed blacklist so tag/config changes are respected.
                var block = Class.forName("com.sappyeddie.simplytents.tent.block.MyGeoBlock");
                blacklist = block.getDeclaredMethod("entityContainsBlacklistedItem", Entity.class);
                blacklist.setAccessible(true);
            }
            long cost = pending.sizeInBytes();
            for (var entity : entities) {
                CompoundTag tag = new CompoundTag();
                if (entity.isVehicle() || entity.isPassenger() || !entity.saveAsPassenger(tag))
                    return stop(player, "帐篷内有无法保存的实体，请先取下展示框或盔甲架");
                int size = tag.sizeInBytes();
                if (size < 0 || (cost += size) > ENTITY_BUDGET)
                    return stop(player, "展示框或盔甲架的数据过大，请先取下物品再收帐篷");
                if (blacklist != null && Boolean.TRUE.equals(blacklist.invoke(null, entity)))
                    return stop(player, "展示框或盔甲架含有禁止打包的物品，请先取下");
            }
            for (var entry : pending) packed.add(entry.copy());
            return true;
        } catch (ReflectiveOperationException | RuntimeException failure) {
            com.mojang.logging.LogUtils.getLogger().warn("Wildfires tent preflight failed", failure);
            return stop(player, "无法确认帐篷内实体能否安全保存，已取消收起");
        }
    }

    private static boolean stop(Player player, String reason) {
        player.displayClientMessage(Component.literal(reason), true);
        return false;
    }

    public static boolean removing(Level level, BlockPos pos) {
        var target = REMOVING.get();
        return target != null && target.level == level && target.pos.equals(pos);
    }

    public static boolean clear(Level level, BlockPos pos, BlockState state, int flags) {
        var previous = REMOVING.get();
        REMOVING.set(new Target(level, pos.immutable()));
        try {
            return level.setBlock(pos, state, flags);
        } finally {
            if (previous == null) REMOVING.remove();
            else REMOVING.set(previous);
        }
    }

    private static final String PENDING = "WildfiresPendingEntities";

    public static CompoundTag forPlacement(ItemStack stack) {
        var original = stack.getTag();
        if (original == null || !original.contains("EntityData", 9)) return original;
        // Simply Tents rotates the entity tags in place. Never mutate the source stack.
        var copy = original.copy();
        if (!copy.contains("InteriorData")) copy.put("InteriorData", new ListTag());
        return copy;
    }

    public static void restore(Entity entity, Level level, BlockPos core, LivingEntity placer,
                               CompoundTag stored, double rx, double rz) {
        if (!(level instanceof ServerLevel server)) return;
        var data = stored.getCompound("EntityTag");
        if (data.hasUUID("UUID") && server.getEntity(data.getUUID("UUID")) != null) {
            warn(placer, "帐篷实体已存在，已跳过重复生成");
            return;
        }
        if (entity != null && !entity.isVehicle() && !data.contains("Passengers", 9)) {
            try {
                if (server.addFreshEntity(entity) || entity.isAddedToWorld()) return;
            } catch (RuntimeException failure) {
                com.mojang.logging.LogUtils.getLogger().warn("Tent entity spawn failed", failure);
                if (entity.isAddedToWorld()) return;
            }
        }
        var anchor = level.getBlockEntity(core);
        if (anchor == null) {
            warn(placer, "帐篷核心缺失，无法保存恢复失败的实体");
            com.mojang.logging.LogUtils.getLogger().error("Missing tent anchor at {}", core);
            return;
        }
        // Facing and Tile coordinates have already been rotated by Simply Tents.
        var retry = stored.copy();
        retry.putDouble("relX", rx);
        retry.putDouble("relZ", rz);
        var root = anchor.getPersistentData();
        var pending = root.getList(PENDING, 10);
        pending.add(retry);
        root.put(PENDING, pending);
        anchor.setChanged();
        warn(placer, "有实体未能展开，已保存在帐篷核心，下次正常收起再展开时重试");
    }

    private static void warn(LivingEntity placer, String message) {
        if (placer instanceof Player player) player.displayClientMessage(Component.literal(message), false);
    }
}
