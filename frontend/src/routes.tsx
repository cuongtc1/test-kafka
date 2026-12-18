import { createBrowserRouter } from "react-router"
import { HomeRedirect, PublicOnly, RequireRole } from "@/auth/guards"
import { AppLayout } from "@/layout/AppLayout"
import { AuthLayout } from "@/layout/AuthLayout"
import { CourseAdminPage } from "@/pages/admin/CourseAdminPage"
import { LoginPage } from "@/pages/auth/LoginPage"
import { RegisterPage } from "@/pages/auth/RegisterPage"
import { CatalogPage } from "@/pages/catalog/CatalogPage"
import { CourseDetailPage } from "@/pages/catalog/CourseDetailPage"
import { ComingSoon } from "@/pages/ComingSoon"
import { MyCoursesPage } from "@/pages/enrollments/MyCoursesPage"
import { EventMonitorPage } from "@/pages/monitor/EventMonitorPage"
import { NotFound } from "@/pages/NotFound"
import { NotificationsPage } from "@/pages/notifications/NotificationsPage"

/**
 * Every screen of docs/screens.md. Guards and layouts are "layout routes" (no path of their own): a parent renders,
 * then its matching child appears where the parent puts <Outlet />.
 */
export const router = createBrowserRouter([
	{ path: "/", element: <HomeRedirect /> },
	{
		element: <PublicOnly />,
		children: [
			{
				element: <AuthLayout />,
				children: [
					{ path: "/login", element: <LoginPage /> },
					{ path: "/register", element: <RegisterPage /> },
				],
			},
		],
	},
	{
		element: <RequireRole role="STUDENT" />,
		children: [
			{
				element: <AppLayout />,
				children: [
					{ path: "/courses", element: <CatalogPage /> },
					{ path: "/courses/:id", element: <CourseDetailPage /> },
					{ path: "/my-courses", element: <MyCoursesPage /> },
					{ path: "/notifications", element: <NotificationsPage /> },
				],
			},
		],
	},
	{
		element: <RequireRole role="ADMIN" />,
		children: [
			{
				element: <AppLayout />,
				children: [
					{
						// Loaded on first visit: keeps Recharts (docs/adr/0002) out of the bundle students download
						path: "/admin",
						lazy: async () => ({
							Component: (await import("@/pages/dashboard/DashboardPage")).DashboardPage,
						}),
					},
					{
						path: "/admin/courses",
						element: <CourseAdminPage />,
					},
					{
						path: "/admin/enrollments",
						element: <ComingSoon code="SCR09" title="Enrollment management" step="7.2" />,
					},
					{ path: "/admin/events", element: <EventMonitorPage /> },
				],
			},
		],
	},
	{ path: "*", element: <NotFound /> },
])
