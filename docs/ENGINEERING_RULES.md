# Engineering rules

Every change follows these. To break one, write the reason in the change description.

## Structure

1. **Package by feature**: `story`, `episode`, `screenplay`, `asset`, `frame`, `voice`, `video`, `production`. Shared technical parts, such as `job` and `monitor`, are small packages without layers.
2. **Three layers inside each feature**
   - `domain`: plain Java records and rules. No database or HTTP code.
   - `application`: use cases, plus the interfaces (ports) they need.
   - `adapter`: web calls, database code and model clients that implement the ports.
3. **Dependencies point inward**: `adapter` -> `application` -> `domain`. `ArchitectureTest` fails the build otherwise.
4. **Features talk through application interfaces**, never through each other's tables.

## SOLID, as it applies here

| Principle | What it means in this project |
|---|---|
| Single responsibility | One agent does one step. The story writer never scores stories. |
| Open/closed | A new model provider is a new adapter. Existing agents do not change. |
| Liskov substitution | Sample and real models can replace each other everywhere. |
| Interface segregation | Separate `TextModel`, `ImageModel`, `SpeechModel` and `VideoMaker` ports. |
| Dependency inversion | Agents depend on ports. `Features` supplies the implementation. |

## Patterns, and where each one earns its place

| Pattern | Where |
|---|---|
| Ports and adapters | Models, storage, database, queue |
| Strategy | Story scoring; choosing a model provider |
| State machine | Job status, circuit breaker |
| Decorator | Retry, circuit breaker, cache and metrics around a model client |

Do not add a pattern before there is a second case that needs it, except at the ports above.

## Reliability

1. Every external call has a timeout, a retry limit and a circuit breaker.
2. Every workflow step is safe to run twice. It does only what is still missing.
3. Save a step's result before starting the next, so a restart resumes instead of repeating.

## Debugging

1. Every request gets a trace ID. It appears in logs, job records and error responses.
2. Logs are structured and name the job, episode and shot. Never log secrets or full tokens.
3. Errors say what failed, on which ID, and whether a retry can help.

## Readability

1. Names use the words in the design: Story, Episode, Scene, Shot, Asset.
2. Prefer immutable records. Avoid `null`; use `Optional` for return values.
3. Comments explain why, not what.
4. Prompts live in versioned files, not in Java strings.

## Tests

1. Domain rules: fast unit tests.
2. Adapters: contract tests. PostgreSQL tests run in a temporary schema when `KATHAREEL_TEST_DB_URL` is set.
3. One functional test takes the Shivaji Park idea all the way to video files, using sample models.
4. A bug fix starts with a test that fails.
