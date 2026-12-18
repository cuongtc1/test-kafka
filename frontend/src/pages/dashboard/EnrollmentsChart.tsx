import { Bar, BarChart, CartesianGrid, XAxis, YAxis } from "recharts"
import { LoadError } from "@/components/LoadError"
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card"
import {
	type ChartConfig,
	ChartContainer,
	ChartLegend,
	ChartLegendContent,
	ChartTooltip,
	ChartTooltipContent,
} from "@/components/ui/chart"
import { Skeleton } from "@/components/ui/skeleton"
import { type DailyEnrollments, dailyPath, shortDay } from "@/dashboard/dashboard"
import { useApiGet } from "@/lib/useApiGet"

/** Labels and colors of the three series; the colors are the theme's chart tokens (green, red, amber). */
const CONFIG = {
	confirmed: { label: "Confirmed", color: "var(--chart-2)" },
	cancelled: { label: "Cancelled", color: "var(--chart-4)" },
	pending: { label: "Pending", color: "var(--chart-3)" },
} satisfies ChartConfig

/** Enrollments created per day over the last 14 days, stacked by their current status. */
export function EnrollmentsChart({ zone }: { zone: string }) {
	const daily = useApiGet<DailyEnrollments[]>(dailyPath(zone))
	return (
		<Card>
			<CardHeader>
				<CardTitle>Enrollments per day</CardTitle>
				<CardDescription>Last 14 days, by the status each enrollment has now.</CardDescription>
			</CardHeader>
			<CardContent>
				{daily.data ? (
					<ChartContainer config={CONFIG} className="h-64 w-full">
						<BarChart data={daily.data} accessibilityLayer>
							<CartesianGrid vertical={false} />
							<XAxis dataKey="day" tickLine={false} axisLine={false} tickFormatter={shortDay} />
							<YAxis allowDecimals={false} tickLine={false} axisLine={false} width={28} />
							<ChartTooltip
								content={<ChartTooltipContent labelFormatter={(day) => shortDay(String(day))} />}
							/>
							<ChartLegend content={<ChartLegendContent />} />
							<Bar dataKey="confirmed" stackId="day" fill="var(--color-confirmed)" />
							<Bar dataKey="cancelled" stackId="day" fill="var(--color-cancelled)" />
							<Bar dataKey="pending" stackId="day" fill="var(--color-pending)" radius={[4, 4, 0, 0]} />
						</BarChart>
					</ChartContainer>
				) : daily.error ? (
					<LoadError error={daily.error} onRetry={daily.reload} />
				) : (
					<Skeleton className="h-64" />
				)}
			</CardContent>
		</Card>
	)
}
