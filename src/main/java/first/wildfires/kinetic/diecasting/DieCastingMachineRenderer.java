package first.wildfires.kinetic.diecasting;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.registries.ForgeRegistries;

public final class DieCastingMachineRenderer extends KineticBlockEntityRenderer<DieCastingMachineBlockEntity> {

    private static final ResourceLocation CASTING_TABLE = new ResourceLocation("createmetallurgy", "casting_table");
    private static final float POLE_BASE_Y = 7.0F / 16.0F;
    private static final float POLE_LENGTH = 2.0F - POLE_BASE_Y;
    private static final float MOLD_SCALE = 0.75F;
    private final ItemRenderer itemRenderer;

    public DieCastingMachineRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
        itemRenderer = context.getItemRenderer();
    }

    @Override
    public boolean shouldRenderOffScreen(DieCastingMachineBlockEntity machine) {
        return true;
    }

    @Override
    protected void renderSafe(DieCastingMachineBlockEntity machine, float partialTicks, PoseStack poses,
                              MultiBufferSource buffers, int light, int overlay) {
        BlockState state = machine.getBlockState();
        VertexConsumer solid = buffers.getBuffer(RenderType.solid());
        standardKineticRotationTransform(CachedBuffers.partial(AllPartialModels.SHAFTLESS_COGWHEEL, state), machine, light)
                .renderInto(poses, solid);
        standardKineticRotationTransform(
                CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state, Direction.UP), machine, light)
                .renderInto(poses, solid);

        float stroke = machine.getHeadOffset(partialTicks);
        int headLight = light;
        Level level = machine.getLevel();
        if (level != null) {
            headLight = LevelRenderer.getLightColor(level, machine.getBlockPos().below(stroke < 0.75F ? 1 : 2));
        }
        float poleEnd = 0.5F - stroke;

        // Keep the upper endpoint in the housing while the lower end follows the tool.
        poses.pushPose();
        poses.translate(0, poleEnd, 0);
        poses.scale(1, (0.875F - poleEnd) / POLE_LENGTH, 1);
        poses.translate(0, -POLE_BASE_Y, 0);
        CachedBuffers.partial(AllPartialModels.MECHANICAL_MIXER_POLE, state).light(headLight).renderInto(poses, solid);
        poses.popPose();

        ItemStack mold = machine.getUpperMold();
        if (mold.isEmpty()) {
            poses.pushPose();
            poses.translate(0, poleEnd - POLE_BASE_Y, 0);
            CachedBuffers.partial(AllPartialModels.MECHANICAL_MIXER_HEAD, state)
                    .light(headLight).renderInto(poses, buffers.getBuffer(RenderType.cutoutMipped()));
            poses.popPose();
            return;
        }
        renderMold(machine, mold, poleEnd, poses, buffers, headLight, overlay);
    }

    private void renderMold(DieCastingMachineBlockEntity machine, ItemStack mold, float poleEnd,
                            PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        Direction facing = Direction.SOUTH;
        Level level = machine.getLevel();
        if (level != null) {
            BlockPos table = machine.getBlockPos().below(2);
            if (level.hasChunkAt(table)) {
                BlockState tableState = level.getBlockState(table);
                if (CASTING_TABLE.equals(ForgeRegistries.BLOCKS.getKey(tableState.getBlock()))
                        && tableState.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                    facing = tableState.getValue(BlockStateProperties.HORIZONTAL_FACING);
                }
            }
        }

        if (isGraphiteHalfMold(mold)) {
            renderGraphiteHalfMold(itemRenderer, mold, facing, poleEnd, true, poses, buffers, level, light, overlay);
            return;
        }

        poses.pushPose();
        poses.translate(0.5, poleEnd - 7.0F / 32.0F, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        poses.mulPose(Axis.XP.rotationDegrees(180));
        poses.scale(0.5F, 0.5F, 0.5F);
        itemRenderer.renderStatic(mold, ItemDisplayContext.NONE, light, overlay, poses, buffers, level, 0);
        poses.popPose();
    }

    public static boolean isGraphiteHalfMold(ItemStack mold) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(mold.getItem());
        if (id == null || !id.getNamespace().equals("kubejs")) {
            return false;
        }
        return switch (id.getPath()) {
            case "graphite_bottle_mold_half", "graphite_jar_mold_half",
                    "graphite_wine_bottle_mold_half", "graphite_lampshade_mold_half" -> true;
            default -> false;
        };
    }

    public static void renderGraphiteHalfMold(ItemRenderer renderer, ItemStack mold, Direction facing,
                                              float surfaceY, boolean upper, PoseStack poses,
                                              MultiBufferSource buffers, Level level, int light, int overlay) {
        // Shared mesh bounds: Y 5.15..9.15, Z 8..24. Align the plate to the pole or the rim to the tabletop.
        float topOffset = (upper ? 8.0F - 5.15F : 9.15F - 8.0F) * MOLD_SCALE / 16.0F;
        poses.pushPose();
        poses.translate(0.5, surfaceY - topOffset, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        if (upper) {
            poses.mulPose(Axis.XP.rotationDegrees(180));
        }
        poses.scale(MOLD_SCALE, MOLD_SCALE, MOLD_SCALE);
        poses.translate(0, 0, -0.5);
        renderer.renderStatic(mold, ItemDisplayContext.NONE, light, overlay, poses, buffers, level, 0);
        poses.popPose();
    }
}
