<!-- ppt-master-schema: spec-lock/v1 -->
# Execution Lock

## canvas
- viewBox: 0 0 1280 720
- format: PPT 16:9

## communication
- primary_language: zh-CN
- audience: “智能终端”课程答辩教师；关注选题价值、创新性、真实完成度与技术合理性
- objective: 从真实需求出发证明SnapTask能把截图通知转化为可执行计划，使教师认可其创新闭环和技术可信度
- core_message: SnapTask让散落在聊天和通知里的任务，直接成为可执行的计划
- consumption_mode: balanced

## mode
- mode: custom
- mode_references: pyramid, narrative
- mode_behavior: 从真实通知切入，依次介绍需求、产品体验、校园场景、竞品和技术实现，最后回顾五个核心功能。

## visual_style
- visual_style: custom
- visual_style_references: swiss-minimal, editorial
- visual_style_behavior: 使用严格网格、清晰列线和少量大色块建立视觉锚点；以杂志式标题层级、细分隔线和不对称图文比例组织信息，避免平均分布的悬浮卡片。截图保持真实，阴影只用于真实设备或必要的层次分离。

## colors
- background: #F5F4F1
- secondary_bg: #E9E9E6
- primary: #202322
- accent: #C9DE7A
- secondary_accent: #B8AFD9
- body_text: #202322
- secondary_text: #6D736F
- divider: #C9CCC8

## typography
- font_family: Microsoft YaHei, Arial
- title_family: SimHei, Arial
- body_family: Microsoft YaHei, Arial
- body: 24
- title: 44
- subtitle: 32
- display: 72
- navigation: 15
- annotation: 18
- footnote: 14

## icons
- library: tabler-outline
- stroke_width: 2
- inventory: tabler-outline/camera, tabler-outline/scan, tabler-outline/brain, tabler-outline/checklist, tabler-outline/calendar, tabler-outline/clock, tabler-outline/map-pin, tabler-outline/mail, tabler-outline/refresh, tabler-outline/alert-triangle, tabler-outline/star, tabler-outline/paw, tabler-outline/database, tabler-outline/cloud, tabler-outline/shield-lock, tabler-outline/device-mobile, tabler-outline/arrow-right, tabler-outline/circle-check, tabler-outline/trophy, tabler-outline/user

## images
- app-icon: images/image1.png | source=user | crop=no-crop
- home-screen: images/image2.png | source=user | crop=no-crop
- calendar-screen: images/image3.png | source=user | crop=no-crop
- star-map-screen: images/image4.png | source=user | crop=no-crop
- star-map-detail: images/star-map-detail.png | source=slice | crop=no-crop
- p06-full: images/AI生成代办.png | source=user | crop=no-crop
- p06-header: images/p06_01_header.png | source=slice | crop=no-crop
- p06-summary: images/p06_02_summary.png | source=slice | crop=no-crop
- p06-overview: images/p06_03_overview.png | source=slice | crop=no-crop
- p06-time: images/p06_04_time.png | source=slice | crop=no-crop
- p06-place: images/p06_05_place.png | source=slice | crop=no-crop
- p06-plan: images/p06_06_plan.png | source=slice | crop=no-crop
- p06-actions: images/p06_07_actions.png | source=slice | crop=no-crop

## page_rhythm
- P01: anchor
- P02: anchor
- P03: dense
- P04: dense
- P05: anchor
- P06: anchor
- P07: dense
- P08: dense
- P09: breathing
- P10: dense
- P11: dense
- P12: anchor
- P13: anchor

## page_visualizations
- P10: table/feature_matrix

## pptx_structure
- mode: flat

## forbidden
- `mask`, `<style>`, `class`, external CSS, `<foreignObject>`, `textPath`, `@font-face`, `<animate*>`, `<set>`, `<script>` / event attributes, `<iframe>`
- HTML named entities in text; write typography as raw Unicode and escape XML reserved characters
- 手机不需要淡入的动画，直接展示，且置于ppt左侧，为后续文字展示留下空间 (user)
