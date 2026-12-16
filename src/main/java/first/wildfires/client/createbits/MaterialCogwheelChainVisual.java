package first.wildfires.client.createbits;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.SingleAxisRotatingVisual;
import com.simibubi.create.foundation.render.AllInstanceTypes;
import dev.engine_room.flywheel.api.model.Model;
import dev.engine_room.flywheel.api.visual.TickableVisual;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import net.minecraft.world.level.block.state.BlockState;

/** A block entity's model can arrive before its material tag. Rebind the same rotating instance once it does. */
public final class MaterialCogwheelChainVisual extends SingleAxisRotatingVisual<KineticBlockEntity> {
    private final KineticBlockEntity gearEntity;
    private final Model nativeModel;
    private Model currentModel;
    private BlockState currentSource;

    public MaterialCogwheelChainVisual(VisualizationContext context, KineticBlockEntity gear, float partialTick, Model nativeModel) {
        this(context, gear, partialTick, nativeModel, model(gear, nativeModel));
    }

    private MaterialCogwheelChainVisual(VisualizationContext context, KineticBlockEntity gear, float partialTick,
                                         Model nativeModel, Model initial) {
        super(context, gear, partialTick, initial);
        this.gearEntity = gear;
        this.nativeModel = nativeModel;
        this.currentModel = initial;
        this.currentSource = GearChainRenderMaterials.gear(gear, true);
    }

    @Override
    public void tick(TickableVisual.Context context) {
        BlockState source = GearChainRenderMaterials.gear(gearEntity, true);
        if (source != currentSource) {
            Model wanted = GearChainRenderMaterials.kineticModel(source, nativeModel);
            if (wanted != currentModel) {
                instancerProvider().instancer(AllInstanceTypes.ROTATING, wanted).stealInstance(rotatingModel);
                currentModel = wanted;
                rotatingModel.setChanged();
            }
            currentSource = source;
        }
        super.tick(context);
    }

    private static Model model(KineticBlockEntity entity, Model fallback) {
        return GearChainRenderMaterials.kineticModel(GearChainRenderMaterials.gear(entity, true), fallback);
    }
}
