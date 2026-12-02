"use strict";

const {onRequest} = require("firebase-functions/v2/https");
const {defineSecret, defineString} = require("firebase-functions/params");
const {initializeApp} = require("firebase-admin/app");
const {getAuth} = require("firebase-admin/auth");
const {getFirestore, FieldValue} = require("firebase-admin/firestore");

initializeApp();

const SILICONFLOW_API_KEY = defineSecret("SILICONFLOW_API_KEY");
const SILICONFLOW_MODEL = defineString("SILICONFLOW_MODEL", {
  default: "Qwen/Qwen3.6-27B",
});

const MAX_TEXT_LENGTH = 12000;
const MAX_REQUESTS_PER_DAY = 120;
const MIN_INTERVAL_MS = 2500;

exports.analyzeTask = onRequest({
  region: "asia-east1",
  timeoutSeconds: 60,
  memory: "256MiB",
  secrets: [SILICONFLOW_API_KEY],
}, async (request, response) => {
  response.set("Cache-Control", "no-store");
  if (request.method !== "POST") {
    response.status(405).json({error: "method_not_allowed"});
    return;
  }

  try {
    const token = readBearerToken(request.get("Authorization"));
    const decoded = await getAuth().verifyIdToken(token, true);
    await enforceRateLimit(decoded.uid);

    const recognizedText = cleanText(request.body && request.body.recognizedText);
    if (!recognizedText) {
      response.status(400).json({error: "empty_text"});
      return;
    }
    if (recognizedText.length > MAX_TEXT_LENGTH) {
      response.status(413).json({error: "text_too_long"});
      return;
    }

    const currentDateTime = cleanText(request.body.currentDateTime) || new Date().toISOString();
    const result = await callSiliconFlow(recognizedText, currentDateTime);
    response.status(200).json({result});
  } catch (error) {
    console.error("analyzeTask failed", safeError(error));
    const status = error && error.httpStatus ? error.httpStatus : 500;
    response.status(status).json({
      error: status === 429 ? "rate_limited" : "analysis_failed",
    });
  }
});

async function enforceRateLimit(uid) {
  const db = getFirestore();
  const dateKey = new Date().toISOString().slice(0, 10);
  const ref = db.doc(`users/${uid}/private/aiUsage`);
  await db.runTransaction(async (transaction) => {
    const snapshot = await transaction.get(ref);
    const data = snapshot.exists ? snapshot.data() : {};
    const now = Date.now();
    const count = data.dateKey === dateKey ? Number(data.count || 0) : 0;
    const lastRequestAt = Number(data.lastRequestAt || 0);
    if (now - lastRequestAt < MIN_INTERVAL_MS || count >= MAX_REQUESTS_PER_DAY) {
      const error = new Error("rate_limited");
      error.httpStatus = 429;
      throw error;
    }
    transaction.set(ref, {
      dateKey,
      count: count + 1,
      lastRequestAt: now,
      updatedAt: FieldValue.serverTimestamp(),
    }, {merge: true});
  });
}

async function callSiliconFlow(recognizedText, currentDateTime) {
  const systemPrompt = [
    "你是待办信息提炼器。请从 OCR 文本中理解真正需要执行的事项，忽略转发标记、群聊寒暄、报名方式和无关说明。",
    "必须只输出 JSON，不得输出 Markdown。title 是20个汉字以内、动宾结构且可直接放进待办卡片的概要；location 保留精确地点。",
    "时间规则：明确起止时间为 range；只有截止/截至/前提交/报名截止等结束时刻为 deadline，此时 startTime 为当前时间、endTime 为截止时刻，不能描述成活动持续时间；单一发生时刻为 point；无时间为 unknown。",
    "所有非空时间统一输出 yyyy-MM-dd HH:mm；原文缺少年份时结合当前时间推断最近的合理日期。",
    "eventEvidence、timeEvidence、locationEvidence 必须复制 OCR 原文中支持结论的连续片段，找不到返回空字符串。",
    "eventConfidence、timeConfidence、locationConfidence 返回0到1之间的小数，表示字段可信度。",
    `当前时间是 ${currentDateTime}，时区为 Asia/Shanghai。`,
  ].join("");
  const userPrompt = [
    "请严格返回字段：title、timeType、startTime、endTime、displayTime、location、",
    "eventEvidence、timeEvidence、locationEvidence、eventConfidence、timeConfidence、locationConfidence。\n\n",
    "OCR 原文：\n",
    recognizedText,
  ].join("");

  const upstream = await fetch("https://api.siliconflow.cn/v1/chat/completions", {
    method: "POST",
    headers: {
      "Authorization": `Bearer ${SILICONFLOW_API_KEY.value()}`,
      "Content-Type": "application/json",
      "Accept": "application/json",
    },
    body: JSON.stringify({
      model: SILICONFLOW_MODEL.value(),
      messages: [
        {role: "system", content: systemPrompt},
        {role: "user", content: userPrompt},
      ],
      stream: false,
      enable_thinking: false,
      temperature: 0.1,
      max_tokens: 520,
      response_format: {type: "json_object"},
    }),
  });
  const raw = await upstream.text();
  if (!upstream.ok) {
    console.error("SiliconFlow upstream", upstream.status, raw.slice(0, 240));
    const error = new Error("upstream_failed");
    error.httpStatus = 502;
    throw error;
  }
  const payload = JSON.parse(raw);
  const content = payload.choices && payload.choices[0] && payload.choices[0].message
    ? String(payload.choices[0].message.content || "")
    : "";
  const start = content.indexOf("{");
  const end = content.lastIndexOf("}");
  if (start < 0 || end <= start) throw new Error("invalid_model_json");
  return JSON.parse(content.slice(start, end + 1));
}

function readBearerToken(header) {
  const match = /^Bearer\s+(.+)$/i.exec(String(header || ""));
  if (!match) {
    const error = new Error("unauthorized");
    error.httpStatus = 401;
    throw error;
  }
  return match[1];
}

function cleanText(value) {
  return typeof value === "string" ? value.trim() : "";
}

function safeError(error) {
  return {
    name: error && error.name,
    message: error && error.message,
    status: error && error.httpStatus,
  };
}
