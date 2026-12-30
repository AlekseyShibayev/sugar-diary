package ru.sugardiary.app;

import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.TimeZone;

final class RecordRowModel {
    final EntryRecord record;
    final TimeZone timeZone;
    final boolean[] listFields;
    final Locale locale;

    RecordRowModel(EntryRecord record, TimeZone timeZone, boolean[] listFields, Locale locale) {
        this.record = Objects.requireNonNull(record, "record").copy();
        this.timeZone = (TimeZone) Objects.requireNonNull(timeZone, "timeZone").clone();
        this.listFields = Objects.requireNonNull(listFields, "listFields").clone();
        this.locale = Objects.requireNonNull(locale, "locale");
    }

    boolean sameItem(RecordRowModel other) {
        return other != null && record.id == other.record.id;
    }

    boolean sameContent(RecordRowModel other) {
        if (other == null) {
            return false;
        }
        return record.id == other.record.id
                && record.timestamp == other.record.timestamp
                && Objects.equals(record.sugar, other.record.sugar)
                && Objects.equals(record.foodCarbs, other.record.foodCarbs)
                && Objects.equals(record.insulinShort, other.record.insulinShort)
                && Objects.equals(record.insulinLong, other.record.insulinLong)
                && Objects.equals(record.comment, other.record.comment)
                && timeZone.getID().equals(other.timeZone.getID())
                && Arrays.equals(listFields, other.listFields)
                && Objects.equals(locale, other.locale);
    }
}
