/*
 * Adapted from TFCCaelum 1.2 `tfccaelum/EventHandler`.
 * SPDX-License-Identifier: LicenseRef-TFCCaelum-BSD (see third_party/tfc-caelum/1.2/PROVENANCE.md).
 * Wildfires modifications: the retained 600-tick Unluck effect is applied from the
 * server-authoritative local moon state instead of the legacy empirical blood-moon value.
 */
package first.wildfires.celestial;

import first.wildfires.Wildfires;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Handles player encounters with the server-authoritative local blood moon. */
@Mod.EventBusSubscriber(modid = Wildfires.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BloodMoonEvents {
    private static final ResourceLocation FIRST_BLOOD_MOON =
            ResourceLocation.fromNamespaceAndPath(Wildfires.MODID, "first_blood_moon");

    private BloodMoonEvents() {
    }

    @SubscribeEvent
    public static void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("wildfires")
                .then(Commands.literal("bloodmoon").requires(source -> source.hasPermission(2))
                        .executes(context -> {
                            var source = context.getSource();
                            BloodMoonNight.force(source.getServer().overworld());
                            source.sendSuccess(() -> Component.translatable("commands.wildfires.bloodmoon.started"),
                                    true);
                            return 1;
                        })));
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 100 != 0) {
            return;
        }
        double intensity = CelestialGameplay.visibleBloodMoon(player.serverLevel(), player.blockPosition());
        if (intensity > 0.0D && player.serverLevel().canSeeSky(player.blockPosition())) {
            player.addEffect(new MobEffectInstance(MobEffects.UNLUCK, 600,
                    CelestialGameplayRules.unluckAmplifier(intensity)));
            if (!player.isSpectator()) {
                var advancement = player.server.getAdvancements().getAdvancement(FIRST_BLOOD_MOON);
                if (advancement != null) {
                    player.getAdvancements().award(advancement, "witness_blood_moon");
                }
            }
        }
    }
}
