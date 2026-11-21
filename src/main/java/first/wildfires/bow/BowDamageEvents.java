package first.wildfires.bow;

import first.wildfires.Wildfires;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Wildfires.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BowDamageEvents {
    private BowDamageEvents() {
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        if (!event.getEntity().level().isClientSide() && event.getSource().getDirectEntity() instanceof AbstractArrow arrow) {
            event.setAmount(BowStats.damageFromArrow(arrow, event.getAmount()));
        }
    }
}
