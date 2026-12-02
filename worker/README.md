# Cloudflare Worker AI proxy

此 Worker 取代需要 Firebase Blaze 方案的 Cloud Functions。Firebase Authentication 与 Firestore 仍继续使用免费方案；Worker 只负责验证 Firebase ID Token、限流并代替 Android 客户端调用硅基流动。

## 首次部署

在项目根目录的 PowerShell 中依次执行：

```powershell
cd .\worker
npm install
npx wrangler login
npm run deploy
npx wrangler secret put SILICONFLOW_API_KEY
```

最后一条命令会让你在隐藏输入中粘贴硅基流动密钥。不要把真实密钥直接写在命令后面，也不要写入 `wrangler.jsonc`。

部署输出会显示类似 `https://actionizer-ai-proxy.<你的子域>.workers.dev` 的地址。将完整分析接口写入项目根目录、不参与版本控制的 `local.properties`：

```properties
AI_PROXY_URL=https://actionizer-ai-proxy.<你的子域>.workers.dev/analyzeTask
```

然后重新 Sync/Build Android 项目，让 `BuildConfig.AI_PROXY_URL` 更新。无需更改 Android 网络调用代码。

## 验证

浏览器访问以下地址应返回 `{"ok":true,...}`：

```text
https://actionizer-ai-proxy.<你的子域>.workers.dev/health
```

`/analyzeTask` 必须使用 Android 登录用户的 Firebase ID Token，不能用浏览器直接调用。Worker 会验证令牌的签名、项目 ID、签发者、有效期和用户 ID，并同时按 Firebase UID（12 次/分钟）与来源网络（30 次/分钟）做近似限流。

配置 `SILICONFLOW_GLOBAL_API_KEY` 后，生产环境优先通过国际版 `ByteDance-Seed/Seed-OSS-36B-Instruct` 完成中文结构化任务分析，连接失败时回退国内版 `Qwen/Qwen3-8B`；未配置国际版时则使用国内模型。可通过 `SILICONFLOW_GLOBAL_MODEL`、`SILICONFLOW_MODEL` 与 `SILICONFLOW_FALLBACK_MODEL` 调整。接口返回 `tasks` 数组以支持一条通知拆分多个待办，并暂时保留首项 `result` 兼容旧版 APK。

## 更新与本地开发

代码更新后执行：

```powershell
cd .\worker
npm run deploy
```

若需要本地调试，在 `worker/.dev.vars` 中配置 `SILICONFLOW_API_KEY`；该文件已忽略，禁止提交。Cloudflare 线上 Secret 不会显示在代码、Wrangler 配置或 APK 中。
