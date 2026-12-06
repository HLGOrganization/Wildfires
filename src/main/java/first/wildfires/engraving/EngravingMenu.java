package first.wildfires.engraving;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

public final class EngravingMenu extends AbstractContainerMenu {
    static final int ENGRAVE = 100;
    static final int NEXT_RESULT = 101;
    static final int POINTS_PER_SPELL = 10;
    static final int MAX_DISPLAY_POINTS = 40;
    static final int CHISEL_WEAR = 10;
    private static final int WORKPIECE = 0;
    private static final int CHISEL = 1;
    static final int POWDER_START = 2;
    static final int TABLE_SLOTS = POWDER_START + EngravingLayout.POWDER_SLOTS;
    private static final TagKey<Item> CHISELS = tfcItemTag("chisels");
    private static final int MASK_BITS_PER_SLOT = 12;
    private static final int LOW_MASK = (1 << MASK_BITS_PER_SLOT) - 1;
    private static final EngravingRecipes.Spell[] SPELLS = EngravingRecipes.Spell.values();

    private final Player owner;
    private final ContainerLevelAccess access;
    private final Container table;
    // The container data packet can carry 16 bits per entry.
    private final DataSlot selectedLow = DataSlot.standalone();
    private final DataSlot selectedHigh = DataSlot.standalone();
    private final DataSlot resultIndex = DataSlot.standalone();
    private final DataSlot points = DataSlot.standalone();
    private final DataSlot completedEngravings = DataSlot.standalone();

