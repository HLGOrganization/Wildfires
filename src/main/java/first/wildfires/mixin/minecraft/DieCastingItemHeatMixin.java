package first.wildfires.mixin.minecraft;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import first.wildfires.client.bloomery.HotBloomRenderer;
import first.wildfires.client.diecasting.HotGlassRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemRenderer.class)
public abstract class DieCastingItemHeatMixin {
    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/ItemRenderer;renderModelLists(Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/world/item/ItemStack;IILcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;)V"), require = 1)
    private void wildfires$renderHotCastGlass(ItemRenderer renderer, BakedModel model, ItemStack stack,
                                              int light, int overlay, PoseStack poses, VertexConsumer vertices,
                                              Operation<Void> original, @Local(argsOnly = true) MultiBufferSource buffers,
                                              @Local(ordinal = 0) RenderType baseType) {
        original.call(renderer, model, stack, light, overlay, poses, HotGlassRenderer.apply(stack, buffers, vertices));
        HotBloomRenderer.Layer layer = HotBloomRenderer.getLayer(stack, buffers, baseType);
        if (layer != null) {
            original.call(renderer, layer.model(), stack, light, overlay, poses, layer.vertices());
        }
    }
}
