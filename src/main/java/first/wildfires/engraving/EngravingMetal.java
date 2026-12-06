package first.wildfires.engraving;

import java.util.regex.Pattern;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraftforge.common.TierSortingRegistry;
import net.minecraftforge.registries.ForgeRegistries;

enum EngravingMetal {
    COPPER,
    COPPER_ALLOY,
    CAST_IRON,
    WROUGHT_IRON,
    STEEL,
    BLACK_STEEL,
    ADAMANTINE,
    MITHRIL;

    private static final Pattern MATERIAL = Pattern.compile(
            "(?:^|[/_:-])(high_manganese_steel|stainless_steel|black_steel|blue_steel|red_steel"
                    + "|bismuth_bronze|black_bronze|cast_iron|wrought_iron"
                    + "|adamantine|adamantite|adamant|mithril|mythril|bronze|brass|steel|iron|copper)(?=$|[/_:-])");

    static boolean supports(ItemStack chisel, ItemStack workpiece) {
        EngravingMetal tool = metalOf(chisel);
        EngravingMetal input = metalOf(workpiece);
        return tool != null && tool.canEngrave(input == null ? COPPER : input);
    }

    boolean canEngrave(EngravingMetal input) {
        return switch (input) {
            case ADAMANTINE, MITHRIL -> this == input;
            default -> ordinal() >= input.ordinal();
        };
    }

    private static EngravingMetal metalOf(ItemStack stack) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        // KubeJS cast iron tools reuse TFC's black bronze tier, so prefer the item ID.
        EngravingMetal namedMetal = id == null ? null : fromName(id.getPath());
        if (namedMetal != null) {
            return namedMetal;
        }
        if (stack.getItem() instanceof ArmorItem armor) {
            return fromName(armor.getMaterial().getName());
        }
        if (stack.getItem() instanceof TieredItem tool) {
            ResourceLocation tier = TierSortingRegistry.getName(tool.getTier());
            return tier == null ? null : fromName(tier.getPath());
        }
        return null;
    }

    static EngravingMetal fromName(String name) {
        var match = MATERIAL.matcher(name);
        if (!match.find()) {
            return null;
        }
        return switch (match.group(1)) {
            case "copper" -> COPPER;
            case "bronze", "black_bronze", "bismuth_bronze", "brass" -> COPPER_ALLOY;
            case "cast_iron" -> CAST_IRON;
            case "iron", "wrought_iron" -> WROUGHT_IRON;
            case "steel", "stainless_steel" -> STEEL;
            case "black_steel", "high_manganese_steel" -> BLACK_STEEL;
            case "red_steel", "adamantine", "adamantite", "adamant" -> ADAMANTINE;
            case "blue_steel", "mithril", "mythril" -> MITHRIL;
            default -> throw new IllegalStateException("Unmapped engraving metal: " + match.group(1));
        };
    }
}
