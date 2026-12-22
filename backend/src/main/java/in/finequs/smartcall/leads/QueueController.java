package in.finequs.smartcall.leads;

import in.finequs.smartcall.calls.CallService;
import in.finequs.smartcall.calls.CallController.History;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
public class QueueController {
    private final Clock clock;
    private final Leads leads;

    private final CallService calls;

    QueueController(Clock clock, Leads leads, CallService calls) {
        this.calls = calls;
        this.clock = clock;
        this.leads = leads;
    }

    public record Row(long id, String name, String maskedPhone, java.math.BigDecimal amountInr, String source,
               Status status, Interest interest, Instant followUpAt, Instant lastContactAt, long version,
               String bucket, Integer score, String reason) {}

    private static Instant minute(Instant t) {
        return t == null ? null : t.truncatedTo(ChronoUnit.MINUTES);
    }

    record Rank(String bucket, Integer score, String reason) {}

    static Rank rank(Lead l, Instant now) {
        if (l.excluded()) return new Rank("EXCLUDED", null, l.optedOut ? "Opted out" : "Not interested");
        if (l.followUpAt != null) {
            long late = ChronoUnit.MINUTES.between(minute(l.followUpAt), minute(now));
            if (late < 0) return new Rank("SCHEDULED", null, "Future callback");
            if (late == 0) return new Rank("READY", 90, "Callback due now");
            return new Rank("READY", 100, "Overdue by " + late + " min");
        }
        if (l.status == Status.NO_ANSWER) return new Rank("READY", 20, "No answer");
        return switch (l.interest) {
            case HOT -> new Rank("READY", 80, "Hot interest");
            case WARM -> new Rank("READY", 60, "Warm interest");
            case COLD -> new Rank("READY", 30, "Cold interest");
            case null -> new Rank("READY", 40, l.status == Status.NEW ? "New lead" : "Unclassified");
        };
    }

    @GetMapping("/api/leads")
    Queue queue() {
        Instant now = clock.instant();
        return sort(leads.findAll(),now);
    }

    record Queue(Instant serverNow, Long recommendedId, List<Row> leads) {}
    record Detail(Row lead,List<History> history) {}

    @GetMapping("/api/leads/{id}")
    Detail detail(@PathVariable long id) {
        Lead lead = leads.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return new Detail(row(lead,clock.instant()),calls.history(id));
    }

    public static Row row(Lead l, Instant now) {
        Rank r = rank(l,now);
        return new Row(l.id,l.name,l.maskedPhone,l.amountInr,l.source,l.status,l.interest,
            l.followUpAt,l.lastContactAt,l.version,r.bucket,r.score,r.reason);
    }

    static Queue sort(List<Lead> leads,Instant now) {
        var rows = leads.stream().map(l -> row(l,now))
            .sorted(Comparator.comparingInt((Row r) -> switch(r.bucket) {
                case "READY" -> 0;
                case "SCHEDULED" -> 1;
                default -> 2;
            }).thenComparing(Row::score,Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(r -> minute(r.followUpAt), Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(r -> minute(r.lastContactAt), Comparator.nullsFirst(Comparator.naturalOrder()))
            .thenComparingLong(Row::id)).toList();
        Long first = rows.isEmpty() || rows.getFirst().score == null ? null : rows.getFirst().id;
        return new Queue(now,first,rows);
    }
}
