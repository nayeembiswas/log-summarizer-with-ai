# AI-Powered Log Anomaly Summarizer

A Spring Boot microservice that uses **Google Gemini AI** to analyze application logs, detect anomalies, and return a structured human-readable summary with actionable recommendations.

---

## Architecture Overview

```
Client
  │
  ▼
POST /summarize-logs
  │
  ▼
LogSummarizerController
  │
  ▼
LogSummarizerService        ← Core business logic
  ├── PromptBuilderService  ← Engineers the LLM prompt
  └── GeminiService         ← Calls Gemini API, parses response
```

**Design Principles:**
- **Single Responsibility**: Each service has one clear job
- **Separation of Concerns**: Prompt engineering is isolated from API communication
- **Fail Fast**: Input validation at the controller layer before any AI call
- **Consistent Errors**: Global exception handler returns uniform error responses

---

## Tech Stack

| Component | Technology |
|---|---|
| Framework | Spring Boot 3.2 |
| Language | Java 17 |
| HTTP Client | Spring WebClient (WebFlux, non-blocking) |
| AI Model | Google Gemini 1.5 Flash |
| Build Tool | Maven |
| Containerization | Docker + Docker Compose |

---

## Getting Started

### Prerequisites

- Docker & Docker Compose
- A Google Gemini API key → [Get one free here](https://aistudio.google.com/app/apikey)

### Run with Docker (Recommended)

```bash
# 1. Clone the repository
git clone <your-repo-url>
cd log-summarizer

# 2. Set your API key
cp .env.example .env
# Edit .env and replace 'your_gemini_api_key_here' with your actual key

# 3. Build and run
docker-compose up --build

# The service is now running at http://localhost:8080
```

### Run Locally (Without Docker)

```bash
# Prerequisites: Java 17+, Maven 3.9+

export GEMINI_API_KEY=your_gemini_api_key_here

mvn clean package -DskipTests
java -jar target/log-summarizer-1.0.0.jar
```

---

## API Reference

### `POST /summarize-logs`

Analyzes a batch of log entries and returns an AI-generated anomaly summary.

**Request Body:**

```json
{
  "logs": [
    {
      "timestamp": "2025-10-15T10:00:05Z",
      "level": "ERROR",
      "service": "payment-service",
      "message": "Database connection timed out after 3001ms"
    }
  ]
}
```

**Log Object Fields:**

| Field | Type | Required | Description |
|---|---|---|---|
| `timestamp` | string | ✅ | ISO 8601 timestamp |
| `level` | string | ✅ | ERROR, WARN, INFO, DEBUG |
| `service` | string | ✅ | Originating microservice name |
| `message` | string | ✅ | Log message |
| `trace_id` | string | ❌ | Optional distributed trace ID |

**Success Response (200 OK):**

```json
{
  "summary": "A database connectivity issue in the 'payment-service' is causing cascading failures, evidenced by repeated timeout errors followed by payment processing failures.",
  "key_error_signatures": [
    "Database connection timed out after 3001ms",
    "Failed to process payment due to upstream service unavailability"
  ],
  "recommendation": "Immediately investigate database load and network latency for the payment-service. Check connection pool settings and consider scaling the database.",
  "analyzed_log_count": 3,
  "severity_breakdown": {
    "error": 2,
    "warn": 1,
    "info": 0,
    "debug": 0
  }
}
```

**Error Responses:**

| Status | When |
|---|---|
| 400 | Empty logs array, missing required fields, malformed JSON |
| 401 | Invalid Gemini API key |
| 429 | Gemini API rate limit exceeded |
| 502 | Gemini returned unexpected response format |
| 503 | Gemini API unavailable |
| 504 | Connection to Gemini timed out |

### `GET /health`

```json
{"status": "UP", "service": "log-summarizer"}
```

---

## Example `curl` Command

```bash
curl -X POST http://localhost:8080/summarize-logs \
  -H "Content-Type: application/json" \
  -d '{
    "logs": [
      {
        "timestamp": "2025-10-15T10:00:05Z",
        "level": "ERROR",
        "service": "payment-service",
        "message": "Database connection timed out after 3001ms"
      },
      {
        "timestamp": "2025-10-15T10:00:06Z",
        "level": "ERROR",
        "service": "payment-service",
        "message": "Failed to process payment due to upstream service unavailability"
      },
      {
        "timestamp": "2025-10-15T10:00:07Z",
        "level": "WARN",
        "service": "api-gateway",
        "message": "High latency detected on payment-service: 5200ms"
      },
      {
        "timestamp": "2025-10-15T10:00:10Z",
        "level": "ERROR",
        "service": "auth-service",
        "message": "Failed to validate user session: upstream timeout"
      },
      {
        "timestamp": "2025-10-15T10:00:12Z",
        "level": "INFO",
        "service": "payment-service",
        "message": "Retry attempt 1/3 for transaction TXN_4891"
      }
    ]
  }'
```

---

## Engineered LLM Prompt

The prompt is built by `PromptBuilderService`. Here is the full prompt template sent to Gemini:

```
You are an expert Site Reliability Engineer (SRE) and log analysis specialist.
Your task is to analyze the following application logs and identify anomalies,
patterns, and potential root causes.

## Log Statistics
Total logs: {N} | ERROR: {E} | WARN: {W} | INFO: {I} | DEBUG: {D}
Services involved: service-a({X} logs), service-b({Y} logs)

## Raw Log Entries
[TIMESTAMP] [LEVEL] [SERVICE] MESSAGE
...

## Analysis Instructions
Carefully analyze the logs above and identify:
1. Recurring errors: Same error messages or patterns appearing multiple times
2. Unusual patterns: Unexpected spikes, sudden appearance of new error types
3. Causal relationships: Events that likely triggered other events
   (e.g., "database timeouts caused payment failures")
4. Affected services: Which microservices are impacted
5. Severity assessment: How critical is the situation

## Response Format
You MUST respond with ONLY a valid JSON object. Do not include any markdown,
code blocks, or explanatory text outside the JSON. Use this exact structure:

{
  "summary": "A concise 2-3 sentence human-readable description of the main issues found",
  "key_error_signatures": ["exact error pattern 1", "exact error pattern 2"],
  "recommendation": "Specific, actionable steps the engineering team should take immediately"
}

Rules:
- "summary" must be clear and non-technical enough for a manager to understand
- "key_error_signatures" must list the exact recurring error messages or patterns found
- "recommendation" must be specific and actionable (not generic advice)
- If no anomalies are found, state that clearly in the summary
- Do NOT include any text before or after the JSON object
```

**Why this prompt works well:**
- **Role assignment**: "SRE specialist" primes Gemini for domain-specific reasoning
- **Pre-computed statistics**: Severity counts help the model quickly identify what to focus on
- **Explicit numbered instructions**: Reduces hallucination, keeps analysis structured
- **Strict JSON enforcement**: `responseMimeType: application/json` + explicit rules minimize parsing errors
- **Low temperature (0.2)**: Produces deterministic, factual output rather than creative responses

---

## Design Choices & Trade-offs

### Why WebClient instead of RestTemplate?
Spring Boot 3.x-এ `RestTemplate` deprecated। `WebClient` হলো official replacement — non-blocking, reactive, এবং `onStatus()` দিয়ে error handling অনেক cleaner। Controller synchronous MVC হওয়ায় শেষে `.block()` করা হয়েছে, কিন্তু Netty-level timeout এবং filter pipeline-এর সুবিধা পাওয়া যাচ্ছে।

### Why Gemini 1.5 Flash?
Fast, cost-effective, and sufficient for structured log analysis. Gemini 1.5 Pro would offer deeper reasoning but at higher latency and cost — unnecessary for this use case.

### Why `temperature: 0.2`?
Log analysis requires factual, reproducible output. A low temperature reduces randomness and keeps the model focused on the actual log data.

### Why a separate `PromptBuilderService`?
Prompt engineering is a first-class concern. Isolating it allows independent testing, easy iteration, and future A/B testing of different prompt strategies without touching the API or business logic layer.

### Trade-offs

| Decision | Trade-off |
|---|---|
| Synchronous `.block()` on WebClient | Simpler code. For production, consider full reactive stack with `Mono<SummarizeResponse>`. |
| No log persistence | Keeps service stateless and simple. Production would store logs in Elasticsearch. |
| Max 500 logs per request | Prevents prompt token overflow. Large batches should be chunked by the caller. |

---

## Running Tests

```bash
mvn test
```

---

## Project Structure

```
src/
├── main/java/com/inovace/logsummarizer/
│   ├── LogSummarizerApplication.java    # Entry point
│   ├── config/
│   │   ├── GeminiConfig.java            # Gemini API configuration properties
│   │   └── WebClientConfig.java         # Non-blocking HTTP client setup
│   ├── controller/
│   │   └── LogSummarizerController.java # POST /summarize-logs endpoint
│   ├── service/
│   │   ├── LogSummarizerService.java    # Core business logic
│   │   ├── PromptBuilderService.java    # LLM prompt engineering
│   │   └── GeminiService.java           # Gemini API client
│   ├── model/
│   │   ├── LogEntry.java                # Input log object
│   │   ├── SummarizeRequest.java        # API request body
│   │   ├── SummarizeResponse.java       # API response body
│   │   └── ErrorResponse.java           # Consistent error format
│   └── exception/
│       ├── GlobalExceptionHandler.java  # Centralized error handling
│       ├── GeminiApiException.java      # AI service errors
│       └── InvalidLogException.java     # Validation errors
└── test/
    └── LogSummarizerServiceTest.java    # Unit tests
```
