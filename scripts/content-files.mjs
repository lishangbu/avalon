import fs from 'node:fs';
import path from 'node:path';
export const contentDirectory = path.resolve(import.meta.dirname, '../avalon-content/src/main/resources/content');
export function readContent(relativePath) {
  return compileReferences(JSON.parse(fs.readFileSync(path.join(contentDirectory, relativePath), 'utf8')));
}
// 离线分析消费与 Java 加载器一致的运行投影，磁盘文件只使用结构化引用。
function compileReferences(value, field) {
  if (Array.isArray(value)) return value.map(item => compileReferences(item, field));
  if (!value || typeof value !== 'object') return value;
  if (['requires', 'requiredFacts', 'requiredFact', 'closedByFact', 'code'].includes(field)
      && typeof value.type === 'string' && typeof value.target === 'string')
    return value.type === 'STEP' ? value.target : `${value.type}:${value.target}`;
  return Object.fromEntries(Object.entries(value).map(([key, item]) => [key, compileReferences(item, key)]));
}
export function contentFiles(directory) {
  return fs.readdirSync(path.join(contentDirectory, directory), { recursive: true })
    .filter(file => file.endsWith('.json')).sort().map(file => path.posix.join(directory, file.replaceAll('\\', '/')));
}
export function storyContent() {
  const quests = contentFiles('quests').filter(file => file !== 'quests/tags.json')
    .flatMap(file => readContent(file).quests);
  return { quests: quests.map(({ steps, ...rule }) => ({...rule, policy: {
      timezone: 'UTC', limit: 1, ringSize: 1, retryable: false, ringRewards: [], ...rule.policy,
    }})),
    steps: quests.flatMap(quest => quest.steps.map(({ conversations, ...step }) => ({
      requires: [], conditions: [], acceptEffects: [], effects: [], ...step, quest: quest.id,
    }))),
    dialogues: Object.fromEntries(quests.flatMap(quest => quest.steps.map(step => [step.id, step.conversations]))) };
}
