package first.wildfires.storage;

import first.wildfires.Wildfires;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegisterEvent;

@Mod.EventBusSubscriber(modid = Wildfires.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class GiantCan extends BaseEntityBlock {
    public static final ResourceLocation ID = new ResourceLocation(Wildfires.MODID, "giant_can");
    public static final ResourceLocation SMALL_ID = new ResourceLocation(Wildfires.MODID, "small_can");
    private static final ResourceLocation THIN_PLATE = new ResourceLocation("kubejs", "metal/thin_sheet/wrought_iron");
    private static final TagKey<Item> CAN_CROWBARS = ItemTags.create(new ResourceLocation(Wildfires.MODID, "can_crowbars"));
    private static final TagKey<Item> FORGE_AXES = ItemTags.create(new ResourceLocation("forge", "tools/axes"));
    public static final EnumProperty<Stage> STAGE = EnumProperty.create("stage", Stage.class);
    private static final VoxelShape LARGE_SHAPE = Block.box(2, 0, 2, 14, 14, 14);
    private static final VoxelShape SMALL_SHAPE = Block.box(3, 0, 3, 13, 10, 13);
    private static GiantCan giant;
    private static GiantCan small;
    static BlockEntityType<GiantCanStorage> storageType;
    static MenuType<GiantCanMenu> menuType;
    static MenuType<GiantCanMenu> smallMenuType;
    private final boolean compact;

    public enum Stage implements StringRepresentable {
        FILLING, SEALED, OPENED;
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    private GiantCan(boolean compact) {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.5F)
            .sound(SoundType.METAL).noOcclusion());
        this.compact = compact;
        // Old dev-world states lack this property and already contain paused food.
        registerDefaultState(stateDefinition.any().setValue(STAGE, Stage.SEALED));
    }

    int slots() { return compact ? 4 : 9; }

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.BLOCK, helper -> {
            helper.register(ID, giant = new GiantCan(false));
            helper.register(SMALL_ID, small = new GiantCan(true));
        });
        event.register(Registries.ITEM, helper -> {
            helper.register(ID, new GiantCanItem(giant, new Item.Properties().stacksTo(1)));
            helper.register(SMALL_ID, new GiantCanItem(small, new Item.Properties().stacksTo(1)));
        });
        event.register(Registries.BLOCK_ENTITY_TYPE, helper ->
            helper.register(ID, storageType = BlockEntityType.Builder.of(GiantCanStorage::new, giant, small).build(null)));
        event.register(Registries.MENU, helper -> {
            helper.register(ID, menuType = new MenuType<>((id, inv) -> new GiantCanMenu(id, inv, 9, null), FeatureFlags.DEFAULT_FLAGS));
            helper.register(SMALL_ID, smallMenuType = new MenuType<>((id, inv) -> new GiantCanMenu(id, inv, 4, null), FeatureFlags.DEFAULT_FLAGS));
        });
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE);
    }

    @Override public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
        return defaultBlockState().setValue(STAGE, Stage.FILLING);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GiantCanStorage(pos, state);
    }

    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return compact ? SMALL_SHAPE : LARGE_SHAPE;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof GiantCanStorage storage)) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        Stage stage = state.getValue(STAGE);
        if (stage == Stage.SEALED) {
            boolean crowbar = held.is(CAN_CROWBARS);
            boolean axe = held.is(ItemTags.AXES) || held.is(FORGE_AXES) || held.getItem() instanceof AxeItem;
            boolean hoe = held.is(ItemTags.HOES) || held.getItem() instanceof HoeItem;
            boolean pickaxe = held.is(ItemTags.PICKAXES) || held.getItem() instanceof PickaxeItem;
            boolean canPry = crowbar || axe || hoe || pickaxe;
            if (level.isClientSide) return InteractionResult.SUCCESS;
            if (player.mayBuild() && !player.isSpectator() && canPry) {
                int hits = storage.pry();
                level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.75F, 1.0F);
                if (hits >= 3 && level.setBlockAndUpdate(pos, state.setValue(STAGE, Stage.OPENED))) {
                    storage.unseal();
                    storage.ejectOnOpen(level);
                }
            }
            return InteractionResult.CONSUME;
        }
        if (player instanceof ServerPlayer serverPlayer) serverPlayer.openMenu(storage);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        List<ItemStack> drops = super.getDrops(state, builder);
        if (state.getValue(STAGE) != Stage.OPENED || drops.isEmpty()) return drops;
        var output = new java.util.ArrayList<ItemStack>(drops.size() + 1);
        for (ItemStack drop : drops) {
            if (drop.is(asItem())) {
                GiantCanProcessing.setStage(drop, Stage.FILLING);
            }
            output.add(drop);
        }
        Item plate = ForgeRegistries.ITEMS.getValue(THIN_PLATE);
        if (output.stream().anyMatch(drop -> drop.is(asItem())) && plate != null
                && THIN_PLATE.equals(ForgeRegistries.ITEMS.getKey(plate))) output.add(new ItemStack(plate));
        return output;
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative()
            && level.getBlockEntity(pos) instanceof GiantCanStorage storage && !storage.isEmpty()) {
            ItemStack packed = new ItemStack(this);
            BlockItem.setBlockEntityData(packed, storageType, storage.saveWithoutMetadata());
            CompoundTag blockState = new CompoundTag();
            Stage salvaged = state.getValue(STAGE) == Stage.OPENED ? Stage.FILLING : state.getValue(STAGE);
            blockState.putString(STAGE.getName(), salvaged.getSerializedName());
            packed.addTagElement("BlockStateTag", blockState);
            ItemEntity drop = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, packed);
            drop.setDefaultPickUpDelay();
            level.addFreshEntity(drop);
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(BlockState previous, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!level.isClientSide && !previous.is(next.getBlock())
            && level.getBlockEntity(pos) instanceof GiantCanStorage storage) {
            level.updateNeighbourForOutputSignal(pos, this);
        }
        super.onRemove(previous, level, pos, next, moving);
    }

    @Override public boolean hasAnalogOutputSignal(BlockState state) { return true; }

    @Override public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof GiantCanStorage storage ? storage.signalStrength() : 0;
    }
}
