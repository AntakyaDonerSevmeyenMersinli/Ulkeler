package com.lacking.ulkeler.model;

/** Orgut: REBEL = bir ulkenin disaridan desteklenen isyan orgutu. */
public final class Organization {
    public enum Kind { REBEL }

    public final int id;
    public final Kind kind;
    public String name;
    /** Orgutu destekleyen ulke */
    public String sponsor;
    /** Orgutun faaliyet gosterdigi ulke */
    public String target;
    public int strength;

    public Organization(int id, Kind kind, String name, String sponsor, String target, int strength) {
        this.id = id;
        this.kind = kind;
        this.name = name;
        this.sponsor = sponsor;
        this.target = target;
        this.strength = strength;
    }
}
