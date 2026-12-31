# 03. 詳細設計書

> **注意:** この文書には物語のネタばらし（結末や真相）があります。

基本設計書（[02_basic_design.md](02_basic_design.md)）で決めた形を、クラスやメソッドの単位まで落とし込む。
モジュールごとに、作る直前に書く。書いたら、テストを先に書いて失敗を確かめてから実装する。

## 0. 作る順番

一番大事な仕組み（条件でセリフを選ぶ）から作り、外側へ広げる。
5 まで終わると、画面がなくても、API を直接呼んで 1 周目の会話を最後まで進められる。そのあと画面を作れば、画面の不具合とサーバーの不具合を分けて調べられる。

| 順 | モジュール | 中身 | 主な要件 | 章 |
|---|---|---|---|---|
| 1 | 条件の判定 | 条件の組が、プレイヤーの状態で成り立つかを判定する。優先順位で 1 つを選ぶ | F-18 | 1 |
| 2 | 表の作りと物語のデータ | 本番の表と、最初は小さな物語のデータ。スパイクを片付ける | F-22, F-24 | 2 |
| 3 | 物語のデータの読み込み | 起動時に物語のデータをメモリに読み込む | F-22 | 3 |
| 4 | プレイヤーの API | 「はじめから」「つづきから」、Cookie、名前のチェック | F-01〜F-06 | 4 |
| 5 | 場面と話す・移る API | 「今の場面」、`talk`、`move` | F-09, F-10, F-15〜F-19 | |
| 6 | 画面 | タイトル、設定、マップ、歩く、会話の枠など（いくつかに分ける） | F-07〜F-21 | |
| 7 | 物語のデータを全部入れる | 6 か所、8 人、v1 の流れ | 01 の 4.6 | |
| 8 | 絵と音、エンディング | ドット絵、効果音、エンディング | F-12〜F-14, F-25, F-27 | |

## 1. 条件の判定

基本設計 2.3 の「条件の組」を判定する仕組み。DB も画面も使わない、純粋な Java で書く。
会話、出入口、人や物の現れ方、時間帯の 4 か所から使う（基本設計 2.3）。

### 1.1 パッケージ

`io.github.quadl.snowtrace.condition`

パッケージは「技術の種類」（controller、service など）ではなく、**機能のまとまり**で分ける。
条件の判定は、会話からも出入口からも使われる独立した部品なので、1 つのパッケージにする。

### 1.2 クラスの一覧

| クラス | 種類 | 役割 |
|---|---|---|
| `Gender` | enum | 主人公の性別。`MALE`、`FEMALE` |
| `PlayerSnapshot` | record | 条件を判定するときに見る、プレイヤーのその時点の状態（性別、何周目か、立っているフラグ） |
| `Condition` | sealed interface | 条件 1 つ。中に 4 種類の record を持つ |
| `ConditionSet` | record | 条件の組。すべての条件を満たすと成り立つ |
| `Prioritized` | interface | 「優先順位と条件の組を持つもの」。会話と時間帯が実装する |
| `PrioritySelector` | クラス | 条件の組が成り立つもののうち、優先順位が一番高いものを選ぶ |

名前の付け方:
- クラス名は英語にする（Java の慣習。日本語の名前は道具によって扱いにくい）。
- `PlayerSnapshot` の Snapshot は「その瞬間を写した写真」。あとから変わらない、ある時点の状態であることを名前で示す。プレイヤーの本体（DB に保存する `Player`）とは別のものにする。

### 1.3 `Gender`

| 定数 | DB の値 |
|---|---|
| `MALE` | `male` |
| `FEMALE` | `female` |

| メソッド | 戻り値 | 役割 |
|---|---|---|
| `static fromDbValue(String value)` | `Gender` | DB の値から定数を作る。知らない値なら `IllegalArgumentException` |

### 1.4 `PlayerSnapshot`

```java
public record PlayerSnapshot(Gender gender, int currentLoop, Set<String> flags) { }
```

| 決まり | 理由 |
|---|---|
| `gender`、`flags` が `null` なら `NullPointerException` | `null` を受け入れると、判定のたびに `null` を気にする必要が出る |
| `currentLoop` が 1 より小さければ `IllegalArgumentException` | 周回は 1 から始まる（基本設計 2.5） |
| `flags` は受け取ったときに `Set.copyOf` で写し取る | 呼んだ側があとで元の Set を書き換えても、写真の中身が変わらないようにする（変わらないもの＝イミュータブル） |

| メソッド | 戻り値 | 役割 |
|---|---|---|
| `hasFlag(String flagKey)` | `boolean` | そのフラグが立っているか |

### 1.5 `Condition`

```java
public sealed interface Condition {
    boolean test(PlayerSnapshot player);

    record FlagOn(String flagKey) implements Condition { ... }
    record FlagOff(String flagKey) implements Condition { ... }
    record GenderIs(Gender gender) implements Condition { ... }
    record LoopIs(int loop) implements Condition { ... }

    static Condition fromDb(String kind, String value) { ... }
}
```

| record | DB の `kind` | 成り立つとき |
|---|---|---|
| `FlagOn` | `flag_on` | そのフラグが立っている |
| `FlagOff` | `flag_off` | そのフラグが立っていない |
| `GenderIs` | `gender` | 主人公の性別が一致する |
| `LoopIs` | `loop` | 何周目かが一致する |

`fromDb(kind, value)` は、DB の 1 行（基本設計 2.4 の `condition_item`）から条件を作る。次のときは `IllegalArgumentException` を投げる。

| 場合 | 例 |
|---|---|
| 知らない `kind` | `flag_onn`（書き間違い） |
| `flag_on` / `flag_off` の値が空 | `""` |
| `gender` の値が `male` / `female` 以外 | `man` |
| `loop` の値が数字でない、または 1 より小さい | `two`、`0` |

**データの間違いは、起動時に見つける。** 物語のデータはアプリの起動時に読み込む（基本設計 2.6）ので、ここで例外を投げれば、間違ったデータのままアプリが動き出すことはない。遊んでいる途中で「なぜかセリフが出ない」となるより、すぐ気づける。

**設計の判断: sealed interface と record にした理由**

| 案 | 内容 | 採否 |
|---|---|---|
| A. sealed interface + record（採用） | 種類ごとに record を作り、それぞれが `test` を持つ。`sealed` で「種類はこの 4 つだけ」と決める | 採用 |
| B. 1 つのクラスに `kind` と `value` の文字列を持ち、`switch` で判定する | DB の行の形そのまま | 不採用 |

- A は、判定のたびに文字列を数字に変えたりせず、**作るときに 1 回だけ**確かめればよい（`fromDb`）。作れた時点で正しい条件であることが保証される。
- `sealed` にすると、種類を足したときに、`switch` で全部の種類を扱っているかをコンパイラが確かめてくれる。
- sealed interface（Java 17）、record（Java 16）、`switch` のパターンマッチ（Java 21）は、どれも「今の Java」の代表的な書き方。

