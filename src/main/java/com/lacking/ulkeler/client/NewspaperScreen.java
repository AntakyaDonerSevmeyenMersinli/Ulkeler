package com.lacking.ulkeler.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/**
 * Gazete arayuzu: ulkenin durumu, diplomasi, haberler, harita ve dunya haberleri sekmeleri.
 * Veri sunucudan gelen GuiData metninden okunur; ekran acikken degismez (yeniden ac = guncel).
 */
public class NewspaperScreen extends Screen {
    private static final int PAPER = 0xFFEADFC0;
    private static final int PAPER_DARK = 0xFFD6C9A4;
    private static final int INK = 0xFF2B2118;
    private static final int INK_SOFT = 0xFF5B4C38;
    private static final String[] TABS = {"Genel", "Yönetim", "Diplomasi", "Haberler", "Harita", "Sıralama", "Dünya"};

    private final GuiModel model;
    private final List<String> order = new ArrayList<>();
    private int countryIdx;
    private int tab = 0;
    private double scroll = 0;
    private int contentHeight = 0;

    private int px, py, pw, ph;

    public NewspaperScreen(GuiModel model, String startId) {
        super(Component.literal("Gazete"));
        this.model = model;
        order.addAll(model.countries.keySet());
        countryIdx = Math.max(0, order.indexOf(startId));
    }

    private GuiModel.Cn cn() {
        if (order.isEmpty()) return null;
        return model.countries.get(order.get(countryIdx));
    }

