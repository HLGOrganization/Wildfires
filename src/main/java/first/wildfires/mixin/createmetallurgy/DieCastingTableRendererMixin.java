package first.wildfires.mixin.createmetallurgy;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import first.wildfires.kinetic.diecasting.DieCastingMachineRenderer;
import first.wildfires.kinetic.diecasting.DieCastingTableAccess;
import fr.lucreeper74.createmetallurgy.content.blocks.casting.CastingBlock;
import fr.lucreeper74.createmetallurgy.content.blocks.casting.CastingBlockEntity;
import fr.lucreeper74.createmetallurgy.content.blocks.casting.CastingBlockRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "fr.lucreeper74.createmetallurgy.content.blocks.casting.CastingBlockRenderer", remap = false)
public abstract class DieCastingTableRendererMixin {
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
        poses.pushPose();
        poses.translate(-offset * facing.getStepX(), offset, -offset * facing.getStepZ());
        original.call(renderer, table, poses, buffers, light, overlay, stack);
        poses.popPose();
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
