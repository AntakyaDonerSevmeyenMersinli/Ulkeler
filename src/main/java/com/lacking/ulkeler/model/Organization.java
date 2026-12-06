package com.lacking.ulkeler.model;

/** Orgut: REBEL = bir ulkenin disaridan desteklenen isyan orgutu. */
public final class Organization {
    public enum Kind { REBEL, UPRISING }

    public final int id;
    public final Kind kind;
    public String name;
    /** Orgutu destekleyen ulke */
    public String sponsor;
    /** Orgutun faaliyet gosterdigi ulke */
    public String target;
    public int strength;
    /** Basari halinde kuracagi yonetim (GovernmentType adi). */
    public String ideology = "DEMOKRASI";
    public String leaderName = "";
    /** > 0 ise orgut baskent kusatmasinda (kusatma adimi). */
    public int siege = 0;
    /** Saklanma/kamp konumu. resolved=false ise henuz dunyada yer bulunmadi. */
    public int hx;
    public int hz;
    public int hy;
    public boolean resolved;
    public boolean campBuilt;
    /** Cagrilabilecek uye sayisi; her yeni uye bir tane harcar, guc arttikca yavasca dolar. */
    public int manpower = 4;
    public float recruitProgress = 0f;

    /** Askerlerin fraksiyon kimligi (SoldierEntity.countryId alani). */
    public String factionId() {
        return "org:" + id;
    }

    public Organization(int id, Kind kind, String name, String sponsor, String target, int strength) {
        this.id = id;
        this.kind = kind;
        this.name = name;
        this.sponsor = sponsor;
        this.target = target;
        this.strength = strength;
    }
}
