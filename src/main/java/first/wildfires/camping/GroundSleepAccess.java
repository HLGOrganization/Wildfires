package first.wildfires.camping;

import net.minecraft.core.Direction;

import javax.annotation.Nullable;

public interface GroundSleepAccess {
    @Nullable Direction wildfires$getGroundSleepDirection();

    void wildfires$setGroundSleepDirection(@Nullable Direction direction);
}
