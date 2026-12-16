package first.wildfires.mixin.createbits;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.SingleAxisRotatingVisual;
import dev.engine_room.flywheel.api.model.Model;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import first.wildfires.client.createbits.MaterialCogwheelChainVisual;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "com.kipti.bnb.registry.BnbBlockEntities", remap = false)
abstract class GearChainFlywheelMixin {
    @Redirect(method = "lambda$static$4", at = @At(value = "NEW",
            target = "(Ldev/engine_room/flywheel/api/visualization/VisualizationContext;Lcom/simibubi/create/content/kinetics/base/KineticBlockEntity;FLdev/engine_room/flywheel/api/model/Model;)Lcom/simibubi/create/content/kinetics/base/SingleAxisRotatingVisual;"))
    private static SingleAxisRotatingVisual<KineticBlockEntity> wildfires$useOriginalGear(
            VisualizationContext context, KineticBlockEntity gear, float partialTick, Model fallback) {
        return new MaterialCogwheelChainVisual(context, gear, partialTick, fallback);
    }
}
