package first.wildfires.mixin.jade;

import com.google.common.collect.ImmutableList;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import snownee.jade.addon.harvest.HarvestToolProvider;

@Mixin(value = HarvestToolProvider.class, remap = false)
public abstract class FungiHarvestMixin {
    @Inject(method = "getTool", at = @At("HEAD"), cancellable = true, require = 1)
    private static void wildfires$fungiTools(BlockState state, Level level, BlockPos pos,
            CallbackInfoReturnable<ImmutableList<ItemStack>> cir) {
        if (!state.getBlock().getClass().getName().startsWith("tfcflorae.common.blocks.plant.Fungi")) return;
        var hoe = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tfc", "metal/hoe/copper"));
        var knife = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tfc", "metal/knife/copper"));
        if (hoe != null && knife != null) cir.setReturnValue(ImmutableList.of(new ItemStack(hoe), new ItemStack(knife)));
    }
}
