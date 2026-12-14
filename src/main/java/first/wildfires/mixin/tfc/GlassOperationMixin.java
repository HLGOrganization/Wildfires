package first.wildfires.mixin.tfc;

import net.dries007.tfc.common.capabilities.glass.GlassOperation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

@Mixin(value = GlassOperation.class, remap = false)
public abstract class GlassOperationMixin {
    // Extend the lazy powder lookup shared by bowl interactions and JEI.
    @Inject(method = "lambda$static$0()Ljava/util/Map;", at = @At("RETURN"), cancellable = true, require = 1)
    private static void wildfires$addProcessedPowders(CallbackInfoReturnable<Map<Item, GlassOperation>> callback) {
        Map<Item, GlassOperation> original = callback.getReturnValue();
        Map<Item, GlassOperation> powders = new LinkedHashMap<>(original);
        for (var entry : original.entrySet()) {
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(entry.getKey());
            if (id == null || !id.getNamespace().equals("tfc") || !id.getPath().startsWith("powder/")) {
                continue;
            }
            String ore = id.getPath().substring("powder/".length());
            for (String grade : new String[]{"refined_dust", "purified_dust"}) {
                ResourceLocation key = new ResourceLocation("kubejs", "item/ore/" + grade + "/" + ore);
                Item item = ForgeRegistries.ITEMS.getValue(key);
                if (item != null && item != Items.AIR) {
                    powders.putIfAbsent(item, entry.getValue());
                }
            }
        }
        callback.setReturnValue(Collections.unmodifiableMap(powders));
    }
}
