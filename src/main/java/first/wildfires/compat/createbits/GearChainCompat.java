package first.wildfires.compat.createbits;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.ICogWheel;
import first.wildfires.Wildfires;
import first.wildfires.compat.create.ChainConveyorChains;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Mod.EventBusSubscriber(modid = Wildfires.MODID)
public final class GearChainCompat {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    private static final String BNB = "bits_n_bobs";
    private static final String BNB_CLASS = "com.kipti.bnb";
    private static final TagKey<Item> FORGE_CHAINS = ItemTags.create(new ResourceLocation("forge", "chains"));

    private record PendingPlacement(Level level, Map<BlockPos, BlockSnapshot> before) {}
    private static final ThreadLocal<PendingPlacement> PENDING_PLACEMENT = new ThreadLocal<>();

    private GearChainCompat() {}

    public static boolean isUncommittedPlacement(Level level, BlockPos pos) {
        var pending = PENDING_PLACEMENT.get();
        return pending != null && pending.level() == level && pending.before().containsKey(pos);
    }

    public static boolean isChain(ItemStack stack) {
        return ChainConveyorChains.isChain(stack) || (!stack.isEmpty() && stack.is(FORGE_CHAINS));
    }

    public static ItemStack heldChain(Player player) {
        if (isChain(player.getMainHandItem())) return player.getMainHandItem();
        return isChain(player.getOffhandItem()) ? player.getOffhandItem() : ItemStack.EMPTY;
    }

    public static boolean isCompatibleGear(BlockState state) {
        var id = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        if (id == null || !state.hasProperty(BlockStateProperties.AXIS)) return false;
        String path = id.getPath();
        // Include actual cogwheels, including encased variants, but not gearboxes,
        // chain transmissions, or other machines that expose an ICogWheel face.
        return (path.equals("cogwheel") || path.endsWith("_cogwheel"))
            && (ICogWheel.isSmallCog(state) || ICogWheel.isLargeCog(state))
            && state.getBlock().asItem() != Items.AIR;
    }

    public static boolean isGearChain(BlockState state) {
        var id = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        return id != null && BNB.equals(id.getNamespace()) && id.getPath().endsWith("_cogwheel_chain");
    }

    public static Item sourceDrop(BlockEntity be) {
        if (be instanceof GearChainMaterial materials && materials.wildfires$originalGear() != null) {
            return materials.wildfires$originalGear().getBlock().asItem();
        }
        return Items.AIR;
    }

    public static Block originalGearBlock(BlockEntity be, Block fallback) {
        if (be instanceof GearChainMaterial materials && materials.wildfires$originalGear() != null) {
            return materials.wildfires$originalGear().getBlock();
        }
        return fallback;
    }

    public static Item refundMaterial(BlockEntity be) {
        if (be instanceof GearChainMaterial materials && materials.wildfires$chainMaterial() != null) {
            return materials.wildfires$chainMaterial();
        }
        return Items.CHAIN;
    }

