<!-- ppt-master-schema: design-spec/v1 -->
# SnapTask 智能终端答辩 - Design Spec

## I. Project Information

| Item | Value |
| --- | --- |
| Project Name | SnapTask 智能终端答辩 |
| Canvas Format | PPT 16:9, 1280 × 720 |
| Page Count | 14 |
| Primary Language | zh-CN |
| Target Audience | “智能终端”课程答辩教师；关注选题价值、创新性、真实完成度与技术合理性 |
| Communication Intent | 从真实大学生活任务整理需求出发，逐步解释并证明 SnapTask 能把截图通知转化为可执行计划，最后以竞争优势和技术实现支撑产品可信度 |
| Desired Audience Outcome | 教师能够复述“截图输入 → AI拆分 → 结构化理解 → 自动排程 → 完成激励”的核心闭环，并认可选题价值与创新性 |
| Core Message / Ask / Action | SnapTask 让散落在聊天和通知里的任务，直接成为可执行的计划 |
| Delivery Context | 现场答辩为主，预计 8–10 分钟；同时作为课后评审材料 |
| Artifact Afterlife | 课程评审、展示留档与后续产品介绍复用 |
| Reading Mode | balanced |
| Content Strategy | 平衡重构：保留现有功能、案例和技术事实，重新组织叙事、标题和视觉重点 |
| Design Style | 方案A：产品编辑式网格 |
| AI Image Acquisition Path | not applicable |
| Generation Mode | continuous |
| Spec Refinement | disabled |
| Speaker Notes | enabled — final Stage-2 proactive policy |
| Custom Animations | enabled — explicit user instruction; Slide 06 card objects only, with the phone static |
| Narration Audio | disabled — final Stage-2 proactive policy |
| Created Date | 2026-11-24 |

## II. Canvas Specification

| Property | Value |
| --- | --- |
| Format | PPT 16:9 |
| Dimensions | 1280 × 720 |
| viewBox | `0 0 1280 720` |
| Margins | 64 px left/right; 42 px top excluding navigation; 38 px bottom |
| Content Area | 1152 × 620 px body area with a 34 px top navigation band on Slides 03–13 |

## III. Visual Theme

### Theme Style

- **Mode**: custom
- **Mode References**: pyramid, narrative
- **Mode Behavior**: 用真实通知建立情境和冲突，以结论式标题快速给出每页判断；按需求、产品回答、案例证明、竞争优势和技术可信度推进，最后回收为四项创新价值。
- **Visual style**: custom
- **Visual Style References**: swiss-minimal, editorial
- **Visual Style Behavior**: 使用严格网格、清晰列线和少量大色块建立视觉锚点；以杂志式标题层级、细分隔线和不对称图文比例组织信息，避免平均分布的悬浮卡片。截图保持真实，阴影只用于真实设备或必要的层次分离。
- **Theme**: 产品编辑式网格；真实APP截图是证据，青柠绿与雾紫只作为重点标记
- **Tone**: 清晰、可信、年轻但不过度活泼

### Color Scheme

| Role | HEX | Purpose |
| --- | --- | --- |
| Background | #F5F4F1 | 主页面暖灰白底 |
| Secondary background | #E9E9E6 | 分区、信息带与浅色对比底 |
| Primary | #202322 | 标题、核心图形和深色强调面 |
| Accent | #C9DE7A | 当前导航、关键结论和主流程节点 |
| Secondary accent | #B8AFD9 | AI、星图与次级重点 |
| Body text | #202322 | 正文与主要标签 |
| Secondary text | #6D736F | 说明、来源与注释 |
| Divider | #C9CCC8 | 规则线、表格线和导航分隔 |

## IV. Typography System

### Font Plan

| Role | Character (Reference) | Primary | English if non-English | Fallback tail |
| --- | --- | --- | --- | --- |
| Title | 强对比无衬线、紧凑 | SimHei | Arial | Arial |
| Body | 中性屏幕无衬线 | Microsoft YaHei | Arial | Arial |

- **Title stack**: SimHei, Arial
- **Body stack**: Microsoft YaHei, Arial

### Font Size Hierarchy

| Purpose | Anchor Size (px) |
| --- | ---: |
| Body | 24 |
| Title | 44 |
| Subtitle | 32 |
| Display | 72 |
| Navigation | 15 |
| Annotation | 18 |
| Footnote | 14 |

## V. Layout Principles

### Deck-wide Direction

