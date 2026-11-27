package first.wildfires.engraving;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static first.wildfires.engraving.EngravingRecipes.Spell.*;

final class EngravingRecipes {
    private static final int ORDINARY_POWDER_MAX_LEVEL = 1;

    enum Spell {
        WARD("ward"), EVADE("evade"), FIRE("ignis"), AGILITY("agilis"), BLAST("fragor"),
        ARROW("sagitta"), IMPACT("ictus"), PIERCE("terebra"), EDGE("acutus"), BANE("ultor"),
        TALENT("ars"), TIDE("unda"), HARVEST("messis"), FAVOR("favor"), STRENGTH("vis"),
        HUNTER("venator"), TRACKING("vestig"), BINDING("ligo"), MULTIPLE("plures"), THUNDER("tonitr"),
        SHELL("testa"), PRECISION("exacta");

        private final String glyphs;

        Spell(String glyphs) {
            this.glyphs = glyphs;
        }

        String glyphs() {
            return glyphs;
        }

        String translationKey() {
            return "wildfires.engraving.spell." + name().toLowerCase(java.util.Locale.ROOT);
        }

        int bit() {
            return 1 << ordinal();
        }
    }

    private record Recipe(ResourceLocation id, int spells) {
    }

    record Match(Enchantment enchantment, int spells, int nextLevel) {
    }

    private static final List<Recipe> RECIPES = List.of(
            vanilla("protection", WARD, EVADE),
            vanilla("fire_protection", WARD, FIRE, EVADE),
            vanilla("feather_falling", WARD, AGILITY, EVADE),
            vanilla("blast_protection", WARD, BLAST, EVADE),
            vanilla("projectile_protection", WARD, ARROW, EVADE),
            tfc("crushing_protection", WARD, IMPACT, EVADE),
            tfc("piercing_protection", WARD, PIERCE, EVADE),
            tfc("slashing_protection", WARD, EDGE, EVADE),
            vanilla("thorns", EDGE, WARD, BANE, TALENT),
            vanilla("respiration", AGILITY, TIDE, TALENT),
            vanilla("aqua_affinity", TIDE, AGILITY, HARVEST, TALENT),
            vanilla("depth_strider", TIDE, AGILITY),
            vanilla("swift_sneak", AGILITY, FAVOR, TALENT),
            vanilla("sharpness", EDGE, STRENGTH),
            vanilla("smite", EDGE, FAVOR, BANE),
            vanilla("bane_of_arthropods", EDGE, FAVOR, BANE),
            tfc("hunting", HUNTER, TRACKING, TALENT),
            vanilla("knockback", IMPACT, STRENGTH),
            vanilla("fire_aspect", FIRE, BINDING),
            vanilla("looting", TALENT, EDGE, FAVOR),
            vanilla("sweeping", EDGE, IMPACT, STRENGTH),
            vanilla("efficiency", TALENT, HARVEST, STRENGTH),
            vanilla("silk_touch", HARVEST, FAVOR, WARD, TALENT),
            vanilla("unbreaking", WARD, FAVOR),
            vanilla("fortune", TALENT, FAVOR, HARVEST),
            vanilla("power", STRENGTH, ARROW),
            vanilla("punch", IMPACT, ARROW),
            vanilla("flame", FIRE, ARROW),
            vanilla("infinity", ARROW, FAVOR),
            vanilla("multishot", MULTIPLE, ARROW, AGILITY),
            vanilla("quick_charge", TALENT, ARROW, AGILITY),
            vanilla("piercing", IMPACT, STRENGTH, ARROW),
            vanilla("luck_of_the_sea", TIDE, FAVOR),
            vanilla("loyalty", TALENT, FAVOR, BINDING),
            vanilla("impaling", IMPACT, EDGE, TIDE),
            vanilla("riptide", TIDE, IMPACT, TALENT, BINDING),
            vanilla("channeling", THUNDER, TIDE, TALENT, BINDING)
    );

    private EngravingRecipes() {
    }

    static List<Match> available(ItemStack input) {
        return matching(input, 0);
    }

    private static List<Match> matching(ItemStack input, int selected) {
        boolean browsing = input.isEmpty();
        boolean book = input.is(Items.BOOK) || input.is(Items.ENCHANTED_BOOK);
        Map<Enchantment, Integer> existing = EnchantmentHelper.getEnchantments(input);
        List<Match> available = new ArrayList<>();
        for (Recipe recipe : RECIPES) {
            if (selected != 0 && recipe.spells() != selected) {
                continue;
            }
            Enchantment enchantment = knownEnchantment(recipe);
            if (enchantment == null || (!browsing && !book && !input.canApplyAtEnchantingTable(enchantment))) {
                continue;
            }
            int level = existing.getOrDefault(enchantment, 0) + 1;
            int maxLevel = Math.min(ORDINARY_POWDER_MAX_LEVEL, enchantment.getMaxLevel());
            if (level > maxLevel || existing.keySet().stream().anyMatch(other ->
                    other != enchantment && !enchantment.isCompatibleWith(other))) {
                continue;
            }
            available.add(new Match(enchantment, recipe.spells(), level));
        }
        return available;
    }

    static int compatibleSpells(int selected) {
        int choices = 0;
        for (Recipe recipe : RECIPES) {
            if ((recipe.spells() & selected) == selected && knownEnchantment(recipe) != null) {
                choices |= recipe.spells();
            }
        }
        return choices;
    }

    static List<Match> exactMatches(ItemStack input, int selected) {
        return selected == 0 ? List.of() : matching(input, selected);
    }

    static boolean hasCombination(int selected) {
        return !exactMatches(ItemStack.EMPTY, selected).isEmpty();
    }

    private static Enchantment knownEnchantment(Recipe recipe) {
        return EngravingPowder.hasSourcesFor(recipe.spells()) ? ForgeRegistries.ENCHANTMENTS.getValue(recipe.id()) : null;
    }

    private static Recipe vanilla(String name, Spell... spells) {
        return recipe("minecraft", name, spells);
    }

    private static Recipe tfc(String name, Spell... spells) {
        return recipe("enchanting_with_tfc", name, spells);
    }

    private static Recipe recipe(String namespace, String name, Spell... spells) {
        int combination = 0;
        for (Spell spell : spells) {
            combination |= spell.bit();
        }
        return new Recipe(ResourceLocation.fromNamespaceAndPath(namespace, name), combination);
    }
}
