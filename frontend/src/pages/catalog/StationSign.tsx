import { ArrowLeft, ArrowRight } from "lucide-react"
import { Link } from "react-router"
import { lineColor, lineOf, neighbours } from "@/courses/lines"
import type { CatalogCourse, CourseDetail, Page } from "@/courses/types"
import { useApiGet } from "@/lib/useApiGet"
import { cn } from "@/lib/utils"

/**
 * The course's name as on a platform: large, over the topic's line, with the stations before and after it. Those come
 * from the catalog of the same topic (50 courses at most, its maximum page); until it answers they are left out.
 */
export function StationSign({ course, from }: { course: CourseDetail; from: string }) {
	const line = useApiGet<Page<CatalogCourse>>(`/api/courses?topicId=${course.topicId}&size=50`)
	const { previous, next } = neighbours(line.data?.content ?? [], course.id)
	return (
		<header
			style={lineColor(lineOf(course.topicName))}
			className="overflow-hidden rounded-2xl border bg-card text-center text-card-foreground"
		>
			<div className="flex flex-col items-center gap-3 px-5 pt-6 pb-8">
				<p className="font-semibold">{course.topicName}</p>
				<h1 className="font-heading text-4xl leading-tight font-bold tracking-tight text-balance md:text-5xl">
					{course.title}
				</h1>
			</div>
			<div className="relative h-5 bg-(--line)" aria-hidden>
				<span className="absolute top-1/2 left-1/2 size-10 -translate-1/2 rounded-full border-7 border-foreground bg-card" />
			</div>
			<nav
				aria-label="Other courses on this line"
				className="flex min-h-14 items-center justify-between gap-6 px-4 py-3 text-sm font-semibold"
			>
				{previous ? <Neighbour course={previous} from={from} direction="previous" /> : <span />}
				{next && <Neighbour course={next} from={from} direction="next" />}
			</nav>
		</header>
	)
}

function Neighbour({
	course,
	from,
	direction,
}: {
	course: CatalogCourse
	from: string
	direction: "previous" | "next"
}) {
	const Arrow = direction === "previous" ? ArrowLeft : ArrowRight
	return (
		<Link
			to={`/courses/${course.id}`}
			state={{ from }}
			className={cn(
				"flex items-center gap-2 rounded-lg px-2 py-1 text-left hover:bg-accent",
				direction === "next" && "flex-row-reverse text-right",
			)}
		>
			<Arrow className="size-4 shrink-0" />
			{course.title}
		</Link>
	)
}
