package first.wildfires.compat.firmalife;

import com.eerussianguy.firmalife.common.blockentities.ClimateStationBlockEntity;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Reuse Modern Life's registered structure snapshots. Only heater work is tracked here. */
@Mod.EventBusSubscriber(modid = "wildfires")
public final class ModernLifeGreenhouseHeat {
    private static final Map<ServerLevel, Map<BlockPos, ActiveHeat>> LEVELS = new WeakHashMap<>();
    private static final Map<ServerLevel, Map<ServerPlayer, BlockPos>> READOUTS = new WeakHashMap<>();

    private static final String HEAT_TAG = "WildfiresGreenhouseHeat";

    private ModernLifeGreenhouseHeat() {}

    public static boolean isPresent() {
        return ModList.get().isLoaded("tfc_modern_life");
    }

    private static ActiveHeat track(ServerLevel level, BlockPos station) {
        return LEVELS.computeIfAbsent(level, ignored -> new HashMap<>())
                .computeIfAbsent(station.immutable(), ignored -> new ActiveHeat());
    }

    private static ActiveHeat heaterRoom(ServerLevel level, BlockPos pos) {
        if (!level.getServer().isSameThread() || Api.INSTANCE == null) return null;
        try {
            Object station = Api.INSTANCE.findDevice.invoke(null, level, pos);
            if (station instanceof BlockEntity be && Api.INSTANCE.room(station).contains(pos))
                return track(level, be.getBlockPos());
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // A missing optional API cannot supply a valid station.
        }
        return null;
    }

    public static boolean containsHeater(ServerLevel level, BlockPos pos) {
        return heaterRoom(level, pos) != null;
    }

    public static void record(ServerLevel level, BlockPos pos) {
        var active = heaterRoom(level, pos);
        if (active == null) return;
        active.advance(level.getGameTime());
        active.current.add(pos.immutable());
    }

    // The controlling station already resolves mixed walls and validates the room.
    public static float growthStep(Level level, BlockPos pos, float step) {
        if (step <= 0 || !(level instanceof ServerLevel server) || !server.getServer().isSameThread()
                || Api.INSTANCE == null) return step;
        try {
            Api api = Api.INSTANCE;
            Object station = api.findControlling.invoke(null, level, pos);
            if (api.room(station).isEmpty()) return step;
            Object structure = api.getStructure.invoke(station);
            Object tier = TierMethod.GET.invoke(structure);
            return tier instanceof Enum<?> value ? step / timeFraction(value.name()) : step;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return step;
        }
    }

    private static float timeFraction(String tier) {
        return switch (tier) {
            case "WOOD" -> 0.90F;
            case "COPPER" -> 0.80F;
            case "IRON" -> 0.70F;
            case "STAINLESS_STEEL" -> 0.60F;
            default -> 1F;
        };
    }

    private static final class TierMethod {
        static final Method GET = load();

