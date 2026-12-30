package com.example.orbital;

/** Общая временная шкала (в тиках) для сервера и клиента. 20 тиков = 1 секунда. */
public final class Timeline {
    public static final int ARRIVE_END = 50;    // НЛО прилетело
    public static final int COCKPIT_IN = 70;    // камера в кабине
    public static final int ARM_UP = 74;
    public static final int PRESS = 92;         // кнопка нажата
    public static final int PULL_OUT = 110;     // выход из кабины
    public static final int OUTSIDE = 130;
    public static final int BEAM = 140;         // выстрел
    public static final int IMPACT = 166;       // касание и взрыв
    public static final int RETURN = 178;       // начало возврата камеры
    public static final int END = 200;          // конец катсцены
    public static final int FADE_OUT = 420;     // исчезновение эффектов

    // Пистолет Зевса
    public static final int Z_ROOM = 20;        // перенос в каморку
    public static final int Z_ALARM = 42;
    public static final int Z_WAKE = 60;
    public static final int Z_LEAVE = 84;
    public static final int Z_FLIGHT = 100;
    public static final int Z_ORBIT = 160;
    public static final int Z_THROW = 214;
    public static final int Z_SURFACE = 232;
    public static final int ZEUS_IMPACT = 242;
    public static final int Z_RETURN = 278;
    public static final int ZEUS_END = 300;
    public static final int ZEUS_FADE_OUT = 420;

    public static final double UFO_HEIGHT = 120.0;

    private Timeline() {}
}
