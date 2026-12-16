package first.wildfires.mixin.tfc;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import first.wildfires.compat.tfc.LavaRockLookup;
import net.dries007.tfc.ForgeEventHandler;
import net.dries007.tfc.world.ChunkGeneratorExtension;
import net.dries007.tfc.world.settings.RockLayerSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.level.BlockEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ForgeEventHandler.class, remap = false)
public abstract class LavaSolidificationMixin {
    // Check the floor, ceiling, then the four touching sides in a stable order.
    @Unique
    private static final Direction[] wildfires$rockNeighbors = {
            Direction.DOWN, Direction.UP, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST
    };

    @WrapOperation(
            method = "onFluidPlaceBlock",
            at = @At(value = "INVOKE", target = "Lnet/minecraftforge/event/level/BlockEvent$FluidPlaceBlockEvent;setNewState(Lnet/minecraft/world/level/block/state/BlockState;)V"),
            require = 1
    )
    private static void wildfires$useNeighborRock(BlockEvent.FluidPlaceBlockEvent event, BlockState replacement,
                                                  Operation<Void> original) {
        if (event.getNewState().is(Blocks.COBBLESTONE)
                && event.getLevel() instanceof ServerLevel level
                && level.getFluidState(event.getLiquidPos()).is(FluidTags.LAVA)) {
            Block rock = wildfires$findRock(level, event.getPos());
            if (rock != null) {
                replacement = rock.defaultBlockState();
            }
        }
        original.call(event, replacement);
    }

    @Unique
    private static Block wildfires$findRock(ServerLevel level, BlockPos pos) {
        RockLayerSettings rocks = level.getChunkSource().getGenerator() instanceof ChunkGeneratorExtension generator
                ? generator.rockLayerSettings() : null;
        for (Direction direction : wildfires$rockNeighbors) {
            BlockPos neighbor = pos.relative(direction);
            if (level.isOutsideBuildHeight(neighbor) || !level.hasChunkAt(neighbor)) continue;
            Block raw = level.getBlockState(neighbor).getBlock();
            Block hardened = rocks == null ? null : rocks.getHardened(raw);
            if (hardened == null) hardened = LavaRockLookup.builtInHardened(raw);
            if (hardened != null) return hardened;
        }
        return null;
    }
}
