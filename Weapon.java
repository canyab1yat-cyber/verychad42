package com.example.orbital;

/** Тайминги катсцены каждого оружия (в тиках). */
public enum Weapon {
    ORBITAL(Timeline.IMPACT, Timeline.END, Timeline.FADE_OUT),
    ZEUS(Timeline.ZEUS_IMPACT, Timeline.ZEUS_END, Timeline.ZEUS_FADE_OUT);

    public final int impact, end, fadeOut;

    Weapon(int impact, int end, int fadeOut) {
        this.impact = impact;
        this.end = end;
        this.fadeOut = fadeOut;
    }
}
