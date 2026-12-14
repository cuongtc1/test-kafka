import { Activity, Bell, BookOpen, ClipboardList, GraduationCap, LayoutDashboard, type LucideIcon } from "lucide-react"
import type { Role } from "@/auth/session"

export type MenuItem = { to: string; label: string; icon: LucideIcon }

/** Sidebar menu of each role (docs/screens.md). */
export const MENU: Record<Role, MenuItem[]> = {
	STUDENT: [
		{ to: "/courses", label: "Course catalog", icon: BookOpen },
		{ to: "/my-courses", label: "My courses", icon: GraduationCap },
		{ to: "/notifications", label: "Notifications", icon: Bell },
	],
	ADMIN: [
		{ to: "/admin", label: "Dashboard", icon: LayoutDashboard },
		{ to: "/admin/courses", label: "Courses", icon: BookOpen },
		{ to: "/admin/enrollments", label: "Enrollments", icon: ClipboardList },
		{ to: "/admin/events", label: "Kafka monitor", icon: Activity },
	],
}
