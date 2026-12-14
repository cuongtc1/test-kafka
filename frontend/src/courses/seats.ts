/** "Almost full" from this many seats left (the seed has courses with 3 and 1 seats for the saga demos). */
export const ALMOST_FULL_AT = 3

export type SeatStatus = { kind: "full" | "almostFull" | "open"; label: string }

/** How the seats left are shown: always as text, the color only adds to it (docs/rules/ui-theme.md). */
export function seatStatus(seatsLeft: number): SeatStatus {
	if (seatsLeft <= 0) {
		return { kind: "full", label: "Full" }
	}
	const seats = `${seatsLeft} ${seatsLeft === 1 ? "seat" : "seats"} left`
	return seatsLeft <= ALMOST_FULL_AT
		? { kind: "almostFull", label: `Almost full: ${seats}` }
		: { kind: "open", label: seats }
}
