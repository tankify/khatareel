# Implementation plan

Decisions are at the end. Steps not yet started can still change.

## Goal of the first version

On one laptop: submit the Shivaji Park idea, pick a story, and get one playable MP4 per episode. Stories come from a real model. The pictures and voices are placeholders. The pipeline, database, retries and tests are real.

## Architecture

One Spring Boot application, split into strict feature modules. The design's separate services become modules first. That keeps local running and debugging simple, and a module can become its own service when its load requires it. Video rendering would probably go first.

| Concern | Local version | Later |
|---|---|---|
| Language and build | Java 21 and Maven; Spring Boot joins in B4, with login | Same |
| Database | PostgreSQL in Postgres.app; tables created by numbered SQL files | Managed PostgreSQL |
| Queue | Job table in PostgreSQL | Kafka or SQS, behind the same port |
| Files | Local folder | S3 and a CDN, behind the same port |
| Cache | In memory | Redis, behind the same port |
| Models | Text: Claude or Gemini. Image, voice, video: mocks | Real providers, behind the same ports |
| Video | FFmpeg joins frames and audio | A video model makes clips; FFmpeg still joins them |
| Faults | Resilience4j | Same |

## Data model

Changes from the original class sketch:

- `Episode` holds a `storyId`, not a whole `Story`. Story and Episode pointing at each other causes loading and JSON loops.
- IDs are UUIDs, so any worker can create one without asking the database.
- An asset has versions. A shot records the exact version it used, which is what keeps characters consistent and results repeatable.

```text
Idea 1--* Story 1--* Episode 1--* Scene 1--* Shot
Story 1--* Asset 1--* AssetVersion
Shot  *--* AssetVersion
Job   1--* JobStep
```

| Record | Main fields |
|---|---|
| Idea | id, text, ownerId |
| Story | id, ideaId, title, body, score, status |
| Episode | id, storyId, number, title, summary, videoUri |
| Scene | id, episodeId, number, locationAssetId |
| Shot | id, sceneId, number, action, dialogue, frameUri, audioUri, clipUri |
| Asset | id, storyId, type (character, location, prop), name |
| AssetVersion | id, assetId, version, description, imageUri, voiceId, locked |
| Job | id, storyId, type, status, traceId |
| JobStep | id, jobId, name, inputHash, status, attempts, error |

## Steps

Functional requirements come first (part A), then non-functional ones (part B). Every step in part A adds its part to the web screen, so there is always something to try. A step is finished when its tests pass, we have tried it on the screen, and it is committed.

### Part A: from idea to video

| Step | We build | What you can do on the screen | Requirement | Status |
|---|---|---|---|---|
| A1 | **StoryWriter**, **StoryJudge**, web screen | Type an idea, compare three scored stories, pick one | F3 | Done; tried with Gemini |
| DB | PostgreSQL for ideas, stories and picks | Come back to earlier ideas after a restart | F6 (first part) | Done; all 28 tests pass on the Mac |
| A2a | **EpisodeWriter** | See the picked story as three episodes, edit them, or ask for a new outline | F4 | Done; Gemini outline v2 is good |
| A2b | **ScreenplayWriter** | See each episode as scenes and shots, and edit or redo them | F4 | Done; works with Gemini |
| A3a | **AssetDesigner**: looks | See every character, place and prop with one written look, and edit it | F5, F6 | Next |
| A3b | **AssetDesigner**: pictures | See a picture of each asset, approve it or ask for another, then lock it | F6, F7 (consistent look) | Not started |
| A4 | **FrameAgent** | See a picture of every shot, drawn from the locked asset pictures | F7 (consistent look) | Not started |
| A5 | **VoiceAgent** | Play every line, with one fixed voice per character | F7 (sound) | Not started |
| A6 | **EpisodeCreator** | Watch and download one MP4 per episode, with pictures timed to the voice | F2, F7 (sync) | Not started |

