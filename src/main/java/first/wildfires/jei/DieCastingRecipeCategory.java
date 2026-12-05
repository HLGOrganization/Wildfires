package first.wildfires.jei;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.compat.jei.category.CreateRecipeCategory;
import com.simibubi.create.compat.jei.category.animations.AnimatedKinetics;
import com.simibubi.create.foundation.fluid.FluidIngredient;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import first.wildfires.Wildfires;
import first.wildfires.kinetic.diecasting.DieCastingMachineBlockEntity;
import first.wildfires.kinetic.diecasting.DieCastingMachineRenderer;
import first.wildfires.kinetic.diecasting.DieCastingTableAccess;
import first.wildfires.kinetic.diecasting.recipe.DieCastingRecipe;
import first.wildfires.register.DieCastingRegister;
import first.wildfires.register.PartialModelRegister;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.common.Internal;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;

import java.math.BigDecimal;

final class DieCastingRecipeCategory implements IRecipeCategory<DieCastingRecipe> {
    static final RecipeType<DieCastingRecipe> RECIPE_TYPE =
            RecipeType.create(Wildfires.MODID, "die_casting", DieCastingRecipe.class);

    private static final int FLUID_X = 7;
    private static final int MOLD_X = 30;
    private static final int MACHINE_X = 65;
    private static final float VIEW_PITCH = -15.5F;
    private static final Preview NORMAL_PREVIEW = new Preview(21.0F, 28.0F, false);
    private static final Preview VACUUM_PREVIEW = new Preview(15.5F, 43.0F, true);
    private static final int ARROW_X = 91;
    private static final int ARROW_TRIM = 6;
    private static final int TEXT_COLOR = 0x555555;
    private static final String TITLE = "wildfires.jei.category.die_casting";

    private final IDrawable icon;
    private final BlockState machine;
    private final BlockState castingTable;
    private final BlockState compressor;
    private final PartialModel compressorCog;
    private final PartialModel compressorHead;
    private final PartialModel compressorArrows;

    DieCastingRecipeCategory(IGuiHelper guiHelper) {
        icon = guiHelper.createDrawableItemStack(DieCastingRegister.BLOCK.asStack());
        machine = DieCastingRegister.BLOCK.getDefaultState();
        castingTable = BuiltInRegistries.BLOCK.getOptional(DieCastingTableAccess.CASTING_TABLE)
                .map(Block::defaultBlockState).orElse(null);
        compressor = BuiltInRegistries.BLOCK.getOptional(DieCastingMachineBlockEntity.VACUUM_PUMP)
                .map(Block::defaultBlockState).orElse(null);
        compressorCog = compressorModel("cog");
        compressorHead = compressorModel("head");
        compressorArrows = compressorModel("arrows");
    }

    private PartialModel compressorModel(String part) {
        return compressor == null ? null : PartialModel.of(ResourceLocation.fromNamespaceAndPath(
                DieCastingMachineBlockEntity.VACUUM_PUMP.getNamespace(), "block/vacuum_chamber/" + part));
    }

