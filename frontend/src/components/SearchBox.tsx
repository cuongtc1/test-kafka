import { Search } from "lucide-react"
import { useEffect, useRef, useState } from "react"
import { Input } from "@/components/ui/input"
import { cn } from "@/lib/utils"

/** Waits this long after the last key stroke before searching, instead of one request per letter. */
const SEARCH_DELAY_MS = 300

/** A search input that calls `onSearch` with the trimmed text once the user stops typing. */
export function SearchBox({
	value,
	onSearch,
	placeholder,
	className,
}: {
	value: string
	onSearch: (q: string) => void
	placeholder: string
	className?: string
}) {
	const [text, setText] = useState(value)
	// The latest callback, without restarting the timer each time the parent renders a new function
	const search = useRef(onSearch)
	useEffect(() => {
		search.current = onSearch
	})

	// The URL changed from outside (back button): show its search text. Adjusted during render, as React advises,
	// rather than in an effect that would render twice
	const [shownValue, setShownValue] = useState(value)
	if (value !== shownValue) {
		setShownValue(value)
		setText(value)
	}

	useEffect(() => {
		if (text.trim() === value) {
			return
		}
		const timer = window.setTimeout(() => search.current(text.trim()), SEARCH_DELAY_MS)
		return () => window.clearTimeout(timer)
	}, [text, value])

	return (
		<div className={cn("relative w-full max-w-md", className)}>
			<Search className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground" />
			<Input
				type="search"
				aria-label={placeholder}
				placeholder={placeholder}
				maxLength={100}
				className="h-10 bg-card pl-9"
				value={text}
				onChange={(event) => setText(event.target.value)}
			/>
		</div>
	)
}
