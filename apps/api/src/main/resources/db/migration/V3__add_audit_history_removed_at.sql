-- 사용자가 자기 측정 기록에서 뺀 시각. 빼도 측정은 남고 리포트 링크는 계속 열린다. null이면 기록에 보인다.
-- 기록 조회는 V2의 audit_user_id_requested_at_idx(user_id, requested_at desc)를 쓴다.
alter table audit add column history_removed_at timestamptz;