- **Hierarchy direction**: 先读取结论式标题，再看一个主视觉证据，最后阅读必要解释或来源。
- **Composition tendency**: 以大面积截图、流程或对比作为页面主骨架，文字沿明确列线落位；避免多个同权重悬浮卡片。
- **Cross-page continuity**: Slides 03–13 顶部持续显示五段章节导航；当前章节用青柠绿标记，页面编号与短品牌字标保持固定。
- **Spacing posture**: 随页面节奏变化；案例和结论页开放，竞品与技术页适度密集。
- **Spacing anchors**: page margin 64 px; block gap 24 px; column gutter 36 px; corner radius 16 px; body leading 34 px.

## VI. Icon Usage Specification

- **Primary bundled library**: tabler-outline
- **Stroke Width**: 2

| Icon Path | Suitable Scenarios |
| --- | --- |
| tabler-outline/camera | 截图输入 |
| tabler-outline/scan | OCR识别 |
| tabler-outline/brain | AI理解 |
| tabler-outline/checklist | 待办与任务闭环 |
| tabler-outline/calendar | 日历与排程 |
| tabler-outline/clock | 时间与截止日期 |
| tabler-outline/map-pin | 地点 |
| tabler-outline/mail | 邮箱与通知 |
| tabler-outline/refresh | 动态重排 |
| tabler-outline/alert-triangle | 风险与不可按时完成 |
| tabler-outline/star | 星图与完成反馈 |
| tabler-outline/paw | 小狗伙伴 |
| tabler-outline/database | SQLite与数据层 |
| tabler-outline/cloud | 云同步 |
| tabler-outline/shield-lock | 密钥与隐私 |
| tabler-outline/device-mobile | Android端 |
| tabler-outline/arrow-right | 流程方向 |
| tabler-outline/circle-check | 完成与确认 |
| tabler-outline/trophy | 成就激励 |
| tabler-outline/user | 用户与负责人 |

## VII. Visualization Reference List

| Page | Family | Template | Usage |
| --- | --- | --- | --- |
| P08 | chart | gantt_chart | 对比新增高优先级任务前后的日程占用与重排结果 |
| P11 | table | feature_matrix | 对比竞品与SnapTask在输入、理解、排程和校园语义方面的能力 |

## VIII. Image Resource List

| Filename | Dimensions | Ratio | Purpose | Type | Image pattern | Crop Policy | Acquire Via | Status | Reference | text_policy | page_role |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| image1.png | 192 × 192 | 1.00 | APP图标 | Brand asset | 封面与结束页作为单一品牌锚点 | no-crop | user | Existing | Imported from source deck | none | local |
| image2.png | 887 × 1774 | 0.50 | 首页真实界面 | Product screenshot | 设备画面与简短说明组成主次对照 | no-crop | user | Existing | Imported from source deck | embedded | local |
| image3.png | 850 × 1850 | 0.46 | 日历真实界面 | Product screenshot | 与首页并列但保持一主一次 | no-crop | user | Existing | Imported from source deck | embedded | local |
| image4.png | 848 × 1854 | 0.46 | 星图真实界面 | Product screenshot | 大比例界面截图配合右侧机制说明 | no-crop | user | Existing | Imported from source deck | embedded | local |
| AI生成代办.png | 856 × 1836 | 0.47 | Slide 06完整案例手机图 | Product screenshot | 手机固定在左，右侧留出案例解释 | no-crop | user | Existing | User-provided authoritative screenshot | embedded | hero_page |
| p06_01_header.png | 660 × 148 | 4.46 | Slide 06动画标题裁片 | Derived screenshot slice | 在原图精确坐标复原 | no-crop | slice | generated | Derived from AI生成代办.png; crop=(98,248,660,148) | embedded | local |
| p06_02_summary.png | 592 × 238 | 2.49 | Slide 06动画拆分摘要裁片 | Derived screenshot slice | 在原图精确坐标复原 | no-crop | slice | generated | Derived from AI生成代办.png; crop=(132,395,592,238) | embedded | local |
| p06_03_overview.png | 590 × 288 | 2.05 | Slide 06动画任务概览裁片 | Derived screenshot slice | 在原图精确坐标复原 | no-crop | slice | generated | Derived from AI生成代办.png; crop=(134,662,590,288) | embedded | local |
| p06_04_time.png | 590 × 148 | 3.99 | Slide 06动画时间裁片 | Derived screenshot slice | 在原图精确坐标复原 | no-crop | slice | generated | Derived from AI生成代办.png; crop=(134,964,590,148) | embedded | local |
| p06_05_place.png | 590 × 148 | 3.99 | Slide 06动画地点裁片 | Derived screenshot slice | 在原图精确坐标复原 | no-crop | slice | generated | Derived from AI生成代办.png; crop=(134,1127,590,148) | embedded | local |
| p06_06_plan.png | 590 × 184 | 3.21 | Slide 06动画执行计划裁片 | Derived screenshot slice | 在原图精确坐标复原 | no-crop | slice | generated | Derived from AI生成代办.png; crop=(134,1290,590,184) | embedded | local |
| p06_07_actions.png | 590 × 180 | 3.28 | Slide 06动画确认区裁片 | Derived screenshot slice | 在原图精确坐标复原 | no-crop | slice | generated | Derived from AI生成代办.png; crop=(134,1474,590,180) | embedded | local |

