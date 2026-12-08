package first.wildfires.mixin.firmalife;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Routes Firmalife's legacy item heat display through WildfiresMixinPlugin. */
@Pseudo
@Mixin(targets = {
        "com.eerussianguy.firmalife.compat.jei.OvenCategory",
        "com.eerussianguy.firmalife.client.screen.StovetopGrillScreen",
        "com.eerussianguy.firmalife.client.screen.StovetopPotScreen",
        "com.eerussianguy.firmalife.compat.tooltip.FLTooltips$BlockEntities"
}, remap = false)
public abstract class TemperatureDisplayMixin {
}
