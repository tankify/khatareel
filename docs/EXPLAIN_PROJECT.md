# KathaReel explained

Read this first if you are new to the code. It tells what KathaReel does, what we planned, what changed on the way and why, and where to find it all in the code.

- [What it does](#what-it-does)
- [How it works](#how-it-works)
- [What we planned, and what we built](#what-we-planned-and-what-we-built)
- [How it grew: problems and turning points](#how-it-grew-problems-and-turning-points)
- [The main decisions](#the-main-decisions)
- [Finding your way in the code](#finding-your-way-in-the-code)
- [What is not finished](#what-is-not-finished)

## What it does

You type one idea:

> A boy, Yuvraj, is sitting on a bench in Shivaji Park in Mumbai. He looks around and finds Sachin Tendulkar practising. He goes to him and asks for cricket tips.

KathaReel turns it into a story, three episodes, and one narrated video per episode, with the same characters, places and voices in all of them. It runs on one Mac with free models.

## How it works

```mermaid
flowchart LR
    I[Idea] --> S[Story writer<br>and judge]
    S --> P{You pick<br>a story}
    P --> E[Episode<br>writer]
    E --> W[Screenplay<br>writer]
    W --> A[Asset designer:<br>looks, drawn<br>and locked]
    A --> F[Frame agent:<br>one picture<br>per shot]
    W --> V[Voice agent:<br>one voice per<br>character]
    F --> C[Episode creator:<br>MP4 with<br>subtitles]
    V --> C
```

| Step | Who does it | Input | Output | Uses AI? |
|---|---|---|---|---|
| 1 | `StoryWriter` | the idea | 3 stories | Text model |
| 2 | `StoryJudge` | idea and stories | scores for hook, arc and fit; is it safe? | Text model |
| 3 | `EpisodeWriter` | the picked story | 3 episodes with cliffhangers | Text model |
| 4 | `ScreenplayWriter` | one episode | scenes and shots with narration and dialogue | Text model |
| 5 | `AssetDesigner` | all shots | one written look and picture per character, place and prop | Text and image model |
| 6 | `FrameAgent` | a shot and its locked looks | one picture | Image model |
| 7 | `VoiceAgent` | a line and its speaker | a sound file and its exact length | Speech model |
| 8 | `EpisodeCreator` | pictures and voices | one MP4 | No, FFmpeg |

Every result is saved at once. You can redo any step alone, and the app knows what became out of date because of it.

## What we planned, and what we built

The first design was a diagram of a large online platform with separate services. We kept its ideas and its shape, but built them as **one Java application with strict modules**, because that is far easier to run, debug and understand. A module can become its own service when its load requires it.

| Planned | Built | Why it changed |
|---|---|---|
| Separate services behind an API gateway | One application with a small web server | One laptop, one developer |
| Mocked models | Real ones: Gemini, FLUX.2 klein, Kokoro | Free ones exist and prove that the design works |
| A shot planner as its own agent | `ScreenplayWriter` makes the shots | A story and its shots belong together |
| First and last frame of each shot, animated by a video model | One picture per shot, moved slowly by FFmpeg | AI video costs money or needs a stronger computer |
| Timing for every word, for lip sync | The length of every line | Enough for pictures and subtitles |
| Redis cache, object store, CDN | Folders behind `FileStore` and `FileCache` | Same interface, nothing to install |
| A queue product | A PostgreSQL table | The database was already there |
| Spring Boot for login | Own login on the same web server | It did not need a framework yet |
| Automatic shot check, background music, phone alerts | Not built yet | See [What is not finished](#what-is-not-finished) |

We built the functional requirements first (part A in [PLAN.md](PLAN.md)), step by step, each with something to try on the screen. Then we added the non-functional ones (part B).

## How it grew: problems and turning points

These explain code that may look strange at first.

**1. The judge was happy, but there was not enough story.** Gemini's first stories were mostly one scene each, and the first outline copied 81%, 51% and 38% of its phrases from the story. So `EpisodeWriter` must now invent new events, and `CopyCheck` sends an episode back when more than 30% is copied.

**2. A strict rule made everything slow.** Every episode had to have at least 10 shots, and the model was asked again and again. We removed the rule. A shorter episode is better than a stretched one.

**3. Free models are often busy.** `FallbackTextModel` asks the next free Gemini model, and a circuit breaker leaves a busy one alone for five minutes.

**4. Characters must look the same in every picture.** Words are not enough for that. So every look is drawn once and *locked*, and each shot is drawn with the locked pictures as references. A look has versions, and a picture remembers which versions it used. When a look changes, `DrawFrames` can tell which pictures are out of date.

**5. Real names do not belong in a picture model.** `NameMask` replaces them with labels such as "the boy in the blue cap". A real person gets an invented cartoon look.

**6. The first videos told no story.** This was the biggest lesson. All tests passed, but people nobody had introduced said single sentences: "I failed again." "What went wrong?" The instructions had asked for a *film* script, while the pictures stand still. Now the Narrator carries the story, and `Storytelling` rejects a screenplay when:

- it does not open with the Narrator setting the scene
- it has too few spoken words, or too many silent shots
- someone speaks before the Narrator has named them
- the last shot has no line that ends the episode

**7. Our checks had not noticed.** They checked rules, not understanding. So the evals got a *listening test*: a model hears only the lines, without names, and must tell what happened. The test itself is tested with one clear and one confusing episode.

**8. Correcting one mistake made another.** A small model was told what was wrong, but not shown its own answer, so it started again from zero. Now `Prompt.withCorrection` includes the last reply, and the model mends only that.

**9. Long work locked the screen.** The browser drew pictures one request at a time. Now all long work is a background job on the server. You can move around, sign out or close the page, and the work goes on.

**10. Stories are private.** At first everyone who signed in saw everything. Now `Ownership` checks every ID and every file name of each request in one place. A kind of ID that it does not know is refused, so a new feature cannot forget the check.

## The main decisions

The full list with dates is in [PLAN.md](PLAN.md#decisions). These shape the code most.

### Structure

| Decision | Instead of | Why |
|---|---|---|
| One package per feature, each with `domain`, `application` and `adapter` | One package per technical layer | You find everything about voices in `voice`. `ArchitectureTest` fails the build when a layer or feature is crossed |
| Ports such as `TextModel`, `ImageModel`, `SpeechModel`, `VideoMaker` | Calling a provider directly | A new model is one new class |
| Only two libraries: Jackson and the PostgreSQL driver | Spring Boot, Resilience4j, HikariCP | Few moving parts, and every line can be read here. The price: we maintain a small web server, connection pool and circuit breaker ourselves |
| `Features` connects everything by hand | A framework that does it | One file shows how the app fits together |

### AI

| Decision | Instead of | Why |
|---|---|---|
| One agent, one job | One large prompt | Each can be redone, tested and improved alone |
| The code checks and counts; the AI writes | Trusting the model | Models are good at stories and poor at sums. Timing, limits and scores are always calculated by code |
| Prompts are numbered files | Prompts inside the code | A change is visible, and evals show which prompt changed |
| Voice first, then video | Video first | The video is cut to the measured voice, so no line is ever cut off |
| Models on the Mac for pictures and voices | Paid services | Free, no daily limit. A look takes about 11 seconds, a shot about 46 seconds on a Mac with 24 GB of memory |

### Reliability and safety

| Decision | Instead of | Why |
|---|---|---|
| Job queue in PostgreSQL, with `SKIP LOCKED` and heartbeats | Kafka or RabbitMQ | Nothing more to run. Many copies of the app can share it, and a job goes on after a crash |
| Every step does only what is missing | Starting again after a failure | A restart in the middle of 30 pictures loses at most one |
| Cache keys describe everything a file depends on | Expiry times | A change always gives a new file, so the cache can never be wrong. Changing one line makes one clip again, not twelve |
| One trace ID from the click to the last model call | Searching logs by time | It is in log lines, jobs, steps and error messages |
| Guardrails before and after every text model | Only on what people type | Models can also write something unsuitable |

## Finding your way in the code

Start with these five files, in this order:

1. `Features.java`: every part and how they are connected
2. `screenplay/application/ScreenplayWriter.java`: a typical agent, with its rules in `screenplay/domain`
3. `modelgateway/application/JsonModel.java`: how a model is asked and corrected
4. `production/application/EpisodeMaker.java`: the steps from screenplay to video
5. `job/JobQueue.java`: how work goes on in the background

| I want to | Look at |
|---|---|
| Change how stories are told | `resources/prompts`; then run the evals |
| Add a text model | `TextModelFactory` and one new class beside it |
| Add an AI video model | the port `VideoMaker` |
| Add a voice | `VoiceLibrary` |
| Add a table or column | a new numbered file in `resources/db`, and its name in `SchemaMigrator` |
| Add a page to the screen | `resources/web/app.js`, and a file beside it |
| Add an ID to a request | also add its owner query to `Ownership` |
| Understand a failure | the trace ID, on the Operations page |

The best overview of the whole product in action is `WholeSeriesTest`. It signs in, types an idea, makes three real videos, changes one line, and checks that another person can reach none of it.

## What is not finished

| Open | What it needs |
|---|---|
| Moving people and lip sync | An AI video model behind `VideoMaker` |
| Checking pictures automatically and redrawing bad ones | A model that compares faces with the locked look |
| Background music | Free music and one more FFmpeg step |
| Phone calls as alerts | A paid service behind `AlertChannel` |
| Running on several servers | Shared files (S3) and shared rate limits (Redis) |
| Guardrails for other languages | Their word lists are English only |
| Automatic tests on every push, backups, a load test | Not set up yet |
| Going public | HTTPS, new passwords, and a decision about using Sachin Tendulkar's name |

## Other documents

- [README](../README.md): how to install, run and watch the app
- [REQUIREMENTS](REQUIREMENTS.md): the original brief
- [PLAN](PLAN.md): steps, data model, web API and all decisions with dates
- [ENGINEERING_RULES](ENGINEERING_RULES.md): the rules every change follows
