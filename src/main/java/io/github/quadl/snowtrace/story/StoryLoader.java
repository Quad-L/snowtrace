package io.github.quadl.snowtrace.story;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import io.github.quadl.snowtrace.condition.Condition;
import io.github.quadl.snowtrace.condition.ConditionSet;
import io.github.quadl.snowtrace.condition.Gender;

/** 物語の表をすべて読み、Story を作る。データに間違いがあれば例外を投げる。 */
@Component
public class StoryLoader {

	private final JdbcClient jdbc;

	public StoryLoader(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public Story load() {
		Map<Integer, ConditionSet> conditionSets = loadConditionSets();
		return new Story(loadLocations(), loadTargets(conditionSets), loadDialogues(conditionSets),
				loadExits(conditionSets), loadFlags(), loadTimePhases(conditionSets));
	}

	private Map<Integer, ConditionSet> loadConditionSets() {
		Map<Integer, List<Condition>> conditions = queryGrouped(
				"select condition_set_id, kind, value from condition_item order by condition_set_id, seq",
				(rs, n) -> rs.getInt("condition_set_id"),
				(rs, n) -> Condition.fromDb(rs.getString("kind"), rs.getString("value")));
		return conditions.entrySet().stream()
				.collect(Collectors.toMap(Map.Entry::getKey, entry -> new ConditionSet(entry.getValue())));
	}

	private List<Location> loadLocations() {
		return jdbc.sql("select location_key, name, map_file, outdoor from location")
				.query((rs, n) -> new Location(rs.getString("location_key"), rs.getString("name"),
						rs.getString("map_file"), rs.getBoolean("outdoor")))
				.list();
	}

	private List<Target> loadTargets(Map<Integer, ConditionSet> conditionSets) {
		Map<String, List<Position>> routes = queryGrouped(
				"select target_key, x, y from target_route order by target_key, seq",
				(rs, n) -> rs.getString("target_key"),
				(rs, n) -> position(rs, "x", "y"));
		Map<String, Map<Gender, String>> callNames = loadCallNames();
		return jdbc.sql("select target_key, location_key, kind, name, sprite, x, y, condition_set_id from target")
				.query((rs, n) -> {
					String key = rs.getString("target_key");
					return new Target(key, rs.getString("location_key"),
							TargetKind.fromDbValue(rs.getString("kind")), rs.getString("name"),
							rs.getString("sprite"), position(rs, "x", "y"), conditionSet(rs, conditionSets),
							routes.getOrDefault(key, List.of()), callNames.getOrDefault(key, Map.of()));
				})
				.list();
	}

	private Map<String, Map<Gender, String>> loadCallNames() {
		Map<String, Map<Gender, String>> callNames = new HashMap<>();
		RowCallbackHandler addRow = rs -> callNames
				.computeIfAbsent(rs.getString("target_key"), key -> new HashMap<>())
				.put(Gender.fromDbValue(rs.getString("gender")), rs.getString("suffix"));
		jdbc.sql("select target_key, gender, suffix from call_name").query(addRow);
		return callNames;
	}

	private List<Dialogue> loadDialogues(Map<Integer, ConditionSet> conditionSets) {
		Map<String, List<DialogueLine>> lines = queryGrouped(
				"select dialogue_key, speaker, body from dialogue_line order by dialogue_key, seq",
				(rs, n) -> rs.getString("dialogue_key"),
				(rs, n) -> new DialogueLine(rs.getString("speaker"), rs.getString("body")));
		Map<String, List<DialogueEffect>> effects = queryGrouped(
				"select dialogue_key, kind, value from dialogue_effect order by dialogue_key, seq",
				(rs, n) -> rs.getString("dialogue_key"),
				(rs, n) -> effect(rs.getString("kind"), rs.getString("value")));
		return jdbc.sql("select dialogue_key, target_key, priority, condition_set_id from dialogue")
				.query((rs, n) -> {
					String key = rs.getString("dialogue_key");
					return new Dialogue(key, rs.getString("target_key"), rs.getInt("priority"),
							conditionSet(rs, conditionSets), lines.getOrDefault(key, List.of()),
							effects.getOrDefault(key, List.of()));
				})
				.list();
	}

	private List<LocationExit> loadExits(Map<Integer, ConditionSet> conditionSets) {
		return jdbc.sql("""
				select exit_key, location_key, x, y, to_location_key, to_x, to_y, condition_set_id, blocked_message
				from location_exit
				""")
				.query((rs, n) -> new LocationExit(rs.getString("exit_key"), rs.getString("location_key"),
						position(rs, "x", "y"), rs.getString("to_location_key"), position(rs, "to_x", "to_y"),
						conditionSet(rs, conditionSets), rs.getString("blocked_message")))
				.list();
	}

	private List<Flag> loadFlags() {
		return jdbc.sql("select flag_key, description, memo, memo_order from flag")
				.query((rs, n) -> new Flag(rs.getString("flag_key"), rs.getString("description"),
						rs.getString("memo"), rs.getObject("memo_order", Integer.class)))
				.list();
	}

	private List<TimePhase> loadTimePhases(Map<Integer, ConditionSet> conditionSets) {
		return jdbc.sql("select phase, priority, condition_set_id from time_phase")
				.query((rs, n) -> new TimePhase(Phase.fromDbValue(rs.getString("phase")), rs.getInt("priority"),
						conditionSet(rs, conditionSets)))
				.list();
	}

	/** SQL の結果を、キーごとのリストにまとめる。リストの中は SQL の order by の順になる。 */
	private <K, V> Map<K, List<V>> queryGrouped(String sql, RowMapper<K> keyOf, RowMapper<V> valueOf) {
		Map<K, List<V>> grouped = new HashMap<>();
		RowCallbackHandler addRow = rs -> grouped
				.computeIfAbsent(keyOf.mapRow(rs, rs.getRow()), key -> new ArrayList<>())
				.add(valueOf.mapRow(rs, rs.getRow()));
		jdbc.sql(sql).query(addRow);
		return grouped;
	}

	private static ConditionSet conditionSet(ResultSet rs, Map<Integer, ConditionSet> conditionSets)
			throws SQLException {
		// getInt は空を 0 にしてしまうので、空を null で受け取れる getObject を使う
		Integer id = rs.getObject("condition_set_id", Integer.class);
		// 組の指定がないときと、組に条件が 1 つもないときは「条件なし」。ない番号は外部キーが防いでいる
		return id == null ? ConditionSet.ALWAYS : conditionSets.getOrDefault(id, ConditionSet.ALWAYS);
	}

	private static Position position(ResultSet rs, String xColumn, String yColumn) throws SQLException {
		return new Position(rs.getInt(xColumn), rs.getInt(yColumn));
	}

	private static DialogueEffect effect(String kind, String value) {
		return switch (kind) {
			case "set_flag" -> new DialogueEffect.SetFlag(value);
			case "ending" -> new DialogueEffect.Ending();
			default -> throw new IllegalArgumentException("知らない結果の種類です: " + kind);
		};
	}

}
