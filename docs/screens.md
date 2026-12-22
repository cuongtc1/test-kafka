# Screens

Each screen has a **screen code** (`SCRxx`) and a **message area** (column "Message area").
The message area is the key prefix in `messages.properties` (see `docs/rules/messages.md`).

## Public (not logged in)

| Code | Screen | Message area | Main content | Service |
|---|---|---|---|---|
| SCR01 | Login | `login` | Email + password. Wrong credentials show an error; success redirects by role. | user |
| SCR02 | Student sign-up | `register` | Full name, email, password. Success → `UserRegistered` → welcome email. | user |

## Student (`STUDENT`)

| Code | Screen | Message area | Main content | Service |
|---|---|---|---|---|
| SCR03 | Course catalog | `catalog` | Grid of course tickets in the color of their topic's line: title, instructor, fee, **seats left**. Search, filter by topic. | course |
| SCR04 | Course detail | `course-detail` | Station sign with the courses before and after it on its line. Description, schedule, seats left, **Enroll** button. Once enrolled, the journey (requested, seat reserved, paid, enrolled) replaces the button. | course, enrollment |
| SCR05 | My courses | `my-enrollments` | Enrollments with status `PENDING → CONFIRMED / CANCELLED`, each as a journey **updated live** at every step of the saga, with the cancellation reason. | enrollment |
| SCR06 | Notifications | `notifications` | In-app notifications by day (enrollment succeeded/failed...), mark as read. Bell icon in the header. | notification |

## Admin (`ADMIN`)

| Code | Screen | Message area | Main content | Service |
|---|---|---|---|---|
| SCR07 | Dashboard | `dashboard` | A board of figures (courses, seats, enrollments, success rate) for a chosen period, enrollments per day, latest enrollments. | course, enrollment |
| SCR08 | Course management | `course-admin` | Course table, create/edit in a dialog, publish / unpublish. | course |
| SCR09 | Enrollment management | `enrollment-admin` | All enrollments, filter by status / course, event timeline of each enrollment, drawn as stations on a line. | enrollment |
| SCR10 | Kafka monitor | `event-monitor` | **Live event stream** (SSE), browse DLT messages, adjust the **payment failure rate** to exercise the compensation path. | notification, payment |

## Common layout

- **Header**: logo, user name, notification bell (students), log-out button.
- **Sidebar** (light, never a dark background): menu by role. Drawn as a line of stations; on a narrow screen it runs across the top.
- Action results are shown as **toasts**. The text comes from the `message` field returned by the backend; the frontend does not rewrite it.
- Colors: `docs/rules/ui-theme.md`.
