package com.lacking.ulkeler.model;

public enum RelationStatus {
    SAVASTA("Savaşta"),
    MUTTEFIK("Müttefik"),
    DOST("Dost"),
    TARAFSIZ("Tarafsız"),
    RAKIP("Rakip"),
    DUSMAN("Düşman");

    public final String displayName;

    RelationStatus(String displayName) {
        this.displayName = displayName;
    }
}
