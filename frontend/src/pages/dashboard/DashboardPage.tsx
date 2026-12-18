import { useState } from "react"
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select"
import { browserTimeZone, type Period, PERIODS } from "@/dashboard/dashboard"
import { EnrollmentsChart } from "./EnrollmentsChart"
import { LatestEnrollmentsCard } from "./LatestEnrollmentsCard"
import { StatCards } from "./StatCards"

/**
 * SCR07: the admin's overview. The period select changes the enrollment and success-rate cards; days are counted in
 * the browser's time zone, sent along with each request.
 */
export function DashboardPage() {
	const [period, setPeriod] = useState<Period>("WEEK")
	const zone = browserTimeZone()

	return (
		<div className="flex flex-col gap-6">
			<div className="flex flex-wrap items-center justify-between gap-3">
				<h1 className="font-heading text-2xl font-semibold">Dashboard</h1>
				<Select value={period} onValueChange={(value) => setPeriod(value as Period)}>
					<SelectTrigger className="w-40" aria-label="Period">
						<SelectValue />
					</SelectTrigger>
					<SelectContent>
						{PERIODS.map(({ value, label }) => (
							<SelectItem key={value} value={value}>
								{label}
							</SelectItem>
						))}
					</SelectContent>
				</Select>
			</div>
			<StatCards period={period} zone={zone} />
			<EnrollmentsChart zone={zone} />
			<LatestEnrollmentsCard />
		</div>
	)
}
