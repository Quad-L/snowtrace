package io.github.quadl.snowtrace.story;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 物語のデータ全部。起動時に 1 つだけ作り、あとから変わらない。 */
public final class Story {

	private final Map<String, Location> locations;
	private final Map<String, Target> targets;
	private final Map<String, LocationExit> exits;
	private final Map<String, Flag> flags;
	private final Map<String, List<Target>> targetsByLocation;
	private final Map<String, List<LocationExit>> exitsByLocation;
	private final Map<String, List<Dialogue>> dialoguesByTarget;
	private final List<TimePhase> timePhases;

	/** 同じキーが 2 つあれば例外を投げる。 */
	public Story(List<Location> locations, List<Target> targets, List<Dialogue> dialogues,
			List<LocationExit> exits, List<Flag> flags, List<TimePhase> timePhases) {
		this.locations = indexByKey(locations, Location::key);
		this.targets = indexByKey(targets, Target::key);
		this.exits = indexByKey(exits, LocationExit::key);
		this.flags = indexByKey(flags, Flag::key);
		indexByKey(dialogues, Dialogue::key); // キーでは探さないので、重なりの確かめだけ
		this.targetsByLocation = groupBy(targets, Target::locationKey);
		this.exitsByLocation = groupBy(exits, LocationExit::locationKey);
		this.dialoguesByTarget = groupBy(dialogues, Dialogue::targetKey);
		this.timePhases = List.copyOf(timePhases);
	}

	public Optional<Location> location(String locationKey) {
		return Optional.ofNullable(locations.get(locationKey));
	}

	public Optional<Target> target(String targetKey) {
		return Optional.ofNullable(targets.get(targetKey));
	}

	/** その場所の人・物。現れる条件は見ない。 */
	public List<Target> targetsAt(String locationKey) {
		return targetsByLocation.getOrDefault(locationKey, List.of());
	}

	public List<Dialogue> dialoguesOf(String targetKey) {
		return dialoguesByTarget.getOrDefault(targetKey, List.of());
	}

	public Optional<LocationExit> exit(String exitKey) {
		return Optional.ofNullable(exits.get(exitKey));
	}

	public List<LocationExit> exitsAt(String locationKey) {
		return exitsByLocation.getOrDefault(locationKey, List.of());
	}

	public List<TimePhase> timePhases() {
		return timePhases;
	}

	public boolean hasFlag(String flagKey) {
		return flags.containsKey(flagKey);
	}

	/** 渡したフラグのうち、メモのあるものの文を、決めた順番で返す。 */
	public List<String> memos(Set<String> flagKeys) {
		return flags.values().stream()
				.filter(flag -> flag.memo() != null && flagKeys.contains(flag.key()))
				.sorted(Comparator.comparing(Flag::memoOrder))
				.map(Flag::memo)
				.toList();
	}

	private static <T> Map<String, T> indexByKey(List<T> items, Function<T, String> keyOf) {
		Map<String, T> index = new HashMap<>();
		for (T item : items) {
			String key = keyOf.apply(item);
			if (index.putIfAbsent(key, item) != null) {
				throw new IllegalArgumentException("同じキーが 2 つ以上あります: " + key);
			}
		}
		return Map.copyOf(index);
	}

	private static <T> Map<String, List<T>> groupBy(List<T> items, Function<T, String> keyOf) {
		return items.stream().collect(Collectors.groupingBy(keyOf, Collectors.toUnmodifiableList()));
	}

}
