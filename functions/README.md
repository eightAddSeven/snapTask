# Legacy Firebase Functions implementation

此目录只保留为迁移参考，不再用于部署。Firebase Functions 的 Secret Manager 需要 Blaze 方案，因此生产 AI 代理已经迁移到项目根目录的 `worker/`。

请勿执行 `firebase deploy --only functions` 或 `firebase functions:secrets:set`。Cloudflare Worker 的部署步骤见 `worker/README.md`；Firestore Rules 仍可单独使用免费 Firebase 项目部署：

```powershell
firebase deploy --only firestore:rules
```