### 1.6 `ConditionSet`

```java
public record ConditionSet(List<Condition> conditions) {
    public static final ConditionSet ALWAYS = new ConditionSet(List.of());
    public boolean isSatisfiedBy(PlayerSnapshot player) { ... }
}
```

| 決まり | 理由 |
|---|---|
| すべての条件を満たすと成り立つ（「かつ」だけ） | 基本設計 2.3 |
| 条件が 0 個なら、いつでも成り立つ | 基本設計 2.3 |
| DB で条件の組が指定されていない（`condition_set_id` が空）ものには `ALWAYS` を使う | 呼ぶ側が `null` を気にしなくて済む |
| `conditions` は `List.copyOf` で写し取る | `PlayerSnapshot` と同じく、あとから変わらないようにする |

### 1.7 `Prioritized` と `PrioritySelector`

```java
public interface Prioritized {
    int priority();
    ConditionSet conditionSet();
}

public final class PrioritySelector {
    public static <T extends Prioritized> Optional<T> select(List<T> candidates, PlayerSnapshot player) { ... }
}
```

| 決まり | 理由 |
|---|---|
| 条件の組が成り立つもののうち、優先順位が一番高いものを返す | 基本設計 2.3 のセリフの選び方 |
| 1 つも成り立たなければ `Optional.empty()` | 「何も出ない」を `null` ではなく型で表す。会話では、条件のない会話を必ず用意するので起きないはずだが、時間帯などで起きても落ちないようにする |
| 候補の並び順には左右されない | DB から読んだ順番に頼らない |
| 候補の中に同じ優先順位が 2 つ以上あれば `IllegalArgumentException` | どちらを選ぶか決まらないため（基本設計 2.4）。DB の制約でも防ぐが、ここでも確かめる |

`Prioritized` を interface にしたのは、会話（モジュール 3）と時間帯の、どちらにも同じ選び方を使うため。このモジュールのテストでは、テスト用の小さな record で確かめる。

### 1.8 テストの一覧

テストのクラスは `src/test/java/io/github/quadl/snowtrace/condition/` に置く。DB も Spring も使わないので、すぐに終わる。

**`PlayerSnapshotTest`**

| No. | 確かめること | 期待 |
|---|---|---|
| 1 | 渡した Set をあとで書き換えても、`hasFlag` の結果が変わらない | 変わらない |
| 2 | `currentLoop` が 0 | `IllegalArgumentException` |
| 3 | `gender` が `null` | `NullPointerException` |

**`ConditionTest`**

| No. | 確かめること | 期待 |
|---|---|---|
| 1 | `FlagOn("a")`: フラグ `a` が立っている / 立っていない | true / false |
| 2 | `FlagOff("a")`: フラグ `a` が立っている / 立っていない | false / true |
| 3 | `GenderIs(MALE)`: 男子 / 女子 | true / false |
| 4 | `LoopIs(2)`: 2 周目 / 1 周目 / 3 周目 | true / false / false |
| 5 | `fromDb` で 4 種類がそれぞれ正しい record になる | `FlagOn("a")` など |
| 6 | `fromDb("flag_onn", "a")`（知らない種類） | `IllegalArgumentException` |
| 7 | `fromDb("flag_on", "")`（値が空） | `IllegalArgumentException` |
| 8 | `fromDb("gender", "man")` | `IllegalArgumentException` |
| 9 | `fromDb("loop", "two")`、`fromDb("loop", "0")` | `IllegalArgumentException` |

**`ConditionSetTest`**

| No. | 確かめること | 期待 |
|---|---|---|
| 1 | `ALWAYS`（条件 0 個） | true |
| 2 | 条件 2 つを両方満たす | true |
| 3 | 条件 2 つのうち 1 つだけ満たす | false |

**`PrioritySelectorTest`**

| No. | 確かめること | 期待 |
|---|---|---|
| 1 | 成り立つものが複数あるとき | 優先順位が一番高いもの |
| 2 | 一番高いものが成り立たないとき | 成り立つ中で一番高いもの |
| 3 | 1 つも成り立たないとき | `Optional.empty()` |
| 4 | 候補が 0 個 | `Optional.empty()` |
| 5 | 候補の並び順を逆にしても | 同じものが選ばれる |
| 6 | 同じ優先順位が 2 つある | `IllegalArgumentException` |
| 7 | **基本設計 2.3 の写真屋の主人の例**（1 周目・何も聞いていない / 1 周目・写真屋の話を聞いた / 2 周目） | 「いらっしゃい」/「取りに来ないままでね」/「まだ取りに来ないんだよ」 |

No. 7 は、基本設計に書いた例をそのままテストにしたもの。設計書の例とプログラムの動きが食い違っていないことを確かめる。

### 1.9 このモジュールで作らないもの

- DB から条件を読み込むこと（モジュール 3）
- 会話や時間帯の record そのもの（モジュール 3）。ここでは `Prioritized` の決まりだけを作る

## 2. 表の作りと物語のデータ

基本設計 2.4・2.5 で決めた 14 個の表を Flyway で作り、小さな物語のデータを入れる。あわせて、スパイクで作った仮のものを片付ける。
このモジュールで書くのは SQL と、それを確かめるテストだけ。Java の本体のコードは書かない（読み込むのはモジュール 3）。

### 2.1 ファイル

| ファイル | 中身 |
|---|---|
| `src/main/resources/db/migration/V1__create_tables.sql` | 14 個の表の作り（基本設計 2.7） |
| `src/main/resources/db/migration/R__story_data.sql` | 物語のデータ。物語の表を空にしてから入れ直す（基本設計 2.7） |
| `src/test/java/io/github/quadl/snowtrace/story/StorySchemaTest.java` | 物語の表の制約が働くかのテスト |
| `src/test/java/io/github/quadl/snowtrace/story/StoryDataIntegrityTest.java` | 物語のデータの中身がそろっているかのテスト |
| `src/test/java/io/github/quadl/snowtrace/player/PlayerSchemaTest.java` | プレイヤーの表の制約と、データの入れ直しでプレイヤーのデータが消えないことのテスト |

テストのパッケージは、モジュール 3 以降で作る機能のまとまり（`story`、`player`）に合わせる。あとで本体のクラスを作ったとき、同じパッケージにテストが並ぶようにするため。

### 2.2 型の決め方

