package com.lacking.ulkeler.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Gazete ve televizyon ekranlari icin tum dunyanin ozetini tek bir metin olarak uretir.
 * Minecraft'a bagimli degildir (test edilebilir). Satir bicimi (alanlar '|' ile, son alan metin):
 * <pre>
 * M|gun|dunyaSavasi(0/1)
 * C|id|ad|renkRGB|yonetim|liderSatiri
 * S|id|nufus|yedek|yedekMax|ordu|istikrar|zenginlik|koy|kayip|refah|karakol
 * G|id|genel satir
 * Y|id|tur|metin                      (tur: info, cab, hero, blk, elec)
 * D|id|durumKodu|diplomasi satiri      (0 savas, 1 dusman/rakip, 2 tarafsiz, 3 dost/muttefik)
 * N|id|haber                           (id "*" = tum dunya)
 * P|tur|sahipId|x|z|etiket             (tur: capital, village, outpost, org)
 * F|a|b|ax|az|bx|bz                    (savas cephesi)
 * U|taraf|puan|rutbe|siradakiPuan|gorev   (bakan oyuncu)
 * </pre>
 */
public final class GuiData {
    private GuiData() {}

    private static String clean(String s) {
        return s.replace('\n', ' ').replace('\r', ' ').replace('|', '/');
    }

    public static String build(WorldModel m) {
        return build(m, null);
    }

    public static String build(WorldModel m, PlayerRec viewer) {
        List<String> L = new ArrayList<>();
        L.add("M|" + m.step + "|" + (m.wwActive ? 1 : 0));
        for (Country c : m.countries.values()) {
            L.add("C|" + c.id + "|" + clean(c.name) + "|" + Palette.rgb(c.colorName) + "|" + c.gov.displayName + "|"
                    + clean(c.leaderLine()));
            L.add("S|" + c.id + "|" + c.population + "|" + c.manpower + "|" + c.maxManpower() + "|" + c.military + "|"
                    + c.stability + "|" + c.wealth + "|" + c.villages.size() + "|" + c.casualties + "|" + c.welfare + "|"
                    + m.outpostsOf(c.id));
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
                if (o.target.equals(c.id)) {
                    L.add("G|" + c.id + "|İçeride örgüt: " + clean(o.name) + " (güç " + o.strength
                            + (o.siege > 0 ? ", BAŞKENTİ KUŞATIYOR" : "") + ")");
                }
                if (o.sponsor.equals(c.id)) L.add("G|" + c.id + "|Desteklediği örgüt: " + clean(o.name) + " (" + m.get(o.target).name + " içinde)");
            }
            // yonetim sekmesi
            L.add("Y|" + c.id + "|info|Yönetim şekli: " + c.gov.displayName + " (otorite %" + Math.round(c.authority * 100)
                    + ", serbest piyasa %" + Math.round(c.economy * 100) + ")");
            L.add("Y|" + c.id + "|info|" + c.gov.leaderTitle + ": " + clean(c.leader) + (c.leaderPlayer.isEmpty() ? "" : " [oyuncu]")
                    + " — " + c.leaderTerm + " gündür görevde" + (c.leaderVacant > 0 ? " (makam boş, geçiş süreci)" : ""));
            L.add("Y|" + c.id + "|info|Savaş ekonomisi: " + (m.isAtWarWithAnyone(c.id) ? "AKTİF" : "yok")
                    + "   Güç sarhoşluğu: " + c.hubris + "   Vahşet sicili: " + c.atrocity + "   Resmî savaş kaybı: " + c.warDead);
            for (String[] z : c.cabinet) L.add("Y|" + c.id + "|cab|" + z[0] + ": " + clean(z[1]));
            for (String[] h : c.heroes) L.add("Y|" + c.id + "|hero|" + clean(h[0]) + " — " + clean(h[1]) + " (Gün " + h[2] + ")");
            for (String b : c.blacklist) {
                String nm = b.startsWith("org:") ? (m.orgByFaction(b) == null ? b : m.orgByFaction(b).name + " (örgüt)")
                        : (m.get(b) == null ? b : m.get(b).name);
                L.add("Y|" + c.id + "|blk|" + clean(nm));
            }
            for (PlayerRec p : m.players.values()) {
                if (p.heatOf(c.id) >= 3) L.add("Y|" + c.id + "|blk|" + clean(p.name) + " (aranan oyuncu)");
            }
            for (String e : PlayerLogic.electionLines(m, c)) L.add("Y|" + c.id + "|elec|" + clean(e));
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
        for (Outpost q : m.outposts) L.add("P|outpost|" + q.owner + "|" + q.x + "|" + q.z + "|Karakol");
        for (Organization o : m.orgs) {
            if (o.resolved) L.add("P|org|" + o.target + "|" + o.hx + "|" + o.hz + "|" + clean(o.name));
        }
        for (Organization o : m.orgs) {
            Country t = m.get(o.target);
            L.add("O|" + o.id + "|" + clean(o.name) + "|" + (t == null ? "?" : clean(t.name)) + "|" + o.strength + "|" + o.siege);
        }
        for (Country c : m.countries.values()) {
            if (!c.isRepublic() || c.candidates.isEmpty()) continue;
            float[] sh = Dynamics.shares(m, c, new java.util.Random(1), false);
            for (int i = 0; i < c.candidates.size(); i++) {
                Candidate k = c.candidates.get(i);
                L.add("K|" + c.id + "|" + (i + 1) + "|" + clean(k.name) + "|" + clean(k.party) + "|" + Math.round(sh[i]) + "|"
                        + (k.playerUuid.isEmpty() ? 0 : 1));
            }
        }
        for (War w : m.wars) {
            Country a = m.get(w.a), b = m.get(w.b);
            L.add("F|" + w.a + "|" + w.b + "|" + a.capX + "|" + a.capZ + "|" + b.capX + "|" + b.capZ);
        }
        for (String n : m.newsFor("", 40)) L.add("N|*|" + clean(n));
        if (viewer != null) {
            String msg = viewer.mission.active() ? clean(viewer.mission.describe(m)) : "yok";
            L.add("U|" + viewer.faction + "|" + viewer.points + "|" + viewer.rank().displayName + "|" + viewer.nextThreshold() + "|" + msg);
        }
        return String.join("\n", L);
    }
}
