# Agent Demo

基于 Spring Boot 4.1 + 阿里云百炼 (DashScope) API 的 AI Agent 框架，实现 ReAct 模式的工具调用与多会话管理。

## 1. 运行方式

**环境要求**: Java 17+, Maven（项目自带 mvnw wrapper）

```bash
# 1. 配置百炼 API Key
# 编辑 src/main/resources/application.properties
# bailian.api-key=你的Key

# 2. 启动服务（默认端口 8088）
./mvnw spring-boot:run

# 3. 测试接口
curl -X POST http://localhost:8088/chat \
  -H "Content-Type: application/json" \
  -d '{"question":"你好"}'
```

**API 端点**:

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/chat` | 对话，body: `{"sessionId":"可选","question":"..."}` |
| POST | `/session/new` | 创建会话，body: `{"name":"..."}` |
| GET | `/session/list` | 列出所有会话 |
| DELETE | `/session/{id}` | 删除会话 |

**配置项**:

```properties
server.port=8088                         # 服务端口
bailian.api-key=                         # 百炼 API Key（必填）
bailian.default-model=qwen-plus          # 默认模型
bailian.base-url=https://dashscope.aliyuncs.com
```

---

## 2. 系统设计

### 整体架构

```
┌─────────────── HTTP ───────────────┐
│  AgentController   SessionController │  控制器层
└──────────┬──────────────────────────┘
           │
┌──────────▼──────────────────────────┐
│         RouterService                │  路由层 — ReAct 决策循环
│  ┌─────────────────────────────┐    │
│  │  构建 Context               │    │
│  │  → LLM 调用                 │◄───┤  最多 5 步反馈循环
│  │  → 解析响应                 │    │
│  │  → 工具执行 → 结果回传 LLM  │    │
│  │  → 最终回答                 │    │
│  └─────────────────────────────┘    │
└──┬──────────────┬───────────────────┘
   │              │
┌──▼──────────┐ ┌─▼──────────────┐
│ LlmClient   │ │ ToolRegistry   │    基础设施层
│ (百炼 HTTP)  │ │ (工具注册中心)  │
└──┬──────────┘ └────────────────┘
   │
┌──▼──────────────────────────────┐
│     百炼 DashScope API           │    外部服务
│  /compatible-mode/v1/chat/       │
│       completions                │
└─────────────────────────────────┘
```

### 核心包结构

| 包 | 职责 |
|----|------|
| `config` | 百炼配置属性、Spring Bean 装配 |
| `controller` | REST 接口（对话、会话管理） |
| `service` | RouterService — ReAct 决策核心 |
| `llm` | LLM 客户端抽象 + 百炼实现 + 消息/请求/响应模型 |
| `tool` | Tool 接口、ToolRegistry、内置工具 |
| `memory` | Memory 接口、SummarizingMemory（带摘要的对话记忆） |
| `session` | Session 模型、SessionManager（多会话管理） |
| `agent` | Agent 抽象接口（预留，当前未使用） |
| `chain` | 链式调用（预留，当前未使用） |

### ReAct 工具调用流程

```
用户输入: "北京天气怎么样？"
         │
         ▼