| 列の種類 | 型 | 理由 |
|---|---|---|
| 物語の ID（`location_key` など） | `varchar(50)` | 読める文字列にする（基本設計 2.1）。長すぎる ID は書き間違いの元なので、上限を付けておく |
| 画面に出す短い名前（場所、人・物の名前） | `varchar(20)` | 会話の枠や画面の見出しに収まる長さにする |
| ファイル名（`map_file`、`sprite`） | `varchar(50)` | |
| 種類（`kind`、`gender`、`phase`） | `varchar(20)` ＋ CHECK 制約 | 決まった値だけを入れさせる（2.3） |
| 長い文（セリフ、説明、メモ、通れないときの文） | `text` | 長さに意味がない。PostgreSQL では `text` と `varchar` の速さは同じ |
| プレイヤーの名前 | `varchar(10)` ＋ 1 文字以上の CHECK | 1〜10 文字（要件 4.2）。PostgreSQL の `varchar(10)` は**文字数**で数えるので、日本語でも 10 文字まで入る。ひらがな等だけかどうかは、API で確かめる（モジュール 4） |
| マスの位置（`x`、`y`） | `integer` ＋ 0 以上の CHECK | |
| 条件の組の番号 | `integer` | 物語のデータのファイルで番号をはっきり書く（2.5）。DB に自動で振らせると、ほかの表から指す番号が入れ直すたびに変わるため |
| プレイヤーの ID | `uuid`、初期値 `gen_random_uuid()` | 推測されにくい値（基本設計 2.1）。PostgreSQL に付いている関数で、DB が作る |
| 日時 | `timestamptz`、初期値 `now()` | タイムゾーン付き。Cloud Run と PC で時刻の基準が違っても食い違わない |

文字列の列は、空でもよいと基本設計に書いた列だけ NULL を許し、ほかは `NOT NULL` にする。

### 2.3 制約

基本設計 2.6 のとおり、**物語の表どうしには外部キーを張り、プレイヤーの表から物語の表へは張らない**。そのうえで、次の決まりを DB に守らせる。

| 表 | 制約 | 理由 |
|---|---|---|
| `target` | `kind` は `person` / `object` | |
| `call_name`、`player` | `gender` は `male` / `female` | |
| `dialogue` | `target_key` ＋ `priority` が一意 | 同じ優先順位があると、どちらを出すか決まらない（基本設計 2.4） |
| `time_phase` | `phase` は `morning` / `noon` / `evening`。`priority` が一意 | 同上 |
| `condition_item` | `kind` は 4 種類のどれか。さらに `gender` なら値は `male` / `female`、`loop` なら値は 1 以上の数字 | `Condition.fromDb`（1.5）でも確かめるが、データを入れる時点で止めるほうが早く気づける |
| `dialogue_effect` | `kind` は `set_flag` / `ending`。`set_flag` なら値が必要、`ending` なら値は空 | |
| `dialogue_effect` | 値は `flag` の `flag_key` を指す（外部キー） | 立てるフラグの書き間違いを DB が止める。外部キーは NULL を許すので、値が空の `ending` も入る |
| `flag` | `memo` と `memo_order` は、両方あるか両方ないか。`memo_order` は一意 | メモに出すのに順番がない、を防ぐ |
| `player` | `current_loop` は 1 以上、`cleared_loop` は 0 以上 | 基本設計 2.5 |
| `player_flag` | `player_id` は `player` を指し、プレイヤーを消すとフラグも消える（`ON DELETE CASCADE`） | 基本設計 2.5 |

`condition_item` の `flag_on` / `flag_off` の値は、フラグを指すが外部キーを張れない（同じ列に、性別や周回の値も入るため）。これは 2.6 のテストで確かめる。

**インデックスは足さない。** 物語の表は起動時に 1 回全部読むだけなので、探す速さはいらない。プレイヤーの表は、主キーのインデックス（`player_id` から始まる）で足りる。

### 2.4 物語のデータのファイル（`R__story_data.sql`）

```sql
-- 物語の表を全部空にする（プレイヤーの表は入れない）
truncate table location, target, target_route, call_name, dialogue, dialogue_line,
    dialogue_effect, location_exit, flag, time_phase, condition_set, condition_item;

insert into location ...;   -- 参照される表から順に入れる
```

| 決まり | 理由 |
|---|---|
| 最初に、物語の表 12 個を **1 つの `truncate` で**空にする | 1 つの文で全部を空にすると、表どうしの外部キーの順番を気にしなくてよい |
| `truncate` に、プレイヤーの表（`player`、`player_flag`）を**入れない** | 物語を直しても、遊んでいる人の進み具合を消さない（基本設計 2.6） |
| 入れる順番: `location` → `flag` → `condition_set` → `condition_item` → `target` → `target_route` → `call_name` → `dialogue` → `dialogue_line` → `dialogue_effect` → `location_exit` → `time_phase` | 指される側を先に入れないと、外部キーのエラーになる |
| 場所ごとに、コメントで区切る | 物語を直すとき、場所の単位で探せるようにする |

Flyway は、PostgreSQL では 1 つのファイルを**1 つのトランザクション**で実行する。途中でエラーになれば、`truncate` も取り消され、前の物語のデータが残る。データの間違いで「物語が空っぽ」になることはない。

### 2.5 小さな物語のデータ（家と高校）

Q19 で決めた範囲。**12 個の物語の表すべてと、条件の 4 種類を、最低 1 回ずつ使う**ことを目標にする。モジュール 3〜5 のテストの材料になる。マスの位置は仮の値で、地形を作るとき（モジュール 6）に合わせて直す。

**場所**

| `location_key` | 名前 | `map_file` | 屋外 |
|---|---|---|---|
| `home` | 主人公の家 | `home.json` | いいえ |
| `school` | 高校 | `school.json` | いいえ |

**フラグ**

| `flag_key` | 説明 | メモ（順番） |
|---|---|---|
| `decided_to_search` | 黒電話で K の家にかけた | 「K を探そう。まずは高校へ」（1） |
| `talked_to_friend` | 親友と話した | なし |
| `heard_photo_shop` | 親友から写真屋の話を聞いた | 「K は写真屋に何か預けていたらしい」（2） |

**条件の組**

| 番号 | 条件 | 使うところ |
|---|---|---|
| 1 | `loop` = 2 | 母の 2 周目のセリフ |
| 2 | `flag_on` = `decided_to_search` | 黒電話（かけたあと）、家から高校への出入口 |
| 3 | `flag_off` = `talked_to_friend` | 親友（最初に話したとき） |
| 4 | `flag_on` = `talked_to_friend` | 担任が現れる |
| 5 | `gender` = `male` | K の席（主人公が男子） |
| 6 | `gender` = `female` | K の席（主人公が女子） |
| 7 | `flag_on` = `heard_photo_shop` | 時間帯が昼になる |

**人と物**

| `target_key` | 場所 | 種類 | 名前 | 現れる条件 | 歩く道 |
|---|---|---|---|---|---|
| `mother` | 家 | 人 | 母 | なし | なし |
| `black_phone` | 家 | 物 | 黒電話 | なし | なし |
| `best_friend` | 高校 | 人 | 親友 | なし | なし |
| `homeroom_teacher` | 高校 | 人 | 担任 | 組 4（親友と話すと、出席をとりに入ってくる） | 教壇の前を 3 マス往復 |
| `k_seat` | 高校 | 物 | K の席 | なし | なし |

