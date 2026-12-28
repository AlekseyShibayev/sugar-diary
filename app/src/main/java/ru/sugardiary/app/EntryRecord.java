package ru.sugardiary.app;

public class EntryRecord {
    public long id;
    public long timestamp;
    public Double sugar;
    public Double foodCarbs;
    public Double insulinShort;
    public Double insulinLong;
    public String comment;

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
