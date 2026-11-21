package first.wildfires.engraving;

import first.wildfires.Wildfires;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

@Mod.EventBusSubscriber(modid = Wildfires.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class EngravingScreen extends AbstractContainerScreen<EngravingMenu> {
    private static final EngravingRecipes.Spell[] SPELLS = EngravingRecipes.Spell.values();
    private static final ResourceLocation ATLAS = Wildfires.rl("textures/gui/engraving/engrave_table_gui.png");
    private static final ResourceLocation BUTTON_TEXTURE = Wildfires.rl("textures/gui/engraving/engrave_button.png");
    private static final int ATLAS_WIDTH = 328;
    private static final int ATLAS_HEIGHT = 270;
    private static final Rect PANEL = new Rect(5, 61, 232, 203);
    private static final ResourceLocation SPELL_FONT = ResourceLocation.fromNamespaceAndPath("minecraft", "alt");
    private static final int VISIBLE_ROWS = 5;
    private static final int NO_ACTION = -1;
    private static final int LOCKED_ENGRAVE = -2;
    private static final int ROW_SPACING = 16;
    private static final int ROW_X = 13;
    private static final int ROW_FIRST_Y = 7;
    private static final float SPELL_FADE_MILLIS = 180.0F;
    private static final long SPELL_HOVER_DELAY_MILLIS = 1000;
    private static final float SPELL_TEXT_SCALE = 7.0F / 9.0F;
    private static final Rect SPELL_LIST = new Rect(1, 0, 81, 102);
    private static final int RESULT_CENTER_X = 123;
    private static final int RESULT_TEXT_Y = 13;
    private static final int RESULT_TEXT_WIDTH = 62;
    private static final Rect ENGRAVE_BUTTON = new Rect(101, 89, 42, 16);
    private static final Rect CHISEL_SLOT = new Rect(EngravingLayout.CHISEL_X, EngravingLayout.CHISEL_Y, 16, 16);
    private static final Rect EXPERIENCE_BAR = new Rect(84, 35, 77, 6);
    private static final Rect INPUT_SLOT = new Rect(EngravingLayout.INPUT_X, EngravingLayout.INPUT_Y, 16, 16);
    private static final int INK = 0x54412D;
    private static final int CONFLICT_INK = 0x9A8271;
    private static final String RUNE_ALPHABET = "abcdefghijklmnopqrstuvwxyz";
    private static final long RUNE_INTERVAL_MILLIS = 100;
    private static final long REVEAL_MILLIS = 850;
    private static final long TITLE_GLINT_MILLIS = 1600;
    private static final int[] TITLE_GLINT_COLORS = {0x939393, 0xBBBBBB, 0xF2F2F2, 0xBBBBBB, 0x939393};

    private final float[] spellFade = new float[SPELLS.length];
    private final Random runeRandom = new Random();
    private long lastFrameMillis = Util.getMillis();
    private long hoveredSince;
    private long nextRuneChange;
    private long revealedAt = -REVEAL_MILLIS;
    private int lastSelection;
    private int hoveredSpell = NO_ACTION;
    private int lastCompletedEngraving;
    private int runeLength;
    private Component scrambledRunes = Component.empty();
    @Nullable
    private EngravingRecipes.Match lastMatch;
    private int firstVisibleSpell;
    private int pressed = NO_ACTION;
    private Choices choices;

    public EngravingScreen(EngravingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = PANEL.width();
        imageHeight = PANEL.height();
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> MenuScreens.register(EngravingRegister.MENU.get(), EngravingScreen::new));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        int completed = menu.completedEngravings();
        if (completed == lastCompletedEngraving) {
            return;
        }
        lastCompletedEngraving = completed;
        var sounds = minecraft.getSoundManager();
        sounds.play(SimpleSoundInstance.forUI(SoundEvents.COPPER_HIT, 0.94F, 0.85F));
        sounds.playDelayed(SimpleSoundInstance.forUI(SoundEvents.COPPER_HIT, 1.05F, 0.8F), 4);
        sounds.playDelayed(SimpleSoundInstance.forUI(SoundEvents.COPPER_HIT, 0.98F, 0.75F), 8);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        choices = choices();
        firstVisibleSpell = Math.min(firstVisibleSpell, choices.maxScroll());
        int x = mouseX - leftPos;
        int y = mouseY - topPos;
        updateSpellFade(spellAt(x, y, choices));
        updateRecognition();
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        int powderSlot = powderSlotAt(x, y);
        if (powderSlot >= 0 && menu.getCarried().isEmpty()) {
            ItemStack stack = menu.powderStack(powderSlot);
            EngravingPowder powder = EngravingPowder.of(stack);
            if (powder != null) {
                renderPowderTooltip(graphics, mouseX, mouseY, stack, powder);
                return;
            }
        }
        renderTooltip(graphics, mouseX, mouseY);
        List<Component> help = helpAt(x, y, powderSlot);
        if (!help.isEmpty()) {
            graphics.renderComponentTooltip(font, help, mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        blit(graphics, new Rect(0, 0, imageWidth, imageHeight), PANEL.x(), PANEL.y());
        drawExperience(graphics);
        drawSpellRows(graphics);
        drawScrollIndicator(graphics);
        boolean hovered = ENGRAVE_BUTTON.contains(mouseX - leftPos, mouseY - topPos);
        boolean held = pressed == EngravingMenu.ENGRAVE || pressed == LOCKED_ENGRAVE;
        int buttonFrame = hovered ? (held ? 2 : 1) : 0;
        graphics.blit(BUTTON_TEXTURE, leftPos + ENGRAVE_BUTTON.x(), topPos + ENGRAVE_BUTTON.y(), 0,
                buttonFrame * ENGRAVE_BUTTON.height(),
                ENGRAVE_BUTTON.width(), ENGRAVE_BUTTON.height(), 42, 48);
        drawResult(graphics);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    private void drawExperience(GuiGraphics graphics) {
        int cost = Math.min(EngravingMenu.experienceCost(choices.selected()), EngravingMenu.MAX_DISPLAY_POINTS);
        int filled = cost / EngravingMenu.POINTS_PER_SPELL;
        blit(graphics, EXPERIENCE_BAR, 236, 25 + (4 - filled) * 7);
    }

    private void updateSpellFade(int hovered) {
        long now = Util.getMillis();
        float step = Math.min(1.0F, (now - lastFrameMillis) / SPELL_FADE_MILLIS);
        lastFrameMillis = now;
        if (hovered != hoveredSpell) {
            hoveredSpell = hovered;
            hoveredSince = now;
        }
        long revealTime = Math.max(0, now - hoveredSince - SPELL_HOVER_DELAY_MILLIS);
        for (int index = 0; index < spellFade.length; index++) {
            spellFade[index] = index == hoveredSpell ? Math.min(1.0F, revealTime / SPELL_FADE_MILLIS)
                    : Math.max(0.0F, spellFade[index] - step);
        }
    }

    private void drawSpellRows(GuiGraphics graphics) {
        List<EngravingRecipes.Spell> visible = choices.visibleSpells();
        for (int row = 0; row < VISIBLE_ROWS && firstVisibleSpell + row < visible.size(); row++) {
            EngravingRecipes.Spell spell = visible.get(firstVisibleSpell + row);
            int index = spell.ordinal();
            boolean selected = (choices.selected() & spell.bit()) != 0;
            boolean conflicts = choices.selected() != 0 && !choices.canSelect(spell.bit());
            Rect box = rowBounds(row);
            blit(graphics, box, 18, selected ? 23 : conflicts ? 5 : 41);
            int color = conflicts ? CONFLICT_INK : INK;
            float fade = spellFade[index];
            int nameAlpha = Math.round(255.0F * (1.0F - fade));
            int runeAlpha = Math.round(255.0F * fade);
            int x = box.x() + 13;
            int maxWidth = box.width() - 13;
            // Font treats alpha values below 4 as fully opaque.
            if (nameAlpha >= 4) {
                drawText(graphics, Component.translatable(spell.translationKey()), x, box.y(), maxWidth, SPELL_TEXT_SCALE,
                        (nameAlpha << 24) | color, false);
            }
            if (runeAlpha >= 4) {
                drawText(graphics, runeText(spell), x, box.y(), maxWidth, SPELL_TEXT_SCALE,
                        (runeAlpha << 24) | color, false);
            }
        }
    }

    private void drawScrollIndicator(GuiGraphics graphics) {
        int maxScroll = choices.maxScroll();
        if (maxScroll == 0) {
            return;
        }
        int trackLeft = leftPos + 72;
        int trackTop = topPos + ROW_FIRST_Y;
        int trackHeight = VISIBLE_ROWS * ROW_SPACING - 1;
        int thumbHeight = trackHeight * VISIBLE_ROWS / choices.visibleSpells().size();
        int thumbTop = trackTop + (trackHeight - thumbHeight) * firstVisibleSpell / maxScroll;
        graphics.fill(trackLeft, trackTop, trackLeft + 2, trackTop + trackHeight, 0x356E512E);
        graphics.fill(trackLeft, thumbTop, trackLeft + 2, thumbTop + thumbHeight, 0xAA8D683F);
    }

    private void drawResult(GuiGraphics graphics) {
        if (choices.selected() == 0) {
            return;
        }
        if (lastMatch == null) {
            drawText(graphics, scrambledRunes, RESULT_CENTER_X, RESULT_TEXT_Y, RESULT_TEXT_WIDTH, SPELL_TEXT_SCALE, INK, true);
        } else {
            int centerX = leftPos + RESULT_CENTER_X;
            int textY = topPos + RESULT_TEXT_Y;
            drawRecognitionFlash(graphics, centerX, textY + 4);
            drawEnchantedTitle(graphics, lastMatch.enchantment().getFullname(lastMatch.nextLevel()), centerX, textY);
        }
    }

    private void drawEnchantedTitle(GuiGraphics graphics, Component label, int centerX, int textY) {
        FormattedCharSequence visual = label.getVisualOrderText();
        FormattedCharSequence glyphs = sink -> visual.accept((index, style, codePoint) ->
                sink.accept(index, style.withColor((TextColor) null), codePoint));
        int width = font.width(glyphs);
        if (width == 0) {
            return;
        }
        float scale = Math.min(SPELL_TEXT_SCALE, (float) RESULT_TEXT_WIDTH / width);
        float left = centerX - width * scale / 2.0F;
        float top = textY + (1.0F - scale) * 4.0F;
        drawTitleLayer(graphics, glyphs, left + 0.5F, top + 0.5F, scale, 0x333333);
        drawTitleLayer(graphics, glyphs, left, top, scale, 0x727272);

        int start = (int) Math.floor(left);
        int end = (int) Math.ceil(left + width * scale);
        int sweepWidth = TITLE_GLINT_COLORS.length * 2;
        float phase = Math.floorMod(lastFrameMillis - revealedAt, TITLE_GLINT_MILLIS) / (float) TITLE_GLINT_MILLIS;
        int sweepLeft = start - sweepWidth + Math.round((end - start + 2 * sweepWidth) * phase);
        for (int stripe = 0; stripe < TITLE_GLINT_COLORS.length; stripe++) {
            int stripeLeft = Math.max(start, sweepLeft + stripe * 2);
            int stripeRight = Math.min(end, sweepLeft + stripe * 2 + 2);
            if (stripeLeft < stripeRight) {
                graphics.enableScissor(stripeLeft, textY - 2, stripeRight, textY + 12);
                drawTitleLayer(graphics, glyphs, left, top, scale, TITLE_GLINT_COLORS[stripe]);
                graphics.disableScissor();
            }
        }
    }

    private void drawTitleLayer(GuiGraphics graphics, FormattedCharSequence text, float left, float top,
                                float scale, int color) {
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(left, top, 0.0F);
        pose.scale(scale, scale, 1.0F);
        graphics.drawString(font, text, 0, 0, color, false);
        pose.popPose();
    }

    private void updateRecognition() {
        long now = lastFrameMillis;
        int selected = choices.selected();
        boolean selectionChanged = lastSelection != selected;
        if (selectionChanged) {
            lastSelection = selected;
            if (selected == 0) {
                runeLength = 0;
            } else {
                int previousLength = runeLength;
                do {
                    runeLength = 6 + runeRandom.nextInt(4);
                } while (runeLength == previousLength);
            }
            nextRuneChange = now;
        }
        EngravingRecipes.Match match = activeResult(choices);
        if (match != null && (selectionChanged || lastMatch == null || lastMatch.enchantment() != match.enchantment())) {
            revealedAt = now;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.08F, 0.8F));
        } else if (match == null && lastMatch != null) {
            nextRuneChange = now;
        }
        lastMatch = match;
        if (selected != 0 && match == null && now >= nextRuneChange) {
            StringBuilder runes = new StringBuilder(runeLength);
            for (int index = 0; index < runeLength; index++) {
                runes.append(RUNE_ALPHABET.charAt(runeRandom.nextInt(RUNE_ALPHABET.length())));
            }
            scrambledRunes = runeText(runes.toString());
            nextRuneChange = now + RUNE_INTERVAL_MILLIS;
        }
    }

    private void drawRecognitionFlash(GuiGraphics graphics, int centerX, int centerY) {
        float progress = (lastFrameMillis - revealedAt) / (float) REVEAL_MILLIS;
        if (progress >= 1.0F) {
            return;
        }
        float fade = 1.0F - progress;
        int glow = (Math.round(175 * fade * fade) << 24) | 0xF5BAFF;
        graphics.fill(centerX - 29, centerY - 6, centerX + 29, centerY + 6, glow);
        int core = (Math.round(250 * fade * fade) << 24) | 0xFFF6DC;
        graphics.fill(centerX - 24, centerY - 3, centerX + 24, centerY + 3, core);
        int sheenX = centerX - 30 + Math.round(57 * progress);
        int sheen = (Math.round(230 * fade) << 24) | 0xFFFFF4;
        graphics.fill(sheenX, centerY - 7, sheenX + 3, centerY + 7, sheen);
        for (int spark = 0; spark < 18; spark++) {
            double angle = Math.PI * 2 * (spark + 0.25) / 18;
            int stretch = spark % 3;
            int sparkX = centerX + (int) Math.round(Math.cos(angle) * (12 + (22 + 5 * stretch) * progress));
            int sparkY = centerY + (int) Math.round(Math.sin(angle) * (4 + (8 + 2 * stretch) * progress));
            int color = (Math.round(255 * fade) << 24) | (stretch == 0 ? 0xFFFCF2 : stretch == 1 ? 0xFFDC8F : 0xE695FF);
            int arm = stretch == 0 && progress < 0.65F ? 2 : 1;
            graphics.fill(sparkX - arm, sparkY, sparkX + arm + 1, sparkY + 1, color);
            graphics.fill(sparkX, sparkY - arm, sparkX + 1, sparkY + arm + 1, color);
        }
    }

    private static Component runeText(EngravingRecipes.Spell spell) {
        return runeText(spell.glyphs());
    }

    private static Component runeText(String glyphs) {
        return Component.literal(glyphs).withStyle(style -> style.withFont(SPELL_FONT));
    }

    private List<Component> selectedLabels() {
        List<Component> names = new ArrayList<>();
        for (EngravingRecipes.Spell spell : SPELLS) {
            if ((choices.selected() & spell.bit()) != 0) {
                names.add(Component.translatable(spell.translationKey()));
            }
        }
        return names;
    }

    private static Component joinNames(List<Component> names) {
        MutableComponent result = Component.empty();
        for (int i = 0; i < names.size(); i++) {
            if (i > 0) {
                result.append(" ");
            }
            result.append(names.get(i));
        }
        return result;
    }

    private void drawText(GuiGraphics graphics, Component text, int x, int y, int maxWidth, float maxScale,
                          int color, boolean centered) {
        int width = font.width(text);
        if (width == 0) {
            return;
        }
        float scale = Math.min(maxScale, (float) maxWidth / width);
        var pose = graphics.pose();
        pose.pushPose();
        float offsetX = centered ? width * scale / 2.0F : 0.0F;
        pose.translate(leftPos + x - offsetX, topPos + y + (1.0F - scale) * 4.0F, 0.0F);
        pose.scale(scale, scale, 1.0F);
        graphics.drawString(font, text, 0, 0, color, false);
        pose.popPose();
    }

    private void blit(GuiGraphics graphics, Rect bounds, int sourceX, int sourceY) {
        graphics.blit(ATLAS, leftPos + bounds.x(), topPos + bounds.y(), sourceX, sourceY,
                bounds.width(), bounds.height(), ATLAS_WIDTH, ATLAS_HEIGHT);
    }

    private void renderPowderTooltip(GuiGraphics graphics, int mouseX, int mouseY, ItemStack stack, EngravingPowder powder) {
        List<Component> help = new ArrayList<>(getTooltipFromItem(minecraft, stack));
        List<Component> spells = powder.spells().stream()
                .<Component>map(spell -> Component.translatable(spell.translationKey())).toList();
        help.add(Component.translatable("wildfires.engraving.powder_spells", joinNames(spells)));
        graphics.renderComponentTooltip(font, help, mouseX, mouseY);
    }

    private List<Component> helpAt(int x, int y, int powderSlot) {
        int index = spellAt(x, y, choices);
        if (index != NO_ACTION && !choices.canSelect(SPELLS[index].bit())) {
            String key = choices.selected() == 0 ? "wildfires.engraving.no_spell_recipe" : "wildfires.engraving.conflict";
            return List.of(Component.translatable(key, Component.translatable(SPELLS[index].translationKey())));
        }
        if (EXPERIENCE_BAR.contains(x, y)) {
            return List.of(Component.translatable("wildfires.engraving.points", EngravingMenu.experienceCost(choices.selected())));
        }
        if (INPUT_SLOT.contains(x, y) && !menu.hasInput()) {
            return List.of(Component.translatable("wildfires.engraving.input"));
        }
        if (CHISEL_SLOT.contains(x, y) && !menu.hasChisel()) {
            return List.of(Component.translatable("wildfires.engraving.chisel", EngravingMenu.CHISEL_WEAR));
        }
        if (powderSlot >= 0 && menu.powderStack(powderSlot).isEmpty()) {
            return List.of(Component.translatable("wildfires.engraving.powder"));
        }
        if (ENGRAVE_BUTTON.contains(x, y)) {
            return engravingHelp();
        }
        return List.of();
    }

    private List<Component> engravingHelp() {
        int cost = EngravingMenu.experienceCost(choices.selected());
        if (cost == 0) {
            return List.of(Component.translatable(choices.visibleSpells().isEmpty()
                    ? "wildfires.engraving.powder" : "wildfires.engraving.choose_spells"));
        }
        List<Component> help = new ArrayList<>();
        EngravingRecipes.Match match = activeResult(choices);
        if (match != null) {
            help.add(match.enchantment().getFullname(match.nextLevel()));
        }
        help.add(joinNames(selectedLabels()));
        if (choices.matches().size() > 1) {
            help.add(Component.translatable("wildfires.engraving.cycle"));
        }
        help.add(Component.translatable(menu.experiencePoints() >= cost
                ? "wildfires.engraving.cost" : "wildfires.engraving.need_points", cost));
        int[] powderCost = choices.powderCost();
        if (!choices.matches().isEmpty() && powderCost == null) {
            help.add(Component.translatable("wildfires.engraving.need_powder"));
        } else if (powderCost != null) {
            for (int slot = 0; slot < powderCost.length; slot++) {
                if (powderCost[slot] > 0) {
                    help.add(Component.translatable("wildfires.engraving.consume_powder",
                            menu.powderStack(slot).getHoverName(), powderCost[slot]));
                }
            }
        }
        if (choices.matches().isEmpty()) {
            String key = EngravingRecipes.hasCombination(choices.selected())
                    ? "wildfires.engraving.invalid_workpiece" : "wildfires.engraving.choose_spells";
            help.add(Component.translatable(key));
        } else if (!menu.hasInput()) {
            help.add(Component.translatable("wildfires.engraving.input"));
        }
        if (!menu.hasChisel()) {
            help.add(Component.translatable("wildfires.engraving.chisel", EngravingMenu.CHISEL_WEAR));
        }
        return help;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (delta != 0.0D && SPELL_LIST.contains(mouseX - leftPos, mouseY - topPos)) {
            int maxScroll = choices().maxScroll();
            int direction = delta > 0.0D ? -1 : 1;
            int offset = Math.min(firstVisibleSpell, maxScroll) + direction;
            firstVisibleSpell = Math.max(0, Math.min(offset, maxScroll));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 1 && ENGRAVE_BUTTON.contains(mouseX - leftPos, mouseY - topPos)
                && choices().matches().size() > 1 && minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, EngravingMenu.NEXT_RESULT);
            return true;
        }
        if (button == 0) {
            pressed = actionAt(mouseX - leftPos, mouseY - topPos);
            if (pressed != NO_ACTION) {
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && pressed != NO_ACTION) {
            int action = pressed;
            pressed = NO_ACTION;
            if (action != LOCKED_ENGRAVE && action == actionAt(mouseX - leftPos, mouseY - topPos)
                    && minecraft != null && minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, action);
            }
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private int actionAt(double x, double y) {
        Choices state = choices();
        firstVisibleSpell = Math.min(firstVisibleSpell, state.maxScroll());
        if (ENGRAVE_BUTTON.contains(x, y)) {
            return canEngrave(state) ? EngravingMenu.ENGRAVE : LOCKED_ENGRAVE;
        }
        int index = spellAt(x, y, state);
        return index != NO_ACTION && state.canSelect(SPELLS[index].bit()) ? index : NO_ACTION;
    }

    private Choices choices() {
        int powderSpells = menu.powderSpells();
        int selected = menu.selection() & powderSpells;
        List<EngravingRecipes.Spell> visibleSpells = new ArrayList<>();
        for (EngravingRecipes.Spell spell : SPELLS) {
            if ((powderSpells & spell.bit()) != 0) {
                visibleSpells.add(spell);
            }
        }
        List<EngravingRecipes.Match> matches = menu.matchingRecipes(selected);
        return new Choices(selected, EngravingRecipes.compatibleSpells(selected) & powderSpells,
                visibleSpells, matches, matches.isEmpty() ? null : menu.powderCost(selected));
    }

    private boolean canEngrave(Choices state) {
        return state.powderCost() != null && menu.hasInput() && menu.hasChisel()
                && menu.experiencePoints() >= EngravingMenu.experienceCost(state.selected());
    }

    private EngravingRecipes.Match activeResult(Choices state) {
        return state.matches().isEmpty() ? null : state.matches().get(menu.currentResultIndex(state.matches()));
    }

    private int spellAt(double x, double y, Choices state) {
        List<EngravingRecipes.Spell> visible = state.visibleSpells();
        for (int row = 0; row < VISIBLE_ROWS && firstVisibleSpell + row < visible.size(); row++) {
            if (rowBounds(row).contains(x, y)) {
                return visible.get(firstVisibleSpell + row).ordinal();
            }
        }
        return NO_ACTION;
    }

    private static int powderSlotAt(int x, int y) {
        if (y >= EngravingLayout.POWDER_Y && y < EngravingLayout.POWDER_Y + 16) {
            for (int slot = 0; slot < EngravingLayout.POWDER_SLOTS; slot++) {
                int slotX = EngravingLayout.powderX(slot);
                if (x >= slotX && x < slotX + 16) {
                    return slot;
                }
            }
        }
        return -1;
    }

    private static Rect rowBounds(int row) {
        return new Rect(ROW_X, ROW_FIRST_Y + row * ROW_SPACING, 55, 15);
    }

    private record Choices(int selected, int allowed, List<EngravingRecipes.Spell> visibleSpells,
                           List<EngravingRecipes.Match> matches, @Nullable int[] powderCost) {
        boolean canSelect(int spell) {
            return ((selected | allowed) & spell) != 0;
        }

        int maxScroll() {
            return Math.max(0, visibleSpells.size() - VISIBLE_ROWS);
        }
    }

    private record Rect(int x, int y, int width, int height) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + width && my >= y && my < y + height;
        }
    }
}
