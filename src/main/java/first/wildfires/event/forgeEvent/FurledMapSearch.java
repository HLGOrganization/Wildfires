package first.wildfires.event.forgeEvent;

import com.mojang.datafixers.util.Either;
import com.mojang.logging.LogUtils;
import first.wildfires.mixin.minecraft.MapChunkAccess;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.nbt.visitors.CollectFields;
import net.minecraft.nbt.visitors.FieldSelector;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.*;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.saveddata.maps.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

@Mod.EventBusSubscriber(modid = "wildfires")
public final class FurledMapSearch {
    private static final int MAX_JOBS = 8, MAX_RING = 12, MAX_CANDIDATES = 625;
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(90);
    // Hold only STRUCTURE_STARTS while waiting. The expiry is a fallback if the level is torn down.
    private static final TicketType<UUID> TICKET = TicketType.create("wildfires_furled_map", UUID::compareTo, 2000);
    private static final int DISTANCE = ChunkLevel.byStatus(FullChunkStatus.FULL) - ChunkLevel.byStatus(ChunkStatus.STRUCTURE_STARTS);
    private static final Map<UUID,Job> JOBS = new LinkedHashMap<>();
    private static final ThreadLocal<Job> COLLECTING = new ThreadLocal<>();

    private record Candidate(StructurePlacement placement, ChunkPos pos) {}

