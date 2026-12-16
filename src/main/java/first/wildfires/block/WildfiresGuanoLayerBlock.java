package first.wildfires.block;

import first.wildfires.register.ItemRegister;
import net.dries007.tfc.common.blocks.ISlowEntities;
import net.dries007.tfc.config.TFCConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class WildfiresGuanoLayerBlock extends SnowLayerBlock implements ISlowEntities {
    private static final int MAX_LAYERS = 8;
    private static final int FALL_DELAY = 2;

    public WildfiresGuanoLayerBlock() {
        super(Properties.of().mapColor(MapColor.COLOR_BROWN).strength(0.3F)
                .sound(SoundType.MUD).replaceable().noOcclusion().noCollission());
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return true; // An unsupported pile is moved by its scheduled tick, rather than disappearing.
    }

    @Override
    public boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return context.getItemInHand().is(asItem()) && state.getValue(LAYERS) < MAX_LAYERS;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        if (!level.isClientSide) level.scheduleTick(pos, this, FALL_DELAY);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
                                  BlockPos pos, BlockPos neighborPos) {
        if (!level.isClientSide() && (direction == Direction.DOWN || neighbor.getFluidState().is(FluidTags.WATER))) {
            level.scheduleTick(pos, this, FALL_DELAY);
        }
        return state;
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // Unlike snow, manure does not melt in bright light.
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (pos.getY() <= level.getMinBuildHeight()) return;
        BlockPos below = pos.below();
        BlockState floor = level.getBlockState(below);
        int layers = state.getValue(LAYERS);
        // Some fluids never call spreadTo on a snow-derived layer; handle contact as well.
        for (Direction side : Direction.values()) {
            BlockPos neighborPos = pos.relative(side);
            if (level.hasChunkAt(neighborPos) && level.getFluidState(neighborPos).is(FluidTags.WATER)) {
                if (level.removeBlock(pos, false)) {
                    Block.popResource(level, pos, new ItemStack(ItemRegister.Guano.get(), layers));
                }
                return;
            }
        }
        if (floor.is(this)) {
            int present = floor.getValue(LAYERS);
            int moved = Math.min(layers, MAX_LAYERS - present);
            if (moved > 0 && level.setBlock(below, floor.setValue(LAYERS, present + moved), Block.UPDATE_ALL)) {
                if (moved == layers) level.removeBlock(pos, false);
                else level.setBlock(pos, state.setValue(LAYERS, layers - moved), Block.UPDATE_ALL);
            }
        } else if (FallingBlock.isFree(floor) && floor.getFluidState().isEmpty()) {
            // Move through unsupported space; normal updates coalesce scheduled ticks.
            if (level.setBlock(below, state, Block.UPDATE_ALL)) level.removeBlock(pos, false);
        }
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    public float slowEntityFactor(BlockState state) {
        return TFCConfig.SERVER.leavesMovementModifier.get().floatValue();
    }
}