        private static Method load() {
            try {
                return Class.forName("com.jccy.tfcmodernlife.common.climate.GreenhouseStructureData").getMethod("tier");
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    // Integrated client may lack the station index or its ForgeData. Publish only
    // immutable values, never a ServerLevel or a live structure across threads.
    private record RoomKey(net.minecraft.resources.ResourceKey<Level> dimension, BlockPos station) {}
    private record Reading(Set<BlockPos> positions, float temperature) {}
    private static final Map<RoomKey, Reading> LOCAL = new java.util.concurrent.ConcurrentHashMap<>();

    public static float localTemperature(Level level, BlockPos pos, float fallback) {
        if (!level.isClientSide || LOCAL.isEmpty()) return fallback;
        for (var entry : LOCAL.entrySet()) {
            if (entry.getKey().dimension().equals(level.dimension()) && entry.getValue().positions().contains(pos))
                return entry.getValue().temperature();
        }
        return fallback;
    }

    /** NaN means the normal outdoor calculation must run. Zero is a valid room temperature. */
    public static float playerEnvironment(Level level, BlockPos pos) {
        if (Api.INSTANCE == null) return Float.NaN;
        if (level.isClientSide) {
            float local = localTemperature(level, pos, Float.NaN);
            if (Float.isFinite(local)) return local;
        } else if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread()) {
            return Float.NaN;
        }
        try {
            var api = Api.INSTANCE;
            Object station = api.findControlling.invoke(null, level, pos);
            var room = api.room(station);
            if (!room.contains(pos)) return Float.NaN;
            float heat = level instanceof ServerLevel server ? bonus(server, station, room)
                    : ((BlockEntity) station).getPersistentData().getFloat(HEAT_TAG);
            return (float) api.getEffective.invoke(station) + heat;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return Float.NaN;
        }
    }

    public static float controlledBonus(Level level, BlockPos pos) {
        // Farmland temperature tooltips run on the client. Never access the server map there.
        if (level.isClientSide && Api.INSTANCE != null) {
            try {
                Object station = Api.INSTANCE.findControlling.invoke(null, level, pos);
                if (station instanceof BlockEntity be && !be.isRemoved()) {
                    return be.getPersistentData().getFloat(HEAT_TAG);
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                return 0;
            }
            return 0;
        }
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread()
                || Api.INSTANCE == null || !LEVELS.containsKey(server)) return 0;
        try {
            Object station = Api.INSTANCE.findControlling.invoke(null, level, pos);
            return bonus(server, station, Api.INSTANCE.room(station));
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return 0;
        }
    }

    private static float bonus(ServerLevel level, Object station, Set<BlockPos> room) {
        var stations = LEVELS.get(level);
        if (stations == null || !(station instanceof BlockEntity be)) return 0;
        ActiveHeat active = stations.get(be.getBlockPos());
        if (active == null || room.isEmpty()) return 0;
        active.advance(level.getGameTime());
        float heat = 0;
        for (BlockPos pos : active.current) {
            if (room.contains(pos)) heat += GreenhouseHeating.loadedHeat(level, pos);
        }
        for (BlockPos pos : active.previous) {
            if (!active.current.contains(pos) && room.contains(pos)) heat += GreenhouseHeating.loadedHeat(level, pos);
        }
        // A lit LSO stove can outlive its tick registration (reload or skipped ticks).
        // IE heaters still require an actual work event. Never count either source twice.
        for (BlockPos pos : active.stoves) {
            if (room.contains(pos) && !active.current.contains(pos) && !active.previous.contains(pos)) {
                heat += stoveHeat(level, pos);
            }
        }
        return heat;
    }

    // TFC sends the station update tag (including ForgeData) to tracking clients.
    // Only send a packet when the summed heat changes, including the final zero.
    private static final net.minecraft.resources.ResourceLocation STOVE =
            new net.minecraft.resources.ResourceLocation("legendarysurvivaloverhaul", "heater");

    private static float stoveHeat(ServerLevel level, BlockPos pos) {
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return 0;
        var state = chunk.getBlockState(pos);
        if (!STOVE.equals(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(state.getBlock()))) return 0;
        return GreenhouseHeating.loadedHeat(level, pos);
    }

    private static boolean syncHeat(ServerLevel level, BlockPos pos) {
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null || Api.INSTANCE == null) return false;
        BlockEntity be = chunk.getBlockEntity(pos);
        if (!Api.INSTANCE.access.isInstance(be) || be.isRemoved()) return false;
        try {
            var room = Api.INSTANCE.room(be);
            float heat = bonus(level, be, room);
            if (heat > 0 && !level.getServer().isDedicatedServer()) {
                var key = new RoomKey(level.dimension(), pos.immutable());
                var last = LOCAL.get(key);
                float total = (float) Api.INSTANCE.getEffective.invoke(be) + heat;
                if (last == null || last.temperature() != total || level.getGameTime() % 20 == 0)
                    LOCAL.put(key, new Reading(Set.copyOf(room), total));
            }
            var data = be.getPersistentData();
            if (heat != data.getFloat(HEAT_TAG)) {
                data.putFloat(HEAT_TAG, heat);
                if (be instanceof ClimateStationBlockEntity station) {
                    station.markForSync();
                } else {
                    var state = be.getBlockState();
                    be.setChanged();
                    level.sendBlockUpdated(pos, state, state, 2);
                }
            }
            return heat > 0;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return false;
        }
    }

