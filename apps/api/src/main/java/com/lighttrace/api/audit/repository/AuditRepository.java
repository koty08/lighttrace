package com.lighttrace.api.audit.repository;

import com.lighttrace.api.audit.domain.Audit;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface AuditRepository extends JpaRepository<Audit, String> {

	/** 결과 반영용. 같은 jobId의 결과가 동시에 두 번 와도 하나씩 처리되도록 행을 잠근다 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select a from Audit a where a.id = :id")
	Optional<Audit> findByIdForUpdate(String id);

	/** 사용자의 측정 기록. 기록에서 뺀 측정은 빠진다 */
	@Query("select a from Audit a where a.userId = :userId and a.historyRemovedAt is null order by a.requestedAt desc, a.id desc")
	List<Audit> findHistory(long userId, Limit limit);

	/**
	 * 사용자의 기록에서 뺀다. 이미 뺐으면 처음 뺀 시각을 둔다. 엔티티를 읽어 저장하면 모든 컬럼을 쓰므로, 그 사이 도착한 측정 결과를
	 * PENDING으로 되돌릴 수 있다. 그래서 이 컬럼만 바꾼다
	 *
	 * @return 바꾼 행 수. 없는 측정이거나 그 사용자의 측정이 아니면 0
	 */
	@Modifying
	@Query("update Audit a set a.historyRemovedAt = coalesce(a.historyRemovedAt, :removedAt) where a.id = :id and a.userId = :userId")
	int removeFromHistory(String id, long userId, Instant removedAt);

}
