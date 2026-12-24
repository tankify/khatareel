# Implementation plan

Decisions are at the end. **Parts A and B are built.** "What is left" lists what still needs a person or a server.

## Goal of the first version

On one laptop: submit the Shivaji Park idea, pick a story, and get one playable MP4 per episode. Stories, pictures and voices come from real models, free of charge.

## Architecture

One Java application, split into strict feature modules. The design's separate services become modules first. That keeps local running and debugging simple, and a module can become its own service when its load requires it. Video rendering would probably go first.

| Concern | Local version | Later |
|---|---|---|
| Language and build | Java 21 and Maven, with only Jackson and the PostgreSQL driver | Spring Boot, if the web part grows |
| Database | PostgreSQL in Postgres.app; tables created by numbered SQL files; a small connection pool | Managed PostgreSQL |
| Queue | Job table in PostgreSQL; many copies of the app can share it | Kafka or SQS, if one database is not enough |
| Files | Local folder | S3 and a CDN, behind `FileStore` |
| Cache | Files for voice lines and video clips; browsers keep pictures, voices and videos | S3; Redis for shared rate limits |
| Models | Text: Gemini or Claude. Pictures: FLUX.2 klein. Voices: Kokoro | Others, behind the same ports |
| Video | FFmpeg moves the pictures and adds voices and subtitles | An AI video model behind `VideoMaker` |
| Faults | Our own circuit breaker, retries and job recovery | Same |
| Monitoring | Operations page, `/metrics`, saved spans, log files | Prometheus, Grafana, OpenTelemetry |

## Data model

Changes from the original class sketch:

- `Episode` holds a `storyId`, not a whole `Story`. Story and Episode pointing at each other causes loading and JSON loops.
- IDs are UUIDs, so any worker can create one without asking the database.
- An asset has versions. A shot records the exact version it used, which is what keeps characters consistent and results repeatable.

```text
Idea 1--* Story 1--* Episode 1--* Scene 1--* Shot
Story 1--* Asset 1--* AssetVersion
Shot  *--* AssetVersion
Story 1--* VoiceRole;  Shot 1--1 Frame;  Shot 1--1 Recording;  Episode 1--1 Video
User  1--* Session
```

| Record | Main fields |
|---|---|
| Idea, Story, Episode | what was written, and which story was picked |
| Scene, Shot | place; action, speaker, line, emotion, seconds |
| Asset, AssetVersion | name and other names; label, look, picture, locked |
| Frame | picture, prompt, seed, and the asset versions it used |
| VoiceRole, Recording | the voice of each speaker; sound file, length, and the words and voice it was made from |
| Video | file, length, and a fingerprint of everything in it |
| Job | kind, subject, status, step, attempts, trace ID, worker, heartbeat |
| User, Session | name, role, password hash; token hash, end time |
| Span, LogLine, Alert, EvalRun | timed steps and log lines by trace ID; problems; results of quality checks |

The files in `resources/db` have every column.

## Steps

Functional requirements come first (part A), then non-functional ones (part B). Every step in part A adds its part to the web screen, so there is always something to try. A step is finished when its tests pass, we have tried it on the screen, and it is committed.

### Part A: from idea to video

| Step | We build | What you can do on the screen | Requirement | Status |
|---|---|---|---|---|
| A1 | **StoryWriter**, **StoryJudge**, web screen | Type an idea, compare three scored stories, pick one | F3 | Done; tried with Gemini |
| DB | PostgreSQL for ideas, stories and picks | Come back to earlier ideas after a restart | F6 (first part) | Done; all 28 tests pass on the Mac |
| A2a | **EpisodeWriter** | See the picked story as three episodes, edit them, or ask for a new outline | F4 | Done; Gemini outline v2 is good |
| A2b | **ScreenplayWriter** | See each episode as scenes and shots, and edit or redo them | F4 | Done; works with Gemini |
| A3a | **AssetDesigner**: looks | See every character, place and prop with one written look, and edit it | F5, F6 | Done; tried on the Mac, also with two characters in one shot |
| A3b | **AssetDesigner**: pictures | See a picture of each asset, approve it or ask for another, then lock it | F6, F7 (consistent look) | Done; tried on the Mac, also with two characters in one shot |
| A4 | **FrameAgent** | See a picture of every shot, drawn from the locked asset pictures | F7 (consistent look) | Done; tried on the Mac, also with two characters in one shot |
| A5 | **VoiceAgent** | Play every line, with one fixed voice per character | F7 (sound) | Done; ran on the Mac |
| A6 | **EpisodeCreator** | Watch and download one MP4 per episode, with pictures timed to the voice | F2, F7 (sync) | Done; ran on the Mac |

