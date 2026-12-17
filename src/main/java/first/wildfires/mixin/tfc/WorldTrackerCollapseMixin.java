package first.wildfires.mixin.tfc;

import first.wildfires.compat.tfc.CollapseTicker;
import first.wildfires.compat.tfc.CollapseStarts;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.dries007.tfc.util.tracker.Collapse;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

@Pseudo
@Mixin(targets = "net.dries007.tfc.util.tracker.WorldTracker", remap = false)
public abstract class WorldTrackerCollapseMixin implements CollapseStarts.Owner {
    @Unique private final CollapseTicker.Window wildfires$window = new CollapseTicker.Window();
    @Unique private final CollapseStarts wildfires$pending = new CollapseStarts();

    @Override
    public CollapseStarts wildfires$starts() { return wildfires$pending; }

    @Inject(method = "serializeNBT()Lnet/minecraft/nbt/CompoundTag;", at = @At("RETURN"), require = 1)
    private void wildfires$saveStarts(CallbackInfoReturnable<CompoundTag> cir) {
        wildfires$pending.save(cir.getReturnValue());
    }

    @Inject(method = "deserializeNBT(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("RETURN"), require = 1)
    private void wildfires$loadStarts(CompoundTag tag, CallbackInfo ci) {
        wildfires$window.clear();
        wildfires$pending.load(tag);
    }


    @Shadow
    @Final
    private Level level;

    @Shadow @Final private List<Collapse> collapsesInProgress;

    @Unique
    private static final int WILDFIRES_MAX_COLLAPSES_PER_PASS = 4;

    /** Per-invocation state, keyed by the queue list so TFC's own {@code clear()} can find its entry. */
    @Unique
    private Map<List<BlockPos>, CollapseTicker.Deferred> wildfires$deferred;

    @Inject(method = "tick", at = @At("HEAD"), require = 1)
    private void wildfires$beginCollapseTick(CallbackInfo ci) {
        wildfires$window.clear();

        if (wildfires$deferred == null) {
            wildfires$deferred = CollapseTicker.newDeferrals();
        } else {
            CollapseTicker.finish(wildfires$deferred);
        }
    }

    // TFC 3.2.30 iterates collapses at offset 28 and positions at offset 65.
    @Redirect(method = "tick", at = @At(value = "INVOKE",
            target = "Ljava/util/List;iterator()Ljava/util/Iterator;", remap = false),
            require = 2, allow = 2)
    private Iterator<?> wildfires$nextBatch(List<?> list) {
        if (list instanceof CollapseTicker.Deferred queue) return queue.batch();
        if (list != collapsesInProgress) return list.iterator();
        List<Collapse> pending = collapsesInProgress;
        List<Collapse> batch = pending;
        if (pending.size() > WILDFIRES_MAX_COLLAPSES_PER_PASS) {
            // Rotate before TFC removes empty queues so no waiting entry is skipped.
            List<Collapse> prefix = pending.subList(0, WILDFIRES_MAX_COLLAPSES_PER_PASS);
            batch = new ArrayList<>(prefix);
            prefix.clear();
            pending.addAll(batch);
        }
        wildfires$window.clear();
        for (Collapse collapse : batch) {
            CollapseTicker.defer(collapse, wildfires$deferred);
        }
        return batch.iterator();
    }

    @Redirect(
            method = "tick",
            at = @At(value = "INVOKE", target = "Ljava/util/List;clear()V", remap = false),
            require = 1
    )
    private void wildfires$placeDeferredTail(List<BlockPos> queue) {
        if (wildfires$deferred == null || !CollapseTicker.placeTail(queue, wildfires$deferred)) {
            queue.clear();
        }
    }

    @Inject(method = "tick", at = @At("RETURN"), require = 1)
    private void wildfires$finishDeferredQueues(CallbackInfo ci) {
        if (wildfires$deferred != null) {
            CollapseTicker.finish(wildfires$deferred);
        }
        wildfires$pending.tick(level);
    }

    @Inject(method = "addCollapseData", at = @At("HEAD"), cancellable = true, require = 1)
    private void wildfires$mergeIntoSameTickCollapse(Collapse collapse, CallbackInfo ci) {
        if (wildfires$window.merge(collapse)) {
            ci.cancel();
        }
    }
}
