package in.finequs.smartcall.calls;

import in.finequs.smartcall.leads.*;
import in.finequs.smartcall.calls.CallController.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service
public class CallService {
    private final Leads leads;
    private final Calls calls;
    private final Clock clock;

    private final com.fasterxml.jackson.databind.ObjectMapper mapper;

    CallService(Leads leads, Calls calls, Clock clock, com.fasterxml.jackson.databind.ObjectMapper mapper) {
        this.mapper = mapper;
        this.leads = leads;
        this.calls = calls;
        this.clock = clock;
    }

    public List<History> history(long id) {
        if (!leads.existsById(id)) throw new ResponseStatusException(NOT_FOUND);
        return calls.findByLeadIdOrderByCalledAtDescIdDesc(id).stream().map(History::new).toList();
    }

    private String fingerprint(Input input) {
        try {
            var bytes = mapper
                .writeValueAsBytes(input);
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (java.io.IOException | java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Request encoding failed");
        }
    }

    @Transactional
    Saved save(long id, Input in) {
        Lead lead = leads.findLockedById(id).orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
        String hash = fingerprint(in);
        Instant now = clock.instant();
        var previous = calls.findByRequestId(in.requestId());
        if (previous.isPresent()) {
            if (previous.get().leadId != id || !hash.equals(previous.get().requestHash)) throw new ResponseStatusException(CONFLICT);
            return new Saved(previous.get().id, QueueController.row(lead,now));
        }
        if (lead.excluded() || lead.version != in.version()) throw new ResponseStatusException(CONFLICT);
        boolean excluded = in.optedOut() || in.outcome() == Status.NOT_INTERESTED;
        Instant due = excluded ? null : in.followUpAt();
        if (in.outcome() == Status.NEW) throw new ResponseStatusException(BAD_REQUEST,"outcome");
        if (in.rawNotes().isBlank() && in.outcome() != Status.NO_ANSWER)
            throw new ResponseStatusException(BAD_REQUEST,"rawNotes");
        if ((!excluded && in.outcome() == Status.CALL_BACK && due == null) ||
            (due != null && !due.isAfter(now)))
            throw new ResponseStatusException(BAD_REQUEST,"followUpAt");

        CallLog log = new CallLog();
        log.leadId = id;
        log.requestId = in.requestId();
        log.requestHash = hash;
        log.rawNotes = in.rawNotes();
        log.summary = in.summary();
        log.nextAction = excluded ? null : in.nextAction();
        log.interest = excluded ? null : in.interest();
        log.optedOut = lead.optedOut = in.optedOut();
        log.outcome = lead.status = in.outcome();
        log.followUpAt = lead.followUpAt = due;
        log.calledAt = lead.lastContactAt = now;
        if (excluded || in.interest() != null) lead.interest = log.interest;
        calls.saveAndFlush(log);
        return new Saved(log.id, QueueController.row(lead,now));
    }
}
