package first.wildfires.storage;

import net.dries007.tfc.common.capabilities.size.ItemSizeManager;
import net.dries007.tfc.common.capabilities.size.Size;
import net.dries007.tfc.util.calendar.Calendars;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

final class GiantCanStorage extends BlockEntity implements MenuProvider {
    final int capacity;
    private final ItemStackHandler stored;
    private LazyOptional<IItemHandler> automation;
    private int pryHits;

    GiantCanStorage(BlockPos pos, BlockState state) {
        super(GiantCan.storageType, pos, state);
        capacity = ((GiantCan) state.getBlock()).slots();
        stored = new ItemStackHandler(capacity) {
            @Override public boolean isItemValid(int slot, ItemStack stack) { return fits(stack); }
            @Override protected void onContentsChanged(int slot) { setChanged(); }
        };
        automation = makeCapability();
    }

    static boolean fits(ItemStack stack) {
        return !stack.isEmpty()
            && !(stack.getItem() instanceof BlockItem item && item.getBlock() instanceof GiantCan)
            && ItemSizeManager.get(stack).getSize(stack).isSmallerThan(Size.LARGE);
    }

    private boolean sealed() { return getBlockState().getValue(GiantCan.STAGE) == GiantCan.Stage.SEALED; }

    ItemStack view(int slot) { return !sealed() ? stored.getStackInSlot(slot).copy() : ItemStack.EMPTY; }

    void set(int slot, ItemStack stack) {
        if (!sealed() && (stack.isEmpty() || fits(stack))) stored.setStackInSlot(slot, stack.copy());
    }

    ItemStack insert(int slot, ItemStack stack, boolean simulate) {
        if (sealed() || !fits(stack)) return stack;
        return stored.insertItem(slot, stack.copy(), simulate);
    }

    ItemStack extract(int slot, int amount, boolean simulate) {
        return sealed() ? ItemStack.EMPTY : stored.extractItem(slot, amount, simulate);
    }

    boolean isEmpty() {
        for (int i = 0; i < capacity; i++) {
            if (!stored.getStackInSlot(i).isEmpty()) return false;
        }
        return true;
    }

    int pry() {
        pryHits++;
        setChanged();
        return pryHits;
    }

    void unseal() {
        long now = now();
        for (int i = 0; i < capacity; i++) stored.setStackInSlot(i, PausedFood.thaw(stored.getStackInSlot(i), now));
        pryHits = 0;
        setChanged();
    }

    void ejectOnOpen(Level level) {
        if (level.isClientSide || sealed() || level.getBlockEntity(worldPosition) != this) return;
        var random = level.getRandom();
        if (!random.nextBoolean()) return;
        int count = random.nextInt(4);
        int[] occupied = new int[capacity];
        for (int i = 0; i < count; i++) {
            int slots = 0;
            for (int slot = 0; slot < capacity; slot++) {
                if (!stored.getStackInSlot(slot).isEmpty()) occupied[slots++] = slot;
            }
            if (slots == 0) return;
            int slot = occupied[random.nextInt(slots)];
            ItemStack stack = extract(slot, 1, true);
            if (stack.isEmpty()) return;
            ItemEntity drop = new ItemEntity(level, worldPosition.getX() + 0.5,
                worldPosition.getY() + 1.05, worldPosition.getZ() + 0.5, stack);
            drop.setDeltaMovement((random.nextDouble() - 0.5) * 0.32, 0.25 + random.nextDouble() * 0.15,
                (random.nextDouble() - 0.5) * 0.32);
            drop.setDefaultPickUpDelay();
            if (level.addFreshEntity(drop)) extract(slot, 1, false);
        }
    }

    int signalStrength() {
        float fullness = 0;
        int nonempty = 0;
        for (int i = 0; i < capacity; i++) {
            ItemStack stack = stored.getStackInSlot(i);
            if (!stack.isEmpty()) {
                fullness += (float) stack.getCount() / Math.min(64, stack.getMaxStackSize());
                nonempty++;
            }
        }
        return (int) Math.floor(fullness * 14 / capacity) + (nonempty != 0 ? 1 : 0);
    }

    boolean canOpen(Player player) {
        return level != null && !sealed() && level.getBlockEntity(worldPosition) == this
            && player.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
                worldPosition.getZ() + 0.5) <= 64;
    }

    private long now() { return Calendars.get(level != null && level.isClientSide).getTicks(); }

    private LazyOptional<IItemHandler> makeCapability() {
        return LazyOptional.of(() -> new IItemHandler() {
            public int getSlots() { return capacity; }
            public int getSlotLimit(int slot) { return stored.getSlotLimit(slot); }
            public ItemStack getStackInSlot(int slot) { return view(slot); }
            public boolean isItemValid(int slot, ItemStack stack) { return !sealed() && fits(stack); }
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return insert(slot, stack, simulate); }
            public ItemStack extractItem(int slot, int amount, boolean simulate) { return extract(slot, amount, simulate); }
        });
    }

    @Override public <T> LazyOptional<T> getCapability(Capability<T> cap, @Nullable Direction side) {
        return cap == ForgeCapabilities.ITEM_HANDLER && !isRemoved() ? automation.cast() : super.getCapability(cap, side);
    }
    @Override public void invalidateCaps() { super.invalidateCaps(); automation.invalidate(); }
    @Override public void reviveCaps() { super.reviveCaps(); automation = makeCapability(); }

    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Inventory", stored.serializeNBT());
        if (pryHits != 0) tag.putInt("PryHits", pryHits);
    }

    @Override public void load(CompoundTag tag) {
        super.load(tag);
        pryHits = Math.min(2, Math.max(0, tag.getInt("PryHits")));
        if (tag.contains("Inventory", CompoundTag.TAG_COMPOUND)) {
            CompoundTag contents = tag.getCompound("Inventory").copy();
            contents.putInt("Size", capacity);
            stored.deserializeNBT(contents);
        }
    }

    @Override public Component getDisplayName() {
        Component name = getBlockState().getBlock().getName();
        return getBlockState().getValue(GiantCan.STAGE) == GiantCan.Stage.OPENED
                ? Component.translatable("item.wildfires.can.damaged", name) : name;
    }
    @Override public GiantCanMenu createMenu(int id, Inventory inventory, Player player) {
        return sealed() ? null : new GiantCanMenu(id, inventory, capacity, this);
    }
}
