package com.lacking.ulkeler.client;

import com.lacking.ulkeler.net.ActionPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Devlet istasyonlari: Kayit Burosu (katil/ayril/orgut), Gorev Panosu (gorev al/teslim/iptal),
 * Secim Sandigi (oy ver/aday ol). Dugmeler sunucuya ActionPayload gonderir, sunucu ekrani yeniler.
 */
public class StateScreen extends Screen {
    private static final int PAPER = 0xFFEADFC0;
    private static final int INK = 0xFF2B2118;
    private static final int INK_SOFT = 0xFF5B4C38;

    private final String mode;
    private final GuiModel model;
    private final String countryId;
    private int px, py, pw, ph;

    public StateScreen(String mode, GuiModel model, String countryId) {
        super(Component.literal("Devlet"));
        this.mode = mode;
        this.model = model;
        this.countryId = countryId;
    }

    private GuiModel.Cn cn() {
        return model.countries.get(countryId);
    }

    private void send(String action, String arg) {
        PacketDistributor.sendToServer(new ActionPayload(mode, action, arg));
    }

    private boolean member() {
        return model.uFaction != null && !model.uFaction.isEmpty();
    }

    @Override
    protected void init() {
        pw = Math.min(width - 16, 340);
        ph = Math.min(height - 12, 240);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        int x = px + 14, w = pw - 28;
        int y = py + ph - 24;
        GuiModel.Cn c = cn();
        switch (mode) {
            case "bureau" -> {
                int by = py + 74;
                if (c != null) {
                    addRenderableWidget(Button.builder(Component.literal(c.name + " vatandaşlığına katıl"),
                            b -> send("join", c.id)).bounds(x, by, w, 16).build());
                    by += 20;
                }
                if (member()) {
                    addRenderableWidget(Button.builder(Component.literal("Bağlı olduğum taraftan ayrıl"),
                            b -> send("leave", "")).bounds(x, by, w, 16).build());
                    by += 20;
                }
                int shown = 0;
                for (GuiModel.Org o : model.orgs) {
                    if (shown++ >= 4 || by > py + ph - 40) break;
                    String label = "Örgüt: " + o.name() + " (" + o.target() + ", güç " + o.strength() + (o.siege() ? ", KUŞATMADA" : "") + ")";
                    addRenderableWidget(Button.builder(Component.literal(font.plainSubstrByWidth(label, w - 12)),
                            b -> send("join", "org:" + o.id())).bounds(x, by, w, 16).build());
                    by += 20;
                }
            }
            case "board" -> {
                int bw = (w - 8) / 3;
                addRenderableWidget(Button.builder(Component.literal("Yeni görev al"), b -> send("mission_new", ""))
                        .bounds(x, y, bw, 16).build());
                addRenderableWidget(Button.builder(Component.literal("Teslim et"), b -> send("mission_deliver", ""))
                        .bounds(x + bw + 4, y, bw, 16).build());
                addRenderableWidget(Button.builder(Component.literal("Görevi iptal et"), b -> send("mission_cancel", ""))
                        .bounds(x + 2 * (bw + 4), y, bw, 16).build());
            }
            default -> {
                int by = py + 74;
                List<GuiModel.Cand> cs = candidates();
                for (GuiModel.Cand k : cs) {
                    if (by > py + ph - 46) break;
                    String label = "Oy ver: " + k.idx() + ") " + k.name() + " — " + k.party() + " %" + k.pct();
                    addRenderableWidget(Button.builder(Component.literal(font.plainSubstrByWidth(label, w - 12)),
                            b -> send("vote", Integer.toString(k.idx()))).bounds(x, by, w, 16).build());
                    by += 20;
                }
                addRenderableWidget(Button.builder(Component.literal("Aday ol"), b -> send("run", ""))
                        .bounds(x, y, w, 16).build());
            }
        }
        addRenderableWidget(Button.builder(Component.literal("Kapat"), b -> onClose())
                .bounds(px + pw - 54, py + 6, 48, 14).build());
    }

    private List<GuiModel.Cand> candidates() {
        List<GuiModel.Cand> out = new ArrayList<>();
        for (GuiModel.Cand k : model.candidates) if (k.country().equals(countryId)) out.add(k);
        return out;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0xA0000000);
        g.fill(px + 3, py + 3, px + pw + 3, py + ph + 3, 0x80000000);
        g.fill(px, py, px + pw, py + ph, PAPER);
        g.fill(px, py, px + pw, py + 1, INK);
        g.fill(px, py + ph - 1, px + pw, py + ph, INK);
        g.fill(px, py, px + 1, py + ph, INK);
        g.fill(px + pw - 1, py, px + pw, py + ph, INK);
        GuiModel.Cn c = cn();
        String cname = c == null ? "?" : c.name;
        String title = switch (mode) {
            case "bureau" -> "KAYIT BÜROSU — " + cname;
            case "board" -> "GÖREV PANOSU — " + cname;
            default -> "SEÇİM SANDIĞI — " + cname;
        };
        g.drawString(font, font.plainSubstrByWidth(title, pw - 80), px + 14, py + 10, INK, false);
        int y = py + 26;
        String side = member() ? model.uFaction : "bağımsız";
        if (model.uFaction != null) {
            GuiModel.Cn mc = model.countries.get(model.uFaction);
            if (mc != null) side = mc.name;
            for (GuiModel.Org o : model.orgs) if (("org:" + o.id()).equals(model.uFaction)) side = o.name();
            line(g, "Taraf: " + side + "   Rütbe: " + model.uRank, px + 14, y, INK);
            y += 11;
            line(g, "İtibar: " + model.uPoints + (model.uNext > 0 ? " / " + model.uNext : " (en üst rütbe)"), px + 14, y, INK_SOFT);
            y += 11;
        }
        switch (mode) {
            case "bureau" -> {
                line(g, "Bir tarafa katılınca görev alıp rütbe kazanabilirsin.", px + 14, y, INK_SOFT);
                y += 11;
                line(g, "Dikkat: düşman bir tarafın askerini vurursan aranırsın.", px + 14, y, INK_SOFT);
            }
            case "board" -> {
                String mi = model.uMission == null ? "yok" : model.uMission;
                y += 4;
                g.drawString(font, "Aktif görev:", px + 14, y, INK, false);
                y += 12;
                List<FormattedCharSequence> ls = font.split(Component.literal(mi), pw - 36);
                for (FormattedCharSequence l : ls) {
                    g.drawString(font, l, px + 14, y, 0xFF8A2A1F, false);
                    y += 10;
                }
            }
            default -> {
                y += 4;
                if (c != null) {
                    for (String s : c.election) {
                        if (s.matches("^\\d\\).*")) continue; // adaylar dugme olarak asagida
                        for (FormattedCharSequence l : font.split(Component.literal(s), pw - 36)) {
                            if (y > py + 70) break;
                            g.drawString(font, l, px + 14, y, INK_SOFT, false);
                            y += 10;
                        }
                    }
                }
            }
        }
        super.render(g, mx, my, pt);
    }

    private void line(GuiGraphics g, String s, int x, int y, int color) {
        g.drawString(font, font.plainSubstrByWidth(s, pw - 28), x, y, color, false);
    }
}
