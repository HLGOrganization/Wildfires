package first.wildfires.storage;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

final class GiantCanMenu extends AbstractContainerMenu {
    final int capacity;
    @Nullable private final GiantCanStorage storage;

    GiantCanMenu(int id, Inventory inventory, int capacity, @Nullable GiantCanStorage storage) {
        super(capacity == 4 ? GiantCan.smallMenuType : GiantCan.menuType, id);
        this.capacity = capacity;
        this.storage = storage;
        SimpleContainer local = new SimpleContainer(capacity);
        // Match the slot coordinates of TFC's 2x2 small vessel and 3x3 large vessel.
        int columns = capacity == 4 ? 2 : 3;
        int storageX = capacity == 4 ? 71 : 62;
        int storageY = capacity == 4 ? 23 : 19;
        for (int i = 0; i < capacity; i++) {
            final int slot = i;
            addSlot(new Slot(local, slot, storageX + 18 * (i % columns), storageY + 18 * (i / columns)) {
                @Override public boolean mayPlace(ItemStack stack) {
                    return GiantCanStorage.fits(stack);
                }
                @Override public ItemStack getItem() {
                    return storage == null ? super.getItem() : storage.view(slot);
                }
                @Override public void set(ItemStack stack) {
                    if (storage == null) super.set(stack);
                    else storage.set(slot, stack);
                }
                @Override public ItemStack remove(int amount) {
                    return storage == null ? super.remove(amount) : storage.extract(slot, amount, false);
                }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, 142));
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        // Reject impossible hotbar key indexes before vanilla reads the inventory.
        if (type == ClickType.SWAP && (button < 0 || (button >= 9 && button != 40))) return;
        if (!stillValid(player)) return;
        super.clicked(slot, button, type, player);
    }

    @Override
    public boolean stillValid(Player player) {
        return storage == null || storage.canOpen(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot source = slots.get(index);
        if (!source.hasItem()) return ItemStack.EMPTY;
        if (storage == null) return ItemStack.EMPTY; // The server reconciles shift-clicks.
        if (index < capacity) {
            ItemStack original = storage.view(index);
            ItemStack remaining = original.copy();
            if (!moveItemStackTo(remaining, capacity, slots.size(), true)) return ItemStack.EMPTY;
            storage.extract(index, original.getCount() - remaining.getCount(), false);
            return original;
        }
        ItemStack original = source.getItem();
        if (!GiantCanStorage.fits(original)) return ItemStack.EMPTY;
        ItemStack remaining = original;
        for (boolean empty : new boolean[] { false, true }) {
            for (int slot = 0; slot < capacity && !remaining.isEmpty(); slot++) {
                if (storage.view(slot).isEmpty() == empty) remaining = storage.insert(slot, remaining, false);
            }
        }
        if (remaining.getCount() == original.getCount()) return ItemStack.EMPTY;
        source.setByPlayer(remaining);
        return original.copy();
    }
}
