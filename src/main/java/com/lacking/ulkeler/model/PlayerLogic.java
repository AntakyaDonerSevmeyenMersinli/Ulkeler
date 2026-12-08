package com.lacking.ulkeler.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Oyuncunun ulkelere/orgutlere katilmasi, gorevler, rutbe, secimde oy ve adaylik. Minecraft'a bagimli degil. */
public final class PlayerLogic {
    private PlayerLogic() {}

    /** Bir islemin sonucu: oyuncuya soylenecek mesajlar ve verilecek oduller. */
    public static final class Result {
        public final List<String> messages = new ArrayList<>();
        public String rewardItem = "";
        public int rewardCount = 0;
        public String rank2Item = "";
        public int rank2Count = 0;
        public boolean error = false;

        Result msg(String s) {
            messages.add(s);
            return this;
        }
    }

    private static Result err(String s) {
        Result r = new Result();
        r.error = true;
        r.messages.add(s);
        return r;
    }

    // ------------------------------------------------------------ katilma

    public static Result join(WorldModel m, PlayerRec p, String faction) {
        Country c = m.get(faction);
        Organization o = m.orgByFaction(faction);
        if (c == null && o == null) return err("Böyle bir ülke ya da örgüt yok: " + faction);
        if (p.faction.equals(faction)) return err("Zaten bu tarafa bağlısın.");
        if (c != null && p.heatOf(c.id) >= 3) return err(c.name + " seni arıyor; şu an kabul etmezler. Bir süre bekle.");
        leave(m, p, false);
        p.faction = faction;
        p.mission = new Mission();
        Result r = new Result();
        if (c != null) {
            r.msg("Artık " + c.name + " vatandaşısın. Rütben: " + p.rank().displayName + ". Görev Panosu'ndan görev alabilirsin.");
            m.addEvent(p.name + " adlı oyuncu " + c.name + " ordusuna katıldı.", c.id);
        } else {
            r.msg("Artık " + o.name + " örgütünün üyesisin. Rütben: " + p.rank().displayName + ". Görev Panosu'ndan görev alabilirsin.");
            m.addEvent(p.name + " adlı oyuncu " + o.name + " örgütüne katıldı.", o.target);
        }
        return r;
    }

    public static void leave(WorldModel m, PlayerRec p, boolean announce) {
        if (p.faction.isEmpty()) return;
        Country c = m.get(p.faction);
        if (c != null && c.leaderPlayer.equals(p.uuid)) {
            c.leaderPlayer = "";
            c.leaderVacant = 1;
            m.leaderWasKilled.add(c.id);
            m.addEvent(p.name + " devlet başkanlığından istifa etti; " + c.name + " yeni lider arıyor.", c.id);
        }
        if (announce && c != null) m.addEvent(p.name + " " + c.name + " ordusundan ayrıldı.", c.id);
        p.faction = "";
        p.mission = new Mission();
    }

    // ------------------------------------------------------------ gorevler

    private static final String[][] ITEMS = {
            {"minecraft:iron_ingot", "12"}, {"minecraft:bread", "16"}, {"minecraft:gold_ingot", "6"},
            {"minecraft:coal", "24"}, {"minecraft:cooked_beef", "10"}, {"minecraft:arrow", "32"}};

