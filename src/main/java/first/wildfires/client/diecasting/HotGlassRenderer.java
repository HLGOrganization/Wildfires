package first.wildfires.client.diecasting;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import first.wildfires.Wildfires;
import net.dries007.tfc.common.capabilities.heat.HeatCapability;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.model.pipeline.VertexConsumerWrapper;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;

@Mod.EventBusSubscriber(modid = Wildfires.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class HotGlassRenderer extends RenderType {
    private static final TagKey<Item> PRODUCTS = TagKey.create(Registries.ITEM, Wildfires.rl("die_casting_glass"));
    private static final ResourceLocation MOLTEN_GLASS_SPRITE =
            ResourceLocation.fromNamespaceAndPath("kubejs", "fluid/glass/molten_glass_still");
    private static ShaderInstance shader;
    private static TextureAtlasSprite moltenGlassSprite;
    private static final RenderType HOT_GLASS = create("wildfires_hot_cast_glass", DefaultVertexFormat.NEW_ENTITY,
            VertexFormat.Mode.QUADS, 256, false, true, CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> shader))
                    .setTextureState(new TextureStateShard(TextureAtlas.LOCATION_BLOCKS, false, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setLightmapState(LIGHTMAP)
                    .setOverlayState(OVERLAY)
                    .createCompositeState(true));

    private HotGlassRenderer(String name, VertexFormat format, VertexFormat.Mode mode, int size,
                             boolean affectsCrumbling, boolean sortOnUpload, Runnable setup, Runnable clear) {
        super(name, format, mode, size, affectsCrumbling, sortOnUpload, setup, clear);
    }

    @SubscribeEvent
    public static void registerShader(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(), Wildfires.rl("hot_cast_glass"),
                DefaultVertexFormat.NEW_ENTITY), loaded -> {
                    shader = loaded;
                    moltenGlassSprite = null;
                });
    }

    public static VertexConsumer apply(ItemStack stack, MultiBufferSource buffers, VertexConsumer original) {
        if (shader == null || !stack.is(PRODUCTS)) {
            return original;
        }
        int strength = (int) (Mth.clamp(HeatCapability.getTemperature(stack) / 800.0F, 0.0F, 1.0F) * 164.0F);
        if (strength == 0) {
            return original;
        }
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
                .apply(MOLTEN_GLASS_SPRITE);
        if (sprite != moltenGlassSprite) {
            moltenGlassSprite = sprite;
            if (MissingTextureAtlasSprite.getLocation().equals(sprite.contents().name())) {
                shader.safeGetUniform("MoltenGlassUv").set(0.0F, 0.0F, 0.0F, 0.0F);
            } else {
                shader.safeGetUniform("MoltenGlassUv").set(sprite.getU0(), sprite.getV0(), sprite.getU1(), sprite.getV1());
            }
        }
        VertexConsumer heated = ItemRenderer.getFoilBufferDirect(buffers, HOT_GLASS, true, stack.hasFoil());
        // Carry heat separately from the sprite's opacity, which the shader samples from the item atlas.
        return new VertexConsumerWrapper(heated) {
            @Override
            public VertexConsumer color(int red, int green, int blue, int alpha) {
                return super.color(red, green, blue, strength);
            }
        };
    }
}
