package first.wildfires.mixin.create;

import com.simibubi.create.content.equipment.potatoCannon.PotatoProjectileEntity;
import first.wildfires.compat.tfc.GuanoImpacts;
import first.wildfires.flora.WeedSeeds;
import first.wildfires.item.GuanoItem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PotatoProjectileEntity.class)
abstract class PotatoProjectileAmmoMixin {
    @Shadow(remap = false)
    protected abstract void pop(Vec3 pos);

    // A single inventory seed makes three shots. None can become a recoverable item.
    @Inject(method = "recoverItem", at = @At("HEAD"), cancellable = true, remap = false)
    private void wildfires$doNotRecoverSeedPellets(CallbackInfo ci) {
        PotatoProjectileEntity shot = (PotatoProjectileEntity) (Object) this;
        if (WeedSeeds.isSeedItem(shot.getItem())) ci.cancel();
    }

    @Inject(method = "onHitEntity", at = @At("HEAD"), cancellable = true)
    private void wildfires$guanoEntityHit(EntityHitResult hit, CallbackInfo ci) {
        PotatoProjectileEntity shot = (PotatoProjectileEntity) (Object) this;
        if (!(shot.getItem().getItem() instanceof GuanoItem)) return;
        if (shot.isAlive()) {
            if (shot.level() instanceof ServerLevel && hit.getEntity() instanceof LivingEntity target) {
                GuanoImpacts.nauseate(shot.getOwner(), target);
            }
            pop(hit.getLocation());
            shot.discard();
        }
        // Skip Create's hurt, knockback and recovery paths, even with cannon enchantments.
        ci.cancel();
    }

    @Inject(method = "onHitBlock", at = @At("HEAD"), cancellable = true)
    private void wildfires$gardenAmmoBlockHit(BlockHitResult hit, CallbackInfo ci) {
        PotatoProjectileEntity shot = (PotatoProjectileEntity) (Object) this;
        if (shot.getItem().getItem() instanceof GuanoItem) {
            if (shot.isAlive()) {
                if (shot.level() instanceof ServerLevel level) {
                    GuanoImpacts.fertilize(level, shot.getOwner(), shot.getItem(), hit.getBlockPos(), hit.getDirection());
                }
                pop(hit.getLocation());
                shot.discard();
            }
            ci.cancel();
        } else if (shot.isAlive() && shot.level() instanceof ServerLevel level
            && WeedSeeds.tryPlantProjectile(level, shot.getOwner(), shot.getItem(), hit)) {
            // A successful planting consumes the projectile immediately.
            pop(hit.getLocation());
            shot.discard();
            ci.cancel();
        }
    }
}
