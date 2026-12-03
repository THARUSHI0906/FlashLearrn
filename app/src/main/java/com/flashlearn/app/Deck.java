package com.flashlearn.app;

public class Deck {
    public int id;
    public String name;
    public String category;
    public int color;
    public String icon;

    public Deck(int id, String name, String category, int color, String icon) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.color = color;
        this.icon = icon;
    }
}