## IX. Content Outline

### Part 1: 需求洞察

#### Slide 01 - 封面

- **Audience move**: 尚未形成产品印象 → 记住SnapTask名称、核心承诺与作者信息
- **Relationships**: APP名称、图标、宣传语与个人信息共同构成项目身份；宣传语解释产品名称
- **Composition**: 图标作为右侧唯一大视觉，左侧以大标题和一句核心承诺建立进入点
- **Title**: SnapTask
- **Core message**: 让通知中的任务，直接成为可执行的计划
- **Content**: 截图生成待办，智能安排时间 · 姓名白佳琪 / 学号20241000547 / 班级197241 / 指导教师杨林权 / 课程智能终端 / 中国地质大学（武汉）计算机与人工智能学院
- **Cover impact**: “截图生成待办，智能安排时间”作为绑定钩子；APP图标形成唯一品牌焦点

#### Slide 02 - 目录

- **Audience move**: 只知道产品名称 → 理解答辩将沿需求、体验、场景、竞争、技术推进
- **Relationships**: 五个章节按论证顺序前后依赖
- **Composition**: 一条横向章节轨道贯穿页面，章节编号与一句问题提示对应
- **Title**: 从真实需求，到完整任务闭环
- **Core message**: 本次答辩先回答为什么做，再证明如何做与为什么有竞争力
- **Content**: 01需求洞察 · 02核心体验 · 03场景设计 · 04竞争优势 · 05技术实现

#### Slide 03 - 需求背景

- **Audience move**: 把任务整理视为小麻烦 → 意识到通知到行动之间存在真实信息转换成本
- **Relationships**: 通知入口分散导致阅读、提炼、记录和安排四段额外劳动
- **Composition**: 左侧真实通知片段作为起点，右侧用纵向动作链表现负担，结论横跨底部
- **Title**: 真正耗时的不是完成任务，而是把通知整理成计划
- **Core message**: 用户缺少的不是另一张清单，而是把通知转成行动的过程
- **Content**: 课程群 / 学习平台 / 邮件中的任务 · 阅读 → 提炼 → 记录 → 安排 · 容易遗漏任务数量、时间、地点和提交要求

#### Slide 04 - 用户与痛点

- **Audience move**: 认为问题只属于个别学生 → 看见大学生核心场景及职场扩展价值
- **Relationships**: 大学生与职场人共享碎片化通知痛点，但任务语义与执行重点不同
- **Composition**: 大学生占据主视觉区域，职场人作为右侧扩展列；中间以传统待办的空白表单形成对比
- **Title**: 任务入口已经改变，传统待办仍要求手动录入
- **Core message**: 当任务主要来自聊天和邮件时，手工总结已经成为待办工具的第一道门槛
- **Content**: 大学生：课程群、学习通、雨课堂、QQ、邮件 · 职场人：上司消息、邮件、会议记录 · 共同痛点：任务多且杂、容易漏、难以排序

### Part 2: 核心体验

#### Slide 05 - 产品方案与主要页面

- **Audience move**: 只知道痛点 → 理解SnapTask从输入到完成反馈的完整闭环
- **Relationships**: 截图或文本、OCR、AI理解、用户确认、自动排程、完成星图按执行顺序连接；首页与日历承接排程结果
- **Composition**: 上半部分用连续流程作为骨架，下半部分以首页主截图和日历次截图证明产品已落地
- **Title**: SnapTask把“阅读通知”缩短为“一次确认”
- **Core message**: 用户不再从空白表单开始，而是从AI已经整理好的任务开始确认
- **Content**: 截图或文本 → 本地OCR → AI理解 → 用户确认 → 自动排程 → 完成星图 · 首页按优先级和风险执行 · 日历按日期查看安排
- **Images**: image2.png与image3.png构成主次设备视图，均完整展示、不裁切

