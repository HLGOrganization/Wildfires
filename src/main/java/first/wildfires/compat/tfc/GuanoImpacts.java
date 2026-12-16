package first.wildfires.compat.tfc;

import net.dries007.tfc.common.blockentities.IFarmland;
import net.dries007.tfc.util.Fertilizer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class GuanoImpacts {
    private GuanoImpacts() {}

    public static void fertilize(ServerLevel level, Entity owner, ItemStack stack, BlockPos pos, Direction face) {
        if (!(owner instanceof Player player) || !level.hasChunkAt(pos) || !level.mayInteract(player, pos)
            || !player.mayUseItemAt(pos, face, stack)) return;
        Fertilizer fertilizer = Fertilizer.get(stack);
        if (fertilizer != null && level.getBlockEntity(pos) instanceof IFarmland farmland) {
            farmland.addNutrients(fertilizer);
            IFarmland.addNutrientParticles(level, pos, fertilizer);
        }
    }

    public static void nauseate(Entity source, LivingEntity target) {
        if (target instanceof Player player
            && (!(source instanceof Player owner) || (owner != player && !owner.canHarmPlayer(player)))) return;
        target.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 200), source);
    }
}
