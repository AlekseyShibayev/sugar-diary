package ru.sugardiary.app;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

public class EntryEntityTest {

    @Test
    public void roundTripKeepsAllValuesAndNormalizesComment() {
        EntryRecord record = new EntryRecord();
        record.id = 7;
        record.timestamp = 123456789L;
        record.sugar = 6.8;
        record.foodCarbs = 45.0;
        record.insulinShort = 4.0;
        record.insulinLong = 10.0;
        record.comment = "  Прошёл 15 тысяч шагов.  ";

        EntryEntity entity = EntryEntity.fromRecord(record);

        assertThat(entity.id).isEqualTo(7);
        assertThat(entity.sugarTenths).isEqualTo(68);
        assertThat(entity.foodAmount).isEqualTo(45);
        assertThat(entity.insulinShort).isEqualTo(4);
        assertThat(entity.insulinLong).isEqualTo(10);
        assertThat(entity.comment).isEqualTo("Прошёл 15 тысяч шагов.");

        EntryRecord restored = entity.toRecord();
        assertThat(restored.id).isEqualTo(7);
        assertThat(restored.timestamp).isEqualTo(123456789L);
        assertThat(restored.sugar).isEqualTo(6.8);
        assertThat(restored.foodCarbs).isEqualTo(45.0);
        assertThat(restored.insulinShort).isEqualTo(4.0);
        assertThat(restored.insulinLong).isEqualTo(10.0);
        assertThat(restored.comment).isEqualTo("Прошёл 15 тысяч шагов.");
    }

    @Test
    public void roundTripKeepsNullableIndicatorsNull() {
        EntryRecord record = new EntryRecord();
        record.timestamp = 1000L;
        record.comment = "   ";

        EntryEntity entity = EntryEntity.fromRecord(record);

        assertThat(entity.sugarTenths).isNull();
        assertThat(entity.foodAmount).isNull();
        assertThat(entity.insulinShort).isNull();
        assertThat(entity.insulinLong).isNull();
        assertThat(entity.comment).isNull();

        EntryRecord restored = entity.toRecord();
        assertThat(restored.sugar).isNull();
        assertThat(restored.foodCarbs).isNull();
        assertThat(restored.insulinShort).isNull();
        assertThat(restored.insulinLong).isNull();
        assertThat(restored.comment).isNull();
    }
}
