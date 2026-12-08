package com.lacking.ulkeler.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Tum ulkelerin durumu ve diplomasi simulasyonu. Minecraft'a bagimli DEGIL.
 * Hicbir sey rastgele degil: her olay iliskilere, ideolojiye ve askeri guce dayanir
 * (rastgelelik sadece son kararda kucuk bir zar olarak kullanilir).
 */
public final class WorldModel {
    public static int MAX_EVENTS = 300;

    public final Map<String, Country> countries = new LinkedHashMap<>();
    public final List<Organization> orgs = new ArrayList<>();
    public final List<War> wars = new ArrayList<>();
    public final List<Operation> ops = new ArrayList<>();
    public final List<String[]> events = new ArrayList<>(); // {step, text, ids(virgullu)}
    public int step = 0;
    public long seed;
    public int nextId = 1;
    public boolean villagesScanned = false;
    /** Karakollar (sinir ve isgal edilen koylerin yaninda). */
    public final List<Outpost> outposts = new ArrayList<>();
    /** Kayitli oyuncular (uuid -> kayit). */
    public final Map<String, PlayerRec> players = new LinkedHashMap<>();
    public boolean wwActive = false;
    public int wwStart = 0;
    public int wwEnd = -100;
    /** Lideri oldurulen ulkeler: gecis suresi dolunca yeni isim secilir. */
    public final Set<String> leaderWasKilled = new HashSet<>();
    /** Lider olunce yeni liderin gelmesi icin gereken adim sayisi (config'den ayarlanir). */
    public static int SUCCESSION_STEPS = 3;

    public WorldModel(long seed) {
        this.seed = seed;
    }

    // ------------------------------------------------------------ yardimcilar

    public Country get(String id) {
        return countries.get(id);
    }

    public int rel(String a, String b) {
        Country c = countries.get(a);
        if (c == null) return 0;
        return c.relations.getOrDefault(b, 0);
    }

    public void setRel(String a, String b, int v) {
        v = Math.max(-100, Math.min(100, v));
        countries.get(a).relations.put(b, v);
        countries.get(b).relations.put(a, v);
    }

    public boolean isAtWar(String a, String b) {
        for (War w : wars) {
            if (w.involves(a) && w.involves(b)) return true;
        }
        return false;
    }

    public boolean isAtWarWithAnyone(String a) {
        for (War w : wars) if (w.involves(a)) return true;
        return false;
    }

    public RelationStatus statusOf(String a, String b) {
        if (isAtWar(a, b)) return RelationStatus.SAVASTA;
        if (countries.get(a).allies.contains(b)) return RelationStatus.MUTTEFIK;
        int r = rel(a, b);
        if (r >= 40) return RelationStatus.DOST;
        if (r <= -70) return RelationStatus.DUSMAN;
        if (r <= -35) return RelationStatus.RAKIP;
        return RelationStatus.TARAFSIZ;
    }

    public float ideologyDistance(Country a, Country b) {
        float da = a.authority - b.authority;
        float de = a.economy - b.economy;
        return (float) Math.sqrt(da * da + de * de) / 1.414f;
    }

    public Country ownerOfVillage(long key) {
        for (Country c : countries.values()) if (c.villages.contains(key)) return c;
        return null;
    }

    public void addVillage(String countryId, int x, int z) {
        long k = VillageKey.pack(x, z);
        for (Country c : countries.values()) if (c.villages.contains(k)) return;
        Country c = countries.get(countryId);
        if (c != null) c.villages.add(k);
    }

