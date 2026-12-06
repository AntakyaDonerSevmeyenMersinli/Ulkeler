package com.lacking.ulkeler.model;

public final class War {
    public final String a;
    public final String b;
    public final int startStep;
    /** + ise a ustun, - ise b ustun */
    public int momentum;

    public War(String a, String b, int startStep, int momentum) {
        this.a = a;
        this.b = b;
        this.startStep = startStep;
        this.momentum = momentum;
    }

    public boolean involves(String id) {
        return a.equals(id) || b.equals(id);
    }

    public String other(String id) {
        return a.equals(id) ? b : a;
    }
}
