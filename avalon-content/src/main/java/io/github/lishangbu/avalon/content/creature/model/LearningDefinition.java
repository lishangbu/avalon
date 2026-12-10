package io.github.lishangbu.avalon.content.creature.model;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 学习池继承展开后的运行投影；磁盘编辑格式由 LearningSource 声明。
 *
 * @param pools 按物种编号索引的完整技能学习池
 */
public record LearningDefinition(Map<String, List<String>> pools) {
	public LearningDefinition {
		pools = pools.entrySet()
			.stream()
			.collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, entry -> List.copyOf(entry.getValue())));
	}
}
