package io.github.quadl.snowtrace.story;

import io.github.quadl.snowtrace.condition.ConditionSet;

/**
 * 出入口。
 *
 * @param passCondition 通れる条件
 * @param blockedMessage 通れないときに出す文。決まった断りの文を使うなら null
 */
public record LocationExit(String key, String locationKey, Position position, String toLocationKey,
		Position toPosition, ConditionSet passCondition, String blockedMessage) {
}
