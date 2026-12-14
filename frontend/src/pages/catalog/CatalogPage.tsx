import { CalendarDays, ChevronLeft, ChevronRight, Search, UserRound } from "lucide-react"
import { useEffect, useRef, useState, type ReactNode } from "react"
import { Link, useLocation, useSearchParams } from "react-router"
import { LoadError } from "@/components/LoadError"
import { Badge } from "@/components/ui/badge"
import { Button } from "@/components/ui/button"
import { Input } from "@/components/ui/input"
import { Skeleton } from "@/components/ui/skeleton"
import { SeatBadge } from "@/courses/SeatBadge"
import type { CatalogCourse, Page, Topic } from "@/courses/types"
import { message } from "@/i18n/messages"
import { formatDateRange, formatPrice } from "@/lib/format"
import { cn } from "@/lib/utils"
import { useApiGet, type ApiGetState } from "@/lib/useApiGet"
import { catalogApiPath, readCatalogQuery, toSearchParams, type CatalogQuery } from "./query"

/** Waits this long after the last key stroke before searching, instead of one request per letter. */
const SEARCH_DELAY_MS = 300

/** SCR03: published courses, searchable by title or instructor, filtered by topic, 12 per page. */
export function CatalogPage() {
	const [params, setParams] = useSearchParams()
	const query = readCatalogQuery(params)
	const courses = useApiGet<Page<CatalogCourse>>(catalogApiPath(query))
	const topics = useApiGet<Topic[]>("/api/topics")

	/** Any filter change goes back to page 1. Typing replaces the history entry; other changes add one. */
	function change(next: Partial<CatalogQuery>, replace = false) {
		setParams(toSearchParams({ ...query, page: 1, ...next }), { replace })
	}

	return (
		<div className="flex flex-col gap-6">
			<div>
				<h1 className="font-heading text-2xl font-semibold">Course catalog</h1>
				<p className="text-muted-foreground">
					{courses.data
						? `${courses.data.page.totalElements} courses open for enrollment`
						: !courses.error && "Loading courses..."}
				</p>
			</div>

			<div className="flex flex-col gap-3">
				<SearchBox value={query.q} onSearch={(q) => change({ q }, true)} />
				<TopicFilter
					topics={topics.data ?? []}
					selected={query.topicId}
					onSelect={(topicId) => change({ topicId })}
				/>
			</div>

			<Results courses={courses} onPage={(page) => change({ page })} />
		</div>
	)
}

function SearchBox({ value, onSearch }: { value: string; onSearch: (q: string) => void }) {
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
		<div className="relative max-w-md">
			<Search className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground" />
			<Input
				type="search"
				aria-label="Search courses"
				placeholder="Search by title or instructor"
				maxLength={100}
				className="bg-card pl-9"
				value={text}
				onChange={(event) => setText(event.target.value)}
			/>
		</div>
	)
}

function TopicFilter({
	topics,
	selected,
	onSelect,
}: {
	topics: Topic[]
	selected: string | null
	onSelect: (topicId: string | null) => void
}) {
	const choices = [{ id: null, name: "All topics" }, ...topics]
	return (
		<div className="flex flex-wrap gap-2" role="group" aria-label="Filter by topic">
			{choices.map(({ id, name }) => (
				<Button
					key={id ?? "all"}
					size="sm"
					variant={selected === id ? "default" : "outline"}
					aria-pressed={selected === id}
					className={cn("rounded-full", selected !== id && "bg-card")}
					onClick={() => onSelect(id)}
				>
					{name}
				</Button>
			))}
		</div>
	)
}

function Results({ courses, onPage }: { courses: ApiGetState<Page<CatalogCourse>>; onPage: (page: number) => void }) {
	const { data, error, loading, reload } = courses
	if (error) {
		return <LoadError error={error} onRetry={reload} />
	}
	if (data === undefined) {
		return (
			<CardGrid>
				{Array.from({ length: 6 }, (_, i) => (
					<Skeleton key={i} className="h-44 rounded-xl" />
				))}
			</CardGrid>
		)
	}
	if (data.content.length === 0) {
		return (
			<p className="rounded-xl border bg-card p-8 text-center text-muted-foreground">
				{message("catalog.info.noResults")}
			</p>
		)
	}
	const { number, totalPages } = data.page
	return (
		<div className={cn("flex flex-col gap-6 transition-opacity", loading && "opacity-60")} aria-busy={loading}>
			<CardGrid>
				{data.content.map((course) => (
					<CourseCard key={course.id} course={course} />
				))}
			</CardGrid>
			{totalPages > 1 && (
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
			)}
		</div>
	)
}

function CardGrid({ children }: { children: ReactNode }) {
	return <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">{children}</div>
}

function CourseCard({ course }: { course: CatalogCourse }) {
	const { search } = useLocation()
	return (
		<Link
			to={`/courses/${course.id}`}
			state={{ from: search }} // the detail's "back" link returns to these filters
			className="group flex flex-col gap-3 rounded-xl border bg-card p-5 text-card-foreground transition hover:border-primary/40 hover:shadow-md focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none"
		>
			<Badge variant="secondary">{course.topicName}</Badge>
			<h2 className="font-heading text-lg leading-snug font-semibold group-hover:text-primary">{course.title}</h2>
			<div className="flex flex-col gap-1 text-sm text-muted-foreground">
				<span className="flex items-center gap-2">
					<UserRound className="size-4" />
					{course.instructor}
				</span>
				<span className="flex items-center gap-2">
					<CalendarDays className="size-4" />
					{formatDateRange(course.startsOn, course.endsOn)}
				</span>
			</div>
			<div className="mt-auto flex items-center justify-between gap-2 pt-2">
				<span className="font-semibold">{formatPrice(course.price)}</span>
				<SeatBadge seatsLeft={course.seatsLeft} />
			</div>
		</Link>
	)
}
