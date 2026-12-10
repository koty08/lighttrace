package com.lighttrace.api.audit.repository;

import com.lighttrace.api.audit.domain.Audit;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface AuditRepository extends JpaRepository<Audit, String> {

	/** 결과 반영용. 같은 jobId의 결과가 동시에 두 번 와도 하나씩 처리되도록 행을 잠근다 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select a from Audit a where a.id = :id")
	Optional<Audit> findByIdForUpdate(String id);

}
