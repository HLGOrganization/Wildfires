package first.wildfires.mixin.minecraft;

import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.SynchedEntityData.DataValue;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

@Mixin(SynchedEntityData.class)
abstract class PlayerSkinOverlayMixin {
    @Shadow @Final private Entity entity;
    @Shadow @Final private Int2ObjectMap<SynchedEntityData.DataItem<?>> itemsById;
    @Unique private static WeakReference<ClientLevel> wildfires$shiftedWorld = new WeakReference<>(null);
    @Unique private static int wildfires$treeSlot = -1;

    // Some dedicated servers allocate FallingTrees' tag before the vanilla Player keys.
    // In this pack the client allocates it after them. Only rotate a verified layout.
    @ModifyVariable(method = "assignValues", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private List<DataValue<?>> wildfires$alignPlayerData(List<DataValue<?>> values) {
        if (!(entity instanceof Player) || !(entity.level() instanceof ClientLevel level)
                || Minecraft.getInstance().hasSingleplayerServer() || values.isEmpty()) return values;
        if (wildfires$shiftedWorld.get() != level) {
            boolean mismatch = false;
            for (DataValue<?> value : values) {
                int id = value.id();
                if ((id == 19 && value.value() instanceof net.minecraft.nbt.CompoundTag tag && tag.contains("invertCrouchMining"))
                        || (id == 21 && value.serializer() == EntityDataSerializers.INT)
                        || (id == 32 && value.serializer() == EntityDataSerializers.ITEM_STACK)
                        || (id == 22 && value.value() instanceof Byte mask && mask > 1)) {
                    mismatch = true;
                    break;
                }
            }
            if (!mismatch || !wildfires$matches(19, EntityDataSerializers.FLOAT)
                    || !wildfires$matches(20, EntityDataSerializers.INT)
                    || !wildfires$matches(21, EntityDataSerializers.BYTE)
                    || !wildfires$matches(22, EntityDataSerializers.BYTE)
                    || !wildfires$matches(31, EntityDataSerializers.ITEM_STACK)
                    || !wildfires$matches(32, EntityDataSerializers.BOOLEAN)) return values;
            if (wildfires$treeSlot < 0) wildfires$treeSlot = wildfires$findTreeSlot();
            if (wildfires$treeSlot <= 32 || !wildfires$matches(wildfires$treeSlot, EntityDataSerializers.COMPOUND_TAG)) return values;
        }
        ArrayList<DataValue<?>> mapped = null;
        for (int i = 0; i < values.size(); i++) {
            DataValue<?> value = values.get(i);
            int id = value.id();
            if (id < 19 || id > wildfires$treeSlot) continue;
            int target = id == 19 ? wildfires$treeSlot : id - 1;
            // Never drop unknown entries or force an incompatible value into a field.
            if (!wildfires$matches(target, value.serializer())) return values;
            if (mapped == null) mapped = new ArrayList<>(values);
            mapped.set(i, wildfires$move(target, value));
        }
        if (mapped == null) return values;
        if (wildfires$shiftedWorld.get() != level) {
            wildfires$shiftedWorld = new WeakReference<>(level);
            LogUtils.getLogger().info("Wildfires aligned remote FallingTrees player data 19 -> {}, skin 22 -> 21", wildfires$treeSlot);
        }
        return mapped;
    }

    @Unique private boolean wildfires$matches(int id, EntityDataSerializer<?> type) {
        var item = itemsById.get(id);
        return item != null && item.getAccessor().getSerializer() == type;
    }

    @Unique private static int wildfires$findTreeSlot() {
        try {
            Object key = Class.forName("me.pandamods.fallingtrees.FallingTrees").getField("PLAYER_CLIENT_CONFIG").get(null);
            return key instanceof EntityDataAccessor<?> accessor ? accessor.getId() : 0;
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return 0;
        }
    }

    @Unique private static <T> DataValue<T> wildfires$move(int id, DataValue<T> value) {
        return new DataValue<>(id, value.serializer(), value.value());
    }
}
