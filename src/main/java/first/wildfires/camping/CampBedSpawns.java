package first.wildfires.camping;

import first.wildfires.Wildfires;
import net.dries007.tfc.common.blocks.devices.FirepitBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = Wildfires.MODID)
public final class CampBedSpawns extends SavedData {
    private static final int FIRE_RADIUS = 10;
    private static final String PLAYER_ANCHOR = "WildfiresCampAnchor";
    private final Map<Long, UUID> anchors = new HashMap<>();

    private static CampBedSpawns get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(CampBedSpawns::load, CampBedSpawns::new, "wildfires_camp_anchors");
    }

    private static CampBedSpawns load(CompoundTag tag) {
        CampBedSpawns data = new CampBedSpawns();
        ListTag list = tag.getList("Anchors", Tag.TAG_COMPOUND);
        for (int index = 0; index < list.size(); index++) {
            CompoundTag anchor = list.getCompound(index);
            if (anchor.hasUUID("Id")) {
                data.anchors.put(anchor.getLong("Pos"), anchor.getUUID("Id"));
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        anchors.forEach((pos, id) -> {
            CompoundTag anchor = new CompoundTag();
            anchor.putLong("Pos", pos);
            anchor.putUUID("Id", id);
            list.add(anchor);
        });
        tag.put("Anchors", list);
        return tag;
    }

    static boolean bind(ServerPlayer player, BlockPos pos, boolean notify) {
        ServerLevel level = player.serverLevel();
        player.setRespawnPosition(level.dimension(), pos, player.getYRot(), false, notify);
        if (!pos.equals(player.getRespawnPosition()) || !level.dimension().equals(player.getRespawnDimension())
                || player.isRespawnForced()) {
            return false;
        }
        CampBedSpawns data = get(level);
        UUID id = data.anchors.computeIfAbsent(pos.asLong(), ignored -> UUID.randomUUID());
        data.setDirty();
        CompoundTag anchor = new CompoundTag();
        anchor.putString("Dimension", level.dimension().location().toString());
        anchor.putLong("Pos", pos.asLong());
        anchor.putUUID("Id", id);
        player.getPersistentData().put(PLAYER_ANCHOR, anchor);
        return true;
    }

    @SubscribeEvent
    public static void copyAnchor(PlayerEvent.Clone event) {
        CompoundTag original = event.getOriginal().getPersistentData();
        if (original.contains(PLAYER_ANCHOR, Tag.TAG_COMPOUND)) {
            event.getEntity().getPersistentData().put(PLAYER_ANCHOR, original.getCompound(PLAYER_ANCHOR).copy());
        }
    }

    public static void onBlockChanged(ServerLevel level, BlockPos pos, BlockState before, BlockState after) {
        if (before.getBlock() == after.getBlock() || (!isFire(before) && !isBedrollHead(before))) {
            return;
        }
        CampBedSpawns data = get(level);
        if (data.anchors.remove(pos.asLong()) != null) {
            data.setDirty();
        }
    }

    public static void clearIfSpawnChanged(ServerPlayer player) {
        CompoundTag anchor = player.getPersistentData().getCompound(PLAYER_ANCHOR);
        BlockPos pos = player.getRespawnPosition();
        if (anchor.hasUUID("Id") && (pos == null || player.isRespawnForced() || anchor.getLong("Pos") != pos.asLong()
                || !anchor.getString("Dimension").equals(player.getRespawnDimension().location().toString()))) {
            player.getPersistentData().remove(PLAYER_ANCHOR);
        }
    }

    public static Optional<Vec3> resolve(ServerPlayer player, ServerLevel level, BlockPos pos, float angle,
                                         boolean forced, boolean keepEverything) {
        CompoundTag anchor = player.getPersistentData().getCompound(PLAYER_ANCHOR);
        if (forced || !anchor.hasUUID("Id") || anchor.getLong("Pos") != pos.asLong()
                || !anchor.getString("Dimension").equals(level.dimension().location().toString())) {
            return Player.findRespawnPositionAndUseSpawnBlock(level, pos, angle, forced, keepEverything);
        }
        if (!anchor.getUUID("Id").equals(get(level).anchors.get(pos.asLong()))) {
            return Optional.empty();
        }
        BlockState state = level.getBlockState(pos);
        if (isBedrollHead(state)) {
            return Player.findRespawnPositionAndUseSpawnBlock(level, pos, angle, false, keepEverything);
        }
        return isFire(state) ? safeFireSide(level, pos) : Optional.empty();
    }

    static boolean bindNearestFire(ServerPlayer player, BlockPos head, boolean mustBeLit, boolean notify) {
        BlockPos fire = nearestFire(player.serverLevel(), head, mustBeLit);
        return fire != null && bind(player, fire, notify);
    }

    private static @Nullable BlockPos nearestFire(ServerLevel level, BlockPos head, boolean mustBeLit) {
        BlockPos nearest = null;
        double best = FIRE_RADIUS * FIRE_RADIUS + 1;
        for (BlockPos pos : BlockPos.betweenClosed(head.offset(-FIRE_RADIUS, -FIRE_RADIUS, -FIRE_RADIUS),
                head.offset(FIRE_RADIUS, FIRE_RADIUS, FIRE_RADIUS))) {
            double distance = pos.distSqr(head);
            if (distance > FIRE_RADIUS * FIRE_RADIUS || distance >= best || !level.hasChunkAt(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (isFire(state) && (!mustBeLit || isLit(state))) {
                nearest = pos.immutable();
                best = distance;
            }
        }
        return nearest;
    }

    private static Optional<Vec3> safeFireSide(ServerLevel level, BlockPos fire) {
        for (int radius = 1; radius <= 2; radius++) {
            for (BlockPos pos : BlockPos.betweenClosed(fire.offset(-radius, -1, -radius), fire.offset(radius, 1, radius))) {
                if (Math.max(Math.abs(pos.getX() - fire.getX()), Math.abs(pos.getZ() - fire.getZ())) != radius
                        || !level.getWorldBorder().isWithinBounds(pos) || !level.hasChunkAt(pos)) {
                    continue;
                }
                Vec3 safe = DismountHelper.findSafeDismountLocation(EntityType.PLAYER, level, pos, true);
                if (safe != null) {
                    return Optional.of(safe);
                }
            }
        }
        return Optional.empty();
    }

    private static boolean isFire(BlockState state) {
        return state.getBlock() instanceof FirepitBlock || state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE);
    }

    private static boolean isLit(BlockState state) {
        return state.getBlock() instanceof FirepitBlock ? state.getValue(FirepitBlock.LIT) : state.getValue(CampfireBlock.LIT);
    }

    private static boolean isBedrollHead(BlockState state) {
        return state.getBlock() instanceof CampBedBlock bed && !bed.isLeafBed() && state.getValue(BedBlock.PART) == BedPart.HEAD;
    }
}
