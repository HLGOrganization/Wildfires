package first.wildfires.mixin.mbd2;

import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(targets = "com.lowdragmc.lowdraglib.misc.ItemStackTransfer", remap = false)
public interface BloomeryStackTransferAccessor {
    @Invoker("getStackInSlot")
    ItemStack wildfires$getStackInSlot(int slot);
}
