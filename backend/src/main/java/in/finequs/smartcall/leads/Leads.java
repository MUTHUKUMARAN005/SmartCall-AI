package in.finequs.smartcall.leads;

import org.springframework.data.jpa.repository.JpaRepository;

public interface Leads extends JpaRepository<Lead, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    java.util.Optional<Lead> findLockedById(long id);
}
