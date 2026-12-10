import test from 'node:test';
import assert from 'node:assert/strict';
import {readContent, storyContent} from './content-files.mjs';

test('离线工具展开结构化引用和父任务归属', () => {
  const {quests, steps} = storyContent();
  assert.equal(quests.length, 300);
  const first = steps.find(step => step.id === 'O001');
  assert.equal(first.quest, 'O001');
  assert.deepEqual(first.requires, []);
  assert.equal(first.objectives[0].code, 'VISIT:PET_CENTER');
  const action = readContent('world/scene-actions.json').actions.find(action => action.id === 'N011_RECOVER');
  assert.deepEqual(action.requires, ['QUEST_ACCEPT:N011', 'VICTORY:NOM_YARD_PATROL']);
});