    @Override
    protected void init() {
        pw = Math.min(width - 16, 460);
        ph = Math.min(height - 12, 280);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        int bw = (pw - 20) / TABS.length;
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            addRenderableWidget(Button.builder(Component.literal(TABS[i]), b -> {
                tab = idx;
                scroll = 0;
            }).bounds(px + 10 + i * bw, py + 46, bw - 2, 14).build());
        }
        addRenderableWidget(Button.builder(Component.literal("<"), b -> switchCountry(-1))
                .bounds(px + 6, py + 6, 14, 14).build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> switchCountry(1))
                .bounds(px + pw - 20, py + 6, 14, 14).build());
    }

    private void switchCountry(int d) {
        if (order.isEmpty()) return;
        countryIdx = Math.floorMod(countryIdx + d, order.size());
        scroll = 0;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // vanilla arka plani (bulaniklik) yerine kendi cizimimizi kullaniyoruz
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0xA0000000);
        GuiModel.Cn c = cn();
        // kagit + golge
        g.fill(px + 3, py + 3, px + pw + 3, py + ph + 3, 0x80000000);
        g.fill(px, py, px + pw, py + ph, PAPER);
        g.fill(px, py, px + pw, py + 1, INK);
        g.fill(px, py + ph - 1, px + pw, py + ph, INK);
        g.fill(px, py, px + 1, py + ph, INK);
        g.fill(px + pw - 1, py, px + pw, py + ph, INK);

        if (c == null) {
            g.drawCenteredString(font, "Veri yok", width / 2, height / 2, INK);
            super.render(g, mx, my, pt);
            return;
        }
        // baslik: ulke renginde serit
        int col = 0xFF000000 | c.rgb;
        g.fill(px + 24, py + 6, px + pw - 24, py + 38, col);
        g.pose().pushPose();
        g.pose().translate(px + pw / 2f, py + 9, 0);
        g.pose().scale(1.6f, 1.6f, 1f);
        int tcol = isDark(c.rgb) ? 0xFFFFFFFF : 0xFF111111;
        String title = c.name.toUpperCase() + " GAZETESİ";
        g.drawString(font, title, -font.width(title) / 2, 0, tcol, false);
        g.pose().popPose();
        String sub = c.gov + "  •  Gün " + model.step + "  •  Lider: " + shorten(c.leader, 38)
                + (model.worldWar ? "  •  DÜNYA SAVAŞI" : "");
        g.drawCenteredString(font, sub, px + pw / 2, py + 28, tcol);

        int cx1 = px + 10, cy1 = py + 66, cx2 = px + pw - 10, cy2 = py + ph - 8;
        switch (tab) {
            case 0 -> drawGeneral(g, c, cx1, cy1, cx2, cy2);
            case 1 -> drawGovernment(g, c, cx1, cy1, cx2, cy2);
            case 2 -> {
                List<Line> ls = new ArrayList<>();
                for (GuiModel.Dip d : c.dip) ls.add(new Line(d.text(), dipColor(d.code())));
                drawLines(g, ls, cx1, cy1, cx2, cy2);
            }
            case 3 -> drawNews(g, c.news, cx1, cy1, cx2, cy2, "Bu ülke hakkında haber yok.");
            case 4 -> drawMap(g, c, cx1, cy1, cx2, cy2, mx, my);
            case 5 -> drawRanking(g, c, cx1, cy1, cx2, cy2);
            default -> drawNews(g, model.worldNews, cx1, cy1, cx2, cy2, "Dünyada haber yok.");
        }
        super.render(g, mx, my, pt);
    }

    private static boolean isDark(int rgb) {
        int r = (rgb >> 16) & 255, gr = (rgb >> 8) & 255, b = rgb & 255;
        return 0.299 * r + 0.587 * gr + 0.114 * b < 140;
    }

    private static String shorten(String s, int n) {
        return s.length() <= n ? s : s.substring(0, n - 1) + "…";
    }

    private static int dipColor(int code) {
        return switch (code) {
            case 0 -> 0xFF9B1C1C;
            case 1 -> 0xFFA35A00;
            case 3 -> 0xFF1F6B2B;
            default -> INK_SOFT;
        };
    }

    // ------------------------------------------------------------ sekmeler

    private record Line(String text, int color) {}

    private void drawGeneral(GuiGraphics g, GuiModel.Cn c, int x1, int y1, int x2, int y2) {
        int half = (x2 - x1) / 2;
        bar(g, x1, y1, half - 6, "Nüfus", c.pop, Math.max(c.pop, 1000), 0xFF3B7DD8);
        bar(g, x1 + half + 6, y1, half - 6, "Ordu gücü", c.mil, 130, 0xFFB03A2E);
        bar(g, x1, y1 + 30, half - 6, "Refah", c.welfare, 100, c.welfare < 35 ? 0xFFB03A2E : 0xFF3D8B3D);
        bar(g, x1, y1 + 15, half - 6, "İstikrar", c.stab, 100, c.stab < 30 ? 0xFFB03A2E : 0xFF3D8B3D);
        bar(g, x1 + half + 6, y1 + 15, half - 6, "Yedek asker", c.mp, Math.max(1, c.mpMax), 0xFF8A6D1F);
        g.drawString(font, "Köy: " + c.vil + "  Karakol: " + c.posts + "  Kayıp: " + c.cas, x1 + half + 6, y1 + 32, INK_SOFT, false);
        List<Line> ls = new ArrayList<>();
        for (String s : c.general) ls.add(new Line(s, INK));
        drawLines(g, ls, x1, y1 + 46, x2, y2);
    }

    private void bar(GuiGraphics g, int x, int y, int w, String label, int v, int max, int color) {
        g.fill(x, y, x + w, y + 11, PAPER_DARK);
        int fw = (int) ((w - 2) * Math.min(1f, v / (float) Math.max(1, max)));
        g.fill(x + 1, y + 1, x + 1 + fw, y + 10, color);
        g.drawString(font, label + ": " + v, x + 3, y + 2, 0xFFFFFFFF, true);
    }

    private void drawGovernment(GuiGraphics g, GuiModel.Cn c, int x1, int y1, int x2, int y2) {
        List<Line> ls = new ArrayList<>();
        for (String t : c.info) ls.add(new Line(t, INK));
        if (!c.cab.isEmpty()) {
            ls.add(new Line("— Kabine / Komuta —", INK_SOFT));
            for (String t : c.cab) ls.add(new Line(t, INK));
        }
        if (!c.election.isEmpty()) {
            ls.add(new Line("— Seçim —", 0xFF1F4E8C));
            for (String t : c.election) ls.add(new Line(t, INK));
        }
        ls.add(new Line("— Ulusal kahramanlar —", 0xFF8A6D1F));
        if (c.heroes.isEmpty()) ls.add(new Line("Henüz kahraman yok.", INK_SOFT));
        for (String t : c.heroes) ls.add(new Line("★ " + t, INK));
        ls.add(new Line("— Kara liste —", 0xFF9B1C1C));
        if (c.blacklist.isEmpty()) ls.add(new Line("Kara listede kimse yok.", INK_SOFT));
        for (String t : c.blacklist) ls.add(new Line("✖ " + t, INK));
        if (model.uFaction != null) {
            ls.add(new Line("— Senin durumun —", 0xFF1F6B2B));
            ls.add(new Line("Kurum: " + model.uFaction + "  Rütbe: " + model.uRank + "  Puan: " + model.uPoints
                    + (model.uNext > 0 ? " / " + model.uNext : ""), INK));
            ls.add(new Line("Görev: " + model.uMission, INK));
        }
        drawLines(g, ls, x1, y1, x2, y2);
    }

    private void drawRanking(GuiGraphics g, GuiModel.Cn cur, int x1, int y1, int x2, int y2) {
        String[] titles = {"En güçlü ordu", "En iyi ekonomi", "En istikrarlı", "En yüksek refah", "En kalabalık", "En çok köy"};
        List<Line> ls = new ArrayList<>();
        for (int k = 0; k < titles.length; k++) {
            final int kk = k;
            List<GuiModel.Cn> l = new ArrayList<>(model.countries.values());
            l.sort((a, b) -> Integer.compare(val(b, kk), val(a, kk)));
            ls.add(new Line(titles[k], 0xFF1F4E8C));
            for (int i = 0; i < l.size() && i < 3; i++) {
                GuiModel.Cn o = l.get(i);
                ls.add(new Line((i + 1) + ". " + o.name + " — " + val(o, k) + (o == cur ? "   ◄" : ""), o == cur ? 0xFF8A2A1F : INK));
            }
        }
        drawLines(g, ls, x1, y1, x2, y2);
    }

    private static int val(GuiModel.Cn c, int k) {
        return switch (k) {
            case 0 -> c.mil;
            case 1 -> c.wealth;
            case 2 -> c.stab;
            case 3 -> c.welfare;
            case 4 -> c.pop;
            default -> c.vil;
        };
    }

    private void drawNews(GuiGraphics g, List<String> news, int x1, int y1, int x2, int y2, String empty) {
        List<Line> ls = new ArrayList<>();
        if (news.isEmpty()) ls.add(new Line(empty, INK_SOFT));
        for (String n : news) ls.add(new Line("• " + n, INK));
        drawLines(g, ls, x1, y1, x2, y2);
    }

    /** Kaydirilabilir, satir kaydirmali metin alani. */
    private void drawLines(GuiGraphics g, List<Line> lines, int x1, int y1, int x2, int y2) {
        int w = x2 - x1 - 8;
        List<FormattedCharSequence> seqs = new ArrayList<>();
        List<Integer> cols = new ArrayList<>();
        for (Line l : lines) {
            List<FormattedCharSequence> parts = font.split(Component.literal(l.text()), w);
            for (FormattedCharSequence p : parts) {
                seqs.add(p);
                cols.add(l.color());
            }
            seqs.add(FormattedCharSequence.EMPTY);
            cols.add(0);
        }
        int lh = 10;
        contentHeight = seqs.size() * lh;
        int view = y2 - y1;
        double max = Math.max(0, contentHeight - view);
        scroll = Math.max(0, Math.min(max, scroll));
        g.enableScissor(x1, y1, x2, y2);
        int y = y1 - (int) scroll;
        for (int i = 0; i < seqs.size(); i++) {
            if (y + lh >= y1 && y <= y2) g.drawString(font, seqs.get(i), x1 + 2, y, cols.get(i), false);
            y += lh;
        }
        g.disableScissor();
        if (max > 0) { // kaydirma cubugu
            int bh = Math.max(12, (int) (view * (view / (double) contentHeight)));
            int by = y1 + (int) ((view - bh) * (scroll / max));
            g.fill(x2 - 3, y1, x2, y2, PAPER_DARK);
            g.fill(x2 - 3, by, x2, by + bh, INK_SOFT);
        }
    }

    // ------------------------------------------------------------ harita

    private void drawMap(GuiGraphics g, GuiModel.Cn cur, int x1, int y1, int x2, int y2, int mx, int my) {
        int lx = x1, ly = y2 - 11;
        int top = y1, bottom = y2 - 14;
        g.fill(x1, top, x2, bottom, 0xFFC9BB92);
        g.fill(x1, top, x2, top + 1, INK);
        g.fill(x1, bottom - 1, x2, bottom, INK);
        g.fill(x1, top, x1 + 1, bottom, INK);
        g.fill(x2 - 1, top, x2, bottom, INK);

        Minecraft mc = Minecraft.getInstance();
        double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, minZ = Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
        for (GuiModel.Pt p : model.points) {
            minX = Math.min(minX, p.x());
            maxX = Math.max(maxX, p.x());
            minZ = Math.min(minZ, p.z());
            maxZ = Math.max(maxZ, p.z());
        }
        double pxw = 0, pzw = 0;
        boolean hasPlayer = mc.player != null;
        if (hasPlayer) {
            pxw = mc.player.getX();
            pzw = mc.player.getZ();
            minX = Math.min(minX, pxw);
            maxX = Math.max(maxX, pxw);
            minZ = Math.min(minZ, pzw);
            maxZ = Math.max(maxZ, pzw);
        }
        if (minX > maxX) return;
        double rx = Math.max(200, maxX - minX), rz = Math.max(200, maxZ - minZ);
        int pad = 12;
        double sc = Math.min((x2 - x1 - 2 * pad) / rx, (bottom - top - 2 * pad) / rz);
        final double fMinX = minX, fMinZ = minZ;
        java.util.function.DoubleUnaryOperator tx = wx -> x1 + pad + (wx - fMinX) * sc;
        java.util.function.DoubleUnaryOperator tz = wz -> top + pad + (wz - fMinZ) * sc;

        // bolge renkleri (basit etki alani) ve cephe cizgileri
        g.enableScissor(x1 + 1, top + 1, x2 - 1, bottom - 1);
        for (GuiModel.Pt p : model.points) {
            if (p.kind().equals("org")) continue;
            GuiModel.Cn o = model.countries.get(p.owner());
            if (o == null) continue;
            int rad = (int) ((p.kind().equals("capital") ? 260 : p.kind().equals("outpost") ? 90 : 120) * sc);
            int cx = (int) tx.applyAsDouble(p.x()), cz = (int) tz.applyAsDouble(p.z());
            for (int yy = -rad; yy <= rad; yy += 2) {
                int hw = (int) Math.sqrt(Math.max(0, (double) rad * rad - (double) yy * yy));
                g.fill(cx - hw, cz + yy, cx + hw, cz + yy + 2, 0x30000000 | (o.rgb & 0xFFFFFF));
            }
        }
        g.disableScissor();
        for (GuiModel.Front f : model.fronts) {
            int ax = (int) tx.applyAsDouble(f.ax()), az = (int) tz.applyAsDouble(f.az());
            int bx = (int) tx.applyAsDouble(f.bx()), bz = (int) tz.applyAsDouble(f.bz());
            int steps = Math.max(Math.abs(bx - ax), Math.abs(bz - az)) / 4;
            for (int i = 0; i <= steps; i += 2) {
                double t = steps == 0 ? 0 : i / (double) steps;
                int fx = (int) (ax + (bx - ax) * t), fz = (int) (az + (bz - az) * t);
                g.fill(fx, fz, fx + 2, fz + 2, 0xFFB03A2E);
            }
        }
        String hover = null;
        for (GuiModel.Pt p : model.points) {
            GuiModel.Cn o = model.countries.get(p.owner());
            int color = 0xFF000000 | (o == null ? 0x888888 : o.rgb);
            int sx = (int) tx.applyAsDouble(p.x()), sz = (int) tz.applyAsDouble(p.z());
            boolean mine = o != null && cur != null && o.id.equals(cur.id);
            switch (p.kind()) {
                case "capital" -> {
                    g.fill(sx - 4, sz - 4, sx + 5, sz + 5, 0xFF000000);
                    g.fill(sx - 3, sz - 3, sx + 4, sz + 4, color);
                    if (mine) g.fill(sx - 1, sz - 1, sx + 2, sz + 2, 0xFFFFFFFF);
                }
                case "village" -> {
                    g.fill(sx - 2, sz - 2, sx + 3, sz + 3, 0xFF000000);
                    g.fill(sx - 1, sz - 1, sx + 2, sz + 2, color);
                }
                case "outpost" -> {
                    g.fill(sx - 3, sz - 3, sx + 4, sz + 4, 0xFF000000);
                    g.fill(sx - 2, sz - 2, sx + 3, sz + 3, color);
                    g.fill(sx - 1, sz - 1, sx + 2, sz + 2, 0xFF000000);
                }
                default -> g.drawString(font, "x", sx - 2, sz - 4, 0xFFB03A2E, false);
            }
            if (p.kind().equals("capital") && o != null) {
                String nm = shorten(o.name, 14);
                g.drawString(font, nm, sx - font.width(nm) / 2, sz + 7, INK, false);
            }
            if (Math.abs(mx - sx) <= 5 && Math.abs(my - sz) <= 5) {
                String own = o == null ? "" : " (" + o.name + ")";
                hover = p.label() + own + "  [" + p.x() + ", " + p.z() + "]";
            }
        }
        if (hasPlayer) {
            int sx = (int) tx.applyAsDouble(pxw), sz = (int) tz.applyAsDouble(pzw);
            boolean blink = (System.currentTimeMillis() / 400) % 2 == 0;
            g.fill(sx - 3, sz - 3, sx + 4, sz + 4, 0xFF000000);
            g.fill(sx - 2, sz - 2, sx + 3, sz + 3, blink ? 0xFFFFFFFF : 0xFFFFD84A);
            if (Math.abs(mx - sx) <= 5 && Math.abs(my - sz) <= 5) hover = "Sen buradasın  [" + (int) pxw + ", " + (int) pzw + "]";
        }
        g.drawString(font, "Büyük kare: başkent  küçük: köy  siyah içli: karakol  x: örgüt  kırmızı çizgi: cephe  beyaz: sen", lx, ly, INK_SOFT, false);
        if (hover != null) g.renderTooltip(font, Component.literal(hover), mx, my);
    }

    // ------------------------------------------------------------ girdi

    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll -= scrollY * 14;
        return true;
    }
}
