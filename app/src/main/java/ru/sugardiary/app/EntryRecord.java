package ru.sugardiary.app;

public class EntryRecord {
    public long id;
    public long timestamp;
    public Double sugar;
    public Double foodCarbs;
    public String foodDesc;
    public String foodMode;
    public String foodItems;
    public Double insulinShort;
    public Double insulinLong;

    public boolean hasSugar() {
        return sugar != null;
    }

    public boolean hasFood() {
        return foodCarbs != null;
    }

    public boolean hasInsulin() {
        return insulinShort != null || insulinLong != null;
    }
}
