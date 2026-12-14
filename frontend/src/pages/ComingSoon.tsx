import { Hammer } from "lucide-react"

/** Stand-in for a screen that a later plan step builds. */
export function ComingSoon({ code, title, step }: { code: string; title: string; step: string }) {
	return (
		<section className="flex flex-col gap-2 rounded-xl border bg-card p-6 text-card-foreground">
			<span className="text-xs font-medium tracking-wide text-muted-foreground">{code}</span>
			<h1 className="font-heading text-2xl font-semibold">{title}</h1>
			<p className="flex items-center gap-2 text-sm text-muted-foreground">
				<Hammer className="size-4" />
				Built in step {step} of docs/plan.md.
			</p>
		</section>
	)
}
