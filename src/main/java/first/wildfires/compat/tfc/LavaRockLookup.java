package first.wildfires.compat.tfc;

import net.dries007.tfc.common.blocks.TFCBlocks;
import net.dries007.tfc.common.blocks.rock.Rock;
import net.minecraft.world.level.block.Block;

import java.util.IdentityHashMap;
import java.util.Map;

/** Raw-to-hardened mapping for built-in rocks, including dimensions without a TFC rock layer. */
public final class LavaRockLookup {
    private static final Map<Block, Block> HARDENED_BY_RAW = new IdentityHashMap<>();

    static {
        for (Rock rock : Rock.values()) {
            var blocks = TFCBlocks.ROCK_BLOCKS.get(rock);
            HARDENED_BY_RAW.put(blocks.get(Rock.BlockType.RAW).get(), blocks.get(Rock.BlockType.HARDENED).get());
        }
    }

    private LavaRockLookup() {}

    public static Block builtInHardened(Block raw) {
        return HARDENED_BY_RAW.get(raw);
    }
}
