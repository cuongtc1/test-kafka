import { StrictMode } from "react"
import { createRoot } from "react-dom/client"
import { RouterProvider } from "react-router"
import { AuthProvider } from "@/auth/AuthProvider"
import { Toaster } from "@/components/ui/sonner"
import { router } from "@/routes"
import "./index.css"

createRoot(document.getElementById("root")!).render(
	<StrictMode>
		<AuthProvider>
			<RouterProvider router={router} />
			{/* Action results (docs/screens.md). Light only: there is no dark theme */}
			<Toaster theme="light" position="top-right" />
		</AuthProvider>
	</StrictMode>,
)
