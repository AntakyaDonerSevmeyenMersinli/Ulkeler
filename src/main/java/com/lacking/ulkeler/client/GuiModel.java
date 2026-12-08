package com.lacking.ulkeler.client;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** GuiData metninin istemci tarafi okunmus hali. */
public final class GuiModel {
    public static final class Cn {
        public String id, name, gov, leader;
        public int rgb, pop, mp, mpMax, mil, stab, wealth, vil, cas, welfare, posts;
        public final List<String> general = new ArrayList<>();
        public final List<Dip> dip = new ArrayList<>();
        public final List<String> news = new ArrayList<>();
        public final List<String> info = new ArrayList<>(), cab = new ArrayList<>(), heroes = new ArrayList<>(),
                blacklist = new ArrayList<>(), election = new ArrayList<>();
    }

    public record Org(int id, String name, String target, int strength, boolean siege) {}

    public record Cand(String country, int idx, String name, String party, int pct, boolean player) {}

    public record Front(String a, String b, int ax, int az, int bx, int bz) {}

    public record Dip(int code, String text) {}

    public record Pt(String kind, String owner, int x, int z, String label) {}

    public final Map<String, Cn> countries = new LinkedHashMap<>();
    public final List<Pt> points = new ArrayList<>();
    public final List<String> worldNews = new ArrayList<>();
    public int step;
    public boolean worldWar;
    public final List<Front> fronts = new ArrayList<>();
    public final List<Org> orgs = new ArrayList<>();
    public final List<Cand> candidates = new ArrayList<>();
    /** Oyuncu bilgisi (U satiri): yoksa null. */
    public String uFaction, uRank, uMission;
    public int uPoints, uNext;

    public static GuiModel parse(String data) {
        GuiModel g = new GuiModel();
        for (String line : data.split("\n")) {
            try {
                String[] p;
                switch (line.isEmpty() ? ' ' : line.charAt(0)) {
                    case 'M' -> {
                        p = line.split("\\|");
                        g.step = Integer.parseInt(p[1]);
                        g.worldWar = p.length > 2 && p[2].equals("1");
                    }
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
                        p = line.split("\\|", 12);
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
                            if (p.length > 10) c.welfare = Integer.parseInt(p[10]);
                            if (p.length > 11) c.posts = Integer.parseInt(p[11]);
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
                    case 'Y' -> {
                        p = line.split("\\|", 4);
                        Cn c = g.countries.get(p[1]);
                        if (c != null) {
                            switch (p[2]) {
                                case "cab" -> c.cab.add(p[3]);
                                case "hero" -> c.heroes.add(p[3]);
                                case "blk" -> c.blacklist.add(p[3]);
                                case "elec" -> c.election.add(p[3]);
                                default -> c.info.add(p[3]);
                            }
                        }
                    }
                    case 'O' -> {
                        p = line.split("\\|");
                        g.orgs.add(new Org(Integer.parseInt(p[1]), p[2], p[3], Integer.parseInt(p[4]), !p[5].equals("0")));
                    }
                    case 'K' -> {
                        p = line.split("\\|");
                        g.candidates.add(new Cand(p[1], Integer.parseInt(p[2]), p[3], p[4], Integer.parseInt(p[5]), p[6].equals("1")));
                    }
                    case 'F' -> {
                        p = line.split("\\|");
                        g.fronts.add(new Front(p[1], p[2], Integer.parseInt(p[3]), Integer.parseInt(p[4]),
                                Integer.parseInt(p[5]), Integer.parseInt(p[6])));
                    }
                    case 'U' -> {
                        p = line.split("\\|", 6);
                        g.uFaction = p[1];
                        g.uPoints = Integer.parseInt(p[2]);
                        g.uRank = p[3];
                        g.uNext = Integer.parseInt(p[4]);
                        g.uMission = p[5];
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
