package first.wildfires.jei;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.compat.jei.category.CreateRecipeCategory;
import com.simibubi.create.compat.jei.category.animations.AnimatedKinetics;
import com.simibubi.create.foundation.gui.AllGuiTextures;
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
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;

import java.math.BigDecimal;

final class DieCastingRecipeCategory implements IRecipeCategory<DieCastingRecipe> {
    static final RecipeType<DieCastingRecipe> RECIPE_TYPE =
            RecipeType.create(Wildfires.MODID, "die_casting", DieCastingRecipe.class);

    private static final int INPUT_X = 15;
    private static final int MACHINE_X = 59;
    private static final float MODEL_SCALE = 24;
    private static final int ARROW_X = 87;
    private static final int ARROW_Y = 55;
    private static final int TEXT_COLOR = 0x555555;
    private static final String TITLE = "wildfires.jei.category.die_casting";

    private final IDrawable icon;
    private final BlockState machine;
    private final BlockState castingTable;

    DieCastingRecipeCategory(IGuiHelper guiHelper) {
        icon = guiHelper.createDrawableItemStack(DieCastingRegister.BLOCK.asStack());
        machine = DieCastingRegister.BLOCK.getDefaultState();
        castingTable = BuiltInRegistries.BLOCK.getOptional(DieCastingTableAccess.CASTING_TABLE)
                .map(Block::defaultBlockState).orElse(null);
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
        return 90;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, DieCastingRecipe recipe, IFocusGroup focuses) {
        addMold(builder, recipe.upperMold(), 34, ".upper_mold");
        addMold(builder, recipe.lowerMold(), 64, ".lower_mold");

        int amount = recipe.fluid().getRequiredAmount();
        IRecipeSlotBuilder fluidSlot = addSlot(builder, RecipeIngredientRole.INPUT, INPUT_X, 13)
                .setFluidRenderer(amount, false, 16, 16);
        for (FluidStack fluid : recipe.fluid().getMatchingFluidStacks()) {
            fluidSlot.addFluidStack(fluid.getFluid(), amount, fluid.getTag());
        }

        if (recipe.requiresVacuum()) {
            BuiltInRegistries.BLOCK.getOptional(DieCastingMachineBlockEntity.VACUUM_PUMP).ifPresent(pump ->
                    addSlot(builder, RecipeIngredientRole.CATALYST, 140, 13).addItemStack(new ItemStack(pump))
                            .addTooltipCallback((slot, tooltip) -> tooltip.add(
                                    Component.translatable(TITLE + ".vacuum_requirement").withStyle(ChatFormatting.GRAY))));
        }
        addSlot(builder, RecipeIngredientRole.OUTPUT, 140, ARROW_Y - 3).addItemStack(recipe.createResult());
    }

    private static IRecipeSlotBuilder addSlot(IRecipeLayoutBuilder builder, RecipeIngredientRole role, int x, int y) {
        return builder.addSlot(role, x, y).setBackground(CreateRecipeCategory.getRenderedSlot(), -1, -1);
    }

    private static void addMold(IRecipeLayoutBuilder builder, Ingredient mold, int y, String label) {
        addSlot(builder, RecipeIngredientRole.CATALYST, INPUT_X, y).addIngredients(mold)
                .addTooltipCallback((slot, tooltip) -> {
                    tooltip.add(Component.translatable(TITLE + label).withStyle(ChatFormatting.GRAY));
                    tooltip.add(Component.translatable(TITLE + ".reusable_mold").withStyle(ChatFormatting.GRAY));
                });
    }

    @Override
    public void draw(DieCastingRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        AllGuiTextures arrow = AllGuiTextures.JEI_ARROW;
        arrow.render(graphics, ARROW_X, ARROW_Y);
        String seconds = BigDecimal.valueOf(recipe.processingTime()).divide(BigDecimal.valueOf(20)).toPlainString();
        Component duration = Component.translatable(TITLE + ".time", seconds);
        Font font = Minecraft.getInstance().font;
        int timeX = ARROW_X + (arrow.getWidth() - font.width(duration)) / 2;
        graphics.drawString(font, duration, timeX, ARROW_Y - 13, TEXT_COLOR, false);

        if (recipe.requiresVacuum()) {
            Component vacuum = Component.translatable(TITLE + ".vacuum");
            int vacuumX = ARROW_X + (arrow.getWidth() - font.width(vacuum)) / 2;
            graphics.drawString(font, vacuum, vacuumX, ARROW_Y - 25, TEXT_COLOR, false);
        }
        drawMachine(graphics);
        if (castingTable != null) {
            AllGuiTextures shadow = AllGuiTextures.JEI_SHADOW;
            shadow.render(graphics, MACHINE_X - shadow.getWidth() / 2, 78);
            PoseStack poses = graphics.pose();
            poses.pushPose();
            positionBlock(poses, 69);
            AnimatedKinetics.defaultBlockElement(castingTable).scale(MODEL_SCALE).render(graphics);
            poses.popPose();
        }
    }

    private void drawMachine(GuiGraphics graphics) {
        PoseStack poses = graphics.pose();
        poses.pushPose();
        positionBlock(poses, 26);
        float angle = AnimatedKinetics.getCurrentAngle();
        AnimatedKinetics.defaultBlockElement(machine).scale(MODEL_SCALE).render(graphics);
        AnimatedKinetics.defaultBlockElement(PartialModelRegister.DieCastingCogwheel)
                .rotateBlock(0, angle, 0).scale(MODEL_SCALE).render(graphics);

        poses.pushPose();
        poses.translate(0, DieCastingMachineRenderer.POLE_BASE_Y * MODEL_SCALE, 0);
        AnimatedKinetics.defaultBlockElement(PartialModelRegister.DieCastingPole)
                .scale(MODEL_SCALE).render(graphics);
        poses.popPose();
        AnimatedKinetics.defaultBlockElement(PartialModelRegister.DieCastingHead)
                .atLocal(0, DieCastingMachineRenderer.HEAD_ATTACHMENT_Y, 0).scale(MODEL_SCALE).render(graphics);
        poses.popPose();
    }

    private static void positionBlock(PoseStack poses, int y) {
        poses.translate(MACHINE_X, y, 200);
        poses.mulPose(Axis.XP.rotationDegrees(-15.5F));
        poses.mulPose(Axis.YP.rotationDegrees(22.5F));
        float half = MODEL_SCALE / 2;
        poses.translate(-half, half, -half);
    }
}
