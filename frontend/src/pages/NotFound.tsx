import { Link } from "react-router"
import { Button } from "@/components/ui/button"
import { message } from "@/i18n/messages"

export function NotFound() {
	return (
		<main className="flex min-h-svh flex-col items-center justify-center gap-4 p-6 text-center">
			<p className="font-heading text-5xl font-semibold text-primary">404</p>
			<p className="text-muted-foreground">{message("common.error.pageNotFound")}</p>
			<Button asChild>
				<Link to="/">Go to the start page</Link>
			</Button>
		</main>
	)
}
