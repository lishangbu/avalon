package io.github.lishangbu.avalon.content.creature;

import io.github.lishangbu.avalon.content.creature.model.LearningPool;
import io.github.lishangbu.avalon.content.creature.model.LearningSource;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LearningPoolsTest {

	@Test
	void inheritanceExpandsInOrderAndBaseAdditionsReachEveryDescendant() {
		var source = new LearningSource(Map.of("幼体", new LearningPool(null, List.of("风刃", "水弹")), "成体",
				new LearningPool("幼体", List.of("逆风")), "终形", new LearningPool("成体", List.of())));
		assertEquals(List.of("风刃", "水弹", "逆风"), LearningPools.expand(source).get("终形"));
	}

	@Test
	void cyclesMissingParentsAndDuplicateInheritedSkillsHaveFieldDiagnostics() {
		for (var pools : List.of(Map.of("甲", new LearningPool("乙", List.of()), "乙", new LearningPool("甲", List.of())),
				Map.of("甲", new LearningPool("缺失", List.of())),
				Map.of("甲", new LearningPool(null, List.of("风刃")), "乙", new LearningPool("甲", List.of("风刃"))))) {
			var error = assertThrows(IllegalArgumentException.class,
					() -> LearningPools.expand(new LearningSource(pools)));
			assertTrue(error.getMessage().contains("/content/creatures/learning.json"));
			assertTrue(error.getMessage().contains("pools."));
		}
	}

}
