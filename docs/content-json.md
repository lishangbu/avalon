# 游戏内容 JSON 与 Schema 约定

游戏内容位于 `avalon-content/src/main/resources/content/`，按领域分目录；结构契约集中在
`content/schemas/`，公共类型位于 `common.schema.json`。任务链与副本分别共享结构 Schema。
应用配置 `application.yaml` 仍使用 YAML；数据库结构由 Hibernate 实体映射维护。

## 目录与维护边界

| 目录 | 内容 |
| --- | --- |
| world | 地点、NPC、道路与场景动作 |
| creatures | 幻兽、成长、进化、学习与采集能力 |
| items | 道具、人物装备、套装、强化与制造 |
| professions | 采集、生活制造、种植与钓鱼 |
| rules | 经验、市场与文字规则 |
| battle | 战斗、野外、训练与学院规则 |
| quests | 按区域组织的任务链，以及 tags.json 标签字典 |
| dungeons | 每个副本一份完整内容文件 |
| schemas | 共享结构约束 |

每条任务链的文件包含 quests 数组；每个任务内维护规则、policy、steps，阶段对白放在步骤的 conversations 中。
任务链同时支持现有前置与分支规则。道具和场景动作继续在所属领域维护，任务只引用编号。
每份副本文件包含 dungeon、rewards、chests，分别维护定义、奖励和宝箱，不使用模板继承。
新增任务链或副本文件后，加载器自动递归发现，不需要修改 Java 文件清单。
运行时目录提供类型化视图；同一任务链只解析一次，再投影为步骤、规则与对白目录。

## 编辑与说明

Java 目录按 `world`、`quest`、`item`、`creature`、`battle`、`life`、`text` 分包，
根包只保留共用读取器和校验工具。资源目录按内容领域组织，稳定的 id、code、name 保持不变。
JSON 是正式内容的唯一维护来源，配置直接编辑维护。

内容按“谁负责这个事实”划分，而不是每发现一种关联就增加一份配置：

物种与技能的静态描述随条目维护：原形态在 `creatures.json`，进化目标形态在 `evolution.json`，
技能在 `battle.json`，均使用必填 `description` 字段。特性说明放在 `ability-slots.json` 的
`abilities` 字典，多个物种槽位引用同一特性；启动时检查说明与槽位引用完整对应。
描述必须包含非空白字符。特性目录缺少或多出条目时，错误列出具体编号；
内存定义也检查 A/B/H 槽位完整性，并复制嵌套映射，防止调用方修改已校验内容。

| 内容 | 唯一维护位置 | 其他目录如何使用 |
| --- | --- | --- |
| 所有物品的分类、名称、说明及固有属性 | `items.json` | 配方、商店、掉落只引用物品编号 |
| 地点、NPC 名录及地点开放条件 | `opening.json` | 任务接取资格复用地图开放规则 |
| 制造材料、产物、制造地点 | `life-production.json` | 引用物品与地点编号，启动时校验 |
| 任务规则、步骤、分支、奖励及对白 | `quests/<区域>/<任务链>.json` | 场景引用任务编号 |

物品与配方、商店、掉落是不同的关系：同一物品可以有多个来源，不应把它们全部塞进物品定义。
但普通药品的恢复量、可用药品清单和带数值的说明是同一事实的不同呈现：
仅在物品的 `recovery` 中填写恢复量，清单及说明由 Java 派生，不另建药品文件或硬编码数值表。
展示说明统一调用 `ItemDescriptions.description(code)`，组合药品、料理和工具的正式数值。
`Item.description()` 只返回原始配置文本；详情接口统一调用描述服务，记录序列化不会写入派生说明。
所有物品（包括装备）统一放在 `items.json` 的一个 `items` 数组中，每项显式填写 `category` 和 `scope`。
六种分类为 MATERIAL、CONSUMABLE、TOOL、SKILL_BOOK、EQUIPMENT、TOKEN；消耗品还必须填写
`type`（POTION、FOOD、CAPTURE_BALL、SEED、BAIT、ENHANCEMENT_STONE）。分类不从编号推断。
任务标记 `task` 单独维护，仍沿用任务库存及生活用途限制；绑定状态属于库存实例。

料理和药品恢复量使用 `recovery`；工具种类、档位和报废概率使用 `tool`；
封印球等级、倍率和强化标记使用 `capture`；技能书学习技能、等级使用 `book`；
装备部位、等级、属性、品质及职业限制使用 `equipment`。
各分类只允许自己的专属字段，缺少必需字段或出现无关字段均拒绝启动。
`learning.json` 只维护物种学习池；`equipment.json` 保留商店与带售价的商品；
`life-production.json` 保留配方、生活商店商品。装备套装关系仍独立维护。

