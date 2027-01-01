package ru.sugardiary.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class KeysetPaginationTest {

    private static EntryRecord entry(long id, long timestamp) {
        EntryRecord entry = new EntryRecord();
        entry.id = id;
        entry.timestamp = timestamp;
        entry.sugar = 6.8;
        return entry;
    }

    private static List<Long> ids(List<EntryRecord> entries) {
        List<Long> ids = new ArrayList<>();
        for (EntryRecord entry : entries) {
            ids.add(entry.id);
        }
        return ids;
    }

    @Test
    public void firstPageUsesTimestampDescendingThenIdAscending() {
        EntryRecord newest = entry(1, 1000);
        EntryRecord tieOlderId = entry(2, 2000);
        EntryRecord tieNewerId = entry(4, 2000);
        EntryRecord middle = entry(3, 1500);
        EntryRecord oldest = entry(5, 500);
        List<EntryRecord> input = new ArrayList<>(Arrays.asList(
                newest, tieNewerId, oldest, middle, tieOlderId));
        List<EntryRecord> originalOrder = new ArrayList<>(input);

        List<EntryRecord> firstPage = DiaryRepository.selectEntriesPage(
                input, null, null, 2);

        assertThat(ids(firstPage)).containsExactly(2L, 4L);
        assertThat(ids(input)).isEqualTo(ids(originalOrder));
    }

    @Test
    public void sequentialPagesWalkAllEntriesWithoutDuplicatesOrGaps() {
        List<EntryRecord> entries = Arrays.asList(
                entry(1, 1000), entry(2, 2000), entry(4, 2000),
                entry(3, 1500), entry(5, 500), entry(6, 1500));

        List<Long> visited = new ArrayList<>();
        Long cursorTimestamp = null;
        Long cursorId = null;
        while (true) {
            List<EntryRecord> page = DiaryRepository.selectEntriesPage(
                    entries, cursorTimestamp, cursorId, 2);
            if (page.isEmpty()) {
                break;
            }
            for (EntryRecord entry : page) {
                visited.add(entry.id);
            }
            EntryRecord last = page.get(page.size() - 1);
            cursorTimestamp = last.timestamp;
            cursorId = last.id;
        }

        assertThat(visited).containsExactly(2L, 4L, 3L, 6L, 1L, 5L);
    }

    @Test
    public void equalTimestampsAreSplitByAscendingIdCursor() {
        List<EntryRecord> entries = Arrays.asList(
                entry(5, 1000), entry(2, 1000), entry(4, 1000),
                entry(1, 1000), entry(3, 1000));

        List<EntryRecord> first = DiaryRepository.selectEntriesPage(
                entries, null, null, 2);
        assertThat(ids(first)).containsExactly(1L, 2L);

        List<EntryRecord> second = DiaryRepository.selectEntriesPage(
                entries, first.get(1).timestamp, first.get(1).id, 2);
        assertThat(ids(second)).containsExactly(3L, 4L);

        List<EntryRecord> third = DiaryRepository.selectEntriesPage(
                entries, second.get(1).timestamp, second.get(1).id, 2);
        assertThat(ids(third)).containsExactly(5L);

        assertThat(DiaryRepository.selectEntriesPage(
                entries, third.get(0).timestamp, third.get(0).id, 2)).isEmpty();
    }

    @Test
    public void cursorExcludesSameTimestampIdAndNewerEntriesOnly() {
        List<EntryRecord> entries = Arrays.asList(
                entry(5, 1000), entry(1, 1000), entry(3, 1000),
                entry(2, 1000), entry(4, 1000));

        assertThat(ids(DiaryRepository.selectEntriesPage(
                entries, 1000L, 3L, 10))).containsExactly(4L, 5L);
        assertThat(ids(DiaryRepository.selectEntriesPage(
                entries, 2000L, 10L, 10))).containsExactly(1L, 2L, 3L, 4L, 5L);
        assertThat(DiaryRepository.selectEntriesPage(
                entries, 500L, 0L, 10)).isEmpty();
        assertThat(DiaryRepository.selectEntriesPage(
                entries, 1000L, 5L, 10)).isEmpty();

        assertThat(DiaryRepository.isEntryAfterCursor(entry(4, 1000), 1000L, 3L))
                .isTrue();
        assertThat(DiaryRepository.isEntryAfterCursor(entry(3, 1000), 1000L, 3L))
                .isFalse();
        assertThat(DiaryRepository.isEntryAfterCursor(entry(2, 1000), 1000L, 3L))
                .isFalse();
        assertThat(DiaryRepository.isEntryAfterCursor(entry(9, 999), 1000L, 3L))
                .isTrue();
        assertThat(DiaryRepository.isEntryAfterCursor(entry(9, 1001), 1000L, 3L))
                .isFalse();
    }

    @Test
    public void lookaheadLimitDetectsMorePagesAndNextPageStartsAfterLastShown() {
        List<EntryRecord> entries = new ArrayList<>();
        for (long id = 1; id <= 51; id++) {
            entries.add(entry(id, 10000 - id));
        }

        List<EntryRecord> firstFetch = DiaryRepository.selectEntriesPage(
                entries, null, null, 51);
        assertThat(firstFetch).hasSize(51);
        assertThat(firstFetch.size()).isGreaterThan(50);
        List<EntryRecord> firstPage = firstFetch.subList(0, 50);
        EntryRecord cursor = firstPage.get(firstPage.size() - 1);
        assertThat(cursor.id).isEqualTo(50L);

        List<EntryRecord> nextFetch = DiaryRepository.selectEntriesPage(
                entries, cursor.timestamp, cursor.id, 51);
        assertThat(nextFetch).extracting(e -> e.id).containsExactly(51L);
    }

    @Test
    public void pageHandlesRemainingItemsEmptyAndNullInput() {
        List<EntryRecord> entries = Arrays.asList(
                entry(1, 3000), entry(2, 2000), entry(3, 1000));

        assertThat(ids(DiaryRepository.selectEntriesPage(entries, null, null, 10)))
                .containsExactly(1L, 2L, 3L);
        assertThat(DiaryRepository.selectEntriesPage(
                new ArrayList<>(), null, null, 10)).isEmpty();
        assertThat(DiaryRepository.selectEntriesPage(null, null, null, 10)).isEmpty();
    }

    @Test
    public void invalidLimitAndIncompleteCursorAreRejected() {
        List<EntryRecord> entries = Arrays.asList(entry(1, 1000));

        assertThatIllegalArgumentException().isThrownBy(
                () -> DiaryRepository.selectEntriesPage(entries, null, null, 0));
        assertThatIllegalArgumentException().isThrownBy(
                () -> DiaryRepository.selectEntriesPage(entries, null, null, -1));
        assertThatIllegalArgumentException().isThrownBy(
                () -> DiaryRepository.selectEntriesPage(entries, null, 1L, 10));
        assertThatIllegalArgumentException().isThrownBy(
                () -> DiaryRepository.selectEntriesPage(entries, 1000L, null, 10));
        assertThatIllegalArgumentException().isThrownBy(
                () -> DiaryRepository.validatePageRequest(null, 1L, 10));
        assertThatIllegalArgumentException().isThrownBy(
                () -> DiaryRepository.validatePageRequest(1000L, null, 10));
        assertThatIllegalArgumentException().isThrownBy(
                () -> DiaryRepository.validatePageRequest(null, null, 0));
    }

    @Test
    public void beforeCursorOverloadRejectsMissingTimestampAndKeepsFirstPageWithoutCursor() {
        assertThatIllegalArgumentException().isThrownBy(
                () -> DiaryRepository.validateBeforePageRequest(null, 1L, 10));
        assertThatIllegalArgumentException().isThrownBy(
                () -> DiaryRepository.validateBeforePageRequest(1000L, 1L, 0));
        DiaryRepository.validateBeforePageRequest(1000L, 1L, 10);

        DiaryRepository.validatePageRequest(null, null, 10);
        assertThat(ids(DiaryRepository.selectEntriesPage(
                Arrays.asList(entry(1, 1000), entry(2, 2000)), null, null, 10)))
                .containsExactly(2L, 1L);
    }

    @Test
    public void newestLastOrderUsesTimestampAscendingThenIdDescending() {
        List<EntryRecord> entries = Arrays.asList(
                entry(1, 1000), entry(2, 2000), entry(4, 2000),
                entry(3, 1500), entry(5, 500), entry(6, 1500));

        List<EntryRecord> first = DiaryRepository.selectEntriesPage(
                entries, null, null, 2, false);
        assertThat(ids(first)).containsExactly(5L, 1L);

        List<Long> visited = new ArrayList<>();
        Long cursorTimestamp = null;
        Long cursorId = null;
        while (true) {
            List<EntryRecord> page = DiaryRepository.selectEntriesPage(
                    entries, cursorTimestamp, cursorId, 2, false);
            if (page.isEmpty()) {
                break;
            }
            for (EntryRecord entry : page) {
                visited.add(entry.id);
            }
            EntryRecord last = page.get(page.size() - 1);
            cursorTimestamp = last.timestamp;
            cursorId = last.id;
        }

        assertThat(visited).containsExactly(5L, 1L, 6L, 3L, 4L, 2L);
        assertThat(DiaryRepository.isEntryAfterCursor(entry(4, 2000), 2000L, 6L, false))
                .isTrue();
        assertThat(DiaryRepository.isEntryAfterCursor(entry(6, 2000), 2000L, 6L, false))
                .isFalse();
        assertThat(DiaryRepository.isEntryAfterCursor(entry(9, 1500), 2000L, 6L, false))
                .isFalse();
        assertThat(DiaryRepository.isEntryAfterCursor(entry(9, 2500), 2000L, 6L, false))
                .isTrue();
    }

    @Test
    public void newestLastFirstPageOrdersEqualTimestampsByDescendingId() {
        List<EntryRecord> entries = Arrays.asList(
                entry(1, 1000), entry(5, 1000), entry(2, 2000),
                entry(4, 1000), entry(3, 1500));

        List<EntryRecord> first = DiaryRepository.selectEntriesPage(
                entries, null, null, 2, false);
        assertThat(ids(first)).containsExactly(5L, 4L);

        List<Long> visited = new ArrayList<>();
        Long cursorTimestamp = null;
        Long cursorId = null;
        while (true) {
            List<EntryRecord> page = DiaryRepository.selectEntriesPage(
                    entries, cursorTimestamp, cursorId, 2, false);
            if (page.isEmpty()) {
                break;
            }
            for (EntryRecord entry : page) {
                visited.add(entry.id);
            }
            EntryRecord last = page.get(page.size() - 1);
            cursorTimestamp = last.timestamp;
            cursorId = last.id;
        }

        assertThat(visited).containsExactly(5L, 4L, 1L, 3L, 2L);
    }

    @Test
    public void newestLastCursorExcludesSameTimestampHigherIdAndEarlierEntries() {
        List<EntryRecord> entries = Arrays.asList(
                entry(5, 1000), entry(1, 1000), entry(3, 1000),
                entry(2, 1000), entry(4, 1000));

        assertThat(ids(DiaryRepository.selectEntriesPage(
                entries, 1000L, 3L, 10, false))).containsExactly(2L, 1L);
        assertThat(ids(DiaryRepository.selectEntriesPage(
                entries, 500L, 10L, 10, false)))
                .containsExactly(5L, 4L, 3L, 2L, 1L);
        assertThat(DiaryRepository.selectEntriesPage(
                entries, 1000L, 1L, 10, false)).isEmpty();
        assertThat(DiaryRepository.selectEntriesPage(
                entries, 2000L, 10L, 10, false)).isEmpty();
    }

    @Test
    public void newestLastLookaheadAppendsFollowingPageAtTheEnd() {
        List<EntryRecord> entries = new ArrayList<>();
        for (long id = 1; id <= 51; id++) {
            entries.add(entry(id, 10000 - id));
        }

        List<EntryRecord> firstFetch = DiaryRepository.selectEntriesPage(
                entries, null, null, 51, false);
        assertThat(firstFetch).hasSize(51);
        List<EntryRecord> firstPage = firstFetch.subList(0, 50);
        EntryRecord cursor = firstPage.get(firstPage.size() - 1);
        assertThat(firstPage.get(0).id).isEqualTo(51L);
        assertThat(cursor.id).isEqualTo(2L);

        List<EntryRecord> nextFetch = DiaryRepository.selectEntriesPage(
                entries, cursor.timestamp, cursor.id, 51, false);
        assertThat(nextFetch).extracting(e -> e.id).containsExactly(1L);
    }

    @Test
    public void schemaV1DefinesTablesAndDescendingIndex() throws IOException {
        File schemaDir = projectDir("app/src/main/assets/db/v1");
        File[] schemaFiles = schemaDir.listFiles((dir, name) -> name.endsWith(".sql"));
        assertThat(schemaFiles).isNotNull();
        Arrays.sort(schemaFiles, (a, b) -> a.getName().compareTo(b.getName()));
        StringBuilder schemaText = new StringBuilder();
        for (File schemaFile : schemaFiles) {
            schemaText.append(new String(Files.readAllBytes(schemaFile.toPath()),
                    StandardCharsets.UTF_8)).append('\n');
        }
        String sql = schemaText.toString();

        assertThat(sql)
                .contains("CREATE TABLE IF NOT EXISTS entries")
                .contains("CREATE TABLE IF NOT EXISTS app_settings")
                .contains("CREATE INDEX IF NOT EXISTS idx_entries_timestamp_desc_id")
                .contains("ON entries(timestamp DESC, id ASC)");
        assertThat(SchemaScript.split(sql)).hasSize(4);
    }

    @Test
    public void schemaScriptSplitIgnoresCommentsAndKeepsSemicolonsInStrings() {
        String sql = "-- comment;\nCREATE TABLE t (v TEXT);\n"
                + "/* block; */ INSERT INTO t VALUES ('a;b');\n";

        assertThat(SchemaScript.split(sql))
                .containsExactly("CREATE TABLE t (v TEXT)",
                        "INSERT INTO t VALUES ('a;b')");
    }

    private static File projectFile(String relative) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 8 && dir != null; i++) {
            File direct = new File(dir, relative);
            if (direct.isFile()) {
                return direct;
            }
            File fromRoot = new File(dir, "app/" + relative);
            if (fromRoot.isFile()) {
                return fromRoot;
            }
            dir = dir.getParentFile();
        }
        throw new AssertionError("Project file not found: " + relative);
    }

    private static File projectDir(String relative) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 8 && dir != null; i++) {
            File direct = new File(dir, relative);
            if (direct.isDirectory()) {
                return direct;
            }
            File fromRoot = new File(dir, "app/" + relative);
            if (fromRoot.isDirectory()) {
                return fromRoot;
            }
            dir = dir.getParentFile();
        }
        throw new AssertionError("Project directory not found: " + relative);
    }
}
