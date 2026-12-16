package first.wildfires.mixin.immersiveengineering;

import first.wildfires.compat.create.WoodenCogBurnerTemperatures;
import first.wildfires.compat.firmalife.GreenhouseHeating;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Unique;
import net.dries007.tfc.common.capabilities.heat.HeatCapability;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Gives an Immersive Engineering furnace heater a gradual TFC heat output. */
@Pseudo
@Mixin(targets = "blusunrize.immersiveengineering.common.blocks.metal.FurnaceHeaterBlockEntity", remap = false)
public abstract class FurnaceHeaterTemperatureMixin {

    private static final float WILDFIRES_MAX_TEMPERATURE = 900.0F;
    private static final int WILDFIRES_ENERGY_PER_TICK = 8;

    @Unique private int wildfires$energyBeforeNativeTick;

    @Inject(method = "tickServer", at = @At("HEAD"), remap = false)
    private void wildfires$sampleNativeEnergy(CallbackInfo callback) {
        wildfires$energyBeforeNativeTick = wildfires$energy((BlockEntity) (Object) this);
    }

    @Inject(method = "tickServer", at = @At("TAIL"), remap = false)
    private void wildfires$provideTfcHeat(CallbackInfo callback) {
        BlockEntity blockEntity = (BlockEntity) (Object) this;
        Level level = blockEntity.getLevel();
        if (!(level instanceof ServerLevel server)) {
            return;
        }

        BlockPos position = blockEntity.getBlockPos();
        boolean hasTfcTarget = false;
        for (Direction direction : Direction.values()) {
            BlockPos targetPos = position.relative(direction);
            if (!level.hasChunkAt(targetPos)) continue;
            BlockEntity target = level.getBlockEntity(targetPos);
            if (target != null && target.getCapability(HeatCapability.BLOCK_CAPABILITY).isPresent()) {
                hasTfcTarget = true;
                break;
            }
        }
        boolean inRoom = GreenhouseHeating.isInside(server, position);
        // Retain the existing 8 FE/t TFC heat path and reuse it for standalone room heating.
        boolean nativeHeating = inRoom && wildfires$energy(blockEntity) < wildfires$energyBeforeNativeTick;
        boolean providingTfcHeat = hasTfcTarget
                && wildfires$consumeEnergy(blockEntity, WILDFIRES_ENERGY_PER_TICK);
        if (inRoom && (nativeHeating || providingTfcHeat || (!hasTfcTarget
                && wildfires$consumeEnergy(blockEntity, WILDFIRES_ENERGY_PER_TICK)))) {
            GreenhouseHeating.recordWork(server, blockEntity);
        }
        if (!providingTfcHeat) {
            WoodenCogBurnerTemperatures.graduallyApproach(blockEntity, 0.0F);
            return;
        }

        float temperature = WoodenCogBurnerTemperatures.graduallyApproach(
                blockEntity, WILDFIRES_MAX_TEMPERATURE);
        if (temperature <= 0.0F) {
            return;
        }

        for (Direction direction : Direction.values()) {
            BlockPos targetPos = position.relative(direction);
            if (level.hasChunkAt(targetPos)) HeatCapability.provideHeatTo(level, targetPos, temperature);
        }
    }

    /**
     * IE keeps this field public, but the mod is optional at compile time. Reflection keeps this
     * mixin safe when an instance of the target class is not available in a development pack.
     */
    private static int wildfires$energy(BlockEntity blockEntity) {
        return blockEntity.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY)
                .map(net.minecraftforge.energy.IEnergyStorage::getEnergyStored).orElse(0);
    }

    private static boolean wildfires$consumeEnergy(BlockEntity blockEntity, int amount) {
        try {
            Field field = blockEntity.getClass().getField("energyStorage");
            Object storage = field.get(blockEntity);
            Method getter = storage.getClass().getMethod("getEnergyStored");
            Object stored = getter.invoke(storage);
            if (!(stored instanceof Number number) || number.intValue() < amount) {
                return false;
            }
            Method extractor = storage.getClass().getMethod("extractEnergy", int.class, boolean.class);
            Object extracted = extractor.invoke(storage, amount, false);
            return extracted instanceof Number extractedNumber && extractedNumber.intValue() >= amount;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return false;
        }
    }
}
