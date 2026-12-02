import test from "node:test";
import assert from "node:assert/strict";
import worker from "../src/index.js";

test("health reports whether the AI secret and Firebase project are configured", async () => {
  const response = await worker.fetch(new Request("https://local.test/health"), {
    SILICONFLOW_API_KEY: "test-only-secret",
    SILICONFLOW_GLOBAL_API_KEY: "test-only-global-secret",
    FIREBASE_PROJECT_ID: "informationactionizer",
    SILICONFLOW_MODEL: "test-model",
    SILICONFLOW_GLOBAL_MODEL: "ByteDance-Seed/Seed-OSS-36B-Instruct",
  });
  assert.equal(response.status, 200);
  assert.deepEqual(await response.json(), {
    ok: true,
    service: "actionizer-ai-proxy",
    aiConfigured: true,
    globalAiConfigured: true,
    firebaseProjectConfigured: true,
    provider: "siliconflow-global",
    model: "ByteDance-Seed/Seed-OSS-36B-Instruct",
    fallbackModel: "test-model",
  });
});
