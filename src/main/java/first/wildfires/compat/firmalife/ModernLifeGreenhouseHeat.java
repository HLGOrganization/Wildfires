package first.wildfires.compat.firmalife;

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
    private static final Map<ServerLevel, ActiveHeat> LEVELS = new WeakHashMap<>();
    private static final Map<ServerLevel, Map<ServerPlayer, BlockPos>> READOUTS = new WeakHashMap<>();

    private ModernLifeGreenhouseHeat() {}

    public static boolean isPresent() {
        return ModList.get().isLoaded("tfc_modern_life");
    }

    public static boolean containsHeater(ServerLevel level, BlockPos pos) {
        if (!level.getServer().isSameThread() || Api.INSTANCE == null) return false;
        try {
            Object station = Api.INSTANCE.findDevice.invoke(null, level, pos);
            return Api.INSTANCE.room(station).contains(pos);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return false;
        }
    }

    public static void record(ServerLevel level, BlockPos pos) {
        var active = LEVELS.computeIfAbsent(level, unused -> new ActiveHeat());
        active.advance(level.getGameTime());
        active.current.add(pos.immutable());
    }

    public static float controlledBonus(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread()
                || Api.INSTANCE == null || !LEVELS.containsKey(server)) return 0;
        try {
            Object station = Api.INSTANCE.findControlling.invoke(null, level, pos);
            return bonus(server, Api.INSTANCE.room(station));
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return 0;
        }
    }

    private static float bonus(ServerLevel level, Set<BlockPos> room) {
        ActiveHeat active = LEVELS.get(level);
        if (active == null || room.isEmpty()) return 0;
        active.advance(level.getGameTime());
        int count = 0;
        for (BlockPos pos : active.current) {
            if (room.contains(pos) && GreenhouseHeating.isLoadedHeater(level, pos)) count++;
        }
        for (BlockPos pos : active.previous) {
            if (!active.current.contains(pos) && room.contains(pos)
                    && GreenhouseHeating.isLoadedHeater(level, pos)) count++;
        }
        return count * GreenhouseHeating.DEGREES_PER_HEATER;
    }

    @SubscribeEvent
    public static void queueReadout(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)
                || !(event.getLevel() instanceof ServerLevel level) || !isPresent()) return;
        // No cancellation or replacement of Modern Life's interaction. Read on END, after its
        // cancellable climate-station mixin has finished any structure changes.
        BlockPos pos = event.getPos();
        if (!(level.getBlockEntity(pos) instanceof com.eerussianguy.firmalife.common.blockentities.ClimateStationBlockEntity)) return;
        READOUTS.computeIfAbsent(level, unused -> new HashMap<>()).put(player, pos.immutable());
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        ActiveHeat active = LEVELS.get(level);
        if (active != null) {
            active.advance(level.getGameTime());
            if (active.current.isEmpty() && active.previous.isEmpty()) LEVELS.remove(level);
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
            float extra = bonus(level, api.room(controlling));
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
            LEVELS.remove(level);
            READOUTS.remove(level);
        }
    }

    private static final class ActiveHeat {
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
