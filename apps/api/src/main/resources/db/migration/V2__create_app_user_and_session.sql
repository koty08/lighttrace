-- 사용자. GitHub·Google OAuth 로그인으로만 만든다(첫 로그인이 가입). user는 PostgreSQL 예약어라 app_user로 둔다.
-- 공급자 쪽 고유 ID(GitHub 숫자 id, Google sub)와 표시 이름만 저장하고 이메일·아바타는 저장하지 않는다.
create table app_user (
    id               bigint        generated always as identity primary key,
    provider         varchar(32)   not null,
    provider_subject varchar(255)  not null,
    display_name     varchar(255)  not null,
    created_at       timestamptz   not null,
    last_login_at    timestamptz   not null,
    constraint app_user_provider_subject_key unique (provider, provider_subject)
);

-- 측정을 요청한 사용자. 이전 측정과 로그인 없이 요청한 측정은 null이다.
-- 탈퇴하면 null이 되고 측정과 리포트 링크는 남는다.
alter table audit add column user_id bigint references app_user (id) on delete set null;

create index audit_user_id_requested_at_idx on audit (user_id, requested_at desc);

-- Spring Session JDBC (spring-session-jdbc 4.1 schema-postgresql.sql 그대로). 스키마는 Flyway가 만든다
-- (spring.session.jdbc.initialize-schema=never). PRINCIPAL_NAME은 app_user.id다.
create table spring_session (
    primary_id            char(36)     not null,
    session_id            char(36)     not null,
    creation_time         bigint       not null,
    last_access_time      bigint       not null,
    max_inactive_interval int          not null,
    expiry_time           bigint       not null,
    principal_name        varchar(100),
    constraint spring_session_pk primary key (primary_id)
);

create unique index spring_session_ix1 on spring_session (session_id);
create index spring_session_ix2 on spring_session (expiry_time);
create index spring_session_ix3 on spring_session (principal_name);

create table spring_session_attributes (
    session_primary_id char(36)     not null,
    attribute_name     varchar(200) not null,
    attribute_bytes    bytea        not null,
    constraint spring_session_attributes_pk primary key (session_primary_id, attribute_name),
    constraint spring_session_attributes_fk foreign key (session_primary_id)
        references spring_session (primary_id) on delete cascade
);
