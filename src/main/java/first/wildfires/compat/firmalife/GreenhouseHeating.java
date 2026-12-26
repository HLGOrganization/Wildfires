package first.wildfires.compat.firmalife;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Server-only local heat. Room membership is Firmalife's flood-fill result, not a bounding box. */
@Mod.EventBusSubscriber(modid = "wildfires")
public final class GreenhouseHeating {
    private static final net.minecraft.resources.ResourceLocation HEATER_ID = new net.minecraft.resources.ResourceLocation("immersiveengineering", "furnace_heater");
    private static final net.minecraft.resources.ResourceLocation STOVE_ID =
            new net.minecraft.resources.ResourceLocation("legendarysurvivaloverhaul", "heater");
    public static final String STOVE_FUEL_TEMP = "WildfiresStoveFuelTemperature";
    static final float DEGREES_PER_HEATER = 2.5F;
    private static final Map<ServerLevel, Rooms> LEVELS = new WeakHashMap<>();

    private GreenhouseHeating() {}

    public static void updateRoom(ServerLevel level, BlockPos station, Block stationBlock, Set<BlockPos> positions) {
        // Ignore worldgen/off-thread climate calls and access this index only on the server thread.
        if (!level.getServer().isSameThread()) return;
        Rooms rooms = LEVELS.get(level);
        if (positions.isEmpty()) {
            if (rooms != null) rooms.remove(station);
            return;
        }
        if (rooms == null) {
            rooms = new Rooms();
            LEVELS.put(level, rooms);
        }
        Room old = rooms.stations.get(station);
        if (old != null && old.positions.equals(positions)) return;
        rooms.remove(station);
        Room room = new Room(station.immutable(), stationBlock, positions);
        rooms.stations.put(room.station, room);
        for (long chunk : room.chunks) {
            rooms.byChunk.computeIfAbsent(chunk, unused -> new HashSet<>()).add(room);
        }
    }

    public static boolean isInside(ServerLevel level, BlockPos pos) {
        if (ModernLifeGreenhouseHeat.isPresent()) return ModernLifeGreenhouseHeat.containsHeater(level, pos);
        for (Room room : roomsAt(level, pos)) {
            if (room.positions.contains(pos) && room.usable(level)) return true;
        }
        return false;
    }

    public static void recordWork(ServerLevel level, BlockEntity heater) {
        BlockPos pos = heater.getBlockPos();
        if (ModernLifeGreenhouseHeat.isPresent()) {
            ModernLifeGreenhouseHeat.record(level, pos);
            return;
        }
        for (Room room : roomsAt(level, pos)) {
            if (room.positions.contains(pos) && room.usable(level)) {
                room.active.put(pos, level.getGameTime());
            }
        }
    }

    public static float bonus(ServerLevel level, BlockPos pos) {
        float heat = 0;
        for (Room room : roomsAt(level, pos)) {
            if (room.positions.contains(pos) && room.usable(level)) {
                heat = Math.max(heat, room.runningBonus(level));
            }
        }
        return heat;
    }

    public static float stationBonus(ServerLevel level, BlockPos station) {
        Rooms rooms = level.getServer().isSameThread() ? LEVELS.get(level) : null;
        Room room = rooms == null ? null : rooms.stations.get(station);
        return room == null || !room.usable(level) ? 0 : room.runningBonus(level);
    }

    private static Set<Room> roomsAt(ServerLevel level, BlockPos pos) {
        Rooms rooms = level.getServer().isSameThread() ? LEVELS.get(level) : null;
        return rooms == null ? Set.of() : rooms.byChunk.getOrDefault(chunk(pos), Set.of());
    }

    @SubscribeEvent
    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.getServer().isSameThread()) return;
        Rooms rooms = LEVELS.get(level);
        if (rooms == null) return;
        long chunk = event.getChunk().getPos().toLong();
        // Remove owners in this chunk. A room crossing any unloaded chunk cannot export heat.
        for (Room room : Set.copyOf(rooms.byChunk.getOrDefault(chunk, Set.of()))) {
            if (chunk(room.station) == chunk) rooms.remove(room.station);
            else room.active.keySet().removeIf(pos -> chunk(pos) == chunk);
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) LEVELS.remove(level);
    }

    static float loadedHeat(ServerLevel level, BlockPos pos) {
        var loaded = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (loaded == null) return 0;
        var state = loaded.getBlockState(pos);
        var id = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(state.getBlock());
        if (HEATER_ID.equals(id)) return DEGREES_PER_HEATER;
        if (!STOVE_ID.equals(id) || !state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)) return 0;
        BlockEntity stove = loaded.getBlockEntity(pos);
        if (stove == null) return 0;
        float temperature = stove.getPersistentData().getFloat(STOVE_FUEL_TEMP);
        return temperature > 0 && Float.isFinite(temperature) ? temperature / 100F : DEGREES_PER_HEATER;
    }

    private static long chunk(BlockPos pos) {
        return ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4);
    }

    private static final class Rooms {
        final Map<BlockPos, Room> stations = new HashMap<>();
        final Map<Long, Set<Room>> byChunk = new HashMap<>();

        void remove(BlockPos station) {
            Room old = stations.remove(station);
            if (old == null) return;
            for (long key : old.chunks) {
                Set<Room> entries = byChunk.get(key);
                entries.remove(old);
                if (entries.isEmpty()) byChunk.remove(key);
            }
        }
    }

    private static final class Room {
        final BlockPos station;
        final Block stationBlock;
        final Set<BlockPos> positions;
        final Set<Long> chunks = new HashSet<>();
        final Map<BlockPos, Long> active = new HashMap<>();
        long lastPrune = Long.MIN_VALUE;

        Room(BlockPos station, Block stationBlock, Set<BlockPos> positions) {
            this.station = station;
            this.stationBlock = stationBlock;
            this.positions = Set.copyOf(positions);
            chunks.add(chunk(station));
            for (BlockPos pos : positions) chunks.add(chunk(pos));
        }

        boolean usable(ServerLevel level) {
            for (long key : chunks) {
                if (level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key)) == null) return false;
            }
            return level.getBlockState(station).is(stationBlock);
        }

        float runningBonus(ServerLevel level) {
            long now = level.getGameTime();
            if (now != lastPrune) {
                active.entrySet().removeIf(e -> e.getValue() < now - 1 || e.getValue() > now);
                lastPrune = now;
            }
            float heat = 0;
            for (BlockPos pos : active.keySet()) heat += loadedHeat(level, pos);
            return heat;
        }

    }
}
