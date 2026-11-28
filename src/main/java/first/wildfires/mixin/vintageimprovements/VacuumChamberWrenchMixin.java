package first.wildfires.mixin.vintageimprovements;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import first.wildfires.kinetic.diecasting.DieCastingMachineBlockEntity;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.negodya1.vintageimprovements.content.kinetics.vacuum_chamber.VacuumChamberBlock", remap = false)
public abstract class VacuumChamberWrenchMixin {
    @ModifyExpressionValue(method = "onWrenched", at = @At(value = "FIELD",
            target = "Lcom/negodya1/vintageimprovements/content/kinetics/vacuum_chamber/VacuumChamberBlockEntity;runningTicks:I",
            opcode = Opcodes.GETFIELD), require = 1)
    private int wildfires$allowModeChangeWhileDrivingPress(int ticks, BlockState state, UseOnContext context) {
        return DieCastingMachineBlockEntity.isBelowCompressor(context.getLevel(), context.getClickedPos()) ? 0 : ticks;
    }
}
