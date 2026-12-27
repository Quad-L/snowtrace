package io.github.quadl.snowtrace.story;

import java.util.List;
import java.util.Map;

import io.github.quadl.snowtrace.condition.ConditionSet;
import io.github.quadl.snowtrace.condition.Gender;

/**
 * 話しかけたり調べたりできる人・物。
 *
 * @param sprite 絵の名前。絵がない物は null
 * @param appearCondition 現れる条件
 * @param route 歩く道。歩かなければ空
 * @param callNames 主人公の性別ごとの呼び方。呼び方の表にない人は空
 */
public record Target(String key, String locationKey, TargetKind kind, String name, String sprite,
		Position position, ConditionSet appearCondition, List<Position> route, Map<Gender, String> callNames) {

	public Target {
		route = List.copyOf(route);
		callNames = Map.copyOf(callNames);
	}

}
