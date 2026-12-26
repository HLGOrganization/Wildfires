package first.wildfires.mixin.jei;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.ArrayList;
import java.util.Locale;
import java.util.stream.Stream;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.gui.ingredients.IngredientFilter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = IngredientFilter.class, remap = false)
public abstract class NameFirstSearchMixin {
    // Partition the already-filtered stream once, before JEI caches the overlay list.
    @ModifyReturnValue(method = "getIngredientListUncached", at = @At("RETURN"), require = 1)
    private Stream<ITypedIngredient<?>> wildfires$nameFirst(Stream<ITypedIngredient<?>> original, String filter) {
        String query = filter.strip().toLowerCase(Locale.ROOT);
        if (query.isEmpty() || query.contains("|") || query.matches(".*(?:^|\\s)[@#$%&^\\-].*")) return original;
        String[] words = query.replace("\"", "").split("\\s+");
        var exact = new ArrayList<ITypedIngredient<?>>();
        var names = new ArrayList<ITypedIngredient<?>>();
        var rest = new ArrayList<ITypedIngredient<?>>();
        for (var ingredient : original.toList()) {
            var stack = ingredient.getItemStack().orElse(null);
            if (stack == null) {
                rest.add(ingredient);
                continue;
            }
            String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
            boolean matches = true;
            for (String word : words) if (!name.contains(word)) { matches = false; break; }
            (name.equals(query) ? exact : matches ? names : rest).add(ingredient);
        }
        return Stream.concat(Stream.concat(exact.stream(), names.stream()), rest.stream());
    }
}
