package first.wildfires.weather;

import first.wildfires.Wildfires;
import first.wildfires.api.customEvent.PlayerWetnessEvent;
import net.dries007.tfc.util.climate.Climate;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Wildfires.MODID)
public final class RainWetness {
    private RainWetness() {}

    // Scale only the exposed-rain event, before ForgeEvent.reduceRainWetness applies equipment.
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRain(PlayerWetnessEvent.RainIncrease event) {
        var level = event.getLevel();
        if (level.isClientSide || event.getWetness() <= 0) return;
        var player = event.getPlayer();
        float scale = RainIntensity.scale(Climate.getRainfall(level, player.blockPosition()), level.isThundering());
        float gain = event.getWetness() * scale;
        event.setWetness(gain == (int) gain ? (int) gain : RainIntensity.roundedGain(gain, player.getRandom().nextFloat()));
    }
}
