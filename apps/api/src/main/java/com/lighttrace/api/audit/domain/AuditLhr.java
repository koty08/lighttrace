package com.lighttrace.api.audit.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.util.Objects;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;

/**
 * 측정 결과의 LHR 일부 (worker가 요청한 카테고리의 audit만 잘라 보낸 것, 형식은 docs/architecture.md 4.7).
 * 크기가 커서 {@link Audit}과 테이블을 나눠, 상세 조회 때만 읽는다.
 */
@Entity
@Table(name = "audit_lhr")
public class AuditLhr implements Persistable<String> {

	@Id
	@Column(name = "audit_id", length = 26)
	private String auditId;

	/** JSON 원문. 내용은 해석하지 않고 그대로 jsonb에 저장한다 */
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false)
	private String lhr;

	@Transient
	private boolean isNew = true;

	protected AuditLhr() {
	}

	public AuditLhr(String auditId, String lhr) {
		this.auditId = Objects.requireNonNull(auditId);
		this.lhr = Objects.requireNonNull(lhr);
	}

	@PostLoad
	@PostPersist
	void markNotNew() {
		this.isNew = false;
	}

	@Override
	public boolean isNew() {
		return isNew;
	}

	@Override
	public String getId() {
		return auditId;
	}

	public String getLhr() {
		return lhr;
	}

}
