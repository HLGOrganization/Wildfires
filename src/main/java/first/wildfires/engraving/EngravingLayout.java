package first.wildfires.engraving;

/** Item positions in the supplied panel, shared by the menu and screen. */
final class EngravingLayout {
    static final int INPUT_X = 114;
    static final int INPUT_Y = 62;
    static final int CHISEL_X = 172;
    static final int CHISEL_Y = 95;
    static final int POWDER_SLOTS = 3;
    static final int SLOT_SPACING = 18;
    static final int POWDER_FIRST_X = 172;
    static final int POWDER_Y = 63;
    static final int INVENTORY_X = 46;
    static final int INVENTORY_Y = 121;
    static final int HOTBAR_Y = 179;

    static int powderX(int slot) {
        return POWDER_FIRST_X + slot * SLOT_SPACING;
    }

    private EngravingLayout() {
    }
}
