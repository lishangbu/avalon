package io.github.lishangbu.avalon.content.creature.model;

/** 特性引用使用字典中的稳定编号；显示名称和说明可独立调整。 */
public record AbilityDefinition(String name, String description) {
	public AbilityDefinition {
		if (name == null || name.isBlank() || description == null || description.isBlank())
			throw new IllegalArgumentException("特性显示名和说明不能为空");
	}
}