After A6 the original brief works from start to finish. True lip sync and acting need an AI video model, which can replace the moving pictures of A6 behind the same port.

### Part B: make it strong

| Requirement | How it is met | Where |
|---|---|---|
| N1 Easy to use | One click from story to videos; clear messages; works on a phone-sized window | `resources/web` |
| N2 Scalability | Any number of app copies share the job queue; no work is tied to one copy | `job` |
| N3 Readable code | Three layers per feature, checked by `ArchitectureTest` | everywhere |
| N4 Latency, throughput | Clips made in parallel, connection pool, long work in the background | `video`, `database`, `job` |
| N5 Availability | Unfinished jobs go on after a restart or crash; orderly shutdown; three text models | `job`, `modelgateway` |
| N6 Fault tolerance | Every step saves its result and does only what is missing; videos are checked before they are saved | `production`, `video` |
| N7 Evals | 12 fixed ideas through all writing agents, a listening test, and 28 texts for the guardrails; every run is compared with the last one | `evaluation` |
| N8 Guardrails | Every text people send, and every text a model gets or answers | `guard` |
| N9 Tripwires | One hit stops the work; three in 10 minutes pause that person for 15; every hit is an alert | `guard` |
| N10 Rate limiting | Token bucket per person: 600 requests and 120 changes a minute; 5 sign-in tries, then one a minute | `guard`, `account` |
| N11 Caching | The same voice line or video clip is never made twice | `tool/FileCache` |
| N12 Access | People create their own account and reach only their own work; Viewer, Creator, Admin; hashed passwords; sign-out after 1 idle hour and at every restart | `account`, `web` |
| N13 Monitoring | Operations page and `/metrics` | `monitor` |
| N14 Logging | Readable in the terminal, JSON lines in files, and a table in the database, always with a trace ID | `config/Logs`, `monitor` |
| N15 Health checks | `/health/live` and `/health/ready` | `monitor` |
| N16 Retry, circuit breaker | Around every model and tool | `modelgateway` |
| N17 Tests | Unit tests, and a functional test from idea to three real MP4 files | `src/test` |
| N18 Tracing | One trace ID from the click through the job to each model call, saved for 14 days | `config/Trace`, `monitor` |
| N19 Alerting | Operations page, Mac notification, and a web address such as ntfy.sh | `monitor` |

### What is left

- **Phone calls** as alerts need a paid service such as Twilio. It would be one more `AlertChannel`.
- **More than one server** needs shared files (S3) and shared rate limits (Redis). The queue is ready for it.
- **Guardrail words are English.** For other languages only the story judge checks safety, and only on stories.
- **Before anyone else can reach the app:** HTTPS, new passwords, and a review of using Sachin's name.
- **Real motion and lip sync** need an AI video model.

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
| `GET /api/assets?storyId=` | Characters, places and props with their looks | Built |
| `POST /api/assets/design` | Finds them and writes their looks; approved looks stay | Built |
| `POST /api/assets/edit`, `draw`, `lock` | Changes, draws or locks one asset | Built |
| `GET /api/frames?episodeId=` | The pictures of an episode, and which are out of date | Built |
| `POST /api/frames/draw` | Draws one shot | Built |
| `GET /api/pictures`, `sounds`, `videos` `?name=` | One file, or the asked part of it | Built |
| `GET /api/voices?episodeId=` | The voices, lines and recordings of an episode | Built |
| `POST /api/voices/record`, `change` | Records one line; gives a speaker another voice | Built |
| `GET /api/video?episodeId=` | The video of an episode, if it is up to date, and what is missing | Built |
| `POST /api/productions/episode`, `all`, `series` | Starts a job: one step for one episode, one step for all episodes, or the whole series | Built |
| `GET /api/productions/progress?storyId=` | How far each episode is | Built |
| `GET /api/jobs`, `POST /api/jobs/cancel` | Background jobs | Built |
| `POST /api/session/sign-in`, `sign-up`, `sign-out`, `password`; `GET /api/session` | The signed-in person | Built |
| `GET /api/users`, `POST /api/users/add`, `role`, `password` | People (Admin) | Built |
| `GET /api/monitor`, `GET /api/monitor/trace?id=`, `GET /metrics` | How the app is running (Admin) | Built |
| `GET /api/evals`, `POST /api/evals/run` | Quality checks (Admin) | Built |
| `GET /health/live`, `/health/ready` | Health, without sign-in | Built |