#### Slide 06 - AI生成待办案例

- **Audience move**: 理解概念但缺乏证据 → 亲眼看见一张截图如何组装为两个可执行任务
- **Relationships**: 标题、拆分摘要、任务概览、时间、地点、执行计划和确认区从上到下构成一个完整确认流程
- **Composition (binding)**: 手机从开始直接固定在PPT左侧且无入场动画；七个原图裁片统一从右侧依次滑入并在原坐标复原；最后右侧说明文字进入。动画完成后的手机完整画面必须与AI生成代办.png一致。
- **Title**: 一张截图，生成两个可执行待办
- **Core message**: AI先拆分并补全任务，用户确认后一次写入
- **Content**: 一次识别多个行动项 · 保留时间、地点和提交要求 · 写入前由用户统一确认 · 从“记录信息”升级为“理解任务”
- **Images**: AI生成代办.png作为权威最终状态；p06_01_header.png至p06_07_actions.png按原图顺序和位置复原
- **Motion suggestion**: 手机始终静止；七个裁片按页面内部从上到下的语义顺序统一从右侧进入，右侧解释最后进入

#### Slide 07 - AI任务理解

- **Audience move**: 把AI能力理解为OCR → 理解结构化语义、证据保留与不确定信息处理
- **Relationships**: 原始通知是证据源；任务数量、时间、提交渠道、核心提醒和执行判断均由其派生
- **Composition**: 中间原始通知形成证据脊柱，两侧分别展示可提取字段和执行判断
- **Title**: AI不只提取标题，而是补全执行所需信息
- **Core message**: 识别结果保留任务执行需要的关键字段，并对缺失信息保持待确认
- **Content**: 多任务拆分 · 固定时段/截止时间/时间待定 · 学习通/QQ/雨课堂/线上系统 · 邮箱/负责人/地点/材料 · 预计耗时/难度/优先级/可完成性

#### Slide 08 - 自动排程与动态重排

- **Audience move**: 认为排程只是排序 → 理解固定时段避让、弹性任务放置与风险判断
- **Relationships**: 用户优先级、截止时间、难度和所需时间共同决定任务位置；新增高优先级任务触发剩余任务重排
- **Composition**: 新任务加入前后共享同一时间轴，变化区间用强调色连接；右侧给出判定规则
- **Title**: 排程不是排序，而是计算“什么时候做得完”
- **Core message**: 固定任务先占用时间，弹性任务寻找可执行区间，并在变化后自动重算
- **Content**: 固定实验课不可移动 · 用户优先级优先 · 参考截止时间、难度和时长 · 延期或新增任务自动重排 · 标记已过期或无法按时完成
- **Visualization**: `schedule-reflow` — 两组任务在时间轴上的占用区间和位置变化
- **Native-ready**: schedule-reflow=no
- **Data class: scenario**: 日程中的任务起止区间用于说明自动重排机制，不代表真实用户统计数据

### Part 3: 场景设计

#### Slide 09 - 大学校园场景

- **Audience move**: 认为所有通知可套同一模板 → 理解场景化提示词和字段优先级的价值
- **Relationships**: 作业、实验课、材料申报和邮件分别对应不同识别重点与生成结果
- **Composition**: 四类场景围绕一个“通知→任务”中心关系展开，实验课案例占据最大视觉权重
- **Title**: 不同通知，需要不同的任务理解方式
- **Core message**: 面向大学生活建立场景规则，才能让识别结果真正可执行
- **Content**: 作业识别学习通/QQ/雨课堂 · 实验课识别四次不同上机时间和统一地点 · 材料申报拆分线上申请与纸质提交 · 邮件提取接收邮箱、附件和负责人

#### Slide 10 - 完成星图

- **Audience move**: 把完成状态视为勾选结束 → 看见长期激励与个人成果可视化
- **Relationships**: 任务类型决定小狗伙伴，任务难度影响星光，完成数量匹配星座点位，点击伙伴回看任务详情
- **Composition**: 星图截图作为左侧大证据，右侧以四段机制解释“为什么它能激励”
- **Title**: 每次完成任务，都在个人星图中留下痕迹
- **Core message**: 完成记录被转化为可探索、可收藏的成长反馈，而不是简单累计数字
- **Content**: 不同任务类型对应小狗伙伴 · 难度越高星光越醒目 · 数量匹配时形成真实星座 · 点击小狗查看任务详情与完成时间
- **Images**: image4.png完整展示星图界面，不裁切

