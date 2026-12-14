import { CircleAlert, CircleCheck, Clock, GraduationCap, Sparkles } from "lucide-react"
import type { ReactNode } from "react"
import { Button } from "@/components/ui/button"

/**
 * Placeholder home page: shows the palette and the shadcn setup at work.
 * Step 4.2 replaces it with the real layout (header, sidebar, router).
 */
export default function App() {
	return (
		<main className="mx-auto flex min-h-svh max-w-3xl flex-col gap-8 px-6 py-12">
			<header className="flex items-center gap-3">
				<span className="flex size-12 items-center justify-center rounded-xl bg-primary text-primary-foreground">
					<GraduationCap className="size-7" />
				</span>
				<div>
					<h1 className="font-heading text-3xl font-semibold">EduFlow</h1>
					<p className="text-muted-foreground">Event-driven course enrollment, built on Kafka.</p>
				</div>
			</header>

			<section className="flex flex-col gap-3 rounded-xl border bg-card p-6 text-card-foreground">
				<h2 className="text-lg font-semibold">Buttons</h2>
				<div className="flex flex-wrap gap-2">
					<Button>Enroll</Button>
					<Button variant="secondary">Details</Button>
					<Button variant="outline">Cancel</Button>
					<Button variant="ghost">More</Button>
					<Button variant="destructive">Delete</Button>
					<Button variant="link">Read the docs</Button>
				</div>
			</section>

			<section className="flex flex-col gap-3 rounded-xl border bg-card p-6 text-card-foreground">
				<h2 className="text-lg font-semibold">Statuses and badges</h2>
				<p className="text-sm text-muted-foreground">
					Always text or an icon next to the color, never color alone.
				</p>
				<div className="flex flex-wrap gap-2">
					<Badge className="bg-warning text-warning-foreground" icon={<Clock />}>
						PENDING
					</Badge>
					<Badge className="bg-success text-success-foreground" icon={<CircleCheck />}>
						CONFIRMED
					</Badge>
					<Badge className="bg-destructive text-destructive-foreground" icon={<CircleAlert />}>
						CANCELLED
					</Badge>
					<Badge className="bg-highlight text-highlight-foreground" icon={<Sparkles />}>
						Almost full
					</Badge>
					<Badge className="bg-secondary text-secondary-foreground">Programming</Badge>
				</div>
			</section>
		</main>
	)
}

function Badge({ className, icon, children }: { className: string; icon?: ReactNode; children: ReactNode }) {
	return (
		<span
			className={`inline-flex items-center gap-1 rounded-full px-3 py-1 text-xs font-medium [&_svg]:size-3.5 ${className}`}
		>
			{icon}
			{children}
		</span>
	)
}
