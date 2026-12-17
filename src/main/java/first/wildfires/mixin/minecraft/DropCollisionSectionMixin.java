package first.wildfires.mixin.minecraft;

import first.wildfires.compat.minecraft.DropCollisionBox;
import first.wildfires.compat.minecraft.DropCollisionIndex;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.AbortableIterationConsumer;
import net.minecraft.util.ClassInstanceMultiMap;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.EntitySection;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Iterator;

@Mixin(EntitySection.class)
public abstract class DropCollisionSectionMixin<T extends EntityAccess> {
    @Unique private DropCollisionIndex<T> wildfires$dropIndex;

    @Inject(method = "add", at = @At("RETURN"), require = 1)
    private void wildfires$added(T entity, CallbackInfo ci) {
        if (wildfires$dropIndex == null) {
            if (!DropCollisionBox.ENABLED || entity.getClass() != ItemEntity.class
                    || !(((ItemEntity) entity).level() instanceof ServerLevel)) return;
            wildfires$dropIndex = new DropCollisionIndex<>(ItemEntity.class);
        }
        wildfires$dropIndex.added(entity);
    }

    @Inject(method = "remove", at = @At("RETURN"), require = 1)
    private void wildfires$removed(T entity, CallbackInfoReturnable<Boolean> cir) {
        if (wildfires$dropIndex != null && cir.getReturnValueZ()) {
            wildfires$dropIndex.removed(entity);
            if (wildfires$dropIndex.empty()) wildfires$dropIndex = null;
        }
    }

    // Keep the original intersection tests, abort semantics and Forge multipart handling.
    @Redirect(method = "getEntities(Lnet/minecraft/world/phys/AABB;Lnet/minecraft/util/AbortableIterationConsumer;)Lnet/minecraft/util/AbortableIterationConsumer$Continuation;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ClassInstanceMultiMap;iterator()Ljava/util/Iterator;", remap = false),
            require = 1, allow = 1)
    private Iterator<T> wildfires$candidates(ClassInstanceMultiMap<T> storage, AABB box,
                                              AbortableIterationConsumer<T> consumer) {
        if (box instanceof DropCollisionBox.Search && wildfires$dropIndex != null) {
            return wildfires$dropIndex.candidates(storage);
        }
        return storage.iterator();
    }
}
