package first.wildfires.client.createbits;

import dev.engine_room.flywheel.api.model.Model;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import first.wildfires.compat.createbits.GearChainMaterial;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public final class GearChainRenderMaterials {
    private static final Map<Item, Optional<ResourceLocation>> CHAIN_TEXTURES = new HashMap<>();

    private GearChainRenderMaterials() {}

    public static BlockState gear(BlockEntity entity, boolean vertical) {
        if (!(entity instanceof GearChainMaterial material)) return null;
        BlockState original = material.wildfires$originalGear();
        if (original == null || !original.hasProperty(BlockStateProperties.AXIS)) return null;
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(original.getBlock());
        if (id == null || id.getNamespace().equals("bits_n_bobs")
                || (id.getNamespace().equals("create") && (id.getPath().equals("cogwheel") || id.getPath().equals("large_cogwheel"))))
            return null;
        return original.setValue(BlockStateProperties.AXIS, vertical ? Direction.Axis.Y
                : entity.getBlockState().getValue(BlockStateProperties.AXIS));
    }


    public static PartialModel partial(BlockState state) {
        if (state == null) return null;
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        if (id == null) return null;
        if (!id.getNamespace().equals("createcasing")) return null;
        String path = id.getPath();
        String large = "_large_cogwheel";
        String small = "_cogwheel";
        if (path.endsWith(large)) return EncasedModels.LARGE.get(path.substring(0, path.length() - large.length()));
        if (path.endsWith(small)) return EncasedModels.SMALL.get(path.substring(0, path.length() - small.length()));
        return null;
    }

    // Create Encased uses a registered animated partial, not the block-state placeholder.
    private static class EncasedModels {
        private static final Map<String, PartialModel> SMALL = read("COGS_MODELS");
        private static final Map<String, PartialModel> LARGE = read("LARGE_COGS_MODELS");

        @SuppressWarnings("unchecked")
        private static Map<String, PartialModel> read(String name) {
            try {
                var models = Class.forName("fr.iglee42.createcasing.registries.EncasedPartialModels");
                return (Map<String, PartialModel>) models.getField(name).get(null);
            } catch (ReflectiveOperationException | LinkageError ex) {
                return Map.of();
            }
        }
    }

    public static boolean visible(Model model) {
        if (model == null) return false;
        for (var configured : model.meshes())
            if (configured.mesh().vertexCount() > 0 && configured.mesh().indexCount() > 0) return true;
        return false;
    }

    public static Model partialModel(PartialModel partial) {
        if (partial == null || partial.get() == null
                || partial.get() == Minecraft.getInstance().getModelManager().getMissingModel()) return null;
        Model model = Models.partial(partial);
        return visible(model) ? model : null;
    }

    public static Model kineticModel(BlockState state, Model fallback) {
        if (state == null) return fallback;
        Model animated = partialModel(partial(state));
        if (animated != null) return animated;
        Model block = Models.block(state);
        return visible(block) ? block : fallback;
    }

    public static ResourceLocation chainTexture(BlockEntity entity) {
        return entity instanceof GearChainMaterial material ? chainTexture(material.wildfires$chainMaterial()) : null;
    }

    public static ResourceLocation chainTexture(Item item) {
        if (item == null || item == net.minecraft.world.item.Items.CHAIN) return null;
        return CHAIN_TEXTURES.computeIfAbsent(item, GearChainRenderMaterials::findTexture).orElse(null);
    }

    private static Optional<ResourceLocation> findTexture(Item item) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(item);
        if (id == null) return Optional.empty();
        // TFC's metal chains inherit minecraft:block/chain and use the very same UV layout.
        var texture = new ResourceLocation(id.getNamespace(), "textures/block/" + id.getPath() + ".png");
        return Minecraft.getInstance().getResourceManager().getResource(texture).isPresent()
                ? Optional.of(texture) : Optional.empty();
    }
}
