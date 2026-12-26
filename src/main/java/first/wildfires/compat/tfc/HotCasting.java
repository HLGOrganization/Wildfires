package first.wildfires.compat.tfc;

import net.dries007.tfc.common.container.MoldLikeAlloyContainer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Called by the hot-item script before it drops an inventory or offhand stack. */
@Mod.EventBusSubscriber(modid = "wildfires")
public final class HotCasting {
    private static final String PENDING = "WildfiresPendingHotDrop";
    private static final java.util.Set<ServerPlayer> BUSY = new java.util.HashSet<>();
    private HotCasting() {}

    public static boolean prepareDrop(ServerPlayer player, int slot, ItemStack expected) {
        if (expected.isEmpty() || player.getInventory().getItem(slot) != expected) return false;
        if (player.containerMenu instanceof MoldLikeAlloyContainer menu && menu.getTargetStack() == expected) {
            player.closeContainer();
            // Closing the menu returns its mold and can trigger other inventory handlers.
            if (player.containerMenu != player.inventoryMenu) return false;
        }
        return !expected.isEmpty() && player.getInventory().getItem(slot) == expected;
    }

    private static int matching(ServerPlayer player, ItemStack expected) {
        int count = 0;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            var stack = inv.getItem(i);
            if (ItemStack.isSameItemSameTags(stack, expected)) count += stack.getCount();
        }
        return count;
    }

    // ItemTossEvent listeners may already have returned all or part of a cancelled toss.
    private static void restore(ServerPlayer player, int slot, ItemStack stack, int originalTotal) {
        int missing = Math.min(stack.getCount(), originalTotal - matching(player, stack));
        if (missing <= 0) return;
        stack.setCount(missing);
        var inv = player.getInventory();
        if (inv.getItem(slot).isEmpty()) {
            inv.setItem(slot, stack);
            return;
        }
        inv.add(stack);
        if (stack.isEmpty()) return;
        // A callback filled the reserved slot and the entire inventory. Keep the remainder
        // across logout and death; never overwrite the replacement or toss it recursively.
        var root = player.getPersistentData();
        CompoundTag saved = root.getCompound(Player.PERSISTED_NBT_TAG);
        saved.put(PENDING, stack.save(new CompoundTag()));
        root.put(Player.PERSISTED_NBT_TAG, saved);
    }

    @SubscribeEvent
    public static void retry(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 20 != 0 || !player.isAlive() || BUSY.contains(player)) return;
        var root = player.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) return;
        var saved = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (!saved.contains(PENDING) || player.getInventory().getFreeSlot() < 0) return;
        ItemStack item = ItemStack.of(saved.getCompound(PENDING));
        if (item.isEmpty()) return;
        player.getInventory().setItem(player.getInventory().getFreeSlot(), item);
        saved.remove(PENDING);
    }

    public static boolean dropHot(ServerPlayer player, int slot, ItemStack expected) {
        if ((slot != 40 && (slot < 0 || slot >= 36)) || !player.isAlive()
                || player.isCreative() || player.isSpectator() || player.captureDrops() != null
                || player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).contains(PENDING)
                || !BUSY.add(player)) return false;
        try {
            if (!prepareDrop(player, slot, expected)) return false;
            int total = matching(player, expected);
            ItemStack reserved = player.getInventory().removeItemNoUpdate(slot);
            boolean committed = false;
            try {
                var dropped = player.drop(reserved.copy(), false);
                // Forge 47.4 ignores the return value of addFreshEntity.
                committed = dropped != null && dropped.isAddedToWorld();
                return committed;
            } finally {
                if (!committed) restore(player, slot, reserved, total);
                player.getInventory().setChanged();
            }
        } finally {
            BUSY.remove(player);
        }
    }
}
