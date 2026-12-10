package io.github.lishangbu.avalon.content;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** 将已经通过 Schema 校验的编辑条件编译为运行时事实键；运行时存储不参与编辑格式解析。 */
public final class ContentReferences {

	private static final Set<String> SINGLE = Set.of("requiredFact", "closedByFact", "code");

	private static final Set<String> MANY = Set.of("requires", "requiredFacts");

	private ContentReferences() {
	}

	public static JsonNode compile(JsonNode source) {
		JsonNode result = source.deepCopy();
		visit(result);
		return result;
	}

	private static void visit(JsonNode node) {
		if (node.isArray()) {
			node.forEach(ContentReferences::visit);
			return;
		}
		if (!(node instanceof ObjectNode object))
			return;
		List<String> fields = new ArrayList<>();
		object.propertyNames().forEach(fields::add);
		for (String field : fields) {
			JsonNode value = object.get(field);
			if (SINGLE.contains(field) && value.isObject() && value.has("type") && value.has("target"))
				object.put(field, key(value));
			else if (MANY.contains(field) && value.isArray()) {
				var array = object.putArray(field);
				for (JsonNode reference : value) {
					if (reference.isObject())
						array.add(key(reference));
					else
						array.add(reference);
				}
			}
			else
				visit(value);
		}
	}

	private static String key(JsonNode reference) {
		String type = reference.path("type").asString();
		String target = reference.path("target").asString();
		return type.equals("STEP") ? target : type + ":" + target;
	}

}