**呼び方**: 担任は男子に「くん」、女子に「さん」。母と親友は、どちらにも空（呼び捨て）。

**会話**（優先順位の大きい順。どの人・物も、一番下に条件のない会話を置く）

| 相手 | 優先 | 条件 | セリフ（話す人: 文） | 結果 |
|---|---|---|---|---|
| 母 | 20 | 組 1 | 母:「……今日も行ってくるね」 | |
| 母 | 10 | なし | 母:「{名前}、今日も行ってくるね」 | |
| 黒電話 | 20 | 組 2 | （地の文）「もう一度かけても、呼び出し音が鳴るだけだ」 | |
| 黒電話 | 10 | なし | （地の文）「K の家にかけてみる」／「呼び出し音が鳴り続けている……」／「K を探そう」 | `decided_to_search` を立てる |
| 親友 | 20 | 組 3 | 親友:「よう、{名前}」／「あの席、ずっと空いたままだな」／「そういえば、写真屋に何か預けてたような」 | `talked_to_friend`、`heard_photo_shop` を立てる |
| 親友 | 10 | なし | 親友:「写真屋、行ってみたら？」 | |
| 担任 | 10 | なし | 担任:「出席をとるぞ。……今日も休みか」／「{名前}{呼び方}も、早く席に着け」 | |
| K の席 | 20 | 組 5 | （地の文）「北見 かれんの席だ。机の中は空っぽだ」 | |
| K の席 | 15 | 組 6 | （地の文）「北川 恒一の席だ。机の中は空っぽだ」 | |
| K の席 | 10 | なし | （地の文）「K の席だ」 | |

K の席の一番下の会話は、性別が必ずどちらかなので実際には出ない。それでも「一番下に条件のない会話を置く」決まり（基本設計 2.3）を守り、2.6 のテストで全員に確かめられるようにする。

**出入口**

| `exit_key` | 場所 → 行き先 | 通れる条件 | 通れないときの文 |
|---|---|---|---|
| `home_to_school` | 家 → 高校 | 組 2 | 「まだ出かける気になれない」 |
| `school_to_home` | 高校 → 家 | なし | |

**時間帯**

| `phase` | 優先 | 条件 |
|---|---|---|
| `noon` | 20 | 組 7 |
| `morning` | 10 | なし |

### 2.6 テストの一覧

3 つのテストのクラスとも、Testcontainers で PostgreSQL 18 を起動し、Flyway が実際のファイル（2.1）を流した DB で確かめる。テストのクラスには `@Transactional` を付け、テストごとに変更を取り消す（ほかのテストに影響させないため）。

**`StorySchemaTest`**（物語の表の制約）

| No. | 確かめること | 期待 |
|---|---|---|
| 1 | DB の版 | 18（スパイクのテストを引き継ぐ） |
| 2 | 表の一覧 | 14 個の表がそろっている（Flyway の管理表を除く） |
| 3 | 同じ相手に、同じ優先順位の会話を入れる | エラー |
| 4 | `target.kind` に `animal` | エラー |
| 5 | `condition_item` に `gender` = `man`、`loop` = `0`、`loop` = `two` | どれもエラー |
| 6 | `dialogue_effect` に、値のない `set_flag`、値のある `ending` | どちらもエラー |
| 7 | `dialogue_effect` に、`flag` にないフラグを立てる `set_flag` | エラー（外部キー） |
| 8 | `flag` に、メモがあって順番がない行 | エラー |

**`StoryDataIntegrityTest`**（物語のデータの中身。制約では表せないこと）

| No. | 確かめること | 期待 |
|---|---|---|
| 1 | `condition_item` の `flag_on` / `flag_off` の値が、すべて `flag` にある | ないものが 0 件 |
| 2 | すべての人・物に、会話が 1 つ以上ある | ないものが 0 件 |
| 3 | すべての人・物で、優先順位が一番低い会話に条件がない | 違反が 0 件 |
| 4 | 時間帯でも、優先順位が一番低いものに条件がない | 違反が 0 件 |
| 5 | 物語の表 12 個がすべて 1 行以上あり、条件の 4 種類がすべて使われている | 2.5 の目標どおり |

No. 1〜4 は、違反している行を探す SQL を流し、結果が 0 件であることを確かめる。違反があれば、どの行が悪いかがテストの失敗に表示されるようにする。

**`PlayerSchemaTest`**（プレイヤーの表）

| No. | 確かめること | 期待 |
|---|---|---|
| 1 | 名前が 10 文字の日本語 / 11 文字 / 空 | 入る / エラー / エラー |
| 2 | `current_loop` が 0、`gender` が `man` | どちらもエラー |
| 3 | ID を指定せずに入れる | UUID が自動で入る |
| 4 | プレイヤーを消す | そのプレイヤーの `player_flag` も消える |
| 5 | プレイヤーとフラグを入れたあと、`R__story_data.sql` をもう一度流す | エラーにならず、プレイヤーとフラグが残り、物語のデータの件数も同じ |

`PlayerSchemaTest` の No. 5 は、物語を直して置き直したときに起きることを、そのまま再現する。基本設計 2.6 の「物語を入れ直しても、プレイヤーのデータには触れない」という判断を確かめる、このモジュールで一番大事なテスト。

### 2.7 スパイクの片付け

| 片付けるもの | どうするか |
|---|---|
| `V1__spike_check.sql` | 消す。本番の表を `V1__create_tables.sql` として作る |
| `spike` パッケージ（`/api/hello`） | 消す |
| `DatabaseConnectionTests` | 消す。DB の版の確認は `StorySchemaTest` の No. 1 に移す |
| 開発用の DB（PC の Docker） | `docker compose down -v` で中身ごと消して作り直す。消したファイル（`V1__spike_check.sql`）の実行記録が残っていると、Flyway が食い違いのエラーを出すため |
| Neon と Cloud Run | 今は触らない（Q20）。次に公開するときに、Neon の中身を作り直してから置き直す。その手順は、公開するときの詳細設計に書く |

`spike_check` は 1 番を使っていたが、本番の表も 1 番から始める。開発用の DB も Neon も作り直すので、番号を空けておく理由がないため。

### 2.8 このモジュールで作らないもの

- 物語のデータを Java に読み込むこと（モジュール 3）
- プレイヤーのデータに、物語にない値（場所やフラグ）が入っていないかの確かめ（モジュール 4。プレイヤーのデータを書く API と一緒に作る）
- `call_name` にない人の呼び方の決まり（モジュール 5）
- 地形のファイル、絵のファイルがそろっているかの確かめ（モジュール 6）

## 3. 物語のデータの読み込み

