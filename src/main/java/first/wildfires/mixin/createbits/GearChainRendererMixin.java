package first.wildfires.mixin.createbits;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import first.wildfires.client.createbits.GearChainRenderMaterials;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.kipti.bnb.content.cogwheel_chain.block.CogwheelChainBlockEntityRenderer", remap = false)
abstract class GearChainRendererMixin extends KineticBlockEntityRenderer<KineticBlockEntity> {
    @Unique private static final ThreadLocal<ResourceLocation> wildfires$texture = new ThreadLocal<>();

    protected GearChainRendererMixin(BlockEntityRendererProvider.Context context) { super(context); }

    @Override
    protected SuperByteBuffer getRotatedModel(KineticBlockEntity be, BlockState chainState) {
        BlockState material = GearChainRenderMaterials.gear(be, false);
        if (material != null) {
            var partial = GearChainRenderMaterials.partial(material);
            if (GearChainRenderMaterials.partialModel(partial) != null) {
                Direction facing = switch (chainState.getValue(BlockStateProperties.AXIS)) {
                    case X -> Direction.EAST;
                    case Y -> Direction.UP;
                    case Z -> Direction.SOUTH;
                };
                return CachedBuffers.partialFacingVertical(partial, chainState, facing);
            }
            var neutral = GearChainRenderMaterials.gear(be, true);
            if (GearChainRenderMaterials.kineticModel(neutral, null) != null)
                return super.getRotatedModel(be, material);
        }
        // Even a mod with an unavailable model keeps the visible native cog rather than vanishing.
        return super.getRotatedModel(be, chainState);
    }

    @Inject(method = "renderSafe(Lcom/kipti/bnb/content/cogwheel_chain/block/CogwheelChainBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V", at = @At("HEAD"))
    private void wildfires$selectChainTexture(@Coerce KineticBlockEntity be, float partial, PoseStack pose,
                                              MultiBufferSource buffers, int light, int overlay, CallbackInfo ci) {
        wildfires$texture.set(GearChainRenderMaterials.chainTexture(be));
    }

    @Inject(method = "renderSafe(Lcom/kipti/bnb/content/cogwheel_chain/block/CogwheelChainBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V", at = @At("RETURN"))
    private void wildfires$clearChainTexture(CallbackInfo ci) { wildfires$texture.remove(); }

    @ModifyArg(method = "renderChainSlowerButWithoutGaps", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/foundation/render/RenderTypes;chain(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/renderer/RenderType;"), index = 0)
    private static ResourceLocation wildfires$closeChainTexture(ResourceLocation vanilla) {
        return wildfires$materialChainTexture(vanilla);
    }

    @ModifyArg(method = "renderChainFastButWithGaps", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/foundation/render/RenderTypes;chain(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/renderer/RenderType;"), index = 0)
    private static ResourceLocation wildfires$distantChainTexture(ResourceLocation vanilla) {
        return wildfires$materialChainTexture(vanilla);
    }

    @Unique
    private static ResourceLocation wildfires$materialChainTexture(ResourceLocation vanilla) {
        ResourceLocation texture = wildfires$texture.get();
        return texture == null ? vanilla : texture;
    }
}
