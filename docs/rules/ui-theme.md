# UI: light color palette

Requirement: **bright, friendly, suitable for an education product**. No dark background by default
(the demo on the shadcn repo uses a dark look; this project does not).

## Color tokens (shadcn CSS variables in `frontend/src/index.css`)

| shadcn token | Color | Hex | Used for |
|---|---|---|---|
| `--background` | Off-white blue | `#F8FAFC` | Page background |
| `--card` / `--popover` | White | `#FFFFFF` | Cards, dialogs |
| `--foreground` | Dark slate | `#1E293B` | Main text |
| `--muted-foreground` | Mid slate | `#64748B` | Secondary text |
| `--primary` | Bright indigo | `#4F46E5` | Primary buttons, links, active menu item |
| `--primary-foreground` | White | `#FFFFFF` | Text on primary buttons |
| `--secondary` | Light sky | `#E0F2FE` | Secondary buttons, badge backgrounds |
| `--muted` | Lightest slate | `#F1F5F9` | Quiet backgrounds (table headers, disabled areas) |
| `--accent` | Very light indigo | `#E0E7FF` | **Hover / focus background** of menu items, ghost buttons, selects (shadcn uses `accent` for this) |
| (extra) `--highlight` | Sunny yellow | `#FBBF24` | Highlights: "New", "Almost full" badges (dark `#1E293B` text on it) |
| `--destructive` | Rose red | `#E11D48` | Delete, errors, `CANCELLED` status |
| (extra) `--success` | Green | `#047857` | `CONFIRMED` status, success toasts |
| (extra) `--warning` | Orange | `#B45309` | `PENDING` status |
| `--border` / `--input` | Very light slate | `#E2E8F0` | Borders |
| `--ring` | Soft indigo | `#A5B4FC` | Focus ring |
| `--sidebar` | Very light indigo | `#EEF2FF` | Sidebar background |

shadcn declares colors with `oklch(...)`. When installing, convert the hex values above to oklch, keeping the same hue.

## Rules

- Normal text on a colored background must reach a contrast of **≥ 4.5:1** (WCAG AA). The palette above was measured:
  white on primary 6.3, on destructive 4.7, on success 5.5, on warning 5.0;
  dark text on accent 8.8; secondary text on the background 4.55.
- Enrollment status is always shown with **text or an icon**, never by color alone.
- Corner radius `--radius: 0.75rem` for a soft, friendly feel.
- Use tokens only; never write raw color codes in components. Tailwind classes follow the token names: `bg-primary`, `text-muted-foreground`, `bg-success text-success-foreground`, `bg-highlight`...
- The yellow is `--highlight`, not `--accent`: shadcn paints hovers with `accent`, and yellow hovers everywhere were too loud
  (decided in step 4.1).
