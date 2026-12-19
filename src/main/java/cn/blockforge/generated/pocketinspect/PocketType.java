package cn.blockforge.generated.pocketinspect;

import net.minecraft.text.Text;

public enum PocketType {
    LEFT_COAT("left_coat"),
    RIGHT_COAT("right_coat"),
    LEFT_PANTS("left_pants"),
    RIGHT_PANTS("right_pants");

    private static final PocketType[] VALUES = values();

    private final String id;

    PocketType(String id) {
        this.id = id;
    }

    public String id() {
        return this.id;
    }

    public String translationKey() {
        return "pocket_inspect.pocket." + this.id;
    }

    public Text getText() {
        return Text.translatable(this.translationKey());
    }

    public static PocketType byIndex(int index) {
        return VALUES[Math.floorMod(index, VALUES.length)];
    }

    public static int count() {
        return VALUES.length;
    }
}
