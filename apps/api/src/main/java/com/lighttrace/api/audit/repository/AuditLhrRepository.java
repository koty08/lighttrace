package com.lighttrace.api.audit.repository;

import com.lighttrace.api.audit.domain.AuditLhr;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AuditLhrRepository extends JpaRepository<AuditLhr, String> {

	/** LHR 전체를 읽지 않고 audit 하나만 JSON 문자열로 꺼낸다. 측정 결과나 그 audit이 없으면 비어 있다 */
	@Query(value = "select cast(lhr -> 'audits' -> :lighthouseAuditId as text) from audit_lhr where audit_id = :id",
			nativeQuery = true)
	Optional<String> findLighthouseAudit(String id, String lighthouseAuditId);

}
