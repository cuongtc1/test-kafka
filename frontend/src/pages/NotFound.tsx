import { Link } from "react-router"
import { Button } from "@/components/ui/button"
import { message } from "@/i18n/messages"

export function NotFound() {
	return (
		<main className="flex min-h-svh flex-col items-center justify-center gap-4 p-6 text-center">
			<h1 className="font-heading text-5xl font-bold tracking-tight">End of the line</h1>
			<div className="relative -mx-6 h-2.5 w-[calc(50%+1.5rem)] self-start bg-primary" aria-hidden>
				<span className="absolute top-1/2 right-0 size-7 translate-x-1/2 -translate-y-1/2 rounded-full border-5 border-primary bg-card" />
			</div>
			<p className="mt-2 text-muted-foreground">{message("common.error.pageNotFound")}</p>
			<Button asChild>
				<Link to="/">Go to the start page</Link>
			</Button>
		</main>
	)
}
