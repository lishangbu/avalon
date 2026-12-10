package io.github.lishangbu.avalon.content.creature.model;

import java.util.Map;

/** 学习池的唯一磁盘格式；不接受旧版展开数组。 */
public record LearningSource(Map<String, LearningPool> pools) {
	public LearningSource {
		pools = Map.copyOf(pools);
	}
}
