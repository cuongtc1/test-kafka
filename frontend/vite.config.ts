import tailwindcss from "@tailwindcss/vite"
import react from "@vitejs/plugin-react"
import { fileURLToPath } from "node:url"
import { defineConfig } from "vite"

// https://vite.dev/config/
export default defineConfig({
	plugins: [react(), tailwindcss()],
	resolve: {
		// "@/components/ui/button" instead of "../../components/ui/button" (also declared in tsconfig)
		alias: { "@": fileURLToPath(new URL("./src", import.meta.url)) },
	},
})
