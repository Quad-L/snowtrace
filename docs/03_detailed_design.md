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
| 2 | 表の作りと物語のデータ | 本番の表と、最初は小さな物語のデータ。スパイクを片付ける | F-22, F-24 | |
| 3 | 物語のデータの読み込み | 起動時に物語のデータをメモリに読み込む | F-22 | |
| 4 | プレイヤーの API | 「はじめから」「つづきから」、Cookie、名前のチェック | F-01〜F-06 | |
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
