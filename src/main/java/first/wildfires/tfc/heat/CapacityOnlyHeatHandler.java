package first.wildfires.tfc.heat;

import net.dries007.tfc.common.capabilities.heat.HeatCapability;
import net.dries007.tfc.common.capabilities.heat.HeatHandler;
import net.dries007.tfc.common.recipes.HeatingRecipe;
import net.dries007.tfc.util.calendar.Calendars;
import net.minecraft.world.item.Item;

public final class CapacityOnlyHeatHandler extends HeatHandler {
    private static final float MAX_TEMPERATURE = 700.0F;

    private final Item item;

    public CapacityOnlyHeatHandler(Item item, float heatCapacity) {
        super(heatCapacity, 0.0F, 0.0F);
        this.item = item;
    }

    @Override
    public void setTemperature(float temperature) {
        super.setTemperature(limitTemperature(temperature));
    }

    @Override
    public float getTemperature() {
        // Old stacks may have saved more heat. Cool from the same tick using the capped value.
        return HeatCapability.adjustTemp(limitTemperature(temperature), getHeatCapacity(),
                Calendars.get().getTicks() - lastUpdateTick);
    }

    private float limitTemperature(float temperature) {
        // Use the live recipe cache, including data packs and item tags.
        if (temperature > MAX_TEMPERATURE && HeatingRecipe.CACHE.getAll(item).isEmpty()) {
            return MAX_TEMPERATURE;
        }
        return temperature;
    }
}
