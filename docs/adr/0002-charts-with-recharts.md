# ADR 0002: Charts with Recharts through shadcn/ui's chart component

- Status: Accepted
- Date: 2026-12-18

## Context

The admin dashboard (SCR07, step 7.1) shows enrollments per day for the last 14 days, stacked by status. Options:

1. **Plain HTML/CSS bars** (div + Tailwind): no dependency, but no axes, tooltip or legend unless written by hand,
   and every later chart repeats that work.
2. **Recharts through shadcn/ui's `chart` component**: shadcn's official chart building block. Recharts draws SVG
   charts from React components; shadcn's wrapper adds the tooltip, legend and colors from our CSS tokens.
3. **Another chart library** (Chart.js, ECharts, Nivo): capable, but outside the shadcn/ui set the project already
   uses, so styling it with our light palette is manual.

## Decision

Choose **(2)**: `recharts` (dependency added by `npx shadcn add chart`) and the generated
`src/components/ui/chart.tsx`, kept as generated like the other shadcn components.

## Consequences

- About 100 kB (gzip) more JavaScript. The dashboard route is loaded lazily (react-router `lazy`), so the chart code is
  only downloaded when an admin opens SCR07, not on the first load.
- Chart colors come from CSS variables (`--chart-1`... or our status tokens), so they follow the light palette
  (docs/rules/ui-theme.md) without raw color codes in components.
- New charts (step 7.2 and later) reuse the same component instead of adding another library.