    EngravingMenu(int id, Inventory inventory, Container table, ContainerLevelAccess access) {
        super(EngravingRegister.MENU.get(), id);
        checkContainerSize(table, TABLE_SLOTS);
        this.owner = inventory.player;
        this.access = access;
        this.table = table;
        addSlot(new Slot(table, WORKPIECE, EngravingLayout.INPUT_X, EngravingLayout.INPUT_Y) {
            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public boolean mayPlace(ItemStack stack) {
                return !stack.isEmpty() && !EngravingRecipes.available(stack).isEmpty();
            }
        });
        addSlot(new Slot(table, CHISEL, EngravingLayout.CHISEL_X, EngravingLayout.CHISEL_Y) {
            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public boolean mayPlace(ItemStack stack) {
                return isChisel(stack);
            }
        });
        for (int slot = 0; slot < EngravingLayout.POWDER_SLOTS; slot++) {
            addSlot(new Slot(table, POWDER_START + slot, EngravingLayout.powderX(slot), EngravingLayout.POWDER_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return EngravingPowder.of(stack) != null;
                }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, 9 + row * 9 + column,
                        EngravingLayout.INVENTORY_X + column * 18, EngravingLayout.INVENTORY_Y + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, EngravingLayout.INVENTORY_X + column * 18, EngravingLayout.HOTBAR_Y));
        }
        addDataSlot(selectedLow);
        addDataSlot(selectedHigh);
        addDataSlot(resultIndex);
        addDataSlot(points);
        addDataSlot(completedEngravings);
    }

    @Override
    public boolean stillValid(Player player) {
        return table.stillValid(player) && stillValid(access, player, EngravingRegister.TABLE.get());
    }

    @Override
    public void broadcastChanges() {
        if (!owner.level().isClientSide) {
            int selected = selection();
            int supported = selected & powderSpells();
            if (selected != supported) {
                setSelection(supported);
            }
            points.set(availablePoints(owner));
        }
        super.broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (player != owner || player.level().isClientSide || !stillValid(player)) {
            return false;
        }
        int selected = selection();
        if (button >= 0 && button < SPELLS.length) {
            int bit = SPELLS[button].bit();
            int availableSpells = EngravingRecipes.compatibleSpells(selected) & powderSpells();
            if ((selected & bit) == 0 && (availableSpells & bit) == 0) {
                return false;
            }
            setSelection(selected ^ bit);
            player.playNotifySound(SoundEvents.DECORATED_POT_PLACE, SoundSource.BLOCKS, 0.22F, 1.0F);
        } else if (button == NEXT_RESULT) {
            List<EngravingRecipes.Match> matches = matchingRecipes(selected);
            if (matches.size() < 2) {
                return false;
            }
            resultIndex.set((currentResultIndex(matches) + 1) % matches.size());
        } else if (button == ENGRAVE) {
            List<EngravingRecipes.Match> matches = matchingRecipes(selected);
            int cost = experienceCost(selected);
            if (matches.isEmpty() || !hasInput() || !hasChisel() || availablePoints(player) < cost) {
                return false;
            }
            int[] powderCost = powderCost(selected);
            if (powderCost == null) {
                return false;
            }
            ItemStack result = makeResult(table.getItem(WORKPIECE), matches.get(currentResultIndex(matches)));
            if (!spendExperience(player, cost)) {
                return false;
            }
            table.setItem(WORKPIECE, result);
            for (int slot = 0; slot < powderCost.length; slot++) {
                if (powderCost[slot] > 0) {
                    table.removeItem(POWDER_START + slot, powderCost[slot]);
                }
            }
            boolean chiselBroke = wearChisel();
            completedEngravings.set((completedEngravings.get() + 1) & Short.MAX_VALUE);
            if (chiselBroke) {
                access.execute((level, pos) -> level.playSound(null, pos, SoundEvents.ITEM_BREAK,
                        SoundSource.BLOCKS, 0.8F, 1.0F));
            }
        } else {
            return false;
        }
        broadcastChanges();
        return true;
    }

    private static TagKey<Item> tfcItemTag(String name) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("tfc", name));
    }

    private static boolean isChisel(ItemStack stack) {
        return stack.is(CHISELS) && stack.isDamageableItem() && stack.getDamageValue() < stack.getMaxDamage();
    }

    private boolean wearChisel() {
        ItemStack chisel = table.getItem(CHISEL);
        if (chisel.getMaxDamage() - chisel.getDamageValue() <= CHISEL_WEAR) {
            table.removeItem(CHISEL, 1);
            return true;
        }
        chisel.setDamageValue(chisel.getDamageValue() + CHISEL_WEAR);
        table.setChanged();
        return false;
    }

    private static boolean spendExperience(Player player, int cost) {
        if (player.getAbilities().instabuild) {
            return true;
        }
        int oldLevel = player.experienceLevel;
        float oldProgress = player.experienceProgress;
        player.giveExperiencePoints(-cost);
        // A Forge XP event can cancel this change. In that case leave the table slots alone.
        return player.experienceLevel < oldLevel
                || (player.experienceLevel == oldLevel && player.experienceProgress < oldProgress);
    }

    static ItemStack makeResult(ItemStack source, EngravingRecipes.Match match) {
        ItemStack result;
        if (source.is(Items.BOOK)) {
            result = new ItemStack(Items.ENCHANTED_BOOK);
            if (source.getTag() != null) {
                result.setTag(source.getTag().copy());
            }
        } else {
            result = source.copyWithCount(1);
        }
        Map<Enchantment, Integer> enchantments = EnchantmentHelper.getEnchantments(result);
        enchantments.put(match.enchantment(), match.nextLevel());
        EnchantmentHelper.setEnchantments(enchantments, result);
        return result;
    }

    private static int availablePoints(Player player) {
        if (player.getAbilities().instabuild || player.experienceLevel >= 4) {
            return MAX_DISPLAY_POINTS;
        }
        // The progress towards the next level can change independently of totalExperience.
        int level = player.experienceLevel;
        int previousLevels = level * (level + 6);
        int progress = Math.round(player.experienceProgress * player.getXpNeededForNextLevel());
        return Math.min(MAX_DISPLAY_POINTS, previousLevels + progress);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < TABLE_SLOTS) {
            if (!moveItemStackTo(stack, TABLE_SLOTS, slots.size(), false)) {
                return ItemStack.EMPTY;
            }
        } else {
            int start = stack.is(CHISELS) ? CHISEL : WORKPIECE;
            int end = start + 1;
            if (EngravingPowder.of(stack) != null) {
                start = POWDER_START;
                end = TABLE_SLOTS;
            }
            if (!moveItemStackTo(stack, start, end, false)) {
                return ItemStack.EMPTY;
            }
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, stack);
        return original;
    }

    List<EngravingRecipes.Match> matchingRecipes(int selected) {
        return EngravingRecipes.exactMatches(table.getItem(WORKPIECE), selected);
    }

    int selection() {
        return selectedLow.get() | (selectedHigh.get() << MASK_BITS_PER_SLOT);
    }

    private void setSelection(int mask) {
        selectedLow.set(mask & LOW_MASK);
        selectedHigh.set(mask >>> MASK_BITS_PER_SLOT);
        resultIndex.set(0);
    }

    int currentResultIndex(List<EngravingRecipes.Match> matches) {
        return Math.floorMod(resultIndex.get(), matches.size());
    }

    int experiencePoints() {
        return points.get();
    }

    int completedEngravings() {
        return completedEngravings.get();
    }

    static int experienceCost(int spells) {
        return Integer.bitCount(spells) * POINTS_PER_SPELL;
    }

    boolean hasInput() {
        return !table.getItem(WORKPIECE).isEmpty();
    }

    boolean hasChisel() {
        ItemStack chisel = table.getItem(CHISEL);
        return isChisel(chisel) && EngravingMetal.supports(chisel, table.getItem(WORKPIECE));
    }

    int powderSpells() {
        int supplied = 0;
        for (int slot = 0; slot < EngravingLayout.POWDER_SLOTS; slot++) {
            supplied |= powderMask(slot);
        }
        return supplied;
    }

    @Nullable
    int[] powderCost(int selected) {
        int[] masks = new int[EngravingLayout.POWDER_SLOTS];
        int[] counts = new int[masks.length];
        for (int slot = 0; slot < masks.length; slot++) {
            masks[slot] = powderMask(slot);
            counts[slot] = powderStack(slot).getCount();
        }
        return distributePowderCost(selected, masks, counts);
    }

    @Nullable
    static int[] distributePowderCost(int selected, int[] masks, int[] counts) {
        int[] used = new int[masks.length];
        return assignPowder(selected, masks, counts, used) ? used : null;
    }

    private static boolean assignPowder(int selected, int[] masks, int[] counts, int[] used) {
        if (selected == 0) {
            return true;
        }
        int spell = Integer.lowestOneBit(selected);
        for (int slot = 0; slot < masks.length; slot++) {
            if ((masks[slot] & spell) == 0 || used[slot] >= counts[slot]) {
                continue;
            }
            used[slot]++;
            if (assignPowder(selected ^ spell, masks, counts, used)) {
                return true;
            }
            // A later spell needs this slot. Try paying for the current spell from another slot.
            used[slot]--;
        }
        return false;
    }

    private int powderMask(int slot) {
        EngravingPowder powder = EngravingPowder.of(powderStack(slot));
        return powder == null ? 0 : powder.spellMask();
    }

    ItemStack powderStack(int slot) {
        return table.getItem(POWDER_START + slot);
    }
}
