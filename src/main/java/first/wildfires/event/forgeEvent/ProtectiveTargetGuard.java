package first.wildfires.event.forgeEvent;

import first.wildfires.Wildfires;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Native counterpart of protective_buff.js. TFC retaliation and pack alerts
 * can set attack memories without going through LivingChangeTargetEvent. */
@Mod.EventBusSubscriber(modid = Wildfires.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ProtectiveTargetGuard {
    private static final ResourceLocation PROTECTION = ResourceLocation.fromNamespaceAndPath("wildfire", "protective");

    private ProtectiveTargetGuard() {}

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            if (!registered) {
                MinecraftForge.EVENT_BUS.addListener(ProtectiveTargetGuard::onLivingTick);
                registered = true;
            }
        });
    }

    private static volatile boolean registered;

    public static boolean isRegistered() { return registered; }

    private static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel)) return;
        // The holder already carries the registered key. Avoid a registry lookup per mob.
        var holder = entity.getType().builtInRegistryHolder();
        ResourceLocation id = holder.isBound() ? holder.key().location()
                : ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        if (id == null || !"tfc".equals(id.getNamespace())) return;
        var brain = entity.getBrain();
        // getMemoryInternal returns null when this brain lacks the memory module.
        var target = brain.getMemoryInternal(MemoryModuleType.ATTACK_TARGET);
        if (target == null || !(target.orElse(null) instanceof Player player)) return;
        // KubeJS registers this effect. It can be absent outside the pack.
        MobEffect effect = ForgeRegistries.MOB_EFFECTS.getValue(PROTECTION);
        if (effect != null && player.hasEffect(effect)) {
            brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
            brain.eraseMemory(MemoryModuleType.WALK_TARGET);
        }
    }
}