    public static Result newMission(WorldModel m, PlayerRec p, Random r) {
        if (!p.member()) return err("Görev almak için önce bir ülkeye ya da örgüte katıl (Kayıt Bürosu bloğu).");
        if (p.mission.active()) return err("Zaten aktif bir görevin var: " + p.mission.describe(m));
        List<Mission> opts = new ArrayList<>();
        boolean org = p.faction.startsWith("org:");
        Country own = org ? null : m.get(p.faction);
        Organization o = org ? m.orgByFaction(p.faction) : null;

        // KILL
        List<String> foes = new ArrayList<>();
        if (own != null) {
            for (War w : m.wars) if (w.involves(own.id)) foes.add(w.other(own.id));
            for (Organization x : m.orgs) if (x.target.equals(own.id)) foes.add(x.factionId());
        } else if (o != null) {
            foes.add(o.target);
        }
        if (!foes.isEmpty()) {
            Mission k = new Mission();
            k.type = "KILL";
            k.target = foes.get(r.nextInt(foes.size()));
            k.need = 4 + r.nextInt(5);
            k.points = 12 + k.need * 2;
            opts.add(k);
        }
        // HUNT
        Mission h = new Mission();
        h.type = "HUNT";
        h.need = 6 + r.nextInt(6);
        h.points = 8 + h.need;
        opts.add(h);
        // VISIT
        Mission v = new Mission();
        v.type = "VISIT";
        v.points = 14;
        v.radius = 30;
        boolean placed = false;
        if (own != null) {
            List<int[]> spots = new ArrayList<>();
            List<String> names = new ArrayList<>();
            spots.add(new int[]{own.capX, own.capZ});
            names.add(own.name + " başkenti");
            for (long vk : own.villages) {
                spots.add(new int[]{VillageKey.x(vk), VillageKey.z(vk)});
                names.add("Köy");
            }
            for (Outpost q : m.outposts) {
                if (q.owner.equals(own.id)) {
                    spots.add(new int[]{q.x, q.z});
                    names.add("Karakol");
                }
            }
            int i = r.nextInt(spots.size());
            v.x = spots.get(i)[0];
            v.z = spots.get(i)[1];
            v.label = "Devriye: " + names.get(i);
            placed = true;
        } else if (o != null) {
            Country t = m.get(o.target);
            if (t != null) {
                List<Outpost> enemy = new ArrayList<>();
                for (Outpost q : m.outposts) if (q.owner.equals(t.id)) enemy.add(q);
                if (!enemy.isEmpty()) {
                    Outpost q = enemy.get(r.nextInt(enemy.size()));
                    v.x = q.x;
                    v.z = q.z;
                    v.label = "Keşif: " + t.name + " karakolu";
                } else {
                    v.x = t.capX;
                    v.z = t.capZ;
                    v.label = "Keşif: " + t.name + " başkenti";
                    v.radius = 60;
                }
                placed = true;
            }
        }
        if (placed) opts.add(v);
        // DELIVER
        Mission d = new Mission();
        String[] it = ITEMS[r.nextInt(ITEMS.length)];
        d.type = "DELIVER";
        d.item = it[0];
        d.need = Integer.parseInt(it[1]);
        d.points = 10 + d.need / 3;
        opts.add(d);

        Mission pick = opts.get(r.nextInt(opts.size()));
        pick.rewardItem = r.nextInt(4) == 0 ? "minecraft:golden_apple" : "minecraft:emerald";
        pick.rewardCount = pick.rewardItem.endsWith("apple") ? 1 : 2 + pick.points / 6;
        p.mission = pick;
        Result res = new Result();
        res.msg("Yeni görev: " + pick.describe(m) + " Ödül: " + pick.points + " itibar + " + pick.rewardCount + " "
                + pick.rewardItem.replace("minecraft:", "") + ".");
        return res;
    }

    public static Result cancelMission(PlayerRec p) {
        p.mission = new Mission();
        return new Result().msg("Görev iptal edildi.");
    }

    /** Gorev tamamlandi: puan, odul, rutbe atlamasi. */
    public static Result complete(WorldModel m, PlayerRec p) {
        Result res = new Result();
        Mission ms = p.mission;
        Rank before = p.rank();
        p.points += ms.points;
        p.missionsDone++;
        res.rewardItem = ms.rewardItem;
        res.rewardCount = ms.rewardCount;
        res.msg("GÖREV TAMAMLANDI! +" + ms.points + " itibar (toplam " + p.points + ").");
        p.mission = new Mission();
        Rank after = p.rank();
        if (after.ordinal() > before.ordinal()) {
            res.msg("TERFİ! Yeni rütben: " + after.displayName + ".");
            if (after.ordinal() >= 5) {
                res.rank2Item = "minecraft:diamond";
                res.rank2Count = after.ordinal() - 3;
            } else {
                res.rank2Item = "minecraft:golden_apple";
                res.rank2Count = after.ordinal();
            }
            Country c = m.get(p.faction);
            if (c != null && after.ordinal() >= Rank.YUZBASI.ordinal() && !isHero(c, p.name)) {
                c.heroes.add(new String[]{p.name, "ordunun gözde subayı (" + after.displayName + ")", Integer.toString(m.step)});
                while (c.heroes.size() > 12) c.heroes.remove(0);
                m.addEvent(p.name + " " + c.name + " tarafından ulusal kahraman ilan edildi.", c.id);
                res.msg("Ulusal kahraman ilan edildin!");
            }
        }
        return res;
    }

    private static boolean isHero(Country c, String name) {
        for (String[] h : c.heroes) if (h[0].equals(name)) return true;
        return false;
    }

    // ------------------------------------------------------------ olaylar

    /** Oyuncu bir askeri oldurdu. */
    public static Result onKill(WorldModel m, PlayerRec p, String victimFaction) {
        Result res = new Result();
        p.kills++;
        if (victimFaction.isEmpty()) return res;
        if (p.member() && p.faction.equals(victimFaction)) {
            p.points = Math.max(0, p.points - 5);
            p.addHeat(victimFaction, 3);
            res.msg("Kendi tarafından birini öldürdün! İtibar -5.");
            if (p.heatOf(victimFaction) >= 6) {
                leave(m, p, false);
                res.msg("Hainlik nedeniyle ordudan atıldın.");
            }
            return res;
        }
        if (p.member() && m.friendly(victimFaction, p.faction)) {
            p.points = Math.max(0, p.points - 3);
            p.addHeat(victimFaction, 2);
            res.msg("Müttefik bir askeri öldürdün! İtibar -3.");
            return res;
        }
        boolean enemy = p.member() && m.hostile(p.faction, victimFaction);
        if (enemy) {
            p.points += 1;
            Mission ms = p.mission;
            if (ms.active() && ms.type.equals("KILL") && ms.target.equals(victimFaction)) {
                ms.progress++;
                if (ms.progress >= ms.need) return complete(m, p);
                res.msg("Görev ilerlemesi: " + ms.progress + "/" + ms.need);
            }
        } else if (m.get(victimFaction) != null) {
            p.addHeat(victimFaction, 2);
            if (p.heatOf(victimFaction) >= 3) res.msg(m.get(victimFaction).name + " artık seni arıyor!");
        }
        return res;
    }