アプリの起動時に、物語の表 12 個のうち `condition_set` を除く 11 個を読み、Java のオブジェクトにしてメモリに持つ（基本設計 2.6）。
API（モジュール 4・5）は、物語について DB に問い合わせず、ここで作ったオブジェクトを使う。

### 3.1 パッケージ

`io.github.quadl.snowtrace.story`

物語のデータの形（record）と、それを読み込む仕組みを、1 つのパッケージにまとめる。モジュール 2 のテスト（`StorySchemaTest` など）と同じパッケージになる。

### 3.2 クラスの一覧

| クラス | 種類 | 役割 | 元の表 |
|---|---|---|---|
| `Location` | record | 場所 | `location` |
| `Position` | record | マスの位置（`x`、`y`） | 各表の `x`、`y` |
| `TargetKind` | enum | 人か物か。`PERSON`、`OBJECT` | `target.kind` |
| `Target` | record | 人・物。現れる条件、歩く道、呼び方も持つ | `target`、`target_route`、`call_name` |
| `Dialogue` | record（`Prioritized` を実装） | 会話。セリフと結果も持つ | `dialogue`、`dialogue_line`、`dialogue_effect` |
| `DialogueLine` | record | セリフ 1 つ | `dialogue_line` |
| `DialogueEffect` | sealed interface | 会話の結果。`SetFlag`、`Ending` の 2 種類 | `dialogue_effect` |
| `LocationExit` | record | 出入口 | `location_exit` |
| `Flag` | record | フラグ。メモの文と順番も持つ | `flag` |
| `Phase` | enum | 時間帯の種類。`MORNING`、`NOON`、`EVENING` | `time_phase.phase` |
| `TimePhase` | record（`Prioritized` を実装） | 時間帯になる条件 | `time_phase` |
| `Story` | クラス | 物語のデータ全部。探すためのメソッドを持つ | |
| `StoryLoader` | クラス（Spring の部品） | DB から読み、`Story` を作る | `condition_set` を除く 11 個 |
| `StoryConfig` | クラス（Spring の設定） | 起動時に `StoryLoader` で `Story` を 1 つ作り、ほかの部品に渡せるようにする | |

名前の付け方:
- 表の `location_exit` は、Java では `LocationExit` にする。`Exit` だけだと、Java の `System.exit` などと紛らわしいため（表の名前で予約語を避けたのと同じ考え方）。
- 条件の組の番号（`condition_set_id`）は Java には持ち込まない。読み込むときに `ConditionSet` に変えてしまい、番号は DB の中だけの都合にする。
- `call_name` と `target_route` は、独立したクラスにせず `Target` の中に持つ。どちらも人ごとの情報で、人を通してしか使わないため。

### 3.3 record の形

```java
public record Location(String key, String name, String mapFile, boolean outdoor) { }

public record Position(int x, int y) { }

public record Target(String key, String locationKey, TargetKind kind, String name,
        String sprite,                     // 絵がない物は null
        Position position, ConditionSet appearCondition,
        List<Position> route,              // 歩かない人は空のリスト
        Map<Gender, String> callNames) { } // 表にない人は空のマップ

public record Dialogue(String key, String targetKey, int priority, ConditionSet conditionSet,
        List<DialogueLine> lines, List<DialogueEffect> effects) implements Prioritized { }

public record DialogueLine(String speaker /* 地の文は null */, String body) { }

public sealed interface DialogueEffect {
    record SetFlag(String flagKey) implements DialogueEffect { }
    record Ending() implements DialogueEffect { }
}

public record LocationExit(String key, String locationKey, Position position,
        String toLocationKey, Position toPosition, ConditionSet passCondition,
        String blockedMessage /* null なら決まった断りの文（モジュール 5） */) { }

public record Flag(String key, String description,
        String memo /* メモに出さないなら null */, Integer memoOrder) { }

public record TimePhase(Phase phase, int priority, ConditionSet conditionSet) implements Prioritized { }
```

| 決まり | 理由 |
|---|---|
| リストとマップは、受け取ったときに `List.copyOf` / `Map.copyOf` で写し取る | あとから変わらないようにする（モジュール 1 と同じ）。変わらないオブジェクトは、たくさんの API が同時に読んでも壊れない |
| 条件の組の指定がないものは `ConditionSet.ALWAYS` にする | 使う側が `null` を気にしなくて済む（1.6） |
| DB で空を許す文字列（`sprite`、`speaker`、`memo`、`blockedMessage`）は `null` で持つ | 下の「設計の判断」 |
| セリフ、結果、歩く道は、DB の `seq` の順に並べる | 順番に意味があるため。会話の一覧は順番に頼らない（`PrioritySelector` が並び順に左右されないため） |

**設計の判断: 空でもよい項目を `Optional` にしない理由**

`Optional` は「メソッドの戻り値で、ないかもしれないこと」を表すために作られたもので、record の項目や引数に使うことは勧められていない（Java の設計者もそう説明している）。そこで次のようにする。

- record の項目では `null` を許し、コメントで「空なら null」と書く。
- 「探して、ないかもしれない」メソッド（`Story.location(key)` など）の戻り値は `Optional` にする。

**`DialogueEffect` を sealed interface にした理由**: `Condition`（1.5）と同じ考え方。結果の種類はこの 2 つだけと決め、会話を進める処理（モジュール 5）で `switch` を書いたとき、扱い忘れをコンパイラが見つけられるようにする。

### 3.4 `Story`

```java
public final class Story {
    public Story(List<Location> locations, List<Target> targets, List<Dialogue> dialogues,
            List<LocationExit> exits, List<Flag> flags, List<TimePhase> timePhases) { ... }

    public Optional<Location> location(String locationKey) { ... }
    public Optional<Target> target(String targetKey) { ... }
    public List<Target> targetsAt(String locationKey) { ... }
    public List<Dialogue> dialoguesOf(String targetKey) { ... }
    public Optional<LocationExit> exit(String exitKey) { ... }
    public List<LocationExit> exitsAt(String locationKey) { ... }
    public List<TimePhase> timePhases() { ... }
    public boolean hasFlag(String flagKey) { ... }
    public List<String> memos(Set<String> flagKeys) { ... }
}
```

| メソッド | 使うところ | 決まり |
|---|---|---|
| `location`、`target`、`exit` | 場面を作る、送られたキーを確かめる（基本設計 3.5） | ないキーなら `Optional.empty()` |
| `targetsAt`、`exitsAt`、`dialoguesOf` | 場面を作る、話す | ないキーなら空のリスト（エラーにしない） |
| `timePhases` | 時間帯を選ぶ | |
| `hasFlag` | プレイヤーのフラグが物語にあるかを確かめる（モジュール 4） | |
| `memos` | 手がかりの一覧（F-21） | 渡したフラグのうちメモのあるものの文を、`memo_order` の順に返す |

