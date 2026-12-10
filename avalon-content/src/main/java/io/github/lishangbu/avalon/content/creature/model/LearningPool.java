package io.github.lishangbu.avalon.content.creature.model;

import java.util.List;

/** 人工维护的学习资格增量；继承引用在目录加载时校验并展开。 */
public record LearningPool(String inherits, List<String> additions) {
	public LearningPool {
		additions = additions == null ? List.of() : List.copyOf(additions);
	}
}
