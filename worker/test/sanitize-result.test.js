import test from "node:test";
import assert from "node:assert/strict";
import {readModelContent, sanitizeAnalysis, sanitizeResult} from "../src/index.js";

function result(overrides = {}) {
  return sanitizeResult({
    title: "提交报名材料",
    timeType: "unknown",
    startTime: "",
    endTime: "",
    displayTime: "",
    location: "",
    eventEvidence: "提交报名材料",
    timeEvidence: "",
    locationEvidence: "",
    eventConfidence: 0.9,
    timeConfidence: 0.8,
    locationConfidence: 0.2,
    ...overrides,
  });
}

test("normalizes model casing and surrounding whitespace", () => {
  const actual = result({
    timeType: " Deadline ",
    startTime: "2026-11-01 12:00",
    endTime: "2026-11-02 18:00",
  });
  assert.equal(actual.timeType, "deadline");
});

test("recovers a deadline from evidence when model timeType drifts", () => {
  const actual = result({
    timeType: "未知",
    startTime: "2026-11-01 12:00",
    endTime: "2026-11-02 18:00",
    timeEvidence: "请于11月2日18:00前提交",
  });
  assert.equal(actual.timeType, "deadline");
});

test("recovers point and range types from returned timestamps", () => {
  assert.equal(result({endTime: "2026-11-02 18:00"}).timeType, "point");
  assert.equal(result({
    startTime: "2026-11-02 18:00",
    endTime: "2026-11-02 20:00",
  }).timeType, "range");
});

test("keeps unknown only when no usable timestamp exists", () => {
  assert.equal(result().timeType, "unknown");
});

test("sanitizes planning fields and preserves an evidenced submission email", () => {
  const actual = result({
    estimatedDurationMinutes: 900,
    difficulty: "hard",
    priority: "high",
    feasibility: "at_risk",
    submissionEmail: "Submit@Example.edu",
    emailEvidence: "请发送至 Submit@Example.edu 完成提交",
  });
  assert.equal(actual.estimatedDurationMinutes, 720);
  assert.equal(actual.difficulty, "hard");
  assert.equal(actual.priority, "high");
  assert.equal(actual.feasibility, "at_risk");
  assert.equal(actual.submissionEmail, "submit@example.edu");
});

test("drops hallucinated or unevidenced submission email", () => {
  const actual = result({
    submissionEmail: "made-up@example.com",
    emailEvidence: "原文没有邮箱",
  });
  assert.equal(actual.submissionEmail, "");
  assert.equal(actual.emailEvidence, "");
});

test("preserves all four lab sessions and removes exact duplicates", () => {
  const dates = ["16", "18", "23", "25"];
  const sessions = dates.map((day, index) => ({
    title: `完成软件测试第${index + 1}次上机`,
    timeType: "range",
    startTime: `2026-11-${day} 14:00`,
    endTime: `2026-11-${day} 17:00`,
    location: "计算机学院116机房",
  }));
  const actual = sanitizeAnalysis({tasks: [sessions[0], ...sessions, sessions[3]]});
  assert.equal(actual.length, 4);
  assert.equal(actual[3].startTime, "2026-11-25 14:00");
});

test("uses an evidenced submission platform as the online location", () => {
  const actual = result({
    sceneType: "assignment",
    submissionPlatform: "学习通",
    location: "",
    locationEvidence: "请在学习通提交作业",
  });
  assert.equal(actual.location, "线上 · 学习通");
  assert.equal(actual.submissionPlatform, "学习通");
});

test("reassembles streamed SiliconFlow JSON content", async () => {
  const stream = [
    'data: {"choices":[{"delta":{"content":"{\\\"tasks\\\":["}}]}',
    'data: {"choices":[{"delta":{"content":"{\\\"title\\\":\\\"完成上机\\\"}"}}]}',
    'data: {"choices":[{"delta":{"content":"]}"}}]}',
    "data: [DONE]",
  ].join("\n");
  const response = new Response(stream, {
    headers: {"Content-Type": "text/event-stream; charset=utf-8"},
  });
  assert.equal(await readModelContent(response), '{"tasks":[{"title":"完成上机"}]}');
});
