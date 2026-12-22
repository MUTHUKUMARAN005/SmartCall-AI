package in.finequs.smartcall.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class ReviewTest {
    private final GeminiClient stub = org.mockito.Mockito.mock(GeminiClient.class);
    private final ReviewController controller = new ReviewController(Clock.fixed(
        Instant.parse("2026-12-21T04:30:00Z"),ZoneId.of("Asia/Kolkata")),new ObjectMapper(),stub);
    private final Instant now = Instant.parse("2026-12-21T04:30:00Z");
    private final String valid = """
        {"summary":"Callback requested","interest":null,"nextAction":"Call","followUpAt":"2026-12-22T11:00:00+05:30"}
        """;

    @Test void parseValid() throws Exception {
        var draft = controller.parse(valid,now);
        assertThat(draft.interest()).isNull();
        assertThat(draft.followUpAt().atZoneSameInstant(ZoneId.of("Asia/Kolkata")).getHour()).isEqualTo(11);
    }

    @Test void syntheticContract() {
        var request = GeminiApi.request("call tomorrow at 11 AM",now);
        assertThat(request.get("systemInstruction").toString()).contains("2026-12-21T10:00");
        assertThat(request.get("contents").toString()).contains("<notes>","call tomorrow at 11 AM");
        org.mockito.Mockito.when(stub.generate("call tomorrow at 11 AM",now)).thenReturn(valid);
        var result = (ReviewController.Draft)controller.review(new ReviewController.Notes("call tomorrow at 11 AM")).getBody();
        assertThat(result.followUpAt()).isEqualTo(OffsetDateTime.parse("2026-12-22T11:00:00+05:30"));
        assertThat(result.interest()).isNull();
        for(String text : new String[]{"tomorrow morning","no answer"}) {
            org.mockito.Mockito.when(stub.generate(text,now)).thenReturn(valid.replace("\"2026-12-22T11:00:00+05:30\"","null"));
            var draft = (ReviewController.Draft)controller.review(new ReviewController.Notes(text)).getBody();
            assertThat(draft.followUpAt()).isNull();
            assertThat(draft.interest()).isNull();
        }
    }

    @Test void failures() {
        org.mockito.Mockito.when(stub.generate("test",now)).thenReturn("not json")
            .thenThrow(new org.springframework.web.client.ResourceAccessException("timeout"))
            .thenThrow(new org.springframework.web.client.HttpClientErrorException(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS));
        for(int code : new int[]{502,504,429})
            assertThat(controller.review(new ReviewController.Notes("test")).getStatusCode().value()).isEqualTo(code);
    }

    @Test void discardInventedTimeWithoutLosingOtherFields() {
        for (String note : new String[]{"Call tomorrow morning.", "Loan of 11 lakh", "Call tomorrow at 11 PM"}) {
            org.mockito.Mockito.when(stub.generate(note,now)).thenReturn(valid);
            var result = (ReviewController.Draft)controller.review(new ReviewController.Notes(note)).getBody();
            assertThat(result.followUpAt()).isNull();
            assertThat(result.summary()).isEqualTo("Callback requested");
            assertThat(result.nextAction()).isEqualTo("Call");
        }
    }

    @Test void acceptMatchingClockTimes() {
        assertThat(ReviewController.mentionsTime("Tomorrow 11 AM IST",LocalTime.of(11,0))).isTrue();
        assertThat(ReviewController.mentionsTime("Tomorrow 3:45 p.m.",LocalTime.of(15,45))).isTrue();
        assertThat(ReviewController.mentionsTime("Tomorrow 15:45",LocalTime.of(15,45))).isTrue();
        assertThat(ReviewController.mentionsTime("Tomorrow at noon",LocalTime.NOON)).isTrue();
        assertThat(ReviewController.mentionsTime("Tomorrow 12am",LocalTime.MIDNIGHT)).isTrue();
        assertThat(ReviewController.mentionsTime("Tomorrow 12 PM",LocalTime.MIDNIGHT)).isFalse();
    }

    @Test void rejectBadOutput() {
        for (String bad : new String[]{valid.replace("null","5"),valid.replace("null","\"HIGH\""),
            valid.replace("2026","2020"),valid.replace("Call","x".repeat(301)),valid+"{}",
            valid.replace("}",",\"optedOut\":true}")})
            assertThatThrownBy(() -> controller.parse(bad,now)).isInstanceOf(Exception.class);
    }
}