### Part 4: 竞争优势

#### Slide 11 - 竞品与产品定位

- **Audience move**: 认为截图识别本身就是创新 → 理解真正差异来自校园语义和后续执行闭环
- **Relationships**: 五个产品按输入、理解、执行与校园语义维度比较；SnapTask的优势来自多个能力连续连接
- **Composition**: 以对比矩阵为页面主体，SnapTask列使用强调底色；底部用一句结论收束
- **Title**: 优势不在截图识别，而在从通知到执行的闭环
- **Core message**: SnapTask的差异是理解通知中的行动要求，并继续完成排程、风险判断和激励
- **Content**: Todoist通用任务与AI连接 · TickTick日历/专注/习惯 · Microsoft To Do轻量清单 · Notion AI知识库与数据库 · SnapTask多任务理解/校园语义/排程/风险判断
- **Visualization**: `competitor-feature-matrix` — 产品×能力的支持、部分支持和非核心状态
- **Native-ready**: competitor-feature-matrix=yes
- **Hyperlinks**: Todoist AI Tools https://www.todoist.com/ai-tools · TickTick Features https://ticktick.com/features · Microsoft To Do https://www.microsoft.com/en-us/microsoft-365/microsoft-to-do-list-app · Notion AI FAQ https://www.notion.com/help/notion-ai-faqs

### Part 5: 技术实现与总结

#### Slide 12 - 技术架构

- **Audience move**: 认可产品体验但不确定可实现性 → 理解本地确定性能力与远程LLM的职责边界
- **Relationships**: 交互层调用智能处理层，结构化结果进入调度层，再由数据与云服务持久化；隐私和离线策略横跨各层
- **Composition**: 四层架构形成一条垂直主链，右侧用两条工程原则突出隐私与可靠性
- **Title**: 复杂语义交给LLM，可靠执行留在本地
- **Core message**: 模型负责理解，确定性引擎负责排程和数据可靠性
- **Content**: Android原生界面/Java 11/XML/Material · ML Kit中文OCR/远程LLM/结构化JSON · 优先级排序/固定时段避让/自动重排/到期提醒 · SQLite/Firebase Auth/Firestore · Cloudflare Worker保护API密钥 · 离线先保存后同步

#### Slide 13 - 创新总结

- **Audience move**: 记住多个功能点但缺少整体判断 → 用四次跨越形成清晰答辩结论
- **Relationships**: 四项跨越分别覆盖输入、理解、执行和激励，组合为完整闭环
- **Composition**: 四个大编号沿一条连续路径展开，最后汇聚到中心产品承诺
- **Title**: SnapTask完成了四次关键跨越
- **Core message**: 产品创新来自连续改变任务的输入、理解、安排和反馈方式
- **Content**: 手动录入→截图生成 · 信息提取→任务理解 · 静态清单→动态排程 · 完成数字→星图激励

#### Slide 14 - 结束页

- **Audience move**: 完成信息接收 → 带着一句可复述的价值判断进入问答
- **Relationships**: APP图标、核心承诺和Q&A共同完成品牌回收
- **Composition**: 大号核心承诺与APP图标形成简洁结束画面，个人信息低调保留
- **Title**: 让每一条通知，都有明确的下一步
- **Core message**: SnapTask让通知中的任务直接成为可执行计划
- **Content**: 截图快速录入 · AI场景理解 · 自动安排执行 · 星图持续激励 · Q&A
- **Closing impact**: “让每一条通知，都有明确的下一步”作为绑定收束句；不使用信息空洞的单独“谢谢”页
- **Images**: image1.png作为结束页品牌锚点

## X. Speaker Notes Requirements

- **Generation**: enabled
- **Filename**: match each SVG filename under `notes/`
- **Content**: 基于源PPT事实与本设计规范撰写；补充讲解、转场和竞争表述边界，不在备注中添加未经来源支持的数据
- **Total duration**: 8–10 minutes
- **Notes style**: conversational, conclusion-led, suitable for a university course defense
- **Presentation purpose**: 从真实需求出发，证明SnapTask的创新闭环、场景价值与技术可信度
