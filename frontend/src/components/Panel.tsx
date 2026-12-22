import type { ReactNode } from "react"
import { cn } from "@/lib/utils"

/**
 * A titled block of a page. `board`: an indicator board in aubergine, for figures that change by themselves; at most
 * one per page, the rest of the page stays light.
 */
export function Panel({
	title,
	description,
	action,
	board = false,
	children,
}: {
	title: string
	description?: string
	action?: ReactNode
	board?: boolean
	children: ReactNode
}) {
	return (
		<section
			className={cn(
				"flex min-w-0 flex-col gap-5 rounded-2xl p-5 md:p-6",
				board ? "bg-primary text-primary-foreground" : "border bg-card text-card-foreground",
			)}
		>
			<div className="flex flex-wrap items-start justify-between gap-3">
				<div className="flex min-w-0 flex-1 basis-56 flex-col gap-1">
					<h2 className="font-heading text-xl leading-tight font-bold">{title}</h2>
					{description && (
						<p className={cn("text-sm", board ? "text-primary-foreground/80" : "text-muted-foreground")}>
							{description}
						</p>
					)}
				</div>
				{action}
			</div>
			{children}
		</section>
	)
}
