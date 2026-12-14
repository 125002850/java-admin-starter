-- 用户、表格和偏好类型共同定位一条有效配置，清除后允许重新保存。
create table sys_user_table_preference (
    id bigint primary key auto_increment,
    user_id bigint not null,
    table_id varchar(128) not null,
    preference_type varchar(32) not null,
    content_json longtext not null,
    schema_version int not null default 1,
    version int not null default 0,
    create_time datetime not null default current_timestamp,
    update_time datetime not null default current_timestamp,
    create_by bigint not null default 0,
    update_by bigint not null default 0,
    deleted bigint not null default 0,
    constraint uk_user_table_preference unique (user_id, table_id, preference_type, deleted)
);
