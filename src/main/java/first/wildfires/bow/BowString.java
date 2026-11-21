package first.wildfires.bow;

import first.wildfires.Wildfires;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.MissingMappingsEvent;

import java.util.Map;

@Mod.EventBusSubscriber(modid = Wildfires.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public enum BowString {
    SINEW("sinew", 1.0D),
    ROPE_COIL("rope_coil", 0.8D),
    COTTON_THREAD("cotton_thread", 0.6D),
    HEMP_ROPE("hemp_rope", 0.6D),
    ROPE("rope", 0.4D);

    private static final String KEY_RATIO = "WildfiresStringRatio";
    private static final String KEY_MATERIAL = "WildfiresStringMaterial";
    private static final ResourceLocation COTTON_THREAD_ITEM = ResourceLocation.fromNamespaceAndPath("kubejs", "cotton_thread");
    private static final ResourceLocation LEGACY_STRING_ITEM = Wildfires.rl("bow_string");
    private static final Map<ResourceLocation, BowString> MATERIALS = Map.of(
        ResourceLocation.fromNamespaceAndPath("kubejs", "tfc/sinew_thread"), SINEW,
        ResourceLocation.fromNamespaceAndPath("firmaciv", "rope_coil"), ROPE_COIL,
        COTTON_THREAD_ITEM, COTTON_THREAD,
        ResourceLocation.fromNamespaceAndPath("kubejs", "hemp_rope"), HEMP_ROPE,
        ResourceLocation.fromNamespaceAndPath("farmersdelight", "rope"), ROPE
    );

    private final String material;
    private final double ratio;

    BowString(String material, double ratio) {
        this.material = material;
        this.ratio = ratio;
    }

    static BowString fromStack(ItemStack stack) {
        return stack.isEmpty() ? null : fromId(ForgeRegistries.ITEMS.getKey(stack.getItem()));
    }

    static BowString fromId(ResourceLocation item) {
        return item == null ? null : MATERIALS.get(item);
    }

    public double ratio() {
        return ratio;
    }

    /** Old stacks become cotton thread, which already has the same durability multiplier. */
    @SubscribeEvent
    public static void remapLegacyString(MissingMappingsEvent event) {
        for (var mapping : event.getMappings(Registries.ITEM, Wildfires.MODID)) {
            if (LEGACY_STRING_ITEM.equals(mapping.getKey())) {
                ForgeRegistries.ITEMS.getDelegate(COTTON_THREAD_ITEM)
                    .ifPresent(replacement -> mapping.remap(replacement.value()));
            }
        }
    }

    /** JEI-only ingredient: every supported string material. */
    public static Ingredient jeiIngredient() {
        Item[] items = MATERIALS.keySet().stream()
            .sorted()
            .map(BuiltInRegistries.ITEM::getOptional)
            .flatMap(java.util.Optional::stream)
            .toArray(Item[]::new);
        return Ingredient.of(items);
    }

    void stamp(ItemStack bow) {
        var tag = bow.getOrCreateTag();
        tag.putDouble(KEY_RATIO, ratio);
        tag.putString(KEY_MATERIAL, material);
    }

    static double ratioOfBow(ItemStack bow) {
        var tag = bow.getTag();
        if (tag == null || !tag.contains(KEY_RATIO, Tag.TAG_ANY_NUMERIC)) {
            return SINEW.ratio;
        }
        double value = tag.getDouble(KEY_RATIO);
        return Double.isFinite(value) ? Math.max(ROPE.ratio, Math.min(SINEW.ratio, value)) : SINEW.ratio;
    }

    static String materialOfBow(ItemStack bow) {
        var tag = bow.getTag();
        return tag == null ? "" : tag.getString(KEY_MATERIAL);
    }
}
