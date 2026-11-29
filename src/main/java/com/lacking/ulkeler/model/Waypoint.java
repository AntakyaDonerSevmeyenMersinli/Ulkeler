package com.lacking.ulkeler.model;

/**
 * JourneyMap sohbete yazilan [name:"..", x:.., y:.., z:..] kalibini tiklanabilir yol noktasina cevirir.
 * Modun kendisi JourneyMap'e bagli degil; sadece bu metni uretiyoruz.
 */
public final class Waypoint {
    private Waypoint() {}

    public static String of(String name, int x, int y, int z) {
        return "[name:\"" + name.replace("\"", "'") + "\", x:" + x + ", y:" + y + ", z:" + z
                + ", dim:minecraft:overworld]";
    }
}
