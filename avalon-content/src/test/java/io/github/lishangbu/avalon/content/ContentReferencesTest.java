package io.github.lishangbu.avalon.content;

import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;
import io.github.lishangbu.avalon.content.quest.QuestDocuments;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ContentReferencesTest {

	@Test
	void structuredReferencesCompileWithoutMutatingEditorDocument() {
		var source = JsonMapper.builder().build().readTree("""
				{"requires":[{"type":"QUEST_ACCEPT","target":"起程"}],
				 "requiredFact":{"type":"QUEST","target":"第一课"}}
				""");
		var compiled = ContentReferences.compile(source);
		assertEquals("QUEST_ACCEPT:起程", compiled.path("requires").get(0).asString());
		assertEquals("QUEST:第一课", compiled.path("requiredFact").asString());
		assertTrue(source.path("requiredFact").isObject());
	}

	@Test
	void omittedTaskFieldsExpandAndOldReferencesAreRejectedAtExactField() {
		String path = "/content/quests/opening/main.json";
		ObjectNode source = (ObjectNode) ContentLoader.documents("quests").get(path).deepCopy();
		var documents = QuestDocuments.fromDocuments(Map.of(path, source));
		assertEquals("O001", documents.content().steps().getFirst().quest());
		var step = (ObjectNode) source.path("quests").get(0).path("steps").get(0);
		step.putArray("requires").add("O001");
		var error = assertThrows(IllegalArgumentException.class, () -> ContentLoader.validate(path, source));
		assertTrue(error.getMessage().contains(path));
		assertTrue(error.getMessage().contains("requires/0"));
	}

}
