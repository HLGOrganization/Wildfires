package first.wildfires.flora;

import java.util.*;
import java.util.function.Predicate;
import java.util.function.IntUnaryOperator;

import net.minecraft.core.Direction;

import net.dries007.tfc.common.blocks.plant.PlantBlock;
import net.dries007.tfc.common.blocks.plant.ShortGrassBlock;
import net.dries007.tfc.common.blocks.plant.TFCTallGrassBlock;
import net.dries007.tfc.world.feature.BlockConfig;
import net.dries007.tfc.world.feature.plant.TallPlantFeature;
import net.dries007.tfc.world.ChunkGeneratorExtension;
import net.dries007.tfc.world.placement.ClimatePlacement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.configurations.SimpleBlockConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.placement.*;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegisterEvent;

// Keep the original registry keys so planted blocks, inventory stacks and cooking recipes survive.
@Mod.EventBusSubscriber(modid = "wildfires", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class WeedSeeds {
    private static final ResourceLocation SEED = new ResourceLocation("kubejs", "weed_seeds");
    private static final ResourceLocation WORM = new ResourceLocation("kubejs", "worm");

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(ForgeRegistries.Keys.BLOCKS, SEED, SeedBlock::new);
        event.register(ForgeRegistries.Keys.ITEMS, SEED, () ->
            new BlockItem(Objects.requireNonNull(ForgeRegistries.BLOCKS.getValue(SEED)), new Item.Properties()));
        event.register(ForgeRegistries.Keys.ITEMS, WORM, () -> new Item(new Item.Properties()));
    }

    public static boolean isSeedItem(ItemStack stack) {
        return SEED.equals(ForgeRegistries.ITEMS.getKey(stack.getItem()));
    }

    public static boolean tryPlantProjectile(ServerLevel level, Entity owner, ItemStack seed, BlockHitResult hit) {
        if (!isSeedItem(seed) || !(owner instanceof Player player)
            || hit.getDirection() != Direction.UP) return false;
        BlockPos ground = hit.getBlockPos();
        BlockPos pos = ground.above();
        if (level.isOutsideBuildHeight(pos) || !level.hasChunkAt(pos) || !level.mayInteract(player, ground)
            || !level.mayInteract(player, pos) || !level.getBlockState(pos).isAir()
            || !(seed.getItem() instanceof BlockItem blockItem)
            || !blockItem.getBlock().defaultBlockState().canSurvive(level, pos)) return false;
        // Use the ordinary placement path, including Forge placement hooks and adventure restrictions.
        ItemStack toPlant = seed.copyWithCount(1);
        UseOnContext context = new UseOnContext(level, player, InteractionHand.MAIN_HAND, toPlant, hit) {};
        // A protection plugin can deny placement without changing the world.
        return toPlant.useOn(context).consumesAction() && level.getBlockState(pos).is(blockItem.getBlock());
    }

    static final class Rules {
        static final Map<String,String> SOILS = new HashMap<>();
        static final Set<String> GRASS = new HashSet<>();
        static {
            for (String kind : List.of("dirt","rooted_dirt","coarse_dirt","podzol"))
                SOILS.put("minecraft:" + kind, "minecraft:grass_block");
            for (String mod : List.of("tfc:", "tfe:")) {
                for (String soil : mod.equals("tfc:") ? List.of("loam","silt","silty_loam","sandy_loam")
                                                     : List.of("fluvisol","mollisol","oxisol","podzol")) {
                    String grass = mod + "grass/" + soil;
                    for (String kind : List.of("dirt","rooted_dirt","coarse_dirt","muddy_roots"))
                        SOILS.put(mod + kind + "/" + soil, grass);
                    SOILS.put("tfe:coarse_dirt/" + soil, grass);
                    SOILS.put(mod + "clay/" + soil, mod + "clay_grass/" + soil);
                }
            }
            SOILS.put("tfcflorae:dirt/bog_iron", "tfcflorae:grass/bog_iron");
            GRASS.addAll(SOILS.values());
        }

        static boolean isDuff(String id) {
            return id.startsWith("tfe:duff/") || id.startsWith("tfe:clay_duff/")
                || id.startsWith("tfc:duff/") || id.startsWith("tfc:clay_duff/");
        }

        static boolean vegetationGround(String id) { return isDuff(id) || GRASS.contains(id); }
        static String target(String id) { return vegetationGround(id) ? id : SOILS.get(id); }
        static int wormChance(String id) { return isDuff(id) ? 30 : 15; }

        static <K> void queue(Map<K,Integer> pending, K pos, String before) {
            if (target(before) != null) pending.putIfAbsent(pos, wormChance(before));
        }

        static final int PATCH_ATTEMPTS = 24;
        static final int PATCH_LIMIT = 12;
        static final int FLOWER_ATTEMPTS = 8;
        static final int FLOWER_LIMIT = 3;

        static int patchAttempts(boolean flower) { return flower ? FLOWER_ATTEMPTS : PATCH_ATTEMPTS; }
        static int patchLimit(boolean flower) { return flower ? FLOWER_LIMIT : PATCH_LIMIT; }
        static boolean rollFlower(IntUnaryOperator draw) { return draw.applyAsInt(10) == 0; }
        static boolean rollTallFlower(IntUnaryOperator draw) { return draw.applyAsInt(3) == 0; }
        static int flowerCount(IntUnaryOperator draw) { return 1 + draw.applyAsInt(FLOWER_LIMIT); }

        static <T> T chooseFlower(List<T> tall, List<T> shortFlowers, boolean tallFirst,
                                  Predicate<T> valid, IntUnaryOperator draw) {
            T chosen = choose(tallFirst ? tall : shortFlowers, valid, draw);
            return chosen != null ? chosen : choose(tallFirst ? shortFlowers : tall, valid, draw);
        }

        static int walkLength(int attempt) { return 1 + attempt / 6; }

        // Uniform reservoir sampling without allocating a filtered candidate list.
        static <T> T choose(List<T> pool, Predicate<T> valid, IntUnaryOperator draw) {
            int seen = 0;
            T chosen = null;
            for (T candidate : pool) {
                if (valid.test(candidate) && draw.applyAsInt(++seen) == 0) chosen = candidate;
            }
            return chosen;
        }
    }

    private static String id(BlockState state) {
        return String.valueOf(ForgeRegistries.BLOCKS.getKey(state.getBlock()));
    }

    private record Species(Block block, BlockStateProvider provider, boolean flower, List<PlacementModifier> climate) {
        boolean hasRoom(ServerLevel level, BlockPos pos) {
            if (!(block instanceof TFCTallGrassBlock)) return true;
            BlockPos top = pos.above();
            return !level.isOutsideBuildHeight(top) && level.getBlockState(top).isAir();
        }

        boolean suitable(PlacementContext context, BlockPos pos, RandomSource random) {
            // Run the installed TFC/TFE modifier with the same generator and seed as world generation.
            for (PlacementModifier rule : climate)
                if (rule.getPositions(context, random, pos).findAny().isEmpty()) return false;
            return block.defaultBlockState().canSurvive(context.getLevel(), pos);
        }
    }

    private static final class Flora {
        final List<Species> grasses = new ArrayList<>(), shortFlowers = new ArrayList<>(),
                            tallFlowers = new ArrayList<>();
        Flora(Registry<PlacedFeature> features) {
            for (ResourceLocation patchId : features.keySet()) {
                String path = patchId.getPath();
                if (!patchId.getNamespace().equals("tfc") || !path.startsWith("plant/") || !path.endsWith("_patch")) continue;
                ResourceLocation key = new ResourceLocation("tfc", path.substring(0, path.length() - 6));
                PlacedFeature single = features.get(key);
                if (single == null) continue;
                var configured = single.feature().value();
                Block block;
                BlockStateProvider provider;
                boolean tall = configured.feature() instanceof TallPlantFeature;
                if (tall) {
                    if (!(configured.config() instanceof BlockConfig<?> config)
                        || !(config.block() instanceof TFCTallGrassBlock)) continue;
                    block = config.block();
                    provider = null; // TFC places tall plants as a matched pair.
                } else {
                    if (!(configured.config() instanceof SimpleBlockConfiguration config)) continue;
                    block = ForgeRegistries.BLOCKS.getValue(key);
                    if (!(block instanceof PlantBlock)) {
                        block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("tfe", key.getPath()));
                    }
                    if (!(block instanceof PlantBlock) || block instanceof TFCTallGrassBlock) continue;
                    provider = config.toPlace();
                }
                BlockState state = block.defaultBlockState();
                // TFC's tall flowering plants also extend ShortGrassBlock. Flower tags take precedence.
                boolean flower = state.is(BlockTags.SMALL_FLOWERS) || state.is(BlockTags.TALL_FLOWERS)
                    || state.is(BlockTags.FLOWERS);
                if (!flower && !(block instanceof ShortGrassBlock)) continue;
                List<PlacementModifier> climate = features.get(patchId).placement().stream()
                    .filter(ClimatePlacement.class::isInstance).toList();
                if (!climate.isEmpty())
                    (flower ? (tall ? tallFlowers : shortFlowers) : grasses).add(new Species(block, provider, flower, climate));
            }
        }
    }

    private static final class SeedBlock extends BushBlock {
        private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 5, 13);
        SeedBlock() {
            super(Properties.of().noCollission().noOcclusion().instabreak().sound(SoundType.CROP).randomTicks());
        }

        @Override public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext ctx) {
            return SHAPE;
        }

        @Override protected boolean mayPlaceOn(BlockState soil, BlockGetter level, BlockPos pos) {
            return Rules.target(id(soil)) != null;
        }

        @Override public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            if (!state.canSurvive(level, pos)) {
                level.destroyBlock(pos, true);
                return;
            }
            if (random.nextInt(20) != 0) return;
            var generator = level.getChunkSource().getGenerator();
            if (!(generator instanceof ChunkGeneratorExtension)) return;
            var context = new PlacementContext(level, generator, Optional.empty());
            Flora flora = Events.CACHE.computeIfAbsent(level, l ->
                new Flora(l.registryAccess().registryOrThrow(Registries.PLACED_FEATURE)));
            if (flora.grasses.isEmpty() && flora.shortFlowers.isEmpty() && flora.tallFlowers.isEmpty()) return;
            BlockPos ground = pos.below();
            BlockState original = level.getBlockState(ground);
            String originalId = id(original);
            String target = Rules.target(originalId);
            if (target == null) return;
            // Duff already supports TFC plants; leave it and its block state untouched.
            if (!target.equals(originalId)) {
                Block grass = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(target));
                if (grass == null || grass == Blocks.AIR || !level.setBlockAndUpdate(ground, grass.defaultBlockState())) return;
            }
            // Choose one species at the patch center; the walk never re-rolls the species or climate.
            if (!level.getBlockState(pos).is(this)) return;
            Predicate<Species> valid = s -> s.hasRoom(level, pos) && s.suitable(context, pos, random);
            Species chosen = null;
            if (Rules.rollFlower(random::nextInt)) {
                chosen = Rules.chooseFlower(flora.tallFlowers, flora.shortFlowers,
                    Rules.rollTallFlower(random::nextInt), valid, random::nextInt);
            }
            // Missing eligible flowers fall back to grass, never the other way around.
            if (chosen == null) chosen = Rules.choose(flora.grasses, valid, random::nextInt);
            if (chosen == null || !place(level, pos, chosen, random)) return;

            int placed = 1;
            int attempts = Rules.patchAttempts(chosen.flower());
            int limit = chosen.flower() ? Rules.flowerCount(random::nextInt) : Rules.patchLimit(false);
            attempts:
            for (int i = 0; i < attempts && placed < limit; i++) {
                BlockPos cursor = pos;
                for (int step = 0; step < Rules.walkLength(i); step++) {
                    BlockPos next = cursor.offset(random.nextInt(3) - 1,
                        (random.nextInt(3) - 1) * random.nextInt(3) / 2, random.nextInt(3) - 1);
                    if (level.isOutsideBuildHeight(next) || !level.hasChunkAt(next)) continue attempts;
                    BlockPos floor = next.below();
                    if (!level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)
                        || level.getBlockState(next).isCollisionShapeFullBlock(level, next)) continue attempts;
                    cursor = next;
                }
                if (!level.getBlockState(cursor).isAir()
                    || !Rules.vegetationGround(id(level.getBlockState(cursor.below())))) continue;
                if (place(level, cursor, chosen, random)) placed++;
            }
        }

        private boolean place(ServerLevel level, BlockPos pos, Species chosen, RandomSource random) {
            if (chosen.block() instanceof TFCTallGrassBlock tall) {
                // Use the mapped vanilla Block owner for the inherited default-state call.
                if (!chosen.hasRoom(level, pos) || !chosen.block().defaultBlockState().canSurvive(level, pos)) return false;
                // Same two-half placement and update flags as TFC's configured tall-plant feature.
                tall.placeTwoHalves(level, pos, Block.UPDATE_CLIENTS, random);
                return level.getBlockState(pos).is(tall) && level.getBlockState(pos.above()).is(tall);
            }
            BlockState toPlace = chosen.provider().getState(random, pos);
            return toPlace.is(chosen.block()) && toPlace.canSurvive(level, pos)
                && level.setBlockAndUpdate(pos, toPlace);
        }
    }

    @Mod.EventBusSubscriber(modid = "wildfires")
    public static final class Events {
        private static final Map<ServerLevel,Flora> CACHE = new IdentityHashMap<>();
        private static final Map<ServerLevel,Map<BlockPos,Integer>> PENDING = new IdentityHashMap<>();

        @SubscribeEvent public static void reload(net.minecraftforge.event.OnDatapackSyncEvent event) {
            if (event.getPlayer() == null) CACHE.clear();
        }

        @SubscribeEvent public static void unload(LevelEvent.Unload event) {
            if (event.getLevel() instanceof ServerLevel level) {
                CACHE.remove(level);
                PENDING.remove(level);
            }
        }

        // Lychee cancels the interact event. Only a confirmed transition earns a roll.
        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public static void till(PlayerInteractEvent.RightClickBlock event) {
            if (!(event.getLevel() instanceof ServerLevel level)) return;
            ItemStack stack = event.getItemStack();
            if (!(stack.getItem() instanceof HoeItem) && !stack.is(ItemTags.HOES)
                && !stack.is(ItemTags.create(new ResourceLocation("tfc:hoes")))
                && !stack.is(ItemTags.create(new ResourceLocation("forge:tools/hoes")))) return;
            BlockPos pos = event.getPos();
            String before = id(level.getBlockState(pos));
            Rules.queue(PENDING.computeIfAbsent(level, l -> new HashMap<>()), pos.immutable(), before);
        }

        @SubscribeEvent public static void finishTilling(TickEvent.LevelTickEvent event) {
            if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
            Map<BlockPos,Integer> pending = PENDING.remove(level);
            if (pending == null) return;
            pending.forEach((pos, chance) -> {
                if (!level.hasChunkAt(pos)) return;
                String after = id(level.getBlockState(pos));
                if (!after.equals("minecraft:farmland") && !after.startsWith("tfc:farmland/")
                    && !after.startsWith("tfe:farmland/")) return;
                if (level.random.nextInt(100) < chance) drop(level, pos, WORM);
                if (level.random.nextInt(100) < 2 * chance) drop(level, pos, SEED);
            });
        }

        private static void drop(ServerLevel level, BlockPos pos, ResourceLocation key) {
            Item item = ForgeRegistries.ITEMS.getValue(key);
            if (item != null) Block.popResource(level, pos.above(), new ItemStack(item));
        }
    }
}
