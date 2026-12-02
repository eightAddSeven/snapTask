# SnapTask

> 一款面向学习、项目与日常事务的 Android 智能任务管理应用：从图片或文字中提取待办，辅助规划执行时间，并在本地优先的基础上实现安全云同步。

![Android](https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white)
![Java](https://img.shields.io/badge/Java-11-ED8B00?logo=openjdk&logoColor=white)
![Firebase](https://img.shields.io/badge/Firebase-Auth%20%2B%20Firestore-FFCA28?logo=firebase&logoColor=black)
![Cloudflare Workers](https://img.shields.io/badge/Cloudflare-Workers-F38020?logo=cloudflare&logoColor=white)

SnapTask 将任务录入、智能解析、自动排程、提醒与跨设备同步放在同一个流程中。用户可以直接创建任务，也可以从通知截图、聊天记录或分享文本中识别任务；应用会展示解析依据和置信度，允许用户确认、纠正后再保存。

## 应用预览

| 首页与任务列表 | 日历视图 |
| --- | --- |
| ![SnapTask 首页](output/iphone15-mockups/01-home-iphone15.png) | ![SnapTask 日历](output/iphone15-mockups/02-calendar-iphone15.png) |

| 个人中心 | AI 识别与确认 |
| --- | --- |
| ![SnapTask 个人中心](output/iphone15-mockups/03-profile-iphone15.png) | ![SnapTask AI 识别](output/iphone15-mockups/04-ai-review-iphone15.png) |

## 核心功能

- **多种任务录入方式**：支持手动创建、图片 OCR、文字粘贴，以及从 Android 分享面板导入图片或文本。
- **中文离线 OCR**：使用设备端 ML Kit 中文模型识别图片，不需要先上传原图。
- **AI 任务解析**：从自然语言中提取标题、时间、地点、优先级、预计耗时、难度、提交方式和接收邮箱等字段，并支持一次识别多条待办。
- **可解释的人工确认**：显示字段置信度与原文证据，保存前可以快速修正识别结果。
- **离线自动排程**：结合优先级、截止时间、预计耗时和已有时间段自动规划执行时间，标记过期或无法按时完成的任务。
- **完整任务管理**：支持项目、标签、关键词与优先级筛选，任务编辑、完成、延期一天、删除和循环任务。
- **提醒与通知中心**：支持多个提前提醒、独立定时提醒、稍后提醒、系统公告和未读红点。
- **日历集成**：可以将任务写入 Android 系统日历。
- **离线优先与云同步**：本地数据可独立使用；登录后按 Firebase UID 隔离数据，并通过增量合并和删除墓碑进行 Firestore 同步。
- **账户体系**：支持匿名账户、匿名账户升级、邮箱密码注册与登录。

## 技术架构

```text
图片 / 分享文本 / 手动输入
          │
          ├── ML Kit 中文 OCR（设备本地）
          │
          ├── 本地规则解析（离线可用）
          │
          └── 用户同意后发送识别文字
                     │
                     ▼
            Cloudflare Worker
          Token 校验 · 限流 · 密钥托管
                     │
                     ▼
             SiliconFlow AI API

Android 客户端 ── SQLite 本地数据
       │
       └──────── Firebase Auth + Firestore
                  身份认证与云端同步
```

| 层级 | 实现 |
| --- | --- |
| Android 客户端 | Java、Android Views、Material Components |
| 本地存储 | SQLite，稳定 UUID、同步状态与删除墓碑 |
| OCR | Google ML Kit 中文文字识别（设备端模型） |
| 身份认证 | Firebase Authentication |
| 云同步 | Cloud Firestore |
| AI 代理 | Cloudflare Workers、JavaScript、`jose` |
| AI 服务 | SiliconFlow，模型可通过 Worker 环境变量配置 |
| 测试 | JUnit 4、Node.js Test Runner |

## 项目结构

```text
.
├─ app/                         Android 应用主模块
│  ├─ src/main/java/            UI、数据、AI、排程和提醒代码
│  ├─ src/main/res/             布局、主题、图片与字符串资源
│  └─ src/test/                 本地单元测试
├─ worker/                      生产使用的 Cloudflare Worker AI 代理
│  ├─ src/index.js
│  └─ test/
├─ functions/                   旧 Firebase Functions 方案，仅保留作迁移参考
├─ gradle/                      Gradle Wrapper 与版本目录
├─ design/                      应用图标设计资源
├─ output/iphone15-mockups/     README 使用的界面预览图
├─ firestore.rules              Firestore 安全规则
├─ firebase.json                Firebase CLI 配置
└─ settings.gradle.kts          Gradle 项目设置
```

> `functions/` 不再用于生产部署。Firebase Functions 的 Secret Manager 需要 Blaze 方案，当前生产 AI 代理已迁移到 `worker/`。

## 环境要求

- Android Studio（建议使用支持 AGP 9.4.1 的较新版本）
- JDK 17 或更高版本用于运行当前 Android Gradle Plugin；应用源码兼容级别为 Java 11
- Android SDK 37
- Node.js 20 或更高版本（部署和测试 Worker 时需要）
- Firebase 项目与 Firebase CLI（使用云同步时需要）
- Cloudflare 账户（使用 AI 能力时需要）
- SiliconFlow API Key（使用 AI 能力时需要）

应用最低支持 Android 7.0（API 24），目标 SDK 为 37。

## 快速开始

### 1. 克隆并打开项目

```powershell
git clone https://github.com/<你的用户名>/<仓库名>.git
cd <仓库名>
```

使用 Android Studio 打开项目根目录，等待 Gradle Sync 完成。

### 2. 配置 Firebase

1. 在 [Firebase Console](https://console.firebase.google.com/) 创建或选择项目。
2. 添加 Android 应用，包名使用 `com.example.myapplication`。如需改包名，请同时修改 `applicationId`、`namespace`、源码包路径和 Firebase 应用配置。
3. 下载 `google-services.json`，放到 `app/google-services.json`。该文件已被 Git 忽略，请勿提交自己的项目配置。
4. 在 **Authentication → Sign-in method** 中启用：
   - Anonymous
   - Email/Password
5. 创建 Cloud Firestore 数据库。
6. 在项目根目录关联 Firebase 项目并发布规则：

```powershell
npm install -g firebase-tools
firebase login
firebase use --add
firebase deploy --only firestore:rules
```

仓库中的规则只允许已认证用户访问自己的 `users/{uid}` 数据；公告集合对已认证用户只读。

### 3. 部署 Cloudflare Worker

在项目根目录执行：

```powershell
cd .\worker
npm ci
npx wrangler login
npm run deploy
npx wrangler secret put SILICONFLOW_API_KEY
cd ..
```

最后一条 Wrangler 命令会显示隐藏输入提示，请在提示中粘贴 API Key。不要把真实密钥写入命令、源码、`.env`、`wrangler.jsonc` 或聊天记录。

部署成功后会得到类似以下地址：

```text
https://actionizer-ai-proxy.<你的子域>.workers.dev
```

访问 `/health` 验证服务：

```text
https://actionizer-ai-proxy.<你的子域>.workers.dev/health
```

正常情况下会返回包含 `"ok": true` 的 JSON。更多说明见 [worker/README.md](worker/README.md)。

### 4. 配置 Android 客户端

在项目根目录的 `local.properties` 中保留 Android SDK 配置，并添加 Worker 的完整分析接口：

```properties
sdk.dir=C\:\\Users\\<你的用户名>\\AppData\\Local\\Android\\Sdk
AI_PROXY_URL=https://actionizer-ai-proxy.<你的子域>.workers.dev/analyzeTask
```

`local.properties` 只用于本机且已被 Git 忽略。修改 `AI_PROXY_URL` 后需要重新 Sync 或 Build，地址才会写入 `BuildConfig`。

如果不配置 `AI_PROXY_URL`，应用仍可使用手动录入、设备端 OCR 和本地规则提取，但云端 AI 分析不可用。

### 5. 构建和运行

Windows PowerShell：

```powershell
.\gradlew.bat assembleDebug
```

调试 APK 生成在：

```text
app/build/outputs/apk/debug/app-debug.apk
```

也可以在 Android Studio 中选择设备或模拟器后直接运行 `app` 配置。

## 测试与检查

### Android 单元测试

```powershell
.\gradlew.bat testDebugUnitTest
```

测试覆盖任务日期匹配、截止时间解析、排程、任务时间字段和成就分类等逻辑。

### Worker 检查与测试

```powershell
cd .\worker
npm ci
npm run check
npm test
cd ..
```

### Firestore 规则部署

```powershell
firebase deploy --only firestore:rules
```

请勿执行 `firebase deploy --only functions`；`functions/` 仅用于保留旧实现。

## 配置项

| 配置 | 位置 | 是否敏感 | 用途 |
| --- | --- | --- | --- |
| `AI_PROXY_URL` | 根目录 `local.properties` 或构建环境变量 | 否 | Android 调用 Worker 的公开接口 |
| `google-services.json` | `app/` | 包含项目配置，不提交 | Firebase Android 客户端配置 |
| `SILICONFLOW_API_KEY` | Cloudflare Worker Secret | **是** | 国内 SiliconFlow API 凭据 |
| `SILICONFLOW_GLOBAL_API_KEY` | Cloudflare Worker Secret，可选 | **是** | 国际版 SiliconFlow API 凭据 |
| `SILICONFLOW_GLOBAL_MODEL` | `worker/wrangler.jsonc` | 否 | 国际版首选模型 |
| `SILICONFLOW_MODEL` | `worker/wrangler.jsonc` | 否 | 国内首选模型 |
| `SILICONFLOW_FALLBACK_MODEL` | `worker/wrangler.jsonc` | 否 | 国内备用模型 |

Worker 会验证 Firebase ID Token，并按用户和来源网络进行限流。AI 服务密钥仅保存在 Cloudflare Worker Secrets 中，不会进入 APK。

## 数据与隐私

- OCR 使用打包在应用中的设备端中文模型，图片不因 OCR 自动上传。
- 只有用户同意后，识别出的文字才会发送到 Worker 进行 AI 分析。
- Worker 校验 Firebase ID Token，并验证项目、签发者、有效期和用户 ID。
- 任务默认写入本地 SQLite；登录后才按账户同步至 Firestore。
- Firestore 规则按 Firebase UID 隔离用户数据。
- AI 密钥不得放入 Android 客户端、Git 仓库或公开日志。

如果任何密钥曾经出现在命令历史、截图、APK、聊天或 Git 提交中，请立即在对应服务后台撤销并重新创建。

## 发布系统公告

部署 `firestore.rules` 后，可通过 Firebase Console 或 Admin SDK 在根集合 `announcements` 中创建公告。每条公告使用新的文档 ID，并包含：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `title` | String | 公告标题 |
| `body` | String | 公告正文 |
| `publishedAt` | Firestore Timestamp | 发布时间 |

公告对所有已认证用户（包括匿名用户）可读；Android 客户端只读，并在本机按账户保存已读状态。

## 常见问题

### Gradle Sync 提示缺少 `google-services.json`

从 Firebase Console 下载对应 Android 应用的配置文件，保存为 `app/google-services.json`，然后重新 Sync。

### AI 功能提示暂不可用

确认 `local.properties` 中的 `AI_PROXY_URL` 以 `/analyzeTask` 结尾，重新构建应用，并检查 Worker 的 `/health` 接口。

### AI 接口返回未授权

确认 Firebase Authentication 已启用 Anonymous 或 Email/Password，客户端已成功登录，且 `worker/wrangler.jsonc` 的 `FIREBASE_PROJECT_ID` 与 Android 使用的 Firebase 项目一致。

### 通知无法准时到达

Android 12 及以上需要用户允许准时提醒；Android 13 及以上还需要通知权限。系统的省电策略也可能造成延迟。

## 贡献

欢迎通过 Issue 反馈问题或提出建议。提交 Pull Request 前，请确保 Android 单元测试和 Worker 测试均通过，并避免提交本地配置、构建产物、API Key 或签名文件。

## 许可证

当前仓库尚未添加开源许可证。在许可证明确之前，代码默认保留全部权利；如计划开放复用，请先添加合适的 `LICENSE` 文件。
