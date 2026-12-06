package first.wildfires.client.bloomery;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import first.wildfires.Wildfires;
import net.dries007.tfc.common.capabilities.heat.HeatCapability;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.pipeline.VertexConsumerWrapper;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.Map;

@Mod.EventBusSubscriber(modid = Wildfires.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class HotBloomRenderer extends RenderType {
    private static final Map<ResourceLocation, ResourceLocation> OVERLAYS = Map.of(
            ResourceLocation.fromNamespaceAndPath("tfc", "raw_iron_bloom"), Wildfires.rl("item/hot_bloom/iron"),
            ResourceLocation.fromNamespaceAndPath("kubejs", "raw_nickel_bloom"), Wildfires.rl("item/hot_bloom/nickel"),
            ResourceLocation.fromNamespaceAndPath("kubejs", "raw_ferromanganese_bloom"), Wildfires.rl("item/hot_bloom/ferromanganese")
    );

    private static volatile Map<Item, BakedModel> bakedOverlays = Map.of();

    private static final RenderType HOT_BLOOM_LAYER = create("wildfires_hot_bloom", DefaultVertexFormat.NEW_ENTITY,
            VertexFormat.Mode.QUADS, 256, false, true, CompositeState.builder()
                    .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                    .setTextureState(new TextureStateShard(TextureAtlas.LOCATION_BLOCKS, false, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setLightmapState(LIGHTMAP)
                    .setOverlayState(OVERLAY)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    private HotBloomRenderer(String name, VertexFormat format, VertexFormat.Mode mode, int size,
                             boolean affectsCrumbling, boolean sortOnUpload, Runnable setup, Runnable clear) {
        super(name, format, mode, size, affectsCrumbling, sortOnUpload, setup, clear);
    }

    @SubscribeEvent
    public static void registerModels(ModelEvent.RegisterAdditional event) {
        OVERLAYS.values().forEach(event::register);
    }

    @SubscribeEvent
    public static void cacheModels(ModelEvent.BakingCompleted event) {
        var models = event.getModelManager();
        Map<Item, BakedModel> layers = new HashMap<>();
        OVERLAYS.forEach((itemId, modelId) -> {
            Item item = ForgeRegistries.ITEMS.getValue(itemId);
            BakedModel overlay = models.getModel(modelId);
            if (item != null && overlay != models.getMissingModel()) {
                layers.put(item, overlay);
            }
        });
        bakedOverlays = Map.copyOf(layers);
    }

    public static Layer getLayer(ItemStack stack, MultiBufferSource buffers, RenderType baseType) {
        BakedModel model = bakedOverlays.get(stack.getItem());
        if (model == null) {
            return null;
        }

        float temperature = HeatCapability.getTemperature(stack);
        float opacity = Mth.clamp((temperature - 600.0F) / (1100.0F - 600.0F), 0.0F, 1.0F);
        if (opacity <= 0.0F) {
            return null;
        }
        // Fixed item buffers otherwise flush after the custom translucent layer.
        if (buffers instanceof MultiBufferSource.BufferSource immediate) {
            immediate.endBatch(baseType);
        }
        VertexConsumer vertices = new VertexConsumerWrapper(buffers.getBuffer(HOT_BLOOM_LAYER)) {
            @Override
            public VertexConsumer color(int red, int green, int blue, int alpha) {
                return super.color(red, green, blue, Math.round(alpha * opacity));
            }
        };
        return new Layer(model, vertices);
    }

    public record Layer(BakedModel model, VertexConsumer vertices) {}
}
