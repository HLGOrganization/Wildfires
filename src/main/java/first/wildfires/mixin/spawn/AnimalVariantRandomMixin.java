package first.wildfires.mixin.spawn;

import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Pseudo
@Mixin(targets = "com.ninni.spawn.server.data.AnimalVariantManager", remap = false)
public abstract class AnimalVariantRandomMixin {
    // Spawn 4.0.7 rolls one weighted variant. Keep its private RNG and all main-thread
    // rolls intact. A worldgen worker must never advance the server world's RNG.
    @ModifyVariable(method = "chooseWeightedVariant", at = @At("LOAD"), ordinal = 0,
            remap = false, require = 1, allow = 1)
    private static RandomSource wildfires$variantRandom(RandomSource selected, List<?> entries, Entity entity) {
        if (entity.level() instanceof ServerLevel level && selected == level.random
                && !level.getServer().isSameThread()) {
            return RandomSource.create();
        }
        return selected;
    }
}