    @SubscribeEvent
    public static void onStationLoad(ChunkEvent.Load event) {
        // Revalidate saved heat after a reload, even if the heater chunk stays unloaded.
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)
                || !level.getServer().isSameThread() || Api.INSTANCE == null) return;
        for (BlockEntity be : chunk.getBlockEntities().values()) {
            if (Api.INSTANCE.access.isInstance(be)) {
                track(level, be.getBlockPos()).nextScan = Long.MIN_VALUE;
            }
        }
    }

    @SubscribeEvent
    public static void queueReadout(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)
                || !(event.getLevel() instanceof ServerLevel level) || !isPresent()) return;
        // No cancellation or replacement of Modern Life's interaction. Read on END, after its
        // cancellable climate-station mixin has finished any structure changes.
        BlockPos pos = event.getPos();
        if (!(level.getBlockEntity(pos) instanceof com.eerussianguy.firmalife.common.blockentities.ClimateStationBlockEntity)) return;
        track(level, pos).nextScan = Long.MIN_VALUE;
        READOUTS.computeIfAbsent(level, unused -> new HashMap<>()).put(player, pos.immutable());
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        var stations = LEVELS.get(level);
        if (stations != null) {
            long now = level.getGameTime();
            stations.entrySet().removeIf(entry -> {
                BlockPos pos = entry.getKey();
                ActiveHeat active = entry.getValue();
                active.advance(now);
                boolean refresh = active.nextScan <= now;
                if (!refresh && active.current.isEmpty() && active.previous.isEmpty()
                        && active.stoves.isEmpty() && !active.wasHeating) return false;
                var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
                var be = chunk == null ? null : chunk.getBlockEntity(pos);
                if (be == null || be.isRemoved() || Api.INSTANCE == null || !Api.INSTANCE.access.isInstance(be)) {
                    LOCAL.remove(new RoomKey(level.dimension(), pos));
                    return true;
                }
                if (refresh) {
                    // Right clicks only reset this station. Stagger background reconciliation.
                    active.nextScan = now + 1 + Math.floorMod(pos.hashCode() - now - 1, 100);
                    active.stoves.clear();
                    var state = be.getBlockState();
                    var stasis = com.eerussianguy.firmalife.common.blocks.greenhouse.ClimateStationBlock.STASIS;
                    if (state.hasProperty(stasis) && state.getValue(stasis)) {
                        try {
                            for (BlockPos cell : Api.INSTANCE.room(be)) {
                                if (stoveHeat(level, cell) > 0) active.stoves.add(cell.immutable());
                            }
                        } catch (ReflectiveOperationException | RuntimeException e) {
                            if (!active.warned) {
                                active.warned = true;
                                com.mojang.logging.LogUtils.getLogger().warn("Cannot read greenhouse at {}", pos, e);
                            }
                        }
                    }
                }
                active.wasHeating = syncHeat(level, pos);
                if (!active.wasHeating) LOCAL.remove(new RoomKey(level.dimension(), pos));
                return false;
            });
            if (stations.isEmpty()) LEVELS.remove(level);
        }
        var queries = READOUTS.remove(level);
        if (queries == null || Api.INSTANCE == null) return;
        queries.forEach((player, stationPos) -> showReadout(level, player, stationPos));
    }

    private static void showReadout(ServerLevel level, ServerPlayer player, BlockPos pos) {
        if (player.level() != level || player.isRemoved() || !level.hasChunkAt(pos)) return;
        try {
            var api = Api.INSTANCE;
            Object station = level.getBlockEntity(pos);
            var room = api.room(station);
            if (room.isEmpty()) return;
            Object controlling = null;
            for (Direction face : Direction.values()) {
                BlockPos inside = pos.relative(face);
                if (room.contains(inside)) {
                    controlling = api.findControlling.invoke(null, level, inside);
                    if (!api.room(controlling).contains(inside)) controlling = null;
                    if (controlling != null) break;
                }
            }
            if (controlling == null) controlling = station;
            float extra = bonus(level, controlling, api.room(controlling));
            if (extra <= 0) return;
            float original = (float) api.getEffective.invoke(controlling);
            player.displayClientMessage(Component.translatable("wildfires.greenhouse.heating",
                    String.format(Locale.ROOT, "%.1f", original + extra),
                    String.format(Locale.ROOT, "%.1f", extra)), false);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Optional dependency or a different Modern Life version: leave its original readout.
        }
    }

    @SubscribeEvent
    public static void onUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            LOCAL.keySet().removeIf(key -> key.dimension().equals(level.dimension()));
            LEVELS.remove(level);
            READOUTS.remove(level);
        }
    }

    private static final class ActiveHeat {
        final Set<BlockPos> stoves = new java.util.HashSet<>();
        boolean warned, wasHeating;
        long nextScan = Long.MIN_VALUE;
        long tick = Long.MIN_VALUE;
        Set<BlockPos> current = new java.util.HashSet<>();
        Set<BlockPos> previous = new java.util.HashSet<>();

        void advance(long now) {
            if (tick == now) return;
            if (tick == now - 1) {
                Set<BlockPos> tmp = previous;
                previous = current;
                current = tmp;
            } else {
                previous.clear();
            }
            current.clear();
            tick = now;
        }
    }

    private record Api(Class<?> access, Method findDevice, Method findControlling, Method positions,
                       Method type, Method getStructure, Method getEffective) {
        private static final Api INSTANCE = load();

        private static Api load() {
            if (!isPresent()) return null;
            try {
                String pkg = "com.jccy.tfcmodernlife.common.climate.";
                Class<?> registry = Class.forName(pkg + "ClimateStationRegistry");
                Class<?> access = Class.forName(pkg + "ClimateStationAccess");
                return new Api(access, registry.getMethod("findGreenhouseStationForDevice", Level.class, BlockPos.class),
                        registry.getMethod("findControllingGreenhouseStation", Level.class, BlockPos.class),
                        access.getMethod("tfcml$getClimatePositions"), access.getMethod("tfcml$getClimateType"),
                        access.getMethod("tfcml$getGreenhouseStructureData"), access.getMethod("tfcml$getEffectiveTemperature"));
            } catch (ReflectiveOperationException | LinkageError ignored) {
                return null;
            }
        }

        @SuppressWarnings("unchecked")
        Set<BlockPos> room(Object station) throws ReflectiveOperationException {
            if (!access.isInstance(station) || !(station instanceof BlockEntity be) || be.isRemoved()
                    || type.invoke(station) != com.eerussianguy.firmalife.common.blockentities.ClimateType.GREENHOUSE
                    || getStructure.invoke(station) == null) return Set.of();
            Object result = positions.invoke(station);
            return result instanceof Set<?> set ? (Set<BlockPos>) set : Set.of();
        }
    }
}
