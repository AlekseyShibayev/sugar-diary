package ru.sugardiary.app;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

public class ReportBugTest {

    @Test
    public void sendableRequiresNonWhitespaceText() {
        assertThat(ReportBug.isSendable(null)).isFalse();
        assertThat(ReportBug.isSendable("")).isFalse();
        assertThat(ReportBug.isSendable("   \n\t ")).isFalse();
        assertThat(ReportBug.isSendable("При экспорте не создаётся файл")).isTrue();
        assertThat(ReportBug.isSendable(" bug ")).isTrue();
    }

    @Test
    public void recipientIsSupportMailbox() {
        assertThat(ReportBug.RECIPIENT).isEqualTo("support.sugar.diary@gmail.com");
    }
}
