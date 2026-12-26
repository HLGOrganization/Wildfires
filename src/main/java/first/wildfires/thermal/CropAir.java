package first.wildfires.thermal;

import java.util.HashMap;
import java.util.Map;
import net.dries007.tfc.common.blockentities.CropBlockEntity;
import net.dries007.tfc.common.blocks.crop.ICropBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

// Only the air field is a crop offset. Player readings include line-of-sight radiation.
public record CropAir(ResourceLocation dimension, Map<Long, Float> values) {
    private static final int RADIUS = 7;
    private static final int LIMIT = 15 * 15 * 15;
    public static final CropAir EMPTY = new CropAir(null, Map.of());
    private static volatile CropAir client = EMPTY;

    public static void receive(CropAir packet) {
        client = packet;
    }

    public static float offset(Level level, BlockPos pos) {
        if (level instanceof ServerLevel server) {
            if (!server.getServer().isSameThread() || !server.hasChunkAt(pos)
                    || !(server.getBlockState(pos).getBlock() instanceof ICropBlock)) return 0;
            float air = ThermalWorldManager.get(server).getAirTemperature(pos);
            return Float.isFinite(air) ? air : 0;
        }
        CropAir snapshot = client;
        if (!level.isClientSide || !level.dimension().location().equals(snapshot.dimension)) return 0;
        Float air = snapshot.values.get(pos.asLong());
        return air != null && level.getBlockState(pos).getBlock() instanceof ICropBlock ? air : 0;
    }

    // Read only loaded crop entities near the observer, without loading chunks or casting rays.
    public static CropAir nearby(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        ThermalWorldManager field = ThermalWorldManager.get(level);
        BlockPos origin = player.blockPosition();
        Map<Long, Float> values = null;
        for (int x = (origin.getX() - RADIUS) >> 4; x <= (origin.getX() + RADIUS) >> 4; x++) {
            for (int z = (origin.getZ() - RADIUS) >> 4; z <= (origin.getZ() + RADIUS) >> 4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (var entity : chunk.getBlockEntities().values()) {
                    if (!(entity instanceof CropBlockEntity) || entity.isRemoved()) continue;
                    BlockPos pos = entity.getBlockPos();
                    if (pos.distSqr(origin) > RADIUS * RADIUS) continue;
                    float air = field.getAirTemperature(pos);
                    if (!Float.isFinite(air)) continue;
                    float rounded = Math.round(air * 10f) / 10f;
                    if (rounded == 0) continue;
                    if (values == null) values = new HashMap<>();
                    values.put(pos.asLong(), rounded);
                }
            }
        }
        return values == null ? EMPTY : new CropAir(level.dimension().location(), Map.copyOf(values));
    }

    // Empty snapshots keep the original three-float packet layout and clear stale crops.
    public void encode(FriendlyByteBuf buf) {
        if (values.isEmpty()) return;
        buf.writeResourceLocation(dimension);
        buf.writeVarInt(values.size());
        values.forEach((pos, air) -> { buf.writeLong(pos); buf.writeFloat(air); });
    }

    public static CropAir decode(FriendlyByteBuf buf) {
        if (!buf.isReadable()) return EMPTY;
        ResourceLocation dimension = buf.readResourceLocation();
        int count = buf.readVarInt();
        if (count < 0 || count > LIMIT || buf.readableBytes() != count * 12)
            throw new IllegalArgumentException("Invalid crop air snapshot");
        Map<Long, Float> values = new HashMap<>();
        for (int i = 0; i < count; i++) {
            long pos = buf.readLong();
            float air = buf.readFloat();
            if (Float.isFinite(air)) values.put(pos, air);
        }
        return new CropAir(dimension, Map.copyOf(values));
    }
}
