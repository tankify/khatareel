# KathaReel: read this first

We are building a platform that turns a one-line idea into a story, then episodes, then one video per episode. It should be a very well engineered application, built step by step.

Before changing anything, read:

1. `docs/REQUIREMENTS.md`: the original brief
2. `docs/PLAN.md`: the steps, their status and past decisions
3. `docs/ENGINEERING_RULES.md`: the rules every change follows
4. `docs/EXPLAIN_PROJECT.md`: how the project grew, and why the code looks as it does

## Ground rules

- Code must be readable, maintainable, scalable and easy to debug. Follow SOLID, and use a design pattern only where it helps.
- Keep the layers: `domain`, `application`, `adapter`. `ArchitectureTest` checks them.
- Functional requirements (part A) come first, then non-functional ones (part B).
- Explain the design of a step and get agreement before coding it.
- The build must pass on the Mac before a step counts as done. Prefer few, well-known dependencies.
- Every step comes with tests and something to try on the web screen.
- Prefer free tools. Ask before adding anything paid.
- Keys live only in `.env`. Never print, log or commit them.
- After each step, update the status and decisions in `docs/PLAN.md`. After a turning point, also update `docs/EXPLAIN_PROJECT.md`.
