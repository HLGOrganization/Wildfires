package first.wildfires.camping;

import first.wildfires.Wildfires;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = Wildfires.MODID)
public final class RestedEffect extends MobEffect {
    private static final int MAX_DURATION = 8 * 60 * 20;
    private static final double SPEED_BONUS = 0.05;
    private static final TagKey<Block> RESTED_BEDS = TagKey.create(Registries.BLOCK, Wildfires.rl("rested_beds"));
    private static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, Wildfires.MODID);
    private static final RegistryObject<MobEffect> RESTED = EFFECTS.register("rested", RestedEffect::new);

    private RestedEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xF4BC62);
        addAttributeModifier(Attributes.MOVEMENT_SPEED, "2b1782b7-9054-4c35-bcdb-5afe6ada9f36",
                SPEED_BONUS, AttributeModifier.Operation.MULTIPLY_TOTAL);
        addAttributeModifier(Attributes.ATTACK_SPEED, "7a9c33ea-35f3-4bcb-a074-5db250f58c01",
                SPEED_BONUS, AttributeModifier.Operation.MULTIPLY_TOTAL);
    }

    static void register(IEventBus bus) {
        EFFECTS.register(bus);
    }

    public static void rewardSleepers(ServerLevel level, long skippedTicks) {
        if (skippedTicks <= 0) {
            return;
        }
        int fullDuration = (int) Math.min(skippedTicks, MAX_DURATION);
        for (var player : level.players()) {
            if (!player.isSleeping() || player.isSpectator()
                    || ((GroundSleepAccess) player).wildfires$getGroundSleepDirection() != null) {
                continue;
            }
            int duration = player.getSleepingPos()
                    .map(pos -> durationForBed(player, level.getBlockState(pos), fullDuration)).orElse(0);
            if (duration > 0) {
                player.addEffect(new MobEffectInstance(RESTED.get(), duration));
            }
        }
    }

    private static int durationForBed(ServerPlayer player, BlockState bed, int fullDuration) {
        if (!bed.is(RESTED_BEDS)) {
            return 0;
        }
        if (bed.getBlock() instanceof CampBedBlock campBed) {
            if (campBed.isLeafBed()) {
                return 0;
            }
            int duration = fullDuration / 3;
            return SleepComfort.hasExtremeTemperature(player) ? duration / 2 : duration;
        }
        return fullDuration;
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (event.getEntity().hasEffect(RESTED.get())) {
            event.setNewSpeed(event.getNewSpeed() * (1.0F + (float) SPEED_BONUS));
        }
    }
}
