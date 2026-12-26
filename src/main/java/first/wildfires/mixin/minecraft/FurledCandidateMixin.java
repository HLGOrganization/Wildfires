package first.wildfires.mixin.minecraft;

import com.mojang.datafixers.util.Pair;
import first.wildfires.event.forgeEvent.FurledMapSearch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.Set;

@Mixin(ChunkGenerator.class)
public abstract class FurledCandidateMixin {
    // Capture after placement resolution and stage filtering but before the disk lookup.
    @Inject(method = "getStructureGeneratingAt", at = @At("HEAD"), cancellable = true, require = 1)
    private static void wildfires$candidate(Set<Holder<Structure>> targets, LevelReader level,
            StructureManager manager, boolean skip, StructurePlacement placement, ChunkPos chunk,
            CallbackInfoReturnable<Pair<BlockPos,Holder<Structure>>> result) {
        if (FurledMapSearch.capture(level, targets, placement, chunk)) result.setReturnValue(null);
    }
}
