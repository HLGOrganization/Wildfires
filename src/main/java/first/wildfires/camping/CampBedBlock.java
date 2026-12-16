package first.wildfires.camping;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class CampBedBlock extends BedBlock {
    static final int MAX_SLEEPS = 8;
    private static final IntegerProperty WEAR = IntegerProperty.create("wear", 0, MAX_SLEEPS);
    private static final ResourceLocation PATCH = ResourceLocation.fromNamespaceAndPath("kubejs", "primitive_insulation");
    private static final TagKey<Item> SEWING_NEEDLES = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("tfc", "sewing_needles"));
    private static final int REPAIR_NEEDLE_WEAR = 10;
    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 4, 16);
    private final boolean leafBed;

    CampBedBlock(boolean leafBed) {
        super(DyeColor.BROWN, Properties.of().strength(0.2F).sound(leafBed ? SoundType.GRASS : SoundType.WOOL)
                .noOcclusion().pushReaction(PushReaction.BLOCK).noLootTable());
        this.leafBed = leafBed;
        registerDefaultState(defaultBlockState().setValue(WEAR, 0));
    }

    boolean isLeafBed() {
        return leafBed;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(WEAR);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos foot = context.getClickedPos();
        Direction direction = context.getHorizontalDirection();
        if (!canLay(level, foot, direction, context.getPlayer())
                || !level.getBlockState(foot.relative(direction)).canBeReplaced()) {
            return null;
        }
        int wear = Math.min(context.getItemInHand().getDamageValue(), MAX_SLEEPS);
        return defaultBlockState().setValue(FACING, direction).setValue(WEAR, wear);
    }

    boolean canLay(Level level, BlockPos foot, Direction facing, @Nullable Player player) {
        for (BlockPos pos : List.of(foot, foot.relative(facing))) {
            if (!level.hasChunkAt(pos) || level.isOutsideBuildHeight(pos)
                    || !level.getWorldBorder().isWithinBounds(pos)
                    || (player != null && !level.mayInteract(player, pos))
                    || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                    || !level.isUnobstructed(defaultBlockState(), pos, CollisionContext.empty())) {
                return false;
            }
        }
        return true;
    }

    boolean layPair(Level level, BlockPos foot, BlockState state) {
        BlockPos head = foot.relative(state.getValue(FACING));
        BlockState originalFoot = level.getBlockState(foot);
        if (!level.setBlock(foot, state, UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE)) {
            return false;
        }
        if (!level.setBlock(head, state.setValue(PART, BedPart.HEAD), UPDATE_ALL)) {
            level.setBlock(foot, originalFoot, UPDATE_ALL);
            return false;
        }
        level.blockUpdated(foot, this);
        state.updateNeighbourShapes(level, foot, UPDATE_ALL);
        return true;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!leafBed && player.isShiftKeyDown() && player.getItemInHand(hand).isEmpty()) {
            Direction facing = state.getValue(FACING);
            BlockPos head = state.getValue(PART) == BedPart.HEAD ? pos : pos.relative(facing);
            BlockPos foot = head.relative(facing.getOpposite());
            BlockState headState = level.getBlockState(head);
            BlockState footState = level.getBlockState(foot);
            if (!isPackablePart(headState, facing, BedPart.HEAD) || !isPackablePart(footState, facing, BedPart.FOOT)
                    || !level.mayInteract(player, head) || !level.mayInteract(player, foot)) {
                return InteractionResult.PASS;
            }
            if (!level.isClientSide) {
                ItemStack item = packed(headState);
                removePair(level, head, headState);
                if (level.getBlockState(head).is(this)) {
                    return InteractionResult.PASS;
                }
                player.setItemInHand(hand, item);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!canSetSpawn(level)) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("block.minecraft.bed.not_valid"), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!leafBed) {
            Direction facing = state.getValue(FACING);
            BlockPos head = state.getValue(PART) == BedPart.HEAD ? pos : pos.relative(facing);
            BlockPos foot = head.relative(facing.getOpposite());
            BlockState headState = level.getBlockState(head);
            if (headState.is(this) && headState.getValue(PART) == BedPart.HEAD) {
                if (tryRepair(level, player, hand, head, foot, facing, headState)) {
                    return InteractionResult.sidedSuccess(level.isClientSide);
                }
                if (hand == InteractionHand.MAIN_HAND && !player.isShiftKeyDown()
                        && player instanceof ServerPlayer serverPlayer
                        && level.getBlockState(foot).is(this)
                        && level.getBlockState(foot).getValue(PART) == BedPart.FOOT
                        && level.getBlockState(foot).getValue(FACING) == facing
                        && level.mayInteract(player, head) && level.mayInteract(player, foot)) {
                    boolean daytime = level.isDay();
                    boolean broken = headState.getValue(WEAR) == MAX_SLEEPS;
                    if (CampBedSpawns.bind(serverPlayer, head, !daytime || broken) && daytime && !broken) {
                        player.displayClientMessage(Component.translatable("block.minecraft.set_spawn"), true);
                        return InteractionResult.CONSUME;
                    }
                }
                if (headState.getValue(WEAR) == MAX_SLEEPS) {
                    if (!level.isClientSide) {
                        player.displayClientMessage(Component.translatable("message.wildfires.hide_bedroll.broken"), true);
                    }
                    return InteractionResult.sidedSuccess(level.isClientSide);
                }
            }
        }
        return super.use(state, level, pos, player, hand, hit);
    }

    private boolean tryRepair(Level level, Player player, InteractionHand hand, BlockPos head, BlockPos foot,
                              Direction facing, BlockState headState) {
        // A single main-hand interaction inspects both hands; either item may be in either hand.
        if (hand != InteractionHand.MAIN_HAND || headState.getValue(WEAR) == 0
                || !isPackablePart(headState, facing, BedPart.HEAD)
                || !isPackablePart(level.getBlockState(foot), facing, BedPart.FOOT)
                || !level.mayInteract(player, head) || !level.mayInteract(player, foot)) {
            return false;
        }
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        boolean patchInMain = PATCH.equals(ForgeRegistries.ITEMS.getKey(main.getItem())) && off.is(SEWING_NEEDLES);
        boolean patchInOff = PATCH.equals(ForgeRegistries.ITEMS.getKey(off.getItem())) && main.is(SEWING_NEEDLES);
        if (!patchInMain && !patchInOff) {
            return false;
        }
        if (!level.isClientSide) {
            setWear(level, head, headState, 0);
            if (!player.getAbilities().instabuild) {
                (patchInMain ? main : off).shrink(1);
                InteractionHand needleHand = patchInMain ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
                player.getItemInHand(needleHand).hurtAndBreak(REPAIR_NEEDLE_WEAR, player,
                        holder -> holder.broadcastBreakEvent(needleHand));
            }
            player.displayClientMessage(Component.translatable("message.wildfires.hide_bedroll.repaired"), true);
        }
        return true;
    }

    private boolean isPackablePart(BlockState state, Direction facing, BedPart part) {
        return state.is(this) && state.getValue(FACING) == facing && state.getValue(PART) == part && !state.getValue(OCCUPIED);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return !leafBed && state.getValue(PART) == BedPart.HEAD ? List.of(packed(state)) : List.of();
    }

    private ItemStack packed(BlockState state) {
        ItemStack stack = new ItemStack(CampBeds.BEDROLL.get());
        stack.setDamageValue(state.getValue(WEAR));
        return stack;
    }

    void wear(Level level, BlockPos head, BlockState state) {
        setWear(level, head, state, Math.min(MAX_SLEEPS, state.getValue(WEAR) + 1));
    }

    private void setWear(Level level, BlockPos head, BlockState state, int damage) {
        level.setBlock(head, state.setValue(WEAR, damage), UPDATE_ALL);
        BlockPos foot = head.relative(state.getValue(FACING).getOpposite());
        BlockState other = level.getBlockState(foot);
        if (other.is(this) && other.getValue(PART) == BedPart.FOOT) {
            level.setBlock(foot, other.setValue(WEAR, damage), UPDATE_ALL);
        }
    }

    void removePair(Level level, BlockPos head, BlockState state) {
        BlockPos foot = head.relative(state.getValue(FACING).getOpposite());
        BlockState other = level.getBlockState(foot);
        if (other.is(this) && other.getValue(PART) == BedPart.FOOT && other.getValue(FACING) == state.getValue(FACING)) {
            level.setBlock(foot, Blocks.AIR.defaultBlockState(), UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE | UPDATE_SUPPRESS_DROPS);
        }
        level.setBlock(head, Blocks.AIR.defaultBlockState(), UPDATE_ALL | UPDATE_SUPPRESS_DROPS);
        level.blockUpdated(foot, Blocks.AIR);
        Blocks.AIR.defaultBlockState().updateNeighbourShapes(level, foot, UPDATE_ALL | UPDATE_SUPPRESS_DROPS);
    }
}
