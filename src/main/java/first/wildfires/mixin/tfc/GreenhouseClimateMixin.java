package first.wildfires.mixin.tfc;

import first.wildfires.compat.firmalife.GreenhouseHeating;
import net.dries007.tfc.util.climate.Climate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Climate.class, remap = false)
public abstract class GreenhouseClimateMixin {
    // Only current temperature; never apply today's heaters to historical or average climate.
    @Inject(method = "getTemperature(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/dries007/tfc/util/calendar/ICalendar;)F",
            at = @At("RETURN"), cancellable = true, remap = false)
    private static void wildfires$addRoomHeat(Level level, BlockPos pos,
            net.dries007.tfc.util.calendar.ICalendar calendar, CallbackInfoReturnable<Float> callback) {
        if (level instanceof ServerLevel server) {
            float bonus = GreenhouseHeating.bonus(server, pos);
            if (bonus > 0) callback.setReturnValue(callback.getReturnValueF() + bonus);
        }
    }
}
