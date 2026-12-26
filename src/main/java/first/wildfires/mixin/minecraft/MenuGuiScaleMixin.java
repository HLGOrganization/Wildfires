package first.wildfires.mixin.minecraft;

import com.mojang.blaze3d.platform.DisplayData;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MenuGuiScaleMixin {
    @Shadow @Final private Window window;
    @Shadow public Screen screen;
    @Shadow private Overlay overlay;

    @Unique private double wildfires$unrestrictedGuiScale = Double.NaN;

    // Clear the saved F11 state before Minecraft creates the window and checks
    // the fullscreen option. Subsequent in-game toggles are left alone.
    @ModifyArg(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/VirtualScreen;newWindow(Lcom/mojang/blaze3d/platform/DisplayData;Ljava/lang/String;Ljava/lang/String;)Lcom/mojang/blaze3d/platform/Window;"), index = 0)
    private DisplayData wildfires$startWindowed(DisplayData display) {
        Minecraft.getInstance().options.fullscreen().set(false);
        return new DisplayData(Math.min(display.width, 1280), Math.min(display.height, 720),
                display.fullscreenWidth, display.fullscreenHeight, false);
    }

    @ModifyArg(method = "resizeDisplay", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/platform/Window;setGuiScale(D)V"), index = 0)
    private double wildfires$limitMenuScaleOnResize(double guiScale) {
        wildfires$unrestrictedGuiScale = guiScale;
        return wildfires$menuScale(guiScale, guiScale);
    }

    @Inject(method = "setScreen", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/Minecraft;screen:Lnet/minecraft/client/gui/screens/Screen;",
            opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void wildfires$applyMenuScaleBeforeInit(Screen requested, CallbackInfo callback) {
        // Forge has already selected the real screen via ScreenEvent.Opening.
        // Change the Window dimensions before init so rendering and mouse coordinates agree.
        if (Double.isNaN(wildfires$unrestrictedGuiScale)) {
            wildfires$unrestrictedGuiScale = window.getGuiScale();
        }
        double scale = wildfires$menuScale(wildfires$unrestrictedGuiScale, wildfires$unrestrictedGuiScale);
        if (window.getGuiScale() != scale) {
            window.setGuiScale(scale);
        }
    }

    @Inject(method = "runTick", at = @At("HEAD"))
    private void wildfires$restoreMenuScaleAfterOverlay(boolean renderLevel, CallbackInfo callback) {
        if (overlay != null || screen == null || Double.isNaN(wildfires$unrestrictedGuiScale)) {
            return;
        }

        // A loading overlay can restore the ordinary GUI scale after the opening screen was initialized.
        double current = window.getGuiScale();
        double expected = wildfires$menuScale(wildfires$unrestrictedGuiScale, current);
        if (expected != current) {
            window.setGuiScale(expected);
            screen.resize((Minecraft) (Object) this, window.getGuiScaledWidth(), window.getGuiScaledHeight());
        }
    }

    @Unique
    private double wildfires$menuScale(double guiScale, double otherScreenScale) {
        if (screen == null) {
            return otherScreenScale;
        }
        String type = screen.getClass().getName();
        // Slate's custom layouts place fixed-size art and controls in GUI units.
        // Choose a smaller allowed scale when the layout would not fit the window.
        if (screen instanceof TitleScreen
                || type.equals("dev.fallingcloud.slate.menu.client.title.SlateTitleScreen")
                || type.equals("dev.fallingcloud.slate.menu.client.overhaul.title.OverhaulTitleScreen")) {
            // Slate's title art and buttons use a 640 x 400 canvas at 4x on 2560 x 1600.
            // Fit both axes continuously; integer steps squeeze the footer on short windows.
            return wildfires$fitGuiScale(4.0, window.getWidth(), window.getHeight(), 640, 400);
        }
        if (screen instanceof CreateWorldScreen
                || type.equals("dev.fallingcloud.slate.menu.client.overhaul.create.OverhaulCreateWorldScreen")) {
            return wildfires$fitGuiScale(guiScale, window.getWidth(), window.getHeight(), 632, 408);
        }
        if (type.equals("dev.fallingcloud.slate.menu.client.servers.SlateServersScreen")
                || type.equals("dev.fallingcloud.slate.menu.client.overhaul.play.OverhaulPlayScreen")) {
            // The centered quick-connect field is 548 wide and shifted 34 units left.
            return wildfires$fitGuiScale(guiScale, window.getWidth(), window.getHeight(), 640, 400);
        }
        if (screen instanceof PauseScreen
                || type.equals("dev.fallingcloud.slate.menu.client.pause.SlatePauseScreen")
                || type.equals("dev.fallingcloud.slate.menu.client.overhaul.pause.OverhaulPauseScreen")) {
            return wildfires$fitGuiScale(guiScale, window.getWidth(), window.getHeight(), 640, 376);
        }
        return otherScreenScale;
    }

    @Unique
    private static double wildfires$fitGuiScale(double guiScale, int width, int height, int layoutWidth, int layoutHeight) {
        if (width <= 0 || height <= 0) return guiScale;
        double fit = Math.min((double) width / layoutWidth, (double) height / layoutHeight);
        return Math.min(fit, Math.min(4.0, guiScale));
    }
}
