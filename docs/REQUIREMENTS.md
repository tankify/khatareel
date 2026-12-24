# Requirements

The original brief for KathaReel, tidied for spelling. Read this before changing the plan. Item numbers match the brief, which has no functional item 1.

## Goal

A content creation platform similar to InVideo: **one-line idea -> series of episodes -> one video per episode**.

- Turn an idea into a screenplay of episodes.
- Keep generated characters, locations and props consistent.
- From those assets, design frames and videos that follow the story line.
- APIs may be mocked.

**Example idea:** A boy, Yuvraj, is sitting on a bench in Shivaji Park in Mumbai. He looks around and finds Sachin Tendulkar practising. He goes to him and asks for cricket tips.

## Functional requirements, and where each is built

| # | Requirement | Plan step |
|---|---|---|
| 2 | A video for each episode | 6 to 8 |
| 3 | Idea to several stories, with a way to find the best | 1 and 2 |
| 4 | Break the story into a series of episodes | 4 |
| 5 | Find the entities in the story (Yuvraj, Sachin, stadium, bat) | 5 |
| 6 | Create the entities and store them in a database | 3 and 5 |
| 7 | Keep a character's acting, video and sound in sync | 7 and 8 |

## Non-functional requirements, and where each is built

| # | Requirement | Plan step |
|---|---|---|
| 1 | Easy to use | 10 |
| 2 | Scalability | 3 (stateless API), 9 |
| 3 | Maintainable, readable code | Every step |
| 4 | Latency and throughput | 8 (parallel shots), 9 |
| 5 | Availability | 9 |
| 6 | Fault tolerance | 1 (retries), 4 (resume after restart), 9 |
| 7 | Evals | 2, then every agent |
| 8 | Guardrails | 1 (basic), 9 |
| 9 | Tripwires | 9 |
| 10 | Rate limiting | 9 |
| 11 | Caching | 9 |
| 12 | Authentication and authorization | 9 |
| 13 | Monitoring | 9 |
| 14 | Logging | 1 |
| 15 | Health checks | 3 |
| 16 | Retries with circuit breaker | 1 (retries), 9 (circuit breaker) |
| 17 | Unit and functional tests | Every step |
| 18 | Distributed tracing with a trace ID | 1 (trace ID), 9 (across services) |
| 19 | Alerting by notification and call | 9 |

## Original class sketch

| Agent | Input | Output |
|---|---|---|
| 1. Story Writer | `IdeaInput {ideaId, input}` | `Story {storyId, story, assets[], episodes[]}` |
| 2. Episode Writer | Story | Several `Episode {story}` |
| 3. Assets Designer | Story | `Asset {entityId, name, imageId}` |
| 4. Episode Creator | Episode ID, story context | A video for that episode |

The code links these by ID instead of nesting them. [PLAN.md](PLAN.md) explains why.