Every other call needs a sign-in. Looking needs the role Viewer, changing needs Creator.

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
| 2026-12-24 | When a reply breaks one of our rules, the model is told which one, sees its own reply and may mend it, up to three times. |
| 2026-12-24 | Everything the app creates is stored in PostgreSQL. Pictures, audio and video will be files, with their location in the database. |
| 2026-12-24 | EpisodeWriter prompt v2: the first Gemini outline copied 81%, 51% and 38% of its phrases from the story. The prompt now asks for new events, and an episode that copies more than 30% is sent back. |
| 2026-12-24 | The code, not the AI, controls timing: every line gets enough seconds to be spoken, and an episode is stretched or trimmed to 40 to 70 seconds. |
| 2026-12-24 | No minimum number of shots: asking again was slow. A short episode may run 40 seconds instead, so shots keep their natural length. |
| 2026-12-24 | A busy Gemini model is left alone for 5 minutes, and a model that takes over 60 seconds counts as busy. |
| 2026-12-24 | AssetDesigner and FrameAgent stay separate agents and share one image tool, the `picture` feature. |
| 2026-12-24 | Pictures are drawn on the Mac by FLUX.2 klein 4B through mflux, free. The files are in `data/pictures`; the database keeps their names. |
| 2026-12-24 | People's names never reach the image model. Each character has a label, such as "the boy in the blue cap". A real person gets an invented cartoon look. |
| 2026-12-24 | A frame records the exact asset versions it used, so the app knows which pictures are out of date after a change. |
| 2026-12-24 | The screen draws shots one request at a time, so drawing can stop and continue. A job queue can replace this in B2. |
| 2026-12-24 | Cloudflare Workers AI is a second free way to draw, with the same FLUX.2 klein model. FLUX.1 Schnell was rejected because it cannot follow reference pictures. |
| 2026-12-24 | JSON2Video is not used: FFmpeg does the same without a watermark. Magic Hour may be tested for motion and lip sync after A6. |
| 2026-12-24 | Voices are spoken on the computer by Kokoro. Gemini's free voices were rejected: users report a limit of 10 requests a day, and one series has about 30 lines. |
| 2026-12-24 | `uv`, which already runs the picture model, also brings the voice model and FFmpeg. So there is nothing new to install by hand. |
| 2026-12-24 | The voice is recorded first and measured; the video is then cut to it. No line is ever cut off. |
| 2026-12-24 | Subtitles are drawn by Java, because not every FFmpeg can draw text, and Java can use any font on the computer. |
| 2026-12-24 | The job queue is a PostgreSQL table with SKIP LOCKED. It needs no extra server and is safe with many workers. |
| 2026-12-24 | Login works without Spring Boot, so it did not have to replace the web server. The JDK's PBKDF2 hashes passwords with 600,000 rounds. |
| 2026-12-24 | The circuit breaker is our own class of about 80 lines instead of Resilience4j: no new dependency, and the Gemini fallback uses the same one. |
| 2026-12-24 | Users Chirag (Creator) and Admin (Admin) start with the password 123456, as asked. The app listens only on this computer and reminds people to change it. |
| 2026-12-24 | The Narrator carries the story. The first videos had single sentences by people nobody had introduced. Now a screenplay must have a narrated opening, enough spoken words, and everyone named before they speak; `Storytelling` checks this. |
| 2026-12-24 | Everything belongs to the person who typed the idea. The web server checks every field that ends with "Id" and every file in one place, `Ownership`, and refuses a kind of ID it does not know. Older ideas belong to Chirag. |
| 2026-12-24 | Log lines are also saved in the table `log_lines`, once a second on a separate thread, so logging never slows down or stops the work. |
| 2026-12-24 | All long work is a background job on the server. Before, the browser did it one request at a time and locked the screen. Now the screen loads the page it shows again after every change, and only the button of the work that is going on waits. |
| 2026-12-24 | Three jobs run at the same time, so voices and screenplays do not wait for pictures. Pictures on this computer are still drawn one at a time. |
| 2026-12-24 | People are signed out after 10 minutes without a click, key or scroll, and whenever the app starts. Requests that the page makes on its own do not count as activity. |
| 2026-12-24 | The sign-out time is 1 hour instead of 10 minutes, because drawing pictures takes longer than that. |
| 2026-12-24 | Evals ask if a listener understands the episode, because the first videos passed every rule and still told no story. The listener gets only the lines, without names. The test is itself tested with one clear and one confusing episode. |
