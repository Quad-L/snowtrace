-- 本番の表を作る（基本設計 2.4・2.5、詳細設計 2.2・2.3）。
-- 実行済みのこのファイルは直さない。表の作りを変えるときは、新しい番号のファイルを足す。

-- ========== 物語のデータ ==========

create table location (
    location_key varchar(50) primary key,
    name         varchar(20) not null,
    map_file     varchar(50) not null,
    outdoor      boolean     not null
);

create table flag (
    flag_key    varchar(50) primary key,
    description text        not null,
    memo        text,                     -- 手がかりの一覧に出す文。空ならメモに出さない
    memo_order  integer unique,
    constraint flag_memo_and_order check ((memo is null) = (memo_order is null))
);

create table condition_set (
    condition_set_id integer primary key, -- 番号は物語のデータのファイルではっきり書く
    note             text    not null
);

create table condition_item (
    condition_set_id integer     not null references condition_set (condition_set_id),
    seq              integer     not null,
    kind             varchar(20) not null,
    value            varchar(50) not null,
    primary key (condition_set_id, seq),
    constraint condition_item_kind_value check (
           kind in ('flag_on', 'flag_off')
        or (kind = 'gender' and value in ('male', 'female'))
        or (kind = 'loop' and value ~ '^[1-9][0-9]*$')   -- 1 以上の数字
    )
);

create table target (
    target_key       varchar(50) primary key,
    location_key     varchar(50) not null references location (location_key),
    kind             varchar(20) not null check (kind in ('person', 'object')),
    name             varchar(20) not null,
    sprite           varchar(50),         -- 物で絵がないものは空
    x                integer     not null check (x >= 0),
    y                integer     not null check (y >= 0),
    condition_set_id integer references condition_set (condition_set_id)   -- 現れる条件
);

create table target_route (
    target_key varchar(50) not null references target (target_key),
    seq        integer     not null,
    x          integer     not null check (x >= 0),
    y          integer     not null check (y >= 0),
    primary key (target_key, seq)
);

create table call_name (
    target_key varchar(50) not null references target (target_key),
    gender     varchar(20) not null check (gender in ('male', 'female')),
    suffix     varchar(20) not null,      -- 呼び捨てなら空の文字列
    primary key (target_key, gender)
);

create table dialogue (
    dialogue_key     varchar(50) primary key,
    target_key       varchar(50) not null references target (target_key),
    priority         integer     not null,
    condition_set_id integer references condition_set (condition_set_id),
    unique (target_key, priority)         -- 同じ優先順位があると、どちらを出すか決まらない
);

create table dialogue_line (
    dialogue_key varchar(50) not null references dialogue (dialogue_key),
    seq          integer     not null,
    speaker      varchar(20),             -- 空なら地の文
    body         text        not null,
    primary key (dialogue_key, seq)
);

create table dialogue_effect (
    dialogue_key varchar(50) not null references dialogue (dialogue_key),
    seq          integer     not null,
    kind         varchar(20) not null,
    value        varchar(50) references flag (flag_key),   -- 立てるフラグ。外部キーは空を許すので ending も入る
    primary key (dialogue_key, seq),
    constraint dialogue_effect_kind_value check (
           (kind = 'set_flag' and value is not null)
        or (kind = 'ending' and value is null)
    )
);

create table location_exit (
    exit_key         varchar(50) primary key,
    location_key     varchar(50) not null references location (location_key),
    x                integer     not null check (x >= 0),
    y                integer     not null check (y >= 0),
    to_location_key  varchar(50) not null references location (location_key),
    to_x             integer     not null check (to_x >= 0),
    to_y             integer     not null check (to_y >= 0),
    condition_set_id integer references condition_set (condition_set_id),   -- 通れる条件
    blocked_message  text                 -- 通れないときに出す文
);

create table time_phase (
    phase            varchar(20) primary key check (phase in ('morning', 'noon', 'evening')),
    priority         integer     not null unique,
    condition_set_id integer references condition_set (condition_set_id)
);

-- ========== プレイヤーのデータ ==========
-- 物語の表へは外部キーを張らない（基本設計 2.6）。物語のデータを入れ直しても消えないようにするため。

create table player (
    player_id    uuid        primary key default gen_random_uuid(),
    gender       varchar(20) not null check (gender in ('male', 'female')),
    name         varchar(10) not null check (char_length(name) >= 1),   -- 1〜10 文字（文字数で数える）
    current_loop integer     not null check (current_loop >= 1),
    cleared_loop integer     not null check (cleared_loop >= 0),
    location_key varchar(50) not null,
    x            integer     not null check (x >= 0),
    y            integer     not null check (y >= 0),
    created_at   timestamptz not null default now(),
    updated_at   timestamptz not null default now()
);

create table player_flag (
    player_id uuid        not null references player (player_id) on delete cascade,
    flag_key  varchar(50) not null,
    set_at    timestamptz not null default now(),
    primary key (player_id, flag_key)
);
