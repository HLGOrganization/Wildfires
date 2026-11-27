package first.wildfires.mixin.minecraft;

import first.wildfires.camping.CampBedSpawns;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Optional;

@Mixin(PlayerList.class)
abstract class CampBedRespawnMixin {
    @Redirect(method = "respawn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;findRespawnPositionAndUseSpawnBlock(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;FZZ)Ljava/util/Optional;"))
    private Optional<Vec3> wildfires$resolveCampSpawn(ServerLevel level, BlockPos pos, float angle,
                                                      boolean forced, boolean keepEverything,
                                                      ServerPlayer player, boolean ignored) {
        return CampBedSpawns.resolve(player, level, pos, angle, forced, keepEverything);
    }
}