    public void addEvent(String text, String... ids) {
        events.add(new String[]{Integer.toString(step), text, String.join(",", ids)});
        while (events.size() > MAX_EVENTS) events.remove(0);
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    // ------------------------------------------------------------ varsayilan dunya

    public static final String[][] ROSTER = {
            // id, ad, yonetim, authority, economy, ask.guc, renk
            {"demirkale", "Demirkale Cumhuriyeti", "CUMHURIYET", "0.40", "0.60", "70", "gray"},
            {"altinkrallik", "Altın Krallık", "KRALLIK", "0.70", "0.75", "60", "yellow"},
            {"kizilkonfederasyon", "Kızıl Konfederasyon", "TEK_PARTI", "0.85", "0.10", "85", "red"},
            {"ozgurovalar", "Özgür Ovalar Birliği", "DEMOKRASI", "0.15", "0.85", "55", "lime"},
            {"karakartal", "Kara Kartal Cuntası", "ASKERI_JUNTA", "0.95", "0.40", "90", "black"},
            {"kutsalvaha", "Kutsal Vaha Devleti", "TEOKRASI", "0.80", "0.30", "50", "cyan"},
            {"mavitaht", "Mavi Taht Krallığı", "KRALLIK", "0.65", "0.55", "65", "blue"},
            {"zumrutkrallik", "Zümrüt Krallık", "KRALLIK", "0.60", "0.70", "58", "green"},
            {"bakirkrallik", "Bakır Hanedanlığı", "KRALLIK", "0.75", "0.45", "62", "orange"},
    };

    public static WorldModel createDefault(long seed, int spawnX, int spawnZ, int radius) {
        WorldModel m = new WorldModel(seed);
        Random r = new Random(seed);
        int n = ROSTER.length;
        for (int i = 0; i < n; i++) {
            m.addRosterCountry(i, n, spawnX, spawnZ, radius, r, 20);
        }
        List<Country> list = new ArrayList<>(m.countries.values());
        for (int i = 0; i < list.size(); i++) {
            for (int j = i + 1; j < list.size(); j++) {
                Country a = list.get(i), b = list.get(j);
                int v = Math.round(60 - 170 * m.ideologyDistance(a, b)) + r.nextInt(11) - 5;
                m.setRel(a.id, b.id, v);
            }
        }
        for (Country c : list) Dynamics.addBorderOutposts(m, c, 2, r);
        m.addEvent("Dünya haritası çizildi: " + n + " ülke birbirini tanıyor.");
        return m;
    }

    private void addRosterCountry(int i, int n, int spawnX, int spawnZ, int radius, Random r, int angOffset) {
        String[] d = ROSTER[i];
        double ang = Math.toRadians(360.0 / n * i + angOffset);
        int cx = spawnX + (int) Math.round(Math.cos(ang) * radius);
        int cz = spawnZ + (int) Math.round(Math.sin(ang) * radius);
        placeRosterCountry(d, cx, cz, r);
    }

    private void placeRosterCountry(String[] d, int cx, int cz, Random r) {
        GovernmentType g = GovernmentType.valueOf(d[2]);
        Country c = new Country(d[0], d[1], g, Names.person(r), Float.parseFloat(d[3]),
                Float.parseFloat(d[4]), Integer.parseInt(d[5]), cx, cz);
        c.colorName = d[6];
        countries.put(c.id, c);
        Dynamics.initCountry(this, c, r);
    }

    /**
     * Eski kayitli dunyalar icin: eksik ulkeleri (yeni krallıklar) ekler, yeni alanlari doldurur.
     * Yeni ulkeler mevcut 6 ulkenin arasina dusen bosluklara kurulur.
     */
    public void migrate(int spawnX, int spawnZ, int radius) {
        Random r = new Random(seed ^ 0x5DEECE66DL);
        int added = 0;
        int[] gaps = {50, 170, 290, 110, 230, 350};
        for (String[] d : ROSTER) {
            if (countries.containsKey(d[0])) continue;
            double ang = Math.toRadians(gaps[added % gaps.length]);
            int cx = spawnX + (int) Math.round(Math.cos(ang) * radius);
            int cz = spawnZ + (int) Math.round(Math.sin(ang) * radius);
            placeRosterCountry(d, cx, cz, r);
            Country nc = countries.get(d[0]);
            for (Country o : countries.values()) {
                if (o == nc) continue;
                int v = Math.round(60 - 170 * ideologyDistance(nc, o)) + r.nextInt(11) - 5;
                setRel(nc.id, o.id, v);
            }
            addEvent(nc.name + " dünya sahnesine çıktı; diğer ülkeler onu tanıdı.", nc.id);
            added++;
        }
        for (Country c : countries.values()) {
            if (c.cabinet.isEmpty()) Dynamics.cabinet(c, r);
            if (c.isRepublic() && c.nextElection == 0) c.nextElection = step + 6 + r.nextInt(Dynamics.TERM);
            if (outpostsOf(c.id) == 0) Dynamics.addBorderOutposts(this, c, 2, r);
        }
    }

    public static String randomName(Random r) {
        return Names.person(r);
    }

    // ------------------------------------------------------------ karakol / oyuncu yardimcilari

    public Outpost addOutpost(String owner, int x, int z, String kind) {
        Outpost o = new Outpost(nextId++, owner, x, z, kind);
        outposts.add(o);
        return o;
    }

    public int outpostsOf(String owner) {
        int n = 0;
        for (Outpost o : outposts) if (o.owner.equals(owner)) n++;
        return n;
    }

    /** Baskentin savunma guclendirmesi (garnizon, oyunda ne kadar asker varsa model sayisindan). */
    public int garrisonStrength(String countryId) {
        Country c = countries.get(countryId);
        return c == null ? 0 : c.capitalGarrison() * 2;
    }

    public String factionName(String id) {
        Country c = countries.get(id);
        if (c != null) return c.name;
        Organization o = orgByFaction(id);
        return o != null ? o.name : id;
    }

    public PlayerRec player(String uuid, String name) {
        PlayerRec p = players.get(uuid);
        if (p == null) {
            p = new PlayerRec(uuid, name);
            players.put(uuid, p);
        } else if (name != null && !name.isEmpty()) {
            p.name = name;
        }
        return p;
    }

    // ------------------------------------------------------------ dusmanlik / orgut yardimcilari

    public Organization orgById(int id) {
        for (Organization o : orgs) if (o.id == id) return o;
        return null;
    }

    public Organization orgByFaction(String faction) {
        if (!faction.startsWith("org:")) return null;
        try {
            return orgById(Integer.parseInt(faction.substring(4)));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Iki fraksiyon (ulke id'si ya da "org:N") birbirine dusman mi?
     * Ulke-ulke: savasta mi. Orgut-ulke: orgut o ulkeye karsi mi. Orgut-orgut: hayir.
     */
    public boolean hostile(String a, String b) {
        if (a.isEmpty() || b.isEmpty() || a.equals(b)) return false;
        boolean ao = a.startsWith("org:"), bo = b.startsWith("org:");
        if (ao && bo) return false;
        if (ao) {
            Organization o = orgByFaction(a);
            return o != null && o.target.equals(b);
        }
        if (bo) {
            Organization o = orgByFaction(b);
            return o != null && o.target.equals(a);
        }
        return isAtWar(a, b);
    }

    /** Dost mu: ayni fraksiyon, muttefik ya da bir orgutle destekcisi. Dost ateşi korumasi icin. */
    public boolean friendly(String a, String b) {
        if (a.isEmpty() || b.isEmpty()) return false;
        if (a.equals(b)) return true;
        Organization oa = orgByFaction(a), ob = orgByFaction(b);
        if (oa != null && oa.sponsor.equals(b)) return true;
        if (ob != null && ob.sponsor.equals(a)) return true;
        Country ca = countries.get(a);
        return ca != null && ca.allies.contains(b);
    }

    /** Lider oldurulunce: istikrar duser, makam bos kalir; baskenti kusatan orgut oldurduyse darbe gerceklesir. */
    public void leaderKilled(String id, String by) {
        leaderKilled(id, by, "");
    }

    /** killerFaction: katilin fraksiyonu ("org:N" ise ve o orgut bu ulkeyi kusatiyorsa baskent dusmus sayilir). */
    public void leaderKilled(String id, String by, String killerFaction) {
        Country c = countries.get(id);
        if (c == null || c.leaderVacant > 0) return;
        Organization o = orgByFaction(killerFaction);
        if (o != null && o.target.equals(id) && o.siege > 0) {
            Dynamics.capitalFallen(this, o, c, new Random(seed + step * 17L + id.hashCode()));
            return;
        }
        String old = c.leader;
        c.stability = clamp(c.stability - 30, 0, 100);
        c.leaderVacant = Math.max(1, SUCCESSION_STEPS);
        c.leaderPlayer = "";
        leaderWasKilled.add(id);
        addEvent(c.gov.leaderTitle + " " + old + " öldürüldü (" + by + ")! " + c.name
                + " karışıklık içinde; makam " + c.leaderVacant + " gün boş kalacak, sonra yeni lider belirlenecek.", id);
    }

    /** Bir asker oldu: nufus azalir; orgut uyesiyse orgut zayiflar. */
    public void soldierDied(String faction) {
        Country c = countries.get(faction);
        if (c != null) {
            c.population = Math.max(300, c.population - 5);
            c.casualties++;
            if (c.casualties % 10 == 0) {
                addEvent(c.name + " ordusu ağır kayıp veriyor: toplam " + c.casualties
                        + " asker öldü, nüfus " + c.population + "'e düştü.", c.id);
            }
            return;
        }
        Organization o = orgByFaction(faction);
        if (o != null) o.strength = Math.max(0, o.strength - 1);
    }

    /** Yedek asker al (spawn etmeden once). Yedek yoksa false: bu fraksiyon yeni asker cikaramaz. */
    public boolean takeManpower(String faction) {
        Country c = countries.get(faction);
        if (c != null) {
            if (c.manpower <= 0) return false;
            c.manpower--;
            return true;
        }
        Organization o = orgByFaction(faction);
        if (o != null) {
            if (o.manpower <= 0) return false;
            o.manpower--;
            return true;
        }
        return false;
    }

    /** Gercek zamanli yavas asker yetistirme (oyunda dakikada bir cagrilir). rate = ayarlanabilir carpan. */
    public void recruitTick(double rate) {
        for (Country c : countries.values()) {
            float stab = 0.5f + c.stability / 100f * 0.7f;
            c.recruitProgress += (float) (c.population * 0.02f * stab * (0.5f + c.welfare / 100f) * rate);
            while (c.recruitProgress >= 800f) {
                c.recruitProgress -= 800f;
                if (c.manpower < c.maxManpower()) c.manpower++;
            }
            if (c.manpower >= c.maxManpower()) c.recruitProgress = Math.min(c.recruitProgress, 799f);
        }
        for (Organization o : orgs) {
            o.recruitProgress += (float) (o.strength * 3f * rate);
            while (o.recruitProgress >= 800f) {
                o.recruitProgress -= 800f;
                if (o.manpower < 10) o.manpower++;
            }
            if (o.manpower >= 10) o.recruitProgress = Math.min(o.recruitProgress, 799f);
        }
    }

    // ------------------------------------------------------------ simulasyon adimi

    public void step() {
        Dynamics.step(this);
    }

    /** Gercek zamanli yavas asker yetistirme (oyunda dakikada bir cagrilir). rate = ayarlanabilir carpan. */
    // (recruitTick yukarida tanimlidir)

    // ------------------------------------------------------------ gazete

    public List<String> describe(String id) {
        Country c = countries.get(id);
        List<String> out = new ArrayList<>();
        if (c == null) return out;
        out.add(c.name + " — " + c.gov.displayName);
        out.add("Lider: " + c.leaderLine());
        out.add("Başkent: " + Waypoint.of(c.name + " Başkenti", c.capX, c.capitalY(), c.capZ));
        out.add("Ordu gücü: " + c.military + "   Nüfus: " + c.population + "   Yedek asker: " + c.manpower + "/" + c.maxManpower());
        out.add("İstikrar: " + c.stability + "/100   Refah: " + c.welfare + "/100   Köy sayısı: " + c.villages.size());
        int vi = 1;
        for (long v : c.villages) {
            out.add("  Köy " + (vi++) + ": " + Waypoint.of(c.name + " köyü " + (vi - 1), VillageKey.x(v), 70, VillageKey.z(v)));
        }
        if (!c.sponsor.isEmpty()) out.add("Destekleyen: " + countries.get(c.sponsor).name);
        StringBuilder al = new StringBuilder();
        for (String a : c.allies) al.append(al.length() > 0 ? ", " : "").append(countries.get(a).name);
        out.add("Müttefikler: " + (al.length() == 0 ? "yok" : al));
        StringBuilder war = new StringBuilder();
        for (War w : wars) if (w.involves(id)) war.append(war.length() > 0 ? ", " : "").append(countries.get(w.other(id)).name);
        out.add("Savaşta: " + (war.length() == 0 ? "hayır" : war));
        StringBuilder en = new StringBuilder();
        for (Country o : countries.values()) {
            if (o == c) continue;
            RelationStatus s = statusOf(id, o.id);
            if (s == RelationStatus.DUSMAN || s == RelationStatus.RAKIP) {
                en.append(en.length() > 0 ? ", " : "").append(o.name).append(" (").append(s.displayName).append(")");
            }
        }
        out.add("Düşman/rakipler: " + (en.length() == 0 ? "yok" : en));
        for (Organization o : orgs) {
            String where = o.resolved ? " Üs: " + Waypoint.of(o.name + " üssü", o.hx, o.hy == 0 ? 70 : o.hy, o.hz) : "";
            if (o.target.equals(id)) out.add("İçeride örgüt: " + o.name + " (güç " + o.strength + ", "
                    + (o.sponsor.isEmpty() ? "halk kökenli" : "destekçi: " + countries.get(o.sponsor).name) + ")" + where);
            if (o.sponsor.equals(id)) out.add("Desteklediği örgüt: " + o.name + " (" + countries.get(o.target).name + " içinde)" + where);
        }
        return out;
    }

    /** Son n haber (en yeni basta). id bos ise tum dunya. */
    public List<String> newsFor(String id, int n) {
        List<String> out = new ArrayList<>();
        for (int i = events.size() - 1; i >= 0 && out.size() < n; i--) {
            String[] e = events.get(i);
            if (id == null || id.isEmpty() || e[2].isEmpty() || List.of(e[2].split(",")).contains(id)) {
                out.add("[Gün " + e[0] + "] " + e[1]);
            }
        }
        return out;
    }

    public List<String> relationsSummary(String id) {
        List<String> out = new ArrayList<>();
        for (Country o : countries.values()) {
            if (o.id.equals(id)) continue;
            out.add(o.name + ": " + statusOf(id, o.id).displayName + " (" + rel(id, o.id) + ")");
        }
        return out;
    }

    // ------------------------------------------------------------ kayit

    public List<String> serialize() {
        List<String> L = new ArrayList<>();
        L.add("M|" + step + "|" + seed + "|" + nextId + "|" + (villagesScanned ? 1 : 0));
        for (Country c : countries.values()) {
            L.add("C|" + c.id + "|" + c.name + "|" + c.gov.name() + "|" + c.leader + "|" + c.authority + "|"
                    + c.economy + "|" + c.military + "|" + c.wealth + "|" + c.stability + "|" + c.capX + "|"
                    + c.capZ + "|" + (c.capitalBuilt ? 1 : 0) + "|" + c.sponsor + "|" + c.lastWarEndStep + "|" + c.capY + "|"
                    + c.colorName + "|" + c.structVersion + "|" + c.population + "|" + c.manpower + "|" + c.casualties
                    + "|" + c.leaderVacant + "|" + c.recruitProgress + "|" + c.welfare + "|" + c.nextElection + "|" + c.leaderTerm
                    + "|" + c.leaderPlayer + "|" + c.eventMod + "|" + c.lastCoup + "|" + c.hubris + "|" + c.atrocity + "|" + c.warDead);
            if (!c.candidates.isEmpty()) {
                StringBuilder ks = new StringBuilder();
                for (Candidate k : c.candidates) {
                    ks.append(ks.length() > 0 ? ";" : "").append(k.name).append("~").append(k.party).append("~")
                            .append(k.authority).append("~").append(k.playerUuid);
                }
                L.add("K|" + c.id + "|" + ks);
            }
            if (!c.heroes.isEmpty()) {
                StringBuilder hs = new StringBuilder();
                for (String[] h : c.heroes) hs.append(hs.length() > 0 ? ";" : "").append(h[0]).append("~").append(h[1]).append("~").append(h[2]);
                L.add("H|" + c.id + "|" + hs);
            }
            if (!c.blacklist.isEmpty()) L.add("B|" + c.id + "|" + String.join(",", c.blacklist));
            if (!c.cabinet.isEmpty()) {
                StringBuilder zs = new StringBuilder();
                for (String[] z : c.cabinet) zs.append(zs.length() > 0 ? ";" : "").append(z[0]).append("~").append(z[1]);
                L.add("Z|" + c.id + "|" + zs);
            }
            StringBuilder rs = new StringBuilder();
            for (Map.Entry<String, Integer> e : c.relations.entrySet()) {
                rs.append(rs.length() > 0 ? "," : "").append(e.getKey()).append("=").append(e.getValue());
            }
            L.add("R|" + c.id + "|" + rs);
            L.add("A|" + c.id + "|" + String.join(",", c.allies));
            StringBuilder vs = new StringBuilder();
            for (long v : c.villages) vs.append(vs.length() > 0 ? "," : "").append(v);
            L.add("V|" + c.id + "|" + vs);
        }
        for (Organization o : orgs) {
            L.add("O|" + o.id + "|" + o.kind.name() + "|" + o.name + "|" + o.sponsor + "|" + o.target + "|" + o.strength
                    + "|" + o.hx + "|" + o.hz + "|" + o.hy + "|" + (o.resolved ? 1 : 0) + "|" + (o.campBuilt ? 1 : 0)
                    + "|" + o.manpower + "|" + o.recruitProgress + "|" + o.ideology + "|" + o.leaderName + "|" + o.siege);
        }
        for (Outpost q : outposts) {
            L.add("Q|" + q.id + "|" + q.owner + "|" + q.x + "|" + q.z + "|" + q.y + "|" + (q.resolved ? 1 : 0) + "|"
                    + (q.built ? 1 : 0) + "|" + q.kind);
        }
        for (PlayerRec p : players.values()) {
            StringBuilder hs = new StringBuilder();
            for (Map.Entry<String, Integer> e : p.heat.entrySet()) hs.append(hs.length() > 0 ? "," : "").append(e.getKey()).append("=").append(e.getValue());
            L.add("U|" + p.uuid + "|" + p.name + "|" + p.faction + "|" + p.points + "|" + p.missionsDone + "|" + p.kills + "|"
                    + hs + "|" + p.mission.serialize() + "|" + p.voteKey + "|" + p.voteIdx);
        }
        L.add("L|" + (wwActive ? 1 : 0) + "|" + wwStart + "|" + wwEnd);
        for (War w : wars) L.add("W|" + w.a + "|" + w.b + "|" + w.startStep + "|" + w.momentum);
        for (Operation o : ops) L.add("P|" + o.id + "|" + o.attacker + "|" + o.defender + "|" + o.village + "|" + o.stepsLeft);
        for (String[] e : events) L.add("E|" + e[0] + "|" + e[1].replace("|", "/") + "|" + e[2]);
        return L;
    }

    public static WorldModel deserialize(List<String> lines) {
        WorldModel m = new WorldModel(0);
        for (String line : lines) {
            String[] p = line.split("\\|", -1);
            switch (p[0]) {
                case "M" -> {
                    m.step = Integer.parseInt(p[1]);
                    m.seed = Long.parseLong(p[2]);
                    m.nextId = Integer.parseInt(p[3]);
                    m.villagesScanned = p[4].equals("1");
                }
                case "C" -> {
                    Country c = new Country(p[1], p[2], GovernmentType.valueOf(p[3]), p[4], Float.parseFloat(p[5]),
                            Float.parseFloat(p[6]), Integer.parseInt(p[7]), Integer.parseInt(p[10]), Integer.parseInt(p[11]));
                    c.wealth = Integer.parseInt(p[8]);
                    c.stability = Integer.parseInt(p[9]);
                    c.capitalBuilt = p[12].equals("1");
                    c.sponsor = p[13];
                    c.lastWarEndStep = Integer.parseInt(p[14]);
                    if (p.length > 16) {
                        c.capY = Integer.parseInt(p[15]);
                        c.colorName = p[16];
                    }
                    if (p.length > 22) {
                        c.structVersion = Integer.parseInt(p[17]);
                        c.population = Integer.parseInt(p[18]);
                        c.manpower = Integer.parseInt(p[19]);
                        c.casualties = Integer.parseInt(p[20]);
                        c.leaderVacant = Integer.parseInt(p[21]);
                        c.recruitProgress = Float.parseFloat(p[22]);
                    }
                    if (p.length > 27) {
                        c.welfare = Integer.parseInt(p[23]);
                        c.nextElection = Integer.parseInt(p[24]);
                        c.leaderTerm = Integer.parseInt(p[25]);
                        c.leaderPlayer = p[26];
                        c.eventMod = Integer.parseInt(p[27]);
                        if (p.length > 28) c.lastCoup = Integer.parseInt(p[28]);
                        if (p.length > 31) {
                            c.hubris = Integer.parseInt(p[29]);
                            c.atrocity = Integer.parseInt(p[30]);
                            c.warDead = Integer.parseInt(p[31]);
                        }
                    }
                    // eski kayitlar (nufus olcegi kucuktu): olcegi yukselt
                    if (p.length <= 27 && c.population < 2000) c.population = c.population * 10;
                    m.countries.put(c.id, c);
                }
                case "R" -> {
                    Country c = m.countries.get(p[1]);
                    if (c != null && !p[2].isEmpty()) {
                        for (String kv : p[2].split(",")) {
                            String[] x = kv.split("=");
                            c.relations.put(x[0], Integer.parseInt(x[1]));
                        }
                    }
                }
                case "A" -> {
                    Country c = m.countries.get(p[1]);
                    if (c != null && !p[2].isEmpty()) Collections.addAll(c.allies, p[2].split(","));
                }
                case "V" -> {
                    Country c = m.countries.get(p[1]);
                    if (c != null && !p[2].isEmpty()) for (String v : p[2].split(",")) c.villages.add(Long.parseLong(v));
                }
                case "O" -> {
                    Organization o = new Organization(Integer.parseInt(p[1]), Organization.Kind.valueOf(p[2]),
                            p[3], p[4], p[5], Integer.parseInt(p[6]));
                    if (p.length > 11) {
                        o.hx = Integer.parseInt(p[7]);
                        o.hz = Integer.parseInt(p[8]);
                        o.hy = Integer.parseInt(p[9]);
                        o.resolved = p[10].equals("1");
                        o.campBuilt = p[11].equals("1");
                    }
                    if (p.length > 13) {
                        o.manpower = Integer.parseInt(p[12]);
                        o.recruitProgress = Float.parseFloat(p[13]);
                    }
                    if (p.length > 16) {
                        o.ideology = p[14];
                        o.leaderName = p[15];
                        o.siege = Integer.parseInt(p[16]);
                    }
                    m.orgs.add(o);
                }
                case "K" -> {
                    Country c = m.countries.get(p[1]);
                    if (c != null && !p[2].isEmpty()) {
                        for (String ks : p[2].split(";")) {
                            String[] x = ks.split("~", -1);
                            Candidate k = new Candidate(x[0], x[1], Float.parseFloat(x[2]));
                            k.playerUuid = x.length > 3 ? x[3] : "";
                            c.candidates.add(k);
                        }
                    }
                }
                case "H" -> {
                    Country c = m.countries.get(p[1]);
                    if (c != null && !p[2].isEmpty()) for (String hs : p[2].split(";")) c.heroes.add(hs.split("~", -1));
                }
                case "B" -> {
                    Country c = m.countries.get(p[1]);
                    if (c != null && !p[2].isEmpty()) Collections.addAll(c.blacklist, p[2].split(","));
                }
                case "Z" -> {
                    Country c = m.countries.get(p[1]);
                    if (c != null && !p[2].isEmpty()) for (String zs : p[2].split(";")) c.cabinet.add(zs.split("~", -1));
                }
                case "Q" -> {
                    Outpost q = new Outpost(Integer.parseInt(p[1]), p[2], Integer.parseInt(p[3]), Integer.parseInt(p[4]), p[8]);
                    q.y = Integer.parseInt(p[5]);
                    q.resolved = p[6].equals("1");
                    q.built = p[7].equals("1");
                    m.outposts.add(q);
                }
                case "U" -> {
                    PlayerRec pr = new PlayerRec(p[1], p[2]);
                    pr.faction = p[3];
                    pr.points = Integer.parseInt(p[4]);
                    pr.missionsDone = Integer.parseInt(p[5]);
                    pr.kills = Integer.parseInt(p[6]);
                    if (!p[7].isEmpty()) for (String kv : p[7].split(",")) {
                        String[] x = kv.split("=");
                        pr.heat.put(x[0], Integer.parseInt(x[1]));
                    }
                    pr.mission = Mission.parse(p[8]);
                    pr.voteKey = p[9];
                    pr.voteIdx = Integer.parseInt(p[10]);
                    m.players.put(pr.uuid, pr);
                }
                case "L" -> {
                    m.wwActive = p[1].equals("1");
                    m.wwStart = Integer.parseInt(p[2]);
                    if (p.length > 3) m.wwEnd = Integer.parseInt(p[3]);
                }
                case "W" -> m.wars.add(new War(p[1], p[2], Integer.parseInt(p[3]), Integer.parseInt(p[4])));
                case "P" -> m.ops.add(new Operation(Integer.parseInt(p[1]), p[2], p[3], Long.parseLong(p[4]), Integer.parseInt(p[5])));
                case "E" -> m.events.add(new String[]{p[1], p[2], p[3]});
                default -> { }
            }
        }
        return m;
    }
}
