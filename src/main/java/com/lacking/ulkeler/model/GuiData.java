package com.lacking.ulkeler.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Gazete ve televizyon ekranlari icin tum dunyanin ozetini tek bir metin olarak uretir.
 * Minecraft'a bagimli degildir (test edilebilir). Satir bicimi (alanlar '|' ile, son alan metin):
 * <pre>
 * C|id|ad|renkRGB|yonetim|liderSatiri
 * S|id|nufus|yedek|yedekMax|ordu|istikrar|zenginlik|koy|kayip
 * G|id|genel satir
 * D|id|durumKodu|diplomasi satiri      (0 savas, 1 dusman/rakip, 2 tarafsiz, 3 dost/muttefik)
 * N|id|haber                           (id "*" = tum dunya)
 * P|tur|sahipId|x|z|etiket             (tur: capital, village, outpost, org)
 * </pre>
 */
public final class GuiData {
    private GuiData() {}

    private static String clean(String s) {
        return s.replace('\n', ' ').replace('\r', ' ');
    }

    public static String build(WorldModel m) {
        List<String> L = new ArrayList<>();
        L.add("M|" + m.step);
        for (Country c : m.countries.values()) {
            L.add("C|" + c.id + "|" + clean(c.name) + "|" + Palette.rgb(c.colorName) + "|" + c.gov.displayName + "|"
                    + clean(c.leaderLine()));
            L.add("S|" + c.id + "|" + c.population + "|" + c.manpower + "|" + c.maxManpower() + "|" + c.military + "|"
                    + c.stability + "|" + c.wealth + "|" + c.villages.size() + "|" + c.casualties);
            L.add("G|" + c.id + "|Yönetim: " + c.gov.displayName);
            L.add("G|" + c.id + "|Lider: " + clean(c.leaderLine()));
            L.add("G|" + c.id + "|Başkent: " + c.capX + ", " + c.capitalY() + ", " + c.capZ);
            if (!c.sponsor.isEmpty() && m.get(c.sponsor) != null) L.add("G|" + c.id + "|Destekleyen: " + m.get(c.sponsor).name);
            StringBuilder al = new StringBuilder();
            for (String a : c.allies) if (m.get(a) != null) al.append(al.length() > 0 ? ", " : "").append(m.get(a).name);
            L.add("G|" + c.id + "|Müttefikler: " + (al.length() == 0 ? "yok" : al));
            StringBuilder war = new StringBuilder();
            for (War w : m.wars) if (w.involves(c.id)) war.append(war.length() > 0 ? ", " : "").append(m.get(w.other(c.id)).name);
            L.add("G|" + c.id + "|Savaşta: " + (war.length() == 0 ? "hayır" : war));
            for (Organization o : m.orgs) {
                if (o.target.equals(c.id)) L.add("G|" + c.id + "|İçeride örgüt: " + o.name + " (güç " + o.strength + ")");
                if (o.sponsor.equals(c.id)) L.add("G|" + c.id + "|Desteklediği örgüt: " + o.name + " (" + m.get(o.target).name + " içinde)");
            }
            for (Country o : m.countries.values()) {
                if (o == c) continue;
                RelationStatus st = m.statusOf(c.id, o.id);
                int code = switch (st) {
                    case SAVASTA -> 0;
                    case DUSMAN, RAKIP -> 1;
                    case TARAFSIZ -> 2;
                    default -> 3;
                };
                L.add("D|" + c.id + "|" + code + "|" + o.name + ": " + st.displayName + " (" + m.rel(c.id, o.id) + ")");
            }
            for (String n : m.newsFor(c.id, 30)) L.add("N|" + c.id + "|" + clean(n));
            L.add("P|capital|" + c.id + "|" + c.capX + "|" + c.capZ + "|" + clean(c.name) + " başkenti");
            for (long v : c.villages) L.add("P|village|" + c.id + "|" + VillageKey.x(v) + "|" + VillageKey.z(v) + "|Köy");
        }
        for (var e : m.outposts.entrySet()) {
            L.add("P|outpost|" + e.getValue() + "|" + VillageKey.x(e.getKey()) + "|" + VillageKey.z(e.getKey()) + "|Karakol");
        }
        for (Organization o : m.orgs) {
            if (o.resolved) L.add("P|org|" + o.target + "|" + o.hx + "|" + o.hz + "|" + clean(o.name));
        }
        for (String n : m.newsFor("", 40)) L.add("N|*|" + clean(n));
        return String.join("\n", L);
    }
}
