package first.wildfires.compat.create;

import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlock;
import first.wildfires.Wildfires;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The client selects endpoints and sends Create's separate connection packet. */
@Mod.EventBusSubscriber(modid = Wildfires.MODID)
public final class ChainConveyorPlacementGuard
{
    private ChainConveyorPlacementGuard() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event)
    {
        if (event.getLevel().isClientSide || event.getEntity().isSpectator()
                || event.getEntity() instanceof FakePlayer
                || !ChainConveyorChains.isChain(event.getItemStack())
                || !(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof ChainConveyorBlock))
        {
            return;
        }

        // A dedicated server does not run Create's client event, and the
        // conveyor's own use method only consumes vanilla chain. Mirror the
        // client event here before the held chain BlockItem can be placed.
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.CONSUME);
    }
}
