package com.lacking.ulkeler.client;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** GuiData metninin istemci tarafi okunmus hali. */
public final class GuiModel {
    public static final class Cn {
        public String id, name, gov, leader;
        public int rgb, pop, mp, mpMax, mil, stab, wealth, vil, cas;
        public final List<String> general = new ArrayList<>();
        public final List<Dip> dip = new ArrayList<>();
        public final List<String> news = new ArrayList<>();
    }

    public record Dip(int code, String text) {}

    public record Pt(String kind, String owner, int x, int z, String label) {}

    public final Map<String, Cn> countries = new LinkedHashMap<>();
    public final List<Pt> points = new ArrayList<>();
    public final List<String> worldNews = new ArrayList<>();
    public int step;

    public static GuiModel parse(String data) {
        GuiModel g = new GuiModel();
        for (String line : data.split("\n")) {
            try {
                String[] p;
                switch (line.isEmpty() ? ' ' : line.charAt(0)) {
                    case 'M' -> g.step = Integer.parseInt(line.split("\\|", 2)[1]);
                    case 'C' -> {
                        p = line.split("\\|", 6);
                        Cn c = new Cn();
                        c.id = p[1];
                        c.name = p[2];
                        c.rgb = Integer.parseInt(p[3]);
                        c.gov = p[4];
                        c.leader = p[5];
                        g.countries.put(c.id, c);
                    }
                    case 'S' -> {
                        p = line.split("\\|", 10);
                        Cn c = g.countries.get(p[1]);
                        if (c != null) {
                            c.pop = Integer.parseInt(p[2]);
                            c.mp = Integer.parseInt(p[3]);
                            c.mpMax = Integer.parseInt(p[4]);
                            c.mil = Integer.parseInt(p[5]);
                            c.stab = Integer.parseInt(p[6]);
                            c.wealth = Integer.parseInt(p[7]);
                            c.vil = Integer.parseInt(p[8]);
                            c.cas = Integer.parseInt(p[9]);
                        }
                    }
                    case 'G' -> {
                        p = line.split("\\|", 3);
                        Cn c = g.countries.get(p[1]);
                        if (c != null) c.general.add(p[2]);
                    }
                    case 'D' -> {
                        p = line.split("\\|", 4);
                        Cn c = g.countries.get(p[1]);
                        if (c != null) c.dip.add(new Dip(Integer.parseInt(p[2]), p[3]));
                    }
                    case 'N' -> {
                        p = line.split("\\|", 3);
                        if (p[1].equals("*")) {
                            g.worldNews.add(p[2]);
                        } else {
                            Cn c = g.countries.get(p[1]);
                            if (c != null) c.news.add(p[2]);
                        }
                    }
                    case 'P' -> {
                        p = line.split("\\|", 6);
                        g.points.add(new Pt(p[1], p[2], Integer.parseInt(p[3]), Integer.parseInt(p[4]), p[5]));
                    }
                    default -> { }
                }
            } catch (RuntimeException ignored) {
                // bozuk satiri atla
            }
        }
        return g;
    }

    /** Koyu renkler koyu zeminde okunmaz; cok koyuysa aciltir. */
    public static int readable(int rgb) {
        int r = (rgb >> 16) & 255, gr = (rgb >> 8) & 255, b = rgb & 255;
        double lum = 0.299 * r + 0.587 * gr + 0.114 * b;
        if (lum >= 90) return rgb;
        int add = (int) (90 - lum) + 30;
        return (Math.min(255, r + add) << 16) | (Math.min(255, gr + add) << 8) | Math.min(255, b + add);
    }
}
