package in.finequs.smartcall.leads;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.assertj.core.api.Assertions.assertThat;

class RankTest {
    private final java.time.Clock clock = java.time.Clock.fixed(
        java.time.OffsetDateTime.parse("2026-12-21T10:00:00+05:30").toInstant(),java.time.ZoneId.of("Asia/Kolkata"));

    Lead lead(long id, Integer minutes) {
        var l = new Lead();
        l.id = id;
        l.interest = Interest.HOT;
        l.followUpAt = minutes == null ? null : clock.instant().plusSeconds(minutes * 60L);
        return l;
    }

    @Test void orderingAndRollover() {
        var future = lead(5,1);
        var excluded = lead(6,-120);
        excluded.optedOut = true;
        var queue = QueueController.sort(java.util.List.of(excluded,future,lead(4,null),lead(3,0),lead(2,-30),
            lead(1,-60)),clock.instant());
        assertThat(queue.leads()).extracting(QueueController.Row::id).containsExactly(1L,2L,3L,4L,5L,6L);
        assertThat(queue.leads().getFirst().reason()).isEqualTo("Overdue by 60 min");
        assertThat(QueueController.sort(java.util.List.of(future,excluded),clock.instant()).recommendedId()).isNull();
        assertThat(QueueController.rank(future,clock.instant().plusSeconds(60)).score()).isEqualTo(90);
    }

    @Test void ties() {
        var older = lead(4,null);
        older.lastContactAt = clock.instant().minusSeconds(3600);
        var recent = lead(1,null);
        recent.lastContactAt = clock.instant();
        var queue = QueueController.sort(java.util.List.of(recent,older,lead(3,null),lead(2,null)),clock.instant());
        assertThat(queue.leads()).extracting(QueueController.Row::id).containsExactly(2L,3L,4L,1L);
    }

    @Test void minuteAndPrecedence() {
        var now = Instant.parse("2026-12-21T04:30:15Z");
        Lead l = new Lead();
        l.status = Status.NO_ANSWER;
        l.interest = Interest.HOT;
        assertThat(QueueController.rank(l,now).score()).isEqualTo(20);
        l.followUpAt = now.plusSeconds(30);
        assertThat(QueueController.rank(l,now).score()).isEqualTo(90);
        l.followUpAt = now.plusSeconds(60);
        assertThat(QueueController.rank(l,now).bucket()).isEqualTo("SCHEDULED");
        l.followUpAt = now.minusSeconds(60);
        assertThat(QueueController.rank(l,now).score()).isEqualTo(100);
        l.optedOut = true;
        assertThat(QueueController.rank(l,now).bucket()).isEqualTo("EXCLUDED");
    }
}
