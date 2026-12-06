package com.lacking.ulkeler.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/**
 * Televizyon: kanal (Dunya + her ulke), canli yayin gostergesi, daktilo efektli son dakika,
 * kayan alt yazi ve ulke kanalinda canli istatistikler. Her sey zamana baglidir, tick gerektirmez.
 */
public class TvScreen extends Screen {
    private final GuiModel model;
    private final List<String> channels = new ArrayList<>();
    private int ch = 0;
    private long channelSince = System.currentTimeMillis();
    private int x0, y0, w, h;

    public TvScreen(GuiModel model, String startId) {
        super(Component.literal("Televizyon"));
        this.model = model;
        channels.add("*");
        channels.addAll(model.countries.keySet());
        int i = channels.indexOf(startId);
        ch = Math.max(0, i);
    }

    @Override
    protected void init() {
        w = Math.min(width - 16, 400);
        h = Math.min(height - 16, 250);
        x0 = (width - w) / 2;
        y0 = (height - h) / 2;
        addRenderableWidget(Button.builder(Component.literal("< Kanal"), b -> change(-1))
                .bounds(x0 + 8, y0 + h - 22, 60, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Kanal >"), b -> change(1))
                .bounds(x0 + w - 68, y0 + h - 22, 60, 16).build());
    }

    private void change(int d) {
        ch = Math.floorMod(ch + d, channels.size());
        channelSince = System.currentTimeMillis();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
    }

    private List<String> news() {
        String id = channels.get(ch);
        if (id.equals("*")) return model.worldNews;
        GuiModel.Cn c = model.countries.get(id);
        return c == null ? List.of() : c.news;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        long now = System.currentTimeMillis();
        g.fill(0, 0, width, height, 0xC0000000);
        // govde (cerceve)
        g.fill(x0 - 4, y0 - 4, x0 + w + 4, y0 + h + 4, 0xFF1A1A1E);
        g.fill(x0 - 2, y0 - 2, x0 + w + 2, y0 + h + 2, 0xFF33343A);
        // ekran
        int sx1 = x0 + 4, sy1 = y0 + 4, sx2 = x0 + w - 4, sy2 = y0 + h - 28;
        g.fill(sx1, sy1, sx2, sy2, 0xFF0B1220);
        // hafif tarama cizgileri
        for (int yy = sy1; yy < sy2; yy += 3) g.fill(sx1, yy, sx2, yy + 1, 0x14FFFFFF);

        String id = channels.get(ch);
        boolean world = id.equals("*");
        GuiModel.Cn c = world ? null : model.countries.get(id);
        int rgb = c == null ? 0x4FA3FF : GuiModel.readable(c.rgb);
        String name = world ? (model.worldWar ? "DÜNYA SAVAŞI – CANLI" : "DÜNYA HABER") : c.name.toUpperCase() + " TV";
        name = font.plainSubstrByWidth(name, w - 90);

        // ust serit
        g.fill(sx1, sy1, sx2, sy1 + 18, 0xFF000000 | rgb);
        boolean dark = ((rgb >> 16) & 255) * 0.299 + ((rgb >> 8) & 255) * 0.587 + (rgb & 255) * 0.114 < 140;
        int tcol = dark ? 0xFFFFFFFF : 0xFF101010;
        g.drawString(font, name, sx1 + 6, sy1 + 5, tcol, false);
        boolean blink = (now / 600) % 2 == 0;
        String live = "CANLI";
        int lw = font.width(live) + 14;
        g.fill(sx2 - lw - 6, sy1 + 3, sx2 - 6, sy1 + 15, 0xFFB00020);
        if (blink) g.fill(sx2 - lw - 2, sy1 + 7, sx2 - lw + 2, sy1 + 11, 0xFFFFFFFF);
        g.drawString(font, live, sx2 - lw + 6, sy1 + 5, 0xFFFFFFFF, false);

        List<String> news = news();
        int bodyTop = sy1 + 24;
        int rightW = world ? 0 : 118;
        int textX1 = sx1 + 8, textX2 = sx2 - 8 - rightW;

        // son dakika: her 9 sn bir haber, daktilo efekti
        if (news.isEmpty()) {
            g.drawString(font, font.plainSubstrByWidth("Yayında haber yok. Dünya sakin...", textX2 - textX1), textX1, bodyTop + 6, 0xFF9AA7B8, false);
        } else {
            int idx = (int) (((now - channelSince) / 9000) % Math.min(news.size(), 6));
            long local = (now - channelSince) % 9000;
            String full = news.get(idx);
            int shown = (int) Math.min(full.length(), local / 28);
            String part = full.substring(0, shown);
            g.fill(textX1, bodyTop, textX1 + 70, bodyTop + 11, 0xFFB00020);
            g.drawString(font, "SON DAKİKA", textX1 + 3, bodyTop + 2, 0xFFFFFFFF, false);
            float sc = 1.25f;
            List<FormattedCharSequence> lines = font.split(Component.literal(part), (int) ((textX2 - textX1) / sc) - 2);
            int y = bodyTop + 16;
            g.enableScissor(textX1, bodyTop, textX2, sy2 - 18);
            g.pose().pushPose();
            g.pose().translate(textX1, y, 0);
            g.pose().scale(1.25f, 1.25f, 1f);
            int ly = 0;
            for (FormattedCharSequence l : lines) {
                g.drawString(font, l, 0, ly, 0xFFFFFFFF, true);
                ly += 11;
            }
            g.pose().popPose();
            g.disableScissor();
            // diger basliklar
            int yy = Math.max(y + (int) (ly * 1.25f) + 8, bodyTop + 70);
            g.drawString(font, "Önceki gelişmeler", textX1, yy, 0xFF7C8AA0, false);
            yy += 11;
            g.enableScissor(textX1, yy, textX2, sy2 - 18);
            for (int i = 0; i < news.size() && i < 6; i++) {
                if (i == idx) continue;
                String t = news.get(i);
                List<FormattedCharSequence> ls = font.split(Component.literal("• " + t), textX2 - textX1);
                if (!ls.isEmpty()) {
                    String one = font.plainSubstrByWidth("• " + t, textX2 - textX1 - 2);
                    g.drawString(font, one, textX1, yy, 0xFFC5CFDD, false);
                    yy += 10;
                }
                if (yy > sy2 - 18) break;
            }
            g.disableScissor();
        }

        // sag panel: ulke istatistikleri
        if (c != null) {
            int rx = sx2 - rightW - 2;
            g.fill(rx, bodyTop, sx2 - 4, sy2 - 20, 0x66000000);
            g.enableScissor(rx, bodyTop, sx2 - 4, sy2 - 20);
            int ty = bodyTop + 4;
            g.drawString(font, "CANLI VERİ", rx + 5, ty, 0xFF7C8AA0, false);
            ty += 13;
            ty = stat(g, rx + 5, ty, rightW - 14, "Nüfus", c.pop, Math.max(1000, c.pop), 0xFF3B7DD8);
            ty = stat(g, rx + 5, ty, rightW - 14, "Ordu", c.mil, 130, 0xFFD04A3A);
            ty = stat(g, rx + 5, ty, rightW - 14, "İstikrar", c.stab, 100, c.stab < 30 ? 0xFFD04A3A : 0xFF45B05A);
            ty = stat(g, rx + 5, ty, rightW - 14, "Refah", c.welfare, 100, c.welfare < 35 ? 0xFFD04A3A : 0xFF45B05A);
            ty = stat(g, rx + 5, ty, rightW - 14, "Yedek", c.mp, Math.max(1, c.mpMax), 0xFFC9A227);
            g.drawString(font, "Köy: " + c.vil + "  Karakol: " + c.posts, rx + 5, ty, 0xFFC5CFDD, false);
            g.disableScissor();
        }

        // kayan alt yazi (dunya basliklari)
        g.fill(sx1, sy2 - 16, sx2, sy2, 0xFF000000);
        g.fill(sx1, sy2 - 16, sx1 + 3, sy2, 0xFF000000 | rgb);
        StringBuilder sb = new StringBuilder();
        for (String n : model.worldNews) {
            if (sb.length() > 0) sb.append("   +++   ");
            sb.append(n);
            if (sb.length() > 1500) break;
        }
        if (sb.length() == 0) sb.append("Dünya sakin   +++   Gelişmeler burada görünecek");
        String tick = sb + "   +++   ";
        int tw = Math.max(1, font.width(tick));
        int off = (int) ((now / 20) % tw);
        g.enableScissor(sx1 + 4, sy2 - 16, sx2, sy2);
        g.drawString(font, tick, sx1 + 6 - off, sy2 - 12, 0xFFFFE08A, false);
        g.drawString(font, tick, sx1 + 6 - off + tw, sy2 - 12, 0xFFFFE08A, false);
        g.disableScissor();

        String info = "Kanal " + (ch + 1) + "/" + channels.size();
        g.drawCenteredString(font, info, x0 + w / 2, y0 + h - 18, 0xFF9AA7B8);
        super.render(g, mx, my, pt);
    }

    private int stat(GuiGraphics g, int x, int y, int bw, String label, int v, int max, int color) {
        g.drawString(font, label + " " + v, x, y, 0xFFC5CFDD, false);
        g.fill(x, y + 10, x + bw, y + 14, 0xFF1C2433);
        g.fill(x, y + 10, x + (int) (bw * Math.min(1f, v / (float) Math.max(1, max))), y + 14, color);
        return y + 19;
    }
}
