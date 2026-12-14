import { ChevronLeft, ChevronRight } from "lucide-react"
import { Button } from "@/components/ui/button"

/** Previous / Next for a Spring Data page. `number` is 0-based (the API's); `onPage` gets a 1-based page (the URL's). */
export function Pager({
	number,
	totalPages,
	onPage,
}: {
	number: number
	totalPages: number
	onPage: (page: number) => void
}) {
	if (totalPages <= 1) {
		return null
	}
	return (
		<nav className="flex items-center justify-center gap-3" aria-label="Pages">
			<Button variant="outline" disabled={number === 0} onClick={() => onPage(number)}>
				<ChevronLeft data-icon="inline-start" />
				Previous
			</Button>
			<span className="text-sm text-muted-foreground">
				Page {number + 1} of {totalPages}
			</span>
			<Button variant="outline" disabled={number + 1 >= totalPages} onClick={() => onPage(number + 2)}>
				Next
				<ChevronRight data-icon="inline-end" />
			</Button>
		</nav>
	)
}
