# ChemiCall Project Rules

## AI Development Log (`docs/ai-development-log/`)

- **Per-phase log files:** Document each phase/branch in its own file under `docs/ai-development-log/` (e.g., `docs/ai-development-log/phase-3-ui-mvvm.md`) and keep `docs/ai-development-log.md` as the phase index.
- **Update only after a commit:** Never modify `docs/ai-development-log/` during intermediate uncommitted turns. Update it only after creating a Git commit.
- **Combine prompts per commit:** Combine all developer prompts that contributed to that commit into a single numbered entry (`### Entry N — <Title>`).
- **Format & grammar:**
  - Fix grammatical issues in developer prompts while preserving their original meaning and technical instructions.
  - Format each entry using the existing GitHub alert dialog structure:
    - `> [!NOTE] **Developer Prompt**`
    - `> [!TIP] **Agent Response**`
  - Add `**Resulting Commit:** \`<hash>\` — \`<commit message>\`` directly underneath the response block.

## Git Workflow

- **Branch naming:** Always use prefixed branch names (`feat/`, `refactor/`, `fix/`, `docs/`, `chore/`) instead of issue IDs (e.g., `feat/socketio-webrtc-client`, not `2-...`).

## Architecture & Java Conventions

- **Layering:**
  - `domain.*`: Pure domain models, repository interfaces, and service interfaces (no Android, Room, `data.*`, or `remote.*` dependencies).
  - `data.local.*`: Room database, entities, DAOs, type converters, and MapStruct mappers.
  - `data.repository.*`: Repository implementations with explicit `@Inject` constructors.
  - `remote.*`: External communication — signaling DTOs (`remote.dto.*`), Socket.IO client (`remote.socketio.*`), WebRTC (`remote.webrtc.*`), and remote service implementations (`remote.service.*`).
  - `di.*`: Dagger Hilt modules.
- **Java style:**
  - Use `@NotNull` / `@Nullable` (`org.jetbrains.annotations`) on Java `record` components rather than compact constructors.
  - Use Lombok for local entity/utility boilerplate, MapStruct for entity–domain mapping, and explicit `@Inject` constructors on Hilt-managed classes.
