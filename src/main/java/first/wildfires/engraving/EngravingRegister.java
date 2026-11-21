package first.wildfires.engraving;

import first.wildfires.Wildfires;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

public final class EngravingRegister {
    private static final String ID = "engraving_table";
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, Wildfires.MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, Wildfires.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Wildfires.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Wildfires.MODID);

    public static final RegistryObject<Block> TABLE = BLOCKS.register(ID, Table::new);
    public static final RegistryObject<Item> TABLE_ITEM = ITEMS.register(ID,
            () -> new TableItem(TABLE.get()));
    static final RegistryObject<BlockEntityType<EngravingBlockEntity>> TABLE_ENTITY = BLOCK_ENTITIES.register(ID,
            () -> BlockEntityType.Builder.of(EngravingBlockEntity::new, TABLE.get()).build(null));
    public static final RegistryObject<MenuType<EngravingMenu>> MENU = MENUS.register(ID,
            () -> IForgeMenuType.create((id, inventory, buffer) -> new EngravingMenu(id, inventory,
                    new SimpleContainer(EngravingMenu.TABLE_SLOTS), ContainerLevelAccess.NULL)));

    private EngravingRegister() {
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
    }

    static BlockPos secondCell(BlockPlaceContext context) {
        return context.getClickedPos().relative(context.getHorizontalDirection().getCounterClockWise());
    }

    static final class TableItem extends BlockItem {
        TableItem(Block block) {
            super(block, new Item.Properties());
        }

        @Override
        public InteractionResult place(BlockPlaceContext context) {
            InteractionResult result = super.place(context);
            if (result == InteractionResult.FAIL && context.getLevel().isClientSide()) {
                EngravingPlacementPreview.flash(context);
            }
            return result;
        }

        @Override
        protected boolean placeBlock(BlockPlaceContext context, BlockState primary) {
            Level level = context.getLevel();
            BlockPos pos = context.getClickedPos();
            BlockPos second = secondCell(context);
            BlockState previous = level.getBlockState(pos);
            if (!super.placeBlock(context, primary)) {
                return false;
            }
            if (level.getBlockState(second).canBeReplaced()
                    && level.setBlock(second, primary.setValue(Table.PART, Part.LEFT), Block.UPDATE_ALL)) {
                return true;
            }
            level.setBlock(pos, previous, Block.UPDATE_ALL);
            return false;
        }
    }

    private enum Part implements StringRepresentable {
        SINGLE, RIGHT, LEFT;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private static final class Table extends HorizontalDirectionalBlock implements EntityBlock {
        private static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
        private static final Map<Direction, VoxelShape> LEFT_SHAPES = halfShapes(12, 15);
        private static final Map<Direction, VoxelShape> RIGHT_SHAPES = halfShapes(1, 4);
        private static final Map<Direction, VoxelShape> SINGLE_SHAPES = singleShapes();

        private Table() {
            super(BlockBehaviour.Properties.of().strength(2.5F, 6.0F).sound(SoundType.WOOD)
                    .pushReaction(PushReaction.BLOCK).noOcclusion());
            // Existing tables deserialize as single blocks and keep their inventory.
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, Part.SINGLE));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING, PART);
        }

        @Override
        @Nullable
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            Level level = context.getLevel();
            Direction facing = context.getHorizontalDirection().getOpposite();
            BlockPos leftPos = secondCell(context);
            BlockState leftState = defaultBlockState().setValue(FACING, facing).setValue(PART, Part.LEFT);
            Player player = context.getPlayer();
            BlockPos primary = context.getClickedPos();
            if (level.isOutsideBuildHeight(primary) || !level.getWorldBorder().isWithinBounds(primary)
                    || !level.getWorldBorder().isWithinBounds(leftPos) || !level.getBlockState(leftPos).canBeReplaced()
                    || (player != null && (!level.mayInteract(player, primary) || !level.mayInteract(player, leftPos)))
                    || !level.isUnobstructed(leftState, leftPos, CollisionContext.empty())) {
                return null;
            }
            return leftState.setValue(PART, Part.RIGHT);
        }

        @Override
        public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            Direction facing = state.getValue(FACING);
            return switch (state.getValue(PART)) {
                case LEFT -> LEFT_SHAPES.get(facing);
                case RIGHT -> RIGHT_SHAPES.get(facing);
                case SINGLE -> SINGLE_SHAPES.get(facing);
            };
        }

        private static Map<Direction, VoxelShape> halfShapes(int legMin, int legMax) {
            Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                shapes.put(facing, Shapes.or(
                        turnedBox(facing, 0, 12, 0, 16, 14, 16),
                        turnedBox(facing, legMin, 0, 1, legMax, 12, 4),
                        turnedBox(facing, legMin, 0, 12, legMax, 12, 15),
                        turnedBox(facing, 0, 14, 12.5, 16, 16, 15.5)));
            }
            return shapes;
        }

        private static Map<Direction, VoxelShape> singleShapes() {
            Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                shapes.put(facing, Shapes.or(
                        turnedBox(facing, 0, 6, 4, 16, 7, 12),
                        turnedBox(facing, 0, 7, 10.25, 16, 11.5, 11.75),
                        turnedBox(facing, .5, 0, 4.5, 2, 6, 6),
                        turnedBox(facing, .5, 0, 10, 2, 6, 11.5),
                        turnedBox(facing, 14, 0, 4.5, 15.5, 6, 6),
                        turnedBox(facing, 14, 0, 10, 15.5, 6, 11.5)));
            }
            return shapes;
        }

        private static VoxelShape turnedBox(Direction facing, double x, double y, double z,
                                             double maxX, double maxY, double maxZ) {
            return switch (facing) {
                case EAST -> Block.box(16 - maxZ, y, x, 16 - z, maxY, maxX);
                case SOUTH -> Block.box(16 - maxX, y, 16 - maxZ, 16 - x, maxY, 16 - z);
                case WEST -> Block.box(z, y, 16 - maxX, maxZ, maxY, 16 - x);
                default -> Block.box(x, y, z, maxX, maxY, maxZ);
            };
        }

        @Override
        public BlockState rotate(BlockState state, Rotation rotation) {
            return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
        }

        private static BlockPos otherPos(BlockState state, BlockPos pos) {
            Direction facing = state.getValue(FACING);
            return pos.relative(state.getValue(PART) == Part.RIGHT ? facing.getClockWise() : facing.getCounterClockWise());
        }

        private boolean isOtherHalf(BlockState state, BlockState other) {
            Part part = state.getValue(PART);
            return part != Part.SINGLE && other.is(this) && other.getValue(FACING) == state.getValue(FACING)
                    && other.getValue(PART) == (part == Part.RIGHT ? Part.LEFT : Part.RIGHT);
        }

        @Override
        @Nullable
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return state.getValue(PART) == Part.LEFT ? null : new EngravingBlockEntity(pos, state);
        }

        @Override
        public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
            if (!level.isClientSide && !state.is(newState.getBlock())) {
                Part part = state.getValue(PART);
                if (part != Part.LEFT && level.getBlockEntity(pos) instanceof EngravingBlockEntity table) {
                    Containers.dropContents(level, pos, table.inventory());
                }
                if (part != Part.SINGLE) {
                    BlockPos neighbor = otherPos(state, pos);
                    if (isOtherHalf(state, level.getBlockState(neighbor))) {
                        level.removeBlock(neighbor, false);
                    }
                }
            }
            super.onRemove(state, level, pos, newState, moving);
        }

        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                     InteractionHand hand, BlockHitResult hit) {
            if (level.isClientSide) {
                return InteractionResult.SUCCESS;
            }
            BlockPos primaryPos = pos;
            if (state.getValue(PART) == Part.LEFT) {
                primaryPos = otherPos(state, pos);
                if (!isOtherHalf(state, level.getBlockState(primaryPos))) {
                    return InteractionResult.PASS;
                }
            }
            if (player instanceof ServerPlayer serverPlayer
                    && level.getBlockEntity(primaryPos) instanceof EngravingBlockEntity table) {
                ContainerLevelAccess access = ContainerLevelAccess.create(level, primaryPos);
                NetworkHooks.openScreen(serverPlayer, new SimpleMenuProvider(
                        (id, inventory, openingPlayer) -> new EngravingMenu(id, inventory, table.inventory(), access),
                        Component.translatable("block.wildfires.engraving_table")));
                return InteractionResult.CONSUME;
            }
            return InteractionResult.PASS;
        }
    }
}
