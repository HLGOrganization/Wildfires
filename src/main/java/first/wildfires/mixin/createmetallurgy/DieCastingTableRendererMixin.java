package first.wildfires.mixin.createmetallurgy;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import first.wildfires.kinetic.diecasting.DieCastingMachineRenderer;
import first.wildfires.kinetic.diecasting.DieCastingTableAccess;
import fr.lucreeper74.createmetallurgy.content.blocks.casting.CastingBlock;
import fr.lucreeper74.createmetallurgy.content.blocks.casting.CastingBlockEntity;
import fr.lucreeper74.createmetallurgy.content.blocks.casting.CastingBlockRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "fr.lucreeper74.createmetallurgy.content.blocks.casting.CastingBlockRenderer", remap = false)
public abstract class DieCastingTableRendererMixin {
    @Unique
    private static final ResourceLocation WILDFIRES_EMPTY_JAR =
            ResourceLocation.fromNamespaceAndPath("tfc", "empty_jar");
    private static final String RENDER_TABLE = "renderSafe(Lfr/lucreeper74/createmetallurgy/content/blocks/casting/"
            + "CastingBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V";
    private static final String RENDER_ITEM = "Lfr/lucreeper74/createmetallurgy/content/blocks/casting/"
            + "CastingBlockRenderer;renderItem(Lfr/lucreeper74/createmetallurgy/content/blocks/casting/CastingBlockEntity;"
            + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;"
            + "IILnet/minecraft/world/item/ItemStack;)V";

    @Unique private static final float WILDFIRES_TRAY_Y = 13.0F / 16.0F;
    @Unique private static final float WILDFIRES_FLAT_ITEM_SCALE = 0.75F;

    // renderSafe draws the native preview, the result, then the installed mold.
    @WrapOperation(method = RENDER_TABLE, at = @At(value = "INVOKE", target = RENDER_ITEM, ordinal = 1), require = 1)
    private void wildfires$renderPressedResult(CastingBlockRenderer renderer, CastingBlockEntity table,
                                                PoseStack poses, MultiBufferSource buffers,
                                                int light, int overlay, ItemStack stack, Operation<Void> original) {
        if (!(table instanceof DieCastingTableAccess access) || !access.wildfires$hasPressedResult() || stack.isEmpty()) {
            original.call(renderer, table, poses, buffers, light, overlay, stack);
            return;
        }
        Direction facing = table.getBlockState().getValue(CastingBlock.FACING);
        boolean emptyJar = WILDFIRES_EMPTY_JAR.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        double setback = emptyJar ? 2.0 / 16.0 : 0.0;
        if (!DieCastingTableAccess.isHalfMold(access.wildfires$lowerMold())) {
            wildfires$renderOnTray(table, facing, stack, setback, poses, buffers, light, overlay);
            return;
        }
        double offset = 3.0 / 16.0;
        poses.pushPose();
        poses.translate(0.5 - setback * facing.getStepX(), 0, 0.5 - setback * facing.getStepZ());
        poses.mulPose(Axis.YP.rotationDegrees(180.0F));
        poses.translate(-0.5 - offset * facing.getStepX(), offset, -0.5 - offset * facing.getStepZ());
        original.call(renderer, table, poses, buffers, light, overlay, stack);
        poses.popPose();
    }

    @Unique
    private static void wildfires$renderOnTray(CastingBlockEntity table, Direction facing, ItemStack stack,
                                              double setback, PoseStack poses, MultiBufferSource buffers,
                                              int light, int overlay) {
        ItemRenderer items = Minecraft.getInstance().getItemRenderer();
        BakedModel model = items.getModel(stack, table.getLevel(), null, 0);
        // Laying the item flat maps its model-space Z to height above the tray.
        float lift = (0.5F - wildfires$lowestModelZ(model)) * WILDFIRES_FLAT_ITEM_SCALE;
        poses.pushPose();
        poses.translate(0.5 - setback * facing.getStepX(), WILDFIRES_TRAY_Y + lift + 0.01F / 16.0F,
                0.5 - setback * facing.getStepZ());
        poses.mulPose(Axis.YP.rotationDegrees(180.0F - 90.0F * facing.get2DDataValue()));
        poses.mulPose(Axis.XP.rotationDegrees(-90.0F));
        poses.scale(WILDFIRES_FLAT_ITEM_SCALE, WILDFIRES_FLAT_ITEM_SCALE, WILDFIRES_FLAT_ITEM_SCALE);
        items.render(stack, ItemDisplayContext.NONE, false, poses, buffers, light, overlay, model);
        poses.popPose();
    }

    @Unique
    private static float wildfires$lowestModelZ(BakedModel model) {
        float lowest = Float.POSITIVE_INFINITY;
        RandomSource random = RandomSource.create();
        Direction[] sides = Direction.values();
        int stride = DefaultVertexFormat.BLOCK.getIntegerSize();
        for (int side = -1; side < sides.length; side++) {
            random.setSeed(42L);
            for (BakedQuad quad : model.getQuads(null, side < 0 ? null : sides[side], random)) {
                int[] vertices = quad.getVertices();
                for (int index = 2; index < vertices.length; index += stride) {
                    lowest = Math.min(lowest, Float.intBitsToFloat(vertices[index]));
                }
            }
        }
        return Float.isFinite(lowest) ? lowest : 7.5F / 16.0F;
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
