package io.github.lishangbu.avalon.content.item;

import io.github.lishangbu.avalon.content.life.LifeSkillRules;
import org.springframework.stereotype.Component;

/** 物品展示说明的统一入口；原始定义不混入派生文案。 */
@Component
public final class ItemDescriptions {

	private final ItemCatalog items;

	private final EquipmentSetCatalog sets;

	public ItemDescriptions(ItemCatalog items, EquipmentSetCatalog sets) {
		this.items = items;
		this.sets = sets;
	}

	public String description(String code) {
		var item = items.item(code);
		String text = item.description();
		if (item.recovery() != null)
			text += recovery(item.recovery().health(), item.recovery().mana());
		var tool = item.tool();
		if (tool != null)
			text += "覆盖生活技能" + LifeSkillRules.firstToolLevel(tool.tier()) + "至"
					+ LifeSkillRules.lastToolLevel(tool.tier()) + "级。";
		for (var set : sets.sets()) {
			if (!set.pieces().contains(code) && !set.weapons().contains(code))
				continue;
			text += set.name() + "：" + set.healthPieces() + "件防具增加" + set.health() + "生命，" + set.shieldPieces()
					+ "件防具使人物防御时为本人生命比例最低的出战伙伴提供等级×" + set.shieldPerLevel() + "护盾（最高" + set.shieldLevelCap() + "级）。";
			if (!set.weapons().isEmpty())
				text += "全套防具与配套武器再增加" + set.weaponHealth() + "人物生命及" + set.weaponShield() + "伙伴护盾。";
			text += "同类防御护盾取最高值。";
		}
		return text;
	}

	private static String recovery(int health, int mana) {
		return "恢复" + (health > 0 ? health + "生命" : "") + (health > 0 && mana > 0 ? "、" : "")
				+ (mana > 0 ? mana + "魔力" : "") + "。";
	}

}
