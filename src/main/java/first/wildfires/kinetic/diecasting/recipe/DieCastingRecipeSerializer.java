package first.wildfires.kinetic.diecasting.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonSyntaxException;
import com.simibubi.create.foundation.fluid.FluidIngredient;
import io.netty.handler.codec.DecoderException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.common.crafting.CraftingHelper;

public final class DieCastingRecipeSerializer implements RecipeSerializer<DieCastingRecipe> {
    @Override
    public DieCastingRecipe fromJson(ResourceLocation id, JsonObject json) {
        try {
            Ingredient upper = Ingredient.fromJson(json.get("upper_mold"), false);
            Ingredient lower = Ingredient.fromJson(json.get("lower_mold"), false);

            FluidIngredient fluid = null;
            if (json.has("fluid")) {
                JsonObject fluidJson = GsonHelper.getAsJsonObject(json, "fluid");
                if (fluidJson.has("fluid") == fluidJson.has("fluidTag")) {
                    throw new JsonSyntaxException("Expected exactly one of fluid.fluid or fluid.fluidTag");
                }
                readPositiveInt(fluidJson, "amount");
                fluid = FluidIngredient.deserialize(fluidJson);
            }

            JsonObject resultJson = GsonHelper.getAsJsonObject(json, "result");
            if (resultJson.has("count") && readPositiveInt(resultJson, "count") > Byte.MAX_VALUE) {
                throw new JsonSyntaxException("result.count cannot exceed 127");
            }
            ItemStack result = CraftingHelper.getItemStack(resultJson, true, true);
            return new DieCastingRecipe(id, upper, lower, fluid, result, readPositiveInt(json, "processing_time"),
                    readOptionalBoolean(json, "requires_vacuum"), readOptionalBoolean(json, "consume_lower"));
        } catch (JsonParseException | IllegalArgumentException e) {
            throw new JsonSyntaxException("Invalid die casting recipe " + id + ": " + e.getMessage(), e);
        }
    }

    @Override
    public DieCastingRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
        Ingredient upper = Ingredient.fromNetwork(buffer);
        Ingredient lower = Ingredient.fromNetwork(buffer);
        FluidIngredient fluid = buffer.readBoolean() ? FluidIngredient.read(buffer) : null;
        CompoundTag resultTag = buffer.readNbt();
        ItemStack result = resultTag == null ? ItemStack.EMPTY : ItemStack.of(resultTag);
        int time = buffer.readVarInt();
        int flags = buffer.readUnsignedByte();
        try {
            return new DieCastingRecipe(id, upper, lower, fluid, result, time, (flags & 1) != 0, (flags & 2) != 0);
        } catch (IllegalArgumentException e) {
            throw new DecoderException("Invalid die casting recipe " + id, e);
        }
    }

    @Override
    public void toNetwork(FriendlyByteBuf buffer, DieCastingRecipe recipe) {
        recipe.upperMold().toNetwork(buffer);
        recipe.lowerMold().toNetwork(buffer);
        FluidIngredient fluid = recipe.fluid();
        buffer.writeBoolean(fluid != null);
        if (fluid != null) {
            fluid.write(buffer);
        }
        // The full stack tag keeps recipe NBT, even for items that omit it from inventory sync.
        buffer.writeNbt(recipe.createResult().save(new CompoundTag()));
        buffer.writeVarInt(recipe.processingTime());
        buffer.writeByte((recipe.requiresVacuum() ? 1 : 0) | (recipe.consumesLower() ? 2 : 0));
    }

    private static boolean readOptionalBoolean(JsonObject json, String key) {
        JsonElement value = json.get(key);
        if (value == null) {
            return false;
        }
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
            throw new JsonSyntaxException("Expected a boolean for " + key);
        }
        return value.getAsBoolean();
    }

    private static int readPositiveInt(JsonObject json, String key) {
        JsonElement value = json.get(key);
        if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
            try {
                int number = value.getAsBigDecimal().intValueExact();
                if (number > 0) {
                    return number;
                }
            } catch (ArithmeticException | NumberFormatException ignored) {
                // Reject fractional values and integers outside the int range.
            }
        }
        throw new JsonSyntaxException("Expected a positive integer for " + key);
    }
}
