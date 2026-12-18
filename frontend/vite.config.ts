import tailwindcss from "@tailwindcss/vite"
import react from "@vitejs/plugin-react"
import { fileURLToPath } from "node:url"
import { defineConfig } from "vite"

const USER_SERVICE = "http://localhost:8081"
const COURSE_SERVICE = "http://localhost:8082"
const ENROLLMENT_SERVICE = "http://localhost:8083"
const PAYMENT_SERVICE = "http://localhost:8084"
const NOTIFICATION_SERVICE = "http://localhost:8085"

// https://vite.dev/config/
export default defineConfig({
	plugins: [react(), tailwindcss()],
	resolve: {
		// "@/components/ui/button" instead of "../../components/ui/button" (also declared in tsconfig)
		alias: { "@": fileURLToPath(new URL("./src", import.meta.url)) },
	},
	server: {
		// The browser only talks to :5173 (no CORS); the dev server forwards each API path to its service.
		// The first matching prefix wins, in this order: put a longer prefix before a shorter one that also matches.
		proxy: {
			"/api/auth": USER_SERVICE,
			"/api/courses": COURSE_SERVICE,
			"/api/admin/courses": COURSE_SERVICE,
			"/api/admin/dashboard/courses": COURSE_SERVICE,
			"/api/admin/dashboard/enrollments": ENROLLMENT_SERVICE,
			"/api/admin/enrollments": ENROLLMENT_SERVICE,
			"/api/topics": COURSE_SERVICE,
			"/api/enrollments": ENROLLMENT_SERVICE,
			"/api/notifications": NOTIFICATION_SERVICE,
			"/api/admin/payments": PAYMENT_SERVICE,
			"/api/admin/events": NOTIFICATION_SERVICE, // a Server-Sent Events stream: the proxy passes it through
			"/api/admin/kafka": NOTIFICATION_SERVICE,
			"/api/admin/dlt": NOTIFICATION_SERVICE,
		},
	},
})