┌─ RouterService.route() ──────────────────────────┐
│                                                   │
│  Step 1: 构建 Context                             │
│  ┌─────────────────────────────────────────────┐ │
│  │ [system] 工具列表 prompt                     │ │
│  │ [system] 历史摘要 (如有)                     │ │
│  │ [user] 第N-1轮问题                           │ │
│  │ [assistant] 第N-1轮回答                      │ │
│  │ [user] 北京天气怎么样？                      │ │
│  └─────────────────────────────────────────────┘ │
│                      │                            │
│                      ▼                            │
│  Step 2: LLM 调用 ──► LLM 返回 tool_call         │
│    → tool_calls: [weather(city="北京")]          │
│                      │                            │
│                      ▼                            │
│  Step 3: 执行工具 → 结果: "北京 25°C 晴"         │
│    追加到 Context:                                │
│    [assistant] tool_calls [...]                  │
│    [tool] 北京 25°C 晴                            │
│                      │                            │
│                      ▼                            │
│  Step 4: 再次 LLM 调用 ──► LLM 返回最终回答       │
│    "北京今天晴朗，气温25°C..."                    │
│                      │                            │
│                      ▼                            │
│  Step 5: 保存到 Memory → 返回给用户               │
└───────────────────────────────────────────────────┘
```

### 输出解析

百炼 API 响应 message 中有三种可能的数据：

| 字段 | 含义 | 存储位置 |
|------|------|----------|
| `content` | 直接文本回答 | `LlmResponse.content` |
| `tool_calls[]` | 工具调用指令 | `LlmResponse.rawToolCalls` |
| `reasoning_content` | 模型思考过程 | `LlmResponse.reasoningContent` |

RouterService 收到响应后：若 `isToolCall()` → 执行工具 → 结果回传 LLM → 继续循环；否则视为最终答案。

---

## 3. Memory 的召回时机与放置方式

### 召回时机

Memory 在每次对话请求的**开头**被读取（`RouterService.route()` 第 67 行）：

```java
messages.addAll(memory.getMessages());  // 在 system prompt 之后、用户问题之前
```

也就是说，每次 LLM 调用的 context 中都包含完整的 Memory 数据。

### 写入时机

Memory 在每次对话请求的**结尾**被写入（RouterService 在 ReAct 循环结束后）：

```java
memory.add(new Message("user", userQuestion));      // 用户问题
memory.add(new Message("assistant", finalAnswer));  // 最终回答
```

只存储 `user` + `assistant` 的最终问答对，**不存储**中间的工具调用和思考过程。中间过程通过 SLF4J 日志追踪。

### Context 放置结构

每次 LLM 请求的 messages 数组按以下顺序排列：

```
[0] system      工具列表 + 行为指令
[1] system      历史对话摘要（SummarizingMemory 产出，仅在超出 2 轮时出现）
[2] user        第 N-1 轮问题        ┐
[3] assistant   第 N-1 轮回答        │ 最近 2 轮完整对话
[4] user        第 N 轮问题          │ (SummarizingMemory)
[5] assistant   第 N 轮回答          ┘
[6] user        当前用户问题          ← 本轮新输入
[7] assistant   tool_calls (如有)    ┐
[8] tool        工具执行结果          │ 本轮工具交互
[9] assistant   最终自然语言回答      ┘ (仅当本轮触发工具调用时)
```

### 摘要触发时机

`SummarizingMemory.add()` 中，每次添加消息后检查：

```java
while (conversationMessages.size() > roundsToKeep * 2) {  // roundsToKeep = 2, 即 > 4条
    // 取出最早的一轮（user + assistant），调 LLM 压缩为摘要
    summarizePair(oldest1, oldest2);
}
```

- 第 1~4 条消息：保留完整原文
- 第 5~6 条（第 3 轮结束）：第 1 轮被压缩为**摘要 system 消息**，放在最前面
- 第 7~8 条（第 4 轮结束）：第 2 轮也被压缩，"旧摘要 + 新内容"合并为新的摘要
- 摘要合并的 prompt：`"之前的对话摘要: [旧摘要]\n新对话:\n[role]: [content]\n[role]: [content]"`

### 多会话 Memory 隔离

```
SessionManager
├── Session (id=a1b2c3d4, name="窗口1")
│   └── SummarizingMemory ─── 独立的 messages + summary
├── Session (id=e5f6g7h8, name="窗口2")
│   └── SummarizingMemory ─── 独立的 messages + summary
└── Session (默认对话)
    └── SummarizingMemory ─── 独立的 messages + summary
