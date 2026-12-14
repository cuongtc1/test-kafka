import { GraduationCap } from "lucide-react"
import { Outlet } from "react-router"

/** The frame of the login and sign-up pages: centered, no menu. */
export function AuthLayout() {
	return (
		<div className="flex min-h-svh flex-col items-center justify-center gap-6 p-6">
			<div className="flex items-center gap-2 font-heading text-2xl font-semibold">
				<span className="flex size-10 items-center justify-center rounded-xl bg-primary text-primary-foreground">
					<GraduationCap className="size-6" />
				</span>
				EduFlow
			</div>
			<div className="w-full max-w-sm">
				<Outlet />
			</div>
		</div>
	)
}
