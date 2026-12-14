create table app_user(
    id                  bigserial   primary key,
    telegram_user_id    bigint      not null unique,
    branch              varchar(255),
    state               varchar(50) not null default 'NEW',
    role                varchar(50),
    is_active           boolean,
    created_at          timestamp not null default current_timestamp
);

create table invite_token(
    id          bigserial       primary key,
    token       varchar(255)    not null unique ,
    branch      varchar(255),
    is_active   boolean         not null default true,
    expires_at  timestamp,
    created_at  timestamp,
    used        boolean         not null default false,
    created_by  varchar(255)
);

create table feedback_message(
    id                  bigserial primary key,
    user_id             bigint not null,
    text text,
    sentiment           varchar(50),
    criticality         int check ( criticality between 1 and 5),
    resolution          varchar(255),
    google_doc_row_id   varchar(255),
    trello_card_id      varchar(255),
    is_processed        boolean not null default false,
    created_at          timestamp not null default current_timestamp,
    admin_resolution    text,
    resolved_at         timestamp,
    constraint fk_feedback_user
        foreign key(user_id)
            references app_user(id)
);

create index idx_feedback_user_id on feedback_message(user_id);
create index idx_feedback_criticality on feedback_message(criticality);
create index idx_feedback_created_at on feedback_message(created_at);