```

---

## 4. AI Prompt 与问题解决记录

### 开发过程概览

本项目通过与 Claude Code 的多轮对话迭代开发完成。

#### 第 1 轮 — 框架搭建
**Prompt**: "创建一个框架，在配置项里配置百炼的API（留空），做一个Agent框架，先不要有具体实现"

**产出**: 6 个包的接口与骨架类（config、agent、llm、tool、memory、chain），application.properties 中百炼配置占位符。

#### 第 2 轮 — 工具实现
**Prompt**: "三个工具：calculator、search（可 mock）、weather（可自定义）"

**产出**: CalculatorTool（内置递归下降求值器）、SearchTool（mock 搜索）、WeatherTool（mock 天气）。均实现 Tool 接口，包含 parametersSchema 供 LLM function calling 使用。

#### 第 3 轮 — Controller + 路由
**Prompt**: "创建 controller 接收用户提问" → "创建路由，在路由服务里让大模型判断是直接回答还是要调用工具"

**产出**: AgentController (POST /chat)、RouterService（将用户问题 + 工具定义发给 LLM，LLM 决定直接回答还是调工具）。BailianLlmClient 调用百炼 API。

#### 第 4 轮 — 加注释
**Prompt**: "可以给我加上注释，后面的代码也是"

**产出**: 所有 20 个 Java 文件添加 Javadoc 类注释、字段注释、方法注释。

#### 第 5 轮 — Jackson 3.x 适配
**问题**: Spring Boot 4.1.0 使用 Jackson 3.x (`tools.jackson.core:jackson-databind:3.1.4`)，而代码中 import 了 `com.fasterxml.jackson.databind.ObjectMapper`。

**解决**: 将 `BailianLlmClient` 和 `RouterService` 中的 Jackson import 改为 `tools.jackson.databind.ObjectMapper` 和 `tools.jackson.core.type.TypeReference`。

#### 第 6 轮 — Memory 摘要
**Prompt**: "记忆保留最近两轮对话，两轮对话之前的进行大模型摘要"

**产出**: SummarizingMemory — 保留最近 2 轮（4 条消息）完整内容，超出部分调用 LLM 压缩为一段 system 消息。摘要合并采用增量式（旧摘要 + 新内容 → LLM → 新摘要）。

#### 第 7 轮 — 多会话管理
**Prompt**: "用户可打开新窗口对话，多个对话可独立进行"

**产出**: Session + SessionManager + SessionController。每个 Session 拥有独立的 SummarizingMemory。默认会话保护。API 支持创建/列出/删除会话。

#### 第 8 轮 — SLF4J 日志
**Prompt**: "添加 SLF4J 工具调用日志"

**产出**: 8 个核心类接入 Lombok @Slf4j。日志覆盖：LLM 请求/响应、工具决策、工具执行耗时、Memory 摘要触发、Session 创建/删除。统一前缀便于过滤：`[Router]`、`[百炼]`、`[Memory]`、`[Session]`。

#### 第 9 轮 — 架构评估与关键修复
**Prompt**: "目前项目架构是否可满足：工具注册机制、LLM 输出解析、session 管理、context 管理、追问支持..."

**评估与修复**:
1. **思考过程提取**: `LlmResponse` 增加 `reasoningContent` 字段，`BailianLlmClient` 解析 API 响应中的 `reasoning_content`
2. **工具反馈循环**: 从"调工具→直接返回结果"升级为"调工具→结果回传 LLM→LLM 生成自然语言回答"。实现 ReAct 模式的完整多步反馈循环（最多 5 步）
3. **Context 管理明确化**: 明确哪些信息进入 context（system prompt + 摘要 + 最近对话 + 工具交互 + 最终回答），哪些不进入（工具 trace 仅日志记录）
4. **Message 模型增强**: 支持 `toolCalls` 列表和 `toolCallId`，正确构建 OpenAI function calling 协议的消息格式

#### 架构设计决策

| 决策 | 选择 | 原因 |
|------|------|------|
| LLM 集成方式 | OpenAI 兼容协议 | 百炼兼容模式，可替换为任意兼容厂商 |
| 上下文管理 | 保留 2 轮 + LLM 摘要 | 平衡记忆完整度与 token 消耗 |
| 工具反馈 | ReAct 多步循环 | 让 LLM 基于工具结果生成自然语言回答 |
| 会话隔离 | 每 Session 独立 Memory | 多窗口场景（如同时处理两个任务的 Agent） |
| 日志框架 | SLF4J + Lombok | Spring Boot 生态标配，零配置 |
| 持久化 | 当前不持久化 | 先跑通核心流程，后续可加 Redis/DB |
| Jackson 版本 | Jackson 3.x (tools.jackson) | Spring Boot 4.1 默认，需注意 import 路径 |

### 依赖项

```xml
spring-boot-starter-webmvc    4.1.0   — Web 框架
  └── tools.jackson:jackson-databind  3.1.4  — JSON 处理（自动引入）
spring-boot-starter-webmvc-test        — 测试
lombok                                — 简化代码（@Slf4j 等）
```

