# Message rules (user-facing text)

## 1. Scope

| Message kind | Must live in a properties file? |
|---|---|
| Messages returned in a response (success, error, warning, info) | ✅ Yes |
| Exception messages that end up shown to the user | ✅ Yes |
| Validation errors (`@NotBlank`, `@Size`...) | ✅ Yes, via `message = "{key}"` |
| Cancellation reasons carried by Kafka events | ✅ Events carry only a **code** (`reasonCode` = key), never text |
| Logs, debug, internal messages users never see | ❌ May be written inline |
| Email subjects and bodies | ❌ Mail templates instead, see section 7 |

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
register.error.emailTaken=The email {0} is already in use.
register.success.created=Your account has been created.
```

- Area order: `common` → screens in ascending `SCR` code → `saga`.
- Within an area, sort keys by `type`, then by `name` (a→z).
- Placeholders:
  - `validation` keys are Bean Validation messages: use the annotation's attribute names, e.g. `Must be at most {max} characters.`
  - every other key uses MessageFormat indexes: `{0}`, `{1}`...
- **Never use a single quote** (write "does not", not "doesn't"). MessageFormat treats `'` as an escape character
  and Spring only applies MessageFormat when arguments are passed, so the same text would render differently.

## 5. Usage in code

- Keys are declared as constants of an **enum implementing `MessageKey`** (e.g. `CommonMessageKey`, `CourseMessageKey`).
  An enum cannot be instantiated ad hoc, so every key lives in one place. Key strings are not scattered through the code.
- `BusinessException` **accepts only a `MessageKey`**, never a `String` message, so the compiler blocks inline text:
  `throw BusinessException.notFound(CourseMessageKey.COURSE_NOT_FOUND, courseId);`
- Bean Validation annotations need compile-time constants, so `validation` keys also get a template constant:
  `@NotBlank(message = CommonValidation.REQUIRED)` where `REQUIRED = "{common.validation.required}"`.
- Error responses (`ApiErrorResponse`) contain `messageKey` (for programs) and `message` (resolved text, for people);
  validation failures add `fieldErrors`, each with its own `messageKey` and `message`.
  Success responses that show a message use `MessageResolver` the same way.
- Every service loads both files: `spring.messages.basename: messages,messages-common`.
- Do **not** put class-level `@Validated` on controllers: it disables Spring MVC's built-in method validation,
  and constraints on `@RequestParam` / `@PathVariable` are silently ignored.

## 6. Enforcement: `MessageKeysConsistencyTest`

Every service has a `MessageKeysConsistencyTest` extending `AbstractMessageKeysConsistencyTest`
(from the `eduflow-common` **test-jar**). It reports every violation at once:

1. Every key declared in the service's key enums has a text, and every text belongs to a declared key (no orphans).
2. No duplicate keys; every key matches `<area>.<type>.<name>`.
3. Only the areas the service declares (from `docs/screens.md`), in that order, as contiguous blocks; sorted inside each area.
4. No single quotes; placeholder style matches the key type; non-validation texts are valid MessageFormat patterns.

```xml
<dependency>
	<groupId>com.eduflow</groupId>
	<artifactId>eduflow-common</artifactId>
	<type>test-jar</type>
	<scope>test</scope>
</dependency>
```

## 7. Emails: mail templates, not properties

An email body is long and spans many lines; a `messages.properties` entry is one line. So emails are **templates**:

- One enum constant per email (`MailTemplate` in notification-service) holds its **subject** and the **name of the file**
  with its body, e.g. `ENROLLMENT_CONFIRMED("You are enrolled in {1}", "enrollment-confirmed.txt")`.
- The body files are **plain text** (`.txt`, UTF-8, LF), written like a normal email, in the folder set by
  `eduflow.notification.mail.template-location`: `classpath:mail/` by default, or `file:/some/folder/` to edit the
  texts without a rebuild.
- `{0}`, `{1}`... in the subject and the body are replaced by the arguments, in order; the enum constant's comment lists
  them. A placeholder without an argument stops the email (an exception) rather than sending "Hello {0}".
- Text that also appears elsewhere (a cancellation reason) is resolved from `messages.properties` first and passed in
  as an argument.
