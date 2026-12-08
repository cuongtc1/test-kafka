@AGENTS.md

# Claude Code specifics

- At the start of a session read `docs/plan.md` to find the current step; at the end, update it.
- Use subagents for broad reading/exploration to keep the main context small. Do not write exploration results to new files.
- Before committing: `./mvnw spotless:apply`, then `./mvnw verify` (or `-pl <module> -am` for speed), then check `git diff --stat` against Rule 3 limits.
- The `obra/superpowers` plugin is **not enabled**. Use it only from step 8.4, when the user asks.
- The dev machine is modest (16 GB RAM, Docker limited to 6 GB). Do not run several heavy builds in parallel.
  Services run with `-Xmx256m`.
- The user chats in Vietnamese; reply in Vietnamese, but everything written into the repo is English.