可选 `sellPrice` 是生活回收价，未填写表示不能通过生活回收出售；填写时必须为正数。
商店购买价、装备实例的来源回收价互不替代。编号、价格、绑定和堆叠规则由物品目录定义。
学院两种训练药品同样归入物品目录，使用 `scope: ACADEMY`；普通物品使用 `GENERAL`。
学院规则仅引用补给编号和数量，不再重复药效；专用补给不能发放到正式库存或用于普通战斗、采集。
料理仍只在战斗外使用，药品清单按 POTION 和场景范围筛选，不按是否有恢复字段筛选。
背包分类文字来自显式分类或消耗品子类型，不使用编号前缀。

采集普通/稀有产物、种子、作物、鱼饵和鱼种统一检查非任务物品引用，
配置错误报告引用方的文件、条目和字段，避免生活玩法误产出或消耗剧情专用物品。

`PotionRecoveryRules` 直接使用注入的 `ItemCatalog`，不再次读取物品文件，也不保存静态药效表。
`CreatureCatalog` 在构建形态时读取进化定义，学习池及进化目录复用其只读定义，
各自继续执行引用和业务校验；`evolution.json` 在这条装配链中只读取一次。

- 使用标准 JSON，不支持注释、尾随逗号、重复字段或同一文件内多个文档。
- 字段用途写在 Schema 的中文 `description` 中；补充说明写在对应 Schema 的 `$comment` 中。
- 每份内容 JSON 顶部声明相对路径 `$schema`；普通领域文件使用 `../schemas/<同名>.schema.json`，区域任务链使用 `../../schemas/quest-chain.schema.json`，副本使用 `../schemas/dungeon-bundle.schema.json`，标签使用 `../schemas/quest-tags.schema.json`。
- Schema 手工维护，不从当前数据样本或 Java 记录自动生成。增加结构字段时同步调整 Schema 与 Java 定义。
- 固定结构使用 `additionalProperties: false` 拒绝拼错字段；按物种、地点等索引的字典允许动态键，引用是否真实存在交由业务校验。
- Schema 使用 Draft 2020-12。公共属性通过相对 `$ref` 复用；领域文件不直接依赖另一个领域文件的内部结构。

## 校验与启动

### 人工编辑格式

稳定编号与显示名分开维护，中文编号合法且不随文案改名；编号禁止空白和不可见格式字符。技能填写独立 `id`、`name`，特性以稳定编号作为字典键，值为 `name`、`description`。引用始终使用编号。

任务步骤不填写 `quest`，所属任务由所在父节点确定。`policy.repeatPolicy` 决定字段：`ONCE` 不接受时区和周期次数，`DAILY`、`WEEKLY`、`RING` 显式填写 `timezone`、`limit`，只有 `RING` 填写 `ringSize`、`ringRewards`。`retryable` 缺省为 false；步骤空的 `requires`、`conditions`、`acceptEffects`、`effects` 可省略，由 `QuestDocuments` 统一补齐。地点、交付方式、目标和非空奖励等玩法声明保持显式。

任务、世界、场景和学院配置中的事实引用使用 `{"type":"QUEST_ACCEPT","target":"N011"}`；步骤依赖使用 `{"type":"STEP","target":"N011"}`。任务目标的 `code` 同样使用结构化事件引用。Schema 限制类型和目标形状，目录检查真实引用；加载器再编译为运行时事实键。编辑格式不接受旧字符串。

`learning.json` 的池为 `{"inherits":"前身编号","additions":["新增技能编号"]}`；基础池只填 additions，无新增时可省略。加载时展开继承并检查未知父池、循环和重复新增，最终学习池仍须满足物种初始技能和进化规则。

套装效果数值只在 `equipment-sets.json` 维护，物品 description 保留背景说明；`ItemDescriptions` 生成件数、生命和护盾效果文案。

1. `ContentLoader` 严格解析 JSON，拒绝重复字段和尾随内容。
2. 根据领域路径选择本地 Schema：任务链使用 quest-chain，副本使用 dungeon-bundle，标签使用 quest-tags，其他文件使用同名 Schema。检查必填字段、类型、枚举、范围和集合限制；`$schema` 必须指向选定的本地契约，不能更换为其他规则。
3. 校验通过后移除编辑器元数据 `$schema`，转换为有类型记录，再执行各 `Catalog` 的跨目录引用、唯一编号和组合规则校验。
4. 任意失败均拒绝启动。读取和 Schema 错误包含文件路径，Schema 错误同时包含具体字段路径；
   使用 `ContentChecks` 的业务校验还提供条目编号、字段和值。部分目录的业务错误使用专用文本；
   不回退空目录或默认配置。