    public static Result onMonsterKill(WorldModel m, PlayerRec p) {
        Result res = new Result();
        Mission ms = p.mission;
        if (ms.active() && ms.type.equals("HUNT")) {
            ms.progress++;
            if (ms.progress >= ms.need) return complete(m, p);
            res.msg("Görev ilerlemesi: " + ms.progress + "/" + ms.need);
        }
        return res;
    }

    public static Result checkVisit(WorldModel m, PlayerRec p, double x, double z) {
        Mission ms = p.mission;
        if (!ms.active() || !ms.type.equals("VISIT")) return null;
        double dx = x - ms.x, dz = z - ms.z;
        if (dx * dx + dz * dz <= (double) ms.radius * ms.radius) return complete(m, p);
        return null;
    }

    // ------------------------------------------------------------ secim

    public static Result vote(WorldModel m, PlayerRec p, String countryId, int idx) {
        Country c = m.get(countryId);
        if (c == null) return err("Böyle bir ülke yok.");
        if (!c.isRepublic()) return err(c.name + " bir cumhuriyet/demokrasi değil; seçim yapılmıyor.");
        if (c.candidates.isEmpty()) {
            return err("Şu an seçim kampanyası yok. Sonraki seçim: Gün " + c.nextElection + " (bugün Gün " + m.step + ").");
        }
        if (!p.faction.equals(countryId)) return err("Sadece vatandaşlar oy kullanabilir: önce Kayıt Bürosu'ndan bu ülkeye katıl.");
        if (idx < 1 || idx > c.candidates.size()) return err("Aday numarası 1-" + c.candidates.size() + " olmalı.");
        p.voteKey = Dynamics.electionKey(c);
        p.voteIdx = idx - 1;
        return new Result().msg("Oyunu " + c.candidates.get(idx - 1).name + " için kullandın. (Değiştirmek için tekrar oy ver.)");
    }

    public static Result runFor(WorldModel m, PlayerRec p, String countryId) {
        Country c = m.get(countryId);
        if (c == null) return err("Böyle bir ülke yok.");
        if (!c.isRepublic()) return err(c.name + " seçimle yönetilmiyor.");
        if (!p.faction.equals(countryId)) return err("Aday olmak için o ülkenin vatandaşı olmalısın.");
        if (c.candidates.isEmpty()) return err("Şu an seçim kampanyası yok. Sonraki seçim: Gün " + c.nextElection + ".");
        if (p.points < 30) return err("Aday olmak için en az Onbaşı rütbesi (30 itibar) gerekir. Şu an: " + p.points);
        for (Candidate k : c.candidates) if (k.playerUuid.equals(p.uuid)) return err("Zaten adaysın.");
        if (c.candidates.size() >= 5) return err("Aday listesi dolu.");
        Candidate k = new Candidate(p.name, "Bağımsız", 0.5f);
        k.playerUuid = p.uuid;
        c.candidates.add(k);
        m.addEvent(p.name + " " + c.name + " devlet başkanlığı seçimlerine bağımsız aday olarak katıldı.", c.id);
        return new Result().msg("Adaylığın ilan edildi! İtibarın ve tamamladığın görevler oy oranını belirler.");
    }

    public static List<String> electionLines(WorldModel m, Country c) {
        List<String> out = new ArrayList<>();
        if (!c.isRepublic()) {
            out.add(c.name + " seçimle yönetilmiyor (" + c.gov.displayName + ").");
            return out;
        }
        if (c.candidates.isEmpty()) {
            out.add("Sonraki seçim: Gün " + c.nextElection + " (kampanya " + Dynamics.CAMPAIGN + " gün önce başlar). Şu an Gün " + m.step + ".");
            return out;
        }
        float[] sh = Dynamics.shares(m, c, new Random(1), false);
        out.add("SEÇİM KAMPANYASI — seçim günü: Gün " + c.nextElection + ". Anket sonuçları:");
        for (int i = 0; i < c.candidates.size(); i++) {
            Candidate k = c.candidates.get(i);
            out.add((i + 1) + ") " + k.name + " — " + k.party + " (" + k.platform() + ") %" + Math.round(sh[i])
                    + (k.playerUuid.isEmpty() ? "" : "  [oyuncu]") + (i == 0 && k.playerUuid.isEmpty() ? "  [görevdeki]" : ""));
        }
        return out;
    }
}
