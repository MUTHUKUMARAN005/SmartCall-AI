package in.finequs.smartcall.leads;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
public class Lead {
    @Id public Long id;
    public String name;
    public String maskedPhone;
    @Column(precision=14, scale=2) public BigDecimal amountInr;
    public String source;
    @Enumerated(EnumType.STRING) public Status status;
    @Enumerated(EnumType.STRING) public Interest interest;
    public boolean optedOut;
    public Instant followUpAt;
    public Instant lastContactAt;
    @Version public long version;

    public boolean excluded() { return optedOut || status == Status.NOT_INTERESTED; }
}
