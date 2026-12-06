package com.lacking.ulkeler.model;

/** Karakol: bir ulkenin sinir ya da isgal ettigi koyun yakinindaki kucuk askeri ussu. */
public final class Outpost {
    public final int id;
    public String owner;
    public int x;
    public int z;
    public int y;
    public boolean resolved;
    public boolean built;
    /** "border" (sinir karakolu) ya da "village" (isgal edilen koy). */
    public String kind;

    public Outpost(int id, String owner, int x, int z, String kind) {
        this.id = id;
        this.owner = owner;
        this.x = x;
        this.z = z;
        this.kind = kind;
    }
}
