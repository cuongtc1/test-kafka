import { useState } from "react"
import { PageHeader } from "@/components/PageHeader"
import { SelectBox } from "@/components/SelectBox"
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
			<PageHeader
				title="Dashboard"
				actions={
					<SelectBox
						aria-label="Period"
						className="w-44"
						value={period}
						choices={PERIODS}
						onChange={setPeriod}
					/>
				}
			/>
			<StatCards period={period} zone={zone} />
			<EnrollmentsChart zone={zone} />
			<LatestEnrollmentsCard />
		</div>
	)
}
