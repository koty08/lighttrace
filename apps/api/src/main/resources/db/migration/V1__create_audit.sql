-- 측정 1건. id는 audit.request/audit.result의 jobId(ULID)와 같다.
create table audit (
    id                   varchar(26)      primary key,
    url                  varchar(2048)    not null,
    status               varchar(16)      not null,
    requested_at         timestamptz      not null,
    measured_at          timestamptz,
    -- 카테고리 점수(0~1). 측정하지 않았거나 Lighthouse가 점수를 내지 못하면 null
    performance_score    double precision,
    accessibility_score  double precision,
    best_practices_score double precision,
    seo_score            double precision,
    error_code           varchar(64),
    error_message        text,
    constraint audit_status_check check (status in ('PENDING', 'COMPLETED', 'FAILED'))
);

-- 측정 결과의 LHR 일부(요청한 카테고리의 audit). 목록·추이 조회 때 큰 jsonb를 같이 읽지 않도록 분리한다.
create table audit_lhr (
    audit_id varchar(26) primary key references audit (id),
    lhr      jsonb       not null
);
