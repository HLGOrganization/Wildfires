package first.wildfires.event.forgeEvent;

import first.wildfires.Wildfires;
import first.wildfires.register.BlockRegister;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.MissingMappingsEvent;

/** Migrates old mushroom IDs without registering the retired Wildfires variants. */
@Mod.EventBusSubscriber(modid = Wildfires.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class WildMushroomMissingMappings {
    private WildMushroomMissingMappings() {
    }

    @SubscribeEvent
    public static void remapMushrooms(MissingMappingsEvent event) {
        for (var mapping : event.getAllMappings(Registries.BLOCK)) {
            ResourceLocation key = mapping.getKey();
            Block replacement = vanillaMushroomFor(key);
            if (replacement != null) {
                mapping.remap(replacement);
            } else if ("kubejs".equals(key.getNamespace()) && "wild_fluorescyst_shroom".equals(key.getPath())) {
                mapping.remap(BlockRegister.WildFluorescystShroom.get());
            }
        }
        for (var mapping : event.getAllMappings(Registries.ITEM)) {
            Block replacement = vanillaMushroomFor(mapping.getKey());
            if (replacement != null) {
                mapping.remap(replacement.asItem());
            }
        }
    }

    private static Block vanillaMushroomFor(ResourceLocation key) {
        String namespace = key.getNamespace();
        if (!Wildfires.MODID.equals(namespace) && !"kubejs".equals(namespace)) {
            return null;
        }
        return switch (key.getPath()) {
            case "wild_brown_mushroom" -> Blocks.BROWN_MUSHROOM;
            case "wild_red_mushroom" -> Blocks.RED_MUSHROOM;
            default -> null;
        };
    }
}
