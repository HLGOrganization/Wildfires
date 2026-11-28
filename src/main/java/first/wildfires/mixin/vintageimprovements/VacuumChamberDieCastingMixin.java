package first.wildfires.mixin.vintageimprovements;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import first.wildfires.kinetic.diecasting.DieCastingMachineBlockEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.negodya1.vintageimprovements.content.kinetics.vacuum_chamber.VacuumChamberBlockEntity", remap = false)
public abstract class VacuumChamberDieCastingMixin {
    @Shadow public boolean running;
    @Shadow public int runningTicks;
    @Shadow public int processingTicks;

    @Unique private boolean wildfires$linkedToPress;

    @Inject(method = "tick", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/processing/basin/BasinOperatingBlockEntity;tick()V",
            shift = At.Shift.AFTER), cancellable = true, require = 1)
    private void wildfires$runAboveDieCastingMachine(CallbackInfo ci) {
        KineticBlockEntity compressor = (KineticBlockEntity) (Object) this;
        Level level = compressor.getLevel();
        if (level == null) {
            return;
        }

        if (!DieCastingMachineBlockEntity.isBelowCompressor(level, compressor.getBlockPos())) {
            if (wildfires$linkedToPress) {
                wildfires$linkedToPress = false;
                running = false;
                runningTicks = 0;
                processingTicks = -1;
                if (!level.isClientSide) {
                    compressor.sendData();
                }
            }
            return;
        }

        boolean powered = compressor.getSpeed() != 0;
        boolean changed = !wildfires$linkedToPress || powered != running;
        wildfires$linkedToPress = true;
        if (changed) {
            running = powered;
            runningTicks = 0;
            processingTicks = -1;
        }
        // Native head animation lowers over twenty ticks. Hold it down without running a basin recipe.
        if (running && runningTicks < 20) {
            runningTicks++;
        }
        if (changed && !level.isClientSide) {
            compressor.sendData();
        }
        ci.cancel();
    }
}
