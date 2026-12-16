package first.wildfires.mixin.firmalife;

import com.eerussianguy.firmalife.common.blocks.greenhouse.ClimateStationBlock;
import com.eerussianguy.firmalife.common.util.Mechanics;
import com.mojang.datafixers.util.Either;
import first.wildfires.compat.firmalife.GreenhouseHeating;
import net.dries007.tfc.util.climate.Climate;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Locale;
import java.util.Set;

@Mixin(ClimateStationBlock.class)
public abstract class ClimateStationHeatingMixin {
    @Inject(method = "check", at = @At("RETURN"), remap = false)
    private static void wildfires$indexRoom(Level level, BlockPos pos, BlockState state,
            CallbackInfoReturnable<Either<Mechanics.GreenhouseInfo, Set<BlockPos>>> callback) {
        if (level instanceof ServerLevel server) {
            var result = callback.getReturnValue();
            var positions = result == null ? Set.<BlockPos>of()
                    : result.left().map(Mechanics.GreenhouseInfo::positions).orElseGet(Set::of);
            GreenhouseHeating.updateRoom(server, pos, state.getBlock(), positions);
        }
    }

    @Inject(method = "use", at = @At("RETURN"))
    private void wildfires$showHeating(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> callback) {
        if (hand == InteractionHand.MAIN_HAND && level instanceof ServerLevel server) {
            float bonus = GreenhouseHeating.stationBonus(server, pos);
            if (bonus > 0) {
                // Use the climate model directly: the station normally sits in the wall, not in the room.
                var calendar = net.dries007.tfc.util.calendar.Calendars.get(level);
                float outside = Climate.model(level).getTemperature(level, pos, calendar.getCalendarTicks(),
                        calendar.getCalendarDaysInMonth());
                player.displayClientMessage(Component.translatable("wildfires.greenhouse.heating",
                        String.format(Locale.ROOT, "%.1f", outside + bonus),
                        String.format(Locale.ROOT, "%.1f", bonus)), false);
            }
        }
    }
}
