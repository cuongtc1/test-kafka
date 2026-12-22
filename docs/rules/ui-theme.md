# UI: the transit map

Requirement: **bright, friendly, suitable for an education product**. No dark background by default.

The idea (step 7.3): EduFlow is a transit network. **Every course topic is a line with its own color, and every
enrollment is a journey** whose stations are the saga steps. The colors come from station signage: yellow and aubergine.

## Color tokens (shadcn CSS variables in `frontend/src/index.css`)

| Token | Color | Hex | Used for |
|---|---|---|---|
| (extra) `--brand` | Signage yellow | `#FFC72C` | Header band, login panel, icon on the active menu item. Text on it: `--brand-foreground` (aubergine) |
| `--primary` | Aubergine | `#5E1748` | Primary buttons, links, active menu item, the enrollment line |
| `--primary-foreground` | White | `#FFFFFF` | Text on primary buttons |
| `--background` | White with a hint of aubergine | `#FAF7FA` | Page background |
| `--card` / `--popover` / `--sidebar` | White | `#FFFFFF` | Cards, dialogs, sidebar |
| `--foreground` | Aubergine ink | `#2B1427` | Main text |
| `--muted-foreground` | Soft aubergine grey | `#6F5C6A` | Secondary text |
| `--secondary` | Pale aubergine | `#F3E3EE` | Secondary buttons, badge backgrounds |
| `--muted` | Palest aubergine | `#F3EEF2` | Quiet backgrounds (table headers, disabled areas) |
| `--accent` | Pale yellow | `#FFF0C2` | **Hover / focus background** of menu items, ghost buttons, selects (shadcn uses `accent` for this) |
| (extra) `--highlight` | Signage yellow | `#FFC72C` | "New", "Almost full" badges |
| `--destructive` | Signal red | `#C62A1E` | Delete, errors, `CANCELLED` status |
| (extra) `--success` | Green | `#0A7650` | `CONFIRMED` status, success toasts |
| (extra) `--warning` | Burnt orange | `#A8500A` | `PENDING` status |
| `--border` / `--input` | Light aubergine grey | `#E5DBE2` | Borders |
| `--ring` | Mid aubergine | `#A9568F` | Focus ring |

### Lines

| Token | Topic | Hex |
|---|---|---|
| `--line-programming` | Programming | `#1D4ED8` |
| `--line-data` | Data | `#0C9A8D` |
| `--line-design` | Design | `#B5179E` |
| `--line-business` | Business | `#EB681D` |
| `--line-other` | Any other topic | `#6B7280` |

`src/courses/lines.ts` maps a topic name to its line. `style={lineColor(line)}` sets `--line` on an element; everything
inside then uses `bg-(--line)`, `stroke-(--line)`... The four colors were chosen by calculation: they stay apart for
readers with red-green color blindness (ΔE ≥ 9.7 between any two, target 8) and reach ≥ 3:1 on white.

shadcn declares colors with `oklch(...)`; the hex value is in the comment next to each one.

## Type

- Headings: **Barlow** (`font-heading`, weights 600 and 700), drawn after highway and transit signs.
- Everything else: **Geist** (`font-sans`).

## Rules

- Normal text on a colored background must reach a contrast of **≥ 4.5:1** (WCAG AA). The palette above was measured:
  ink on background 16.0, on yellow 10.9; aubergine on yellow 7.9; white on primary 12.4, on destructive 5.6,
  on success 5.6, on warning 5.5; secondary text on background 5.8, on muted 5.4, on accent 5.4.
- **Line colors are for marks only** (lines, stations, stripes), never for text: teal and orange are too light for it.
  A line always comes with the name of its topic, never the color alone.
- On yellow, a line needs a white casing around it: teal and orange only reach about 2:1 on it.
- Enrollment status is always shown with **text or an icon**, never by color alone.
- **Boards**: live figures (dashboard numbers, live events) sit on an aubergine panel with yellow figures, like a
  departure board. One board per page; everything else stays on white panels.
- No native `<select>` or date input: their pop-ups belong to the browser and ignore the palette. Use `SelectBox` and
  `DateField` (`src/components`).
- Tables use `DataTable`: below 768 px each row becomes a block, and a cell shows its `data-label` in front.
- Text from outside (exception messages, JSON) needs `wrap-anywhere`: one long class name is wider than a phone.
- Corner radius `--radius: 0.75rem` for a soft, friendly feel.
- Use tokens only; never write raw color codes in components. Tailwind classes follow the token names: `bg-primary`,
  `text-muted-foreground`, `bg-brand text-brand-foreground`...
- Hovers use the pale `--accent`, never the full yellow: loud yellow hovers everywhere were rejected in step 4.1.
- Decorative motion stops under `prefers-reduced-motion`.
