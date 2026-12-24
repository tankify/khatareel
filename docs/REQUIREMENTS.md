# Requirements

The original brief for KathaReel, tidied for spelling. Read this before changing the plan. Numbers match the brief, with F for functional and N for non-functional. The brief has no functional item 1.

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
| F2 | A video for each episode | A6 |
| F3 | Idea to several stories, with a way to find the best | A1 |
| F4 | Break the story into a series of episodes | A2a, A2b |
| F5 | Find the entities in the story (Yuvraj, Sachin, stadium, bat) | A3a |
| F6 | Create the entities and store them in a database | DB, A3a, A3b |
| F7 | Keep a character's acting, video and sound in sync | A3b to A6 |

## Non-functional requirements, and where each is built

| # | Requirement | Plan step |
|---|---|---|
| N1 | Easy to use | Part A (web screen) |
| N2 | Scalability | Part B in PLAN.md |
| N3 | Maintainable, readable code | Every step |
| N4 | Latency and throughput | Part B in PLAN.md |
| N5 | Availability | Part B in PLAN.md |
| N6 | Fault tolerance | Part B in PLAN.md |
| N7 | Evals | Part B in PLAN.md |
| N8 | Guardrails | Part B in PLAN.md |
| N9 | Tripwires | Part B in PLAN.md |
| N10 | Rate limiting | Part B in PLAN.md |
| N11 | Caching | Part B in PLAN.md |
| N12 | Authentication and authorization | Part B in PLAN.md |
| N13 | Monitoring | Part B in PLAN.md |
| N14 | Logging | A1 |
| N15 | Health checks | Part B in PLAN.md |
| N16 | Retries with circuit breaker | Part B in PLAN.md |
| N17 | Unit and functional tests | Every step |
| N18 | Distributed tracing with a trace ID | Part B in PLAN.md |
| N19 | Alerting by notification and call | Part B in PLAN.md |

## Original class sketch

| Agent | Input | Output |
|---|---|---|
| 1. Story Writer | `IdeaInput {ideaId, input}` | `Story {storyId, story, assets[], episodes[]}` |
| 2. Episode Writer | Story | Several `Episode {story}` |
| 3. Assets Designer | Story | `Asset {entityId, name, imageId}` |
| 4. Episode Creator | Episode ID, story context | A video for that episode |

The code links these by ID instead of nesting them. [PLAN.md](PLAN.md) explains why.
