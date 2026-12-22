package in.finequs.smartcall.calls;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

interface Calls extends JpaRepository<CallLog,Long> {
    List<CallLog> findByLeadIdOrderByCalledAtDescIdDesc(long leadId);
    Optional<CallLog> findByRequestId(UUID requestId);
}