    @Override
    public RecipeType<DieCastingRecipe> getRecipeType() {
        return RECIPE_TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable(TITLE);
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public int getWidth() {
        return 164;
    }

    @Override
    public int getHeight() {
        return DieCastingJeiLayout.cardHeight(Minecraft.getInstance().getWindow().getGuiScaledHeight(),
                Internal.getJeiClientConfigs().getClientConfig());
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, DieCastingRecipe recipe, IFocusGroup focuses) {
        Preview preview = previewFor(recipe);
        addMold(builder, recipe.upperMold(), Math.round(preview.machineY() + 5), ".upper_mold");
        if (recipe.consumesLower()) {
            addSlot(builder, RecipeIngredientRole.INPUT, MOLD_X, preview.lowerMoldY())
                    .addIngredients(recipe.lowerMold())
                    .addTooltipCallback((slot, tooltip) -> tooltip.add(
                            Component.translatable(TITLE + ".lower_workpiece").withStyle(ChatFormatting.GRAY)));
        } else {
            addMold(builder, recipe.lowerMold(), preview.lowerMoldY(), ".lower_mold");
        }

        FluidIngredient fluidIngredient = recipe.fluid();
        if (fluidIngredient != null) {
            int amount = fluidIngredient.getRequiredAmount();
            IRecipeSlotBuilder fluidSlot = addSlot(builder, RecipeIngredientRole.INPUT, FLUID_X, preview.lowerMoldY())
                    .setFluidRenderer(amount, false, 16, 16);
            for (FluidStack fluid : fluidIngredient.getMatchingFluidStacks()) {
                fluidSlot.addFluidStack(fluid.getFluid(), amount, fluid.getTag());
            }
        }

        if (preview.vacuum()) {
            addSlot(builder, RecipeIngredientRole.CATALYST, 140, 8).addItemStack(new ItemStack(compressor.getBlock()))
                    .addTooltipCallback((slot, tooltip) -> tooltip.add(
                            Component.translatable(TITLE + ".vacuum_requirement").withStyle(ChatFormatting.GRAY)));
        }
        addSlot(builder, RecipeIngredientRole.OUTPUT, 140, preview.arrowY() - 3).addItemStack(recipe.createResult());
    }

    private Preview previewFor(DieCastingRecipe recipe) {
        Preview preview = recipe.requiresVacuum() && compressor != null ? VACUUM_PREVIEW : NORMAL_PREVIEW;
        // The full-size preview sits 3 pixels higher in the shortest card.
        int offset = (getHeight() - DieCastingJeiLayout.MIN_CARD_HEIGHT) / 2 - 3;
        return new Preview(preview.scale(), preview.machineY() + offset, preview.vacuum());
    }

    private static IRecipeSlotBuilder addSlot(IRecipeLayoutBuilder builder, RecipeIngredientRole role, int x, int y) {
        return builder.addSlot(role, x, y).setBackground(CreateRecipeCategory.getRenderedSlot(), -1, -1);
    }

    private static void addMold(IRecipeLayoutBuilder builder, Ingredient mold, int y, String label) {
        addSlot(builder, RecipeIngredientRole.CATALYST, MOLD_X, y).addIngredients(mold)
                .addTooltipCallback((slot, tooltip) -> {
                    tooltip.add(Component.translatable(TITLE + label).withStyle(ChatFormatting.GRAY));
                    tooltip.add(Component.translatable(TITLE + ".reusable_mold").withStyle(ChatFormatting.GRAY));
                });
    }

    @Override
    public void draw(DieCastingRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        AllGuiTextures arrow = AllGuiTextures.JEI_ARROW;
        int arrowWidth = arrow.getWidth() - ARROW_TRIM;
        PoseStack poses = graphics.pose();
        poses.pushPose();
        Preview preview = previewFor(recipe);
        int arrowY = preview.arrowY();
        poses.translate(ARROW_X, arrowY, 0);
        poses.scale((float) arrowWidth / arrow.getWidth(), 1, 1);
        arrow.render(graphics, 0, 0);
        poses.popPose();
        String seconds = BigDecimal.valueOf(recipe.processingTime()).divide(BigDecimal.valueOf(20)).toPlainString();
        Component duration = Component.translatable(TITLE + ".time", seconds);
        Font font = Minecraft.getInstance().font;
        int timeX = ARROW_X + (arrowWidth - font.width(duration)) / 2;
        graphics.drawString(font, duration, timeX, arrowY - 13, TEXT_COLOR, false);

        if (recipe.requiresVacuum()) {
            Component mode = Component.translatable(TITLE + ".vacuum");
            int modeX = Math.max(ARROW_X - 4, ARROW_X + (arrowWidth - font.width(mode)) / 2);
            graphics.drawString(font, mode, modeX, arrowY - 25, TEXT_COLOR, false);
        }
        float angle = AnimatedKinetics.getCurrentAngle();
        if (preview.vacuum()) {
            drawCompressor(graphics, preview, angle);
        }
        drawMachine(graphics, preview, angle);
        if (castingTable != null) {
            AllGuiTextures shadow = AllGuiTextures.JEI_SHADOW;
            poses.pushPose();
            float shadowScale = preview.scale() / 24;
            poses.translate(MACHINE_X - shadow.getWidth() * shadowScale / 2, preview.tableY() + 9 * shadowScale, 0);
            poses.scale(shadowScale, shadowScale, 1);
            shadow.render(graphics, 0, 0);
            poses.popPose();

            poses.pushPose();
            positionBlock(poses, preview.tableY(), preview.scale());
            AnimatedKinetics.defaultBlockElement(castingTable).scale(preview.scale()).render(graphics);
            poses.popPose();
        }
    }

    private void drawCompressor(GuiGraphics graphics, Preview preview, float angle) {
        PoseStack poses = graphics.pose();
        poses.pushPose();
        float scale = preview.scale();
        positionBlock(poses, preview.compressorY(), scale);
        AnimatedKinetics.defaultBlockElement(compressor).scale(scale).render(graphics);
        AnimatedKinetics.defaultBlockElement(compressorCog).rotateBlock(0, angle * 2, 0).scale(scale).render(graphics);
        float stroke = 0.36F + 0.1F * Mth.sin(angle * Mth.DEG_TO_RAD);
        AnimatedKinetics.defaultBlockElement(compressorHead).atLocal(0, stroke, 0).scale(scale).render(graphics);
        AnimatedKinetics.defaultBlockElement(compressorArrows).scale(scale).render(graphics);
        poses.popPose();
    }

    private void drawMachine(GuiGraphics graphics, Preview preview, float angle) {
        PoseStack poses = graphics.pose();
        poses.pushPose();
        float scale = preview.scale();
        positionBlock(poses, preview.machineY(), scale);
        AnimatedKinetics.defaultBlockElement(machine).scale(scale).render(graphics);
        AnimatedKinetics.defaultBlockElement(PartialModelRegister.DieCastingCogwheel)
                .rotateBlock(0, angle, 0).scale(scale).render(graphics);

        poses.pushPose();
        poses.translate(0, DieCastingMachineRenderer.POLE_BASE_Y * scale, 0);
        AnimatedKinetics.defaultBlockElement(PartialModelRegister.DieCastingPole)
                .scale(scale).render(graphics);
        poses.popPose();
        AnimatedKinetics.defaultBlockElement(PartialModelRegister.DieCastingHead)
                .atLocal(0, DieCastingMachineRenderer.HEAD_ATTACHMENT_Y, 0).scale(scale).render(graphics);
        poses.popPose();
    }

    private static void positionBlock(PoseStack poses, float y, float scale) {
        poses.translate(MACHINE_X, y, 200);
        poses.mulPose(Axis.XP.rotationDegrees(VIEW_PITCH));
        poses.mulPose(Axis.YP.rotationDegrees(22.5F));
        float half = scale / 2;
        poses.translate(-half, half, -half);
    }

    private record Preview(float scale, float machineY, boolean vacuum) {
        // Project a two-block center-to-center gap, leaving one full block between machines.
        private float twoBlocks() {
            return 2 * scale * Mth.cos(VIEW_PITCH * Mth.DEG_TO_RAD);
        }

        float compressorY() {
            return machineY - twoBlocks();
        }

        float tableY() {
            return machineY + twoBlocks();
        }

        int lowerMoldY() {
            return Math.round(tableY() - 5);
        }

        int arrowY() {
            return Math.round(tableY() - 10);
        }
    }
}
