package com.lacking.ulkeler.model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Dunya simulasyonunun bir adimi (bir "gun"). Minecraft'a bagimli degildir.
 * Hicbir sey rastgele degil: olaylar refaha, istikrara, iliskilere, ideolojiye ve askeri guce baglidir;
 * rastgelelik sadece son kararda kucuk bir zar olarak kullanilir.
 */
final class Dynamics {
    static final int TERM = 20;          // secim donemi (adim)
    static final int CAMPAIGN = 4;       // kampanya suresi (adim)
    static final int SIEGE_STEPS = 3;    // baskent kusatma suresi
    private static final GovernmentType[] GOVS = GovernmentType.values();

    private Dynamics() {}

    static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    static float clampF(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    // ------------------------------------------------------------ ana adim

    static void step(WorldModel m) {
        m.step++;
        Random r = new Random(m.seed * 31L + m.step * 0x9E3779B97F4A7C15L);
        List<Country> list = new ArrayList<>(m.countries.values());

        drift(m, list, r);
        incidents(m, list, r);
        alliances(m, list, r);
        sponsors(m, list, r);
        society(m, list, r);
        leaders(m, list, r);
        internalOrgs(m, list, r);
        rebels(m, list, r);
        orgActions(m, list, r);
        declareWars(m, list, r);
        escalate(m, list, r);
        runWars(m, r);
        resolveOperations(m, r);
        outposts(m, list, r);
        globalEvents(m, list, r);
        worldWar(m, list, r);
        elections(m, list, r);
        blacklists(m, list);
        for (PlayerRec p : m.players.values()) {
            if (m.step % 2 == 0) {
                for (String k : new ArrayList<>(p.heat.keySet())) p.addHeat(k, -1);
            }
        }
        succession(m, list, r);
    }

    // ------------------------------------------------------------ yardimcilar

    static void hero(WorldModel m, Country c, String reason, Random r) {
        String nm = Names.person(r);
        c.heroes.add(new String[]{nm, reason, Integer.toString(m.step)});
        while (c.heroes.size() > 12) c.heroes.remove(0);
        m.addEvent(c.name + " ulusal kahramanını ilan etti: " + nm + " (" + reason + ").", c.id);
    }

    static void cabinet(Country c, Random r) {
        c.cabinet.clear();
        String[] titles = switch (c.gov) {
            case CUMHURIYET -> new String[]{"Başbakan", "Dışişleri Bakanı", "Savunma Bakanı", "Genelkurmay Başkanı", "Maliye Bakanı"};
            case DEMOKRASI -> new String[]{"Başkan Yardımcısı", "Dışişleri Bakanı", "Savunma Bakanı", "Genelkurmay Başkanı", "Maliye Bakanı"};
            case KRALLIK -> new String[]{"Veliaht Prens", "Baş Vezir", "Başkomutan", "Hazinedar", "Saray Muhafızları Komutanı"};
            case TEOKRASI -> new String[]{"Baş Müftü", "Konsey Başkanı", "Kutsal Muhafız Komutanı", "Vakıflar Sorumlusu"};
            case TEK_PARTI -> new String[]{"Politbüro Üyesi", "Başbakan", "Savunma Komiseri", "Gizli Servis Şefi", "Planlama Komiseri"};
            case ASKERI_JUNTA -> new String[]{"Cunta Kurmay Başkanı", "İç Güvenlik Şefi", "Orgeneral", "Ekonomi Danışmanı"};
        };
        for (String t : titles) {
            String nm = c.gov == GovernmentType.KRALLIK && t.startsWith("Veliaht")
                    ? Names.withSurname(r, c.leader) : Names.person(r);
            c.cabinet.add(new String[]{t, nm});
        }
    }

    static float govBonus(GovernmentType g) {
        return switch (g) {
            case DEMOKRASI -> 8f;
            case CUMHURIYET -> 5f;
            case KRALLIK -> 0f;
            case TEOKRASI -> -4f;
            case TEK_PARTI -> -6f;
            case ASKERI_JUNTA -> -10f;
        };
    }

    static int initWelfare(Country c, Random r) {
        return clamp(Math.round(52 + govBonus(c.gov) + (c.economy - 0.5f) * 14 + r.nextInt(13) - 6), 25, 85);
    }

    static void initCountry(WorldModel m, Country c, Random r) {
        c.welfare = initWelfare(c, r);
        c.stability = clamp(55 + (int) (c.welfare * 0.25f) + r.nextInt(8), 40, 85);
        cabinet(c, r);
        if (c.isRepublic()) c.nextElection = m.step + 6 + r.nextInt(TERM);
    }

    /** Ulkenin kendi baskentine gore, en yakin komsulara dogru sinir karakollari kurar. */
    static void addBorderOutposts(WorldModel m, Country c, int count, Random r) {
        List<Country> others = new ArrayList<>(m.countries.values());
        others.remove(c);
        others.sort((a, b) -> Double.compare(dist2(c, a), dist2(c, b)));
        for (int i = 0; i < count && !others.isEmpty(); i++) {
            Country t = others.get(Math.min(i, others.size() - 1));
            double ang = Math.atan2(t.capZ - c.capZ, t.capX - c.capX) + (r.nextDouble() - 0.5) * 0.9;
            int d = 320 + r.nextInt(140);
            int x = c.capX + (int) Math.round(Math.cos(ang) * d);
            int z = c.capZ + (int) Math.round(Math.sin(ang) * d);
            m.addOutpost(c.id, x, z, "border");
        }
    }

    private static double dist2(Country a, Country b) {
        double dx = a.capX - b.capX, dz = a.capZ - b.capZ;
        return dx * dx + dz * dz;
    }

    // ------------------------------------------------------------ diplomasi

    private static void drift(WorldModel m, List<Country> list, Random r) {
        for (int i = 0; i < list.size(); i++) {
            for (int j = i + 1; j < list.size(); j++) {
                Country a = list.get(i), b = list.get(j);
                int cur = m.rel(a.id, b.id);
                float target = 70 - 200 * m.ideologyDistance(a, b);
                if (a.allies.contains(b.id)) target += 40;
                if (m.isAtWar(a.id, b.id)) target = -95;
                for (Country c : list) {
                    if (c == a || c == b) continue;
                    int ac = m.rel(a.id, c.id), bc = m.rel(b.id, c.id);
                    if (ac <= -60 && bc <= -60) target += 6;
                    if ((ac <= -60 && bc >= 60) || (ac >= 60 && bc <= -60)) target -= 6;
                }
                for (Organization o : m.orgs) {
                    if ((o.sponsor.equals(a.id) && o.target.equals(b.id))
                            || (o.sponsor.equals(b.id) && o.target.equals(a.id))) target -= 15;
                }
                if (a.blacklist.contains(b.id) || b.blacklist.contains(a.id)) target -= 8;
                int delta = Math.round((target - cur) * 0.15f) + r.nextInt(5) - 2;
                m.setRel(a.id, b.id, cur + delta);
            }
        }
    }

    private static void incidents(WorldModel m, List<Country> list, Random r) {
        int n = r.nextFloat() < 0.6f ? 1 : 0;
        for (int k = 0; k < n; k++) {
            Country a = list.get(r.nextInt(list.size()));
            Country b = list.get(r.nextInt(list.size()));
            if (a == b || m.isAtWar(a.id, b.id)) continue;
            int roll = r.nextInt(10);
            if (roll < 4) {
                int d = 8 + r.nextInt(13);
                m.setRel(a.id, b.id, m.rel(a.id, b.id) - d);
                m.addEvent(a.name + " ile " + b.name + " sınırında silahlı olay çıktı; ilişkiler gerildi.", a.id, b.id);
            } else if (roll < 7) {
                int d = 6 + r.nextInt(9);
                m.setRel(a.id, b.id, m.rel(a.id, b.id) + d);
                m.addEvent(a.name + " ile " + b.name + " ticaret anlaşması imzaladı.", a.id, b.id);
                a.wealth += 6;
                b.wealth += 6;
            } else {
                int d = 10 + r.nextInt(16);
                m.setRel(a.id, b.id, m.rel(a.id, b.id) - d);
                m.addEvent(a.name + " ile " + b.name + " arasında casusluk skandalı patladı.", a.id, b.id);
            }
        }
    }

    private static void alliances(WorldModel m, List<Country> list, Random r) {
        for (int i = 0; i < list.size(); i++) {
            for (int j = i + 1; j < list.size(); j++) {
                Country a = list.get(i), b = list.get(j);
                int v = m.rel(a.id, b.id);
                boolean allied = a.allies.contains(b.id);
                if (!allied && v >= 40 && !m.isAtWar(a.id, b.id) && r.nextFloat() < 0.25f) {
                    a.allies.add(b.id);
                    b.allies.add(a.id);
                    m.addEvent(a.name + " ile " + b.name + " ittifak kurdu.", a.id, b.id);
                } else if (allied && v < 10) {
                    a.allies.remove(b.id);
                    b.allies.remove(a.id);
                    m.addEvent(a.name + " ile " + b.name + " arasındaki ittifak bozuldu.", a.id, b.id);
                }
            }
        }
    }

    private static void sponsors(WorldModel m, List<Country> list, Random r) {
        for (Country c : list) {
            if (!c.sponsor.isEmpty() && m.rel(c.id, c.sponsor) < 20) {
                m.addEvent(m.countries.get(c.sponsor).name + ", " + c.name + " desteğini çekti.", c.id, c.sponsor);
                c.sponsor = "";
            }
            if (c.sponsor.isEmpty() && m.isAtWarWithAnyone(c.id)) {
                for (String al : c.allies) {
                    if (!m.isAtWarWithAnyone(al) || r.nextFloat() < 0.3f) {
                        if (r.nextFloat() < 0.3f) {
                            c.sponsor = al;
                            m.addEvent(m.countries.get(al).name + ", savaştaki " + c.name + " ülkesini desteklemeye başladı.", c.id, al);
                            break;
                        }
                    }
                }
            }
            if (!c.sponsor.isEmpty()) {
                Country s = m.countries.get(c.sponsor);
                if (s != null && s.military > 20) c.military += 1;
            }
        }
    }

    // ------------------------------------------------------------ toplum

    private static void society(WorldModel m, List<Country> list, Random r) {
        for (Country c : list) {
            boolean war = m.isAtWarWithAnyone(c.id);
            // ideoloji yavasca kayar: iliskiler zamanla degisir
            c.authority = clampF(c.authority + (r.nextFloat() - 0.5f) * 0.03f, 0.05f, 0.98f);
            c.economy = clampF(c.economy + (r.nextFloat() - 0.5f) * 0.02f, 0.05f, 0.95f);

            float income = 5 + 10 * c.economy + c.villages.size() * 3 + (c.welfare - 50) / 12f;
            float spend = c.military / 12f + (war ? 6 : 0);
            float net = income - spend;
            c.wealth += Math.round(net);
            c.wealth = clamp(c.wealth, -60, 400);
            if (c.wealth >= 90) {
                c.wealth -= 90;
                c.military = Math.min(130, c.military + 2);
            } else if (c.wealth < 0 && r.nextFloat() < 0.5f) {
                c.military = Math.max(5, c.military - 1);
            }
            if (c.wealth >= 0 && c.military < 90) c.military += war ? (c.military < 15 ? 1 : 0) : 2;
            // abluka: kara listeye alan ulke sayisi kadar ticaret kaybi
            int blockers = 0;
            for (Country o : list) if (o != c && o.blacklist.contains(c.id)) blockers++;
            c.wealth -= Math.min(3, blockers);

            boolean winning = false;
            for (War w : m.wars) {
                if (!w.involves(c.id)) continue;
                if (w.a.equals(c.id) ? w.momentum >= 0 : w.momentum <= 0) winning = true;
            }
            // savas ekonomisi: kazanan taraf refah patlamasi yasar (sivil kitle savas destekcisi olur)
            float warEffect = !war ? 0f : (winning ? (m.wwActive ? 16f : 11f) : -10f);
            // guc zehirlenmesi + vahset: gecikmeli ama agir dusus
            float poison = Math.max(0, c.hubris - 70) / 3f + c.atrocity / 6f;
            if (war && winning) {
                c.hubris = Math.min(200, c.hubris + (m.wwActive ? 3 : 2));
                c.wealth += 4;
            } else if (war) {
                c.hubris = Math.max(0, c.hubris - 1);
            } else {
                c.hubris = Math.max(0, c.hubris - 1);
            }
            if (m.step % 3 == 0) c.atrocity = Math.max(0, c.atrocity - 1);
            if (!c.collapsing && c.hubris >= 80) {
                c.collapsing = true;
                m.addEvent(c.name + " yönetimi zaferlerden sarhoş: savaş sevgisi ülkeyi içeriden çürütmeye başladı.", c.id);
            } else if (c.collapsing && c.hubris < 40) {
                c.collapsing = false;
            }
            if (poison > 25 && r.nextFloat() < 0.15f) {
                m.addEvent(c.name + " imparatorluğu çöküş belirtileri gösteriyor: ekonomi, ordu ve halk çözülüyor.", c.id);
                c.military = Math.max(5, c.military - 2);
            }
            float targetW = 46 + govBonus(c.gov) + clampF(net, -10, 10) * 1.0f + (c.economy - 0.5f) * 12
                    + (c.stability - 50) / 6f + warEffect - poison - Math.min(3, blockers) * 1.5f + Math.max(-20, c.eventMod);
            int noise = r.nextInt(7) - 3;
            c.welfare = clamp(c.welfare + Math.round((targetW - c.welfare) * 0.2f) + noise / 2, 0, 100);

            float repression = c.welfare >= 35 ? (c.authority - 0.5f) * 14f : 0f;
            float targetS = 38 + c.welfare * 0.45f + repression - (war ? 4 : 0) - poison / 2f + Math.max(-20, c.eventMod) / 2f;
            c.stability = clamp(c.stability + Math.round((targetS - c.stability) * 0.25f) + noise, 0, 100);

            float cap = c.populationCap();
            float rate = 0.012f * (c.welfare / 60f) * Math.max(0f, 1f - c.population / cap);
            if (war) rate *= 0.3f;
            c.population += Math.round(c.population * rate);
            if (c.population > cap) c.population -= Math.max(1, Math.round((c.population - cap) * 0.1f));
            c.population = Math.max(300, c.population);
            c.eventMod = (int) (c.eventMod * 0.6f);
        }
    }

    private static void leaders(WorldModel m, List<Country> list, Random r) {
        for (Country c : list) {
            c.leaderTerm++;
            if (c.leaderVacant > 0 || !c.leaderPlayer.isEmpty()) continue;
            if (c.gov == GovernmentType.KRALLIK || c.gov == GovernmentType.TEOKRASI) {
                float chance = Math.max(0, c.leaderTerm - 28) * 0.012f;
                if (r.nextFloat() < chance) {
                    String old = c.leader;
                    c.leader = c.gov == GovernmentType.KRALLIK ? Names.withSurname(r, old) : Names.person(r);
                    c.leaderTerm = 0;
                    c.leaderVacant = 1;
                    c.stability = clamp(c.stability - 8, 0, 100);
                    m.addEvent(c.gov.leaderTitle + " " + old + " vefat etti; yas ilan edildi. Yerine "
                            + (c.gov == GovernmentType.KRALLIK ? "varisi " : "") + c.leader + " geçecek.", c.id);
                }
            } else if ((c.gov == GovernmentType.TEK_PARTI || c.gov == GovernmentType.ASKERI_JUNTA)
                    && c.stability < 55 && r.nextFloat() < 0.04f) {
                String old = c.leader;
                c.leader = Names.person(r);
                c.leaderTerm = 0;
                c.stability = clamp(c.stability - 5, 0, 100);
                m.addEvent(c.name + " yönetiminde iç tasfiye: " + old + " devrildi, yeni lider " + c.leader + ".", c.id);
            }
        }
    }

    private static void succession(WorldModel m, List<Country> list, Random r) {
        for (Country c : list) {
            if (c.leaderVacant <= 0) continue;
            c.leaderVacant--;
            if (c.leaderVacant == 0) {
                if (c.leader == null || c.leader.isEmpty() || m.leaderWasKilled.remove(c.id)) c.leader = Names.person(r);
                c.leaderTerm = 0;
                c.leaderPlayer = "";
                c.stability = clamp(c.stability + 10, 0, 100);
                m.addEvent(c.name + " için yeni lider belirlendi: " + c.leaderLine() + ".", c.id);
                cabinet(c, r);
            }
        }
    }

    // ------------------------------------------------------------ orgutler

    private static final String[] PREFIX = {"Kuzey", "Güney", "Doğu", "Batı", "Merkez"};
    private static final String[] REBEL_NAMES = {"Özgürlük Cephesi", "Halk Direniş Hareketi",
            "Gece Kartalları", "Kızıl Şafak Örgütü", "Birlik Mücahitleri", "Gölge Ordusu"};
    private static final String[] UPRISE_DICT = {"Halk Direniş Cephesi", "Özgürlük Hareketi", "Demokrasi Güçleri",
            "Yeraltı Meclisi", "Devrim Komitesi", "Sessiz Çoğunluk Hareketi"};
    private static final String[] UPRISE_REP = {"Radikal Cephe", "Milliyetçi Birlik", "Düzen Hareketi",
            "Muhafız Kardeşliği", "Yeni Otorite Partisi"};

    private static void placeOrg(Organization no, Country b, Random r) {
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
    }

    private static boolean hasUprising(WorldModel m, String target) {
        for (Organization o : m.orgs) if (o.target.equals(target) && o.sponsor.isEmpty()) return true;
        return false;
    }

    /** Dis mudahale olmadan, dusuk refah ve istikrarsizlikta (ozellikle tek adam rejimlerinde) dogan orgutler. */
    private static void internalOrgs(WorldModel m, List<Country> list, Random r) {
        for (Country c : list) {
            if (hasUprising(m, c.id)) continue;
            float low = Math.min(c.welfare, c.stability);
            if (low >= 50) continue;
            float mult = c.authority >= 0.8f ? 1.8f : c.authority >= 0.6f ? 1.2f : 0.5f;
            float chance = (50 - low) / 50f * (0.12f + 0.12f * c.authority) * mult;
            if (c.stability <= 15) chance = Math.max(chance, 0.6f);
            if (r.nextFloat() >= chance) continue;

            boolean dict = c.authority >= 0.6f;
            String nm = PREFIX[r.nextInt(PREFIX.length)] + " " + (dict ? UPRISE_DICT[r.nextInt(UPRISE_DICT.length)]
                    : UPRISE_REP[r.nextInt(UPRISE_REP.length)]);
            Organization o = new Organization(m.nextId++, Organization.Kind.UPRISING, nm, "", c.id, 12 + r.nextInt(10));
            if (dict) {
                GovernmentType[] opt = c.gov == GovernmentType.TEOKRASI
                        ? new GovernmentType[]{GovernmentType.DEMOKRASI, GovernmentType.ASKERI_JUNTA}
                        : new GovernmentType[]{GovernmentType.DEMOKRASI, GovernmentType.CUMHURIYET, GovernmentType.DEMOKRASI};
                o.ideology = opt[r.nextInt(opt.length)].name();
            } else {
                GovernmentType[] opt = {GovernmentType.ASKERI_JUNTA, GovernmentType.TEK_PARTI, GovernmentType.KRALLIK};
                o.ideology = opt[r.nextInt(opt.length)].name();
            }
            o.leaderName = Names.person(r);
            placeOrg(o, c, r);
            m.orgs.add(o);
            m.addEvent(nm + " adlı örgüt " + c.name + " içinde halkın refah düzeyinin düşmesiyle ortaya çıktı"
                    + (c.authority >= 0.7f ? " (tek adam rejimine karşı)." : "."), c.id);
        }
    }

    /** Dusman ulke, rakip ulkenin icinde isyan orgutu destekleyebilir. */
    private static void rebels(WorldModel m, List<Country> list, Random r) {
        for (Country a : list) {
            for (Country b : list) {
                if (a == b) continue;
                if (m.rel(a.id, b.id) <= -55 && !m.isAtWar(a.id, b.id) && !hasRebel(m, a.id, b.id)
                        && r.nextFloat() < 0.06f) {
                    String nm = PREFIX[r.nextInt(PREFIX.length)] + " " + REBEL_NAMES[r.nextInt(REBEL_NAMES.length)];
                    Organization no = new Organization(m.nextId++, Organization.Kind.REBEL, nm, a.id, b.id, 10);
                    no.ideology = (r.nextBoolean() ? a.gov : GOVS[r.nextInt(GOVS.length)]).name();
                    no.leaderName = Names.person(r);
                    placeOrg(no, b, r);
                    m.orgs.add(no);
                    m.addEvent(nm + " adlı örgüt " + b.name + " içinde ortaya çıktı; arkasında " + a.name + " olduğu konuşuluyor.", a.id, b.id);
                }
            }
        }
    }

    private static boolean hasRebel(WorldModel m, String sponsor, String target) {
        for (Organization o : m.orgs) if (o.sponsor.equals(sponsor) && o.target.equals(target)) return true;
        return false;
    }

    private static void orgActions(WorldModel m, List<Country> list, Random r) {
        List<Organization> dead = new ArrayList<>();
        for (Organization o : new ArrayList<>(m.orgs)) {
            Country t = m.countries.get(o.target);
            if (t == null) {
                dead.add(o);
                continue;
            }
            boolean sponsored = !o.sponsor.isEmpty() && m.countries.get(o.sponsor) != null;
            if (sponsored) {
                if (m.rel(o.sponsor, o.target) <= -30) o.strength += 2 + r.nextInt(4);
                else o.strength -= 3;
            }
            if (o.kind == Organization.Kind.UPRISING) {
                o.strength += Math.round((50 - Math.min(t.welfare, t.stability + 10)) / 14f) + (t.authority > 0.7f ? 1 : 0);
                if (t.welfare > 60 && t.stability > 55) o.strength -= 4;
            }
            o.strength = clamp(o.strength, 0, 120);
            t.stability = clamp(t.stability - o.strength / 25, 0, 100);

            if (o.siege == 0 && o.strength >= 60 && r.nextFloat() < 0.10f) {
                t.stability = clamp(t.stability - 15, 0, 100);
                t.military = Math.max(5, t.military - 4);
                m.addEvent(o.name + " " + t.name + " içinde silahlı ayaklanma başlattı.", o.target);
                o.strength -= 20;
            }
            // baskent kusatmasi: darbe ancak baskent ele gecirilirse olur
            if (o.siege == 0) {
                if (o.strength >= 55 && t.stability < 38 && m.step - t.lastCoup >= 60 && r.nextFloat() < 0.12f) {
                    o.siege = 1;
                    m.addEvent(o.name + " başkent " + t.name + " üzerine yürüyor! Kuşatma başladı; darbe için başkent ele geçirilmeli.", o.target);
                }
            } else {
                o.siege++;
                if (o.siege > SIEGE_STEPS) resolveSiege(m, o, t, r);
            }
            if (o.strength <= 0 && o.siege == 0) {
                dead.add(o);
                m.addEvent(o.name + " dağıldı.", o.target);
            }
        }
        m.orgs.removeAll(dead);
    }

    private static void resolveSiege(WorldModel m, Organization o, Country t, Random r) {
        float attack = o.strength * (0.8f + 0.4f * r.nextFloat());
        Country sp = o.sponsor.isEmpty() ? null : m.countries.get(o.sponsor);
        if (sp != null) attack += sp.military * 0.15f;
        float defence = (t.military * 0.45f + t.stability * 0.45f + m.garrisonStrength(t.id)) * (0.8f + 0.4f * r.nextFloat());
        if (attack > defence) {
            capitalFallen(m, o, t, r);
        } else {
            o.strength = Math.max(0, o.strength - 35);
            o.siege = 0;
            t.stability = clamp(t.stability + 8, 0, 100);
            m.addEvent(t.name + " başkent kuşatmasını kırdı; " + o.name + " geri çekildi.", o.target);
            hero(m, t, o.name + " saldırısına karşı başkenti savunan komutan", r);
        }
    }

    /** Baskent ele gecirildi: iktidar el degistirir. Dunyada baskent savasini kazanan orgut de bunu tetikler. */
    static void capitalFallen(WorldModel m, Organization o, Country c, Random r) {
        GovernmentType old = c.gov;
        GovernmentType ng;
        try {
            ng = GovernmentType.valueOf(o.ideology);
        } catch (IllegalArgumentException e) {
            ng = GovernmentType.DEMOKRASI;
        }
        String oldLeader = c.leaderLine();
        c.gov = ng;
        c.authority = clampF(ng.defaultAuthority + (r.nextFloat() - 0.5f) * 0.1f, 0.05f, 0.98f);
        c.leader = o.leaderName.isEmpty() ? Names.person(r) : o.leaderName;
        c.leaderVacant = 0;
        c.leaderPlayer = "";
        c.leaderTerm = 0;
        c.lastCoup = m.step;
        c.stability = 50;
        c.welfare = clamp(c.welfare - 3, 0, 100);
        c.eventMod = 0;
        c.candidates.clear();
        c.nextElection = c.isRepublic() ? m.step + TERM : 0;
        cabinet(c, r);
        String how = old == ng ? "iktidar el değiştirdi" : old.displayName + " yıkıldı, " + ng.displayName + " kuruldu";
        m.addEvent("DARBE! " + o.name + " başkenti ele geçirdi. " + c.name + ": " + how + "; eski yönetici " + oldLeader
                + " devrildi, yeni lider " + c.leaderLine() + ".", c.id, o.sponsor.isEmpty() ? c.id : o.sponsor);
        c.heroes.add(new String[]{c.leader, "başkenti ele geçiren devrim lideri", Integer.toString(m.step)});
        if (!o.sponsor.isEmpty() && m.countries.get(o.sponsor) != null) {
            m.setRel(c.id, o.sponsor, m.rel(c.id, o.sponsor) + 40);
        }
        m.orgs.remove(o);
        for (Organization other : m.orgs) if (other.target.equals(c.id)) other.strength = Math.max(0, other.strength - 25);
        for (PlayerRec p : m.players.values()) if (p.faction.equals(o.factionId())) p.faction = c.id;
    }

    // ------------------------------------------------------------ savas

    private static int countWars(WorldModel m, String id) {
        int n = 0;
        for (War w : m.wars) if (w.involves(id)) n++;
        return n;
    }

    private static void declareWars(WorldModel m, List<Country> list, Random r) {
        if (m.wars.size() >= (m.wwActive ? 6 : 3)) return;
        for (Country a : list) {
            for (Country b : list) {
                if (a == b) continue;
                if (m.isAtWar(a.id, b.id)) continue;
                if (a.allies.contains(b.id)) continue;
                if (countWars(m, a.id) >= (m.wwActive ? 2 : 1)) continue;
                if (m.step - a.lastWarEndStep < 10 || m.step - b.lastWarEndStep < 5) continue;
                if (a.stability <= 30) continue;
                int rel = m.rel(a.id, b.id);
                if (rel > -60) continue;
                if (a.military < b.military * 0.7f) continue;
                float chance = 0.055f + (a.authority - 0.5f) * 0.05f + (a.blacklist.contains(b.id) ? 0.02f : 0f);
                if (r.nextFloat() < chance) startWar(m, a, b, list, r);
            }
        }
    }

    private static void startWar(WorldModel m, Country a, Country b, List<Country> list, Random r) {
        m.wars.add(new War(a.id, b.id, m.step, 0));
        a.hubris = Math.min(200, a.hubris + 6);
        a.atrocity += 3;
        m.setRel(a.id, b.id, -95);
        m.addEvent(a.name + ", " + b.name + " ülkesine savaş ilan etti!", a.id, b.id);
        for (Country c : list) {
            if (c == a || c == b || m.isAtWar(c.id, a.id) || m.isAtWar(c.id, b.id)) continue;
            boolean allyOfA = a.allies.contains(c.id);
            boolean allyOfB = b.allies.contains(c.id);
            if (allyOfA && !allyOfB && (m.rel(c.id, b.id) <= -20 || r.nextFloat() < 0.4f)) {
                m.wars.add(new War(c.id, b.id, m.step, 0));
                m.addEvent(c.name + ", müttefiki " + a.name + " tarafında savaşa katıldı.", c.id, a.id, b.id);
            } else if (allyOfB && !allyOfA && (m.rel(c.id, a.id) <= -20 || r.nextFloat() < 0.4f)) {
                m.wars.add(new War(c.id, a.id, m.step, 0));
                m.addEvent(c.name + ", müttefiki " + b.name + " tarafında savaşa katıldı.", c.id, b.id, a.id);
            }
        }
    }

    /** Savas buyur: mevcut savaslara muttefikler zamanla katilir (dunya savasina giden yol). */
    private static void escalate(WorldModel m, List<Country> list, Random r) {
        if (m.wars.size() >= 6) return;
        for (War w : new ArrayList<>(m.wars)) {
            Country a = m.countries.get(w.a), b = m.countries.get(w.b);
            for (Country c : list) {
                if (c == a || c == b || m.isAtWar(c.id, a.id) || m.isAtWar(c.id, b.id)) continue;
                if (countWars(m, c.id) >= 2 || c.stability < 30) continue;
                boolean allyA = a.allies.contains(c.id), allyB = b.allies.contains(c.id);
                if (allyA == allyB) continue;
                Country side = allyA ? a : b, foe = allyA ? b : a;
                if (m.rel(c.id, foe.id) <= 0 && r.nextFloat() < 0.10f) {
                    m.wars.add(new War(c.id, foe.id, m.step, 0));
                    m.addEvent(c.name + ", ittifak çağrısıyla " + side.name + " safında savaşa girdi.", c.id, side.id, foe.id);
                }
            }
        }
    }

    private static void runWars(WorldModel m, Random r) {
        List<War> finished = new ArrayList<>();
        for (War w : m.wars) {
            Country a = m.countries.get(w.a), b = m.countries.get(w.b);
            float ma = a.military * (0.8f + 0.4f * r.nextFloat());
            float mb = b.military * 1.1f * (0.8f + 0.4f * r.nextFloat());
            float pa = ma / Math.max(1f, ma + mb);
            w.momentum += Math.round((pa - 0.5f) * 16) + r.nextInt(3) - 1;
            int la = Math.max(1, Math.round(mb * 0.02f)), lb = Math.max(1, Math.round(ma * 0.02f));
            a.military = Math.max(5, a.military - la);
            b.military = Math.max(5, b.military - lb);
            a.warDead += la * 3;
            b.warDead += lb * 3;

            Country att = w.momentum >= 0 ? a : b;
            Country def = w.momentum >= 0 ? b : a;
            if (!def.villages.isEmpty() && !hasOperation(m, att.id, def.id) && r.nextFloat() < 0.7f) {
                long v = def.villages.get(r.nextInt(def.villages.size()));
                m.ops.add(new Operation(m.nextId++, att.id, def.id, v, 2));
                m.addEvent(att.name + ", " + def.name + " ülkesinin köylerinden birine (" + VillageKey.x(v) + ", "
                        + VillageKey.z(v) + ") operasyon başlattı.", att.id, def.id);
            }
            int dur = m.step - w.startStep;
            if (Math.abs(w.momentum) >= (m.wwActive ? 45 : 25) || dur >= (m.wwActive ? 24 : 15)) finished.add(w);
        }
        for (War w : finished) endWar(m, w, r);
    }

    private static boolean hasOperation(WorldModel m, String att, String def) {
        for (Operation o : m.ops) if (o.attacker.equals(att) && o.defender.equals(def)) return true;
        return false;
    }

    private static void endWar(WorldModel m, War w, Random r) {
        int dur = m.step - w.startStep;
        m.wars.remove(w);
        Country a = m.countries.get(w.a), b = m.countries.get(w.b);
        a.lastWarEndStep = m.step;
        b.lastWarEndStep = m.step;
        m.setRel(a.id, b.id, -45);
        if (Math.abs(w.momentum) >= 8) {
            Country win = w.momentum > 0 ? a : b;
            Country lose = w.momentum > 0 ? b : a;
            win.stability = clamp(win.stability + 8, 0, 100);
            lose.stability = clamp(lose.stability - 20, 0, 100);
            lose.eventMod -= 5;
            win.eventMod += 5;
            win.wealth += 20;
            m.addEvent("Savaş bitti: " + win.name + ", " + lose.name + " ülkesine karşı üstünlük kurdu.", win.id, lose.id);
            if (dur >= 6 && r.nextFloat() < 0.3f) hero(m, win, lose.name + " savaşında zafer komutanı", r);
        } else {
            m.addEvent(a.name + " ile " + b.name + " arasındaki savaş sonuçsuz bitti (ateşkes).", a.id, b.id);
        }
        m.ops.removeIf(o -> (o.attacker.equals(w.a) && o.defender.equals(w.b))
                || (o.attacker.equals(w.b) && o.defender.equals(w.a)));
    }

    private static void resolveOperations(WorldModel m, Random r) {
        List<Operation> done = new ArrayList<>();
        for (Operation o : m.ops) {
            o.stepsLeft--;
            if (o.stepsLeft > 0) continue;
            done.add(o);
            Country att = m.countries.get(o.attacker), def = m.countries.get(o.defender);
            if (!def.villages.contains(o.village)) continue;
            float p = 0.5f + 0.3f * (att.military - def.military) / Math.max(1f, att.military + def.military);
            if (r.nextFloat() < p) {
                def.villages.remove(o.village);
                att.hubris = Math.min(200, att.hubris + 4);
                if (att.hubris >= 50 && r.nextFloat() < 0.3f) {
                    // koy yerle bir edilir: sahiplenilmez
                    def.population -= Math.min(def.population / 4, 1200);
                    def.population = Math.max(300, def.population);
                    att.atrocity += 14;
                    att.warDead += 60;
                    def.warDead += 300;
                    def.stability = clamp(def.stability - 8, 0, 100);
                    m.addEvent(att.name + " ordusu " + def.name + " köyünü (" + VillageKey.x(o.village) + ", "
                            + VillageKey.z(o.village) + ") yerle bir etti; hayatta kalan çok az.", att.id, def.id);
                    if (att.atrocity >= 30 && r.nextFloat() < 0.35f) {
                        att.atrocity += 25;
                        def.population = Math.max(300, def.population - def.population / 5);
                        m.addEvent("SOYKIRIM İDDİASI: " + att.name + ", " + def.name + " halkına karşı sistematik katliam yapıyor. Dünya kınıyor.",
                                att.id, def.id);
                        for (Country o2 : m.countries.values()) if (o2 != att) m.setRel(o2.id, att.id, m.rel(o2.id, att.id) - 12);
                    }
                    continue;
                }
                att.atrocity += 6;
                att.villages.add(o.village);
                att.stability = clamp(att.stability + 3, 0, 100);
                def.stability = clamp(def.stability - 6, 0, 100);
                int moved = Math.min(600, def.population / 6);
                def.population -= moved;
                att.population += moved / 2;
                m.addEvent(att.name + ", " + def.name + " ülkesinin köyünü (" + VillageKey.x(o.village) + ", "
                        + VillageKey.z(o.village) + ") işgal etti.", att.id, def.id);
                if (m.outpostsOf(att.id) < 8) m.addOutpost(att.id, VillageKey.x(o.village) + 40, VillageKey.z(o.village) + 40, "village");
            } else {
                att.military = Math.max(5, att.military - 3);
                m.addEvent(def.name + ", köyünü (" + VillageKey.x(o.village) + ", " + VillageKey.z(o.village)
                        + ") savunup " + att.name + " saldırısını püskürttü.", att.id, def.id);
                if (r.nextFloat() < 0.1f) hero(m, def, "köy savunmasında direnişin simgesi", r);
            }
        }
        m.ops.removeAll(done);
    }

    // ------------------------------------------------------------ karakollar

    private static void outposts(WorldModel m, List<Country> list, Random r) {
        for (Country c : list) {
            int have = m.outpostsOf(c.id);
            int want = m.isAtWarWithAnyone(c.id) ? 5 : 3;
            if (have < want && r.nextFloat() < 0.5f) {
                addBorderOutposts(m, c, 1, r);
                Outpost o = m.outposts.get(m.outposts.size() - 1);
                m.addEvent(c.name + " sınırında yeni bir karakol kurdu (" + o.x + ", " + o.z + ").", c.id);
            }
        }
    }

    // ------------------------------------------------------------ buyuk olaylar

    private static void globalEvents(WorldModel m, List<Country> list, Random r) {
        if (r.nextFloat() > 0.18f) return;
        Country c = list.get(r.nextInt(list.size()));
        switch (r.nextInt(7)) {
            case 0 -> {
                c.eventMod -= 14;
                c.stability = clamp(c.stability - 5, 0, 100);
                m.addEvent(c.name + " ülkesinde kıtlık başladı; halk aç, refah düşüyor.", c.id);
            }
            case 1 -> {
                c.eventMod -= 8;
                c.population = Math.max(300, c.population - c.population / 25);
                m.addEvent(c.name + " ülkesinde salgın hastalık yayılıyor; nüfus kayıp veriyor.", c.id);
                for (Country o : list) {
                    if (o != c && m.rel(o.id, c.id) > 20 && r.nextFloat() < 0.3f) {
                        o.eventMod -= 4;
                        m.addEvent("Salgın " + o.name + " sınırlarına da sıçradı.", o.id, c.id);
                    }
                }
            }
            case 2 -> {
                c.eventMod += 10;
                c.wealth += 30;
                m.addEvent(c.name + " ekonomik atılım yaptı; altın çağ yaşıyor.", c.id);
            }
            case 3 -> {
                c.stability = clamp(c.stability - 8, 0, 100);
                c.wealth = Math.max(-60, c.wealth - 20);
                m.addEvent(c.name + " ülkesinde büyük doğal afet; kayıplar ağır.", c.id);
            }
            case 4 -> {
                c.military = Math.min(130, c.military + 4);
                m.addEvent(c.name + " yeni silah teknolojisi geliştirdi; ordu güçlendi.", c.id);
            }
            case 5 -> {
                if (c.welfare < 55) {
                    c.stability = clamp(c.stability - 10, 0, 100);
                    m.addEvent(c.name + " başkentinde kitlesel hükümet karşıtı gösteriler yapıldı.", c.id);
                }
            }
            default -> {
                c.eventMod += 6;
                m.addEvent(c.name + " ülkesinde bolluk: hasat rekor kırdı.", c.id);
            }
        }
    }

    private static void worldWar(WorldModel m, List<Country> list, Random r) {
        Set<String> bel = new HashSet<>();
        for (War w : m.wars) {
            bel.add(w.a);
            bel.add(w.b);
        }
        boolean natural = m.step >= 30 && bel.size() >= 5 && m.wars.size() >= 4;
        boolean tension = bel.size() >= 3 && m.wars.size() >= 2 && m.step >= 30 && r.nextFloat() < 0.08f;
        if (!m.wwActive && m.step - m.wwEnd >= 60 && (natural || tension)) startWorldWar(m, list, r);
        if (!m.wwActive) return;

        for (String id : bel) {
            Country c = m.countries.get(id);
            c.eventMod -= 2;
            int loss = Math.max(1, c.population / 90);
            c.population = Math.max(300, c.population - loss);
            c.warDead += loss;
        }
        propaganda(m, list, bel, r);
        int days = m.step - m.wwStart;
        if (m.wars.size() <= 1 && days >= 10) {
            m.wwActive = false;
            m.wwEnd = m.step;
            Country best = null;
            int dead = 0;
            for (Country c : list) {
                if (best == null || c.military > best.military) best = c;
                dead += c.warDead;
            }
            m.addEvent("Dünya Savaşı sona erdi (" + days + " gün). Resmî toplam can kaybı: " + dead
                    + ". Kazanan yok; sadece hayatta kalanlar var. En güçlü ordu: " + best.name + ".");
            hero(m, best, "Dünya Savaşı'nın zafer komutanı", r);
            for (Country c : list) c.eventMod -= 4;
        }
    }

    /** Dunya savasi: dunya iki bloga bolunur, bloklar arasinda savaslar ilan edilir. */
    private static void startWorldWar(WorldModel m, List<Country> list, Random r) {
        m.wwActive = true;
        m.wwStart = m.step;
        List<Country> sorted = new ArrayList<>(list);
        sorted.sort((x, y) -> Integer.compare(y.military, x.military));
        Country A = sorted.get(0), B = sorted.get(1);
        for (Country c : sorted) if (c != A && !A.allies.contains(B.id) && m.rel(c.id, B.id) > m.rel(c.id, A.id) && c.allies.contains(A.id)) { B = c; break; }
        List<Country> blocA = new ArrayList<>(), blocB = new ArrayList<>();
        for (Country c : list) {
            if (c == A) blocA.add(c);
            else if (c == B) blocB.add(c);
            else if (A.allies.contains(c.id) || (!B.allies.contains(c.id) && m.rel(c.id, A.id) >= m.rel(c.id, B.id))) blocA.add(c);
            else blocB.add(c);
        }
        m.addEvent("DÜNYA SAVAŞI! Dünya iki bloğa bölündü: " + A.name + " önderliğinde " + blocA.size()
                + " ülke ve " + B.name + " önderliğinde " + blocB.size() + " ülke karşı karşıya. Hiçbir ülke tarafsız kalamayacak.");
        int guard = 0;
        for (Country a : blocA) {
            for (Country b : blocB) {
                if (m.wars.size() >= 7 || guard++ > 40) break;
                if (m.isAtWar(a.id, b.id)) continue;
                if (countWars(m, a.id) >= 2 || countWars(m, b.id) >= 2) continue;
                m.wars.add(new War(a.id, b.id, m.step, 0));
                m.setRel(a.id, b.id, -95);
                a.hubris = Math.min(200, a.hubris + 3);
                m.addEvent(a.name + " ile " + b.name + " arasında savaş başladı.", a.id, b.id);
            }
        }
        for (Country c : list) c.stability = clamp(c.stability - 5, 0, 100);
    }

    private static final String[] SPEECH = {
            "'Zafer çok yakın! Her fedakârlık bu vatanın şerefi içindir.'",
            "'Düşman çöküyor, halkımız tarihin en büyük günlerini yaşıyor.'",
            "'Geri adım yok. Cepheye gitmeyen, tarihe ihanet eder.'",
            "'Bu bir savaş değil, bir kurtuluş; kaybettiklerimiz boşuna ölmedi.'"};
    private static final String[] GRIEF = {
            "%s kentlerinde cephe listeleri her gün uzuyor; aileler kapıda haber bekliyor.",
            "%s'de karne uygulaması başladı; devlet radyosu hâlâ 'bolluk' diyor.",
            "%s hastanelerinde yatak kalmadı; yaralılar koridorlarda bekliyor.",
            "%s'de gece sirenleri yeniden çaldı; çocuklar sığınaklarda uyudu.",
            "%s köylerinden gençlerin tamamı cepheye gönderildi; tarlalar boş kaldı."};
    private static final String[] PROFIT = {
            "%s silah fabrikaları üç vardiya çalışıyor; savaş tüccarları rekor kâr açıkladı.",
            "%s yönetimi savaşın getirdiği ganimetle halka bayram yaptırdı; savaş karşıtlarına gözaltı geldi.",
            "%s'de savaş sayesinde işsizlik sıfırlandı; yöneticiler 'bu savaş uzasın' diye fısıldıyor."};

    /** Propaganda ve gercek yuz: resmi aciklamalar ile savasin gercek bedeli yan yana. */
    private static void propaganda(WorldModel m, List<Country> list, Set<String> bel, Random r) {
        List<Country> bl = new ArrayList<>();
        for (String id : bel) bl.add(m.countries.get(id));
        if (bl.isEmpty()) return;
        Country c = bl.get(r.nextInt(bl.size()));
        m.addEvent(c.gov.leaderTitle + " " + c.leader + " halka seslendi: " + SPEECH[r.nextInt(SPEECH.length)]
                + " (Resmî kayıp açıklaması: " + (c.warDead / 3) + ")", c.id);
        Country d = bl.get(r.nextInt(bl.size()));
        boolean rich = d.welfare >= 60 && d.hubris >= 20 && r.nextBoolean();
        m.addEvent(String.format(rich ? PROFIT[r.nextInt(PROFIT.length)] : GRIEF[r.nextInt(GRIEF.length)], d.name), d.id);
        if (m.step % 2 == 0) {
            int dead = 0, vil = 0;
            for (Country x : list) { dead += x.warDead; vil += x.atrocity; }
            m.addEvent("Dünya Savaşı'nın " + (m.step - m.wwStart + 1) + ". günü: bağımsız kaynaklara göre toplam can kaybı "
                    + dead + " (resmî rakamların çok üstünde). Kimse bu savaşı kazanmıyor.");
        }
    }

    // ------------------------------------------------------------ secimler

    private static final String[] PARTIES = {"Ulusal Birlik Partisi", "Halk Cephesi", "Reform Hareketi", "Muhafazakâr Parti",
            "Yeşil Gelecek", "Vatan Partisi", "Liberal İttifak", "İşçi ve Köylü Partisi", "Sosyal Demokratlar", "Yeni Düzen"};

    private static void elections(WorldModel m, List<Country> list, Random r) {
        for (Country c : list) {
            if (!c.isRepublic() || c.leaderVacant > 0) continue;
            if (c.nextElection == 0) c.nextElection = m.step + TERM;
            if (c.candidates.isEmpty() && m.step >= c.nextElection - CAMPAIGN && m.step < c.nextElection) {
                startCampaign(m, c, r);
            }
            if (m.step >= c.nextElection) holdElection(m, c, r);
        }
    }

    static void startCampaign(WorldModel m, Country c, Random r) {
        c.candidates.clear();
        Candidate inc = new Candidate(c.leader, PARTIES[r.nextInt(PARTIES.length)], c.authority);
        inc.playerUuid = c.leaderPlayer;
        c.candidates.add(inc);
        for (int i = 0; i < 2; i++) {
            float auth = clampF(c.authority + (i == 0 ? -0.3f : 0.3f) + (r.nextFloat() - 0.5f) * 0.15f, 0.05f, 0.98f);
            String party;
            do {
                party = PARTIES[r.nextInt(PARTIES.length)];
            } while (partyUsed(c, party));
            c.candidates.add(new Candidate(Names.person(r), party, auth));
        }
        m.addEvent(c.name + " seçim kampanyası başladı: adaylar " + c.candidates.get(0).name + " (" + c.candidates.get(0).party
                + "), " + c.candidates.get(1).name + " (" + c.candidates.get(1).party + "), " + c.candidates.get(2).name
                + " (" + c.candidates.get(2).party + "). " + CAMPAIGN + " gün içinde oy verilebilir.", c.id);
    }

    private static boolean partyUsed(Country c, String p) {
        for (Candidate k : c.candidates) if (k.party.equals(p)) return true;
        return false;
    }

    static String electionKey(Country c) {
        return c.id + "@" + c.nextElection;
    }

    /** Aday puanlari (yuzde). Oyuncu oylari secmen sayisinin %2'si agirlikla eklenir. */
    static float[] shares(WorldModel m, Country c, Random r, boolean noise) {
        int n = c.candidates.size();
        float[] score = new float[n];
        float sum = 0;
        for (int i = 0; i < n; i++) {
            Candidate k = c.candidates.get(i);
            float s;
            if (i == 0) {
                s = 40 + (c.welfare - 50) * 0.9f + (c.stability - 50) * 0.3f + 5;
            } else {
                s = 30 + (50 - c.welfare) * 0.5f + Math.abs(k.authority - c.authority) * -8f;
            }
            if (!k.playerUuid.isEmpty()) {
                PlayerRec p = m.players.get(k.playerUuid);
                s = 24 + (p == null ? 0 : Math.min(30, p.points / 20f + p.missionsDone * 0.5f));
            }
            if (noise) s += r.nextFloat() * 12f;
            score[i] = Math.max(3f, s);
            sum += score[i];
        }
        float[] share = new float[n];
        for (int i = 0; i < n; i++) share[i] = score[i] / sum;
        String key = electionKey(c);
        for (PlayerRec p : m.players.values()) {
            if (p.voteKey.equals(key) && p.voteIdx >= 0 && p.voteIdx < n) share[p.voteIdx] += 0.02f;
        }
        float t = 0;
        for (float f : share) t += f;
        for (int i = 0; i < n; i++) share[i] = share[i] / t * 100f;
        return share;
    }

    private static void holdElection(WorldModel m, Country c, Random r) {
        if (c.candidates.isEmpty()) startCampaign(m, c, r);
        float[] sh = shares(m, c, r, true);
        int win = 0;
        for (int i = 1; i < sh.length; i++) if (sh[i] > sh[win]) win = i;
        Candidate w = c.candidates.get(win);
        StringBuilder res = new StringBuilder();
        for (int i = 0; i < sh.length; i++) {
            res.append(res.length() > 0 ? ", " : "").append(c.candidates.get(i).name).append(" %").append(Math.round(sh[i]));
        }
        String key = electionKey(c);
        for (PlayerRec p : m.players.values()) {
            if (p.voteKey.equals(key)) {
                p.points += 10;
                p.voteKey = "";
                p.voteIdx = -1;
            }
        }
        if (win == 0) {
            m.addEvent(c.name + " seçimleri: " + w.name + " görevini sürdürdü (" + res + ").", c.id);
        } else {
            String old = c.leader;
            c.leader = w.name;
            c.leaderPlayer = w.playerUuid;
            c.leaderTerm = 0;
            c.authority = clampF(c.authority * 0.4f + w.authority * 0.6f, 0.05f, 0.98f);
            c.stability = clamp(c.stability + 4, 0, 100);
            cabinet(c, r);
            m.addEvent(c.name + " seçimleri: iktidar değişti! " + w.name + " (" + w.party + ") " + old
                    + "'ın yerine seçildi (" + res + ").", c.id);
            if (!w.playerUuid.isEmpty()) {
                PlayerRec p = m.players.get(w.playerUuid);
                if (p != null) p.points += 150;
            }
        }
        c.candidates.clear();
        c.nextElection = m.step + TERM;
    }

    // ------------------------------------------------------------ kara liste

    private static void blacklists(WorldModel m, List<Country> list) {
        for (Country a : list) {
            for (Country b : list) {
                if (a == b) continue;
                int rel = m.rel(a.id, b.id);
                if (rel <= -70 && !a.allies.contains(b.id)) {
                    if (a.blacklist.add(b.id)) {
                        m.addEvent(a.name + ", " + b.name + " ülkesini kara listeye aldı (ambargo).", a.id, b.id);
                    }
                } else if (rel >= -25) {
                    if (a.blacklist.remove(b.id)) {
                        m.addEvent(a.name + ", " + b.name + " ülkesini kara listeden çıkardı.", a.id, b.id);
                    }
                }
            }
            for (Organization o : m.orgs) if (o.target.equals(a.id)) a.blacklist.add(o.factionId());
            a.blacklist.removeIf(id -> id.startsWith("org:") && m.orgByFaction(id) == null);
        }
    }
}
