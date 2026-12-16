package first.wildfires.mixin.createbits;

import first.wildfires.compat.createbits.GearChainCompat;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.kipti.bnb.network.packets.from_client.PlaceCogwheelChainPacket", remap = false)
abstract class GearChainPacketMixin {
    private static final String HANDLE = "handle(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/server/level/ServerPlayer;)V";

    @Inject(method = HANDLE, at = @At("HEAD"), cancellable = true)
    private void wildfires$gatePlacement(MinecraftServer server, ServerPlayer player, CallbackInfo ci) {
        if (!GearChainCompat.canStart(player)) ci.cancel();
    }

    @Redirect(method = HANDLE, at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/kinetics/chainConveyor/ChainConveyorBlockEntity;getChainsFromInventory(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;IZ)Z"), require = 2)
    private boolean wildfires$checkOnly(Player player, ItemStack ignored, int count, boolean simulate) {
        return !simulate || GearChainCompat.processInventory(player, GearChainCompat.heldChain(player), count, true);
    }

    @Redirect(method = HANDLE, at = @At(value = "INVOKE", target = "Lcom/kipti/bnb/content/cogwheel_chain/graph/CogwheelChain;placeInLevel(Lnet/minecraft/world/level/Level;Lcom/kipti/bnb/content/cogwheel_chain/graph/PlacingCogwheelChain;)V"))
    private void wildfires$placeWithMaterials(@Coerce Object chain, Level level, @Coerce Object plan, MinecraftServer server, ServerPlayer player) {
        GearChainCompat.finishPlacement(chain, level, plan, player);
    }
}
