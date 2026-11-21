package first.wildfires.engraving;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

final class EngravingBlockEntity extends BlockEntity {
    private final SimpleContainer inventory = new SimpleContainer(EngravingMenu.TABLE_SLOTS) {
        @Override
        public void setChanged() {
            super.setChanged();
            EngravingBlockEntity.this.setChanged();
        }

        @Override
        public boolean stillValid(Player player) {
            return Container.stillValidBlockEntity(EngravingBlockEntity.this, player);
        }
    };

    EngravingBlockEntity(BlockPos pos, BlockState state) {
        super(EngravingRegister.TABLE_ENTITY.get(), pos, state);
    }

    Container inventory() {
        return inventory;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        NonNullList<ItemStack> stacks = NonNullList.withSize(inventory.getContainerSize(), ItemStack.EMPTY);
        for (int slot = 0; slot < stacks.size(); slot++) {
            stacks.set(slot, inventory.getItem(slot));
        }
        ContainerHelper.saveAllItems(tag, stacks);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        NonNullList<ItemStack> stacks = NonNullList.withSize(inventory.getContainerSize(), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, stacks);
        for (int slot = 0; slot < stacks.size(); slot++) {
            inventory.setItem(slot, stacks.get(slot));
        }
    }
}
