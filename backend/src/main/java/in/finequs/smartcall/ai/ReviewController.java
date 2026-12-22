package in.finequs.smartcall.ai;

import com.fasterxml.jackson.databind.*;
import in.finequs.smartcall.leads.Interest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.*;

@RestController
class ReviewController {
    private static final Pattern CLOCK_TIME = Pattern.compile(
        "(?i)(?<![\\d:+.-])([01]?\\d|2[0-3])(?::([0-5]\\d))?\\s*([ap]\\.?m\\.?)?(?![a-z\\d])");
    private final Clock clock;
    private final ObjectMapper mapper;
    private final GeminiClient client;

    ReviewController(Clock clock, ObjectMapper mapper, GeminiClient client) {
        this.clock = clock;
        this.mapper = mapper;
        this.client = client;
    }

    @GetMapping("/api/ai/mode")
    String mode() { return client.mode(); }

    record Notes(@NotBlank @Size(max=4000) String rawNotes) {}
    record Draft(String summary, Interest interest, String nextAction, OffsetDateTime followUpAt) {}

    private ResponseEntity<?> error(int status,String code) {
        return ResponseEntity.status(status).body(Map.of("error",code));
    }

    @PostMapping("/api/ai/suggest")
    ResponseEntity<?> review(@Valid @RequestBody Notes notes) {
        Instant now = clock.instant();
        if ("manual".equals(mode())) return error(503,"AI_UNAVAILABLE");
        try {
            String json = client.generate(notes.rawNotes(),now);
            Draft draft = parse(json,now);
            if (draft.followUpAt() != null && !mentionsTime(notes.rawNotes(),draft.followUpAt().toLocalTime())) {
                draft = new Draft(draft.summary(),draft.interest(),draft.nextAction(),null);
            }
            return ResponseEntity.ok(draft);
        } catch (ResourceAccessException ex) {
            return error(504,"AI_TIMEOUT");
        } catch (HttpClientErrorException ex) {
            return ex.getStatusCode().value()==429 ? error(429,"AI_QUOTA") : error(503,"AI_UNAVAILABLE");
        } catch (RestClientException ex) {
            return error(503,"AI_UNAVAILABLE");
        } catch (Exception ex) {
            return error(502,"AI_INVALID_OUTPUT");
        }
    }

    // Only accept a clock time supported by the notes. A daypart or a bare number is insufficient.
    static boolean mentionsTime(String notes, LocalTime suggested) {
        if (suggested.getSecond()!=0 || suggested.getNano()!=0) return false;
        if (suggested.equals(LocalTime.NOON) && notes.matches("(?is).*\\bnoon\\b.*")) return true;
        if (suggested.equals(LocalTime.MIDNIGHT) && notes.matches("(?is).*\\bmidnight\\b.*")) return true;
        var match = CLOCK_TIME.matcher(notes);
        while (match.find()) {
            String minutes = match.group(2);
            String period = match.group(3);
            if (minutes==null && period==null) continue;
            int hour = Integer.parseInt(match.group(1));
            if (period!=null) {
                if (hour<1 || hour>12) continue;
                hour = hour % 12 + (Character.toLowerCase(period.charAt(0))=='p' ? 12 : 0);
            }
            if (suggested.equals(LocalTime.of(hour,minutes==null ? 0 : Integer.parseInt(minutes)))) return true;
        }
        return false;
    }

    private String field(JsonNode node,String key,int max) {
        JsonNode value = node.required(key);
        if (value.isNull()) return null;
        if (!value.isTextual() || value.asText().length()>max || value.asText().isBlank()
                || value.asText().matches("(?s).*\\R.*")) throw new IllegalArgumentException();
        return value.asText();
    }

    Draft parse(String json,Instant now) throws java.io.IOException {
        if (json.length()>4096) throw new IllegalArgumentException();
        JsonNode data = mapper.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .with(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY).readTree(json);
        if (data==null || !data.isObject() || data.size()!=4) throw new IllegalArgumentException();
        String interest = field(data,"interest",4);
        String time = field(data,"followUpAt",40);
        OffsetDateTime due = time==null ? null : OffsetDateTime.parse(time);
        if (due!=null && (!due.getOffset().equals(ZoneOffset.of("+05:30")) || !due.toInstant().isAfter(now)))
            throw new IllegalArgumentException();
        return new Draft(field(data,"summary",200),interest==null ? null : Interest.valueOf(interest),
            field(data,"nextAction",240),due);
    }
}
