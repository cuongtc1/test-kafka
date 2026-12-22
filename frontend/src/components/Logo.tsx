import { cn } from "@/lib/utils"

/** The E of EduFlow drawn as tracks, with a station at the end of each arm. Same drawing as public/favicon.svg. */
export function LogoMark({ className }: { className?: string }) {
	return (
		<svg viewBox="0 0 32 32" aria-hidden className={cn("size-8 shrink-0", className)}>
			<rect width="32" height="32" rx="8" className="fill-primary" />
			<path
				d="M23 8.5H14a5 5 0 0 0-5 5v5a5 5 0 0 0 5 5h9M9 16h10"
				className="fill-none stroke-brand"
				strokeWidth="3.5"
				strokeLinecap="round"
			/>
			<g className="fill-primary-foreground">
				<circle cx="23" cy="8.5" r="3" />
				<circle cx="19" cy="16" r="3" />
				<circle cx="23" cy="23.5" r="3" />
			</g>
		</svg>
	)
}

export function Logo({ className }: { className?: string }) {
	return (
		<span className={cn("flex items-center gap-2.5 font-heading text-xl font-bold tracking-tight", className)}>
			<LogoMark />
			EduFlow
		</span>
	)
}
