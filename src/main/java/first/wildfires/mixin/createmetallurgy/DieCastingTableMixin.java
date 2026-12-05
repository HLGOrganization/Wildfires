package first.wildfires.mixin.createmetallurgy;

import com.simibubi.create.foundation.item.SmartInventory;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import first.wildfires.kinetic.diecasting.DieCastingTableAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "fr.lucreeper74.createmetallurgy.content.blocks.casting.CastingBlockEntity", remap = false)
public abstract class DieCastingTableMixin implements DieCastingTableAccess {
    @Shadow public SmartInventory inv;
    @Shadow public SmartInventory moldInv;
    @Shadow public boolean running;
    @Shadow public abstract FluidTank getFluidTank();

    @Unique private boolean wildfires$pressedResult;

    @Override
    public ItemStack wildfires$lowerMold() {
        return moldInv.getStackInSlot(0);
    }

    @Override
    public FluidStack wildfires$fluid() {
        return getFluidTank().getFluid();
    }

    @Override
    public boolean wildfires$canPress() {
        return !running && inv.getStackInSlot(0).isEmpty();
    }

    @Override
    public boolean wildfires$hasPressedResult() {
        return wildfires$pressedResult && !inv.getStackInSlot(0).isEmpty();
    }

    @Override
    public void wildfires$finishPress(int amount, ItemStack result, boolean consumeLower) {
        ItemStack lower = wildfires$lowerMold();
        if (!wildfires$canPress() || amount < 0 || result.isEmpty() || lower.isEmpty()) {
            return;
        }
        FluidTank tank = getFluidTank();
        if (amount == 0 ? !tank.isEmpty() : tank.drain(amount, FluidAction.SIMULATE).getAmount() != amount) {
            return;
        }
        if (amount > 0) {
            // The native drain also resets the tank's capacity when it becomes empty.
            tank.drain(amount, FluidAction.EXECUTE);
        }
        if (consumeLower) {
            moldInv.setStackInSlot(0, lower.copyWithCount(lower.getCount() - 1));
        }
        wildfires$pressedResult = true;
        inv.setStackInSlot(0, result);
        ((SmartBlockEntity) (Object) this).notifyUpdate();
    }

    @Inject(method = "write", at = @At("RETURN"))
    private void wildfires$writePressedResult(CompoundTag tag, boolean clientPacket, CallbackInfo callback) {
        if (wildfires$hasPressedResult()) {
            tag.putBoolean("WildfiresPressedResult", true);
        }
    }

    @Inject(method = "read", at = @At("RETURN"))
    private void wildfires$readPressedResult(CompoundTag tag, boolean clientPacket, CallbackInfo callback) {
        wildfires$pressedResult = tag.getBoolean("WildfiresPressedResult");
    }

    @Inject(method = "applyRecipe", at = @At("HEAD"))
    private void wildfires$clearPressedResult(CallbackInfo callback) {
        wildfires$pressedResult = false;
    }

    @Inject(method = "getRequirementFromFluid", at = @At("HEAD"), cancellable = true)
    private void wildfires$allowPressFluid(FluidStack fluid, CallbackInfoReturnable<Integer> callback) {
        if (wildfires$canPress()) {
            int amount = DieCastingTableAccess.requiredAmount((BlockEntity) (Object) this, wildfires$lowerMold(), fluid);
            if (amount > 0) {
                callback.setReturnValue(amount);
            }
        }
    }

    @Inject(method = "updateCasting", at = @At("HEAD"), cancellable = true)
    private void wildfires$reservePressFluid(CallbackInfo callback) {
        if (wildfires$canPress() && DieCastingTableAccess.requiredAmount(
                (BlockEntity) (Object) this, wildfires$lowerMold(), wildfires$fluid()) > 0) {
            callback.cancel();
        }
    }
}
