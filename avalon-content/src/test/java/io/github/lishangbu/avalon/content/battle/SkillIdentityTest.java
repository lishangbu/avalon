package io.github.lishangbu.avalon.content.battle;

import io.github.lishangbu.avalon.content.ContentLoader;
import io.github.lishangbu.avalon.content.battle.model.BattleDefinition;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.ObjectNode;
import static org.junit.jupiter.api.Assertions.*;

class SkillIdentityTest {

	@Test
	void displayRenameLeavesStableIdAndEffectsUnchanged() {
		String path = "/content/battle/battle.json";
		var original = ContentLoader.read(path, BattleDefinition.class).skills().getFirst();
		var source = ContentLoader.read(path, ObjectNode.class);
		((ObjectNode) source.path("skills").get(0)).put("name", "全新的显示名称");
		ContentLoader.validate(path, withSchema(source));
		var changed = ContentLoader.convert(source, BattleDefinition.class).skills().getFirst();
		assertEquals(original.id(), changed.id());
		assertEquals(original.effects(), changed.effects());
		assertEquals("全新的显示名称", changed.name());
	}

	private ObjectNode withSchema(ObjectNode source) {
		source.put("$schema", "../schemas/battle.schema.json");
		return source;
	}

}
