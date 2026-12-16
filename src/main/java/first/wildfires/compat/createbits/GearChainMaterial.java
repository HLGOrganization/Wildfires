package first.wildfires.compat.createbits;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;

public interface GearChainMaterial {
    BlockState wildfires$originalGear();
    Item wildfires$chainMaterial();
    void wildfires$setMaterials(BlockState gear, Item chain);
}