    public static BlockState fallbackChainState(BlockState source, boolean large, Direction.Axis axis) {
        if (!isCompatibleGear(source) || large != ICogWheel.isLargeCog(source)) return null;
        Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(BNB, large ? "large_cogwheel_chain" : "small_cogwheel_chain"));
        return block == null || !block.defaultBlockState().hasProperty(BlockStateProperties.AXIS)
            ? null : block.defaultBlockState().setValue(BlockStateProperties.AXIS, axis);
    }

    public static boolean processInventory(Player player, ItemStack selected, int amount, boolean simulate) {
        if (selected.isEmpty() || amount <= 0) return false;
        if (player.isCreative()) return true;
        Inventory inv = player.getInventory();
        int have = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.is(selected.getItem())) have += stack.getCount();
        }
        if (have < amount) return false;
        if (!simulate) {
            for (int i = 0; i < inv.getContainerSize() && amount > 0; i++) {
                ItemStack stack = inv.getItem(i);
                if (!stack.is(selected.getItem())) continue;
                int take = Math.min(amount, stack.getCount());
                stack.shrink(take);
                amount -= take;
            }
            inv.setChanged();
        }
        return true;
    }

    // All references to optional Bits 'n' Bobs classes stay behind the active placement hook.
    public static boolean canStart(ServerPlayer player) {
        if (player.isSpectator() || !player.mayBuild() || heldChain(player).isEmpty()) return false;
        try {
            var type = Class.forName(BNB_CLASS + ".registry.BnbFeatureFlag");
            var flag = type.getField("COGWHEEL_CHAIN_DRIVES").get(null);
            return Boolean.TRUE.equals(type.getMethod("get").invoke(flag));
        } catch (ReflectiveOperationException e) {
            LOGGER.warn("Could not verify the cogwheel chain feature flag", e);
            return false;
        }
    }

    public static void finishPlacement(Object chain, Level level, Object plan, ServerPlayer player) {
        if (PENDING_PLACEMENT.get() != null) return;
        try {
            var planClass = plan.getClass();
            var place = chain.getClass().getMethod("placeInLevel", Level.class, planClass);
            int count = (Integer) planClass.getMethod("getChainsRequiredInLoop").invoke(plan);
            List<?> nodes = (List<?>) planClass.getMethod("getVisitedNodes").invoke(plan);
            ItemStack selected = heldChain(player).copy();
            if (nodes.size() < 2 || selected.isEmpty() || !processInventory(player, selected, count, true)) return;
            Map<BlockPos, BlockSnapshot> before = new LinkedHashMap<>();
            for (Object node : nodes) {
                BlockPos pos = ((BlockPos) node.getClass().getMethod("pos").invoke(node)).immutable();
                // The native packet already classified these targets; native flanged
                // gears deliberately do not implement ICogWheel.
                if (!level.hasChunkAt(pos) || !level.mayInteract(player, pos) || before.containsKey(pos)) return;
                before.put(pos, BlockSnapshot.create(level.dimension(), level, pos));
            }
            // The finishing click closes the loop at the first selected gear.
            var first = before.values().iterator().next();
            if (!player.canReach(first.getPos(), 1)) return;

            boolean committed = false;
            PENDING_PLACEMENT.set(new PendingPlacement(level, before));
            try {
                place.invoke(chain, level, plan);
                var placed = placedChainEntities(level, before);
                if (placed == null) return;
                // Packets do not go through ItemStack.useOn. Let Forge protection listeners
                // veto the entire loop, with the clicked gear as the placement surface.
                var event = new BlockEvent.EntityMultiPlaceEvent(List.copyOf(before.values()), first.getReplacedBlock(), player);
                if (MinecraftForge.EVENT_BUS.post(event)) return;

                for (var entry : placed.entrySet()) {
                    BlockPos pos = entry.getKey();
                    BlockEntity be = entry.getValue();
                    if (level.getBlockEntity(pos) != be || !isGearChain(level.getBlockState(pos))) return;
                    // Record the real gear and chain before calculating cached stress.
                    ((GearChainMaterial) be).wildfires$setMaterials(before.get(pos).getReplacedBlock(), selected.getItem());
                    if (be instanceof KineticBlockEntity kinetic) refreshStressAmounts(kinetic);
                    be.setChanged();
                }
                // BnB's void placement ignores setBlock failures. Charge only after every node
                // exists, the protection hook accepts the whole loop, and materials are ready.
                if (!processInventory(player, selected, count, false)) return;
                committed = true;
            } finally {
                try {
                    if (!committed) restorePlacement(level, before);
                } finally {
                    PENDING_PLACEMENT.remove();
                }
            }
            for (BlockPos pos : before.keySet()) {
                BlockState state = level.getBlockState(pos);
                level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
            }
        } catch (InvocationTargetException e) {
            LOGGER.error("Could not finish cogwheel chain placement", e.getCause());
        } catch (ReflectiveOperationException e) {
            LOGGER.error("Incompatible cogwheel chain placement API", e);
        }
    }

    private static Map<BlockPos, BlockEntity> placedChainEntities(Level level, Map<BlockPos, BlockSnapshot> before) {
        Map<BlockPos, BlockEntity> placed = new LinkedHashMap<>();
        for (BlockPos pos : before.keySet()) {
            if (!isGearChain(level.getBlockState(pos))) return null;
            BlockEntity be = level.getBlockEntity(pos);
            if (!(be instanceof GearChainMaterial)) return null;
            placed.put(pos, be);
        }
        return placed;
    }

    private static void restorePlacement(Level level, Map<BlockPos, BlockSnapshot> before) {
        // Restore exact block state and BE data; BnB's normal dismantle restores only a
        // default gear and can issue a refund for this as-yet unpaid chain.
        boolean wasRestoring = level.restoringBlockSnapshots;
        level.restoringBlockSnapshots = true;
        try {
            var reverse = new ArrayList<>(before.values());
            for (int i = reverse.size() - 1; i >= 0; i--) {
                var snapshot = reverse.get(i);
                try {
                    if (snapshot.getCurrentBlock() != snapshot.getReplacedBlock()) snapshot.restore(true);
                    if (snapshot.getCurrentBlock() != snapshot.getReplacedBlock()) {
                        LOGGER.error("Could not restore original cogwheel at {}", snapshot.getPos());
                    }
                } catch (RuntimeException e) {
                    LOGGER.error("Could not restore original cogwheel at {}", snapshot.getPos(), e);
                }
            }
        } finally {
            level.restoringBlockSnapshots = wasRestoring;
        }
    }

    private static void refreshStressAmounts(KineticBlockEntity gear) {
        // BnB places the new block before copying the original material. The replacement can
        // already be in an existing kinetic network, whose impact and capacity are cached.
        if (!gear.hasNetwork()) return;
        var network = gear.getOrCreateNetwork();
        if (network == null || !network.members.containsKey(gear)) return;
        network.members.replace(gear, gear.calculateStressApplied());
        if (network.sources.containsKey(gear)) {
            network.sources.replace(gear, gear.calculateAddedStressCapacity());
        }
        gear.networkDirty = true;
    }

    public static BlockState restoredGear(Level level, BlockPos pos, BlockState fallback) {
        var be = level.getBlockEntity(pos);
        if (!(be instanceof GearChainMaterial materials)) return fallback;
        BlockState original = materials.wildfires$originalGear();
        if (original == null || !original.hasProperty(BlockStateProperties.AXIS)) return fallback;
        return original.setValue(BlockStateProperties.AXIS, fallback.getValue(BlockStateProperties.AXIS));
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void preventLooseChainPlacement(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide || !ModList.get().isLoaded(BNB)
            || !(event.getEntity() instanceof ServerPlayer player) || !canStart(player)
            || event.getEntity().isSpectator() || event.getEntity() instanceof FakePlayer
            || !isChain(event.getItemStack()) || !isCompatibleGear(event.getLevel().getBlockState(event.getPos()))) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.CONSUME);
    }
}
