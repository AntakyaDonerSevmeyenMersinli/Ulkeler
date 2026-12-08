package com.lacking.ulkeler.model;

/** Oyuncuya verilen gorev. type: KILL, VISIT, DELIVER, HUNT. */
public final class Mission {
    public String type = "";
    /** KILL: dusman fraksiyon id'si. */
    public String target = "";
    public int need;
    public int progress;
    public int x;
    public int z;
    public int radius = 25;
    public String label = "";
    /** DELIVER: esya id'si (ornek minecraft:iron_ingot). */
    public String item = "";
    public int points;
    public String rewardItem = "minecraft:emerald";
    public int rewardCount = 3;

    public boolean active() {
        return !type.isEmpty();
    }

    public String describe(WorldModel m) {
        return switch (type) {
            case "KILL" -> {
                String n = m.factionName(target);
                yield n + " askerlerinden " + need + " tanesini etkisiz hale getir (" + progress + "/" + need + ").";
            }
            case "HUNT" -> "Bölgedeki düşman canavarlardan " + need + " tanesini temizle (" + progress + "/" + need + ").";
            case "VISIT" -> label + " bölgesine git: x " + x + ", z " + z + " (" + radius + " blok yakınına).";
            case "DELIVER" -> need + " adet " + item.replace("minecraft:", "") + " teslim et (Görev Panosu'nda 'Teslim et').";
            default -> "Görev yok.";
        };
    }

    public String serialize() {
        return String.join("~", type, target, "" + need, "" + progress, "" + x, "" + z, "" + radius,
                label.replace('~', ' ').replace('|', ' '), item, "" + points, rewardItem, "" + rewardCount);
    }

    public static Mission parse(String s) {
        Mission m = new Mission();
        if (s == null || s.isEmpty()) return m;
        String[] p = s.split("~", -1);
        if (p.length < 12) return m;
        m.type = p[0];
        m.target = p[1];
        m.need = Integer.parseInt(p[2]);
        m.progress = Integer.parseInt(p[3]);
        m.x = Integer.parseInt(p[4]);
        m.z = Integer.parseInt(p[5]);
        m.radius = Integer.parseInt(p[6]);
        m.label = p[7];
        m.item = p[8];
        m.points = Integer.parseInt(p[9]);
        m.rewardItem = p[10];
        m.rewardCount = Integer.parseInt(p[11]);
        return m;
    }
}
