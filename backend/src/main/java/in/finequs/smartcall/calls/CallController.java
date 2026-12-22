package in.finequs.smartcall.calls;

import in.finequs.smartcall.leads.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/leads/{id}/calls")
public class CallController {
    private final CallService service;
    CallController(CallService service) { this.service = service; }

    record Input(@NotNull UUID requestId, @NotNull Long version, @NotNull Status outcome,
                 @NotNull @Size(max=4000) String rawNotes, @Size(max=200) String summary,
                 Interest interest, @Size(max=240) String nextAction, Instant followUpAt, boolean optedOut) {}

    public record History(long id, Status outcome, String rawNotes, String summary, Interest interest,
                   String nextAction, Instant followUpAt, boolean optedOut, Instant calledAt) {
        History(CallLog c) {
            this(c.id,c.outcome,c.rawNotes,c.summary,c.interest,c.nextAction,c.followUpAt,c.optedOut,c.calledAt);
        }
    }

    @GetMapping List<History> history(@PathVariable long id) { return service.history(id); }

    record Saved(long callId, QueueController.Row lead) {}

    @ExceptionHandler(org.springframework.web.bind.MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String,String> invalid(org.springframework.web.bind.MethodArgumentNotValidException ex) {
        return Map.of("field",ex.getBindingResult().getFieldError().getField(),"error","Invalid value");
    }

    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String,String> unreadable() { return Map.of("error","Invalid call data"); }

    @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class)
    org.springframework.http.ResponseEntity<Map<String,String>> rejected(org.springframework.web.server.ResponseStatusException ex) {
        return org.springframework.http.ResponseEntity.status(ex.getStatusCode()).body(
            Map.of("field",Objects.toString(ex.getReason(),"call"),"error","Call request rejected"));
    }

    @PostMapping Saved save(@PathVariable long id, @Valid @RequestBody Input input) {
        return service.save(id,input);
    }

    @ExceptionHandler({ObjectOptimisticLockingFailureException.class,DataIntegrityViolationException.class})
    @ResponseStatus(HttpStatus.CONFLICT)
    void conflict() {}
}
