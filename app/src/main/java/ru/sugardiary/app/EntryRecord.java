package ru.sugardiary.app;

import java.io.Serializable;

public class EntryRecord implements Serializable {
    private static final long serialVersionUID = 1L;

    public long id;
    public long timestamp;
    public Double sugar;
    public Double foodCarbs;
    public Double insulinShort;
    public Double insulinLong;
    public String comment;

    public EntryRecord copy() {
        EntryRecord copy = new EntryRecord();
        copy.id = id;
        copy.timestamp = timestamp;
        copy.sugar = sugar;
        copy.foodCarbs = foodCarbs;
        copy.insulinShort = insulinShort;
        copy.insulinLong = insulinLong;
        copy.comment = comment;
        return copy;
    }

    public boolean hasSugar() {
        return sugar != null;
    }

    public boolean hasFood() {
        return foodCarbs != null;
    }

    public boolean hasInsulin() {
        return insulinShort != null || insulinLong != null;
    }

    public boolean hasComment() {
        return DiaryRepository.normalizeComment(comment) != null;
    }
}