    public static boolean capture(LevelReader level, Set<Holder<Structure>> targets,
                                  StructurePlacement placement, ChunkPos pos) {
        var job = COLLECTING.get();
        if (job == null || level != job.level || !targets.contains(job.target)) return false;
        if (job.seen.size() < MAX_CANDIDATES && job.seen.add(pos.toLong()))
            job.queue.add(new Candidate(placement,pos));
        return true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void use(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var stack = event.getItemStack();
        if (!"irons_spellbooks:furled_map".equals(String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem())))) return;
        // Do not fall through to the original blocking locate or its empty-map replacement.
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        if (JOBS.containsKey(player.getUUID()) || player.getCooldowns().isOnCooldown(stack.getItem())) return;
        if (JOBS.size() >= MAX_JOBS) {
            tell(player,"地图查询繁忙，请稍后再试");
            return;
        }
        try {
            var tag = stack.getTagElement("furledMapData");
            var id = tag == null ? null : ResourceLocation.tryParse(tag.getString("destination"));
            if (id == null || stack.getCount() != 1 || player.isSpectator()) {
                tell(player,"地图目标无效，已保留原图");
                return;
            }
            var registry = player.serverLevel().registryAccess().registryOrThrow(Registries.STRUCTURE);
            var target = registry.getHolder(ResourceKey.create(Registries.STRUCTURE,id)).orElse(null);
            if (target == null) {
                tell(player,"地图目标不存在，已保留原图");
                return;
            }
            player.getCooldowns().addCooldown(stack.getItem(),50);
            JOBS.put(player.getUUID(),new Job(player,event.getHand(),stack,target));
            tell(player,"正在寻找结构，请保持手持卷起的地图");
        } catch (RuntimeException | LinkageError error) {
            fail(player,error);
        }
    }

    private static void tell(ServerPlayer player, String text) {
        player.displayClientMessage(Component.literal(text),true);
    }

    private static void fail(ServerPlayer player, Throwable error) {
        LogUtils.getLogger().warn("Wildfires furled map search failed",error);
        tell(player,"地图查询中断，请稍后再试");
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || JOBS.isEmpty()) return;
        // Give each queued player one turn while the existing shared 3 ms budget lasts.
        int count = JOBS.size();
        long start = System.nanoTime();
        for (int i=0; i<count && !JOBS.isEmpty(); i++) {
            var id = JOBS.keySet().iterator().next();
            var job = JOBS.remove(id);
            try {
                if (!job.advance()) JOBS.putIfAbsent(id,job);
            } catch (RuntimeException | LinkageError failure) {
                fail(job.player,failure);
            } finally {
                if (JOBS.get(id) != job) job.release();
            }
            if (System.nanoTime()-start >= 3_000_000L) break;
        }
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Job job = JOBS.remove(player.getUUID());
            if (job != null) job.release();
        }
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent event) { JOBS.clear(); }

    // Same 128x128 coastline palette and alternating deep-water stripes as explorer maps.
    static void paint(boolean[] water, byte[] colors) {
        for (int y=1; y<127; y++) {
            int wave = (int)(Mth.sin(y)*7);
            for (int x=1; x<127; x++) {
                int idx = y*128+x;
                int neighbors = 0;
                for (int row=-128; row<=128; row+=128)
                    for (int dx=-1; dx<=1; dx++)
                        if (row+dx != 0 && water[idx+row+dx]) neighbors++;
                if (!water[idx] && neighbors == 0) continue;
                if (water[idx] && neighbors == 8 && (y & 1) != 0) continue;
                var color = water[idx] ? MapColor.COLOR_ORANGE : MapColor.COLOR_BROWN;
                var brightness = MapColor.Brightness.LOWEST;
                if (!water[idx]) {
                    if (neighbors > 3) brightness = MapColor.Brightness.NORMAL;
                } else if (neighbors == 8) {
                    brightness = switch ((x+wave)/8%5) {
                        case 2 -> MapColor.Brightness.HIGH;
                        case 1,3 -> MapColor.Brightness.NORMAL;
                        default -> MapColor.Brightness.LOW;
                    };
                } else if (neighbors > 5) brightness = MapColor.Brightness.NORMAL;
                else if (neighbors > 1) brightness = MapColor.Brightness.LOW;
                colors[idx] = color.getPackedId(brightness);
            }
        }
    }

    private static final class Job {
        final ServerPlayer player;
        final ServerLevel level;
        final BlockPos origin;
        final InteractionHand hand;
        final ItemStack original, snapshot;
        final Holder<Structure> target;
        final boolean skip;
        final long start = System.nanoTime();
        final Set<Long> seen = new HashSet<>();
        final Queue<Candidate> queue = new ArrayDeque<>();
        int ring;
        Candidate candidate;
        ChunkPos held;
        StructureStart found;
        ChunkAccess foundChunk;
        BlockPos mark;
        MapItemSavedData preview;
        boolean[] water;
        int pixel;

        void hold(ChunkPos pos) {
            if (held != null) return;
            level.getChunkSource().addRegionTicket(TICKET,pos,DISTANCE,player.getUUID());
            held = pos;
        }

        void release() {
            if (held == null) return;
            try {
                level.getChunkSource().removeRegionTicket(TICKET,held,DISTANCE,player.getUUID());
            } catch (RuntimeException | LinkageError error) {
                LogUtils.getLogger().warn("Map ticket will expire at {}",held,error);
            }
            held = null;
        }
        CollectFields fields;
        CompletableFuture<Void> scan;
        CompletableFuture<Either<ChunkAccess,ChunkHolder.ChunkLoadingFailure>> load;

        Job(ServerPlayer player, InteractionHand hand, ItemStack stack, Holder<Structure> target) {
            this.player = player;
            this.level = player.serverLevel();
            this.origin = player.blockPosition().immutable();
            this.hand = hand;
            this.original = stack;
            this.snapshot = stack.copy();
            this.target = target;
            this.skip = io.redspace.ironsspellbooks.config.ServerConfigs.FURLED_MAPS_SKIP_CHUNKS.get();
        }

        boolean valid() {
            return !player.isRemoved() && player.isAlive() && !player.isSpectator()
                    && player.serverLevel() == level && player.getItemInHand(hand) == original
                    && ItemStack.matches(original,snapshot);
        }

        // A miss previously consumed two ticks even when disk I/O finished immediately.
        // Start the next read in the same turn only after a completed, unsuccessful scan.
        boolean advance() {
            boolean ready = scan != null && scan.isDone();
            long begin = System.nanoTime();
            if (step()) return true;
            return ready && scan == null && load == null && found == null && !queue.isEmpty()
                    && System.nanoTime()-begin < 1_000_000L && step();
        }

        boolean step() {
            if (!valid()) {
                if (!player.isRemoved()) tell(player,"地图查询取消，使用时请保持手持原图");
                return true;
            }
            if (System.nanoTime()-start >= TIMEOUT) {
                tell(player,"地图查询超时，已保留原图");
                return true;
            }
            var source = level.getChunkSource();
            if (found != null) return draw();
            if (load != null) {
                if (!load.isDone()) return false;
                var result = load.getNow(null);
                load = null;
                var chunk = result.left().orElse(null);
                if (chunk == null) { release(); return false; }
                return finish(chunk);
            }
            if (scan != null) {
                if (!scan.isDone()) return false;
                scan.getNow(null); // Propagate failed reads, never block on a future.
                scan = null;
                ChunkPos pos = candidate.pos();
                var data = fields.getResult();
                fields = null;
                if (!(data instanceof CompoundTag)) {
                    var generator = source.getGenerator();
                    var structure = target.value();
                    var context = new Structure.GenerationContext(level.registryAccess(),generator,
                            generator.getBiomeSource(),source.randomState(),level.getStructureManager(),
                            level.getSeed(),pos,level,structure.biomes()::contains);
                    if (structure.findValidGenerationPoint(context).isEmpty()) return false;
                } else if (data instanceof CompoundTag saved && saved.getInt("DataVersion") > 1493
                        && saved.getCompound("structures").contains("starts",10)
                        && !saved.getCompound("structures").getCompound("starts")
                            .contains(target.unwrapKey().orElseThrow().location().toString())) {
                    return false;
                }
                hold(pos);
                load = ((MapChunkAccess) source).wildfires$requestStart(pos.x,pos.z,ChunkStatus.STRUCTURE_STARTS,true);
                return false;
            }
            if (queue.isEmpty()) {
                if (ring > MAX_RING || seen.size() >= MAX_CANDIDATES) {
                    tell(player,"附近未找到可用结构，已保留原图，请换个位置再试");
                    return true;
                }
                COLLECTING.set(this);
                try {
                    source.getGenerator().findNearestMapStructure(level,HolderSet.direct(target),origin,ring,skip);
                } finally {
                    COLLECTING.remove();
                }
                ring += 2;
                return false;
            }
            candidate = queue.remove();
            var pos = candidate.pos();
            var loaded = source.getChunkNow(pos.x,pos.z);
            if (loaded != null) return finish(loaded);
            fields = new CollectFields(new FieldSelector(IntTag.TYPE,"DataVersion"),
                    new FieldSelector("structures",CompoundTag.TYPE,"starts"));
            scan = source.chunkScanner().scanChunk(pos,fields);
            return false;
        }

        // Use the pack's StructureManager stage gate even if a player left during the search.
        StructureStart approvedStart(ChunkAccess chunk) {
            return level.structureManager().getStartForStructure(SectionPos.bottomOf(chunk),target.value(),chunk);
        }

        boolean finish(ChunkAccess chunk) {
            var structure = approvedStart(chunk);
            if (structure == null || !structure.isValid() || (skip && !structure.canBeReferenced())) {
                release();
                return false;
            }
            hold(candidate.pos());
            found = structure;
            foundChunk = chunk;
            mark = candidate.placement().getLocatePos(structure.getChunkPos());
            // A scratch preview has no saved map id. Cancelling cannot leave an orphaned map.
            preview = MapItemSavedData.createFresh(mark.getX(),mark.getZ(),(byte)2,true,true,level.dimension());
            water = new boolean[128*128];
            return false;
        }

        boolean draw() {
            if (!found.isValid() || (skip && !found.canBeReferenced())) {
                release();
                found = null;
                foundChunk = null;
                preview = null;
                water = null;
                pixel = 0;
                return false;
            }
            var cursor = new BlockPos.MutableBlockPos();
            long begin = System.nanoTime();
            int end = Math.min(pixel + 512, water.length);
            while (pixel < end) {
                int x = preview.centerX + ((pixel & 127) - 64) * 4;
                int z = preview.centerZ + ((pixel >> 7) - 64) * 4;
                water[pixel++] = level.getBiome(cursor.set(x,0,z)).is(BiomeTags.WATER_ON_MAP_OUTLINES);
                if ((pixel & 15) == 0 && System.nanoTime()-begin >= 2_000_000L) break;
            }
            if (pixel < water.length) return false;
            if (approvedStart(foundChunk) != found || System.nanoTime()-start >= TIMEOUT) {
                tell(player,"目标状态已变化或查询超时，已保留原图");
                return true;
            }
            paint(water,preview.colors);
            BlockPos pos = mark;
            StructureStart structure = found;
            if (!valid()) return true;
            if (player.getAbilities().instabuild && player.getInventory().getFreeSlot() < 0) {
                tell(player,"请先腾出一个物品栏空位");
                return true;
            }
            var map = MapItem.create(level,pos.getX(),pos.getZ(),(byte)2,true,true);
            var saved = Objects.requireNonNull(MapItem.getSavedData(map,level));
            System.arraycopy(preview.colors,0,saved.colors,0,preview.colors.length);
            saved.setDirty();
            MapItemSavedData.addTargetDecoration(map,pos,"x",MapDecoration.Type.RED_X);
            var tag = snapshot.getTagElement("furledMapData");
            if (tag != null && tag.contains("description",8))
                map.setHoverName(Component.translatable(tag.getString("description")));
            if (!valid() || (skip && !structure.canBeReferenced())) return true;
            if (player.getAbilities().instabuild) {
                if (!player.getInventory().add(map)) return true;
            } else {
                player.setItemInHand(hand,map);
            }
            if (skip) level.structureManager().addReference(structure);
            level.playSound(null,player,SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT,player.getSoundSource(),1,1);
            tell(player,"地图已展开");
            return true;
        }
    }
}
