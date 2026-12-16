package first.wildfires.client;

import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.UUID;

/** Returns the camera's movement speed without changing the gameplay attribute. */
public final class EncumbranceFov {
    // More Attributes 1.0.2's EquipLoad.speedModifier. Its jump and capacity UUIDs are separate.
    static final UUID LOAD_SPEED_ID = UUID.fromString("c9f36c4d-45f3-48d3-b0c3-4a0fedafb000");

    private EncumbranceFov() {}

    public static double movementSpeedForFov(AttributeInstance speed, double actualSpeed) {
        if (speed == null || speed.getModifier(LOAD_SPEED_ID) == null) return actualSpeed;

        // Match the vanilla operation order. Dividing the real speed cannot recover a zero
        // movement multiplier (overload), or a value that has already been clamped.
        double base = speed.getBaseValue();
        for (AttributeModifier modifier : speed.getModifiers(AttributeModifier.Operation.ADDITION)) {
            if (!LOAD_SPEED_ID.equals(modifier.getId())) base += modifier.getAmount();
        }
        double value = base;
        for (AttributeModifier modifier : speed.getModifiers(AttributeModifier.Operation.MULTIPLY_BASE)) {
            if (!LOAD_SPEED_ID.equals(modifier.getId())) value += base * modifier.getAmount();
        }
        for (AttributeModifier modifier : speed.getModifiers(AttributeModifier.Operation.MULTIPLY_TOTAL)) {
            if (!LOAD_SPEED_ID.equals(modifier.getId())) value *= 1.0 + modifier.getAmount();
        }
        return speed.getAttribute().sanitizeValue(value);
    }
}
