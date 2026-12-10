package io.github.lishangbu.avalon.content.quest;

import io.github.lishangbu.avalon.content.ContentLoader;
import io.github.lishangbu.avalon.content.ContentReferences;
import io.github.lishangbu.avalon.content.quest.model.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** 任务链是唯一编辑来源；启动时展开为运行时使用的不可变目录。 */
public record QuestDocuments(QuestContentDefinition content, QuestRulesDefinition rules,
		QuestDialoguesDefinition dialogues, Map<String, String> sources) {
	private static class Holder {

		private static final QuestDocuments VALUE = load();

	}

	public static QuestDocuments current() {
		return Holder.VALUE;
	}

	private static QuestDocuments load() {
		return fromDocuments(ContentLoader.documents("quests"));
	}

	public static QuestDocuments fromDocuments(Map<String, JsonNode> documents) {
		var steps = new ArrayList<QuestContentStep>();
		var rules = new ArrayList<QuestRule>();
		var dialogues = new LinkedHashMap<String, QuestDialogue>();
		var sources = new LinkedHashMap<String, String>();
		var tags = new ArrayList<QuestTag>();
		for (var entry : new TreeMap<>(documents).entrySet()) {
			String path = entry.getKey();
			var document = entry.getValue();
			ContentLoader.validate(path, document);
			if (path.equals("/content/quests/tags.json")) {
				for (var tag : document.path("tags"))
					tags.add(ContentLoader.convert(tag, QuestTag.class));
				continue;
			}
			for (var raw : document.path("quests")) {
				ObjectNode task = (ObjectNode) ContentReferences.compile(raw);
				var taskSteps = task.remove("steps");
				// 编辑格式按重复策略省略无关字段，运行模型在此唯一入口补齐。
				ObjectNode policy = (ObjectNode) task.path("policy");
				if (!policy.has("timezone"))
					policy.put("timezone", "UTC");
				if (!policy.has("limit"))
					policy.put("limit", 1);
				if (!policy.has("ringSize"))
					policy.put("ringSize", 1);
				if (!policy.has("retryable"))
					policy.put("retryable", false);
				if (!policy.has("ringRewards"))
					policy.putArray("ringRewards");
				var rule = ContentLoader.convert(task, QuestRule.class);
				register(sources, "quest:" + rule.id(), path);
				rules.add(rule);
				for (var rawStep : taskSteps) {
					ObjectNode step = (ObjectNode) rawStep.deepCopy();
					step.put("quest", rule.id());
					for (String field : List.of("requires", "conditions", "acceptEffects", "effects"))
						if (!step.has(field))
							step.putArray(field);
					var text = ContentLoader.convert(step.remove("conversations"), QuestDialogue.class);
					var definition = ContentLoader.convert(step, QuestContentStep.class);
					register(sources, "step:" + definition.id(), path);
					steps.add(definition);
					dialogues.put(definition.id(), text);
				}
			}
		}
		return new QuestDocuments(new QuestContentDefinition(List.copyOf(steps)),
				new QuestRulesDefinition(List.copyOf(tags), List.copyOf(rules)),
				new QuestDialoguesDefinition(dialogues), Map.copyOf(sources));
	}

	private static void register(Map<String, String> sources, String key, String path) {
		String previous = sources.putIfAbsent(key, path);
		if (previous != null)
			throw new IllegalArgumentException("重复编号 " + key + "：" + previous + "；" + path);
	}
}