After A6 the original brief works from start to finish. True lip sync and acting need an AI video model, which can replace the moving pictures of A6 behind the same port.

### Part B: make it strong

| Step | We build | Requirement |
|---|---|---|
| B1 | Quality: evals for every agent, guardrails, tripwires | N7, N8, N9 |
| B2 | Reliability: circuit breaker, backup model, background jobs that resume | N5, N6, N16 |
| B3 | Speed and scale: cache, parallel shots, rate limits | N2, N4, N10, N11 |
| B4 | Access: login and roles | N12 |
| B5 | Operations: health checks, metrics, tracing across services, alerts | N13, N15, N18, N19 |

Four things do not wait for part B, because adding them later means rewriting code: readable structure (N3), logs with a trace ID (N14), tests (N17), and simple retries. They are already in place.

## Web API

| Call | Result | Status |
|---|---|---|
| `GET /api/info` | The model provider in use | Built |
| `GET /api/stories/recent` | The ten latest ideas with their stories | Built |
| `POST /api/stories/create` | Three scored stories for an idea | Built |
| `POST /api/stories/select` | Saves the creator's pick | Built |
| `GET /api/episodes?storyId=` | The outline of a story | Built |
| `POST /api/episodes/write` | Writes a new outline for the picked story | Built |
| `POST /api/episodes/edit` | Changes the text of one episode | Built |
| `GET /api/screenplay?episodeId=` | The scenes and shots of an episode | Built |
| `POST /api/screenplay/write` | Writes the screenplay of one episode | Built |
| `POST /api/screenplay/edit-shot` | Changes one shot | Built |

Each step adds its own calls. They answer directly for now; long ones become background jobs in B2.

## Decisions

| Date | Decision |
|---|---|
| 2026-12-24 | Name: KathaReel. |
| 2026-12-24 | Java 21 with Maven. The first step uses only Jackson and JUnit, so a build problem is easy to trace. |
| 2026-12-24 | Real text model from the start. The provider is a setting: `anthropic`, `gemini` or `sample`. |
| 2026-12-24 | Sachin stays in the story while this is a local project. Review before publishing it or generating his face or voice. |
| 2026-12-24 | Free tools first: Gemini free tier for text and voice, a local image model for pictures, FFmpeg for movement. |
| 2026-12-24 | Functional requirements first, then non-functional. |
| 2026-12-24 | The web screen uses the JDK's own web server, so it adds no dependency. Spring Boot replaces it in B4, when login needs it. |
| 2026-12-24 | The database comes before A2, because episodes, scenes and shots link to each other. PostgreSQL through Postgres.app, viewed with DBeaver. |
| 2026-12-24 | EpisodeWriter must expand the picked story: Gemini's first stories were each mostly one scene. |
| 2026-12-24 | A2 uses two agents. EpisodeWriter writes the outline; ScreenplayWriter turns each episode into shots, so one episode can be redone alone. |
| 2026-12-24 | A series is 3 episodes of about 60 seconds, in English. The language is a setting. |
| 2026-12-24 | When a Gemini model is busy, the app asks the next free one. This part of B2 came early because A2 makes more model calls. |
| 2026-12-24 | When a reply breaks one of our rules, the model is told which one and gets one more try. |
| 2026-12-24 | Everything the app creates is stored in PostgreSQL. Pictures, audio and video will be files, with their location in the database. |
| 2026-12-24 | EpisodeWriter prompt v2: the first Gemini outline copied 81%, 51% and 38% of its phrases from the story. The prompt now asks for new events, and an episode that copies more than 30% is sent back. |
| 2026-12-24 | The code, not the AI, controls timing: every line gets enough seconds to be spoken, and an episode is stretched or trimmed to 40 to 70 seconds. |
| 2026-12-24 | No minimum number of shots: asking again was slow. A short episode may run 40 seconds instead, so shots keep their natural length. |
| 2026-12-24 | A busy Gemini model is left alone for 5 minutes, and a model that takes over 60 seconds counts as busy. |
