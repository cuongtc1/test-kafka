import type { ReactNode } from "react"
import { useSearchParams } from "react-router"
import { LoadError } from "@/components/LoadError"
import { Pager } from "@/components/Pager"
import { SearchBox } from "@/components/SearchBox"
import { Button } from "@/components/ui/button"
import { Skeleton } from "@/components/ui/skeleton"
import { LineName } from "@/courses/LineName"
import { lineOf } from "@/courses/lines"
import type { CatalogCourse, Page, Topic } from "@/courses/types"
import { message } from "@/i18n/messages"
import { cn } from "@/lib/utils"
import { useApiGet, type ApiGetState } from "@/lib/useApiGet"
import { CourseTicket } from "./CourseTicket"
import { LinesArt } from "./LinesArt"
import { catalogApiPath, readCatalogQuery, toSearchParams, type CatalogQuery } from "./query"

/** SCR03: published courses, searchable by title or instructor, filtered by topic, 12 per page. */
export function CatalogPage() {
	const [params, setParams] = useSearchParams()
	const query = readCatalogQuery(params)
	const courses = useApiGet<Page<CatalogCourse>>(catalogApiPath(query))
	const topics = useApiGet<Topic[]>("/api/topics")

	const selected = topics.data?.find((topic) => topic.id === query.topicId)

	/** Any filter change goes back to page 1. Typing replaces the history entry; other changes add one. */
	function change(next: Partial<CatalogQuery>, replace = false) {
		setParams(toSearchParams({ ...query, page: 1, ...next }), { replace })
	}

	return (
		<div className="flex flex-col gap-6">
			<section className="relative overflow-hidden rounded-2xl border border-brand bg-accent">
				<LinesArt
					selected={selected ? lineOf(selected.name) : null}
					className="absolute inset-y-0 right-0 hidden h-full w-1/2 lg:block"
				/>
				<div className="relative flex flex-col gap-5 p-5 md:p-8 lg:max-w-[60%]">
					<div>
						<h1 className="font-heading text-4xl font-bold tracking-tight md:text-5xl">Where to next?</h1>
						<p className="mt-2">
							{courses.data
								? courseCount(courses.data.page.totalElements, selected?.name)
								: !courses.error && "Loading courses..."}
						</p>
					</div>
					<SearchBox
						value={query.q}
						onSearch={(q) => change({ q }, true)}
						placeholder="Search by title or instructor"
						className="[&_input]:h-11"
					/>
					<TopicFilter
						topics={topics.data ?? []}
						selected={query.topicId}
						onSelect={(topicId) => change({ topicId })}
					/>
				</div>
			</section>

			<Results courses={courses} onPage={(page) => change({ page })} />
		</div>
	)
}

function courseCount(count: number, topicName: string | undefined): string {
	const courses = count === 1 ? "1 course" : `${count} courses`
	return `${courses} open for enrollment${topicName ? ` on the ${topicName} line` : ""}`
}

/** Each topic is a line of the map; choosing one keeps only its stations. */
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
					variant={selected === id ? "default" : "outline"}
					aria-pressed={selected === id}
					className={cn("rounded-full px-3.5 font-semibold", selected !== id && "bg-card")}
					onClick={() => onSelect(id)}
				>
					{id === null ? name : <LineName topicName={name} />}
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
					<Skeleton key={i} className="h-60 rounded-2xl" />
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
	return (
		<div className={cn("flex flex-col gap-6 transition-opacity", loading && "opacity-60")} aria-busy={loading}>
			<CardGrid>
				{data.content.map((course) => (
					<CourseTicket key={course.id} course={course} />
				))}
			</CardGrid>
			<Pager number={data.page.number} totalPages={data.page.totalPages} onPage={onPage} />
		</div>
	)
}

function CardGrid({ children }: { children: ReactNode }) {
	return <div className="grid gap-5 sm:grid-cols-2 xl:grid-cols-3">{children}</div>
}
