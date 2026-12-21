package com.lighttrace.api.audit.repository;

import com.lighttrace.api.audit.domain.AuditLhr;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AuditLhrRepository extends JpaRepository<AuditLhr, String> {

	/**
	 * LHR 전체를 애플리케이션으로 옮기지 않고 audit 하나를 꺼낸다. 측정 결과나 그 audit이 없으면 비어 있다.
	 * <p>
	 * 결과는 {@code {"audit": {...}, "metricContext": ...}}이다. 그 audit이 성능 지표면 metricContext에 원인 audit을 고르는 데
	 * 필요한 성능 auditRefs와, 모든 audit의 요약(details·description을 뺀 것)을 담는다. 지표가 아니면 null이다.
	 * accessibility는 그 audit이 접근성 카테고리에 있는지다(KWCAG 매핑을 적용할지).
	 * <p>
	 * jsonb의 {@code ?} 연산자는 JDBC 파라미터 자리로 읽히므로 쓰지 않는다.
	 */
	@Query(value = """
			select cast(jsonb_build_object(
			  'audit', lhr -> 'audits' -> :lighthouseAuditId,
			  'accessibility', exists (
			      select 1 from jsonb_array_elements(lhr -> 'categories' -> 'accessibility' -> 'auditRefs') ref
			      where ref ->> 'id' = :lighthouseAuditId),
			  'metricContext', case when exists (
			      select 1 from jsonb_array_elements(lhr -> 'categories' -> 'performance' -> 'auditRefs') ref
			      where ref ->> 'id' = :lighthouseAuditId and ref ->> 'group' = 'metrics')
			    then jsonb_build_object(
			      'auditRefs', lhr -> 'categories' -> 'performance' -> 'auditRefs',
			      'audits', (select jsonb_object_agg(a.key, a.value - 'details' - 'description')
			                 from jsonb_each(lhr -> 'audits') a))
			    end) as text)
			from audit_lhr
			where audit_id = :id and lhr -> 'audits' -> :lighthouseAuditId is not null
			""", nativeQuery = true)
	Optional<String> findLighthouseAudit(String id, String lighthouseAuditId);

}
