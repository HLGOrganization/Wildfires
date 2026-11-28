package first.wildfires.mixin.vintageimprovements;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = "com.negodya1.vintageimprovements.content.kinetics.vacuum_chamber.VacuumChamberBlockEntity", remap = false)
public interface VacuumChamberModeAccessor {
    @Accessor(value = "mode", remap = false)
    boolean wildfires$isPressurizing();
}
