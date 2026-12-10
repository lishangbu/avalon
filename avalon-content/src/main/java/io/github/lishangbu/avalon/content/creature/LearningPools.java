package io.github.lishangbu.avalon.content.creature;

import io.github.lishangbu.avalon.content.ContentChecks;
import io.github.lishangbu.avalon.content.creature.model.LearningSource;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 启动时展开学习池继承；保留父池顺序，拒绝循环、缺失引用和重复新增技能。 */
public final class LearningPools {

	private static final String RESOURCE = "/content/creatures/learning.json";

	private LearningPools() {
	}

	public static Map<String, List<String>> expand(LearningSource source) {
		var result = new LinkedHashMap<String, List<String>>();
		for (String id : source.pools().keySet())
			resolve(id, source, result, new HashSet<>());
		return Map.copyOf(result);
	}

	private static List<String> resolve(String id, LearningSource source, Map<String, List<String>> result,
			Set<String> visiting) {
		if (result.containsKey(id))
			return result.get(id);
		var pool = source.pools().get(id);
		if (pool == null || !visiting.add(id))
			throw ContentChecks.invalid(RESOURCE, id, "pools." + id + ".inherits", id, "继承引用不存在或形成循环");
		var skills = new ArrayList<String>();
		if (pool.inherits() != null)
			skills.addAll(resolve(pool.inherits(), source, result, visiting));
		for (String skill : pool.additions()) {
			if (skills.contains(skill))
				throw ContentChecks.invalid(RESOURCE, id, "pools." + id + ".additions", skill, "新增技能重复或已从父池继承");
			skills.add(skill);
		}
		visiting.remove(id);
		var expanded = List.copyOf(skills);
		result.put(id, expanded);
		return expanded;
	}

}
