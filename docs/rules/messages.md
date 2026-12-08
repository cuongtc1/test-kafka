# Message rules (user-facing text)

## 1. Scope

| Message kind | Must live in a properties file? |
|---|---|
| Messages returned in a response (success, error, warning, info) | ✅ Yes |
| Exception messages that end up shown to the user | ✅ Yes |
| Validation errors (`@NotBlank`, `@Size`...) | ✅ Yes, via `message = "{key}"` |
| Cancellation reasons carried by Kafka events | ✅ Events carry only a **code** (`reasonCode` = key), never text |
| Logs, debug, internal messages users never see | ❌ May be written inline |

## 2. Files

- `platform/eduflow-common/src/main/resources/messages-common.properties`: the `common` area (used by many screens).
- `services/<service>/src/main/resources/messages.properties`: the screen areas that service serves.
- `MessageSource` loads both (basenames `messages,messages-common`).
- Language: **English**, encoding **UTF-8**.
- Frontend: messages the frontend creates itself (e.g. client-side form checks) live in `frontend/src/i18n/messages.ts`,
  grouped in exactly the same areas. Messages from the backend are **displayed as-is**; the frontend does not rewrite them.

## 3. Key naming

```
<area>.<type>.<name>
```

- `area`: `common`, or a screen message area from `docs/screens.md` (`login`, `catalog`, `course-admin`...).
  Business errors raised inside the saga (not tied to one screen) use the `saga` area.
- `type`: `error` | `success` | `info` | `warning` | `validation` | `confirm`
- `name`: camelCase, short and descriptive.

Examples: `common.error.notFound`, `login.error.badCredentials`, `course-admin.success.created`, `saga.error.seatUnavailable`.

## 4. File layout: grouped by area, fixed order

```properties
# ==================================================================
# COMMON — shared by many screens
# ==================================================================
common.error.internal=Something went wrong. Please try again later.
common.error.notFound=The requested data was not found.

# ==================================================================
# SCR01 — Login (login)
# ==================================================================
login.error.badCredentials=Incorrect email or password.

# ==================================================================
# SCR02 — Student sign-up (register)
# ==================================================================
register.success.created=Your account has been created.
register.validation.emailTaken=The email {0} is already in use.
```

- Area order: `common` → screens in ascending `SCR` code → `saga`.
- Within an area, sort keys by `type`, then by `name` (a→z).
- Parameters use `{0}`, `{1}`... (MessageFormat). A literal single quote must be written as `''`.

## 5. Usage in code

- Each service has one key-constants class (e.g. `CourseMessageKeys`) holding all of that service's keys.
  Key strings are not scattered through the code.
- `BusinessException` **accepts only a `MessageKey`**, never a `String` message, so the compiler blocks inline text.
- Responses contain `messageKey` (for machines) and `message` (resolved text, for humans).
- Every service has a `MessageKeysConsistencyTest`:
  1. Every key declared in the constants class exists in the properties file.
  2. Every key in the properties file is used (no orphan keys).
  3. Keys follow `<area>.<type>.<name>` and the area is one declared in `docs/screens.md`.
