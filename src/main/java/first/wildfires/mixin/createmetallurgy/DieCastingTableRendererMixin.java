package first.wildfires.mixin.createmetallurgy;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import first.wildfires.kinetic.diecasting.DieCastingMachineRenderer;
import first.wildfires.kinetic.diecasting.DieCastingTableAccess;
import fr.lucreeper74.createmetallurgy.content.blocks.casting.CastingBlock;
import fr.lucreeper74.createmetallurgy.content.blocks.casting.CastingBlockEntity;
import fr.lucreeper74.createmetallurgy.content.blocks.casting.CastingBlockRenderer;
import net.dries007.tfc.common.items.JarItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.data.ModelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "fr.lucreeper74.createmetallurgy.content.blocks.casting.CastingBlockRenderer", remap = false)
public abstract class DieCastingTableRendererMixin {
    @Unique
    private static final ResourceLocation WILDFIRES_EMPTY_JAR_MODEL =
            ResourceLocation.fromNamespaceAndPath("tfc", "block/jar/empty");
    private static final String RENDER_TABLE = "renderSafe(Lfr/lucreeper74/createmetallurgy/content/blocks/casting/"
            + "CastingBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V";
    private static final String RENDER_ITEM = "Lfr/lucreeper74/createmetallurgy/content/blocks/casting/"
            + "CastingBlockRenderer;renderItem(Lfr/lucreeper74/createmetallurgy/content/blocks/casting/CastingBlockEntity;"
            + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;"
            + "IILnet/minecraft/world/item/ItemStack;)V";

    // renderSafe draws the native preview, the result, then the installed mold.
    @WrapOperation(method = RENDER_TABLE, at = @At(value = "INVOKE", target = RENDER_ITEM, ordinal = 1), require = 1)
    private void wildfires$renderAboveLowerMold(CastingBlockRenderer renderer, CastingBlockEntity table,
                                                PoseStack poses, MultiBufferSource buffers,
                                                int light, int overlay, ItemStack stack, Operation<Void> original) {
        if (!(table instanceof DieCastingTableAccess access) || !access.wildfires$hasPressedResult()) {
            original.call(renderer, table, poses, buffers, light, overlay, stack);
            return;
        }
        Direction facing = table.getBlockState().getValue(CastingBlock.FACING);
        double offset = 3.0 / 16.0;
        Minecraft minecraft = Minecraft.getInstance();
        BlockRenderDispatcher blocks = minecraft.getBlockRenderer();
        JarItem jar = stack.getItem() instanceof JarItem jarItem ? jarItem : null;
        boolean emptyJar = jar != null && WILDFIRES_EMPTY_JAR_MODEL.equals(jar.getModel());
        if (jar != null && !emptyJar) {
            BakedModel model = minecraft.getModelManager().getModel(jar.getModel());
            if (model != minecraft.getModelManager().getMissingModel()) {
                poses.pushPose();
                wildfires$positionBlockResult(poses, facing);
                // TFC places this model in a corner of its multi-jar block.
                poses.translate(-3.5 / 16.0, 0, -3.5 / 16.0);
                RenderType layer = RenderType.translucent();
                blocks.getModelRenderer().renderModel(poses.last(), buffers.getBuffer(layer), null, model,
                        1.0F, 1.0F, 1.0F, light, overlay, ModelData.EMPTY, layer);
                poses.popPose();
                return;
            }
        }
        if (stack.getItem() instanceof BlockItem blockItem) {
            BlockState state = blockItem.getBlock().defaultBlockState();
            if (state.getRenderShape() == RenderShape.MODEL
                    && blocks.getBlockModel(state) != minecraft.getModelManager().getMissingModel()) {
                poses.pushPose();
                wildfires$positionBlockResult(poses, facing);
                poses.scale(0.375F, 0.375F, 0.375F);
                poses.translate(-0.5, 0, -0.5);
                blocks.renderSingleBlock(state, poses, buffers, light, overlay, ModelData.EMPTY, null);
                poses.popPose();
                return;
            }
        }

        double setback = emptyJar ? 2.0 / 16.0 : 0.0;
        poses.pushPose();
        poses.translate(0.5 - setback * facing.getStepX(), 0, 0.5 - setback * facing.getStepZ());
        poses.mulPose(Axis.YP.rotationDegrees(180.0F));
        poses.translate(-0.5 - offset * facing.getStepX(), offset, -0.5 - offset * facing.getStepZ());
        original.call(renderer, table, poses, buffers, light, overlay, stack);
        poses.popPose();
    }

    @Unique
    private static void wildfires$positionBlockResult(PoseStack poses, Direction facing) {
        poses.translate(0.5, 1.0 + 0.5 / 16.0, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(270.0F - facing.toYRot()));
    }

    @WrapOperation(method = RENDER_TABLE, at = @At(value = "INVOKE", target = RENDER_ITEM, ordinal = 2), require = 1)
    private void wildfires$renderLowerHalfMold(CastingBlockRenderer renderer, CastingBlockEntity table,
                                               PoseStack poses, MultiBufferSource buffers,
                                               int light, int overlay, ItemStack stack, Operation<Void> original) {
        if (!DieCastingTableAccess.isCastingTable(table) || !DieCastingMachineRenderer.isGraphiteHalfMold(stack)) {
            original.call(renderer, table, poses, buffers, light, overlay, stack);
            return;
        }
        Direction facing = table.getBlockState().getValue(CastingBlock.FACING);
        DieCastingMachineRenderer.renderGraphiteHalfMold(Minecraft.getInstance().getItemRenderer(), stack, facing,
                1.0F, false, poses, buffers, table.getLevel(), light, overlay);
    }
}
