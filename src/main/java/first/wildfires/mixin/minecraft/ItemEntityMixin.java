package first.wildfires.mixin.minecraft;

import first.wildfires.api.customEvent.ItemEntityTickEvent;
import first.wildfires.compat.create.FanItemHeatSync;
import first.wildfires.utils.WildfiresUtil;
import net.minecraft.world.entity.item.ItemEntity;
import first.wildfires.register.SoundRegister;
import net.dries007.tfc.common.items.TFCItems;
import net.dries007.tfc.util.Metal;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import java.util.function.Predicate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
public class ItemEntityMixin {
    @Unique private boolean wildfires$steel;
    @Unique private boolean wildfires$airborne;

    // setItem also runs when loading an item from disk. Never scan other entities for sound.
    @Inject(method = "setItem", at = @At("RETURN"))
    private void wildfires$classify(ItemStack stack, CallbackInfo ci) {
        ItemEntity self = (ItemEntity) (Object) this;
        if (self.level().isClientSide) return;
        wildfires$steel = !stack.isEmpty() && stack.is(TFCItems.METAL_ITEMS.get(Metal.Default.STEEL)
                .get(Metal.ItemType.ROD).get());
        if (!wildfires$steel) wildfires$airborne = false;
    }

    // Reject unlike items before building the candidate list. Keep vanilla ownership,
    // stack limits, NBT and Forge capability checks for every possible match.
    @ModifyArg(method = "mergeWithNeighbours", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),
            index = 2, require = 0)
    private Predicate<ItemEntity> wildfires$matchingItems(Predicate<ItemEntity> vanilla) {
        var item = ((ItemEntity) (Object) this).getItem().getItem();
        return other -> other.getItem().is(item) && vanilla.test(other);
    }

    @Inject(
            method = "tick",
            at = @At("HEAD")
    )
    private void tickHead(CallbackInfo ci) {
        ItemEntity itemEntity = (ItemEntity) (Object) this;
        if (wildfires$steel && !itemEntity.onGround()) wildfires$airborne = true;
        ItemEntityTickEvent.Pre event = new ItemEntityTickEvent.Pre(itemEntity);
        WildfiresUtil.post(event);
    }

    @Inject(
            method = "tick",
            at = @At("TAIL")
    )
    private void tickTail(CallbackInfo ci) {
        ItemEntity itemEntity = (ItemEntity) (Object) this;
        ItemEntityTickEvent.Post event = new ItemEntityTickEvent.Post(itemEntity);
        WildfiresUtil.post(event);
        if (wildfires$steel && wildfires$airborne && itemEntity.onGround()) {
            wildfires$airborne = false;
            if (itemEntity.isAlive() && !itemEntity.getItem().isEmpty() && itemEntity.getItem().is(
                    TFCItems.METAL_ITEMS.get(Metal.Default.STEEL).get(Metal.ItemType.ROD).get())) {
                WildfiresUtil.playSound(itemEntity.level(), itemEntity.blockPosition(),
                        SoundRegister.MetalPipe.get(), SoundSource.BLOCKS);
            }
        }
        FanItemHeatSync.tick(itemEntity);
    }

}
