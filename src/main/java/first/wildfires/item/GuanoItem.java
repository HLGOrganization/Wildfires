package first.wildfires.item;

import first.wildfires.compat.tfc.GuanoImpacts;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "wildfires")
public final class GuanoItem extends Item {
    public GuanoItem() {
        super(new Properties());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        }
        if (level instanceof ServerLevel) {
            Snowball throwEntity = new Snowball(level, player);
            throwEntity.setItem(stack.copyWithCount(1));
            throwEntity.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, 1.5f, 1.0f);
            // Halve the original post-launch velocity in all directions without changing gravity.
            throwEntity.setDeltaMovement(throwEntity.getDeltaMovement().scale(0.5));
            if (level.addFreshEntity(throwEntity)) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.5f, 0.8f);
                player.awardStat(Stats.ITEM_USED.get(this));
                if (!player.getAbilities().instabuild) stack.shrink(1);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    // Handle the click before TFC's direct hand-fertilize interaction on farmland.
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Player player = context.getPlayer();
        return player == null ? InteractionResult.PASS
            : use(context.getLevel(), player, context.getHand()).getResult();
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.EAT; }

    @Override
    public int getUseDuration(ItemStack stack) { return 32; }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity eater) {
        if (!level.isClientSide && eater instanceof Player player) {
            // TFC deliberately makes FoodData.eat(int,float) a no-op; update the hunger bar only.
            var food = player.getFoodData();
            food.setFoodLevel(Math.min(20, food.getFoodLevel() + 1));
            GuanoImpacts.nauseate(player, player);
            player.awardStat(Stats.ITEM_USED.get(this));
            player.gameEvent(GameEvent.EAT);
            if (!player.getAbilities().instabuild) stack.shrink(1);
        }
        return stack;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void handThrownImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof Snowball snowball)
            || !(snowball.getItem().getItem() instanceof GuanoItem)
            || !(snowball.level() instanceof ServerLevel level) || snowball.isRemoved()) return;

        if (event.getRayTraceResult() instanceof BlockHitResult hit) {
            GuanoImpacts.fertilize(level, snowball.getOwner(), snowball.getItem(), hit.getBlockPos(), hit.getDirection());
        }
        var point = event.getRayTraceResult().getLocation();
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, snowball.getItem()),
            point.x, point.y, point.z, 7, 0.10, 0.10, 0.10, 0.08);
        // Don't run snowball logic (which deals damage to blazes).
        snowball.discard();
        event.setCanceled(true);
    }
}
