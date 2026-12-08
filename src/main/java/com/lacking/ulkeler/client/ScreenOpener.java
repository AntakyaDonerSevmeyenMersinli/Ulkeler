package com.lacking.ulkeler.client;

import net.minecraft.client.Minecraft;

/** Sadece istemcide yuklenir. */
final class ScreenOpener {
    private ScreenOpener() {}

    static void open(String mode, String countryId, String data) {
        GuiModel m = GuiModel.parse(data);
        Minecraft mc = Minecraft.getInstance();
        if (mode.equals("tv")) {
            mc.setScreen(new TvScreen(m, countryId));
        } else if (mode.equals("bureau") || mode.equals("board") || mode.equals("ballot")) {
            mc.setScreen(new StateScreen(mode, m, countryId));
        } else {
            mc.setScreen(new NewspaperScreen(m, countryId));
        }
    }
}
