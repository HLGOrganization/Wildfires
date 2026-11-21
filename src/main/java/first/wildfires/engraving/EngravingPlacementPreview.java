package first.wildfires.engraving;

import net.createmod.catnip.outliner.Outliner;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
final class EngravingPlacementPreview {
    private EngravingPlacementPreview() {}

    static void flash(BlockPlaceContext context) {
        AABB footprint = new AABB(context.getClickedPos()).minmax(new AABB(EngravingRegister.secondCell(context)));
        Outliner.getInstance().showAABB("wildfires:engraving_placement", footprint)
                .colored(0xFFFF5D6C).lineWidth(1 / 32f);
    }
}
