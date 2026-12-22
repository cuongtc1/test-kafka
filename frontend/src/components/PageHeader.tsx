import type { ReactNode } from "react"

/** The title of a page as a station on the track that crosses the page; `actions` stand on the right. */
export function PageHeader({
	title,
	children,
	actions,
}: {
	title: string
	/** A line of text under the title. */
	children?: ReactNode
	actions?: ReactNode
}) {
	return (
		<header className="flex flex-col gap-4">
			<div className="flex flex-wrap items-end justify-between gap-x-6 gap-y-3">
				<div>
					<h1 className="font-heading text-4xl font-bold tracking-tight">{title}</h1>
					{children && <p className="mt-1 text-muted-foreground">{children}</p>}
				</div>
				{actions}
			</div>
			{/* The negative margin cancels the padding of <main>: the track leaves the page on the right */}
			<div className="relative -mr-4 h-1.5 bg-primary md:-mr-6" aria-hidden>
				<span className="absolute top-1/2 left-0 size-5 -translate-y-1/2 rounded-full border-4 border-primary bg-card" />
			</div>
		</header>
	)
}
