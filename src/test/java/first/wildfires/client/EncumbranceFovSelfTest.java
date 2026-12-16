package first.wildfires.client;

import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;

import static net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.*;

public final class EncumbranceFovSelfTest {
    private static AttributeInstance speed() {
        return new AttributeInstance(new RangedAttribute("attribute.test.speed", 0.10, 0, 1024), ignored -> {});
    }

    private static void equal(double expected, double actual, String label) {
        if (Math.abs(expected - actual) > 1e-10 || !Double.isFinite(actual)) {
            throw new AssertionError(label + ": " + actual + " != " + expected);
        }
    }

    public static void main(String[] args) {
        AttributeInstance a = speed();
        equal(.16, EncumbranceFov.movementSpeedForFov(a, .16), "no load preserves the original result");
        AttributeModifier load = new AttributeModifier(EncumbranceFov.LOAD_SPEED_ID, "speed", -.40, MULTIPLY_TOTAL);
        a.addTransientModifier(load);
        equal(.06, a.getValue(), "loaded actual speed");
        equal(.10, EncumbranceFov.movementSpeedForFov(a, a.getValue()), "loaded camera speed");
        equal(.06, a.getValue(), "real speed not modified");
        if (a.getModifier(load.getId()) != load) throw new AssertionError("load modifier was removed or replaced");

        a.addTransientModifier(new AttributeModifier("sprint", .30, MULTIPLY_TOTAL));
        a.addTransientModifier(new AttributeModifier("swiftness", .20, MULTIPLY_TOTAL));
        a.addTransientModifier(new AttributeModifier("slowness", -.15, MULTIPLY_TOTAL));
        a.addTransientModifier(new AttributeModifier("flat speed", .025, ADDITION));
        a.addTransientModifier(new AttributeModifier("base speed adjustment", .10, MULTIPLY_BASE));
        double expected = (.10 + .025) * 1.10 * 1.30 * 1.20 * .85;
        equal(expected * .6, a.getValue(), "other modifiers still affect actual speed");
        equal(expected, EncumbranceFov.movementSpeedForFov(a, a.getValue()), "other modifiers still affect FOV");

        a.removeModifier(load);
        a.addTransientModifier(new AttributeModifier(load.getId(), "speed", -1, MULTIPLY_TOTAL));
        equal(0, a.getValue(), "complete overload still halts travel");
        equal(expected, EncumbranceFov.movementSpeedForFov(a, 0), "full overload should not lock the FOV");
        System.out.println("EncumbranceFovSelfTest: all checks passed");
    }
}
