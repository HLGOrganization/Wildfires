package first.wildfires.event.forgeEvent;

import first.wildfires.Wildfires;
import first.wildfires.register.BlockRegister;
import first.wildfires.register.ItemRegister;
import net.minecraft.core.registries.Registries;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.MissingMappingsEvent;

@Mod.EventBusSubscriber(modid = Wildfires.MODID)
public final class GuanoMissingMappings {
    private GuanoMissingMappings() {}

    @SubscribeEvent
    public static void remap(MissingMappingsEvent event) {
        for (var mapping : event.getAllMappings(Registries.BLOCK)) {
            var key = mapping.getKey();
            if (key.getNamespace().equals("alexscaves") && key.getPath().equals("guano_layer")) {
                mapping.remap(BlockRegister.GuanoLayer.get());
            }
        }
        for (var mapping : event.getAllMappings(Registries.ITEM)) {
            var key = mapping.getKey();
            if (!key.getNamespace().equals("alexscaves")) continue;
            if (key.getPath().equals("guano_layer")) mapping.remap(ItemRegister.GuanoLayer.get());
            if (key.getPath().equals("guano")) mapping.remap(ItemRegister.Guano.get());
        }
    }
}
