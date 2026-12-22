package in.finequs.smartcall.ai;

import java.time.Instant;

interface GeminiClient {
    String mode();
    String generate(String notes, Instant now);
}
