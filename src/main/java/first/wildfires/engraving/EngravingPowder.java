package first.wildfires.engraving;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

import static first.wildfires.engraving.EngravingRecipes.Spell.*;

/** Which spells each TFC powder makes available when placed in the table. */
enum EngravingPowder {
    RUBY("ruby", FIRE, EDGE, STRENGTH, IMPACT),
    DIAMOND("diamond", EVADE, SHELL, FAVOR),
    AMETHYST("amethyst", EDGE, TALENT, BINDING, EVADE),
    SAPPHIRE("sapphire", AGILITY, TIDE, ARROW, PIERCE),
    EMERALD("emerald", TALENT, FAVOR, BANE),
    TOPAZ("topaz", AGILITY, TRACKING, THUNDER, IMPACT),
    LAPIS_LAZULI("lapis_lazuli", HARVEST, PRECISION, WARD, FAVOR),
    OPAL("opal", MULTIPLE, BANE, SHELL, EVADE);

    private static final EngravingPowder[] POWDERS = values();
    private static final int ALL_SPELLS = allSpells();

    private static int allSpells() {
        int mask = 0;
        for (EngravingPowder powder : POWDERS) {
            mask |= powder.spellMask;
        }
        return mask;
    }

    static boolean hasSourcesFor(int spells) {
        return (ALL_SPELLS & spells) == spells;
    }

    private final ResourceLocation itemId;
    private final List<EngravingRecipes.Spell> spells;
    private final int spellMask;

    EngravingPowder(String name, EngravingRecipes.Spell... spells) {
        itemId = ResourceLocation.fromNamespaceAndPath("tfc", "powder/" + name);
        this.spells = List.of(spells);
        int mask = 0;
        for (EngravingRecipes.Spell spell : spells) {
            mask |= spell.bit();
        }
        spellMask = mask;
    }

    static EngravingPowder of(ItemStack stack) {
        return stack.isEmpty() ? null : forItem(ForgeRegistries.ITEMS.getKey(stack.getItem()));
    }

    private static EngravingPowder forItem(ResourceLocation id) {
        for (EngravingPowder powder : POWDERS) {
            if (powder.itemId.equals(id)) {
                return powder;
            }
        }
        return null;
    }

    int spellMask() {
        return spellMask;
    }

    List<EngravingRecipes.Spell> spells() {
        return spells;
    }
}