- 作るときに、キーから探すためのマップ（`Map<String, Location>` など）と、場所・相手ごとの一覧のマップを、一度だけ作っておく。API のたびに全部を順に探さないため。
- 同じキーが 2 つあれば、作るときに `IllegalArgumentException`（DB の主キーで防いでいるが、手で作ったときのため）。

### 3.5 `StoryLoader` と `StoryConfig`

```java
@Component
public class StoryLoader {
    public StoryLoader(JdbcClient jdbc) { ... }
    public Story load() { ... }
}

@Configuration
public class StoryConfig {
    @Bean
    public Story story(StoryLoader loader) { return loader.load(); }
}
```

**読み込みの流れ**

1. `condition_item` を全部読み、`condition_set_id` ごとに `seq` の順でまとめ、`Condition.fromDb`（1.5）で条件にする。`Map<Integer, ConditionSet>` ができる。
2. `target_route`、`call_name`、`dialogue_line`、`dialogue_effect` を全部読み、それぞれ人・会話ごとにまとめる。
3. `location`、`target`、`dialogue`、`location_exit`、`flag`、`time_phase` を読み、1・2 で作ったものと組み合わせて record にする。
4. `Story` を作る。

表ごとに 1 回ずつ、全部で 11 回問い合わせる。起動時に 1 回だけなので、回数は気にしない。

`condition_set` は読まない。番号と人が読むための `note` しかなく、番号は `condition_item` にもあるため。条件が 1 つもない組は、指定がないときと同じ `ConditionSet.ALWAYS` にする（1.6）。

**起動時に 1 回だけ読む仕組み**: `@Bean` を付けたメソッドが返したものを、Spring は起動時に 1 つだけ作り、ほかの部品が必要とするたびに同じものを渡す（シングルトン）。Spring Boot は、DB を使う部品より先に Flyway を動かすので、読み込むときには表とデータがそろっている。

**データの間違い**: 条件の値がおかしい、知らない結果の種類がある、などは、ここで例外になり、**アプリが起動しない**（1.5 と同じ「間違いは起動時に見つける」）。ほとんどの間違いは DB の制約（2.3）とモジュール 2 のテストで先に止まるので、ここは最後の砦になる。

**物語のデータが変わったとき**: 物語を直すのは、アプリを置き直すときだけ（基本設計 2.6）。置き直すとアプリが起動し直し、読み込みも行われるので、動いている途中で読み直す仕組みは作らない。

**設計の判断: Spring のキャッシュの仕組みを使わない理由**

| 案 | 内容 | 採否 |
|---|---|---|
| A. 起動時に全部読んで `@Bean` にする | 上のとおり | 採用 |
| B. Spring のキャッシュ（`@Cacheable`）で、初めて使ったときに読んで覚える | 読み込みは自然に遅らせられる | 不採用 |

B は、最初に遊んだ人だけ遅くなり、データの間違いも遊んでいる途中まで分からない。A なら、間違いは起動時に分かり、遊ぶ人はいつも同じ速さになる。

### 3.6 テストの一覧

**`StoryTest`**（DB を使わない。手で作った record で確かめる）

| No. | 確かめること | 期待 |
|---|---|---|
| 1 | `location` にあるキー / ないキー | 中身あり / `Optional.empty()` |
| 2 | `targetsAt`、`exitsAt`、`dialoguesOf` にないキー | 空のリスト |
| 3 | `memos` に、メモのあるフラグ 2 つ（順番 2、1）とメモのないフラグ 1 つ | 順番 1、2 の文の 2 つ |
| 3b | `memos` に、ばらばらの順で作ったメモ 6 つ（2 つだけだと、並べ忘れても偶然通ることがある） | 順番 1〜6 |
| 4 | 同じキーの場所を 2 つ渡して作る | `IllegalArgumentException` |
| 5 | 作ったあとで、渡したリストを書き換える | `Story` の中身は変わらない |

**`StoryLoaderTest`**（Testcontainers の DB に、モジュール 2 の物語のデータが入った状態で確かめる）

| No. | 確かめること | 期待 |
|---|---|---|
| 1 | Spring が起動時に作った `Story` を受け取れる | 受け取れる（`@Autowired`） |
| 2 | `location("home")` | 名前「主人公の家」、`home.json`、屋内 |
| 3 | `targetsAt("school")` | 親友、担任、K の席の 3 つ |
| 4 | 担任 | 現れる条件が `FlagOn("talked_to_friend")`。歩く道が 4→5→6→5 の順。呼び方が男子「くん」、女子「さん」 |
| 5 | 黒電話の最初の会話 | セリフ 3 つが `seq` の順、話す人はすべて `null`。結果は `SetFlag("decided_to_search")` |
| 6 | 母の条件のない会話 | 条件が `ConditionSet.ALWAYS` |
| 7 | `exitsAt("home")` | `home_to_school` の 1 つ。通れる条件と断りの文が入っている |
| 8 | `memos` に、3 つのフラグ全部 / 何もなし | 「K を探そう。まずは高校へ」「K は写真屋に何か預けていたらしい」の順 / 空 |
| 9 | **モジュール 1 とつなぐ**: K の席の会話を `PrioritySelector` で選ぶ（男子 / 女子） | 「北見 かれんの席だ…」/「北川 恒一の席だ…」 |
| 10 | **モジュール 1 とつなぐ**: 黒電話（フラグなし / `decided_to_search` あり）、母（1 周目 / 2 周目） | 最初の会話 / かけたあと、条件なし / 2 周目の会話 |
| 11 | **モジュール 1 とつなぐ**: 時間帯（フラグなし / `heard_photo_shop` あり） | `MORNING` / `NOON` |
| 12 | 今の物語のデータにないもの（`ending` の結果、条件が 0 個の組）を足して読む | `Ending` / `ConditionSet.ALWAYS` |
| 13 | セリフ、結果、歩く道を `seq` と逆の順で DB に入れて読む | `seq` の順 |

No. 12・13 は、テストの中で行を足して `StoryLoader.load()` を呼び直す（終わると取り消される）。

No. 9〜11 は、モジュール 1 の `PrioritySelectorTest` No. 7（写真屋の主人の例）と同じ確かめ方を、DB から読んだ本物のデータで行うもの。DB の行が正しく `ConditionSet` に変わっていなければ、ここで失敗する。

### 3.7 このモジュールで作らないもの

- セリフの `{名前}`、`{呼び方}` の置き換え、呼び方の表にない人の決まった呼び方（モジュール 5）
- 場面の JSON の形への変換（モジュール 5）
- プレイヤーのフラグが物語にあるかの確かめそのもの（モジュール 4。ここでは `hasFlag` だけを用意する）

## 4. プレイヤーの API

ブラウザごとにプレイヤーを見分け、「はじめから」と「つづきから」の土台を作る（F-01〜F-06）。
プレイヤーのデータを DB に読み書きするのも、ブラウザとやりとりするのも、このモジュールが最初になる。

