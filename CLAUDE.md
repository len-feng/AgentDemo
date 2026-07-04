# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build & Run

```bash
./mvnw compile          # compile
./mvnw spring-boot:run  # start server (default port 8080)
./mvnw test             # run tests
```

Java 17, Spring Boot 4.1.0, Maven wrapper included (`mvnw`).

**Important:** Spring Boot 4.1 ships Jackson 3.x. All Jackson imports use `tools.jackson.*` (NOT `com.fasterxml.jackson.*`):
- `tools.jackson.databind.ObjectMapper`
- `tools.jackson.core.type.TypeReference`

## Architecture Overview

This is an **LLM Agent framework** built on Spring Boot, targeting 阿里云百炼 (DashScope) API. The framework implements a ReAct (Reasoning + Acting) pattern with tool-use feedback loop.

### Layer Stack

```
Controller (REST API)
    ↓
RouterService (ReAct loop — decision core)
    ↓
BailianLlmClient (DashScope HTTP client, OpenAI-compatible protocol)
    ↓
百炼 API
```

Supporting layers:
- `tool/` — Tool interface + registry + built-in tools (calculator, search, weather)
- `memory/` — Conversation memory with automatic LLM summarization
- `session/` — Multi-session management (independent conversation windows)
- `agent/` — Agent abstraction (interface, context, result — for future use)
- `chain/` — Sequential agent chain (for future use)

### ReAct Tool-Use Loop (`RouterService.route()`)

The core pattern. Single user request may trigger multiple LLM calls:

1. Build messages: `[system prompt + tools list] + [memory: summary + recent 2 rounds] + [user question]`
2. Send to LLM with tool definitions
3. **If LLM returns `tool_calls`:** execute tools → append `assistant(tool_calls)` + `tool(result)` messages → go back to step 2
4. **If LLM returns text:** final answer, save to memory, return to user
5. Max 5 tool-call steps per request (dead-loop guard)

Tool results are fed back to LLM so it can formulate a natural-language response incorporating the tool output. Multiple tools can be called in a single step.

### LLM Response Parsing (`BailianLlmClient`)

Parses three output types from the DashScope API response message:
- `content` — direct text answer
- `tool_calls[]` — function calling instructions (raw data preserved for message history, first call also serialized as JSON for backward compat)
- `reasoning_content` — model thinking trace (qwen models), stored in `LlmResponse.reasoningContent`

### Context Management (`SummarizingMemory`)

- Keeps last 2 rounds (4 messages: user+assistant × 2) as-is
- Messages beyond that window are compressed via LLM summarization into a single `system` message
- When new overflow occurs, the existing summary is merged with the new content for a consolidated summary
- Summary appears as: `[system: "历史对话摘要: ..."]` at the front of the message list
- Only `user`/`assistant` messages are counted in rounds; `system` and `tool` messages are excluded

### Session Management (`SessionManager`)

- Each session (`Session`) holds an independent `SummarizingMemory`
- Built-in default session (auto-created at startup, protected from deletion)
- Session lookup by `sessionId`; falls back to default session if ID not found
- `POST /chat` accepts optional `sessionId` in request body

### Tool Registration Pattern

Implement `Tool` interface (`getName`, `getDescription`, `getParametersSchema`, `execute`). Register in `AgentAutoConfiguration.toolRegistry()`. The `parametersSchema` is a JSON Schema object passed directly to the LLM's function calling protocol.

Built-in tools are all mock implementations:
- `CalculatorTool` — real recursive-descent expression evaluator (+, -, *, /, parentheses)
- `SearchTool` — mock search results
- `WeatherTool` — mock weather (deterministic based on city name hash)

### Logging

All key classes use Lombok `@Slf4j`. Log levels in `application.properties`:
```properties
logging.level.com.tianji.agentdemo=INFO
```

Key log prefixes for filtering: `[Router]`, `[百炼]`, `[Memory]`, `[Session]`, `[ToolRegistry]`, `[calculator]`, `[search]`, `[weather]`.

## API Endpoints

| Method | Path | Body | Description |
|--------|------|------|-------------|
| POST | `/chat` | `{"sessionId":"(optional)", "question":"..."}` | Send question, get agent reply |
| POST | `/session/new` | `{"name":"..."}` | Create new conversation window |
| GET | `/session/list` | — | List all sessions |
| DELETE | `/session/{id}` | — | Delete session (default protected) |

## Configuration

```properties
bailian.api-key=           # 百炼 API Key (required)
bailian.default-model=qwen-plus
bailian.base-url=https://dashscope.aliyuncs.com
```

## Key Design Decisions

- No persistence layer — all sessions and memory are in-memory (lost on restart)
- No authentication/authorization on endpoints
- No input validation on controller (pass-through to LLM)
- Tool execution traces are logged but not stored in conversation memory (only final answers go into memory)
- `Message` model supports function calling protocol natively (`toolCalls` list, `toolCallId` for tool-role messages)
