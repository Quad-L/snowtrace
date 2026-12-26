-- 物語のデータ（詳細設計 2.4・2.5）。
-- このファイルの中身が変わるたびに、Flyway がもう一度実行する。
-- 最初に物語の表を空にしてから入れ直す。プレイヤーの表（player、player_flag）には触れない。
-- 1 つのトランザクションで実行されるので、途中でエラーになれば前のデータが残る。

truncate table location, target, target_route, call_name, dialogue, dialogue_line,
    dialogue_effect, location_exit, flag, time_phase, condition_set, condition_item;

-- ========== 場所 ==========
-- マスの位置は仮の値。地形を作るとき（モジュール 6）に合わせて直す。

insert into location (location_key, name, map_file, outdoor) values
    ('home',   '主人公の家', 'home.json',   false),
    ('school', '高校',       'school.json', false);

-- ========== フラグ ==========

insert into flag (flag_key, description, memo, memo_order) values
    ('decided_to_search', '黒電話で K の家にかけた',       'K を探そう。まずは高校へ',           1),
    ('talked_to_friend',  '親友と話した',                  null,                                  null),
    ('heard_photo_shop',  '親友から写真屋の話を聞いた',    'K は写真屋に何か預けていたらしい',   2);

-- ========== 条件の組 ==========

insert into condition_set (condition_set_id, note) values
    (1, '2 周目'),
    (2, '黒電話で K の家にかけたあと'),
    (3, 'まだ親友と話していない'),
    (4, '親友と話したあと'),
    (5, '主人公が男子'),
    (6, '主人公が女子'),
    (7, '写真屋の話を聞いたあと');

insert into condition_item (condition_set_id, seq, kind, value) values
    (1, 1, 'loop',     '2'),
    (2, 1, 'flag_on',  'decided_to_search'),
    (3, 1, 'flag_off', 'talked_to_friend'),
    (4, 1, 'flag_on',  'talked_to_friend'),
    (5, 1, 'gender',   'male'),
    (6, 1, 'gender',   'female'),
    (7, 1, 'flag_on',  'heard_photo_shop');

-- ========== 人と物 ==========

insert into target (target_key, location_key, kind, name, sprite, x, y, condition_set_id) values
    ('mother',           'home',   'person', '母',     'mother',           3, 2, null),
    ('black_phone',      'home',   'object', '黒電話', 'black_phone',      6, 1, null),
    ('best_friend',      'school', 'person', '親友',   'best_friend',      4, 5, null),
    ('homeroom_teacher', 'school', 'person', '担任',   'homeroom_teacher', 5, 1, 4),   -- 親友と話すと現れる
    ('k_seat',           'school', 'object', 'K の席', null,               2, 4, null);

-- 担任は教壇の前を往復する（最後まで行ったら最初に戻る）
insert into target_route (target_key, seq, x, y) values
    ('homeroom_teacher', 1, 4, 1),
    ('homeroom_teacher', 2, 5, 1),
    ('homeroom_teacher', 3, 6, 1),
    ('homeroom_teacher', 4, 5, 1);

insert into call_name (target_key, gender, suffix) values
    ('mother',           'male',   ''),
    ('mother',           'female', ''),
    ('best_friend',      'male',   ''),
    ('best_friend',      'female', ''),
    ('homeroom_teacher', 'male',   'くん'),
    ('homeroom_teacher', 'female', 'さん');

-- ========== 会話: 主人公の家 ==========

insert into dialogue (dialogue_key, target_key, priority, condition_set_id) values
    ('mother_loop2',        'mother',      20, 1),
    ('mother_default',      'mother',      10, null),
    ('black_phone_again',   'black_phone', 20, 2),
    ('black_phone_first',   'black_phone', 10, null);

insert into dialogue_line (dialogue_key, seq, speaker, body) values
    ('mother_loop2',      1, '母', '……今日も行ってくるね'),
    ('mother_default',    1, '母', '{名前}、今日も行ってくるね'),
    ('black_phone_again', 1, null, 'もう一度かけても、呼び出し音が鳴るだけだ'),
    ('black_phone_first', 1, null, 'K の家にかけてみる'),
    ('black_phone_first', 2, null, '呼び出し音が鳴り続けている……'),
    ('black_phone_first', 3, null, 'K を探そう');

insert into dialogue_effect (dialogue_key, seq, kind, value) values
    ('black_phone_first', 1, 'set_flag', 'decided_to_search');

-- ========== 会話: 高校 ==========

insert into dialogue (dialogue_key, target_key, priority, condition_set_id) values
    ('best_friend_first',        'best_friend',      20, 3),
    ('best_friend_default',      'best_friend',      10, null),
    ('homeroom_teacher_default', 'homeroom_teacher', 10, null),
    ('k_seat_male',              'k_seat',           20, 5),
    ('k_seat_female',            'k_seat',           15, 6),
    ('k_seat_default',           'k_seat',           10, null);   -- 性別は必ずどちらかなので出ないが、決まりとして置く

insert into dialogue_line (dialogue_key, seq, speaker, body) values
    ('best_friend_first',        1, '親友', 'よう、{名前}'),
    ('best_friend_first',        2, '親友', 'あの席、ずっと空いたままだな'),
    ('best_friend_first',        3, '親友', 'そういえば、写真屋に何か預けてたような'),
    ('best_friend_default',      1, '親友', '写真屋、行ってみたら？'),
    ('homeroom_teacher_default', 1, '担任', '出席をとるぞ。……今日も休みか'),
    ('homeroom_teacher_default', 2, '担任', '{名前}{呼び方}も、早く席に着け'),
    ('k_seat_male',              1, null,   '北見 かれんの席だ。机の中は空っぽだ'),
    ('k_seat_female',            1, null,   '北川 恒一の席だ。机の中は空っぽだ'),
    ('k_seat_default',           1, null,   'K の席だ');

insert into dialogue_effect (dialogue_key, seq, kind, value) values
    ('best_friend_first', 1, 'set_flag', 'talked_to_friend'),
    ('best_friend_first', 2, 'set_flag', 'heard_photo_shop');

-- ========== 出入口 ==========

insert into location_exit (exit_key, location_key, x, y, to_location_key, to_x, to_y, condition_set_id, blocked_message) values
    ('home_to_school', 'home',   4, 7, 'school', 1, 6, 2,    'まだ出かける気になれない'),
    ('school_to_home', 'school', 0, 6, 'home',   4, 6, null, null);

-- ========== 時間帯 ==========

insert into time_phase (phase, priority, condition_set_id) values
    ('noon',    20, 7),
    ('morning', 10, null);
