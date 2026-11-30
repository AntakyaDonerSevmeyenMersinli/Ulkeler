package com.lacking.ulkeler.model;

import java.util.ArrayList;
import java.util.Collections;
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
    public static int MAX_EVENTS = 150;

    public final Map<String, Country> countries = new LinkedHashMap<>();
    public final List<Organization> orgs = new ArrayList<>();
    public final List<War> wars = new ArrayList<>();
    public final List<Operation> ops = new ArrayList<>();
    public final List<String[]> events = new ArrayList<>(); // {step, text, ids(virgullu)}
    public int step = 0;
    public long seed;
    public int nextId = 1;
    public boolean villagesScanned = false;
    /** Karakol kurulmus koyler: koy anahtari -> karakolun bayrak sahibi ulke (isgal edilince bayrak degisir). */
    public final Map<Long, String> outposts = new LinkedHashMap<>();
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

    private void setRel(String a, String b, int v) {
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
            // id, ad, yonetim, authority, economy, ask.guc
            {"demirkale", "Demirkale Cumhuriyeti", "CUMHURIYET", "0.40", "0.60", "70", "gray"},
            {"altinkrallik", "Altın Krallık", "KRALLIK", "0.70", "0.75", "60", "yellow"},
            {"kizilkonfederasyon", "Kızıl Konfederasyon", "TEK_PARTI", "0.85", "0.10", "85", "red"},
            {"ozgurovalar", "Özgür Ovalar Birliği", "DEMOKRASI", "0.15", "0.85", "55", "lime"},
            {"karakartal", "Kara Kartal Cuntası", "ASKERI_JUNTA", "0.95", "0.40", "90", "black"},
            {"kutsalvaha", "Kutsal Vaha Devleti", "TEOKRASI", "0.80", "0.30", "50", "cyan"},
    };
    private static final String[] FIRST = {"Aras", "Viktor", "Selim", "Marek", "Ilya", "Kemal", "Tarık",
            "Dorian", "Yusuf", "Anton", "Rüstem", "Lucian", "Emir", "Boris", "Kaan"};
    private static final String[] LAST = {"Demirtaş", "Volkov", "Aydoğan", "Hale", "Karaçay", "Morozov",
            "Yıldırım", "Brandt", "Tekin", "Kovač", "Arslan", "Reyes", "Bozkurt", "Petrov", "Sarıkaya"};

    public static WorldModel createDefault(long seed, int spawnX, int spawnZ, int radius) {
        WorldModel m = new WorldModel(seed);
        Random r = new Random(seed);
        int n = ROSTER.length;
        for (int i = 0; i < n; i++) {
            String[] d = ROSTER[i];
            double ang = Math.toRadians(360.0 / n * i + 20);
            int cx = spawnX + (int) Math.round(Math.cos(ang) * radius);
            int cz = spawnZ + (int) Math.round(Math.sin(ang) * radius);
            GovernmentType g = GovernmentType.valueOf(d[2]);
            Country c = new Country(d[0], d[1], g, randomName(r), Float.parseFloat(d[3]),
                    Float.parseFloat(d[4]), Integer.parseInt(d[5]), cx, cz);
            c.colorName = d[6];
            m.countries.put(c.id, c);
        }
        // baslangic iliskileri: ideoloji mesafesine gore
        List<Country> list = new ArrayList<>(m.countries.values());
        for (int i = 0; i < list.size(); i++) {
            for (int j = i + 1; j < list.size(); j++) {
                Country a = list.get(i), b = list.get(j);
                int v = Math.round(60 - 170 * m.ideologyDistance(a, b)) + r.nextInt(11) - 5;
                m.setRel(a.id, b.id, v);
            }
        }
        m.addEvent("Dünya haritası çizildi: " + n + " ülke birbirini tanıyor.");
        return m;
    }

    public static String randomName(Random r) {
        return FIRST[r.nextInt(FIRST.length)] + " " + LAST[r.nextInt(LAST.length)];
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

    /** Lider oldurulunce: istikrar duser, makam bos kalir; yeni lider ancak gecis suresi dolunca gelir. */
    public void leaderKilled(String id, String by) {
        Country c = countries.get(id);
        if (c == null || c.leaderVacant > 0) return;
        String old = c.leader;
        c.stability = clamp(c.stability - 30, 0, 100);
        c.leaderVacant = Math.max(1, SUCCESSION_STEPS);
        addEvent(c.gov.leaderTitle + " " + old + " öldürüldü (" + by + ")! " + c.name
                + " karışıklık içinde; makam " + c.leaderVacant + " gün boş kalacak, sonra yeni lider belirlenecek.", id);
    }

    /** Bir asker oldu: nufus azalir; orgut uyesiyse orgut zayiflar. */
    public void soldierDied(String faction) {
        Country c = countries.get(faction);
        if (c != null) {
            c.population = Math.max(30, c.population - 1);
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
            c.recruitProgress += (float) (c.population * 0.2f * stab * rate);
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
        step++;
        Random r = new Random(seed * 31L + step * 0x9E3779B97F4A7C15L);
        List<Country> list = new ArrayList<>(countries.values());

        driftRelations(list, r);
        alliances(list, r);
        sponsors(list, r);
        rebels(list, r);
        declareWars(list, r);
        runWars(r);
        resolveOperations(r);
        economy(list);
        coups(list, r);
        demography(list, r);
        succession(list, r);
    }

    /** Nufus: istikrara gore yavas ve sinirli artar; savasta cok yavaslar. */
    private void demography(List<Country> list, Random r) {
        for (Country c : list) {
            float cap = c.populationCap();
            float growth = c.population * 0.02f * Math.max(0f, 1f - c.population / cap) * (c.stability / 100f);
            if (isAtWarWithAnyone(c.id)) growth *= 0.3f;
            c.population += Math.round(growth);
            if (c.population > cap) c.population -= Math.max(1, Math.round((c.population - cap) * 0.1f));
            c.population = Math.max(30, c.population);
        }
    }

    /** Lider oldukten sonra gecis suresi dolunca yeni lider gelir. */
    private void succession(List<Country> list, Random r) {
        for (Country c : list) {
            if (c.leaderVacant <= 0) continue;
            c.leaderVacant--;
            if (c.leaderVacant == 0) {
                c.leader = randomName(r);
                c.stability = clamp(c.stability + 10, 0, 100);
                addEvent(c.name + " için yeni lider belirlendi: " + c.leaderLine() + ".", c.id);
            }
        }
    }

    /** Iliskiler ideolojiye, ittifaklara, ortak dusmana ve destege gore yavasca kayar. */
    private void driftRelations(List<Country> list, Random r) {
        for (int i = 0; i < list.size(); i++) {
            for (int j = i + 1; j < list.size(); j++) {
                Country a = list.get(i), b = list.get(j);
                int cur = rel(a.id, b.id);
                float target = 70 - 200 * ideologyDistance(a, b);
                if (a.allies.contains(b.id)) target += 40;
                if (isAtWar(a.id, b.id)) target = -95;
                for (Country c : list) {
                    if (c == a || c == b) continue;
                    int ac = rel(a.id, c.id), bc = rel(b.id, c.id);
                    if (ac <= -60 && bc <= -60) target += 6;                 // ortak dusman
                    if ((ac <= -60 && bc >= 60) || (ac >= 60 && bc <= -60)) target -= 6; // dusmanimin dostu
                }
                // isyan destegi iliskiyi bozar
                for (Organization o : orgs) {
                    if ((o.sponsor.equals(a.id) && o.target.equals(b.id))
                            || (o.sponsor.equals(b.id) && o.target.equals(a.id))) target -= 15;
                }
                int delta = Math.round((target - cur) * 0.15f) + r.nextInt(5) - 2;
                setRel(a.id, b.id, cur + delta);
            }
        }
    }

    private void alliances(List<Country> list, Random r) {
        for (int i = 0; i < list.size(); i++) {
            for (int j = i + 1; j < list.size(); j++) {
                Country a = list.get(i), b = list.get(j);
                int v = rel(a.id, b.id);
                boolean allied = a.allies.contains(b.id);
                if (!allied && v >= 40 && !isAtWar(a.id, b.id) && r.nextFloat() < 0.25f) {
                    a.allies.add(b.id);
                    b.allies.add(a.id);
                    addEvent(a.name + " ile " + b.name + " ittifak kurdu.", a.id, b.id);
                } else if (allied && v < 10) {
                    a.allies.remove(b.id);
                    b.allies.remove(a.id);
                    addEvent(a.name + " ile " + b.name + " arasındaki ittifak bozuldu.", a.id, b.id);
                }
            }
        }
    }

    /** Savastaki ulkeye muttefiki destek verir; destek, iliski bozulunca biter. */
    private void sponsors(List<Country> list, Random r) {
        for (Country c : list) {
            if (!c.sponsor.isEmpty() && rel(c.id, c.sponsor) < 20) {
                addEvent(countries.get(c.sponsor).name + ", " + c.name + " desteğini çekti.", c.id, c.sponsor);
                c.sponsor = "";
            }
            if (c.sponsor.isEmpty() && isAtWarWithAnyone(c.id)) {
                for (String al : c.allies) {
                    if (!isAtWarWithAnyone(al) || r.nextFloat() < 0.3f) {
                        if (r.nextFloat() < 0.3f) {
                            c.sponsor = al;
                            addEvent(countries.get(al).name + ", savaştaki " + c.name + " ülkesini desteklemeye başladı.", c.id, al);
                            break;
                        }
                    }
                }
            }
            if (!c.sponsor.isEmpty()) {
                Country s = countries.get(c.sponsor);
                if (s != null && s.military > 20) {
                    c.military += 1;
                }
            }
        }
    }

    private static final String[] REBEL_PREFIX = {"Kuzey", "Güney", "Doğu", "Batı", "Merkez"};
    private static final String[] REBEL_NAMES = {"Özgürlük Cephesi", "Halk Direniş Hareketi",
            "Gece Kartalları", "Kızıl Şafak Örgütü", "Birlik Mücahitleri", "Gölge Ordusu"};

    /** Dusman ulke, rakip ulkenin icinde isyan orgutu destekleyebilir. */
    private void rebels(List<Country> list, Random r) {
        for (Country a : list) {
            for (Country b : list) {
                if (a == b) continue;
                if (rel(a.id, b.id) <= -55 && !isAtWar(a.id, b.id) && !hasRebel(a.id, b.id)
                        && r.nextFloat() < 0.06f) {
                    String nm = REBEL_PREFIX[r.nextInt(REBEL_PREFIX.length)] + " " + REBEL_NAMES[r.nextInt(REBEL_NAMES.length)];
                    Organization no = new Organization(nextId++, Organization.Kind.REBEL, nm, a.id, b.id, 10);
                    // saklanma yeri: hedef ulkenin bir koyunun yakini, koy yoksa baskentin yakini
                    int bx, bz, minD, maxD;
                    if (!b.villages.isEmpty()) {
                        long v = b.villages.get(r.nextInt(b.villages.size()));
                        bx = VillageKey.x(v);
                        bz = VillageKey.z(v);
                        minD = 70;
                        maxD = 130;
                    } else {
                        bx = b.capX;
                        bz = b.capZ;
                        minD = 150;
                        maxD = 260;
                    }
                    double ang = r.nextDouble() * Math.PI * 2;
                    int dist = minD + r.nextInt(maxD - minD + 1);
                    no.hx = bx + (int) Math.round(Math.cos(ang) * dist);
                    no.hz = bz + (int) Math.round(Math.sin(ang) * dist);
                    orgs.add(no);
                    addEvent(nm + " adlı örgüt " + b.name + " içinde ortaya çıktı; arkasında " + a.name + " olduğu konuşuluyor.", a.id, b.id);
                }
            }
        }
        List<Organization> dead = new ArrayList<>();
        for (Organization o : orgs) {
            Country t = countries.get(o.target);
            if (rel(o.sponsor, o.target) <= -30) {
                o.strength += 2 + r.nextInt(4);
            } else {
                o.strength -= 3;
            }
            t.stability = clamp(t.stability - o.strength / 25, 0, 100);
            if (o.strength >= 60 && r.nextFloat() < 0.10f) {
                t.stability = clamp(t.stability - 15, 0, 100);
                t.military = Math.max(5, t.military - 4);
                addEvent(o.name + " " + t.name + " içinde silahlı ayaklanma başlattı.", o.target, o.sponsor);
                o.strength -= 20;
            }
            if (o.strength <= 0) {
                dead.add(o);
                addEvent(o.name + " dağıldı.", o.target);
            }
        }
        orgs.removeAll(dead);
    }

    private boolean hasRebel(String sponsor, String target) {
        for (Organization o : orgs) if (o.sponsor.equals(sponsor) && o.target.equals(target)) return true;
        return false;
    }

    private void declareWars(List<Country> list, Random r) {
        for (Country a : list) {
            for (Country b : list) {
                if (a == b) continue;
                if (isAtWar(a.id, b.id)) continue;
                if (a.allies.contains(b.id)) continue;
                if (countWars(a.id) >= 1) continue;
                if (step - a.lastWarEndStep < 6 || step - b.lastWarEndStep < 3) continue;
                if (a.stability <= 30) continue;
                if (rel(a.id, b.id) > -65) continue;
                if (a.military < b.military * 0.7f) continue;
                float chance = 0.12f + (a.authority - 0.5f) * 0.1f;
                if (r.nextFloat() < chance) {
                    startWar(a, b, list, r);
                }
            }
        }
    }

    private int countWars(String id) {
        int n = 0;
        for (War w : wars) if (w.involves(id)) n++;
        return n;
    }

    private void startWar(Country a, Country b, List<Country> list, Random r) {
        wars.add(new War(a.id, b.id, step, 0));
        setRel(a.id, b.id, -95);
        addEvent(a.name + ", " + b.name + " ülkesine savaş ilan etti!", a.id, b.id);
        // muttefikler
        for (Country c : list) {
            if (c == a || c == b || isAtWar(c.id, a.id) || isAtWar(c.id, b.id)) continue;
            boolean allyOfA = a.allies.contains(c.id);
            boolean allyOfB = b.allies.contains(c.id);
            if (allyOfA && !allyOfB && (rel(c.id, b.id) <= -20 || r.nextFloat() < 0.4f)) {
                wars.add(new War(c.id, b.id, step, 0));
                addEvent(c.name + ", müttefiki " + a.name + " tarafında savaşa katıldı.", c.id, a.id, b.id);
            } else if (allyOfB && !allyOfA && (rel(c.id, a.id) <= -20 || r.nextFloat() < 0.4f)) {
                wars.add(new War(c.id, a.id, step, 0));
                addEvent(c.name + ", müttefiki " + b.name + " tarafında savaşa katıldı.", c.id, b.id, a.id);
            }
        }
    }

    private void runWars(Random r) {
        List<War> finished = new ArrayList<>();
        for (War w : wars) {
            Country a = countries.get(w.a), b = countries.get(w.b);
            float ma = a.military * (0.8f + 0.4f * r.nextFloat());
            float mb = b.military * 1.1f * (0.8f + 0.4f * r.nextFloat());
            float pa = ma / Math.max(1f, ma + mb);
            w.momentum += Math.round((pa - 0.5f) * 16) + r.nextInt(3) - 1;
            a.military = Math.max(5, a.military - Math.max(1, Math.round(mb * 0.04f)));
            b.military = Math.max(5, b.military - Math.max(1, Math.round(ma * 0.04f)));

            // operasyon planla (ustun olan saldirir)
            Country att = w.momentum >= 0 ? a : b;
            Country def = w.momentum >= 0 ? b : a;
            if (!def.villages.isEmpty() && !hasOperation(att.id, def.id) && r.nextFloat() < 0.7f) {
                long v = def.villages.get(r.nextInt(def.villages.size()));
                ops.add(new Operation(nextId++, att.id, def.id, v, 2));
                addEvent(att.name + ", " + def.name + " ülkesinin köylerinden birine (" + VillageKey.x(v) + ", "
                        + VillageKey.z(v) + ") operasyon başlattı.", att.id, def.id);
            }

            int dur = step - w.startStep;
            if (Math.abs(w.momentum) >= 25 || dur >= 15) {
                finished.add(w);
            }
        }
        for (War w : finished) endWar(w);
    }

    private boolean hasOperation(String att, String def) {
        for (Operation o : ops) if (o.attacker.equals(att) && o.defender.equals(def)) return true;
        return false;
    }

    private void endWar(War w) {
        wars.remove(w);
        Country a = countries.get(w.a), b = countries.get(w.b);
        a.lastWarEndStep = step;
        b.lastWarEndStep = step;
        setRel(a.id, b.id, -45);
        if (Math.abs(w.momentum) >= 8) {
            Country win = w.momentum > 0 ? a : b;
            Country lose = w.momentum > 0 ? b : a;
            win.stability = clamp(win.stability + 8, 0, 100);
            lose.stability = clamp(lose.stability - 20, 0, 100);
            win.wealth += 20;
            addEvent("Savaş bitti: " + win.name + ", " + lose.name + " ülkesine karşı üstünlük kurdu.", win.id, lose.id);
        } else {
            addEvent(a.name + " ile " + b.name + " arasındaki savaş sonuçsuz bitti (ateşkes).", a.id, b.id);
        }
        // bu savasla ilgili operasyonlari iptal et
        ops.removeIf(o -> (o.attacker.equals(w.a) && o.defender.equals(w.b))
                || (o.attacker.equals(w.b) && o.defender.equals(w.a)));
    }

    private void resolveOperations(Random r) {
        List<Operation> done = new ArrayList<>();
        for (Operation o : ops) {
            o.stepsLeft--;
            if (o.stepsLeft > 0) continue;
            done.add(o);
            Country att = countries.get(o.attacker), def = countries.get(o.defender);
            if (!def.villages.contains(o.village)) continue;
            float p = 0.5f + 0.3f * (att.military - def.military) / Math.max(1f, att.military + def.military);
            if (r.nextFloat() < p) {
                def.villages.remove(o.village);
                att.villages.add(o.village);
                att.stability = clamp(att.stability + 3, 0, 100);
                def.stability = clamp(def.stability - 6, 0, 100);
                int moved = Math.min(60, def.population / 6);
                def.population -= moved;
                att.population += moved / 2;
                addEvent(att.name + ", " + def.name + " ülkesinin köyünü (" + VillageKey.x(o.village) + ", "
                        + VillageKey.z(o.village) + ") işgal etti.", att.id, def.id);
            } else {
                att.military = Math.max(5, att.military - 3);
                addEvent(def.name + ", köyünü (" + VillageKey.x(o.village) + ", " + VillageKey.z(o.village)
                        + ") savunup " + att.name + " saldırısını püskürttü.", att.id, def.id);
            }
        }
        ops.removeAll(done);
    }

    private void economy(List<Country> list) {
        for (Country c : list) {
            c.wealth += 5 + Math.round(10 * c.economy) + c.villages.size() * 3;
            if (c.wealth >= 90) {
                c.wealth -= 90;
                c.military = Math.min(130, c.military + 2);
            }
            if (!isAtWarWithAnyone(c.id)) c.stability = clamp(c.stability + 1, 0, 100);
        }
    }

    private static final GovernmentType[] GOVS = GovernmentType.values();

    private void coups(List<Country> list, Random r) {
        for (Country c : list) {
            if (c.stability > 15) continue;
            // isyancilar varsa onlar devirir, yoksa ordu
            Organization rebel = null;
            for (Organization o : orgs) if (o.target.equals(c.id) && (rebel == null || o.strength > rebel.strength)) rebel = o;
            GovernmentType old = c.gov;
            GovernmentType ng;
            do {
                ng = GOVS[r.nextInt(GOVS.length)];
            } while (ng == old);
            c.gov = ng;
            c.authority = clampF(ng.defaultAuthority + (r.nextFloat() - 0.5f) * 0.1f);
            c.leader = randomName(r);
            c.leaderVacant = 0;
            c.stability = 50;
            if (rebel != null) {
                addEvent(rebel.name + " iktidarı ele geçirdi! " + c.name + " artık " + ng.displayName
                        + " ile yönetiliyor; yeni lider " + c.leaderLine() + ".", c.id, rebel.sponsor);
                setRel(c.id, rebel.sponsor, rel(c.id, rebel.sponsor) + 40);
                orgs.remove(rebel);
            } else {
                addEvent(c.name + " ülkesinde darbe: " + old.displayName + " yıkıldı, " + ng.displayName
                        + " kuruldu; yeni lider " + c.leaderLine() + ".", c.id);
            }
        }
    }

    private static float clampF(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    // ------------------------------------------------------------ gazete

    public List<String> describe(String id) {
        Country c = countries.get(id);
        List<String> out = new ArrayList<>();
        if (c == null) return out;
        out.add(c.name + " — " + c.gov.displayName);
        out.add("Lider: " + c.leaderLine());
        out.add("Başkent: " + Waypoint.of(c.name + " Başkenti", c.capX, c.capitalY(), c.capZ));
        out.add("Ordu gücü: " + c.military + "   Nüfus: " + c.population + "   Yedek asker: " + c.manpower + "/" + c.maxManpower());
        out.add("İstikrar: " + c.stability + "/100   Köy sayısı: " + c.villages.size());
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
            if (o.target.equals(id)) out.add("İçeride örgüt: " + o.name + " (güç " + o.strength + ", destekçi: " + countries.get(o.sponsor).name + ")" + where);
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
                    + "|" + c.leaderVacant + "|" + c.recruitProgress);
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
                    + "|" + o.manpower + "|" + o.recruitProgress);
        }
        StringBuilder ox = new StringBuilder();
        for (Map.Entry<Long, String> e : outposts.entrySet()) {
            ox.append(ox.length() > 0 ? "," : "").append(e.getKey()).append("=").append(e.getValue());
        }
        L.add("X|" + ox);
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
                    m.orgs.add(o);
                }
                case "X" -> {
                    if (p.length > 1 && !p[1].isEmpty()) {
                        for (String kv : p[1].split(",")) {
                            String[] x = kv.split("=");
                            m.outposts.put(Long.parseLong(x[0]), x[1]);
                        }
                    }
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
