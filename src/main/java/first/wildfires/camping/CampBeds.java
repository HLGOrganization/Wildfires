package first.wildfires.camping;

import first.wildfires.Wildfires;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

@Mod.EventBusSubscriber(modid = Wildfires.MODID)
public final class CampBeds {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, Wildfires.MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, Wildfires.MODID);
    private static final RegistryObject<CampBedBlock> LEAVES = BLOCKS.register("leaf_bed", () -> new CampBedBlock(true));
    private static final RegistryObject<CampBedBlock> HIDE = BLOCKS.register("hide_bedroll", () -> new CampBedBlock(false));
    private static final ResourceLocation RUG = ResourceLocation.fromNamespaceAndPath("farmersdelight", "canvas_rug");
    private static final TagKey<Item> FALLEN_LEAVES = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("tfc", "fallen_leaves"));

    static final RegistryObject<Item> BEDROLL = ITEMS.register("hide_bedroll", () -> new BlockItem(HIDE.get(),
            new Item.Properties().durability(CampBedBlock.MAX_SLEEPS)) {
        @Override
        protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
            return HIDE.get().layPair(context.getLevel(), context.getClickedPos(), state);
        }
    });

    private CampBeds() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        RestedEffect.register(bus);
    }

    @SubscribeEvent
    public static void buildLeafBed(PlayerInteractEvent.RightClickBlock event) {
        ItemStack leaves = event.getItemStack();
        if (!event.getEntity().isShiftKeyDown() || !leaves.is(FALLEN_LEAVES)) {
            return;
        }
        var level = event.getLevel();
        BlockPos clicked = event.getPos();
        Block rug = ForgeRegistries.BLOCKS.getValue(RUG);
        if (rug == null || !level.getBlockState(clicked).is(rug)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        if (!(level instanceof ServerLevel server)) {
            return;
        }

        var player = event.getEntity();
        CampBedBlock bed = LEAVES.get();
        Placement best = null;
        for (Direction offset : Direction.Plane.HORIZONTAL) {
            BlockPos adjacent = clicked.relative(offset);
            if (!server.hasChunkAt(adjacent) || !server.getBlockState(adjacent).is(rug)) {
                continue;
            }
            for (Placement candidate : List.of(new Placement(clicked, offset), new Placement(adjacent, offset.getOpposite()))) {
                if (bed.canLay(server, candidate.foot(), candidate.facing(), player)
                        && (best == null || candidate.score(player.position()) > best.score(player.position()))) {
                    best = candidate;
                }
            }
        }
        if (best == null) {
            player.displayClientMessage(Component.translatable("message.wildfires.leaf_bed.needs_rugs"), true);
            return;
        }
        BlockState foot = bed.defaultBlockState().setValue(BedBlock.FACING, best.facing());
        if (bed.layPair(server, best.foot(), foot) && !player.getAbilities().instabuild) {
            leaves.shrink(1);
        }
    }

    public static void finishSleep(ServerPlayer player, BlockPos head) {
        ServerLevel level = player.serverLevel();
        BlockState state = level.getBlockState(head);
        if (!(state.getBlock() instanceof CampBedBlock bed) || state.getValue(BedBlock.PART) != BedPart.HEAD) {
            return;
        }
        if (SleepComfort.hasExtremeTemperature(player)) {
            SleepComfort.applyWakePenalty(player, SleepComfort.HARD_FLOOR_PENALTY * SleepComfort.TEMPERATURE_PENALTY_MULTIPLIER);
        }
        BlockPos fire = CampBedSpawns.nearestFire(level, head, bed.isLeafBed());
        if (fire != null) {
            CampBedSpawns.bind(player, fire);
        } else if (!bed.isLeafBed()) {
            CampBedSpawns.bind(player, head);
        }
        if (bed.isLeafBed()) {
            Block leaves = ForgeRegistries.BLOCKS.getValue(ResourceLocation.fromNamespaceAndPath("tfc", "wood/fallen_leaves/oak"));
            if (leaves != null) {
                var particle = new BlockParticleOption(ParticleTypes.BLOCK, leaves.defaultBlockState());
                for (BlockPos part : List.of(head, head.relative(state.getValue(BedBlock.FACING).getOpposite()))) {
                    level.sendParticles(particle, part.getX() + 0.5, part.getY() + 0.25, part.getZ() + 0.5,
                            48, 0.42, 0.22, 0.42, 0.12);
                }
            }
            bed.removePair(level, head, state);
        } else {
            bed.wear(level, head, state);
        }
    }

    private record Placement(BlockPos foot, Direction facing) {
        double score(Vec3 player) {
            return foot.relative(facing).distToCenterSqr(player) - foot.distToCenterSqr(player);
        }
    }
}
