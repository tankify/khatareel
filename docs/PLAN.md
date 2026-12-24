# Implementation plan

Decisions are at the end. Steps not yet started can still change.

## Goal of the first version

On one laptop: submit the Shivaji Park idea, pick a story, and get one playable MP4 per episode. Stories come from a real model. The pictures and voices are placeholders. The pipeline, database, retries and tests are real.

## Architecture

One Spring Boot application, split into strict feature modules. The design's separate services become modules first. That keeps local running and debugging simple, and a module can become its own service when its load requires it. Video rendering would probably go first.

| Concern | Local version | Later |
|---|---|---|
| Language and build | Java 21 and Maven; Spring Boot joins in step 3 | Same |
| Database | JSON files now, PostgreSQL from step 3 | Managed PostgreSQL |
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

## First API

| Call | Result |
|---|---|
| `POST /ideas` | Starts story writing; returns a job ID |
| `GET /ideas/{id}/stories` | Candidate stories with scores |
| `POST /stories/{id}/select` | Starts episodes, assets and videos; returns a job ID |
| `GET /jobs/{id}` | Status of each step |
| `GET /episodes/{id}/video` | The finished MP4 |

## Steps

One agent or one capability at a time. Each step ends with something that runs, and its tests pass before the next begins. [REQUIREMENTS.md](REQUIREMENTS.md) maps every requirement to a step.

| Step | We build | Done when | Status |
|---|---|---|---|
| 1 | **StoryWriter** agent | A real idea gives three different stories | Code done; real-model run pending |
| 2 | **StoryJudge** agent and evals | Its ranking matches ours on 10 test ideas | First version works |
| 3 | Spring Boot API and PostgreSQL | Ideas and stories are saved; a creator can pick one | Not started |
| 4 | **EpisodeWriter** agent | The picked story becomes episodes, scenes and shots | Not started |
| 5 | **AssetDesigner** agent | Characters, places and props are saved as locked versions with pictures | Not started |
| 6 | **FrameAgent** | Every shot has a picture that matches its assets | Not started |
| 7 | **VoiceAgent** | Every line has audio with timings | Not started |
| 8 | **EpisodeCreator** | One MP4 per episode, with pictures timed to the voice | Not started |
| 9 | Hardening | Circuit breaker, cache, rate limits, login, metrics, alerts and tripwires work | Not started |
| 10 | Web screen | A creator goes from idea to video without the terminal | Not started |

True lip sync and acting need an AI video model. Step 8 starts with moving pictures timed to the voice; a video model can replace that later behind the same port.

## Decisions

| Date | Decision |
|---|---|
| 2026-12-24 | Name: KathaReel. |
| 2026-12-24 | Java 21 with Maven. The first step uses only Jackson and JUnit, so a build problem is easy to trace. |
| 2026-12-24 | Real text model from the start. The provider is a setting: `anthropic`, `gemini` or `sample`. |
| 2026-12-24 | Sachin stays in the story while this is a local project. Review before publishing it or generating his face or voice. |
| 2026-12-24 | Free tools first: Gemini free tier for text and voice, a local image model for pictures, FFmpeg for movement. |
