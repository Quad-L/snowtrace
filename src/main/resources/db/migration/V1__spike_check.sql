-- スパイク用の試しの表。DB につながり、Flyway が動くことを確かめるためだけに使う。
-- 本番の表を作る前に、このファイルは消し、DB も作り直す。
create table spike_check (
    id      integer primary key,
    message varchar(20) not null
);

insert into spike_check (id, message) values (1, 'Hello');
