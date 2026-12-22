import { Outlet } from "react-router"
import { Logo } from "@/components/Logo"
import { TransitMap } from "./TransitMap"

/**
 * The frame of the login and sign-up pages: the transit map on a yellow panel, the form next to it. On a narrow screen
 * the panel is a band above the form. The frame stays when switching between the two pages, so the train runs on.
 */
export function AuthLayout() {
	return (
		<div className="grid min-h-svh grid-rows-[auto_1fr] lg:grid-cols-[11fr_9fr] lg:grid-rows-1">
			<div className="flex flex-col overflow-hidden bg-brand text-brand-foreground lg:sticky lg:top-0 lg:h-svh">
				<div className="border-primary p-4 max-lg:border-b-4 lg:p-10 lg:pb-0">
					<Logo className="lg:text-2xl" />
					<p className="mt-8 hidden font-heading text-5xl leading-none font-bold tracking-tight text-balance lg:block xl:text-6xl">
						Mind the knowledge gap.
					</p>
					<p className="mt-4 hidden max-w-lg text-lg text-balance lg:block">
						Every topic is a line, every course a station. Pick one and get on board.
					</p>
				</div>
				<div className="flex h-40 items-center max-lg:overflow-hidden lg:h-auto lg:min-h-0 lg:flex-1 lg:p-6">
					<TransitMap className="w-full max-lg:[&_text]:hidden lg:h-full" />
				</div>
			</div>
			<main className="flex flex-col p-6 lg:justify-center lg:p-12">
				<div className="mx-auto w-full max-w-sm">
					<Outlet />
				</div>
			</main>
		</div>
	)
}