### 4.1 作る範囲

| 要件 | このモジュールで作ること | あとで作ること |
|---|---|---|
| F-01 タイトル | 進み具合があるかを返す API | 画面（モジュール 6） |
| F-02 主人公の設定 | 性別と名前のチェック、保存 | 入力画面（モジュール 6） |
| F-03 識別 | 匿名 ID を作り、Cookie で覚えさせる | |
| F-04 自動セーブ | 最初の状態の保存 | 話す・移るときの保存（モジュール 5） |
| F-05 つづきから | Cookie からプレイヤーを読み出す処理 | 場面を返す `GET /api/scene`（モジュール 5） |
| F-06 やり直す | 古い進み具合を消して作り直す | 確認の画面（モジュール 6） |

`POST /api/players` は「今の場面」を返す決まり（基本設計 3.2）だが、場面を作る処理はモジュール 5 にある。
このモジュールでは **201 で中身なし**を返し、モジュール 5 で場面を足す。仮の場面を作ると、すぐ捨てるコードとテストが増えるため。

### 4.2 API

| 方法と URL | 送るもの | うまくいったとき | うまくいかないとき |
|---|---|---|---|
| `GET /api/players/me` | なし（Cookie） | 200、中身なし。Cookie の期限を延ばす | 404 `PLAYER_NOT_FOUND` |
| `POST /api/players` | `{ "gender": "female", "name": "はるか" }` | 201、中身なし。新しい ID の Cookie を付ける | 400（下の表） |

| `code` | いつ | `message` |
|---|---|---|
| `INVALID_NAME` | 名前がない、またはルールに合わない | 名前は、ひらがな・カタカナ・漢字で 1〜10 文字にしてください |
| `INVALID_GENDER` | 性別がない、または `male` / `female` でない | 性別を選んでください |
| `INVALID_REQUEST` | JSON として読めない、URL の使い方が違うなど | 送られた内容が正しくありません |
| `PLAYER_NOT_FOUND` | Cookie がない、ID の形でない、当たるプレイヤーがいない | 進み具合がありません |
| `INTERNAL_ERROR` | 思わぬ失敗（500） | サーバーで問題が起きました。少し待ってから、もう一度お試しください |

`GET /api/players/me` が名前などを返さないのは、タイトル画面が知りたいのは「あるか、ないか」だけで、状態コードで伝わるため。必要になったら足す。

### 4.3 クラスの一覧

パッケージ `io.github.quadl.snowtrace.player`

| クラス | 種類 | 役割 |
|---|---|---|
| `PlayerName` | record | ルールに合った名前。合わない値では作れない |
| `Player` | record | プレイヤー（DB の 1 人分）。フラグも持つ |
| `PlayerRepository` | クラス | `player` と `player_flag` を読み書きする SQL |
| `PlayerService` | クラス | はじめから始める、探す。トランザクションの区切り |
| `PlayerCookie` | クラス | Cookie の読み方と作り方 |
| `PlayerController` | クラス | URL と `PlayerService` をつなぐ |

パッケージ `io.github.quadl.snowtrace.error`（モジュール 5 でも使うので分ける）

| クラス | 種類 | 役割 |
|---|---|---|
| `ApiError` | record | エラーの形（`code`、`message`。基本設計 3.6） |
| `ApiException` | 例外 | 状態コードと `ApiError` を持つ。確かめで合わなかったときに投げる |
| `ApiExceptionHandler` | クラス | 例外を、決まった形の JSON に変える |

`condition.Gender` には、DB に書くための `dbValue()` を足す（今は読む向きの `fromDbValue` だけ）。

用語: **Controller** は通信の入口、**Service** はゲームの決まりと手順、**Repository** は DB の読み書きを受け持つ。分けておくと、通信の形や SQL を変えたときに、直す場所が 1 か所で済む。

### 4.4 `PlayerName`

```java
public record PlayerName(String value) {
    private static final Pattern RULE = Pattern.compile("[ぁ-ゖゝゞァ-ヺー-ヾ\\p{IsHan}]{1,10}");
}
```

- 前後の空白（全角も）は `strip()` で取ってから確かめる。日本語入力で最後に入った空白は目に見えず、断られても理由が分からないため。途中の空白は断る。
- 合わなければ `ApiException`（400、`INVALID_NAME`）。`null` も同じ。
- **型にする理由**: `String` のままだと、チェック済みかどうかが見分けられない。`PlayerName` を受け取るメソッドには、チェック済みの名前しか渡せない。

**文字の範囲を自分で書く理由**: Java に用意された分類だけで書いた場合と、実際に比べた。

| 入力 | `\p{IsHiragana}\p{IsKatakana}\p{IsHan}` | 上の `RULE` |
|---|---|---|
| ユーリ（「ー」） | 断る（**困る**） | 通す |
| ﾊﾙｶ（半角カナ） | 通す（**困る**） | 断る |
| ㋐（記号） | 通す（**困る**） | 断る |
| 佐々（「々」） | 通す | 通す |

**文字数の数え方**: 「𠮷」のように、`String.length()` では 2 と数える漢字がある。正規表現の `{1,10}` は 1 と数え、DB の `char_length` とも合う。

**Bean Validation（`@Size` などの注釈でチェックする仕組み）を使わない理由**: 部品を足す必要があるのに、チェックするのは 2 項目だけで、項目ごとに `code` を変える処理も結局自分で書くため。

### 4.5 `Player` と `PlayerRepository`

```java
public record Player(UUID id, PlayerName name, Gender gender, int currentLoop, int clearedLoop,
        String locationKey, Position position, Set<String> flags) {
    public PlayerSnapshot snapshot() { ... }   // 条件の判定（モジュール 1）に渡す形
}
```

| `PlayerRepository` のメソッド | 役割 |
|---|---|
| `UUID insert(PlayerName name, Gender gender, String locationKey, Position position)` | 1 周目、クリアなしで作り、DB が作った ID を返す |
| `Optional<Player> find(UUID id)` | フラグも含めて読む |
| `void delete(UUID id)` | 消す。いなければ何もしない。フラグは外部キーで一緒に消える |

- `find` は、プレイヤーとフラグを **1 回の SQL** で読む（フラグは `array(select ...)` で 1 列にまとめる）。話すたびに呼ぶので、往復の回数を減らす（基本設計 5.5）。
- 匿名 ID は DB の `gen_random_uuid()` で作る。122 ビットの乱数なので、推測できない（非機能要件）。

### 4.6 `PlayerService`

| メソッド | 処理 |
|---|---|
| `UUID start(Optional<UUID> oldId, PlayerName name, Gender gender)` | 古い ID があれば消し、最初の場所に新しいプレイヤーを作る。`@Transactional` で、両方できるか、両方しないかのどちらかにする |
| `Optional<Player> find(UUID id)` | 読み出し、物語に合わない値を直して返す |