世界、物品、任务、采集、种植、钓鱼及生活制造目录支持直接传入内存定义，
让小型规则测试跳过资源读取，同时继续执行业务校验。这些目录及料理的按编号查询使用启动时建立的索引，
列表保留配置顺序；物种列表按编号排序并在构建时固定。其他目录按各自查询契约返回。
`ContentChecks` 统一索引的重复编号检查，并提供包含文件、编号、字段和值的诊断。
通用编号校验也归 `ContentChecks`，幻兽等目录使用独立的编号校验。
生活技能身份、采集/制造类别、对应工具及两级一档规则统一由 `content.life.LifeSkillRules` 定义，
配置校验和玩法共用同一规则，数据库中的技能编号不变。
制造配方的 `minimumToolTier` 由规则派生：普通产物按配方等级派生，工具产物允许使用前一档工具。
查询响应仍提供派生后的 `minimumToolTier`，与制造命令共用目录计算。
物品与物种的必需引用缺失时抛明确配置异常；生活目录的地点错误保留引用方文件、条目和字段，
例如 `life-production.json [配方编号] locations=错误地点`，避免只报告目标目录。
战斗目录同样支持内存定义校验；技能、成长、遭遇前置、地点和野外模板错误均带内容上下文，
掉落池总权重溢出以配置错误报告。查询不存在的成长编号会明确指出 `battle.json` 的 `growth` 引用。
工具必须使用已知类型；任务物品不能作为生活制造材料、产物、工具或生活商店商品。
钓鱼内存定义检查等级、难度、熟练度、名称与地点有效性；正式文件的鱼种数量仍由 Schema 约束。
地图 `requiredFacts` 表示任选其一，`requiredFact` 仍必须满足，`closedByFact` 命中后关闭；
任务接取入口调用同一规则。

Schema 随应用资源打包，运行时仅允许从本地内容 Schema 目录读取引用。
不从玩家请求或内容中的字段选择远程 Schema，不增加热更新、快照版本或配置管理服务。
校验库使用 NetworkNT 3 的 Jackson 3 兼容版本，版本在 avalon-dependencies/pom.xml 统一管理。
依赖选择依据：[NetworkNT 官方说明](https://github.com/networknt/json-schema-validator#jackson-parser)。

## 开发验证

```bash
./mvnw -pl avalon-content -am test
./mvnw verify
```

内容模块测试扫描全部源文件并复用启动读取器；缺少 Schema 的新增文件不能通过构建。应用测试验证目录装配与业务规则，打包检查源文件与 Boot JAR 内资源的一致性。报告路径见 [工程验证](engineering-acceptance.md)。
JSON 内容格式调整不要求数据库迁移，也不提高正式等级上限。

## 设施与人物资料

`scene-actions.json` 将实际操作放在 `actions`，只读信息放在 `information`。资料包含稳定ID、地点、标题、说明、可选NPC及前置条件；只读投影按当前地点和接待资格筛选。资料ID不能被用作 `SCENE:` 目标，不配置奖励、正确答案或完成状态。

## 玩家自填文字与违禁词

`forbidden-words.json` 是唯一词表，所有用途共用一个 `words` 数组，不再按类别或字段分别维护。
当前人工整理127项，包含辱骂、色情招揽、导流交易、博彩和冒充官方用语及明确的繁体变体。
采取严格包含匹配，英文短词也可命中正常长词；允许更多误拦是当前确认的规则。

检测覆盖新注册账号、角色名、幻兽昵称、注册及登录新提交的设备标签。
密码、搜索和已保存文字的读取不进行禁词检查；登录及刷新会话不重查已保存标签。
已成功的同参数创角和改名回执可重放；改名的 `expectedName` 只确认旧状态，允许修正旧违规名字。
不得通过这一规则自动改名、封禁、处罚或扫描历史数据。

`ForbiddenWordsCatalog` 在启动时读取并规范化词表。检测副本使用NFKC和无地区大小写规则，
忽略空白、控制与格式字符、零宽、变体选择符、标点和符号（包括表情），不做拼音、谐音或相似字推断。
正常提交仍按原文字保存，各字段原有长度和字符限制继续生效。繁体不自动转简体，需要显式加词。
命中返回字段对应的通用400消息，不暴露命中词。页面保留输入；改名不扣款、不增加次数、
不消耗首次免费、不改变准备版本，也不写入回执。注册设备标签被拒绝时，账号和会话一并回滚。

修改词表和Schema后重新构建并重启应用，不提供热更新或管理接口。
缺失或空词表、非字符串、空白或规范化后为空的词条、超过80码点、重复或规范化后等价重复均拒绝启动。
Schema说明结构，目录构造器补充规范化语义校验；维护词表时无需修改数据库。
