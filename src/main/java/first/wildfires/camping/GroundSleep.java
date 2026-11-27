package first.wildfires.camping;

import first.wildfires.Wildfires;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.SleepingLocationCheckEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

@Mod.EventBusSubscriber(modid = Wildfires.MODID)
public final class GroundSleep {
    static final int HOLD_TICKS = 50;
    private static final TagKey<Block> SOFT_SURFACES = TagKey.create(Registries.BLOCK, Wildfires.rl("soft_sleep_surfaces"));
    private static final Map<ServerPlayer, Hold> HOLDS = new HashMap<>();

    private GroundSleep() {}

    @Nullable
    static BlockPos aimedSpot(Player player) {
        if (!player.isAlive() || player.isSpectator() || player.isSleeping() || player.isPassenger()
                || !player.onGround() || player.isInWaterOrBubble() || player.isInLava()
                || !player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()
                || player.containerMenu != player.inventoryMenu) {
            return null;
        }
        BlockPos head = player.blockPosition();
        if (!(player.pick(3.0, 1.0f, false) instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK || hit.getDirection() != Direction.UP
                || !isFloorHit(player.level(), head, hit.getBlockPos())
                || hit.getLocation().distanceToSqr(player.position()) > 4.0) {
            return null;
        }
        return hasSpace(player.level(), head, player.getDirection()) ? head : null;
    }

    private static boolean isFloorHit(Level level, BlockPos head, BlockPos hit) {
        return hit.getY() == head.getY() - 1 || (hit.getY() == head.getY() && floorCoverHeight(level, hit) > 0);
    }

    private static boolean hasSpace(Level level, BlockPos head, Direction facing) {
        BlockPos foot = head.relative(facing.getOpposite());
        return clearAndSupported(level, head) && clearAndSupported(level, foot)
                && level.getBlockState(head.above()).getCollisionShape(level, head.above()).isEmpty();
    }

    private static boolean clearAndSupported(Level level, BlockPos pos) {
        BlockPos floor = pos.below();
        return (level.getBlockState(pos).isAir() || floorCoverHeight(level, pos) > 0)
                && level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP);
    }

    private static double floorCoverHeight(BlockGetter level, BlockPos pos) {
        var state = level.getBlockState(pos);
        if (!state.is(SOFT_SURFACES)) {
            return 0;
        }
        var shape = state.getCollisionShape(level, pos);
        if (shape.isEmpty()) {
            return 0;
        }
        double height = shape.max(Direction.Axis.Y);
        return height <= 0.25 ? height : 0;
    }

    public static double surfaceHeight(BlockGetter level, BlockPos head, Direction facing) {
        return Math.max(floorCoverHeight(level, head), floorCoverHeight(level, head.relative(facing.getOpposite())));
    }

    private static boolean isSoftFloor(BlockGetter level, BlockPos pos) {
        return floorCoverHeight(level, pos) > 0 || level.getBlockState(pos.below()).is(SOFT_SURFACES);
    }

    public static void beginHold(ServerPlayer player) {
        BlockPos head = aimedSpot(player);
        if (head != null) {
            HOLDS.put(player, new Hold(player.level(), head, player.getDirection(), player.level().getGameTime()));
        }
    }

    public static void confirmHold(ServerPlayer player) {
        Hold hold = HOLDS.get(player);
        if (hold != null) {
            hold.confirmed = true;
        }
    }

    public static void cancelHold(ServerPlayer player) {
        HOLDS.remove(player);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        Hold hold = HOLDS.get(player);
        if (hold == null) {
            return;
        }
        long elapsed = player.level().getGameTime() - hold.startedAt;
        if (hold.level != player.level() || elapsed > HOLD_TICKS + 60
                || player.getDirection() != hold.facing || !hold.head.equals(aimedSpot(player))) {
            cancelHold(player);
        } else if (hold.confirmed && elapsed >= HOLD_TICKS) {
            cancelHold(player);
            sleep(player, hold);
        }
    }

    private static void sleep(ServerPlayer player, Hold hold) {
        if (!BedBlock.canSetSpawn(player.level())) {
            return;
        }
        GroundSleepAccess state = (GroundSleepAccess) player;
        state.wildfires$setGroundSleepDirection(hold.facing);
        try {
            player.startSleepInBed(hold.head).left().ifPresent(problem -> {
                if (problem.getMessage() != null) {
                    player.displayClientMessage(problem.getMessage(), true);
                }
            });
        } finally {
            if (!player.isSleeping()) {
                state.wildfires$setGroundSleepDirection(null);
            }
        }
    }

    @SubscribeEvent
    public static void onSleepLocationCheck(SleepingLocationCheckEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getResult() == Event.Result.DEFAULT) {
            Direction facing = ((GroundSleepAccess) player).wildfires$getGroundSleepDirection();
            if (facing != null) {
                event.setResult(hasSpace(player.level(), event.getSleepingLocation(), facing)
                        ? Event.Result.ALLOW : Event.Result.DENY);
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            cancelHold(player);
            if (player.isSleeping() && ((GroundSleepAccess) player).wildfires$getGroundSleepDirection() != null) {
                player.stopSleepInBed(true, true);
            }
        }
    }

    public static int wakePenaltyTicks(ServerPlayer player, Direction facing) {
        Level level = player.level();
        boolean soft = player.getSleepingPos().filter(head -> isSoftFloor(level, head)
                && isSoftFloor(level, head.relative(facing.getOpposite()))).isPresent();
        int ticks = soft ? SleepComfort.SOFT_FLOOR_PENALTY : SleepComfort.HARD_FLOOR_PENALTY;
        return SleepComfort.hasExtremeTemperature(player) ? ticks * SleepComfort.TEMPERATURE_PENALTY_MULTIPLIER : ticks;
    }

    public static void finishSleep(ServerPlayer player, int penaltyTicks) {
        SleepComfort.applyWakePenalty(player, penaltyTicks);
    }

    private static final class Hold {
        private final Level level;
        private final BlockPos head;
        private final Direction facing;
        private final long startedAt;
        private boolean confirmed;

        private Hold(Level level, BlockPos head, Direction facing, long startedAt) {
            this.level = level;
            this.head = head;
            this.facing = facing;
            this.startedAt = startedAt;
        }
    }
}
