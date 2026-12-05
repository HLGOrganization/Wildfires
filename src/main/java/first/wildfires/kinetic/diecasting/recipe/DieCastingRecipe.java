package first.wildfires.kinetic.diecasting.recipe;

import com.simibubi.create.foundation.fluid.FluidIngredient;
import first.wildfires.register.DieCastingRegister;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraftforge.fluids.FluidStack;

import java.util.Objects;
import javax.annotation.Nullable;

public final class DieCastingRecipe implements Recipe<Container> {
    private final ResourceLocation id;
    private final Ingredient upperMold;
    private final Ingredient lowerMold;
    @Nullable private final FluidIngredient fluid;
    private final ItemStack result;
    private final int processingTime;
    private final boolean requiresVacuum;
    private final boolean consumesLower;

    public DieCastingRecipe(ResourceLocation id, Ingredient upperMold, Ingredient lowerMold,
                            @Nullable FluidIngredient fluid, ItemStack result, int processingTime, boolean requiresVacuum,
                            boolean consumesLower) {
        this.id = Objects.requireNonNull(id, "id");
        if (upperMold == null || upperMold.isEmpty() || lowerMold == null || lowerMold.isEmpty()) {
            throw new IllegalArgumentException("Both mold ingredients must be nonempty");
        }
        if (fluid != null && fluid.getRequiredAmount() <= 0) {
            throw new IllegalArgumentException("Fluid amount must be positive");
        }
        if (result == null || result.isEmpty() || result.getCount() > Byte.MAX_VALUE) {
            throw new IllegalArgumentException("Result must contain between 1 and 127 items");
        }
        if (processingTime <= 0) {
            throw new IllegalArgumentException("Processing time must be positive");
        }
        this.upperMold = upperMold;
        this.lowerMold = lowerMold;
        this.fluid = fluid;
        this.result = result.copy();
        this.processingTime = processingTime;
        this.requiresVacuum = requiresVacuum;
        this.consumesLower = consumesLower;
    }

    public boolean matchesUpperMold(ItemStack upper) {
        return !upper.isEmpty() && upperMold.test(upper);
    }

    public boolean matchesMolds(ItemStack upper, ItemStack lower) {
        return matchesUpperMold(upper) && !lower.isEmpty() && lowerMold.test(lower);
    }

    public Ingredient upperMold() {
        return upperMold;
    }

    public Ingredient lowerMold() {
        return lowerMold;
    }

    @Nullable
    public FluidIngredient fluid() {
        return fluid;
    }

    public int requiredFluidAmount() {
        return fluid == null ? 0 : fluid.getRequiredAmount();
    }

    public boolean matchesFluid(FluidStack stack) {
        // Create's NBT matcher can attach an empty tag to the passed stack.
        return fluid == null ? stack.isEmpty() : !stack.isEmpty() && fluid.test(stack.copy());
    }

    public int processingTime() {
        return processingTime;
    }

    public boolean requiresVacuum() {
        return requiresVacuum;
    }

    public boolean consumesLower() {
        return consumesLower;
    }

    public ItemStack createResult() {
        return result.copy();
    }

    @Override
    public boolean matches(Container container, Level level) {
        return container.getContainerSize() >= 2 && matchesMolds(container.getItem(0), container.getItem(1));
    }

    @Override
    public ItemStack assemble(Container container, RegistryAccess registryAccess) {
        return createResult();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return false;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        return NonNullList.of(Ingredient.EMPTY, upperMold, lowerMold);
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registryAccess) {
        return createResult();
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return DieCastingRegister.RECIPE_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return DieCastingRegister.RECIPE_TYPE.get();
    }
}
