package first.wildfires.bow;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class BowBendServer {
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static final int ROUND_TIMEOUT_TICKS = 20 * 20;

    private BowBendServer() {
    }

    private static final class Session {
        final ItemStack stack;
        final ServerLevel level;
        final boolean dry;
        final long startedAt;
        final double startTemperature;
        long roundStartedAt;
        int round = 1;
        int score;

        Session(ItemStack stack, ServerLevel level, double temperature) {
            this.stack = stack;
            this.level = level;
            this.dry = !BowArmItem.isSoaked(stack);
            this.startedAt = level.getGameTime();
            this.roundStartedAt = startedAt;
            this.startTemperature = temperature;
        }

        double temperatureAt(long now) {
            return Math.max(0.0D, startTemperature - Math.max(0L, now - startedAt) * BowArmHeat.COOLING_PER_TICK);
        }

        void storeTemperature(double temperature) {
            if (BowArmItem.isBowArm(stack)) {
                BowArmItem.setTemperature(stack, temperature);
            }
        }
    }

    public static boolean start(ServerPlayer player, ItemStack stack) {
        UUID id = player.getUUID();
        // The HUD and click input are tied to the arm in the player's main hand.
        if (SESSIONS.containsKey(id) || stack != player.getMainHandItem() || !BowArmItem.isBowArm(stack)) {
            return false;
        }
        if (!BowArmItem.canBend(stack)) {
            player.displayClientMessage(Component.translatable("wildfires.bow.bend.wrongStage")
                .withStyle(ChatFormatting.RED), true);
            return false;
        }
        double temperature = BowArmItem.getTemperature(stack);
        Session session = new Session(stack, player.serverLevel(), temperature);
        SESSIONS.put(id, session);
        BowBendNetworking.sendStart(player, session.round, session.dry, temperature);
        playBendCue(player, 1.0F);
        return true;
    }

    public static void onPlayerTick(ServerPlayer player) {
        Session session = SESSIONS.get(player.getUUID());
        if (session != null) {
            checkSession(player, session, session.level.getGameTime());
        }
    }

    public static void onPlayerPressed(ServerPlayer player) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null) {
            return;
        }
        long now = session.level.getGameTime();
        if (!checkSession(player, session, now)) {
            return;
        }
        int elapsed = (int) Math.max(0L, now - session.roundStartedAt);
        double temperature = session.temperatureAt(now);
        BowBendGame.Zone zone = BowBendGame.zoneAt(
            BowBendGame.pointerPosition(elapsed, session.round), session.dry, temperature);
        if (zone == BowBendGame.Zone.BLACK) {
            breakBowArm(player, session);
            return;
        }
        session.score += zone.score();
        float pitch = switch (zone) {
            case RED -> 0.72F;
            case YELLOW -> 0.96F;
            case GREEN -> 1.24F;
            case BLACK -> 0.55F;
        };
        playBendCue(player, pitch);
        if (session.round == BowArmStages.REQUIRED_BENDS) {
            finish(player, session, temperature);
            return;
        }

        session.storeTemperature(temperature);
        session.round++;
        session.roundStartedAt = now;
        BowBendNetworking.sendStart(player, session.round, session.dry, temperature);
    }

    public static void onPlayerRightClick(ServerPlayer player) {
        if (isBending(player.getUUID())) {
            onPlayerPressed(player);
            return;
        }
        BowArmItem.handleBendRightClick(player);
    }

    private static boolean checkSession(ServerPlayer player, Session session, long now) {
        double temperature = session.temperatureAt(now);
        if (!player.isAlive() || player.serverLevel() != session.level || player.getMainHandItem() != session.stack
            || !BowArmItem.isBowArm(session.stack) || !BowArmItem.canBend(session.stack)) {
            endSession(player, session, temperature, Component.translatable("wildfires.bow.bend.cancelled"), ChatFormatting.GRAY);
            return false;
        }
        if (now - session.roundStartedAt > ROUND_TIMEOUT_TICKS) {
            endSession(player, session, temperature, Component.translatable("wildfires.bow.bend.timeout"), ChatFormatting.RED);
            return false;
        }
        return true;
    }

    private static void breakBowArm(ServerPlayer player, Session session) {
        SESSIONS.remove(player.getUUID());
        BowBendNetworking.sendStart(player, StartBendPacket.END_ROUND, false, 0.0D);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK, 2));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 0.8F, 1.0F);
        player.displayClientMessage(Component.translatable("wildfires.bow.bend.broken")
            .withStyle(ChatFormatting.RED), true);
    }

    private static void finish(ServerPlayer player, Session session, double temperature) {
        ItemStack stack = session.stack;
        boolean oiled = BowArmItem.isOiled(stack);
        var tag = stack.getOrCreateTag();
        if (BowArmItem.isSoaked(stack)) {
            tag.putBoolean(BowArmStages.KEY_SOAKED, true);
        }
        if (oiled) {
            tag.putBoolean(BowArmStages.KEY_OILED, true);
        }
        tag.putInt(BowArmStages.KEY_BENDS, BowArmStages.REQUIRED_BENDS);
        tag.putInt(BowArmStages.KEY_BEND_LEVEL, BowStats.clampLevel(session.score));
        BowArmItem.setStage(stack, oiled ? BowArmStages.Stage.OILED : BowArmStages.Stage.BENT);
        endSession(player, session, temperature, Component.translatable("wildfires.bow.bend.done",
            session.score, BowBendGame.MAX_SCORE), ChatFormatting.GREEN);
    }

    private static void endSession(ServerPlayer player, Session session, double temperature,
        Component message, ChatFormatting color) {
        SESSIONS.remove(player.getUUID());
        session.storeTemperature(temperature);
        BowBendNetworking.sendStart(player, StartBendPacket.END_ROUND, false, 0.0D);
        player.displayClientMessage(message.copy().withStyle(color), true);
    }

    public static void onPlayerLeave(UUID id) {
        Session session = SESSIONS.remove(id);
        if (session != null) {
            session.storeTemperature(session.temperatureAt(session.level.getGameTime()));
        }
    }

    public static void onPlayerCancelled(ServerPlayer player) {
        Session session = SESSIONS.get(player.getUUID());
        if (session != null) {
            endSession(player, session, session.temperatureAt(session.level.getGameTime()),
                Component.translatable("wildfires.bow.bend.cancelled"), ChatFormatting.GRAY);
        }
    }

    public static boolean isBending(UUID id) {
        return SESSIONS.containsKey(id);
    }

    private static void playBendCue(ServerPlayer player, float pitch) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.PLAYERS, 0.55F, pitch);
    }
}
