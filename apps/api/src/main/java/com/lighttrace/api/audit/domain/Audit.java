package com.lighttrace.api.audit.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Persistable;

/** 측정 1건. id는 큐 메시지의 jobId(ULID)와 같다. */
@Entity
@Table(name = "audit")
public class Audit implements Persistable<String> {

	public static final String PERFORMANCE = "performance";
	public static final String ACCESSIBILITY = "accessibility";
	public static final String BEST_PRACTICES = "best-practices";
	public static final String SEO = "seo";

	@Id
	@Column(length = 26)
	private String id;

	@Column(nullable = false, length = 2048)
	private String url;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private AuditStatus status;

	@Column(nullable = false)
	private Instant requestedAt;

	private Instant measuredAt;

	private Double performanceScore;

	private Double accessibilityScore;

	private Double bestPracticesScore;

	private Double seoScore;

	@Column(length = 64)
	private String errorCode;

	private String errorMessage;

	/** 측정을 요청한 사용자(app_user.id). 측정 요청이 로그인 필수가 되기 전의 측정과 탈퇴한 사용자의 측정은 null */
	private Long userId;

	/**
	 * 사용자가 자기 기록에서 뺀 시각. 기록에 보이면 null. 엔티티로 바꾸지 않고
	 * {@code AuditRepository.removeFromHistory}로만 바꾼다
	 */
	@Column(insertable = false, updatable = false)
	private Instant historyRemovedAt;

	/** id를 직접 정하므로 Spring Data가 merge 대신 persist하도록 새 엔티티 여부를 따로 둔다 */
	@Transient
	private boolean isNew = true;

	protected Audit() {
	}

	private Audit(String id, String url, Instant requestedAt, @Nullable Long userId) {
		this.id = Objects.requireNonNull(id);
		this.url = Objects.requireNonNull(url);
		this.requestedAt = Objects.requireNonNull(requestedAt);
		this.userId = userId;
		this.status = AuditStatus.PENDING;
	}

	/** 요청한 사용자가 없는 측정 (사용자와 관계없는 테스트용. 측정 요청은 로그인한 사용자만 한다) */
	public static Audit request(String id, String url, Instant requestedAt) {
		return new Audit(id, url, requestedAt, null);
	}

	public static Audit request(String id, String url, Instant requestedAt, @Nullable Long userId) {
		return new Audit(id, url, requestedAt, userId);
	}

	/** 측정 결과를 반영한다. scores의 키는 Lighthouse 카테고리 id이고, 값이 null이면 점수를 내지 못한 것이다 */
	public void complete(Map<String, Double> scores, Instant measuredAt) {
		requirePending();
		this.performanceScore = scores.get(PERFORMANCE);
		this.accessibilityScore = scores.get(ACCESSIBILITY);
		this.bestPracticesScore = scores.get(BEST_PRACTICES);
		this.seoScore = scores.get(SEO);
		this.measuredAt = Objects.requireNonNull(measuredAt);
		this.status = AuditStatus.COMPLETED;
	}

	public void fail(String errorCode, String errorMessage, Instant measuredAt) {
		requirePending();
		this.errorCode = Objects.requireNonNull(errorCode);
		this.errorMessage = Objects.requireNonNull(errorMessage);
		this.measuredAt = Objects.requireNonNull(measuredAt);
		this.status = AuditStatus.FAILED;
	}

	public boolean isPending() {
		return status == AuditStatus.PENDING;
	}

	private void requirePending() {
		if (!isPending()) {
			throw new IllegalStateException("이미 결과가 반영된 측정입니다: " + id + " (" + status + ")");
		}
	}

	/** 점수가 있는 카테고리만 담는다 */
	public Map<String, Double> scores() {
		Map<String, Double> scores = new LinkedHashMap<>();
		putIfPresent(scores, PERFORMANCE, performanceScore);
		putIfPresent(scores, ACCESSIBILITY, accessibilityScore);
		putIfPresent(scores, BEST_PRACTICES, bestPracticesScore);
		putIfPresent(scores, SEO, seoScore);
		return scores;
	}

	private static void putIfPresent(Map<String, Double> map, String key, Double value) {
		if (value != null) {
			map.put(key, value);
		}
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
		return id;
	}

	public String getUrl() {
		return url;
	}

	public AuditStatus getStatus() {
		return status;
	}

	public Instant getRequestedAt() {
		return requestedAt;
	}

	public Instant getMeasuredAt() {
		return measuredAt;
	}

	public String getErrorCode() {
		return errorCode;
	}

	public String getErrorMessage() {
		return errorMessage;
	}

	public @Nullable Long getUserId() {
		return userId;
	}

}