**最初の場所**: 主人公の家（`home`）の (5, 4)。`PlayerService` の定数にする。マスは仮の値で、地形を作るとき（モジュール 6）に直す。

| 案 | 内容 | 採否 |
|---|---|---|
| A. Java の定数 | 1 行で済む。物語にある場所かは、テストで確かめる | 採用 |
| B. DB の表を足す | 物語のデータだけで変えられる | 不採用。1 行しか入らない表のために、表、読み込み、テストを足すことになる。始まりの場所は、物語の途中のように何度も直すものではない |

**物語に合わない値**（モジュール 2 から持ち越した項目）: 物語を直して置き直すと、保存済みのプレイヤーの場所やフラグが、物語から消えていることがある（外部キーを張っていないため。基本設計 2.6）。テストでは、公開後の本物のデータは確かめられないので、読むときに次のようにする。

| 物語にないもの | どうするか |
|---|---|
| いる場所 | 最初の場所に戻し、ログに警告を残す。進み具合（フラグ）は残るので、続きから遊べる |
| 立っているフラグ | 無いものとして扱う（`Story.hasFlag` で除く） |

どちらも DB は書き換えない。次に保存するとき（モジュール 5）に、正しい値になる。

### 4.7 `PlayerCookie`

| 項目 | 値 | 理由 |
|---|---|---|
| 名前 | `snowtrace_player` | |
| `HttpOnly`、`SameSite=Lax` | 付ける | 基本設計 3.1 |
| `Secure` | **いつも付ける** | 下の「設計の判断」 |
| `Path` | `/api` | 画面のファイルや絵を取るときには送らない |
| `Max-Age` | 400 日 | Chrome が認める一番長い期間。`GET /api/players/me` のたびに付け直すので、遊んでいる限り切れない |

ID の形でない値は「Cookie がない」のと同じに扱う。書き換えられた値で 500 を返さないため。

**設計の判断: `Secure` をいつも付ける**（基本設計 3.1 の「公開時は」から変える）
開発中の `http://localhost` でも、対象のブラウザ（最新の Chrome / Edge / Firefox）は `Secure` の Cookie を受け取る。設定で切り替えると、公開時に付け忘れるおそれがあるので、切り替え自体をなくす。このモジュールの最後に、実際のブラウザで確かめる。

**Cookie を付けるのは、DB の保存が確定したあと**にする。`PlayerService.start` が終わってから Controller で付ける。先に付けると、保存に失敗したとき、いないプレイヤーの ID を覚えさせてしまう。

### 4.8 `ApiExceptionHandler`

| 例外 | 返すもの |
|---|---|
| `ApiException` | 持っている状態コードと `ApiError` |
| Spring が出す 4xx（読めない JSON、使えない方法など） | 元の状態コードと `INVALID_REQUEST` |
| そのほかすべて | 500 と `INTERNAL_ERROR`。詳しい中身はログにだけ残し、返さない |

`ResponseEntityExceptionHandler`（Spring に用意された土台）を引き継いで作る。土台なしで「すべての例外を 500」にすると、送り方の間違い（4xx）まで 500 になるため。
プレイヤーの名前と ID は、ログに書かない。

### 4.9 テストの一覧

**`PlayerNameTest`**（DB を使わない）

| No. | 確かめること | 期待 |
|---|---|---|
| 1 | はるか、ユーリ、佐々、10 文字ちょうど、「𠮷」10 個 | 作れる |
| 2 | `null`、空、空白だけ、11 文字、「𠮷」11 個、Haru、ﾊﾙｶ、㋐、`<b>`、「は るか」 | 400 `INVALID_NAME` |
| 3 | 前後に半角・全角の空白がある「はるか」 | 「はるか」になる |

**`PlayerServiceTest`**（DB を使う）

| No. | 確かめること | 期待 |
|---|---|---|
| 1 | 始めてから探す | 名前、性別、1 周目、クリア 0、最初の場所、フラグなし |
| 2 | 古い ID を渡して始める | 新しい ID になり、古いプレイヤーとフラグは消える。**ほかのプレイヤーは残る** |
| 3 | 古い ID を渡して始め、作るところで失敗させる | 古いプレイヤーが残っている（トランザクション） |
| 4 | フラグを 2 つ立てて探す | 2 つとも読める。`snapshot()` にも入っている |
| 5 | いる場所が物語にない | 最初の場所になり、フラグは残る |
| 6 | 物語にないフラグが立っている | 除かれる |
| 7 | 最初の場所 | 物語にあり、人・物・出入口と重ならない |
| 8 | いない ID を探す | 空 |

**`PlayerControllerTest`**（MockMvc: 本物の通信をせずに、API を呼んだのと同じことをする Spring の道具）

| No. | 確かめること | 期待 |
|---|---|---|
| 1 | Cookie なしで `GET /me` | 404 `PLAYER_NOT_FOUND` |
| 2 | `POST` のあと、もらった Cookie で `GET /me` | 201 のあと 200。`GET` でも Cookie が付け直される |
| 3 | `POST` の Cookie の属性 | 4.7 の表のとおり |
| 4 | ID の形でない Cookie、当たるプレイヤーがいない ID | 404 |
| 5 | 名前が合わない / 性別が合わない、ない | 400 とそれぞれの `code`。Cookie は付かない |
| 6 | 壊れた JSON | 400 `INVALID_REQUEST` |
| 7 | Cookie を付けて、もう一度 `POST` | ID が変わり、古い Cookie では 404 |
| 8 | 使えない方法（`DELETE /api/players`） | 405（500 にならない） |
| 9 | サーバーの中で思わぬ例外 | 500 `INTERNAL_ERROR`。例外の文が入っていない |

**手動の確認**: 実際のブラウザで `http://localhost:8080` を開き、`Secure` の Cookie が保存されて、次の通信で送られるか（4.7）。手順は、実装が終わったときに示す。

| 確かめたこと | 結果（2026-12-31、Chrome / Edge、利用者が確認） |
|---|---|
| コンソールから `POST /api/players` を送る | 201 |
| 保存された Cookie `snowtrace_player` の属性 | HttpOnly、Secure、SameSite=Lax、パス /api。4.7 の表のとおり |
| 続けて `GET /api/players/me` を送る | 200（Cookie が送り返された） |

**合格。** `http://localhost` でも `Secure` の Cookie が保存され、送り返されることを確かめた（4.7 の判断のとおり）。

### 4.10 このモジュールで作らないもの

- 場面を返すこと、401 を返すこと、話す・移るときの保存（モジュール 5）
- タイトルと設定の画面（モジュール 6）
- 同時に 2 回「はじめから」が送られたときの対策。使われないプレイヤーが 1 件残るだけで、遊びには影響しない。画面側で、通信中はボタンを押せなくする（モジュール 6）
