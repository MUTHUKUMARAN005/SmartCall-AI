package in.finequs.smartcall.calls;

import in.finequs.smartcall.leads.*;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
class CallLog {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    long leadId;
    UUID requestId;
    String requestHash;
    @Enumerated(EnumType.STRING) Status outcome;
    @Column(columnDefinition="text") String rawNotes;
    String summary;
    @Enumerated(EnumType.STRING) Interest interest;
    String nextAction;
    Instant followUpAt;
    boolean optedOut;
    Instant calledAt;
}
